package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.buffer.ArrayBuffer;
import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.natives.Blake3;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkTransferCodecTest {
    private static final String A = "0123456789abcdef".repeat(4);
    private static final String B = "1123456789abcdef".repeat(4);

    @Test
    void requestCarriesModelContainerAndChunkMetadata() {
        var chunk = new ChunkTransferCodec.ChunkMemberInfo(
                "geo/main", Hash256.parse(A), 128, 512, "zstd");

        var request = ChunkTransferCodec.encodeRequest(
                3, Hash256.parse(A), Hash256.parse(B), List.of(chunk));

        assertEquals(3, request.getDataTransferId());
        assertArrayEquals(Hash256.parse(A).bytes(), request.getModelId().array());
        assertArrayEquals(Hash256.parse(B).bytes(), request.getContainerId().array());
        assertEquals(1, request.getChunks().length());
        var member = request.getChunks().get(0);
        assertEquals("geo/main", member.getName().toString());
        assertEquals(128, member.getStoredSize());
        assertEquals(512, member.getDecodedSize());
        assertEquals("zstd", member.getEncoding().toString());
    }

    @Test
    void fragmentsReassembleAndVerifyHash() throws IOException {
        var data = new byte[70];
        for (var i = 0; i < data.length; i++) {
            data[i] = (byte) (i * 3);
        }
        var hash = new Hash256(Blake3.computeHash(ArrayBuffer.move(data)));

        var pieces = ChunkTransferCodec.encodeFragments(4, "geo/main", data, 25);

        assertEquals(3, pieces.size());
        assertEquals(0, pieces.get(0).fragment().getOffset());
        assertEquals(25, pieces.get(1).fragment().getOffset());
        assertEquals(50, pieces.get(2).fragment().getOffset());
        assertTrue(pieces.get(2).fragment().getFinalFragment());

        assertArrayEquals(data, ChunkTransferCodec.decodeFragments(pieces, "geo/main", hash));
    }

    @Test
    void rejectsGapsWrongNamesAndHashMismatch() {
        var data = new byte[40];
        var hash = new Hash256(Blake3.computeHash(ArrayBuffer.move(data)));
        var pieces = ChunkTransferCodec.encodeFragments(5, "geo/main", data, 16);

        assertThrows(IOException.class, () -> ChunkTransferCodec.decodeFragments(
                List.of(pieces.get(0), pieces.get(2)), "geo/main", hash));
        assertThrows(IOException.class, () -> ChunkTransferCodec.decodeFragments(
                pieces, "other/chunk", hash));
        assertThrows(IOException.class, () -> ChunkTransferCodec.decodeFragments(
                pieces, "geo/main", Hash256.parse(A)));
        assertThrows(IOException.class, () -> ChunkTransferCodec.decodeFragments(
                pieces.subList(0, 1), "geo/main", hash));
    }
}
