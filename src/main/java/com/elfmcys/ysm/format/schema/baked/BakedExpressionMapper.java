package com.elfmcys.ysm.format.schema.baked;

import com.elfmcys.ysm.proto.baked.asset.BakedAnimationProto;
import mixel.asset.model.data.AnimationOuterClass;

/**
 * Maps between the inline {@code ExpressionValue} used by the current animation schema and the
 * upstream {@code BakedExpressionValue} ({@code num} literal or {@code program_id} reference into a
 * {@link BakedProgramTable}).
 */
public final class BakedExpressionMapper {
    private BakedExpressionMapper() {
    }

    public static BakedAnimationProto.BakedExpressionValue toBaked(
            AnimationOuterClass.ExpressionValue value, BakedProgramTable table) {
        if (value.hasNum()) {
            return BakedAnimationProto.BakedExpressionValue.newInstance().setNum(value.getNum());
        }
        if (value.hasProgram()) {
            return BakedAnimationProto.BakedExpressionValue.newInstance()
                    .setProgramId(table.idOf(value.getProgram()));
        }
        return BakedAnimationProto.BakedExpressionValue.newInstance().setNum(0);
    }

    public static AnimationOuterClass.ExpressionValue fromBaked(
            BakedAnimationProto.BakedExpressionValue value, BakedProgramTable table) {
        if (value.hasNum()) {
            return AnimationOuterClass.ExpressionValue.newInstance().setNum(value.getNum());
        }
        if (value.hasProgramId()) {
            return AnimationOuterClass.ExpressionValue.newInstance()
                    .setProgram(table.program(value.getProgramId()));
        }
        return AnimationOuterClass.ExpressionValue.newInstance().setNum(0);
    }

    /** Maps an instruction keyframe to its {@code program_id} + {@code start_tick} form. */
    public static BakedAnimationProto.BakedInstructionKeyFrame toBakedInstruction(
            AnimationOuterClass.InstructionKeyFrame frame, BakedProgramTable table) {
        return BakedAnimationProto.BakedInstructionKeyFrame.newInstance()
                .setProgramId(table.idOf(frame.getPrograms()))
                .setStartTick(frame.getStartTick());
    }
}
