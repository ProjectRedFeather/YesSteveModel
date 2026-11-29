package com.elfmcys.ysm.format.container;

import it.unimi.dsi.fastutil.objects.Object2ReferenceMaps;
import it.unimi.dsi.fastutil.shorts.Short2ReferenceMaps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The container binary layout (preamble, header, TLV properties, chunk table) did not change
 * between upstream's 0.1.x and this mod's 0.2.x, so those minor versions are readable. Anything
 * outside that range is still refused up front.
 */
class AssetContainerVersionTest {
    @Test
    void acceptsCurrentAndUpstreamMinorVersions() {
        assertTrue(view(AssetContainerConstant.CURRENT_MINOR_VER).isAcceptedVersion());
        assertTrue(view(AssetContainerConstant.MIN_READABLE_MINOR_VER).isAcceptedVersion());
    }

    @Test
    void rejectsUnknownMinorVersionsAndOtherVersionParts() {
        assertFalse(view(0).isAcceptedVersion(), "pre-upstream containers are not readable");
        assertFalse(view(AssetContainerConstant.CURRENT_MINOR_VER + 1).isAcceptedVersion(),
                "a newer container may have a different layout");
        assertFalse(new AssetContainerView(AssetContainerConstant.CURRENT_MINOR_VER,
                        AssetContainerConstant.CURRENT_PATCH_VER + 1,
                        AssetContainerConstant.CURRENT_QUALIFIER_VER, "mixel/character", 0, 0,
                        Short2ReferenceMaps.emptyMap(), Object2ReferenceMaps.emptyMap())
                .isAcceptedVersion());
        assertFalse(new AssetContainerView(AssetContainerConstant.CURRENT_MINOR_VER,
                        AssetContainerConstant.CURRENT_PATCH_VER, "stable", "mixel/character", 0, 0,
                        Short2ReferenceMaps.emptyMap(), Object2ReferenceMaps.emptyMap())
                .isAcceptedVersion());
    }

    private static AssetContainerView view(int minorVer) {
        return new AssetContainerView(minorVer, AssetContainerConstant.CURRENT_PATCH_VER,
                AssetContainerConstant.CURRENT_QUALIFIER_VER, "mixel/character", 0, 0,
                Short2ReferenceMaps.emptyMap(), Object2ReferenceMaps.emptyMap());
    }
}
