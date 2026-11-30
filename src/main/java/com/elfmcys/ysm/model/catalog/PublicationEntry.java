package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelFileIdentity;
import com.elfmcys.ysm.model.source.AccessPolicy;

import java.util.Objects;

/**
 * One published model as carried by upstream's catalog operations: the canonical model identity
 * and its converted container, the pack hierarchy path, and the publication access policy.
 *
 * <p>Unlike {@code ModelOffer}, this carries no live {@code ModelFileView}: upstream resolves the
 * converted container's metadata later (metadata prefix / chunk requests), so the publication only
 * needs identity and access.</p>
 */
public record PublicationEntry(ModelFileIdentity identity, String hierarchyPath, AccessPolicy access) {
    public PublicationEntry {
        Objects.requireNonNull(identity, "identity");
        hierarchyPath = Objects.requireNonNull(hierarchyPath, "hierarchyPath").strip();
        Objects.requireNonNull(access, "access");
    }

    public static PublicationEntry of(Hash256 modelHash, Hash256 containerId,
                                      String hierarchyPath, AccessPolicy access) {
        return new PublicationEntry(ModelFileIdentity.of(modelHash, containerId), hierarchyPath, access);
    }

    public Hash256 containerId() {
        return identity.containerId();
    }
}
