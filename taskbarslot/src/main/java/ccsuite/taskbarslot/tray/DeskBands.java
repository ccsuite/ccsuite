package ccsuite.taskbarslot.tray;

import module java.base;
import static java.lang.foreign.ValueLayout.*;

/**
 * Takes the old shared band (the slot DLL's deskband) off the Windows 10 taskbar through Windows' own {@code ITrayDeskBand::HideDeskBand}, the same as
 * unticking it in the taskbar's Toolbars menu: with the cards in strips of their own, the band would only be an empty block. Call on a thread with COM (the
 * JavaFX application thread has it).
 */
public final class DeskBands {
    static final String TRAY_DESKBAND = "E6442437-6C68-4f52-94DD-2CFED267EFB9", ITRAYDESKBAND = "6D67E846-5B9C-4db8-9CBC-DDE12F4254F1", SLOT = "8CB51477-F1FA-4633-ADEB-31F7FB414452";
    static final int CLSCTX_ALL = 0x17, RELEASE = 2, HIDE = 4;

    private DeskBands() {}

    /** Hides the slot band; true when Windows said it did. */
    public static boolean hideSlotBand() {
        var linker = Linker.nativeLinker();
        try (var a = Arena.ofConfined()) {
            var ole = SymbolLookup.libraryLookup("ole32", a);
            var init = linker.downcallHandle(ole.find("CoInitializeEx").orElseThrow(), FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT));
            var create = linker.downcallHandle(ole.find("CoCreateInstance").orElseThrow(), FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS));
            init.invoke(MemorySegment.NULL, 2);
            var out = a.allocate(ADDRESS);
            if ((int) create.invoke(guid(a, TRAY_DESKBAND), MemorySegment.NULL, CLSCTX_ALL, guid(a, ITRAYDESKBAND), out) < 0) return false;
            var obj = out.get(ADDRESS, 0).reinterpret(8);
            var vtbl = obj.get(ADDRESS, 0).reinterpret(8 * 8);
            var hide = linker.downcallHandle(vtbl.getAtIndex(ADDRESS, HIDE), FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS));
            var release = linker.downcallHandle(vtbl.getAtIndex(ADDRESS, RELEASE), FunctionDescriptor.of(JAVA_INT, ADDRESS));
            var hr = (int) hide.invoke(obj, guid(a, SLOT));
            release.invoke(obj);
            return hr >= 0;
        } catch (Throwable t) {
            System.err.println("taskbar: could not take the old band off: " + t);
            return false;
        }
    }

    static MemorySegment guid(Arena a, String s) {
        var g = a.allocate(16);
        var p = s.split("-");
        g.set(JAVA_INT_UNALIGNED, 0, (int) Long.parseLong(p[0], 16));
        g.set(JAVA_SHORT_UNALIGNED, 4, (short) Integer.parseInt(p[1], 16));
        g.set(JAVA_SHORT_UNALIGNED, 6, (short) Integer.parseInt(p[2], 16));
        var tail = HexFormat.of().parseHex(p[3] + p[4]);
        for (var i = 0; i < 8; i++) g.set(JAVA_BYTE, 8 + i, tail[i]);
        return g;
    }
}
