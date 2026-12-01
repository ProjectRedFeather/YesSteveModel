package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import com.elfmcys.ysm.proto.network.protocol.v0.SelectionV0;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Upstream-shaped Selection state sync: an entity, an intent id, and either the full selection
 * state or a packed list of molang arguments. This is the wire form of the newer Selection
 * protocol, kept separate from the older PlayerStateReport/Update encoder so both can be tested
 * against each other.
 */
public final class SelectionSyncCodec {
    private SelectionSyncCodec() {
    }

    /** Decoded payload of a {@code SelectionStateSync}. */
    public record Payload(Optional<SelectionV0.SelectionState> state, float[] arguments) {
        public Payload {
            state = state == null ? Optional.empty() : state;
            arguments = arguments == null ? new float[0] : arguments.clone();
        }

        public boolean isFullState() {
            return state.isPresent();
        }

        @Override
        public float[] arguments() {
            return arguments.clone();
        }
    }

    public static SelectionV0.SelectionStateSync encodeState(int entityId, long intentId,
                                                             SelectionV0.SelectionState state) {
        return SelectionV0.SelectionStateSync.newInstance()
                .setEntityId(entityId)
                .setIntentId(intentId)
                .setState(state);
    }

    public static SelectionV0.SelectionStateSync encodeArguments(int entityId, long intentId,
                                                                 float[] arguments) {
        var packed = SelectionV0.SyncArguments.newInstance();
        for (var value : arguments) {
            packed.addArguments(value);
        }
        return SelectionV0.SelectionStateSync.newInstance()
                .setEntityId(entityId)
                .setIntentId(intentId)
                .setSync(packed);
    }

    public static Payload decode(SelectionV0.SelectionStateSync sync) throws IOException {
        if (sync.getIntentId() == 0) {
            throw new IOException("Selection sync must carry a non-zero intent id");
        }
        if (sync.hasState()) {
            return new Payload(Optional.of(sync.getState()), new float[0]);
        }
        if (sync.hasSync()) {
            var packed = sync.getSync().getArguments();
            var values = new float[packed.length()];
            for (var i = 0; i < values.length; i++) {
                values[i] = packed.get(i);
            }
            return new Payload(Optional.empty(), values);
        }
        throw new IOException("Selection sync carries neither state nor arguments");
    }

    /** Builds a {@code SelectionDirective} for the client -> server selection flow. */
    public static SelectionV0.SelectionDirective encodeDirective(CommonV0.ModelReference model,
                                                                 String textureId) {
        return SelectionV0.SelectionDirective.newInstance()
                .setModel(model)
                .setTextureId(textureId);
    }

    /** Decodes a {@code SelectionChange}, which may clear the current selection. */
    public static Optional<SelectionV0.Selection> decodeChange(SelectionV0.SelectionChange change) {
        return change.hasSelection() ? Optional.of(change.getSelection()) : Optional.empty();
    }

    /** Builds a full {@code Selection} with its intent id and roaming names. */
    public static SelectionV0.Selection encodeSelection(int entityId, CommonV0.ModelReference model,
                                                        long intentId, List<String> roamingNames,
                                                        SelectionV0.SelectionState state) {
        var selection = SelectionV0.Selection.newInstance()
                .setEntityId(entityId)
                .setModel(model)
                .setIntentId(intentId)
                .setState(state);
        roamingNames.forEach(selection::addRoamingNames);
        return selection;
    }

    /** Builds a selection state out of texture, animation and roaming sections. */
    public static SelectionV0.SelectionState state(String textureId,
                                                   PlayerStateV0.AnimationState animation,
                                                   SelectionV0.SelectionRoamingState roaming) {
        var state = SelectionV0.SelectionState.newInstance().setTextureId(textureId);
        if (animation != null) {
            state.setAnimation(animation);
        }
        if (roaming != null) {
            state.setRoaming(roaming);
        }
        return state;
    }
}
