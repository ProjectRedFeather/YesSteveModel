package com.elfmcys.ysm.api.internal.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.api.internal.processor.asm.ClassReader;
import com.elfmcys.ysm.api.internal.processor.asm.Opcodes;
import com.elfmcys.ysm.api.internal.processor.asm.ClassVisitor;
import com.elfmcys.ysm.event.bus.EventBus;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * {@link com.elfmcys.ysm.api.annotation.YsmEventHandler} 的 Fabric 端发现与注册桥。
 *
 * <p>上游用 Forge 的 {@code ModFileScanData} 在 {@code FMLLoadCompleteEvent} 拿到 handler 类名；
 * Fabric 没有扫描元数据，这里直接读各模组根路径下的 class 文件（用随包分发的 ASM），
 * 只解析类级注解，不加载类。之后与上游保持一致：先跑生成的
 * {@code <ClassName>CompatibilityChecker.check()}，通过才实例化并注册进 YSM 总线。</p>
 */
public final class YsmEventHandlerLoader {
    private static final String ANNOTATION_DESCRIPTOR =
            "Lcom/elfmcys/ysm/api/annotation/YsmEventHandler;";

    /** 已处理过的 handler，避免重复扫描/重复注册。 */
    private static final Set<String> REGISTERED = ConcurrentHashMap.newKeySet();

    private YsmEventHandlerLoader() {
    }

    /**
     * 在模组初始化阶段调用一次：发现、检查并注册所有 {@code @YsmEventHandler} 类。
     */
    public static void load() {
        List<String> handlerNames;
        try {
            handlerNames = discoverHandlerNames();
        } catch (RuntimeException | LinkageError exception) {
            YesSteveModel.LOGGER.error("Failed to discover @YsmEventHandler classes", exception);
            return;
        }
        if (handlerNames.isEmpty()) {
            return;
        }

        ClassLoader loader = YsmEventHandlerLoader.class.getClassLoader();
        if (loader == null) {
            loader = ClassLoader.getSystemClassLoader();
        }
        for (String handlerName : handlerNames) {
            if (REGISTERED.add(handlerName)) {
                registerOne(handlerName, loader);
            }
        }
    }

    static List<String> discoverHandlerNames() {
        List<Path> roots = new ArrayList<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            roots.addAll(mod.getRootPaths());
        }
        return discoverHandlerNames(roots);
    }

    static List<String> discoverHandlerNames(List<Path> roots) {
        Set<String> names = new TreeSet<>();
        for (Path root : roots) {
            try {
                if (Files.isDirectory(root)) {
                    scanDirectory(root, names);
                } else if (Files.isRegularFile(root)) {
                    scanArchive(root, names);
                }
            } catch (IOException | RuntimeException exception) {
                YesSteveModel.LOGGER.warn(
                        "Skipping @YsmEventHandler scan of {}: {}",
                        root, exception.toString());
            }
        }
        return List.copyOf(names);
    }

    private static void scanDirectory(Path root, Set<String> names) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes)
                    throws IOException {
                if (isClassFile(file.getFileName().toString())) {
                    try (InputStream input = Files.newInputStream(file)) {
                        if (declaresAnnotation(input)) {
                            names.add(binaryName(root, file));
                        }
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void scanArchive(Path archive, Set<String> names) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !isClassFile(entry.getName())) {
                    continue;
                }
                try (InputStream input = zip.getInputStream(entry)) {
                    if (declaresAnnotation(input)) {
                        names.add(entry.getName()
                                .substring(0, entry.getName().length() - ".class".length())
                                .replace('/', '.'));
                    }
                }
            }
        }
    }

    private static boolean isClassFile(String name) {
        return name.endsWith(".class") && !name.endsWith("module-info.class");
    }

    private static String binaryName(Path root, Path file) {
        String relative = root.relativize(file).toString().replace('\\', '/');
        return relative.substring(0, relative.length() - ".class".length()).replace('/', '.');
    }

    /**
     * 只解析类级注解；命中后立即返回，不解析方法/字段，也不加载类。
     */
    private static boolean declaresAnnotation(InputStream input) throws IOException {
        var found = new boolean[1];
        new ClassReader(input).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public com.elfmcys.ysm.api.internal.processor.asm.AnnotationVisitor visitAnnotation(
                    String descriptor, boolean visible) {
                if (ANNOTATION_DESCRIPTOR.equals(descriptor)) {
                    found[0] = true;
                }
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return found[0];
    }

    private static void registerOne(String handlerName, ClassLoader loader) {
        YsmEventHandlerRegistration.Outcome outcome;
        try {
            outcome = YsmEventHandlerRegistration.prepare(handlerName, loader);
        } catch (YsmEventHandlerRegistration.Failure failure) {
            if (failure.stage() == YsmEventHandlerRegistration.Stage.CHECKER_MISSING) {
                YesSteveModel.LOGGER.error(
                        "Skipping @YsmEventHandler {} because checker {} is missing. "
                                + "Add YSM to annotationProcessor so the checker is generated.",
                        handlerName, failure.subject());
            } else {
                YesSteveModel.LOGGER.error(
                        "Skipping @YsmEventHandler {}: {} ({})",
                        handlerName, failure.getMessage(), failure.subject(), failure.getCause());
            }
            return;
        }

        if (!outcome.shouldRegister()) {
            YesSteveModel.LOGGER.warn(
                    "Skipping @YsmEventHandler {}: status={}, coverageComplete={}, issues={}",
                    handlerName, outcome.status(), outcome.coverageComplete(), outcome.issues());
            return;
        }
        if (outcome.hasWarnings()) {
            YesSteveModel.LOGGER.warn(
                    "Registering @YsmEventHandler {} with compatibility warnings: "
                            + "status={}, coverageComplete={}, issues={}",
                    handlerName, outcome.status(), outcome.coverageComplete(), outcome.issues());
        }

        try {
            EventBus.YSM.register(outcome.handler());
            YesSteveModel.LOGGER.info("Registered @YsmEventHandler {}", handlerName);
        } catch (RuntimeException | LinkageError exception) {
            YesSteveModel.LOGGER.error(
                    "Failed to register @YsmEventHandler {}; continuing without it",
                    handlerName, exception);
        }
    }

    /** 供诊断/测试使用：当前已注册的 handler 类名。 */
    public static Set<String> registeredHandlerNames() {
        return new LinkedHashSet<>(REGISTERED);
    }
}
