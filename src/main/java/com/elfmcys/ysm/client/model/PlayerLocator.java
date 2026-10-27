package com.elfmcys.ysm.client.model;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.geckolib3.geo.render.built.GeoLocator;
import com.elfmcys.ysm.geckolib3.geo.render.built.GeoLocatorType;
import net.minecraft.resources.Identifier;

public class PlayerLocator extends GeoLocatorType {
    private static PlayerLocator INSTANCE;

    public final GeoLocator head = register("Head");
    public final GeoLocator leftHandLocator = register("LeftHandLocator");
    public final GeoLocator rightHandLocator = register("RightHandLocator");
    public final GeoLocator backpackLocator = register("BackpackLocator");
    public final GeoLocator elytraLocator = register("ElytraLocator");
    public final GeoLocator pistolLocator = register("PistolLocator");
    public final GeoLocator rifleLocator = register("RifleLocator");
    public final GeoLocator leftWaistLocator = register("LeftWaistLocator");
    public final GeoLocator rightWaistLocator = register("RightWaistLocator");
    public final GeoLocator leftShoulderLocator = register("LeftShoulderLocator");
    public final GeoLocator rightShoulderLocator = register("RightShoulderLocator");
    public final GeoLocator bladeLocator = register("BladeLocator");
    public final GeoLocator sheathLocator = register("SheathLocator");
    public final GeoLocator passengerLocator = register("PassengerLocator");

    private PlayerLocator() {
        super(Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "player"));
    }

    public static void init() {
        if (INSTANCE == null) {
            synchronized (PlayerLocator.class) {
                if (INSTANCE == null) {
                    INSTANCE = new PlayerLocator();
                    // 外部注册插在这里：附属模组可往玩家定位器里加自己的 locator
                    YesSteveModel.postEvent(new com.elfmcys.ysm.api.model.v0.event.RegisterModelLocatorEvent(
                            com.elfmcys.ysm.api.model.v0.ModelKind.HUMANOID_FULL, INSTANCE::register));
                    INSTANCE.freeze();
                }
            }
        }
    }

    public static PlayerLocator get() {
        if (INSTANCE != null) {
            return INSTANCE;
        }
        throw new IllegalStateException("PlayerLocator has not been initialized");
    }
}
