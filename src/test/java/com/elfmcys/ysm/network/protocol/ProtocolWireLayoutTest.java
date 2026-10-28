package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * Pins the protocol-v0 messages that are shared with upstream {@code ysm.network} to the upstream
 * field numbers.
 *
 * <p>Protocol v0 renames the upstream package and splits the former {@code model_session} into a
 * handshake, a catalog and an asset-transfer subsystem, but the messages below are carried over
 * unchanged. Encoding them by hand keeps a future edit from silently shifting a field number: a
 * peer that still speaks the upstream layout would otherwise misparse the message instead of
 * rejecting it.</p>
 */
class ProtocolWireLayoutTest {
    @Test
    void entityRefUsesUpstreamFieldNumbers() {
        var playerId = new byte[]{1, 2, 3};

        var bytes = CommonV0.EntityRef.newInstance()
                .setEntityId(7)
                .setPlayerId(playerId)
                .toByteArray();

        // EntityRef.entity_id = 1 (varint), EntityRef.player_id = 2 (optional bytes).
        assertArrayEquals(new byte[]{
                (byte) 0x08, (byte) 0x07,
                (byte) 0x12, (byte) 0x03, (byte) 0x01, (byte) 0x02, (byte) 0x03}, bytes);
    }

    @Test
    void modelReferenceUsesUpstreamOneofFieldNumbers() {
        var modelHash = new byte[]{9, 9};

        assertArrayEquals(new byte[]{(byte) 0x0A, (byte) 0x02, (byte) 0x09, (byte) 0x09},
                CommonV0.ModelReference.newInstance().setModelHash(modelHash).toByteArray());
        assertArrayEquals(new byte[]{(byte) 0x10, (byte) 0x01},
                CommonV0.ModelReference.newInstance().setBuiltinDefault(true).toByteArray());
    }
}
