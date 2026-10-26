package com.elfmcys.ysm.natives.render;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Objects;

/**
 * native {@code gfx::renderer::BonePose}（{@code alignas(64)}、128 字节）的只读视图。
 *
 * <pre>
 *   0..63    mat4 pose
 *   64..99   mat3 normal
 *   100      bool uniform_scale
 *   104      float tangent_orientation
 *   108      float normal_scale
 *   112      Color color（packed RGBA）
 *   116      uint8 glowing（0xFF 表示不发光）
 * </pre>
 *
 * 视图直接借用 native 堆指针，由 {@link NativeModelState} 持有所有权；
 * state 下一次 extract 或 close 之后不得继续使用。
 */
public final class BonePoseView {
    static final int STRIDE = 128;

    private static final ByteBuffer EMPTY_BUFFER =
            ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder());
    private static final int NORMAL_OFFSET = 64;
    private static final int UNIFORM_SCALE_OFFSET = 100;
    private static final int TANGENT_ORIENTATION_OFFSET = 104;
    private static final int NORMAL_SCALE_OFFSET = 108;
    private static final int COLOR_OFFSET = 112;
    private static final int GLOW_OFFSET = 116;
    /** native 侧 glowing 的哨兵值：0xFF 表示不发光 */
    private static final int NO_GLOW = 0xFF;

    private final ByteBuffer data;
    private final int boneCount;

    BonePoseView(long ptr, int boneCount) {
        if (boneCount < 0) {
            throw new IllegalArgumentException("Negative bone count");
        }
        var byteCount = Math.multiplyExact(boneCount, STRIDE);
        if (byteCount != 0 && ptr == 0) {
            throw new IllegalStateException("Native bone pose pointer is null");
        }
        data = byteCount == 0 ? EMPTY_BUFFER : MemoryUtil.memByteBuffer(ptr, byteCount);
        data.order(ByteOrder.nativeOrder());
        this.boneCount = boneCount;
    }

    public int getBoneCount() {
        return boneCount;
    }

    public Matrix4f getPose(int boneIndex, Matrix4f destination) {
        Objects.requireNonNull(destination, "destination");
        destination.set(offset(boneIndex), data);
        return destination;
    }

    public Matrix3f getNormal(int boneIndex, Matrix3f destination) {
        Objects.requireNonNull(destination, "destination");
        destination.set(offset(boneIndex) + NORMAL_OFFSET, data);
        return destination;
    }

    public boolean isUniformScale(int boneIndex) {
        return data.get(offset(boneIndex) + UNIFORM_SCALE_OFFSET) != 0;
    }

    public float getTangentOrientation(int boneIndex) {
        return data.getFloat(offset(boneIndex) + TANGENT_ORIENTATION_OFFSET);
    }

    public float getNormalScale(int boneIndex) {
        return data.getFloat(offset(boneIndex) + NORMAL_SCALE_OFFSET);
    }

    public int getColor(int boneIndex) {
        return data.getInt(offset(boneIndex) + COLOR_OFFSET);
    }

    /**
     * @return 0..254 的发光等级；{@code -1} 表示该骨骼不发光
     */
    public int getLightLevel(int boneIndex) {
        var light = Byte.toUnsignedInt(data.get(offset(boneIndex) + GLOW_OFFSET));
        return light == NO_GLOW ? -1 : light;
    }

    /**
     * @return 打包后的 lightmap UV（block 光占低 16 位的 bit4-7，sky 光占 bit20-23）；
     *         {@code -1} 表示使用默认光照
     */
    public int getLightmapUv(int boneIndex) {
        var light = getLightLevel(boneIndex);
        // 26.3 移除了 LightTexture，这里按原 pack(light, light) 的位移实现：
        // level(0..15) 放在 block 通道的 bit4 和 sky 通道的 bit20。
        return light == -1 ? -1 : (light << 4) | (light << 20);
    }

    private int offset(int boneIndex) {
        if (boneIndex < 0 || boneIndex >= boneCount) {
            throw new IndexOutOfBoundsException(
                    "bone index " + boneIndex + " out of bounds for " + boneCount);
        }
        return boneIndex * STRIDE;
    }
}
