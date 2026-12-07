package com.hbm.ntm.block;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RotatedPillarBlock;

/** Source BlockRotatablePillar, with ItemBlockBlastInfo's concrete-pillar tooltip. */
public final class LegacyRotatablePillarBlock extends RotatedPillarBlock {
    private final boolean blastInfo;

    public LegacyRotatablePillarBlock(Properties properties, boolean blastInfo) {
        super(properties);
        this.blastInfo = blastInfo;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (blastInfo) {
            tooltip.add(Component.literal("Blast Resistance: " + getExplosionResistance()).withStyle(ChatFormatting.GOLD));
        }
    }
}
