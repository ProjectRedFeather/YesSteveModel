package com.elfmcys.ysm.format.media;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Minimal Ogg page framing helpers, used to fill {@code Sound.first_page}. */
public final class OggPages {
    private OggPages() {
    }

    /** Total byte length of the first Ogg page in the buffer, or 0 if it is not Ogg framed. */
    public static int firstPageLength(ByteBuffer source) {
        var data = source.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        if (data.remaining() < 27) {
            return 0;
        }
        var start = data.position();
        if (data.get() != 'O' || data.get() != 'g' || data.get() != 'g' || data.get() != 'S') {
            return 0;
        }
        data.get();     // version
        data.get();     // header type
        data.getLong(); // granule position
        data.getInt();  // serial
        data.getInt();  // sequence
        data.getInt();  // crc
        var segments = data.get() & 0xFF;
        if (data.remaining() < segments) {
            return 0;
        }
        var payload = 0;
        for (var i = 0; i < segments; i++) {
            payload += data.get() & 0xFF;
        }
        return 27 + segments + payload;
    }

    /** The first Ogg page verbatim (empty when the input is not Ogg framed). */
    public static byte[] firstPage(ByteBuffer source) {
        var length = firstPageLength(source);
        if (length == 0) {
            return new byte[0];
        }
        var data = source.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        var result = new byte[length];
        data.get(result);
        return result;
    }
}
