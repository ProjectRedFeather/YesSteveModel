package com.elfmcys.ysm.api.internal.event;

import com.elfmcys.ysm.api.internal.processor.asm.ClassWriter;
import com.elfmcys.ysm.api.internal.processor.asm.MethodVisitor;
import com.elfmcys.ysm.api.internal.processor.asm.Opcodes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class YsmEventHandlerLoaderTest {
    private static final String ANNOTATION =
            "Lcom/elfmcys/ysm/api/annotation/YsmEventHandler;";

    @Test
    void discoversAnnotatedClassesOnly(@TempDir Path root) throws IOException {
        writeClass(root, "sample/Annotated", true);
        writeClass(root, "sample/Plain", false);
        writeClass(root, "sample/nested/Deeper", true);

        var names = YsmEventHandlerLoader.discoverHandlerNames(List.of(root));

        assertEquals(List.of("sample.Annotated", "sample.nested.Deeper"), names);
    }

    @Test
    void skipsModuleInfoAndNonClassFiles(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("module-info.class"), "not really a class");
        Files.writeString(root.resolve("readme.txt"), "ignored");
        writeClass(root, "sample/Handler", true);

        assertEquals(List.of("sample.Handler"),
                YsmEventHandlerLoader.discoverHandlerNames(List.of(root)));
    }

    private static void writeClass(Path root, String internalName, boolean annotated)
            throws IOException {
        var writer = new ClassWriter(0);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, internalName, null,
                "java/lang/Object", null);
        if (annotated) {
            writer.visitAnnotation(ANNOTATION, true).visitEnd();
        }
        MethodVisitor init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(1, 1);
        init.visitEnd();
        writer.visitEnd();

        Path target = root.resolve(internalName + ".class");
        Files.createDirectories(target.getParent());
        Files.write(target, writer.toByteArray());
    }
}
