package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import com.elfmcys.ysm.proto.network.protocol.v0.ControlV0;
import com.elfmcys.ysm.proto.network.protocol.v0.HandshakeV0;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the messages that protocol v0 shares with upstream {@code ysm.network} to the upstream field
 * numbers.
 *
 * <p>Protocol v0 renames the upstream package and splits the former {@code model_session} into a
 * handshake, a catalog and an asset-transfer subsystem, but the messages below are carried over
 * unchanged. Encoding them by hand keeps a future edit from silently shifting a field number: a peer
 * that still speaks the upstream layout would otherwise misparse the message instead of rejecting
 * it.</p>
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
        // model_id = 1 is now a string: "hash:<64 hex>" (or a named identity).
        assertArrayEquals(new byte[]{(byte) 0x0A, (byte) 0x06, (byte) 0x68, (byte) 0x61, (byte) 0x73,
                        (byte) 0x68, (byte) 0x3A, (byte) 0x78},
                CommonV0.ModelReference.newInstance().setModelId("hash:x").toByteArray());
        assertArrayEquals(new byte[]{(byte) 0x10, (byte) 0x01},
                CommonV0.ModelReference.newInstance().setBuiltinDefault(true).toByteArray());
    }

    @Test
    void selectModelRequestUsesTheFlatUpstreamSelectionOneof() {
        // Upstream network/model_session.proto: oneof selection { model_id = 1; intrinsic_default = 2; }
        // plus texture_id = 3.
        assertArrayEquals(new byte[]{(byte) 0x0A, (byte) 0x02, (byte) 0x07, (byte) 0x07},
                ControlV0.SelectModelRequest.newInstance()
                        .setModelId(new byte[]{7, 7}).toByteArray());
        assertArrayEquals(new byte[]{(byte) 0x10, (byte) 0x01},
                ControlV0.SelectModelRequest.newInstance()
                        .setIntrinsicDefault(true).toByteArray());
        assertArrayEquals(new byte[]{(byte) 0x1A, (byte) 0x02, (byte) 0x68, (byte) 0x69},
                ControlV0.SelectModelRequest.newInstance().setTextureId("hi").toByteArray());
    }

    @Test
    void playerStateReportKeepsUpstreamTagsAndParksLocalSequence() {
        var report = PlayerStateV0.PlayerStateReport.newInstance()
                .setSubject(CommonV0.EntityRef.newInstance().setEntityId(1))
                .setMode(CommonV0.StateWriteMode.STATE_WRITE_MODE_FULL)
                .setGameplay(PlayerStateV0.GameplayState.newInstance().setFlying(true))
                .setSequence(42)
                .toByteArray();

        assertEquals(List.of(1, 2, 3, 15), sorted(fieldNumbers(report)),
                "subject/mode/gameplay keep the upstream numbers and sequence stays at 15");
    }

    @Test
    void playerStateUpdateKeepsUpstreamTagsAndParksLocalRevision() {
        var update = PlayerStateV0.PlayerStateUpdate.newInstance()
                .setSubject(CommonV0.EntityRef.newInstance().setEntityId(1))
                .setMode(CommonV0.StateWriteMode.STATE_WRITE_MODE_DELTA)
                .setModel(PlayerStateV0.ModelSelectionState.newInstance())
                .setRevision(9)
                .toByteArray();

        assertEquals(List.of(1, 2, 3, 15), sorted(fieldNumbers(update)),
                "subject/mode/model keep the upstream numbers and revision stays at 15");
    }

    @Test
    void snapshotMessagesKeepUpstreamHashListNumber() {
        var hash = new byte[]{1, 1};

        var starred = ControlV0.StarredModelsSnapshot.newInstance()
                .addModelHashes(hash)
                .setRevision(3)
                .toByteArray();
        assertEquals(List.of(1, 15), sorted(fieldNumbers(starred)),
                "model_hashes must stay field 1 and the local revision must sit at 15");

        var authorized = ControlV0.AuthorizedModelsSnapshot.newInstance()
                .addModelHashes(hash)
                .setRevision(4)
                .toByteArray();
        assertEquals(List.of(1, 15), sorted(fieldNumbers(authorized)),
                "the local-only snapshot follows the same layout");
    }

    @Test
    void serverHelloKeepsUpstreamSyncRoamingField() {
        var hello = HandshakeV0.ServerHello.newInstance()
                .setProtocolVersion(ProtocolVersion.CURRENT)
                .setSyncRoaming(true)
                .toByteArray();

        assertEquals(List.of(1, 2), sorted(fieldNumbers(hello)),
                "protocol_version = 1 and sync_roaming = 2 match upstream's ServerHello");
    }

    private static List<Integer> sorted(List<Integer> fields) {
        return fields.stream().sorted().toList();
    }

    /** Walks the encoded message and returns the field numbers in wire order. */
    private static List<Integer> fieldNumbers(byte[] encoded) {
        var fields = new ArrayList<Integer>();
        var index = new int[]{0};
        while (index[0] < encoded.length) {
            var tag = readVarint(encoded, index);
            var field = (int) (tag >>> 3);
            var wireType = (int) (tag & 7);
            fields.add(field);
            switch (wireType) {
                case 0 -> readVarint(encoded, index);
                case 1 -> index[0] += 8;
                case 2 -> {
                    var length = (int) readVarint(encoded, index);
                    index[0] += length;
                }
                case 5 -> index[0] += 4;
                default -> throw new IllegalStateException("Unsupported wire type: " + wireType);
            }
        }
        return fields;
    }

    private static long readVarint(byte[] encoded, int[] index) {
        long value = 0;
        var shift = 0;
        byte current;
        do {
            current = encoded[index[0]++];
            value |= (long) (current & 0x7F) << shift;
            shift += 7;
        } while ((current & 0x80) != 0);
        return value;
    }
}
