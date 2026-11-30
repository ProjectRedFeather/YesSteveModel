package com.elfmcys.ysm.model.domain;

import java.util.Objects;

/**
 * Exact identity of one model file representation, mirroring upstream's {@code ModelFileIdentity}:
 * the canonical string identity of the model plus the hash of the converted container that carries
 * its geometry, textures and behaviour.
 */
public record ModelFileIdentity(ModelId modelId, Hash256 containerId) {
    public ModelFileIdentity {
        Objects.requireNonNull(modelId, "modelId");
        Objects.requireNonNull(containerId, "containerId");
    }

    /** Identity of the converted representation of the given content hash. */
    public static ModelFileIdentity of(Hash256 modelHash, Hash256 containerId) {
        return new ModelFileIdentity(ModelId.of(modelHash), containerId);
    }
}
