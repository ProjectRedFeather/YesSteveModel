package com.elfmcys.ysm.capability;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

public final class ClientAnimatableCache {
    private static final WeakHashMap<AbstractClientPlayer, PlayerAnimatableCapability> PLAYER_CACHE = new WeakHashMap<>();
    private static final WeakHashMap<Entity, VehicleAnimatableCapability> VEHICLE_CACHE = new WeakHashMap<>();
    private static final WeakHashMap<Projectile, ProjectileAnimatableCapability> PROJECTILE_CACHE = new WeakHashMap<>();

    private ClientAnimatableCache() {
    }

    public static PlayerAnimatableCapability getOrCreate(AbstractClientPlayer player) {
        // 本地玩家死亡重生后 vanilla 会创建<b>新实例</b>（entity id 不变）。
        // AnimatableEntity#entity 是 final，旧能力对象永远指向已停止 tick 的
        // 旧实体：动画时钟停摆（模型僵在死亡瞬间的姿态），且模型仍按旧坐标提交
        // 渲染，在世界里留下一条拖影。WeakHashMap 靠 GC 回收，但渲染期间旧实体
        // 仍被强引用，所以必须在这里主动把状态迁移到新能力上并丢弃旧条目。
        PlayerAnimatableCapability migrated = migrateStaleLocalPlayer(player);
        var capability = PLAYER_CACHE.computeIfAbsent(player, PlayerAnimatableCapability::new);
        if (migrated != null) {
            capability.moveFrom(migrated);
        }
        return capability;
    }

    /**
     * 若缓存里存在与 {@code player} 同 id 但不同实例的本地玩家条目，
     * 说明玩家已重生被替换。取出旧能力（携带模型状态），并移除旧条目。
     *
     * @return 旧能力；无陈旧条目时返回 {@code null}
     */
    private static PlayerAnimatableCapability migrateStaleLocalPlayer(AbstractClientPlayer player) {
        if (!(player instanceof LocalPlayer)) {
            return null;
        }
        PlayerAnimatableCapability stale = null;
        Iterator<Map.Entry<AbstractClientPlayer, PlayerAnimatableCapability>> it =
                PLAYER_CACHE.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            var cachedPlayer = entry.getKey();
            if (cachedPlayer != player && cachedPlayer.getId() == player.getId()) {
                stale = entry.getValue();
                it.remove();
            }
        }
        return stale;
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
