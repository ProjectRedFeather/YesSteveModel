package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelFileIdentity;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.model.source.AccessPolicy;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionCatalogCodecTest {
    private static final String HEX_A = "0123456789abcdef".repeat(4);
    private static final String HEX_B = "1123456789abcdef".repeat(4);
    private static final String HEX_C = "2123456789abcdef".repeat(4);

    @Test
    void fullFragmentRoundTripsIdentitiesPathsAndAccess() throws IOException {
        var snapshot = new RemotePublicationSnapshot(List.of(
                PublicationEntry.of(Hash256.parse(HEX_A), Hash256.parse(HEX_B),
                        "wine_fox/momo_14", AccessPolicy.PUBLIC),
                new PublicationEntry(new ModelFileIdentity(ModelId.parse("wine_fox/momo_14"),
                                Hash256.parse(HEX_C)),
                        "wine_fox/momo_14", AccessPolicy.SESSION_AUTHORIZED)));

        var fragment = SessionCatalogCodec.encodeFullFragment(42, snapshot);
        assertEquals(42, fragment.getTransferId());
        assertTrue(fragment.getFinalFragment());
        assertEquals(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL,
                fragment.getCatalog().getOpType());
        assertEquals(2, fragment.getCatalog().getEntries().length());

        var decoded = SessionCatalogCodec.decodeFullFragment(fragment);

        assertEquals(2, decoded.size());
        var first = decoded.entries().get(0);
        assertEquals(ModelId.of(Hash256.parse(HEX_A)), first.identity().modelId());
        assertEquals(Hash256.parse(HEX_B), first.containerId());
        assertEquals("wine_fox/momo_14", first.hierarchyPath());
        assertEquals(AccessPolicy.PUBLIC, first.access());

        var named = decoded.byModelId(ModelId.parse("wine_fox/momo_14")).orElseThrow();
        assertEquals("wine_fox/momo_14", named.identity().modelId().family().orElseThrow());
        assertEquals(AccessPolicy.SESSION_AUTHORIZED, named.access());
        assertEquals(Hash256.parse(HEX_C), named.containerId());
        assertTrue(decoded.byContainer(Hash256.parse(HEX_B)).isPresent());
    }

    @Test
    void rejectsNonTerminalOrMalformedFragments() {
        var valid = SessionCatalogCodec.encodeFullFragment(7, RemotePublicationSnapshot.empty());

        var nonTerminal = ModelSessionProto.SessionFullFragment.newInstance()
                .setFinalFragment(false).setCatalog(valid.getCatalog());
        assertThrows(IOException.class, () -> SessionCatalogCodec.decodeFullFragment(nonTerminal));

        var noCatalog = ModelSessionProto.SessionFullFragment.newInstance().setFinalFragment(true);
        assertThrows(IOException.class, () -> SessionCatalogCodec.decodeFullFragment(noCatalog));

        var wrongOperation = ModelSessionProto.SessionFullFragment.newInstance()
                .setFinalFragment(true)
                .setCatalog(ModelSessionProto.CatalogCollectionOperation.newInstance()
                        .setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_REMOVE));
        assertThrows(IOException.class, () -> SessionCatalogCodec.decodeFullFragment(wrongOperation));
    }
}
