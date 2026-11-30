package com.elfmcys.ysm.natives.render;

import com.elfmcys.ysm.api.VertexBufferAccessor;
import com.elfmcys.ysm.buffer.NativeBuffer;
import com.elfmcys.ysm.buffer.annotation.Aligned;
import com.elfmcys.ysm.buffer.annotation.Borrowed;
import com.elfmcys.ysm.client.compat.IrisCompat;
import com.elfmcys.ysm.natives.NativeObject;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4fc;
import org.jetbrains.annotations.Nullable;

public class NativeRenderer {
    public static void render(VertexConsumer vertexConsumer, PoseStack.Pose pose,
                              Matrix4fc projection, NativeObject modelState, int vertexCount,
                              int light, int overlay, int color, RenderContextType contextType) {
        var vb = setupVertexConsumer(vertexConsumer, vertexCount);
        var isUnknownType = vb.type == VertexFormatType.FALLBACK;
        var matBuffer = getMatBuffer(pose, projection);
        var lightAndOverlay = packLightAndOverlay(light, overlay);
        var flags = packFlags(vb.type, contextType);

        // 上游 nRender 改为 ([IJIJJIJIJJ)I：fallback 传 null 时走 vertexAddress +
        // byteCapacity 的宿主预留区间，因此 direct 区域与 direct fallback 可以统一处理，
        // 不再需要把缓冲区对象和标志位拆成两个参数。
        long vertexAddress;
        int byteCapacity;
        java.nio.ByteBuffer fallback = null;
        if (!isUnknownType && vb.region != null) {
            vertexAddress = vb.region.ptr();
            byteCapacity = vb.region.size();
        } else {
            fallback = FallbackVertexWriter.getVertexData(vertexCount);
            vertexAddress = org.lwjgl.system.MemoryUtil.memAddress(fallback);
            byteCapacity = fallback.capacity();
        }

        // 返回值为 RenderResult：0=kStateInvalid、1=kSuccess、2=kOutputRejected。
        var result = nRender(null, vertexAddress, byteCapacity, matBuffer.ptr(),
                modelState.get(), vertexCount, lightAndOverlay,
                packColor(color), flags, IrisCompat.getEntityId());
        java.lang.ref.Reference.reachabilityFence(fallback);
        if (result == 1) {
            if (isUnknownType || vb.region == null) {
                FallbackVertexWriter.write(vertexConsumer, vertexCount, overlay);
            } else if (vb.accessor != null) {
                vb.accessor.ysm$advance(vertexCount);
            }
        }
    }

    /**
     * ARGB（Java {@code Color} 的排列）转成 native 期望的 ABGR 排列。
     */
    static int packColor(int argb) {
        return ((argb >>> 16) & 0xFF) |
                (argb & 0xFF00) |
                ((argb & 0xFF) << 16) |
                (argb & 0xFF000000);
    }

    @SuppressWarnings("resource")
    private static VertexBuffer setupVertexConsumer(VertexConsumer vertexConsumer, int vertexCount) {
        if (vertexConsumer instanceof VertexBufferAccessor accessor && accessor.ysm$ok()) {
            var format = accessor.ysm$vertexFormat();
            if (format == DefaultVertexFormat.ENTITY) {
                return new VertexBuffer(accessor, VertexFormatType.VANILLA, accessor.ysm$reserve(vertexCount));
            } else {
                var irisType = IrisCompat.determineVertexFormatType(format);
                if (irisType.isPresent()) {
                    return new VertexBuffer(accessor, irisType.get(), accessor.ysm$reserve(vertexCount));
                }
                accessor.ysm$reserve(vertexCount);
            }
        }
        return new VertexBuffer(null, VertexFormatType.FALLBACK, null);
    }

    @Borrowed
    @Aligned(64)
    public static NativeBuffer getMatBuffer(PoseStack.Pose pose, Matrix4fc projection) {
        var buffer = MatBufferHolder.BUFFER;
        var buf = buffer.nio();
        // BUFFER 是 static 复用的，nio() 返回的 ByteBuffer position 可能残留，
        // 必须重置到 0 且用绝对 offset 写入；同时强制 little-endian，否则 JOML
        // 按 big-endian 写 float，native(x64) 按 little-endian 读，model 矩阵
        // 会被读成垃圾值（E23）。
        buf.clear();
        buf.order(java.nio.ByteOrder.LITTLE_ENDIAN);

        // 26.2 里 GUI 渲染走 render-state 系统，PoseStack.pose 已经是完整的
        // model-view 变换，RenderSystem 的全局 model-view 矩阵不再可靠（残留/错误）。
        // 这里 view 用单位矩阵，避免 model * view * projection 双重乘 view 导致
        // 顶点被变换到巨大坐标（E23）以及 back-face 全部误剔。
        var view = new org.joml.Matrix4f();

        pose.pose().get(0, buf);
        view.get(64, buf);
        projection.get(128, buf);
        pose.normal().get(192, buf);

        return buffer;
    }

    private static long packFlags(VertexFormatType v, RenderContextType c) {
        return ((long) v.id() << 2) | c.id();
    }

    private static long packLightAndOverlay(int lightUv, int overlayOv) {
        return ((long) lightUv << 32) | overlayOv;
    }

    private static native int nRender(int[] fallback, long vertexAddress, int byteCapacity,
                                      long matPtr, long modelStatePtr, int vertexCount,
                                      long lightAndOverlay, int color, long flags,
                                      long irisEntityId);

    private static final class MatBufferHolder {
        private static final NativeBuffer BUFFER = NativeBuffer.allocate(256, 64);
    }

    private record VertexBuffer(@Nullable VertexBufferAccessor accessor, VertexFormatType type, @Nullable NativeBuffer region){}
}
