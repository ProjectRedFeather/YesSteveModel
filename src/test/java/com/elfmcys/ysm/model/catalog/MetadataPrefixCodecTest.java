package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.source.AccessPolicy;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetadataPrefixCodecTest {
    private static final String A = "0123456789abcdef".repeat(4);
    private static final String B = "1123456789abcdef".repeat(4);

    @Test
    void requestListsDistinctSortedContainers() {
        var snapshot = new RemotePublicationSnapshot(List.of(
                PublicationEntry.of(Hash256.parse(B), Hash256.parse(B), "p/b", AccessPolicy.PUBLIC),
                PublicationEntry.of(Hash256.parse(A), Hash256.parse(A), "p/a", AccessPolicy.PUBLIC),
                PublicationEntry.of(Hash256.parse("2123456789abcdef".repeat(4)), Hash256.parse(B),
                        "p/a2", AccessPolicy.PUBLIC)));

        var request = MetadataPrefixCodec.encodeRequest(5, snapshot);

        assertEquals(5, request.getDataTransferId());
        assertEquals(2, request.getContainerIds().length());
        assertArrayEquals(Hash256.parse(A).bytes(), request.getContainerIds().get(0).array());
        assertArrayEquals(Hash256.parse(B).bytes(), request.getContainerIds().get(1).array());
    }

    @Test
    void fragmentsRoundTripPayload() throws IOException {
        var container = Hash256.parse(A);
        var payload = new byte[100];
        for (var i = 0; i < payload.length; i++) {
            payload[i] = (byte) i;
        }

        var fragments = MetadataPrefixCodec.encodeFragments(7, container, payload, 30);

        assertEquals(4, fragments.size());
        assertEquals(30, fragments.get(0).getPayload().length());
        assertEquals(10, fragments.get(3).getPayload().length());
        assertTrue(fragments.get(3).getFinalFragment());
        for (var i = 0; i < 3; i++) {
            assertEquals(i, fragments.get(i).getSequence());
            assertTrue(!fragments.get(i).getFinalFragment());
        }

        assertArrayEquals(payload, MetadataPrefixCodec.decodeFragments(fragments, container));
    }

    @Test
    void emptyPayloadIsOneTerminalFragment() throws IOException {
        var container = Hash256.parse(A);
        var fragments = MetadataPrefixCodec.encodeFragments(8, container, new byte[0], 16);

        assertEquals(1, fragments.size());
        assertTrue(fragments.get(0).getFinalFragment());
        assertEquals(0, MetadataPrefixCodec.decodeFragments(fragments, container).length);
    }

    @Test
    void rejectsBrokenFragmentStreams() {
        var container = Hash256.parse(A);
        var fragments = MetadataPrefixCodec.encodeFragments(9, container, new byte[64], 16);

        assertThrows(IOException.class, () -> MetadataPrefixCodec.decodeFragments(List.of(), container));
        assertThrows(IOException.class, () -> MetadataPrefixCodec.decodeFragments(
                fragments.subList(0, 2), container));
        assertThrows(IOException.class, () -> MetadataPrefixCodec.decodeFragments(
                List.of(fragments.get(0), fragments.get(2)), container));
        assertThrows(IOException.class, () -> MetadataPrefixCodec.decodeFragments(
                fragments, Hash256.parse(B)));
    }
}
