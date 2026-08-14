package com.elfmcys.ysm.config;

import com.elfmcys.ysm.network.session.SessionMode;

import java.util.ArrayList;
import java.util.List;

public class ClientConfig {
    private static final String FILE = "ysm-client.toml";
    private static final List<YsmConfig.Value<?>> VALUES = new ArrayList<>();

    public static YsmConfig.BoolValue DISCLAIMER_SHOW;
    public static YsmConfig.BoolValue PRINT_ANIMATION_ROULETTE_MSG;
    public static YsmConfig.BoolValue DISABLE_SELF_MODEL;
    public static YsmConfig.BoolValue DISABLE_OTHER_MODEL;
    public static YsmConfig.BoolValue DISABLE_SELF_HANDS;
    public static YsmConfig.BoolValue DISABLE_PROJECTILE_MODEL;
    public static YsmConfig.BoolValue DISABLE_VEHICLE_MODEL;
    public static YsmConfig.BoolValue DISABLE_EXTERNAL_FIRST_PERSON_ANIM;
    public static YsmConfig.BoolValue USE_COMPATIBILITY_RENDERER;
    public static YsmConfig.DoubleValue SOUND_VOLUME;
    public static YsmConfig.BoolValue SHOW_MODEL_ID_FIRST;
    public static YsmConfig.BoolValue PIN_ALL_SESSION_MODELS;
    public static YsmConfig.EnumValue<SessionMode> NETWORK_SESSION_MODE;

    public static void init() {
        DISCLAIMER_SHOW = YsmConfig.bool("general.DisclaimerShow", true,
                "Whether to display disclaimer GUI", VALUES, FILE);
        PRINT_ANIMATION_ROULETTE_MSG = YsmConfig.bool("general.PrintAnimationRouletteMsg", false,
                "Whether to print animation roulette play message", VALUES, FILE);
        DISABLE_SELF_MODEL = YsmConfig.bool("general.DisableSelfModel", false,
                "Prevents rendering of self player's model", VALUES, FILE);
        DISABLE_OTHER_MODEL = YsmConfig.bool("general.DisableOtherModel", false,
                "Prevents rendering of other player's model", VALUES, FILE);
        DISABLE_SELF_HANDS = YsmConfig.bool("general.DisableSelfHands", false,
                "Prevents rendering of self player's hand", VALUES, FILE);
        DISABLE_PROJECTILE_MODEL = YsmConfig.bool("general.DisableProjectileModel", false,
                "Prevents rendering of projectile model", VALUES, FILE);
        DISABLE_VEHICLE_MODEL = YsmConfig.bool("general.DisableVehicleModel", false,
                "Prevents rendering of vehicle model", VALUES, FILE);
        DISABLE_EXTERNAL_FIRST_PERSON_ANIM = YsmConfig.bool("general.DisableExternalFirstPersonAnim", false,
                "Disable first person animation from other mods.", VALUES, FILE);
        USE_COMPATIBILITY_RENDERER = YsmConfig.bool("general.UseCompatibilityRenderer", false,
                "If rendering errors occur, try turning on this.", VALUES, FILE);
        SOUND_VOLUME = YsmConfig.decimal("general.SoundVolume", 100.0,
                "The amount of volume when the animation is played.", VALUES, FILE);
        SHOW_MODEL_ID_FIRST = YsmConfig.bool("general.ShowModelIdFirst", false,
                "Whether to display model ID first in the model selection screen, instead of the model name filled in by the model author.",
                VALUES, FILE);
        PIN_ALL_SESSION_MODELS = YsmConfig.bool("general.PinAllSessionModels", false,
                "Ignore the 50-model preload limit for the current server session.", VALUES, FILE);
        NETWORK_SESSION_MODE = YsmConfig.enumeration("network.SessionMode", SessionMode.class, SessionMode.AUTO,
                "Selects the remote player-state session. AUTO prefers a compatible game server, then a backend.",
                VALUES, FILE);

        ExtraPlayerScreenConfig.init(VALUES, FILE);
        LoadingStateScreenConfig.init(VALUES, FILE);

        YsmConfig.load(FILE, VALUES);
    }
}
