package com.hbm.ntm.item;

import com.hbm.ntm.bullet.SednaDamageScaling;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class TurretBlockItem extends MultiblockBlockItem {
    public TurretBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        String id = ForgeRegistries.BLOCKS.getKey(getBlock()).getPath();
        if (id.equals("turret_arty") || id.equals("turret_himars") || id.equals("turret_fritz")) return;
        float base = SednaDamageScaling.turretBaseDamage(id);
        String damage = switch (id) {
            case "turret_tauon" -> base + "–" + (base + 20);
            case "turret_howard" -> base + "–" + (base + 10);
            case "turret_howard_damaged" -> base + "–" + (base + 5);
            default -> Float.toString(base);
        };
        tooltip.add(Component.translatable("gui.weapon.baseDamage").append(": " + damage)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ClientItemRendererBridge.accept("acceptTurret", consumer);
    }
}
