package com.elfmcys.ysm.config;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.fabric.FabricEnv;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 轻量 TOML 配置系统，替代 NeoForge ModConfigSpec（Fabric 无对应物）。
 * 文件格式与 NeoForge 输出兼容：section 头、# 注释、key = value。
 * 保存时写回 NeoForge 风格，旧配置可直接迁移。
 */
public final class YsmConfig {

    public abstract static class Value<T> {
        final String key;
        final T defaultValue;
        final String comment;
        final List<Value<?>> owner;
        final String ownerFile;
        T value;

        Value(String key, T defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            this.key = key;
            this.defaultValue = defaultValue;
            this.comment = comment;
            this.value = defaultValue;
            this.owner = owner;
            this.ownerFile = ownerFile;
            owner.add(this);
        }

        public T get() {
            return value;
        }

        public void set(T newValue) {
            this.value = newValue;
        }

        /** 保存当前文件（所有共享同一文件的配置值）。 */
        public void save() {
            YsmConfig.save(owner);
        }

        abstract void parse(String raw);

        abstract String serialize();
    }

    public static final class BoolValue extends Value<Boolean> {
        public BoolValue(String key, boolean defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            super(key, defaultValue, comment, owner, ownerFile);
        }

        @Override
        void parse(String raw) {
            value = Boolean.parseBoolean(raw);
        }

        @Override
        String serialize() {
            return Boolean.toString(value);
        }
    }

    public static final class IntValue extends Value<Integer> {
        public IntValue(String key, int defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            super(key, defaultValue, comment, owner, ownerFile);
        }

        @Override
        void parse(String raw) {
            value = Integer.parseInt(raw);
        }

        @Override
        String serialize() {
            return Integer.toString(value);
        }
    }

    public static final class DoubleValue extends Value<Double> {
        public DoubleValue(String key, double defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            super(key, defaultValue, comment, owner, ownerFile);
        }

        @Override
        void parse(String raw) {
            value = Double.parseDouble(raw);
        }

        @Override
        String serialize() {
            return Double.toString(value);
        }
    }

    public static final class StrValue extends Value<String> {
        public StrValue(String key, String defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            super(key, defaultValue, comment, owner, ownerFile);
        }

        @Override
        void parse(String raw) {
            value = unquote(raw);
        }

        @Override
        String serialize() {
            return "\"" + value + "\"";
        }
    }

    public static final class StrListValue extends Value<List<String>> {
        public StrListValue(String key, List<String> defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            super(key, defaultValue, comment, owner, ownerFile);
        }

        @Override
        void parse(String raw) {
            var list = new ArrayList<String>();
            var body = raw.trim();
            if (body.startsWith("[")) {
                body = body.substring(1);
            }
            if (body.endsWith("]")) {
                body = body.substring(0, body.length() - 1);
            }
            for (var part : body.split(",")) {
                var item = unquote(part.trim());
                if (!item.isEmpty()) {
                    list.add(item);
                }
            }
            value = list;
        }

        @Override
        String serialize() {
            var sb = new StringBuilder("[");
            for (var i = 0; i < value.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append('"').append(value.get(i)).append('"');
            }
            return sb.append(']').toString();
        }
    }

    public static final class EnumValue<E extends Enum<E>> extends Value<E> {
        private final Class<E> type;

        public EnumValue(String key, Class<E> type, E defaultValue, String comment, List<Value<?>> owner, String ownerFile) {
            super(key, defaultValue, comment, owner, ownerFile);
            this.type = type;
        }

        @Override
        void parse(String raw) {
            value = Enum.valueOf(type, unquote(raw));
        }

        @Override
        String serialize() {
            return "\"" + value.name() + "\"";
        }
    }

    private YsmConfig() {
    }

    /** 加载指定文件（不存在则跳过，全部使用默认值）。 */
    public static void load(String fileName, List<Value<?>> values) {
        var file = FabricEnv.configDir().resolve(fileName);
        if (!Files.isRegularFile(file)) {
            return;
        }
        var byKey = new HashMap<String, String>();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String section = "";
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("[")) {
                    int end = line.indexOf(']');
                    section = end < 0 ? line.substring(1) : line.substring(1, end);
                    section = section.trim();
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq < 0) {
                    continue;
                }
                var key = section + "." + line.substring(0, eq).trim();
                var raw = line.substring(eq + 1).trim();
                byKey.put(key, raw);
            }
        } catch (IOException e) {
            YesSteveModel.LOGGER.error("Failed to read config {}", file, e);
            return;
        }
        for (var value : values) {
            var raw = byKey.get(value.key);
            if (raw != null) {
                try {
                    value.parse(raw);
                } catch (RuntimeException ignored) {
                    // 非法值保留默认
                }
            }
        }
    }

    /** 保存所有共享同一文件的值。 */
    public static void save(List<Value<?>> values) {
        if (values.isEmpty()) {
            return;
        }
        var file = FabricEnv.configDir().resolve(values.get(0).ownerFile);
        var sb = new StringBuilder();
        String currentSection = null;
        for (var v : values) {
            int dot = v.key.lastIndexOf('.');
            String section = dot < 0 ? "" : v.key.substring(0, dot);
            String name = dot < 0 ? v.key : v.key.substring(dot + 1);
            if (!section.equals(currentSection)) {
                currentSection = section;
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append('[').append(section).append("]\n");
            }
            if (v.comment != null && !v.comment.isEmpty()) {
                sb.append("\t#").append(v.comment).append('\n');
            }
            sb.append('\t').append(name).append(" = ").append(v.serialize()).append('\n');
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            YesSteveModel.LOGGER.error("Failed to save config {}", file, e);
        }
    }

    private static String unquote(String raw) {
        var s = raw.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    /** 便捷：创建并注册一个布尔值。 */
    public static BoolValue bool(String key, boolean defaultValue, String comment, List<Value<?>> owner, String file) {
        return new BoolValue(key, defaultValue, comment, owner, file);
    }

    public static IntValue integer(String key, int defaultValue, String comment, List<Value<?>> owner, String file) {
        return new IntValue(key, defaultValue, comment, owner, file);
    }

    public static DoubleValue decimal(String key, double defaultValue, String comment, List<Value<?>> owner, String file) {
        return new DoubleValue(key, defaultValue, comment, owner, file);
    }

    public static StrValue string(String key, String defaultValue, String comment, List<Value<?>> owner, String file) {
        return new StrValue(key, defaultValue, comment, owner, file);
    }

    public static StrListValue stringList(String key, List<String> defaultValue, String comment, List<Value<?>> owner, String file) {
        return new StrListValue(key, defaultValue, comment, owner, file);
    }

    public static <E extends Enum<E>> EnumValue<E> enumeration(String key, Class<E> type, E defaultValue,
                                                               String comment, List<Value<?>> owner, String file) {
        return new EnumValue<>(key, type, defaultValue, comment, owner, file);
    }
}
