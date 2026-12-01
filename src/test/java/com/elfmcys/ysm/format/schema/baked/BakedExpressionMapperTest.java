package com.elfmcys.ysm.format.schema.baked;

import com.elfmcys.ysm.format.parser.SourcePrograms;
import com.elfmcys.ysm.proto.baked.asset.AssetManifest;
import mixel.asset.model.data.AnimationOuterClass;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BakedExpressionMapperTest {
    @Test
    void tableDeduplicatesProgramsAndResolvesIds() {
        var table = new BakedProgramTable();
        var first = table.idOf(SourcePrograms.of("v.a = 1"));
        var second = table.idOf(SourcePrograms.of("v.a = 1"));
        var third = table.idOf(SourcePrograms.of("v.b = 2"));

        assertEquals(1, first);
        assertEquals(first, second, "identical source must reuse its program id");
        assertEquals(2, third);
        assertEquals(2, table.size());
        assertEquals("v.a = 1", SourcePrograms.text(table.program(first)));
        assertEquals("v.b = 2", SourcePrograms.text(table.program(third)));

        var inputs = table.inputs();
        assertEquals(2, inputs.size());
        assertEquals(first, inputs.get(0).getId());
        assertTrue(inputs.get(0).getContentHash().length() == 32);
        assertEquals("v.a = 1".length(), inputs.get(0).getByteLength());
    }

    @Test
    void expressionValuesMapBothWays() {
        var table = new BakedProgramTable();

        var literal = BakedExpressionMapper.toBaked(
                AnimationOuterClass.ExpressionValue.newInstance().setNum(2.5f), table);
        assertEquals(2.5f, literal.getNum(), 1e-6);
        assertEquals(2.5f, BakedExpressionMapper.fromBaked(literal, table).getNum(), 1e-6);

        var expression = BakedExpressionMapper.toBaked(
                AnimationOuterClass.ExpressionValue.newInstance()
                        .setProgram(SourcePrograms.of("math.sin(q.anim_time)")), table);
        assertEquals(1, expression.getProgramId());
        var restored = BakedExpressionMapper.fromBaked(expression, table);
        assertEquals("math.sin(q.anim_time)", SourcePrograms.text(restored.getProgram()));
    }

    @Test
    void instructionKeyframesUseProgramIdAndStartTick() {
        var table = new BakedProgramTable();
        var frame = AnimationOuterClass.InstructionKeyFrame.newInstance()
                .setPrograms(SourcePrograms.statements(java.util.List.of("v.a = 1", "v.b = 2")))
                .setStartTick(4.5f);

        var baked = BakedExpressionMapper.toBakedInstruction(frame, table);

        assertEquals(1, baked.getProgramId());
        assertEquals(4.5f, baked.getStartTick(), 1e-6);
        assertEquals("v.a = 1;\nv.b = 2;\n", SourcePrograms.text(table.program(baked.getProgramId())));
    }

    @Test
    void manifestCarriesProgramTableAndSourceFile() {
        var manifest = AssetManifest.BakedAssetManifest.newInstance()
                .addPrograms(AssetManifest.BakedProgramInput.newInstance().setId(1));
        var entry = AssetManifest.BakedAnimationEntry.newInstance()
                .setName("idle")
                .setSourceFile("animations/main.json");

        assertEquals(1, manifest.getPrograms().length());
        assertEquals("animations/main.json", entry.getSourceFile().toString());
    }
}
