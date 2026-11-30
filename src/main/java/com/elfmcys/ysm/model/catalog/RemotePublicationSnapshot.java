package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelId;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable set of published models received from a session, mirroring upstream's
 * {@code RemotePublicationSnapshot}: ordered publications plus container/model id indexes.
 */
public record RemotePublicationSnapshot(List<PublicationEntry> entries) {
    public RemotePublicationSnapshot {
        entries = List.copyOf(entries);
        var seen = new java.util.HashSet<ModelId>();
        for (var entry : entries) {
            if (!seen.add(entry.identity().modelId())) {
                throw new IllegalArgumentException("Duplicate published model id: "
                        + entry.identity().modelId());
            }
        }
    }

    public static RemotePublicationSnapshot empty() {
        return new RemotePublicationSnapshot(List.of());
    }

    public Optional<PublicationEntry> byContainer(Hash256 containerId) {
        return entries.stream().filter(entry -> entry.containerId().equals(containerId)).findFirst();
    }

    public Optional<PublicationEntry> byModelId(ModelId modelId) {
        return entries.stream().filter(entry -> entry.identity().modelId().equals(modelId)).findFirst();
    }

    public Map<ModelId, PublicationEntry> byModelId() {
        var index = new LinkedHashMap<ModelId, PublicationEntry>();
        entries.forEach(entry -> index.put(entry.identity().modelId(), entry));
        return Map.copyOf(index);
    }

    public int size() {
        return entries.size();
    }
}
