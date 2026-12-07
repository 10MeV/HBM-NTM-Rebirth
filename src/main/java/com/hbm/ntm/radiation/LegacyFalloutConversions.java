package com.hbm.ntm.radiation;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.CrashedBombBlock;
import com.hbm.ntm.block.CrashedBombType;
import com.hbm.ntm.block.LegacyGlyphidSpawnerBlock;
import com.hbm.ntm.block.LegacyDeadPlantBlock;
import com.hbm.ntm.block.LegacyTntBaseBlock;
import com.hbm.ntm.block.LegacySellafieldBlock;
import com.hbm.ntm.block.LegacySellafieldSlakedBlock;
import com.hbm.ntm.block.FluidDuctBoxBlock;
import com.hbm.ntm.block.conveyor.ConveyorBlock;
import com.hbm.ntm.block.conveyor.LiftConveyorBlock;
import com.hbm.ntm.block.conveyor.ChuteConveyorBlock;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.blocks.generic.BlockAbsorber;
import com.hbm.ntm.block.BalefireBlock;
import com.hbm.ntm.block.CableDiodeBlock;
import com.hbm.ntm.block.ConcreteColoredBlock;
import com.hbm.ntm.block.ConcreteColoredExtBlock;
import com.hbm.ntm.block.DecoCrtBlock;
import com.hbm.ntm.block.DecoToasterBlock;
import com.hbm.ntm.block.FalloutLayerBlock;
import com.hbm.ntm.block.FissureBombBlock;
import com.hbm.ntm.block.FluidDuctGaugeBlock;
import com.hbm.ntm.block.FluidDuctPaintableBlock;
import com.hbm.ntm.block.FluidDuctPaintableExhaustBlock;
import com.hbm.ntm.block.FluidPipeAnchorBlock;
import com.hbm.ntm.block.FluidPipeBlock;
import com.hbm.ntm.block.FluidValveBlock;
import com.hbm.ntm.block.ICFAssembledBlock;
import com.hbm.ntm.block.LegacyBasaltOreBlock;
import com.hbm.ntm.block.LegacyBiomeStoneBlock;
import com.hbm.ntm.block.LegacyChainBlock;
import com.hbm.ntm.block.LegacyCokeBlock;
import com.hbm.ntm.block.LegacyDemonLampBlock;
import com.hbm.ntm.block.LegacyDirectionalShapeBlock;
import com.hbm.ntm.block.LegacyFileCabinetBlock;
import com.hbm.ntm.block.LegacyFissureBlock;
import com.hbm.ntm.block.LegacyGenericRailBlock;
import com.hbm.ntm.block.LegacyGrateBlock;
import com.hbm.ntm.block.LegacyLayeringBlock;
import com.hbm.ntm.block.LegacyLightstoneBlock;
import com.hbm.ntm.block.LegacyMetalFenceBlock;
import com.hbm.ntm.block.LegacyModDoorBlock;
import com.hbm.ntm.block.LegacyMultiSlabBlock;
import com.hbm.ntm.block.LegacyRotatablePillarBlock;
import com.hbm.ntm.block.LegacySpotlightBlock;
import com.hbm.ntm.block.LegacySteelTrapdoorBlock;
import com.hbm.ntm.block.LegacyTaintBlock;
import com.hbm.ntm.block.LegacyUberConcreteBlock;
import com.hbm.ntm.block.LegacyVinylTileBlock;
import com.hbm.ntm.block.LegacyVolcanoCoreBlock;
import com.hbm.ntm.block.LegacyWoodStructureBlock;
import com.hbm.ntm.block.MassStorageBlock;
import com.hbm.ntm.block.Mk2PileDeviceBlock;
import com.hbm.ntm.block.Mk2PileStructureBlock;
import com.hbm.ntm.block.PWRAssembledBlock;
import com.hbm.ntm.block.PlatemetalBlock;
import com.hbm.ntm.block.PneumaticTubePaintableBlock;
import com.hbm.ntm.block.PowerDetectorBlock;
import com.hbm.ntm.block.PoweredRedCableBlock;
import com.hbm.ntm.block.RBMKRadiatingDebrisBlock;
import com.hbm.ntm.block.RadioboxBlock;
import com.hbm.ntm.block.RedCableBoxBlock;
import com.hbm.ntm.block.RedCableGaugeBlock;
import com.hbm.ntm.block.RedCablePaintableBlock;
import com.hbm.ntm.block.SealControllerBlock;
import com.hbm.ntm.block.SoyuzCapsuleBlock;
import com.hbm.ntm.block.SteelScaffoldBlock;
import com.hbm.ntm.block.WatzEndBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;

public final class LegacyFalloutConversions {
    private static final String CONFIG_FOLDER = "hbmConfig";
    private static final String CONFIG_FILE = "hbmFallout.json";
    private static final String TEMPLATE_FILE = "_hbmFallout.json";
    private static final double WOOD_EFFECT_RANGE = 65.0D;
    private static final java.util.Set<String> LEGACY_HBM_STATE_FAMILIES = java.util.Set.of(
            "hbm:tile.block_cap", "hbm:tile.ore_meteor", "hbm:tile.stone_resource", "hbm:tile.sand_mix",
            "hbm:tile.plant_flower", "hbm:tile.icf_laser_component", "hbm:tile.fusion_component",
            "hbm:tile.icf_component", "hbm:tile.machine_rtg_grey", "hbm:tile.plant_reeds",
            "hbm:tile.ore_copper", "hbm:tile.tnt_ntm", "hbm:tile.crashed_bomb", "hbm:tile.plant_dead",
            "hbm:tile.plant_tall", "hbm:tile.stalactite", "hbm:tile.stalagmite", "hbm:tile.block_slag");
    private static final java.util.Set<String> LEGACY_VANILLA_SUBTYPE_FAMILIES = java.util.Set.of(
            "minecraft:wool", "minecraft:stained_hardened_clay", "minecraft:stained_glass", "minecraft:stained_glass_pane",
            "minecraft:carpet", "minecraft:stonebrick", "minecraft:sandstone", "minecraft:monster_egg",
            "minecraft:red_flower", "minecraft:yellow_flower", "minecraft:tallgrass", "minecraft:sapling",
            "minecraft:quartz_block", "minecraft:cobblestone_wall",
            "minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:farmland", "minecraft:nether_wart",
            "minecraft:cactus", "minecraft:reeds", "minecraft:melon_stem", "minecraft:pumpkin_stem",
            "minecraft:cocoa", "minecraft:cauldron", "minecraft:redstone_wire",
            "minecraft:light_weighted_pressure_plate", "minecraft:heavy_weighted_pressure_plate",
            "minecraft:stone_pressure_plate", "minecraft:wooden_pressure_plate", "minecraft:hay_block",
            "minecraft:pumpkin", "minecraft:lit_pumpkin", "minecraft:anvil", "minecraft:end_portal_frame");
    private static final java.util.Set<String> LEGACY_VANILLA_DEVICE_FAMILIES = java.util.Set.of(
            "minecraft:stone_button", "minecraft:wooden_button", "minecraft:lever", "minecraft:chest",
            "minecraft:trapped_chest", "minecraft:ender_chest", "minecraft:ladder", "minecraft:wall_sign",
            "minecraft:dispenser", "minecraft:dropper", "minecraft:piston", "minecraft:sticky_piston", "minecraft:piston_head",
            "minecraft:hopper", "minecraft:command_block", "minecraft:daylight_detector", "minecraft:fence",
            "minecraft:nether_brick_fence", "minecraft:glass_pane", "minecraft:iron_bars", "minecraft:fence_gate",
            "minecraft:standing_sign", "minecraft:trapdoor", "minecraft:rail", "minecraft:golden_rail",
            "minecraft:activator_rail", "minecraft:detector_rail", "minecraft:torch", "minecraft:tnt",
            "minecraft:tripwire_hook", "minecraft:tripwire", "minecraft:vine");
    // 1.20 removed Material. These source-audited tags restore the material
    // matches for the ores/blocks tab without guessing from map colour or tools.
    private static final TagKey<Block> ROCK_MATERIAL = falloutMaterial("rock");
    private static final TagKey<Block> IRON_MATERIAL = falloutMaterial("iron");
    private static final TagKey<Block> GROUND_MATERIAL = falloutMaterial("ground");
    private static final TagKey<Block> SAND_MATERIAL = falloutMaterial("sand");
    private static final TagKey<Block> WOOD_MATERIAL = falloutMaterial("wood");
    private static final TagKey<Block> LEAVES_MATERIAL = falloutMaterial("leaves");
    private static final TagKey<Block> PLANTS_MATERIAL = falloutMaterial("plants");
    private static final TagKey<Block> VANILLA_MATERIAL_DOMAIN = falloutMaterial("vanilla/source_domain");
    private static final java.util.Map<String, TagKey<Block>> VANILLA_MATERIALS = java.util.stream.Stream.of(
            "grass", "ground", "wood", "rock", "iron", "anvil", "water", "lava", "leaves", "plants", "vine",
            "sponge", "cloth", "fire", "sand", "circuits", "carpet", "redstonelight", "tnt", "coral", "ice",
            "packedice", "snow", "craftedsnow", "cactus", "clay", "gourd", "dragonegg", "portal", "cake", "web",
            "air", "glass", "piston").collect(java.util.stream.Collectors.toUnmodifiableMap(
                    Function.identity(), material -> falloutMaterial("vanilla/" + material)));
    private static final java.util.Set<String> REVIEWED_VANILLA_FAMILIES = java.util.Set.of(
            "minecraft:acacia_stairs",
            "minecraft:bed",
            "minecraft:birch_stairs",
            "minecraft:brewing_stand",
            "minecraft:brick_stairs",
            "minecraft:brown_mushroom_block",
            "minecraft:cake",
            "minecraft:dark_oak_stairs",
            "minecraft:dirt",
            "minecraft:double_plant",
            "minecraft:double_stone_slab",
            "minecraft:double_wooden_slab",
            "minecraft:flower_pot",
            "minecraft:furnace",
            "minecraft:iron_door",
            "minecraft:jukebox",
            "minecraft:jungle_stairs",
            "minecraft:lit_furnace",
            "minecraft:lit_redstone_lamp",
            "minecraft:lit_redstone_ore",
            "minecraft:nether_brick_stairs",
            "minecraft:noteblock",
            "minecraft:oak_stairs",
            "minecraft:powered_repeater",
            "minecraft:quartz_stairs",
            "minecraft:red_mushroom_block",
            "minecraft:redstone_lamp",
            "minecraft:redstone_ore",
            "minecraft:redstone_torch",
            "minecraft:sandstone_stairs",
            "minecraft:spruce_stairs",
            "minecraft:stone_brick_stairs",
            "minecraft:stone_slab",
            "minecraft:stone_stairs",
            "minecraft:unlit_redstone_torch",
            "minecraft:unpowered_comparator",
            "minecraft:unpowered_repeater",
            "minecraft:wooden_door",
            "minecraft:wooden_slab");
    private static final java.util.Set<String> REVIEWED_NATIVE_BLOCK_IDS = java.util.Set.of(
            "hbm_ntm_rebirth:acid_block",
            "hbm_ntm_rebirth:chlorine_gas",
            "hbm_ntm_rebirth:corium_block",
            "hbm_ntm_rebirth:gas_asbestos",
            "hbm_ntm_rebirth:gas_coal",
            "hbm_ntm_rebirth:gas_explosive",
            "hbm_ntm_rebirth:gas_flammable",
            "hbm_ntm_rebirth:gas_meltdown",
            "hbm_ntm_rebirth:gas_monoxide",
            "hbm_ntm_rebirth:gas_radon",
            "hbm_ntm_rebirth:gas_radon_dense",
            "hbm_ntm_rebirth:gas_radon_tomb",
            "hbm_ntm_rebirth:mud_block",
            "hbm_ntm_rebirth:rad_lava_block",
            "hbm_ntm_rebirth:schrabidic_block",
            "hbm_ntm_rebirth:sulfuric_acid_block",
            "hbm_ntm_rebirth:toxic_block",
            "hbm_ntm_rebirth:volcanic_lava_block",
            "minecraft:acacia_slab",
            "minecraft:acacia_stairs",
            "minecraft:birch_slab",
            "minecraft:birch_stairs",
            "minecraft:brewing_stand",
            "minecraft:brick_slab",
            "minecraft:brick_stairs",
            "minecraft:brown_mushroom_block",
            "minecraft:cake",
            "minecraft:coarse_dirt",
            "minecraft:cobblestone_slab",
            "minecraft:cobblestone_stairs",
            "minecraft:comparator",
            "minecraft:dark_oak_slab",
            "minecraft:dark_oak_stairs",
            "minecraft:dirt",
            "minecraft:flower_pot",
            "minecraft:furnace",
            "minecraft:iron_door",
            "minecraft:jukebox",
            "minecraft:jungle_slab",
            "minecraft:jungle_stairs",
            "minecraft:large_fern",
            "minecraft:lava",
            "minecraft:lilac",
            "minecraft:moving_piston",
            "minecraft:nether_brick_slab",
            "minecraft:nether_brick_stairs",
            "minecraft:note_block",
            "minecraft:oak_door",
            "minecraft:oak_slab",
            "minecraft:oak_stairs",
            "minecraft:peony",
            "minecraft:petrified_oak_slab",
            "minecraft:podzol",
            "minecraft:potted_acacia_sapling",
            "minecraft:potted_allium",
            "minecraft:potted_azure_bluet",
            "minecraft:potted_birch_sapling",
            "minecraft:potted_blue_orchid",
            "minecraft:potted_brown_mushroom",
            "minecraft:potted_cactus",
            "minecraft:potted_dandelion",
            "minecraft:potted_dark_oak_sapling",
            "minecraft:potted_dead_bush",
            "minecraft:potted_fern",
            "minecraft:potted_jungle_sapling",
            "minecraft:potted_oak_sapling",
            "minecraft:potted_orange_tulip",
            "minecraft:potted_oxeye_daisy",
            "minecraft:potted_pink_tulip",
            "minecraft:potted_poppy",
            "minecraft:potted_red_mushroom",
            "minecraft:potted_red_tulip",
            "minecraft:potted_spruce_sapling",
            "minecraft:potted_white_tulip",
            "minecraft:quartz_slab",
            "minecraft:quartz_stairs",
            "minecraft:red_bed",
            "minecraft:red_mushroom_block",
            "minecraft:redstone_lamp",
            "minecraft:redstone_ore",
            "minecraft:redstone_torch",
            "minecraft:redstone_wall_torch",
            "minecraft:repeater",
            "minecraft:rose_bush",
            "minecraft:sandstone_slab",
            "minecraft:sandstone_stairs",
            "minecraft:smooth_quartz",
            "minecraft:smooth_sandstone",
            "minecraft:smooth_stone",
            "minecraft:smooth_stone_slab",
            "minecraft:spruce_slab",
            "minecraft:spruce_stairs",
            "minecraft:stone_brick_slab",
            "minecraft:stone_brick_stairs",
            "minecraft:sunflower",
            "minecraft:tall_grass",
            "minecraft:water");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    // Source chance/weight selection is independent of World's Gaussian falloff
    // stream and survives configuration reloads. The old-package facade shares it.
    private static final java.util.Random SELECTION_RANDOM = new java.util.Random();
    private static final List<Entry> DEFAULT_ENTRIES = defaultEntries();

    private static volatile List<Entry> entries = DEFAULT_ENTRIES;
    private static volatile LoadReport report = LoadReport.defaults(null, null, false, List.of());

    public static java.util.Random legacySelectionRandom() {
        return SELECTION_RANDOM;
    }

    public static LoadReport initialize(Path configDirectory) {
        Path folder = configDirectory.resolve(CONFIG_FOLDER);
        Path config = folder.resolve(CONFIG_FILE);
        Path template = folder.resolve(TEMPLATE_FILE);
        List<String> warnings = new ArrayList<>();
        boolean wroteTemplate = false;

        try {
            Files.createDirectories(folder);
            if (Files.notExists(config)) {
                writeTemplate(template);
                wroteTemplate = true;
            }
        } catch (Exception exception) {
            warnings.add("Could not write fallout template: " + exception.getMessage());
        }

        if (Files.notExists(config)) {
            entries = DEFAULT_ENTRIES;
            return remember(LoadReport.defaults(config, template, wroteTemplate, warnings));
        }

        List<Entry> loaded = readConfig(config, warnings);
        if (loaded == null) {
            entries = DEFAULT_ENTRIES;
            warnings.add("No usable custom entries found; using built-in fallout table.");
            return remember(LoadReport.defaults(config, template, wroteTemplate, warnings));
        }

        entries = List.copyOf(loaded);
        return remember(new LoadReport(true, false, entries.size(), config, template, wroteTemplate, List.copyOf(warnings)));
    }

    public static Result apply(Level level, BlockPos pos, BlockState state, double distancePercent) {
        return apply(new Context(level, pos, state, distancePercent));
    }

    /** Preserve authoritative raw metadata supplied by the retained coordinate API. */
    public static Result apply(Level level, BlockPos pos, BlockState state, int metadata, double distancePercent) {
        return apply(new Context(level, pos, state, distancePercent, metadata));
    }

    private static Result apply(Context context) {
        for (Entry entry : entries) {
            Result result = entry.apply(context);
            if (result.matched()) {
                return result;
            }
        }
        return Result.noMatch();
    }

    public static LoadReport loadReport() {
        return report;
    }

    /** The compatibility builder has already made its source chance/weight draw.
     * Reuse the configuration library's output mapping, placement and guards without drawing again.
     */
    public static boolean applyLegacyBuilderOutcome(Level level, BlockPos pos, BlockState original,
            Block block, int metadata) {
        return applyLegacyBuilderOutcome(level, pos, original, null, block, metadata);
    }

    /** The coordinate facade supplies the source's raw metadata independently of its modern carrier state. */
    public static boolean applyLegacyBuilderOutcome(Level level, BlockPos pos, BlockState original,
            int originalMetadata, Block block, int metadata) {
        return applyLegacyBuilderOutcome(level, pos, original, Integer.valueOf(originalMetadata), block, metadata);
    }

    private static boolean applyLegacyBuilderOutcome(Level level, BlockPos pos, BlockState original,
            Integer originalMetadata, Block block, int metadata) {
        if (block == null) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        if (id == null) {
            return false;
        }
        // Later vanilla IDs can reuse a legacy name (stone stairs/slabs). A
        // retained Block argument still names that literal modern identity.
        WeightedOutcome outcome = REVIEWED_VANILLA_FAMILIES.contains(id.toString()) && !isReviewedNativeBlock(block)
                ? metadata == 0 ? new WeightedOutcome(1, context -> block.defaultBlockState()) : null
                : resolveOutcome(id.toString(), metadata, 1, new ArrayList<>(), 0);
        if (outcome == null) {
            return false;
        }
        Context context = new Context(level, pos, original, 0.0D);
        BlockState replacement = outcome.state().apply(context);
        if (replacement == null || blocksLegacyReplacement(context, replacement, originalMetadata)) {
            return false;
        }
        outcome.placement().accept(context, replacement);
        return true;
    }

    /** Material no longer exists as a native object; use the configuration owner's named source domain. */
    public static boolean matchesLegacyBuilderMaterial(Level level, BlockPos pos, BlockState state, Object material) {
        if (material == null) {
            return true;
        }
        if (!(material instanceof String name)) {
            return false;
        }
        Predicate<Context> matcher = configuredMaterialMatcher(name, new ArrayList<>(), 0);
        return matcher != null && matcher.test(new Context(level, pos, state, 0.0D));
    }

    /** Compare only source-audited state metadata; unreviewed domains remain separate migration work. */
    public static boolean matchesKnownLegacyMetadata(BlockState state, int metadata) {
        if (metadata == -1) {
            return true;
        }
        Integer known = knownLegacyMetadata(state);
        return known != null ? known.intValue() == metadata : !hasContextOrAuditedMetadata(state.getBlock());
    }

    /** Context-only source bits are never invented from a detached state or an unloaded cell. */
    public static boolean matchesKnownLegacyMetadata(Level level, BlockPos pos, BlockState state, int metadata) {
        return matchesKnownLegacyMetadata(new Context(level, pos, state, 0.0D), metadata);
    }

    private static boolean matchesKnownLegacyMetadata(Context context, int metadata) {
        if (metadata == -1) return true;
        Integer known = knownLegacyMetadata(context);
        return known != null ? known.intValue() == metadata : !hasContextOrAuditedMetadata(context.state().getBlock());
    }

    private static boolean isGlyphidMetadataOwner(Block block) {
        return block instanceof LegacyGlyphidSpawnerBlock || block instanceof com.hbm.ntm.block.LegacyGlyphidBlock;
    }

    private static boolean hasContextOrAuditedMetadata(Block block) {
        return KnownMetadata.DEVICE_SOURCES.containsKey(block) || KnownMetadata.PROJECTIONS.containsKey(block)
                || block instanceof com.hbm.ntm.block.TrinketBlock || isReviewedNativeBlock(block) || isReviewedFacingInput(block);
    }

    private static boolean isReviewedFacingInput(Block block) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        return id != null && REVIEWED_FACING_INPUTS.contains(id.toString());
    }

    private static Integer knownLegacyMetadata(Context context) {
        BlockState state = context.state();
        if (isContextCrane(state.getBlock())) {
            var crane = actualCrane(context);
            return crane == null ? null : crane.getInputSide().get3DDataValue();
        }
        if (state.getBlock() instanceof com.hbm.ntm.block.TrinketBlock) {
            return isActualLoadedCell(context)
                    && context.level().getBlockEntity(context.pos()) instanceof com.hbm.ntm.blockentity.TrinketBlockEntity trinket
                    ? trinket.yawSteps() : null;
        }
        if (!state.is(Blocks.TRIPWIRE) && !state.is(Blocks.COMMAND_BLOCK)) return knownLegacyMetadata(state);
        if (!isActualLoadedCell(context)) return null;
        if (state.is(Blocks.COMMAND_BLOCK)) {
            return context.level().getBlockEntity(context.pos()) instanceof net.minecraft.world.level.block.entity.CommandBlockEntity command
                    ? command.isPowered() ? 1 : 0 : null;
        }
        BlockPos below = context.pos().below();
        if (context.level().isOutsideBuildHeight(below) || !context.level().hasChunkAt(below)) return null;
        BlockState support = context.level().getBlockState(below);
        boolean solidTop;
        // Exact Forge1614 Block.isSideSolid(UP) exceptions, not a full-cube guess.
        if (support.getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
            solidTop = support.getValue(BlockStateProperties.SLAB_TYPE) != net.minecraft.world.level.block.state.properties.SlabType.BOTTOM;
        } else if (support.getBlock() instanceof net.minecraft.world.level.block.FarmBlock) {
            solidTop = false;
        } else if (support.getBlock() instanceof net.minecraft.world.level.block.StairBlock) {
            solidTop = support.getValue(BlockStateProperties.HALF) == net.minecraft.world.level.block.state.properties.Half.TOP;
        } else if (support.getBlock() instanceof SnowLayerBlock) {
            solidTop = support.getValue(SnowLayerBlock.LAYERS) == 8;
        } else if (support.getBlock() instanceof net.minecraft.world.level.block.HopperBlock) {
            solidTop = true;
        } else {
            solidTop = support.isFaceSturdy(context.level(), below, Direction.UP);
        }
        return (state.getValue(BlockStateProperties.POWERED) ? 1 : 0) | (solidTop ? 0 : 2)
                | (state.getValue(BlockStateProperties.ATTACHED) ? 4 : 0) | (state.getValue(BlockStateProperties.DISARMED) ? 8 : 0);
    }

    private static boolean isActualLoadedCell(Context context) {
        return !context.level().isOutsideBuildHeight(context.pos()) && context.level().hasChunkAt(context.pos())
                && context.level().getBlockState(context.pos()) == context.state();
    }

    private static Integer knownLegacyMetadata(BlockState state) {
        if (isContextCrane(state.getBlock())) return null;
        if (state.getBlock() instanceof ConveyorBlock conveyor) return conveyor.legacyMetadata(state);
        if (state.getBlock() instanceof FluidDuctBoxBlock) return state.getValue(FluidDuctBoxBlock.LEGACY_METADATA);
        if (state.getBlock() instanceof LegacySellafieldBlock) return state.getValue(LegacySellafieldBlock.LEVEL);
        if (state.getBlock() instanceof LegacySellafieldSlakedBlock) return state.getValue(LegacySellafieldSlakedBlock.LEVEL);
        if (isGlyphidMetadataOwner(state.getBlock())) return state.getValue(LegacyGlyphidSpawnerBlock.VARIANT);
        if (state.getBlock() instanceof com.hbm.ntm.multiblock.LegacyIndependentDummyBlock) {
            return state.getValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META);
        }
        if (state.is(ModBlocks.MACHINE_FURNACE_BRICK.get())) {
            return state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING).get3DDataValue();
        }
        return KnownMetadata.STATES.get(state);
    }

    /** Immutable registry states only: no Level, position, BlockEntity or reloadable configuration capture. */
    private static final class KnownMetadata {
        private static final java.util.Map<Block, java.util.Map<Integer, StateProjection>> PROJECTIONS = compileProjections();
        private static final java.util.Map<BlockState, Integer> STATES = compile();
        private static final java.util.Map<Block, String> DEVICE_SOURCES = compileDeviceSources();

        private static java.util.Map<Block, java.util.Map<Integer, StateProjection>> compileProjections() {
            var result = new java.util.HashMap<Block, java.util.Map<Integer, StateProjection>>();
            for (Block block : ForgeRegistries.BLOCKS.getValues()) {
                var values = new java.util.HashMap<Integer, StateProjection>();
                for (int meta = 0; meta < 16; meta++) {
                    StateProjection projection = auditedProjection(block, meta);
                    if (projection != null) values.put(meta, projection);
                }
                if (!values.isEmpty()) result.put(block, java.util.Map.copyOf(values));
            }
            return java.util.Map.copyOf(result);
        }

        private static java.util.Map<Block, String> compileDeviceSources() {
            var result = new java.util.HashMap<Block, String>();
            for (String source : LEGACY_VANILLA_DEVICE_FAMILIES) for (int meta = 0; meta < 16; meta++) {
                BlockState state = vanillaDeviceState(source, meta);
                if (state != null) result.put(state.getBlock(), source);
            }
            return java.util.Map.copyOf(result);
        }

        private static java.util.Map<BlockState, Integer> compile() {
            var states = new java.util.HashMap<BlockState, Integer>();
            var ambiguous = new java.util.HashSet<BlockState>();
            java.util.function.BiConsumer<BlockState, Integer> add = (state, metadata) -> {
                Integer previous = states.putIfAbsent(state, metadata);
                if (previous != null && previous.intValue() != metadata.intValue()) ambiguous.add(state);
            };
            for (var family : PROJECTIONS.entrySet()) {
                for (var value : family.getValue().entrySet()) {
                    for (BlockState actual : family.getKey().getStateDefinition().getPossibleStates()) {
                        if (value.getValue().matches(actual)) add.accept(actual, value.getKey());
                    }
                }
            }
            for (String source : REVIEWED_VANILLA_FAMILIES) for (int meta = 0; meta < 16; meta++) {
                StateProjection projection = reviewedVanillaProjection(source, meta);
                if (projection == null) continue;
                for (BlockState actual : projection.state().getBlock().getStateDefinition().getPossibleStates()) {
                    if (projection.matches(actual)) add.accept(actual, meta);
                }
            }
            for (Block block : ForgeRegistries.BLOCKS.getValues()) {
                Integer inserted = insertedPotMetadata(block);
                if (inserted != null) for (BlockState actual : block.getStateDefinition().getPossibleStates()) add.accept(actual, inserted);
            }
            for (String family : LEGACY_HBM_STATE_FAMILIES) {
                for (int metadata = 0; metadata < 16; metadata++) {
                    BlockState expected = legacyHbmFamilyState(family, metadata);
                    if (expected == null) continue;
                    for (BlockState actual : expected.getBlock().getStateDefinition().getPossibleStates()) {
                        if (legacyHbmFamilyStateMatches(expected, actual)) add.accept(actual, metadata);
                    }
                }
            }
            for (Block block : ForgeRegistries.BLOCKS.getValues()) {
                DirectionMetadata contract = facingContract(block);
                if (contract == null) continue;
                for (BlockState actual : block.getStateDefinition().getPossibleStates()) {
                    Integer metadata = contract.read(actual);
                    if (metadata != null) add.accept(actual, metadata);
                }
            }
            var vanillaFamilies = new ArrayList<>(List.of("minecraft:log", "minecraft:log2", "minecraft:planks", "minecraft:snow_layer", "minecraft:sand"));
            vanillaFamilies.addAll(LEGACY_VANILLA_SUBTYPE_FAMILIES);
            vanillaFamilies.addAll(LEGACY_VANILLA_DEVICE_FAMILIES);
            for (String family : vanillaFamilies) {
                if (family.equals("minecraft:command_block") || family.equals("minecraft:tripwire")) continue;
                for (int metadata = 0; metadata < 16; metadata++) {
                    BlockState expected = configuredSourceFamilyState(family, metadata);
                    if (expected == null) continue;
                    boolean log = family.equals("minecraft:log") || family.equals("minecraft:log2");
                    for (BlockState actual : expected.getBlock().getStateDefinition().getPossibleStates()) {
                        boolean matches = log ? com.hbm.ntm.util.HbmBlockStateUtil.matchesLegacyVanillaLog(actual,
                                family.equals("minecraft:log2"), metadata)
                                : LEGACY_VANILLA_SUBTYPE_FAMILIES.contains(family) || LEGACY_VANILLA_DEVICE_FAMILIES.contains(family)
                                ? vanillaSubtypeStateMatches(family, expected, actual) : actual == expected;
                        if (matches) add.accept(actual, metadata);
                    }
                    Block attached = attachedStem(family);
                    if (attached != null) {
                        for (BlockState actual : attached.getStateDefinition().getPossibleStates()) {
                            if (vanillaSubtypeStateMatches(family, expected, actual)) add.accept(actual, metadata);
                        }
                    }
                }
            }
            ambiguous.forEach(states::remove);
            return java.util.Map.copyOf(states);
        }
    }

    private static LoadReport remember(LoadReport current) {
        report = current;
        return current;
    }

    private static List<Entry> defaultEntries() {
        List<Entry> defaults = new ArrayList<>();

        defaults.add(entry(LegacyFalloutConversions::isLegacyMushroomStemInput, WOOD_EFFECT_RANGE, false, legacy("waste_log", 1)));
        defaults.add(entry(LegacyFalloutConversions::isLegacyVanillaLog, WOOD_EFFECT_RANGE, false, legacy("waste_log", 1)));
        defaults.add(entry(matchesBlock(Blocks.RED_MUSHROOM_BLOCK), WOOD_EFFECT_RANGE, false, block(Blocks.AIR, 1)));
        defaults.add(entry(matchesBlock(Blocks.BROWN_MUSHROOM_BLOCK), WOOD_EFFECT_RANGE, false, block(Blocks.AIR, 1)));
        defaults.add(entry(matchesBlock(Blocks.SNOW), WOOD_EFFECT_RANGE, false, block(Blocks.AIR, 1)));
        defaults.add(entry(LegacyFalloutConversions::isLegacyVanillaPlanks, WOOD_EFFECT_RANGE, false, legacy("waste_planks", 1)));
        defaults.add(entry(LegacyFalloutConversions::isLegacyWoodenMaterial, WOOD_EFFECT_RANGE, false, block(Blocks.AIR, 1)));
        defaults.add(entry(LegacyFalloutConversions::isLegacyLeafOrPlant, WOOD_EFFECT_RANGE, false, block(Blocks.AIR, 1)));
        defaults.add(entry(LegacyFalloutConversions::isLegacyVanillaLeaves, 60.0D, 100.0D, false, legacy("waste_leaves", 1)));

        defaults.add(entry(matchesBlock(Blocks.MOSSY_COBBLESTONE), 100.0D, false, block(Blocks.COAL_ORE, 1)));
        defaults.add(entry(matchesLegacy("glyphid_base"), 100.0D, false, glyphidVariant("glyphid_base", 2, 1)));
        defaults.add(entry(matchesLegacy("glyphid_spawner"), 100.0D, false, glyphidSpawner(2, 1)));
        defaults.add(entry(matchesLegacy("ore_nether_uranium"), 100.0D, false,
                legacy("ore_nether_schrabidium", 1),
                legacy("ore_nether_uranium_scorched", 99)));

        for (int distanceBand = 1; distanceBand <= 10; distanceBand++) {
            double maxDistance = distanceBand * 5.0D;
            int level = 10 - distanceBand;
            defaults.add(entry(matchesBlock(Blocks.COAL_ORE), 0.0D, maxDistance, 0.5D, true,
                    legacyLevel("ore_sellafield_diamond", level, 3),
                    legacyLevel("ore_sellafield_emerald", level, 2)));
            defaults.add(entry(matchesLegacy("ore_lignite"), 0.0D, maxDistance, 0.2D, true,
                    legacyLevel("ore_sellafield_diamond", level, 1)));
            defaults.add(entry(matchesLegacy("ore_beryllium"), 0.0D, maxDistance, true,
                    legacyLevel("ore_sellafield_emerald", level, 1)));
            if (level > 4) {
                defaults.add(entry(matchesLegacy("ore_uranium"), 0.0D, maxDistance, true,
                        legacyLevel("ore_sellafield_schrabidium", level, 1),
                        legacyLevel("ore_sellafield_uranium_scorched", level, 9)));
                defaults.add(entry(matchesLegacy("ore_gneiss_uranium"), 0.0D, maxDistance, true,
                        legacyLevel("ore_sellafield_schrabidium", level, 1),
                        legacyLevel("ore_sellafield_uranium_scorched", level, 9)));
            }
            defaults.add(entry(matchesBlock(Blocks.DIAMOND_ORE), 0.0D, maxDistance, true, legacyLevel("ore_sellafield_radgem", level, 1)));
            defaults.add(entry(matchesBlock(Blocks.BEDROCK), 0.0D, maxDistance, true, bedrockSellafield(level, 1)));
            defaults.add(entry(matchesLegacy("ore_bedrock"), 0.0D, maxDistance, true, bedrockSellafield(level, 1)));
            defaults.add(entry(matchesLegacy("ore_bedrock_oil"), 0.0D, maxDistance, true, bedrockSellafield(level, 1)));
            defaults.add(entry(matchesLegacy("sellafield_bedrock"), 0.0D, maxDistance, true, bedrockSellafield(level, 1)));
            defaults.add(entry(LegacyFalloutConversions::isLegacyIronMaterial, 0.0D, maxDistance, true, slaked(level, 1)));
            defaults.add(entry(LegacyFalloutConversions::isLegacyRockMaterial, 0.0D, maxDistance, true, slaked(level, 1)));
            defaults.add(entry(LegacyFalloutConversions::isLegacySandMaterial, 0.0D, maxDistance, true, slaked(level, 1)));
            defaults.add(entry(LegacyFalloutConversions::isLegacyGroundMaterial, 0.0D, maxDistance, true, slaked(level, 1)));
            if (distanceBand <= 9) {
                defaults.add(entry(LegacyFalloutConversions::isLegacyGrassMaterial, 0.0D, maxDistance, true, slaked(level, 1)));
            }
        }
        defaults.add(entry(matchesBlock(Blocks.MYCELIUM), 100.0D, false, legacy("waste_mycelium", 1)));
        defaults.add(entry(context -> matchesLegacySandInput(context, 0), 0.0D, 100.0D, 0.05D, false, legacy("waste_trinitite", 1)));
        defaults.add(entry(context -> matchesLegacySandInput(context, 1), 0.0D, 100.0D, 0.05D, false, legacy("waste_trinitite_red", 1)));
        defaults.add(entry(matchesBlock(Blocks.CLAY), 100.0D, false, block(Blocks.TERRACOTTA, 1)));

        return List.copyOf(defaults);
    }

    private static List<Entry> readConfig(Path config, List<String> warnings) {
        try (Reader reader = Files.newBufferedReader(config, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null || !root.has("entries") || !root.get("entries").isJsonArray()) {
                warnings.add("Fallout config has no entries array: " + config);
                return null;
            }

            List<Entry> loaded = new ArrayList<>();
            JsonArray definitions = root.getAsJsonArray("entries");
            for (int index = 0; index < definitions.size(); index++) {
                Entry entry = readEntry(definitions.get(index), warnings, index);
                if (entry != null) {
                    loaded.add(entry);
                }
            }
            // An explicit empty source table disables conversions. A nonempty
            // table with no usable entries still takes the diagnosed fallback.
            if (!definitions.isEmpty() && loaded.isEmpty()) {
                return null;
            }
            return loaded;
        } catch (Exception exception) {
            warnings.add("Could not read fallout config: " + exception.getMessage());
            return null;
        }
    }

    private static Entry readEntry(JsonElement element, List<String> warnings, int index) {
        if (!element.isJsonObject()) {
            warnings.add("Entry #" + index + " is not an object.");
            return null;
        }

        JsonObject json = element.getAsJsonObject();
        List<Predicate<Context>> matchers = new ArrayList<>();
        Integer matchesMeta = optionalInt(json, "matchesMeta");

        if (json.has("matchesBlock")) {
            Predicate<Context> matcher = configuredBlockMatcher(optionalString(json, "matchesBlock"), matchesMeta, warnings, index);
            if (matcher == null) {
                return null;
            }
            matchers.add(matcher);
        }
        if (json.has("matchesTag")) {
            String tagName = optionalString(json, "matchesTag");
            ResourceLocation id = parseId(tagName, "minecraft");
            if (id == null) {
                warnings.add("Entry #" + index + " has invalid matchesTag '" + tagName + "'.");
                return null;
            }
            matchers.add(matchesTag(TagKey.create(Registries.BLOCK, id)));
        }
        if (json.has("matchesMaterial")) {
            Predicate<Context> matcher = configuredMaterialMatcher(optionalString(json, "matchesMaterial"), warnings, index);
            if (matcher == null) {
                return null;
            }
            matchers.add(matcher);
        }
        boolean mustBeOpaque = optionalBoolean(json, "mustBeOpaque", false);
        if (matchers.isEmpty() && !mustBeOpaque) {
            warnings.add("Entry #" + index + " has no supported matcher.");
            return null;
        }
        if (matchesMeta != null && matchesMeta != -1) {
            matchers.add(context -> context.explicitMetadata() == null
                    ? matchesKnownLegacyMetadata(context, matchesMeta)
                    : context.explicitMetadata().intValue() == matchesMeta.intValue());
        }
        if (mustBeOpaque) {
            matchers.add(context -> context.state().isSolidRender(context.level(), context.pos()));
        }

        List<WeightedOutcome> primary = readOutcomes(json.get("primarySubstitution"), warnings, index);
        List<WeightedOutcome> secondary = readOutcomes(json.get("secondarySubstitutions"), warnings, index);
        if (primary.isEmpty() && secondary.isEmpty()) {
            warnings.add("Entry #" + index + " has no usable substitution.");
            return null;
        }

        double chance = clamp(optionalDouble(json, "chance", 1.0D), 0.0D, 1.0D);
        double min = optionalDouble(json, "minimumDistancePercent", 0.0D);
        double max = optionalDouble(json, "maximumDistancePercent", 100.0D);
        double falloff = optionalDouble(json, "falloffStartFactor", 0.9D);
        boolean restrictDepth = optionalBoolean(json, "restrictDepth", false);
        Predicate<Context> matcher = context -> matchers.stream().allMatch(rule -> rule.test(context));
        return new Entry(matcher, primary, secondary, chance, min, max, falloff, restrictDepth);
    }

    private static Predicate<Context> configuredBlockMatcher(String name, Integer metadata, List<String> warnings, int index) {
        Predicate<Context> stateMatcher = configuredStateBlockMatcher(name, metadata, warnings, index);
        if (stateMatcher == null || metadata == null || metadata == -1) {
            return stateMatcher;
        }
        // Explicit metadata is checked once by readEntry's shared input gate.
        // Its block identity must not be inferred from a carrier's default properties.
        Predicate<Context> identity = configuredStateBlockMatcher(name, null, warnings, index);
        return context -> context.explicitMetadata() == null ? stateMatcher.test(context) : identity.test(context);
    }

    private static Predicate<Context> configuredStateBlockMatcher(String name, Integer metadata, List<String> warnings, int index) {
        String normalized = normalizeName(name);
        if (isLegacyHbmFamily(normalized)) {
            List<BlockState> expectedStates = new ArrayList<>();
            if (metadata == null || metadata == -1) {
                for (int candidate = 0; candidate < 16; candidate++) {
                    BlockState expected = legacyHbmFamilyState(normalized, candidate);
                    if (expected != null) expectedStates.add(expected);
                }
            } else {
                BlockState expected = legacyHbmFamilyState(normalized, metadata);
                if (expected != null) expectedStates.add(expected);
            }
            List<BlockState> accepted = List.copyOf(expectedStates);
            return context -> accepted.stream().anyMatch(expected -> legacyHbmFamilyStateMatches(expected, context.state()));
        }
        if ("hbm:tile.machine_furnace_brick_on".equals(normalized)
                || "hbm:tile.machine_furnace_brick_off".equals(normalized)) {
            Block furnace = resolveBlock("hbm_ntm_rebirth:machine_furnace_brick_off");
            if (furnace != null && furnace.defaultBlockState().hasProperty(com.hbm.ntm.block.BrickFurnaceBlock.LIT)) {
                boolean lit = normalized.endsWith("_on");
                return context -> context.state().is(furnace)
                        && context.state().getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) == lit
                        && (metadata == null || metadata == -1
                        || context.state().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING).get3DDataValue() == metadata);
            }
        }
        if (metadata != null && metadata == 10
                && ("minecraft:red_mushroom_block".equals(normalized) || "minecraft:brown_mushroom_block".equals(normalized))) {
            return matchesBlock(Blocks.MUSHROOM_STEM);
        }
        if ("minecraft:log".equals(normalized) || "minecraft:log2".equals(normalized)) {
            boolean log2 = "minecraft:log2".equals(normalized);
            return context -> com.hbm.ntm.util.HbmBlockStateUtil.matchesLegacyVanillaLog(context.state(), log2,
                    metadata == null ? -1 : metadata);
        }
        if (isConfiguredSourceFamily(normalized)) {
            return configuredStateFamilyMatcher(normalized, metadata);
        }
        if ("minecraft:leaves".equals(normalized) || "minecraft:leaves2".equals(normalized)) {
            boolean leaves2 = "minecraft:leaves2".equals(normalized);
            return context -> matchesLegacyLeafFamily(context.state(), leaves2);
        }
        if ("minecraft:grass".equals(normalized)) {
            return matchesBlock(Blocks.GRASS_BLOCK);
        }

        Block block = resolveBlock(normalized);
        if (block == null) {
            warnings.add("Entry #" + index + " has unavailable matchesBlock '" + name + "'.");
            return null;
        }
        if (block instanceof com.hbm.ntm.multiblock.LegacyIndependentDummyBlock) {
            return context -> context.state().is(block) && (metadata == null || metadata == -1
                    || context.state().getValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META).equals(metadata));
        }
        if (metadata != null && metadata != -1 && (block instanceof LegacySellafieldBlock)) {
            int level = metadata;
            return context -> context.state().is(block)
                    && context.state().getValue(LegacySellafieldBlock.LEVEL) == level;
        }
        if (metadata != null && metadata != -1 && (block instanceof LegacySellafieldSlakedBlock)) {
            int level = metadata;
            return context -> context.state().is(block)
                    && context.state().getValue(LegacySellafieldSlakedBlock.LEVEL) == level;
        }
        if (metadata != null && metadata != -1 && isGlyphidMetadataOwner(block)) {
            int variant = metadata;
            return context -> context.state().is(block)
                    && context.state().getValue(LegacyGlyphidSpawnerBlock.VARIANT) == variant;
        }
        return matchesBlock(block);
    }

    private static Predicate<Context> configuredStateFamilyMatcher(String name, Integer metadata) {
        if (REVIEWED_VANILLA_FAMILIES.contains(name)) {
            return context -> reviewedFamilyIdentity(name, context.state()) && (metadata == null || metadata == -1 || matchesKnownLegacyMetadata(context, metadata));
        }
        if (name.equals("minecraft:command_block") || name.equals("minecraft:tripwire")) {
            Block block = name.equals("minecraft:command_block") ? Blocks.COMMAND_BLOCK : Blocks.TRIPWIRE;
            return context -> context.state().is(block) && (metadata == null || metadata == -1
                    || matchesKnownLegacyMetadata(context, metadata));
        }
        if (LEGACY_VANILLA_SUBTYPE_FAMILIES.contains(name) || LEGACY_VANILLA_DEVICE_FAMILIES.contains(name)) {
            var accepted = new ArrayList<BlockState>();
            if (metadata == null || metadata == -1) {
                for (int value = 0; value < 16; value++) {
                    BlockState state = configuredSourceFamilyState(name, value);
                    if (state != null) accepted.add(state);
                }
            } else {
                BlockState state = configuredSourceFamilyState(name, metadata);
                if (state != null) accepted.add(state);
            }
            var states = List.copyOf(accepted);
            return context -> states.stream().anyMatch(expected -> vanillaSubtypeStateMatches(name, expected, context.state()));
        }
        if (metadata == null || metadata == -1) {
            return switch (name) {
                case "minecraft:planks" -> LegacyFalloutConversions::isLegacyVanillaPlanks;
                case "minecraft:snow_layer" -> matchesBlock(Blocks.SNOW);
                case "minecraft:sand" -> context -> context.state().is(Blocks.SAND) || context.state().is(Blocks.RED_SAND);
                default -> context -> false;
            };
        }
        BlockState expected = configuredSourceFamilyState(name, metadata);
        return context -> expected != null && context.state() == expected;
    }

    private static boolean isConfiguredSourceFamily(String name) {
        return REVIEWED_VANILLA_FAMILIES.contains(name) || LEGACY_VANILLA_SUBTYPE_FAMILIES.contains(name) || LEGACY_VANILLA_DEVICE_FAMILIES.contains(name) || switch (name) {
            case "minecraft:log", "minecraft:log2", "minecraft:planks", "minecraft:snow_layer", "minecraft:sand" -> true;
            default -> false;
        };
    }

    private static BlockState configuredSourceFamilyState(String name, int metadata) {
        if (REVIEWED_VANILLA_FAMILIES.contains(name)) {
            StateProjection projection = reviewedVanillaProjection(name, metadata);
            return projection == null ? null : projection.state();
        }
        return switch (name) {
            case "minecraft:log", "minecraft:log2" -> com.hbm.ntm.util.HbmBlockStateUtil.fromLegacyVanillaLog(
                    "minecraft:log2".equals(name), metadata);
            case "minecraft:planks" -> switch (metadata) {
                case 0 -> Blocks.OAK_PLANKS.defaultBlockState();
                case 1 -> Blocks.SPRUCE_PLANKS.defaultBlockState();
                case 2 -> Blocks.BIRCH_PLANKS.defaultBlockState();
                case 3 -> Blocks.JUNGLE_PLANKS.defaultBlockState();
                case 4 -> Blocks.ACACIA_PLANKS.defaultBlockState();
                case 5 -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
                default -> null;
            };
            case "minecraft:snow_layer" -> metadata >= 0 && metadata < 8
                    ? Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, metadata + 1) : null;
            case "minecraft:sand" -> switch (metadata) {
                case 0 -> Blocks.SAND.defaultBlockState();
                case 1 -> Blocks.RED_SAND.defaultBlockState();
                default -> null;
            };
            default -> LEGACY_VANILLA_DEVICE_FAMILIES.contains(name) ? vanillaDeviceState(name, metadata) : vanillaSubtypeState(name, metadata);
        };
    }

    private static BlockState vanillaSubtypeState(String name, int metadata) {
        if (metadata < 0 || metadata > 15) return null;
        String color = net.minecraft.world.item.DyeColor.byId(metadata).getName();
        return switch (name) {
            case "minecraft:wool" -> vanillaState(color + "_wool");
            case "minecraft:stained_hardened_clay" -> vanillaState(color + "_terracotta");
            case "minecraft:stained_glass" -> vanillaState(color + "_stained_glass");
            case "minecraft:stained_glass_pane" -> vanillaState(color + "_stained_glass_pane");
            case "minecraft:carpet" -> vanillaState(color + "_carpet");
            case "minecraft:stonebrick" -> vanillaSubtype(metadata, "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks");
            case "minecraft:sandstone" -> vanillaSubtype(metadata, "sandstone", "chiseled_sandstone", "cut_sandstone");
            case "minecraft:monster_egg" -> vanillaSubtype(metadata, "infested_stone", "infested_cobblestone", "infested_stone_bricks",
                    "infested_mossy_stone_bricks", "infested_cracked_stone_bricks", "infested_chiseled_stone_bricks");
            case "minecraft:red_flower" -> vanillaSubtype(metadata, "poppy", "blue_orchid", "allium", "azure_bluet",
                    "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy");
            case "minecraft:yellow_flower" -> metadata == 0 ? Blocks.DANDELION.defaultBlockState() : null;
            case "minecraft:tallgrass" -> metadata == 1 ? Blocks.GRASS.defaultBlockState() : metadata == 2 ? Blocks.FERN.defaultBlockState() : null;
            case "minecraft:sapling" -> {
                BlockState state = vanillaSubtype(metadata & 7, "oak_sapling", "spruce_sapling", "birch_sapling", "jungle_sapling", "acacia_sapling", "dark_oak_sapling");
                yield state == null ? null : state.setValue(net.minecraft.world.level.block.SaplingBlock.STAGE, (metadata & 8) >> 3);
            }
            case "minecraft:quartz_block" -> switch (metadata) {
                case 0 -> Blocks.QUARTZ_BLOCK.defaultBlockState();
                case 1 -> Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
                case 2, 3, 4 -> Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                        metadata == 2 ? net.minecraft.core.Direction.Axis.Y : metadata == 3 ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z);
                default -> null;
            };
            case "minecraft:cobblestone_wall" -> vanillaSubtype(metadata, "cobblestone_wall", "mossy_cobblestone_wall");
            case "minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:melon_stem", "minecraft:pumpkin_stem" -> metadata < 8
                    ? vanillaState(name.substring("minecraft:".length())).setValue(BlockStateProperties.AGE_7, metadata) : null;
            case "minecraft:farmland" -> metadata < 8
                    ? Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, metadata) : null;
            case "minecraft:nether_wart" -> metadata < 4
                    ? Blocks.NETHER_WART.defaultBlockState().setValue(BlockStateProperties.AGE_3, metadata) : null;
            case "minecraft:cactus", "minecraft:reeds" -> (name.equals("minecraft:cactus") ? Blocks.CACTUS : Blocks.SUGAR_CANE)
                    .defaultBlockState().setValue(BlockStateProperties.AGE_15, metadata);
            case "minecraft:cocoa" -> metadata < 12 ? Blocks.COCOA.defaultBlockState()
                    .setValue(BlockStateProperties.AGE_2, metadata >> 2)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3)) : null;
            case "minecraft:cauldron" -> metadata == 0 ? Blocks.CAULDRON.defaultBlockState() : metadata < 4
                    ? Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, metadata) : null;
            case "minecraft:redstone_wire", "minecraft:light_weighted_pressure_plate", "minecraft:heavy_weighted_pressure_plate" ->
                    vanillaState(name.substring("minecraft:".length())).setValue(BlockStateProperties.POWER, metadata);
            case "minecraft:stone_pressure_plate", "minecraft:wooden_pressure_plate" -> metadata < 2
                    ? (name.equals("minecraft:stone_pressure_plate") ? Blocks.STONE_PRESSURE_PLATE : Blocks.OAK_PRESSURE_PLATE)
                    .defaultBlockState().setValue(BlockStateProperties.POWERED, metadata == 1) : null;
            case "minecraft:hay_block" -> switch (metadata) {
                case 0, 4, 8 -> Blocks.HAY_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS,
                        metadata == 0 ? Direction.Axis.Y : metadata == 4 ? Direction.Axis.X : Direction.Axis.Z);
                default -> null;
            };
            case "minecraft:pumpkin", "minecraft:lit_pumpkin" -> metadata < 4
                    ? (name.equals("minecraft:pumpkin") ? Blocks.CARVED_PUMPKIN : Blocks.JACK_O_LANTERN).defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata)) : null;
            case "minecraft:anvil" -> metadata < 12
                    ? (metadata < 4 ? Blocks.ANVIL : metadata < 8 ? Blocks.CHIPPED_ANVIL : Blocks.DAMAGED_ANVIL).defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3)) : null;
            case "minecraft:end_portal_frame" -> metadata < 8 ? Blocks.END_PORTAL_FRAME.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3))
                    .setValue(BlockStateProperties.EYE, (metadata & 4) != 0) : null;
            default -> null;
        };
    }

    private static BlockState vanillaDeviceState(String name, int metadata) {
        if (metadata < 0 || metadata > 15) return null;
        int direction = metadata & 7;
        boolean flag = (metadata & 8) != 0;
        return switch (name) {
            case "minecraft:stone_button", "minecraft:wooden_button" -> direction >= 1 && direction <= 4
                    ? (name.equals("minecraft:stone_button") ? Blocks.STONE_BUTTON : Blocks.OAK_BUTTON).defaultBlockState()
                    .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, legacyWallDirection(direction)).setValue(BlockStateProperties.POWERED, flag) : null;
            case "minecraft:lever" -> Blocks.LEVER.defaultBlockState()
                    .setValue(BlockStateProperties.ATTACH_FACE, direction == 0 || direction == 7 ? net.minecraft.world.level.block.state.properties.AttachFace.CEILING
                            : direction >= 5 ? net.minecraft.world.level.block.state.properties.AttachFace.FLOOR : net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, direction >= 1 && direction <= 4 ? legacyWallDirection(direction)
                            : direction == 5 || direction == 7 ? Direction.NORTH : Direction.EAST).setValue(BlockStateProperties.POWERED, flag);
            case "minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest", "minecraft:ladder", "minecraft:wall_sign" -> metadata >= 2 && metadata <= 5
                    ? (name.equals("minecraft:wall_sign") ? Blocks.OAK_WALL_SIGN.defaultBlockState() : vanillaState(name.substring(10)))
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from3DDataValue(metadata)) : null;
            case "minecraft:dispenser", "minecraft:dropper" -> direction < 6 ? vanillaState(name.substring(10))
                    .setValue(BlockStateProperties.FACING, Direction.from3DDataValue(direction)).setValue(BlockStateProperties.TRIGGERED, flag) : null;
            case "minecraft:piston", "minecraft:sticky_piston" -> direction < 6 ? vanillaState(name.substring(10))
                    .setValue(BlockStateProperties.FACING, Direction.from3DDataValue(direction)).setValue(BlockStateProperties.EXTENDED, flag) : null;
            case "minecraft:piston_head" -> direction < 6 ? Blocks.PISTON_HEAD.defaultBlockState()
                    .setValue(BlockStateProperties.FACING, Direction.from3DDataValue(direction))
                    .setValue(BlockStateProperties.PISTON_TYPE, flag ? net.minecraft.world.level.block.state.properties.PistonType.STICKY : net.minecraft.world.level.block.state.properties.PistonType.DEFAULT) : null;
            case "minecraft:hopper" -> direction != 1 && direction < 6 ? Blocks.HOPPER.defaultBlockState()
                    .setValue(BlockStateProperties.FACING_HOPPER, Direction.from3DDataValue(direction)).setValue(BlockStateProperties.ENABLED, !flag) : null;
            case "minecraft:command_block" -> metadata <= 1 ? Blocks.COMMAND_BLOCK.defaultBlockState() : null;
            case "minecraft:daylight_detector" -> Blocks.DAYLIGHT_DETECTOR.defaultBlockState().setValue(BlockStateProperties.POWER, metadata);
            case "minecraft:fence", "minecraft:nether_brick_fence", "minecraft:glass_pane", "minecraft:iron_bars" -> metadata == 0
                    ? name.equals("minecraft:fence") ? Blocks.OAK_FENCE.defaultBlockState() : vanillaState(name.substring(10)) : null;
            case "minecraft:fence_gate" -> metadata < 8 ? Blocks.OAK_FENCE_GATE.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3)).setValue(BlockStateProperties.OPEN, (metadata & 4) != 0) : null;
            case "minecraft:standing_sign" -> Blocks.OAK_SIGN.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, metadata);
            case "minecraft:trapdoor" -> Blocks.OAK_TRAPDOOR.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, switch (metadata & 3) { case 0 -> Direction.NORTH; case 1 -> Direction.SOUTH; case 2 -> Direction.WEST; default -> Direction.EAST; })
                    .setValue(BlockStateProperties.OPEN, (metadata & 4) != 0)
                    .setValue(BlockStateProperties.HALF, flag ? net.minecraft.world.level.block.state.properties.Half.TOP : net.minecraft.world.level.block.state.properties.Half.BOTTOM);
            case "minecraft:rail" -> metadata < 10 ? Blocks.RAIL.defaultBlockState()
                    .setValue(BlockStateProperties.RAIL_SHAPE, net.minecraft.world.level.block.state.properties.RailShape.values()[metadata]) : null;
            case "minecraft:golden_rail", "minecraft:activator_rail", "minecraft:detector_rail" -> direction < 6
                    ? (name.equals("minecraft:golden_rail") ? Blocks.POWERED_RAIL.defaultBlockState() : vanillaState(name.substring(10)))
                    .setValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT, net.minecraft.world.level.block.state.properties.RailShape.values()[direction]).setValue(BlockStateProperties.POWERED, flag) : null;
            case "minecraft:torch" -> metadata == 5 ? Blocks.TORCH.defaultBlockState() : metadata >= 1 && metadata <= 4
                    ? Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, legacyWallDirection(metadata)) : null;
            case "minecraft:tnt" -> metadata <= 1 ? Blocks.TNT.defaultBlockState().setValue(BlockStateProperties.UNSTABLE, metadata == 1) : null;
            case "minecraft:tripwire_hook" -> Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3))
                    .setValue(BlockStateProperties.ATTACHED, (metadata & 4) != 0).setValue(BlockStateProperties.POWERED, flag);
            case "minecraft:tripwire" -> Blocks.TRIPWIRE.defaultBlockState().setValue(BlockStateProperties.POWERED, (metadata & 1) != 0)
                    .setValue(BlockStateProperties.ATTACHED, (metadata & 4) != 0).setValue(BlockStateProperties.DISARMED, flag);
            case "minecraft:vine" -> Blocks.VINE.defaultBlockState().setValue(BlockStateProperties.SOUTH, (metadata & 1) != 0)
                    .setValue(BlockStateProperties.WEST, (metadata & 2) != 0).setValue(BlockStateProperties.NORTH, (metadata & 4) != 0).setValue(BlockStateProperties.EAST, flag);
            default -> null;
        };
    }

    private static Direction legacyWallDirection(int metadata) {
        return switch (metadata) { case 1 -> Direction.EAST; case 2 -> Direction.WEST; case 3 -> Direction.SOUTH; default -> Direction.NORTH; };
    }

    private static boolean vanillaDeviceStateMatches(String name, BlockState expected, BlockState actual) {
        return switch (name) {
            case "minecraft:stone_button", "minecraft:wooden_button" -> sameProperties(expected, actual,
                    BlockStateProperties.ATTACH_FACE, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.POWERED);
            case "minecraft:lever" -> sameProperties(expected, actual, BlockStateProperties.ATTACH_FACE, BlockStateProperties.POWERED)
                    && (actual.getValue(BlockStateProperties.ATTACH_FACE) == net.minecraft.world.level.block.state.properties.AttachFace.WALL
                    ? sameProperties(expected, actual, BlockStateProperties.HORIZONTAL_FACING)
                    : expected.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == actual.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis());
            case "minecraft:chest", "minecraft:trapped_chest", "minecraft:ender_chest", "minecraft:ladder", "minecraft:wall_sign" -> sameProperties(expected, actual, BlockStateProperties.HORIZONTAL_FACING);
            case "minecraft:dispenser", "minecraft:dropper" -> sameProperties(expected, actual, BlockStateProperties.FACING, BlockStateProperties.TRIGGERED);
            case "minecraft:piston", "minecraft:sticky_piston" -> sameProperties(expected, actual, BlockStateProperties.FACING, BlockStateProperties.EXTENDED);
            case "minecraft:piston_head" -> sameProperties(expected, actual, BlockStateProperties.FACING, BlockStateProperties.PISTON_TYPE);
            case "minecraft:hopper" -> sameProperties(expected, actual, BlockStateProperties.FACING_HOPPER, BlockStateProperties.ENABLED);
            case "minecraft:daylight_detector" -> sameProperties(expected, actual, BlockStateProperties.POWER);
            case "minecraft:fence", "minecraft:nether_brick_fence", "minecraft:glass_pane", "minecraft:iron_bars" -> true;
            case "minecraft:fence_gate" -> sameProperties(expected, actual, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.OPEN);
            case "minecraft:standing_sign" -> sameProperties(expected, actual, BlockStateProperties.ROTATION_16);
            case "minecraft:trapdoor" -> sameProperties(expected, actual, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.OPEN, BlockStateProperties.HALF);
            case "minecraft:rail" -> sameProperties(expected, actual, BlockStateProperties.RAIL_SHAPE);
            case "minecraft:golden_rail", "minecraft:activator_rail", "minecraft:detector_rail" -> sameProperties(expected, actual, BlockStateProperties.RAIL_SHAPE_STRAIGHT, BlockStateProperties.POWERED);
            case "minecraft:torch" -> !expected.is(Blocks.WALL_TORCH) || sameProperties(expected, actual, BlockStateProperties.HORIZONTAL_FACING);
            case "minecraft:tnt" -> sameProperties(expected, actual, BlockStateProperties.UNSTABLE);
            case "minecraft:tripwire_hook" -> sameProperties(expected, actual, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ATTACHED, BlockStateProperties.POWERED);
            case "minecraft:vine" -> sameProperties(expected, actual, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.NORTH, BlockStateProperties.EAST);
            default -> false;
        };
    }

    private static boolean sameProperties(BlockState expected, BlockState actual, net.minecraft.world.level.block.state.properties.Property<?>... properties) {
        for (var property : properties) if (!expected.getValue(property).equals(actual.getValue(property))) return false;
        return true;
    }

    private static BlockState vanillaSubtype(int metadata, String... paths) {
        return metadata >= 0 && metadata < paths.length ? vanillaState(paths[metadata]) : null;
    }

    private static BlockState vanillaState(String path) {
        ResourceLocation id = new ResourceLocation("minecraft", path);
        return ForgeRegistries.BLOCKS.containsKey(id) ? ForgeRegistries.BLOCKS.getValue(id).defaultBlockState() : null;
    }

    private static boolean vanillaSubtypeStateMatches(String name, BlockState expected, BlockState actual) {
        // Old BlockStem computes its attachment from neighbors at stored age 7.
        if (actual.getBlock() == attachedStem(name)) return expected.getValue(BlockStateProperties.AGE_7) == 7;
        if (expected.getBlock() != actual.getBlock()) return false;
        if (LEGACY_VANILLA_DEVICE_FAMILIES.contains(name)) return vanillaDeviceStateMatches(name, expected, actual);
        if (name.equals("minecraft:sapling")) {
            return expected.getValue(net.minecraft.world.level.block.SaplingBlock.STAGE).equals(actual.getValue(net.minecraft.world.level.block.SaplingBlock.STAGE));
        }
        if (name.equals("minecraft:quartz_block") && expected.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)) {
            return expected.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) == actual.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS);
        }
        return switch (name) {
            case "minecraft:redstone_wire" -> expected.getValue(BlockStateProperties.POWER).equals(actual.getValue(BlockStateProperties.POWER));
            // These original subtype carriers have only neighbor-derived modern properties.
            case "minecraft:wool", "minecraft:stained_hardened_clay", "minecraft:stained_glass", "minecraft:stained_glass_pane",
                    "minecraft:carpet", "minecraft:stonebrick", "minecraft:sandstone", "minecraft:monster_egg",
                    "minecraft:red_flower", "minecraft:yellow_flower", "minecraft:tallgrass", "minecraft:sapling",
                    "minecraft:quartz_block", "minecraft:cobblestone_wall" -> true;
            default -> actual == expected;
        };
    }

    private static Block attachedStem(String name) {
        return switch (name) {
            case "minecraft:melon_stem" -> Blocks.ATTACHED_MELON_STEM;
            case "minecraft:pumpkin_stem" -> Blocks.ATTACHED_PUMPKIN_STEM;
            default -> null;
        };
    }

    private static Predicate<Context> configuredMaterialMatcher(String name, List<String> warnings, int index) {
        if (name == null) {
            warnings.add("Entry #" + index + " has an empty matchesMaterial.");
            return null;
        }

        String material = name.toLowerCase(Locale.ROOT);
        Predicate<Context> fallback = switch (material) {
            case "wood" -> context -> context.state().is(BlockTags.LOGS)
                    || context.state().is(BlockTags.PLANKS)
                    || isLegacyWoodenMaterial(context);
            case "leaves" -> context -> context.state().is(BlockTags.LEAVES)
                    || context.state().is(ModBlocks.WASTE_LEAVES.get());
            case "plants" -> LegacyFalloutConversions::isLegacyPlantMaterial;
            case "vine" -> LegacyFalloutConversions::isLegacyVineMaterial;
            case "grass" -> LegacyFalloutConversions::isLegacyGrassMaterial;
            case "ground" -> LegacyFalloutConversions::isLegacyGroundMaterial;
            case "rock" -> LegacyFalloutConversions::isLegacyRockMaterial;
            case "sand" -> LegacyFalloutConversions::isLegacySandMaterial;
            case "iron" -> LegacyFalloutConversions::isLegacyIronMaterial;
            case "anvil", "water", "lava", "sponge", "cloth", "fire", "circuits", "carpet", "redstonelight",
                    "tnt", "coral", "ice", "packedice", "craftedsnow", "cactus", "gourd", "dragonegg", "portal", "cake", "web" ->
                    context -> matchesSourceVanillaMaterial(context, material);
            case "clay" -> matchesBlock(Blocks.CLAY);
            case "snow" -> matchesBlock(Blocks.SNOW);
            default -> {
                warnings.add("Entry #" + index + " uses unported material matcher '" + name + "'.");
                yield null;
            }
        };
        if (fallback == null) {
            return null;
        }
        return context -> isSourceVanillaMaterial(context)
                ? matchesSourceVanillaMaterial(context, material) : fallback.test(context);
    }

    private static List<WeightedOutcome> readOutcomes(JsonElement element, List<String> warnings, int entryIndex) {
        if (element == null || !element.isJsonArray()) {
            return List.of();
        }

        List<WeightedOutcome> outcomes = new ArrayList<>();
        JsonArray json = element.getAsJsonArray();
        for (int outcomeIndex = 0; outcomeIndex < json.size(); outcomeIndex++) {
            JsonElement substitution = json.get(outcomeIndex);
            if (!substitution.isJsonArray() || substitution.getAsJsonArray().size() < 3) {
                warnings.add("Entry #" + entryIndex + " has a malformed substitution at index " + outcomeIndex + ".");
                continue;
            }

            JsonArray values = substitution.getAsJsonArray();
            String name = values.get(0).getAsString();
            int metadata = values.get(1).getAsInt();
            int weight = values.get(2).getAsInt();
            WeightedOutcome outcome = resolveOutcome(name, metadata, weight, warnings, entryIndex);
            if (outcome != null) {
                outcomes.add(outcome);
            }
        }
        return outcomes;
    }

    private static WeightedOutcome resolveOutcome(String name, int metadata, int weight, List<String> warnings, int entryIndex) {
        String normalized = normalizeName(name);
        if ("hbm:tile.machine_furnace_brick_on".equals(normalized) || "hbm:tile.machine_furnace_brick_off".equals(normalized)) {
            if (metadata < 0 || metadata > 15) {
                warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' is outside the source native domain and was skipped.");
                return null;
            }
            var furnace = (com.hbm.ntm.block.BrickFurnaceBlock) ModBlocks.MACHINE_FURNACE_BRICK.get();
            boolean lit = normalized.endsWith("_on");
            return new WeightedOutcome(weight,
                    context -> furnace.legacyFalloutState(context.level(), context.pos(), lit, metadata),
                    (context, replacement) -> furnace.applyLegacyFalloutReplacement(context.level(), context.pos(), lit, metadata));
        }
        if (isLegacyHbmFamily(normalized)) {
            BlockState state = legacyHbmFamilyState(normalized, metadata);
            if (state == null) {
                warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' has no valid modern family state and was skipped.");
                return null;
            }
            return normalized.equals("hbm:tile.block_slag") ? sourceDeviceOutcome(weight, state, metadata)
                    : new WeightedOutcome(weight, context -> state);
        }
        if (isConfiguredSourceFamily(normalized)) {
            if (REVIEWED_VANILLA_FAMILIES.contains(normalized)) {
                StateProjection projection = reviewedVanillaProjection(normalized, metadata);
                if (projection == null || !reviewedOutputSupported(normalized, metadata)) {
                    warnings.add("Entry #" + entryIndex + " source output '" + name + "' has invalid or unrepresented metadata and was skipped.");
                    return null;
                }
                return projectedOutcome(weight, projection, metadata);
            }
            BlockState state = configuredSourceFamilyState(normalized, metadata);
            if (state == null) {
                warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' has no valid source state and was skipped.");
                return null;
            }
            return LEGACY_VANILLA_DEVICE_FAMILIES.contains(normalized) ? sourceDeviceOutcome(weight, state, metadata)
                    : new WeightedOutcome(weight, context -> state);
        }
        Block block = resolveBlock(normalized);
        if (block == null) {
            warnings.add("Entry #" + entryIndex + " substitutes unavailable block '" + name + "'.");
            return null;
        }
        if (isContextCrane(block)) {
            WeightedOutcome outcome = craneOutcome(weight, block, metadata);
            if (outcome == null) warnings.add("Entry #" + entryIndex + " crane metadata is outside0..5 and was skipped.");
            return outcome;
        }
        if (block == Blocks.MOVING_PISTON) {
            warnings.add("Entry #" + entryIndex + " moving piston output requires an existing stored-block/owner context and was skipped.");
            return null;
        }
        if (block instanceof com.hbm.ntm.block.TrinketBlock) {
            if (metadata < 0 || metadata > 15) {
                warnings.add("Entry #" + entryIndex + " trinket yaw is outside0..15 and was skipped.");
                return null;
            }
            return new WeightedOutcome(weight, context -> {
                if (!context.level().isOutsideBuildHeight(context.pos()) && context.level().hasChunkAt(context.pos())) {
                    BlockState actual = context.level().getBlockState(context.pos());
                    if (actual.is(block)) return actual;
                }
                return block.defaultBlockState();
            }, (context, replacement) -> {
                context.level().setBlock(context.pos(), replacement, 3);
                if (context.level().getBlockEntity(context.pos()) instanceof com.hbm.ntm.blockentity.TrinketBlockEntity trinket
                        && trinket.yawSteps() != metadata) trinket.setYawSteps(metadata);
            });
        }
        if (KnownMetadata.PROJECTIONS.containsKey(block)) {
            StateProjection projection = KnownMetadata.PROJECTIONS.get(block).get(metadata);
            // Double-slab raw bit8 is not retained by this carrier. Preserve the
            // previously supported native default only; do not approve new lossy outputs.
            ResourceLocation projectedId = ForgeRegistries.BLOCKS.getKey(block);
            if (block instanceof LegacyMultiSlabBlock && projectedId != null
                    && projectedId.getPath().contains("_double_slab") && metadata != 0) projection = null;
            // Literal split modern IDs historically accepted their own default0.
            // This spelling is independent of a generic legacy family selector.
            if (projection == null && metadata == 0 && (isReviewedNativeBlock(block)
                    || block instanceof com.hbm.ntm.block.CrateBlock || block instanceof com.hbm.ntm.block.LegacySteelBeamBlock || facingContract(block) != null)) {
                return new WeightedOutcome(weight, context -> block.defaultBlockState());
            }
            if (projection == null) {
                warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' has no source-backed projection and was skipped.");
                return null;
            }
            return projectedOutcome(weight, projection, metadata);
        }
        if (block instanceof ConveyorBlock || block instanceof FluidDuctBoxBlock || KnownMetadata.DEVICE_SOURCES.containsKey(block)) {
            BlockState state;
            if (block instanceof ConveyorBlock conveyor) {
                int max = conveyor instanceof LiftConveyorBlock || conveyor instanceof ChuteConveyorBlock ? 5 : 13;
                state = metadata >= 2 && metadata <= max ? conveyor.stateFromLegacyMetadata(metadata) : null;
            } else if (block instanceof FluidDuctBoxBlock) {
                state = metadata >= 0 && metadata < FluidDuctBoxBlock.LEGACY_METADATA_COUNT
                        ? block.defaultBlockState().setValue(FluidDuctBoxBlock.LEGACY_METADATA, metadata) : null;
            } else {
                state = vanillaDeviceState(KnownMetadata.DEVICE_SOURCES.get(block), metadata);
                if (state != null && !state.is(block)) state = null;
            }
            if (state == null) {
                warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' has no valid source state and was skipped.");
                return null;
            }
            return sourceDeviceOutcome(weight, state, metadata);
        }
        if (block instanceof com.hbm.ntm.multiblock.LegacyIndependentDummyBlock) {
            if (metadata < 0 || metadata > 15) {
                warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' is outside the native source state domain and was skipped.");
                return null;
            }
            BlockState state = block.defaultBlockState().setValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META, metadata);
            return new WeightedOutcome(weight, context -> state);
        }
        if (metadata != 0
                && !(block instanceof LegacySellafieldBlock)
                && !(block instanceof LegacySellafieldSlakedBlock)
                && !isGlyphidMetadataOwner(block)) {
            warnings.add("Entry #" + entryIndex + " metadata for '" + name + "' has no modern state mapping and was skipped.");
            return null;
        }
        return new WeightedOutcome(weight, context -> configuredState(block, metadata, context));
    }

    private static BlockState configuredState(Block block, int metadata, Context context) {
        return setLegacyState(block.defaultBlockState(), metadata);
    }

    private static boolean isAssembledCarrier(Block block) {
        return block instanceof com.hbm.ntm.block.PWRAssembledBlock || block instanceof com.hbm.ntm.block.ICFAssembledBlock
                || block instanceof com.hbm.ntm.block.Mk2PileStructureBlock || block instanceof com.hbm.ntm.block.Mk2PileDeviceBlock
                || block instanceof com.hbm.ntm.block.CustomMissileLauncherBlock || block instanceof com.hbm.ntm.block.SatelliteDockBlock;
    }

    private static boolean isContextCrane(Block block) {
        if (!(block instanceof com.hbm.ntm.block.CraneLogisticsBlock crane)) return false;
        return switch (crane.kind()) {
            case EXTRACTOR, GRABBER, BOXER, INSERTER, UNBOXER -> true;
            default -> false;
        };
    }

    private static com.hbm.ntm.blockentity.CraneLogisticsBlockEntity actualCrane(Context context) {
        return isActualLoadedCell(context) && context.state().getBlock() instanceof com.hbm.ntm.block.CraneLogisticsBlock block
                // Level#getBlockEntity lazily creates a missing native owner. A
                // metadata query must only observe the existing loaded owner.
                && context.level().getChunkAt(context.pos()).getBlockEntities().get(context.pos())
                        instanceof com.hbm.ntm.blockentity.CraneLogisticsBlockEntity crane
                && !crane.isRemoved() && block.kind() == crane.kind() ? crane : null;
    }

    private static WeightedOutcome craneOutcome(int weight, Block block, int metadata) {
        if (metadata < 0 || metadata > 5) return null;
        return new WeightedOutcome(weight, context -> {
            if (context.level().isOutsideBuildHeight(context.pos()) || !context.level().hasChunkAt(context.pos())) return null;
            BlockState actual = context.level().getBlockState(context.pos());
            if (actual.is(block)) {
                var owner = actualCrane(new Context(context.level(), context.pos(), actual, context.distancePercent()));
                return owner == null ? null : actual;
            }
            return block.defaultBlockState().setValue(com.hbm.ntm.block.CraneLogisticsBlock.FACING, Direction.from3DDataValue(metadata));
        }, (context, replacement) -> {
            if (context.level().getBlockState(context.pos()) != replacement) context.level().setBlock(context.pos(), replacement, 3);
            var owner = actualCrane(new Context(context.level(), context.pos(), context.level().getBlockState(context.pos()), context.distancePercent()));
            if (owner != null) owner.setLegacyInputSide(metadata);
        });
    }

    private static WeightedOutcome projectedOutcome(int weight, StateProjection projection, int metadata) {
        return new WeightedOutcome(weight, context -> {
            BlockState requested = projection.state();
            BlockState actual = !context.level().isOutsideBuildHeight(context.pos()) && context.level().hasChunkAt(context.pos())
                    ? context.level().getBlockState(context.pos()) : null;
            if (actual != null && actual.is(requested.getBlock())) {
                Integer actualMeta = knownLegacyMetadata(new Context(context.level(), context.pos(), actual, context.distancePercent()));
                if (actualMeta != null && actualMeta.intValue() == metadata && projection.matches(actual)) return actual;
                // Stored original block/core/ownership is not fabricated by setting PORT or ROLE.
                if (isAssembledCarrier(requested.getBlock())) return null;
                requested = projection.copyFields(actual);
            } else if (isAssembledCarrier(requested.getBlock())) {
                return null;
            }
            if (requested.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) {
                boolean upper = requested.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
                BlockPos other = upper ? context.pos().below() : context.pos().above();
                if (!context.level().isOutsideBuildHeight(other) && context.level().hasChunkAt(other)) {
                    BlockState counterpart = context.level().getBlockState(other);
                    if (counterpart.is(requested.getBlock())
                            && counterpart.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != requested.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                        if (upper) requested = requested.setValue(BlockStateProperties.HORIZONTAL_FACING, counterpart.getValue(BlockStateProperties.HORIZONTAL_FACING))
                                .setValue(BlockStateProperties.OPEN, counterpart.getValue(BlockStateProperties.OPEN));
                        else requested = requested.setValue(BlockStateProperties.DOOR_HINGE, counterpart.getValue(BlockStateProperties.DOOR_HINGE));
                    }
                }
            }
            if (requested.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                    && requested.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT) {
                BlockPos other = context.pos().relative(requested.getValue(BlockStateProperties.HORIZONTAL_FACING));
                if (!context.level().isOutsideBuildHeight(other) && context.level().hasChunkAt(other)) {
                    BlockState head = context.level().getBlockState(other);
                    if (head.is(requested.getBlock()) && head.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD
                            && head.getValue(BlockStateProperties.HORIZONTAL_FACING) == requested.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
                        requested = requested.setValue(net.minecraft.world.level.block.BedBlock.OCCUPIED, head.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED));
                    }
                }
            }
            return requested;
        });
    }

    /** The projection lists source-owned fields explicitly; other modern fields are preserved. */
    private record StateProjection(BlockState state, java.util.List<net.minecraft.world.level.block.state.properties.Property<?>> properties) {
        private boolean matches(BlockState actual) {
            return actual.is(state.getBlock()) && properties.stream().allMatch(property -> actual.getValue(property).equals(state.getValue(property)));
        }

        private BlockState copyFields(BlockState actual) {
            for (var property : properties) actual = copyField(actual, state, property);
            return actual;
        }

        private static <T extends Comparable<T>> BlockState copyField(BlockState target, BlockState source,
                net.minecraft.world.level.block.state.properties.Property<T> property) {
            return target.setValue(property, source.getValue(property));
        }
    }

    /** Source reader metadata, bound to the actual owner's typed direction field. */
    private record DirectionMetadata(net.minecraft.world.level.block.state.properties.DirectionProperty property,
            java.util.Map<Direction, Integer> values) {
        private StateProjection project(Block block, int metadata) {
            // Canonical output for axis-only sources is fixed N/E; inverse may accept both axis directions.
            for (Direction direction : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN, Direction.UP}) {
                Integer value = values.get(direction);
                if (value != null && value.intValue() == metadata) {
                    return sourceProjection(block.defaultBlockState().setValue(property, direction), property);
                }
            }
            return null;
        }

        private Integer read(BlockState state) {
            return values.get(state.getValue(property));
        }
    }

    private static boolean isReviewedNativeBlock(Block block) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        return id != null && REVIEWED_NATIVE_BLOCK_IDS.contains(id.toString());
    }

    private static StateProjection sourceProjection(BlockState state,
            net.minecraft.world.level.block.state.properties.Property<?>... fields) {
        return state == null ? null : new StateProjection(state, java.util.List.of(fields));
    }

    private static StateProjection reviewedVanillaProjection(String name, int metadata) {
        if (metadata < 0 || metadata > 15) return null;
        String path = name.substring("minecraft:".length());
        if (path.endsWith("_stairs")) {
            BlockState state = vanillaState(path.equals("stone_stairs") ? "cobblestone_stairs" : path);
            return state == null ? null : projectAsphaltStairs(state.getBlock(), metadata);
        }
        if (path.equals("stone_slab") || path.equals("double_stone_slab") || path.equals("wooden_slab") || path.equals("double_wooden_slab")) {
            boolean wood = path.contains("wooden"), doubled = path.startsWith("double_");
            if (doubled && !wood) {
                BlockState smooth = switch (metadata) {
                    case 8 -> Blocks.SMOOTH_STONE.defaultBlockState();
                    case 9 -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                    case 15 -> Blocks.SMOOTH_QUARTZ.defaultBlockState();
                    default -> null;
                };
                if (smooth != null) return sourceProjection(smooth);
            }
            BlockState slab = wood ? vanillaSubtype(metadata & 7, "oak_slab", "spruce_slab", "birch_slab", "jungle_slab", "acacia_slab", "dark_oak_slab")
                    : vanillaSubtype(metadata & 7, "smooth_stone_slab", "sandstone_slab", "petrified_oak_slab", "cobblestone_slab", "brick_slab", "stone_brick_slab", "nether_brick_slab", "quartz_slab");
            return slab == null ? null : sourceProjection(slab.setValue(BlockStateProperties.SLAB_TYPE,
                    doubled ? SlabType.DOUBLE : metadata < 8 ? SlabType.BOTTOM : SlabType.TOP), BlockStateProperties.SLAB_TYPE);
        }
        if (path.equals("wooden_door") || path.equals("iron_door")) {
            return projectDoorBunker(path.equals("wooden_door") ? Blocks.OAK_DOOR : Blocks.IRON_DOOR, metadata);
        }
        if (path.equals("bed")) {
            boolean head = (metadata & 8) != 0;
            if (!head && metadata >= 4) return null;
            BlockState state = Blocks.RED_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3))
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, head ? net.minecraft.world.level.block.state.properties.BedPart.HEAD : net.minecraft.world.level.block.state.properties.BedPart.FOOT);
            return head ? sourceProjection(state.setValue(net.minecraft.world.level.block.BedBlock.OCCUPIED, (metadata & 4) != 0),
                    BlockStateProperties.HORIZONTAL_FACING, net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.BedBlock.OCCUPIED)
                    : sourceProjection(state, BlockStateProperties.HORIZONTAL_FACING, net.minecraft.world.level.block.BedBlock.PART);
        }
        if (path.equals("double_plant")) {
            BlockState plant = vanillaSubtype(metadata, "sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony");
            return plant == null ? null : sourceProjection(plant.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), BlockStateProperties.DOUBLE_BLOCK_HALF);
        }
        if (path.equals("brewing_stand")) {
            return metadata < 8 ? sourceProjection(Blocks.BREWING_STAND.defaultBlockState()
                    .setValue(BlockStateProperties.HAS_BOTTLE_0, (metadata & 1) != 0)
                    .setValue(BlockStateProperties.HAS_BOTTLE_1, (metadata & 2) != 0)
                    .setValue(BlockStateProperties.HAS_BOTTLE_2, (metadata & 4) != 0),
                    BlockStateProperties.HAS_BOTTLE_0, BlockStateProperties.HAS_BOTTLE_1, BlockStateProperties.HAS_BOTTLE_2) : null;
        }
        if (path.equals("noteblock")) return metadata == 0 ? sourceProjection(Blocks.NOTE_BLOCK.defaultBlockState()) : null;
        if (path.equals("jukebox")) return metadata < 2 ? sourceProjection(Blocks.JUKEBOX.defaultBlockState().setValue(BlockStateProperties.HAS_RECORD, metadata == 1), BlockStateProperties.HAS_RECORD) : null;
        if (path.equals("flower_pot")) return sourceProjection(vanillaSubtype(metadata, "flower_pot", "potted_poppy", "potted_dandelion", "potted_oak_sapling", "potted_spruce_sapling", "potted_birch_sapling", "potted_jungle_sapling", "potted_red_mushroom", "potted_brown_mushroom", "potted_cactus", "potted_dead_bush", "potted_fern", "potted_acacia_sapling", "potted_dark_oak_sapling"));
        if (path.equals("dirt")) return sourceProjection(vanillaSubtype(metadata, "dirt", "coarse_dirt", "podzol"));
        if (path.equals("cake")) return metadata < 6 ? sourceProjection(Blocks.CAKE.defaultBlockState().setValue(BlockStateProperties.BITES, metadata), BlockStateProperties.BITES) : null;
        if (path.equals("brown_mushroom_block") || path.equals("red_mushroom_block")) {
            int mask = switch (metadata) {
                case 0 -> 0; case 1 -> 21; case 2 -> 5; case 3 -> 37; case 4 -> 17; case 5 -> 1;
                case 6 -> 33; case 7 -> 25; case 8 -> 9; case 9 -> 41; case 14 -> 63; default -> -1;
            };
            if (mask < 0) return null;
            return sourceProjection((path.startsWith("red_") ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState()
                    .setValue(BlockStateProperties.UP, (mask & 1) != 0).setValue(BlockStateProperties.DOWN, (mask & 2) != 0)
                    .setValue(BlockStateProperties.NORTH, (mask & 4) != 0).setValue(BlockStateProperties.SOUTH, (mask & 8) != 0)
                    .setValue(BlockStateProperties.WEST, (mask & 16) != 0).setValue(BlockStateProperties.EAST, (mask & 32) != 0),
                    BlockStateProperties.UP, BlockStateProperties.DOWN, BlockStateProperties.NORTH, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.EAST);
        }
        if (path.equals("furnace") || path.equals("lit_furnace")) {
            return metadata >= 2 && metadata <= 5 ? sourceProjection(Blocks.FURNACE.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from3DDataValue(metadata))
                    .setValue(BlockStateProperties.LIT, path.startsWith("lit_")), BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.LIT) : null;
        }
        if (path.equals("redstone_ore") || path.equals("lit_redstone_ore") || path.equals("redstone_lamp") || path.equals("lit_redstone_lamp")) {
            return metadata == 0 ? sourceProjection((path.endsWith("_ore") ? Blocks.REDSTONE_ORE : Blocks.REDSTONE_LAMP).defaultBlockState()
                    .setValue(BlockStateProperties.LIT, path.startsWith("lit_")), BlockStateProperties.LIT) : null;
        }
        if (path.equals("redstone_torch") || path.equals("unlit_redstone_torch")) {
            boolean lit = !path.startsWith("unlit_");
            if (metadata == 5) return sourceProjection(Blocks.REDSTONE_TORCH.defaultBlockState().setValue(BlockStateProperties.LIT, lit), BlockStateProperties.LIT);
            if (metadata < 1 || metadata > 4) return null;
            Direction face = switch (metadata) { case 1 -> Direction.EAST; case 2 -> Direction.WEST; case 3 -> Direction.SOUTH; default -> Direction.NORTH; };
            return sourceProjection(Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face).setValue(BlockStateProperties.LIT, lit), BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.LIT);
        }
        if (path.equals("unpowered_repeater") || path.equals("powered_repeater")) {
            return sourceProjection(Blocks.REPEATER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3))
                    .setValue(BlockStateProperties.DELAY, 1 + (metadata >> 2)).setValue(BlockStateProperties.POWERED, path.startsWith("powered_")),
                    BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.DELAY, BlockStateProperties.POWERED);
        }
        if (path.equals("unpowered_comparator")) {
            if (metadata >= 8) return null;
            return sourceProjection(Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.from2DDataValue(metadata & 3))
                    .setValue(BlockStateProperties.MODE_COMPARATOR, (metadata & 4) == 0 ? net.minecraft.world.level.block.state.properties.ComparatorMode.COMPARE : net.minecraft.world.level.block.state.properties.ComparatorMode.SUBTRACT)
                    .setValue(BlockStateProperties.POWERED, false), BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.MODE_COMPARATOR, BlockStateProperties.POWERED);
        }
        return null;
    }

    private static Integer insertedPotMetadata(Block block) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        if (id == null || !id.getNamespace().equals("minecraft")) return null;
        return switch (id.getPath()) {
            case "potted_poppy", "potted_dandelion", "potted_oak_sapling", "potted_red_mushroom", "potted_brown_mushroom", "potted_cactus", "potted_dead_bush" -> 0;
            case "potted_spruce_sapling", "potted_blue_orchid" -> 1;
            case "potted_birch_sapling", "potted_fern", "potted_allium" -> 2;
            case "potted_jungle_sapling", "potted_azure_bluet" -> 3;
            case "potted_acacia_sapling", "potted_red_tulip" -> 4;
            case "potted_dark_oak_sapling", "potted_orange_tulip" -> 5;
            case "potted_white_tulip" -> 6; case "potted_pink_tulip" -> 7; case "potted_oxeye_daisy" -> 8;
            default -> null;
        };
    }

    private static boolean reviewedFamilyIdentity(String source, BlockState actual) {
        if (source.equals("minecraft:flower_pot")) return actual.getBlock() instanceof net.minecraft.world.level.block.FlowerPotBlock && isReviewedNativeBlock(actual.getBlock());
        if (source.equals("minecraft:double_plant")) {
            for (int meta = 0; meta < 6; meta++) if (actual.is(reviewedVanillaProjection(source, meta).state().getBlock())) return true;
            return false;
        }
        for (int meta = 0; meta < 16; meta++) {
            StateProjection projection = reviewedVanillaProjection(source, meta);
            if (projection != null && projection.matches(actual)) return true;
        }
        return false;
    }

    private static boolean reviewedOutputSupported(String source, int meta) {
        return switch (source) {
            case "minecraft:double_stone_slab" -> meta == 0 || meta == 1 || meta == 7 || meta == 8 || meta == 9 || meta == 15;
            case "minecraft:double_wooden_slab" -> false;
            case "minecraft:flower_pot" -> meta == 0;
            default -> true;
        };
    }

    private static StateProjection reviewedDirectProjection(Block block, int metadata) {
        if (!isReviewedNativeBlock(block)) return null;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        if (!id.getNamespace().equals("minecraft")) {
            if (block instanceof com.hbm.ntm.block.LegacyCoriumFiniteBlock corium) return metadata >= 0 && metadata <= 5
                    ? sourceProjection(corium.legacyState(metadata), com.hbm.ntm.block.LegacyCoriumFiniteBlock.LEVEL) : null;
            return block instanceof com.hbm.ntm.block.LegacyGasBlock && metadata == 0 ? sourceProjection(block.defaultBlockState()) : null;
        }
        if (block == Blocks.WATER || block == Blocks.LAVA) return metadata >= 0 && metadata <= 15
                ? sourceProjection(block.defaultBlockState().setValue(BlockStateProperties.LEVEL, metadata), BlockStateProperties.LEVEL) : null;
        String path = id.getPath();
        if (path.startsWith("potted_")) {
            Integer inserted = insertedPotMetadata(block);
            boolean exact = java.util.Set.of("potted_blue_orchid", "potted_allium", "potted_azure_bluet", "potted_red_tulip", "potted_orange_tulip", "potted_white_tulip", "potted_pink_tulip", "potted_oxeye_daisy").contains(path);
            return metadata == (exact ? inserted : 0) ? sourceProjection(block.defaultBlockState()) : null;
        }
        String family = switch (path) {
            case "cobblestone_stairs" -> "stone_stairs";
            case "smooth_stone_slab", "sandstone_slab", "petrified_oak_slab", "cobblestone_slab", "brick_slab", "stone_brick_slab", "nether_brick_slab", "quartz_slab" -> "stone_slab";
            case "oak_slab", "spruce_slab", "birch_slab", "jungle_slab", "acacia_slab", "dark_oak_slab" -> "wooden_slab";
            case "smooth_stone", "smooth_sandstone", "smooth_quartz" -> "double_stone_slab";
            case "oak_door" -> "wooden_door";
            case "red_bed" -> "bed";
            case "sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony" -> "double_plant";
            case "note_block" -> "noteblock";
            case "coarse_dirt", "podzol" -> "dirt";
            case "redstone_wall_torch" -> "redstone_torch";
            case "repeater" -> "unpowered_repeater";
            case "comparator" -> "unpowered_comparator";
            default -> path;
        };
        StateProjection projection = REVIEWED_VANILLA_FAMILIES.contains("minecraft:" + family) ? reviewedVanillaProjection("minecraft:" + family, metadata) : null;
        if (projection == null || !projection.state().is(block)) return null;
        if (block == Blocks.REPEATER || block == Blocks.REDSTONE_WALL_TORCH) {
            var fields = new ArrayList<>(projection.properties());
            fields.remove(block == Blocks.REPEATER ? BlockStateProperties.POWERED : BlockStateProperties.LIT);
            return new StateProjection(projection.state(), java.util.List.copyOf(fields));
        }
        return projection;
    }

    private static boolean sameSourceIdentity(BlockState a, BlockState b) {
        if (!a.is(b.getBlock())) return false;
        Block block = a.getBlock();
        if (block instanceof net.minecraft.world.level.block.SlabBlock) {
            return (a.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) == (b.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE);
        }
        if (block instanceof net.minecraft.world.level.block.SlabBlock) {
            return (a.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) == (b.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE);
        }
        if (block == Blocks.FURNACE || block == Blocks.REDSTONE_ORE || block == Blocks.REDSTONE_LAMP || block == Blocks.REDSTONE_TORCH || block == Blocks.REDSTONE_WALL_TORCH) {
            return a.getValue(BlockStateProperties.LIT).equals(b.getValue(BlockStateProperties.LIT));
        }
        return block != Blocks.REPEATER || a.getValue(BlockStateProperties.POWERED).equals(b.getValue(BlockStateProperties.POWERED));
    }

    private static BlockState preserveActualSourceEquivalent(Context context, BlockState requested) {
        if (requested == null || context.level().isOutsideBuildHeight(context.pos()) || !context.level().hasChunkAt(context.pos())) return requested;
        BlockState actual = context.level().getBlockState(context.pos());
        if (!sameSourceIdentity(actual, requested)) return requested;
        Integer targetMeta = knownLegacyMetadata(requested);
        Integer actualMeta = knownLegacyMetadata(new Context(context.level(), context.pos(), actual, context.distancePercent()));
        return targetMeta != null && targetMeta.equals(actualMeta) ? actual : requested;
    }


    private static final java.util.Set<String> REVIEWED_FACING_INPUTS = java.util.Set.of(
            "hbm_ntm_rebirth:anvil_arsenic_bronze",
            "hbm_ntm_rebirth:anvil_bismuth_bronze",
            "hbm_ntm_rebirth:anvil_desh",
            "hbm_ntm_rebirth:anvil_dnt",
            "hbm_ntm_rebirth:anvil_ferrouranium",
            "hbm_ntm_rebirth:anvil_iron",
            "hbm_ntm_rebirth:anvil_lead",
            "hbm_ntm_rebirth:anvil_murky",
            "hbm_ntm_rebirth:anvil_osmiridium",
            "hbm_ntm_rebirth:anvil_saturnite",
            "hbm_ntm_rebirth:anvil_schrabidate",
            "hbm_ntm_rebirth:anvil_steel",
            "hbm_ntm_rebirth:barbed_wire",
            "hbm_ntm_rebirth:barbed_wire_acid",
            "hbm_ntm_rebirth:barbed_wire_fire",
            "hbm_ntm_rebirth:barbed_wire_poison",
            "hbm_ntm_rebirth:barbed_wire_ultradeath",
            "hbm_ntm_rebirth:barbed_wire_wither",
            "hbm_ntm_rebirth:blast_door",
            "hbm_ntm_rebirth:block_c4",
            "hbm_ntm_rebirth:block_semtex",
            "hbm_ntm_rebirth:bomb_multi",
            "hbm_ntm_rebirth:boxcar",
            "hbm_ntm_rebirth:broadcaster_pc",
            "hbm_ntm_rebirth:capacitor_bus",
            "hbm_ntm_rebirth:capacitor_copper",
            "hbm_ntm_rebirth:capacitor_gold",
            "hbm_ntm_rebirth:capacitor_niobium",
            "hbm_ntm_rebirth:capacitor_schrabidate",
            "hbm_ntm_rebirth:capacitor_tantalium",
            "hbm_ntm_rebirth:charge_c4",
            "hbm_ntm_rebirth:charge_dynamite",
            "hbm_ntm_rebirth:charge_miner",
            "hbm_ntm_rebirth:charge_semtex",
            "hbm_ntm_rebirth:charger",
            "hbm_ntm_rebirth:compact_launcher",
            "hbm_ntm_rebirth:crane_boxer",
            "hbm_ntm_rebirth:crane_extractor",
            "hbm_ntm_rebirth:crane_grabber",
            "hbm_ntm_rebirth:crane_inserter",
            "hbm_ntm_rebirth:crane_partitioner",
            "hbm_ntm_rebirth:crane_router",
            "hbm_ntm_rebirth:crane_unboxer",
            "hbm_ntm_rebirth:deco_computer",
            "hbm_ntm_rebirth:deco_emitter",
            "hbm_ntm_rebirth:dfc_core",
            "hbm_ntm_rebirth:dfc_emitter",
            "hbm_ntm_rebirth:dfc_injector",
            "hbm_ntm_rebirth:dfc_receiver",
            "hbm_ntm_rebirth:dfc_stabilizer",
            "hbm_ntm_rebirth:drone_waypoint",
            "hbm_ntm_rebirth:drone_waypoint_request",
            "hbm_ntm_rebirth:fluid_pump",
            "hbm_ntm_rebirth:foundry_outlet",
            "hbm_ntm_rebirth:foundry_slagtap",
            "hbm_ntm_rebirth:geiger",
            "hbm_ntm_rebirth:icf_controller",
            "hbm_ntm_rebirth:ladder_copper",
            "hbm_ntm_rebirth:ladder_gold",
            "hbm_ntm_rebirth:ladder_steel",
            "hbm_ntm_rebirth:ladder_sturdy",
            "hbm_ntm_rebirth:ladder_titanium",
            "hbm_ntm_rebirth:launch_table",
            "hbm_ntm_rebirth:machine_autosaw",
            "hbm_ntm_rebirth:machine_battery",
            "hbm_ntm_rebirth:machine_battery_potato",
            "hbm_ntm_rebirth:machine_boiler_off",
            "hbm_ntm_rebirth:machine_controller",
            "hbm_ntm_rebirth:machine_diesel",
            "hbm_ntm_rebirth:machine_dineutronium_battery",
            "hbm_ntm_rebirth:machine_electric_furnace_off",
            "hbm_ntm_rebirth:machine_electric_furnace_on",
            "hbm_ntm_rebirth:machine_funnel",
            "hbm_ntm_rebirth:machine_icf_press",
            "hbm_ntm_rebirth:machine_keyforge",
            "hbm_ntm_rebirth:machine_microwave",
            "hbm_ntm_rebirth:machine_missile_assembly",
            "hbm_ntm_rebirth:machine_puf6_tank",
            "hbm_ntm_rebirth:machine_radar",
            "hbm_ntm_rebirth:machine_shredder",
            "hbm_ntm_rebirth:machine_thresher",
            "hbm_ntm_rebirth:machine_turbine",
            "hbm_ntm_rebirth:machine_uf6_tank",
            "hbm_ntm_rebirth:nuke_boy",
            "hbm_ntm_rebirth:nuke_custom",
            "hbm_ntm_rebirth:nuke_fleija",
            "hbm_ntm_rebirth:nuke_fstbmb",
            "hbm_ntm_rebirth:nuke_gadget",
            "hbm_ntm_rebirth:nuke_man",
            "hbm_ntm_rebirth:nuke_mike",
            "hbm_ntm_rebirth:nuke_n2",
            "hbm_ntm_rebirth:nuke_prototype",
            "hbm_ntm_rebirth:nuke_solinium",
            "hbm_ntm_rebirth:nuke_tsar",
            "hbm_ntm_rebirth:piston_inserter",
            "hbm_ntm_rebirth:pneumatic_storage_access",
            "hbm_ntm_rebirth:pole_satellite_receiver",
            "hbm_ntm_rebirth:pwr_controller",
            "hbm_ntm_rebirth:radio_torch_controller",
            "hbm_ntm_rebirth:radio_torch_counter",
            "hbm_ntm_rebirth:radio_torch_logic",
            "hbm_ntm_rebirth:radio_torch_reader",
            "hbm_ntm_rebirth:radio_torch_receiver",
            "hbm_ntm_rebirth:radio_torch_sender",
            "hbm_ntm_rebirth:radiorec",
            "hbm_ntm_rebirth:rbmk_display",
            "hbm_ntm_rebirth:rbmk_display_blank",
            "hbm_ntm_rebirth:rbmk_gauge",
            "hbm_ntm_rebirth:rbmk_graph",
            "hbm_ntm_rebirth:rbmk_indicator",
            "hbm_ntm_rebirth:rbmk_key_pad",
            "hbm_ntm_rebirth:rbmk_lever",
            "hbm_ntm_rebirth:rbmk_numitron",
            "hbm_ntm_rebirth:rbmk_terminal",
            "hbm_ntm_rebirth:red_connector",
            "hbm_ntm_rebirth:red_connector_super",
            "hbm_ntm_rebirth:refueler",
            "hbm_ntm_rebirth:safe",
            "hbm_ntm_rebirth:sat_dock",
            "hbm_ntm_rebirth:steel_corner",
            "hbm_ntm_rebirth:steel_poles",
            "hbm_ntm_rebirth:steel_roof",
            "hbm_ntm_rebirth:steel_wall",
            "hbm_ntm_rebirth:struct_icf_core",
            "hbm_ntm_rebirth:tape_recorder",
            "hbm_ntm_rebirth:turret_sentry",
            "hbm_ntm_rebirth:turret_sentry_damaged",
            "hbm_ntm_rebirth:wood_barrier");

    private static DirectionMetadata facingContract(Block block) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        if (id == null) return null;
        return switch (id.toString()) {
            case "hbm_ntm_rebirth:anvil_arsenic_bronze", "hbm_ntm_rebirth:anvil_bismuth_bronze", "hbm_ntm_rebirth:anvil_desh", "hbm_ntm_rebirth:anvil_dnt", "hbm_ntm_rebirth:anvil_ferrouranium", "hbm_ntm_rebirth:anvil_iron", "hbm_ntm_rebirth:anvil_lead", "hbm_ntm_rebirth:anvil_murky", "hbm_ntm_rebirth:anvil_osmiridium", "hbm_ntm_rebirth:anvil_saturnite", "hbm_ntm_rebirth:anvil_schrabidate", "hbm_ntm_rebirth:anvil_steel" -> new DirectionMetadata(com.hbm.ntm.block.NTMAnvilBlock.FACING, java.util.Map.of(Direction.EAST, 2, Direction.NORTH, 5, Direction.SOUTH, 4, Direction.WEST, 3));
            case "hbm_ntm_rebirth:barbed_wire", "hbm_ntm_rebirth:barbed_wire_acid", "hbm_ntm_rebirth:barbed_wire_fire", "hbm_ntm_rebirth:barbed_wire_poison", "hbm_ntm_rebirth:barbed_wire_ultradeath", "hbm_ntm_rebirth:barbed_wire_wither" -> new DirectionMetadata(com.hbm.ntm.block.LegacyBarbedWireBlock.FACING, java.util.Map.of(Direction.EAST, 2, Direction.NORTH, 4, Direction.SOUTH, 5, Direction.WEST, 3));
            case "hbm_ntm_rebirth:blast_door" -> new DirectionMetadata(com.hbm.ntm.block.BlastDoorBlock.FACING, java.util.Map.of(Direction.EAST, 3, Direction.NORTH, 2, Direction.SOUTH, 2, Direction.WEST, 3));
            case "hbm_ntm_rebirth:block_c4", "hbm_ntm_rebirth:block_semtex" -> new DirectionMetadata(com.hbm.ntm.block.LegacyPlasticExplosiveBlock.FACING, java.util.Map.of(Direction.DOWN, 1, Direction.EAST, 4, Direction.NORTH, 3, Direction.SOUTH, 2, Direction.UP, 0, Direction.WEST, 5));
            case "hbm_ntm_rebirth:bomb_multi" -> new DirectionMetadata(com.hbm.ntm.block.BombMultiBlock.FACING, java.util.Map.of(Direction.EAST, 3, Direction.NORTH, 5, Direction.SOUTH, 4, Direction.WEST, 2));
            case "hbm_ntm_rebirth:boxcar" -> new DirectionMetadata(com.hbm.ntm.block.BoxcarBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:broadcaster_pc" -> new DirectionMetadata(com.hbm.ntm.block.PinkCloudBroadcasterBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:capacitor_bus" -> new DirectionMetadata(com.hbm.ntm.block.CapacitorBusBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:capacitor_copper", "hbm_ntm_rebirth:capacitor_gold", "hbm_ntm_rebirth:capacitor_niobium", "hbm_ntm_rebirth:capacitor_schrabidate", "hbm_ntm_rebirth:capacitor_tantalium" -> new DirectionMetadata(com.hbm.ntm.block.CapacitorBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:charge_c4", "hbm_ntm_rebirth:charge_dynamite", "hbm_ntm_rebirth:charge_miner", "hbm_ntm_rebirth:charge_semtex" -> new DirectionMetadata(com.hbm.ntm.block.LegacyChargeBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:charger" -> new DirectionMetadata(com.hbm.ntm.block.ChargerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:crane_partitioner" -> new DirectionMetadata(com.hbm.ntm.block.CranePartitionerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:deco_computer" -> new DirectionMetadata(com.hbm.ntm.block.DecoComputerBlock.FACING, java.util.Map.of(Direction.EAST, 12, Direction.NORTH, 0, Direction.SOUTH, 4, Direction.WEST, 8));
            case "hbm_ntm_rebirth:deco_emitter" -> new DirectionMetadata(com.hbm.ntm.block.LegacyEmitterBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:dfc_emitter", "hbm_ntm_rebirth:dfc_injector", "hbm_ntm_rebirth:dfc_receiver", "hbm_ntm_rebirth:dfc_stabilizer" -> new DirectionMetadata(com.hbm.ntm.block.DfcMachineBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:drone_waypoint", "hbm_ntm_rebirth:drone_waypoint_request" -> new DirectionMetadata(com.hbm.ntm.block.DroneWaypointBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:fluid_pump" -> new DirectionMetadata(com.hbm.ntm.block.FluidPumpBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:geiger" -> new DirectionMetadata(com.hbm.ntm.block.GeigerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:icf_controller" -> new DirectionMetadata(com.hbm.ntm.block.ICFControllerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:ladder_copper", "hbm_ntm_rebirth:ladder_gold", "hbm_ntm_rebirth:ladder_steel", "hbm_ntm_rebirth:ladder_sturdy", "hbm_ntm_rebirth:ladder_titanium" -> new DirectionMetadata(net.minecraft.world.level.block.LadderBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_battery", "hbm_ntm_rebirth:machine_battery_potato", "hbm_ntm_rebirth:machine_dineutronium_battery" -> new DirectionMetadata(com.hbm.ntm.block.MachineBatteryBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_boiler_off" -> new DirectionMetadata(com.hbm.ntm.block.OldBoilerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_controller" -> new DirectionMetadata(com.hbm.ntm.block.ReactorControlBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_diesel" -> new DirectionMetadata(com.hbm.ntm.block.DieselGeneratorBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_electric_furnace_off", "hbm_ntm_rebirth:machine_electric_furnace_on" -> new DirectionMetadata(com.hbm.ntm.block.ElectricFurnaceBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_missile_assembly" -> new DirectionMetadata(com.hbm.ntm.block.MissileAssemblyBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_thresher" -> new DirectionMetadata(com.hbm.ntm.block.ThresherBlock.FACING, java.util.Map.of(Direction.EAST, 4, Direction.NORTH, 3, Direction.SOUTH, 2, Direction.WEST, 5));
            case "hbm_ntm_rebirth:nuke_boy", "hbm_ntm_rebirth:nuke_fleija", "hbm_ntm_rebirth:nuke_gadget", "hbm_ntm_rebirth:nuke_man", "hbm_ntm_rebirth:nuke_mike", "hbm_ntm_rebirth:nuke_n2", "hbm_ntm_rebirth:nuke_prototype", "hbm_ntm_rebirth:nuke_solinium", "hbm_ntm_rebirth:nuke_tsar" -> new DirectionMetadata(com.hbm.ntm.block.NuclearDeviceBlock.FACING, java.util.Map.of(Direction.EAST, 3, Direction.NORTH, 5, Direction.SOUTH, 4, Direction.WEST, 2));
            case "hbm_ntm_rebirth:nuke_custom" -> new DirectionMetadata(com.hbm.ntm.block.CustomNukeBlock.FACING, java.util.Map.of(Direction.EAST, 3, Direction.NORTH, 5, Direction.SOUTH, 4, Direction.WEST, 2));
            case "hbm_ntm_rebirth:nuke_fstbmb" -> new DirectionMetadata(com.hbm.ntm.block.BalefireBombBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:piston_inserter" -> new DirectionMetadata(com.hbm.ntm.block.PistonInserterBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:pole_satellite_receiver" -> new DirectionMetadata(com.hbm.ntm.block.LegacyPoleSatelliteReceiverBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:pwr_controller" -> new DirectionMetadata(com.hbm.ntm.block.PWRControllerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radio_torch_controller" -> new DirectionMetadata(com.hbm.ntm.block.RadioTorchControllerDeviceBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radio_torch_counter" -> new DirectionMetadata(com.hbm.ntm.block.RadioTorchCounterDeviceBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radio_torch_logic" -> new DirectionMetadata(com.hbm.ntm.block.RadioTorchLogicBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radio_torch_reader" -> new DirectionMetadata(com.hbm.ntm.block.RadioTorchReaderDeviceBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radio_torch_receiver" -> new DirectionMetadata(com.hbm.ntm.block.RadioTorchReceiverBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radio_torch_sender" -> new DirectionMetadata(com.hbm.ntm.block.RadioTorchSenderBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:radiorec" -> new DirectionMetadata(com.hbm.ntm.block.RadioReceiverBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:rbmk_display", "hbm_ntm_rebirth:rbmk_gauge", "hbm_ntm_rebirth:rbmk_graph", "hbm_ntm_rebirth:rbmk_indicator", "hbm_ntm_rebirth:rbmk_key_pad", "hbm_ntm_rebirth:rbmk_lever", "hbm_ntm_rebirth:rbmk_numitron", "hbm_ntm_rebirth:rbmk_terminal" -> new DirectionMetadata(com.hbm.ntm.block.RBMKPanelBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:rbmk_display_blank" -> new DirectionMetadata(com.hbm.ntm.block.RBMKDisplayBlankBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:red_connector", "hbm_ntm_rebirth:red_connector_super" -> new DirectionMetadata(com.hbm.ntm.block.LegacyConnectorBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.UP, 1, Direction.WEST, 4));
            case "hbm_ntm_rebirth:refueler" -> new DirectionMetadata(com.hbm.ntm.block.RefuelerBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:safe" -> new DirectionMetadata(com.hbm.ntm.block.SafeBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:steel_roof" -> new DirectionMetadata(com.hbm.ntm.block.LegacySteelStructureBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:struct_icf_core" -> new DirectionMetadata(com.hbm.ntm.block.ICFStructCoreBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:tape_recorder" -> new DirectionMetadata(com.hbm.ntm.block.LegacyTapeRecorderBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:wood_barrier" -> new DirectionMetadata(com.hbm.ntm.block.LegacyBarrierBlock.FACING, java.util.Map.of(Direction.EAST, 5, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4));
            case "hbm_ntm_rebirth:machine_microwave" -> new DirectionMetadata(com.hbm.ntm.block.MicrowaveBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4, Direction.EAST, 5));
            case "hbm_ntm_rebirth:foundry_outlet" -> new DirectionMetadata(com.hbm.ntm.block.FoundryOutletBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4, Direction.EAST, 5));
            case "hbm_ntm_rebirth:foundry_slagtap" -> new DirectionMetadata(com.hbm.ntm.block.FoundryOutletBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4, Direction.EAST, 5));
            case "hbm_ntm_rebirth:steel_wall" -> new DirectionMetadata(com.hbm.ntm.block.LegacySteelStructureBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4, Direction.EAST, 5));
            case "hbm_ntm_rebirth:steel_corner" -> new DirectionMetadata(com.hbm.ntm.block.LegacySteelStructureBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4, Direction.EAST, 5));
            case "hbm_ntm_rebirth:pneumatic_storage_access" -> new DirectionMetadata(com.hbm.ntm.block.PneumaticStorageAccessBlock.FACING, java.util.Map.of(Direction.DOWN, 0, Direction.UP, 1, Direction.NORTH, 2, Direction.SOUTH, 3, Direction.WEST, 4, Direction.EAST, 5));
            case "hbm_ntm_rebirth:machine_uf6_tank" -> new DirectionMetadata(com.hbm.ntm.block.HexafluorideTankBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.EAST, 4, Direction.SOUTH, 3, Direction.WEST, 5));
            case "hbm_ntm_rebirth:machine_puf6_tank" -> new DirectionMetadata(com.hbm.ntm.block.HexafluorideTankBlock.FACING, java.util.Map.of(Direction.NORTH, 2, Direction.EAST, 4, Direction.SOUTH, 3, Direction.WEST, 5));
            case "hbm_ntm_rebirth:steel_poles" -> new DirectionMetadata(com.hbm.ntm.block.LegacySteelPoleBlock.FACING, java.util.Map.of(Direction.NORTH, 3, Direction.EAST, 4, Direction.SOUTH, 2, Direction.WEST, 5));
            case "hbm_ntm_rebirth:launch_table" -> new DirectionMetadata(com.hbm.ntm.block.CustomMissileLauncherBlock.FACING, java.util.Map.of(Direction.NORTH, 0, Direction.EAST, 2, Direction.SOUTH, 1, Direction.WEST, 3));
            default -> null;
        };
    }

    // Frozen S1/S2/S3 contracts bind source fields to the existing typed owners.
    // This method never reads a world or guesses metadata from modern derived properties.
    private static StateProjection auditedProjection(Block block, int metadata) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
        if (id == null) return null;
        if (java.util.Set.of("hbm_ntm_rebirth:machine_autosaw", "hbm_ntm_rebirth:machine_funnel", "hbm_ntm_rebirth:machine_radar", "hbm_ntm_rebirth:machine_turbine", "hbm_ntm_rebirth:sat_dock", "hbm_ntm_rebirth:compact_launcher", "hbm_ntm_rebirth:crane_router", "hbm_ntm_rebirth:machine_icf_press", "hbm_ntm_rebirth:machine_shredder", "hbm_ntm_rebirth:turret_sentry", "hbm_ntm_rebirth:dfc_core", "hbm_ntm_rebirth:machine_keyforge", "hbm_ntm_rebirth:turret_sentry_damaged").contains(id.toString())) {
            return metadata == 0 ? sourceProjection(block.defaultBlockState()) : null;
        }
        DirectionMetadata direction = facingContract(block);
        if (direction != null) return direction.project(block, metadata);
        if (block instanceof com.hbm.ntm.block.LegacyLeavesLayerBlock || block instanceof com.hbm.ntm.block.OilSpillBlock) {
            return metadata >= 0 && metadata < 8 ? sourceProjection(block.defaultBlockState().setValue(LegacyLayeringBlock.LAYERS, metadata + 1), LegacyLayeringBlock.LAYERS) : null;
        }
        if (block instanceof com.hbm.ntm.block.TungstenCrateBlock) {
            return metadata >= 0 && metadata <= 5 ? sourceProjection(block.defaultBlockState().setValue(com.hbm.ntm.block.TungstenCrateBlock.SOURCE_STATE,
                    com.hbm.ntm.block.TungstenCrateBlock.SourceState.fromMetadata(metadata)), com.hbm.ntm.block.TungstenCrateBlock.SOURCE_STATE) : null;
        }
        if (block instanceof com.hbm.ntm.block.CrateBlock crate && crate.kind() != com.hbm.ntm.blockentity.StorageCrateBlockEntity.Kind.SAFE) {
            return metadata >= 2 && metadata <= 5 ? sourceProjection(block.defaultBlockState().setValue(com.hbm.ntm.block.CrateBlock.FACING, Direction.from3DDataValue(metadata)), com.hbm.ntm.block.CrateBlock.FACING) : null;
        }
        if (block instanceof com.hbm.ntm.block.LegacySteelBeamBlock) {
            return metadata >= 2 && metadata <= 5 ? sourceProjection(block.defaultBlockState().setValue(com.hbm.ntm.block.LegacySteelBeamBlock.FACING, Direction.from3DDataValue(metadata)), com.hbm.ntm.block.LegacySteelBeamBlock.FACING) : null;
        }
        if (block instanceof com.hbm.ntm.block.SpotlightBeamBlock) {
            return metadata >= 0 && metadata < 3 ? sourceProjection(block.defaultBlockState().setValue(com.hbm.ntm.block.SpotlightBeamBlock.COLOR, metadata), com.hbm.ntm.block.SpotlightBeamBlock.COLOR) : null;
        }
        if (isReviewedNativeBlock(block)) return reviewedDirectProjection(block, metadata);
        return switch (id.toString()) {
            case "hbm_ntm_rebirth:ancient_scrap",
                    "hbm_ntm_rebirth:ash_digamma",
                    "hbm_ntm_rebirth:asphalt",
                    "hbm_ntm_rebirth:asphalt_light",
                    "hbm_ntm_rebirth:barrel_antimatter",
                    "hbm_ntm_rebirth:barrel_corroded",
                    "hbm_ntm_rebirth:barrel_plastic",
                    "hbm_ntm_rebirth:barrel_steel",
                    "hbm_ntm_rebirth:barrel_tcalloy",
                    "hbm_ntm_rebirth:barricade",
                    "hbm_ntm_rebirth:basalt",
                    "hbm_ntm_rebirth:basalt_brick",
                    "hbm_ntm_rebirth:basalt_polished",
                    "hbm_ntm_rebirth:basalt_smooth",
                    "hbm_ntm_rebirth:basalt_tiles",
                    "hbm_ntm_rebirth:block_actinium",
                    "hbm_ntm_rebirth:block_aluminium",
                    "hbm_ntm_rebirth:block_asbestos",
                    "hbm_ntm_rebirth:block_australium",
                    "hbm_ntm_rebirth:block_bakelite",
                    "hbm_ntm_rebirth:block_beryllium",
                    "hbm_ntm_rebirth:block_bismuth",
                    "hbm_ntm_rebirth:block_boron",
                    "hbm_ntm_rebirth:block_cadmium",
                    "hbm_ntm_rebirth:block_cdalloy",
                    "hbm_ntm_rebirth:block_cobalt",
                    "hbm_ntm_rebirth:block_coltan",
                    "hbm_ntm_rebirth:block_combine_steel",
                    "hbm_ntm_rebirth:block_copper",
                    "hbm_ntm_rebirth:block_corium",
                    "hbm_ntm_rebirth:block_corium_cobble",
                    "hbm_ntm_rebirth:block_desh",
                    "hbm_ntm_rebirth:block_dineutronium",
                    "hbm_ntm_rebirth:block_dura_steel",
                    "hbm_ntm_rebirth:block_electrical_scrap",
                    "hbm_ntm_rebirth:block_euphemium",
                    "hbm_ntm_rebirth:block_fallout",
                    "hbm_ntm_rebirth:block_fluorite",
                    "hbm_ntm_rebirth:block_foam",
                    "hbm_ntm_rebirth:block_graphite",
                    "hbm_ntm_rebirth:block_lanthanium",
                    "hbm_ntm_rebirth:block_lead",
                    "hbm_ntm_rebirth:block_lithium",
                    "hbm_ntm_rebirth:block_magnetized_tungsten",
                    "hbm_ntm_rebirth:block_meteor",
                    "hbm_ntm_rebirth:block_meteor_broken",
                    "hbm_ntm_rebirth:block_meteor_cobble",
                    "hbm_ntm_rebirth:block_meteor_molten",
                    "hbm_ntm_rebirth:block_meteor_treasure",
                    "hbm_ntm_rebirth:block_mox_fuel",
                    "hbm_ntm_rebirth:block_neptunium",
                    "hbm_ntm_rebirth:block_niobium",
                    "hbm_ntm_rebirth:block_niter",
                    "hbm_ntm_rebirth:block_plutonium",
                    "hbm_ntm_rebirth:block_plutonium_fuel",
                    "hbm_ntm_rebirth:block_polonium",
                    "hbm_ntm_rebirth:block_polymer",
                    "hbm_ntm_rebirth:block_pu238",
                    "hbm_ntm_rebirth:block_pu239",
                    "hbm_ntm_rebirth:block_pu240",
                    "hbm_ntm_rebirth:block_pu_mix",
                    "hbm_ntm_rebirth:block_ra226",
                    "hbm_ntm_rebirth:block_red_copper",
                    "hbm_ntm_rebirth:block_red_phosphorus",
                    "hbm_ntm_rebirth:block_rubber",
                    "hbm_ntm_rebirth:block_schrabidate",
                    "hbm_ntm_rebirth:block_schrabidium",
                    "hbm_ntm_rebirth:block_schrabidium_fuel",
                    "hbm_ntm_rebirth:block_schraranium",
                    "hbm_ntm_rebirth:block_scrap",
                    "hbm_ntm_rebirth:block_slag",
                    "hbm_ntm_rebirth:block_smore",
                    "hbm_ntm_rebirth:block_solinium",
                    "hbm_ntm_rebirth:block_starmetal",
                    "hbm_ntm_rebirth:block_steel",
                    "hbm_ntm_rebirth:block_sulfur",
                    "hbm_ntm_rebirth:block_tantalium",
                    "hbm_ntm_rebirth:block_tcalloy",
                    "hbm_ntm_rebirth:block_thorium",
                    "hbm_ntm_rebirth:block_thorium_fuel",
                    "hbm_ntm_rebirth:block_titanium",
                    "hbm_ntm_rebirth:block_trinitite",
                    "hbm_ntm_rebirth:block_tungsten",
                    "hbm_ntm_rebirth:block_u233",
                    "hbm_ntm_rebirth:block_u235",
                    "hbm_ntm_rebirth:block_u238",
                    "hbm_ntm_rebirth:block_uranium",
                    "hbm_ntm_rebirth:block_uranium_fuel",
                    "hbm_ntm_rebirth:block_waste",
                    "hbm_ntm_rebirth:block_waste_painted",
                    "hbm_ntm_rebirth:block_waste_vitrified",
                    "hbm_ntm_rebirth:block_white_phosphorus",
                    "hbm_ntm_rebirth:block_yellowcake",
                    "hbm_ntm_rebirth:block_zirconium",
                    "hbm_ntm_rebirth:brick_asbestos",
                    "hbm_ntm_rebirth:brick_compound",
                    "hbm_ntm_rebirth:brick_concrete",
                    "hbm_ntm_rebirth:brick_concrete_broken",
                    "hbm_ntm_rebirth:brick_concrete_cracked",
                    "hbm_ntm_rebirth:brick_concrete_marked",
                    "hbm_ntm_rebirth:brick_concrete_mossy",
                    "hbm_ntm_rebirth:brick_ducrete",
                    "hbm_ntm_rebirth:brick_fire",
                    "hbm_ntm_rebirth:brick_light",
                    "hbm_ntm_rebirth:brick_obsidian",
                    "hbm_ntm_rebirth:burning_earth",
                    "hbm_ntm_rebirth:cluster_aluminium",
                    "hbm_ntm_rebirth:cluster_copper",
                    "hbm_ntm_rebirth:cluster_depth_iron",
                    "hbm_ntm_rebirth:cluster_depth_titanium",
                    "hbm_ntm_rebirth:cluster_depth_tungsten",
                    "hbm_ntm_rebirth:cluster_iron",
                    "hbm_ntm_rebirth:cluster_titanium",
                    "hbm_ntm_rebirth:cmb_brick",
                    "hbm_ntm_rebirth:cmb_brick_reinforced",
                    "hbm_ntm_rebirth:concrete",
                    "hbm_ntm_rebirth:concrete_asbestos",
                    "hbm_ntm_rebirth:concrete_rebar",
                    "hbm_ntm_rebirth:concrete_smooth",
                    "hbm_ntm_rebirth:concrete_super_broken",
                    "hbm_ntm_rebirth:crate_supply",
                    "hbm_ntm_rebirth:crystal_hardened",
                    "hbm_ntm_rebirth:crystal_pulsar",
                    "hbm_ntm_rebirth:crystal_virus",
                    "hbm_ntm_rebirth:deco_aluminium",
                    "hbm_ntm_rebirth:deco_asbestos",
                    "hbm_ntm_rebirth:deco_beryllium",
                    "hbm_ntm_rebirth:deco_lead",
                    "hbm_ntm_rebirth:deco_rbmk",
                    "hbm_ntm_rebirth:deco_rbmk_smooth",
                    "hbm_ntm_rebirth:deco_red_copper",
                    "hbm_ntm_rebirth:deco_rusty_steel",
                    "hbm_ntm_rebirth:deco_steel",
                    "hbm_ntm_rebirth:deco_titanium",
                    "hbm_ntm_rebirth:deco_tungsten",
                    "hbm_ntm_rebirth:decon",
                    "hbm_ntm_rebirth:depth_brick",
                    "hbm_ntm_rebirth:depth_dnt",
                    "hbm_ntm_rebirth:depth_nether_brick",
                    "hbm_ntm_rebirth:depth_nether_tiles",
                    "hbm_ntm_rebirth:depth_tiles",
                    "hbm_ntm_rebirth:det_charge",
                    "hbm_ntm_rebirth:det_cord",
                    "hbm_ntm_rebirth:det_miner",
                    "hbm_ntm_rebirth:det_nuke",
                    "hbm_ntm_rebirth:dirt_dead",
                    "hbm_ntm_rebirth:dirt_oily",
                    "hbm_ntm_rebirth:drone_crate",
                    "hbm_ntm_rebirth:drone_crate_provider",
                    "hbm_ntm_rebirth:drone_crate_requester",
                    "hbm_ntm_rebirth:drone_dock",
                    "hbm_ntm_rebirth:ducrete",
                    "hbm_ntm_rebirth:ducrete_smooth",
                    "hbm_ntm_rebirth:dummy_block_blast",
                    "hbm_ntm_rebirth:emp_bomb",
                    "hbm_ntm_rebirth:field_disturber",
                    "hbm_ntm_rebirth:fire_digamma",
                    "hbm_ntm_rebirth:fireworks",
                    "hbm_ntm_rebirth:float_bomb",
                    "hbm_ntm_rebirth:floodlight_beam",
                    "hbm_ntm_rebirth:foundry_basin",
                    "hbm_ntm_rebirth:foundry_channel",
                    "hbm_ntm_rebirth:foundry_mold",
                    "hbm_ntm_rebirth:foundry_tank",
                    "hbm_ntm_rebirth:frozen_dirt",
                    "hbm_ntm_rebirth:frozen_grass",
                    "hbm_ntm_rebirth:frozen_log",
                    "hbm_ntm_rebirth:frozen_planks",
                    "hbm_ntm_rebirth:geysir_chlorine",
                    "hbm_ntm_rebirth:geysir_nether",
                    "hbm_ntm_rebirth:glass_ash",
                    "hbm_ntm_rebirth:glass_boron",
                    "hbm_ntm_rebirth:glass_lead",
                    "hbm_ntm_rebirth:glass_polarized",
                    "hbm_ntm_rebirth:glass_polonium",
                    "hbm_ntm_rebirth:glass_quartz",
                    "hbm_ntm_rebirth:glass_trinitite",
                    "hbm_ntm_rebirth:glass_uranium",
                    "hbm_ntm_rebirth:gneiss_brick",
                    "hbm_ntm_rebirth:gneiss_chiseled",
                    "hbm_ntm_rebirth:gneiss_tile",
                    "hbm_ntm_rebirth:gravel_diamond",
                    "hbm_ntm_rebirth:gravel_obsidian",
                    "hbm_ntm_rebirth:hev_battery",
                    "hbm_ntm_rebirth:impact_dirt",
                    "hbm_ntm_rebirth:lamp_tritium_blue_off",
                    "hbm_ntm_rebirth:lamp_tritium_blue_on",
                    "hbm_ntm_rebirth:lamp_tritium_green_off",
                    "hbm_ntm_rebirth:lamp_tritium_green_on",
                    "hbm_ntm_rebirth:lox_barrel",
                    "hbm_ntm_rebirth:machine_armor_table",
                    "hbm_ntm_rebirth:machine_autocrafter",
                    "hbm_ntm_rebirth:machine_condenser",
                    "hbm_ntm_rebirth:machine_deuterium_extractor",
                    "hbm_ntm_rebirth:machine_forcefield",
                    "hbm_ntm_rebirth:machine_satlinker",
                    "hbm_ntm_rebirth:machine_siren",
                    "hbm_ntm_rebirth:machine_storage_drum",
                    "hbm_ntm_rebirth:machine_teleporter",
                    "hbm_ntm_rebirth:machine_transformer",
                    "hbm_ntm_rebirth:machine_waste_drum",
                    "hbm_ntm_rebirth:machine_weapon_table",
                    "hbm_ntm_rebirth:meteor_battery",
                    "hbm_ntm_rebirth:meteor_brick",
                    "hbm_ntm_rebirth:meteor_brick_cracked",
                    "hbm_ntm_rebirth:meteor_brick_mossy",
                    "hbm_ntm_rebirth:meteor_polished",
                    "hbm_ntm_rebirth:mine_ap",
                    "hbm_ntm_rebirth:mine_fat",
                    "hbm_ntm_rebirth:mine_he",
                    "hbm_ntm_rebirth:mine_naval",
                    "hbm_ntm_rebirth:mine_shrap",
                    "hbm_ntm_rebirth:moon_turf",
                    "hbm_ntm_rebirth:mush",
                    "hbm_ntm_rebirth:mush_block",
                    "hbm_ntm_rebirth:mush_block_stem",
                    "hbm_ntm_rebirth:oil_pipe",
                    "hbm_ntm_rebirth:ore_alexandrite",
                    "hbm_ntm_rebirth:ore_aluminium",
                    "hbm_ntm_rebirth:ore_asbestos",
                    "hbm_ntm_rebirth:ore_australium",
                    "hbm_ntm_rebirth:ore_bedrock",
                    "hbm_ntm_rebirth:ore_bedrock_oil",
                    "hbm_ntm_rebirth:ore_beryllium",
                    "hbm_ntm_rebirth:ore_cinnebar",
                    "hbm_ntm_rebirth:ore_cobalt",
                    "hbm_ntm_rebirth:ore_coltan",
                    "hbm_ntm_rebirth:ore_depth_borax",
                    "hbm_ntm_rebirth:ore_depth_cinnebar",
                    "hbm_ntm_rebirth:ore_depth_nether_neodymium",
                    "hbm_ntm_rebirth:ore_depth_zirconium",
                    "hbm_ntm_rebirth:ore_fluorite",
                    "hbm_ntm_rebirth:ore_gneiss_asbestos",
                    "hbm_ntm_rebirth:ore_gneiss_copper",
                    "hbm_ntm_rebirth:ore_gneiss_gas",
                    "hbm_ntm_rebirth:ore_gneiss_gold",
                    "hbm_ntm_rebirth:ore_gneiss_iron",
                    "hbm_ntm_rebirth:ore_gneiss_lithium",
                    "hbm_ntm_rebirth:ore_gneiss_rare",
                    "hbm_ntm_rebirth:ore_gneiss_schrabidium",
                    "hbm_ntm_rebirth:ore_gneiss_uranium",
                    "hbm_ntm_rebirth:ore_gneiss_uranium_scorched",
                    "hbm_ntm_rebirth:ore_lead",
                    "hbm_ntm_rebirth:ore_lignite",
                    "hbm_ntm_rebirth:ore_nether_coal",
                    "hbm_ntm_rebirth:ore_nether_cobalt",
                    "hbm_ntm_rebirth:ore_nether_fire",
                    "hbm_ntm_rebirth:ore_nether_plutonium",
                    "hbm_ntm_rebirth:ore_nether_schrabidium",
                    "hbm_ntm_rebirth:ore_nether_smoldering",
                    "hbm_ntm_rebirth:ore_nether_sulfur",
                    "hbm_ntm_rebirth:ore_nether_tungsten",
                    "hbm_ntm_rebirth:ore_nether_uranium",
                    "hbm_ntm_rebirth:ore_nether_uranium_scorched",
                    "hbm_ntm_rebirth:ore_niter",
                    "hbm_ntm_rebirth:ore_oil",
                    "hbm_ntm_rebirth:ore_oil_empty",
                    "hbm_ntm_rebirth:ore_oil_sand",
                    "hbm_ntm_rebirth:ore_rare",
                    "hbm_ntm_rebirth:ore_schrabidium",
                    "hbm_ntm_rebirth:ore_sulfur",
                    "hbm_ntm_rebirth:ore_tektite_osmiridium",
                    "hbm_ntm_rebirth:ore_thorium",
                    "hbm_ntm_rebirth:ore_tikite",
                    "hbm_ntm_rebirth:ore_titanium",
                    "hbm_ntm_rebirth:ore_tungsten",
                    "hbm_ntm_rebirth:ore_uranium",
                    "hbm_ntm_rebirth:ore_uranium_scorched",
                    "hbm_ntm_rebirth:part_emitter",
                    "hbm_ntm_rebirth:pedestal",
                    "hbm_ntm_rebirth:pile_brick",
                    "hbm_ntm_rebirth:pink_barrel",
                    "hbm_ntm_rebirth:pneumatic_storage_clutter",
                    "hbm_ntm_rebirth:pneumatic_storage_exporter",
                    "hbm_ntm_rebirth:pneumatic_storage_importer",
                    "hbm_ntm_rebirth:pneumatic_storage_mono",
                    "hbm_ntm_rebirth:pneumatic_tube",
                    "hbm_ntm_rebirth:pole_top",
                    "hbm_ntm_rebirth:press_preheater",
                    "hbm_ntm_rebirth:pribris",
                    "hbm_ntm_rebirth:pribris_burning",
                    "hbm_ntm_rebirth:pribris_digamma",
                    "hbm_ntm_rebirth:pwr_casing",
                    "hbm_ntm_rebirth:pwr_channel",
                    "hbm_ntm_rebirth:pwr_control",
                    "hbm_ntm_rebirth:pwr_fuel",
                    "hbm_ntm_rebirth:pwr_heatex",
                    "hbm_ntm_rebirth:pwr_heatsink",
                    "hbm_ntm_rebirth:pwr_neutron_source",
                    "hbm_ntm_rebirth:pwr_port",
                    "hbm_ntm_rebirth:pwr_reflector",
                    "hbm_ntm_rebirth:rbmk_loader",
                    "hbm_ntm_rebirth:rbmk_steam_inlet",
                    "hbm_ntm_rebirth:rbmk_steam_outlet",
                    "hbm_ntm_rebirth:rebar",
                    "hbm_ntm_rebirth:red_barrel",
                    "hbm_ntm_rebirth:red_cable",
                    "hbm_ntm_rebirth:red_cable_classic",
                    "hbm_ntm_rebirth:red_wire_coated",
                    "hbm_ntm_rebirth:reinforced_brick",
                    "hbm_ntm_rebirth:reinforced_ducrete",
                    "hbm_ntm_rebirth:reinforced_glass",
                    "hbm_ntm_rebirth:reinforced_glass_pane",
                    "hbm_ntm_rebirth:reinforced_laminate",
                    "hbm_ntm_rebirth:reinforced_laminate_pane",
                    "hbm_ntm_rebirth:reinforced_lamp_off",
                    "hbm_ntm_rebirth:reinforced_lamp_on",
                    "hbm_ntm_rebirth:reinforced_light",
                    "hbm_ntm_rebirth:reinforced_sand",
                    "hbm_ntm_rebirth:reinforced_stone",
                    "hbm_ntm_rebirth:sand_dirty",
                    "hbm_ntm_rebirth:sand_dirty_red",
                    "hbm_ntm_rebirth:sandbags",
                    "hbm_ntm_rebirth:seal_frame",
                    "hbm_ntm_rebirth:seal_hatch",
                    "hbm_ntm_rebirth:slag",
                    "hbm_ntm_rebirth:solar_mirror",
                    "hbm_ntm_rebirth:spikes",
                    "hbm_ntm_rebirth:stone_cracked",
                    "hbm_ntm_rebirth:stone_depth",
                    "hbm_ntm_rebirth:stone_depth_nether",
                    "hbm_ntm_rebirth:stone_gneiss",
                    "hbm_ntm_rebirth:stone_porous",
                    "hbm_ntm_rebirth:struct_launcher",
                    "hbm_ntm_rebirth:struct_launcher_core",
                    "hbm_ntm_rebirth:struct_launcher_core_large",
                    "hbm_ntm_rebirth:struct_scaffold",
                    "hbm_ntm_rebirth:struct_soyuz_core",
                    "hbm_ntm_rebirth:struct_torus_core",
                    "hbm_ntm_rebirth:struct_watz_core",
                    "hbm_ntm_rebirth:taint_barrel",
                    "hbm_ntm_rebirth:tektite",
                    "hbm_ntm_rebirth:teleanchor",
                    "hbm_ntm_rebirth:tesla",
                    "hbm_ntm_rebirth:therm_endo",
                    "hbm_ntm_rebirth:therm_exo",
                    "hbm_ntm_rebirth:tile_lab",
                    "hbm_ntm_rebirth:tile_lab_broken",
                    "hbm_ntm_rebirth:tile_lab_cracked",
                    "hbm_ntm_rebirth:vent_chlorine",
                    "hbm_ntm_rebirth:vent_chlorine_seal",
                    "hbm_ntm_rebirth:vent_cloud",
                    "hbm_ntm_rebirth:vent_pink_cloud",
                    "hbm_ntm_rebirth:vine_phosphor",
                    "hbm_ntm_rebirth:vitrified_barrel",
                    "hbm_ntm_rebirth:waste_earth",
                    "hbm_ntm_rebirth:waste_leaves",
                    "hbm_ntm_rebirth:waste_log",
                    "hbm_ntm_rebirth:waste_mycelium",
                    "hbm_ntm_rebirth:waste_planks",
                    "hbm_ntm_rebirth:waste_trinitite",
                    "hbm_ntm_rebirth:waste_trinitite_red",
                    "hbm_ntm_rebirth:watz_cooler",
                    "hbm_ntm_rebirth:watz_element",
                    "hbm_ntm_rebirth:yellow_barrel",
                    "minecraft:air",
                    "minecraft:beacon",
                    "minecraft:bedrock",
                    "minecraft:bookshelf",
                    "minecraft:bricks",
                    "minecraft:brown_mushroom",
                    "minecraft:clay",
                    "minecraft:coal_block",
                    "minecraft:coal_ore",
                    "minecraft:cobblestone",
                    "minecraft:cobweb",
                    "minecraft:crafting_table",
                    "minecraft:dead_bush",
                    "minecraft:diamond_block",
                    "minecraft:diamond_ore",
                    "minecraft:dragon_egg",
                    "minecraft:emerald_block",
                    "minecraft:emerald_ore",
                    "minecraft:enchanting_table",
                    "minecraft:end_stone",
                    "minecraft:glass",
                    "minecraft:glowstone",
                    "minecraft:gold_block",
                    "minecraft:gold_ore",
                    "minecraft:grass_block",
                    "minecraft:gravel",
                    "minecraft:ice",
                    "minecraft:iron_block",
                    "minecraft:iron_ore",
                    "minecraft:lapis_block",
                    "minecraft:lapis_ore",
                    "minecraft:lily_pad",
                    "minecraft:melon",
                    "minecraft:mossy_cobblestone",
                    "minecraft:mycelium",
                    "minecraft:nether_bricks",
                    "minecraft:nether_quartz_ore",
                    "minecraft:netherrack",
                    "minecraft:obsidian",
                    "minecraft:packed_ice",
                    "minecraft:red_mushroom",
                    "minecraft:redstone_block",
                    "minecraft:snow_block",
                    "minecraft:soul_sand",
                    "minecraft:spawner",
                    "minecraft:sponge",
                    "minecraft:stone",
                    "minecraft:terracotta",
                    "minecraft:note_block" -> metadata == 0 ? new StateProjection(block.defaultBlockState(), java.util.List.of()) : null;
            case "hbm_ntm_rebirth:block_slag_broken" -> metadata == 1 ? new StateProjection(block.defaultBlockState(), java.util.List.of()) : null;
            case "hbm_ntm_rebirth:asphalt_stairs", "hbm_ntm_rebirth:brick_asbestos_stairs", "hbm_ntm_rebirth:brick_compound_stairs", "hbm_ntm_rebirth:brick_concrete_broken_stairs", "hbm_ntm_rebirth:brick_concrete_cracked_stairs", "hbm_ntm_rebirth:brick_concrete_mossy_stairs", "hbm_ntm_rebirth:brick_concrete_stairs", "hbm_ntm_rebirth:brick_ducrete_stairs", "hbm_ntm_rebirth:brick_fire_stairs", "hbm_ntm_rebirth:brick_light_stairs", "hbm_ntm_rebirth:brick_obsidian_stairs", "hbm_ntm_rebirth:concrete_asbestos_stairs", "hbm_ntm_rebirth:concrete_smooth_stairs", "hbm_ntm_rebirth:concrete_stairs", "hbm_ntm_rebirth:ducrete_smooth_stairs", "hbm_ntm_rebirth:ducrete_stairs", "hbm_ntm_rebirth:lightstone_bricks_stairs", "hbm_ntm_rebirth:lightstone_tile_stairs", "hbm_ntm_rebirth:reinforced_brick_stairs", "hbm_ntm_rebirth:reinforced_stone_stairs" -> projectAsphaltStairs(block, metadata);
            case "hbm_ntm_rebirth:balefire" -> projectBalefire(block, metadata);
            case "hbm_ntm_rebirth:block_coke" -> projectBlockCoke(block, metadata);
            case "hbm_ntm_rebirth:block_euphemium_cluster", "hbm_ntm_rebirth:block_fiberglass", "hbm_ntm_rebirth:block_insulator", "hbm_ntm_rebirth:block_schrabidium_cluster", "hbm_ntm_rebirth:block_tritium", "hbm_ntm_rebirth:concrete_pillar" -> projectBlockEuphemiumCluster(block, metadata);
            case "hbm_ntm_rebirth:brick_double_slab", "hbm_ntm_rebirth:concrete_brick_double_slab", "hbm_ntm_rebirth:concrete_double_slab", "hbm_ntm_rebirth:stones_double_slab" -> projectBrickDoubleSlab(block, metadata);
            case "hbm_ntm_rebirth:brick_slab", "hbm_ntm_rebirth:concrete_brick_slab", "hbm_ntm_rebirth:concrete_slab", "hbm_ntm_rebirth:stones_slab" -> projectBrickSlab(block, metadata);
            case "hbm_ntm_rebirth:c4", "hbm_ntm_rebirth:dynamite", "hbm_ntm_rebirth:semtex" -> projectC4(block, metadata);
            case "hbm_ntm_rebirth:cable_detector", "hbm_ntm_rebirth:cable_switch" -> projectCableDetector(block, metadata);
            case "hbm_ntm_rebirth:cable_diode" -> projectCableDiode(block, metadata);
            case "hbm_ntm_rebirth:chain" -> projectChain(block, metadata);
            case "hbm_ntm_rebirth:concrete_colored" -> projectConcreteColored(block, metadata);
            case "hbm_ntm_rebirth:concrete_colored_ext" -> projectConcreteColoredExt(block, metadata);
            case "hbm_ntm_rebirth:concrete_super" -> projectConcreteSuper(block, metadata);
            case "hbm_ntm_rebirth:deco_crt" -> projectDecoCrt(block, metadata);
            case "hbm_ntm_rebirth:deco_toaster" -> projectDecoToaster(block, metadata);
            case "hbm_ntm_rebirth:door_bunker", "hbm_ntm_rebirth:door_metal", "hbm_ntm_rebirth:door_office", "hbm_ntm_rebirth:door_red" -> projectDoorBunker(block, metadata);
            case "hbm_ntm_rebirth:fallout" -> projectFallout(block, metadata);
            case "hbm_ntm_rebirth:fence_metal" -> projectFenceMetal(block, metadata);
            case "hbm_ntm_rebirth:filing_cabinet" -> projectFilingCabinet(block, metadata);
            case "hbm_ntm_rebirth:fissure_bomb" -> projectFissureBomb(block, metadata);
            case "hbm_ntm_rebirth:floodlight" -> projectFloodlight(block, metadata);
            case "hbm_ntm_rebirth:fluid_counter_valve", "hbm_ntm_rebirth:fluid_switch", "hbm_ntm_rebirth:fluid_valve" -> projectFluidCounterValve(block, metadata);
            case "hbm_ntm_rebirth:fluid_duct_gauge" -> projectFluidDuctGauge(block, metadata);
            case "hbm_ntm_rebirth:fluid_duct_neo" -> projectFluidDuctNeo(block, metadata);
            case "hbm_ntm_rebirth:fluid_duct_paintable" -> projectFluidDuctPaintable(block, metadata);
            case "hbm_ntm_rebirth:fluid_duct_paintable_block_exhaust" -> projectFluidDuctPaintableBlockExhaust(block, metadata);
            case "hbm_ntm_rebirth:foam_layer", "hbm_ntm_rebirth:sand_boron_layer" -> projectFoamLayer(block, metadata);
            case "hbm_ntm_rebirth:icf_block" -> projectIcfBlock(block, metadata);
            case "hbm_ntm_rebirth:lamp_demon" -> projectLampDemon(block, metadata);
            case "hbm_ntm_rebirth:lightstone" -> projectLightstone(block, metadata);
            case "hbm_ntm_rebirth:machine_detector" -> projectMachineDetector(block, metadata);
            case "hbm_ntm_rebirth:mass_storage" -> projectMassStorage(block, metadata);
            case "hbm_ntm_rebirth:meteor_pillar" -> projectMeteorPillar(block, metadata);
            case "hbm_ntm_rebirth:ore_basalt" -> projectOreBasalt(block, metadata);
            case "hbm_ntm_rebirth:ore_volcano" -> projectOreVolcano(block, metadata);
            case "hbm_ntm_rebirth:pile_block" -> projectPileBlock(block, metadata);
            case "hbm_ntm_rebirth:pile_device" -> projectPileDevice(block, metadata);
            case "hbm_ntm_rebirth:pipe_anchor" -> projectPipeAnchor(block, metadata);
            case "hbm_ntm_rebirth:platemetal" -> projectPlatemetal(block, metadata);
            case "hbm_ntm_rebirth:pneumatic_tube_paintable" -> projectPneumaticTubePaintable(block, metadata);
            case "hbm_ntm_rebirth:pribris_radiating" -> projectPribrisRadiating(block, metadata);
            case "hbm_ntm_rebirth:pwr_block" -> projectPwrBlock(block, metadata);
            case "hbm_ntm_rebirth:rad_absorber" -> projectRadAbsorber(block, metadata);
            case "hbm_ntm_rebirth:radiobox" -> projectRadiobox(block, metadata);
            case "hbm_ntm_rebirth:rail_booster", "hbm_ntm_rebirth:rail_highspeed", "hbm_ntm_rebirth:rail_narrow", "hbm_ntm_rebirth:rail_wood" -> projectRailBooster(block, metadata);
            case "hbm_ntm_rebirth:red_cable_box" -> projectRedCableBox(block, metadata);
            case "hbm_ntm_rebirth:red_cable_gauge" -> projectRedCableGauge(block, metadata);
            case "hbm_ntm_rebirth:red_cable_paintable" -> projectRedCablePaintable(block, metadata);
            case "hbm_ntm_rebirth:seal_controller" -> projectSealController(block, metadata);
            case "hbm_ntm_rebirth:soyuz_capsule" -> projectSoyuzCapsule(block, metadata);
            case "hbm_ntm_rebirth:spotlight_fluoro", "hbm_ntm_rebirth:spotlight_fluoro_off", "hbm_ntm_rebirth:spotlight_halogen", "hbm_ntm_rebirth:spotlight_halogen_off", "hbm_ntm_rebirth:spotlight_incandescent", "hbm_ntm_rebirth:spotlight_incandescent_off" -> projectSpotlightFluoro(block, metadata);
            case "hbm_ntm_rebirth:steel_grate", "hbm_ntm_rebirth:steel_grate_wide" -> projectSteelGrate(block, metadata);
            case "hbm_ntm_rebirth:steel_scaffold" -> projectSteelScaffold(block, metadata);
            case "hbm_ntm_rebirth:stone_biome" -> projectStoneBiome(block, metadata);
            case "hbm_ntm_rebirth:taint" -> projectTaint(block, metadata);
            case "hbm_ntm_rebirth:trapdoor_steel" -> projectTrapdoorSteel(block, metadata);
            case "hbm_ntm_rebirth:vinyl_tile" -> projectVinylTile(block, metadata);
            case "hbm_ntm_rebirth:volcano_core", "hbm_ntm_rebirth:volcano_rad_core" -> projectVolcanoCore(block, metadata);
            case "hbm_ntm_rebirth:watz_end" -> projectWatzEnd(block, metadata);
            case "hbm_ntm_rebirth:wood_structure" -> projectWoodStructure(block, metadata);
            default -> null;
        };
    }

    private static StateProjection projectAsphaltStairs(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 7) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(StairBlock.FACING, switch (metadata) { case 0, 4 -> Direction.EAST; case 1, 5 -> Direction.WEST; case 2, 6 -> Direction.SOUTH; default -> Direction.NORTH; })
                    .setValue(StairBlock.HALF, switch (metadata) { case 0, 1, 2, 3 -> Half.BOTTOM; default -> Half.TOP; }),
                    java.util.List.of(StairBlock.FACING, StairBlock.HALF));
        }
        return null;
    }

    private static StateProjection projectBalefire(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(BalefireBlock.AGE, (metadata & 15)),
                    java.util.List.of(BalefireBlock.AGE));
        }
        return null;
    }

    private static StateProjection projectBlockCoke(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 2) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyCokeBlock.VARIANT, (metadata & 3)),
                    java.util.List.of(LegacyCokeBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectBlockEuphemiumCluster(Block block, int metadata) {
        if (metadata == 0 || metadata == 4 || metadata == 8) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyRotatablePillarBlock.AXIS, switch (metadata) { case 0 -> Direction.Axis.Y; case 4 -> Direction.Axis.X; default -> Direction.Axis.Z; }),
                    java.util.List.of(LegacyRotatablePillarBlock.AXIS));
        }
        return null;
    }

    private static StateProjection projectBrickDoubleSlab(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyMultiSlabBlock.VARIANT, (metadata & 7))
                    .setValue(LegacyMultiSlabBlock.TYPE, SlabType.DOUBLE),
                    java.util.List.of(LegacyMultiSlabBlock.VARIANT, LegacyMultiSlabBlock.TYPE));
        }
        return null;
    }

    private static StateProjection projectBrickSlab(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyMultiSlabBlock.VARIANT, (metadata & 7))
                    .setValue(LegacyMultiSlabBlock.TYPE, switch (metadata) { case 0, 1, 2, 3, 4, 5, 6, 7 -> SlabType.BOTTOM; default -> SlabType.TOP; }),
                    java.util.List.of(LegacyMultiSlabBlock.VARIANT, LegacyMultiSlabBlock.TYPE));
        }
        return null;
    }

    private static StateProjection projectC4(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyTntBaseBlock.IGNITE_ON_BREAK, (metadata & 1) != 0),
                    java.util.List.of(LegacyTntBaseBlock.IGNITE_ON_BREAK));
        }
        return null;
    }

    private static StateProjection projectCableDetector(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(PoweredRedCableBlock.ACTIVE, (metadata & 1) != 0),
                    java.util.List.of(PoweredRedCableBlock.ACTIVE));
        }
        return null;
    }

    private static StateProjection projectCableDiode(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 5) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(CableDiodeBlock.FACING, switch (metadata) { case 0 -> Direction.DOWN; case 1 -> Direction.UP; case 2 -> Direction.NORTH; case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(CableDiodeBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectChain(Block block, int metadata) {
        if (metadata == 0 || metadata == 2 || metadata == 3 || metadata == 4 || metadata == 5) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyChainBlock.SUPPORT, switch (metadata) { case 0 -> Direction.UP; case 2 -> Direction.SOUTH; case 3 -> Direction.NORTH; case 4 -> Direction.EAST; default -> Direction.WEST; }),
                    java.util.List.of(LegacyChainBlock.SUPPORT));
        }
        return null;
    }

    private static StateProjection projectConcreteColored(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(ConcreteColoredBlock.VARIANT, (metadata & 15)),
                    java.util.List.of(ConcreteColoredBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectConcreteColoredExt(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 7) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(ConcreteColoredExtBlock.VARIANT, (metadata & 7)),
                    java.util.List.of(ConcreteColoredExtBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectConcreteSuper(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyUberConcreteBlock.DAMAGE, (metadata & 15)),
                    java.util.List.of(LegacyUberConcreteBlock.DAMAGE));
        }
        return null;
    }

    private static StateProjection projectDecoCrt(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(DecoCrtBlock.VARIANT, ((metadata >> 2) & 3))
                    .setValue(DecoCrtBlock.FACING, switch (metadata) { case 0, 4, 8, 12 -> Direction.NORTH; case 1, 5, 9, 13 -> Direction.EAST; case 2, 6, 10, 14 -> Direction.SOUTH; default -> Direction.WEST; }),
                    java.util.List.of(DecoCrtBlock.VARIANT, DecoCrtBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectDecoToaster(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 11) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(DecoToasterBlock.VARIANT, ((metadata >> 2) & 3))
                    .setValue(DecoToasterBlock.FACING, switch (metadata) { case 0, 4, 8 -> Direction.NORTH; case 1, 5, 9 -> Direction.EAST; case 2, 6, 10 -> Direction.SOUTH; default -> Direction.WEST; }),
                    java.util.List.of(DecoToasterBlock.VARIANT, DecoToasterBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectDoorBunker(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 7) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyModDoorBlock.HALF, DoubleBlockHalf.LOWER)
                    .setValue(LegacyModDoorBlock.FACING, switch (metadata) { case 0, 4 -> Direction.EAST; case 1, 5 -> Direction.SOUTH; case 2, 6 -> Direction.WEST; default -> Direction.NORTH; })
                    .setValue(LegacyModDoorBlock.OPEN, (metadata & 4) != 0),
                    java.util.List.of(LegacyModDoorBlock.HALF, LegacyModDoorBlock.FACING, LegacyModDoorBlock.OPEN));
        }
        if (metadata >= 8 && metadata <= 9) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyModDoorBlock.HALF, DoubleBlockHalf.UPPER)
                    .setValue(LegacyModDoorBlock.HINGE, switch (metadata) { case 8 -> DoorHingeSide.LEFT; default -> DoorHingeSide.RIGHT; }),
                    java.util.List.of(LegacyModDoorBlock.HALF, LegacyModDoorBlock.HINGE));
        }
        return null;
    }

    private static StateProjection projectFallout(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 7) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FalloutLayerBlock.LAYERS, (metadata & 7) + 1),
                    java.util.List.of(FalloutLayerBlock.LAYERS));
        }
        return null;
    }

    private static StateProjection projectFenceMetal(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyMetalFenceBlock.FORCE_POST, (metadata & 1) != 0),
                    java.util.List.of(LegacyMetalFenceBlock.FORCE_POST));
        }
        return null;
    }

    private static StateProjection projectFilingCabinet(Block block, int metadata) {
        if (metadata == 0 || metadata == 1 || metadata == 4 || metadata == 5 || metadata == 8 || metadata == 9 || metadata == 12 || metadata == 13) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyFileCabinetBlock.VARIANT, (metadata & 1))
                    .setValue(LegacyFileCabinetBlock.FACING, switch (metadata) { case 0, 1 -> Direction.NORTH; case 4, 5 -> Direction.SOUTH; case 8, 9 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(LegacyFileCabinetBlock.VARIANT, LegacyFileCabinetBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectFissureBomb(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FissureBombBlock.IGNITE_ON_BREAK, (metadata & 1) != 0),
                    java.util.List.of(FissureBombBlock.IGNITE_ON_BREAK));
        }
        return null;
    }

    private static StateProjection projectFloodlight(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 7) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyDirectionalShapeBlock.FACE, switch (metadata) { case 0, 6 -> Direction.DOWN; case 1, 7 -> Direction.UP; case 2 -> Direction.NORTH; case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST; })
                    .setValue(LegacyDirectionalShapeBlock.TOP_BOTTOM_ROTATED, metadata == 6 || metadata == 7),
                    java.util.List.of(LegacyDirectionalShapeBlock.FACE, LegacyDirectionalShapeBlock.TOP_BOTTOM_ROTATED));
        }
        return null;
    }

    private static StateProjection projectFluidCounterValve(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FluidValveBlock.OPEN, (metadata & 1) != 0),
                    java.util.List.of(FluidValveBlock.OPEN));
        }
        return null;
    }

    private static StateProjection projectFluidDuctGauge(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 5) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FluidDuctGaugeBlock.FACING, switch (metadata) { case 0 -> Direction.DOWN; case 1 -> Direction.UP; case 2 -> Direction.NORTH; case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(FluidDuctGaugeBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectFluidDuctNeo(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 2) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FluidPipeBlock.LEGACY_STYLE, (metadata & 3)),
                    java.util.List.of(FluidPipeBlock.LEGACY_STYLE));
        }
        return null;
    }

    private static StateProjection projectFluidDuctPaintable(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FluidDuctPaintableBlock.OVERLAY, (metadata & 1) == 0),
                    java.util.List.of(FluidDuctPaintableBlock.OVERLAY));
        }
        return null;
    }

    private static StateProjection projectFluidDuctPaintableBlockExhaust(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FluidDuctPaintableExhaustBlock.OVERLAY, (metadata & 1) == 0),
                    java.util.List.of(FluidDuctPaintableExhaustBlock.OVERLAY));
        }
        return null;
    }

    private static StateProjection projectFoamLayer(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 7) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyLayeringBlock.LAYERS, (metadata & 7) + 1),
                    java.util.List.of(LegacyLayeringBlock.LAYERS));
        }
        return null;
    }

    private static StateProjection projectIcfBlock(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(ICFAssembledBlock.PORT, (metadata & 1) != 0),
                    java.util.List.of(ICFAssembledBlock.PORT));
        }
        return null;
    }

    private static StateProjection projectLampDemon(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 5) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyDemonLampBlock.FACE, switch (metadata) { case 0 -> Direction.DOWN; case 1 -> Direction.UP; case 2 -> Direction.NORTH; case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(LegacyDemonLampBlock.FACE));
        }
        return null;
    }

    private static StateProjection projectLightstone(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 4) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyLightstoneBlock.VARIANT, (metadata & 7)),
                    java.util.List.of(LegacyLightstoneBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectMachineDetector(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(PowerDetectorBlock.ACTIVE, (metadata & 1) != 0),
                    java.util.List.of(PowerDetectorBlock.ACTIVE));
        }
        return null;
    }

    private static StateProjection projectMassStorage(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(MassStorageBlock.VARIANT, (metadata & 3))
                    .setValue(MassStorageBlock.FACING, switch (metadata) { case 0, 1, 2, 3 -> Direction.NORTH; case 4, 5, 6, 7 -> Direction.SOUTH; case 8, 9, 10, 11 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(MassStorageBlock.VARIANT, MassStorageBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectMeteorPillar(Block block, int metadata) {
        if (metadata == 0 || metadata == 4 || metadata == 8) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, switch (metadata) { case 0 -> Direction.Axis.Y; case 4 -> Direction.Axis.X; default -> Direction.Axis.Z; }),
                    java.util.List.of(RotatedPillarBlock.AXIS));
        }
        return null;
    }

    private static StateProjection projectOreBasalt(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 4) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyBasaltOreBlock.VARIANT, (metadata & 7)),
                    java.util.List.of(LegacyBasaltOreBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectOreVolcano(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyFissureBlock.RADIOACTIVE, (metadata & 1) != 0),
                    java.util.List.of(LegacyFissureBlock.RADIOACTIVE));
        }
        return null;
    }

    private static StateProjection projectPileBlock(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 8) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(Mk2PileStructureBlock.ROLE, switch (metadata) { case 0 -> Mk2PileStructureBlock.Role.DUMMY; case 1 -> Mk2PileStructureBlock.Role.CORE; case 2 -> Mk2PileStructureBlock.Role.CHANNEL; case 3 -> Mk2PileStructureBlock.Role.FUEL_IN; case 4 -> Mk2PileStructureBlock.Role.FUEL_OUT; case 5 -> Mk2PileStructureBlock.Role.AIR_IN; case 6 -> Mk2PileStructureBlock.Role.AIR_OUT; case 7 -> Mk2PileStructureBlock.Role.CONTROL; default -> Mk2PileStructureBlock.Role.EDGE; }),
                    java.util.List.of(Mk2PileStructureBlock.ROLE));
        }
        return null;
    }

    private static StateProjection projectPileDevice(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 11) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(Mk2PileDeviceBlock.KIND, switch (metadata) { case 0, 1, 2, 3 -> Mk2PileDeviceBlock.Kind.LOADER; case 4, 5, 6, 7 -> Mk2PileDeviceBlock.Kind.VENT; default -> Mk2PileDeviceBlock.Kind.CONTROL; })
                    .setValue(Mk2PileDeviceBlock.FACING, switch (metadata) { case 0, 4, 8 -> Direction.NORTH; case 1, 5, 9 -> Direction.SOUTH; case 2, 6, 10 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(Mk2PileDeviceBlock.KIND, Mk2PileDeviceBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectPipeAnchor(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 5) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(FluidPipeAnchorBlock.FACING, switch (metadata) { case 0 -> Direction.DOWN; case 1 -> Direction.UP; case 2 -> Direction.NORTH; case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(FluidPipeAnchorBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectPlatemetal(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 14) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(PlatemetalBlock.VARIANT, (metadata & 15)),
                    java.util.List.of(PlatemetalBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectPneumaticTubePaintable(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(PneumaticTubePaintableBlock.OVERLAY, (metadata & 1) == 0),
                    java.util.List.of(PneumaticTubePaintableBlock.OVERLAY));
        }
        return null;
    }

    private static StateProjection projectPribrisRadiating(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(RBMKRadiatingDebrisBlock.AGE, (metadata & 15)),
                    java.util.List.of(RBMKRadiatingDebrisBlock.AGE));
        }
        return null;
    }

    private static StateProjection projectPwrBlock(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(PWRAssembledBlock.PORT, (metadata & 1) != 0),
                    java.util.List.of(PWRAssembledBlock.PORT));
        }
        return null;
    }

    private static StateProjection projectRadAbsorber(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 3) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(BlockAbsorber.TIER, (metadata & 3)),
                    java.util.List.of(BlockAbsorber.TIER));
        }
        return null;
    }

    private static StateProjection projectRadiobox(Block block, int metadata) {
        if (metadata == 3 || metadata == 7 || metadata == 4 || metadata == 8 || metadata == 2 || metadata == 6 || metadata == 5 || metadata == 9) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(RadioboxBlock.FACING, switch (metadata) { case 3, 7 -> Direction.NORTH; case 4, 8 -> Direction.EAST; case 2, 6 -> Direction.SOUTH; default -> Direction.WEST; })
                    .setValue(RadioboxBlock.ACTIVE, metadata == 7 || metadata == 8 || metadata == 6 || metadata == 9),
                    java.util.List.of(RadioboxBlock.FACING, RadioboxBlock.ACTIVE));
        }
        return null;
    }

    private static StateProjection projectRailBooster(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 9) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyGenericRailBlock.SHAPE, switch (metadata) { case 0 -> RailShape.NORTH_SOUTH; case 1 -> RailShape.EAST_WEST; case 2 -> RailShape.ASCENDING_EAST; case 3 -> RailShape.ASCENDING_WEST; case 4 -> RailShape.ASCENDING_NORTH; case 5 -> RailShape.ASCENDING_SOUTH; case 6 -> RailShape.SOUTH_EAST; case 7 -> RailShape.SOUTH_WEST; case 8 -> RailShape.NORTH_WEST; default -> RailShape.NORTH_EAST; }),
                    java.util.List.of(LegacyGenericRailBlock.SHAPE));
        }
        return null;
    }

    private static StateProjection projectRedCableBox(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 4) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(RedCableBoxBlock.SIZE, (metadata & 7)),
                    java.util.List.of(RedCableBoxBlock.SIZE));
        }
        return null;
    }

    private static StateProjection projectRedCableGauge(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 5) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(RedCableGaugeBlock.FACING, switch (metadata) { case 0 -> Direction.DOWN; case 1 -> Direction.UP; case 2 -> Direction.NORTH; case 3 -> Direction.SOUTH; case 4 -> Direction.WEST; default -> Direction.EAST; }),
                    java.util.List.of(RedCableGaugeBlock.FACING));
        }
        return null;
    }

    private static StateProjection projectRedCablePaintable(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(RedCablePaintableBlock.OVERLAY, (metadata & 1) == 0),
                    java.util.List.of(RedCablePaintableBlock.OVERLAY));
        }
        return null;
    }

    private static StateProjection projectSealController(Block block, int metadata) {
        if (metadata == 2 || metadata == 6 || metadata == 1 || metadata == 5 || metadata == 3 || metadata == 7 || metadata == 0 || metadata == 4) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(SealControllerBlock.FACING, switch (metadata) { case 2, 6 -> Direction.NORTH; case 1, 5 -> Direction.EAST; case 3, 7 -> Direction.SOUTH; default -> Direction.WEST; })
                    .setValue(SealControllerBlock.POWERED, (metadata & 4) != 0),
                    java.util.List.of(SealControllerBlock.FACING, SealControllerBlock.POWERED));
        }
        return null;
    }

    private static StateProjection projectSoyuzCapsule(Block block, int metadata) {
        if (metadata == 0 || metadata == 3) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(SoyuzCapsuleBlock.RUSTED, (metadata & 1) != 0),
                    java.util.List.of(SoyuzCapsuleBlock.RUSTED));
        }
        return null;
    }

    private static StateProjection projectSpotlightFluoro(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 11) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacySpotlightBlock.FACE, switch (metadata) { case 0, 1 -> Direction.DOWN; case 2, 3 -> Direction.UP; case 4, 5 -> Direction.NORTH; case 6, 7 -> Direction.SOUTH; case 8, 9 -> Direction.WEST; default -> Direction.EAST; })
                    .setValue(LegacySpotlightBlock.BROKEN, (metadata & 1) != 0),
                    java.util.List.of(LegacySpotlightBlock.FACE, LegacySpotlightBlock.BROKEN));
        }
        return null;
    }

    private static StateProjection projectSteelGrate(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 9) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyGrateBlock.HEIGHT, (metadata & 15)),
                    java.util.List.of(LegacyGrateBlock.HEIGHT));
        }
        return null;
    }

    private static StateProjection projectSteelScaffold(Block block, int metadata) {
        if (metadata == 0 || metadata == 1 || metadata == 2 || metadata == 3 || metadata == 8 || metadata == 9 || metadata == 10 || metadata == 11) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(SteelScaffoldBlock.AXIS, switch (metadata) { case 0, 1, 2, 3 -> Direction.Axis.Z; default -> Direction.Axis.X; })
                    .setValue(SteelScaffoldBlock.VARIANT, (metadata & 3)),
                    java.util.List.of(SteelScaffoldBlock.AXIS, SteelScaffoldBlock.VARIANT));
        }
        if (metadata == 4 || metadata == 5 || metadata == 6 || metadata == 7 || metadata == 12 || metadata == 13 || metadata == 14 || metadata == 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(SteelScaffoldBlock.AXIS, Direction.Axis.Y)
                    .setValue(SteelScaffoldBlock.VARIANT, (metadata & 3))
                    .setValue(SteelScaffoldBlock.CROSSWISE, (metadata & 8) == 0),
                    java.util.List.of(SteelScaffoldBlock.AXIS, SteelScaffoldBlock.VARIANT, SteelScaffoldBlock.CROSSWISE));
        }
        return null;
    }

    private static StateProjection projectStoneBiome(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyBiomeStoneBlock.VARIANT, (metadata & 1)),
                    java.util.List.of(LegacyBiomeStoneBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectTaint(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyTaintBlock.LEVEL, (metadata & 15)),
                    java.util.List.of(LegacyTaintBlock.LEVEL));
        }
        return null;
    }

    private static StateProjection projectTrapdoorSteel(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 15) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacySteelTrapdoorBlock.FACING, switch (metadata) { case 0, 4, 8, 12 -> Direction.NORTH; case 1, 5, 9, 13 -> Direction.SOUTH; case 2, 6, 10, 14 -> Direction.WEST; default -> Direction.EAST; })
                    .setValue(LegacySteelTrapdoorBlock.OPEN, (metadata & 4) != 0)
                    .setValue(LegacySteelTrapdoorBlock.HALF, switch (metadata) { case 0, 1, 2, 3, 4, 5, 6, 7 -> Half.BOTTOM; default -> Half.TOP; }),
                    java.util.List.of(LegacySteelTrapdoorBlock.FACING, LegacySteelTrapdoorBlock.OPEN, LegacySteelTrapdoorBlock.HALF));
        }
        return null;
    }

    private static StateProjection projectVinylTile(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyVinylTileBlock.VARIANT, (metadata & 1)),
                    java.util.List.of(LegacyVinylTileBlock.VARIANT));
        }
        return null;
    }

    private static StateProjection projectVolcanoCore(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 4) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyVolcanoCoreBlock.MODE, (metadata & 7)),
                    java.util.List.of(LegacyVolcanoCoreBlock.MODE));
        }
        return null;
    }

    private static StateProjection projectWatzEnd(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 1) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(WatzEndBlock.RIVETED, (metadata & 1) != 0),
                    java.util.List.of(WatzEndBlock.RIVETED));
        }
        return null;
    }

    private static StateProjection projectWoodStructure(Block block, int metadata) {
        if (metadata >= 0 && metadata <= 2) {
            return new StateProjection(block.defaultBlockState()
                    .setValue(LegacyWoodStructureBlock.VARIANT, (metadata & 3)),
                    java.util.List.of(LegacyWoodStructureBlock.VARIANT));
        }
        return null;
    }

    private static WeightedOutcome sourceDeviceOutcome(int weight, BlockState requested, int metadata) {
        return new WeightedOutcome(weight, context -> {
            if (!context.level().isOutsideBuildHeight(context.pos()) && context.level().hasChunkAt(context.pos())) {
                BlockState actual = context.level().getBlockState(context.pos());
                if (actual.is(requested.getBlock())) {
                    // Command metadata is entirely in the existing BE; its modern facing/conditional are independent.
                    if (actual.is(Blocks.COMMAND_BLOCK)) return actual;
                    Integer actualMetadata = knownLegacyMetadata(new Context(context.level(), context.pos(), actual, context.distancePercent()));
                    if (actualMetadata != null && actualMetadata.intValue() == metadata) return actual;
                }
            }
            return requested;
        }, (context, replacement) -> {
            context.level().setBlock(context.pos(), replacement, 3);
            if (replacement.is(Blocks.COMMAND_BLOCK)
                    && context.level().getBlockEntity(context.pos()) instanceof net.minecraft.world.level.block.entity.CommandBlockEntity command) {
                command.setPowered(metadata == 1);
                command.setChanged();
            }
        });
    }

    /** Source-backed metadata split/rename carriers whose old block no longer has one modern ID. */
    private static boolean isLegacyHbmFamily(String name) {
        return LEGACY_HBM_STATE_FAMILIES.contains(name);
    }

    private static BlockState hbmFamilyCarrier(String path) {
        ResourceLocation id = new ResourceLocation(HbmNtm.MOD_ID, path);
        return ForgeRegistries.BLOCKS.containsKey(id) ? ForgeRegistries.BLOCKS.getValue(id).defaultBlockState() : null;
    }

    private static BlockState legacyHbmFamilyState(String sourceName, int metadata) {
        if (metadata < 0) return null;
        String path = sourceName.startsWith("hbm:tile.") ? sourceName.substring("hbm:tile.".length()) : sourceName;
        String[] values;
        switch (path) {
            case "block_slag" -> {
                return metadata <= 1 ? hbmFamilyCarrier(metadata == 1 ? "block_slag_broken" : "block_slag") : null;
            }
            case "stalactite" -> values = new String[]{"stalactite_sulfur", "stalactite_asbestos", "stalactite_ice", "stalactite_snow", "stalactite_glyphid1", "stalactite_glyphid2", "stalactite_glyphid3"};
            case "stalagmite" -> values = new String[]{"stalagmite_sulfur", "stalagmite_asbestos", "stalagmite_ice", "stalagmite_snow", "stalagmite_glyphid1", "stalagmite_glyphid2", "stalagmite_glyphid3"};
            case "block_cap" -> values = new String[]{"block_cap_nuka", "block_cap_quantum", "block_cap_sparkle", "block_cap_rad", "block_cap_korl", "block_cap_fritz"};
            case "ore_meteor" -> values = new String[]{"ore_meteor_iron", "ore_meteor_copper", "ore_meteor_aluminium", "ore_meteor_rareearth", "ore_meteor_cobalt"};
            case "stone_resource" -> values = new String[]{"stone_resource_sulfur", "stone_resource_asbestos", "stone_resource_hematite", "stone_resource_malachite", "stone_resource_limestone", "stone_resource_bauxite"};
            case "sand_mix" -> values = new String[]{"sand_boron", "sand_lead", "sand_uranium", "sand_polonium", "sand_quartz"};
            case "plant_flower" -> values = new String[]{"plant_flower_foxglove", "plant_flower_tobacco", "plant_flower_nightshade", "plant_flower_weed", "plant_flower_cd0", "plant_flower_cd1"};
            case "icf_laser_component" -> values = new String[]{"icf_laser_casing", "icf_laser_port", "icf_laser_cell", "icf_laser_emitter", "icf_laser_capacitor", "icf_laser_turbo"};
            case "fusion_component" -> values = new String[]{"fusion_component_bscco", "fusion_component_bscco_welded", "fusion_component_blanket", "fusion_component_motor"};
            case "icf_component" -> values = new String[]{"icf_component_scaffold", "icf_component_vessel", "icf_component_vessel_welded", "icf_component_structure", "icf_component_structure_bolted"};
            case "machine_rtg_grey" -> values = new String[]{"machine_rtg_grey"};
            case "plant_reeds" -> values = new String[]{"plant_reeds"};
            case "ore_copper" -> {
                return metadata == 0 ? Blocks.COPPER_ORE.defaultBlockState() : null;
            }
            case "tnt_ntm" -> {
                BlockState state = hbmFamilyCarrier("tnt_ntm");
                return metadata <= 1 && state != null && state.hasProperty(LegacyTntBaseBlock.IGNITE_ON_BREAK)
                        ? state.setValue(LegacyTntBaseBlock.IGNITE_ON_BREAK, metadata == 1) : null;
            }
            case "crashed_bomb" -> {
                BlockState state = hbmFamilyCarrier("crashed_bomb");
                return metadata < 4 && state != null && state.hasProperty(CrashedBombBlock.TYPE)
                        ? state.setValue(CrashedBombBlock.TYPE, CrashedBombType.byLegacyOrdinal(metadata)) : null;
            }
            case "plant_dead" -> {
                BlockState state = hbmFamilyCarrier("plant_dead_bigflower");
                return metadata < 5 && state != null && state.hasProperty(LegacyDeadPlantBlock.TYPE)
                        ? state.setValue(LegacyDeadPlantBlock.TYPE, LegacyDeadPlantBlock.Type.values()[metadata]) : null;
            }
            case "plant_tall" -> {
                if (metadata < 0 || metadata > 11 || (metadata >= 4 && metadata < 8)) return null;
                int kind = metadata & 7; String name = new String[]{"plant_tall_weed", "plant_tall_cd2", "plant_tall_cd3", "plant_tall_cd4"}[kind];
                BlockState state = hbmFamilyCarrier(name);
                return state != null && state.hasProperty(DoublePlantBlock.HALF)
                        ? state.setValue(DoublePlantBlock.HALF, metadata >= 8 ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER) : state;
            }
            default -> { return null; }
        }
        if (metadata >= values.length) return null;
        return hbmFamilyCarrier(values[metadata]);
    }

    private static boolean legacyHbmFamilyStateMatches(BlockState expected, BlockState actual) {
        if (expected.getBlock() != actual.getBlock()) return false;
        if (expected.hasProperty(DoublePlantBlock.HALF)) return expected.getValue(DoublePlantBlock.HALF) == actual.getValue(DoublePlantBlock.HALF);
        if (expected.hasProperty(LegacyTntBaseBlock.IGNITE_ON_BREAK)) return expected.getValue(LegacyTntBaseBlock.IGNITE_ON_BREAK) == actual.getValue(LegacyTntBaseBlock.IGNITE_ON_BREAK);
        if (expected.hasProperty(CrashedBombBlock.TYPE)) return expected.getValue(CrashedBombBlock.TYPE) == actual.getValue(CrashedBombBlock.TYPE);
        if (expected.hasProperty(LegacyDeadPlantBlock.TYPE)) return expected.getValue(LegacyDeadPlantBlock.TYPE) == actual.getValue(LegacyDeadPlantBlock.TYPE);
        return true;
    }

    private static Block resolveBlock(String normalizedName) {
        String normalized = normalizeName(normalizedName);
        Block alias = switch (normalized) {
            case "hbm:tile.dummy_plate_compact_launcher" -> ModBlocks.DUMMY_PLATE_COMPACT_LAUNCHER.get();
            case "hbm:tile.dummy_port_compact_launcher" -> ModBlocks.DUMMY_PORT_COMPACT_LAUNCHER.get();
            case "hbm:tile.dummy_plate_launch_table" -> ModBlocks.DUMMY_PLATE_LAUNCH_TABLE.get();
            case "hbm:tile.dummy_port_launch_table" -> ModBlocks.DUMMY_PORT_LAUNCH_TABLE.get();
            case "hbm:tile.dummy_plate_cargo" -> ModBlocks.DUMMY_PLATE_CARGO.get();
            case "minecraft:snow_layer" -> Blocks.SNOW;
            case "minecraft:hardened_clay" -> Blocks.TERRACOTTA;
            case "minecraft:grass" -> Blocks.GRASS_BLOCK;
            case "minecraft:noteblock" -> Blocks.NOTE_BLOCK;
            default -> null;
        };
        if (alias != null) {
            return alias;
        }

        ResourceLocation id = parseId(normalized, "minecraft");
        if (id != null && ForgeRegistries.BLOCKS.containsKey(id)) {
            return ForgeRegistries.BLOCKS.getValue(id);
        }

        if (id == null) {
            return null;
        }
        if ("hbm".equals(id.getNamespace()) && id.getPath().startsWith("tile.")) {
            String modernPath = LegacyFalloutRegistryNames.modernPath(normalized);
            if (modernPath == null) {
                return null;
            }
            ResourceLocation modernId = new ResourceLocation(HbmNtm.MOD_ID, modernPath);
            return ForgeRegistries.BLOCKS.containsKey(modernId) ? ForgeRegistries.BLOCKS.getValue(modernId) : null;
        }
        if (normalized.contains(":") && !"hbm".equals(id.getNamespace()) && !HbmNtm.MOD_ID.equals(id.getNamespace())) {
            return null;
        }

        String path = id.getPath();
        RegistryObject<? extends Block> legacy = ModBlocks.legacyBlock(path);
        if (legacy != null && legacy.isPresent()) {
            return legacy.get();
        }
        return null;
    }

    private static ResourceLocation parseId(String value, String defaultNamespace) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = normalizeName(value);
        return ResourceLocation.tryParse(normalized.contains(":") ? normalized : defaultNamespace + ":" + normalized);
    }

    private static String normalizeName(String name) {
        String normalized = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        return normalized.startsWith("tile.") ? normalized.substring(5) : normalized;
    }

    private static void writeTemplate(Path template) throws Exception {
        JsonObject root = new JsonObject();
        JsonArray templateEntries = new JsonArray();
        for (String mushroom : List.of("minecraft:red_mushroom_block", "minecraft:brown_mushroom_block")) {
            JsonObject stem = templateEntry("matchesBlock", mushroom, 0.0D, WOOD_EFFECT_RANGE, false, outcome("hbm_ntm_rebirth:waste_log", 0, 1));
            stem.addProperty("matchesMeta", 10);
            templateEntries.add(stem);
        }
        templateEntries.add(templateEntry("matchesBlock", "minecraft:mushroom_stem", 0.0D, WOOD_EFFECT_RANGE, false, outcome("hbm_ntm_rebirth:waste_log", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:log", 0.0D, WOOD_EFFECT_RANGE, false, outcome("hbm_ntm_rebirth:waste_log", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:log2", 0.0D, WOOD_EFFECT_RANGE, false, outcome("hbm_ntm_rebirth:waste_log", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:red_mushroom_block", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:brown_mushroom_block", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:snow", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:planks", 0.0D, WOOD_EFFECT_RANGE, false, outcome("hbm_ntm_rebirth:waste_planks", 0, 1)));
        templateEntries.add(templateEntry("matchesMaterial", "wood", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesMaterial", "leaves", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesMaterial", "plants", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesMaterial", "vine", 0.0D, WOOD_EFFECT_RANGE, false, outcome("minecraft:air", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:leaves", 60.0D, 100.0D, false, outcome("hbm_ntm_rebirth:waste_leaves", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:leaves2", 60.0D, 100.0D, false, outcome("hbm_ntm_rebirth:waste_leaves", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "minecraft:mossy_cobblestone", 0.0D, 100.0D, false, outcome("minecraft:coal_ore", 0, 1)));
        templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:glyphid_base", 0.0D, 100.0D, false,
                outcome("hbm_ntm_rebirth:glyphid_base", 2, 1)));
        templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:glyphid_spawner", 0.0D, 100.0D, false,
                outcome("hbm_ntm_rebirth:glyphid_spawner", 2, 1)));
        templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:ore_nether_uranium", 0.0D, 100.0D, false,
                outcome("hbm_ntm_rebirth:ore_nether_schrabidium", 0, 1), outcome("hbm_ntm_rebirth:ore_nether_uranium_scorched", 0, 99)));
        for (int distanceBand = 1; distanceBand <= 10; distanceBand++) {
            int level = 10 - distanceBand;
            double maxDistance = distanceBand * 5.0D;
            templateEntries.add(templateEntryWithChance("matchesBlock", "minecraft:coal_ore", 0.0D, maxDistance, 0.5D, true,
                    outcome("hbm_ntm_rebirth:ore_sellafield_diamond", level, 3), outcome("hbm_ntm_rebirth:ore_sellafield_emerald", level, 2)));
            templateEntries.add(templateEntryWithChance("matchesBlock", "hbm_ntm_rebirth:ore_lignite", 0.0D, maxDistance, 0.2D, true,
                    outcome("hbm_ntm_rebirth:ore_sellafield_diamond", level, 1)));
            templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:ore_beryllium", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:ore_sellafield_emerald", level, 1)));
            if (level > 4) {
                templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:ore_uranium", 0.0D, maxDistance, true,
                        outcome("hbm_ntm_rebirth:ore_sellafield_schrabidium", level, 1), outcome("hbm_ntm_rebirth:ore_sellafield_uranium_scorched", level, 9)));
                templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:ore_gneiss_uranium", 0.0D, maxDistance, true,
                        outcome("hbm_ntm_rebirth:ore_sellafield_schrabidium", level, 1), outcome("hbm_ntm_rebirth:ore_sellafield_uranium_scorched", level, 9)));
            }
            templateEntries.add(templateEntry("matchesBlock", "minecraft:diamond_ore", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:ore_sellafield_radgem", level, 1)));
            templateEntries.add(templateEntry("matchesBlock", "minecraft:bedrock", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_bedrock", level, 1)));
            templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:ore_bedrock", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_bedrock", level, 1)));
            templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:ore_bedrock_oil", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_bedrock", level, 1)));
            templateEntries.add(templateEntry("matchesBlock", "hbm_ntm_rebirth:sellafield_bedrock", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_bedrock", level, 1)));
            templateEntries.add(templateEntry("matchesMaterial", "iron", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_slaked", level, 1)));
            templateEntries.add(templateEntry("matchesMaterial", "ground", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_slaked", level, 1)));
            templateEntries.add(templateEntry("matchesMaterial", "rock", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_slaked", level, 1)));
            templateEntries.add(templateEntry("matchesMaterial", "sand", 0.0D, maxDistance, true,
                    outcome("hbm_ntm_rebirth:sellafield_slaked", level, 1)));
            if (distanceBand <= 9) {
                templateEntries.add(templateEntry("matchesMaterial", "grass", 0.0D, maxDistance, true,
                        outcome("hbm_ntm_rebirth:sellafield_slaked", level, 1)));
            }
        }
        templateEntries.add(templateEntry("matchesBlock", "minecraft:mycelium", 0.0D, 100.0D, false, outcome("hbm_ntm_rebirth:waste_mycelium", 0, 1)));
        JsonObject normalSand = templateEntryWithChance("matchesBlock", "minecraft:sand", 0.0D, 100.0D, 0.05D, false,
                outcome("hbm_ntm_rebirth:waste_trinitite", 0, 1));
        normalSand.addProperty("matchesMeta", 0);
        templateEntries.add(normalSand);
        JsonObject redSand = templateEntryWithChance("matchesBlock", "minecraft:sand", 0.0D, 100.0D, 0.05D, false,
                outcome("hbm_ntm_rebirth:waste_trinitite_red", 0, 1));
        redSand.addProperty("matchesMeta", 1);
        templateEntries.add(redSand);
        templateEntries.add(templateEntry("matchesBlock", "minecraft:clay", 0.0D, 100.0D, false, outcome("minecraft:terracotta", 0, 1)));
        root.add("entries", templateEntries);
        try (Writer writer = Files.newBufferedWriter(template, StandardCharsets.UTF_8)) {
            GSON.toJson(root, writer);
        }
    }

    private static JsonObject templateEntry(String matcher, String value, double min, double max, boolean restrictDepth,
                                            JsonArray... outcomes) {
        JsonObject entry = new JsonObject();
        entry.addProperty(matcher, value);
        if (min != 0.0D) {
            entry.addProperty("minimumDistancePercent", min);
        }
        if (max != 100.0D) {
            entry.addProperty("maximumDistancePercent", max);
        }
        if (restrictDepth) {
            entry.addProperty("restrictDepth", true);
        }
        JsonArray choices = new JsonArray();
        for (JsonArray outcome : outcomes) {
            choices.add(outcome);
        }
        entry.add("primarySubstitution", choices);
        return entry;
    }

    private static JsonObject templateEntryWithChance(String matcher, String value, double min, double max, double chance,
                                                      boolean restrictDepth, JsonArray... outcomes) {
        JsonObject entry = templateEntry(matcher, value, min, max, restrictDepth, outcomes);
        entry.addProperty("chance", chance);
        return entry;
    }

    private static JsonArray outcome(String block, int metadata, int weight) {
        JsonArray outcome = new JsonArray();
        outcome.add(block);
        outcome.add(metadata);
        outcome.add(weight);
        return outcome;
    }

    private static Entry entry(Predicate<Context> matcher, double maxDistance, boolean restrictDepth, WeightedOutcome... primary) {
        return entry(matcher, 0.0D, maxDistance, restrictDepth, primary);
    }

    private static Entry entry(Predicate<Context> matcher, double minDistance, double maxDistance, boolean restrictDepth, WeightedOutcome... primary) {
        return new Entry(matcher, List.of(primary), List.of(), 1.0D, minDistance, maxDistance, 0.9D, restrictDepth);
    }

    private static Entry entry(Predicate<Context> matcher, double minDistance, double maxDistance, double chance,
                               boolean restrictDepth, WeightedOutcome... primary) {
        return new Entry(matcher, List.of(primary), List.of(), chance, minDistance, maxDistance, 0.9D, restrictDepth);
    }

    private static Predicate<Context> matchesBlock(Block block) {
        return context -> context.state().is(block);
    }

    private static Predicate<Context> matchesTag(TagKey<Block> tag) {
        return context -> context.state().is(tag);
    }

    private static Predicate<Context> matchesLegacy(String legacyName) {
        return context -> {
            RegistryObject<? extends Block> block = ModBlocks.legacyBlock(legacyName);
            return block != null && block.isPresent() && context.state().is(block.get());
        };
    }

    private static WeightedOutcome block(Block block, int weight) {
        return new WeightedOutcome(weight, context -> block.defaultBlockState());
    }

    private static WeightedOutcome legacy(String legacyName, int weight) {
        return new WeightedOutcome(weight, context -> legacyState(legacyName));
    }

    private static WeightedOutcome glyphidSpawner(int variant, int weight) {
        return glyphidVariant("glyphid_spawner", variant, weight);
    }

    private static WeightedOutcome glyphidVariant(String legacyName, int variant, int weight) {
        return new WeightedOutcome(weight, context -> {
            BlockState state = legacyState(legacyName);
            return state == null ? null : LegacyGlyphidSpawnerBlock.withLegacyVariant(state, variant);
        });
    }

    private static WeightedOutcome slaked(int level, int weight) {
        return legacyLevel("sellafield_slaked", level, weight);
    }

    private static WeightedOutcome bedrockSellafield(int level, int weight) {
        return legacyLevel("sellafield_bedrock", level, weight);
    }

    private static WeightedOutcome legacyLevel(String legacyName, int level, int weight) {
        return new WeightedOutcome(weight, context -> setLegacyState(legacyState(legacyName), level));
    }

    private static BlockState legacyState(String legacyName) {
        RegistryObject<? extends Block> block = ModBlocks.legacyBlock(legacyName);
        return block == null || !block.isPresent() ? null : block.get().defaultBlockState();
    }

    private static BlockState setLegacyState(BlockState replacement, int level) {
        if (replacement == null) {
            return replacement;
        }
        if (replacement.getBlock() instanceof LegacySellafieldSlakedBlock) {
            return replacement.setValue(LegacySellafieldSlakedBlock.LEVEL, clamp(level, 0, 15));
        }
        if (replacement.getBlock() instanceof LegacySellafieldBlock) {
            return replacement.setValue(LegacySellafieldBlock.LEVEL, clamp(level, 0, 5));
        }
        if (isGlyphidMetadataOwner(replacement.getBlock())) {
            return LegacyGlyphidSpawnerBlock.withLegacyVariant(replacement, level);
        }
        return replacement;
    }

    private static int legacyFalloutLevel(BlockState state) {
        if (state.getBlock() instanceof LegacySellafieldSlakedBlock) {
            return state.getValue(LegacySellafieldSlakedBlock.LEVEL);
        }
        if (state.getBlock() instanceof LegacySellafieldBlock) {
            return state.getValue(LegacySellafieldBlock.LEVEL);
        }
        return 0;
    }

    private static boolean isLegacyLeafOrPlant(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "leaves")
                    || matchesSourceVanillaMaterial(context, "plants") || matchesSourceVanillaMaterial(context, "vine");
        }
        return context.state().is(ModBlocks.WASTE_LEAVES.get())
                || context.state().is(LEAVES_MATERIAL)
                || context.state().is(BlockTags.LEAVES)
                || isLegacyPlantMaterial(context)
                || isLegacyVineMaterial(context);
    }

    private static boolean isLegacyVanillaLog(Context context) {
        return com.hbm.ntm.util.HbmBlockStateUtil.isLegacyVanillaLog(context.state());
    }

    private static boolean isLegacyMushroomStemInput(Context context) {
        return context.state().is(Blocks.MUSHROOM_STEM)
                || (context.explicitMetadata() != null && context.explicitMetadata() == 10
                && (context.state().is(Blocks.RED_MUSHROOM_BLOCK) || context.state().is(Blocks.BROWN_MUSHROOM_BLOCK)));
    }

    private static boolean matchesLegacySandInput(Context context, int metadata) {
        if (context.explicitMetadata() != null) {
            return (context.state().is(Blocks.SAND) || context.state().is(Blocks.RED_SAND))
                    && context.explicitMetadata() == metadata;
        }
        return context.state().is(metadata == 0 ? Blocks.SAND : Blocks.RED_SAND);
    }

    private static boolean isLegacyVanillaPlanks(Context context) {
        BlockState state = context.state();
        return state.is(Blocks.OAK_PLANKS)
                || state.is(Blocks.SPRUCE_PLANKS)
                || state.is(Blocks.BIRCH_PLANKS)
                || state.is(Blocks.JUNGLE_PLANKS)
                || state.is(Blocks.ACACIA_PLANKS)
                || state.is(Blocks.DARK_OAK_PLANKS);
    }

    private static boolean isLegacyVanillaLeaves(Context context) {
        return matchesLegacyLeafFamily(context.state(), false) || matchesLegacyLeafFamily(context.state(), true);
    }

    private static boolean matchesLegacyLeafFamily(BlockState state, boolean leaves2) {
        if (leaves2) {
            return state.is(Blocks.ACACIA_LEAVES) || state.is(Blocks.DARK_OAK_LEAVES);
        }
        return state.is(Blocks.OAK_LEAVES)
                || state.is(Blocks.SPRUCE_LEAVES)
                || state.is(Blocks.BIRCH_LEAVES)
                || state.is(Blocks.JUNGLE_LEAVES);
    }

    private static boolean isLegacyPlantMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "plants");
        }
        BlockState state = context.state();
        return state.is(PLANTS_MATERIAL) || state.is(Blocks.GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS);
    }

    private static boolean isLegacyVineMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "vine");
        }
        BlockState state = context.state();
        return state.is(Blocks.VINE)
                || state.is(Blocks.TWISTING_VINES)
                || state.is(Blocks.TWISTING_VINES_PLANT)
                || state.is(Blocks.WEEPING_VINES)
                || state.is(Blocks.WEEPING_VINES_PLANT);
    }

    private static boolean isLegacyWoodenMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "wood");
        }
        BlockState state = context.state();
        return state.is(WOOD_MATERIAL) || state.is(BlockTags.WOODEN_BUTTONS)
                || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.WOODEN_PRESSURE_PLATES)
                || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.SIGNS)
                || state.is(BlockTags.ALL_HANGING_SIGNS);
    }

    private static boolean isLegacyGroundMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "ground");
        }
        BlockState state = context.state();
        return state.is(GROUND_MATERIAL) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.MUD);
    }

    private static boolean isLegacyGrassMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "grass");
        }
        return context.state().is(Blocks.GRASS_BLOCK) || context.state().is(Blocks.MYCELIUM);
    }

    private static boolean isLegacyRockMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "rock");
        }
        BlockState state = context.state();
        return state.is(ROCK_MATERIAL)
                || state.is(Blocks.IRON_ORE) || state.is(Blocks.GOLD_ORE)
                || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.LAPIS_ORE)
                || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.NETHER_QUARTZ_ORE)
                || state.is(Blocks.LAPIS_BLOCK)
                || state.is(ModBlocks.SELLAFIELD_SLAKED.get())
                || state.is(ModBlocks.SELLAFIELD_BEDROCK.get())
                || state.is(Blocks.STONE)
                || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.ANDESITE);
    }

    private static boolean isLegacySandMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "sand");
        }
        BlockState state = context.state();
        return state.is(SAND_MATERIAL) || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRAVEL);
    }

    private static boolean isLegacyIronMaterial(Context context) {
        if (isSourceVanillaMaterial(context)) {
            return matchesSourceVanillaMaterial(context, "iron");
        }
        BlockState state = context.state();
        return state.is(IRON_MATERIAL) || state.is(Blocks.IRON_BLOCK)
                || state.is(Blocks.GOLD_BLOCK) || state.is(Blocks.DIAMOND_BLOCK)
                || state.is(Blocks.EMERALD_BLOCK)
                || state.is(Blocks.IRON_BARS)
                || state.is(Blocks.IRON_DOOR)
                || state.is(Blocks.IRON_TRAPDOOR)
                || state.is(Blocks.CHAIN);
    }

    private static TagKey<Block> falloutMaterial(String material) {
        return TagKey.create(Registries.BLOCK,
                new ResourceLocation("hbm_ntm_rebirth", "fallout_material/" + material));
    }

    private static boolean isSourceVanillaMaterial(Context context) {
        return context.state().is(VANILLA_MATERIAL_DOMAIN);
    }

    private static boolean matchesSourceVanillaMaterial(Context context, String material) {
        TagKey<Block> tag = VANILLA_MATERIALS.get(material);
        return tag != null && context.state().is(tag);
    }

    private static boolean blocksLegacyReplacement(Context context, BlockState replacement) {
        return blocksLegacyReplacement(context, replacement, context.explicitMetadata());
    }

    private static boolean blocksLegacyReplacement(Context context, BlockState replacement, Integer originalMetadata) {
        boolean replacementIsBedrockSellafield = replacement.is(ModBlocks.SELLAFIELD_BEDROCK.get());
        if (context.pos().getY() <= context.level().getMinBuildHeight() && !replacementIsBedrockSellafield) {
            return true;
        }
        BlockState original = context.state();
        if (original.is(ModBlocks.SELLAFIELD_BEDROCK.get()) && !replacementIsBedrockSellafield) {
            return true;
        }
        if (original.is(ModBlocks.SELLAFIELD_SLAKED.get()) && replacement.is(ModBlocks.SELLAFIELD_SLAKED.get())) {
            return legacyFalloutLevel(replacement) <= (originalMetadata == null ? legacyFalloutLevel(original) : originalMetadata);
        }
        if (original.is(ModBlocks.SELLAFIELD_BEDROCK.get()) && replacementIsBedrockSellafield) {
            return legacyFalloutLevel(replacement) <= (originalMetadata == null ? legacyFalloutLevel(original) : originalMetadata);
        }
        return false;
    }

    private static String optionalString(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : null;
    }

    private static Integer optionalInt(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsInt() : null;
    }

    private static double optionalDouble(JsonObject json, String key, double fallback) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsDouble() : fallback;
    }

    private static boolean optionalBoolean(JsonObject json, String key, boolean fallback) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsBoolean() : fallback;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Entry(Predicate<Context> matcher, List<WeightedOutcome> primary, List<WeightedOutcome> secondary,
                         double primaryChance, double minDistance, double maxDistance, double falloffStart,
                         boolean restrictDepth) {
        private Result apply(Context context) {
            if (context.distancePercent() > maxDistance || context.distancePercent() < minDistance || !matcher.test(context)) {
                return Result.noMatch();
            }
            if (context.distancePercent() > maxDistance * falloffStart && shouldSkipFalloff(context)) {
                return Result.noMatch();
            }

            List<WeightedOutcome> choices = primaryChance == 1.0D || SELECTION_RANDOM.nextDouble() < primaryChance
                    ? primary
                    : secondary;
            WeightedOutcome outcome = choose(context, choices);
            BlockState replacement = outcome == null ? null : outcome.state().apply(context);
            if (replacement == null || blocksLegacyReplacement(context, replacement)) {
                return Result.noMatch();
            }

            // Legacy eval succeeds even when setBlock leaves the state unchanged;
            // the first successful rule still owns the column's depth decision.
            outcome.placement().accept(context, replacement);
            return new Result(true, restrictDepth);
        }

        private boolean shouldSkipFalloff(Context context) {
            double denominator = maxDistance - maxDistance * falloffStart;
            if (denominator <= 0.0D) {
                return false;
            }
            double distance = (context.distancePercent() - maxDistance * falloffStart) / denominator;
            return Math.abs(context.level().random.nextGaussian()) < Math.pow(distance, 2.0D) * 3.0D;
        }

        private static WeightedOutcome choose(Context context, List<WeightedOutcome> outcomes) {
            int totalWeight = outcomes.stream().mapToInt(outcome -> Math.max(0, outcome.weight())).sum();
            if (totalWeight <= 0) {
                return null;
            }
            int randomWeight = SELECTION_RANDOM.nextInt(totalWeight);
            for (WeightedOutcome outcome : outcomes) {
                randomWeight -= Math.max(0, outcome.weight());
                if (randomWeight <= 0) {
                    return outcome;
                }
            }
            return outcomes.get(0);
        }
    }

    private record WeightedOutcome(int weight, Function<Context, BlockState> state,
                                   java.util.function.BiConsumer<Context, BlockState> placement) {
        private WeightedOutcome(int weight, Function<Context, BlockState> state) {
            this(weight, context -> preserveActualSourceEquivalent(context, state.apply(context)),
                    (context, replacement) -> context.level().setBlock(context.pos(), replacement, 3));
        }
    }

    private record Context(Level level, BlockPos pos, BlockState state, double distancePercent, Integer explicitMetadata) {
        private Context(Level level, BlockPos pos, BlockState state, double distancePercent) {
            this(level, pos, state, distancePercent, null);
        }
    }

    public record LoadReport(boolean customConfigLoaded, boolean usingDefaults, int entryCount, Path configFile,
                             Path templateFile, boolean templateWritten, List<String> warnings) {
        private static LoadReport defaults(Path config, Path template, boolean wroteTemplate, List<String> warnings) {
            return new LoadReport(false, true, DEFAULT_ENTRIES.size(), config, template, wroteTemplate, List.copyOf(warnings));
        }

        public String summary() {
            return (customConfigLoaded ? "custom" : "built-in") + " fallout table, entries=" + entryCount
                    + ", warnings=" + warnings.size();
        }
    }

    public record Result(boolean matched, boolean restrictDepth) {
        private static Result noMatch() {
            return new Result(false, false);
        }
    }

    private LegacyFalloutConversions() {
    }
}
