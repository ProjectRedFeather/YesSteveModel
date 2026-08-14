package com.elfmcys.ysm.config;

import java.util.List;

public class LoadingStateScreenConfig {
    public static YsmConfig.BoolValue DISABLE_LOADING_STATE_SCREEN;
    public static YsmConfig.EnumValue<Position> LOADING_STATE_POSITION;

    public static void init(List<YsmConfig.Value<?>> values, String file) {
        DISABLE_LOADING_STATE_SCREEN = YsmConfig.bool("loading_state_screen.DisableLoadingStateScreen", false,
                "Whether to disable loading state screen", values, file);
        LOADING_STATE_POSITION = YsmConfig.enumeration("loading_state_screen.LoadingStatePosition",
                Position.class, Position.TOP_CENTER, "Loading state screen position", values, file);
    }

    public enum Position {
        TOP_LEFT,
        TOP_CENTER,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_CENTER,
        BOTTOM_RIGHT
    }
}
