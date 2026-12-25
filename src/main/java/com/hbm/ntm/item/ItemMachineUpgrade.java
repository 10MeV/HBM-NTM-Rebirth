package com.hbm.ntm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

public class ItemMachineUpgrade extends Item {
    private final UpgradeType type;
    private final int tier;

    public ItemMachineUpgrade(Properties properties, UpgradeType type, int tier) {
        super(properties.stacksTo(1));
        this.type = type;
        this.tier = Math.max(0, tier);
    }

    public UpgradeType getUpgradeType() {
        return type;
    }

    public int getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Boolean provided = DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.ClientMachineUpgradeTooltip.appendContextualInfo(this, tooltip,
                        flag.isAdvanced()));
        if (Boolean.TRUE.equals(provided)) {
            return;
        }
        super.appendHoverText(stack, level, tooltip, flag);
        appendDefaultInfo(type, tooltip);
    }

    /** The non-contextual descriptions from the legacy ItemMachineUpgrade. */
    public static void appendDefaultInfo(UpgradeType type, List<Component> tooltip) {
        switch (type) {
            case SMELTER -> appendMiningLaserInfo(tooltip, "Smelts blocks. Easy enough.");
            case SHREDDER -> appendMiningLaserInfo(tooltip, "Crunches ores");
            case CENTRIFUGE -> appendMiningLaserInfo(tooltip, "Hopefully self-explanatory");
            case CRYSTALLIZER -> appendMiningLaserInfo(tooltip, "Your new best friend");
            case SCREM -> appendMiningLaserInfo(tooltip, "It's like in Super Mario where all blocks are",
                    "actually Toads, but here it's Half-Life scientists", "and they scream. A lot.");
            case NULLIFIER -> appendMiningLaserInfo(tooltip,
                    "50% chance to override worthless items with /dev/zero",
                    "50% chance to move worthless items to /dev/null");
            case GAS_CENTRIFUGE -> {
                tooltip.add(Component.literal("Gas Centrifuge Upgrade").withStyle(ChatFormatting.RED));
                tooltip.add(Component.literal("Allows for total isotopic separation of HEUF6"));
                tooltip.add(Component.literal("also your centrifuge goes sicko mode").withStyle(ChatFormatting.YELLOW));
            }
            default -> {
            }
        }
    }

    private static void appendMiningLaserInfo(List<Component> tooltip, String... lines) {
        tooltip.add(Component.literal("Mining Laser Upgrade").withStyle(ChatFormatting.RED));
        for (String line : lines) {
            tooltip.add(Component.literal(line));
        }
    }

    public enum UpgradeType {
        SPEED,
        EFFECT,
        POWER,
        OVERDRIVE,
        AFTERBURN,
        FORTUNE,
        SMELTER,
        NULLIFIER,
        SHREDDER,
        CENTRIFUGE,
        GAS_CENTRIFUGE,
        CRYSTALLIZER,
        STACK,
        EJECTOR,
        SCREM
    }
}
