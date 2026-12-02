package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.tray.win32.tagRECT;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * The Windows 11 taskbar as it is now: the XAML taskbar draws its buttons, tray and clock inside one content window ({@code DesktopWindowContentBridge}) that
 * normally covers all of {@code Shell_TrayWnd}. {@code w, h} are the taskbar's client size and {@code cw, ch} the content window's, in physical pixels.
 */
public record TrayBar(MemorySegment hwnd, MemorySegment content, int w, int h, int cw, int ch, int dpi) {
    static final String BAR = "Shell_TrayWnd", XAML = "Windows.UI.Composition.DesktopWindowContentBridge";

    /** The taskbar, when it is the XAML (Windows 11) one. */
    public static Optional<TrayBar> now() {
        try (var a = Arena.ofConfined()) {
            var bar = FindWindowW(a.allocateFrom(BAR, StandardCharsets.UTF_16LE), MemorySegment.NULL);
            if (bar.address() == 0) return Optional.empty();
            var content = FindWindowExW(bar, MemorySegment.NULL, a.allocateFrom(XAML, StandardCharsets.UTF_16LE), MemorySegment.NULL);
            if (content.address() == 0) return Optional.empty();
            var c = rect(a, bar, true);
            var x = rect(a, content, false);
            return Optional.of(new TrayBar(bar, content, c[2] - c[0], c[3] - c[1], x[2] - x[0], x[3] - x[1], Math.max(96, GetDpiForWindow(bar))));
        }
    }

    public boolean vertical() { return h > w; }

    static int[] rect(Arena a, MemorySegment h, boolean client) {
        var r = tagRECT.allocate(a);
        if (client) GetClientRect(h, r); else GetWindowRect(h, r);
        return new int[]{tagRECT.left(r), tagRECT.top(r), tagRECT.right(r), tagRECT.bottom(r)};
    }
}
