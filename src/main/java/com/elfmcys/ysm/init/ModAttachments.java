package com.elfmcys.ysm.init;

import com.elfmcys.ysm.capability.AuthModelsCapability;
import com.elfmcys.ysm.capability.ModelInfoCapability;
import com.elfmcys.ysm.capability.ProjectileModelInfoCapability;
import com.elfmcys.ysm.capability.StarModelsCapability;
import com.elfmcys.ysm.capability.VehicleModelInfoCapability;
import com.elfmcys.ysm.api.EntityPersistentDataAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Fabric 版 attachment 注册表：替代 NeoForge AttachmentType。
 * 运行时用 WeakHashMap 缓存 capability 实例；存档数据经
 * {@link com.elfmcys.ysm.api.EntityPersistentDataAccessor} 的 persistentData 保存/恢复。
 */
public final class ModAttachments {
    private static final String KEY_MODEL_INFO = "model_info";
    private static final String KEY_AUTH_MODELS = "auth_models";
    private static final String KEY_STAR_MODELS = "star_models";
    private static final String KEY_VEHICLE_MODEL_INFO = "vehicle_model_info";
    private static final String KEY_PROJECTILE_MODEL_INFO = "projectile_model_info";

    private static final Map<Entity, ModelInfoCapability> MODEL_INFO = new WeakHashMap<>();
    private static final Map<Player, AuthModelsCapability> AUTH_MODELS = new WeakHashMap<>();
    private static final Map<Player, StarModelsCapability> STAR_MODELS = new WeakHashMap<>();
    private static final Map<Entity, VehicleModelInfoCapability> VEHICLE_MODEL_INFO = new WeakHashMap<>();
    private static final Map<Projectile, ProjectileModelInfoCapability> PROJECTILE_MODEL_INFO = new WeakHashMap<>();

    private ModAttachments() {
    }

    /** Fabric 入口调用（无注册工作，保留语义）。 */
    public static void init() {
    }

    public static ModelInfoCapability getModelInfo(Player player) {
        return MODEL_INFO.computeIfAbsent(player, p -> {
            var cap = new ModelInfoCapability();
            var tag = persistentData(p).getCompoundOrEmpty(KEY_MODEL_INFO);
            if (!tag.isEmpty()) {
                cap.deserializeNBT(tag);
            }
            return cap;
        });
    }

    public static AuthModelsCapability getAuthModels(Player player) {
        return AUTH_MODELS.computeIfAbsent(player, p -> {
            var cap = new AuthModelsCapability();
            var wrapper = persistentData(p).getCompoundOrEmpty(KEY_AUTH_MODELS);
            if (wrapper.contains("list")) {
                cap.deserializeNBT(wrapper.getListOrEmpty("list"));
            }
            return cap;
        });
    }

    public static StarModelsCapability getStarModels(Player player) {
        return STAR_MODELS.computeIfAbsent(player, p -> {
            var cap = new StarModelsCapability();
            var wrapper = persistentData(p).getCompoundOrEmpty(KEY_STAR_MODELS);
            if (wrapper.contains("list")) {
                cap.deserializeNBT(wrapper.getListOrEmpty("list"));
            }
            return cap;
        });
    }

    public static VehicleModelInfoCapability getVehicleModelInfo(Entity entity) {
        return VEHICLE_MODEL_INFO.computeIfAbsent(entity, e -> {
            var cap = new VehicleModelInfoCapability();
            var tag = persistentData(e).getCompoundOrEmpty(KEY_VEHICLE_MODEL_INFO);
            if (!tag.isEmpty()) {
                cap.deserializeNBT(tag);
            }
            return cap;
        });
    }

    public static ProjectileModelInfoCapability getProjectileModelInfo(Projectile projectile) {
        return PROJECTILE_MODEL_INFO.computeIfAbsent(projectile, p -> {
            var cap = new ProjectileModelInfoCapability();
            var tag = persistentData(p).getCompoundOrEmpty(KEY_PROJECTILE_MODEL_INFO);
            if (!tag.isEmpty()) {
                cap.deserializeNBT(tag);
            }
            return cap;
        });
    }

    /** 实体存档保存时收集所有 attachment 数据。 */
    public static CompoundTag saveTo(Entity entity) {
        CompoundTag data = null;
        if (entity instanceof Player player) {
            var model = MODEL_INFO.get(player);
            if (model != null) {
                data = data == null ? new CompoundTag() : data;
                data.put(KEY_MODEL_INFO, model.serializeNBT());
            }
            var auth = AUTH_MODELS.get(player);
            if (auth != null) {
                data = data == null ? new CompoundTag() : data;
                var wrapper = new CompoundTag();
                wrapper.put("list", auth.serializeNBT());
                data.put(KEY_AUTH_MODELS, wrapper);
            }
            var star = STAR_MODELS.get(player);
            if (star != null) {
                data = data == null ? new CompoundTag() : data;
                var wrapper = new CompoundTag();
                wrapper.put("list", star.serializeNBT());
                data.put(KEY_STAR_MODELS, wrapper);
            }
        }
        var vehicle = VEHICLE_MODEL_INFO.get(entity);
        if (vehicle != null) {
            data = data == null ? new CompoundTag() : data;
            data.put(KEY_VEHICLE_MODEL_INFO, vehicle.serializeNBT());
        }
        if (entity instanceof Projectile projectile) {
            var projectileInfo = PROJECTILE_MODEL_INFO.get(projectile);
            if (projectileInfo != null) {
                data = data == null ? new CompoundTag() : data;
                data.put(KEY_PROJECTILE_MODEL_INFO, projectileInfo.serializeNBT());
            }
        }
        return data;
    }

    /** 实体存档读取后清除缓存（下次 getXxx 时从 persistentData 重建）。 */
    public static void loadFrom(Entity entity) {
        if (entity instanceof Player player) {
            MODEL_INFO.remove(player);
            AUTH_MODELS.remove(player);
            STAR_MODELS.remove(player);
        }
        VEHICLE_MODEL_INFO.remove(entity);
        if (entity instanceof Projectile projectile) {
            PROJECTILE_MODEL_INFO.remove(projectile);
        }
    }

    private static CompoundTag persistentData(Entity entity) {
        return ((EntityPersistentDataAccessor) (Object) entity).ysm$getPersistentData();
    }
}