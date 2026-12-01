package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.geckolib3.core.molang.util.StringPool;
import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import com.elfmcys.ysm.proto.network.protocol.v0.PlayerStateV0;
import com.elfmcys.ysm.proto.network.protocol.v0.SelectionV0;

/**
 * Bridges the older roaming representation ({@code model_key} plus {@code MolangVariable} list)
 * and the official one ({@code SelectionRoamingState}: parallel packed id/value arrays). Ids are
 * pooled variable names, so both directions are lossless.
 */
public final class RoamingStateCodec {
    private RoamingStateCodec() {
    }

    public static SelectionV0.SelectionRoamingState fromLegacy(PlayerStateV0.RoamingState legacy) {
        var result = SelectionV0.SelectionRoamingState.newInstance();
        for (var variable : legacy.getVariables()) {
            result.addIds(StringPool.computeIfAbsent(variable.getName().toString()));
            result.addValues(variable.getValue());
        }
        return result;
    }

    public static PlayerStateV0.RoamingState toLegacy(SelectionV0.SelectionRoamingState state,
                                                      int modelKey) {
        var result = PlayerStateV0.RoamingState.newInstance().setModelKey(modelKey);
        var ids = state.getIds();
        var values = state.getValues();
        if (ids.length() != values.length()) {
            throw new IllegalArgumentException("Roaming ids and values length mismatch");
        }
        for (var i = 0; i < ids.length(); i++) {
            result.addVariables(CommonV0.MolangVariable.newInstance()
                    .setName(StringPool.getString(ids.get(i)))
                    .setValue(values.get(i)));
        }
        return result;
    }
}
