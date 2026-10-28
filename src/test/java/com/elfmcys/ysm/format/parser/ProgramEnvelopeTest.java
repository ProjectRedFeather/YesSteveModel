package com.elfmcys.ysm.format.parser;

import com.elfmcys.ysm.client.model.internal.render.AnimationProtoMapper;
import com.elfmcys.ysm.format.parser.pojo.animation.AnimationFile;
import com.elfmcys.ysm.format.parser.pojo.animation.keyframe.InstructionKeyFrame;
import com.elfmcys.ysm.format.parser.pojo.animation.value.UnionValue;
import com.elfmcys.ysm.format.parser.pojo.controller.AnimationEntry;
import com.elfmcys.ysm.format.parser.pojo.controller.State;
import com.elfmcys.ysm.format.parser.pojo.controller.Transition;
import com.elfmcys.ysm.geckolib3.core.builder.LoopType;
import mixel.asset.model.data.AnimationControllerOuterClass;
import mixel.asset.model.data.AnimationOuterClass;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the {@code common.Program} envelope end to end.
 *
 * <p>The upstream schema replaced the local {@code MolangValue} union and the plain-string
 * controller fields with {@code ExpressionValue} and {@code Program} envelopes. These tests check
 * the exact envelope contents (statement joining included), and then feed the produced messages back
 * through the read side to prove the two halves agree on the same syntax.</p>
 */
class ProgramEnvelopeTest {
    @Test
    void animationUsesExpressionValueAndJoinsInstructionStatements() {
        var pojo = new com.elfmcys.ysm.format.parser.pojo.animation.Animation();
        pojo.animationName = "wave";
        pojo.animationLength = 1.5f;
        pojo.loop = LoopType.LOOP;
        pojo.blendWeight = UnionValue.of("math.sin(query.anim_time)");

        var instruction = new InstructionKeyFrame();
        instruction.startTick = 5;
        instruction.eventData = List.of("v.a = 1", "v.b = 2;");
        pojo.customInstructionKeyframes.add(instruction);

        var file = new AnimationFile();
        file.animations.add(pojo);

        var animation = AnimationBuilder.build(file).getAnimations().get(0);

        assertTrue(animation.getBlendWeight().hasProgram(), "blend_weight must carry a program");
        assertEquals("math.sin(query.anim_time)",
                animation.getBlendWeight().getProgram().getSource());
        assertEquals("v.a = 1;\nv.b = 2;\n",
                animation.getInstructionKeyframes().get(0).getPrograms().getSource(),
                "statements are joined with ';' and a newline, matching the native importer");

        // Read side: the joined envelope has to split back into the two statements.
        var runtime = AnimationProtoMapper.animation(animation);
        assertNotNull(runtime.blendWeight);
        assertEquals(1, runtime.customInstructionKeyframes.size());
        assertEquals(5f, runtime.customInstructionKeyframes.get(0).getStartTick());
        assertEquals(2, runtime.customInstructionKeyframes.get(0).getEventData().length);
    }

    @Test
    void controllerUsesProgramEnvelopesForHooksConditionsAndReferences() {
        var state = new State();
        state.onEntry = List.of("v.x = 1", "v.y = 2");
        state.onExit = List.of("v.z = 3");

        var reference = new AnimationEntry();
        reference.name = "idle";
        reference.condition = "";
        state.animations.add(reference);

        var transition = new Transition();
        transition.destStateName = "run";
        transition.condition = "query.life > 3";
        state.transitions.add(transition);

        var controller = new com.elfmcys.ysm.format.parser.pojo.controller.AnimationController();
        controller.states.put("default", state);

        var file = new com.elfmcys.ysm.format.parser.pojo.controller.AnimationControllerFile();
        file.animationControllers.put("main", controller);

        var builtFile = AnimationControllerBuilder.build(file);
        var built = builtFile.getControllers().get(0);
        var builtState = built.getStates().get(0);

        assertEquals("v.x = 1;\nv.y = 2;\n", builtState.getOnEntry().getSource());
        assertEquals("v.z = 3;\n", builtState.getOnExit().getSource());
        assertEquals("true", builtState.getAnimations().get(0).getCondition().getSource(),
                "a blank animation condition becomes the literal true");
        assertEquals("query.life > 3",
                builtState.getTransitions().get(0).getCondition().getSource());

        // Read side: hooks split back into individual statements, references stay non-null.
        var runtime = AnimationProtoMapper.controllerFile(builtFile);
        var runtimeState = runtime.animationControllers().get("main").states().values().iterator().next();
        assertEquals(2, runtimeState.onEntry().size());
        assertEquals(1, runtimeState.onExit().size());
        assertNotNull(runtimeState.animations().get(0).getValue());

        // Wire shape: State.on_entry = 4 (length delimited) and the nested Program.source = 3.
        var bytes = AnimationControllerOuterClass.State.newInstance()
                .setOnEntry(SourcePrograms.statements(List.of("v.x = 1"))).toByteArray();
        assertEquals(0x22, bytes[0] & 0xFF, "State.on_entry must stay field 4");
    }
}
