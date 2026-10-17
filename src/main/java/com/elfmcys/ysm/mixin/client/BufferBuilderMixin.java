package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.api.VertexBufferAccessor;
import com.elfmcys.ysm.buffer.NativeBuffer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * The MC 26.2 BufferBuilder layout no longer exposes the old contiguous write cursor.
 * Keep the accessor disabled until the native fast path can preserve the new builder invariants.
 */
@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements VertexBufferAccessor {
    @Unique
    @Override
    public boolean ysm$ok() {
        return false;
    }

    @Unique
    @Override
    public VertexFormat ysm$vertexFormat() {
        return null;
    }

    @Unique
    @Override
    public NativeBuffer ysm$reserve(int vertexCount) {
        return null;
    }

    @Unique
    @Override
    public void ysm$advance(int vertexCount) {
    }
}
