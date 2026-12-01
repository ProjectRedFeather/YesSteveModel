package com.elfmcys.ysm.format.media;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OggPagesTest {
    private static final String FIXTURE = "/assets/ysm/builtin/wine_fox/18_wedding/sounds/motor.ogg";

    @Test
    void extractsTheFirstPageVerbatim() throws IOException {
        byte[] encoded;
        try (var in = OggPagesTest.class.getResourceAsStream(FIXTURE)) {
            if (in == null) {
                throw new IOException("Missing bundled audio fixture: " + FIXTURE);
            }
            encoded = in.readAllBytes();
        }

        var length = OggPages.firstPageLength(ByteBuffer.wrap(encoded));
        assertTrue(length > 27, "a valid Ogg file has a non-empty first page");
        var page = OggPages.firstPage(ByteBuffer.wrap(encoded));

        assertEquals(length, page.length);
        assertArrayEquals(new byte[]{'O', 'g', 'g', 'S'}, new byte[]{page[0], page[1], page[2], page[3]});
        assertArrayEquals(java.util.Arrays.copyOf(encoded, length), page);
    }

    @Test
    void rejectsNonOggInput() {
        var data = ByteBuffer.wrap("not an ogg file".getBytes());
        assertEquals(0, OggPages.firstPageLength(data));
        assertEquals(0, OggPages.firstPage(data).length);
    }
}
