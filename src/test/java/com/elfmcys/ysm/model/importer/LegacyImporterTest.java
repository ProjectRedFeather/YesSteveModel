package com.elfmcys.ysm.model.importer;

import com.elfmcys.ysm.format.legacy.LegacyYsmHeader;
import com.elfmcys.ysm.natives.legacy.LegacyModelImportException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V3（加密 .ysm）导入入口的接线测试：识别、委派与失败路径都要是「有类型的」，
 * 不能把原生侧的拒绝变成随机异常，也不能在失败时留下产物。
 */
class LegacyImporterTest {
    @TempDir
    Path temp;

    @Test
    void recognizesOnlyEncryptedV3Sources() throws IOException {
        var importer = new LegacyImporter();

        var v3 = writeV3(temp.resolve("model.ysm"), "summary");
        assertTrue(importer.recognizes(v3));

        var raw = writeRawV1(temp.resolve("raw.ysm"));
        assertFalse(importer.recognizes(raw));

        var other = temp.resolve("model.mxc");
        Files.write(other, new byte[]{1, 2, 3});
        assertFalse(importer.recognizes(other));
    }

    @Test
    void rejectsEncryptedPayloadWithTypedFailure() throws IOException {
        var importer = new LegacyImporter();
        var source = writeV3(temp.resolve("corrupt.ysm"), "summary");
        var output = temp.resolve("out");

        var failure = assertThrows(LegacyModelImportException.class,
                () -> importer.importModel(source, output));

        assertNotEquals(0, failure.statusCode());
        assertTrue(failure.getMessage().startsWith("INVALID_CONTENT")
                        || failure.getMessage().startsWith("UNSUPPORTED_VERSION")
                        || failure.getMessage().startsWith("RESULT_PROTOCOL")
                        || failure.getMessage().startsWith("INTERNAL"),
                "unexpected status: " + failure.getMessage());
        assertFalse(Files.exists(output), "failure must not leave staged output");
    }

    @Test
    void profileVersionReflectsTheAvailableImporter() {
        assertEquals("0.1.0-unstable:v3", LegacyImporter.PROFILE_VERSION);
    }

    /** magic(7) + NUL 结尾的 summary + little-endian 版本号 3 + 载荷。 */
    private static Path writeV3(Path path, String summary) throws IOException {
        var bytes = new ByteArrayOutputStream();
        bytes.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'Y', 'S', 'G', 'P'});
        bytes.write(summary.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        bytes.write(0);
        bytes.write(ByteBuffer.allocate(Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(3).array());
        bytes.write(new byte[]{0x51, 0x52, 0x53, 0x54});
        Files.write(path, bytes.toByteArray());
        return path;
    }

    private static Path writeRawV1(Path path) throws IOException {
        var bytes = new ByteArrayOutputStream();
        bytes.write(new byte[]{'Y', 'S', 'G', 'P'});
        bytes.write(ByteBuffer.allocate(Integer.BYTES).order(ByteOrder.BIG_ENDIAN)
                .putInt(1).array());
        Files.write(path, bytes.toByteArray());
        assertEquals(LegacyYsmHeader.Version.V1_RAW, LegacyYsmHeader.probe(path));
        return path;
    }
}
