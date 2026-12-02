package ccsuite.taskbarslot.tray;

import module java.base;
import ccsuite.taskbarslot.tray.win32.*;
import static ccsuite.taskbarslot.tray.win32.Tray32.*;

/** The structs {@code UpdateLayeredWindow} needs for a top-down 32-bit premultiplied picture. */
final class Dib {
    private Dib() {}

    static MemorySegment header(Arena a, int w, int h) {
        var bi = tagBITMAPINFO.allocate(a);
        var hd = tagBITMAPINFO.bmiHeader(bi);
        tagBITMAPINFOHEADER.biSize(hd, (int) tagBITMAPINFOHEADER.sizeof());
        tagBITMAPINFOHEADER.biWidth(hd, w);
        tagBITMAPINFOHEADER.biHeight(hd, -h);
        tagBITMAPINFOHEADER.biPlanes(hd, (short) 1);
        tagBITMAPINFOHEADER.biBitCount(hd, (short) 32);
        tagBITMAPINFOHEADER.biCompression(hd, BI_RGB());
        return bi;
    }

    static MemorySegment size(Arena a, int w, int h) {
        var s = tagSIZE.allocate(a);
        tagSIZE.cx(s, w);
        tagSIZE.cy(s, h);
        return s;
    }

    static MemorySegment blend(Arena a) {
        var b = _BLENDFUNCTION.allocate(a);
        _BLENDFUNCTION.BlendOp(b, (byte) AC_SRC_OVER());
        _BLENDFUNCTION.SourceConstantAlpha(b, (byte) 255);
        _BLENDFUNCTION.AlphaFormat(b, (byte) AC_SRC_ALPHA());
        return b;
    }
}
