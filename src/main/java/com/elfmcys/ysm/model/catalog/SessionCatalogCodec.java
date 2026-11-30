package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelFileIdentity;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.proto.network.model.ModelCatalogProto;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;

import java.io.IOException;
import java.util.ArrayList;

/**
 * Encodes and decodes upstream-shaped catalog publications ({@code SessionFullFragment} with a
 * {@code CatalogCollectionOperation}), keeping the string model id and the converted container id
 * in the same fields upstream uses.
 */
public final class SessionCatalogCodec {
    private SessionCatalogCodec() {
    }

    /** Packs a complete publication set as one terminal full fragment. */
    public static ModelSessionProto.SessionFullFragment encodeFullFragment(
            long transferId, RemotePublicationSnapshot snapshot) {
        var operation = ModelSessionProto.CatalogCollectionOperation.newInstance()
                .setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL);
        for (var entry : snapshot.entries()) {
            operation.addEntries(toProto(entry));
        }
        return ModelSessionProto.SessionFullFragment.newInstance()
                .setTransferId(transferId)
                .setSequence(0)
                .setFinalFragment(true)
                .setCatalog(operation);
    }

    /** Decodes a terminal full fragment, validating the operation type and model identities. */
    public static RemotePublicationSnapshot decodeFullFragment(
            ModelSessionProto.SessionFullFragment fragment) throws IOException {
        if (!fragment.getFinalFragment()) {
            throw new IOException("Full catalog fragment must be terminal");
        }
        if (!fragment.hasCatalog()) {
            throw new IOException("Full catalog fragment carries no catalog operation");
        }
        var operation = fragment.getCatalog();
        if (operation.getOpType() != ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL) {
            throw new IOException("Unexpected catalog operation type: " + operation.getOpType());
        }
        var entries = new ArrayList<PublicationEntry>(operation.getEntries().length());
        for (var publication : operation.getEntries()) {
            entries.add(fromProto(publication));
        }
        return new RemotePublicationSnapshot(entries);
    }

    private static ModelCatalogProto.CatalogPublication toProto(PublicationEntry entry) {
        return ModelCatalogProto.CatalogPublication.newInstance()
                .setModelId(entry.identity().modelId().toString())
                .setContainerId(entry.containerId().bytes())
                .setHierarchyPath(entry.hierarchyPath())
                .setAccess(CatalogPublicationMapper.access(entry.access()))
                .setRuntimeContentAllowed(false);
    }

    private static PublicationEntry fromProto(ModelCatalogProto.CatalogPublication publication)
            throws IOException {
        var rawId = publication.getContainerId();
        if (rawId.length() != Hash256.SIZE) {
            throw new IOException("Catalog container id must be " + Hash256.SIZE + " bytes");
        }
        try {
            var modelId = ModelId.parse(publication.getModelId().toString());
            var containerId = new Hash256(rawId.array(), 0, rawId.length());
            return new PublicationEntry(new ModelFileIdentity(modelId, containerId),
                    publication.getHierarchyPath().toString(),
                    CatalogPublicationMapper.accessPolicy(publication.getAccess()));
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid catalog model id: " + publication.getModelId(), invalid);
        }
    }
}
