package com.elfmcys.ysm.format.parser;

import com.elfmcys.ysm.format.parser.pojo.controller.AnimationController;
import com.elfmcys.ysm.format.parser.pojo.controller.AnimationControllerFile;
import com.elfmcys.ysm.format.parser.pojo.controller.State;
import mixel.asset.model.data.AnimationControllerOuterClass;


import java.util.Objects;

/**
 * Serializes Bedrock animation controllers into the upstream schema.
 *
 * <p>Mirrors upstream {@code AnimationControllerBuilder}: animation references carry a
 * {@code condition} program (blank conditions become the literal {@code true}), state transitions
 * and controller hooks carry {@code Program} envelopes, and the blend transition is an optional
 * message. The legacy {@code blend_via_shortest_path} flag has no field in the upstream schema and
 * is therefore not persisted.</p>
 */
public class AnimationControllerBuilder {
    private AnimationControllerBuilder() {
    }

    public static AnimationControllerOuterClass.AnimationControllerFile build(AnimationControllerFile pojo) {
        var result = AnimationControllerOuterClass.AnimationControllerFile.newInstance();
        for (var entry : pojo.animationControllers.entrySet()) {
            result.addControllers(toProto(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    private static AnimationControllerOuterClass.AnimationController toProto(
            String name, AnimationController src) {
        var dst = AnimationControllerOuterClass.AnimationController.newInstance()
                .setName(name)
                .setDefaultState(Objects.requireNonNullElse(src.initialState, "default"));
        for (var state : src.states.entrySet()) {
            dst.addStates(toProto(state.getKey(), state.getValue()));
        }
        return dst;
    }

    private static AnimationControllerOuterClass.State toProto(
            String name, State src) {
        var dst = AnimationControllerOuterClass.State.newInstance()
                .setName(name);
        for (var animation : src.animations) {
            var condition = Objects.requireNonNullElse(animation.condition, "");
            dst.addAnimations(AnimationControllerOuterClass.AnimationReference.newInstance()
                    .setName(Objects.requireNonNullElse(animation.name, ""))
                    .setCondition(SourcePrograms.of(condition.isBlank() ? "true" : condition)));
        }
        for (var transition : src.transitions) {
            dst.addTransitions(AnimationControllerOuterClass.Transition.newInstance()
                    .setDst(transition.destStateName)
                    .setCondition(SourcePrograms.of(transition.condition)));
        }
        if (!src.onEntry.isEmpty()) {
            dst.setOnEntry(SourcePrograms.statements(src.onEntry));
        }
        if (!src.onExit.isEmpty()) {
            dst.setOnExit(SourcePrograms.statements(src.onExit));
        }
        for (var sound : src.soundEffects) {
            dst.addSoundEffects(sound.effect);
        }
        if (src.blendTransition != null) {
            var blend = AnimationControllerOuterClass.BlendTransition.newInstance();
            if (src.blendTransition.linearLength != null) {
                blend.setLinearLength(src.blendTransition.linearLength);
            } else {
                for (var point : src.blendTransition.points.entrySet()) {
                    blend.addPoints(AnimationControllerOuterClass.BlendPoint.newInstance()
                            .setKey(point.getKey())
                            .setValue(point.getValue()));
                }
            }
            dst.setBlendTransition(blend);
        }
        return dst;
    }
}
