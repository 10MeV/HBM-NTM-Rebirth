package com.hbm.ntm.item;

import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.tags.FluidTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import java.util.List;

public class HbmRagItem extends Item {
    public HbmRagItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc.0"));
        tooltip.add(Component.translatable(getDescriptionId() + ".desc.1"));
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        var state = entity.level().getBlockState(entity.blockPosition());
        if (!entity.isRemoved() && entity.level() instanceof ServerLevel level
                && state.getBlock() instanceof LiquidBlock && state.getFluidState().is(FluidTags.WATER)) {
            var outputs = HbmItemPoolRegistry.rollItemActionTable(level, "rag_wet", stack, entity);
            if (outputs.isEmpty()) {
                entity.discard();
            } else {
                entity.setItem(outputs.get(0));
                for (int i = 1; i < outputs.size(); i++) {
                    HbmItemStackUtil.dropStack(level, entity.getX(), entity.getY(), entity.getZ(), outputs.get(i));
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            ItemStack consumed = stack.copy();
            stack.shrink(1);
            HbmItemStackUtil.giveOrDropAllAfterConsumption(player, stack, consumed,
                    HbmItemPoolRegistry.rollConsumptionTable(server, "rag_use", consumed, player));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
