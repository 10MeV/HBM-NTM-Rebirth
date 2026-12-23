package com.hbm.ntm.armor.jetpack;

import com.hbm.ntm.bullet.SednaDamageScaling;
import com.hbm.ntm.client.renderer.ModularJetpackRenderer;
import com.hbm.ntm.player.HbmPlayerProperties;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

public final class JetpackPartItem extends Item {
    public final JetpackPart part;

    public JetpackPartItem(JetpackPart part) {
        super(new Properties().stacksTo(1));
        this.part = part;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack pack = ModularJetpackItem.fromChest(chest);
        if (pack.isEmpty() || part.installed(pack)
                || (part == JetpackPart.EXTENSION_TANKS && JetpackPart.in(pack, JetpackPart.Slot.TANK) == null)) {
            return InteractionResultHolder.pass(held);
        }
        if (!level.isClientSide) {
            if (part.slot == JetpackPart.Slot.FLIGHT) HbmPlayerProperties.clearJetpackPresses(player);
            JetpackPart previous = JetpackPart.in(pack, part.slot);
            if (previous != null) pack.getOrCreateTag().remove(previous.key);
            if (part.slot == JetpackPart.Slot.TANK) ModularJetpackItem.setFuel(pack, 0);
            pack.getOrCreateTag().putBoolean(part.key, true);
            ModularJetpackItem.validateMode(pack);
            ModularJetpackItem.writeBack(chest, pack);
            if (!player.getAbilities().instabuild) {
                // Return the old part before vacating this hand, as in ejectAndReplace.
                if (previous != null) ModularJetpackItem.givePart(player, previous);
                held.shrink(1);
            }
            player.getInventory().setChanged();
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int lines = switch (part) {
            case THRUSTERS, THRUSTER_LARGE, WINGS_LMG, WINGS_HMG, WINGS_LASER, WINGS_ROCKET -> 3;
            case TANK_JETFUEL, TANK_KEROSENE, TANK_COALGAS, WINGS_BOMB -> 2;
            default -> 1;
        };
        for (int i = 0; i < lines; i++) {
            tooltip.add(Component.translatable(getDescriptionId() + ".desc" + i).withStyle(ChatFormatting.YELLOW));
        }
        var magazine = JetpackGuns.magazine(part);
        if (magazine != null) {
            float damage = SednaDamageScaling.jetpackBaseDamage(magazine);
            boolean twin = part == JetpackPart.WINGS_LMG || part == JetpackPart.WINGS_LASER;
            tooltip.add(Component.translatable("gui.weapon.baseDamage")
                    .append(": " + damage + (twin ? " × 2" : "")).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("jetpack.install").withStyle(ChatFormatting.GRAY));
        if (part == JetpackPart.EXTENSION_TANKS) {
            tooltip.add(Component.translatable("jetpack.requires_tank").withStyle(ChatFormatting.GRAY));
        } else if (part.slot == JetpackPart.Slot.TANK) {
            tooltip.add(Component.translatable("jetpack.replace_tank").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ModularJetpackRenderer.register(consumer);
    }
}
