package ccsuite.taskbarslot.tray;

import module java.base;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * Makes room for the cards. Neither taskbar can reserve space for another program, but each lays its buttons out inside one window ({@link TrayBar#win}):
 * making that window shorter (vertical taskbar) or narrower (horizontal) leaves a strip free where it ends, and the buttons never run under the cards. Every
 * tool works out the same size from the cards on the bar, so they agree without talking; with no cards the window gets its full length back. The idea is the
 * one of github.com/chrisalimiller/windows-usage-tracker (SpaceReserver.cs), which does it for a horizontal Windows 11 taskbar.
 */
public final class TrayRoom {
    static final int ASYNC = 0x4000, NOOWNERZORDER = 0x200;

    private TrayRoom() {}

    /** Sizes the window so that {@code room} pixels are left free before {@link TrayBar#end} (0 gives it back all of it). */
    public static void apply(TrayBar bar, int room) {
        var full = bar.end() - bar.start();
        var len = Math.max(full / 3, full - room);
        var c = bar.content();
        var w = bar.vertical() ? c[2] : len;
        var h = bar.vertical() ? len : c[3];
        if (Math.abs(c[2] - w) <= 1 && Math.abs(c[3] - h) <= 1) return;
        SetWindowPos(bar.win(), MemorySegment.NULL, c[0], c[1], w, h, SWP_NOZORDER() | SWP_NOACTIVATE() | NOOWNERZORDER | ASYNC);
    }
}
