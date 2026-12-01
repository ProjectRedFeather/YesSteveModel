package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelFileIdentity;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.model.source.AccessPolicy;
import com.elfmcys.ysm.proto.network.model.ModelCatalogProto;
import com.elfmcys.ysm.proto.network.model.ModelSessionProto;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Upstream-shaped catalog deltas: encodes the difference between two publication snapshots as a
 * {@code SessionDeltaFragment}, and applies such a fragment to a previous snapshot.
 *
 * <p>ADD upserts by canonical model id (path, container and access may change), REMOVE deletes by
 * model id and fails when the id is absent, CLEAR empties the snapshot, FULL replaces it.</p>
 */
public final class SessionCatalogDeltaCodec {
    private SessionCatalogDeltaCodec() {
    }

    /** Computes the delta that turns {@code previous} into {@code current}. */
    public static ModelSessionProto.SessionDeltaFragment encodeDeltaFragment(
            long transferId, RemotePublicationSnapshot previous, RemotePublicationSnapshot current) {
        var operation = ModelSessionProto.CatalogCollectionOperation.newInstance();
        if (previous.size() == 0) {
            operation.setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL);
            current.entries().forEach(entry -> operation.addEntries(toProto(entry)));
        } else {
            var before = previous.byModelId();
            var after = current.byModelId();
            var additions = new ArrayList<ModelCatalogProto.CatalogPublication>();
            for (var entry : current.entries()) {
                var id = entry.identity().modelId();
                if (!before.containsKey(id) || !before.get(id).equals(entry)) {
                    additions.add(toProto(entry));
                }
            }
            var removals = new ArrayList<String>();
            for (var id : before.keySet()) {
                if (!after.containsKey(id)) {
                    removals.add(id.toString());
                }
            }
            if (!additions.isEmpty() && !removals.isEmpty()) {
                // 一个 CatalogCollectionOperation 只有一个 op_type，混合增量降级为 FULL，
                // 与上游把增删拆成多个片段的做法等价，但不丢信息。
                operation.setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL);
                current.entries().forEach(entry -> operation.addEntries(toProto(entry)));
            } else if (!additions.isEmpty()) {
                operation.setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_ADD);
                additions.forEach(operation::addEntries);
            } else if (!removals.isEmpty()) {
                operation.setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_REMOVE);
                removals.forEach(operation::addModelIds);
            } else {
                operation.setOpType(ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_CLEAR);
            }
        }
        return ModelSessionProto.SessionDeltaFragment.newInstance()
                .setTransferId(transferId)
                .setSequence(0)
                .setFinalFragment(true)
                .setCatalog(operation);
    }

    /** Applies a delta fragment, returning the resulting snapshot. */
    public static RemotePublicationSnapshot applyDelta(RemotePublicationSnapshot previous,
                                                       ModelSessionProto.SessionDeltaFragment fragment)
            throws IOException {
        if (!fragment.getFinalFragment()) {
            throw new IOException("Delta fragment must be terminal");
        }
        if (!fragment.hasCatalog()) {
            throw new IOException("Delta fragment carries no catalog operation");
        }
        var operation = fragment.getCatalog();
        var type = operation.getOpType();
        if (type == ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_CLEAR) {
            return RemotePublicationSnapshot.empty();
        }
        if (type == ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_FULL) {
            var entries = new ArrayList<PublicationEntry>(operation.getEntries().length());
            for (var publication : operation.getEntries()) {
                entries.add(fromProto(publication));
            }
            return new RemotePublicationSnapshot(entries);
        }

        var updated = new LinkedHashMap<ModelId, PublicationEntry>(previous.byModelId());
        if (type == ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_ADD) {
            for (var publication : operation.getEntries()) {
                var entry = fromProto(publication);
                updated.put(entry.identity().modelId(), entry);
            }
        } else if (type == ModelSessionProto.CollectionOperationType.COLLECTION_OPERATION_TYPE_REMOVE) {
            for (var idText : operation.getModelIds()) {
                var id = ModelId.parse(idText.toString());
                if (updated.remove(id) == null) {
                    throw new IOException("Delta removes a model that is not published: " + id);
                }
            }
        } else {
            throw new IOException("Unexpected catalog operation type: " + type);
        }
        return new RemotePublicationSnapshot(List.copyOf(updated.values()));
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
