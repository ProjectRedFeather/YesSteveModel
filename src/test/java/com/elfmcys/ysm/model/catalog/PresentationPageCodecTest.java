package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.proto.network.model.ModelSessionProto;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresentationPageCodecTest {
    @Test
    void requestGroupsPreviewsIconsAndCovers() {
        var request = PresentationPageCodec.encodeRequest(6,
                List.of(PresentationPageCodec.previewMember(0, new byte[]{1}, new byte[]{2})),
                List.of(), List.of());

        assertEquals(6, request.getDataTransferId());
        assertEquals(1, request.getPreviews().length());
        assertEquals(0, request.getPreviews().get(0).getSlot());
        assertEquals(0, request.getIcons().length());
        assertEquals(0, request.getPackCovers().length());
    }

    @Test
    void previewFragmentsRoundTrip() throws IOException {
        var data = new byte[50];
        for (var i = 0; i < data.length; i++) {
            data[i] = (byte) i;
        }

        var pieces = PresentationPageCodec.encodePreviewFragments(7, 2, data, 20);

        assertEquals(3, pieces.size());
        assertEquals(2, pieces.get(0).fragment().getSlot());
        assertEquals(20, pieces.get(1).fragment().getOffset());
        assertTrue(pieces.get(2).fragment().getFinalFragment());

        var decoded = PresentationPageCodec.decodePreviewFragments(pieces, 2);
        assertArrayEquals(data, decoded.orElseThrow());
    }

    @Test
    void unavailablePreviewIsEmpty() throws IOException {
        var fragment = PresentationPageCodec.unavailable(8, 1);
        var pieces = List.of(new PresentationPageCodec.PreviewPiece(fragment, new byte[0]));

        assertTrue(PresentationPageCodec.decodePreviewFragments(pieces, 1).isEmpty());
    }

    @Test
    void rejectsWrongSlotAndMissingTerminal() {
        var pieces = PresentationPageCodec.encodePreviewFragments(9, 0, new byte[32], 16);

        assertThrows(IOException.class, () -> PresentationPageCodec.decodePreviewFragments(pieces, 3));
        assertThrows(IOException.class, () -> PresentationPageCodec.decodePreviewFragments(
                pieces.subList(0, 1), 0));
    }
}
