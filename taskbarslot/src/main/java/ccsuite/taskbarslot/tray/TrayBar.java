package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.tray.win32.tagRECT;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * The taskbar as it is now, and the window whose length makes room for the cards. On the Windows 11 taskbar that is the XAML content window
 * ({@code DesktopWindowContentBridge}, which holds buttons, tray and clock and normally covers the whole bar): the strip ends at the end of the bar. On the
 * Windows 10 taskbar (ExplorerPatcher) it is the window list ({@code ReBarWindow32}, between Start and the notification area): the strip ends where the
 * notification area begins. {@code w, h} are the taskbar's client size; {@code content} is {x, y, width, height} of that window and {@code end} where the strip
 * ends along the bar, both in the taskbar's client coordinates and physical pixels.
 */
public record TrayBar(MemorySegment hwnd, MemorySegment win, boolean xaml, int w, int h, int[] content, int end, int dpi) {
    static final String BAR = "Shell_TrayWnd", XAML = "Windows.UI.Composition.DesktopWindowContentBridge", REBAR = "ReBarWindow32", NOTIFY = "TrayNotifyWnd";

    public static Optional<TrayBar> now() {
        try (var a = Arena.ofConfined()) {
            var bar = FindWindowW(wide(a, BAR), MemorySegment.NULL);
            if (bar.address() == 0) return Optional.empty();
            var x = child(a, bar, XAML);
            var xaml = x.address() != 0;
            var win = xaml ? x : child(a, bar, REBAR);
            if (win.address() == 0) return Optional.empty();
            var c = rect(a, bar, true);
            var b = rect(a, bar, false);
            var w = c[2] - c[0];
            var h = c[3] - c[1];
            var r = rect(a, win, false);
            var content = new int[]{r[0] - b[0], r[1] - b[1], r[2] - r[0], r[3] - r[1]};
            var vertical = h > w;
            var n = xaml ? MemorySegment.NULL : child(a, bar, NOTIFY);
            var t = n.address() == 0 ? null : rect(a, n, false);
            var end = t == null ? (vertical ? h : w) : vertical ? t[1] - b[1] : t[0] - b[0];
            return Optional.of(new TrayBar(bar, win, xaml, w, h, content, end, Math.max(96, GetDpiForWindow(bar))));
        }
    }

    public boolean vertical() { return h > w; }

    /** Where the room-making window starts along the bar. */
    int start() { return vertical() ? content[1] : content[0]; }

    static MemorySegment wide(Arena a, String s) { return a.allocateFrom(s, StandardCharsets.UTF_16LE); }

    static MemorySegment child(Arena a, MemorySegment parent, String cls) { return FindWindowExW(parent, MemorySegment.NULL, wide(a, cls), MemorySegment.NULL); }

    static int[] rect(Arena a, MemorySegment h, boolean client) {
        var r = tagRECT.allocate(a);
        if (client) GetClientRect(h, r); else GetWindowRect(h, r);
        return new int[]{tagRECT.left(r), tagRECT.top(r), tagRECT.right(r), tagRECT.bottom(r)};
    }
}
