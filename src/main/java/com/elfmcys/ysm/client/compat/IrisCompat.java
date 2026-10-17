package com.elfmcys.ysm.client.compat;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.texture.CustomPBRTextureSet;
import com.elfmcys.ysm.info.type.PBRTextureType;
import com.elfmcys.ysm.natives.render.VertexFormatType;
import com.elfmcys.ysm.fabric.FabricEnv;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.function.LongSupplier;

import static com.elfmcys.ysm.natives.render.VertexFormatType.IRIS_54;
import static com.elfmcys.ysm.natives.render.VertexFormatType.IRIS_55;
import static com.elfmcys.ysm.natives.render.VertexFormatType.IRIS_56;

public class IrisCompat {
    private static final String MOD_ID = "iris";
    private static boolean INSTALLED = false;
    private static LongSupplier ENTITY_ID_GETTER;
    private static VertexFormat ENTITY_FORMAT;

    // Reflection caches for shadow-pass query.
    private static Object irisApiInstance;
    private static Method isRenderingShadowPassMethod;

    // Reflection caches for entity-id query.
    private static Object capturedRenderingStateInstance;
    private static Method getEntityMethod;
    private static Method getBlockEntityMethod;
    private static Method getItemMethod;

    public static void init() {
        FabricEnv.modVersion(MOD_ID).ifPresent(version -> {
            try {
                boolean isModern = new DefaultArtifactVersion(version).compareTo(new DefaultArtifactVersion("1.7.0")) >= 0;
                String pkg = isModern ? "net.irisshaders.iris" : "net.coderbot.iris";
                setupIris(pkg);
                ENTITY_ID_GETTER.getAsLong();
                isRenderingShadow();
                INSTALLED = true;
            } catch (Throwable e) {
                YesSteveModel.LOGGER.error("Failed to setup oculus compat", e);
                ENTITY_FORMAT = null;
                ENTITY_ID_GETTER = null;
                INSTALLED = false;
            }
        });
    }

    private static void setupIris(String pkg) throws Exception {
        // Vertex format: IrisVertexFormats.ENTITY
        Class<?> vertexFormatsClass = Class.forName(pkg + ".vertices.IrisVertexFormats");
        Field entityField = vertexFormatsClass.getField("ENTITY");
        ENTITY_FORMAT = (VertexFormat) entityField.get(null);

        // Captured rendering state: CapturedRenderingState.INSTANCE
        Class<?> capturedStateClass = Class.forName(pkg + ".uniforms.CapturedRenderingState");
        Field instanceField = capturedStateClass.getField("INSTANCE");
        capturedRenderingStateInstance = instanceField.get(null);
        getEntityMethod = capturedStateClass.getMethod("getCurrentRenderedEntity");
        getBlockEntityMethod = capturedStateClass.getMethod("getCurrentRenderedBlockEntity");
        getItemMethod = capturedStateClass.getMethod("getCurrentRenderedItem");

        ENTITY_ID_GETTER = IrisCompat::getEntityIdViaReflection;

        // Iris API: IrisApi.getInstance().isRenderingShadowPass()
        // The API class lives under the irisshaders package; older builds may not expose it.
        try {
            Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Method getInstance = irisApiClass.getMethod("getInstance");
            irisApiInstance = getInstance.invoke(null);
            isRenderingShadowPassMethod = irisApiClass.getMethod("isRenderingShadowPass");
        } catch (ClassNotFoundException ignored) {
            // Older Iris builds may not expose this API; shadow-pass detection will be disabled.
            irisApiInstance = null;
            isRenderingShadowPassMethod = null;
        }

        // PBR loader registration via dynamic proxy.
        registerPBRLoader(pkg);
    }

    private static void registerPBRLoader(String pkg) throws Exception {
        String loaderClassName = pkg + ".texture.pbr.loader.PBRTextureLoader";
        String consumerClassName = loaderClassName + "$PBRTextureConsumer";
        String registryClassName = pkg + ".texture.pbr.loader.PBRTextureLoaderRegistry";

        Class<?> loaderClass = Class.forName(loaderClassName);
        Class<?> consumerClass = Class.forName(consumerClassName);
        Class<?> registryClass = Class.forName(registryClassName);

        // Locate the consumer accept methods by name (parameter type varies across Iris versions).
        Method acceptNormal = null;
        Method acceptSpecular = null;
        for (Method m : consumerClass.getMethods()) {
            String name = m.getName();
            if (name.equals("acceptNormalTexture") && m.getParameterCount() == 1) {
                acceptNormal = m;
            } else if (name.equals("acceptSpecularTexture") && m.getParameterCount() == 1) {
                acceptSpecular = m;
            }
        }
        final Method acceptNormalFinal = acceptNormal;
        final Method acceptSpecularFinal = acceptSpecular;

        // Build a proxy implementing PBRTextureLoader whose load() forwards to our texture logic.
        Object loaderProxy = Proxy.newProxyInstance(
                loaderClass.getClassLoader(),
                new Class<?>[]{loaderClass},
                (proxy, method, args) -> {
                    if ("load".equals(method.getName()) && args != null && args.length == 3) {
                        CustomPBRTextureSet texture = (CustomPBRTextureSet) args[0];
                        Object consumer = args[2];

                        var normalTexture = texture.getPBRTextures().get(PBRTextureType.NORMAL);
                        if (normalTexture != null && acceptNormalFinal != null) {
                            acceptNormalFinal.invoke(consumer, normalTexture);
                        }
                        var specularTexture = texture.getPBRTextures().get(PBRTextureType.SPECULAR);
                        if (specularTexture != null && acceptSpecularFinal != null) {
                            acceptSpecularFinal.invoke(consumer, specularTexture);
                        }
                    }
                    return null;
                }
        );

        // PBRTextureLoaderRegistry.INSTANCE.register(CustomPBRTextureSet.class, proxy)
        Field registryInstanceField = registryClass.getField("INSTANCE");
        Object registry = registryInstanceField.get(null);

        Method registerMethod = null;
        for (Method m : registryClass.getMethods()) {
            if ("register".equals(m.getName()) && m.getParameterCount() == 2) {
                registerMethod = m;
                break;
            }
        }
        if (registerMethod != null) {
            registerMethod.invoke(registry, CustomPBRTextureSet.class, loaderProxy);
        }
    }

    public static Optional<VertexFormatType> determineVertexFormatType(VertexFormat vertexFormat) {
        if (INSTALLED && ENTITY_FORMAT == vertexFormat) {
            if (vertexFormat.getVertexSize() == 56) {
                return Optional.of(IRIS_56);
            }
            if (vertexFormat.getVertexSize() == 55) {   // 逆天设计
                return Optional.of(IRIS_55);
            }
            if (vertexFormat.getVertexSize() == 54) {
                return Optional.of(IRIS_54);
            }
            // 低于 1.20 的版本还有 48 字节的格式，暂不做支持
        }
        return Optional.empty();
    }

    public static boolean isInstalled() {
        return INSTALLED;
    }

    public static boolean isRenderingShadow() {
        if (!INSTALLED || irisApiInstance == null || isRenderingShadowPassMethod == null) {
            return false;
        }
        try {
            return (boolean) isRenderingShadowPassMethod.invoke(irisApiInstance);
        } catch (Exception e) {
            return false;
        }
    }

    private static long getEntityIdViaReflection() {
        try {
            short s0 = ((Number) getEntityMethod.invoke(capturedRenderingStateInstance)).shortValue();
            short s1 = ((Number) getBlockEntityMethod.invoke(capturedRenderingStateInstance)).shortValue();
            short s2 = ((Number) getItemMethod.invoke(capturedRenderingStateInstance)).shortValue();
            return s0 | ((long) s1 << 16) | ((long) s2 << 32);     // little endian
        } catch (Exception e) {
            return 0;
        }
    }

    public static long getEntityId() {
        return INSTALLED ? ENTITY_ID_GETTER.getAsLong() : 0;
    }
}
