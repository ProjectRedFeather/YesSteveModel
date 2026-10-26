package com.elfmcys.ysm.natives.render;

import com.elfmcys.ysm.natives.NativeProfiler;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

class FallbackVertexWriter {
    // native 侧 vertex::FallbackVertex 是 pack(1) 的 8-float 布局：
    // color, normal, x, y, z, u, v, light —— 全是小端 float。
    // 这里用 direct ByteBuffer 而非 float[]：native 渲染走 GetDirectBuffer
    // 直接写 native 堆，避免 GetPrimitiveArrayCritical 长持期间 GC 移动数组
    // 导致堆损坏（之前 GC/C1/Render 线程随机 EXCEPTION_ACCESS_VIOLATION）。
    private static final int STRIDE = 8;
    private static final int STRIDE_BYTES = STRIDE * 4;

    private static final int INDEX_COLOR = 0;
    private static final int INDEX_NORMAL = 1;
    private static final int INDEX_X = 2;
    private static final int INDEX_Y = 3;
    private static final int INDEX_Z = 4;
    private static final int INDEX_TEX_U = 5;
    private static final int INDEX_TEX_V = 6;
    private static final int INDEX_LIGHT = 7;

    private static ByteBuffer VERTEX_DATA;

    static ByteBuffer getVertexData(int vertexCount) {
        var sizeBytes = vertexCount * STRIDE_BYTES;
        if (VERTEX_DATA == null || VERTEX_DATA.capacity() < sizeBytes) {
            VERTEX_DATA = ByteBuffer.allocateDirect(sizeBytes).order(ByteOrder.LITTLE_ENDIAN);
        }
        VERTEX_DATA.clear();
        VERTEX_DATA.limit(sizeBytes);
        return VERTEX_DATA;
    }

    static void write(VertexConsumer vertexBuffer, int vertexCount, int overlayUv) {
        try (var ignored = NativeProfiler.beginFallbackVertexWrite()) {
            writeVertices(vertexBuffer, vertexCount, overlayUv);
        }
    }

    private static void writeVertices(VertexConsumer vertexBuffer, int vertexCount, int overlayUv) {
        var vertexData = VERTEX_DATA.asFloatBuffer();
        for (int i = 0; i < vertexCount; i++) {
            var offset = i * STRIDE;

            var color = Float.floatToRawIntBits(vertexData.get(offset + INDEX_COLOR));
            var r = (color >>> 24) / 255f;
            var g = ((color >>> 16) & 0xFF) / 255f;
            var b = ((color >>> 8) & 0xFF) / 255f;
            var a = (color & 0xFF) / 255f;

            var normal = Float.floatToRawIntBits(vertexData.get(offset + INDEX_NORMAL));
            var normalX = (byte) ((normal >> 16) & 0xFF) / 127f;
            var normalY = (byte) ((normal >> 8) & 0xFF) / 127f;
            var normalZ = (byte) (normal & 0xFF) / 127f;

            vertexBuffer.addVertex(
                    vertexData.get(offset + INDEX_X),
                    vertexData.get(offset + INDEX_Y),
                    vertexData.get(offset + INDEX_Z))
                    .setColor(r, g, b, a)
                    .setUv(vertexData.get(offset + INDEX_TEX_U), vertexData.get(offset + INDEX_TEX_V))
                    .setOverlay(overlayUv)
                    .setLight(Float.floatToRawIntBits(vertexData.get(offset + INDEX_LIGHT)))
                    .setNormal(normalX, normalY, normalZ);
        }
    }
}
