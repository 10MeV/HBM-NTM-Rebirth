package com.hbm.ntm.block;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Source-shaped BlockSpeedyStairs for the legacy asphalt stair. */
public class LegacySpeedyStairsBlock extends StairBlock {
    public LegacySpeedyStairsBlock(BlockState baseState, Properties properties) { super(baseState, properties); }
    // The shared client PlayerTick START hook handles slabs/stair heights and
    // checks movement input; vanilla stepOn is not the legacy tick contract.
    @Override public void appendHoverText(ItemStack stack, @Nullable net.minecraft.world.level.BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.20d69c3a048e").withStyle(ChatFormatting.BLUE));
    }
}
