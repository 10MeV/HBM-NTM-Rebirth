package com.hbm.ntm.item;

import com.hbm.ntm.sound.LegacySoundPlayer;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Diamond branch of 1.7.10 WeaponSpecial. */
public class DiamondGavelItem extends HbmAbilitySwordItem {
    public DiamondGavelItem(Properties properties) {
        super(Tiers.DIAMOND, 7.0F, 0.0D, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ClientItemRendererBridge.accept("acceptDiamondGavel", consumer);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!target.level().isClientSide) {
            target.setHealth(target.getHealth() - target.getMaxHealth() / 3.0F);
            LegacySoundPlayer.playLegacyGavelWhack(target.level(), target.getX(), target.getY(), target.getZ(),
                    3.0F, 1.0F);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal("The joke! It makes sense now!!"));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("Deals as much damage as it needs to.").withStyle(ChatFormatting.BLUE));
    }
}
