package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.Slot;
import ccsuite.taskbarslot.SlotState;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/**
 * A tool's card on the Windows 11 taskbar. Nothing is reserved: each card is its own window, and every beat each tool finds the cards that are on the bar
 * now (from any process: the windows of class {@link TrayWindow#CLASS}, ordered by their order, then title) and places its own among them, in a strip the taskbar gives up for them ({@link TrayRoom}). So a tool that
 * is not running takes no room, and a tool needs nobody else to show its card. Call {@link #tick} about once a second on the thread that pumps messages, then
 * paint the card with {@link #paint} at {@link #size}.
 */
public final class TrayCard {
    final TrayWindow win;
    int[] at = {0, 0, 0, 0};
    int dpi = 96;

    public TrayCard(String title, int order, Consumer<TrayEvent> input) { this(title, order, TrayPlace.UNIT_W, TrayPlace.UNIT_H, input); }

    /** A card of its own size in units at 96 dpi: its height counts on a vertical taskbar, its width on a horizontal one. */
    public TrayCard(String title, int order, int unitW, int unitH, Consumer<TrayEvent> input) { win = new TrayWindow(title, order, unitW, unitH, input); }

    /** True when the cards go in strips of their own: on the Windows 11 taskbar, and on the Windows 10 one (ExplorerPatcher), whichever is running. */
    public static boolean route() { return TrayBar.now().isPresent(); }

    static boolean bandHidden;

    /** The old shared band, if Explorer still shows it, goes (once per run): it would only be an empty block beside the strip. */
    static void dropBand() {
        if (bandHidden || Slot.findBand().address() == 0) return;
        bandHidden = true;
        System.out.println("taskbar: the old shared band is taken off the taskbar: " + DeskBands.hideSlotBand());
    }

    /** One beat: makes the window when the taskbar is there (again, after Explorer restarted), and keeps it in its place among the cards on show. */
    public SlotState tick() {
        var bar = TrayBar.now();
        if (bar.isEmpty()) {
            var had = win.opened();
            win.close();
            return had ? SlotState.LOST : SlotState.WAITING;
        }
        var b = bar.get();
        dropBand();
        var lost = win.opened() && !win.alive();
        if (lost) win.close();
        if (!win.opened() && !win.open(b.hwnd(), new int[]{-1000, 0, 1, 1})) return SlotState.WAITING;
        var cards = onBar(b.hwnd());
        var i = cards.stream().map(OnBar::hwnd).toList().indexOf(win.hwnd().address());
        var lengths = lengths(cards, b.vertical());
        TrayRoom.apply(b, TrayPlace.room(b.dpi(), lengths));
        at = TrayPlace.rect(b, lengths, Math.max(0, i));
        dpi = b.dpi();
        win.move(at);
        return lost ? SlotState.LOST : SlotState.EMBEDDED;
    }

    /** {width, height} of the card in physical pixels. */
    public int[] size() { return new int[]{at[2], at[3]}; }

    /** Display scale of the taskbar (1.25 at 125 percent). */
    public double scale() { return dpi / 96.0; }

    public boolean embedded() { return win.alive(); }

    public boolean paint(int[] argbPre, int w, int h) { return win.paint(argbPre, w, h); }

    /** Takes the card off the taskbar; the other cards close up at their next beat. */
    public void release() {
        var had = win.opened();
        win.close();
        if (had) TrayBar.now().ifPresent(b -> TrayRoom.apply(b, TrayPlace.room(b.dpi(), lengths(onBar(b.hwnd()), b.vertical()))));
    }

    /** The cards on the bar now, in order: by their order, then by title. */
    static int[] lengths(List<OnBar> cards, boolean vertical) { return cards.stream().mapToInt(c -> c.length(vertical)).toArray(); }

    static List<OnBar> onBar(MemorySegment bar) {
        var found = new ArrayList<OnBar>();
        try (var a = Arena.ofConfined()) {
            var cls = a.allocateFrom(TrayWindow.CLASS, StandardCharsets.UTF_16LE);
            var text = a.allocate(512);
            for (var h = FindWindowExW(bar, MemorySegment.NULL, cls, MemorySegment.NULL); h.address() != 0; h = FindWindowExW(bar, h, cls, MemorySegment.NULL)) {
                var n = GetWindowTextW(h, text, 256);
                found.add(OnBar.of(h.address(), GetWindowLongPtrW(h, GWLP_USERDATA()), new String(text.asSlice(0, n * 2L).toArray(ValueLayout.JAVA_BYTE), StandardCharsets.UTF_16LE)));
            }
        }
        found.sort(Comparator.comparingInt(OnBar::order).thenComparing(OnBar::title));
        return found;
    }
}
