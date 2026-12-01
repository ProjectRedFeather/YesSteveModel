package com.elfmcys.ysm.format.parser;

import com.elfmcys.ysm.format.media.SupportedAudioProbe;
import com.elfmcys.ysm.format.vfs.Directory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers the sound descriptor writer, which had been an empty stub.
 *
 * <p>Without descriptors the {@code common_assets.sounds} table stays empty and every reader that
 * resolves audio by name (the GUI, the builtin materialiser, the legacy importer) sees a silent
 * model. The fixture is one of the bundled builtin sounds, so the test needs no external sample
 * pack.</p>
 */
class SoundDescriptorTest {
    private static final String FIXTURE =
            "/assets/ysm/builtin/wine_fox/18_wedding/sounds/motor.ogg";

    @Test
    void writesOneDescriptorPerPlayableFileAndSkipsEverythingElse(@TempDir Path root)
            throws IOException {
        var soundsDir = Files.createDirectories(root.resolve("sounds"));
        try (var in = SoundDescriptorTest.class.getResourceAsStream(FIXTURE)) {
            if (in == null) {
                throw new IOException("Missing bundled audio fixture: " + FIXTURE);
            }
            Files.copy(in, soundsDir.resolve("step.ogg"));
        }
        Files.writeString(soundsDir.resolve("notes.txt"), "not audio at all");

        var vfs = new Directory(root);
        try (var assembler = new RawModelAssembler(new RawModelSource(vfs), null, true,
                DefaultAnimationFilter.keepAll(), false)) {
            var sounds = assembler.writeSounds("sounds");

            assertEquals(1, sounds.size(), "the text file must be skipped, not rejected");
            var sound = sounds.get(0);
            assertEquals("step", sound.getName());
            assertTrue(sound.getChannels() > 0, "channels must come from the audio probe");
            assertTrue(sound.getSampleRate() > 0, "sample rate must come from the audio probe");
            assertTrue(sound.getSamples() > 0, "frame count must come from the audio probe");
            assertEquals(1, sound.getChunkIds().get(0), "dry runs hand out increasing fake stream ids");
            assertTrue(sound.getFirstPage().length() > 0,
                    "first_page must carry the Ogg header page instead of the old stream id field");
            assertTrue(sound.getEncoding().equals(SupportedAudioProbe.Encoding.OGG_VORBIS.name())
                            || sound.getEncoding().equals(SupportedAudioProbe.Encoding.OGG_OPUS.name()),
                    "unexpected encoding: " + sound.getEncoding());
        }
    }

    @Test
    void missingSoundDirectoryYieldsNoDescriptors(@TempDir Path root) throws IOException {
        var vfs = new Directory(root);
        try (var assembler = new RawModelAssembler(new RawModelSource(vfs), null, true,
                DefaultAnimationFilter.keepAll(), false)) {
            assertTrue(assembler.writeSounds("sounds").isEmpty(),
                    "models without sounds must not fail conversion");
        }
    }
}
