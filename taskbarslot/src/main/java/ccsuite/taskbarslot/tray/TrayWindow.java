package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.tray.win32.*;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * One card as a layered child window of the Windows 11 taskbar, owned by this process. Its pixels are pushed with {@code UpdateLayeredWindow} (a JavaFX window
 * re-parented there is not drawn: the taskbar is composed by DWM and JavaFX presents through Direct3D). Its window text is the card's title and its
 * {@code GWLP_USERDATA} the card's order, so every process can see which cards are on the bar and in what order. Use it on one thread that pumps messages
 * (the JavaFX application thread does).
 */
public final class TrayWindow {
    public static final String CLASS = "CcsuiteTrayCard";
    static final Map<Long, TrayWindow> OPEN = new ConcurrentHashMap<>();
    static MemorySegment proc;

    final String title;
    final int order, unitW, unitH;
    final Consumer<TrayEvent> input;
    MemorySegment hwnd = MemorySegment.NULL, bar = MemorySegment.NULL;
    boolean tracking;

    public TrayWindow(String title, int order, int unitW, int unitH, Consumer<TrayEvent> input) { this.title = title; this.order = order; this.unitW = unitW; this.unitH = unitH; this.input = input; }

    /** What other processes read from the window: the order in the low 32 bits, then the width and the height in card units, 16 bits each. */
    long data() { return (order & 0xFFFFFFFFL) | (long) (unitW & 0xFFFF) << 32 | (long) (unitH & 0xFFFF) << 48; }

    static MemorySegment wide(Arena a, String s) { return a.allocateFrom(s, StandardCharsets.UTF_16LE); }

    static synchronized void register() {
        if (proc != null) return;
        proc = WNDPROC.allocate(TrayWindow::proc, Arena.global());
        try (var a = Arena.ofConfined()) {
            var wc = tagWNDCLASSEXW.allocate(a);
            tagWNDCLASSEXW.cbSize(wc, (int) tagWNDCLASSEXW.sizeof());
            tagWNDCLASSEXW.lpfnWndProc(wc, proc);
            tagWNDCLASSEXW.hInstance(wc, GetModuleHandleW(MemorySegment.NULL));
            tagWNDCLASSEXW.hCursor(wc, LoadCursorW(MemorySegment.NULL, MemorySegment.ofAddress(32512)));
            tagWNDCLASSEXW.lpszClassName(wc, Arena.global().allocateFrom(CLASS, StandardCharsets.UTF_16LE));
            RegisterClassExW(wc);
        }
    }

    /** Makes the window on {@code bar} at {r} (x, y, width, height in the taskbar's client coordinates). */
    public boolean open(MemorySegment bar, int[] r) {
        register();
        try (var a = Arena.ofConfined()) {
            var ex = WS_EX_LAYERED() | WS_EX_TOOLWINDOW() | WS_EX_NOACTIVATE();
            hwnd = CreateWindowExW(ex, wide(a, CLASS), wide(a, title), WS_CHILD() | WS_VISIBLE() | WS_CLIPSIBLINGS(), r[0], r[1], r[2], r[3], bar, MemorySegment.NULL, GetModuleHandleW(MemorySegment.NULL), MemorySegment.NULL);
        }
        if (hwnd.address() == 0) return false;
        this.bar = bar;
        SetWindowLongPtrW(hwnd, GWLP_USERDATA(), data());
        OPEN.put(hwnd.address(), this);
        return true;
    }

    public boolean alive() { return hwnd.address() != 0 && IsWindow(hwnd) != 0 && GetParent(hwnd).address() == bar.address(); }

    public boolean opened() { return hwnd.address() != 0; }

    public MemorySegment hwnd() { return hwnd; }

    /** Puts the window at {r} and on top of the taskbar's own content. */
    public void move(int[] r) {
        int[] now, b;
        try (var a = Arena.ofConfined()) { now = TrayBar.rect(a, hwnd, false); b = TrayBar.rect(a, bar, false); }
        var same = now[0] - b[0] == r[0] && now[1] - b[1] == r[1] && now[2] - now[0] == r[2] && now[3] - now[1] == r[3];
        var top = GetTopWindow(bar).address() == hwnd.address();
        if (same && top) return;
        SetWindowPos(hwnd, MemorySegment.NULL, r[0], r[1], r[2], r[3], SWP_NOACTIVATE() | SWP_SHOWWINDOW());
    }

    /** Shows {@code argbPre} (w x h premultiplied ARGB, the order JavaFX's {@code IntArgbPre} gives) as the window's picture. */
    public boolean paint(int[] argbPre, int w, int h) {
        if (!alive() || argbPre.length < w * h || w <= 0 || h <= 0) return false;
        try (var a = Arena.ofConfined()) {
            var screen = GetDC(MemorySegment.NULL);
            var mem = CreateCompatibleDC(screen);
            var bits = a.allocate(ValueLayout.ADDRESS);
            var dib = CreateDIBSection(screen, Dib.header(a, w, h), DIB_RGB_COLORS(), bits, MemorySegment.NULL, 0);
            if (dib.address() == 0) { DeleteDC(mem); ReleaseDC(MemorySegment.NULL, screen); return false; }
            var old = SelectObject(mem, dib);
            MemorySegment.copy(argbPre, 0, bits.get(ValueLayout.ADDRESS, 0).reinterpret((long) w * h * 4), ValueLayout.JAVA_INT, 0, w * h);
            var ok = UpdateLayeredWindow(hwnd, MemorySegment.NULL, MemorySegment.NULL, Dib.size(a, w, h), mem, tagPOINT.allocate(a), 0, Dib.blend(a), ULW_ALPHA()) != 0;
            SelectObject(mem, old);
            DeleteObject(dib);
            DeleteDC(mem);
            ReleaseDC(MemorySegment.NULL, screen);
            return ok;
        }
    }

    public void close() {
        if (hwnd.address() != 0) {
            OPEN.remove(hwnd.address());
            if (IsWindow(hwnd) != 0) DestroyWindow(hwnd);
        }
        hwnd = MemorySegment.NULL;
    }

    static long proc(MemorySegment h, int msg, long wp, long lp) {
        try {
            var w = OPEN.get(h.address());
            if (msg == WM_MOUSEACTIVATE()) return MA_NOACTIVATE();
            if (msg == WM_DESTROY()) OPEN.remove(h.address());
            else if (w != null && TrayMouse.handle(w, h, msg, wp, lp)) return 0;
        } catch (Throwable t) {
            System.err.println("tray card: " + t);
        }
        return DefWindowProcW(h, msg, wp, lp);
    }
}
