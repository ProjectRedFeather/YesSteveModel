package com.elfmcys.ysm.config;

import com.google.common.collect.Lists;

import java.util.ArrayList;
import java.util.List;

public class ServerConfig {
    private static final String FILE = "ysm-server.toml";
    private static final List<YsmConfig.Value<?>> VALUES = new ArrayList<>();

    public static YsmConfig.IntValue THREAD_COUNT;
    public static YsmConfig.IntValue BANDWIDTH_LIMIT;
    public static YsmConfig.BoolValue LOW_BANDWIDTH_USAGE;
    public static YsmConfig.BoolValue CAN_SWITCH_MODEL;
    public static YsmConfig.StrValue DEFAULT_MODEL_PATH;
    public static YsmConfig.StrValue DEFAULT_MODEL_TEXTURE;
    public static YsmConfig.StrListValue CLIENT_NOT_DISPLAY_MODEL_PATHS;

    public static void init() {
        DEFAULT_MODEL_PATH = YsmConfig.string("general.DefaultModelPath", "default",
                "The relative path of the default model when a player first enters the game", VALUES, FILE);
        DEFAULT_MODEL_TEXTURE = YsmConfig.string("general.DefaultModelTexture", "default",
                "The default model texture when a player first enters the game", VALUES, FILE);
        CAN_SWITCH_MODEL = YsmConfig.bool("general.CanSwitchModel", true,
                "Whether or not players are allowed to switch models", VALUES, FILE);
        CLIENT_NOT_DISPLAY_MODEL_PATHS = YsmConfig.stringList("general.ClientNotDisplayModelPaths",
                Lists.newArrayList(),
                "Relative model paths that are not displayed on the client model selection screen", VALUES, FILE);
        THREAD_COUNT = YsmConfig.integer("server_scheduler.ThreadCount", 0,
                "Concurrent level for processing models. Value 0 means AUTO.", VALUES, FILE);
        BANDWIDTH_LIMIT = YsmConfig.integer("server_scheduler.BandwidthLimit", 5,
                "Bandwidth limitation during distributing models to players.(In Mbps)", VALUES, FILE);
        LOW_BANDWIDTH_USAGE = YsmConfig.bool("server_scheduler.LowBandwidthUsage", false,
                "Suppress network synchronization of partial features to reduce bandwidth usage", VALUES, FILE);

        YsmConfig.load(FILE, VALUES);
    }
}
