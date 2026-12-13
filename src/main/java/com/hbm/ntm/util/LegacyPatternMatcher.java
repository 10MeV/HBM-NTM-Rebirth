package com.hbm.ntm.util;

import com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.BedrockOreItem;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.item.DroneItem;
import com.hbm.ntm.item.FluidDuctVariantBlockItem;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.FluidPipeBlockItem;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.HbmFluidContainerItem;
import com.hbm.ntm.item.HbmInfiniteFluidItem;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.item.LegacyStateMultiblockBlockItem;
import com.hbm.ntm.satellite.SatelliteItem;
import com.hbm.ntm.item.NuclearWasteItem;
import com.hbm.ntm.item.RBMKPelletItem;
import com.hbm.ntm.item.SirenCassetteItem;
import com.hbm.ntm.sound.LegacySirenTrack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class LegacyPatternMatcher {
    public static final String MODE_EXACT = "exact";
    public static final String MODE_WILDCARD = "wildcard";
    public static final String MODE_BEDROCK = "bedrock";

    private final String[] modes;

    public LegacyPatternMatcher(int count) {
        this.modes = new String[count];
    }

    public void initPatternSmart(ItemStack stack, int slot) {
        if (slot < 0 || slot >= modes.length) {
            return;
        }
        if (stack.isEmpty()) {
            modes[slot] = null;
            return;
        }
        List<String> names = HbmItemStackUtil.getOreDictNames(stack);
        if (setFirstMatchingTag(names, slot, "ingot")) return;
        if (setFirstMatchingTag(names, slot, "block")) return;
        if (setFirstMatchingTag(names, slot, "dust")) return;
        if (setFirstMatchingTag(names, slot, "nugget")) return;
        if (setFirstMatchingTag(names, slot, "plate")) return;
        initPatternStandard(stack, slot);
    }

    public void initPatternStandard(ItemStack stack, int slot) {
        if (slot < 0 || slot >= modes.length) {
            return;
        }
        if (stack.isEmpty()) {
            modes[slot] = null;
        } else if (stack.getItem() instanceof BedrockOreItem) {
            modes[slot] = MODE_BEDROCK;
        } else if (hasLegacySubtypes(stack)) {
            modes[slot] = MODE_EXACT;
        } else {
            modes[slot] = MODE_WILDCARD;
        }
    }

    private boolean setFirstMatchingTag(List<String> names, int slot, String prefix) {
        for (String name : names) {
            if (tagMatchesPrefix(name, prefix)) {
                modes[slot] = name;
                return true;
            }
        }
        return false;
    }

    private static boolean tagMatchesPrefix(String name, String prefix) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null || !name.contains(":")) {
            return name.startsWith(prefix);
        }
        // Parent tags such as forge:ingots have no legacy ingot<Material> equivalent.
        // Reuse the recipe library's shape mapping, including block -> storage_blocks.
        return com.hbm.ntm.recipe.LegacyOreDictionaryMappings.legacyNamesForTag(id).stream()
                .anyMatch(legacyName -> legacyName.startsWith(prefix));
    }

    public void nextMode(ItemStack pattern, int slot) {
        if (slot < 0 || slot >= modes.length) {
            return;
        }
        if (pattern.isEmpty()) {
            modes[slot] = null;
            return;
        }
        String mode = modes[slot];
        if (mode == null) {
            modes[slot] = MODE_EXACT;
        } else if (MODE_EXACT.equals(mode)) {
            modes[slot] = pattern.getItem() instanceof BedrockOreItem ? MODE_BEDROCK : MODE_WILDCARD;
        } else if (MODE_BEDROCK.equals(mode)) {
            modes[slot] = MODE_WILDCARD;
        } else if (MODE_WILDCARD.equals(mode)) {
            List<String> names = HbmItemStackUtil.getOreDictNames(pattern);
            modes[slot] = names.isEmpty() ? MODE_EXACT : names.get(0);
        } else {
            List<String> names = HbmItemStackUtil.getOreDictNames(pattern);
            int index = names.indexOf(mode);
            modes[slot] = index >= 0 && index < names.size() - 1 ? names.get(index + 1) : MODE_EXACT;
        }
    }

    public boolean isValidForFilter(ItemStack filter, int slot, ItemStack input) {
        if (filter.isEmpty() || input.isEmpty()) {
            return false;
        }
        String mode = getMode(slot);
        if (mode == null) {
            mode = MODE_EXACT;
            modes[slot] = mode;
        }
        return switch (mode) {
            case MODE_EXACT -> matchesLegacyExact(input, filter);
            case MODE_WILDCARD -> ItemStack.isSameItem(input, filter);
            case MODE_BEDROCK -> ItemStack.isSameItem(input, filter)
                    && input.getItem() instanceof BedrockOreItem
                    && filter.getItem() instanceof BedrockOreItem
                    && BedrockOreItem.getGrade(input) == BedrockOreItem.getGrade(filter);
            default -> HbmItemStackUtil.getOreDictNames(input).contains(mode);
        };
    }

    public String getMode(int slot) {
        return slot >= 0 && slot < modes.length ? modes[slot] : null;
    }

    /**
     * Mirrors 1.7.10 {@code Item#getHasSubtypes()}, not modern durability.
     * Legacy metadata is now carried by damage, a state-backed block item, or
     * source-backed NBT replacement fields where 1.20.1 can no longer use
     * {@code ItemStack} damage for an item variant.  Ordinary NBT remains
     * deliberately excluded: 1.7.10 {@code isItemEqual} did not compare it.
     */
    public static boolean hasLegacySubtypes(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof LegacyStateBlockItem
                || stack.getItem() instanceof LegacyStateMultiblockBlockItem
                || stack.getItem() instanceof ConveyorWandItem
                || stack.getItem() instanceof SatelliteItem
                || stack.getItem() instanceof DroneItem
                || stack.getItem() instanceof FluidDuctVariantBlockItem
                || stack.getItem() instanceof NuclearWasteItem
                || stack.getItem() instanceof RBMKPelletItem
                || stack.getItem() instanceof BedrockOreItem
                || stack.getItem() instanceof FoundryMoldItem
                || stack.getItem() instanceof FluidIconItem
                || stack.getItem() instanceof FluidPipeBlockItem
                || stack.getItem() instanceof SirenCassetteItem
                || stack.getItem() instanceof HbmFluidContainerItem
                        && !(stack.getItem() instanceof HbmInfiniteFluidItem);
    }

    /** Equivalent to legacy {@code ItemStack#isItemEqual}: item plus legacy metadata, never arbitrary NBT. */
    public static boolean matchesLegacyExact(ItemStack input, ItemStack filter) {
        return !input.isEmpty() && !filter.isEmpty() && ItemStack.isSameItem(input, filter)
                && legacyMetadata(input) == legacyMetadata(filter);
    }

    /**
     * Runtime inverse of legacy metadata for a current registered item. Used by
     * source numeric-item-id interfaces such as RoR, whose subtype argument can
     * no longer be represented by modern durability. This does not resolve old
     * registry IDs or migrate saved inventories.
     */
    public static ItemStack stackWithLegacyMetadata(Item item, int metadata, int count) {
        if (item == null || count <= 0) return ItemStack.EMPTY;
        ItemStack result;
        if (item instanceof ConveyorWandItem) {
            ConveyorWandType[] types = ConveyorWandType.values();
            result = ConveyorWandItem.createStack(item, types[metadata >= 0 && metadata < types.length ? metadata : 0], count);
        } else if (item instanceof LegacyStateBlockItem stateItem) {
            ItemStack encoded = LegacyStateBlockItem.createStack(stateItem, metadata);
            result = LegacyStateBlockItem.createStack(stateItem, stateItem.getVariant(encoded));
        } else if (item instanceof LegacyStateMultiblockBlockItem stateItem) {
            ItemStack encoded = LegacyStateMultiblockBlockItem.createStack(stateItem, metadata);
            result = LegacyStateMultiblockBlockItem.createStack(stateItem, stateItem.getVariant(encoded));
        } else if (item instanceof SatelliteItem) {
            result = SatelliteItem.stack(item, SatelliteItem.Variant.byOrdinal(metadata));
        } else if (item instanceof DroneItem) {
            DroneItem.DroneType[] types = DroneItem.DroneType.values();
            result = DroneItem.withType(new ItemStack(item), types[metadata >= 0 && metadata < types.length ? metadata : 0]);
        } else if (item instanceof FluidDuctVariantBlockItem ductItem) {
            result = FluidDuctVariantBlockItem.createStack(ductItem, metadata);
        } else if (item instanceof BedrockOreItem) {
            // ItemBedrockOreNew encoded grade << 4 | type, with EnumUtil's safe modulo lookup.
            var grades = BedrockOreItem.BedrockOreGrade.values();
            var types = BedrockOreItem.BedrockOreType.values();
            result = BedrockOreItem.make(grades[Math.abs((metadata >> 4) % grades.length)],
                    types[(metadata & 15) % types.length]);
        } else if (item instanceof FoundryMoldItem) {
            ItemStack encoded = new ItemStack(item);
            encoded.getOrCreateTag().putInt("mold", metadata);
            result = FoundryMoldItem.stackFor(FoundryMoldItem.getMold(encoded));
        } else if (item instanceof FluidIconItem) {
            result = FluidIconItem.make(HbmFluids.fromId(metadata), 0);
        } else if (item instanceof FluidPipeBlockItem pipeItem) {
            result = FluidPipeBlockItem.createStack(pipeItem, HbmFluids.fromId(metadata));
        } else if (item instanceof SirenCassetteItem) {
            result = SirenCassetteItem.stackForTrack(item, LegacySirenTrack.byId(metadata));
        } else if (item instanceof HbmFluidContainerItem container && !(container instanceof HbmInfiniteFluidItem)) {
            result = container.createFilledStack(HbmFluids.fromId(metadata));
        } else {
            // Waste, RBMK pellets and ordinary durability still use raw damage.
            result = new ItemStack(item);
            if (metadata != 0 || result.isDamageableItem()) result.setDamageValue(metadata);
        }
        result.setCount(count);
        return result;
    }

    private static int legacyMetadata(ItemStack stack) {
        if (stack.getItem() instanceof ConveyorWandItem) {
            return ConveyorWandItem.getType(stack).ordinal();
        }
        if (stack.getItem() instanceof LegacyStateMultiblockBlockItem stateItem) {
            return stateItem.getVariant(stack);
        }
        if (stack.getItem() instanceof SatelliteItem) {
            return SatelliteItem.variantOf(stack).ordinal();
        }
        if (stack.getItem() instanceof DroneItem) {
            return DroneItem.typeOf(stack).ordinal();
        }
        if (stack.getItem() instanceof LegacyStateBlockItem stateItem) {
            return stateItem.getVariant(stack);
        }
        if (stack.getItem() instanceof FluidDuctVariantBlockItem ductItem) {
            return ductItem.getLegacyMetadata(stack);
        }
        if (stack.getItem() instanceof BedrockOreItem) {
            return BedrockOreItem.getGrade(stack).ordinal() << 4 | BedrockOreItem.getType(stack).ordinal();
        }
        if (stack.getItem() instanceof FoundryMoldItem) {
            return FoundryMoldItem.getMold(stack).id();
        }
        if (stack.getItem() instanceof FluidIconItem) {
            return FluidIconItem.getFluidType(stack).getId();
        }
        if (stack.getItem() instanceof FluidPipeBlockItem) {
            return FluidPipeBlockItem.getFluidType(stack).getId();
        }
        if (stack.getItem() instanceof SirenCassetteItem) {
            return SirenCassetteItem.track(stack).id();
        }
        if (stack.getItem() instanceof HbmFluidContainerItem container
                && !(container instanceof HbmInfiniteFluidItem)) {
            return container.getFirstFluidType(stack).getId();
        }
        return stack.getDamageValue();
    }

    /** Restores a synchronized or persisted legacy mode without bypassing this matcher. */
    public void setMode(int slot, String mode) {
        if (slot >= 0 && slot < modes.length) {
            modes[slot] = mode;
        }
    }

    public int getModeIndex(ItemStack pattern, int slot) {
        String mode = getMode(slot);
        if (mode == null || pattern.isEmpty()) {
            return -1;
        }
        List<String> options = modeOptions(pattern);
        int index = options.indexOf(mode);
        return index < 0 ? 0 : index;
    }

    public static String modeForIndex(ItemStack pattern, int index) {
        List<String> options = modeOptions(pattern);
        if (options.isEmpty()) {
            return null;
        }
        return options.get(Math.floorMod(index, options.size()));
    }

    public static List<String> modeOptions(ItemStack pattern) {
        if (pattern.isEmpty()) {
            return List.of();
        }
        List<String> options = new ArrayList<>();
        options.add(MODE_EXACT);
        if (pattern.getItem() instanceof BedrockOreItem) {
            options.add(MODE_BEDROCK);
        }
        options.add(MODE_WILDCARD);
        options.addAll(HbmItemStackUtil.getOreDictNames(pattern));
        return options;
    }

    public static Component label(String mode) {
        if (mode == null) {
            return Component.empty();
        }
        return switch (mode) {
            case MODE_EXACT -> Component.translatable("text.hbm_ntm_rebirth.af89ee0e0ac8");
            case MODE_WILDCARD -> Component.translatable("text.hbm_ntm_rebirth.60a4e6c508da");
            case MODE_BEDROCK -> Component.translatable("text.hbm_ntm_rebirth.6f151a6d9805");
            default -> Component.translatable("text.hbm_ntm_rebirth.faf475d685c4", mode);
        };
    }

    public void readFromNbt(CompoundTag tag) {
        for (int i = 0; i < modes.length; i++) {
            modes[i] = tag.contains("mode" + i) ? tag.getString("mode" + i) : null;
        }
    }

    public void writeToNbt(CompoundTag tag) {
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] != null) {
                tag.putString("mode" + i, modes[i]);
            }
        }
    }
}
