package com.elfmcys.ysm.natives.render;

import com.elfmcys.ysm.buffer.ArrayBuffer;
import com.elfmcys.ysm.buffer.NativeBuffer;
import com.elfmcys.ysm.geckolib3.model.AnimatedGeoModel;
import com.elfmcys.ysm.testutil.NativeLibraryExtension;
import com.elfmcys.ysm.util.ProtoUtil;
import mixel.asset.model.data.GeoModelOuterClass;
import org.joml.Vector2f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "YSM_NATIVE_PATH", matches = ".+")
@ExtendWith(NativeLibraryExtension.class)
class NativeModelStateIntegrationTest {
    @Test
    void tryBakeRejectsMalformedJavaOwnedGeometry() {
        try (var modelData = ArrayBuffer.move(new byte[]{(byte) 0xff});
             var texture = NativeBuffer.allocate(4)) {
            assertFalse(NativeBakedModel.tryBake(
                    modelData, texture.ptr(), 1, 1, 0, false, false, false));
        }
    }

    @Test
    void extractsQuadUv() throws Exception {
        var cube = GeoModelOuterClass.CubeLegacy.newInstance()
                .setFaceCount(1);
        cube.addPos(0).addPos(0).addPos(0).addPos(1).addPos(0).addPos(0)
                .addPos(1).addPos(1).addPos(0).addPos(0).addPos(1).addPos(0)
                .addPosIndices(0).addPosIndices(1).addPosIndices(2)
                .addPosIndices(3)
                .addUv(0).addUv(0).addUv(0.5f).addUv(0)
                .addUv(0.5f).addUv(0.5f).addUv(0).addUv(0.5f)
                .addUvIndices(0).addUvIndices(1).addUvIndices(2)
                .addUvIndices(3)
                .addNormal(0).addNormal(0).addNormal(1);

        var cubes = GeoModelOuterClass.Cubes.newInstance().addCubesLegacy(cube);

        var model = GeoModelOuterClass.GeoModel.newInstance()
                .addBones(GeoModelOuterClass.Bone.newInstance()
                        .setName("root")
                        .addPivot(0).addPivot(0).addPivot(0)
                        .addRotate(0).addRotate(0).addRotate(0)
                        .setCubeCount(1))
                .setProperties(properties());
        model.getMutableCubes().setInternalArray(ProtoUtil.serializeToArray(cubes));

        try (var modelData = ProtoUtil.serializeToBuffer(model);
             var texture = NativeBuffer.allocate(16)) {
            texture.nio().putLong(0, -1L).putLong(8, -1L);
            var baked = NativeBakedModel.bake(modelData, 1, texture.ptr(),
                    2, 2, 29, false);
            try (var bakedData = baked.bakedData()) {
                var read = NativeBakedModel.read(bakedData, 1);
                try (var bakedModel = read.bakedModel()) {
                    var uv = bakedModel.getCubeData(0, 1, 0, 1)[0]
                            .quads()[0].uv();
                    assertArrayEquals(new Vector2f[]{
                            new Vector2f(0, 0), new Vector2f(0.5f, 0),
                            new Vector2f(0.5f, 0.5f), new Vector2f(0, 0.5f)
                    }, uv);
                }
            }
        }
    }

    @Test
    void extractsBorrowedViewsAndCountsWithNoRenderBones() throws Exception {
        var model = GeoModelOuterClass.GeoModel.newInstance()
                .addBones(GeoModelOuterClass.Bone.newInstance()
                        .setName("root")
                        .addRotate(0).addRotate(0).addRotate(0)
                        .addPivot(0).addPivot(0).addPivot(0))
                .setProperties(properties());

        try (var modelData = ProtoUtil.serializeToBuffer(model);
             var texture = NativeBuffer.allocate(4)) {
            var baked = NativeBakedModel.bake(modelData, 1, texture.ptr(),
                    1, 1, 0, false);
            try (var bakedData = baked.bakedData()) {
                var read = NativeBakedModel.read(bakedData, 1);
                try (var bakedModel = read.bakedModel();
                     var state = NativeModelState.create()) {
                    var attributes = new float[AnimatedGeoModel.BONE_ATTRIBUTE_COUNT];
                    attributes[6] = 1;
                    attributes[7] = 1;
                    attributes[8] = 1;
                    attributes[13] = 0xFFFF;

                    assertTrue(state.extract(bakedModel, attributes));
                    assertEquals(1, state.getBonePoses().getBoneCount());
                    assertEquals(0, state.getRenderBoneIndices().capacity());
                    assertTrue(state.getLocatorBoneIndices().isEmpty());
                    assertEquals(0, state.getTotalVertexCount());
                    assertEquals(0, state.getTranslucentVertexCount());

                    state.close();
                    assertFalse(state.isValid());
                    assertNull(state.getBonePoses());
                    assertNull(state.getRenderBoneIndices());
                    assertThrows(IllegalStateException.class, state::get);
                }
            }
        }
    }

    private static GeoModelOuterClass.GeoProperties properties() {
        return GeoModelOuterClass.GeoProperties.newInstance()
                .setTextureHeight(0)
                .setTextureWidth(0);
    }
}
