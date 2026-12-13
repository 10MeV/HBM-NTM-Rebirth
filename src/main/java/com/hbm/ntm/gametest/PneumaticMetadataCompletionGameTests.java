package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageExporterBlockEntity;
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
import com.hbm.ntm.item.NuclearWasteItem;
import com.hbm.ntm.item.RBMKPelletItem;
import com.hbm.ntm.item.SirenCassetteItem;
import com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.satellite.SatelliteItem;
import com.hbm.ntm.sound.LegacySirenTrack;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import com.hbm.ntm.util.HbmItemStackUtil;
import com.hbm.ntm.util.LegacyPatternMatcher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class PneumaticMetadataCompletionGameTests {
    private PneumaticMetadataCompletionGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticMetadataCompletion")
    public static void pneumaticFilterPrototypesPreserveEveryRecognizedMetadataCarrier(GameTestHelper helper) {
        var container = (HbmFluidContainerItem) ModItems.CANISTER_FULL.get();
        ItemStack partialContainer = container.createFilledStack(HbmFluids.WATER, 17, 2);
        var samples = List.of(
                new Prototype("wand", wand(ConveyorWandType.DOUBLE), wand(ConveyorWandType.DOUBLE)),
                new Prototype("state block", LegacyStateBlockItem.createStack(
                        (LegacyStateBlockItem) ModBlocks.RAD_ABSORBER.get().asItem(), 1), LegacyStateBlockItem.createStack(
                        (LegacyStateBlockItem) ModBlocks.RAD_ABSORBER.get().asItem(), 1)),
                new Prototype("state multiblock", LegacyStateMultiblockBlockItem.createStack(
                        findItem(LegacyStateMultiblockBlockItem.class), 1), LegacyStateMultiblockBlockItem.createStack(
                        findItem(LegacyStateMultiblockBlockItem.class), 1)),
                new Prototype("satellite", SatelliteItem.stack(ModItems.SATELLITE.get(), SatelliteItem.Variant.RELAY),
                        SatelliteItem.stack(ModItems.SATELLITE.get(), SatelliteItem.Variant.RELAY)),
                new Prototype("drone", DroneItem.withType(new ItemStack(ModItems.DRONE.get()), DroneItem.DroneType.values()[1]),
                        DroneItem.withType(new ItemStack(ModItems.DRONE.get()), DroneItem.DroneType.values()[1])),
                new Prototype("duct", FluidDuctVariantBlockItem.createStack(findItem(FluidDuctVariantBlockItem.class), 8),
                        FluidDuctVariantBlockItem.createStack(findItem(FluidDuctVariantBlockItem.class), 8)),
                new Prototype("bedrock", BedrockOreItem.make(BedrockOreItem.BedrockOreGrade.values()[1], BedrockOreItem.BedrockOreType.HEAVY_METAL),
                        BedrockOreItem.make(BedrockOreItem.BedrockOreGrade.values()[1], BedrockOreItem.BedrockOreType.HEAVY_METAL)),
                new Prototype("mold", FoundryMoldItem.stackForId(19), FoundryMoldItem.stackForId(19)),
                new Prototype("fluid icon", FluidIconItem.make(HbmFluids.WATER, 123, 2), FluidIconItem.make(HbmFluids.WATER, 0)),
                new Prototype("fluid pipe", FluidPipeBlockItem.createStack(findItem(FluidPipeBlockItem.class), HbmFluids.WATER),
                        FluidPipeBlockItem.createStack(findItem(FluidPipeBlockItem.class), HbmFluids.WATER)),
                new Prototype("cassette", SirenCassetteItem.stackForTrack(ModItems.SIREN_TRACK.get(), LegacySirenTrack.values()[1]),
                        SirenCassetteItem.stackForTrack(ModItems.SIREN_TRACK.get(), LegacySirenTrack.values()[1])),
                new Prototype("fluid container", partialContainer, container.createFilledStack(HbmFluids.WATER)),
                new Prototype("waste damage", damaged(findItem(NuclearWasteItem.class), 4), damaged(findItem(NuclearWasteItem.class), 4)),
                new Prototype("pellet damage", damaged(findItem(RBMKPelletItem.class), 17), damaged(findItem(RBMKPelletItem.class), 17)));
        for (Prototype sample : samples) {
            sample.input().setCount(3);
            sample.expected().setCount(3);
            addBusinessNbt(sample.input());
            ItemStack before = sample.input().copy();
            ItemStack copy = HbmItemStackUtil.copyItemAndLegacyMetadata(sample.input());
            require(ItemStack.matches(copy, sample.expected()), sample.name() + " retains only canonical metadata and count");
            require(ItemStack.matches(before, sample.input()), sample.name() + " does not mutate its filter");
            require(ItemStack.matches(copy, HbmItemStackUtil.copyItemAndLegacyMetadata(copy)), sample.name() + " prototype is stable");
            require(LegacyPatternMatcher.hasLegacySubtypes(copy), sample.name() + " selects exact mode by default");
            require(LegacyPatternMatcher.matchesLegacyExact(sample.input(), copy), sample.name() + " exact matching ignores business NBT");
            require(!LegacyPatternMatcher.matchesLegacyExact(copy, new ItemStack(copy.getItem())), sample.name() + " differs from metadata zero");
        }
        require(!LegacyPatternMatcher.matchesLegacyExact(wand(ConveyorWandType.DOUBLE), wand(ConveyorWandType.EXPRESS)),
                "exact routing distinguishes different nonzero conveyor wand types");
        for (Item item : List.of(Items.IRON_PICKAXE, findItem(HbmInfiniteFluidItem.class), findItem(FluidPipeBlockItem.class))) {
            ItemStack input = new ItemStack(item);
            addBusinessNbt(input);
            ItemStack expected = new ItemStack(item);
            if (item == Items.IRON_PICKAXE) {
                input.setDamageValue(23);
                expected.setDamageValue(23);
            }
            if (item instanceof HbmInfiniteFluidItem) {
                input.getOrCreateTag().putString("hbm_fluid", HbmFluids.WATER.getName());
                input.getOrCreateTag().putInt("hbm_fluid_amount", 123);
                require(!LegacyPatternMatcher.hasLegacySubtypes(input), "infinite barrel fluid is business NBT, not legacy metadata");
            }
            require(ItemStack.matches(expected, HbmItemStackUtil.copyItemAndLegacyMetadata(input)),
                    "ordinary durability survives, unrelated NBT and implicit default metadata stay absent");
        }
        require(container.getFill(partialContainer) == 17 && container.getPressure(partialContainer) == 2,
                "normalization leaves the real container contents untouched");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticMetadataCompletion")
    public static void pneumaticExporterConsumesTypedClutterStockThroughRealCache(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos storagePos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos exporterPos = storagePos.east();
        level.setBlock(storagePos, ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(exporterPos, ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var storage = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(storagePos);
        var exporter = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(exporterPos);
        try {
            var container = (HbmFluidContainerItem) ModItems.CANISTER_FULL.get();
            var stock = List.of(wand(ConveyorWandType.DOUBLE), wand(ConveyorWandType.EXPRESS),
                    FluidIconItem.make(HbmFluids.WATER, 0), FoundryMoldItem.stackForId(19),
                    container.createFilledStack(HbmFluids.WATER), SatelliteItem.stack(ModItems.SATELLITE.get(), SatelliteItem.Variant.RELAY));
            for (int slot = 0; slot < stock.size(); slot++) {
                storage.getItems().setStackInSlot(slot, stock.get(slot).copy());
                ItemStack filter = slot == 2 ? FluidIconItem.make(HbmFluids.WATER, 321, 2)
                        : slot == 4 ? container.createFilledStack(HbmFluids.WATER, 11, 2) : stock.get(slot).copy();
                addBusinessNbt(filter);
                exporter.getItems().setStackInSlot(slot, filter);
            }
            storage.compair().setFill(4_000);
            PneumaticStorageClutterBlockEntity.serverTick(level, storagePos, storage.getBlockState(), storage);
            PneumaticStorageExporterBlockEntity.serverTick(level, exporterPos, exporter.getBlockState(), exporter);
            PneumaticNodespace.tick(level);
            PneumaticStorageClutterBlockEntity.serverTick(level, storagePos, storage.getBlockState(), storage);
            PneumaticStorageExporterBlockEntity.serverTick(level, exporterPos, exporter.getBlockState(), exporter);
            storage.updateMonitors();
            require(exporter.getPneumaticNet() != null && exporter.getPneumaticNet() == storage.getRelevantNetwork() && exporter.getCache() != null,
                    "adjacent native storage and exporter share a pneumatic network and registered cache");
            for (ItemStack prototype : stock) {
                var cached = exporter.getCache().getCacheSlots().get(PneumaticStackCache.StackIdentity.of(prototype));
                require(cached != null && cached.getStackSize() == 1, "real slot monitors expose each typed stock separately");
            }
            var config = exporter.saveWithoutMetadata();
            config.putInt("requestMode", PneumaticStorageExporterBlockEntity.MODE_FULL_REQUEST);
            exporter.load(config);
            exporter.doRequest(true);
            for (int slot = 0; slot < stock.size(); slot++) {
                require(ItemStack.matches(stock.get(slot), exporter.getItems().getStackInSlot(slot + 9)),
                        "full request outputs the correct canonical subtype in slot " + slot);
                require(storage.getItems().getStackInSlot(slot).isEmpty(), "cache request consumes the real clutter slot " + slot);
                require(exporter.getItems().getStackInSlot(slot).getTag().contains("business"), "request leaves the original manual filter untouched");
            }
            storage.updateMonitors();
            for (var cached : exporter.getCache().getCacheSlots().values()) {
                require(cached.getStackSize() == 0, "cache quantities follow real storage consumption");
            }
        } finally {
            storage.clearForRemoval();
            for (int slot = 0; slot < exporter.getItems().getSlots(); slot++) exporter.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(exporterPos, false);
            level.removeBlock(storagePos, false);
        }
        helper.succeed();
    }

    private static ItemStack wand(ConveyorWandType type) {
        return ConveyorWandItem.createStack(ModItems.CONVEYOR_WAND.get(), type, 1);
    }

    private static ItemStack damaged(Item item, int damage) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return stack;
    }

    private static <T extends Item> T findItem(Class<T> type) {
        return BuiltInRegistries.ITEM.stream().filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }

    private static void addBusinessNbt(ItemStack stack) {
        stack.getOrCreateTag().putString("business", "must not enter a source metadata-only prototype");
        stack.getOrCreateTag().putLong("energy", 7_000);
        stack.setHoverName(Component.literal("Named logistics filter"));
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private record Prototype(String name, ItemStack input, ItemStack expected) {
    }
}
