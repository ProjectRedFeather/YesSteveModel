package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.geckolib3.core.molang.util.StringPool;
import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import com.elfmcys.ysm.proto.network.protocol.v0.SelectionV0;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoamingStateCodecTest {
    @Test
    void legacyAndOfficialShapesAreLossless() {
        var legacy = PlayerStateV0.RoamingState.newInstance().setModelKey(7)
                .addVariables(CommonV0.MolangVariable.newInstance().setName("walk").setValue(1.5f))
                .addVariables(CommonV0.MolangVariable.newInstance().setName("run").setValue(2.5f));

        var modern = RoamingStateCodec.fromLegacy(legacy);

        assertEquals(2, modern.getIds().length());
        assertEquals(StringPool.computeIfAbsent("walk"), modern.getIds().get(0));
        assertEquals(StringPool.computeIfAbsent("run"), modern.getIds().get(1));
        assertEquals(1.5f, modern.getValues().get(0), 1e-6);
        assertEquals(2.5f, modern.getValues().get(1), 1e-6);

        var back = RoamingStateCodec.toLegacy(modern, 7);

        assertEquals(7, back.getModelKey());
        assertEquals("walk", back.getVariables().get(0).getName().toString());
        assertEquals("run", back.getVariables().get(1).getName().toString());
        assertEquals(1.5f, back.getVariables().get(0).getValue(), 1e-6);
        assertEquals(2.5f, back.getVariables().get(1).getValue(), 1e-6);
    }
}
