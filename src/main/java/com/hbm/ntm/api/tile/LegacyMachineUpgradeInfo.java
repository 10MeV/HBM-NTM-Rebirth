package com.hbm.ntm.api.tile;

import static com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider.*;

import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.registries.ForgeRegistries;

/** Contextual descriptions shared by machines whose legacy provider only depended on type and tier. */
public final class LegacyMachineUpgradeInfo {
    private LegacyMachineUpgradeInfo() {
    }

    public static void append(BlockEntity machine, UpgradeType type, int level, List<Component> info) {
        var id = ForgeRegistries.BLOCKS.getKey(machine.getBlockState().getBlock());
        if (id == null) return;
        info.add(Component.literal(">>> ")
                .append(Component.translatable(machine.getBlockState().getBlock().getDescriptionId()))
                .append(" <<<").withStyle(ChatFormatting.YELLOW));
        switch (id.getPath()) {
            case "machine_flare" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.GREEN));
                }
                if (type == UpgradeType.EFFECT) {
                    info.add(Component.translatable(KEY_EFFICIENCY, "+" + (100 * level / 3) + "%").withStyle(ChatFormatting.GREEN));
                }
            }
            case "machine_liquefactor", "machine_solidifier" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                }
            }
            case "machine_pyrooven" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (Math.pow(level + 1, 2) * 100 - 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_SPEED, "x" + (2 * level + 1)).withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "x" + ((2 * level + 1) * (2 * level + 1))).withStyle(ChatFormatting.RED));
                }
            }
            case "machine_electrolyser" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_DELAY, "+" + (level > 0 ? 25 : 0) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_SPEED, "x" + (2 * level + 1)).withStyle(ChatFormatting.GREEN));
                }
            }
            case "furnace_iron" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 50 / 3) + "%").withStyle(ChatFormatting.GREEN));
                }
            }
            case "machine_arc_furnace" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (100 - 100 / (level * 2 + 1)) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + ((int) Math.pow(5, level) * 100 - 100) + "%").withStyle(ChatFormatting.RED));
                }
            }
            case "machine_assembly_factory", "machine_assembly_machine", "machine_chemical_factory", "machine_chemical_plant", "machine_precass", "machine_purex" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_SPEED, "+" + (level * 100 / 3) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_SPEED, "+" + (level * 100) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 1000 / 3) + "%").withStyle(ChatFormatting.RED));
                }
            }
            case "machine_centrifuge" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_SPEED, "x" + (1 + 5 * level)).withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 5000) + "%").withStyle(ChatFormatting.RED));
                }
            }
            case "machine_crystallizer" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.EFFECT) {
                    info.add(Component.translatable(KEY_EFFICIENCY, "x" + level).withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 200) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_SPEED, "x" + (2 * level + 1)).withStyle(ChatFormatting.GREEN));
                }
            }
            case "machine_cyclotron" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_COOLANT_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (level * 10) + "%").withStyle(ChatFormatting.GREEN));
                }
                if (type == UpgradeType.EFFECT) {
                    info.add(Component.translatable(KEY_COOLANT_CONSUMPTION, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                }
            }
            case "machine_exposure_chamber" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + ((level / 2) * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_DELAY, "+" + ((level / 2) * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_DELAY, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "x" + (2 * level + 1)).withStyle(ChatFormatting.RED));
                }
            }
            case "machine_mixer" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 300) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (level * 25) + "%").withStyle(ChatFormatting.GREEN));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_DELAY, "-" + (100 - 100 / (level + 1)) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "x" + (3 * level + 1)).withStyle(ChatFormatting.RED));
                }
            }
            case "machine_soldering_station" -> {
                if (type == UpgradeType.SPEED) {
                    info.add(Component.translatable(KEY_DELAY, "-" + (level * 100 / 6) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.POWER) {
                    info.add(Component.translatable(KEY_CONSUMPTION, "-" + (level * 100 / 6) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_DELAY, "+" + (level * 100 / 3) + "%").withStyle(ChatFormatting.RED));
                }
                if (type == UpgradeType.OVERDRIVE) {
                    info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
                    info.add(Component.translatable(KEY_SPEED, "+" + (level * 100) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "x" + (1 << level)).withStyle(ChatFormatting.RED));
                }
            }
            case "machine_turbofan" -> {
                if (type == UpgradeType.AFTERBURN) {
                    info.add(Component.translatable(KEY_EFFICIENCY, "+" + (level * 100 / 3) + "%").withStyle(ChatFormatting.GREEN));
                    info.add(Component.translatable(KEY_CONSUMPTION, "+" + (level * 100) + "%").withStyle(ChatFormatting.RED));
                }
            }
            default -> {
                // Callers only expose machines with a known legacy provider.
            }
        }
    }
}
