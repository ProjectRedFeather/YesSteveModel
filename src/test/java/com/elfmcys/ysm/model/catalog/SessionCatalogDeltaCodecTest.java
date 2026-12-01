package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.model.source.AccessPolicy;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionCatalogDeltaCodecTest {
    private static final String A = "0123456789abcdef".repeat(4);
    private static final String B = "1123456789abcdef".repeat(4);
    private static final String C = "2123456789abcdef".repeat(4);

    private static PublicationEntry entry(String modelHex, String containerHex) {
        return PublicationEntry.of(Hash256.parse(modelHex), Hash256.parse(containerHex),
                "pack/model", AccessPolicy.PUBLIC);
    }

    private static RemotePublicationSnapshot snapshot(PublicationEntry... entries) {
        return new RemotePublicationSnapshot(List.of(entries));
    }

    @Test
    void addOnlyDeltaUpsertsNewModels() throws IOException {
        var previous = snapshot(entry(A, B));
        var current = snapshot(entry(A, B), entry(C, B));

        var fragment = SessionCatalogDeltaCodec.encodeDeltaFragment(9, previous, current);

        assertEquals(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_ADD,
                fragment.getCatalog().getOpType());
        assertEquals(1, fragment.getCatalog().getEntries().length());
        assertEquals(ModelId.of(Hash256.parse(C)).toString(),
                fragment.getCatalog().getEntries().get(0).getModelId().toString());

        var applied = SessionCatalogDeltaCodec.applyDelta(previous, fragment);
        assertEquals(2, applied.size());
        assertTrue(applied.byModelId(ModelId.of(Hash256.parse(C))).isPresent());
    }

    @Test
    void removeOnlyDeltaDropsModels() throws IOException {
        var previous = snapshot(entry(A, B), entry(C, B));
        var current = snapshot(entry(A, B));

        var fragment = SessionCatalogDeltaCodec.encodeDeltaFragment(10, previous, current);

        assertEquals(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_REMOVE,
                fragment.getCatalog().getOpType());
        assertEquals(ModelId.of(Hash256.parse(C)).toString(),
                fragment.getCatalog().getModelIds().get(0).toString());

        var applied = SessionCatalogDeltaCodec.applyDelta(previous, fragment);
        assertEquals(1, applied.size());
        assertTrue(applied.byModelId(ModelId.of(Hash256.parse(C))).isEmpty());
    }

    @Test
    void mixedDeltaFallsBackToFullSnapshot() throws IOException {
        var previous = snapshot(entry(A, B), entry(C, B));
        var current = snapshot(entry(A, C), entry(B, B));

        var fragment = SessionCatalogDeltaCodec.encodeDeltaFragment(11, previous, current);

        assertEquals(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL,
                fragment.getCatalog().getOpType());

        var applied = SessionCatalogDeltaCodec.applyDelta(previous, fragment);
        assertEquals(current.byModelId(), applied.byModelId());
    }

    @Test
    void emptyPreviousUsesFullOperation() {
        var fragment = SessionCatalogDeltaCodec.encodeDeltaFragment(
                12, RemotePublicationSnapshot.empty(), snapshot(entry(A, B)));

        assertEquals(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL,
                fragment.getCatalog().getOpType());
    }

    @Test
    void removingAnUnknownModelIsRejected() {
        var previous = snapshot(entry(A, B));
        var removedId = ModelId.of(Hash256.parse(C)).toString();
        var removal = ModelSessionProto.SessionDeltaFragment.newInstance()
                .setFinalFragment(true)
                .setCatalog(ModelSessionProto.CatalogCollectionOperation.newInstance()
                        .setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_REMOVE)
                        .addModelIds(removedId));

        assertThrows(IOException.class, () -> SessionCatalogDeltaCodec.applyDelta(previous, removal));
    }
}
