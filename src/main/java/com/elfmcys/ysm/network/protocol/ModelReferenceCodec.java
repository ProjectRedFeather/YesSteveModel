package com.elfmcys.ysm.network.protocol;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.proto.network.protocol.v0.CommonV0;
import org.jetbrains.annotations.Nullable;

public final class ModelReferenceCodec {
    private ModelReferenceCodec() {
    }

    public static void write(CommonV0.ModelReference target,
                             @Nullable Hash256 hash,
                             @Nullable Hash256 builtinDefaultHash) {
        if (hash == null || hash.equals(builtinDefaultHash)) {
            target.setBuiltinDefault(true);
        } else {
            target.setModelId(ModelId.of(hash).toString());
        }
    }

    /** Returns null for the intrinsic builtin default. */
    public static @Nullable Hash256 read(CommonV0.ModelReference value) {
        if (value == null) {
            throw new IllegalArgumentException("Missing model reference");
        }
        if (value.hasBuiltinDefault() && value.getBuiltinDefault()) {
            return null;
        }
        if (!value.hasModelId()) {
            throw new IllegalArgumentException("Invalid model reference");
        }
        try {
            return ModelId.parse(value.getModelId().toString()).hash()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Model reference is not a content hash"));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Invalid model reference", invalid);
        }
    }

    public static boolean valid(CommonV0.ModelReference value) {
        if (value == null) {
            return false;
        }
        if (value.hasBuiltinDefault() && value.getBuiltinDefault()) {
            return true;
        }
        if (!value.hasModelId()) {
            return false;
        }
        try {
            return ModelId.parse(value.getModelId().toString()).hash().isPresent();
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }
}
