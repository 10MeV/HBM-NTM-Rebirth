package com.hbm.items.armor;

import com.hbm.ntm.armor.ArmorModItems;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Legacy package facade for the 1.7.10 revive armor module item.
 */
@Deprecated(forRemoval = false)
public class ItemModRevive extends ArmorModItems.Revive {
    public ItemModRevive(int durability) {
        super(new Item.Properties(), durability);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (stack.is(ModItems.SCRUMPY.get())) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.2bc854cae655").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.d4d1d1c57e17").withStyle(ChatFormatting.RED));
        }
        if (stack.is(ModItems.WILD_P.get())) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.2624a4bf1470").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.translatable("text.hbm_ntm_rebirth.bfa28dfd6058").withStyle(ChatFormatting.RED))
                    .append(Component.translatable("text.hbm_ntm_rebirth.c6af242493d1").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("text.hbm_ntm_rebirth.a592855d0508").withStyle(ChatFormatting.RED)));
        }
        tooltip.add(Component.empty());
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
