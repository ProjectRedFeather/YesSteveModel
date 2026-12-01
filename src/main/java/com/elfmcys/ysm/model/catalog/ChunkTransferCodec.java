package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.natives.Blake3;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Upstream-shaped model chunk transfer: a request naming the chunks of one converted container,
 * and the raw chunk stream split into offset-carrying fragments (payload rides outside the proto,
 * exactly like upstream's range packets).
 */
public final class ChunkTransferCodec {
    private ChunkTransferCodec() {
    }

    /** A chunk fragment plus the bytes it covers, mirroring upstream's header+raw layout. */
    public record ChunkPiece(ModelSessionProto.ChunkFragment fragment, byte[] data) {
        public ChunkPiece {
            data = data.clone();
        }

        @Override
        public byte[] data() {
            return data.clone();
        }
    }

    public static ModelSessionProto.ModelChunkRequest encodeRequest(
            long transferId, Hash256 modelHash, Hash256 containerId, List<ChunkMemberInfo> chunks) {
        var request = ModelSessionProto.ModelChunkRequest.newInstance()
                .setDataTransferId(transferId)
                .setModelId(modelHash.bytes())
                .setContainerId(containerId.bytes());
        for (var chunk : chunks) {
            request.addChunks(ModelSessionProto.ChunkMember.newInstance()
                    .setName(chunk.name())
                    .setExpectedHash(chunk.expectedHash().bytes())
                    .setStoredSize(chunk.storedSize())
                    .setDecodedSize(chunk.decodedSize())
                    .setEncoding(chunk.encoding()));
        }
        return request;
    }

    /** Metadata needed to ask for one chunk. */
    public record ChunkMemberInfo(String name, Hash256 expectedHash, long storedSize,
                                  long decodedSize, String encoding) {
        public ChunkMemberInfo {
            if (name.isBlank()) {
                throw new IllegalArgumentException("Chunk name must not be blank");
            }
        }
    }

    public static List<ChunkPiece> encodeFragments(long transferId, String name,
                                                   byte[] data, int fragmentSize) {
        if (fragmentSize <= 0) {
            throw new IllegalArgumentException("fragmentSize must be positive");
        }
        var pieces = new ArrayList<ChunkPiece>();
        if (data.length == 0) {
            pieces.add(new ChunkPiece(ModelSessionProto.ChunkFragment.newInstance()
                    .setDataTransferId(transferId).setName(name).setOffset(0).setFinalFragment(true),
                    new byte[0]));
            return pieces;
        }
        for (var offset = 0; offset < data.length; offset += fragmentSize) {
            var length = Math.min(fragmentSize, data.length - offset);
            var last = offset + length >= data.length;
            var fragment = ModelSessionProto.ChunkFragment.newInstance()
                    .setDataTransferId(transferId)
                    .setName(name)
                    .setOffset(offset)
                    .setFinalFragment(last);
            pieces.add(new ChunkPiece(fragment, Arrays.copyOfRange(data, offset, offset + length)));
        }
        return pieces;
    }

    /** Reassembles a chunk and verifies its content hash. */
    public static byte[] decodeFragments(List<ChunkPiece> pieces, String expectedName,
                                         Hash256 expectedHash) throws IOException {
        if (pieces.isEmpty()) {
            throw new IOException("No chunk fragments");
        }
        var ordered = pieces.stream()
                .sorted((left, right) -> Long.compare(left.fragment().getOffset(), right.fragment().getOffset()))
                .toList();
        long nextOffset = 0;
        for (var piece : ordered) {
            if (!piece.fragment().getName().toString().equals(expectedName)) {
                throw new IOException("Chunk fragment is for a different chunk: " + piece.fragment().getName());
            }
            if (piece.fragment().getOffset() != nextOffset) {
                throw new IOException("Chunk fragments are not contiguous");
            }
            nextOffset += piece.data().length;
        }
        var last = ordered.get(ordered.size() - 1);
        if (!last.fragment().getFinalFragment()) {
            throw new IOException("Chunk stream has no terminal fragment");
        }
        var result = new byte[(int) nextOffset];
        for (var piece : ordered) {
            System.arraycopy(piece.data(), 0, result, (int) piece.fragment().getOffset(), piece.data().length);
        }
        if (!Arrays.equals(Blake3.computeHash(com.elfmcys.ysm.buffer.ArrayBuffer.move(result)),
                expectedHash.bytes())) {
            throw new IOException("Chunk content hash mismatch");
        }
        return result;
    }
}
