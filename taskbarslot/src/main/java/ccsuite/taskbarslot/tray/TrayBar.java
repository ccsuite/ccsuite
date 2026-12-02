package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.tray.win32.tagRECT;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * The Windows 11 taskbar as it is now: the XAML taskbar draws everything inside {@code Shell_TrayWnd} (a {@code DesktopWindowContentBridge} covers it), so a card can
 * only be a layered child window of {@code Shell_TrayWnd} itself, placed beside the notification area ({@code TrayNotifyWnd}). All sizes are in physical pixels,
 * {@code tray} is {left, top, right, bottom} of the notification area in the taskbar's client coordinates.
 */
public record TrayBar(MemorySegment hwnd, int w, int h, int[] tray, int dpi) {
    static final String BAR = "Shell_TrayWnd", XAML = "Windows.UI.Composition.DesktopWindowContentBridge", NOTIFY = "TrayNotifyWnd";

    /** The taskbar, when it is the XAML (Windows 11) one. */
    public static Optional<TrayBar> now() {
        try (var a = Arena.ofConfined()) {
            var bar = FindWindowW(a.allocateFrom(BAR, StandardCharsets.UTF_16LE), MemorySegment.NULL);
            if (bar.address() == 0 || child(a, bar, XAML).address() == 0) return Optional.empty();
            var c = rect(a, bar, true);
            var b = rect(a, bar, false);
            var n = child(a, bar, NOTIFY);
            var t = n.address() == 0 ? new int[]{c[2], c[3], c[2], c[3]} : rect(a, n, false);
            var tray = new int[]{t[0] - b[0], t[1] - b[1], t[2] - b[0], t[3] - b[1]};
            return Optional.of(new TrayBar(bar, c[2] - c[0], c[3] - c[1], tray, Math.max(96, GetDpiForWindow(bar))));
        }
    }

    public boolean vertical() { return h > w; }

    static MemorySegment child(Arena a, MemorySegment parent, String cls) {
        return FindWindowExW(parent, MemorySegment.NULL, a.allocateFrom(cls, StandardCharsets.UTF_16LE), MemorySegment.NULL);
    }

    static int[] rect(Arena a, MemorySegment h, boolean client) {
        var r = tagRECT.allocate(a);
        if (client) GetClientRect(h, r); else GetWindowRect(h, r);
        return new int[]{tagRECT.left(r), tagRECT.top(r), tagRECT.right(r), tagRECT.bottom(r)};
    }
}
