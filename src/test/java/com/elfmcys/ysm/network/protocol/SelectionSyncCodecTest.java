package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import com.elfmcys.ysm.proto.network.protocol.v0.SelectionV0;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SelectionSyncCodecTest {
    private static final String HEX = "0123456789abcdef".repeat(4);

    @Test
    void statePayloadRoundTrips() throws IOException {
        var state = SelectionSyncCodec.state("texture/main",
                PlayerStateV0.AnimationState.newInstance().setAnimationId("idle"),
                SelectionV0.SelectionRoamingState.newInstance().addIds(3).addValues(1.5f));

        var decoded = SelectionSyncCodec.decode(
                SelectionSyncCodec.encodeState(7, 99, state));

        assertTrue(decoded.isFullState());
        assertEquals("texture/main", decoded.state().orElseThrow().getTextureId().toString());
        assertEquals("idle", decoded.state().orElseThrow().getAnimation().getAnimationId().toString());
        assertEquals(3, decoded.state().orElseThrow().getRoaming().getIds().get(0));
        assertEquals(1.5f, decoded.state().orElseThrow().getRoaming().getValues().get(0), 1e-6);
        assertEquals(0, decoded.arguments().length);
    }

    @Test
    void argumentPayloadRoundTrips() throws IOException {
        var decoded = SelectionSyncCodec.decode(
                SelectionSyncCodec.encodeArguments(8, 100, new float[]{1f, 2.5f, -3f}));

        assertTrue(!decoded.isFullState());
        assertArrayEquals(new float[]{1f, 2.5f, -3f}, decoded.arguments());
    }

    @Test
    void rejectsZeroIntentAndEmptyPayload() {
        var emptyState = SelectionV0.SelectionState.newInstance();
        try {
            SelectionSyncCodec.decode(SelectionSyncCodec.encodeState(1, 0, emptyState));
            org.junit.jupiter.api.Assertions.fail("expected an IOException for zero intent id");
        } catch (IOException expected) {
            // expected
        }

        var emptySync = SelectionV0.SelectionStateSync.newInstance().setEntityId(1).setIntentId(5);
        try {
            SelectionSyncCodec.decode(emptySync);
            org.junit.jupiter.api.Assertions.fail("expected an IOException for an empty payload");
        } catch (IOException expected) {
            // expected
        }
    }

    @Test
    void selectionCarriesStringModelIdentity() {
        var reference = CommonV0.ModelReference.newInstance();
        ModelReferenceCodec.write(reference, Hash256.parse(HEX), null);

        var selection = SelectionSyncCodec.encodeSelection(4, reference, 12,
                List.of("walk", "run"), SelectionV0.SelectionState.newInstance());
        var decoded = SelectionSyncCodec.decodeChange(
                SelectionV0.SelectionChange.newInstance().setSelection(selection)).orElseThrow();

        assertEquals(12, decoded.getIntentId());
        assertEquals(2, decoded.getRoamingNames().length());
        assertEquals(Hash256.parse(HEX), ModelReferenceCodec.read(decoded.getModel()));
        assertTrue(SelectionSyncCodec.decodeChange(SelectionV0.SelectionChange.newInstance()).isEmpty());
    }

    @Test
    void directiveCarriesModelAndTexture() {
        var reference = CommonV0.ModelReference.newInstance().setBuiltinDefault(true);
        var directive = SelectionSyncCodec.encodeDirective(reference, "texture/alt");

        assertEquals("texture/alt", directive.getTextureId().toString());
        assertTrue(directive.getModel().getBuiltinDefault());
    }
}
