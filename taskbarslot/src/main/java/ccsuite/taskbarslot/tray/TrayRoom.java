package ccsuite.taskbarslot.tray;

import module java.base;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * Makes room for the cards: the Windows 11 taskbar has no way to reserve space for another program, but it lays its buttons, tray and clock out inside its
 * XAML content window, so making that window shorter (vertical taskbar) or narrower (horizontal) leaves a strip free at the far end, and the buttons never run
 * under the cards. Every tool works out the same size from the cards on the bar, so they agree without talking; with no cards the content gets its full size
 * back. The idea is the one of github.com/chrisalimiller/windows-usage-tracker (SpaceReserver.cs), which does it for a horizontal taskbar.
 */
public final class TrayRoom {
    static final int ASYNC = 0x4000, NOOWNERZORDER = 0x200;

    private TrayRoom() {}

    /** Sizes the content window so that {@code room} pixels are left free at the far end of the taskbar (0 gives it back all of it). */
    public static void apply(TrayBar bar, int room) {
        var w = bar.vertical() ? bar.w() : Math.max(bar.w() / 3, bar.w() - room);
        var h = bar.vertical() ? Math.max(bar.h() / 3, bar.h() - room) : bar.h();
        if (Math.abs(bar.cw() - w) <= 1 && Math.abs(bar.ch() - h) <= 1) return;
        SetWindowPos(bar.content(), MemorySegment.NULL, 0, 0, w, h, SWP_NOZORDER() | SWP_NOACTIVATE() | NOOWNERZORDER | ASYNC);
    }

    /** The room the cards on the bar need now, laid out; with none left the taskbar gets all its space back. */
    public static void fit(TrayBar bar, int cards) { apply(bar, TrayPlace.room(bar.vertical(), bar.dpi(), cards)); }
}
