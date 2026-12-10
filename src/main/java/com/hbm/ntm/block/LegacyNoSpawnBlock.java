package com.hbm.ntm.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/** The source BlockNoSpawn contract for ordinary concrete construction blocks. */
public class LegacyNoSpawnBlock extends Block {
    public LegacyNoSpawnBlock(Properties properties) {
        super(properties.isValidSpawn((state, level, pos, type) -> false));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip,
            TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tile.nospawn").withStyle(ChatFormatting.RED));
    }
}
