package com.elfmcys.ysm.format.schema.baked;

import com.elfmcys.ysm.buffer.ArrayBuffer;
import com.elfmcys.ysm.format.parser.SourcePrograms;
import com.elfmcys.ysm.natives.Blake3;
import com.elfmcys.ysm.proto.baked.asset.AssetManifest;
import mixel.common.ProgramOuterClass;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Assigns stable, 1-based ids to the Molang programs referenced by a baked animation, mirroring
 * upstream's {@code BakedProgramInput} table. Ids are deduplicated by program source, so a value
 * used in many keyframes is stored once.
 */
public final class BakedProgramTable {
    private final Map<String, Integer> bySource = new LinkedHashMap<>();
    private final List<AssetManifest.BakedProgramInput> inputs = new ArrayList<>();

    /** Registers a program and returns its id, reusing an existing entry for identical source. */
    public int idOf(ProgramOuterClass.Program program) {
        var source = SourcePrograms.text(program);
        return bySource.computeIfAbsent(source, this::register);
    }

    /** All table entries, in id order, ready to embed in {@code BakedAssetManifest.programs}. */
    public List<AssetManifest.BakedProgramInput> inputs() {
        return List.copyOf(inputs);
    }

    /** Resolves an id back to its program. */
    public ProgramOuterClass.Program program(int id) {
        if (id <= 0 || id > inputs.size()) {
            throw new IllegalArgumentException("Unknown baked program id: " + id);
        }
        return SourcePrograms.of(new String(inputs.get(id - 1).getProgramKey().array(),
                StandardCharsets.UTF_8));
    }

    public int size() {
        return inputs.size();
    }

    private int register(String source) {
        var bytes = source.getBytes(StandardCharsets.UTF_8);
        var id = inputs.size() + 1;
        inputs.add(AssetManifest.BakedProgramInput.newInstance()
                .setId(id)
                .setContentHash(Blake3.computeHash(ArrayBuffer.move(bytes)))
                .setByteLength(bytes.length)
                .setProgramKey(bytes));
        return id;
    }
}
