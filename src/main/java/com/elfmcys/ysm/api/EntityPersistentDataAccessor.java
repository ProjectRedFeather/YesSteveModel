package com.elfmcys.ysm.api;

import net.minecraft.nbt.CompoundTag;

/**
 * Entity 的 YSM persistentData 访问接口。
 * 由 {@code EntityPersistentDataMixin} 实现；普通代码只能引用本接口，
 * 不能直接引用 mixin 类（Fabric 禁止）。
 */
public interface EntityPersistentDataAccessor {
    CompoundTag ysm$getPersistentData();
}
