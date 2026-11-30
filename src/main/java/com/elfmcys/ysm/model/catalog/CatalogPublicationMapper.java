package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.model.source.AccessPolicy;
import com.elfmcys.ysm.model.source.ModelOffer;
import com.elfmcys.ysm.proto.network.model.ModelCatalogProto;

/**
 * Maps the local catalog model onto upstream's {@code CatalogPublication} shape.
 *
 * <p>Upstream identifies a publication by a canonical string model id plus the hash of the
 * converted container. Locally that is {@code ModelDescriptor.modelHash} (source content) and
 * {@code ModelDescriptor.descriptorHash} (converted representation). Keeping the mapping in one
 * place avoids the two hash meanings being swapped when the wire format is migrated.</p>
 */
public final class CatalogPublicationMapper {
    private CatalogPublicationMapper() {
    }

    public static ModelCatalogProto.CatalogPublication toPublication(ModelOffer offer) {
        var descriptor = offer.descriptor();
        return toPublication(descriptor.modelHash(), descriptor.descriptorHash(),
                hierarchyPath(offer), offer.accessPolicy());
    }

    /** Primitive form, usable without a live {@code ModelFileView}. */
    public static ModelCatalogProto.CatalogPublication toPublication(
            Hash256 modelHash, Hash256 descriptorHash, String hierarchyPath, AccessPolicy policy) {
        return ModelCatalogProto.CatalogPublication.newInstance()
                .setModelId(ModelId.of(modelHash).toString())
                .setContainerId(descriptorHash.bytes())
                .setHierarchyPath(hierarchyPath)
                .setAccess(access(policy))
                .setRuntimeContentAllowed(false);
    }

    /** {@code <namespace>/<relative path>} as used by upstream's pack hierarchy. */
    public static String hierarchyPath(ModelOffer offer) {
        return offer.namespace() + "/" + offer.path().value();
    }

    public static ModelCatalogProto.CatalogAccess access(AccessPolicy policy) {
        return switch (policy) {
            case PUBLIC -> ModelCatalogProto.CatalogAccess.CATALOG_ACCESS_PUBLIC;
            case SESSION_AUTHORIZED -> ModelCatalogProto.CatalogAccess.CATALOG_ACCESS_AUTHORIZED;
            case LOCAL_ONLY -> ModelCatalogProto.CatalogAccess.CATALOG_ACCESS_UNSPECIFIED;
        };
    }

    /** Reverse of {@link #access}: local publication policy for a received publication. */
    public static AccessPolicy accessPolicy(ModelCatalogProto.CatalogAccess access) {
        return switch (access) {
            case CATALOG_ACCESS_PUBLIC -> AccessPolicy.PUBLIC;
            case CATALOG_ACCESS_AUTHORIZED -> AccessPolicy.SESSION_AUTHORIZED;
            default -> AccessPolicy.LOCAL_ONLY;
        };
    }

    /** Hash of the converted container, i.e. upstream {@code CatalogPublication.container_id}. */
    public static Hash256 containerId(ModelOffer offer) {
        return offer.descriptor().descriptorHash();
    }
}
