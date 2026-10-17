package com.elfmcys.ysm.api;

import com.elfmcys.ysm.buffer.NativeBuffer;
import com.elfmcys.ysm.buffer.annotation.Borrowed;
import com.mojang.renderpearl.api.vertex.VertexFormat;

public interface VertexBufferAccessor {
    boolean ysm$ok();

    VertexFormat ysm$vertexFormat();

    @Borrowed
    NativeBuffer ysm$reserve(int maxVertexCount);

    void ysm$advance(int actualVertexCount);
}
