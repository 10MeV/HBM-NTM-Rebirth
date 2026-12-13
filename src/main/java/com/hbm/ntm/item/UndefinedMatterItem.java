package com.hbm.ntm.item;

import com.hbm.items.ItemCustomLore;
import com.hbm.ntm.client.UndefinedMatterClient;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The dynamic lore and hidden damage-99 name from legacy ItemCustomLore. */
public final class UndefinedMatterItem extends ItemCustomLore {
    private static final Component DEFAULT_SCRAMBLED_NAME = Component.literal("THE DEFAULT");

    public UndefinedMatterItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> UndefinedMatterClient.appendTooltip(tooltip));
    }

    @Override
    public Component getName(ItemStack stack) {
        // This is metadata on a non-damageable item, not durability.
        if (stack.hasTag() && stack.getTag().getInt("Damage") == 99) {
            Component name = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> UndefinedMatterClient::scrambledName);
            return name != null ? name : DEFAULT_SCRAMBLED_NAME;
        }
        return super.getName(stack);
    }
}
