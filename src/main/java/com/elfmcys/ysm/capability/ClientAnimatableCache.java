package com.elfmcys.ysm.capability;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.WeakHashMap;

public final class ClientAnimatableCache {
    private static final WeakHashMap<AbstractClientPlayer, PlayerAnimatableCapability> PLAYER_CACHE = new WeakHashMap<>();
    private static final WeakHashMap<Entity, VehicleAnimatableCapability> VEHICLE_CACHE = new WeakHashMap<>();
    private static final WeakHashMap<Projectile, ProjectileAnimatableCapability> PROJECTILE_CACHE = new WeakHashMap<>();

    private ClientAnimatableCache() {
    }

    public static PlayerAnimatableCapability getOrCreate(AbstractClientPlayer player) {
        return PLAYER_CACHE.computeIfAbsent(player, PlayerAnimatableCapability::new);
    }

    public static VehicleAnimatableCapability getOrCreate(Entity entity) {
        return VEHICLE_CACHE.computeIfAbsent(entity, VehicleAnimatableCapability::new);
    }

    public static ProjectileAnimatableCapability getOrCreate(Projectile projectile) {
        return PROJECTILE_CACHE.computeIfAbsent(projectile, ProjectileAnimatableCapability::new);
    }

    public static void clear() {
        PLAYER_CACHE.clear();
        VEHICLE_CACHE.clear();
        PROJECTILE_CACHE.clear();
    }
}
