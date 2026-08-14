package com.elfmcys.ysm.config;

import java.util.List;

public class ExtraPlayerScreenConfig {
    public static YsmConfig.BoolValue DISABLE_PLAYER_RENDER;
    public static YsmConfig.IntValue PLAYER_POS_X;
    public static YsmConfig.IntValue PLAYER_POS_Y;
    public static YsmConfig.DoubleValue PLAYER_SCALE;
    public static YsmConfig.DoubleValue PLAYER_YAW_OFFSET;

    public static void init(List<YsmConfig.Value<?>> values, String file) {
        DISABLE_PLAYER_RENDER = YsmConfig.bool("extra_player_render.DisablePlayerRender", false,
                "Whether to display player", values, file);
        PLAYER_POS_X = YsmConfig.integer("extra_player_render.PlayerPosX", 10,
                "Player position x in screen", values, file);
        PLAYER_POS_Y = YsmConfig.integer("extra_player_render.PlayerPosY", 10,
                "Player position y in screen", values, file);
        PLAYER_SCALE = YsmConfig.decimal("extra_player_render.PlayerScale", 40,
                "Player scale in screen", values, file);
        PLAYER_YAW_OFFSET = YsmConfig.decimal("extra_player_render.PlayerYawOffset", 5,
                "Player yaw offset in screen", values, file);
    }
}
