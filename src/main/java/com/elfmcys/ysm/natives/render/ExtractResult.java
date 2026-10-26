package com.elfmcys.ysm.natives.render;

/**
 * 一次 Extract 的输出。
 *
 * <p>上游 native 把结果写进一个 {@code long[4]}：
 * <ol>
 *   <li>{@code bonePosePtr} —— 骨骼姿势缓冲的 native 指针</li>
 *   <li>{@code renderBoneIndexPtr} —— render 骨骼索引缓冲的 native 指针</li>
 *   <li>{@code renderCounts} —— 打包的 (render 骨骼数, locator 数)</li>
 *   <li>{@code vertexCounts} —— 打包的 (vertex 数, 半透明 vertex 数)</li>
 * </ol>
 *
 * <p>两个计数值都用 {@code PackedCountPair::pack(first, second)} 打包：
 * first 落在低 32 位，second 落在高 32 位。
 *
 * <p>姿势缓冲由 native 拥有，调用方只读，不能释放。
 */
public record ExtractResult(long bonePosePtr, long renderBoneIndexPtr,
                            int renderBoneCount, int locatorCount,
                            int vertexCount, int translucentVertexCount) {
    private static final long COUNT_MASK = 0xFFFFFFFFL;

    public static ExtractResult of(long[] packed) {
        if (packed == null || packed.length < 4) {
            throw new IllegalArgumentException("Extract output must have 4 entries");
        }
        var renderCounts = packed[2];
        var vertexCounts = packed[3];
        return new ExtractResult(
                packed[0],
                packed[1],
                (int) (renderCounts & COUNT_MASK),
                (int) (renderCounts >>> 32),
                (int) (vertexCounts & COUNT_MASK),
                (int) (vertexCounts >>> 32));
    }
}
