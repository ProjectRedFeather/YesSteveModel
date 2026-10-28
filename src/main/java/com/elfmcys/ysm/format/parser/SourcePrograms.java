package com.elfmcys.ysm.format.parser;

import mixel.common.ProgramOuterClass;

import java.util.List;

/**
 * Builds source-bearing {@code Program} envelopes for the in-Java Molang interpreter.
 *
 * <p>Ported from upstream {@code format/parser/SourcePrograms.java}. The wire envelope can also
 * carry engine bytecode, but this project never produces it: every execution field is written as
 * {@code Program{format = 0, source = <Molang text>}}, which is what the native legacy importer
 * emits as well.</p>
 */
public final class SourcePrograms {
    /** Statement separators recognised when deciding whether to append a terminating semicolon. */
    private static final String TRAILING_WHITESPACE = " \t\r\n";

    private SourcePrograms() {
    }

    public static ProgramOuterClass.Program of(String source) {
        return ProgramOuterClass.Program.newInstance()
                .setSource(source == null ? "" : source);
    }

    /** Joins statements the same way the native importer does, so both producers agree byte for byte. */
    public static ProgramOuterClass.Program statements(List<String> sources) {
        var combined = new StringBuilder();
        for (var source : sources) {
            var statement = source == null ? "" : source;
            combined.append(statement);
            var last = lastNonSeparator(statement);
            if (last < 0 || statement.charAt(last) != ';') {
                combined.append(';');
            }
            combined.append('\n');
        }
        return of(combined.toString());
    }

    /** Reads the Molang text back out of an envelope, tolerating bytecode payloads. */
    public static String text(ProgramOuterClass.Program program) {
        return program == null || !program.hasSource() ? "" : program.getSource();
    }

    /**
     * Splits a statement envelope back into its statements, the inverse of {@link #statements}.
     *
     * <p>{@link #statements} joins statements with {@code ;\n}; this trims that separator and drops
     * blank statements so a round trip yields the original list.</p>
     */
    public static List<String> split(ProgramOuterClass.Program program) {
        var text = text(program);
        if (text.isEmpty()) {
            return List.of();
        }
        var result = new java.util.ArrayList<String>();
        for (var line : text.split("\n")) {
            var statement = line.strip();
            if (statement.isEmpty()) {
                continue;
            }
            if (statement.endsWith(";")) {
                statement = statement.substring(0, statement.length() - 1);
            }
            result.add(statement);
        }
        return result;
    }

    private static int lastNonSeparator(String statement) {
        for (var index = statement.length() - 1; index >= 0; index--) {
            if (TRAILING_WHITESPACE.indexOf(statement.charAt(index)) < 0) {
                return index;
            }
        }
        return -1;
    }
}
