package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.tray.TrayEvent.Kind;
import ccsuite.taskbarslot.tray.win32.*;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/** Turns the window messages of a tray card into {@link TrayEvent}s for its owner. */
final class TrayMouse {
    private TrayMouse() {}

    static int lo(long v) { return (short) (v & 0xFFFF); }

    static int hi(long v) { return (short) ((v >> 16) & 0xFFFF); }

    static boolean handle(TrayWindow w, MemorySegment h, int msg, long wp, long lp) {
        if (msg == WM_MOUSEMOVE()) { track(w, h); send(w, h, Kind.MOVE, lo(lp), hi(lp), 0); }
        else if (msg == WM_LBUTTONDOWN()) send(w, h, Kind.PRESS, lo(lp), hi(lp), 0);
        else if (msg == WM_RBUTTONUP()) send(w, h, Kind.RIGHT, lo(lp), hi(lp), 0);
        else if (msg == WM_MOUSELEAVE()) { w.tracking = false; send(w, h, Kind.LEAVE, -1, -1, 0); }
        else if (msg == WM_MOUSEWHEEL()) wheel(w, h, wp, lp);
        else return false;
        return true;
    }

    static void wheel(TrayWindow w, MemorySegment h, long wp, long lp) {
        try (var a = Arena.ofConfined()) {
            var p = tagPOINT.allocate(a);
            tagPOINT.x(p, lo(lp));
            tagPOINT.y(p, hi(lp));
            ScreenToClient(h, p);
            send(w, h, Kind.WHEEL, tagPOINT.x(p), tagPOINT.y(p), hi(wp) / 120);
        }
    }

    static void track(TrayWindow w, MemorySegment h) {
        if (w.tracking) return;
        try (var a = Arena.ofConfined()) {
            var t = tagTRACKMOUSEEVENT.allocate(a);
            tagTRACKMOUSEEVENT.cbSize(t, (int) tagTRACKMOUSEEVENT.sizeof());
            tagTRACKMOUSEEVENT.dwFlags(t, TME_LEAVE());
            tagTRACKMOUSEEVENT.hwndTrack(t, h);
            w.tracking = TrackMouseEvent(t) != 0;
        }
    }

    static void send(TrayWindow w, MemorySegment h, Kind k, int x, int y, int wheel) {
        int[] r;
        try (var a = Arena.ofConfined()) { r = TrayBar.rect(a, h, false); }
        w.input.accept(new TrayEvent(k, x, y, r[0] + x, r[1] + y, wheel));
    }
}
