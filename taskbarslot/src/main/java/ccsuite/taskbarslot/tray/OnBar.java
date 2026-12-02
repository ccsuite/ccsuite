package ccsuite.taskbarslot.tray;

/** A card window found on the taskbar: its order, title and size in card units (read back from {@link TrayWindow#data}). */
record OnBar(long hwnd, int order, String title, int unitW, int unitH) {
    static OnBar of(long hwnd, long data, String title) { return new OnBar(hwnd, (int) data, title, (int) (data >>> 32 & 0xFFFF), (int) (data >>> 48 & 0xFFFF)); }

    int length(boolean vertical) { var u = vertical ? unitH : unitW; return u > 0 ? u : vertical ? TrayPlace.UNIT_H : TrayPlace.UNIT_W; }
}
