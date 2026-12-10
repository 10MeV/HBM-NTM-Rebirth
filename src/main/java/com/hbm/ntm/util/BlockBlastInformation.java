package com.hbm.ntm.util;

import com.hbm.ntm.item.LegacyStateBlockItem;
import java.math.BigDecimal;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Read the placed material selected by the item; registry setter inputs are not resistance values. */
public final class BlockBlastInformation {
    public static final String TOOLTIP_KEY = "tooltip.hbm_ntm_rebirth.blast_resistance";

    public static BlockState selectedState(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item)) return null;
        BlockState state = item instanceof LegacyStateBlockItem legacy ? legacy.stateForStack(stack) : item.getBlock().defaultBlockState();
        if (stack.hasTag() && stack.getTag().contains("BlockStateTag", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var tag = stack.getTag().getCompound("BlockStateTag");
            for (String key : tag.getAllKeys()) {
                Property<?> property = state.getBlock().getStateDefinition().getProperty(key);
                if (property != null) state = withProperty(state, property, tag.getString(key));
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
    }

    public static float resistance(ItemStack stack) {
        BlockState state = selectedState(stack);
        return state == null ? 0F : state.getExplosionResistance(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, null);
    }

    public static String format(float value) {
        if (Float.isInfinite(value)) return value > 0 ? "∞" : "-∞";
        if (Float.isNaN(value)) return "NaN";
        return new BigDecimal(Float.toString(value)).stripTrailingZeros().toPlainString();
    }

    public static void appendTooltip(ItemStack stack, List<Component> lines) {
        if (stack.getItem() instanceof BlockItem item && hasLegacyBlastTooltip(item)) {
            // ItemBlockBlastInfo used the block's no-coordinate getter, independent of item metadata/NBT.
            lines.add(Component.translatable(TOOLTIP_KEY, format(item.getBlock().getExplosionResistance())).withStyle(ChatFormatting.GOLD));
        }
    }

    private static boolean hasLegacyBlastTooltip(BlockItem item) {
        var id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(item.getBlock());
        if (id == null || !com.hbm.ntm.HbmNtm.MOD_ID.equals(id.getNamespace())) return false;
        // Exact ModBlocks registrations using ItemBlockBlastInfo, including ItemBlockColoredConcrete.
        // Similar materials, high resistance, stairs and slabs do not inherit tooltip eligibility.
        return switch (id.getPath()) {
            case "platemetal", "gravel_obsidian", "asphalt", "asphalt_light", "reinforced_brick",
                    "reinforced_glass", "reinforced_glass_pane", "reinforced_light", "reinforced_sand",
                    "reinforced_lamp_off", "reinforced_lamp_on", "reinforced_laminate", "reinforced_laminate_pane",
                    "reinforced_stone", "reinforced_ducrete", "concrete_smooth", "concrete_colored",
                    "concrete_colored_ext", "concrete", "concrete_asbestos", "concrete_rebar", "concrete_super",
                    "concrete_super_broken", "ducrete_smooth", "ducrete", "concrete_pillar", "brick_concrete",
                    "brick_concrete_mossy", "brick_concrete_cracked", "brick_concrete_broken", "brick_concrete_marked",
                    "brick_ducrete", "brick_obsidian", "brick_compound", "brick_light", "brick_fire",
                    "cmb_brick", "cmb_brick_reinforced", "vinyl_tile" -> true;
            default -> false;
        };
    }

    private BlockBlastInformation() {}
}
