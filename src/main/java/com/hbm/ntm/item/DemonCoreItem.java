package com.hbm.ntm.item;

import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class DemonCoreItem extends Item {
    public DemonCoreItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide && entity.onGround()) {
            var level = (net.minecraft.server.level.ServerLevel) entity.level();
            var source = level.damageSources().generic();
            var replacement = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollEntityActionTable(level,
                    new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                            "entities/actions/demon_core_close"), entity, source);
            if (replacement.isEmpty()) {
                entity.discard();
            } else {
                entity.setItem(replacement.get(0));
                replacement.stream().skip(1).forEach(stackOut -> HbmItemStackUtil.dropStack(level,
                        entity.getX(), entity.getY(), entity.getZ(), stackOut));
            }
            com.hbm.ntm.itempool.HbmItemPoolRegistry.rollEntityActionTable(level,
                    new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                            "entities/actions/demon_core_tool"), entity, source).forEach(stackOut ->
                    HbmItemStackUtil.dropStack(level, entity.getX(), entity.getY(), entity.getZ(), stackOut));
            return true;
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.hbm_ntm_rebirth.trait.drop").withStyle(ChatFormatting.RED));
    }
}
