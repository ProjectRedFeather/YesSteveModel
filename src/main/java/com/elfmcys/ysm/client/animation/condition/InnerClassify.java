package com.elfmcys.ysm.client.animation.condition;

import com.elfmcys.ysm.init.ModItemTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;

public class InnerClassify {
    private static final String EMPTY = "";

    public static String doClassifyTest(String extraPre, LivingEntity livingEntity, InteractionHand hand) {
        ItemStack itemInHand = livingEntity.getItemInHand(hand);
        String classify = getClassify(itemInHand);
        if (!classify.equals(EMPTY)) {
            return extraPre + classify;
        }
        return EMPTY;
    }

    public static String getClassify(ItemStack itemInHand) {
        // 26.3 移除了 AxeItem / ShovelItem / HoeItem / ShieldItem / BowItem 等具体工具类，
        // 工具身份改由 vanilla 的物品标签表达。这里统一改用 ItemTags 判定，
        // 既覆盖原版工具，也天然兼容模组工具。
        if (itemInHand.is(ItemTags.SWORDS) || itemInHand.is(ModItemTags.SWORDS)) {
            return "sword";
        }
        if (itemInHand.is(ItemTags.AXES) || itemInHand.is(ModItemTags.AXES)) {
            return "axe";
        }
        if (itemInHand.is(ItemTags.PICKAXES) || itemInHand.is(ModItemTags.PICKAXES)) {
            return "pickaxe";
        }
        if (itemInHand.is(ItemTags.SHOVELS) || itemInHand.is(ModItemTags.SHOVELS)) {
            return "shovel";
        }
        if (itemInHand.is(ItemTags.HOES) || itemInHand.is(ModItemTags.HOES)) {
            return "hoe";
        }
        if (itemInHand.is(ModItemTags.SHIELDS)) {
            return "shield";
        }
        if (itemInHand.is(ModItemTags.CROSSBOWS)) {
            return "crossbow";
        }
        if (itemInHand.is(ModItemTags.BOWS)) {
            return "bow";
        }
        if (itemInHand.is(ItemTags.FISHING_ENCHANTABLE) || itemInHand.is(ModItemTags.FISHING_RODS)) {
            return "fishing_rod";
        }
        // 对，就这个名字
        if (itemInHand.is(ItemTags.TRIDENT_ENCHANTABLE) || itemInHand.is(ModItemTags.TRIDENTS)) {
            return "spear";
        }
        if (itemInHand.is(ModItemTags.THROWABLE_POTION)) {
            return "throwable_potion";
        }
        return EMPTY;
    }
}
