package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.blockentity.*;
import com.hbm.ntm.entity.mob.EntityPigeon;
import com.hbm.ntm.entity.projectile.DynamiteStickEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.UniversalGrenadeItem;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.registry.*;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source-contract tests for the bounded December parity repair, using the actual shipped datapack. */
@PrefixGameTestTemplate(false)
public final class ParityRepairGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dineutroniumRecipeChain")
    public static void publishedMineralCompressionRecipesMatchAndConserveMaterials(GameTestHelper helper) {
        // Active MineralRecipes add1To9Pair/addMineralSet declarations, independently checked before publishing.
        String[] defaults = {
                "parts/block_actinium ingot_actinium 9 block_actinium 1",
                "parts/block_aluminium ingot_aluminium 9 block_aluminium 1",
                "parts/block_bakelite ingot_bakelite 9 block_bakelite 1",
                "parts/block_bismuth ingot_bismuth 9 block_bismuth 1",
                "parts/block_boron ingot_boron 9 block_boron 1",
                "parts/block_c4 ingot_c4 9 block_c4 1",
                "parts/block_cadmium ingot_cadmium 9 block_cadmium 1",
                "parts/block_cdalloy ingot_cdalloy 9 block_cdalloy 1",
                "parts/block_coltan fragment_coltan 9 block_coltan 1",
                "parts/block_fallout fallout 9 block_fallout 1",
                "parts/block_graphite ingot_graphite 9 block_graphite 1",
                "parts/block_lanthanium ingot_lanthanium 9 block_lanthanium 1",
                "parts/block_polymer ingot_polymer 9 block_polymer 1",
                "parts/block_pu_mix ingot_pu_mix 9 block_pu_mix 1",
                "parts/block_ra226 ingot_ra226 9 block_ra226 1",
                "parts/block_rubber ingot_rubber 9 block_rubber 1",
                "parts/block_schrabidate ingot_schrabidate 9 block_schrabidate 1",
                "parts/block_schraranium ingot_schraranium 9 block_schraranium 1",
                "parts/block_semtex ingot_semtex 9 block_semtex 1",
                "parts/block_smore ingot_smore 9 block_smore 1",
                "parts/block_tantalium ingot_tantalium 9 block_tantalium 1",
                "parts/block_tcalloy ingot_tcalloy 9 block_tcalloy 1",
                "parts/block_waste_vitrified nuclear_waste_vitrified 9 block_waste_vitrified 1",
                "parts/block_zirconium ingot_zirconium 9 block_zirconium 1",
                "parts/fallout_from_block_fallout block_fallout 1 fallout 9",
                "parts/fragment_coltan_from_block_coltan block_coltan 1 fragment_coltan 9",
                "parts/ingot_actinium_from_block_actinium block_actinium 1 ingot_actinium 9",
                "parts/ingot_actinium_from_nuggets nugget_actinium 9 ingot_actinium 1",
                "parts/ingot_aluminium_from_block_aluminium block_aluminium 1 ingot_aluminium 9",
                "parts/ingot_am241_from_nuggets nugget_am241 9 ingot_am241 1",
                "parts/ingot_am242_from_nuggets nugget_am242 9 ingot_am242 1",
                "parts/ingot_americium_fuel_from_nuggets nugget_americium_fuel 9 ingot_americium_fuel 1",
                "parts/ingot_au198_from_nuggets nugget_au198 9 ingot_au198 1",
                "parts/ingot_bakelite_from_block_bakelite block_bakelite 1 ingot_bakelite 9",
                "parts/ingot_bismuth_from_block_bismuth block_bismuth 1 ingot_bismuth 9",
                "parts/ingot_bismuth_from_nuggets nugget_bismuth 9 ingot_bismuth 1",
                "parts/ingot_boron_from_block_boron block_boron 1 ingot_boron 9",
                "parts/ingot_c4_from_block_c4 block_c4 1 ingot_c4 9",
                "parts/ingot_cadmium_from_block_cadmium block_cadmium 1 ingot_cadmium 9",
                "parts/ingot_cdalloy_from_block_cdalloy block_cdalloy 1 ingot_cdalloy 9",
                "parts/ingot_co60_from_nuggets nugget_co60 9 ingot_co60 1",
                "parts/ingot_graphite_from_block_graphite block_graphite 1 ingot_graphite 9",
                "parts/ingot_lanthanium_from_block_lanthanium block_lanthanium 1 ingot_lanthanium 9",
                "parts/ingot_neptunium_fuel_from_nuggets nugget_neptunium_fuel 9 ingot_neptunium_fuel 1",
                "parts/ingot_pb209_from_nuggets nugget_pb209 9 ingot_pb209 1",
                "parts/ingot_polymer_from_block_polymer block_polymer 1 ingot_polymer 9",
                "parts/ingot_pu241_from_nuggets nugget_pu241 9 ingot_pu241 1",
                "parts/ingot_pu_mix_from_block_pu_mix block_pu_mix 1 ingot_pu_mix 9",
                "parts/ingot_ra226_from_block_ra226 block_ra226 1 ingot_ra226 9",
                "parts/ingot_ra226_from_nuggets nugget_ra226 9 ingot_ra226 1",
                "parts/ingot_rubber_from_block_rubber block_rubber 1 ingot_rubber 9",
                "parts/ingot_schrabidate_from_block_schrabidate block_schrabidate 1 ingot_schrabidate 9",
                "parts/ingot_schraranium_from_block_schraranium block_schraranium 1 ingot_schraranium 9",
                "parts/ingot_semtex_from_block_semtex block_semtex 1 ingot_semtex 9",
                "parts/ingot_silicon_from_nuggets nugget_silicon 9 ingot_silicon 1",
                "parts/ingot_smore_from_block_smore block_smore 1 ingot_smore 9",
                "parts/ingot_sr90_from_nuggets nugget_sr90 9 ingot_sr90 1",
                "parts/ingot_tantalium_from_block_tantalium block_tantalium 1 ingot_tantalium 9",
                "parts/ingot_tantalium_from_nuggets nugget_tantalium 9 ingot_tantalium 1",
                "parts/ingot_tcalloy_from_block_tcalloy block_tcalloy 1 ingot_tcalloy 9",
                "parts/ingot_zirconium_from_block_zirconium block_zirconium 1 ingot_zirconium 9",
                "parts/ingot_zirconium_from_nuggets nugget_zirconium 9 ingot_zirconium 1",
                "parts/nuclear_waste_vitrified_from_block_waste_vitrified block_waste_vitrified 1 nuclear_waste_vitrified 9",
                "parts/nuclear_waste_vitrified_from_nuggets nuclear_waste_vitrified_tiny 9 nuclear_waste_vitrified 1",
                "parts/nuclear_waste_vitrified_tiny_from_ingot nuclear_waste_vitrified 1 nuclear_waste_vitrified_tiny 9",
                "parts/nugget_actinium_from_ingot ingot_actinium 1 nugget_actinium 9",
                "parts/nugget_am241_from_ingot ingot_am241 1 nugget_am241 9",
                "parts/nugget_am242_from_ingot ingot_am242 1 nugget_am242 9",
                "parts/nugget_americium_fuel_from_ingot ingot_americium_fuel 1 nugget_americium_fuel 9",
                "parts/nugget_au198_from_ingot ingot_au198 1 nugget_au198 9",
                "parts/nugget_bismuth_from_ingot ingot_bismuth 1 nugget_bismuth 9",
                "parts/nugget_co60_from_ingot ingot_co60 1 nugget_co60 9",
                "parts/nugget_neptunium_fuel_from_ingot ingot_neptunium_fuel 1 nugget_neptunium_fuel 9",
                "parts/nugget_pb209_from_ingot ingot_pb209 1 nugget_pb209 9",
                "parts/nugget_pu241_from_ingot ingot_pu241 1 nugget_pu241 9",
                "parts/nugget_ra226_from_ingot ingot_ra226 1 nugget_ra226 9",
                "parts/nugget_silicon_from_ingot ingot_silicon 1 nugget_silicon 9",
                "parts/nugget_sr90_from_ingot ingot_sr90 1 nugget_sr90 9",
                "parts/nugget_tantalium_from_ingot ingot_tantalium 1 nugget_tantalium 9",
                "parts/nugget_zirconium_from_ingot ingot_zirconium 1 nugget_zirconium 9"
        };
        var level = helper.getLevel();
        var grid = powderFuelCraftingGrid(level);
        for (String row : defaults) {
            var fields = row.split(" ");
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(id(fields[0])).orElseThrow(() -> new AssertionError("Missing " + fields[0]));
            var input = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id(fields[1]));
            var output = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id(fields[3]));
            check(input != null && output != null, row + " registered ingredients/output");
            int inputCount = Integer.parseInt(fields[2]);
            grid.clearContent();
            for (int i = 0; i < inputCount; i++) grid.setItem(i, new ItemStack(input));
            check(recipe.matches(grid, level), row + " exact source pattern matches");
            var crafted = recipe.assemble(grid, level.registryAccess());
            check(crafted.is(output) && crafted.getCount() == Integer.parseInt(fields[4]), row + " exact output yield");
            grid.removeItemNoUpdate(0);
            check(!recipe.matches(grid, level), row + " rejects missing ingredient");
        }
        for (String[] pair : new String[][] {
                {"dust", "dust_tiny"}, {"powder_coal", "powder_coal_tiny"},
                {"powder_boron", "powder_boron_tiny"}, {"powder_sr90", "powder_sr90_tiny"},
                {"powder_xe135", "powder_xe135_tiny"}, {"powder_cs137", "powder_cs137_tiny"},
                {"powder_i131", "powder_i131_tiny"}, {"ingot_technetium", "nugget_technetium"},
                {"ingot_am_mix", "nugget_am_mix"}}) {
            var one = ModItems.legacyItem(pair[0]).get();
            var tiny = ModItems.legacyItem(pair[1]).get();
            var compact = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(id("parts/" + pair[0] + "_compact")).orElseThrow();
            var unpack = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(id("parts/" + pair[1] + "_unpack")).orElseThrow();
            grid.clearContent();
            for (int i = 0; i < 9; i++) grid.setItem(i, new ItemStack(tiny));
            check(compact.matches(grid, level), pair[0] + " nine parts compact");
            var whole = compact.assemble(grid, level.registryAccess());
            check(whole.is(one) && whole.getCount() == 1, "nine tiny -> one whole");
            grid.clearContent(); grid.setItem(4, whole);
            check(unpack.matches(grid, level), pair[0] + " unpacks from arbitrary slot");
            var result = unpack.assemble(grid, level.registryAccess());
            check(result.is(tiny) && result.getCount() == 9, "one whole -> nine tiny");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dineutroniumRecipeChain")
    public static void dineutroniumExposureUsesSchrabidateAndProcessesEightIngots(GameTestHelper helper) {
        var level = helper.getLevel();
        var particle = new ItemStack(ModItems.legacyItem("particle_sparkticle").get());
        var schrabidate = new ItemStack(ModItems.legacyItem("ingot_schrabidate").get(), 8);
        var recipe = com.hbm.ntm.recipe.ExposureChamberRecipeRuntime.find(level, particle, schrabidate);
        check(recipe != null && recipe.output().is(ModItems.legacyItem("ingot_dineutronium").get()),
                "legacy SBD (Schrabidate) plus sparkticle produces DNT");
        check(com.hbm.ntm.recipe.ExposureChamberRecipeRuntime.find(level, particle,
                new ItemStack(ModItems.legacyItem("ingot_schrabidium").get())) == null,
                "incorrect Schrabidium substitution rejected");
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, ModBlocks.MACHINE_EXPOSURE_CHAMBER.get().defaultBlockState());
        var chamber = (com.hbm.ntm.blockentity.ExposureChamberBlockEntity) level.getBlockEntity(pos);
        check(chamber != null, "real exposure chamber block entity");
        chamber.getItems().setStackInSlot(com.hbm.ntm.blockentity.ExposureChamberBlockEntity.SLOT_PARTICLE, particle);
        chamber.getItems().setStackInSlot(com.hbm.ntm.blockentity.ExposureChamberBlockEntity.SLOT_INGREDIENT, schrabidate);
        for (int i = 0; i < 8 * com.hbm.ntm.blockentity.ExposureChamberBlockEntity.PROCESS_TIME_BASE; i++) {
            chamber.getEnergyStorage().setPower(com.hbm.ntm.blockentity.ExposureChamberBlockEntity.MAX_POWER);
            com.hbm.ntm.blockentity.ExposureChamberBlockEntity.serverTick(level, pos, chamber.getBlockState(), chamber);
        }
        var output = chamber.getItems().getStackInSlot(com.hbm.ntm.blockentity.ExposureChamberBlockEntity.SLOT_OUTPUT);
        check(output.is(ModItems.legacyItem("ingot_dineutronium").get()) && output.getCount() == 8,
                "one particle processes eight Schrabidate ingots into eight DNT ingots");
        check(chamber.getItems().getStackInSlot(com.hbm.ntm.blockentity.ExposureChamberBlockEntity.SLOT_INGREDIENT).isEmpty()
                && chamber.getSavedParticles() == 0, "eight inputs and all eight particle charges consumed");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dineutroniumRecipeChain")
    public static void missingMaterialShreddingDefaultsRestoreDineutroniumAndOtherPowders(GameTestHelper helper) {
        String[] cases = {
                "ingot_ra226 powder_ra226 1", "block_ra226 powder_ra226 9",
                "ingot_actinium powder_actinium 1", "block_actinium powder_actinium 9",
                "ingot_red_copper powder_red_copper 1", "block_red_copper powder_red_copper 9",
                "ingot_aluminium powder_aluminium 1", "block_aluminium powder_aluminium 9",
                "ingot_tcalloy powder_tcalloy 1", "block_tcalloy powder_tcalloy 9",
                "block_niobium powder_niobium 9", "block_boron powder_boron 9",
                "ingot_magnetized_tungsten powder_magnetized_tungsten 1",
                "block_magnetized_tungsten powder_magnetized_tungsten 9",
                "ingot_desh powder_desh 1", "block_desh powder_desh 9",
                "ingot_euphemium powder_euphemium 1", "block_euphemium powder_euphemium 9",
                "ingot_dineutronium powder_dineutronium 1", "block_dineutronium powder_dineutronium 9",
                "ore_depth_borax powder_borax 2", "block_red_phosphorus powder_fire 4",
                "ingot_australium powder_australium 1", "block_australium powder_australium 9",
                "ore_australium powder_australium 2", "ingot_lanthanium powder_lanthanium 1",
                "block_lanthanium powder_lanthanium 9", "ingot_zirconium powder_zirconium 1",
                "block_zirconium powder_zirconium 9", "ore_depth_zirconium powder_zirconium 2",
                "ore_depth_nether_neodymium powder_neodymium 2"
        };
        var level = helper.getLevel();
        for (String row : cases) {
            var fields = row.split(" ");
            var input = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id(fields[0]));
            var expected = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id(fields[1]));
            check(input != null && expected != null, row + " real item registrations");
            var recipe = com.hbm.ntm.recipe.ItemProcessingRecipeRuntime.find(level,
                    com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.SHREDDER, new ItemStack(input));
            check(recipe != null, row + " real shredder runtime recipe");
            var output = recipe.getResultItem(level.registryAccess());
            check(output.is(expected) && output.getCount() == Integer.parseInt(fields[2]), row + " source yield");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dineutroniumRecipeChain")
    public static void additionalRecipeChainsCraftTritiumCellsAndPreserveRodRemainders(GameTestHelper helper) {
        var level = helper.getLevel();
        String[] rods = {"rod_tritium", "rod_dual_tritium", "rod_quad_tritium"};
        String[] empties = {"rod_empty", "rod_dual_empty", "rod_quad_empty"};
        int[] counts = {1, 2, 4};
        var grid = powderFuelCraftingGrid(level);
        for (int i = 0; i < rods.length; i++) {
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(id("parts/cell_tritium_from_" + rods[i])).orElseThrow();
            grid.clearContent();
            grid.setItem(0, new ItemStack(ModItems.legacyItem(rods[i]).get()));
            for (int j = 1; j <= counts[i]; j++) grid.setItem(j, new ItemStack(ModItems.legacyItem("cell_empty").get()));
            check(recipe.matches(grid, level), rods[i] + " matches");
            var result = recipe.assemble(grid, level.registryAccess());
            check(result.is(ModItems.legacyItem("cell_tritium").get()) && result.getCount() == counts[i], "tritium cell yield");
            check(recipe.getRemainingItems(grid).get(0).is(ModItems.legacyItem(empties[i]).get()), "empty rod returned");
            grid.removeItemNoUpdate(counts[i]);
            check(!recipe.matches(grid, level), "missing empty cell rejected");
        }
        var layer = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id("fallout_layer"));
        check(layer instanceof BlockItem && ((BlockItem) layer).getBlock() == ModBlocks.FALLOUT.get(),
                "fallout layer has a distinct placeable item, dust ID preserved");
        var falloutRecipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                .byKey(id("parts/fallout_layers")).orElseThrow();
        grid.clearContent();
        grid.setItem(0, new ItemStack(ModItems.legacyItem("fallout").get()));
        grid.setItem(1, new ItemStack(ModItems.legacyItem("fallout").get()));
        check(falloutRecipe.matches(grid, level), "fallout layer source pattern");
        var result = falloutRecipe.assemble(grid, level.registryAccess());
        check(result.is(layer) && result.getCount() == 2, "two dust craft two placeable fallout layers");
        var assembly = level.getRecipeManager().byKey(id("parts/assembly_nuke")).orElseThrow();
        check(assembly.getResultItem(level.registryAccess()).is(ModItems.legacyItem("assembly_nuke").get()),
                "ordinary nuclear ammunition assembly recipe restored");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastFullSourceAudit")
    public static void allRegisteredBlastPropertiesMatchLegacySource(GameTestHelper helper) {
        List<String> missing = new ArrayList<>(), mismatches = new ArrayList<>(); int registered = 0;
        for (String row : LegacyBlastSourceFixtures.ROWS.split(" ")) {
            String[] cells = row.split(":");
            var id = new ResourceLocation(HbmNtm.MOD_ID, cells[0]);
            if (!net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id)) { missing.add(cells[0]); continue; }
            registered++; float expected = Float.parseFloat(cells[1]); float actual = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id).getExplosionResistance();
            if (Float.compare(actual, expected) != 0 && (!Float.isFinite(actual) || !Float.isFinite(expected)
                    || Math.abs(actual - expected) > Math.max(0.00001F, Math.abs(expected) * 0.000001F)))
                mismatches.add(cells[0] + ":" + actual + ":" + expected);
        }
        HbmNtm.LOGGER.info("BLAST_SOURCE_AUDIT_REGISTERED={} ABSENT={} MISMATCHES={}", registered, missing, mismatches);
        Set<String> covered = new HashSet<>();
        for (String row : LegacyBlastSourceFixtures.ROWS.split(" ")) covered.add(row.split(":")[0]);
        HbmNtm.LOGGER.info("BLAST_SOURCE_UNCOVERED={}", ModBlocks.BLOCKS.getEntries().stream()
                .filter(entry -> !covered.contains(entry.getId().getPath()))
                .map(entry -> entry.getId().getPath() + ":" + entry.get().getExplosionResistance() + ":" + entry.get().getClass().getSimpleName()).toList());
        check(mismatches.isEmpty(), "source blast registry mismatch count=" + mismatches.size()); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "decorationWaterAndBlast")
    public static void decorativeWaterloggingUsesNativePlacementBucketsAndSavedStates(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 5, 4));
        var player = helper.makeMockSurvivalPlayer(); player.setPos(Vec3.atCenterOf(pos).add(0, 0, 3));
        var wet = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
        List<String> checked = new ArrayList<>();
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (!(block instanceof com.hbm.ntm.block.WaterloggedDecorativeBlock)
                    && !(block instanceof com.hbm.ntm.block.WaterloggedDecorativeEntityBlock)
                    && !(block instanceof com.hbm.ntm.block.LegacyMetalFenceBlock)) continue;
            var container = (SimpleWaterloggedBlock) block;
            if (block instanceof com.hbm.ntm.block.LegacyDirectionalShapeBlock directional
                    && directional.kind() == com.hbm.ntm.block.LegacyDirectionalShapeBlock.Kind.FLOODLIGHT
                    || block instanceof com.hbm.ntm.block.TrinketBlock trinket && trinket.kind() == com.hbm.ntm.block.TrinketVariant.Kind.PLUSHIE) {
                check(!container.canPlaceLiquid(level, pos, block.defaultBlockState(), net.minecraft.world.level.material.Fluids.WATER), "full floodlight excludes bucket storage");
                continue;
            }
            checked.add(entry.getId().getPath());
            check(!block.defaultBlockState().getValue(wet), "dry default: " + entry.getId());
            level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (boolean flowing : List.of(false, true)) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, flowing ? 3 : 0), Block.UPDATE_CLIENTS);
                var stack = new ItemStack(block.asItem() == Items.AIR ? Items.STONE : block.asItem());
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false));
                check(context.getClickedPos().equals(pos), "native water replacement target");
                var state = block.getStateForPlacement(context);
                if (flowing) {
                    check(state != null && !state.getValue(wet), "flowing water follows native source-only placement: " + entry.getId());
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    continue;
                }
                check(state != null && state.getValue(wet) && state.getFluidState().isSource(), "source and flowing placement retain water: " + entry.getId());
                if (!flowing && stack.getItem() instanceof BlockItem item && item.getBlock() == block) {
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                    check(item.place(context).consumesAction() && level.getBlockState(pos).is(block)
                            && level.getBlockState(pos).getValue(wet), "actual BlockItem placement retains source: " + entry.getId());
                }
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                check(net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state)) == state,
                        "state disk roundtrip retains orientation and water: " + entry.getId());
                state.updateShape(Direction.EAST, Blocks.AIR.defaultBlockState(), level, pos, pos.east());
                check(level.getFluidTicks().hasScheduledTick(pos, net.minecraft.world.level.material.Fluids.WATER), "native fluid tick: " + entry.getId());
                check(container.pickupBlock(level, pos, state).is(Items.WATER_BUCKET), "bucket extracts source: " + entry.getId());
                var dry = level.getBlockState(pos);
                check((dry.is(block) || dry.getBlock() instanceof com.hbm.ntm.block.LegacySpotlightBlock
                        && block instanceof com.hbm.ntm.block.LegacySpotlightBlock) && !dry.getValue(wet), "drain keeps decoration (native redstone may switch spotlight identity): " + entry.getId());
                container = (SimpleWaterloggedBlock) dry.getBlock();
                check(!container.canPlaceLiquid(level, pos, dry, net.minecraft.world.level.material.Fluids.LAVA), "reject lava storage");
                check(container.canPlaceLiquid(level, pos, dry, net.minecraft.world.level.material.Fluids.WATER)
                        && container.placeLiquid(level, pos, dry, net.minecraft.world.level.material.Fluids.WATER.getSource(false)), "bucket refills: " + entry.getId());
                check(level.getBlockState(pos).getValue(wet), "refill persists: " + entry.getId());
                check(!com.hbm.ntm.explosion.LegacyExplosionFluidCleanup.isLegacyLiquidBlock(level.getBlockState(pos)), "waterlogged solid is not legacy liquid cleanup target");
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        level.removeBlock(pos.above(), false);
        check(checked.size() > 20, "all registered decorative carriers covered");
        HbmNtm.LOGGER.info("DECORATION_WATERLOGGING_BLOCKS={} IDS={}", checked.size(), checked); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "decorationWaterAndBlast")
    public static void wetChainSupportLossAndSpotlightSwitchPreserveWater(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 5, 4));
        var wet = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
        var chain = ModBlocks.legacyBlock("chain").get();
        level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        var state = chain.defaultBlockState().setValue(wet, true);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS); level.removeBlock(pos.above(), false);
        var result = state.updateShape(Direction.UP, Blocks.AIR.defaultBlockState(), level, pos, pos.above());
        check(result.is(Blocks.WATER) && result.getFluidState().isSource(), "unsupported wet chain leaves its water");
        var copy = com.hbm.ntm.block.LegacySpotlightBlock.class.getDeclaredMethod("copyDirectionalState", BlockState.class, BlockState.class);
        copy.setAccessible(true);
        for (String kind : List.of("incandescent", "fluoro", "halogen")) {
            var on = ModBlocks.legacyBlock("spotlight_" + kind).get().defaultBlockState().setValue(wet, true)
                    .setValue(com.hbm.ntm.block.LegacyDirectionalShapeBlock.FACE, Direction.EAST);
            var off = ModBlocks.legacyBlock("spotlight_" + kind + "_off").get().defaultBlockState();
            check(((BlockState) copy.invoke(null, on, off)).getValue(wet), "redstone block replacement retains water: " + kind);
        }
        level.removeBlock(pos, false); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "decorationWaterAndBlast")
    public static void blastTooltipsFollowSelectedSlabMaterialAndStateTag(GameTestHelper helper) {
        var block = ModBlocks.legacyBlock("concrete_slab").get();
        ItemStack stack = new ItemStack(block.asItem());
        stack.getOrCreateTagElement("BlockStateTag").putString("variant", "3");
        check(com.hbm.ntm.util.BlockBlastInformation.resistance(stack) == 300F, "tooltip reads selected ducrete material");
        stack.getOrCreateTagElement("BlockStateTag").putString("variant", "invalid");
        check(com.hbm.ntm.util.BlockBlastInformation.resistance(stack) == 84F, "invalid state NBT preserves selected default");
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        com.hbm.ntm.util.BlockBlastInformation.appendTooltip(stack, lines);
        check(lines.size() == 1 && lines.get(0).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents content
                && content.getKey().equals(com.hbm.ntm.util.BlockBlastInformation.TOOLTIP_KEY), "single translated resistance line");
        com.hbm.ntm.util.BlockBlastInformation.appendTooltip(new ItemStack(Items.STICK), lines);
        check(lines.size() == 1, "non-block items untouched");
        check(com.hbm.ntm.util.BlockBlastInformation.format(0F).equals("0")
                && com.hbm.ntm.util.BlockBlastInformation.format(Float.POSITIVE_INFINITY).equals("∞"), "zero and infinite formatting");
        int checked = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            var blockItem = entry.get().asItem();
            if (!(blockItem instanceof BlockItem)) continue;
            var item = new ItemStack(blockItem);
            if (blockItem instanceof com.hbm.ntm.item.LegacyStateBlockItem legacy) {
                for (int variant = 0; variant < legacy.getVariants(); variant++) {
                    item = com.hbm.ntm.item.LegacyStateBlockItem.createStack(legacy, variant);
                    check(Float.compare(com.hbm.ntm.util.BlockBlastInformation.resistance(item),
                            legacy.stateForStack(item).getExplosionResistance(levelForBlastTooltip(), BlockPos.ZERO, null)) == 0,
                            "all selected item materials use actual resistance: " + entry.getId());
                    checked++;
                }
            } else { com.hbm.ntm.util.BlockBlastInformation.resistance(item); checked++; }
        }
        HbmNtm.LOGGER.info("BLAST_TOOLTIP_VARIANTS_CHECKED={}", checked);
        helper.succeed();
    }

    private static net.minecraft.world.level.BlockGetter levelForBlastTooltip() { return net.minecraft.world.level.EmptyBlockGetter.INSTANCE; }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "decorationWaterAndBlast")
    public static void wetSlabMergeClearsWaterAndIndependentDoublePlacementStaysFull(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 9, 4)); var player = helper.makeMockSurvivalPlayer();
        var wet = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
        var type = net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE;
        for (String family : List.of("concrete", "concrete_brick", "brick", "stones")) {
            var single = ModBlocks.legacyBlock(family + "_slab").get(); var full = ModBlocks.legacyBlock(family + "_double_slab").get();
            var item = new ItemStack(single.asItem()); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item);
            level.setBlock(pos, single.defaultBlockState().setValue(wet, true), Block.UPDATE_CLIENTS);
            var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    item, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            var merged = single.getStateForPlacement(context);
            check(merged.getValue(type) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE && !merged.getValue(wet), "merge matches native full slab water behavior: " + family);
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            var placed = full.getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    item, new BlockHitResult(Vec3.atCenterOf(pos), Direction.DOWN, pos, false)));
            check(placed.getValue(type) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE && !placed.getValue(wet), "independent full slab does not turn into wet half: " + family);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "decorationWaterAndBlast")
    public static void nukeResistanceKeepsRawSlabsLiquidAndMasqueradeContracts(GameTestHelper helper) throws Exception {
        var parallel = com.hbm.ntm.explosion.ExplosionNukeRayParallelized.class.getDeclaredMethod("readNukeResistance", BlockState.class);
        var generic = com.hbm.ntm.explosion.ExplosionNukeGeneric.class.getDeclaredMethod("explosionResistance", BlockState.class);
        parallel.setAccessible(true); generic.setAccessible(true);
        for (String name : List.of("concrete_slab", "concrete_double_slab", "concrete_brick_slab", "concrete_brick_double_slab", "brick_slab", "brick_double_slab", "stones_slab", "stones_double_slab")) {
            for (var state : ModBlocks.legacyBlock(name).get().getStateDefinition().getPossibleStates()) {
                check(com.hbm.ntm.explosion.ExplosionNukeRayBatched.masqueradeResistance(state) == 0F
                        && (float) parallel.invoke(null, state) == 0F && (float) generic.invoke(null, state) == 0F, "nuke raw getter remains independent of slab material and water: " + state);
            }
        }
        for (Block block : List.of(Blocks.SANDSTONE, Blocks.OBSIDIAN)) {
            float expected = Blocks.STONE.getExplosionResistance() * (block == Blocks.OBSIDIAN ? 3 : 1);
            check(com.hbm.ntm.explosion.ExplosionNukeRayBatched.masqueradeResistance(block.defaultBlockState()) == expected
                    && (float) parallel.invoke(null, block.defaultBlockState()) == expected, "source masquerade: " + block);
        }
        check((float) parallel.invoke(null, Blocks.WATER.defaultBlockState()) == 0.1F
                && (float) generic.invoke(null, Blocks.WATER.defaultBlockState()) == 500F, "distinct source liquid contracts");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastDummyOwnership")
    public static void sharedDummyBlastSourcesSurviveDiskAndKeepDistinctParallelPaletteValues(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(200, 80, 200));
        var coreA = new BlockPos((anchor.getX() & ~15) + 3, (anchor.getY() & ~15) + 4, (anchor.getZ() & ~15) + 4);
        var coreB = coreA.east(5); var posA = coreA.east(); var posB = coreB.east();
        level.getChunkAt(coreA);
        level.setBlock(coreA, ModBlocks.REACTOR_RESEARCH.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(coreB, ModBlocks.legacyBlock("machine_mining_laser").get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var state = ModBlocks.DUMMY_BLOCK.get().defaultBlockState();
        level.setBlock(posA, state, Block.UPDATE_CLIENTS); level.setBlock(posB, state, Block.UPDATE_CLIENTS);
        var dummyA = (MultiblockDummyBlockEntity) level.getBlockEntity(posA);
        var dummyB = (MultiblockDummyBlockEntity) level.getBlockEntity(posB);
        dummyA.setCorePos(coreA); dummyB.setCorePos(coreB);
        check(com.hbm.ntm.util.HbmBlockStateUtil.rawExplosionResistance(state, level, posA) == 6F
                && state.getExplosionResistance(level, posA, null) == 6F, "research shell keeps old same-block resistance6");
        check(com.hbm.ntm.explosion.ExplosionNukeRayBatched.masqueradeResistance(state, level, posB) == 60F
                && state.getExplosionResistance(level, posB, null) == 60F, "forcefield shell keeps source60 despite identical dummy state");
        var independent = ModBlocks.DUMMY_PLATE_COMPACT_LAUNCHER.get().defaultBlockState();
        check(independent.getExplosionResistance(level, posB, null) == 6F, "independent old plate keeps own resistance even over another machine's BE");
        var disk = dummyB.saveWithoutMetadata();
        var restored = new MultiblockDummyBlockEntity(posB, state); restored.load(disk);
        check(restored.resistanceSourceBlock() == ModBlocks.legacyBlock("machine_mining_laser").get(), "source identity survives disk without querying a level/core");
        var far = coreA.offset(1000000, 0, 1000000);
        check(!level.hasChunkAt(far), "remote core chunk starts absent");
        dummyB.setCorePos(far);
        check(dummyB.resistanceSourceBlock() == null && !level.hasChunkAt(far), "reconfigured unknown owner cannot retain previous material or load remote chunk");
        dummyB.setCorePos(coreB);
        var blast = new com.hbm.ntm.explosion.ExplosionNukeRayParallelized(level, coreA.getX(), coreA.getY(), coreA.getZ(), 2, 1, 2);
        var key = com.hbm.ntm.world.SubChunkKey.ofBlock(coreA);
        var cache = blast.getClass().getDeclaredMethod("cacheSection", com.hbm.ntm.world.SubChunkKey.class); cache.setAccessible(true);
        cache.invoke(blast, key);
        var snapshotsField = blast.getClass().getDeclaredField("snapshots"); snapshotsField.setAccessible(true);
        Object snapshot = ((java.util.Map<?, ?>) snapshotsField.get(blast)).get(key.sectionLong());
        var dataField = snapshot.getClass().getDeclaredField("data"); dataField.setAccessible(true);
        var resistanceField = snapshot.getClass().getDeclaredField("resistances"); resistanceField.setAccessible(true);
        short[] data = (short[]) dataField.get(snapshot); float[] resistance = (float[]) resistanceField.get(snapshot);
        int indexA = ((posA.getY() & 15) << 8) | ((posA.getZ() & 15) << 4) | (posA.getX() & 15);
        int indexB = ((posB.getY() & 15) << 8) | ((posB.getZ() & 15) << 4) | (posB.getX() & 15);
        check(resistance[data[indexA]] == 6F && resistance[data[indexB]] == 60F, "actual immutable MK5 snapshot keeps per-position sources apart");
        blast.cancel();
        level.removeBlock(posA, false); level.removeBlock(posB, false); level.removeBlock(coreA, false); level.removeBlock(coreB, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastRawConsumers")
    public static void mudAndCoriumUseRawSlabsAndKeepWaterloggedSolidsDistinctFromLiquids(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 8, 4));
        var slab = ModBlocks.legacyBlock("concrete_slab").get().defaultBlockState()
                .setValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT, 3);
        check(slab.getExplosionResistance(level, pos, null) == 300F, "coordinate material control");
        var erode = com.hbm.ntm.block.LegacyReactiveLiquidBlock.class.getDeclaredMethod("erodeNeighbor", net.minecraft.world.level.Level.class, BlockPos.class, net.minecraft.util.RandomSource.class);
        erode.setAccessible(true); level.setBlock(pos, slab, Block.UPDATE_CLIENTS);
        erode.invoke(ModBlocks.MUD_BLOCK.get(), level, pos, net.minecraft.util.RandomSource.create(1));
        check(level.getBlockState(pos).isAir(), "actual mud erosion uses old raw0 rather than coordinate300");
        var corium = (com.hbm.ntm.block.LegacyCoriumFiniteBlock) ModBlocks.CORIUM_BLOCK.get();
        for (boolean wet : List.of(false, true)) {
            var state = slab.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, wet);
            check(corium.canDisplace(level, pos, state) && corium.displaceIfPossible(level, pos, state), "raw0 slab displacement is deterministic; water storage does not turn a solid into liquid");
        }
        check(corium.canDisplace(level, pos, Blocks.WATER.defaultBlockState())
                && !corium.displaceIfPossible(level, pos, Blocks.WATER.defaultBlockState()), "source actual-liquid displacement split remains");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShieldingDerived")
    public static void shieldingSlabsAndStairsKeepSourceRawAndMaterialContracts(GameTestHelper helper) {
        String[] slabNames = {"concrete_slab", "concrete_double_slab", "concrete_brick_slab", "concrete_brick_double_slab",
                "brick_slab", "brick_double_slab", "stones_slab", "stones_double_slab"};
        float[][] materials = {{84,84,90,300,300,72}, {84,84,90,300,300,72}, {96,96,36,27,450}, {96,96,36,27,450},
                {60,180,72,12,240,600,21}, {60,180,72,12,240,600,21}, {9,9}, {9,9}};
        int slabStates = 0, stairStates = 0;
        for (int family = 0; family < slabNames.length; family++) {
            var block = ModBlocks.legacyBlock(slabNames[family]).get();
            check(block.getExplosionResistance() == 0F, "source no-coordinate slab getter is zero: " + slabNames[family]);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                int variant = state.getValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT) % materials[family].length;
                float actual = state.getExplosionResistance(helper.getLevel(), helper.absolutePos(new BlockPos(3, 4, 3)), null);
                check(actual == materials[family][variant], "source coordinate getter follows slab material independent of half/double/water: " + state);
                slabStates++;
            }
        }
        String[] stairs = ("concrete_smooth_stairs:84 concrete_stairs:84 concrete_asbestos_stairs:90 ducrete_smooth_stairs:300 ducrete_stairs:300 "
                + "brick_concrete_stairs:96 brick_concrete_mossy_stairs:96 brick_concrete_cracked_stairs:36 brick_concrete_broken_stairs:27 "
                + "brick_ducrete_stairs:450 reinforced_stone_stairs:60 reinforced_brick_stairs:180 brick_obsidian_stairs:72 brick_light_stairs:12 "
                + "brick_compound_stairs:240 brick_asbestos_stairs:600 brick_fire_stairs:21 asphalt_stairs:72 lightstone_tile_stairs:9 lightstone_bricks_stairs:9").split(" ");
        for (var row : stairs) {
            var cells = row.split(":"); var block = ModBlocks.legacyBlock(cells[0]).get(); float expected = Float.parseFloat(cells[1]);
            check(block.getExplosionResistance() == expected, "source raw stair getter follows model block: " + cells[0]);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                check(state.getExplosionResistance(helper.getLevel(), helper.absolutePos(new BlockPos(3, 4, 3)), null) == expected,
                        "stair facing/half/shape/water does not replace source model resistance: " + state);
                stairStates++;
            }
        }
        HbmNtm.LOGGER.info("SHIELDING_DERIVED_SLAB_BLOCKS={} SLAB_STATES={} STAIR_BLOCKS={} STAIR_STATES={}", slabNames.length, slabStates, stairs.length, stairStates);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShieldingMechanisms")
    public static void prismShieldingUsesCappedMaterialsAndDirectionalSlices(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(0, 0, 0)));
        int sectionIndex = 1; var section = level.getChunk(pos.x, pos.z).getSection(sectionIndex);
        var saved = new BlockState[4096]; int cell = 0;
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) saved[cell++] = section.getBlockState(x, y, z);
        var runtime = Class.forName("com.hbm.ntm.radiation.PrismChunkRadiationHandler");
        var type = Class.forName("com.hbm.ntm.radiation.PrismChunkRadiationHandler$SubChunk");
        var ctor = type.getDeclaredConstructor(); ctor.setAccessible(true);
        var rebuild = type.getDeclaredMethod("rebuild", ServerLevel.class, net.minecraft.world.level.ChunkPos.class, int.class); rebuild.setAccessible(true);
        var resistance = type.getDeclaredMethod("getResistanceValue", Direction.class); resistance.setAccessible(true);
        var spread = runtime.getDeclaredMethod("spreadRadiationTo", type, type, float.class, Direction.class); spread.setAccessible(true);
        BlockState slab = ModBlocks.CONCRETE_SLAB.get().defaultBlockState();
        List<BlockState> materials = List.of(Blocks.STONE.defaultBlockState(), ModBlocks.legacyBlock("block_lead").get().defaultBlockState(),
                ModBlocks.CONCRETE.get().defaultBlockState(), ModBlocks.legacyBlock("cmb_brick_reinforced").get().defaultBlockState(),
                slab, slab.setValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT, 3));
        float[] capped = {6F, 30F, 84F, 100F, 84F, 100F};
        try {
            for (int material = 0; material < materials.size(); material++) {
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) section.setBlockState(x, y, z, materials.get(material));
                Object source = ctor.newInstance(); rebuild.invoke(source, level, pos, sectionIndex);
                for (String axis : List.of("xResist", "yResist", "zResist")) {
                    var field = type.getDeclaredField(axis); field.setAccessible(true);
                    for (float slice : (float[]) field.get(source)) check(slice == 256F * capped[material], "source PRISM slice sum and100cap: " + materials.get(material));
                }
                for (Direction direction : Direction.values()) {
                    float weighted = 2048F * capped[material];
                    check((float) resistance.invoke(source, direction) == weighted, "six source weighted directions retain their slice sum");
                    float moved = (float) spread.invoke(null, source, ctor.newInstance(), 1000F, direction);
                    float expected = (float) (1000D * Math.exp(-weighted / 10000D));
                    check(Math.abs(moved - expected) < 0.00001F, "actual shared PRISM transmission uses exponential attenuation");
                }
            }
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
                section.setBlockState(x, y, z, x == 15 ? materials.get(1) : Blocks.AIR.defaultBlockState());
            Object wall = ctor.newInstance(); rebuild.invoke(wall, level, pos, sectionIndex);
            check((float) resistance.invoke(wall, Direction.WEST) == 7680F && (float) resistance.invoke(wall, Direction.EAST) == 0F,
                    "edge wall retains the source opposing direction and zero-weight boundary");
        } finally {
            cell = 0; for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) section.setBlockState(x, y, z, saved[cell++]);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShieldingMechanisms")
    public static void deconClearsContactAndDoseOnlyInsideItsLegacyArea(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var inside = EntityType.PIG.create(level); var outside = EntityType.PIG.create(level);
        inside.setPos(pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D);
        outside.setPos(pos.getX() + 2.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D);
        for (var entity : List.of(inside, outside)) {
            level.addFreshEntity(entity); com.hbm.ntm.radiation.RadiationData.setRadiation(entity, 100F);
            entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.RADIATION.get(), 12000, 0));
            com.hbm.ntm.radiation.RadiationData.addContamination(entity, 5F, 200, 200, false);
        }
        try {
            var state = ModBlocks.DECON.get().defaultBlockState();
            DeconBlockEntity.tick(level, pos, state, new DeconBlockEntity(pos, state));
            check(com.hbm.ntm.radiation.RadiationData.getRadiation(inside) == 99.5F && !inside.hasEffect(ModEffects.RADIATION.get())
                    && com.hbm.ntm.radiation.RadiationData.getContaminationCount(inside) == 0, "source decon removes0.5per tick, potion and contact contamination");
            check(com.hbm.ntm.radiation.RadiationData.getRadiation(outside) == 100F && outside.hasEffect(ModEffects.RADIATION.get())
                    && com.hbm.ntm.radiation.RadiationData.getContaminationCount(outside) == 1, "outside entity keeps every source effect");
        } finally { inside.discard(); outside.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShieldingMechanisms")
    public static void simpleRadiationRetainsWallIndependentDiffusion(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var chunk = new net.minecraft.world.level.ChunkPos(pos);
        for (BlockState wall : List.of(Blocks.AIR.defaultBlockState(), ModBlocks.legacyBlock("block_lead").get().defaultBlockState(),
                ModBlocks.legacyBlock("cmb_brick_reinforced").get().defaultBlockState())) {
            level.setBlock(pos, wall, Block.UPDATE_NONE);
            var data = new com.hbm.ntm.radiation.RadiationSavedData(); data.set(chunk, 1000F);
            data.updateDiffusion(level, Float.MAX_VALUE);
            check(Math.abs(data.get(chunk) - 593.95F) < 0.001F && data.get(new net.minecraft.world.level.ChunkPos(chunk.x + 1, chunk.z)) == 75F,
                    "source Simple diffusion does not acquire PRISM wall shielding: " + wall);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShielding")
    public static void shieldingMaterialsRetainLegacyEffectiveResistanceAcrossAllStates(GameTestHelper helper) {
        String[] rows = ("block_lead:30 block_desh:180 block_steel:30 block_tungsten:12 block_beryllium:12 block_boron:6 block_graphite:6 "
                + "reinforced_stone:60 reinforced_brick:180 reinforced_light:48 reinforced_sand:24 reinforced_ducrete:600 "
                + "concrete_smooth:84 concrete:84 concrete_asbestos:90 concrete_rebar:144 concrete_super:600 concrete_super_broken:12 "
                + "concrete_pillar:108 concrete_colored:84 concrete_colored_ext:84 ducrete_smooth:300 ducrete:300 "
                + "brick_concrete:96 brick_concrete_mossy:96 brick_concrete_cracked:36 brick_concrete_broken:27 brick_concrete_marked:96 "
                + "brick_ducrete:450 brick_obsidian:72 brick_light:12 brick_compound:240 brick_asbestos:600 brick_fire:21 cmb_brick:3000 cmb_brick_reinforced:30000 "
                + "glass_lead:0.3 glass_boron:0.3 glass_uranium:0.3 glass_trinitite:0.3 glass_polonium:0.3 glass_polarized:0.3 glass_ash:3 glass_quartz:24 "
                + "reinforced_glass:15 reinforced_glass_pane:15 reinforced_laminate:180 door_metal:3 door_office:6 door_bunker:60 door_red:60 "
                + "vault_door:600 blast_door:600 dummy_block_blast:6000 fire_door:600 transition_seal:600 sliding_blast_door:450 "
                + "large_vehicle_door:600 water_door:30 qe_containment:600 qe_sliding_door:600 round_airlock_door:600 secure_access_door:1200 "
                + "sliding_seal_door:600 silo_hatch:60 silo_hatch_large:60 cargo_door:30 machine_forcefield:60 "
                + "seal_frame:60 seal_controller:60 seal_hatch:Infinity reinforced_laminate_pane:180 reinforced_lamp_off:48 reinforced_lamp_on:48 "
                + "deco_lead:6 sandbags:18 rad_absorber:6 decon:6 asphalt:72 lightstone:9").split(" ");
        List<String> mismatches = new ArrayList<>(); int states = 0;
        for (String row : rows) {
            String[] cells = row.split(":"); Block block = ModBlocks.legacyBlock(cells[0]).get(); float expected = Float.parseFloat(cells[1]);
            float raw = block.getExplosionResistance();
            if (Float.compare(raw, expected) != 0) mismatches.add(cells[0] + "=" + raw + " expected=" + expected);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                float actual = state.getExplosionResistance(helper.getLevel(), helper.absolutePos(new BlockPos(2, 3, 2)), null);
                if (Float.compare(actual, expected) != 0) mismatches.add(state + "=" + actual + " expected=" + expected);
                states++;
            }
        }
        HbmNtm.LOGGER.info("SHIELDING_MATERIALS={} STATES={} MISMATCHES={}", rows.length, states, mismatches);
        check(mismatches.isEmpty(), "source effective shielding resistance mismatches: " + mismatches); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShielding")
    public static void absorberRetainsRandomAndScheduledTickRatesForEveryTier(GameTestHelper helper) {
        var previous = com.hbm.handler.radiation.ChunkRadiationManager.proxy; List<Float> absorbed = new ArrayList<>();
        var pos = helper.absolutePos(new BlockPos(3, 3, 3)); var block = ModBlocks.RAD_ABSORBER.get();
        com.hbm.handler.radiation.ChunkRadiationManager.proxy = new com.hbm.handler.radiation.ChunkRadiationHandlerSimple() {
            @Override public void decrementRad(net.minecraft.world.level.Level level, int x, int y, int z, float rad) {
                check(new BlockPos(x, y, z).equals(pos), "absorber acts on its own coordinate"); absorbed.add(rad);
            }
        };
        try {
            float[] rates = {2.5F, 10F, 100F, 10000F};
            for (int tier = 0; tier < rates.length; tier++) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyRadAbsorberBlock.TIER, tier);
                check(state.isRandomlyTicking(), "legacy absorber participates in random ticks tier=" + tier);
                absorbed.clear(); block.tick(state, helper.getLevel(), pos, helper.getLevel().random);
                block.randomTick(state, helper.getLevel(), pos, helper.getLevel().random);
                check(absorbed.equals(List.of(rates[tier], rates[tier])), "both source update routes use the tier rate");
            }
        } finally { com.hbm.handler.radiation.ChunkRadiationManager.proxy = previous; }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShielding")
    public static void researchShieldingRejectsWaterloggedSolidsAndKeepsFourSideGate(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var origin = helper.absolutePos(new BlockPos(3, 4, 3));
        var reactor = new ResearchReactorBlockEntity(origin, ModBlocks.REACTOR_RESEARCH.get().defaultBlockState()); reactor.setLevel(level);
        var blocks = ResearchReactorBlockEntity.class.getDeclaredMethod("blocksRadiation", BlockPos.class); blocks.setAccessible(true);
        var fully = ResearchReactorBlockEntity.class.getDeclaredMethod("fullyShielded"); fully.setAccessible(true);
        var sample = origin.east().above();
        level.setBlock(sample, Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.WATERLOGGED, true), Block.UPDATE_NONE);
        check(!(boolean) blocks.invoke(reactor, sample), "waterlogged solid is not source Blocks.water/flowing_water");
        level.setBlock(sample, Blocks.WATER.defaultBlockState(), Block.UPDATE_NONE);
        check((boolean) blocks.invoke(reactor, sample), "source water shields the research reactor");
        level.setBlock(sample, Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1), Block.UPDATE_NONE);
        check((boolean) blocks.invoke(reactor, sample), "flowing water still qualifies through the source resistance>=100 fallback");
        for (Direction side : Direction.Plane.HORIZONTAL) level.setBlock(origin.relative(side).above(), ModBlocks.legacyBlock("block_lead").get().defaultBlockState(), Block.UPDATE_NONE);
        check((boolean) fully.invoke(reactor), "four lead neighbors complete source shielding");
        level.setBlock(origin.north().above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        check(!(boolean) fully.invoke(reactor), "one missing side leaves a leakage route"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blockRadiationShielding")
    public static void nuclearAndDebrisRaysRetainLegacyRawSlabResistance(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var origin = helper.absolutePos(new BlockPos(2, 30, 2)); var center = Vec3.atCenterOf(origin);
        var target = EntityType.PIG.create(level); target.setPos(center.x + 8, center.y - target.getEyeHeight(), center.z); level.addFreshEntity(target);
        var nuke = new com.hbm.ntm.entity.logic.NukeExplosionMk5Entity(ModEntityTypes.NUKE_EXPLOSION_MK5.get(), level); nuke.setPos(center);
        var nukeRay = nuke.getClass().getDeclaredMethod("radiate", float.class, double.class); nukeRay.setAccessible(true);
        var debrisRay = com.hbm.ntm.block.RBMKDebrisBlock.class.getDeclaredMethod("radiate", net.minecraft.world.level.Level.class, BlockPos.class); debrisRay.setAccessible(true);
        var slab = (com.hbm.ntm.block.LegacyMultiSlabBlock) ModBlocks.legacyBlock("concrete_slab").get();
        try {
            for (int x = 1; x <= 9; x++) for (int y = -1; y <= 1; y++) level.setBlock(origin.offset(x, y, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            for (int variant : new int[] {0, 2, 3}) {
                level.setBlock(origin.east(4), slab.defaultBlockState().setValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT, variant), Block.UPDATE_NONE);
                com.hbm.ntm.radiation.RadiationData.setRadEnv(target, 0F); nukeRay.invoke(nuke, 1000F, 12D);
                double distanceSqr = target.getEyePosition().distanceToSqr(center);
                check(Math.abs(com.hbm.ntm.radiation.RadiationData.getRadEnv(target) - 1000F / (float) distanceSqr) < 0.0001F,
                        "source raw slab resistance is zero for nuclear rays variant=" + variant);
                com.hbm.ntm.radiation.RadiationData.setRadEnv(target, 0F); debrisRay.invoke(ModBlocks.PRIBRIS_RADIATING.get(), level, origin);
                check(Math.abs(com.hbm.ntm.radiation.RadiationData.getRadEnv(target) - 1000000F / (float) distanceSqr) < 0.01F,
                        "debris uses the same raw-resistance sampling boundary");
            }
        } finally { target.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "arcMaterialSource")
    public static void arcFurnaceSelectsSourceSolidAndLiquidChannelsIndependently(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        for (String name : List.of("chip", "controller")) {
            var recycling = (com.hbm.ntm.recipe.GenericMachineRecipe) level.getRecipeManager()
                    .byKey(id("precass/" + name + "_recycle")).orElseThrow();
            for (var output : recycling.getItemOutputEntries()) {
                check(Math.abs(output.displayOptions().get(0).chance() - 0.9F) < 0.0001F,
                        "source ninety-percent recycling chance " + name);
            }
            if (name.equals("controller")) {
                check(recycling.getFluidOutputs().size() == 1 && recycling.getFluidOutputs().get(0).amount() == 900,
                        "controller source ninety-percent recovery of1000mB");
            }
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                var serializer = (net.minecraft.world.item.crafting.RecipeSerializer) recycling.getSerializer();
                serializer.toNetwork(buffer, recycling);
                var synced = (com.hbm.ntm.recipe.GenericMachineRecipe) serializer.fromNetwork(recycling.getId(), buffer);
                check(synced.getItemOutputEntries().stream().allMatch(output ->
                                Math.abs(output.displayOptions().get(0).chance() - 0.9F) < 0.0001F),
                        "source recycling chance survives network " + name);
                check(synced.getFluidOutputs().isEmpty() || synced.getFluidOutputs().get(0).amount() == 900,
                        "source recovered fluid survives network " + name);
            } finally { buffer.release(); }
        }
        var furnace = new ArcFurnaceBlockEntity(helper.absolutePos(new BlockPos(1, 1, 1)),
                ModBlocks.legacyBlock("machine_arc_furnace").get().defaultBlockState());
        furnace.setLevel(level);
        var select = ArcFurnaceBlockEntity.class.getDeclaredMethod("findRecipe", net.minecraft.world.level.Level.class, ItemStack.class);
        select.setAccessible(true);
        var mode = ArcFurnaceBlockEntity.class.getDeclaredField("liquidMode");
        mode.setAccessible(true);
        // Both inputs have an earlier molten material rule and a later inherited
        // furnace solid rule. The earlier rule must not block the other channel.
        for (String[] pair : new String[][] {{"powder_steel", "ingot_steel"}, {"ore_uranium", "ingot_uranium"}}) {
            ItemStack input = new ItemStack(ModItems.legacyItem(pair[0]) != null
                    ? ModItems.legacyItem(pair[0]).get() : ModBlocks.legacyBlock(pair[0]).get().asItem());
            mode.setBoolean(furnace, false);
            var solid = (com.hbm.ntm.recipe.GenericMachineRecipe) select.invoke(furnace, level, input);
            check(solid != null && !solid.getItemOutputs().isEmpty()
                    && solid.getItemOutputs().get(0).is(ModItems.legacyItem(pair[1]).get()),
                    "source solid channel skips earlier liquid-only matching recipe " + pair[0]);
            mode.setBoolean(furnace, true);
            var liquid = (com.hbm.ntm.recipe.GenericMachineRecipe) select.invoke(furnace, level, input);
            check(liquid != null && !liquid.getExtraData().arcMaterialOutputs().isEmpty(),
                    "source liquid channel still resolves material recipe " + pair[0]);
            check(!solid.getId().equals(liquid.getId()), "independent solid/liquid channel contracts " + pair[0]);
        }
        var definitions = new ArrayList<net.minecraft.data.recipes.FinishedRecipe>();
        com.hbm.ntm.datagen.LegacyArcFurnaceSourceRepairs.generate(definitions::add);
        int checked = 0;
        for (var definition : definitions) {
            var recipe = (com.hbm.ntm.recipe.GenericMachineRecipe) level.getRecipeManager().byKey(definition.getId()).orElseThrow();
            check(!recipe.getItemOutputs().isEmpty(), "inherited source furnace solid output " + recipe.getId());
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                var serializer = (net.minecraft.world.item.crafting.RecipeSerializer) recipe.getSerializer();
                serializer.toNetwork(buffer, recipe);
                var synced = (com.hbm.ntm.recipe.GenericMachineRecipe) serializer.fromNetwork(recipe.getId(), buffer);
                check(ItemStack.isSameItemSameTags(recipe.getItemOutputs().get(0), synced.getItemOutputs().get(0))
                        && recipe.getItemOutputs().get(0).getCount() == synced.getItemOutputs().get(0).getCount(),
                        "source inherited furnace output/count/NBT network sync " + recipe.getId());
            } finally { buffer.release(); }
            checked++;
        }
        check(checked == 88, "all eighty-eight recovered eligible source furnace rules");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "arcMaterialSource")
    public static void arcFragmentDefaultsPreserveMaterialIdentityConversionAndNetwork(GameTestHelper helper) {
        int checked = 0;
        for (var material : com.hbm.inventory.material.Mats.orderedList) {
            if (!material.autogen.contains(com.hbm.inventory.material.MaterialShapes.FRAGMENT)
                    || material.smeltsInto.smeltable != com.hbm.inventory.material.NTMMaterial.SmeltingBehavior.SMELTABLE) continue;
            var recipe = (com.hbm.ntm.recipe.GenericMachineRecipe) helper.getLevel().getRecipeManager()
                    .byKey(id("arc_furnace/material/fragment_" + material.id)).orElseThrow();
            var input = new ItemStack(ModItems.BEDROCK_ORE_FRAGMENT.get());
            input.getOrCreateTag().putInt("mat", material.id);
            input.getOrCreateTag().putString("unrelated", "source-metadata-only");
            var ingredient = recipe.getItemInputs().get(0);
            check(ingredient.test(input, true), "fragment marker permits extra NBT and omitted display name " + material.id);
            input.getOrCreateTag().putInt("mat", material.id + 1);
            check(!ingredient.test(input, true), "other material rejected " + material.id);
            var outputs = recipe.getExtraData().arcMaterialOutputs();
            check(outputs.size() == 1 && outputs.get(0).material == material.smeltsInto
                    && outputs.get(0).amount == 8 * material.convOut / material.convIn, "source fragment conversion " + material.id);
            var serializer = (net.minecraft.world.item.crafting.RecipeSerializer) recipe.getSerializer();
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                serializer.toNetwork(buffer, recipe);
                var synced = (com.hbm.ntm.recipe.GenericMachineRecipe) serializer.fromNetwork(recipe.getId(), buffer);
                input.getOrCreateTag().putInt("mat", material.id);
                check(synced.getItemInputs().get(0).test(input, true)
                        && synced.getExtraData().arcMaterialOutputs().get(0).amount == outputs.get(0).amount,
                        "fragment contract network sync " + material.id);
            } finally { buffer.release(); }
            checked++;
        }
        check(checked == 30, "all thirty source smeltable fragment materials");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "powderFuelWorkbench")
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void powderAndFuelWorkbenchDefaultsLoadMatchAndSync(GameTestHelper helper) {
        var level = helper.getLevel();
        var definitions = new java.util.ArrayList<net.minecraft.data.recipes.FinishedRecipe>();
        com.hbm.ntm.datagen.LegacyPowderAndFuelRecipes.generate(definitions::add);
        check(definitions.size() == 59, "42 powder and 17 fuel defaults");
        var defaultIds = definitions.stream().map(net.minecraft.data.recipes.FinishedRecipe::getId)
                .collect(java.util.stream.Collectors.toSet());
        definitions.clear();
        try {
            var provider = new com.hbm.ntm.datagen.HbmRecipeProvider(
                    new net.minecraft.data.PackOutput(java.nio.file.Path.of("build-codex-recipe-contract")));
            var build = com.hbm.ntm.datagen.HbmRecipeProvider.class
                    .getDeclaredMethod("buildRecipes", java.util.function.Consumer.class);
            build.setAccessible(true);
            build.invoke(provider, (java.util.function.Consumer<net.minecraft.data.recipes.FinishedRecipe>) recipe -> {
                if (defaultIds.contains(recipe.getId())) definitions.add(recipe);
            });
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot inspect the actual default recipe provider", exception);
        }
        check(definitions.size() == 59, "actual default provider retains all powder and fuel recipe IDs");
        var grid = powderFuelCraftingGrid(level);
        for (var definition : definitions) {
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(definition.getId()).orElseThrow(() -> new AssertionError("Missing " + definition.getId()));
            var json = new com.google.gson.JsonObject();
            definition.serializeRecipeData(json);
            var expected = definition.getType().fromJson(definition.getId(), json);
            var expectedOutput = expected.getResultItem(level.registryAccess());
            var output = recipe.getResultItem(level.registryAccess());
            check(recipe.getSerializer() == definition.getType(), definition.getId() + " published serializer");
            check(ItemStack.isSameItemSameTags(output, expectedOutput)
                    && output.getCount() == expectedOutput.getCount(), definition.getId() + " published count/NBT");
            check(recipe.getIngredients().size() == expected.getIngredients().size(), definition.getId() + " slot count");
            grid.clearContent();
            for (int i = 0; i < recipe.getIngredients().size(); i++) {
                var ingredient = recipe.getIngredients().get(i);
                check(ingredient.toJson().equals(expected.getIngredients().get(i).toJson()),
                        definition.getId() + " published ingredient " + i);
                var candidates = ingredient.getItems();
                check(candidates.length > 0, definition.getId() + " nonempty ingredient/tag " + i);
                var stack = candidates[0].copy();
                stack.setCount(1);
                grid.setItem(8 - i, stack);
            }
            check(recipe.matches(grid, level), definition.getId() + " reversed shapeless grid matches");
            var crafted = recipe.assemble(grid, level.registryAccess());
            check(ItemStack.isSameItemSameTags(crafted, expectedOutput)
                    && crafted.getCount() == expectedOutput.getCount(), definition.getId() + " crafted count/NBT");
            for (int i = 0; i < recipe.getIngredients().size(); i++) {
                var removed = grid.removeItemNoUpdate(8 - i);
                check(!recipe.matches(grid, level), definition.getId() + " rejects missing ingredient " + i);
                grid.setItem(8 - i, removed);
            }
            var serializer = (net.minecraft.world.item.crafting.RecipeSerializer) recipe.getSerializer();
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                serializer.toNetwork(buffer, recipe);
                var decoded = (net.minecraft.world.item.crafting.Recipe<?>) serializer.fromNetwork(recipe.getId(), buffer);
                var synced = decoded.getResultItem(level.registryAccess());
                check(ItemStack.isSameItemSameTags(synced, output) && synced.getCount() == output.getCount(),
                        definition.getId() + " recipe sync preserves output");
            } finally {
                buffer.release();
            }
        }
        String[] scraps = {"scraps_mingrade_from_dusts", "scraps_magnetized_tungsten", "scraps_tcalloy", "scraps_steel", "scraps_steel_batch"};
        int[] materials = {31, 38, 36, 30, 30};
        int[] amounts = {144, 72, 72, 72, 288};
        for (int i = 0; i < scraps.length; i++) {
            var output = level.getRecipeManager().byKey(id("parts/" + scraps[i])).orElseThrow()
                    .getResultItem(level.registryAccess());
            check(output.hasTag() && output.getTag().getInt("mat") == materials[i]
                    && output.getTag().getInt("amount") == amounts[i] && !output.getTag().getBoolean("liquid"),
                    scraps[i] + " source material identity/quantity");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "workbenchSourceAudit")
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void recoveredWorkbenchSourceDefaultsLoadMatchAndSync(GameTestHelper helper) {
        var level = helper.getLevel();
        var raw = new java.util.ArrayList<net.minecraft.data.recipes.FinishedRecipe>();
        try {
            for (String name : new String[] {"LegacyWorkbenchAuditRepairs", "LegacyWeaponMaterialRecipes"}) {
                var generate = Class.forName("com.hbm.ntm.datagen." + name)
                        .getDeclaredMethod("generate", java.util.function.Consumer.class);
                generate.setAccessible(true);
                generate.invoke(null, (java.util.function.Consumer<net.minecraft.data.recipes.FinishedRecipe>) raw::add);
            }
            check(raw.size() == 238, "235 ordinary/fuel defaults and three ordinary casing defaults");
            var ids = raw.stream().map(net.minecraft.data.recipes.FinishedRecipe::getId)
                    .collect(java.util.stream.Collectors.toSet());
            var definitions = new java.util.ArrayList<net.minecraft.data.recipes.FinishedRecipe>();
            var provider = new com.hbm.ntm.datagen.HbmRecipeProvider(
                    new net.minecraft.data.PackOutput(java.nio.file.Path.of("build-codex-recipe-contract")));
            var build = com.hbm.ntm.datagen.HbmRecipeProvider.class
                    .getDeclaredMethod("buildRecipes", java.util.function.Consumer.class);
            build.setAccessible(true);
            build.invoke(provider, (java.util.function.Consumer<net.minecraft.data.recipes.FinishedRecipe>) definition -> {
                if (ids.contains(definition.getId())) definitions.add(definition);
            });
            check(definitions.size() == 238, "actual default provider retains all recovered IDs");
            var grid = powderFuelCraftingGrid(level);
            for (var definition : definitions) {
                var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                        .byKey(definition.getId()).orElseThrow(() -> new AssertionError("Missing " + definition.getId()));
                var json = new com.google.gson.JsonObject();
                definition.serializeRecipeData(json);
                var expected = definition.getType().fromJson(definition.getId(), json);
                check(recipe.getSerializer() == definition.getType(), definition.getId() + " serializer");
                var output = recipe.getResultItem(level.registryAccess());
                var expectedOutput = expected.getResultItem(level.registryAccess());
                check(ItemStack.isSameItemSameTags(output, expectedOutput)
                        && output.getCount() == expectedOutput.getCount(), definition.getId() + " output quantity/identity");
                check(recipe.getIngredients().size() == expected.getIngredients().size(), definition.getId() + " source slot count");
                if (!json.has("pattern")) {
                    // A shapeless recipe's list order is immaterial, but multiplicity is not.
                    var actualInputs = recipe.getIngredients().stream().map(ingredient -> ingredient.toJson().toString())
                            .collect(java.util.stream.Collectors.groupingBy(value -> value, java.util.stream.Collectors.counting()));
                    var expectedInputs = expected.getIngredients().stream().map(ingredient -> ingredient.toJson().toString())
                            .collect(java.util.stream.Collectors.groupingBy(value -> value, java.util.stream.Collectors.counting()));
                    check(actualInputs.equals(expectedInputs), definition.getId() + " complete shapeless ingredient multiset");
                }
                grid.clearContent();
                var occupied = new java.util.ArrayList<Integer>();
                int width = json.has("pattern") ? json.getAsJsonArray("pattern").get(0).getAsString().length() : 3;
                for (int i = 0; i < recipe.getIngredients().size(); i++) {
                    var ingredient = recipe.getIngredients().get(i);
                    if (json.has("pattern")) {
                        check(ingredient.toJson().equals(expected.getIngredients().get(i).toJson()),
                                definition.getId() + " published shaped ingredient " + i);
                    }
                    if (ingredient.isEmpty()) continue;
                    var candidates = ingredient.getItems();
                    check(candidates.length > 0, definition.getId() + " nonempty input " + i);
                    int slot = json.has("pattern") ? i / width * 3 + i % width : i;
                    var input = candidates[0].copy();
                    input.setCount(1);
                    grid.setItem(slot, input);
                    occupied.add(slot);
                }
                check(recipe.matches(grid, level), definition.getId() + " real source grid matches");
                if (definition.getId().getPath().startsWith("parts/nuclear_waste_")
                        && json.getAsJsonObject("result").has("nbt")) {
                    for (int slot : occupied) grid.getItem(slot).getOrCreateTag().putString("unrelated", "source-metadata-only");
                    check(recipe.matches(grid, level), definition.getId() + " metadata contract accepts unrelated NBT");
                    for (int slot : occupied) grid.getItem(slot).getOrCreateTag().remove("unrelated");
                    for (int slot : occupied) {
                        var input = grid.getItem(slot);
                        int damage = input.getDamageValue();
                        if (damage == 0) {
                            input.setTag(null);
                            check(recipe.matches(grid, level), definition.getId() + " untagged source metadata zero accepted");
                        }
                        input.setDamageValue(damage + 1);
                        check(!recipe.matches(grid, level), definition.getId() + " other isotope metadata rejected");
                        input.setDamageValue(damage);
                    }
                }
                var crafted = recipe.assemble(grid, level.registryAccess());
                check(ItemStack.isSameItemSameTags(crafted, output) && crafted.getCount() == output.getCount(),
                        definition.getId() + " crafted output");
                for (int slot : occupied) {
                    var removed = grid.removeItemNoUpdate(slot);
                    check(!recipe.matches(grid, level), definition.getId() + " missing source input rejected " + slot);
                    grid.setItem(slot, removed);
                }
                var serializer = (net.minecraft.world.item.crafting.RecipeSerializer) recipe.getSerializer();
                var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    serializer.toNetwork(buffer, recipe);
                    var synced = (net.minecraft.world.item.crafting.Recipe<?>) serializer.fromNetwork(recipe.getId(), buffer);
                    check(synced.getIngredients().size() == recipe.getIngredients().size(), definition.getId() + " network slots");
                    check(ItemStack.isSameItemSameTags(synced.getResultItem(level.registryAccess()), output)
                            && synced.getResultItem(level.registryAccess()).getCount() == output.getCount(),
                            definition.getId() + " network output");
                } finally {
                    buffer.release();
                }
            }
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Cannot inspect recovered source default recipes", exception);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "powderFuelWorkbench")
    public static void powderWorkbenchChemistryPreservesToolAndContainerRemainders(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                .byKey(id("parts/ball_tnt")).orElseThrow();
        var grid = powderFuelCraftingGrid(level);
        var aromatic = com.hbm.ntm.fluid.HbmFluidContainerRegistry.getContainers(com.hbm.ntm.fluid.HbmFluids.AROMATICS)
                .stream().filter(entry -> entry.content() == 1000 && !entry.copyEmptyContainer().isEmpty())
                .findFirst().orElseThrow();
        grid.setItem(0, aromatic.copyFullContainer());
        grid.setItem(1, recipe.getIngredients().get(1).getItems()[0].copy());
        var chemistry = new ItemStack(ModItems.CHEMISTRY_SET.get());
        chemistry.setDamageValue(7);
        grid.setItem(2, chemistry);
        check(recipe.matches(grid, level), "aromatics + saltpeter + used chemistry set match");
        var result = recipe.assemble(grid, level.registryAccess());
        check(result.is(ModItems.legacyItem("ball_tnt").get()) && result.getCount() == 4, "source TNT yield is four");
        var remainders = recipe.getRemainingItems(grid);
        check(ItemStack.isSameItemSameTags(remainders.get(0), aromatic.copyEmptyContainer()), "fluid container returns empty");
        check(remainders.get(1).isEmpty(), "saltpeter consumed");
        check(remainders.get(2).is(ModItems.CHEMISTRY_SET.get()) && remainders.get(2).getDamageValue() == 8,
                "chemistry set returns with one use of wear");
        grid.setItem(2, new ItemStack(ModItems.CHEMISTRY_SET_BORON.get()));
        check(recipe.matches(grid, level), "boron chemistry set accepted through source tool tag");
        var boron = recipe.getRemainingItems(grid).get(2);
        check(boron.is(ModItems.CHEMISTRY_SET_BORON.get()) && boron.getDamageValue() == 0, "boron set reusable");
        grid.setItem(0, new ItemStack(Items.WATER_BUCKET));
        check(!recipe.matches(grid, level), "wrong fluid rejected even at 1000 mB");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "weaponMaterialWorkbench")
    public static void weaponMaterialDefaultsUseSourceCountsAndRejectWrongCases(GameTestHelper helper) {
        var level = helper.getLevel();
        String[] outputs = {"casing_shotshell", "casing_buckshot", "casing_buckshot_advanced"};
        String[] materials = {"plate_gunmetal", "ingot_polymer", "ingot_bakelite"};
        String[] bases = {"casing_large", "casing_large", "casing_large_steel"};
        for (int i = 0; i < outputs.length; i++) {
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(id("weapon/" + outputs[i])).orElseThrow();
            var grid = powderFuelCraftingGrid(level);
            grid.setItem(0, new ItemStack(ModItems.legacyItem(materials[i]).get()));
            grid.setItem(3, new ItemStack(ModItems.legacyItem(bases[i]).get()));
            check(recipe.matches(grid, level), "source plate/plastic above large case matches " + outputs[i]);
            var result = recipe.assemble(grid, level.registryAccess());
            check(result.is(ModItems.legacyItem(outputs[i]).get()) && result.getCount() == 2,
                    "source yields exactly two cases " + outputs[i]);
            check(recipe.getRemainingItems(grid).stream().allMatch(ItemStack::isEmpty), "case materials consumed");
            grid.setItem(3, new ItemStack(ModItems.legacyItem("casing_small").get()));
            check(!recipe.matches(grid, level), "small case cannot replace large " + outputs[i]);
        }
        check(level.getRecipeManager().byKey(id("weapon/gun_double_barrel_sacred_dragon")).isEmpty(),
                "excluded red-room-only selenium steel acquisition chain is not newly recipe-linked");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machineFamilyWorkbench")
    public static void scaffoldDyeingAndCraneWandAlternativesKeepExactVariants(GameTestHelper helper) {
        var level = helper.getLevel();
        String[] colors = {"gray", "red", "white", "yellow"};
        var scaffold = (com.hbm.ntm.item.LegacyStateBlockItem) ModBlocks.STEEL_SCAFFOLD.get().asItem();
        for (int variant = 0; variant < colors.length; variant++) {
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                    .byKey(id("blocks/steel_scaffold_" + colors[variant])).orElseThrow();
            var grid = powderFuelCraftingGrid(level);
            for (int slot = 0; slot < 9; slot++) grid.setItem(slot, new ItemStack(scaffold));
            grid.setItem(4, recipe.getIngredients().get(4).getItems()[0].copy());
            check(recipe.matches(grid, level), "untagged default scaffold is source variant zero");
            var result = recipe.assemble(grid, level.registryAccess());
            check(result.is(scaffold) && result.getCount() == 8 && scaffold.getVariant(result) == variant,
                    "source scaffold dye yield and color " + colors[variant]);
            grid.setItem(0, com.hbm.ntm.item.LegacyStateBlockItem.createStack(scaffold, 1));
            check(!recipe.matches(grid, level), "colored scaffold does not replace source default scaffold");
        }
        String[] materials = {"stone", "iron", "steel"};
        int[] yields = {1, 2, 4};
        for (int tier = 0; tier < materials.length; tier++) {
            for (String machine : new String[] {"inserter", "extractor", "grabber"}) {
                var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) level.getRecipeManager()
                        .byKey(id("machines/crane_" + machine + "_" + materials[tier] + "_from_wand")).orElseThrow();
                var grid = powderFuelCraftingGrid(level);
                for (int slot = 0; slot < recipe.getIngredients().size(); slot++) {
                    var ingredient = recipe.getIngredients().get(slot);
                    if (!ingredient.isEmpty()) grid.setItem(slot, ingredient.getItems()[0].copy());
                }
                // Slot 7 is B in all three source grids. A route selection must
                // not alter its original metadata/material identity.
                var wand = new ItemStack(ModItems.CONVEYOR_WAND.get());
                wand.getOrCreateTag().putLong("Start", 12345L);
                grid.setItem(7, wand);
                check(recipe.matches(grid, level), "regular wand accepts unrelated route NBT " + machine);
                var result = recipe.assemble(grid, level.registryAccess());
                check(result.is(ModBlocks.legacyBlock("crane_" + machine).get().asItem()) && result.getCount() == yields[tier],
                        "crane source tier yield " + materials[tier] + machine);
                grid.setItem(7, com.hbm.ntm.item.ConveyorWandItem.createStack(ModItems.CONVEYOR_WAND.get(),
                        com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType.EXPRESS, 1));
                check(!recipe.matches(grid, level), "express wand does not replace regular source metadata");
            }
        }
        for (var ingredient : new net.minecraft.world.item.crafting.Ingredient[] {
                com.hbm.ntm.recipe.LegacyBlockVariantIngredient.of(scaffold, 0),
                com.hbm.ntm.recipe.ConveyorVariantIngredient.of(
                        com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType.REGULAR)}) {
            var jsonDecoded = net.minecraft.world.item.crafting.Ingredient.fromJson(ingredient.toJson());
            check(jsonDecoded.test(ingredient.getItems()[0]), "variant ingredient JSON roundtrip");
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                ingredient.toNetwork(buffer);
                var decoded = net.minecraft.world.item.crafting.Ingredient.fromNetwork(buffer);
                check(decoded.test(ingredient.getItems()[0]), "variant ingredient network roundtrip");
            } finally { buffer.release(); }
        }
        helper.succeed();
    }

    private static net.minecraft.world.inventory.CraftingContainer powderFuelCraftingGrid(ServerLevel level) {
        var player = FakePlayerFactory.getMinecraft(level);
        var menu = new net.minecraft.world.inventory.CraftingMenu(0, player.getInventory());
        return (net.minecraft.world.inventory.CraftingContainer) menu.getSlot(1).container;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationModes")
    public static void creativeAndSpectatorRejectEveryRadiationExposure(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(
                UUID.randomUUID(), "radiation_modes"));
        player.tickCount = 400;
        for (var mode : new net.minecraft.world.level.GameType[] {
                net.minecraft.world.level.GameType.CREATIVE, net.minecraft.world.level.GameType.SPECTATOR}) {
            player.setGameMode(mode);
            com.hbm.ntm.radiation.RadiationData.setRadiation(player, 0F);
            com.hbm.ntm.radiation.RadiationData.setDigamma(player, 0F);
            check(com.hbm.ntm.radiation.RadiationUtil.isRadImmune(player), mode + " radiation immunity");
            check(com.hbm.ntm.radiation.RadiationUtil.isRadImmune(player, new HashSet<>()),
                    mode + " legacy immunity overload");
            for (var hazard : new com.hbm.ntm.radiation.HazardType[] {
                    com.hbm.ntm.radiation.HazardType.RADIATION, com.hbm.ntm.radiation.HazardType.DIGAMMA}) {
                for (var type : com.hbm.ntm.radiation.RadiationUtil.ContaminationType.values()) {
                    check(!com.hbm.ntm.radiation.RadiationUtil.contaminate(player, hazard, type, 1F),
                            mode + " rejects " + hazard + "/" + type);
                }
            }
            com.hbm.ntm.radiation.RadiationUtil.applyDigammaData(player, 1F);
            com.hbm.ntm.radiation.RadiationUtil.applyDigammaItemHazard(player, 20F, 64);
            com.hbm.ntm.radiation.RadiationUtil.applyDigammaDirect(player, 1F);
            com.hbm.ntm.radiation.RadiationUtil.applyRadiationEffect(player, 1);
            com.hbm.ntm.player.HbmLivingProperties.incrementRadiation(player, 100F);
            com.hbm.ntm.player.HbmLivingProperties.incrementDigamma(player, 1F);
            var stored = com.hbm.ntm.radiation.RadiationData.writePersistentData(player);
            check(stored.getFloat("hfr_radiation") == 0F && stored.getFloat("hfr_digamma") == 0F,
                    mode + " no hidden dose accumulates");
            for (var source : List.of(com.hbm.ntm.radiation.ModDamageSources.radiation(player.level()),
                    com.hbm.ntm.radiation.ModDamageSources.digamma(player.level()))) {
                var attack = new net.minecraftforge.event.entity.living.LivingAttackEvent(player, source, 1000F);
                com.hbm.ntm.event.CommonForgeEvents.onLivingAttack(attack);
                check(attack.isCanceled(), mode + " rejects direct radiation damage");
            }
        }
        for (var mode : new net.minecraft.world.level.GameType[] {
                net.minecraft.world.level.GameType.SURVIVAL, net.minecraft.world.level.GameType.ADVENTURE}) {
            player.setGameMode(mode);
            check(com.hbm.ntm.radiation.RadiationUtil.contaminate(player,
                    com.hbm.ntm.radiation.HazardType.RADIATION,
                    com.hbm.ntm.radiation.RadiationUtil.ContaminationType.NONE, 10F), mode + " radiation applies");
            com.hbm.ntm.radiation.RadiationUtil.applyDigammaDirect(player, 1F);
            check(com.hbm.ntm.radiation.RadiationData.getRadiation(player) > 0F
                    && com.hbm.ntm.radiation.RadiationData.getDigamma(player) > 0F, mode + " doses remain active");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationModes")
    public static void radiationModeSwitchSuppressesStoredDoseAndDigammaDeath(GameTestHelper helper) {
        for (var mode : new net.minecraft.world.level.GameType[] {
                net.minecraft.world.level.GameType.CREATIVE, net.minecraft.world.level.GameType.SPECTATOR}) {
            var player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(
                    UUID.randomUUID(), "radiation_switch"));
            player.tickCount = 400;
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            com.hbm.ntm.radiation.RadiationData.setRadiation(player, 1500F);
            com.hbm.ntm.radiation.RadiationData.setDigamma(player, 2F);
            check(player.getMaxHealth() == 5F, "survival digamma lowers max health");
            player.setGameMode(mode);
            com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                    new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
            check(player.isAlive() && player.getMaxHealth() == 20F, mode + " restores max health on tick");
            check(com.hbm.ntm.radiation.RadiationData.getRadiation(player) == 0F
                    && com.hbm.ntm.radiation.RadiationData.getDigamma(player) == 0F,
                    mode + " effective doses are zero");
            var sync = com.hbm.ntm.player.HbmLivingProperties.writeSyncedData(player, 0F, 0F);
            var legacySync = com.hbm.ntm.player.HbmLivingProperties.writeLegacySyncedData(player);
            check(sync.radiation() == 0F && sync.digamma() == 0F
                    && legacySync.radiation() == 0F && legacySync.digamma() == 0F,
                    mode + " client mirrors also ignore stored doses");
            var stored = com.hbm.ntm.radiation.RadiationData.writePersistentData(player);
            check(stored.getFloat("hfr_radiation") == 1500F && stored.getFloat("hfr_digamma") == 2F,
                    mode + " mode switch preserves saved doses");
            com.hbm.ntm.radiation.RadiationData.setDigamma(player, 10F);
            com.hbm.ntm.radiation.RadiationData.handleFatalDigamma(player);
            check(player.isAlive() && player.getMaxHealth() == 20F, mode + " lethal raw dose cannot kill");
            com.hbm.ntm.radiation.RadiationData.setDigamma(player, 2F);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            com.hbm.ntm.radiation.RadiationData.applyDigammaModifier(player);
            check(player.getMaxHealth() == 5F && com.hbm.ntm.radiation.RadiationData.getRadiation(player) == 1500F,
                    "returning to survival resumes saved doses");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearRadiationResidue")
    public static void miniNukeRadiationKeepsLegacyIntegerFalloffAndNegativeCoordinates(GameTestHelper helper) throws Exception {
        var previous = com.hbm.handler.radiation.ChunkRadiationManager.proxy;
        Map<BlockPos, Float> writes = new HashMap<>();
        var footprint = com.hbm.ntm.explosion.ExplosionNukeSmall.class.getDeclaredMethod(
                "irradiateMiniNukeFootprint", net.minecraft.world.level.Level.class,
                double.class, double.class, double.class, float.class);
        footprint.setAccessible(true);
        com.hbm.handler.radiation.ChunkRadiationManager.proxy = new com.hbm.handler.radiation.ChunkRadiationHandlerSimple() {
            @Override public void incrementRad(net.minecraft.world.level.Level level, int x, int y, int z, float rad) {
                check(writes.put(new BlockPos(x, y, z), rad) == null, "each footprint position is written once");
            }
        };
        try {
            int[] sourceBase = {50, 25, 16, 12};
            for (float radiationLevel : new float[] {1F, 2F, 3F}) {
                writes.clear();
                footprint.invoke(null, helper.getLevel(), -0.25D, -31.5D, -16.25D, radiationLevel);
                check(writes.size() == 21, "legacy diamond footprint covers exactly21 chunks");
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    var pos = new BlockPos(-1 + dx * 16, -32, -17 + dz * 16);
                    int distance = Math.abs(dx) + Math.abs(dz);
                    if (distance == 4) check(!writes.containsKey(pos), "four outer corners stay untouched");
                    else check(Float.compare(writes.get(pos), sourceBase[distance] * (radiationLevel / 3F)) == 0,
                            "source integer falloff and floored coordinates at " + pos + " level=" + radiationLevel);
                }
            }
        } finally {
            com.hbm.handler.radiation.ChunkRadiationManager.proxy = previous;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearRadiationResidue")
    public static void falloutContactKeepsLegacyDurationMilkAndCreativeClickBoundaries(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var block = ModBlocks.FALLOUT.get();
        var state = block.defaultBlockState();
        var player = helper.makeMockSurvivalPlayer();
        player.removeAllEffects();
        com.hbm.ntm.radiation.RadiationData.clearContamination(player);
        block.stepOn(level, pos, state, player);
        var effect = player.getEffect(ModEffects.RADIATION.get());
        check(effect != null && effect.getDuration() == 12000 && effect.getAmplifier() == 0,
                "fallout contact gives source ten-minute radiationI");
        check(effect.getCurativeItems().isEmpty() && !effect.isCurativeItem(new ItemStack(Items.MILK_BUCKET)),
                "source fallout radiation cannot be cured with milk");
        var ordinary = new net.minecraft.world.effect.MobEffectInstance(ModEffects.RADIATION.get(), 200, 0);
        check(ordinary.isCurativeItem(new ItemStack(Items.MILK_BUCKET)), "other radiation effects keep their existing curatives");
        player.removeAllEffects();
        var creative = helper.makeMockPlayer();
        check(creative.isCreative(), "creative control uses the actual creative player predicate");
        block.stepOn(level, pos, state, creative);
        check(!creative.hasEffect(ModEffects.RADIATION.get()), "source creative walking still avoids the fallout potion");
        block.attack(state, level, pos, creative);
        var contamination = com.hbm.ntm.radiation.RadiationData.getContaminationEffects(creative);
        check(contamination.size() == 1 && contamination.get(0).maxRad() == 1F
                        && contamination.get(0).maxTime() == 200 && contamination.get(0).time() == 200
                        && !contamination.get(0).ignoreArmor(),
                "source left-click records contact contamination even in creative");
        com.hbm.ntm.radiation.RadiationData.clearContamination(creative);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearRadiationResidue")
    public static void defaultDimensionRadiationOnlyAppliesInNether(GameTestHelper helper) throws Exception {
        var exposure = com.hbm.ntm.event.CommonForgeEvents.class.getDeclaredMethod("handleChunkRadiationFx", LivingEntity.class);
        exposure.setAccessible(true);
        for (var key : List.of(net.minecraft.world.level.Level.OVERWORLD,
                net.minecraft.world.level.Level.NETHER, net.minecraft.world.level.Level.END)) {
            var level = helper.getLevel().getServer().getLevel(key);
            check(level != null, "dimension available for default radiation control: " + key);
            var entity = EntityType.PIG.create(level);
            entity.setPos(30000.5D, 150.0D, 30000.5D);
            check(com.hbm.handler.radiation.ChunkRadiationManager.proxy.getRadiation(level, entity.blockPosition()) == 0F,
                    "dimension control has no chunk source");
            for (int tick = 0; tick < 20; tick++) exposure.invoke(null, entity);
            com.hbm.ntm.radiation.RadiationData.flushEnvironmentBuffer(entity);
            float expected = key == net.minecraft.world.level.Level.NETHER
                    ? com.hbm.ntm.config.RadiationConfig.hellRadiation() : 0F;
            check(Math.abs(com.hbm.ntm.radiation.RadiationData.getRadBuf(entity) - expected) < 0.00001F,
                    "twenty-tick default exposure matches legacy dimension rule: " + key);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "audioParity")
    public static void legacySoundCategoriesAndBroadcastRange(GameTestHelper helper) {
        var event = new net.minecraftforge.event.PlayLevelSoundEvent.AtPosition(helper.getLevel(), Vec3.ZERO,
                Holder.direct(ModSounds.ITEM_BOLTGUN.get()), net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.75F);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
        check(event.getSource() == net.minecraft.sounds.SoundSource.PLAYERS,
                "Direct Level sounds also use the legacy resource category");
        check(event.getNewVolume() == 0.5F && event.getNewPitch() == 0.75F,
                "Mixer routing must not change sound gain or pitch");
        var thunder = com.hbm.ntm.sound.LegacySoundPlayer.resolveEvent("ambient.weather.thunder");
        check(thunder.getRange(10000.0F) == 160000.0F && thunder.getRange(0.5F) == 16.0F,
                "Legacy sounds preserve volume-scaled server recipient radius");
        var modernThunder = com.hbm.ntm.sound.LegacySoundPlayer.resolveEvent("minecraft:entity.lightning_bolt.thunder");
        check(modernThunder == net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER,
                "Explicit modern event IDs keep their registered contract");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "audioParity")
    public static void genericDoorMufflerSurvivesSaveAndClientSnapshot(GameTestHelper helper) {
        var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(HbmNtm.MOD_ID, "fire_door"));
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var state = block.defaultBlockState();
        var door = (GenericDoorBlockEntity) ((EntityBlock) block).newBlockEntity(pos, state);
        door.setLevel(helper.getLevel());
        check(door.muffle() && !door.muffle() && Math.abs(door.getVolume(2) - 0.2F) < 0.00001F,
                "Door uses inherited one-time muffler and volume factor");
        var restored = (GenericDoorBlockEntity) ((EntityBlock) block).newBlockEntity(pos, state);
        restored.load(door.saveWithoutMetadata());
        check(restored.isMuffled(), "Door muffler persists in saved state");
        var clientCopy = (GenericDoorBlockEntity) ((EntityBlock) block).newBlockEntity(pos, state);
        clientCopy.handleUpdateTag(door.getUpdateTag());
        check(clientCopy.isMuffled() && Math.abs(clientCopy.getVolume(2) - 0.2F) < 0.00001F,
                "Initial and runtime client snapshots retain the sound gain state");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "audioParity")
    public static void legacyBlockSoundFamiliesUseSourceContracts(GameTestHelper helper) {
        var registry = net.minecraftforge.registries.ForgeRegistries.BLOCKS;
        for (String id : new String[] {"machine_compressor", "broadcaster_pc", "machine_assembly_machine"}) {
            var block = registry.getValue(new ResourceLocation(HbmNtm.MOD_ID, id));
            check(block != null && block != Blocks.AIR && block.defaultBlockState().getSoundType() == SoundType.STONE,
                    "Legacy direct Block constructor inherits stone sound: " + id);
        }
        var grate = registry.getValue(new ResourceLocation(HbmNtm.MOD_ID, "steel_grate")).defaultBlockState().getSoundType();
        check(grate.getVolume() == 0.5F && grate.getPitch() == 1.0F
                        && grate.getBreakSound() == SoundType.STONE.getBreakSound()
                        && grate.getPlaceSound() == SoundType.STONE.getPlaceSound()
                        && grate.getStepSound() == ModSounds.STEP_METAL_BLOCK.get(), "Source grate type combines stone and custom metal step");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldRandomObserverTransparency")
    public static void worldRandomObserverDelegatesEverySourceDrawAndGaussianCache(GameTestHelper helper) throws Exception {
        int comparisons = 0;
        for (long seed : new long[]{0, 1, -1, 86123, Long.MIN_VALUE, Long.MAX_VALUE}) {
            var expected = net.minecraft.util.RandomSource.create(seed);
            try (var actual = WorldRandomObservation.detached(net.minecraft.util.RandomSource.create(seed))) {
                actual.arm("transparent delegate seed=" + seed);
                for (int repeat = 0; repeat < 32; repeat++) {
                    check(actual.nextInt() == expected.nextInt() && actual.nextInt(37) == expected.nextInt(37)
                                    && actual.nextLong() == expected.nextLong() && actual.nextBoolean() == expected.nextBoolean()
                                    && Float.floatToRawIntBits(actual.nextFloat()) == Float.floatToRawIntBits(expected.nextFloat())
                                    && Double.doubleToRawLongBits(actual.nextDouble()) == Double.doubleToRawLongBits(expected.nextDouble())
                                    && Double.doubleToRawLongBits(actual.nextGaussian()) == Double.doubleToRawLongBits(expected.nextGaussian())
                                    && Double.doubleToRawLongBits(actual.nextGaussian()) == Double.doubleToRawLongBits(expected.nextGaussian()),
                            "observer never changes source sequence or Gaussian cache");
                    comparisons += 8;
                }
                check(actual.fork().nextLong() == expected.fork().nextLong(), "fork delegates directly");
                check(actual.forkPositional().at(1, -17, 32).nextLong() == expected.forkPositional().at(1, -17, 32).nextLong(), "positional factory delegates directly"); comparisons += 2;
                actual.setSeed(seed); expected.setSeed(seed);
                check(actual.nextLong() == expected.nextLong(), "reseed ownership and following stream remain native"); comparisons++;
            }
        }
        var level = helper.getLevel(); var original = level.random;
        try (var installed = WorldRandomObservation.install(level)) {
            installed.arm("known main/worker provenance controls");
            worldRandomObserverWitness(level);
            java.util.concurrent.CompletableFuture.runAsync(() -> worldRandomObserverWitness(level)).get(2, java.util.concurrent.TimeUnit.SECONDS);
            var calls = installed.calls();
            check(calls.size() == 2 && installed.totalCalls() == 2 && calls.stream().allMatch(call -> call.method().equals("nextInt(17)")
                            && call.stack().stream().anyMatch(frame -> frame.contains("worldRandomObserverWitness"))), "explicit injected main/worker draws report their actual witness stack");
            check(calls.get(0).thread().equals(Thread.currentThread().getName()) && !calls.get(1).thread().equals(calls.get(0).thread()), "observer distinguishes real worker from server thread");
        }
        check(level.random == original && level.getRandom() == original, "closing test observer restores exact original world random object");
        HbmNtm.LOGGER.info("WORLD_RANDOM_OBSERVER_TRANSPARENCY_COMPARISONS={} PROVENANCE_WITNESSES=2", comparisons); helper.succeed();
    }

    private static void worldRandomObserverWitness(ServerLevel level) { level.random.nextInt(17); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialRandomProvenanceRepeated")
    public static void falloutMaterialRandomObservationRepeatsCompleteSourceMatrixWithoutRelaxingAssertions(GameTestHelper helper) throws Exception {
        for (int repetition = 0; repetition < 8; repetition++) {
            runFalloutMaterialSourceMatrix(helper);
        }
        HbmNtm.LOGGER.info("MATERIAL_RANDOM_PROVENANCE_REPEAT_RUNS=8 PREDICATES=1606544 APPLICATIONS=81592");
        helper.succeed();
    }
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "optional3dLoadWorkerBaseline")
    public static void optional3dRadiationDataReceiverDoesNotMutateRuntimeOnWorker(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new OptionalRadiationParityScope(level)) {
            var input = optional3dRadiationTag();
            var event = new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, input, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK);
            java.util.concurrent.CompletableFuture.runAsync(() -> scope.threeD.receiveChunkLoad(event)).get(2, java.util.concurrent.TimeUnit.SECONDS);
            check(scope.threeDData.offThreadMutations.get() == 0 && scope.threeDData.isEmpty(), "3D public chunk-data receiver must leave runtime map untouched on worker");
            for (int i = 0; i < 16; i++) input.putFloat("hfr_3d_radiation_" + i, -999F);
            drainOptionalRadiationTasks(level);
            var values = scope.threeDData.get(new com.hbm.util.fauxpointtwelve.ChunkCoordIntPair(chunk.getPos().x, chunk.getPos().z));
            check(values != null && values.length == 16, "source3D retains its sixteen explicit radiation bands");
            for (int i = 0; i < 16; i++) check(values[i] == i * 1.25F, "queued3D input was captured before caller NBT mutation");
        }
        HbmNtm.LOGGER.info("OPTIONAL_3D_SERVER_IMPORT_FIELDS=16"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "optionalNtLoadWorkerBaseline")
    public static void optionalNtRadiationDataReceiverDefersMapAndActivePocketMutation(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new OptionalRadiationParityScope(level)) {
            var root = optionalNtRadiationTag(level); var bytes = root.getCompound("hbmRadDataNT").getByteArray("chunkRadData");
            var event = new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, root, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK);
            java.util.concurrent.CompletableFuture.runAsync(() -> scope.nt.receiveChunkLoad(event)).get(2, java.util.concurrent.TimeUnit.SECONDS);
            check(scope.ntData.offThreadMutations.get() == 0 && scope.ntData.isEmpty() && scope.ntWorld.activePockets.isEmpty(), "NT public receiver must not publish map or active pockets from chunk worker");
            Arrays.fill(bytes, (byte) 0); root.getCompound("hbmRadDataNT").putInt("sectionCount", 0);
            drainOptionalRadiationTasks(level);
            assertOptionalNtSourceData(level, chunk, scope);
        }
        HbmNtm.LOGGER.info("OPTIONAL_NT_SERVER_IMPORT_SECTIONS={}", level.getSectionsCount()); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "optionalRadiationSameThreadControl")
    public static void optionalRadiationServerReceiversRetainSourceSaveFieldsAndHeightMapping(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new OptionalRadiationParityScope(level)) {
            scope.threeD.receiveChunkLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, optional3dRadiationTag(), net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK));
            var output = new CompoundTag(); scope.threeD.receiveChunkSave(new net.minecraftforge.event.level.ChunkDataEvent.Save(chunk, level, output));
            for (int i = 0; i < 16; i++) check(output.getFloat("hfr_3d_radiation_" + i) == i * 1.25F, "same-thread3D callbacks remain immediate and preserve source scalar keys");
            var input = optionalNtRadiationTag(level);
            scope.nt.receiveChunkLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, input, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK));
            assertOptionalNtSourceData(level, chunk, scope);
            var saved = new CompoundTag(); scope.nt.receiveChunkSave(new net.minecraftforge.event.level.ChunkDataEvent.Save(chunk, level, saved));
            check(Arrays.equals(input.getCompound("hbmRadDataNT").getByteArray("chunkRadData"), saved.getCompound("hbmRadDataNT").getByteArray("chunkRadData")), "NT native source byte stream remains exact for full dynamic-height storage");
            check(saved.getCompound("hbmRadDataNT").getInt("sectionCount") == level.getSectionsCount(), "NT saves actual modern section count");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "optionalNtPerBlockData")
    public static void optionalNtRadiationCapturedPerBlockIndicesAndNullFallbackRemainExact(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3))); int cells = 0;
        for (boolean worker : new boolean[]{false, true}) {
            try (var scope = new OptionalRadiationParityScope(level)) {
                var input = optionalNtPerBlockTag(level); var expectedBytes = input.getCompound("hbmRadDataNT").getByteArray("chunkRadData").clone();
                var event = new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, input, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK);
                if (worker) {
                    java.util.concurrent.CompletableFuture.runAsync(() -> scope.nt.receiveChunkLoad(event)).get(2, java.util.concurrent.TimeUnit.SECONDS);
                    check(scope.ntData.isEmpty() && scope.ntData.offThreadMutations.get() == 0, "per-cell NT import also leaves runtime state on server");
                    Arrays.fill(input.getCompound("hbmRadDataNT").getByteArray("chunkRadData"), (byte) 0); drainOptionalRadiationTasks(level);
                } else scope.nt.receiveChunkLoad(event);
                var data = scope.ntData.get(new com.hbm.util.fauxpointtwelve.ChunkCoordIntPair(chunk.getPos().x, chunk.getPos().z));
                check(data != null && scope.ntWorld.activePockets.size() == 2, "only positive source pockets are active across negative/top sections");
                for (int section : new int[]{0, level.getSectionsCount() - 1}) {
                    int baseY = level.getSectionYFromSectionIndex(section) * 16; var storage = data.getForYLevel(baseY);
                    check(storage != null && storage.pockets.length == 2 && storage.pocketsByBlock.length == 4096, "source per-block and multi-pocket carriers retain full section");
                    for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                        int rawIndex = x * 256 + y * 16 + z; int encoded = rawIndex % 3 - 1;
                        check(storage.pocketsByBlock[rawIndex] == (encoded < 0 ? null : storage.pockets[encoded]), "NT exact source X/Y/Z index layout and nullable per-cell identity");
                        check(storage.getPocket(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z)
                                == storage.pockets[encoded < 0 ? 0 : encoded], "null per-cell source lookup falls back to first pocket, including negative world coordinates");
                        cells++;
                    }
                }
                var saved = new CompoundTag(); scope.nt.receiveChunkSave(new net.minecraftforge.event.level.ChunkDataEvent.Save(chunk, level, saved));
                check(Arrays.equals(expectedBytes, saved.getCompound("hbmRadDataNT").getByteArray("chunkRadData")), "whole NT per-block source byte stream roundtrips exactly in synchronous and captured worker routes");
            }
        }
        check(cells == 16384, "two native sections x4096cells xtwo callback modes"); HbmNtm.LOGGER.info("OPTIONAL_NT_PER_BLOCK_CELLS=16384"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "optionalRadiationInputBoundaries")
    public static void optionalRadiationDataReceiversKeepAbsentRootAndMalformedSourceBoundaries(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new OptionalRadiationParityScope(level)) {
            var root = new CompoundTag(); var sections = new net.minecraft.nbt.ListTag(); var entry = new CompoundTag(); entry.putString("other_mod_state", "native"); sections.add(entry); root.put("sections", sections);
            scope.nt.receiveChunkLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, root, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK));
            check(scope.ntData.isEmpty() && root.get("sections") == sections && sections.getCompound(0) == entry, "absent NT root neither creates runtime data nor promotes unrelated native chunk tags");
            var wrong = new CompoundTag(); wrong.putString("hbmRadDataNT", "wrong source root type");
            subChunkExpect(net.minecraft.ReportedException.class, () -> scope.nt.receiveChunkLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, wrong, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK)));
            var shortData = new CompoundTag(); var payload = new CompoundTag(); payload.putInt("sectionCount", level.getSectionsCount()); payload.putByteArray("chunkRadData", new byte[]{1}); shortData.put("hbmRadDataNT", payload);
            subChunkExpect(java.nio.BufferUnderflowException.class, () -> scope.nt.receiveChunkLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, shortData, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK)));
            check(scope.ntData.isEmpty(), "wrong root and truncated source data are not silently accepted as an empty replacement");
            scope.threeD.receiveChunkLoad(new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, root, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK));
            var output = new CompoundTag(); scope.threeD.receiveChunkSave(new net.minecraftforge.event.level.ChunkDataEvent.Save(chunk, level, output));
            for (int i = 0; i < 16; i++) check(output.getFloat("hfr_3d_radiation_" + i) == 0F, "3D native missing scalars retain source default0");
            check(root.get("sections") == sections && sections.getCompound(0) == entry, "3D only reads owned scalar prefix without converting caller NBT");
        }
        HbmNtm.LOGGER.info("OPTIONAL_RADIATION_SOURCE_BOUNDARIES_VERIFIED"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "optionalRadiationManagerRoutes")
    public static void optionalRadiationLegacyManagerRoutesUseSharedParentServerBoundary(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3)));
        var previousProxy = com.hbm.handler.radiation.ChunkRadiationManager.proxy;
        try {
            for (boolean nt : new boolean[]{false, true}) {
                try (var scope = new OptionalRadiationParityScope(level)) {
                    com.hbm.handler.radiation.ChunkRadiationManager.proxy = nt ? scope.nt : scope.threeD;
                    var root = nt ? optionalNtRadiationTag(level) : optional3dRadiationTag();
                    var event = new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, root, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK);
                    java.util.concurrent.CompletableFuture.runAsync(() -> new com.hbm.handler.radiation.ChunkRadiationManager().onChunkLoad(event)).get(2, java.util.concurrent.TimeUnit.SECONDS);
                    com.hbm.handler.radiation.ChunkRadiationManager.proxy = previousProxy;
                    check(scope.ntData.isEmpty() && scope.threeDData.isEmpty(), "manual old-manager source dispatch cannot bypass the shared parent server boundary");
                    drainOptionalRadiationTasks(level);
                    if (nt) assertOptionalNtSourceData(level, chunk, scope);
                    else check(scope.threeDData.size() == 1 && scope.threeDData.offThreadMutations.get() == 0, "captured3D receiver commits on server after source proxy is restored");
                }
            }
        } finally { com.hbm.handler.radiation.ChunkRadiationManager.proxy = previousProxy; }
        HbmNtm.LOGGER.info("OPTIONAL_LEGACY_MANAGER_ROUTES=2"); helper.succeed();
    }

    private static CompoundTag optionalNtPerBlockTag(ServerLevel level) {
        var buffer = java.nio.ByteBuffer.allocate(32768);
        for (int section = 0; section < level.getSectionsCount(); section++) {
            if (section != 0 && section != level.getSectionsCount() - 1) { buffer.put((byte) 0); continue; }
            buffer.put((byte) 1); buffer.putShort((short) (level.getSectionYFromSectionIndex(section) * 16)); buffer.putShort((short) 2);
            for (int pocket = 0; pocket < 2; pocket++) {
                buffer.putInt(10 + pocket); buffer.putFloat(pocket == 0 ? 3.5F : -0.25F);
                for (int direction = 0; direction < 6; direction++) {
                    buffer.putShort((short) (pocket == 0 ? 2 : 1));
                    if (pocket == 0) { buffer.putShort((short) -1); buffer.putShort((short) 1); }
                    else buffer.putShort((short) 0);
                }
            }
            buffer.put((byte) 1); for (int cell = 0; cell < 4096; cell++) buffer.putShort((short) (cell % 3 - 1));
        }
        var data = new CompoundTag(); data.putInt("sectionCount", level.getSectionsCount()); data.putByteArray("chunkRadData", Arrays.copyOf(buffer.array(), buffer.position()));
        var root = new CompoundTag(); root.put("hbmRadDataNT", data); return root;
    }

    private static CompoundTag optional3dRadiationTag() {
        var tag = new CompoundTag(); for (int i = 0; i < 16; i++) tag.putFloat("hfr_3d_radiation_" + i, i * 1.25F); return tag;
    }

    private static CompoundTag optionalNtRadiationTag(ServerLevel level) {
        var buffer = java.nio.ByteBuffer.allocate(level.getSectionsCount() * 64);
        for (int i = 0; i < level.getSectionsCount(); i++) {
            buffer.put((byte) 1); buffer.putShort((short) (level.getSectionYFromSectionIndex(i) * 16)); buffer.putShort((short) 1);
            buffer.putInt(i); buffer.putFloat(i + 0.5F);
            for (int direction = 0; direction < 6; direction++) { buffer.putShort((short) 1); buffer.putShort((short) -1); }
            buffer.put((byte) 0);
        }
        var data = new CompoundTag(); data.putInt("sectionCount", level.getSectionsCount()); data.putByteArray("chunkRadData", Arrays.copyOf(buffer.array(), buffer.position()));
        var root = new CompoundTag(); root.put("hbmRadDataNT", data); return root;
    }

    private static void assertOptionalNtSourceData(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, OptionalRadiationParityScope scope) {
        var data = scope.ntData.get(new com.hbm.util.fauxpointtwelve.ChunkCoordIntPair(chunk.getPos().x, chunk.getPos().z));
        check(data != null && scope.ntWorld.activePockets.size() == level.getSectionsCount(), "NT commits exactly the active source pockets for this dimension");
        for (int i = 0; i < level.getSectionsCount(); i++) {
            int y = level.getSectionYFromSectionIndex(i) * 16; var section = data.getForYLevel(y);
            check(section != null && section.parent == data && section.yLevel == y && section.pockets.length == 1, "NT source parents and negative/top section coordinates are retained");
            var pocket = section.pockets[0];
            check(pocket.parent == section && pocket.index == i && pocket.radiation == i + 0.5F && scope.ntWorld.activePockets.contains(pocket), "NT source scalar/index/active identity is exact");
            for (var links : pocket.connectionIndices) check(links.equals(List.of(-1)), "NT six source-direction links keep deferred-neighbor sentinel");
        }
    }

    private static void drainOptionalRadiationTasks(ServerLevel level) {
        var done = new java.util.concurrent.atomic.AtomicBoolean();
        level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount(), () -> done.set(true)));
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
        level.getServer().managedBlock(() -> done.get() || System.nanoTime() > deadline);
        check(done.get(), "native server task marker follows optional data imports");
    }

    private static final class OptionalRadiationObservedMap<K, V> extends HashMap<K, V> {
        private final ServerLevel level;
        private final java.util.concurrent.atomic.AtomicInteger offThreadMutations = new java.util.concurrent.atomic.AtomicInteger();
        private OptionalRadiationObservedMap(ServerLevel level) { this.level = level; }
        @Override public V put(K key, V value) {
            if (!level.getServer().isSameThread()) offThreadMutations.incrementAndGet();
            return super.put(key, value);
        }
    }

    private static final class OptionalRadiationParityScope implements AutoCloseable {
        private final ServerLevel level;
        private final com.hbm.handler.radiation.ChunkRadiationHandler3D threeD = new com.hbm.handler.radiation.ChunkRadiationHandler3D();
        private final com.hbm.handler.radiation.ChunkRadiationHandlerNT nt = new com.hbm.handler.radiation.ChunkRadiationHandlerNT();
        private final OptionalRadiationObservedMap<com.hbm.util.fauxpointtwelve.ChunkCoordIntPair, Float[]> threeDData;
        private final OptionalRadiationObservedMap<com.hbm.util.fauxpointtwelve.ChunkCoordIntPair, com.hbm.handler.radiation.ChunkRadiationHandlerNT.ChunkRadiationStorage> ntData;
        private final com.hbm.handler.radiation.ChunkRadiationHandlerNT.WorldRadiationData ntWorld;
        private final Map<net.minecraft.world.level.Level, com.hbm.handler.radiation.ChunkRadiationHandlerNT.WorldRadiationData> ntWorlds;
        private final com.hbm.handler.radiation.ChunkRadiationHandlerNT.WorldRadiationData previousNt;
        @SuppressWarnings("unchecked")
        private OptionalRadiationParityScope(ServerLevel level) throws Exception {
            this.level = level;
            threeDData = new OptionalRadiationObservedMap<>(level); ntData = new OptionalRadiationObservedMap<>(level);
            var carrier = new com.hbm.handler.radiation.ChunkRadiationHandler3D.ThreeDimRadiationPerWorld(); carrier.radiation = threeDData;
            var map = threeD.getClass().getDeclaredField("perWorld"); map.setAccessible(true);
            ((Map<net.minecraft.world.level.Level, com.hbm.handler.radiation.ChunkRadiationHandler3D.ThreeDimRadiationPerWorld>) map.get(threeD)).put(level, carrier);
            var worldField = nt.getClass().getDeclaredField("worldMap"); worldField.setAccessible(true);
            ntWorlds = (Map<net.minecraft.world.level.Level, com.hbm.handler.radiation.ChunkRadiationHandlerNT.WorldRadiationData>) worldField.get(null);
            ntWorld = new com.hbm.handler.radiation.ChunkRadiationHandlerNT.WorldRadiationData(level); ntWorld.data = ntData;
            previousNt = ntWorlds.put(level, ntWorld);
        }
        @Override public void close() {
            try { drainOptionalRadiationTasks(level); }
            finally { ntWorlds.remove(level); if (previousNt != null) ntWorlds.put(level, previousNt); }
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleImportWorkerBaseline")
    public static void simpleRadiationBackgroundChunkImportTouchesSavedDataOnlyOnServer(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new SimpleImportParityScope(level)) {
            var tag = new CompoundTag(); tag.putFloat(com.hbm.ntm.radiation.ChunkRadiationManager.LEGACY_CHUNK_NBT_KEY, 123.25F);
            var worker = java.util.concurrent.CompletableFuture.runAsync(() -> com.hbm.ntm.radiation.ChunkRadiationManager.loadChunkData(level, pos, tag));
            worker.get(2, java.util.concurrent.TimeUnit.SECONDS);
            check(scope.data.offThreadAccesses.get() == 0, "background chunk-data import must not access world SavedData off server thread");
            check(!scope.data.contains(pos), "worker returns without applying queued world state");
            tag.putFloat(com.hbm.ntm.radiation.ChunkRadiationManager.LEGACY_CHUNK_NBT_KEY, 999F);
            scope.drainServerTasks();
            check(scope.data.get(pos) == 123.25F && scope.data.offThreadAccesses.get() == 0, "server task commits captured scalar and ignores caller NBT changes");
        }
        HbmNtm.LOGGER.info("SIMPLE_IMPORT_BACKGROUND_CAPTURE_AND_SERVER_COMMIT"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleImportLegacyWorkerBaseline")
    public static void simpleRadiationLegacyFacadeBackgroundImportUsesSameServerBoundary(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var chunk = level.getChunkAt(pos);
        try (var scope = new SimpleImportParityScope(level)) {
            var tag = new CompoundTag(); tag.putFloat(com.hbm.ntm.radiation.ChunkRadiationManager.LEGACY_CHUNK_NBT_KEY, 456.5F);
            var callback = new com.hbm.handler.radiation.ChunkRadiationHandlerSimple();
            var event = new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, tag, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK);
            java.util.concurrent.CompletableFuture.runAsync(() -> callback.receiveChunkLoad(event)).get(2, java.util.concurrent.TimeUnit.SECONDS);
            check(scope.data.offThreadAccesses.get() == 0 && !scope.data.contains(chunk.getPos()), "retained facade must not bypass shared server-state import ownership");
            scope.drainServerTasks();
            check(scope.data.get(chunk.getPos()) == 456.5F, "legacy callback reaches real modern SavedData only after native server task drain");
        }
        HbmNtm.LOGGER.info("SIMPLE_IMPORT_LEGACY_FACADE_SERVER_COMMIT"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleImportMainThreadControl")
    public static void simpleRadiationMainThreadImportsKeepExistingValueMissingKeyAndClearProtection(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new SimpleImportParityScope(level)) {
            com.hbm.ntm.radiation.ChunkRadiationManager.loadLegacyChunkRadiation(level, pos, 123F);
            check(scope.data.get(pos) == 123F, "same-thread import is still immediate");
            com.hbm.ntm.radiation.ChunkRadiationManager.loadLegacyChunkRadiation(level, pos, 987F);
            check(scope.data.get(pos) == 123F, "existing global SavedData stays authoritative over chunk key");
            var missing = new net.minecraft.world.level.ChunkPos(pos.x + 100, pos.z + 100);
            com.hbm.ntm.radiation.ChunkRadiationManager.loadChunkData(level, missing, new CompoundTag());
            check(!scope.data.contains(missing), "absent chunk numeric key does not invent zero entry");
            com.hbm.ntm.radiation.ChunkRadiationManager.clear(level);
            com.hbm.ntm.radiation.ChunkRadiationManager.loadLegacyChunkRadiation(level, pos, 123F);
            check(scope.data.legacyChunkImportsSuppressed() && !scope.data.contains(pos), "same-thread clear preserves the persistent import tombstone");
            var restored = com.hbm.ntm.radiation.RadiationSavedData.load(scope.data.save(new CompoundTag()));
            check(restored.legacyChunkImportsSuppressed() && !restored.contains(pos), "native SavedData serialization retains clear protection without old-world loading");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleImportAllEntryPoints")
    public static void simpleRadiationAllPublicImportEntrypointsCommitCapturedValuesOnServer(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(3, 4, 3)));
        for (int route = 0; route < 4; route++) {
            try (var scope = new SimpleImportParityScope(level)) {
                float value = 105.25F + route; int selected = route;
                var tag = new CompoundTag(); tag.putFloat(com.hbm.ntm.radiation.ChunkRadiationManager.LEGACY_CHUNK_NBT_KEY, value);
                var event = new net.minecraftforge.event.level.ChunkDataEvent.Load(chunk, tag, net.minecraft.world.level.chunk.ChunkStatus.ChunkType.LEVELCHUNK);
                java.util.concurrent.CompletableFuture.runAsync(() -> {
                    switch (selected) {
                        case 0 -> com.hbm.ntm.radiation.ChunkRadiationManager.loadLegacyChunkRadiation(level, chunk.getPos(), value);
                        case 1 -> com.hbm.ntm.event.CommonForgeEvents.onChunkDataLoad(event);
                        case 2 -> new com.hbm.handler.radiation.ChunkRadiationManager().onChunkLoad(event);
                        case 3 -> new com.hbm.handler.radiation.ChunkRadiationHandlerSimple().receiveChunkLoad(event);
                        default -> throw new AssertionError();
                    }
                }).get(2, java.util.concurrent.TimeUnit.SECONDS);
                check(scope.data.offThreadAccesses.get() == 0 && !scope.data.contains(chunk.getPos()), "every actual public reader stops at the shared server ownership boundary route=" + route);
                tag.putFloat(com.hbm.ntm.radiation.ChunkRadiationManager.LEGACY_CHUNK_NBT_KEY, -999F);
                scope.drainServerTasks();
                check(scope.data.get(chunk.getPos()) == value && scope.data.offThreadAccesses.get() == 0, "queued public route commits its detached scalar on server route=" + route);
            }
        }
        HbmNtm.LOGGER.info("SIMPLE_IMPORT_PUBLIC_ROUTES=4"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleImportQueuedGates")
    public static void simpleRadiationQueuedImportsCannotUndoClearWritesOrDiffusion(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        for (int mode = 0; mode < 3; mode++) {
            try (var scope = new SimpleImportParityScope(level)) {
                java.util.concurrent.CompletableFuture.runAsync(() -> com.hbm.ntm.radiation.ChunkRadiationManager.loadLegacyChunkRadiation(level, pos, 456F))
                        .get(2, java.util.concurrent.TimeUnit.SECONDS);
                check(scope.data.offThreadAccesses.get() == 0 && !scope.data.contains(pos), "queued import has not yet observed or changed world state");
                if (mode == 0) com.hbm.ntm.radiation.ChunkRadiationManager.clear(level);
                else if (mode == 1) com.hbm.ntm.radiation.ChunkRadiationManager.setRadiation(level, pos.getMiddleBlockPosition(level.getMinBuildHeight() + 1), 789F);
                else { scope.data.set(pos, 1000F); scope.data.updateDiffusion(level, Float.MAX_VALUE); }
                var expected = scope.data.save(new CompoundTag());
                scope.drainServerTasks();
                check(scope.data.save(new CompoundTag()).equals(expected), "import rechecks persistent suppression/existing global entry after main-thread operation mode=" + mode);
                if (mode == 0) {
                    check(scope.data.legacyChunkImportsSuppressed() && !scope.data.contains(pos), "queued pre-clear data never resurrects cleared radiation");
                    var restored = com.hbm.ntm.radiation.RadiationSavedData.load(scope.data.save(new CompoundTag()));
                    check(restored.legacyChunkImportsSuppressed() && !restored.contains(pos), "clear protection remains native persistent state");
                }
                check(scope.data.offThreadAccesses.get() == 0, "no queued import stage touches world data outside server thread");
            }
        }
        HbmNtm.LOGGER.info("SIMPLE_IMPORT_POST_QUEUE_GATES=3"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleImportScalarTypes")
    public static void simpleRadiationQueuedNumericTagsRetainSourceClampAndMissingTypeBoundary(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var origin = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        var values = List.<net.minecraft.nbt.Tag>of(net.minecraft.nbt.ByteTag.valueOf((byte) 7), net.minecraft.nbt.ShortTag.valueOf((short) -3),
                net.minecraft.nbt.IntTag.valueOf(42), net.minecraft.nbt.LongTag.valueOf(1234567890123L), net.minecraft.nbt.FloatTag.valueOf(0F),
                net.minecraft.nbt.FloatTag.valueOf(-0F), net.minecraft.nbt.FloatTag.valueOf(12.25F), net.minecraft.nbt.FloatTag.valueOf(-1F),
                net.minecraft.nbt.FloatTag.valueOf(100001F), net.minecraft.nbt.FloatTag.valueOf(Float.NaN), net.minecraft.nbt.FloatTag.valueOf(Float.POSITIVE_INFINITY),
                net.minecraft.nbt.FloatTag.valueOf(Float.NEGATIVE_INFINITY), net.minecraft.nbt.DoubleTag.valueOf(91.125D),
                net.minecraft.nbt.StringTag.valueOf("91.125"), new net.minecraft.nbt.ListTag(), new CompoundTag());
        try (var scope = new SimpleImportParityScope(level)) {
            for (int i = 0; i < values.size(); i++) {
                var tag = new CompoundTag(); tag.put(com.hbm.ntm.radiation.ChunkRadiationManager.LEGACY_CHUNK_NBT_KEY, values.get(i));
                var pos = new net.minecraft.world.level.ChunkPos(origin.x + 100 + i, origin.z - 100);
                java.util.concurrent.CompletableFuture.runAsync(() -> com.hbm.ntm.radiation.ChunkRadiationManager.loadChunkData(level, pos, tag)).get(2, java.util.concurrent.TimeUnit.SECONDS);
            }
            check(scope.data.entriesSnapshot().isEmpty() && scope.data.offThreadAccesses.get() == 0, "scalar decoding touches no SavedData until native server task commit");
            scope.drainServerTasks();
            for (int i = 0; i < values.size(); i++) {
                var pos = new net.minecraft.world.level.ChunkPos(origin.x + 100 + i, origin.z - 100);
                boolean numeric = values.get(i) instanceof net.minecraft.nbt.NumericTag;
                check(scope.data.contains(pos) == numeric, "existing numeric-only key contract is preserved after async capture type=" + values.get(i).getClass().getSimpleName());
                if (numeric) {
                    float value = ((net.minecraft.nbt.NumericTag) values.get(i)).getAsFloat();
                    float expected = value < 0F ? 0F : value > 100000F ? 100000F : value;
                    check(Float.floatToRawIntBits(scope.data.raw(pos)) == Float.floatToRawIntBits(expected), "source/get-set clamp and NaN/signed-zero semantics unchanged by thread handoff");
                }
            }
        }
        HbmNtm.LOGGER.info("SIMPLE_IMPORT_NUMERIC_AND_REJECTED_TAGS=16"); helper.succeed();
    }

    private static final class SimpleImportParityScope implements AutoCloseable {
        private final ServerLevel level;
        private final com.hbm.ntm.radiation.RadiationSavedData previous;
        private final SimpleImportObservedData data;
        private SimpleImportParityScope(ServerLevel level) {
            this.level = level;
            check(com.hbm.ntm.config.RadiationConfig.chunkRadiationEnabled() && !com.hbm.ntm.config.RadiationConfig.prismRadiationEnabled(), "source controls retain the existing default Simple selection without changing user configuration");
            previous = level.getDataStorage().computeIfAbsent(com.hbm.ntm.radiation.RadiationSavedData::load,
                    com.hbm.ntm.radiation.RadiationSavedData::new, com.hbm.ntm.radiation.RadiationSavedData.DATA_NAME);
            data = new SimpleImportObservedData(level); level.getDataStorage().set(com.hbm.ntm.radiation.RadiationSavedData.DATA_NAME, data);
        }
        private void drainServerTasks() {
            var done = new java.util.concurrent.atomic.AtomicBoolean();
            level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount(), () -> done.set(true)));
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
            level.getServer().managedBlock(() -> done.get() || System.nanoTime() > deadline);
            check(done.get(), "native server task pump reaches marker after queued imports");
        }
        @Override public void close() {
            try { drainServerTasks(); }
            finally { level.getDataStorage().set(com.hbm.ntm.radiation.RadiationSavedData.DATA_NAME, previous); }
        }
    }

    private static final class SimpleImportObservedData extends com.hbm.ntm.radiation.RadiationSavedData {
        private final ServerLevel level;
        private final java.util.concurrent.atomic.AtomicInteger offThreadAccesses = new java.util.concurrent.atomic.AtomicInteger();
        private SimpleImportObservedData(ServerLevel level) { this.level = level; }
        private void observe() { if (!level.getServer().isSameThread()) offThreadAccesses.incrementAndGet(); }
        @Override public boolean legacyChunkImportsSuppressed() { observe(); return super.legacyChunkImportsSuppressed(); }
        @Override public boolean contains(net.minecraft.world.level.ChunkPos pos) { observe(); return super.contains(pos); }
        @Override public void loadChunk(net.minecraft.world.level.ChunkPos pos, float radiation) { observe(); super.loadChunk(pos, radiation); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadPendingBaseline")
    public static void prismDataLoadLeavesMissingResistancePendingUntilServerUse(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new PrismLoadParityScope(level)) {
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, pos, new CompoundTag());
            var sections = scope.sections(pos);
            check(sections.length == level.getSectionsCount(), "PRISM parse retains the current dimension height");
            for (int i = 0; i < sections.length; i++) {
                check(scope.flag(sections[i], "needsRebuild"), "data-read callback must not query loaded world to compute missing resistance section=" + i);
                check(scope.scalar(sections[i], "radiation") == 0F, "missing source section starts with zero radiation");
                for (String axis : List.of("xResist", "yResist", "zResist")) for (float resistance : scope.axis(sections[i], axis)) check(resistance == 0F, "read phase only decodes; resistance belongs to server rebuild");
            }
        }
        HbmNtm.LOGGER.info("PRISM_LOAD_PARSE_ONLY_SECTIONS={}", level.getSectionsCount()); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadPendingSaveBaseline")
    public static void prismDataSaveDoesNotPublishUncomputedResistanceAsComplete(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new PrismLoadParityScope(level)) {
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, pos, new CompoundTag());
            var output = new CompoundTag(); output.putString("other_mod_state", "preserved");
            for (int i = 0; i < level.getSectionsCount(); i++) output.putBoolean("hfr_prism_exists_" + i, true);
            com.hbm.ntm.radiation.ChunkRadiationManager.savePrismChunkData(level, pos, output);
            check(output.getString("other_mod_state").equals("preserved"), "saving only owns PRISM data");
            for (int i = 0; i < level.getSectionsCount(); i++) check(!output.contains("hfr_prism_exists_" + i), "saving before server rebuild cannot mark an uncomputed section complete i=" + i);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadSourceNbt")
    public static void prismDataLoadRetainsEverySourceSavedScalarAndResistanceBit(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new PrismLoadParityScope(level)) {
            var input = new CompoundTag();
            for (int i = 0; i < level.getSectionsCount(); i++) {
                input.putBoolean("hfr_prism_exists_" + i, true);
                input.putFloat("hfr_prism_radiation_" + i, i % 5 == 0 ? Float.NaN : i % 5 == 1 ? Float.POSITIVE_INFINITY : -1000.25F + i);
                for (String axis : List.of("x", "y", "z")) for (int j = 0; j < 16; j++) {
                    float value = ((i * 16 + j) * 0.125F - 70F) * (axis.equals("y") ? -1F : 1F);
                    input.putFloat("hfr_prism_resistance_" + axis + "_" + j + "_" + i, value);
                }
            }
            var before = input.copy();
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, pos, input);
            var output = new CompoundTag(); com.hbm.ntm.radiation.ChunkRadiationManager.savePrismChunkData(level, pos, output);
            for (String key : before.getAllKeys()) {
                boolean same = before.get(key) instanceof net.minecraft.nbt.FloatTag
                        ? Float.floatToRawIntBits(before.getFloat(key)) == Float.floatToRawIntBits(output.getFloat(key))
                        : before.get(key).equals(output.get(key));
                check(same, "complete native source fields survive exact load/save without clamping or rebuild: " + key);
                check(before.get(key) instanceof net.minecraft.nbt.FloatTag
                                ? Float.floatToRawIntBits(before.getFloat(key)) == Float.floatToRawIntBits(input.getFloat(key))
                                : before.get(key).equals(input.get(key)), "loading never mutates caller-owned chunk NBT key=" + key);
            }
            for (var section : scope.sections(pos)) check(!scope.flag(section, "needsRebuild"), "already saved resistance is not scheduled as missing");
        }
        HbmNtm.LOGGER.info("PRISM_SAVED_RESISTANCE_FLOATS={}", level.getSectionsCount() * 49); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadInitialBudget")
    public static void prismDataFirstServerUpdateCompletesAllInitialResistanceBeforeDiffusion(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var first = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        var positions = List.of(first, new net.minecraft.world.level.ChunkPos(first.x + 1, first.z)); int rebuilt = 0;
        try (var scope = new PrismLoadParityScope(level)) {
            for (var pos : positions) {
                level.getChunk(pos.x, pos.z);
                check(level.hasChunk(pos.x, pos.z), "source rebuild controls use already loaded current chunks without unload/reload");
                com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, pos, new CompoundTag());
            }
            scope.update();
            for (var pos : positions) {
                var output = new CompoundTag(); com.hbm.ntm.radiation.ChunkRadiationManager.savePrismChunkData(level, pos, output);
                var sections = scope.sections(pos);
                for (int index = 0; index < sections.length; index++) {
                    check(!scope.flag(sections[index], "needsRebuild"), "first server pass completes initial imports beyond ordinary25maintenance budget");
                    assertPrismSourceResistance(level, pos, index, scope, sections[index]);
                    check(output.getBoolean("hfr_prism_exists_" + index) && output.getFloat("hfr_prism_radiation_" + index) == 0F, "only computed resistance is published after first server use");
                    rebuilt++;
                }
            }
        }
        check(rebuilt > 25, "test exceeds maintenance budget using two actual dimension chunks");
        HbmNtm.LOGGER.info("PRISM_INITIAL_REBUILT_SECTIONS={}", rebuilt); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadSetBeforeTick")
    public static void prismDataDirectSetCompletesOnlyTargetResistanceAndRetainsSourceValue(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var chunkPos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new PrismLoadParityScope(level)) {
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, chunkPos, new CompoundTag());
            var pos = new BlockPos(chunkPos.getMinBlockX() + 1, level.getMinBuildHeight() + 1, chunkPos.getMinBlockZ() + 1);
            com.hbm.ntm.radiation.ChunkRadiationManager.setPrismRadiation(level, pos, 3210.25F);
            var sections = scope.sections(chunkPos); int target = level.getSectionIndex(pos.getY());
            var output = new CompoundTag(); com.hbm.ntm.radiation.ChunkRadiationManager.savePrismChunkData(level, chunkPos, output);
            for (int i = 0; i < sections.length; i++) {
                check(scope.flag(sections[i], "needsRebuild") == (i != target), "set finalizes target only, without prematurely touching other parsed sections");
                check(output.contains("hfr_prism_exists_" + i) == (i == target), "only ready target can persist completed data before normal update");
            }
            assertPrismSourceResistance(level, chunkPos, target, scope, sections[target]);
            check(scope.scalar(sections[target], "radiation") == 3210.25F && output.getFloat("hfr_prism_radiation_" + target) == 3210.25F,
                    "first direct write preserves exact supplied radiation after initial resistance computation");
        }
        HbmNtm.LOGGER.info("PRISM_SET_FINALIZED_ONE_SECTION"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadWorkerParse")
    public static void prismDataBackgroundReadCompletesWithoutServerChunkQueries(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        try (var scope = new PrismLoadParityScope(level)) {
            var backgroundThread = new java.util.concurrent.atomic.AtomicReference<Thread>();
            var task = java.util.concurrent.CompletableFuture.runAsync(() -> {
                backgroundThread.set(Thread.currentThread());
                com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, pos, new CompoundTag());
            });
            task.get(2, java.util.concurrent.TimeUnit.SECONDS);
            check(backgroundThread.get() != Thread.currentThread(), "actual read call ran outside server thread");
            for (var section : scope.sections(pos)) check(scope.flag(section, "needsRebuild"), "background parser publishes only uncomputed initial state");
        }
        HbmNtm.LOGGER.info("PRISM_BACKGROUND_PARSE_COMPLETED"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "prismLoadFirstDiffusion")
    public static void prismDataFirstDiffusionMatchesCompleteSourceResistanceWithoutZeroArrayLeakage(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var first = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new BlockPos(3, 4, 3)));
        var second = new net.minecraft.world.level.ChunkPos(first.x + 1, first.z); level.getChunk(second.x, second.z);
        int sourceIndex = level.getSectionsCount() / 2;
        var sourceComplete = prismCompleteSourceInput(level, first); sourceComplete.putFloat("hfr_prism_radiation_" + sourceIndex, 10000F);
        var targetComplete = prismCompleteSourceInput(level, second); Map<Long, CompoundTag> reference;
        try (var scope = new PrismLoadParityScope(level)) {
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, first, sourceComplete);
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, second, targetComplete);
            scope.update(); reference = scope.savedSnapshot();
        }
        try (var scope = new PrismLoadParityScope(level)) {
            var partial = sourceComplete.copy();
            for (int i = 0; i < level.getSectionsCount(); i++) if (i != sourceIndex) partial.remove("hfr_prism_exists_" + i);
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, first, partial);
            com.hbm.ntm.radiation.ChunkRadiationManager.loadPrismChunkData(level, second, new CompoundTag());
            scope.update();
            check(scope.savedSnapshot().equals(reference), "first diffusion with initial missing resistance matches complete source resistance, across vertical/horizontal targets, attenuation, loss and native dimension bounds");
        }
        HbmNtm.LOGGER.info("PRISM_INITIAL_DIFFUSION_MATCHES_COMPLETE_SOURCE"); helper.succeed();
    }

    private static CompoundTag prismCompleteSourceInput(ServerLevel level, net.minecraft.world.level.ChunkPos pos) {
        var input = new CompoundTag();
        for (int i = 0; i < level.getSectionsCount(); i++) {
            var source = new com.hbm.handler.radiation.ChunkRadiationHandlerPRISM.SubChunk()
                    .rebuild(level, pos.getMinBlockX(), level.getSectionYFromSectionIndex(i) * 16, pos.getMinBlockZ());
            input.putBoolean("hfr_prism_exists_" + i, true); input.putFloat("hfr_prism_radiation_" + i, 0F);
            for (int j = 0; j < 16; j++) {
                input.putFloat("hfr_prism_resistance_x_" + j + "_" + i, source.xResist[j]);
                input.putFloat("hfr_prism_resistance_y_" + j + "_" + i, source.yResist[j]);
                input.putFloat("hfr_prism_resistance_z_" + j + "_" + i, source.zResist[j]);
            }
        }
        return input;
    }

    private static void assertPrismSourceResistance(ServerLevel level, net.minecraft.world.level.ChunkPos pos, int index,
            PrismLoadParityScope scope, Object actual) throws Exception {
        var section = level.getChunk(pos.x, pos.z).getSection(index); var xResist = new float[16]; var yResist = new float[16]; var zResist = new float[16]; int checksum = 0;
        int baseY = level.getSectionYFromSectionIndex(index) * 16;
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            var state = section.getBlockState(x, y, z); if (state.isAir()) continue;
            // Literal old source uses chunk X for both query X and query Z.
            var query = new BlockPos(pos.getMinBlockX() + x, baseY + y, pos.getMinBlockX() + z);
            float resistance = Math.min(state.getExplosionResistance(level, query, null), 100F);
            xResist[x] += resistance; yResist[y] += resistance; zResist[z] += resistance;
            checksum += net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(state.getBlock());
        }
        check(Arrays.equals(xResist, scope.axis(actual, "xResist")) && Arrays.equals(yResist, scope.axis(actual, "yResist"))
                        && Arrays.equals(zResist, scope.axis(actual, "zResist")) && (int) scope.value(actual, "checksum") == checksum,
                "shared initial rebuild retains source axis sums, resistance100cap, legacy Z-query base and checksum at dimension section=" + index);
    }

    private static final class PrismLoadParityScope implements AutoCloseable {
        private final ServerLevel level;
        private final Class<?> runtime;
        private final Map<Object, Object> worlds;
        private final Object previous;
        @SuppressWarnings("unchecked")
        private PrismLoadParityScope(ServerLevel level) throws Exception {
            this.level = level; runtime = Class.forName("com.hbm.ntm.radiation.PrismChunkRadiationHandler");
            var field = runtime.getDeclaredField("PER_LEVEL"); field.setAccessible(true); worlds = (Map<Object, Object>) field.get(null);
            previous = worlds.remove(level.dimension());
            check(com.hbm.ntm.config.RadiationConfig.chunkRadiationEnabled(), "test uses existing enabled chunk-radiation flag without rewriting user config");
        }
        private Object[] sections(net.minecraft.world.level.ChunkPos pos) throws Exception {
            var world = worlds.get(level.dimension()); check(world != null, "real shared runtime owns the parsed dimension");
            var field = world.getClass().getDeclaredField("radiation"); field.setAccessible(true);
            return (Object[]) ((Map<?, ?>) field.get(world)).get(pos.toLong());
        }
        private Object value(Object section, String name) throws Exception {
            var field = section.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(section);
        }
        private boolean flag(Object section, String name) throws Exception { return (boolean) value(section, name); }
        private float scalar(Object section, String name) throws Exception { return (float) value(section, name); }
        private float[] axis(Object section, String name) throws Exception { return (float[]) value(section, name); }
        private void update() throws Exception {
            var method = runtime.getDeclaredMethod("updateSystem", ServerLevel.class, int.class); method.setAccessible(true); method.invoke(null, level, 1);
        }
        private Map<Long, CompoundTag> savedSnapshot() throws Exception {
            var world = worlds.get(level.dimension()); var field = world.getClass().getDeclaredField("radiation"); field.setAccessible(true);
            var result = new HashMap<Long, CompoundTag>();
            for (var key : ((Map<?, ?>) field.get(world)).keySet()) {
                var tag = new CompoundTag(); com.hbm.ntm.radiation.ChunkRadiationManager.savePrismChunkData(level, new net.minecraft.world.level.ChunkPos((long) key), tag);
                result.put((long) key, tag);
            }
            return result;
        }
        @Override public void close() { worlds.remove(level.dimension()); if (previous != null) worlds.put(level.dimension(), previous); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "subChunkSourceKeys")
    public static void subChunkKeysMatchActualLegacySourceAcrossNamespacesAndMutation(GameTestHelper helper) {
        var rows = com.google.gson.JsonParser.parseString(SubChunkKeySourceFixtures.ROWS).getAsJsonArray();
        check(rows.size() == 4096, "actual compiled source fixture has every edge and random row");
        for (var element : rows) {
            var row = element.getAsJsonArray(); int x = row.get(0).getAsInt(), z = row.get(1).getAsInt(), y = row.get(2).getAsInt();
            int hash = row.get(3).getAsInt(), after = row.get(4).getAsInt();
            var old = new com.hbm.util.SubChunkKey(x, z, y); var bridge = new com.hbm.ntm.util.SubChunkKey(x, z, y);
            var core = new com.hbm.ntm.world.SubChunkKey(x, z, y);
            check(old.hashCode() == hash && bridge.hashCode() == hash && core.hashCode() == hash, "three carriers match actual old 32-bit hash including overflow");
            check(old.equals(new com.hbm.util.SubChunkKey(new com.hbm.util.fauxpointtwelve.ChunkCoordIntPair(x, z), y))
                            && bridge.equals(new com.hbm.ntm.util.SubChunkKey(new com.hbm.util.fauxpointtwelve.ChunkCoordIntPair(x, z), y))
                            && core.equals(new com.hbm.ntm.world.SubChunkKey(new net.minecraft.world.level.ChunkPos(x, z), y)), "source pair constructors preserve coordinate identity");
            check(!old.equals(bridge) && !bridge.equals(old) && !old.equals(core) && !old.equals(null) && !core.equals(new Object()), "namespace key equality stays in its recorded source domain");
            check(old.getChunkXPos() == x && old.getChunkZPos() == z && old.getSubY() == y
                            && old.getPos().chunkXPos == x && old.getPos().chunkZPos == z
                            && bridge.getPos().chunkXPos == x && bridge.getPos().chunkZPos == z
                            && old.modern().equals(core) && bridge.modern().equals(core), "source getters and explicit modern copies keep signed coordinates");
            check(old.update(z, y, x) == old && bridge.update(z, y, x) == bridge && core.update(z, y, x) == core, "all key updates retain their mutable return identity");
            check(old.hashCode() == after && bridge.hashCode() == after && core.hashCode() == after
                            && old.getChunkXPos() == z && old.getChunkZPos() == y && old.getSubY() == x, "actual old update/getters and hash remain aligned");
        }
        for (int coordinate : new int[]{-33, -32, -17, -16, -1, 0, 1, 15, 16, 17, 31, 32}) {
            var pos = new BlockPos(coordinate, coordinate, coordinate);
            var old = com.hbm.util.SubChunkKey.ofBlock(pos); var core = com.hbm.ntm.world.SubChunkKey.ofBlock(pos);
            int section = Math.floorDiv(coordinate, 16);
            check(old.getSubY() == section && old.getChunkXPos() == section && old.getChunkZPos() == section
                            && old.modern().equals(core) && old.containsBlock(pos) && core.containsBlock(pos), "negative block coordinates use floor division, not truncation or an absolute section-array index");
        }
        HbmNtm.LOGGER.info("SUBCHUNK_KEY_OLD_SOURCE_CONTROLS=4096 NAMESPACES=3"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "subChunkNativeHeightStates")
    public static void subChunkSnapshotsReadNegativeAndTopSectionsWithExactNativeStates(GameTestHelper helper) {
        var level = helper.getLevel(); check(level.getMinSection() < 0 && level.getMaxBuildHeight() > 256, "fixture covers both expanded world boundaries");
        int cells = 0;
        for (int section : new int[]{level.getMinSection() + 1, level.getMaxSection() - 1}) {
            try (var grid = new SubChunkParityGrid(helper, section)) {
                var key = com.hbm.ntm.world.SubChunkKey.ofBlock(grid.root);
                var core = com.hbm.ntm.world.SubChunkSnapshot.getSnapshot(level, key, false);
                var old = com.hbm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.util.SubChunkKey.ofBlock(grid.root), false);
                var bridge = com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.ntm.util.SubChunkKey.ofBlock(grid.root), false);
                check(core != com.hbm.ntm.world.SubChunkSnapshot.EMPTY && !old.isEmpty() && !bridge.isEmpty(), "valid expanded-height sections are actual nonempty snapshots");
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    var expected = grid.expected[x][y][z]; var worldPos = grid.root.offset(x, y, z);
                    check(core.getBlockState(x, y, z) == expected && old.getBlockState(x, y, z) == expected && bridge.getBlockState(x, y, z) == expected,
                            "snapshot local order/axis/native state is exact at " + worldPos);
                    check(core.getBlockState(worldPos) == expected && old.getBlock(worldPos) == expected.getBlock()
                                    && old.getBlock(x, y, z) == expected.getBlock() && bridge.getBlock(x, y, z) == expected.getBlock(), "negative/top global coordinates and source Block-only view agree");
                    cells++;
                }
                check(core.nonAirBlockCount() == 3584 && core.blockStateCounts().equals(grid.nonAirCounts)
                                && old.blockStateCounts().equals(grid.nonAirCounts) && bridge.nonAirBlockCount() == 3584, "same-block axis variants remain distinct in copied palettes");
            }
        }
        check(cells == 8192, "both complete16cubedsections exercised");
        HbmNtm.LOGGER.info("SUBCHUNK_NATIVE_STATE_CELLS=8192 VIEWS=3"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "subChunkImmutableSnapshot")
    public static void subChunkSnapshotsRemainIndependentOfWorldChangesAndExportedArrays(GameTestHelper helper) {
        var level = helper.getLevel();
        try (var grid = new SubChunkParityGrid(helper, level.getMinSection() + 1)) {
            var key = com.hbm.ntm.world.SubChunkKey.ofBlock(grid.root);
            var snapshot = com.hbm.ntm.world.SubChunkSnapshot.getSnapshot(level, key, false);
            var old = com.hbm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.util.SubChunkKey.ofBlock(grid.root), false);
            var bridge = com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.ntm.util.SubChunkKey.ofBlock(grid.root), false);
            Arrays.fill(snapshot.dataCopy(), (short) 0); Arrays.fill(old.dataCopy(), (short) 0); Arrays.fill(bridge.dataCopy(), (short) 0);
            subChunkExpect(UnsupportedOperationException.class, () -> snapshot.paletteSnapshot().clear());
            grid.clear();
            check(com.hbm.ntm.world.SubChunkSnapshot.getSnapshot(level, key, false) == com.hbm.ntm.world.SubChunkSnapshot.EMPTY
                            && com.hbm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.util.SubChunkKey.ofBlock(grid.root), false) == com.hbm.util.SubChunkSnapshot.EMPTY
                            && com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.ntm.util.SubChunkKey.ofBlock(grid.root), false) == com.hbm.ntm.util.SubChunkSnapshot.EMPTY, "new native/facade snapshots observe emptied sections and preserve each EMPTY singleton");
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                var expected = grid.expected[x][y][z];
                check(snapshot.getBlockState(x, y, z) == expected && old.getBlock(x, y, z) == expected.getBlock()
                                && bridge.getBlockState(x, y, z) == expected, "existing snapshots retain every cell after actual world and exported-array mutation");
            }
        }
        HbmNtm.LOGGER.info("SUBCHUNK_IMMUTABLE_SNAPSHOT_CELLS=4096 VIEWS=3"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "subChunkSourceFailureBoundaries")
    public static void subChunkSnapshotsKeepLegacyUncheckedFailuresAndModernSafeBounds(GameTestHelper helper) {
        var level = helper.getLevel();
        try (var grid = new SubChunkParityGrid(helper, level.getMinSection() + 1)) {
            var key = com.hbm.ntm.world.SubChunkKey.ofBlock(grid.root);
            var core = com.hbm.ntm.world.SubChunkSnapshot.getSnapshot(level, key, false);
            var old = com.hbm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.util.SubChunkKey.ofBlock(grid.root), false);
            var bridge = com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(level, com.hbm.ntm.util.SubChunkKey.ofBlock(grid.root), false);
            check(core.getBlockState(16, 0, 0).isAir() && old.getBlock(16, 0, 0) == grid.expected[0][0][1].getBlock()
                            && bridge.getBlock(16, 0, 0) == grid.expected[0][0][1].getBlock(), "old local x16 aliases source next-Z index while native safe API rejects it");
            subChunkExpect(ArrayIndexOutOfBoundsException.class, () -> old.getBlock(0, 16, 0));
            subChunkExpect(ArrayIndexOutOfBoundsException.class, () -> bridge.getBlock(0, 16, 0));
            check(core.getBlockState(0, 16, 0).isAir(), "modern safe local Y stays bounded");
            for (int outside : new int[]{level.getMinSection() - 1, level.getMaxSection()}) {
                var invalid = new com.hbm.ntm.world.SubChunkKey(key.getChunkXPos(), key.getChunkZPos(), outside);
                check(com.hbm.ntm.world.SubChunkSnapshot.getSnapshot(level, invalid, false) == com.hbm.ntm.world.SubChunkSnapshot.EMPTY, "modern core safely rejects actual dimension section bounds");
                subChunkExpect(ArrayIndexOutOfBoundsException.class, () -> com.hbm.util.SubChunkSnapshot.getSnapshot(level,
                        new com.hbm.util.SubChunkKey(key.getChunkXPos(), key.getChunkZPos(), outside), false));
                subChunkExpect(ArrayIndexOutOfBoundsException.class, () -> com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(level,
                        new com.hbm.ntm.util.SubChunkKey(key.getChunkXPos(), key.getChunkZPos(), outside), false));
            }
        }
        var oldNull = subChunkExpect(NullPointerException.class, () -> com.hbm.util.SubChunkSnapshot.getSnapshot(null, null, false));
        var bridgeNull = subChunkExpect(NullPointerException.class, () -> com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(null, null, false));
        check(oldNull.getMessage().contains("getChunkSource") && bridgeNull.getMessage().contains("getChunkSource"), "source World-before-key dereference order is retained");
        subChunkExpect(NullPointerException.class, () -> com.hbm.util.SubChunkSnapshot.getSnapshot(level, null, false));
        subChunkExpect(NullPointerException.class, () -> com.hbm.ntm.util.SubChunkSnapshot.getSnapshot(level, null, false));
        check(com.hbm.ntm.world.SubChunkSnapshot.getSnapshot(null, null, false) == com.hbm.ntm.world.SubChunkSnapshot.EMPTY
                        && com.hbm.util.SubChunkSnapshot.EMPTY.getBlock(-1, Integer.MAX_VALUE, -1) == Blocks.AIR
                        && com.hbm.ntm.util.SubChunkSnapshot.EMPTY.getBlock(-1, Integer.MAX_VALUE, -1) == Blocks.AIR, "recorded modern null safety and old EMPTY fast path remain separate");
        HbmNtm.LOGGER.info("SUBCHUNK_SOURCE_BOUNDARIES_VERIFIED"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "subChunkDimensionFactories")
    public static void subChunkKeyFactoriesAndDiagnosticsUseActualDimensionSectionRange(GameTestHelper helper) {
        var level = helper.getLevel(); var first = new BlockPos(-17, level.getMinBuildHeight() - 48, -33);
        var last = new BlockPos(-17, level.getMaxBuildHeight() + 48, -33);
        var expected = new LinkedHashSet<Integer>();
        for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) expected.add(Math.floorDiv(y, 16));
        var old = com.hbm.util.SubChunkKey.betweenBuildHeight(level, first, last);
        var bridge = com.hbm.ntm.util.SubChunkKey.betweenBuildHeight(level, first, last);
        var core = com.hbm.ntm.world.SubChunkKey.betweenBuildHeight(level, first, last);
        check(old.size() == expected.size() && bridge.size() == expected.size() && core.size() == expected.size(), "all actual sections included exactly once, including negative and above255");
        var iterator = expected.iterator();
        for (int index = 0; index < core.size(); index++) {
            int section = iterator.next();
            check(old.get(index).getSubY() == section && bridge.get(index).getSubY() == section && core.get(index).getSectionY() == section
                            && old.get(index).getChunkXPos() == -2 && old.get(index).getChunkZPos() == -3
                            && old.get(index).modern().equals(core.get(index)) && bridge.get(index).modern().equals(core.get(index)), "dimension clamp and namespace conversion preserve actual Y coordinates and negative chunks");
        }
        var oldFirst = old.remove(0); old.add(oldFirst); var bridgeFirst = bridge.remove(0); bridge.add(bridgeFirst);
        check(old.size() == expected.size() && bridge.size() == expected.size(), "old namespace factory lists remain mutable");
        var anchor = com.hbm.ntm.world.SubChunkKey.ofBlock(helper.absolutePos(new BlockPos(3, 4, 3)));
        for (int section : new int[]{level.getMinSection() - 1, level.getMinSection(), level.getMaxSection() - 1, level.getMaxSection()}) {
            var key = new com.hbm.ntm.world.SubChunkKey(anchor.getChunkXPos(), anchor.getChunkZPos(), section);
            var status = com.hbm.ntm.world.SubChunkSnapshot.inspect(level, key, false, 0);
            boolean valid = expected.contains(section);
            check(status.validSection() == valid && (valid || status.detail().equals("section_out_of_bounds")), "readonly diagnostics applies current section bounds without old255 cap");
        }
        HbmNtm.LOGGER.info("SUBCHUNK_DIMENSION_FACTORY_SECTIONS={}", expected.size()); helper.succeed();
    }

    private static <T extends Throwable> T subChunkExpect(Class<T> type, Runnable action) {
        try { action.run(); } catch (Throwable error) {
            check(type.isInstance(error), "expected " + type.getSimpleName() + " but received " + error);
            return type.cast(error);
        }
        throw new AssertionError("Expected source failure " + type.getSimpleName());
    }

    private static final class SubChunkParityGrid implements AutoCloseable {
        private final ServerLevel level;
        private final BlockPos root;
        private final BlockState[][][] saved = new BlockState[16][16][16];
        private final BlockState[][][] expected = new BlockState[16][16][16];
        private final Map<BlockState, Integer> nonAirCounts = new HashMap<>();
        private SubChunkParityGrid(GameTestHelper helper, int sectionY) {
            level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
            root = new BlockPos(Math.floorDiv(anchor.getX(), 16) * 16, sectionY * 16, Math.floorDiv(anchor.getZ(), 16) * 16);
            var states = List.of(Blocks.AIR.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.GRANITE.defaultBlockState(),
                    Blocks.RED_WOOL.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState(),
                    Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                    Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y),
                    Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                var pos = root.offset(x, y, z); saved[x][y][z] = level.getBlockState(pos);
                var state = states.get((x + 2 * y + 3 * z) % states.size()); expected[x][y][z] = state;
                // Existing ore callbacks may outgas when removed directly to AIR.
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                level.setBlock(pos, state, Block.UPDATE_NONE);
                if (!state.isAir()) nonAirCounts.merge(state, 1, Integer::sum);
            }
        }
        private void clear() {
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) level.setBlock(root.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        }
        @Override public void close() {
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) if (saved[x][y][z] != null) level.setBlock(root.offset(x, y, z), saved[x][y][z], Block.UPDATE_NONE);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRandomSelectionBaseline")
    public static void falloutSelectionUsesLegacyRandomAndLeavesWorldStreamUntouched(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(falloutRandomRule(1D, false, false));
            for (long seed = 0; seed < 256; seed++) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                level.random.setSeed(seed + 19001L); com.hbm.config.FalloutConfigJSON.rand.setSeed(seed);
                var world = net.minecraft.util.RandomSource.create(seed + 19001L); var selection = new Random(seed);
                var expected = sourceFalloutRandomOutcome(selection, 1D, false);
                var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D);
                check(result.matched() && result.restrictDepth() && level.getBlockState(pos).is(expected), "source independent weighted outcome seed=" + seed);
                check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "real conversion consumes the shared legacy selection stream seed=" + seed);
                check(level.random.nextLong() == world.nextLong(), "no falloff means no world random draw from source selection seed=" + seed);
            }
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        HbmNtm.LOGGER.info("FALLOUT_SELECTION_STREAM_CONTROLS=256"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRandomChanceBaseline")
    public static void falloutPrimaryChanceAndMissingBranchKeepSourceFirstSuccessAndDelegateStream(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        var selected = new HashSet<Block>();
        try (var scope = new FalloutLogConfigScope()) {
            for (boolean missingSecondary : new boolean[]{false, true}) {
                var first = falloutRandomRule(0.37D, !missingSecondary, false);
                var fallback = falloutLogRule("minecraft:stone", null, "minecraft:diamond_block"); fallback.addProperty("restrictDepth", false);
                scope.custom(first, fallback);
                for (boolean delegate : new boolean[]{false, true}) for (long seed = 0; seed < 256; seed++) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    long selectionSeed = seed * 1000003L + 17L;
                    level.random.setSeed(seed + 31337L); com.hbm.config.FalloutConfigJSON.rand.setSeed(selectionSeed);
                    var world = net.minecraft.util.RandomSource.create(seed + 31337L); var selection = new Random(selectionSeed);
                    Block expected = sourceFalloutRandomOutcome(selection, 0.37D, missingSecondary);
                    boolean firstSuccess = expected != null;
                    if (!firstSuccess) { selection.nextInt(1); expected = Blocks.DIAMOND_BLOCK; }
                    selected.add(expected);
                    boolean matched, restricted;
                    if (delegate) {
                        var entry = com.hbm.config.FalloutConfigJSON.entries.get(0);
                        matched = entry.eval(level, pos, level.getBlockState(pos), 20D); restricted = entry.isSolid();
                    } else {
                        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D);
                        matched = result.matched(); restricted = result.restrictDepth();
                    }
                    check(matched && restricted == firstSuccess && level.getBlockState(pos).is(expected), "source branch/first success/depth retained seed=" + seed + " delegate=" + delegate);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "chance and selected branch share source stream, absent branch draws no weight");
                    check(level.random.nextLong() == world.nextLong(), "chance and rule continuation do not draw world RNG");
                }
            }
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        check(selected.containsAll(List.of(Blocks.STONE, Blocks.GOLD_BLOCK, Blocks.IRON_BLOCK, Blocks.EMERALD_BLOCK, Blocks.DIAMOND_BLOCK)), "varied source seeds exercise both weighted branches and absent-secondary fallback");
        HbmNtm.LOGGER.info("FALLOUT_CHANCE_BRANCH_STREAM_CONTROLS=1024"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRandomFalloffBaseline")
    public static void falloutGaussianFalloffKeepsWorldCacheSeparateFromSelection(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        int accepted = 0, skipped = 0;
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(falloutRandomRule(0.37D, true, true));
            for (long seed = 0; seed < 128; seed++) {
                level.random.setSeed(seed + 70001L); com.hbm.config.FalloutConfigJSON.rand.setSeed(seed + 82001L);
                var world = net.minecraft.util.RandomSource.create(seed + 70001L); var selection = new Random(seed + 82001L);
                for (int repeat = 0; repeat < 4; repeat++) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    boolean rejected = Math.abs(world.nextGaussian()) < Math.pow((95D - 100D * 0.9D) / (100D - 100D * 0.9D), 2D) * 3D;
                    Block expected = rejected ? Blocks.STONE : sourceFalloutRandomOutcome(selection, 0.37D, false);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 95D);
                    check(result.matched() == !rejected && result.restrictDepth() == !rejected && level.getBlockState(pos).is(expected), "literal source Gaussian precedes choice seed=" + seed + " repeat=" + repeat);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "falloff rejection consumes no selection; acceptance uses separate chance/weight stream");
                    check(level.random.nextLong() == world.nextLong(), "world Gaussian cache and following sequence stay exact across repeated conversions");
                    if (rejected) skipped++; else accepted++;
                }
            }
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        check(accepted > 0 && skipped > 0, "both Gaussian branches exercised");
        HbmNtm.LOGGER.info("FALLOUT_GAUSSIAN_STREAM_CONTROLS=512 ACCEPTED={} SKIPPED={}", accepted, skipped); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRandomReloadBaseline")
    public static void falloutSelectionStreamContinuesAcrossReloadDefaultsAndLegacyDelegates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        try (var scope = new FalloutLogConfigScope()) {
            check(com.hbm.config.FalloutConfigJSON.rand == com.hbm.ntm.radiation.LegacyFalloutConversions.legacySelectionRandom(), "old public random is exactly the library-owned source stream");
            var reference = new Random(18473L); com.hbm.config.FalloutConfigJSON.rand.setSeed(18473L);
            for (int index = 0; index < 128; index++) {
                boolean defaults = index % 4 == 0;
                if (defaults) {
                    var report = scope.initialize(); java.nio.file.Files.deleteIfExists(report.configFile()); scope.initialize();
                } else { scope.custom(falloutRandomRule(1D, false, false)); scope.initialize(); }
                Block input = defaults ? Blocks.OAK_LOG : Blocks.STONE;
                Block expected = defaults ? ModBlocks.WASTE_LOG.get() : sourceFalloutRandomOutcome(reference, 1D, false);
                if (defaults) reference.nextInt(1);
                level.setBlock(pos, input.defaultBlockState(), Block.UPDATE_NONE); level.random.setSeed(5731L);
                if ((index & 1) == 0) {
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D).matched(), "modern default/custom call succeeds after actual initialize");
                } else {
                    check(com.hbm.config.FalloutConfigJSON.entries.get(0).eval(level, pos, level.getBlockState(pos), 20D), "retained delegate shares current reloaded table");
                }
                check(level.getBlockState(pos).is(expected), "configuration reload retains source random history index=" + index);
                check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "defaults/custom/reinitialize/delegate do not recreate selection random");
                check(level.random.nextLong() == net.minecraft.util.RandomSource.create(5731L).nextLong(), "default/custom no-falloff outcomes leave world random untouched");
            }
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        HbmNtm.LOGGER.info("FALLOUT_RELOAD_STREAM_CONTROLS=128"); helper.succeed();
    }

    private static com.google.gson.JsonObject falloutRandomRule(double chance, boolean secondary, boolean falloff) {
        var rule = falloutLogRule("minecraft:stone", null, "minecraft:stone");
        rule.addProperty("chance", chance); rule.addProperty("falloffStartFactor", falloff ? 0.9D : 1D);
        var primary = new com.google.gson.JsonArray(); primary.add(falloutRandomChoice("minecraft:stone", 2)); primary.add(falloutRandomChoice("minecraft:gold_block", 5));
        rule.add("primarySubstitution", primary);
        if (secondary) {
            var other = new com.google.gson.JsonArray(); other.add(falloutRandomChoice("minecraft:iron_block", 3)); other.add(falloutRandomChoice("minecraft:emerald_block", 4));
            rule.add("secondarySubstitutions", other);
        }
        return rule;
    }

    private static com.google.gson.JsonArray falloutRandomChoice(String name, int weight) {
        var choice = new com.google.gson.JsonArray(); choice.add(name); choice.add(0); choice.add(weight); return choice;
    }

    /** Literal old eval/chooseRandomOutcome: independent java.util.Random and its r<=0 boundary. */
    private static Block sourceFalloutRandomOutcome(Random random, double chance, boolean missingSecondary) {
        boolean primary = chance == 1D || random.nextDouble() < chance;
        if (!primary && missingSecondary) return null;
        int r = random.nextInt(7);
        r -= primary ? 2 : 3;
        if (r <= 0) return primary ? Blocks.STONE : Blocks.IRON_BLOCK;
        return primary ? Blocks.GOLD_BLOCK : Blocks.EMERALD_BLOCK;
    }

    private static Random seedSourceFalloutSelection(long seed) {
        com.hbm.config.FalloutConfigJSON.rand.setSeed(seed);
        return new Random(seed);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNamePlacementBaseline")
    public static void furnaceNamesActualBrickItemPlacementRetainsOriginalLiteralTitle(GameTestHelper helper) {
        placeNamedFurnaceWitness(helper, ModBlocks.MACHINE_FURNACE_BRICK.get(), "源砖炉 §a A", "container.furnaceBrick");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNameElectricWhitespaceBaseline")
    public static void furnaceNamesElectricPlacementPreservesSourceNonemptyWhitespace(GameTestHelper helper) {
        placeNamedFurnaceWitness(helper, ModBlocks.legacyBlock("machine_electric_furnace_off").get(), "   ", "container.electricFurnace");
        helper.succeed();
    }

    private static void placeNamedFurnaceWitness(GameTestHelper helper, Block block, String name, String fallback) {
        placeNamedFurnaceWitness(helper, block, name, fallback, helper.absolutePos(new BlockPos(3, 4, 3)), Direction.NORTH);
    }

    private static void placeNamedFurnaceWitness(GameTestHelper helper, Block block, String name, String fallback, BlockPos pos, Direction facing) {
        var level = helper.getLevel(); var saved = level.getBlockState(pos); var support = level.getBlockState(pos.below());
        var player = FakePlayerFactory.getMinecraft(level);
        var area = new AABB(pos).inflate(2); var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        try {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            player.setYRot(facing.getOpposite().toYRot()); player.setXRot(0F); player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 2.5D);
            var stack = new ItemStack(block, 2); if (name != null) stack.setHoverName(net.minecraft.network.chat.Component.literal(name).withStyle(net.minecraft.ChatFormatting.BLUE)); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).relative(Direction.UP, 0.5D), Direction.UP, pos.below(), false);
            var result = stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            check(result.consumesAction() && level.getBlockState(pos).is(block), "real BlockItem placement creates target furnace before name assertion");
            check(level.getBlockState(pos).getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING) == facing, "naming does not alter native/source placement direction");
            check(level.getBlockEntity(pos) instanceof net.minecraft.world.MenuProvider, "actual furnace has a menu provider");
            var provider = (net.minecraft.world.MenuProvider) level.getBlockEntity(pos);
            var expected = name == null || name.length() == 0 ? net.minecraft.network.chat.Component.translatable(fallback) : net.minecraft.network.chat.Component.literal(name);
            check(provider.getDisplayName().equals(expected), "source placement copies every nonempty raw display name without translation/trim/style mutation: " + name + " fallback=" + fallback);
            var savedTag = level.getBlockEntity(pos).saveWithFullMetadata();
            check(name == null ? !savedTag.contains("name") : savedTag.contains("name", net.minecraft.nbt.Tag.TAG_STRING) && savedTag.getString("name").equals(name), "native BE writes source nonnull string name including empty value, without inventing absent default");
            var menu = provider.createMenu(37, player.getInventory(), player);
            check(menu != null && (block == ModBlocks.MACHINE_FURNACE_BRICK.get() ? menu instanceof com.hbm.ntm.menu.BrickFurnaceMenu : menu instanceof com.hbm.ntm.menu.ElectricFurnaceMenu), "actual existing menu carrier remains connected to provider");
            var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                var packet = new net.minecraft.network.protocol.game.ClientboundOpenScreenPacket(37, menu.getType(), provider.getDisplayName()); packet.write(wire);
                var decoded = new net.minecraft.network.protocol.game.ClientboundOpenScreenPacket(wire);
                check(decoded.getTitle().equals(expected) && decoded.getContainerId() == 37 && decoded.getType() == menu.getType(), "existing native open-screen packet carries exact source literal/fallback title to unchanged screen");
            } finally { wire.release(); }
        } finally {
            player.getInventory().clearContent(); level.setBlock(pos, saved, Block.UPDATE_NONE); level.setBlock(pos.below(), support, Block.UPDATE_NONE);
            level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNameNativeLoadBaseline")
    public static void furnaceNamesBrickNativeNameLoadUsesLiteralAndKeepsExactSourceKey(GameTestHelper helper) {
        var state = ModBlocks.MACHINE_FURNACE_BRICK.get().defaultBlockState(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var furnace = new BrickFurnaceBlockEntity(pos, state); var tag = new CompoundTag(); tag.putString("name", "{not a JSON component} 源标题"); furnace.load(tag);
        check(furnace.getDisplayName().getString().equals(tag.getString("name")), "source name load is raw string, not fixed fallback or JSON parsing");
        check(furnace.saveWithoutMetadata().getString("name").equals(tag.getString("name")), "name survives native save after decoding");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNameAllPlacementCases")
    public static void furnaceNamesBothCarriersKeepSixNameFormsAcrossRealPlacementDirectionsHeightsAndNativeTitlePackets(GameTestHelper helper) {
        var anchor = helper.absolutePos(new BlockPos(3, 4, 3)); int cases = 0;
        for (var block : List.of(ModBlocks.MACHINE_FURNACE_BRICK.get(), ModBlocks.legacyBlock("machine_electric_furnace_off").get()))
            for (String name : Arrays.asList(null, "", "   ", "源炉 §a A", "{\"text\":\"literal\"}", "\t名\n称"))
                for (var facing : Direction.Plane.HORIZONTAL) for (int y : new int[]{helper.getLevel().getMinBuildHeight() + 3, helper.getLevel().getMaxBuildHeight() - 2}) {
                    placeNamedFurnaceWitness(helper, block, name, block == ModBlocks.MACHINE_FURNACE_BRICK.get() ? "container.furnaceBrick" : "container.electricFurnace", anchor.atY(y), facing); cases++;
                }
        check(cases == 96, "two furnaces/six source name forms/four facings/two dynamic heights actual player placements");
        System.out.println("FURNACE_NAME_ACTUAL_PLACEMENTS=" + cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNameNativePersistence")
    public static void furnaceNamesBothNativeEntitiesPreserveRawStringsAndClearMissingOrWrongTypedNameOnRepeatedLoad(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(3, 4, 3)); int cases = 0;
        for (var block : List.of(ModBlocks.MACHINE_FURNACE_BRICK.get(), ModBlocks.legacyBlock("machine_electric_furnace_off").get())) {
            var state = block.defaultBlockState(); var entity = ((EntityBlock) block).newBlockEntity(pos, state);
            String key = block == ModBlocks.MACHINE_FURNACE_BRICK.get() ? "container.furnaceBrick" : "container.electricFurnace";
            check(!entity.saveWithFullMetadata().contains("name"), "fresh source default null name is not fabricated into persistence");
            for (String name : List.of("", " ", "\t\n", "源名称", "{not a component}", "§rLiteral")) {
                var data = entity.saveWithoutMetadata(); data.putString("name", name); entity.load(data);
                var expected = name.isEmpty() ? net.minecraft.network.chat.Component.translatable(key) : net.minecraft.network.chat.Component.literal(name);
                check(((net.minecraft.world.MenuProvider) entity).getDisplayName().equals(expected), "native load preserves exact source nonempty/literal distinction");
                var encoded = entity.saveWithFullMetadata(); var restored = BlockEntity.loadStatic(pos, state, encoded);
                check(encoded.contains("name", net.minecraft.nbt.Tag.TAG_STRING) && encoded.getString("name").equals(name)
                                && restored instanceof net.minecraft.world.MenuProvider provider && provider.getDisplayName().equals(expected), "actual native BE reconstruction retains name including empty-string serialization");
                var missing = entity.saveWithoutMetadata(); missing.remove("name"); entity.load(missing);
                check(((net.minecraft.world.MenuProvider) entity).getDisplayName().equals(net.minecraft.network.chat.Component.translatable(key))
                                && entity.saveWithoutMetadata().contains("name", net.minecraft.nbt.Tag.TAG_STRING) && entity.saveWithoutMetadata().getString("name").isEmpty(), "load missing key resets previously named reused entity to source getString empty, rather than stale name");
                data.putInt("name", 42); entity.load(data);
                check(((net.minecraft.world.MenuProvider) entity).getDisplayName().equals(net.minecraft.network.chat.Component.translatable(key)) && entity.saveWithoutMetadata().getString("name").isEmpty(), "wrong-typed native name is safely source empty and cannot retain prior literal");
                cases++;
            }
        }
        check(cases == 12, "two real native BE types by six source raw names with missing/wrong typed reload controls"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNameLifecycle")
    public static void furnaceNamesBrickBurningAndExactFalloutNoopRetainNameWhileSourceReplacementClearsIt(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = new LinkedHashMap<BlockPos, BlockState>(); saved.put(pos, level.getBlockState(pos));
        for (var side : Direction.Plane.HORIZONTAL) saved.put(pos.relative(side), level.getBlockState(pos.relative(side)));
        try (var scope = new FalloutLogConfigScope()) {
            for (var cell : saved.keySet()) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            var state = ModBlocks.MACHINE_FURNACE_BRICK.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.SOUTH).setValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT, true);
            level.setBlock(pos, state, Block.UPDATE_NONE); var furnace = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            var tag = furnace.saveWithoutMetadata(); tag.putString("name", "源生命周期名"); tag.putInt("burnTime", 1); tag.putInt("maxBurn", 1); furnace.load(tag);
            var cap = furnace.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER); check(cap.isPresent(), "named actual furnace has live capability");
            BrickFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            check(level.getBlockEntity(pos) == furnace && cap.isPresent() && furnace.getDisplayName().equals(net.minecraft.network.chat.Component.literal("源生命周期名")), "normal fuel-end keepInventory transition retains same name carrier and handler");
            var rule = brickFalloutOutputRule(false, 3, false); rule.addProperty("matchesBlock", "hbm:tile.machine_furnace_brick_off"); scope.custom(rule);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D).matched() && level.getBlockEntity(pos) == furnace
                            && furnace.saveWithoutMetadata().getString("name").equals("源生命周期名"), "exact source ID/meta no-op retains source custom name");
            rule = brickFalloutOutputRule(false, 0, false); rule.addProperty("matchesBlock", "hbm:tile.machine_furnace_brick_off"); scope.custom(rule);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D).matched() && level.getBlockEntity(pos) != furnace && !cap.isPresent(), "changed source requested metadata rebuilds the named native entity");
            var fresh = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            check(fresh.getDisplayName().equals(net.minecraft.network.chat.Component.translatable("container.furnaceBrick")) && !fresh.saveWithoutMetadata().contains("name"), "source destructive conversion cannot revive name from a removed entity");
        } finally { for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "furnaceNameDropAndPick")
    public static void furnaceNamesDefaultPublishedLootAndNativeCloneDoNotInventPersistentNamedBlockItems(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        try {
            for (var block : List.of(ModBlocks.MACHINE_FURNACE_BRICK.get(), ModBlocks.legacyBlock("machine_electric_furnace_off").get())) {
                var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE); var entity = level.getBlockEntity(pos);
                var tag = entity.saveWithoutMetadata(); tag.putString("name", "不应写入掉落物"); entity.load(tag);
                var picked = block.getCloneItemStack(level, pos, state);
                var drops = Block.getDrops(state, level, pos, entity, null, ItemStack.EMPTY);
                check(!picked.isEmpty() && !picked.hasCustomHoverName() && !picked.hasTag(), "source pick returns ordinary off item, not named/inventory-bearing machine state");
                check(drops.size() == 1 && drops.get(0).is(block.asItem()) && !drops.get(0).hasTag(), "existing current published table does not invent source name persistence for dropped furnace item");
            }
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutUnfueledLit")
    public static void falloutBrickConfiguredOnStaysOnAcrossIdleTicksAndNativeSaveUntilBurningActuallyChanges(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(brickFalloutOutputRule(true, 0, false)); level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D).matched(), "real source ON output is available before tick boundary check");
            var furnace = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            check(furnace.getBurnTime() == 0 && level.getBlockState(pos).getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT), "source fresh ON furnace starts lit with no burning fuel");
            BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(level.getBlockState(pos).getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) && level.getBlockEntity(pos) == furnace,
                    "TileEntityFurnaceBrick.updateEntity changes block identity only on wasBurning transition, not every tick from current LIT");
            var state = level.getBlockState(pos); var tag = furnace.saveWithFullMetadata();
            var restored = (BrickFurnaceBlockEntity) BlockEntity.loadStatic(pos, state, tag);
            check(restored != null, "source ON has normal native BE persistence");
            level.removeBlockEntity(pos); level.setBlockEntity(restored);
            for (int tick = 0; tick < 5; tick++) BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), restored);
            check(level.getBlockState(pos) == state && restored.getBurnTime() == 0, "native decoded idle furnace does not repair away source ON identity after rejoining logic");
            tag = restored.saveWithoutMetadata(); tag.putInt("burnTime", 1); tag.putInt("maxBurn", 1); restored.load(tag);
            var cap = restored.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER); check(cap.isPresent(), "restored live handler exists before true burning transition");
            BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), restored);
            check(!level.getBlockState(pos).getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) && level.getBlockEntity(pos) == restored && cap.isPresent(), "actual burning->idle transition switches OFF through inventory-preserving native update");
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutCachedFlags")
    public static void falloutBrickCachedFullBlockMatchesAllAuditedCarriersAndNativeModernExtension(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var rows = com.google.gson.JsonParser.parseString(LegacyFullBlockFixtures.DATA).getAsJsonArray(); int states = 0;
        for (var value : rows) {
            var row = value.getAsJsonObject(); var id = new ResourceLocation(row.get("block").getAsString());
            check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id), "fullBlock source profile may only name an existing retained carrier: " + id);
            var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                boolean expected = row.get("mode").getAsString().equals("slab_type")
                        ? state.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE : row.get("full").getAsBoolean();
                check(com.hbm.ntm.util.HbmBlockStateUtil.isLegacyFullBlock(state, level, pos) == expected,
                        "cached source fullBlock differs from runtime opacity, model shape and material: " + state);
                states++;
            }
        }
        check(rows.size() == 1257, "973HBM+171vanilla source construction audit maps to1257retained modern carriers");
        for (var block : List.of(Blocks.MANGROVE_LEAVES, Blocks.BAMBOO_BLOCK, Blocks.CHERRY_LOG, Blocks.SCULK_SENSOR))
            for (var state : block.getStateDefinition().getPossibleStates()) {
                check(!state.is(TagKey.create(Registries.BLOCK, new ResourceLocation(HbmNtm.MOD_ID, "legacy_full_block/source_domain"))), "modern-only carrier remains outside old-source domain");
                check(com.hbm.ntm.util.HbmBlockStateUtil.isLegacyFullBlock(state, level, pos) == state.isSolidRender(level, pos), "modern-only neighbor uses its actual native opacity extension");
            }
        check(com.hbm.ntm.util.HbmBlockStateUtil.isLegacyFullBlock(Blocks.OAK_LEAVES.defaultBlockState(), level, pos)
                        && !Blocks.OAK_LEAVES.defaultBlockState().isSolidRender(level, pos), "old leaves cached fullBlock=true must not be replaced with modern fancy/solidRender opacity");
        check(!com.hbm.ntm.util.HbmBlockStateUtil.isLegacyFullBlock(Blocks.PISTON.defaultBlockState(), level, pos), "source piston isOpaqueCube=false at construction, independent of retracted full shape");
        System.out.println("BRICK_CACHED_FULL_BLOCK_CARRIERS=" + rows.size() + " STATES=" + states);
        helper.succeed();
    }

    private static com.google.gson.JsonObject brickFalloutOutputRule(boolean lit, int meta, boolean secondary) {
        var rule = falloutLogRule("minecraft:stone", null, "hbm:tile.machine_furnace_brick_" + (lit ? "on" : "off"));
        rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(meta));
        if (secondary) { rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); rule.addProperty("chance", 0D); }
        return rule;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutAllOutputDirections", timeoutTicks = 200)
    public static void falloutBrickAllSourceOutputsRespectSixteenNeighborPatternsMetadataBothBranchesAndModernHeights(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        // Direct source setDefaultDirection truth table: bits N,S,W,E. X tests run after Z tests.
        Direction[] expected = {Direction.SOUTH, Direction.SOUTH, Direction.NORTH, Direction.SOUTH,
                Direction.EAST, Direction.EAST, Direction.EAST, Direction.EAST,
                Direction.WEST, Direction.WEST, Direction.WEST, Direction.WEST,
                Direction.SOUTH, Direction.SOUTH, Direction.NORTH, Direction.SOUTH};
        Direction[] sides = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}; int applications = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (boolean lit : new boolean[]{false, true}) for (int meta = 0; meta < 16; meta++) for (boolean secondary : new boolean[]{false, true}) {
                scope.custom(brickFalloutOutputRule(lit, meta, secondary));
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "source native0..15 output metadata resolves before onBlockAdded normalizes direction");
                for (int y : new int[]{level.getMinBuildHeight() + 3, level.getMaxBuildHeight() - 2}) {
                    var pos = anchor.atY(y); var saved = new LinkedHashMap<BlockPos, BlockState>(); saved.put(pos, level.getBlockState(pos));
                    for (var side : sides) { level.getChunkAt(pos.relative(side)); saved.put(pos.relative(side), level.getBlockState(pos.relative(side))); }
                    try {
                        for (int pattern = 0; pattern < 16; pattern++) {
                            for (int index = 0; index < 4; index++) level.setBlock(pos.relative(sides[index]), ((pattern & (1 << index)) != 0 ? Blocks.OAK_LEAVES : Blocks.PISTON).defaultBlockState(), Block.UPDATE_NONE);
                            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                            var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D);
                            var state = level.getBlockState(pos);
                            check(result.matched() && result.restrictDepth() && state.is(ModBlocks.MACHINE_FURNACE_BRICK.get())
                                            && state.getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) == lit
                                            && state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING) == expected[pattern], "old ON/OFF metadata write then source cached-neighbor direction: lit=" + lit + " requested=" + meta + " mask=" + pattern + " secondary=" + secondary + " y=" + y);
                            check(level.getBlockEntity(pos) instanceof BrickFurnaceBlockEntity furnace && furnace.getItems().getStackInSlot(0).isEmpty(), "real output creates a fresh empty native furnace");
                            applications++;
                        }
                    } finally { for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE); }
                }
            }
        }
        check(applications == 2048, "2lit*16metadata*2branches*16neighborPatterns*2dimensionHeights actual applications");
        System.out.println("BRICK_SOURCE_OUTPUT_APPLICATIONS=" + applications); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutEntityTransitions", timeoutTicks = 200)
    public static void falloutBrickAllNativeStateTransitionsDistinguishExactNoopFromSourceRebuildAndSingleInventorySpill(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = new LinkedHashMap<BlockPos, BlockState>();
        saved.put(pos, level.getBlockState(pos)); for (var side : Direction.Plane.HORIZONTAL) saved.put(pos.relative(side), level.getBlockState(pos.relative(side)));
        var area = new AABB(pos).inflate(2); var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        int noops = 0, rebuilds = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var cell : saved.keySet()) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            for (var initial : ModBlocks.MACHINE_FURNACE_BRICK.get().getStateDefinition().getPossibleStates())
                for (boolean lit : new boolean[]{false, true}) for (int meta = 0; meta < 16; meta++) for (boolean secondary : new boolean[]{false, true}) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                    level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
                    level.setBlock(pos, initial, Block.UPDATE_NONE); var old = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
                    var tag = old.saveWithoutMetadata(); tag.putInt("burnTime", 77); tag.putInt("maxBurn", 100); tag.putInt("progress", 42); old.load(tag);
                    var stack = new ItemStack(Items.DIAMOND, 37); stack.getOrCreateTag().putString("sourceWitness", "transition-matrix"); old.getItems().setStackInSlot(0, stack);
                    var oldCap = old.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER); check(oldCap.isPresent(), "old live furnace has a real handler before source replacement");
                    var rule = brickFalloutOutputRule(lit, meta, secondary); rule.addProperty("matchesBlock", "hbm_ntm_rebirth:machine_furnace_brick_off"); scope.custom(rule);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, initial, 20D);
                    boolean same = initial.getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) == lit && initial.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING).get3DDataValue() == meta;
                    var current = (BrickFurnaceBlockEntity) level.getBlockEntity(pos); var state = level.getBlockState(pos);
                    check(result.matched() && result.restrictDepth() && state.getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) == lit
                                    && state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING) == (same ? initial.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING) : Direction.SOUTH), "successful legacy eval owns depth; only exact oldID+meta no-op retains direction");
                    var drops = level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).toList();
                    if (same) {
                        check(current == old && !old.isRemoved() && oldCap.isPresent() && current.getBurnTime() == 77 && current.getMaxBurnTime() == 100 && current.getProgress() == 42
                                        && ItemStack.matches(current.getItems().getStackInSlot(0), stack) && drops.isEmpty(), "exact oldID+meta early return preserves entity/inventory/NBT/fuel/progress/capability and produces no drops"); noops++;
                    } else {
                        check(current != old && old.isRemoved() && !oldCap.isPresent() && current.getBurnTime() == 0 && current.getMaxBurnTime() == 0 && current.getProgress() == 0
                                        && current.getItems().getStackInSlot(0).isEmpty(), "source changed ID/meta creates a fresh entity and invalidates obsolete capabilities");
                        check(!drops.isEmpty() && drops.stream().allMatch(item -> item.getItem().is(Items.DIAMOND) && Objects.equals(item.getItem().getTag(), stack.getTag()))
                                        && drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 37, "source old inventory is spilled once with original NBT, without self-drop or duplicate item fallback"); rebuilds++;
                    }
                    var encoded = current.saveWithFullMetadata(); var restored = BlockEntity.loadStatic(pos, state, encoded);
                    check(restored instanceof BrickFurnaceBlockEntity furnace && furnace.getBurnTime() == current.getBurnTime() && furnace.getProgress() == current.getProgress()
                                    && ItemStack.matches(furnace.getItems().getStackInSlot(0), current.getItems().getStackInSlot(0)), "native save/load keeps actual no-op/replacement result and never revives stale inventory");
                }
        } finally {
            for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE);
            level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
        }
        check(noops == 16 && rebuilds == 496, "all512native state/output/primary-secondary transitions checked");
        System.out.println("BRICK_SOURCE_TRANSITIONS=" + (noops + rebuilds) + " EXACT_NOOPS=" + noops + " REBUILDS=" + rebuilds); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutModernAndInvalid")
    public static void falloutBrickModernExplicitOutputsFuelUpdatesAndInvalidSourceSiblingsKeepExistingContracts(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        var area = new AABB(pos).inflate(2); var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        try (var scope = new FalloutLogConfigScope()) {
            var initial = ModBlocks.MACHINE_FURNACE_BRICK.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.EAST).setValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT, true);
            level.setBlock(pos, initial, Block.UPDATE_NONE); var furnace = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            var tag = furnace.saveWithoutMetadata(); tag.putInt("burnTime", 77); tag.putInt("maxBurn", 100); tag.putInt("progress", 42); furnace.load(tag);
            var stack = new ItemStack(Items.DIAMOND, 17); furnace.getItems().setStackInSlot(0, stack);
            var cap = furnace.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER); check(cap.isPresent(), "native furnace capability exists");
            scope.custom(falloutLogRule("hbm_ntm_rebirth:machine_furnace_brick_off", null, "hbm_ntm_rebirth:machine_furnace_brick_off"));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, initial, 20D).matched(), "modern explicit native output still resolves");
            check(level.getBlockEntity(pos) == furnace && cap.isPresent() && furnace.getBurnTime() == 77 && ItemStack.matches(furnace.getItems().getStackInSlot(0), stack), "modern explicit ID retains native same-block state update behavior");
            BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(level.getBlockEntity(pos) == furnace && cap.isPresent() && furnace.getBurnTime() == 76 && !level.getBlockState(pos).getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT)
                            && ItemStack.matches(furnace.getItems().getStackInSlot(0), stack), "unchanged burning status preserves explicit native state; source does not force LIT every tick");
            tag = furnace.saveWithoutMetadata(); tag.putInt("burnTime", 1); furnace.load(tag);
            level.setBlock(pos, level.getBlockState(pos).setValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT, true), Block.UPDATE_CLIENTS);
            BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(level.getBlockEntity(pos) == furnace && cap.isPresent() && furnace.getBurnTime() == 0 && !level.getBlockState(pos).getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT)
                            && ItemStack.matches(furnace.getItems().getStackInSlot(0), stack), "actual fuel end LIT update preserves entity/inventory instead of destructive conversion");
            check(level.getEntitiesOfClass(ItemEntity.class, area).stream().noneMatch(item -> !before.contains(item.getUUID())), "native explicit/fuel updates do not spill inventory");
            for (boolean lit : new boolean[]{false, true}) for (int invalid : new int[]{-1, -2, 16, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
                var rule = brickFalloutOutputRule(lit, invalid, false);
                rule.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0)); scope.custom(rule);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1, "invalid source native metadata is diagnosed rather than normalized or clamped");
                var outputs = falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState()));
                check(outputs.size() == 1 && outputs.get(0).is(Blocks.GOLD_BLOCK), "valid sibling survives invalid ON/OFF source output");
            }
        } finally {
            level.setBlock(pos, saved, Block.UPDATE_NONE);
            level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutSourceOnOutput")
    public static void falloutBrickOnSourceOutputUsesMergedLitStateAndFreshNativeEntity(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(falloutLogRule("minecraft:stone", null, "hbm:tile.machine_furnace_brick_on"));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "source registered ON output must resolve without a fallback or invented OFF substitute");
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D);
            var state = level.getBlockState(pos);
            check(result.matched() && state.is(ModBlocks.MACHINE_FURNACE_BRICK.get()) && state.getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT), "old ON identity remains modern LIT=true immediately after real fallout application");
            check(level.getBlockEntity(pos) instanceof BrickFurnaceBlockEntity, "source ON creates an actual usable native furnace entity");
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutDefaultDirection")
    public static void falloutBrickOffSourceOutputReappliesSourceNeighborDirectionInsteadOfRequestedMetadata(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = new LinkedHashMap<BlockPos, BlockState>();
        saved.put(pos, level.getBlockState(pos)); for (var side : Direction.Plane.HORIZONTAL) saved.put(pos.relative(side), level.getBlockState(pos.relative(side)));
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(falloutLogRule("minecraft:stone", null, "hbm:tile.machine_furnace_brick_off"));
            for (var cell : saved.keySet()) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            level.setBlock(pos.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D).matched(), "source OFF output applies through real configured conversion");
            check(level.getBlockState(pos).getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING) == Direction.WEST,
                    "MachineBrickFurnace.onBlockAdded overwrites requestedmeta0 with4 because east fullBlock and west not fullBlock");
        } finally { for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "brickFalloutSameFinalStateLifecycle")
    public static void falloutBrickChangedRequestedMetadataRebuildsEntityEvenWhenFinalDirectionReturnsToSameState(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = new LinkedHashMap<BlockPos, BlockState>();
        saved.put(pos, level.getBlockState(pos)); for (var side : Direction.Plane.HORIZONTAL) saved.put(pos.relative(side), level.getBlockState(pos.relative(side)));
        var area = new AABB(pos).inflate(2); var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        try (var scope = new FalloutLogConfigScope()) {
            for (var cell : saved.keySet()) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            var state = ModBlocks.MACHINE_FURNACE_BRICK.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.SOUTH).setValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT, false);
            level.setBlock(pos, state, Block.UPDATE_NONE); var original = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            var tag = original.saveWithoutMetadata(); tag.putInt("burnTime", 77); tag.putInt("maxBurn", 100); tag.putInt("progress", 42); original.load(tag);
            var stack = new ItemStack(Items.DIAMOND, 37); stack.getOrCreateTag().putString("sourceWitness", "brick-change"); original.getItems().setStackInSlot(0, stack);
            var oldCap = original.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER);
            scope.custom(falloutLogRule("hbm:tile.machine_furnace_brick_off", null, "hbm:tile.machine_furnace_brick_off"));
            var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
            check(result.matched() && level.getBlockState(pos) == state, "requestmeta0 differs from oldmeta3, onBlockAdded returns finalmeta3 and retains successful same-state depth ownership");
            check(level.getBlockEntity(pos) instanceof BrickFurnaceBlockEntity replacement && replacement != original,
                    "old Chunk setBlock(ID,0) must break/rebuild oldmeta3 furnace even when final BlockState equals original");
            var fresh = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            check(original.isRemoved() && !oldCap.isPresent() && fresh.getBurnTime() == 0 && fresh.getMaxBurnTime() == 0 && fresh.getProgress() == 0 && fresh.getItems().getStackInSlot(0).isEmpty(), "source replacement invalidates old capabilities and resets actual entity runtime instead of retaining inventory/fuel/progress");
            var drops = level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).toList();
            check(!drops.isEmpty() && drops.stream().allMatch(item -> item.getItem().is(Items.DIAMOND) && Objects.equals(item.getItem().getTag(), stack.getTag()))
                            && drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 37, "source breakBlock spills all original stack content/NBT once, without a furnace self-drop");
        } finally {
            for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE);
            level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    private static List<String> independentDummyNames() {
        return List.of("dummy_plate_compact_launcher", "dummy_port_compact_launcher",
                "dummy_plate_launch_table", "dummy_port_launch_table", "dummy_plate_cargo");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummySourceNames")
    public static void independentDummiesKeepFiveDistinctSourceIdentitiesWithoutLoadedOwner(GameTestHelper helper) throws Exception {
        try (var scope = new FalloutLogConfigScope()) {
            var rules = new ArrayList<com.google.gson.JsonObject>();
            for (String name : independentDummyNames()) rules.add(falloutLogRule("hbm:tile." + name, null, "minecraft:gold_block"));
            scope.custom(rules.toArray(com.google.gson.JsonObject[]::new));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "all five registered source dummy names must resolve without a loaded owner");
            check(falloutLoadedEntries().size() == 5, "five source identities remain distinct configuration inputs");
            var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
            for (int index = 0; index < 5; index++) {
                var id = new ResourceLocation(HbmNtm.MOD_ID, independentDummyNames().get(index));
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id), "source independent dummy has a native persistent carrier: " + id);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
                var predicate = falloutLoadedPredicate(falloutLoadedEntries().get(index));
                check(predicate.test(falloutLoadedContext(level, pos, block.defaultBlockState())), "native identity is available with no BE/core lookup");
                for (int other = 0; other < 5; other++) if (other != index) {
                    var sibling = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(HbmNtm.MOD_ID, independentDummyNames().get(other)));
                    check(!predicate.test(falloutLoadedContext(level, pos, sibling.defaultBlockState())), "source plate/port/cargo identities cannot bleed into siblings");
                }
                check(!predicate.test(falloutLoadedContext(level, pos, ModBlocks.DUMMY_BLOCK.get().defaultBlockState())), "ordinary generic dummy must not be guessed into an independent source identity");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummySourceOutputs")
    public static void independentDummiesSourceOutputsRetainFiveNativeCarrierStates(GameTestHelper helper) throws Exception {
        try (var scope = new FalloutLogConfigScope()) {
            var rules = new ArrayList<com.google.gson.JsonObject>();
            for (String name : independentDummyNames()) rules.add(falloutLogRule("minecraft:stone", null, "hbm:tile." + name));
            scope.custom(rules.toArray(com.google.gson.JsonObject[]::new));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "all five old independent output names are source-registered and must not be skipped");
            check(falloutLoadedEntries().size() == 5, "all five independent dummy outputs survive configuration load");
            var context = falloutLoadedContext(helper.getLevel(), helper.absolutePos(new BlockPos(3, 4, 3)), Blocks.STONE.defaultBlockState());
            var outputs = new HashSet<Block>();
            for (Object entry : falloutLoadedEntries()) {
                var states = falloutLoadedPrimaryStates(entry, context);
                check(states.size() == 1 && states.get(0).getBlock() instanceof com.hbm.ntm.multiblock.DummyBlock, "source output uses existing dummy machinery");
                outputs.add(states.get(0).getBlock());
            }
            check(outputs.size() == 5 && !outputs.contains(ModBlocks.DUMMY_BLOCK.get()), "five source block IDs remain distinct even without an owner");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummyMetadata")
    public static void independentDummiesKeepRawMetadataSelectorsAndNativeStateSaveWithoutOwner(GameTestHelper helper) throws Exception {
        var property = com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META;
        var selectors = new ArrayList<Integer>(Arrays.asList(null, -1, -2, 16, Integer.MIN_VALUE, Integer.MAX_VALUE));
        for (int meta = 0; meta < 16; meta++) selectors.add(meta);
        var rules = new ArrayList<com.google.gson.JsonObject>();
        for (String name : independentDummyNames()) for (Integer selector : selectors) rules.add(falloutLogRule("hbm:tile." + name, selector, "minecraft:gold_block"));
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(rules.toArray(com.google.gson.JsonObject[]::new));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "raw input selectors never clamp or drop valid block identity");
            var entries = falloutLoadedEntries(); var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
            int row = 0;
            for (String name : independentDummyNames()) for (Integer selector : selectors) {
                var matcher = falloutLoadedPredicate(entries.get(row++));
                for (String sibling : independentDummyNames()) for (int meta = 0; meta < 16; meta++) {
                    var state = ModBlocks.legacyBlock(sibling).get().defaultBlockState().setValue(property, meta);
                    boolean expected = name.equals(sibling) && (selector == null || selector == -1 || selector == meta);
                    check(matcher.test(falloutLoadedContext(level, pos, state)) == expected, "independent source exact identity/raw metadata: " + name + " selector=" + selector + " state=" + state);
                    var encoded = net.minecraft.nbt.NbtUtils.writeBlockState(state);
                    check(net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), encoded) == state, "native state serialization retains all eighty independent source states without a TE");
                }
            }
            check(row == 110, "five IDs by twenty-two selectors evaluated over eighty independent states");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummyOutputMetadata")
    public static void independentDummiesApplyEverySourceMetadataAtModernHeightsAndKeepInvalidSiblingGuards(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        var property = com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META;
        try (var scope = new FalloutLogConfigScope()) {
            for (String name : independentDummyNames()) for (int meta = 0; meta < 16; meta++) {
                var rule = falloutLogRule("minecraft:stone", null, "hbm:tile." + name);
                rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(meta));
                scope.custom(rule);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "every native independent output metadata survives parse");
                for (int y : new int[]{level.getMinBuildHeight() + 3, level.getMaxBuildHeight() - 2}) {
                    var pos = anchor.atY(y); var saved = level.getBlockState(pos);
                    try {
                        level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 20D);
                        var expected = ModBlocks.legacyBlock(name).get().defaultBlockState().setValue(property, meta);
                        check(result.matched() && result.restrictDepth() && level.getBlockState(pos) == expected, "actual fallout keeps independent native output at dimension heights");
                        check(level.getBlockEntity(pos) instanceof MultiblockDummyBlockEntity dummy
                                        && ModBlockEntities.MULTIBLOCK_DUMMY.get().isValid(expected)
                                        && dummy.getCorePos() == null, "new output has a native accepted BE and never guesses a neighbor core");
                        var tag = level.getBlockEntity(pos).saveWithFullMetadata();
                        var restored = BlockEntity.loadStatic(pos, expected, tag);
                        check(restored instanceof MultiblockDummyBlockEntity && restored.getBlockState() == expected, "current BE type accepts the new source carriers after native decoding");
                    } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
                }
            }
            for (String name : independentDummyNames()) for (int invalid : new int[]{-1, -2, 16, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
                var rule = falloutLogRule("minecraft:stone", null, "hbm:tile." + name);
                rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(invalid));
                rule.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0));
                scope.custom(rule);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1, "invalid native output is diagnosed instead of clamped");
                var states = falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, anchor, Blocks.STONE.defaultBlockState()));
                check(states.size() == 1 && states.get(0).is(Blocks.GOLD_BLOCK), "valid sibling output survives invalid independent metadata");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummyProperties")
    public static void independentDummiesKeepSourceLocalBoundsPickAndEmptyReloadableLootWithoutCore(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        var manager = level.getServer().getLootData(); var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var changed = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var silk = new ItemStack(Items.DIAMOND_PICKAXE); silk.enchant(Enchantments.SILK_TOUCH, 1);
        try {
            for (String name : independentDummyNames()) {
                var block = ModBlocks.legacyBlock(name).get(); var state = block.defaultBlockState();
                check(ModBlocks.BLOCK_TAB_BLOCKS.stream().noneMatch(entry -> entry.get() == block)
                                && ModBlocks.MACHINE_TAB_BLOCKS.stream().noneMatch(entry -> entry.get() == block), "source dummy remains outside creative lists");
                level.setBlock(pos, state, Block.UPDATE_NONE);
                // Remove just the BE to prove these source properties do not depend on its target link.
                level.removeBlockEntity(pos);
                var shape = state.getShape(level, pos); var collision = state.getCollisionShape(level, pos);
                if (name.startsWith("dummy_port_")) {
                    check(shape.bounds().equals(new AABB(0, 0, 0, 1, 1, 1)) && collision.bounds().equals(shape.bounds()), "independent port stays full even without its owner");
                } else if (name.endsWith("cargo")) {
                    check(shape.bounds().equals(new AABB(0, 0, 0, 1, 0.5, 1)) && collision.bounds().equals(shape.bounds()), "cargo plate stays local half-height without its owner");
                } else check(shape.isEmpty() && collision.isEmpty(), "launcher/table plate retains source zero-height shape without its owner");
                var owner = name.endsWith("cargo") ? ModBlocks.SAT_DOCK.get() : name.endsWith("compact_launcher") ? ModBlocks.COMPACT_LAUNCHER.get() : ModBlocks.LAUNCH_TABLE.get();
                check(block.getCloneItemStack(level, pos, state).is(owner.asItem()), "source pick uses declared owner regardless of target TE");
                check(state.getRenderShape() == RenderShape.INVISIBLE && !state.isSolidRender(level, pos)
                                && state.getLightBlock(level, pos) == 0 && !state.isSignalSource() && !state.hasAnalogOutputSignal(), "source independent dummy remains invisible/nonopaque and does not inherit unrelated core redstone");
                check(Math.abs(state.getDestroySpeed(level, pos) - 5F) < 0.000001F && Math.abs(block.getExplosionResistance() - 6F) < 0.000001F,
                        "source hardness5 and actual declared10*3/5 resistance6 retained");
                check(state.is(TagKey.create(Registries.BLOCK, new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/iron")))
                                && new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state), "source iron material and native low-tier pick harvest classification are published");
                for (var tool : List.of(ItemStack.EMPTY, silk)) check(Block.getDrops(state, level, pos, null, null, tool).isEmpty(), "source ordinary/silk path has no independent item drop");
                var key = new LootDataId<>(LootDataType.TABLE, block.getLootTable());
                changed.put(key, LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build());
                field.set(manager, Map.copyOf(changed)); var replaced = Block.getDrops(state, level, pos, null, null, silk);
                check(replaced.size() == 1 && replaced.get(0).is(Items.DIAMOND), "independent empty default table is replaceable through current server loot data");
                changed.put(key, LootTable.EMPTY); field.set(manager, Map.copyOf(changed));
                check(Block.getDrops(state, level, pos, null, null, silk).isEmpty(), "current explicit empty table has no Java fallback");
                field.set(manager, previous);
            }
        } finally { field.set(manager, previous); level.setBlock(pos, saved, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static Block independentDummyExpected(Block block, Direction facing, BlockPos offset) {
        if (block == ModBlocks.SAT_DOCK.get()) return ModBlocks.DUMMY_PLATE_CARGO.get();
        if (block == ModBlocks.COMPACT_LAUNCHER.get()) return (offset.getX() == 0 || offset.getZ() == 0
                ? ModBlocks.DUMMY_PLATE_COMPACT_LAUNCHER : ModBlocks.DUMMY_PORT_COMPACT_LAUNCHER).get();
        // Independent source fixture: d0/2 ports occupy X; d1/3 ports occupy Z.
        boolean plate = facing.getAxis() == Direction.Axis.Z ? offset.getX() == 0 : offset.getZ() == 0;
        return (plate ? ModBlocks.DUMMY_PLATE_LAUNCH_TABLE : ModBlocks.DUMMY_PORT_LAUNCH_TABLE).get();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummyLayouts", timeoutTicks = 200)
    public static void independentDummiesPlacementRepairAndSavedLinksUseSameFiveCarriersAcrossDirectionsAndHeights(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        for (Block block : List.of(ModBlocks.COMPACT_LAUNCHER.get(), ModBlocks.LAUNCH_TABLE.get(), ModBlocks.SAT_DOCK.get()))
            for (Direction facing : Direction.Plane.HORIZONTAL) for (int y : new int[]{level.getMinBuildHeight() + 3, level.getMaxBuildHeight() - 2}) {
                var corePos = anchor.atY(y); var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
                var owner = (com.hbm.ntm.multiblock.MultiblockCoreBlock) block; var layout = owner.getMultiblockLayout(state, level, corePos);
                var saved = new LinkedHashMap<BlockPos, BlockState>();
                for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int dy = 0; dy < 12 && y + dy < level.getMaxBuildHeight(); dy++) {
                    var pos = corePos.offset(x, dy, z); level.getChunkAt(pos); saved.put(pos, level.getBlockState(pos));
                }
                var area = new AABB(corePos).inflate(8); var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
                try {
                    for (var pos : saved.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                    level.setBlock(corePos, state, Block.UPDATE_NONE);
                    var coreEntity = level.getBlockEntity(corePos);
                    ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, corePos, state, null, new ItemStack(block));
                    check(com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level, corePos), "production fill creates complete native independent source layout");
                    for (var offset : layout.offsets()) if (!offset.equals(BlockPos.ZERO)) {
                        var pos = corePos.offset(offset); var current = level.getBlockState(pos); var expected = independentDummyExpected(block, facing, offset);
                        check(current.is(expected) && current.getValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META) == 0, "source per-cell plate/port identities and initial meta0: " + block + " " + facing + " " + offset);
                        check(level.getBlockEntity(pos) instanceof MultiblockDummyBlockEntity dummy && corePos.equals(dummy.getCorePos())
                                        && dummy.getProxyMode().equals(layout.proxyMode(offset)), "real cell BE preserves source owner and proxy roles");
                    }
                    var offset = layout.offsets().stream().filter(p -> !p.equals(BlockPos.ZERO)).findFirst().orElseThrow(); var pos = corePos.offset(offset);
                    check(com.hbm.ntm.multiblock.MultiblockHelper.removeOwnedDummySafely(level, corePos, pos), "shared safe removal removes only one owned source cell");
                    check(level.getBlockEntity(corePos) == coreEntity && com.hbm.ntm.multiblock.MultiblockHelper.repairCoreLayout(level, corePos)
                                    && level.getBlockState(pos).is(independentDummyExpected(block, facing, offset)), "shared layout repair recreates same source carrier and preserves real core BE");
                    var tag = level.getBlockEntity(pos).saveWithFullMetadata(); var restored = BlockEntity.loadStatic(pos, level.getBlockState(pos), tag);
                    check(restored instanceof MultiblockDummyBlockEntity dummy && corePos.equals(dummy.getCorePos())
                                    && dummy.getProxyMode().equals(layout.proxyMode(offset)), "native BE save/load retains core position and independent proxy mode");
                    com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, corePos, () -> level.setBlock(pos, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), Block.UPDATE_NONE));
                    ((MultiblockDummyBlockEntity) level.getBlockEntity(pos)).configure(corePos, layout.proxyMode(offset), layout.isLegacyExtraOffset(offset));
                    check(!com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level, corePos)
                                    && !com.hbm.ntm.multiblock.MultiblockHelper.findCoreLayoutProblems(level, corePos).isEmpty(), "previous generic source cell is identified consistently as needing carrier repair");
                    check(com.hbm.ntm.multiblock.MultiblockHelper.repairCoreLayout(level, corePos)
                                    && level.getBlockEntity(corePos) == coreEntity && level.getBlockState(pos).is(independentDummyExpected(block, facing, offset)), "validated generic cell promotion uses shared teardown guard and cannot destroy its owner");
                    check(com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level, corePos), "repaired independent layout is complete after promotion");
                } finally {
                    com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, corePos, () -> {
                        level.setBlock(corePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                        for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE);
                    });
                    level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummyFalling")
    public static void independentDummiesFallingSaveRetainsActualCarrierAndMetadataWithAndWithoutCore(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 5, 3)); var savedState = level.getBlockState(pos);
        try {
            for (String name : independentDummyNames()) for (int meta : new int[]{0, 15}) {
                var state = ModBlocks.legacyBlock(name).get().defaultBlockState().setValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META, meta);
                level.setBlock(pos, state, Block.UPDATE_NONE);
                var entity = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.create(level, pos, state);
                var loaded = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(level);
                try {
                    var tag = entity.saveWithoutId(new CompoundTag()); loaded.load(tag);
                    check(loaded.blockState() == state && !tag.contains("DropSourceBlockState"), "independent actual carrier saves its own identity even without an owner snapshot");
                } finally { entity.discard(); loaded.discard(); }
            }
        } finally { level.setBlock(pos, savedState, Block.UPDATE_NONE); }
        for (Block block : List.of(ModBlocks.COMPACT_LAUNCHER.get(), ModBlocks.LAUNCH_TABLE.get(), ModBlocks.SAT_DOCK.get()))
            for (Direction facing : Direction.Plane.HORIZONTAL) for (var offset : List.of(new BlockPos(1, 0, 0), new BlockPos(1, 0, 1))) {
                var core = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
                var carrier = independentDummyExpected(block, facing, offset).defaultBlockState();
                var tag = saveFallingFromOwnedDummy(helper, core, carrier, offset);
                check(tag.getCompound("DropSourceBlockState").equals(net.minecraft.nbt.NbtUtils.writeBlockState(carrier)), "validated independent falling source snapshot remains actual carrier rather than core item");
                var loaded = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(level);
                try { loaded.load(tag); check(loaded.blockState() == carrier && loaded.saveWithoutId(new CompoundTag()).getCompound("DropSourceBlockState").equals(tag.getCompound("DropSourceBlockState")), "new carrier and validated snapshot survive native entity load"); }
                finally { loaded.discard(); }
            }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "independentDummyRemoval")
    public static void independentDummiesReplacementAndBreakDropCoreExactlyOnceThroughCurrentLoot(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var corePos = helper.absolutePos(new BlockPos(3, 5, 3)); var area = new AABB(corePos).inflate(8);
        var manager = level.getServer().getLootData(); var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacedTables = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        try (var scope = new FalloutLogConfigScope()) {
            for (String name : independentDummyNames()) for (boolean falloutReplacement : new boolean[]{false, true}) {
                var block = name.endsWith("cargo") ? ModBlocks.SAT_DOCK.get() : name.endsWith("compact_launcher") ? ModBlocks.COMPACT_LAUNCHER.get() : ModBlocks.LAUNCH_TABLE.get();
                var coreState = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.NORTH);
                var owner = (com.hbm.ntm.multiblock.MultiblockCoreBlock) block; var layout = owner.getMultiblockLayout(coreState, level, corePos);
                var offset = layout.offsets().stream().filter(p -> !p.equals(BlockPos.ZERO) && independentDummyExpected(block, Direction.NORTH, p) == ModBlocks.legacyBlock(name).get()).findFirst().orElseThrow();
                var saved = new LinkedHashMap<BlockPos, BlockState>(); saved.put(corePos, level.getBlockState(corePos));
                for (var p : layout.checkOffsets()) { level.getChunkAt(corePos.offset(p)); saved.put(corePos.offset(p), level.getBlockState(corePos.offset(p))); }
                var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
                try {
                    for (var pos : saved.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                    level.setBlock(corePos, coreState, Block.UPDATE_NONE);
                    check(com.hbm.ntm.multiblock.MultiblockHelper.fillLayout(level, corePos, layout), "real owned source layout can be filled before destructive regression");
                    var pos = corePos.offset(offset); var state = level.getBlockState(pos);
                    check(state.is(ModBlocks.legacyBlock(name).get()), "selected cell is exact source plate/port identity");
                    // A current-server override is a recognizable witness of exactly one real core drop evaluation.
                    replacedTables.put(new LootDataId<>(LootDataType.TABLE, block.getLootTable()), LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build());
                    field.set(manager, Map.copyOf(replacedTables));
                    if (falloutReplacement) {
                        scope.custom(falloutLogRule("hbm:tile." + name, 0, "minecraft:gold_block"));
                        check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched(), "real config replacement matches exact independent source cell");
                        check(level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "teardown does not erase the fallout replacement");
                    } else check(level.destroyBlock(pos, true), "ordinary source cell destruction succeeds");
                    check(level.getBlockState(corePos).isAir() && level.getBlockEntity(corePos) == null, "independent source cell removal destroys its actual core");
                    var drops = level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).toList();
                    check(drops.size() == 1 && drops.get(0).getItem().is(Items.EMERALD) && drops.get(0).getItem().getCount() == 1, "source core drops exactly once through current table while independent dummy drops nothing: " + name);
                    for (var p : layout.offsets()) if (!p.equals(BlockPos.ZERO) && !p.equals(offset)) check(level.getBlockState(corePos.offset(p)).isAir(), "core teardown clears siblings under shared safe-removal guard");
                } finally {
                    field.set(manager, previous);
                    com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, corePos, () -> {
                        level.setBlock(corePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                        for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE);
                    });
                    level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "caveSpikeRegistrations")
    public static void caveSpikesRetainAllFourteenSourceVariantsAndCreativeItems(GameTestHelper helper) {
        for (String family : List.of("stalactite", "stalagmite")) for (String variant : caveSpikeVariants()) {
            String name = family + "_" + variant; var id = new ResourceLocation(HbmNtm.MOD_ID, name);
            check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id), "source cave spike variant must be registered: " + name);
            var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
            check(block instanceof com.hbm.ntm.block.LegacyCaveSpikeBlock && block.asItem() != Items.AIR, "source cave variant retains existing shared block implementation and item: " + name);
            check(ModBlocks.BLOCK_TAB_BLOCKS.stream().anyMatch(entry -> entry.get() == block), "all source creative subvariants remain visible: " + name);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "caveSpikeSourceProperties")
    public static void caveSpikesKeepFullSourceOutlineNoCollisionAndActualRockProperties(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var saved = level.getBlockState(pos);
        try {
            for (String family : List.of("stalactite", "stalagmite")) for (String variant : caveSpikeVariants()) {
                var block = ModBlocks.legacyBlock(family + "_" + variant).get(); var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                check(state.getShape(level, pos).bounds().equals(new AABB(0, 0, 0, 1, 1, 1)), "source inherits full local outline, never inferred smaller from sprite: " + state);
                check(state.getCollisionShape(level, pos).isEmpty() && !state.isSolidRender(level, pos), "source noncolliding crossed sprite remains nonopaque");
                check(Math.abs(state.getDestroySpeed(level, pos) - 0.5F) < 0.000001F
                                && Math.abs(block.getExplosionResistance() - 1.2F) < 0.000001F, "source hardness0.5 and actual resistance set2*3/5=1.2");
                check(state.getPistonPushReaction() == net.minecraft.world.level.material.PushReaction.NORMAL, "source rock mobility is normal rather than invented destroy flag");
                check(state.requiresCorrectToolForDrops() && new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state)
                                && !new ItemStack(Items.WOODEN_AXE).isCorrectToolForDrops(state), "old native rock accepts low-tier pick while other tool cannot harvest");
            }
        } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "caveSpikeSourceLoot")
    public static void caveSpikesExistingOrdinarySilkAndFortuneDropsUseCurrentSourceTables(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var manager = level.getServer().getLootData(); var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var changed = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var plain = new ItemStack(Items.WOODEN_PICKAXE); var silk = new ItemStack(Items.DIAMOND_PICKAXE); silk.enchant(Enchantments.SILK_TOUCH, 1);
        var fortune = new ItemStack(Items.DIAMOND_PICKAXE); fortune.enchant(Enchantments.BLOCK_FORTUNE, 7);
        try {
            for (String family : List.of("stalactite", "stalagmite")) for (String variant : caveSpikeVariants()) {
                var block = ModBlocks.legacyBlock(family + "_" + variant).get(); var state = block.defaultBlockState();
                Item expected = caveSpikeExpectedDrop(variant);
                for (var tool : List.of(plain, silk, fortune)) {
                    var drops = Block.getDrops(state, level, pos, null, null, tool);
                    check(expected == null ? drops.isEmpty() : drops.size() == 1 && drops.get(0).is(expected) && drops.get(0).getCount() == 1 && !drops.get(0).hasTag(),
                            "source nonopaque spike has no silk self-drop, quantity/fortune/meta always one material damage0: " + state + " tool=" + tool);
                }
                var key = new LootDataId<>(LootDataType.TABLE, block.getLootTable());
                changed.put(key, LootTable.EMPTY); field.set(manager, Map.copyOf(changed));
                check(Block.getDrops(state, level, pos, null, null, silk).isEmpty(), "current empty datapack table suppresses spike drop without Java material fallback");
                changed.put(key, LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build()); field.set(manager, Map.copyOf(changed));
                var replaced = Block.getDrops(state, level, pos, null, null, plain);
                check(replaced.size() == 1 && replaced.get(0).is(Items.DIAMOND), "same current server resolver uses replaced spike table");
                field.set(manager, previous); changed = new HashMap<>((Map<LootDataId<?>, Object>) previous);
            }
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "caveSpikeSourcePlacement")
    public static void caveSpikesPlayerPlacementAndSupportLossKeepDropsAtModernBoundaries(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3)); var player = FakePlayerFactory.getMinecraft(level);
        try {
            for (String family : List.of("stalactite", "stalagmite")) for (String variant : caveSpikeVariants()) {
                var block = ModBlocks.legacyBlock(family + "_" + variant).get();
                Item expected = caveSpikeExpectedDrop(variant);
                for (int height : new int[]{level.getMinBuildHeight() + 2, level.getMaxBuildHeight() - 2}) {
                    var pos = anchor.atY(height); var saved = new LinkedHashMap<BlockPos, BlockState>();
                    for (var cell : List.of(pos, pos.above(), pos.below(), pos.west())) saved.put(cell, level.getBlockState(cell));
                    var area = new AABB(pos).inflate(1.5D);
                    try {
                        for (var cell : saved.keySet()) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                        level.setBlock(pos.west(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(block, 2));
                        var invalid = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos.west()).relative(Direction.EAST, 0.5), Direction.EAST, pos.west(), false));
                        check(!player.getMainHandItem().useOn(invalid).consumesAction() && level.getBlockState(pos).isAir()
                                        && player.getMainHandItem().getCount() == 2, "unsupported actual source spike placement fails without consuming item: " + family + " y=" + height);
                        var support = family.equals("stalactite") ? pos.above() : pos.below(); Direction face = family.equals("stalactite") ? Direction.DOWN : Direction.UP;
                        level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                        var valid = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(support).relative(face, 0.5), face, support, false));
                        check(player.getMainHandItem().useOn(valid).consumesAction() && level.getBlockState(pos).is(block), "valid player placement follows source support side at dynamic height");
                        level.getEntitiesOfClass(ItemEntity.class, area).forEach(net.minecraft.world.entity.Entity::discard);
                        level.removeBlock(support, false);
                        var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                        check(level.getBlockState(pos).isAir() && (expected == null ? drops.isEmpty() : drops.size() == 1 && drops.get(0).getItem().is(expected) && drops.get(0).getItem().getCount() == 1),
                                "actual neighbor/support destruction delivers exactly one source material via current loot: " + family + " y=" + height);
                    } finally { level.getEntitiesOfClass(ItemEntity.class, area).forEach(net.minecraft.world.entity.Entity::discard);
                        for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE); }
                }
            }
        } finally { player.getInventory().clearContent(); }
        helper.succeed();
    }

    private static List<String> caveSpikeVariants() { return List.of("sulfur", "asbestos", "ice", "snow", "glyphid1", "glyphid2", "glyphid3"); }

    private static Item caveSpikeExpectedDrop(String variant) {
        return switch (variant) {
            case "sulfur" -> ModItems.legacyItem("sulfur").get();
            case "asbestos" -> ModItems.legacyItem("powder_asbestos").get();
            case "ice" -> ModItems.legacyItem("powder_ice").get();
            case "snow" -> Items.SNOWBALL;
            default -> null;
        };
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "caveSpikeFalloutMaterials")
    public static void caveSpikesAllSourceVariantsKeepRockMaterialAndDynamicBottomGuard(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        try (var scope = new FalloutLogConfigScope()) {
            var rule = falloutLogRule("minecraft:stone", null, "minecraft:barrier"); rule.remove("matchesBlock"); rule.addProperty("matchesMaterial", "rock");
            scope.custom(rule);
            for (String family : List.of("stalactite", "stalagmite")) for (String variant : caveSpikeVariants()) {
                var block = ModBlocks.legacyBlock(family + "_" + variant).get(); var state = block.defaultBlockState();
                check(state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE)
                                && state.is(TagKey.create(Registries.BLOCK, new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/rock"))),
                        "every source variant is native rock material and ordinary low-tier pickaxe, including ice/snow-looking source rocks");
                for (int height : new int[]{level.getMinBuildHeight(), level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 2}) {
                    var pos = anchor.atY(height); var saved = level.getBlockState(pos);
                    try {
                        level.setBlock(pos, state, Block.UPDATE_NONE); var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                        boolean expected = height != level.getMinBuildHeight();
                        check(result.matched() == expected && result.restrictDepth() == expected
                                        && level.getBlockState(pos) == (expected ? Blocks.BARRIER.defaultBlockState() : state),
                                "source rock rule applies every variant but retains dimension bottom protection: " + family + "_" + variant + " y=" + height);
                    } finally { level.setBlock(pos, saved, Block.UPDATE_NONE); }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutHbmSourceFamilyInputs")
    public static void falloutHbmSourceFamiliesKeepWildcardAndExactMetadataAcrossCurrentStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var families = com.google.gson.JsonParser.parseString(FalloutHbmFamilyFixtures.DATA).getAsJsonArray();
        var domain = new LinkedHashSet<BlockState>(); var selectors = new ArrayList<Integer>(); selectors.add(null);
        for (int meta = -2; meta <= 17; meta++) selectors.add(meta);
        for (var value : families) for (var variant : value.getAsJsonObject().getAsJsonArray("rows")) {
            var state = falloutFamilyFixtureState(variant.getAsJsonObject()); domain.addAll(state.getBlock().getStateDefinition().getPossibleStates());
        }
        domain.add(Blocks.STONE.defaultBlockState()); domain.add(Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState()); domain.add(ModBlocks.WASTE_LOG.get().defaultBlockState());
        int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var value : families) {
                var family = value.getAsJsonObject(); String source = family.get("source").getAsString();
                for (Integer selector : selectors) {
                    scope.custom(falloutLogRule(source, selector, "minecraft:barrier"), falloutLogRule("minecraft:stone", null, "minecraft:gold_block"));
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty() && falloutLoadedEntries().size() == 2,
                            "source family and every raw selector load without loss/default: " + source + " meta=" + selector);
                    var predicate = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                    for (var state : domain) {
                        boolean expected = false;
                        for (var row : family.getAsJsonArray("rows")) if ((selector == null || selector == -1 || row.getAsJsonObject().get("meta").getAsInt() == selector)
                                && falloutFamilyFixtureMatches(row.getAsJsonObject(), state)) expected = true;
                        check(predicate.test(falloutLoadedContext(level, pos, state)) == expected,
                                "source enum/half/boolean/merged-ID gates are exact: " + source + " meta=" + selector + " state=" + state); controls++;
                    }
                    var foreign = ModBlocks.WASTE_LOG.get().defaultBlockState(); level.setBlock(pos, foreign, Block.UPDATE_NONE); level.random.setSeed(71923L);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, foreign, 20D);
                    check(!result.matched() && !result.restrictDepth() && level.getBlockState(pos) == foreign
                                    && level.random.nextLong() == net.minecraft.util.RandomSource.create(71923L).nextLong(), "foreign family rejection consumes no random or depth");
                }
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(families.size() == 19 && controls == 19 * 21 * domain.size(), "complete source selector x current domain matrix");
        System.out.println("FALLOUT_HBM_FAMILY_INPUT_CONTROLS=" + controls + " DOMAIN_STATES=" + domain.size()); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutHbmSourceFamilyOutputs")
    public static void falloutHbmSourceOutputsKeepAllCanonicalStatesAndInvalidSiblingSafety(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var families = com.google.gson.JsonParser.parseString(FalloutHbmFamilyFixtures.DATA).getAsJsonArray(); int outputs = 0, invalid = 0;
        var saved = new LinkedHashMap<BlockPos, BlockState>(); for (int offset = -2; offset <= 1; offset++) saved.put(pos.above(offset), level.getBlockState(pos.above(offset)));
        try (var scope = new FalloutLogConfigScope()) {
            for (var value : families) {
                var family = value.getAsJsonObject(); if (family.get("input_only").getAsBoolean()) continue;
                String source = family.get("source").getAsString();
                for (var variant : family.getAsJsonArray("rows")) for (boolean secondary : new boolean[]{false, true}) {
                    var row = variant.getAsJsonObject(); var expected = falloutFamilyFixtureState(row);
                    var rule = falloutLogRule("minecraft:stone", null, source);
                    rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(row.get("meta").getAsInt()));
                    if (secondary) { rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); rule.addProperty("chance", 0D); }
                    scope.custom(rule);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "canonical source output is representable: " + row);
                    var entry = falloutLoadedEntries().get(0); var method = entry.getClass().getDeclaredMethod(secondary ? "secondary" : "primary"); method.setAccessible(true);
                    Object outcome = ((List<?>) method.invoke(entry)).get(0); var functionMethod = outcome.getClass().getDeclaredMethod("state"); functionMethod.setAccessible(true);
                    @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) functionMethod.invoke(outcome);
                    check(function.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())) == expected, "actual loaded outcome keeps source canonical state: " + row);
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                    level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_NONE);
                    level.setBlock(pos.below(2), Blocks.DIRT.defaultBlockState(), Block.UPDATE_NONE);
                    if (expected.getBlock() instanceof com.hbm.ntm.block.LegacyTallPlantBlock) {
                        if (expected.getValue(DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER)
                            level.setBlock(pos.below(), expected.setValue(DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), Block.UPDATE_NONE);
                        else level.setBlock(pos.above(), expected.setValue(DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), Block.UPDATE_NONE);
                    }
                    if (expected.getBlock() instanceof com.hbm.ntm.block.LegacyReedsBlock) level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_NONE);
                    if (net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(expected.getBlock()).getPath().startsWith("stalactite_")) level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D);
                    check(result.matched() && result.restrictDepth() && level.getBlockState(pos) == expected, "actual source output applies with valid support/pair: " + row + " secondary=" + secondary);
                    check(net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(expected)) == expected, "canonical source property survives native state serialization"); outputs++;
                }
                for (int bad : new int[]{-2, 16}) {
                    var rule = falloutLogRule("minecraft:stone", null, source);
                    rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(bad));
                    rule.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0));
                    scope.custom(rule); level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty()
                                    && com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                                    && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "invalid source state is skipped without first-variant fallback or losing valid sibling: " + source + " meta=" + bad); invalid++;
                }
            }
        } finally { for (var savedState : saved.entrySet()) level.setBlock(savedState.getKey(), savedState.getValue(), Block.UPDATE_NONE); }
        check(outputs == 158 && invalid == 34, "all79canonical states x primary/secondary and two invalid selectors x17families"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBrickSourceIdentity")
    public static void falloutBrickSourceIdsSeparateLitStateWhileModernExplicitIdStaysWhole(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var block = ModBlocks.legacyBlock("machine_furnace_brick_off").get();
        try (var scope = new FalloutLogConfigScope()) {
            for (boolean active : new boolean[]{false, true}) {
                scope.custom(falloutLogRule("hbm:tile.machine_furnace_brick_" + (active ? "on" : "off"), null, "minecraft:barrier"));
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    level.setBlock(pos, state, Block.UPDATE_NONE);
                    boolean expected = state.getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT) == active;
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                    check(result.matched() == expected && result.restrictDepth() == expected
                                    && level.getBlockState(pos) == (expected ? Blocks.BARRIER.defaultBlockState() : state), "source on/off ID preserves merged LIT distinction: " + state + " active=" + active);
                }
            }
            scope.custom(falloutLogRule("hbm_ntm_rebirth:machine_furnace_brick_off", null, "minecraft:barrier"));
            for (var state : block.getStateDefinition().getPossibleStates()) check(falloutLoadedPredicate(falloutLoadedEntries().get(0)).test(falloutLoadedContext(level, pos, state)), "modern explicit ID retains all its LIT states");
            var rule = falloutLogRule("minecraft:stone", null, "hbm:tile.machine_furnace_brick_on");
            rule.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0)); scope.custom(rule);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "reviewed source ON output is now accepted alongside its valid sibling");
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutHbmFamilyBoundaries")
    public static void falloutHbmFamilyNamesKeepNamespaceAndUnregisteredMissingContentBoundaries(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var names = new ArrayList<String>();
        for (var value : com.google.gson.JsonParser.parseString(FalloutHbmFamilyFixtures.DATA).getAsJsonArray()) {
            var family = value.getAsJsonObject(); if (family.get("input_only").getAsBoolean()) continue;
            String path = family.get("source").getAsString().substring(4);
            for (String namespace : List.of("minecraft", "missing_mod", "hbm_ntm_rebirth")) names.add(namespace + ":" + path);
        }
        names.add("hbm:tile.concrete_liquid");
        for (String name : independentDummyNames()) names.add("missing_mod:tile." + name);
        try (var scope = new FalloutLogConfigScope()) {
            for (String name : names) {
                scope.custom(falloutLogRule(name, null, "minecraft:barrier"), falloutLogRule("minecraft:stone", null, "minecraft:gold_block"));
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().entryCount() == 1
                                && com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1, "source family does not invent unknown namespace or unresolved carrier: " + name);
                var rule = falloutLogRule("minecraft:stone", null, name);
                rule.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0)); scope.custom(rule);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1
                                && falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())).get(0).is(Blocks.GOLD_BLOCK), "unresolved output is diagnosed/skipped with valid sibling retained: " + name);
            }
        }
        check(names.size() == 57, "56foreign namespace spellings plus1source-unregistered carrier checked in both directions"); helper.succeed();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState falloutFamilyFixtureState(com.google.gson.JsonObject row) {
        var id = new ResourceLocation(row.get("block").getAsString()); var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
        check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id), "source family fixture current carrier exists: " + id);
        var state = block.defaultBlockState();
        for (var entry : row.getAsJsonObject("properties").entrySet()) {
            net.minecraft.world.level.block.state.properties.Property property = block.getStateDefinition().getProperty(entry.getKey());
            check(property != null, "source fixture property exists: " + row);
            state = state.setValue(property, (Comparable) property.getValue(entry.getValue().getAsString()).orElseThrow());
        }
        return state;
    }

    private static boolean falloutFamilyFixtureMatches(com.google.gson.JsonObject row, BlockState state) {
        var expected = falloutFamilyFixtureState(row); if (!state.is(expected.getBlock())) return false;
        for (String name : row.getAsJsonObject("properties").keySet()) {
            var property = expected.getBlock().getStateDefinition().getProperty(name);
            if (!state.getValue(property).equals(expected.getValue(property))) return false;
        }
        return true;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutSourceRegistryInputs")
    public static void falloutFullSourceRegistryNamesMatchAllAnchoredBlockStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var fixture = com.google.gson.JsonParser.parseString(FalloutRegistryNameFixtures.DATA).getAsJsonArray();
        var rules = new ArrayList<com.google.gson.JsonObject>();
        for (var value : fixture) rules.add(falloutLogRule(value.getAsJsonObject().get("source").getAsString(), null, "minecraft:barrier"));
        int states = 0;
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(rules.toArray(com.google.gson.JsonObject[]::new));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "every source full registry name loads without skip/default");
            var entries = falloutLoadedEntries(); check(entries.size() == fixture.size(), "all source input rows retained in order");
            for (int index = 0; index < fixture.size(); index++) {
                var row = fixture.get(index).getAsJsonObject(); var key = new ResourceLocation(row.get("modern").getAsString());
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(key);
                check(block != null && net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(key), "source same-binding modern carrier actually registered: " + key);
                check(block.getStateDefinition().getPossibleStates().size() == row.get("states").getAsInt(), "current state inventory for source carrier: " + key);
                var predicate = falloutLoadedPredicate(entries.get(index));
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    boolean expected = !row.get("source").getAsString().equals("hbm:tile.machine_furnace_brick_off")
                            || !state.getValue(com.hbm.ntm.block.BrickFurnaceBlock.LIT);
                    check(predicate.test(falloutLoadedContext(level, pos, state)) == expected, "source registry input identity includes merged old on/off distinction: " + row.get("source") + " -> " + state); states++;
                }
                check(!predicate.test(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())), "source alias never broadens into foreign native stone");
            }
            var original = level.getBlockState(pos);
            try {
                for (String path : List.of("ore_uranium", "waste_log", "sellafield", "glyphid_base")) {
                    scope.custom(falloutLogRule("hbm:tile." + path, null, "minecraft:barrier"));
                    var source = ModBlocks.legacyBlock(path).get().defaultBlockState(); level.setBlock(pos, source, Block.UPDATE_NONE);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D).matched()
                                    && level.getBlockState(pos).is(Blocks.BARRIER), "full source registry matcher is used by actual application: " + path);
                }
                for (String name : falloutUnanchoredFullRegistryNames()) {
                    scope.custom(falloutLogRule(name, null, "minecraft:barrier"), falloutLogRule("minecraft:stone", null, "minecraft:gold_block"));
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().entryCount() == 1
                                    && com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1,
                            "unanchored full old spellings cannot be guessed from existing modern path: " + name);
                }
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        check(fixture.size() == 834 && states == 60171, "all834source names; original60138 states plus33 restored source-carrier states exercised");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutSourceRegistryOutputs")
    public static void falloutFullSourceRegistryNamesResolveEveryAnchoredOutputIdentity(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var fixture = com.google.gson.JsonParser.parseString(FalloutRegistryNameFixtures.DATA).getAsJsonArray();
        var rules = new ArrayList<com.google.gson.JsonObject>();
        for (var value : fixture) rules.add(falloutLogRule("minecraft:stone", null, value.getAsJsonObject().get("source").getAsString()));
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(rules.toArray(com.google.gson.JsonObject[]::new));
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "all source registry outcome names load without lost substitutions");
            var entries = falloutLoadedEntries(); check(entries.size() == fixture.size(), "all source output rows retained in order");
            var context = falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState());
            for (int index = 0; index < fixture.size(); index++) {
                var row = fixture.get(index).getAsJsonObject(); var expected = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(row.get("modern").getAsString()));
                var states = falloutLoadedPrimaryStates(entries.get(index), context);
                check(states.size() == 1 && states.get(0).is(expected), "actual loaded output resolves exact source block identity, including four renamed registrations: " + row);
            }
            var original = level.getBlockState(pos);
            try {
                for (String path : List.of("waste_log", "waste_planks", "sellafield", "sellafield_slaked")) for (boolean secondary : new boolean[]{false, true}) {
                    var rule = falloutLogRule("minecraft:stone", null, "hbm:tile." + path);
                    if (secondary) { rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); rule.addProperty("chance", 0D); }
                    scope.custom(rule);
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                                    && level.getBlockState(pos).is(ModBlocks.legacyBlock(path).get()), "full source primary/secondary output reaches actual world application: " + path + " secondary=" + secondary);
                }
                for (String name : falloutUnanchoredFullRegistryNames()) {
                    var rule = falloutLogRule("minecraft:stone", null, name);
                    rule.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0));
                    scope.custom(rule); level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1
                                    && com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                                    && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "unanchored full old output is skipped without fabricated modern alias: " + name);
                }
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        check(fixture.size() == 834, "all834same-binding source output identities exercised");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutForeignNamespaceInputs")
    public static void falloutForeignNamespaceInputsNeverFallThroughToHbmShortNames(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var fixture = com.google.gson.JsonParser.parseString(FalloutRegistryNameFixtures.DATA).getAsJsonArray();
        var rules = new ArrayList<com.google.gson.JsonObject>(); var registered = new ArrayList<Block>(); int rejected = 0;
        for (String namespace : List.of("minecraft", "missing_mod", "forge")) for (var value : fixture) {
            String path = new ResourceLocation(value.getAsJsonObject().get("modern").getAsString()).getPath(); var id = new ResourceLocation(namespace, path);
            rules.add(falloutLogRule(id.toString(), null, "minecraft:barrier"));
            if (net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id)) registered.add(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id));
            else rejected++;
        }
        rules.add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block"));
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(rules.toArray(com.google.gson.JsonObject[]::new));
            var report = com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport(); var entries = falloutLoadedEntries();
            check(entries.size() == registered.size() + 1 && report.warnings().size() == rejected,
                    "unavailable explicit namespace inputs are diagnosed/skipped, never treated as HBM short names: rejected=" + rejected + " real=" + registered.size() + " actualEntries=" + entries.size());
            for (int index = 0; index < registered.size(); index++) {
                var block = registered.get(index); var predicate = falloutLoadedPredicate(entries.get(index));
                check(predicate.test(falloutLoadedContext(level, pos, block.defaultBlockState())), "actually registered foreign/native ID keeps exact matcher identity");
                for (var value : fixture) {
                    var own = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(value.getAsJsonObject().get("modern").getAsString()));
                    check(!predicate.test(falloutLoadedContext(level, pos, own.defaultBlockState())), "real native same-path identity never broadens to HBM carriers");
                }
            }
            var source = ModBlocks.legacyBlock("ore_uranium").get().defaultBlockState();
            scope.custom(falloutLogRule("missing_mod:ore_uranium", null, "minecraft:gold_block"),
                    falloutLogRule("hbm_ntm_rebirth:ore_uranium", null, "minecraft:diamond_block"));
            level.setBlock(pos, source, Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D).matched()
                            && level.getBlockState(pos).is(Blocks.DIAMOND_BLOCK), "missing foreign source cannot steal actual HBM rule application");
            for (String namespace : List.of("minecraft", "missing_mod", "forge", "hbm_ntm_rebirth"))
                for (String path : List.of("ore_uranium", "machine_reactor", "dungeon_chain", "machine_reactor_small", "machine_zirnox")) {
                    scope.custom(falloutLogRule(namespace + ":tile." + path, null, "minecraft:gold_block"),
                            falloutLogRule("hbm_ntm_rebirth:ore_uranium", null, "minecraft:diamond_block"));
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().entryCount() == 1
                                    && com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1,
                            "source tile prefix/renames apply only to the actual old namespace: " + namespace + ":tile." + path);
                }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(rejected + registered.size() == 2502, "three explicit namespaces x834same-path source carriers checked");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutForeignNamespaceOutputs")
    public static void falloutForeignNamespaceOutputsKeepRealIdsAndSkipUnavailableHbmCollisions(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var fixture = com.google.gson.JsonParser.parseString(FalloutRegistryNameFixtures.DATA).getAsJsonArray();
        var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block"); var outcomes = new com.google.gson.JsonArray();
        var registered = new ArrayList<Block>(); int rejected = 0;
        for (String namespace : List.of("minecraft", "missing_mod", "forge")) for (var value : fixture) {
            String path = new ResourceLocation(value.getAsJsonObject().get("modern").getAsString()).getPath(); var id = new ResourceLocation(namespace, path);
            var outcome = new com.google.gson.JsonArray(); outcome.add(id.toString()); outcome.add(0); outcome.add(1); outcomes.add(outcome);
            if (net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id)) registered.add(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id));
            else rejected++;
        }
        outcomes.add(rule.getAsJsonArray("primarySubstitution").get(0)); rule.add("primarySubstitution", outcomes);
        try (var scope = new FalloutLogConfigScope()) {
            scope.custom(rule);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == rejected,
                    "unavailable explicit namespace outcomes are diagnosed, even when HBM has that short name");
            var states = falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState()));
            check(states.size() == registered.size() + 1, "only actual registered foreign/native outputs and valid sibling remain");
            for (int index = 0; index < registered.size(); index++) check(states.get(index).is(registered.get(index)), "real foreign/native outcome keeps exact ID");
            check(states.get(states.size() - 1).is(Blocks.GOLD_BLOCK), "last valid output sibling remains in source order");
            var actual = falloutLogRule("minecraft:stone", null, "missing_mod:ore_uranium");
            actual.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0));
            scope.custom(actual); level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                            && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "actual outcome selection cannot emit HBM from missing foreign namespace");
            for (String namespace : List.of("minecraft", "missing_mod", "forge", "hbm_ntm_rebirth"))
                for (String path : List.of("ore_uranium", "machine_reactor", "dungeon_chain", "machine_reactor_small", "machine_zirnox")) {
                    var prefixed = falloutLogRule("minecraft:stone", null, namespace + ":tile." + path);
                    prefixed.getAsJsonArray("primarySubstitution").add(falloutLogRule("minecraft:stone", null, "minecraft:gold_block").getAsJsonArray("primarySubstitution").get(0));
                    scope.custom(prefixed);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1
                                    && falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())).get(0).is(Blocks.GOLD_BLOCK),
                            "source tile prefix/renames cannot produce aliases in another namespace: " + namespace + ":tile." + path);
                }
            for (String alias : List.of("ore_uranium", "tile.ore_uranium", "hbm:ore_uranium", "hbm_ntm_rebirth:ore_uranium")) {
                scope.custom(falloutLogRule(alias, null, "minecraft:gold_block"));
                var source = ModBlocks.legacyBlock("ore_uranium").get().defaultBlockState(); level.setBlock(pos, source, Block.UPDATE_NONE);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D).matched()
                                && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "existing unqualified/short-owned/modern explicit input spelling remains supported: " + alias);
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(rejected + registered.size() == 2502, "three explicit namespaces x834same-path output collisions checked");
        helper.succeed();
    }

    private static List<?> falloutLoadedEntries() throws Exception {
        var field = com.hbm.ntm.radiation.LegacyFalloutConversions.class.getDeclaredField("entries"); field.setAccessible(true);
        return (List<?>) field.get(null);
    }

    private static List<String> falloutUnanchoredFullRegistryNames() {
        return List.of("hbm:tile.machine_reactor_breeding", "hbm:tile.chain", "hbm:tile.reactor_research",
                "hbm:tile.reactor_zirnox", "hbm:tile.deepslate_ore_uranium", "hbm:tile.missing_content");
    }

    @SuppressWarnings("unchecked")
    private static java.util.function.Predicate<Object> falloutLoadedPredicate(Object entry) throws Exception {
        var method = entry.getClass().getDeclaredMethod("matcher"); method.setAccessible(true);
        return (java.util.function.Predicate<Object>) method.invoke(entry);
    }

    private static Object falloutLoadedContext(net.minecraft.world.level.Level level, BlockPos pos, BlockState state) throws Exception {
        var type = Class.forName("com.hbm.ntm.radiation.LegacyFalloutConversions$Context");
        var constructor = type.getDeclaredConstructor(net.minecraft.world.level.Level.class, BlockPos.class, BlockState.class, double.class);
        constructor.setAccessible(true); return constructor.newInstance(level, pos, state, 20D);
    }

    private static List<BlockState> falloutLoadedPrimaryStates(Object entry, Object context) throws Exception {
        var method = entry.getClass().getDeclaredMethod("primary"); method.setAccessible(true); var result = new ArrayList<BlockState>();
        for (Object outcome : (List<?>) method.invoke(entry)) {
            var state = outcome.getClass().getDeclaredMethod("state"); state.setAccessible(true);
            @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) state.invoke(outcome);
            result.add(function.apply(context));
        }
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutExplicitEmpty")
    public static void falloutExplicitEmptyConfigDisablesOnlyConversionsAcrossReinitialization(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3)); int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            check(scope.initialize().usingDefaults(), "missing isolated config starts from existing defaults");
            for (int phase = 0; phase < 2; phase++) {
                scope.custom();
                var path = scope.directory.resolve("hbmConfig/hbmFallout.json"); var text = java.nio.file.Files.readString(path);
                for (int reload = 0; reload < 3; reload++) {
                    var report = scope.initialize();
                    check(report.customConfigLoaded() && !report.usingDefaults() && report.entryCount() == 0
                                    && report.warnings().isEmpty() && !report.templateWritten(),
                            "source explicit empty entries stays a successful custom zero-entry table on repeated initialize");
                    check(java.nio.file.Files.readString(path).equals(text), "loader never rewrites explicit empty user input");
                    for (int height : new int[]{level.getMinBuildHeight(), level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 1}) {
                        var pos = anchor.atY(height); var original = level.getBlockState(pos);
                        try {
                            for (var block : List.of(Blocks.STONE, Blocks.OAK_LOG, Blocks.HAY_BLOCK, Blocks.CHEST, ModBlocks.GLYPHID_BASE.get())) {
                                var source = block.defaultBlockState(); level.setBlock(pos, source, Block.UPDATE_NONE);
                                for (int route = 0; route < 2; route++) {
                                    level.random.setSeed(51643L); boolean matched, restricted;
                                    if (route == 0) {
                                        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 18D);
                                        matched = result.matched(); restricted = result.restrictDepth();
                                    } else {
                                        var delegate = com.hbm.config.FalloutConfigJSON.entries.get(0);
                                        matched = delegate.eval(level, pos, source, 18D); restricted = delegate.isSolid();
                                    }
                                    check(!matched && !restricted && level.getBlockState(pos) == source,
                                            "empty source table performs no conversion and leaves depth undecided: " + source + " y=" + height + " route=" + route);
                                    check(level.random.nextLong() == net.minecraft.util.RandomSource.create(51643L).nextLong(), "empty table draws no rule random"); controls++;
                                }
                            }
                        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
                    }
                }
                var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block"); scope.custom(rule);
                var pos = anchor; var original = level.getBlockState(pos);
                try {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 18D).matched()
                                    && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "nonempty valid custom table can replace empty table without stale state");
                } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
            }
        }
        check(controls == 180, "two empty transitions x three reloads x three dynamic heights x five carriers x runtime/delegate");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutInvalidConfig")
    public static void falloutInvalidOrUnusableNonemptyConfigKeepsDiagnosedFallbackAndValidSiblings(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        String[] invalid = {"null", "{}", "{\"entries\":null}", "{\"entries\":{}}", "{\"entries\":[",
                "{\"entries\":[false]}", "{\"entries\":[{}]}",
                "{\"entries\":[{\"matchesBlock\":\"missing_mod:missing_block\",\"primarySubstitution\":[[\"minecraft:gold_block\",0,1]]}]}"};
        try (var scope = new FalloutLogConfigScope()) {
            var path = scope.directory.resolve("hbmConfig/hbmFallout.json"); java.nio.file.Files.createDirectories(path.getParent());
            for (String input : invalid) {
                java.nio.file.Files.writeString(path, input, java.nio.charset.StandardCharsets.UTF_8); var report = scope.initialize();
                check(!report.customConfigLoaded() && report.usingDefaults() && report.entryCount() > 0 && !report.warnings().isEmpty(),
                        "invalid root/entry or nonempty all-unusable table keeps diagnosed existing fallback: " + input);
                check(java.nio.file.Files.readString(path).equals(input), "fallback never overwrites invalid user input");
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 18D).matched()
                                && level.getBlockState(pos).is(ModBlocks.SELLAFIELD_SLAKED.get()), "actual fallback still evaluates existing default rules");
            }
            var valid = falloutLogRule("minecraft:stone", null, "minecraft:gold_block");
            var unavailable = falloutLogRule("missing_mod:missing_block", null, "minecraft:diamond_block");
            scope.custom(unavailable, valid);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().entryCount() == 1
                            && !com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "usable sibling survives diagnosed unavailable entry");
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 18D).matched()
                            && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "valid custom sibling overrides defaults through actual application");
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutHbmWildcard")
    public static void falloutHbmMetadataWildcardRetainsEveryExistingLevelAndVariant(GameTestHelper helper) throws Exception {
        assertFalloutHbmMetadataSelectors(helper, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutHbmExactMetadata")
    public static void falloutHbmMetadataUsesRawEqualityWithoutClampingInvalidSelectors(GameTestHelper helper) throws Exception {
        assertFalloutHbmMetadataSelectors(helper, false);
    }

    private static void assertFalloutHbmMetadataSelectors(GameTestHelper helper, boolean wildcard) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var names = List.of("sellafield", "sellafield_slaked", "sellafield_bedrock", "ore_sellafield_diamond",
                "ore_sellafield_emerald", "ore_sellafield_uranium_scorched", "ore_sellafield_schrabidium", "ore_sellafield_radgem",
                "glyphid_base", "glyphid_spawner");
        var selectors = new ArrayList<Integer>();
        if (wildcard) { selectors.add(null); selectors.add(-1); }
        else for (int value = -2; value <= 17; value++) if (value != -1) selectors.add(value);
        int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            var field = com.hbm.ntm.radiation.LegacyFalloutConversions.class.getDeclaredField("entries"); field.setAccessible(true);
            var contextClass = Class.forName("com.hbm.ntm.radiation.LegacyFalloutConversions$Context");
            var constructor = contextClass.getDeclaredConstructor(net.minecraft.world.level.Level.class, BlockPos.class, BlockState.class, double.class);
            constructor.setAccessible(true);
            for (String name : names) {
                var block = ModBlocks.legacyBlock(name).get();
                for (Integer selector : selectors) {
                    var rule = falloutLogRule("hbm_ntm_rebirth:" + name, selector, "hbm_ntm_rebirth:sellafield_bedrock");
                    rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(15));
                    scope.custom(rule);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "existing source state rule loads: " + name + " meta=" + selector);
                    Object entry = ((List<?>) field.get(null)).get(0); var method = entry.getClass().getDeclaredMethod("matcher"); method.setAccessible(true);
                    @SuppressWarnings("unchecked") var predicate = (java.util.function.Predicate<Object>) method.invoke(entry);
                    for (var state : block.getStateDefinition().getPossibleStates()) {
                        int meta = state.hasProperty(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL)
                                ? state.getValue(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL)
                                : state.hasProperty(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL)
                                ? state.getValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL)
                                : state.getValue(com.hbm.ntm.block.LegacyGlyphidSpawnerBlock.VARIANT);
                        boolean expected = selector == null || selector == -1 || selector == meta;
                        check(predicate.test(constructor.newInstance(level, pos, state, 20D)) == expected,
                                "source raw metadata equality/-1 gate: " + state + " selector=" + selector);
                        level.setBlock(pos, state, Block.UPDATE_NONE); level.random.setSeed(71643L);
                        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                        boolean applied = expected && !(state.is(ModBlocks.SELLAFIELD_BEDROCK.get()) && meta == 15);
                        check(result.matched() == applied && result.restrictDepth() == applied
                                        && level.getBlockState(pos) == (applied ? ModBlocks.SELLAFIELD_BEDROCK.get().defaultBlockState()
                                        .setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, 15) : state),
                                "actual loaded source selector and independent bedrock non-upgrade guard: " + state + " selector=" + selector);
                        if (!expected) check(level.random.nextLong() == net.minecraft.util.RandomSource.create(71643L).nextLong(),
                                "rejected metadata does not draw an outcome");
                        controls++;
                    }
                    var foreign = Blocks.STONE.defaultBlockState(); level.setBlock(pos, foreign, Block.UPDATE_NONE);
                    check(!predicate.test(constructor.newInstance(level, pos, foreign, 20D))
                                    && !com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, foreign, 20D).matched(),
                            "wildcard/exact metadata keeps block identity gate");
                }
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(controls == (wildcard ? 248 : 2356), "all124existing states x requested selectors exercised");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutSameState")
    public static void falloutSameStateOutcomeStopsAtFirstSuccessAndKeepsItsDepthFlag(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        var sources = List.of(Blocks.STONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(),
                Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                ModBlocks.SELLAFIELD.get().defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL, 3));
        String[] inputs = {"minecraft:stone", "minecraft:planks", "minecraft:log", "hbm_ntm_rebirth:sellafield"};
        int[] metas = {0, 0, 5, 3}; int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (int sourceIndex = 0; sourceIndex < sources.size(); sourceIndex++) {
                var source = sources.get(sourceIndex);
                for (boolean depth : new boolean[]{false, true}) for (boolean secondary : new boolean[]{false, true}) {
                    var first = falloutLogRule(inputs[sourceIndex], null, inputs[sourceIndex]);
                    first.addProperty("restrictDepth", depth);
                    first.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(metas[sourceIndex]));
                    if (secondary) {
                        first.add("secondarySubstitutions", first.remove("primarySubstitution")); first.addProperty("chance", 0D);
                    }
                    var later = falloutLogRule(inputs[sourceIndex], null, "minecraft:gold_block"); later.addProperty("restrictDepth", !depth);
                    scope.custom(first, later);
                    for (int height : explosionBarkHeights(level, anchor)) {
                        var pos = anchor.atY(height); var original = level.getBlockState(pos);
                        try {
                            for (int route = 0; route < 2; route++) {
                                level.setBlock(pos, source, Block.UPDATE_NONE); level.random.setSeed(64231L);
                                var reference = seedSourceFalloutSelection(64231L);
                                if (secondary) reference.nextDouble(); reference.nextInt(1);
                                boolean matched, restricted;
                                if (route == 0) {
                                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D);
                                    matched = result.matched(); restricted = result.restrictDepth();
                                } else {
                                    var delegate = com.hbm.config.FalloutConfigJSON.entries.get(0);
                                    matched = delegate.eval(level, pos, source, 20D); restricted = delegate.isSolid();
                                }
                                check(matched && restricted == depth && level.getBlockState(pos) == source,
                                        "source same-state success prevents later conversion and retains selected depth flag: " + source + " secondary=" + secondary + " depth=" + depth + " y=" + height + " route=" + route);
                                check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "same-state success draws exactly first rule's source chance/outcome sequence");
                                check(level.random.nextLong() == net.minecraft.util.RandomSource.create(64231L).nextLong(), "same-state success does not draw world RNG");
                                controls++;
                            }
                        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
                    }
                }
            }
        }
        check(controls == 96, "four carriers x two depth flags x primary/secondary x three modern heights x runtime/delegate checked");
        helper.succeed();
    }

    private static java.util.Map<BlockState, Integer> falloutVanillaSubtypeOracle() {
        var result = new java.util.LinkedHashMap<BlockState, Integer>();
        for (var family : com.google.gson.JsonParser.parseString(FalloutVanillaSubtypeFixtures.DATA).getAsJsonArray()) {
            for (var element : family.getAsJsonObject().getAsJsonArray("rows")) {
                var row = element.getAsJsonObject(); var expected = falloutFamilyFixtureState(row);
                for (var state : expected.getBlock().getStateDefinition().getPossibleStates()) if (falloutFamilyFixtureMatches(row, state)) {
                    var old = result.putIfAbsent(state, row.get("meta").getAsInt());
                    check(old == null || old.intValue() == row.get("meta").getAsInt(), "source subtype world metadata is unambiguous");
                }
            }
        }
        check(result.size() == FalloutVanillaSubtypeFixtures.CURRENT_STATES, "source subtype oracle covers all current source and derived states");
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutVanillaSubtypeInput")
    public static void falloutVanillaSubtypeSourceNamesKeepExactMetadataAndIndependentFamilies(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var value : com.google.gson.JsonParser.parseString(FalloutVanillaSubtypeFixtures.DATA).getAsJsonArray()) {
                var family = value.getAsJsonObject(); String name = family.get("source").getAsString();
                for (int selector = -2; selector <= 16; selector++) {
                    scope.custom(falloutLogRule(name, selector, "minecraft:gold_block"), falloutLogRule("minecraft:stone", null, "minecraft:iron_block"));
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().entryCount() == 2
                                    && com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(),
                            "every source subtype identity and selector loads without skip or fallback: " + name);
                    var matcher = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                    for (var rowElement : family.getAsJsonArray("rows")) {
                        var row = rowElement.getAsJsonObject(); var expected = falloutFamilyFixtureState(row);
                        for (var state : expected.getBlock().getStateDefinition().getPossibleStates()) if (falloutFamilyFixtureMatches(row, state)) {
                            boolean accepted = selector == -1 || selector == row.get("meta").getAsInt();
                            check(matcher.test(falloutLoadedContext(level, pos, state)) == accepted,
                                    "old subtype/meta family retains exact identity, source stage/axis, and modern derived connection states: " + name + " meta=" + selector + " state=" + state);
                            cases++;
                        }
                    }
                    check(!matcher.test(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())), "subtype source identity rejects unrelated native stone");
                }
            }
        }
        check(cases == FalloutVanillaSubtypeFixtures.CURRENT_STATES * 19, "source families x complete state domain x19 exact/wildcard/invalid selectors");
        HbmNtm.LOGGER.info("FALLOUT_VANILLA_SUBTYPE_INPUT_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutVanillaSubtypeOutput")
    public static void falloutVanillaSubtypeOutputsRetainSourceWorldMetadataAndInvalidSiblingGuards(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); var support = level.getBlockState(pos.below()); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            for (var value : com.google.gson.JsonParser.parseString(FalloutVanillaSubtypeFixtures.DATA).getAsJsonArray()) {
                var family = value.getAsJsonObject(); String name = family.get("source").getAsString();
                for (var rowElement : family.getAsJsonArray("rows")) {
                    var row = rowElement.getAsJsonObject();
                    if (row.has("input_only") && row.get("input_only").getAsBoolean()) continue;
                    int metadata = row.get("meta").getAsInt(); var expected = falloutFamilyFixtureState(row);
                    for (boolean secondary : new boolean[] {false, true}) {
                        var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block");
                        var outcome = rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray(); outcome.set(0, new com.google.gson.JsonPrimitive(name)); outcome.set(1, new com.google.gson.JsonPrimitive(metadata));
                        if (secondary) { rule.addProperty("chance", 0); rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); }
                        scope.custom(rule);
                        check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "valid source subtype output resolves without warnings: " + name + " meta=" + metadata);
                        if (!secondary) check(falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())).get(0) == expected,
                                "source world state is resolved before any native placement callbacks");
                        level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                        var choice = seedSourceFalloutSelection(73931L + cases); if (secondary) choice.nextDouble(); choice.nextInt(1);
                        var actual = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D);
                        if (name.equals("minecraft:redstone_wire")) {
                            check(actual.matched() && level.getBlockState(pos).is(Blocks.REDSTONE_WIRE)
                                    && level.getBlockState(pos).getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER) == 0,
                                    "source and modern native onBlockAdded recompute an unpowered isolated wire after its requested state resolves");
                        } else check(actual.matched() && level.getBlockState(pos) == expected,
                                "source world metadata output keeps raw age/level/flags and subtype identity");
                        check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == choice.nextLong(), "subtype output lookup adds no draws"); cases++;
                    }
                }
                for (int invalid : new int[] {-2, 16}) {
                    var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block");
                    var bad = new com.google.gson.JsonArray(); bad.add(name); bad.add(invalid); bad.add(1); rule.getAsJsonArray("primarySubstitution").add(bad);
                    scope.custom(rule);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1, "invalid subtype output is diagnosed, never clamped to first variant");
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                            && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "invalid subtype sibling preserves the valid output"); cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); level.setBlock(pos.below(), support, Block.UPDATE_NONE); }
        check(cases == FalloutVanillaSubtypeFixtures.CANONICAL_OUTPUTS * 2 + FalloutVanillaSubtypeFixtures.FAMILIES * 2,
                "all source canonical outputs in both branches plus two invalid sibling controls per family");
        HbmNtm.LOGGER.info("FALLOUT_VANILLA_SUBTYPE_OUTPUT_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutVanillaSubtypeGlobal")
    public static void falloutVanillaSubtypeGlobalMetadataUsesWorldBitsAcrossDerivedStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var oracle = falloutVanillaSubtypeOracle(); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (int selector : new int[] {-2, -1, 0, 1, 5, 8, 13, 15, 16}) {
                var rule = falloutLogRule("minecraft:stone", selector, "minecraft:gold_block"); rule.remove("matchesBlock"); rule.addProperty("mustBeOpaque", true); scope.custom(rule);
                var matcher = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                for (var entry : oracle.entrySet()) {
                    var state = entry.getKey(); boolean expected = state.isSolidRender(level, pos) && (selector == -1 || selector == entry.getValue());
                    check(matcher.test(falloutLoadedContext(level, pos, state)) == expected, "global selector uses source subtype/stage/axis and native opacity together"); cases++;
                }
            }
        }
        check(cases == FalloutVanillaSubtypeFixtures.CURRENT_STATES * 9, "all source states x9 raw selectors"); HbmNtm.LOGGER.info("FALLOUT_VANILLA_SUBTYPE_GLOBAL_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutVanillaSubtypeManual")
    public static void falloutVanillaSubtypeManualStateInputRetainsMetadataAndRejectionRandomStream(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); var oracle = falloutVanillaSubtypeOracle(); int cases = 0;
        try {
            for (var entry : oracle.entrySet()) for (int selector : new int[] {entry.getValue(), entry.getValue() == 0 ? 1 : 0}) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(entry.getKey().getBlock()).mM(selector).prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1));
                boolean expected = selector == entry.getValue(); long seed = 21139L + cases * 17L;
                var choice = seedSourceFalloutSelection(seed); if (expected) choice.nextInt(1); level.random.setSeed(seed);
                check(rule.eval(level, pos, entry.getKey(), 20D) == expected && level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : Blocks.STONE), "manual input shares exact subtype world metadata, ignoring only derived connections/waterlogging");
                check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == choice.nextLong(), "manual subtype rejection precedes weight draw");
                check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "subtype lookup never touches world RNG"); cases++;
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == FalloutVanillaSubtypeFixtures.CURRENT_STATES * 2, "all source states with matching/wrong selectors"); HbmNtm.LOGGER.info("FALLOUT_VANILLA_SUBTYPE_MANUAL_CASES={}", cases); helper.succeed();
    }

    private static List<com.google.gson.JsonObject> falloutRawDeviceFamilies() {
        var result = new ArrayList<com.google.gson.JsonObject>();
        for (String data : FalloutRawDeviceFixtures.FAMILIES) result.add(com.google.gson.JsonParser.parseString(data).getAsJsonArray().get(0).getAsJsonObject());
        return result;
    }

    private static java.util.Map<BlockState, Integer> falloutRawDeviceOracle(com.google.gson.JsonObject family) {
        var result = new java.util.LinkedHashMap<BlockState, Integer>();
        for (var element : family.getAsJsonArray("rows")) {
            var row = element.getAsJsonObject();
            if (row.has("suspended") || row.has("command_powered")) continue;
            var block = falloutFamilyFixtureState(row).getBlock();
            for (var state : block.getStateDefinition().getPossibleStates()) if (falloutFamilyFixtureMatches(row, state)) {
                Integer old = result.putIfAbsent(state, row.get("meta").getAsInt());
                check(old == null || old.intValue() == row.get("meta").getAsInt(), "independent raw/device oracle is unambiguous");
            }
        }
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRawDeviceInput")
    public static void falloutRawDeviceSourceSelectorsKeepRawFieldsAndDerivedStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0, states = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var family : falloutRawDeviceFamilies()) {
                var oracle = falloutRawDeviceOracle(family); if (oracle.isEmpty()) continue; states += oracle.size();
                var blocks = new HashSet<Block>(); oracle.keySet().forEach(state -> blocks.add(state.getBlock()));
                for (int meta = -2; meta <= 16; meta++) {
                    String source = family.get("source").getAsString();
                    scope.custom(falloutLogRule(source, meta, "minecraft:gold_block"), falloutLogRule("minecraft:stone", null, "minecraft:iron_block"));
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "source raw/device selector loads: " + source);
                    var matcher = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                    for (var block : blocks) for (var state : block.getStateDefinition().getPossibleStates()) {
                        Integer expected = oracle.get(state);
                        check(matcher.test(falloutLoadedContext(level, pos, state)) == (expected != null && (meta == -1 || meta == expected)),
                                "raw fields and old stored flags determine selector; derived fields do not: " + source + " selector=" + meta + " state=" + state); cases++;
                    }
                    check(!matcher.test(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())), "source selector retains exact identity");
                }
            }
        }
        check(states == 35189, "all34560 raw states and629 exact state-only device states;140 contextual and32 modern button-face states separate");
        HbmNtm.LOGGER.info("FALLOUT_RAW_DEVICE_INPUT_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRawDeviceOutput")
    public static void falloutRawDeviceOutputsResolveCanonicalStatesBeforeNativeCallbacks(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            for (var family : falloutRawDeviceFamilies()) {
                String source = family.get("source").getAsString(); var valid = new HashSet<Integer>();
                for (var element : family.getAsJsonArray("rows")) {
                    var row = element.getAsJsonObject(); if (row.has("input_only") && row.get("input_only").getAsBoolean()) continue;
                    int meta = row.get("meta").getAsInt(); valid.add(meta);
                    for (boolean secondary : new boolean[] {false, true}) {
                        var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block"); var outcome = rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray();
                        outcome.set(0, new com.google.gson.JsonPrimitive(source)); outcome.set(1, new com.google.gson.JsonPrimitive(meta));
                        if (secondary) { rule.addProperty("chance", 0D); rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); }
                        scope.custom(rule); check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "canonical raw/device output resolves: " + source + ":" + meta);
                        var entry = falloutLoadedEntries().get(0); var branch = entry.getClass().getDeclaredMethod(secondary ? "secondary" : "primary"); branch.setAccessible(true);
                        var selected = ((List<?>) branch.invoke(entry)).get(0); var function = selected.getClass().getDeclaredMethod("state"); function.setAccessible(true);
                        @SuppressWarnings("unchecked") var resolver = (java.util.function.Function<Object, BlockState>) function.invoke(selected);
                        var actual = resolver.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState()));
                        check(falloutFamilyFixtureMatches(row, actual), "independent source fields retained before native callbacks: " + row);
                        if (actual.getBlock() instanceof com.hbm.ntm.block.conveyor.ConveyorBlock) {
                            check(actual.getValue(com.hbm.ntm.block.conveyor.ConveyorBlock.FACING) == Direction.from3DDataValue(2 + ((meta - 2) % 4)), "conveyor factory retains source direction");
                            check(actual.getValue(com.hbm.ntm.block.conveyor.ConveyorBlock.PATH).ordinal() == (meta - 2) / 4, "conveyor factory retains source path");
                        }
                        cases++;
                    }
                }
                for (int meta = -2; meta <= 16; meta++) if (!valid.contains(meta)) {
                    var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block"); var bad = new com.google.gson.JsonArray(); bad.add(source); bad.add(meta); bad.add(1); rule.getAsJsonArray("primarySubstitution").add(bad); scope.custom(rule);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().size() == 1, "noncanonical source output rejected before native helper clamps");
                    check(falloutLoadedPrimaryStates(falloutLoadedEntries().get(0), falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())).equals(List.of(Blocks.GOLD_BLOCK.defaultBlockState())), "invalid sibling never replaces or discards valid output"); cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 1131, "371 canonical outputs x both branches plus389 invalid source outcomes");
        HbmNtm.LOGGER.info("FALLOUT_RAW_DEVICE_OUTPUT_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRawDeviceSharedGate")
    public static void falloutRawDeviceGlobalAndManualInputsShareExactMetadataBeforeRandom(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var family : falloutRawDeviceFamilies()) for (var entry : falloutRawDeviceOracle(family).entrySet()) {
                for (int meta : new int[] {entry.getValue(), entry.getValue() == 0 ? 1 : 0, -1, -2, 16}) {
                    boolean expected = meta == -1 || meta == entry.getValue();
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(entry.getKey(), meta) == expected, "state-only shared gate reads source raw/flags"); cases++;
                }
                for (int meta : new int[] {entry.getValue(), entry.getValue() == 0 ? 1 : 0}) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE); long seed = 74321L + cases;
                    var reference = seedSourceFalloutSelection(seed); boolean expected = meta == entry.getValue(); if (expected) reference.nextInt(1); level.random.setSeed(seed);
                    var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(entry.getKey().getBlock()).mM(meta).prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1));
                    check(rule.eval(level, pos, entry.getKey(), 20D) == expected, "manual actual-state route shares raw/device metadata");
                    check(level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : Blocks.STONE), "manual selector preserves rejected target");
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "rejected metadata consumes no selection RNG");
                    check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "metadata gate consumes no world RNG"); cases++;
                }
            }
            for (int meta : new int[] {-2, -1, 0, 5, 8, 15, 16}) {
                var rule = falloutLogRule("minecraft:stone", meta, "minecraft:gold_block"); rule.remove("matchesBlock"); rule.addProperty("mustBeOpaque", true); scope.custom(rule);
                var predicate = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                for (var family : falloutRawDeviceFamilies()) for (var entry : falloutRawDeviceOracle(family).entrySet()) {
                    check(predicate.test(falloutLoadedContext(level, pos, entry.getKey())) == (entry.getKey().isSolidRender(level, pos) && (meta == -1 || meta == entry.getValue())), "global JSON gate uses same metadata as named/manual routes"); cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 492646, "35189 pure source states x seven shared/manual checks plus seven global selectors");
        HbmNtm.LOGGER.info("FALLOUT_RAW_DEVICE_SHARED_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRawDeviceContext")
    public static void falloutDeviceContextUsesLoadedSupportAndCommandStateAtModernHeights(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (int y : explosionBarkHeights(level, anchor)) {
                var pos = anchor.atY(y); var previous = level.getBlockState(pos); var below = level.getBlockState(pos.below()); var underSupport = level.getBlockState(pos.below(2));
                try {
                    var supports = new java.util.LinkedHashMap<BlockState, Boolean>();
                    supports.put(Blocks.STONE.defaultBlockState(), false); supports.put(Blocks.OAK_SLAB.defaultBlockState(), true);
                    supports.put(Blocks.OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP), false);
                    supports.put(Blocks.HOPPER.defaultBlockState(), false); supports.put(Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8), false);
                    supports.put(Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 7), true); supports.put(Blocks.FARMLAND.defaultBlockState(), true);
                    supports.put(Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP), false);
                    supports.put(Blocks.OAK_STAIRS.defaultBlockState(), true);
                    for (var supported : supports.entrySet()) {
                        var support = supported.getKey(); boolean suspended = supported.getValue();
                        level.setBlock(pos.below(2), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                        for (var state : Blocks.TRIPWIRE.getStateDefinition().getPossibleStates()) {
                            int meta = (state.getValue(net.minecraft.world.level.block.TripWireBlock.POWERED) ? 1 : 0) | (suspended ? 2 : 0) | (state.getValue(net.minecraft.world.level.block.TripWireBlock.ATTACHED) ? 4 : 0) | (state.getValue(net.minecraft.world.level.block.TripWireBlock.DISARMED) ? 8 : 0);
                            for (int selector : new int[] {meta, meta ^ 2}) for (int route = 0; route < 3; route++) {
                                level.setBlock(pos.below(), support, Block.UPDATE_NONE); level.setBlock(pos, Blocks.TRIPWIRE.defaultBlockState(), Block.UPDATE_NONE); level.setBlock(pos, state, Block.UPDATE_NONE);
                                check(level.getBlockState(pos) == state && level.getBlockState(pos.below()) == support, "context fixture retains actual native state and source support");
                                var rule = falloutLogRule("minecraft:tripwire", selector, "minecraft:gold_block"); if (route == 1) { rule.remove("matchesBlock"); rule.addProperty("matchesMaterial", "circuits"); } scope.custom(rule);
                                boolean result = route == 2 ? new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(Blocks.TRIPWIRE).mM(selector).prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1)).eval(level, pos, state, 20D)
                                        : com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched();
                                check(result == (selector == meta), "tripwire uses source solid-top suspension, not connection flags: y=" + y + " support=" + support + " route=" + route); cases++;
                            }
                        }
                    }
                    for (var state : Blocks.COMMAND_BLOCK.getStateDefinition().getPossibleStates()) for (boolean powered : new boolean[] {false, true}) for (int selector : new int[] {0, 1}) for (int route = 0; route < 2; route++) {
                        level.setBlock(pos, state, Block.UPDATE_NONE); var command = (net.minecraft.world.level.block.entity.CommandBlockEntity) level.getBlockEntity(pos); command.setPowered(powered);
                        scope.custom(falloutLogRule("minecraft:command_block", selector, "minecraft:gold_block"));
                        boolean result = route == 0 ? com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched() : new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(Blocks.COMMAND_BLOCK).mM(selector).prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1)).eval(level, pos, state, 20D);
                        check(result == (selector == (powered ? 1 : 0)), "command metadata comes from existing BE power, ignoring modern facing/conditional"); cases++;
                    }
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    for (Block block : List.of(Blocks.TRIPWIRE, Blocks.COMMAND_BLOCK)) {
                        scope.custom(falloutLogRule(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).toString(), 0, "minecraft:gold_block"));
                        check(!com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, block.defaultBlockState(), 20D).matched(), "detached state cannot invent actual context");
                        var far = pos.offset(160000, 0, 160000); check(!level.hasChunkAt(far), "unloaded context fixture");
                        check(!com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, far, block.defaultBlockState(), 20D).matched() && !level.hasChunkAt(far), "context lookup does not load chunks"); cases += 2;
                    }
                } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); level.setBlock(pos.below(), below, Block.UPDATE_NONE); level.setBlock(pos.below(2), underSupport, Block.UPDATE_NONE); }
            }
        }
        check(cases == 21036, "three modern heights with nine source support classes, complete tripwire/command states and detached/unloaded controls");
        HbmNtm.LOGGER.info("FALLOUT_RAW_DEVICE_CONTEXT_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutRawDevicePlacement")
    public static void falloutRawDevicePlacementKeepsSelectedMetadataAndActualSameSourceFields(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int outputs = 0, noops = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var family : falloutRawDeviceFamilies()) {
                String source = family.get("source").getAsString(); boolean raw = source.startsWith(HbmNtm.MOD_ID + ":");
                var seen = new HashSet<Integer>();
                for (var element : family.getAsJsonArray("rows")) {
                    var row = element.getAsJsonObject(); int meta = row.get("meta").getAsInt();
                    if ((row.has("input_only") && row.get("input_only").getAsBoolean()) || !seen.add(meta)) continue;
                    Block block = falloutFamilyFixtureState(row).getBlock();
                    if (raw || block == Blocks.COMMAND_BLOCK) for (int route = 0; route < 3; route++) {
                        level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE); long seed = 97111L + outputs;
                        var choice = seedSourceFalloutSelection(seed); if (route == 1) choice.nextDouble(); choice.nextInt(1);
                        var rule = falloutLogRule("minecraft:stone", null, source); rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(meta));
                        if (route == 1) { rule.addProperty("chance", 0D); rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); } scope.custom(rule);
                        boolean result = route == 2 ? new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(Blocks.STONE).prim(new com.hbm.util.Tuple.Triplet<>(block, meta, 1)).eval(level, pos, Blocks.STONE.defaultBlockState(), 20D)
                                : com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched();
                        check(result && falloutFamilyFixtureMatches(row, level.getBlockState(pos)), "real placement shares selected source metadata across JSON primary/secondary/manual");
                        if (block == Blocks.COMMAND_BLOCK) check(((net.minecraft.world.level.block.entity.CommandBlockEntity) level.getBlockEntity(pos)).isPowered() == (meta == 1), "command output uses native BE powered field");
                        check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == choice.nextLong(), "real output draws source selection sequence once"); outputs++;
                    }
                    if (row.has("suspended") || row.has("command_powered")) continue;
                    BlockState derived = null;
                    for (var state : block.getStateDefinition().getPossibleStates()) if (falloutFamilyFixtureMatches(row, state)) derived = state;
                    if (derived == null) continue;
                    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_NONE); level.setBlock(pos, derived, Block.UPDATE_NONE);
                    if (level.getBlockState(pos) != derived) continue; // Native placement legitimately removed/recomputed this unsupported cell.
                    var rule = falloutLogRule(source, meta, source); rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(meta)); scope.custom(rule);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, derived, 20D).matched() && level.getBlockState(pos) == derived,
                            "same actual source identity/meta preserves modern derived fields: " + derived); noops++;
                }
            }
            var raw = (com.hbm.ntm.block.conveyor.ConveyorBlock) ModBlocks.CONVEYOR.get(); var input = raw.stateFromLegacyMetadata(5); level.setBlock(pos, input, Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, raw.stateFromLegacyMetadata(4), 4, raw, 4)
                    && level.getBlockState(pos).getValue(com.hbm.ntm.block.conveyor.ConveyorBlock.LEGACY_METADATA) == 4, "output no-op checks actual cell metadata, not supplied carrier/raw input");
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(outputs == 264 && noops > 200, "all86 raw and2 command outputs x three routes; all stable source device no-op contracts");
        HbmNtm.LOGGER.info("FALLOUT_RAW_DEVICE_PLACEMENT_CASES={} SAME_SOURCE_CASES={}", outputs, noops); helper.succeed();
    }

    private static java.util.Map<BlockState, Integer> falloutKnownMetadataOracle() {
        var result = new java.util.LinkedHashMap<BlockState, Integer>();
        java.util.function.BiConsumer<BlockState, Integer> add = (state, metadata) -> {
            var previous = result.putIfAbsent(state, metadata);
            check(previous == null || previous.equals(metadata), "independent source fixtures agree on world metadata: " + state);
        };
        for (var value : com.google.gson.JsonParser.parseString(FalloutHbmFamilyFixtures.DATA).getAsJsonArray()) {
            for (var element : value.getAsJsonObject().getAsJsonArray("rows")) {
                var row = element.getAsJsonObject(); var expected = falloutFamilyFixtureState(row);
                for (var state : expected.getBlock().getStateDefinition().getPossibleStates()) {
                    if (falloutFamilyFixtureMatches(row, state)) add.accept(state, row.get("meta").getAsInt());
                }
            }
        }
        var logs = explosionSourceLogsAndWoods();
        for (int index = 0; index < logs.size(); index++) for (var state : logs.get(index).getStateDefinition().getPossibleStates()) {
            int axis = index >= 6 ? 12 : switch (state.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)) {
                case Y -> 0; case X -> 4; case Z -> 8;
            };
            add.accept(state, ((index % 6) & 3) | axis);
        }
        var simple = falloutSourcePlanksSnowAndSand();
        for (int i = 0; i < simple.size(); i++) add.accept(simple.get(i), i < 6 ? i : i < 14 ? i - 6 : i - 14);
        for (String name : List.of("sellafield", "sellafield_slaked", "sellafield_bedrock", "ore_sellafield_diamond",
                "ore_sellafield_emerald", "ore_sellafield_uranium_scorched", "ore_sellafield_schrabidium", "ore_sellafield_radgem",
                "glyphid_base", "glyphid_spawner")) {
            for (var state : ModBlocks.legacyBlock(name).get().getStateDefinition().getPossibleStates()) {
                int metadata = state.hasProperty(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL)
                        ? state.getValue(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL)
                        : state.hasProperty(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL)
                        ? state.getValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL)
                        : state.getValue(com.hbm.ntm.block.LegacyGlyphidSpawnerBlock.VARIANT);
                add.accept(state, metadata);
            }
        }
        for (var block : List.of(ModBlocks.DUMMY_PLATE_CARGO.get(), ModBlocks.DUMMY_PLATE_COMPACT_LAUNCHER.get(),
                ModBlocks.DUMMY_PORT_COMPACT_LAUNCHER.get(), ModBlocks.DUMMY_PLATE_LAUNCH_TABLE.get(), ModBlocks.DUMMY_PORT_LAUNCH_TABLE.get())) {
            for (var state : block.getStateDefinition().getPossibleStates()) add.accept(state,
                    state.getValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META));
        }
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutKnownStateGlobalMetadata")
    public static void falloutKnownStateMetadataFiltersMaterialTagOpaqueAndCombinedJsonRules(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var oracle = falloutKnownMetadataOracle(); int cases = 0;
        HbmNtm.LOGGER.info("FALLOUT_KNOWN_SOURCE_METADATA_STATES={} BLOCKS={}", oracle.size(), oracle.keySet().stream().map(BlockState::getBlock).distinct().count());
        try (var scope = new FalloutLogConfigScope()) {
            for (int mode = 0; mode < 6; mode++) {
                var base = falloutLogRule("minecraft:stone", null, "minecraft:gold_block"); base.remove("matchesBlock");
                if (mode == 0 || mode == 3) base.addProperty("matchesMaterial", "wood");
                if (mode == 1 || mode == 3) base.addProperty("matchesTag", "minecraft:logs");
                if (mode == 2 || mode == 3) base.addProperty("mustBeOpaque", true);
                if (mode == 4) base.addProperty("matchesMaterial", "plants");
                if (mode == 5) base.addProperty("matchesMaterial", "rock");
                scope.custom(base); var identity = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                for (int selector : new int[] {-2, -1, 0, 1, 3, 5, 10, 15, 16}) {
                    var rule = base.deepCopy(); rule.addProperty("matchesMeta", selector); scope.custom(rule);
                    var matcher = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                    for (var entry : oracle.entrySet()) {
                        var state = entry.getKey(); var context = falloutLoadedContext(level, pos, state);
                        boolean expected = identity.test(context) && (selector == -1 || selector == entry.getValue());
                        check(matcher.test(context) == expected,
                                "global JSON metadata must compose with the existing base matcher using independent old source bits: " + state + " meta=" + entry.getValue() + " selector=" + selector + " mode=" + mode);
                        cases++;
                    }
                }
            }
        }
        HbmNtm.LOGGER.info("FALLOUT_KNOWN_SOURCE_GLOBAL_METADATA_CASES={}", cases);
        check(cases == oracle.size() * 54, "six base matchers x nine metadata selectors x all known source states");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutKnownStateManualMetadata")
    public static void falloutManualStateMetadataUsesSourceIdentityInsteadOfIgnoringSelector(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)).atY(level.getMinBuildHeight() + 4);
        var previous = level.getBlockState(pos); var oracle = falloutKnownMetadataOracle(); int cases = 0;
        var target = ModBlocks.SELLAFIELD_BEDROCK.get().defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, 15);
        try {
            for (var entry : oracle.entrySet()) {
                var state = entry.getKey(); int metadata = entry.getValue();
                check(net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state)) == state,
                        "source-bearing current state survives native serialization without new persistent metadata");
                for (int selector : new int[] {metadata, metadata == 0 ? 1 : 0}) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(state.getBlock()).mM(selector)
                            .prim(new com.hbm.util.Tuple.Triplet<>(ModBlocks.SELLAFIELD_BEDROCK.get(), 15, 1));
                    long seed = 61843L + cases * 31L; var choice = seedSourceFalloutSelection(seed); level.random.setSeed(seed);
                    boolean inputMatched = selector == metadata;
                    if (inputMatched) choice.nextInt(1);
                    boolean expected = inputMatched && !(state.is(ModBlocks.SELLAFIELD_BEDROCK.get()) && metadata == 15);
                    boolean actual = rule.eval(level, pos, state, 20D);
                    check(actual == expected && level.getBlockState(pos) == (expected ? target : Blocks.STONE.defaultBlockState()),
                            "manual actual-state entry must apply source metadata gate before output protection: " + state + " selector=" + selector);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == choice.nextLong(), "manual metadata rejection precedes choice draw, source protection follows it");
                    check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "manual known metadata lookup consumes no world RNG");
                    cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        HbmNtm.LOGGER.info("FALLOUT_KNOWN_SOURCE_MANUAL_METADATA_CASES={}", cases);
        check(cases == oracle.size() * 2, "all known states with matching and wrong metadata selectors");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutKnownStateMetadataRuntime")
    public static void falloutKnownStateGlobalMetadataRejectsBeforeGaussianAtModernHeights(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        var states = List.of(Blocks.OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X),
                ModBlocks.SELLAFIELD_SLAKED.get().defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, 7));
        try (var scope = new FalloutLogConfigScope()) {
            for (int i = 0; i < states.size(); i++) for (int selector : new int[] {i == 0 ? 4 : 7, 0}) {
                var row = falloutLogRule("minecraft:stone", selector, "minecraft:gold_block"); row.remove("matchesBlock");
                row.addProperty("mustBeOpaque", true); scope.custom(row);
                for (int y : new int[] {level.getMinBuildHeight(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1}) {
                    var pos = anchor.atY(y); var previous = level.getBlockState(pos);
                    try {
                        for (double distance : new double[] {20D, 95D}) {
                            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                            long seed = 71333L + cases * 37L; var choice = seedSourceFalloutSelection(seed);
                            var world = net.minecraft.util.RandomSource.create(seed); level.random.setSeed(seed);
                            boolean selected = selector == (i == 0 ? 4 : 7);
                            if (selected && distance > 90D) selected = !(Math.abs(world.nextGaussian()) < .75D);
                            if (selected) choice.nextInt(1);
                            boolean expected = selected && y > level.getMinBuildHeight();
                            var actual = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, states.get(i), distance);
                            check(actual.matched() == expected && level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : Blocks.STONE),
                                    "global actual-state metadata gates before Gaussian and dynamic bottom guards");
                            check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == choice.nextLong(), "global metadata filter preserves selection stream");
                            check(level.random.nextLong() == world.nextLong(), "global rejection preserves Gaussian/cache ownership");
                            cases++;
                        }
                    } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
                }
            }
        }
        check(cases == 24, "two source mechanisms x matched/rejected x three dimension heights x two distance gates");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutDelegateExplicitInput")
    public static void falloutDelegateExplicitMetadataFiltersEveryMatcherBeforeRandomGates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4));
        var previous = level.getBlockState(pos); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (int mode = 0; mode < 5; mode++) for (int selector : new int[] {-2, -1, 0, 4, 9, 16}) {
                var json = falloutLogRule("minecraft:stone", selector, "minecraft:gold_block");
                if (mode != 0 && mode != 4) json.remove("matchesBlock");
                if (mode == 1 || mode == 4) json.addProperty("matchesMaterial", "rock");
                if (mode == 2 || mode == 4) json.addProperty("matchesTag", "minecraft:mineable/pickaxe");
                if (mode == 3 || mode == 4) json.addProperty("mustBeOpaque", true);
                scope.custom(json);
                for (int supplied : new int[] {-2, 0, 4, 9, 16}) for (double distance : new double[] {20D, 95D}) {
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_NONE);
                    long seed = 66317L + cases * 79L;
                    var selection = seedSourceFalloutSelection(seed); level.random.setSeed(seed);
                    var world = net.minecraft.util.RandomSource.create(seed);
                    boolean expected = selector == -1 || selector == supplied;
                    if (expected && distance > 90D) expected = !(Math.abs(world.nextGaussian()) < .75D);
                    if (expected) selection.nextInt(1);
                    var delegate = com.hbm.config.FalloutConfigJSON.entries.get(0);
                    boolean result = delegate.eval(level, pos.getX(), pos.getY(), pos.getZ(), Blocks.STONE, supplied, distance);
                    check(result == expected && delegate.isSolid() == expected
                                    && level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : Blocks.COBBLESTONE),
                            "delegate explicit source metadata gates block/material/tag/opaque and combined rules: mode=" + mode + " meta=" + supplied + "/" + selector);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "delegate input gates precede source selection stream");
                    check(level.random.nextLong() == world.nextLong(), "delegate rejection precedes Gaussian and retains world stream/cache");
                    cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 300, "five matcher combinations x six selectors x five raw inputs x two distance gates");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutDelegateExplicitFamily")
    public static void falloutDelegateExplicitMetadataOverridesCarrierPropertiesWithinSourceIdentity(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        var blocks = List.of(Blocks.OAK_LOG, Blocks.ACACIA_LOG, Blocks.OAK_PLANKS, Blocks.SNOW, Blocks.SAND,
                ModBlocks.DUMMY_PLATE_CARGO.get(), ModBlocks.SELLAFIELD_SLAKED.get());
        String[] names = {"minecraft:log", "minecraft:log2", "minecraft:planks", "minecraft:snow_layer", "minecraft:sand",
                "hbm:tile.dummy_plate_cargo", "hbm_ntm_rebirth:sellafield_slaked"};
        int[] sourceMetadata = {5, 9, 3, 6, 1, 15, 11};
        try (var scope = new FalloutLogConfigScope()) {
            for (int index = 0; index < blocks.size(); index++) {
                var block = blocks.get(index); int supplied = sourceMetadata[index];
                for (int selector : new int[] {-1, supplied, 0, 16}) for (boolean foreign : new boolean[] {false, true}) {
                    scope.custom(falloutLogRule(names[index], selector, "minecraft:gold_block"));
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_NONE);
                    boolean expected = !foreign && (selector == -1 || selector == supplied);
                    var selection = seedSourceFalloutSelection(41173L + cases); if (expected) selection.nextInt(1);
                    boolean actual = com.hbm.config.FalloutConfigJSON.entries.get(0).eval(level, pos.getX(), pos.getY(), pos.getZ(), foreign ? Blocks.GLASS : block, supplied, 20D);
                    check(actual == expected && level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : Blocks.COBBLESTONE),
                            "explicit metadata keeps source block-family identity without consulting carrier default property: " + names[index] + " selector=" + selector + " foreign=" + foreign);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "source-family raw metadata gate precedes selection RNG");
                    cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 56, "seven source identity mechanisms x four selectors x own/foreign block");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutDelegateExplicitProtection")
    public static void falloutDelegateExplicitSourceMetadataPreservesLevelAndDynamicBottomGuards(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (var block : List.of(ModBlocks.SELLAFIELD_SLAKED.get(), ModBlocks.SELLAFIELD_BEDROCK.get())) {
                boolean bedrock = block == ModBlocks.SELLAFIELD_BEDROCK.get();
                for (int supplied : new int[] {0, 7, 15}) for (int target : new int[] {0, 8, 15}) {
                    var json = falloutLogRule(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).toString(), null,
                            net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).toString());
                    json.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(target));
                    scope.custom(json);
                    for (int y : new int[] {level.getMinBuildHeight(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1}) {
                        var pos = anchor.atY(y); var previous = level.getBlockState(pos);
                        try {
                            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                            var selection = seedSourceFalloutSelection(19753L + cases); selection.nextInt(1);
                            boolean expected = target > supplied && (bedrock || y > level.getMinBuildHeight());
                            boolean actual = com.hbm.config.FalloutConfigJSON.entries.get(0).eval(level, pos.getX(), y, pos.getZ(), block, supplied, 20D);
                            var state = expected ? block.defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, target) : Blocks.STONE.defaultBlockState();
                            check(actual == expected && level.getBlockState(pos) == state,
                                    "delegate shared protection reads raw source level, retains modern dimension bottom: " + supplied + "->" + target + " y=" + y);
                            check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "delegate source protection remains after selection");
                            cases++;
                        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
                    }
                }
            }
        }
        check(cases == 54, "two protected identities x three input levels x three outputs x three modern heights");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutDelegateExplicitDefaults")
    public static void falloutDelegateDefaultsAndReloadedTemplateUseExplicitSandAndMushroomMetadata(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        long[] seeds = new long[8];
        for (int i = 0; i < seeds.length; i++) {
            long candidate = 501L + i * 113L;
            while ((new java.util.Random(candidate).nextDouble() < .05D) != (i % 2 == 0)) candidate++;
            seeds[i] = candidate;
        }
        try (var scope = new FalloutLogConfigScope()) {
            var report = scope.initialize(); check(report.usingDefaults(), "isolated default table active");
            for (int mode = 0; mode < 2; mode++) {
                if (mode == 1) {
                    java.nio.file.Files.copy(report.templateFile(), report.configFile());
                    check(scope.initialize().customConfigLoaded(), "actual generated template reload active");
                }
                for (var block : List.of(Blocks.SAND, Blocks.RED_SAND)) for (int metadata : new int[] {-2, 0, 1, 2, 15, 16}) {
                    for (long seed : seeds) {
                        level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_NONE);
                        var selection = seedSourceFalloutSelection(seed); level.random.setSeed(seed);
                        boolean expected = false;
                        if (metadata == 0 || metadata == 1) {
                            expected = selection.nextDouble() < .05D;
                            if (expected) selection.nextInt(1);
                        }
                        boolean actual = com.hbm.config.FalloutConfigJSON.entries.get(0).eval(level, pos.getX(), pos.getY(), pos.getZ(), block, metadata, 70D);
                        var target = metadata == 0 ? ModBlocks.WASTE_TRINITITE.get() : ModBlocks.WASTE_TRINITITE_RED.get();
                        check(actual == expected && level.getBlockState(pos).is(expected ? target : Blocks.COBBLESTONE),
                                "default/template explicit sand uses raw0/1, not carrier ID/default state: " + block + " metadata=" + metadata + " mode=" + mode);
                        check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "unmatched sand metadata consumes no chance draw");
                        check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "sand default below falloff does not touch world stream");
                        cases++;
                    }
                }
                for (var block : List.of(Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK)) for (int metadata : new int[] {0, 10, 15}) {
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_NONE);
                    var selection = seedSourceFalloutSelection(91871L); selection.nextInt(1);
                    boolean actual = com.hbm.config.FalloutConfigJSON.entries.get(0).eval(level, pos.getX(), pos.getY(), pos.getZ(), block, metadata, 20D);
                    check(actual && level.getBlockState(pos).is(metadata == 10 ? ModBlocks.WASTE_LOG.get() : Blocks.AIR),
                            "known red/brown source plus explicit meta10 retains source stem selection without guessing merged identity");
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "mushroom source first match consumes exactly one unit-weight draw");
                    cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 204, "defaults/template x sand96 plus mushroom6 explicit source windows");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBuilderExplicitInput")
    public static void falloutManualExplicitMetadataMatchesBeforeEitherRandomStream(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4));
        var previous = level.getBlockState(pos); int cases = 0;
        try {
            for (int supplied : new int[] {-2, 0, 3, 9, 16}) for (int selector : new int[] {-2, -1, 0, 3, 9, 16, 32}) {
                for (double distance : new double[] {20D, 95D}) {
                    var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(Blocks.STONE).mM(selector)
                            .prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1));
                    level.setBlock(pos, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_NONE);
                    long seed = 44213L + cases * 97L;
                    var selection = seedSourceFalloutSelection(seed);
                    level.random.setSeed(seed); var world = net.minecraft.util.RandomSource.create(seed);
                    boolean accepted = selector == -1 || selector == supplied;
                    if (accepted && distance > 90D) accepted = !(Math.abs(world.nextGaussian()) < .75D);
                    if (accepted) selection.nextInt(1);
                    boolean actual = rule.eval(level, pos.getX(), pos.getY(), pos.getZ(), Blocks.STONE, supplied, distance);
                    check(actual == accepted && level.getBlockState(pos).is(accepted ? Blocks.GOLD_BLOCK : Blocks.COBBLESTONE),
                            "source explicit block/meta, not world or default state, controls matching: " + supplied + "/" + selector + " distance=" + distance);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "input rejection precedes source choice RNG");
                    check(level.random.nextLong() == world.nextLong(), "input rejection precedes Gaussian and preserves World RNG cache");
                    cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 70, "five raw explicit metadata values x seven selectors x two distance gates");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBuilderMaterialInput")
    public static void falloutManualMaterialUsesSharedNamedDomainBeforeRandomGates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4));
        var previous = level.getBlockState(pos); int cases = 0;
        var blocks = List.of(Blocks.STONE, Blocks.OAK_LOG, Blocks.SAND, Blocks.IRON_BLOCK, Blocks.ANVIL, Blocks.CLAY);
        String[] sourceMaterials = {"rock", "wood", "sand", "iron", "anvil", "clay"};
        try (var scope = new FalloutLogConfigScope()) {
            for (int index = 0; index < blocks.size(); index++) {
                var block = blocks.get(index); var state = block.defaultBlockState();
                for (Object material : new Object[] {null, sourceMaterials[index], "invalid_material", new Object(),
                        sourceMaterials[(index + 1) % sourceMaterials.length]}) {
                    boolean expected = material == null || sourceMaterials[index].equals(material);
                    if (material instanceof String name && !name.equals("invalid_material")) {
                        var json = falloutLogRule("minecraft:stone", null, "minecraft:gold_block");
                        json.remove("matchesBlock"); json.addProperty("matchesMaterial", name); scope.custom(json);
                        check(falloutLoadedPredicate(falloutLoadedEntries().get(0)).test(falloutLoadedContext(level, pos, state)) == expected,
                                "existing JSON material owner agrees with independent old constructor material");
                    }
                    for (boolean clone : new boolean[] {false, true}) {
                        var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(block).mMa(material)
                                .prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1));
                        if (clone) rule = rule.clone();
                        level.setBlock(pos, state, Block.UPDATE_NONE);
                        long seed = 12071L + cases * 43L; var selection = seedSourceFalloutSelection(seed);
                        if (expected) selection.nextInt(1);
                        level.random.setSeed(seed);
                        boolean actual = rule.eval(level, pos, state, 20D);
                        check(actual == expected && level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : block),
                                "manual material shares source named domain; unknown objects never match by toString: " + sourceMaterials[index]);
                        check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "material rejection precedes choice RNG");
                        check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "nonfalloff material gate leaves world RNG untouched");
                        cases++;
                    }
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 60, "six source materials x five filters x original/clone");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBuilderExplicitProtection")
    public static void falloutExplicitSourceLevelControlsProtectionInsteadOfDefaultOrWorldState(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        int[][] pairs = {{0, 0}, {0, 1}, {15, 15}, {15, 0}, {7, 8}, {7, 6}};
        for (var block : List.of(ModBlocks.SELLAFIELD_SLAKED.get(), ModBlocks.SELLAFIELD_BEDROCK.get())) {
            boolean bedrock = block == ModBlocks.SELLAFIELD_BEDROCK.get();
            for (var pair : pairs) for (int y : new int[] {level.getMinBuildHeight(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1}) {
                var pos = anchor.atY(y); var previous = level.getBlockState(pos);
                try {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(block).mM(pair[0])
                            .prim(new com.hbm.util.Tuple.Triplet<>(block, pair[1], 1));
                    var selection = seedSourceFalloutSelection(57261L + cases); selection.nextInt(1);
                    boolean accepted = pair[1] > pair[0] && (bedrock || y > level.getMinBuildHeight());
                    boolean actual = rule.eval(level, pos.getX(), y, pos.getZ(), block, pair[0], 20D);
                    var expected = accepted ? block.defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, pair[1]) : Blocks.STONE.defaultBlockState();
                    check(actual == accepted && level.getBlockState(pos) == expected,
                            "explicit source level protects before writing, independently of world stone/default0: " + bedrock + " " + pair[0] + "->" + pair[1] + " y=" + y);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == selection.nextLong(), "source protection remains after exactly one choice draw");
                    cases++;
                } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
            }
        }
        check(cases == 36, "two protected carriers x six transition boundaries x three modern heights");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBuilderOutputMetadata")
    public static void falloutManualBuilderRetainsSelectedOutputMetadataAndSourceRandom(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        var blocks = List.of(ModBlocks.SELLAFIELD.get(), ModBlocks.SELLAFIELD_SLAKED.get(), ModBlocks.SELLAFIELD_BEDROCK.get(),
                ModBlocks.ORE_SELLAFIELD_DIAMOND.get(), ModBlocks.GLYPHID_BASE.get(), ModBlocks.DUMMY_PLATE_CARGO.get());
        var failures = new java.util.ArrayList<String>();
        for (var block : blocks) for (var target : block.getStateDefinition().getPossibleStates()) {
            int meta;
            if (target.hasProperty(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL)) meta = target.getValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL);
            else if (target.hasProperty(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL)) meta = target.getValue(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL);
            else if (target.hasProperty(com.hbm.ntm.block.LegacyGlyphidSpawnerBlock.VARIANT)) meta = target.getValue(com.hbm.ntm.block.LegacyGlyphidSpawnerBlock.VARIANT);
            else meta = target.getValue(com.hbm.ntm.multiblock.LegacyIndependentDummyBlock.LEGACY_META);
            for (boolean secondary : new boolean[] {false, true}) for (boolean clone : new boolean[] {false, true}) {
                var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(Blocks.STONE).sol(true);
                var choice = new com.hbm.util.Tuple.Triplet<net.minecraft.world.level.block.Block, Integer, Integer>(block, meta, 1);
                if (secondary) rule.c(0).sec(choice); else rule.prim(choice);
                if (clone) rule = rule.clone();
                for (int y : new int[] {level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1}) {
                    var pos = anchor.atY(y); var original = level.getBlockState(pos);
                    try {
                        var source = Blocks.STONE.defaultBlockState(); level.setBlock(pos, source, Block.UPDATE_NONE);
                        long seed = 91831L + cases * 79L; var expected = seedSourceFalloutSelection(seed); if (secondary) expected.nextDouble(); expected.nextInt(1);
                        level.random.setSeed(seed);
                        boolean result = rule.eval(level, pos, source, 20D);
                        if (!result || !rule.isSolid() || level.getBlockState(pos) != target) failures.add("block=" + block + " meta=" + meta + " actual=" + level.getBlockState(pos));
                        check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == expected.nextLong(), "manual output retains exact source primary/secondary/weight draws");
                        check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "manual nonfalloff output leaves world stream untouched");
                        cases++;
                    } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
                }
            }
        }
        HbmNtm.LOGGER.info("FALLOUT_MANUAL_BUILDER_OUTPUT_CASES={} MISMATCHES={}", cases, failures.size());
        check(failures.isEmpty(), "manual builder must retain selected source output metadata: " + failures.stream().limit(3).toList());
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBuilderProtection")
    public static void falloutManualBuilderSharesSourceLevelAndDynamicBottomProtections(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(5, 4, 5)); int cases = 0; var failures = new java.util.ArrayList<String>();
        for (var block : List.of(ModBlocks.SELLAFIELD_SLAKED.get(), ModBlocks.SELLAFIELD_BEDROCK.get())) {
            boolean bedrock = block == ModBlocks.SELLAFIELD_BEDROCK.get();
            for (int from = 0; from < 16; from++) for (int to = 0; to < 16; to++) {
                for (int y : new int[] {level.getMinBuildHeight(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1}) {
                    var pos = anchor.atY(y); var original = level.getBlockState(pos);
                    try {
                        var source = block.defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, from);
                        var target = block.defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, to);
                        level.setBlock(pos, source, Block.UPDATE_NONE);
                        var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(block).sol(true).prim(new com.hbm.util.Tuple.Triplet<>(block, to, 1));
                        long seed = 88173L + cases; var expected = seedSourceFalloutSelection(seed); expected.nextInt(1);
                        boolean accepted = to > from && (bedrock || y > level.getMinBuildHeight());
                        boolean actual = rule.eval(level, pos, source, 20D);
                        if (actual != accepted || level.getBlockState(pos) != (accepted ? target : source)) failures.add("from=" + from + " to=" + to + " bedrock=" + bedrock + " y=" + y);
                        check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == expected.nextLong(), "source protection runs after weighted outcome draw"); cases++;
                    } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
                }
            }
        }
        for (var block : List.of(Blocks.STONE, ModBlocks.SELLAFIELD_BEDROCK.get())) for (int y : new int[] {level.getMinBuildHeight(), level.getMinBuildHeight() + 1}) {
            var pos = anchor.atY(y); var original = level.getBlockState(pos); var source = block.defaultBlockState();
            try {
                level.setBlock(pos, source, Block.UPDATE_NONE);
                var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1));
                boolean accepted = block == Blocks.STONE && y > level.getMinBuildHeight();
                if (rule.eval(level, pos, source, 20D) != accepted || level.getBlockState(pos) != (accepted ? Blocks.GOLD_BLOCK.defaultBlockState() : source)) failures.add("identity/bottom block=" + block + " y=" + y);
                cases++;
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        HbmNtm.LOGGER.info("FALLOUT_MANUAL_BUILDER_PROTECTION_CASES={} MISMATCHES={}", cases, failures.size());
        check(failures.isEmpty(), "manual builder must use source level/bedrock/world-bottom guards: " + failures.stream().limit(3).toList());
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutBuilderRawOutcome")
    public static void falloutManualBuilderKeepsMutableChoicesSameStateAndUnavailableMetadataBoundary(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(6, 4, 6)); var original = level.getBlockState(pos); int cases = 0;
        try {
            var first = new com.hbm.util.Tuple.Triplet<net.minecraft.world.level.block.Block, Integer, Integer>(ModBlocks.SELLAFIELD.get(), 1, 2);
            var second = new com.hbm.util.Tuple.Triplet<net.minecraft.world.level.block.Block, Integer, Integer>(Blocks.STONE, 0, 3);
            @SuppressWarnings("unchecked") com.hbm.util.Tuple.Triplet<net.minecraft.world.level.block.Block, Integer, Integer>[] choices = new com.hbm.util.Tuple.Triplet[] {first, second};
            var rule = new com.hbm.config.FalloutConfigJSON.FalloutEntry().prim(choices).sol(true); var clone = rule.clone();
            for (int meta : new int[] {1, 5, 2, 4}) {
                choices[0] = new com.hbm.util.Tuple.Triplet<>(ModBlocks.SELLAFIELD.get(), meta, 2);
                for (int i = 0; i < 32; i++) {
                    long seed = 67193L + i * 991L; var reference = seedSourceFalloutSelection(seed); int draw = reference.nextInt(5);
                    var expected = draw <= 2 ? ModBlocks.SELLAFIELD.get().defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldBlock.LEVEL, meta) : Blocks.STONE.defaultBlockState();
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(clone.eval(level, pos, level.getBlockState(pos), 20D) && clone.isSolid() && level.getBlockState(pos) == expected,
                            "manual clone shares source mutable choice array, r<=0 selection, metadata and same-state success");
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "manual tuple mutation does not alter source random draw count"); cases++;
                }
            }
            for (int meta : new int[] {-2, 1, 16}) {
                level.setBlock(pos, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_NONE);
                var invalid = new com.hbm.config.FalloutConfigJSON.FalloutEntry().prim(new com.hbm.util.Tuple.Triplet<>(Blocks.STONE, meta, 1));
                var reference = seedSourceFalloutSelection(82331L); reference.nextInt(1);
                check(!invalid.eval(level, pos, level.getBlockState(pos), 20D) && level.getBlockState(pos).is(Blocks.GOLD_BLOCK),
                        "unmapped nonzero metadata uses the existing modern parser rejection, without default-state fallback");
                check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "unmapped output is rejected after source choice draw"); cases++;
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        HbmNtm.LOGGER.info("FALLOUT_MANUAL_BUILDER_MUTABLE_OUTCOME_CASES={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLevelGuards")
    public static void falloutLevelProtectionStillRejectsNonUpgradesAndPreservesDynamicWorldBottom(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3)); int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (String name : List.of("sellafield_slaked", "sellafield_bedrock")) {
                var block = ModBlocks.legacyBlock(name).get();
                for (int target = 0; target < 16; target++) {
                    var rule = falloutLogRule("hbm_ntm_rebirth:" + name, null, "hbm_ntm_rebirth:" + name);
                    rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(target));
                    scope.custom(rule);
                    for (int height : new int[]{level.getMinBuildHeight(), level.getMaxBuildHeight() - 1}) {
                        var pos = anchor.atY(height); var original = level.getBlockState(pos);
                        try {
                            for (int sourceMeta = 0; sourceMeta < 16; sourceMeta++) {
                                var source = block.defaultBlockState().setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, sourceMeta);
                                level.setBlock(pos, source, Block.UPDATE_NONE); level.random.setSeed(17543L);
                                var reference = seedSourceFalloutSelection(17543L); reference.nextInt(1);
                                boolean expected = target > sourceMeta && (height > level.getMinBuildHeight() || name.equals("sellafield_bedrock"));
                                var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D);
                                check(result.matched() == expected && result.restrictDepth() == expected
                                                && level.getBlockState(pos) == (expected ? source.setValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL, target) : source),
                                        "only source-approved upgrade survives level/world-bottom guard: " + name + " " + sourceMeta + "->" + target + " y=" + height);
                                check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "source protection executes after outcome draw"); controls++;
                            }
                        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
                    }
                }
            }
            for (Block block : List.of(Blocks.STONE, ModBlocks.SELLAFIELD_BEDROCK.get())) {
                String id = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).toString();
                scope.custom(falloutLogRule(id, null, "minecraft:gold_block"));
                for (int height : new int[]{level.getMinBuildHeight(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 1}) {
                    var pos = anchor.atY(height); var original = level.getBlockState(pos); var source = block.defaultBlockState();
                    try {
                        level.setBlock(pos, source, Block.UPDATE_NONE);
                        boolean expected = block == Blocks.STONE && height > level.getMinBuildHeight();
                        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D);
                        check(result.matched() == expected && result.restrictDepth() == expected
                                        && level.getBlockState(pos) == (expected ? Blocks.GOLD_BLOCK.defaultBlockState() : source),
                                "protected bedrock identity and dynamic world-bottom replacement guard remain intact"); controls++;
                    } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
                }
            }
        }
        check(controls == 1030, "two level families x16x16x two dimension boundaries plus six identity/bottom cases checked");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutVanillaMaterials")
    public static void falloutConfiguredMaterialsMatchSourceConstructorsAcrossAllAnchoredNativeStates(GameTestHelper helper) throws Exception {
        runFalloutMaterialSourceMatrix(helper);
        helper.succeed();
    }

    private static void runFalloutMaterialSourceMatrix(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var fixture = com.google.gson.JsonParser.parseString(FalloutVanillaMaterialFixtures.DATA).getAsJsonObject();
        int predicates = 0, applications = 0, materials = 0;
        var entriesField = com.hbm.ntm.radiation.LegacyFalloutConversions.class.getDeclaredField("entries"); entriesField.setAccessible(true);
        try (var audit = WorldRandomObservation.install(level); var scope = new FalloutLogConfigScope()) {
            for (var material : fixture.getAsJsonArray("materials")) {
                var definition = material.getAsJsonObject(); var rule = falloutLogRule("minecraft:stone", null, "minecraft:barrier");
                rule.remove("matchesBlock"); rule.addProperty("matchesMaterial", definition.get("key").getAsString());
                scope.custom(rule);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "source-declared material name loads without unsupported fallback: " + definition);
                var entries = (List<?>) entriesField.get(null); check(entries.size() == 1, "exact custom material rule loaded");
                Object entry = entries.get(0); var matcherMethod = entry.getClass().getDeclaredMethod("matcher"); matcherMethod.setAccessible(true);
                @SuppressWarnings("unchecked") var predicate = (java.util.function.Predicate<Object>) matcherMethod.invoke(entry);
                var contextClass = Class.forName("com.hbm.ntm.radiation.LegacyFalloutConversions$Context");
                var constructor = contextClass.getDeclaredConstructor(net.minecraft.world.level.Level.class, BlockPos.class, BlockState.class, double.class);
                constructor.setAccessible(true);
                for (var value : fixture.getAsJsonArray("rows")) {
                    var row = value.getAsJsonObject(); var key = new ResourceLocation(row.get("block").getAsString());
                    var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(key);
                    check(block != null && net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(key), "source material carrier exists: " + key);
                    boolean expected = row.get("material").getAsString().equals(definition.get("material").getAsString());
                    for (var state : block.getStateDefinition().getPossibleStates()) {
                        check(predicate.test(constructor.newInstance(level, pos, state, 20D)) == expected,
                                "exact old constructor material must match through actual loaded predicate: " + state + " requested=" + definition + " source=" + row.get("material"));
                        predicates++;
                    }
                    var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                    var beforeApplication = level.getBlockState(pos); level.random.setSeed(86123L);
                    audit.arm("material=" + definition + " carrier=" + state + " expected=" + expected);
                    var reference = seedSourceFalloutSelection(86123L); if (expected) reference.nextInt(1);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                    check(result.matched() == expected && result.restrictDepth() == expected
                                    && level.getBlockState(pos) == (expected ? Blocks.BARRIER.defaultBlockState() : beforeApplication),
                            "actual material rule applies only source-matched carrier: " + key + " requested=" + definition);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(),
                            "material gate draws only a matched source outcome: " + key + " requested=" + definition);
                    if (!expected) {
                        long actualNext = level.random.nextLong(), expectedNext = net.minecraft.util.RandomSource.create(86123L).nextLong();
                        if (actualNext != expectedNext || audit.totalCalls() != 1) audit.report("material rejection nextLong mismatch or unexpected source draw");
                        check(actualNext == expectedNext && audit.totalCalls() == 1,
                                "rejected material gate consumes no world random: " + key + " requested=" + definition);
                    }
                    audit.disarm();
                    applications++;
                }
                materials++;
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(materials == 31 && applications == 10199 && predicates == 200818, "all31declared material names x329carriers/all6478current states checked");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutVanillaDefaultMaterials")
    public static void falloutDefaultMaterialsKeepSourceWoodPetrificationAndRockIronGroundGrassConversions(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var inputs = List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.CRAFTING_TABLE, Blocks.JUKEBOX, Blocks.NOTE_BLOCK,
                Blocks.BOOKSHELF, Blocks.DAYLIGHT_DETECTOR, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.OBSIDIAN,
                Blocks.DISPENSER, Blocks.DROPPER, Blocks.LAPIS_BLOCK, Blocks.HOPPER, Blocks.CAULDRON,
                Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE, Blocks.HAY_BLOCK, Blocks.FARMLAND, Blocks.OAK_BUTTON, Blocks.ANVIL);
        try (var scope = new FalloutLogConfigScope()) {
            scope.initialize();
            for (int index = 0; index < inputs.size(); index++) {
                var state = inputs.get(index).defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 18D);
                if (index < 7) check(result.matched() && !result.restrictDepth() && level.getBlockState(pos).isAir(),
                        "source generic wood is cleared after earlier log/plank exceptions: " + state);
                else if (index < 18) check(result.matched() && result.restrictDepth()
                                && level.getBlockState(pos).is(ModBlocks.SELLAFIELD_SLAKED.get())
                                && level.getBlockState(pos).getValue(com.hbm.ntm.block.LegacySellafieldSlakedBlock.LEVEL) == 6,
                        "source rock/iron/grass/ground distance18 avoids falloff and produces level6 slaked state: " + state);
                else check(!result.matched() && level.getBlockState(pos) == state,
                        "circuits/anvil do not get mistaken for default wood/iron: " + state);
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLeafFamilies")
    public static void falloutLeafAliasesKeepFourAndTwoTreeFamiliesAcrossBothOrdersAndAllModernStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var blocks = falloutSourceLeafBlocks(); int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (boolean reversed : new boolean[]{false, true}) for (boolean wildcard : new boolean[]{false, true}) {
                var old = falloutLogRule("minecraft:leaves", wildcard ? -1 : null, "minecraft:gold_block");
                var second = falloutLogRule("minecraft:leaves2", wildcard ? -1 : null, "minecraft:iron_block");
                scope.custom(reversed ? second : old, reversed ? old : second);
                for (int tree = 0; tree < blocks.size(); tree++) for (var state : blocks.get(tree).getStateDefinition().getPossibleStates()) {
                    var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    check(restored == state, "native leaf state identity/persistence/distance/waterlogged roundtrip");
                    level.setBlock(pos, restored, Block.UPDATE_NONE); level.random.setSeed(913L);
                    var random = seedSourceFalloutSelection(913L); random.nextInt(1);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, restored, 70D);
                    check(result.matched() && result.restrictDepth() && level.getBlockState(pos).is(tree < 4 ? Blocks.GOLD_BLOCK : Blocks.IRON_BLOCK),
                            "old leaves/leaves2 remain separate four-tree/two-tree source blocks regardless of rule order: " + state);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == random.nextLong(), "leaf family identity does not add random selection");
                    controls++;
                }
                for (var block : List.of(Blocks.MANGROVE_LEAVES, Blocks.CHERRY_LEAVES, Blocks.AZALEA_LEAVES, Blocks.FLOWERING_AZALEA_LEAVES)) {
                    var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 70D).matched()
                                    && level.getBlockState(pos) == state, "source leaf aliases do not expand into newer tree families");
                }
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(controls == 672, "six source trees x28native states x2orders x2wildcard forms exercised");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLeafTemplate")
    public static void falloutLeafTemplateReloadKeepsBothFamiliesAndNativeExplicitIds(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        try (var scope = new FalloutLogConfigScope()) {
            var report = scope.initialize();
            var root = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(report.templateFile())).getAsJsonObject();
            boolean old = false, second = false;
            for (var value : root.getAsJsonArray("entries")) {
                var row = value.getAsJsonObject();
                if (!row.has("matchesBlock")) continue;
                old |= row.get("matchesBlock").getAsString().equals("minecraft:leaves");
                second |= row.get("matchesBlock").getAsString().equals("minecraft:leaves2");
            }
            check(old && second, "generated template retains two explicit legacy leaf block identities");
            for (int mode = 0; mode < 2; mode++) {
                if (mode == 1) {
                    java.nio.file.Files.copy(report.templateFile(), report.configFile());
                    check(scope.initialize().customConfigLoaded(), "real generated leaf template is reloadable without fallback");
                }
                for (var block : falloutSourceLeafBlocks()) for (var state : block.getStateDefinition().getPossibleStates()) {
                    level.setBlock(pos, state, Block.UPDATE_NONE);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 70D);
                    check(result.matched() && !result.restrictDepth() && level.getBlockState(pos).is(ModBlocks.WASTE_LEAVES.get()),
                            "default/template source leaf conversion agrees outside clear radius at70percent: " + state + " mode=" + mode);
                }
            }
            scope.custom(falloutLogRule("minecraft:oak_leaves", null, "minecraft:gold_block"));
            for (var block : falloutSourceLeafBlocks()) {
                var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 70D).matched() == (block == Blocks.OAK_LEAVES),
                        "modern explicit leaf ID remains exact without legacy family expansion");
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static List<Block> falloutSourceLeafBlocks() {
        return List.of(Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES, Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutSandTemplate")
    public static void falloutGeneratedSandTemplateKeepsDistinctNormalAndRedOutputsAfterReload(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        long hitSeed = 0;
        for (long candidate = 1; candidate < 100000; candidate++) if (new Random(candidate).nextDouble() < 0.05D) {
            hitSeed = candidate; break;
        }
        check(hitSeed != 0, "deterministic real source sand probability control exists");
        try (var scope = new FalloutLogConfigScope()) {
            var report = scope.initialize();
            for (int mode = 0; mode < 2; mode++) {
                if (mode == 1) {
                    java.nio.file.Files.copy(report.templateFile(), report.configFile());
                    check(scope.initialize().customConfigLoaded(), "actual copied template is loaded for sand output comparison");
                }
                for (boolean red : new boolean[]{false, true}) {
                    var source = (red ? Blocks.RED_SAND : Blocks.SAND).defaultBlockState();
                    var expected = ModBlocks.legacyBlock(red ? "waste_trinitite_red" : "waste_trinitite").get();
                    var random = seedSourceFalloutSelection(hitSeed); random.nextDouble(); random.nextInt(1);
                    level.setBlock(pos, source, Block.UPDATE_NONE); level.random.setSeed(hitSeed);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 60D);
                    check(result.matched() && level.getBlockState(pos).is(expected),
                            "copied template and defaults keep exact source normal/red sand output: red=" + red + " mode=" + mode);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == random.nextLong(), "distinct sand template predicates do not add failed chance draws");
                }
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutStateFamilyInputs")
    public static void falloutPlankSnowSandSelectorsKeepExactMetadataAndWildcardFamilies(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        List<BlockState> states = falloutSourcePlanksSnowAndSand();
        String[] families = {"minecraft:planks", "minecraft:snow_layer", "minecraft:sand"};
        int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (int family = 0; family < families.length; family++) for (int meta = -2; meta <= 16; meta++) {
                scope.custom(falloutLogRule(families[family], meta, "minecraft:gold_block"));
                for (int index = 0; index < states.size(); index++) {
                    var state = states.get(index);
                    int sourceFamily = index < 6 ? 0 : index < 14 ? 1 : 2;
                    int sourceMeta = index < 6 ? index : index < 14 ? index - 6 : index - 14;
                    boolean expected = sourceFamily == family && (meta == -1 || meta == sourceMeta);
                    level.setBlock(pos, state, Block.UPDATE_NONE); level.random.setSeed(49123L);
                    var random = seedSourceFalloutSelection(49123L); if (expected) random.nextInt(1);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                    check(result.matched() == expected && result.restrictDepth() == expected
                                    && level.getBlockState(pos) == (expected ? Blocks.GOLD_BLOCK.defaultBlockState() : state),
                            "source plank/snow/sand exact metadata and family gate: " + families[family] + " meta=" + meta + " state=" + state);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == random.nextLong(), "rejected source state consumes no random; accepted unit outcome consumes one");
                    controls++;
                }
            }
            for (int family = 0; family < families.length; family++) {
                scope.custom(falloutLogRule(families[family], null, "minecraft:gold_block"));
                for (int index = 0; index < states.size(); index++) {
                    var state = states.get(index); level.setBlock(pos, state, Block.UPDATE_NONE);
                    boolean expected = (index < 6 ? 0 : index < 14 ? 1 : 2) == family;
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched() == expected,
                            "omitted matchesMeta accepts every retained old family variant");
                }
            }
            scope.custom(falloutLogRule("minecraft:oak_planks", null, "minecraft:gold_block"));
            for (var state : List.of(Blocks.OAK_PLANKS.defaultBlockState(), Blocks.SPRUCE_PLANKS.defaultBlockState(),
                    Blocks.BAMBOO_PLANKS.defaultBlockState(), Blocks.CHERRY_PLANKS.defaultBlockState())) {
                level.setBlock(pos, state, Block.UPDATE_NONE);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched() == state.is(Blocks.OAK_PLANKS),
                        "modern explicit native ID stays exact, without expanding to later wood types");
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(controls == 912, "all3families x19metadata x16retained states checked");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutStateFamilyOutputs")
    public static void falloutSourceFamilyOutputsKeepEveryRetainedLogPlankSnowSandState(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            // These expected states are explicit source fixtures, independent of production mapping helpers.
            List<Block> normal = List.of(Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG, Blocks.ACACIA_LOG, Blocks.DARK_OAK_LOG);
            List<Block> bark = List.of(Blocks.OAK_WOOD, Blocks.SPRUCE_WOOD, Blocks.BIRCH_WOOD, Blocks.JUNGLE_WOOD, Blocks.ACACIA_WOOD, Blocks.DARK_OAK_WOOD);
            for (int tree = 0; tree < 6; tree++) for (int direction = 0; direction < 4; direction++) {
                String family = tree < 4 ? "minecraft:log" : "minecraft:log2";
                int meta = (tree < 4 ? tree : tree - 4) + direction * 4;
                var expected = direction == 3 ? bark.get(tree).defaultBlockState() : normal.get(tree).defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, switch (direction) { case 0 -> Direction.Axis.Y; case 1 -> Direction.Axis.X; default -> Direction.Axis.Z; });
                assertFalloutConfiguredStateOutput(scope, level, pos, family, meta, expected); controls++;
            }
            var states = falloutSourcePlanksSnowAndSand();
            for (int index = 0; index < states.size(); index++) {
                String family = index < 6 ? "minecraft:planks" : index < 14 ? "minecraft:snow_layer" : "minecraft:sand";
                int meta = index < 6 ? index : index < 14 ? index - 6 : index - 14;
                assertFalloutConfiguredStateOutput(scope, level, pos, family, meta, states.get(index)); controls++;
            }
            assertFalloutConfiguredStateOutput(scope, level, pos, "minecraft:cherry_planks", 0, Blocks.CHERRY_PLANKS.defaultBlockState());
            assertFalloutConfiguredStateOutput(scope, level, pos, "minecraft:red_sand", 0, Blocks.RED_SAND.defaultBlockState());
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(controls == 40, "all24source log type/axis/bark and16plank/snow/sand outputs checked");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutStateFamilyInvalidOutputs")
    public static void falloutInvalidSourceOutputsSkipWithoutDefaultingOrDiscardingValidSibling(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        String[] names = {"minecraft:planks", "minecraft:snow_layer", "minecraft:sand", "minecraft:log", "minecraft:log2"};
        int[] invalid = {6, 8, 2, 16, 2};
        try (var scope = new FalloutLogConfigScope()) {
            for (int index = 0; index < names.length; index++) {
                var rule = falloutLogRule("minecraft:stone", null, "minecraft:gold_block");
                var outcomes = rule.getAsJsonArray("primarySubstitution");
                var invalidOutcome = new com.google.gson.JsonArray(); invalidOutcome.add(names[index]); invalidOutcome.add(invalid[index]); invalidOutcome.add(100);
                outcomes.add(invalidOutcome);
                scope.custom(rule);
                check(!com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "invalid source output remains explicitly diagnosed");
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D);
                check(result.matched() && level.getBlockState(pos).is(Blocks.GOLD_BLOCK), "invalid carrier is skipped without native-default fallback or losing valid sibling");
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static void assertFalloutConfiguredStateOutput(FalloutLogConfigScope scope, ServerLevel level, BlockPos pos,
            String name, int meta, BlockState expected) throws Exception {
        var rule = falloutLogRule("minecraft:stone", null, name);
        rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(meta));
        scope.custom(rule);
        check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "valid old block/meta output loads without skip/default warning: " + name + ":" + meta);
        var source = Blocks.STONE.defaultBlockState(); level.setBlock(pos, source, Block.UPDATE_NONE);
        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, source, 20D);
        check(result.matched() && result.restrictDepth() && level.getBlockState(pos) == expected,
                "configured source output preserves full semantic block/type/axis/layers: " + name + ":" + meta + " expected=" + expected + " actual=" + level.getBlockState(pos));
        var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(level.getBlockState(pos)));
        check(restored == expected, "output native state serialization preserves actual modern carrier");
    }

    private static List<BlockState> falloutSourcePlanksSnowAndSand() {
        var states = new ArrayList<BlockState>();
        for (var block : List.of(Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS, Blocks.JUNGLE_PLANKS, Blocks.ACACIA_PLANKS, Blocks.DARK_OAK_PLANKS))
            states.add(block.defaultBlockState());
        for (int layers = 1; layers <= 8; layers++) states.add(Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
        states.add(Blocks.SAND.defaultBlockState()); states.add(Blocks.RED_SAND.defaultBlockState());
        return List.copyOf(states);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLogDefaults")
    public static void falloutDefaultBarkPetrifiesAtModernHeightsAndKeepsWorldBottomGuard(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        try (var scope = new FalloutLogConfigScope()) {
            var report = scope.initialize();
            check(report.usingDefaults() && report.templateWritten(), "isolated missing config selects real defaults and writes template");
            int[] heights = java.util.stream.IntStream.concat(java.util.Arrays.stream(explosionBarkHeights(level, anchor)),
                    java.util.stream.IntStream.of(level.getMinBuildHeight())).distinct().toArray();
            for (int height : heights) {
                var pos = anchor.atY(height); var original = level.getBlockState(pos);
                try {
                    for (var block : explosionSourceLogsAndWoods()) for (var state : block.getStateDefinition().getPossibleStates()) {
                        level.setBlock(pos, state, Block.UPDATE_NONE);
                        var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                        boolean bottom = height == level.getMinBuildHeight();
                        check(result.matched() == !bottom && !result.restrictDepth(), "default log rule keeps source depth flag and dimension-bottom guard: " + state + " y=" + height);
                        check(level.getBlockState(pos) == (bottom ? state : ModBlocks.WASTE_LOG.get().defaultBlockState()),
                                "fallout petrifies source bark/log rather than clearing via generic wood fallback: " + state + " y=" + height);
                    }
                } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
            }
            var pos = anchor; var original = level.getBlockState(pos);
            try {
                for (var block : explosionSourceLogsAndWoods()) {
                    var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 66D).matched()
                                    && level.getBlockState(pos) == state, "source wood distance65 limit stays finite");
                }
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLogFamilies")
    public static void falloutCustomLogAndLog2StaySeparateAcrossBothRuleOrders(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var blocks = explosionSourceLogsAndWoods();
        try (var scope = new FalloutLogConfigScope()) {
            for (boolean reversed : new boolean[]{false, true}) {
                var oldLogs = falloutLogRule("minecraft:log", null, "minecraft:gold_block");
                var newLogs = falloutLogRule("minecraft:log2", null, "minecraft:iron_block");
                scope.custom(reversed ? newLogs : oldLogs, reversed ? oldLogs : newLogs);
                for (int index = 0; index < blocks.size(); index++) for (var state : blocks.get(index).getStateDefinition().getPossibleStates()) {
                    level.setBlock(pos, state, Block.UPDATE_NONE);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                    Block expected = index % 6 < 4 ? Blocks.GOLD_BLOCK : Blocks.IRON_BLOCK;
                    check(result.matched() && result.restrictDepth() && level.getBlockState(pos).is(expected),
                            "source block-identity predicate separates four old log trees and two log2 trees regardless of rule order: " + state);
                }
                for (var block : List.of(Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_OAK_WOOD, Blocks.CHERRY_LOG,
                        Blocks.MANGROVE_WOOD, Blocks.CRIMSON_STEM, Blocks.WARPED_HYPHAE)) {
                    var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched()
                                    && level.getBlockState(pos) == state, "old log aliases exclude non-source timber families");
                }
            }
            scope.custom(falloutLogRule("minecraft:oak_log", null, "minecraft:gold_block"));
            for (var block : blocks) {
                var state = block.defaultBlockState(); level.setBlock(pos, state, Block.UPDATE_NONE);
                var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                check(result.matched() == (block == Blocks.OAK_LOG), "modern explicit native ID stays an exact block match");
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLogMetadata")
    public static void falloutCustomLogMetadataKeepsSourceTypeAxisBarkAndRandomGates(GameTestHelper helper) throws Exception {
        // Literal source meta fixtures: columns are current X/Y/Z; bark has no old axis distinction.
        int[][] rawMetas = {{4,0,8},{5,1,9},{6,2,10},{7,3,11},{4,0,8},{5,1,9},
                {12,12,12},{13,13,13},{14,14,14},{15,15,15},{12,12,12},{13,13,13}};
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        var blocks = explosionSourceLogsAndWoods(); int controls = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (boolean second : new boolean[]{false, true}) for (int meta = -2; meta <= 16; meta++) {
                scope.custom(falloutLogRule(second ? "minecraft:log2" : "minecraft:log", meta, "minecraft:gold_block"));
                for (int index = 0; index < blocks.size(); index++) for (var state : blocks.get(index).getStateDefinition().getPossibleStates()) {
                    int axisIndex = switch (state.getValue(RotatedPillarBlock.AXIS)) { case X -> 0; case Y -> 1; case Z -> 2; };
                    boolean expected = ((index % 6 >= 4) == second) && (meta == -1 || meta == rawMetas[index][axisIndex]);
                    var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    check(restored == state, "modern native state roundtrip retains exact type/axis/bark input");
                    check(com.hbm.ntm.util.HbmBlockStateUtil.isLegacyVanillaLog(state)
                                    && com.hbm.ntm.block.LegacyBurningEarthBlock.isLegacyVanillaLog(state),
                            "shared and retained public log helpers agree on every source carrier");
                    level.setBlock(pos, restored, Block.UPDATE_NONE); level.random.setSeed(7931L);
                    var reference = seedSourceFalloutSelection(7931L); if (expected) reference.nextInt(1);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, restored, 20D);
                    check(result.matched() == expected && result.restrictDepth() == expected,
                            "source exact matchesMeta/-1/family gates apply: " + state + " family2=" + second + " meta=" + meta);
                    check(level.getBlockState(pos) == (expected ? Blocks.GOLD_BLOCK.defaultBlockState() : state), "only a matching source metadata rule replaces input");
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "rejected metadata consumes no draw; matched unit weight consumes exactly one");
                    controls++;
                }
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        check(controls == 1368, "both source families, -2/-1/0..16, all36actual source timber states exercised");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutLogTemplate")
    public static void falloutGeneratedTemplateReloadKeepsBothSourceLogFamiliesAndBark(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var original = level.getBlockState(pos);
        try (var scope = new FalloutLogConfigScope()) {
            var generated = scope.initialize();
            var definition = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(generated.templateFile())).getAsJsonObject();
            boolean old = false, second = false;
            for (var value : definition.getAsJsonArray("entries")) {
                var row = value.getAsJsonObject();
                if (!row.has("matchesBlock")) continue;
                old |= row.get("matchesBlock").getAsString().equals("minecraft:log");
                second |= row.get("matchesBlock").getAsString().equals("minecraft:log2");
            }
            check(old && second, "published user template has distinct source log and log2 rows");
            java.nio.file.Files.copy(generated.templateFile(), generated.configFile());
            check(scope.initialize().customConfigLoaded(), "real loader accepts copied generated template");
            for (var block : explosionSourceLogsAndWoods()) for (var state : block.getStateDefinition().getPossibleStates()) {
                level.setBlock(pos, state, Block.UPDATE_NONE);
                var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D);
                check(result.matched() && !result.restrictDepth() && level.getBlockState(pos).is(ModBlocks.WASTE_LOG.get()),
                        "copied template keeps same source timber petrification as built-in defaults: " + state);
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static com.google.gson.JsonObject falloutLogRule(String name, Integer metadata, String replacement) {
        var row = new com.google.gson.JsonObject(); row.addProperty("matchesBlock", name);
        if (metadata != null) row.addProperty("matchesMeta", metadata);
        row.addProperty("restrictDepth", true);
        var outcome = new com.google.gson.JsonArray(); outcome.add(replacement); outcome.add(0); outcome.add(1);
        var outcomes = new com.google.gson.JsonArray(); outcomes.add(outcome); row.add("primarySubstitution", outcomes);
        return row;
    }

    private static final class FalloutLogConfigScope implements AutoCloseable {
        private final Field entries, report; private final Object previousEntries, previousReport;
        private final java.nio.file.Path directory;
        private FalloutLogConfigScope() throws Exception {
            var type = com.hbm.ntm.radiation.LegacyFalloutConversions.class;
            entries = type.getDeclaredField("entries"); report = type.getDeclaredField("report");
            entries.setAccessible(true); report.setAccessible(true);
            previousEntries = entries.get(null); previousReport = report.get(null);
            var parent = java.nio.file.Path.of("build-codex-fallout-log-tests"); java.nio.file.Files.createDirectories(parent);
            directory = java.nio.file.Files.createTempDirectory(parent, "isolated-");
        }
        private com.hbm.ntm.radiation.LegacyFalloutConversions.LoadReport initialize() {
            return com.hbm.ntm.radiation.LegacyFalloutConversions.initialize(directory);
        }
        private void custom(com.google.gson.JsonObject... rules) throws Exception {
            var root = new com.google.gson.JsonObject(); var rows = new com.google.gson.JsonArray();
            for (var rule : rules) rows.add(rule); root.add("entries", rows);
            var path = directory.resolve("hbmConfig/hbmFallout.json"); java.nio.file.Files.createDirectories(path.getParent());
            java.nio.file.Files.writeString(path, root.toString(), java.nio.charset.StandardCharsets.UTF_8);
            check(initialize().customConfigLoaded(), "actual isolated user JSON loaded without fallback");
        }
        @Override public void close() {
            try { entries.set(null, previousEntries); report.set(null, previousReport); }
            catch (IllegalAccessException error) { throw new AssertionError(error); }
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "explosionBarkWaste")
    public static void explosionWasteTreatsAllSourceBarkWoodsAsLogsAtModernHeights(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        for (int height : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(height); var original = level.getBlockState(pos);
            try {
                for (var block : explosionSourceLogsAndWoods()) for (var state : block.getStateDefinition().getPossibleStates()) {
                    for (boolean allowSchrab : new boolean[]{true, false}) {
                        level.setBlock(pos, state, Block.UPDATE_NONE);
                        if (allowSchrab) com.hbm.ntm.explosion.ExplosionNukeGeneric.wasteDest(level, pos);
                        else com.hbm.ntm.explosion.ExplosionNukeGeneric.wasteDestNoSchrab(level, pos);
                        check(level.getBlockState(pos).is(ModBlocks.WASTE_LOG.get()),
                                "source log/log2 includes bark state in both waste entry points: " + state + " y=" + height + " schrab=" + allowSchrab);
                    }
                }
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "explosionBarkThermo")
    public static void explosionThermoFreezesAndScorchesEverySourceBarkWoodAxis(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        for (int height : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(height); var original = level.getBlockState(pos);
            try {
                for (var block : explosionSourceLogsAndWoods()) for (var state : block.getStateDefinition().getPossibleStates()) {
                    for (int route = 0; route < 3; route++) {
                        var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                        check(restored == state, "actual modern bark/log identity and axis survive native state serialization");
                        level.setBlock(pos, restored, Block.UPDATE_NONE);
                        if (route == 0) com.hbm.ntm.explosion.ExplosionThermo.freezeDest(level, pos);
                        else if (route == 1) com.hbm.ntm.explosion.ExplosionThermo.scorchDest(level, pos);
                        else com.hbm.ntm.explosion.ExplosionThermo.scorchDestLight(level, pos);
                        Block expected = route == 0 ? ModBlocks.FROZEN_LOG.get() : ModBlocks.WASTE_LOG.get();
                        check(level.getBlockState(pos).is(expected),
                                "source thermo log/log2 conversion includes bark identity/all axes: " + state + " route=" + route + " y=" + height);
                    }
                }
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "explosionBarkEnvironment")
    public static void explosionEnvironmentalBarkUsesLogTargetAndExactExistingChanceStream(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        long successSeed = 0, rejectSeed = 0;
        for (long candidate = 1; candidate < 10000; candidate++) {
            int roll = net.minecraft.util.RandomSource.create(candidate).nextInt(1000);
            if (roll < 100 && successSeed == 0) successSeed = candidate;
            if (roll >= 100 && rejectSeed == 0) rejectSeed = candidate;
            if (successSeed != 0 && rejectSeed != 0) break;
        }
        check(successSeed != 0 && rejectSeed != 0, "deterministic source chance controls exist");
        for (int height : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(height); var original = level.getBlockState(pos);
            try {
                for (var block : explosionSourceLogsAndWoods()) for (var state : block.getStateDefinition().getPossibleStates()) {
                    for (long seed : new long[]{successSeed, rejectSeed}) {
                        var reference = net.minecraft.util.RandomSource.create(seed);
                        boolean changes = reference.nextInt(1000) < 100;
                        level.setBlock(pos, state, Block.UPDATE_NONE); level.random.setSeed(seed);
                        com.hbm.ntm.explosion.NukeEnvironmentalEffect.applyStandardEffect(level, pos);
                        check(level.getBlockState(pos) == (changes ? ModBlocks.WASTE_LOG.get().defaultBlockState() : state),
                                "standard effect uses source waste-log target and exact 100/1000 gate for bark/log state: " + state + " y=" + height);
                        check(level.random.nextLong() == reference.nextLong(), "log identity repair does not add a random draw");
                    }
                }
            } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        }
        helper.succeed();
    }

    private static List<Block> explosionSourceLogsAndWoods() {
        return List.of(Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG, Blocks.ACACIA_LOG, Blocks.DARK_OAK_LOG,
                Blocks.OAK_WOOD, Blocks.SPRUCE_WOOD, Blocks.BIRCH_WOOD, Blocks.JUNGLE_WOOD, Blocks.ACACIA_WOOD, Blocks.DARK_OAK_WOOD);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "explosionBarkModernBoundaries")
    public static void explosionThermoBarkRepairKeepsExistingModernTimberBoundaries(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var original = level.getBlockState(pos);
        try {
            for (var block : List.of(Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_OAK_WOOD, Blocks.MANGROVE_LOG,
                    Blocks.CHERRY_WOOD, Blocks.CRIMSON_STEM, Blocks.WARPED_HYPHAE)) {
                for (var state : block.getStateDefinition().getPossibleStates()) for (int route = 0; route < 3; route++) {
                    level.setBlock(pos, state, Block.UPDATE_NONE);
                    if (route == 0) com.hbm.ntm.explosion.ExplosionThermo.freezeDest(level, pos);
                    else if (route == 1) com.hbm.ntm.explosion.ExplosionThermo.scorchDest(level, pos);
                    else com.hbm.ntm.explosion.ExplosionThermo.scorchDestLight(level, pos);
                    check(level.getBlockState(pos) == state, "bark repair preserves existing non-source timber thermo behavior: " + state + " route=" + route);
                }
            }
        } finally { level.setBlock(pos, original, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static int[] explosionBarkHeights(net.minecraft.world.level.Level level, BlockPos anchor) {
        return java.util.stream.IntStream.of(anchor.getY(), level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 2).distinct().toArray();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "calculatorSourceRemainder")
    public static void calculatorRemainderKeepsLegacyPrecedenceSignsAndAllFacadeRoutes(GameTestHelper helper) {
        String[] expressions = {"10%3", "10%-3", "-10%3", "-10%(-3)", "2+10%3*4", "20/3%2", "5.5%2", "2*(10%3+1)",
                "(10%3)^2", "5%2^3", "10%0", "2+3*4", "2^3^2", "sin(pi/2)", "6!", "round(2.5)"};
        double[] expected = {1, 1, -1, -1, 6, 20D/3D%2D, 1.5, 4, 1, 1, Double.NaN, 14, 512, 1, 720, 3};
        List<java.util.function.ToDoubleFunction<String>> routes = List.of(com.hbm.ntm.util.HbmCalculator::evaluateExpression,
                com.hbm.ntm.util.Calculator::evaluateExpression, com.hbm.util.Calculator::evaluateExpression);
        for (var route : routes) for (int index = 0; index < expressions.length; index++) {
            double actual = route.applyAsDouble(expressions[index]);
            check(Double.doubleToLongBits(actual) == Double.doubleToLongBits(expected[index]),
                    "source calculator remainder/function/precedence contract: " + expressions[index] + " expected=" + expected[index] + " actual=" + actual);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "calculatorRttyRemainder")
    public static void calculatorRemainderFlowsThroughActualRttyEvalEvalrAndSavedBuffer(GameTestHelper helper) {
        var parser = new com.hbm.ntm.api.redstoneoverradio.RTTYMses1Parser();
        var ok = com.hbm.ntm.api.redstoneoverradio.RTTYScriptParser.StatementReturn.OK;
        for (boolean rounded : new boolean[]{false, true}) for (boolean buffered : new boolean[]{false, true}) {
            var context = new com.hbm.ntm.api.redstoneoverradio.RTTYScriptParser.ParseContext(helper.getLevel());
            context.variables().putString("left", rounded ? "7.5" : "10"); context.variables().putString("right", rounded ? "2" : "3");
            context.setBuffer("$left$%$right$");
            var saved = new CompoundTag(); context.saveRuntime(saved);
            var restored = new com.hbm.ntm.api.redstoneoverradio.RTTYScriptParser.ParseContext(helper.getLevel()); restored.loadRuntime(saved);
            String operation = rounded ? "evalr" : "eval";
            if (!buffered) operation += " $left$%$right$";
            check(parser.eval(restored, operation) == ok && restored.buffer().equals(rounded ? "2" : "1.0"),
                    "actual RTTY inline/buffer eval/evalr share the repaired source calculator after native context save/load: " + operation + " actual=" + restored.buffer());
            check(restored.variables().equals(context.variables()), "expression evaluation preserves source variable storage");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingVanillaAnchoredCandidates")
    public static void fallingVanillaAnchoredCandidatesKeepSourceItemsAcrossEveryCurrentState(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        int routes = 0, states = 0, empty = 0, halfStates = 0, matureWheat = 0, slabDoubles = 0;
        int potCarriers = 0, waterLevels = 0, attachedStemStates = 0;
        try {
            for (var element : com.google.gson.JsonParser.parseString(FallingVanillaAnchoredFixtures.TABLES).getAsJsonArray()) {
                var row = element.getAsJsonObject(); var blockId = new ResourceLocation(row.get("block").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "native source anchor exists as a current block: " + blockId);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                var familyAlias = row.get("family_alias");
                if (!familyAlias.isJsonNull() && familyAlias.getAsJsonObject().get("kind").getAsString().equals("flower_pot")) {
                    check(block instanceof FlowerPotBlock, "old accepted flower-pot contents use actual current pot carriers");
                    var contentId = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(((FlowerPotBlock) block).getContent());
                    check(contentId.toString().equals(familyAlias.getAsJsonObject().get("content").getAsString()),
                            "pot alias owns the exact old accepted flower/sapling/mushroom/cactus/dead-bush/fern type");
                    potCarriers++;
                }
                var key = id("test/falling_vanilla_anchor_" + routes);
                replacement.put(new LootDataId<>(LootDataType.TABLE, key), consumptionOverride(row.getAsJsonObject("table").toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                var oracle = row.getAsJsonObject("oracle"); String kind = oracle.get("kind").getAsString();
                for (var carried : block.getStateDefinition().getPossibleStates()) {
                    var state = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(carried));
                    check(state == carried, "native source anchor state survives exact native save/load");
                    if (!familyAlias.isJsonNull()) {
                        String aliasKind = familyAlias.getAsJsonObject().get("kind").getAsString();
                        if (aliasKind.equals("water_cauldron")) {
                            check(block instanceof LayeredCauldronBlock && state.getValue(LayeredCauldronBlock.LEVEL) >= 1
                                    && state.getValue(LayeredCauldronBlock.LEVEL) <= 3, "old water levels are actual current water-cauldron states");
                            waterLevels++;
                        } else if (aliasKind.equals("attached_stem")) {
                            check(block instanceof AttachedStemBlock && state.getValue(AttachedStemBlock.FACING).getAxis().isHorizontal(),
                                    "old mature stem neighbour attachment uses actual current horizontal attached-stem states");
                            attachedStemStates++;
                        }
                    }
                    long seed = states * 0x9E3779B97F4A7C15L;
                    var expectedRandom = net.minecraft.util.RandomSource.create(seed); var actualRandom = net.minecraft.util.RandomSource.create(seed);
                    com.google.gson.JsonObject output = null; ResourceLocation expectedId = null;
                    switch (kind) {
                        case "constant" -> output = oracle.getAsJsonObject("output");
                        case "half" -> {
                            var property = block.getStateDefinition().getProperty(oracle.get("property").getAsString());
                            check(property != null, "native upper/lower or bed head/foot rule uses a real current property");
                            if (testStateValueName(state, property).equals(oracle.get("present").getAsString())) output = oracle.getAsJsonObject("output");
                            halfStates++;
                        }
                        case "age" -> {
                            var property = block.getStateDefinition().getProperty(oracle.get("property").getAsString());
                            boolean mature = Integer.parseInt(testStateValueName(state, property)) == oracle.get("mature").getAsInt();
                            output = oracle.getAsJsonObject(mature ? "crop" : "seed");
                            if (mature) matureWheat++;
                        }
                        case "gravel_rng" -> {
                            expectedRandom.nextInt(10);
                            expectedId = new ResourceLocation("minecraft", expectedRandom.nextInt(10) == 0 ? "flint" : "gravel");
                        }
                        case "grass_rng" -> {
                            if (expectedRandom.nextInt(8) == 0 && expectedRandom.nextInt(8) == 0) expectedId = new ResourceLocation("minecraft", "wheat_seeds");
                        }
                        default -> throw new AssertionError("unreviewed native candidate oracle " + kind);
                    }
                    if (output != null && !output.get("item").isJsonNull()) expectedId = new ResourceLocation(output.get("item").getAsString());
                    var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                            .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, ItemStack.EMPTY).create(LootContextParamSets.BLOCK);
                    var stacks = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, key, params, actualRandom);
                    check(actualRandom.nextLong() == expectedRandom.nextLong(), "native state candidate preserves exact source random-stream consumption: " + state);
                    if (expectedId == null) { check(stacks.isEmpty(), "native direct null/upper/head rules stay empty: " + state); empty++; }
                    else {
                        check(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(expectedId), "native source-directed item is actually registered: " + expectedId);
                        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(expectedId);
                        check(stacks.size() == 1 && stacks.get(0).is(item) && stacks.get(0).getCount() == 1,
                                "native source direct method selects one exact item, independently of ordinary break pools/quantity: " + state + " expected=" + expectedId);
                        var saved = ItemStack.of(stacks.get(0).save(new CompoundTag()));
                        check(ItemStack.matches(saved, stacks.get(0)) && (saved.getTag() == null || saved.getTag().isEmpty()),
                                "semantic native metadata split uses actual item identity without stray raw state NBT: " + state);
                    }
                    if (state.hasProperty(SlabBlock.TYPE) && state.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) slabDoubles++;
                    states++;
                }
                routes++;
            }
        } finally { field.set(manager, previous); }
        check(routes == 329 && states == 6478 && halfStates > 0 && matureWheat == 1 && slabDoubles > 0 && empty > 0
                        && potCarriers == 22 && waterLevels == 3 && attachedStemStates == 8,
                "all329 source-anchored native routes/6478current states, half gates, mature wheat, one-item double slabs and exact old dynamic families exercised");
        HbmNtm.LOGGER.info("Falling native anchored matrix: {} routes, {} states, {} empty states, {} half-gate states, {} mature wheat, {} double slabs.",
                routes, states, empty, halfStates, matureWheat, slabDoubles);
        HbmNtm.LOGGER.info("Falling native dynamic families: {} pot carriers, {} water levels, {} attached-stem states.", potCarriers, waterLevels, attachedStemStates);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingVanillaMappingProvenance")
    public static void fallingAuditRecordsVanillaStaticNameMappingsWithoutLoadingLegacyWorlds(GameTestHelper helper) throws Exception {
        var blocks = new com.google.gson.JsonArray(); var items = new com.google.gson.JsonArray();
        var itemMappingField = net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix.class.getDeclaredField("MAP");
        itemMappingField.setAccessible(true);
        @SuppressWarnings("unchecked") var exactItemMappings = (Map<String, String>) itemMappingField.get(null);
        check(exactItemMappings.containsKey("minecraft:skull.0"), "exact static item map keys are verified before distinguishing fallback metadata");
        var bindings = com.google.gson.JsonParser.parseString(FallingVanillaSourceFixtures.BINDINGS).getAsJsonArray();
        for (var element : bindings) {
            var binding = element.getAsJsonObject();
            for (int meta = 0; meta < 16; meta++) {
                var mapped = net.minecraft.util.datafix.fixes.BlockStateData.getTag((binding.get("numeric_id").getAsInt() << 4) | meta)
                        .convert(com.mojang.serialization.JsonOps.INSTANCE).getValue();
                check(mapped.isJsonObject() && mapped.getAsJsonObject().has("Name"), "static native state-name record exists for actual legacy binding");
                var row = new com.google.gson.JsonObject(); row.addProperty("legacy", binding.get("legacy_id").getAsString()); row.addProperty("meta", meta);
                row.add("mapped", mapped);
                var modernId = ResourceLocation.tryParse(mapped.getAsJsonObject().get("Name").getAsString());
                row.addProperty("actual_modern_block_exists", modernId != null && net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(modernId));
                blocks.add(row);
            }
        }
        for (var element : com.google.gson.JsonParser.parseString(FallingVanillaSourceFixtures.ITEM_NAMES).getAsJsonArray()) {
            String legacy = element.getAsString();
            for (int damage = 0; damage < 16; damage++) {
                String mapped = net.minecraft.util.datafix.fixes.ItemStackTheFlatteningFix.updateItem("minecraft:" + legacy, damage);
                var row = new com.google.gson.JsonObject(); row.addProperty("legacy", legacy); row.addProperty("damage", damage); row.addProperty("mapped", mapped);
                row.addProperty("exact_metadata_mapping_exists", exactItemMappings.containsKey("minecraft:" + legacy + "." + damage));
                row.addProperty("actual_same_name_item_exists", net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(new ResourceLocation("minecraft", legacy)));
                var modernId = mapped == null ? null : ResourceLocation.tryParse(mapped);
                row.addProperty("actual_modern_item_exists", modernId != null && net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(modernId));
                items.add(row);
            }
        }
        check(bindings.size() == 171 && blocks.size() == 2736, "all171 source numeric bindings/16metadata values recorded as name provenance only");
        HbmNtm.LOGGER.info("Falling vanilla static block-name provenance JSON: {}", blocks);
        HbmNtm.LOGGER.info("Falling vanilla static item-name provenance JSON: {}", items);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingVanillaRandomContracts")
    public static void fallingVanillaGravelAndTallGrassCandidatesKeepBothSourceDrawsAndNextRandom(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var gravelKey = id("test/falling_vanilla_gravel"); var grassKey = id("test/falling_vanilla_tallgrass");
        replacement.put(new LootDataId<>(LootDataType.TABLE, gravelKey), consumptionOverride("""
                {"type":"minecraft:block","pools":[
                 {"rolls":1,"entries":[{"type":"minecraft:empty","weight":1},{"type":"minecraft:empty","weight":9}]},
                 {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:flint","weight":1},
                                       {"type":"minecraft:item","name":"minecraft:gravel","weight":9}]}]}
                """));
        replacement.put(new LootDataId<>(LootDataType.TABLE, grassKey), consumptionOverride("""
                {"type":"minecraft:block","pools":[{"rolls":1,"conditions":[
                 {"condition":"hbm_ntm_rebirth:context_state","state":"random_int_zero","bound":8},
                 {"condition":"hbm_ntm_rebirth:context_state","state":"random_int_zero","bound":8}],
                 "entries":[{"type":"minecraft:item","name":"minecraft:wheat_seeds"}]}]}
                """));
        int guardFail = 0, secondFail = 0, seeds = 0, flints = 0;
        try {
            field.set(manager, Collections.unmodifiableMap(replacement));
            for (long seed = 0; seed < 2048; seed++) {
                long sourceSeed = seed * 0x9E3779B97F4A7C15L;
                var expected = net.minecraft.util.RandomSource.create(sourceSeed); var actual = net.minecraft.util.RandomSource.create(sourceSeed);
                expected.nextInt(10); boolean flint = expected.nextInt(10) == 0;
                var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                        .withParameter(LootContextParams.BLOCK_STATE, Blocks.GRAVEL.defaultBlockState()).withParameter(LootContextParams.TOOL, ItemStack.EMPTY).create(LootContextParamSets.BLOCK);
                var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, gravelKey, params, actual);
                check(total(drops) == 1 && countItem(drops, flint ? Items.FLINT : Items.GRAVEL) == 1 && actual.nextLong() == expected.nextLong(),
                        "vanilla gravel source discards its guard draw and chooses actual item with the second draw: " + seed);
                if (flint) flints++;
                expected = net.minecraft.util.RandomSource.create(sourceSeed); actual = net.minecraft.util.RandomSource.create(sourceSeed);
                boolean guard = expected.nextInt(8) == 0; boolean output = guard && expected.nextInt(8) == 0;
                drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, grassKey, params, actual);
                check(output ? total(drops) == 1 && countItem(drops, Items.WHEAT_SEEDS) == 1 : drops.isEmpty(),
                        "tallgrass needs both guard and actual item draws to return seeds: " + seed);
                check(actual.nextLong() == expected.nextLong(), "tallgrass short-circuits only its second draw when the first returns null: " + seed);
                if (!guard) guardFail++; else if (!output) secondFail++; else seeds++;
            }
        } finally { field.set(manager, previous); }
        HbmNtm.LOGGER.info("Falling vanilla RNG matrix: 2048 seeds each; tallgrass {} guard-null, {} second-null, {} seeds; gravel {} flint.", guardFail, secondFail, seeds, flints);
        check(guardFail > 0 && secondFail > 0 && seeds > 0 && flints > 0, "source RNG matrix exercises every nullable branch and both gravel items");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingRemainingDirectCandidates")
    public static void fallingRemainingDirectRoutesKeepMineralsWandsDoorHalvesAndSourceRandom(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var mappings = com.google.gson.JsonParser.parseString(FallingDropMappingFixtures.DIRECT_ITEMS).getAsJsonArray();
        var items = new HashMap<String, com.google.gson.JsonObject>();
        for (var e : mappings) { var r = e.getAsJsonObject(); items.put(r.get("source_item").getAsString() + ":" + r.get("source_damage").getAsInt(), r); }
        int routes = 0, states = 0, doorTops = 0, doorBottoms = 0, basaltVariants = 0;
        try {
            for (var element : com.google.gson.JsonParser.parseString(FallingRemainingDirectFixtures.TABLES).getAsJsonArray()) {
                var row = element.getAsJsonObject(); var blockId = id(row.get("block").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "remaining direct route is an actual registered block: " + blockId);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                var key = id("test/falling_remaining_direct_" + routes);
                replacement.put(new LootDataId<>(LootDataType.TABLE, key), consumptionOverride(row.getAsJsonObject("table").toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                String kind = row.get("kind").getAsString();
                for (var original : block.getStateDefinition().getPossibleStates()) {
                    var state = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(original));
                    check(state == original, "every remaining direct state survives native state save/load");
                    int meta = kind.equals("door_lower_half_only") ? (state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? 8 : 0)
                            : kind.equals("basalt_variant_mineral_and_raw_damage") ? state.getValue(com.hbm.ntm.block.LegacyBasaltOreBlock.VARIANT) : 0;
                    var source = row.getAsJsonArray("source_outcomes").get(kind.equals("door_lower_half_only") && meta == 8 ? 1 : meta).getAsJsonObject();
                    var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                            .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, ItemStack.EMPTY).create(LootContextParamSets.BLOCK);
                    long seed = states; var expectedRandom = net.minecraft.util.RandomSource.create(seed); var actualRandom = net.minecraft.util.RandomSource.create(seed);
                    String sourceItem = null;
                    if (kind.equals("source_double_rng_roll")) {
                        expectedRandom.nextInt(10);
                        sourceItem = expectedRandom.nextInt(10) == 0 ? "ModItems.ingot_phosphorus" : "ModItems.powder_fire";
                    } else if (!source.get("source_item").isJsonNull()) sourceItem = source.get("source_item").getAsString();
                    var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, key, params, actualRandom);
                    check(actualRandom.nextLong() == expectedRandom.nextLong(), "remaining route consumes exactly the source RNG calls: " + state);
                    if (sourceItem == null) check(drops.isEmpty(), "source-null molten meteor and door upper halves stay empty: " + state);
                    else {
                        var mapping = items.get(sourceItem + ":" + source.get("source_damage").getAsInt());
                        check(mapping != null, "source-directed item/damage pair has explicit mapping: " + sourceItem);
                        var expectedId = new ResourceLocation(mapping.get("modern_item").getAsString());
                        check(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(expectedId), "source-directed item really exists: " + expectedId);
                        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(expectedId);
                        var tag = new CompoundTag();
                        mapping.getAsJsonObject("modern_nbt").entrySet().forEach(entry -> {
                            if (entry.getValue().getAsJsonPrimitive().isNumber()) tag.putInt(entry.getKey(), entry.getValue().getAsInt());
                            else tag.putString(entry.getKey(), entry.getValue().getAsString());
                        });
                        check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1,
                                "falling uses exactly one source mineral/wand/item regardless of normal break quantities: " + state);
                        var restored = ItemStack.of(drops.get(0).save(new CompoundTag()));
                        check(ItemStack.matches(restored, drops.get(0)) && (tag.isEmpty() ? restored.getTag() == null || restored.getTag().isEmpty() : tag.equals(restored.getTag())),
                                "exact raw damage/type payload survives native item save/load: " + state);
                    }
                    if (kind.equals("door_lower_half_only")) {
                        check(block.asItem() instanceof net.minecraft.world.item.DoubleHighBlockItem && ((BlockItem) block.asItem()).getBlock() == block,
                                "door source uses actual same-ID DoubleHighBlockItem owner from ModBlocks factory");
                        if (meta == 8) doorTops++; else doorBottoms++;
                    }
                    if (kind.equals("basalt_variant_mineral_and_raw_damage")) basaltVariants++;
                    states++;
                }
                routes++;
            }
        } finally { field.set(manager, previous); }
        check(routes == 56 && states == 6124 && doorTops == 128 && doorBottoms == 128 && basaltVariants == 5,
                "all56 remaining direct routes/6124states/four doors and five basalt variants verified");
        HbmNtm.LOGGER.info("Falling remaining direct matrix: {} routes, {} states, {} empty door tops, {} door bottoms, {} basalt variants.",
                routes, states, doorTops, doorBottoms, basaltVariants);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingDummySourceCapture")
    public static void fallingSharedDummyCapturesOrdinarySourceBeforeRemovalAndNativeSaveLoad(GameTestHelper helper) {
        var expected = ModBlocks.MACHINE_WELL.get().defaultBlockState();
        var saved = saveFallingFromOwnedDummy(helper, expected, ModBlocks.DUMMY_BLOCK.get().defaultBlockState());
        check(saved.contains("DropSourceBlockState", net.minecraft.nbt.Tag.TAG_COMPOUND),
                "ordinary old BlockDummyable used its own machine ID: capture it before source dummy removal");
        var identity = net.minecraft.nbt.NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK), saved.getCompound("DropSourceBlockState"));
        check(identity == expected, "captured drop source retains exact real owner state");
        var loaded = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(helper.getLevel());
        try {
            loaded.load(saved); var roundTrip = loaded.saveWithoutId(new CompoundTag());
            check(saved.getCompound("DropSourceBlockState").equals(roundTrip.getCompound("DropSourceBlockState")),
                    "source identity survives native entity load after original dummy and core are gone");
            check(loaded.blockState().is(ModBlocks.DUMMY_BLOCK.get()), "identity capture does not replace the actually carried/rendered dummy state");
            loaded.setBlockState(loaded.blockState());
            check(loaded.saveWithoutId(new CompoundTag()).contains("DropSourceBlockState"), "idempotent state setter preserves captured source");
            loaded.setBlockState(Blocks.STONE.defaultBlockState());
            check(!loaded.saveWithoutId(new CompoundTag()).contains("DropSourceBlockState"), "public state setter invalidates stale owner identity");
        } finally { loaded.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingSpecialDummySourceCapture")
    public static void fallingLegacyIndependentPlateAndPortKeepTheirOwnNullSourceCarrier(GameTestHelper helper) {
        for (var block : List.of(ModBlocks.COMPACT_LAUNCHER.get(), ModBlocks.LAUNCH_TABLE.get(), ModBlocks.SAT_DOCK.get())) {
            var offsets = block == ModBlocks.LAUNCH_TABLE.get() ? List.of(new BlockPos(1, 0, 0), new BlockPos(0, 0, 1))
                    : List.of(new BlockPos(1, 0, 0), new BlockPos(1, 0, 1));
            for (var facing : Direction.Plane.HORIZONTAL) for (var offset : offsets) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
                var saved = saveFallingFromOwnedDummy(helper, state, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), offset);
                check(saved.contains("DropSourceBlockState", net.minecraft.nbt.Tag.TAG_COMPOUND), "independent old plate/port identity is explicitly captured");
                var source = net.minecraft.nbt.NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK), saved.getCompound("DropSourceBlockState"));
                check(source.is(ModBlocks.DUMMY_BLOCK.get()), "old independent plate/port null source must not become launcher/cargo-core item");
                var loaded = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(helper.getLevel());
                try {
                    loaded.load(saved);
                    check(loaded.saveWithoutId(new CompoundTag()).getCompound("DropSourceBlockState").equals(saved.getCompound("DropSourceBlockState")),
                            "independent null source survives native load after original source was removed");
                } finally { loaded.discard(); }
            }
        }
        helper.succeed();
    }

    private static CompoundTag saveFallingFromOwnedDummy(GameTestHelper helper, BlockState coreState, BlockState dummyState) {
        return saveFallingFromOwnedDummy(helper, coreState, dummyState, null);
    }

    private static CompoundTag saveFallingFromOwnedDummy(GameTestHelper helper, BlockState coreState, BlockState dummyState, BlockPos requestedOffset) {
        var level = helper.getLevel(); var corePos = helper.absolutePos(new BlockPos(3, 5, 3));
        var owner = (com.hbm.ntm.multiblock.MultiblockCoreBlock) coreState.getBlock();
        var layout = owner.getMultiblockLayout(coreState, level, corePos);
        check(layout != null, "real source core exposes a validated layout");
        var offset = requestedOffset == null ? layout.offsets().stream().filter(p -> !p.equals(BlockPos.ZERO)).findFirst().orElseThrow() : requestedOffset;
        check(layout.containsOffset(offset), "fixture source owns actual dummy offset");
        var dummyPos = corePos.offset(offset); var oldCore = level.getBlockState(corePos); var oldDummy = level.getBlockState(dummyPos);
        var before = level.getEntitiesOfClass(ItemEntity.class, new AABB(corePos).inflate(12)).stream()
                .map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        com.hbm.ntm.entity.item.LegacyFallingBlockEntity entity = null;
        try {
            level.setBlock(corePos, coreState, Block.UPDATE_NONE); level.setBlock(dummyPos, dummyState, Block.UPDATE_NONE);
            check(level.getBlockEntity(dummyPos) instanceof MultiblockDummyBlockEntity, "actual shared dummy BE exists");
            ((MultiblockDummyBlockEntity) level.getBlockEntity(dummyPos)).configure(corePos, com.hbm.ntm.multiblock.LegacyProxyMode.none(), false);
            check(com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, dummyPos) != null, "source core owns the dummy at an actual layout position");
            entity = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.create(level, dummyPos, dummyState);
            return entity.saveWithoutId(new CompoundTag());
        } finally {
            if (entity != null) entity.discard();
            level.setBlock(corePos, oldCore, Block.UPDATE_NONE); level.setBlock(dummyPos, oldDummy, Block.UPDATE_NONE);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(corePos).inflate(12)).stream()
                    .filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingRailSourceCapture")
    public static void fallingRailDummiesRetainExactSourceOwnerAndDirection(GameTestHelper helper) {
        for (var block : List.of(ModBlocks.RAIL_LARGE_STRAIGHT.get(), ModBlocks.RAIL_NARROW_STRAIGHT.get()))
            for (var facing : Direction.Plane.HORIZONTAL) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
                var dummy = (block == ModBlocks.RAIL_NARROW_STRAIGHT.get() ? ModBlocks.RAIL_NARROW_DUMMY : ModBlocks.RAIL_DUMMY).get()
                        .defaultBlockState().setValue(com.hbm.ntm.block.RailDummyBlock.FACING, facing);
                var saved = saveFallingFromOwnedDummy(helper, state, dummy);
                check(saved.getCompound("DropSourceBlockState").equals(net.minecraft.nbt.NbtUtils.writeBlockState(state)),
                        "both rail dummy identities preserve exact original rail owner and orientation");
                var loaded = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(helper.getLevel());
                try {
                    loaded.load(saved);
                    check(loaded.blockState() == dummy && loaded.saveWithoutId(new CompoundTag()).getCompound("DropSourceBlockState")
                                    .equals(saved.getCompound("DropSourceBlockState")),
                            "native rail source save/load retains carried segment and independent original owner");
                } finally { loaded.discard(); }
            }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingInvalidDummySourceCapture")
    public static void fallingDummySourceRejectsOrphansWrongLayoutAndUnloadedOwners(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var corePos = pos.offset(12, 0, 0); var oldDummy = level.getBlockState(pos); var oldCore = level.getBlockState(corePos);
        var dummyState = ModBlocks.DUMMY_BLOCK.get().defaultBlockState();
        var farCore = new BlockPos(16000000, pos.getY(), 16000000);
        check(!com.hbm.ntm.util.HbmRegistryUtil.hasChunkAt(level, farCore), "unloaded-owner control starts without loading its chunk");
        try {
            level.setBlock(pos, dummyState, Block.UPDATE_NONE);
            var dummy = (MultiblockDummyBlockEntity) level.getBlockEntity(pos);
            for (int mode = 0; mode < 5; mode++) {
                level.setBlock(corePos, mode == 2 ? ModBlocks.MACHINE_WELL.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                if (mode > 0) dummy.configure(mode == 3 ? farCore : corePos, com.hbm.ntm.multiblock.LegacyProxyMode.none(), false);
                var entity = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.create(level, pos,
                        mode == 4 ? ModBlocks.RAIL_DUMMY.get().defaultBlockState() : dummyState);
                try {
                    check(!entity.saveWithoutId(new CompoundTag()).contains("DropSourceBlockState"),
                            "unknown source does not fabricate an identity: orphan/missing core/outside layout/unloaded core/carried-state mismatch " + mode);
                } finally { entity.discard(); }
            }
            check(!com.hbm.ntm.util.HbmRegistryUtil.hasChunkAt(level, farCore), "source lookup must not force an unloaded core chunk");
        } finally { level.setBlock(corePos, oldCore, Block.UPDATE_NONE); level.setBlock(pos, oldDummy, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingSavedDummySourceValidation")
    public static void fallingSavedDummySourceRejectsMalformedOrMismatchedIdentityAndClearsOldValue(GameTestHelper helper) {
        var valid = saveFallingFromOwnedDummy(helper, ModBlocks.MACHINE_WELL.get().defaultBlockState(), ModBlocks.DUMMY_BLOCK.get().defaultBlockState());
        var cases = new ArrayList<CompoundTag>();
        var plainCarrier = valid.copy(); plainCarrier.put("BlockState", net.minecraft.nbt.NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState())); cases.add(plainCarrier);
        for (var source : List.of(Blocks.STONE.defaultBlockState(), ModBlocks.COMPACT_LAUNCHER.get().defaultBlockState(),
                ModBlocks.RAIL_DUMMY.get().defaultBlockState(), Blocks.AIR.defaultBlockState())) {
            var bad = valid.copy(); bad.put("DropSourceBlockState", net.minecraft.nbt.NbtUtils.writeBlockState(source)); cases.add(bad);
        }
        var unknown = valid.copy(); unknown.getCompound("DropSourceBlockState").putString("Name", "hbm_ntm_rebirth:missing_dummy_owner"); cases.add(unknown);
        var invalidName = valid.copy(); invalidName.getCompound("DropSourceBlockState").putString("Name", "INVALID SOURCE ID"); cases.add(invalidName);
        var invalidFacing = valid.copy(); invalidFacing.getCompound("DropSourceBlockState").getCompound("Properties").putString("facing", "up"); cases.add(invalidFacing);
        var wrongType = valid.copy(); wrongType.putString("DropSourceBlockState", "invalid"); cases.add(wrongType);
        var absent = valid.copy(); absent.remove("DropSourceBlockState"); cases.add(absent);
        var entity = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(helper.getLevel());
        try {
            for (var saved : cases) {
                entity.load(valid);
                check(entity.saveWithoutId(new CompoundTag()).contains("DropSourceBlockState"), "valid original source established before reusing entity for invalid native load");
                entity.load(saved);
                check(!entity.saveWithoutId(new CompoundTag()).contains("DropSourceBlockState"),
                        "invalid/missing saved identity is rejected and cannot reuse an earlier owner's snapshot: " + saved);
            }
        } finally { entity.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingModernExtraCandidates")
    public static void fallingModernSplitRenameAndDeepslateCandidatesKeepSourceMeaning(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var rows = com.google.gson.JsonParser.parseString(FallingModernExtraFixtures.TABLES).getAsJsonArray();
        int routes = 0, states = 0, emptyStates = 0, rawDamageStates = 0, deepslateRoutes = 0;
        try {
            for (var element : rows) {
                var row = element.getAsJsonObject(); var blockId = id(row.get("block").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "existing modern counterpart actually registered: " + blockId);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                var table = row.getAsJsonObject("table"); var pools = table.getAsJsonArray("pools");
                var tableId = id("test/falling_modern_extra_" + routes);
                replacements.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride(table.toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacements)));
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    check(restored == state, "modern counterpart native state save/load preserves actual state domain");
                    var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                            .withParameter(LootContextParams.BLOCK_STATE, restored).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                            .create(LootContextParamSets.BLOCK);
                    var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, net.minecraft.util.RandomSource.create(0));
                    if (pools.isEmpty()) {
                        check(drops.isEmpty(), "source null contract survives modern hidden bedrock/dead plant carrier: " + state);
                        emptyStates++; states++; continue;
                    }
                    int poolIndex = block instanceof com.hbm.ntm.block.CrashedBombBlock
                            ? state.getValue(com.hbm.ntm.block.CrashedBombBlock.TYPE).ordinal() : 0;
                    var entry = pools.get(poolIndex).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
                    var expectedId = new ResourceLocation(entry.get("name").getAsString());
                    check(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(expectedId), "source counterpart item exists: " + expectedId);
                    var expectedItem = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(expectedId);
                    check(drops.size() == 1 && drops.get(0).is(expectedItem) && drops.get(0).getCount() == 1,
                            "modern counterpart resolves one source-directed item without ordinary break quantity/side effects: " + state);
                    var stack = ItemStack.of(drops.get(0).save(new CompoundTag()));
                    check(ItemStack.matches(stack, drops.get(0)), "counterpart ItemStack native save/load preserves identity/count/NBT");
                    var expectedTag = new CompoundTag();
                    if (entry.has("functions")) for (var function : entry.getAsJsonArray("functions")) {
                        var json = function.getAsJsonObject();
                        check(json.get("function").getAsString().equals("minecraft:set_nbt"), "counterpart only declares source payload, not ordinary loot functions");
                        expectedTag.merge(net.minecraft.nbt.TagParser.parseTag(json.get("tag").getAsString()));
                    }
                    check(expectedTag.isEmpty() ? stack.getTag() == null || stack.getTag().isEmpty() : expectedTag.equals(stack.getTag()),
                            "modern counterpart preserves only exact declared semantic/raw payload: " + state);
                    if (expectedTag.contains("Damage")) rawDamageStates++;
                    if (stack.getItem() instanceof com.hbm.ntm.item.LegacyStateBlockItem carrier) {
                        check(carrier.stateForStack(stack).is(block)
                                        && carrier.getVariant(stack) == expectedTag.getInt(com.hbm.ntm.item.LegacyStateBlockItem.TAG_VARIANT),
                                "renamed crash type uses actual registered state carrier");
                    } else if (stack.getItem() instanceof BlockItem item) {
                        var ownerId = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(item.getBlock());
                        check(expectedId.equals(ownerId) && item.getBlock().asItem() == item,
                                "split block-item alias owns the exact declared modern counterpart");
                    }
                    states++;
                }
                if (row.get("block").getAsString().startsWith("deepslate_")) deepslateRoutes++;
                routes++;
            }
        } finally { field.set(manager, previous); }
        check(routes == 75 && deepslateRoutes == 17 && rawDamageStates >= 7 && emptyStates == 6,
                "all75 non-dummy modern counterpart routes,17deepslate,raw damage carriers and6empty states verified");
        HbmNtm.LOGGER.info("Falling modern counterpart matrix: {} routes, {} state controls, {} empty states, {} raw-damage states, {} deepslate routes.",
                routes, states, emptyStates, rawDamageStates, deepslateRoutes);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingRuntimeScopeInventory")
    public static void fallingAuditRecordsActualRegisteredBlockCarriersWithoutAssumingSourceCoverage(GameTestHelper helper) {
        var entries = new ArrayList<com.google.gson.JsonObject>();
        for (var entry : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getEntries()) {
            var key = entry.getKey().location(); var block = entry.getValue();
            var row = new com.google.gson.JsonObject(); row.addProperty("block", key.toString());
            row.addProperty("class", block.getClass().getName());
            row.addProperty("item", net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(block.asItem()).toString());
            row.addProperty("state_count", block.getStateDefinition().getPossibleStates().size());
            var properties = new com.google.gson.JsonObject();
            for (var property : block.getStateDefinition().getProperties()) {
                var values = new com.google.gson.JsonArray();
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    String value = testStateValueName(state, property);
                    if (!values.contains(new com.google.gson.JsonPrimitive(value))) values.add(value);
                }
                properties.add(property.getName(), values);
            }
            row.add("properties", properties); entries.add(row);
        }
        entries.sort(Comparator.comparing(row -> row.get("block").getAsString()));
        var json = new com.google.gson.JsonArray(); entries.forEach(json::add);
        check(entries.size() == net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKeys().size(), "runtime inventory covers actual block registry exactly");
        HbmNtm.LOGGER.info("Falling audit actual registry inventory JSON: {}", json);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingNativeTerminalCandidates")
    public static void fallingNativeAndForgeTerminalCandidatesResolveEveryRetainedCarrier(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var names = List.of("stone_porous", "reinforced_glass_pane", "reinforced_laminate_pane", "mud_block", "acid_block",
                "toxic_block", "schrabidic_block", "corium_block", "volcanic_lava_block", "rad_lava_block", "sulfuric_acid_block");
        int carriers = 0, states = 0;
        try {
            for (String name : names) {
                var blockId = id(name);
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "retained native-terminal block actually registered: " + name);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                boolean porous = name.equals("stone_porous");
                var table = porous ? "{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:cobblestone\"}]}]}"
                        : "{\"type\":\"minecraft:block\",\"pools\":[]}";
                var tableId = id("test/falling_native_" + carriers);
                replacement.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride(table));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    check(restored == state, "native terminal carrier state survives native codec");
                    var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                            .withParameter(LootContextParams.BLOCK_STATE, restored).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                            .create(LootContextParamSets.BLOCK);
                    var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, net.minecraft.util.RandomSource.create(0));
                    if (porous) check(drops.size() == 1 && drops.get(0).is(Items.COBBLESTONE) && drops.get(0).getCount() == 1,
                            "native stone parent directs one cobble item, independent of ordinary silk loot");
                    else check(drops.isEmpty(), "native false-pane/Forge fluid source getItemDropped is null for " + restored);
                    states++;
                }
                carriers++;
            }
        } finally { field.set(manager, previous); }
        check(carriers == 11, "all11 retained native/Forge terminal carriers evaluated");
        HbmNtm.LOGGER.info("Falling native/Forge terminal matrix: {} registered carriers, {} state controls.", carriers, states);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "porousStoneLoot")
    public static void porousStoneOrdinaryAndSilkDropsFollowNativeStoneAndSourceSilkOverride(GameTestHelper helper) {
        var block = ModBlocks.legacyBlock("stone_porous").get(); var state = block.defaultBlockState();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3)); var level = helper.getLevel();
        var errors = new ArrayList<String>();
        for (int silk : new int[] {0, 1}) {
            var pick = new ItemStack(Items.DIAMOND_PICKAXE);
            if (silk == 1) pick.enchant(Enchantments.SILK_TOUCH, 1);
            for (int fortune : new int[] {0, 3}) {
                var tool = pick.copy(); if (fortune != 0) tool.enchant(Enchantments.BLOCK_FORTUNE, fortune);
                var drops = Block.getDrops(state, level, pos, null, null, tool);
                var expected = silk == 1 ? Items.STONE : Items.COBBLESTONE;
                if (drops.size() != 1 || !drops.get(0).is(expected) || drops.get(0).getCount() != 1)
                    errors.add("porous silk=" + silk + "/fortune=" + fortune + " expected one " + expected + ", got " + drops);
            }
        }
        check(errors.isEmpty(), String.join("; ", errors)); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "porousStoneMaterial")
    public static void porousStoneKeepsSourceHardnessResistanceAndStoneHarvestSemantics(GameTestHelper helper) {
        var block = ModBlocks.legacyBlock("stone_porous").get(); var state = block.defaultBlockState();
        var errors = new ArrayList<String>(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        if (state.getDestroySpeed(helper.getLevel(), pos) != 1.5F) errors.add("source porous hardness must be1.5");
        if (block.getExplosionResistance() != 18.0F) errors.add("source porous actual resistance must be30*3/5=18");
        if (state.getSoundType() != SoundType.STONE) errors.add("porous material sound must be stone");
        if (!state.requiresCorrectToolForDrops() || !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state))
            errors.add("source rock requires a pickaxe with no extra harvest tier");
        if (!state.is(net.minecraft.tags.BlockTags.STONE_ORE_REPLACEABLES)) errors.add("source porous allows stone-target ore replacement");
        check(errors.isEmpty(), String.join("; ", errors)); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "excludedRtgFurnace")
    public static void deprecatedRtgFurnaceHasNoRegistryRoutesWhileSharedRtgRemainsAvailable(GameTestHelper helper) {
        for (String name : List.of("machine_rtg_furnace_off", "machine_rtg_furnace_on")) {
            check(!net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id(name)), "source-deprecated furnace has no block registration");
            check(!net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(id(name)), "source-deprecated furnace has no item registration");
        }
        check(!net.minecraftforge.registries.ForgeRegistries.BLOCK_ENTITY_TYPES.containsKey(id("rtg_furnace")), "excluded furnace has no BE factory");
        check(!net.minecraftforge.registries.ForgeRegistries.MENU_TYPES.containsKey(id("rtg_furnace")), "excluded furnace has no menu factory");
        check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id("machine_rtg_grey"))
                        && ModBlocks.MACHINE_RTG_GREY.get().asItem() != Items.AIR,
                "ordinary RTG generator and its block item remain registered");
        check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(id("machine_radiolysis")), "shared RTG pellet consumer radiolysis remains registered");
        for (var recipe : helper.getLevel().getRecipeManager().getRecipes()) {
            var result = recipe.getResultItem(helper.getLevel().registryAccess());
            if (!result.isEmpty()) {
                var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(result.getItem());
                check(key == null || !key.getPath().startsWith("machine_rtg_furnace"), "no active recipe recreates excluded furnace");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingSourceNullTables")
    public static void fallingNullCandidatesResolveRegisteredCarriersAndSkipDamageOrInventoryDrops(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var rows = com.google.gson.JsonParser.parseString(FallingNullDropFixtures.TABLES).getAsJsonArray();
        int routes = 0, states = 0, sourceBindings = 0, noItemCarriers = 0, deadPlantTypes = 0;
        try {
            for (var element : rows) {
                var row = element.getAsJsonObject(); var blockId = id(row.get("block").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "source null-drop carrier actually registered: " + blockId);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                var json = row.getAsJsonObject("table");
                check(json.getAsJsonArray("pools").isEmpty(), "null source has no loot pools, chance, functions or item fallback");
                var tableId = id("test/falling_null_" + routes);
                replacements.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride(json.toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacements)));
                sourceBindings += row.getAsJsonArray("sources").size();
                if (block.asItem() == Items.AIR) noItemCarriers++;
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    var saved = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    check(saved == state, "null-drop native state codec keeps actual carrier state");
                    var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                            .withParameter(LootContextParams.BLOCK_STATE, saved).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                            .create(LootContextParamSets.BLOCK);
                    var random = net.minecraft.util.RandomSource.create(219); var untouched = net.minecraft.util.RandomSource.create(219);
                    check(com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, random).isEmpty(),
                            "source null suppresses falling output independently of current asItem or ordinary block loot: " + saved);
                    check(random.nextInt() == untouched.nextInt(), "source null path consumes no damage/output RNG");
                    if (block instanceof com.hbm.ntm.block.LegacyDeadPlantBlock) deadPlantTypes++;
                    states++;
                }
                routes++;
            }
        } finally { field.set(manager, previous); }
        check(routes == 64 && sourceBindings == 68 && deadPlantTypes == 5, "all68 retained source null bindings,64carriers and5dead plant types checked");
        HbmNtm.LOGGER.info("Falling null candidate matrix: {} source bindings, {} registered carriers, {} state controls, {} no-item carriers, {} dead plant types.",
                sourceBindings, routes, states, noItemCarriers, deadPlantTypes);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingBlockSymbolCandidates")
    public static void fallingBlockSymbolCandidatesKeepDirectedItemsAcrossAllLegalStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var rows = com.google.gson.JsonParser.parseString(FallingBlockSymbolFixtures.TABLES).getAsJsonArray();
        int routes = 0, variants = 0, controls = 0, slabDoubles = 0, plantTops = 0;
        try {
            for (var element : rows) {
                var row = element.getAsJsonObject(); var blockId = id(row.get("block").getAsString());
                var itemId = new ResourceLocation(row.get("item").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "source block-symbol input is registered: " + blockId);
                check(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(itemId), "directed source block item is registered: " + itemId);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(itemId);
                check(item != Items.AIR && item instanceof BlockItem, "directed block symbol resolves a real block item: " + itemId);
                var target = ((BlockItem) item).getBlock();
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(itemId)
                                && net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(itemId) == target && target.asItem() == item,
                        "block symbol's actual item ownership and registry alias agree: " + itemId);
                String propertyName = row.get("property").isJsonNull() ? null : row.get("property").getAsString();
                var property = propertyName == null ? null : block.getStateDefinition().getProperty(propertyName);
                check(propertyName == null || property != null, "declared source material property exists");
                int count = row.get("variants").getAsInt(); var tableId = id("test/falling_block_symbol_" + routes);
                replacement.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride(row.get("table").toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                var seenVariants = new HashSet<Integer>();
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    int variant = property == null ? 0 : Integer.parseInt(testStateValueName(state, property));
                    if (variant >= count) continue; // Commands' illegal slab variants are outside the source material domain.
                    seenVariants.add(variant);
                    var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                            .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                            .create(LootContextParamSets.BLOCK);
                    var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, net.minecraft.util.RandomSource.create(0));
                    check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1,
                            "falling source block-symbol contract gives one directed item for " + state);
                    var stack = drops.get(0); var saved = ItemStack.of(stack.save(new CompoundTag()));
                    check(ItemStack.matches(stack, saved), "block-symbol native item save/load keeps identity/count/NBT");
                    if (property == null) check(saved.getTag() == null || saved.getTag().isEmpty(),
                            "source zero-damage block symbol must not copy orientation, inventory or machine NBT");
                    else {
                        check(item instanceof com.hbm.ntm.item.LegacyStateBlockItem carrier
                                        && carrier.getVariant(saved) == variant && carrier.stateForStack(saved).is(target),
                                "single-slab item carrier consumes the correct source material tag");
                        check(saved.getTag() != null && saved.getTag().getAllKeys().equals(Set.of(com.hbm.ntm.item.LegacyStateBlockItem.TAG_VARIANT)),
                                "falling slab carries only source material, not ordinary double quantity or orientation");
                        if (state.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) slabDoubles++;
                    }
                    if (block instanceof com.hbm.ntm.block.LegacyTallPlantBlock plant) {
                        int sourceDamage = plant.kind() == com.hbm.ntm.block.LegacyTallPlantBlock.Kind.WEED ? 3 : 4;
                        var mapped = com.hbm.ntm.recipe.LegacyMetaItemMappings.stack(com.hbm.ntm.recipe.LegacyMetaItemMappings.PLANT_FLOWER,
                                sourceDamage, 1).orElseThrow();
                        check(mapped.is(item), "tall source plant follows actual flower metadata mapping, including upper halves");
                        if (state.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF)
                                == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) plantTops++;
                    }
                    controls++;
                }
                check(seenVariants.size() == count, "every legal source material has at least one evaluated modern state");
                routes++; variants += count;
            }
        } finally { field.set(manager, previous); }
        check(routes == 90 && variants == 122 && slabDoubles == 80 && plantTops == 4,
                "all90routes/122materials,80double-slab controls and4plant tops evaluated");
        HbmNtm.LOGGER.info("Falling block-symbol matrix: {} routes, {} source materials, {} state controls, {} double slab states, {} plant tops.",
                routes, variants, controls, slabDoubles, plantTops);
        helper.succeed();
    }

    private static final List<String> SOURCE_PILLARS = List.of("block_schrabidium_cluster", "block_euphemium_cluster",
            "block_insulator", "block_fiberglass", "block_tritium", "concrete_pillar", "meteor_pillar");

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourcePillarPlacement")
    public static void sourcePillarsKeepSixFacePlacementAxesAndOrdinaryDrops(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "PillarAxes"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3)); var errors = new ArrayList<String>(); int placements = 0;
        try {
            for (String name : SOURCE_PILLARS) {
                var block = ModBlocks.legacyBlock(name).get(); var item = (BlockItem) block.asItem();
                if (!block.defaultBlockState().hasProperty(RotatedPillarBlock.AXIS)) {
                    errors.add(name + " lacks source axis state"); continue;
                }
                for (Direction face : Direction.values()) {
                    level.removeBlock(pos, false); var support = pos.relative(face.getOpposite());
                    level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    var stack = ItemStack.of(new ItemStack(item).save(new CompoundTag()));
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                    var hit = new BlockHitResult(Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5)), face, support, false);
                    var context = new net.minecraft.world.item.context.BlockPlaceContext(player,
                            net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit);
                    check(item.place(context).consumesAction() && stack.isEmpty(), "real pillar placement consumes one source item");
                    var state = level.getBlockState(pos);
                    check(state.is(block) && state.getValue(RotatedPillarBlock.AXIS) == face.getAxis(), "source clicked face determines pillar axis " + name + "/" + face);
                    var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                    check(restored == state, "native pillar state save/load retains axis");
                    var drops = Block.getDrops(restored, level, pos, null);
                    check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1,
                            "source ordinary pillar drop stays one own item without orientation metadata");
                    var pick = block.getCloneItemStack(level, pos, restored);
                    check(pick.is(item) && pick.getCount() == 1, "pillar pick keeps source own item");
                    level.removeBlock(support, false); placements++;
                }
            }
        } finally {
            level.removeBlock(pos, false); for (Direction face : Direction.values()) level.removeBlock(pos.relative(face), false);
            player.getInventory().clearContent(); player.discard();
        }
        check(errors.isEmpty(), String.join("; ", errors)); check(placements == 42, "seven source pillars times six actual placement faces");
        HbmNtm.LOGGER.info("Source pillar placement matrix: {} pillars, {} real face placements.", SOURCE_PILLARS.size(), placements);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourcePillarMaterials")
    public static void sourcePillarsKeepMaterialHardnessResistanceAndSounds(GameTestHelper helper) {
        // Block.setResistance multiplies by 3; legacy getExplosionResistance divides by 5.
        float[] hardness = {5, 5, 5, 5, 3, 15, 15}; float[] resistance = {36000, 36000, 6, 9, 1.2F, 108, 216};
        SoundType[] sounds = {SoundType.STONE, SoundType.STONE, SoundType.WOOL, SoundType.WOOL, SoundType.GLASS, SoundType.STONE, SoundType.STONE};
        var errors = new ArrayList<String>(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (int i = 0; i < SOURCE_PILLARS.size(); i++) {
            String name = SOURCE_PILLARS.get(i); var block = ModBlocks.legacyBlock(name).get(); var state = block.defaultBlockState();
            if (state.getDestroySpeed(helper.getLevel(), pos) != hardness[i]) errors.add(name + " hardness " + state.getDestroySpeed(helper.getLevel(), pos));
            if (Math.abs(block.getExplosionResistance() - resistance[i]) > .001F) errors.add(name + " actual blast resistance " + block.getExplosionResistance());
            if (state.getSoundType() != sounds[i]) errors.add(name + " sound material differs");
            if (state.requiresCorrectToolForDrops() != (i < 2 || i > 4)) errors.add(name + " source tool requirement differs");
            if ((i < 2 || i > 4) && !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state))
                errors.add(name + " source rock pillar must be harvestable with a wooden pickaxe");
            if (i >= 2 && i <= 4 && state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE))
                errors.add(name + " cloth/glass pillar must not gain a modern pickaxe speed bonus");
            if (state.ignitedByLava() != (i == 2 || i == 3)) errors.add(name + " source material lava ignition differs");
            helper.getLevel().setBlock(pos, state, Block.UPDATE_NONE);
            if (state.isRedstoneConductor(helper.getLevel(), pos) != (i != 4)) errors.add(name + " source material normal-cube conduction differs");
        }
        helper.getLevel().removeBlock(pos, false);
        check(errors.isEmpty(), String.join("; ", errors)); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourcePillarRarity")
    public static void sourcePillarItemsUseActualRegisteredLegacyRarities(GameTestHelper helper) {
        var errors = new ArrayList<String>();
        for (String name : SOURCE_PILLARS) {
            var expected = name.equals("block_schrabidium_cluster") ? Rarity.RARE : name.equals("block_euphemium_cluster") ? Rarity.EPIC : Rarity.COMMON;
            var stack = new ItemStack(ModBlocks.legacyBlock(name).get());
            if (stack.getRarity() != expected) errors.add(name + " expected " + expected + " got " + stack.getRarity());
        }
        check(errors.isEmpty(), String.join("; ", errors));
        var concrete = new ItemStack(ModBlocks.legacyBlock("concrete_pillar").get());
        var tooltip = new ArrayList<net.minecraft.network.chat.Component>();
        concrete.getItem().appendHoverText(concrete, helper.getLevel(), tooltip, TooltipFlag.NORMAL);
        check(tooltip.stream().anyMatch(line -> line.getString().equals("Blast Resistance: 108.0")
                        && line.getStyle().getColor() != null
                        && line.getStyle().getColor().getValue() == net.minecraft.ChatFormatting.GOLD.getColor()),
                "registered concrete pillar item forwards source gold blast information");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "naturalSlabConcrete")
    public static void concreteSlabNaturalStackingKeepsBothSourceItems(GameTestHelper helper) {
        checkNaturalSlabDrops(helper, "concrete_slab", "concrete_double_slab", 6);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "naturalSlabConcreteBrick")
    public static void concreteBrickSlabNaturalStackingKeepsBothSourceItems(GameTestHelper helper) {
        checkNaturalSlabDrops(helper, "concrete_brick_slab", "concrete_brick_double_slab", 5);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "naturalSlabBrick")
    public static void brickSlabNaturalStackingKeepsBothSourceItems(GameTestHelper helper) {
        checkNaturalSlabDrops(helper, "brick_slab", "brick_double_slab", 7);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "naturalSlabStones")
    public static void stonesSlabNaturalStackingKeepsBothSourceItems(GameTestHelper helper) {
        checkNaturalSlabDrops(helper, "stones_slab", "stones_double_slab", 2);
    }

    private static void checkNaturalSlabDrops(GameTestHelper helper, String singleId, String doubleId, int variants) {
        var level = helper.getLevel();
        var single = (com.hbm.ntm.block.LegacyMultiSlabBlock) ModBlocks.legacyBlock(singleId).get();
        var legacyDouble = (com.hbm.ntm.block.LegacyMultiSlabBlock) ModBlocks.legacyBlock(doubleId).get();
        var item = (com.hbm.ntm.item.LegacyStateBlockItem) single.asItem();
        var property = com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT;
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "NaturalSlab"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        var errors = new ArrayList<String>();
        try {
            check(single.variants() == variants && legacyDouble.asItem() == Items.AIR,
                    "source materials and hidden double slab registration remain intact");
            for (int variant = 0; variant < variants; variant++) {
                for (boolean top : new boolean[] {false, true}) {
                    level.removeBlock(pos, false);
                    level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    var stack = com.hbm.ntm.item.LegacyStateBlockItem.createStack(item, variant); stack.setCount(2);
                    stack = ItemStack.of(stack.save(new CompoundTag()));
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                    var support = top ? pos.above() : pos.below();
                    var face = top ? Direction.DOWN : Direction.UP;
                    var hit = new BlockHitResult(Vec3.atCenterOf(support).add(0, top ? -.5 : .5, 0), face, support, false);
                    var context = new net.minecraft.world.item.context.BlockPlaceContext(player,
                            net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit);
                    check(item.place(context).consumesAction() && stack.getCount() == 1,
                            "actual single slab placement consumes one source item: " + singleId + "/" + variant);
                    var state = level.getBlockState(pos);
                    check(state.is(single) && state.getValue(property) == variant
                                    && state.getValue(SlabBlock.TYPE) == (top
                                            ? net.minecraft.world.level.block.state.properties.SlabType.TOP
                                            : net.minecraft.world.level.block.state.properties.SlabType.BOTTOM),
                            "actual placement preserves source material and half: " + state);
                    recordSlabDropError(errors, Block.getDrops(state, level, pos, null), item, variant, 1, "single " + state);
                    recordSlabDropError(errors, Block.getDrops(state.setValue(SlabBlock.WATERLOGGED, true), level, pos, null),
                            item, variant, 1, "waterlogged single " + state);
                    hit = new BlockHitResult(Vec3.atCenterOf(pos), top ? Direction.DOWN : Direction.UP, pos, false);
                    context = new net.minecraft.world.item.context.BlockPlaceContext(player,
                            net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit);
                    check(item.place(context).consumesAction() && stack.isEmpty(), "natural stacking consumes second slab");
                    var doubled = level.getBlockState(pos);
                    check(doubled.is(single) && doubled.getValue(property) == variant
                                    && doubled.getValue(SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE,
                            "natural stacking retains single registry ID and creates modern DOUBLE: " + doubled);
                    var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),
                            net.minecraft.nbt.NbtUtils.writeBlockState(doubled));
                    check(restored == doubled, "native state codec retains natural double material and type");
                    recordSlabDropError(errors, Block.getDrops(restored, level, pos, null), item, variant, 2, "natural double " + restored);
                    var picked = single.getCloneItemStack(level, pos, restored);
                    check(picked.is(item) && picked.getCount() == 1 && item.getVariant(picked) == variant,
                            "pick remains one source variant item, separate from harvest count");
                }
                var state = legacyDouble.defaultBlockState().setValue(property, variant);
                recordSlabDropError(errors, Block.getDrops(state, level, pos, null), item, variant, 2, "legacy double " + state);
            }
        } finally {
            level.removeBlock(pos, false); level.removeBlock(pos.above(), false); level.removeBlock(pos.below(), false);
            player.getInventory().clearContent(); player.discard();
        }
        check(errors.isEmpty(), String.join("; ", errors));
        HbmNtm.LOGGER.info("Natural slab matrix {}: {} materials, both placement halves, dry/wet single loot, natural doubles and legacy double IDs.", singleId, variants);
        helper.succeed();
    }

    private static void recordSlabDropError(List<String> errors, List<ItemStack> drops,
            com.hbm.ntm.item.LegacyStateBlockItem item, int variant, int count, String label) {
        if (drops.size() != 1 || !drops.get(0).is(item) || drops.get(0).getCount() != count
                || item.getVariant(drops.get(0)) != variant) {
            errors.add(label + " expected " + count + " of source variant " + variant + ", got " + drops);
        } else {
            var restored = ItemStack.of(drops.get(0).save(new CompoundTag()));
            check(ItemStack.matches(restored, drops.get(0)) && item.getVariant(restored) == variant,
                    "slab drop item native save/load retains count and source variant");
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "naturalSlabLiveLoot")
    public static void slabDropsHonorLiveEmptyAndReplacementTables(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var pos = helper.absolutePos(new BlockPos(3, 4, 3)); int controls = 0;
        try {
            for (String family : List.of("concrete", "concrete_brick", "brick", "stones")) {
                for (String suffix : List.of("_slab", "_double_slab")) {
                    var block = (com.hbm.ntm.block.LegacyMultiSlabBlock) ModBlocks.legacyBlock(family + suffix).get();
                    var key = new LootDataId<>(LootDataType.TABLE, block.getLootTable());
                    replacements.put(key, LootTable.EMPTY); field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacements)));
                    for (var state : block.getStateDefinition().getPossibleStates()) {
                        if (state.getValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT) >= block.variants()) continue;
                        check(Block.getDrops(state, level, pos, null).isEmpty(), "empty datapack table suppresses slab loot: " + state);
                        controls++;
                    }
                    replacements.put(key, LootTable.lootTable()
                            .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD)))
                            .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build());
                    field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacements)));
                    var state = block.defaultBlockState().setValue(SlabBlock.TYPE,
                            net.minecraft.world.level.block.state.properties.SlabType.DOUBLE);
                    var drops = Block.getDrops(state, level, pos, null);
                    check(total(drops) == 2 && countItem(drops, Items.EMERALD) == 1 && countItem(drops, Items.DIAMOND) == 1,
                            "natural/legacy double evaluates both live replacement pools without Java fallback");
                }
            }
        } finally { field.set(manager, previous); }
        check(controls == 240, "all eight IDs and 20 source material variants honor live empty tables");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingStateCandidateTables")
    public static void fallingStateCandidatesKeepSourceVariantAcrossNativeStateAndItemCarriers(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var families = com.google.gson.JsonParser.parseString(FallingDropMappingFixtures.STATE_TABLES).getAsJsonArray();
        int variants = 0, states = 0, tables = 0;
        try {
            for (var familyElement : families) {
                var family = familyElement.getAsJsonObject(); var blockId = id(family.get("block").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId), "state candidate registered block exists " + blockId);
                var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
                String propertyName = family.get("property").isJsonNull() ? null : family.get("property").getAsString();
                var property = propertyName == null ? null : block.getStateDefinition().getProperty(propertyName);
                check(propertyName == null || property != null, "state candidate property exists " + blockId + "/" + propertyName);
                var values = family.getAsJsonArray("values");
                check(values.size() == family.get("variants").getAsInt()
                                && (property == null || property.getPossibleValues().size() == values.size()),
                        "candidate source variants match complete modern property domain " + blockId);
                var tableId = id("test/falling_state_" + tables++);
                replacement.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride(family.get("table").toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                for (int variant = 0; variant < values.size(); variant++) {
                    String value = values.get(variant).isJsonNull() ? null : values.get(variant).getAsString();
                    BlockState base = property == null ? block.defaultBlockState() : testStateWithNamedValue(block.defaultBlockState(), property, value);
                    var controls = new LinkedHashSet<BlockState>(); controls.add(base);
                    for (var other : block.getStateDefinition().getProperties()) if (other != property)
                        addTestStateControls(controls, base, other);
                    var declaredEntry = family.getAsJsonObject("table").getAsJsonArray("pools").get(variant)
                            .getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
                    var expectedItemId = new ResourceLocation(declaredEntry.get("name").getAsString());
                    check(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(expectedItemId), "candidate item exists " + expectedItemId);
                    var expectedTag = new CompoundTag();
                    if (declaredEntry.has("functions")) for (var function : declaredEntry.getAsJsonArray("functions")) {
                        var json = function.getAsJsonObject(); check(json.get("function").getAsString().equals("minecraft:set_nbt"), "state candidate uses only source payload function");
                        expectedTag.merge(net.minecraft.nbt.TagParser.parseTag(json.get("tag").getAsString()));
                    }
                    for (BlockState state : controls) {
                        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                                .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                                .create(LootContextParamSets.BLOCK);
                        var outputs = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, net.minecraft.util.RandomSource.create(0));
                        check(outputs.size() == 1 && outputs.get(0).getCount() == 1
                                        && outputs.get(0).getItem() == net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(expectedItemId),
                                "source-state candidate selects one own item independently of placement/connections " + state);
                        ItemStack restored = ItemStack.of(outputs.get(0).save(new CompoundTag()));
                        check(ItemStack.matches(outputs.get(0), restored), "source state item survives native save/load " + state);
                        for (String key : expectedTag.getAllKeys()) check(restored.getTag() != null && expectedTag.get(key).equals(restored.getTag().get(key)),
                                "source state payload is preserved " + state);
                        BlockState placedIdentity;
                        if (restored.getItem() instanceof com.hbm.ntm.item.LegacyStateBlockItem item) placedIdentity = item.stateForStack(restored);
                        else if (restored.getItem() instanceof com.hbm.ntm.item.FluidDuctVariantBlockItem item) placedIdentity = item.stateForStack(restored);
                        else if (restored.getItem() instanceof com.hbm.ntm.item.Mk2PileDeviceBlockItem)
                            placedIdentity = block.defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileDeviceBlock.KIND,
                                    com.hbm.ntm.item.Mk2PileDeviceBlockItem.kind(restored));
                        else {
                            check(property == null, "no declared variant may rely on a plain BlockItem: " + state);
                            placedIdentity = ((BlockItem) restored.getItem()).getBlock().defaultBlockState();
                        }
                        check(placedIdentity.is(block) && (property == null || testStateValueName(placedIdentity, property).equals(value)),
                                "candidate NBT is consumed by the real registered item carrier " + state);
                        states++;
                    }
                    variants++;
                }
            }
        } finally { field.set(manager, previous); }
        check(tables == 22 && variants == 123 && states > variants, "all22families/123source variants and placement-state controls evaluated");
        HbmNtm.LOGGER.info("Falling candidate state matrix: {} families, {} source variants, {} state controls.", tables, variants, states);
        helper.succeed();
    }

    private static <T extends Comparable<T>> String testStateValueName(BlockState state,
            net.minecraft.world.level.block.state.properties.Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static <T extends Comparable<T>> BlockState testStateWithNamedValue(BlockState state,
            net.minecraft.world.level.block.state.properties.Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow());
    }

    private static <T extends Comparable<T>> void addTestStateControls(Set<BlockState> controls, BlockState state,
            net.minecraft.world.level.block.state.properties.Property<T> property) {
        for (T value : property.getPossibleValues()) controls.add(state.setValue(property, value));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingCandidateItemStacks")
    public static void fallingDirectItemCandidatesResolveActualRegistryAndKeepSavedPayload(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var candidates = com.google.gson.JsonParser.parseString(FallingDropMappingFixtures.DIRECT_ITEMS).getAsJsonArray();
        int checked = 0;
        try {
            for (var element : candidates) {
                var candidate = element.getAsJsonObject();
                var itemId = new ResourceLocation(candidate.get("modern_item").getAsString());
                check(net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(itemId), "candidate item is actually registered: " + itemId);
                var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(itemId);
                check(item != null && item != Items.AIR, "candidate does not resolve to default air: " + itemId);
                var expectedTag = new CompoundTag();
                candidate.getAsJsonObject("modern_nbt").entrySet().forEach(entry -> {
                    if (entry.getValue().getAsJsonPrimitive().isNumber()) expectedTag.putInt(entry.getKey(), entry.getValue().getAsInt());
                    else expectedTag.putString(entry.getKey(), entry.getValue().getAsString());
                });
                var entry = new com.google.gson.JsonObject(); entry.addProperty("type", "minecraft:item");
                entry.addProperty("name", itemId.toString());
                if (!expectedTag.isEmpty()) {
                    var function = new com.google.gson.JsonObject(); function.addProperty("function", "minecraft:set_nbt");
                    function.addProperty("tag", expectedTag.toString());
                    var functions = new com.google.gson.JsonArray(); functions.add(function); entry.add("functions", functions);
                }
                var entries = new com.google.gson.JsonArray(); entries.add(entry);
                var pool = new com.google.gson.JsonObject(); pool.addProperty("rolls", 1); pool.add("entries", entries);
                var pools = new com.google.gson.JsonArray(); pools.add(pool);
                var table = new com.google.gson.JsonObject(); table.addProperty("type", "minecraft:chest"); table.add("pools", pools);
                var tableId = id("test/falling_candidate_" + checked);
                replacement.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride(table.toString()));
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                        .create(LootContextParamSets.CHEST);
                var outputs = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, net.minecraft.util.RandomSource.create(0));
                check(outputs.size() == 1 && outputs.get(0).is(item) && outputs.get(0).getCount() == 1,
                        "candidate JSON resolves exactly one actual item: " + candidate);
                var output = outputs.get(0); var restored = ItemStack.of(output.save(new CompoundTag()));
                check(ItemStack.matches(output, restored), "native item save/load keeps candidate item, count and NBT: " + candidate);
                for (String key : expectedTag.getAllKeys()) check(expectedTag.get(key).equals(restored.getTag().get(key)),
                        "source payload must survive native item load: " + itemId + " key " + key);
                String sourceItem = candidate.get("source_item").getAsString(); int damage = candidate.get("source_damage").getAsInt();
                if (sourceItem.equals("ModItems.conveyor_wand")) {
                    check(com.hbm.ntm.item.ConveyorWandItem.getType(restored).ordinal() == damage,
                            "conveyor native Type carrier preserves source variant " + damage);
                } else if (sourceItem.equals("Items.coal") || sourceItem.equals("ModItems.oil_tar") || sourceItem.equals("ModItems.chunk_ore")) {
                    String name = sourceItem.substring(sourceItem.indexOf('.') + 1);
                    var legacyId = new ResourceLocation(sourceItem.startsWith("Items.") ? "minecraft" : "hbm", name);
                    var mapped = com.hbm.ntm.recipe.LegacyMetaItemMappings.stack(legacyId, damage, 1)
                            .orElseThrow(() -> new AssertionError("source metadata mapping missing: " + legacyId + " meta " + damage));
                    check(mapped.is(restored.getItem()), "candidate agrees with existing semantic metadata mapping: " + candidate);
                } else if (sourceItem.startsWith("ModItems.door_")) {
                    var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(itemId);
                    check(block.asItem() == restored.getItem() && restored.getItem() instanceof net.minecraft.world.item.DoubleHighBlockItem,
                            "door item comes from the actual block factory instead of ModItems literal lookup");
                } else if (sourceItem.startsWith("ModItems.")) {
                    var current = ModItems.legacyItem(sourceItem.substring("ModItems.".length()));
                    check(current != null && current.get() == restored.getItem(), "candidate agrees with current registered item lookup");
                }
                checked++;
            }
        } finally { field.set(manager, previous); }
        check(checked == 54, "all54 direct item+damage candidates exercised including four block-factory door items");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingDefaultRegisteredItems")
    public static void fallingDefaultFactoryCandidatesResolveActualBlockItemAliases(GameTestHelper helper) {
        var candidates = com.google.gson.JsonParser.parseString(FallingDropMappingFixtures.DEFAULT_BLOCKS).getAsJsonArray();
        var errors = new ArrayList<String>(); int checked = 0;
        for (var element : candidates) {
            var row = element.getAsJsonObject(); var blockId = id(row.get("block").getAsString());
            if (!net.minecraftforge.registries.ForgeRegistries.BLOCKS.containsKey(blockId)) {
                errors.add("missing block " + blockId); continue;
            }
            var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(blockId);
            var item = block.asItem();
            if (row.get("item").isJsonNull()) {
                if (item != Items.AIR) errors.add("expected hidden/no-item block " + blockId + " but found " + item);
            } else {
                var itemId = id(row.get("item").getAsString());
                if (!net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(itemId)
                        || item == Items.AIR || item != net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(itemId))
                    errors.add("block-item alias mismatch " + blockId + " -> " + itemId + " actual " + item);
                else if (!(item instanceof BlockItem blockItem) || blockItem.getBlock() != block)
                    errors.add("registered item does not place owning block " + blockId);
            }
            checked++;
        }
        check(errors.isEmpty(), "default factory runtime inventory errors: " + errors);
        check(checked == 619, "all619 literal default block anchors inspected");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "explicitLootRandomStream")
    public static void explicitLootRandomSourceKeepsSourceDoubleRollAndFollowingStream(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var tableId = id("test/falling_double_roll");
        replacement.put(new LootDataId<>(LootDataType.TABLE, tableId), consumptionOverride("""
                {"type":"minecraft:block","random_sequence":"hbm_ntm_rebirth:test/table_sequence",
                 "pools":[{"rolls":1,"entries":[{"type":"minecraft:empty","weight":1},{"type":"minecraft:empty","weight":9}]},
                          {"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:ingot_phosphorus","weight":1},
                                               {"type":"minecraft:item","name":"hbm_ntm_rebirth:powder_fire","weight":9}]}]}
                """));
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                .withParameter(LootContextParams.BLOCK_STATE, ModBlocks.legacyBlock("ore_nether_fire").get().defaultBlockState())
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY).create(LootContextParamSets.BLOCK);
        int phosphorus = 0, fire = 0;
        try {
            field.set(manager, Collections.unmodifiableMap(replacement));
            for (long seed = 0; seed < 256; seed++) {
                var expected = net.minecraft.util.RandomSource.create(seed);
                var actual = net.minecraft.util.RandomSource.create(seed);
                expected.nextInt(10); boolean firstItem = expected.nextInt(10) == 0;
                var stacks = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, actual);
                var item = ModItems.legacyItem(firstItem ? "ingot_phosphorus" : "powder_fire").get();
                check(total(stacks) == 1 && countItem(stacks, item) == 1,
                        "live JSON preserves discarded source guard roll before actual output for seed " + seed);
                check(actual.nextLong() == expected.nextLong(), "caller stream continues after exactly two source draws for seed " + seed);
                if (firstItem) phosphorus++; else fire++;
            }
            check(phosphorus > 0 && fire > 0, "source sequence matrix exercises both outcomes");
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "explicitLootLiveTables")
    public static void explicitLootRandomSourceHonorsLiveEmptyReplacementAndSplitStacks(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = consumptionLootField(); var previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var tableId = id("test/explicit_random_live"); var key = new LootDataId<>(LootDataType.TABLE, tableId);
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                .create(LootContextParamSets.CHEST);
        try {
            for (int mode = 0; mode < 3; mode++) {
                if (mode == 0) replacement.put(key, LootTable.EMPTY);
                else if (mode == 1) replacement.put(key, consumptionOverride("""
                        {"type":"minecraft:chest","pools":[
                         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond",
                          "functions":[{"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},
                                       {"function":"minecraft:set_nbt","tag":"{hbmProbe:23}"}]}]},
                         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald",
                          "functions":[{"function":"minecraft:set_count","count":3}]}]}]}
                        """));
                else replacement.remove(key);
                field.set(manager, Collections.unmodifiableMap(new HashMap<>(replacement)));
                var actual = net.minecraft.util.RandomSource.create(917);
                var stacks = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params, actual);
                if (mode == 1) {
                    check(stacks.size() == 3 && countItem(stacks, Items.DIAMOND) == 65 && countItem(stacks, Items.EMERALD) == 3,
                            "live replacement preserves all pools and native 65-item splitting");
                    check(stacks.stream().allMatch(stack -> stack.getCount() <= stack.getMaxStackSize())
                                    && stacks.stream().filter(stack -> stack.is(Items.DIAMOND))
                                            .allMatch(stack -> stack.getTag() != null && stack.getTag().getInt("hbmProbe") == 23),
                            "native split stacks keep table NBT without changing rules in Java");
                    var originalApi = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, tableId, params);
                    check(countItem(originalApi, Items.DIAMOND) == 65 && countItem(originalApi, Items.EMERALD) == 3,
                            "original no-backup API still evaluates its live replacement");
                } else check(stacks.isEmpty(), "empty/missing live table returns no fallback items");
                check(actual.nextLong() == net.minecraft.util.RandomSource.create(917).nextLong(),
                        "constant/empty/missing tables leave caller random stream untouched");
            }
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingDropOreIdentity")
    public static void fallingTimeoutOreUsesOneSourceMineral(GameTestHelper helper) throws Exception {
        var drops = actualFallingTimeoutStacks(helper, ModBlocks.legacyBlock("ore_sulfur").get().defaultBlockState());
        var sulfur = ModItems.legacyItem("sulfur").get();
        check(total(drops) == 1 && countItem(drops, sulfur) == 1,
                "source getItemDropped returns exactly one sulfur rather than the carried ore or ordinary break count: " + drops);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingDropNullIdentity")
    public static void fallingTimeoutSourceNullCrateProducesNoItem(GameTestHelper helper) throws Exception {
        var block = ModBlocks.legacyBlock("crate_iron").get();
        check(block.asItem() != Items.AIR, "storage-crate control has a valid modern item");
        var drops = actualFallingTimeoutStacks(helper, block.defaultBlockState());
        check(drops.isEmpty(), "source BlockStorageCrate getItemDropped=null suppresses all falling items: " + drops);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingDropConveyorIdentity")
    public static void fallingTimeoutConveyorReturnsSourceWand(GameTestHelper helper) throws Exception {
        var drops = actualFallingTimeoutStacks(helper, ModBlocks.legacyBlock("conveyor").get().defaultBlockState());
        check(total(drops) == 1 && countItem(drops, ModItems.CONVEYOR_WAND.get()) == 1,
                "source BlockConveyor getItemDropped returns one conveyor wand: " + drops);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingDropScaffoldState")
    public static void fallingTimeoutScaffoldKeepsSourceColor(GameTestHelper helper) throws Exception {
        var block = ModBlocks.STEEL_SCAFFOLD.get();
        var state = block.defaultBlockState().setValue(com.hbm.ntm.block.SteelScaffoldBlock.VARIANT, 3);
        var drops = actualFallingTimeoutStacks(helper, state);
        check(total(drops) == 1 && countItem(drops, block.asItem()) == 1
                        && drops.get(0).getTag() != null && drops.get(0).getTag().getInt("hbmLegacyVariant") == 3,
                "source damageDropped keeps scaffold color on actual timeout: " + drops);
        helper.succeed();
    }

    private static List<ItemStack> actualFallingTimeoutStacks(GameTestHelper helper, BlockState carried) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 10, 3));
        pos = pos.atY(Math.max(level.getMinBuildHeight() + 4, Math.min(level.getMaxBuildHeight() - 4, pos.getY())));
        var space = new AABB(pos).inflate(1.0);
        var before = level.getEntitiesOfClass(ItemEntity.class, space).stream()
                .map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        var saved = new LinkedHashMap<BlockPos, BlockState>();
        for (int dy = -1; dy <= 1; dy++) {
            var cell = pos.above(dy); saved.put(cell, level.getBlockState(cell));
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        }
        var entity = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.create(level, pos, carried);
        try {
            var age = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.class.getDeclaredField("fallingTicks");
            age.setAccessible(true); age.setInt(entity, 600);
            entity.tick();
            check(entity.isRemoved(), "real falling tick must execute timeout and discard");
            return level.getEntitiesOfClass(ItemEntity.class, space).stream()
                    .filter(item -> !before.contains(item.getUUID())).map(item -> item.getItem().copy()).toList();
        } finally {
            entity.discard();
            level.getEntitiesOfClass(ItemEntity.class, space).stream()
                    .filter(item -> !before.contains(item.getUUID())).forEach(net.minecraft.world.entity.Entity::discard);
            saved.forEach((cell, state) -> level.setBlock(cell, state, Block.UPDATE_NONE));
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingSavedAirMaterial")
    public static void fallingSavedSourceAirMarkersNormalizeToSandBeforeTickWithoutLosingFlags(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (Block block : List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR,
                ModBlocks.SPOTLIGHT_BEAM.get(), ModBlocks.FLOODLIGHT_BEAM.get(), Blocks.STONE,
                ModBlocks.LAMP_TRITIUM_GREEN_OFF.get(), ModBlocks.REINFORCED_LAMP_OFF.get())) {
            var carrier = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.createNoDrop(level, pos, block.defaultBlockState());
            var restored = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(level);
            try {
                var saved = carrier.saveWithoutId(new CompoundTag());
                saved.putByte("Time", (byte) 231); saved.putBoolean("HurtEntities", true);
                saved.putFloat("FallHurtAmount", 3.25F); saved.putInt("FallHurtMax", 17);
                boolean sourceAir = block.defaultBlockState().isAir() || block instanceof com.hbm.ntm.block.LegacyBeamBaseBlock;
                for (boolean compoundState : new boolean[]{true, false}) {
                    var input = saved.copy();
                    if (!compoundState) input.remove("BlockState");
                    restored.load(input);
                    check(restored.blockState().is(sourceAir ? Blocks.SAND : block),
                            "source Material.air restoration normalizes immediately for both modern carriers: " + block);
                    var again = restored.saveWithoutId(new CompoundTag());
                    check((again.getByte("Time") & 255) == 231 && !again.getBoolean("DropItem")
                                    && again.getBoolean("HurtEntities") && again.getFloat("FallHurtAmount") == 3.25F
                                    && again.getInt("FallHurtMax") == 17,
                            "air normalization preserves saved age, no-drop and damage flags without advancing tick");
                }
            } finally { carrier.discard(); restored.discard(); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingFireDisplay")
    public static void legacyFallingFireDisplayFlagMatchesSourceWithoutChangingBurnState(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var legacyFalling = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.createNoDrop(level, pos, Blocks.STONE.defaultBlockState());
        var nativeFalling = new net.minecraft.world.entity.item.FallingBlockEntity(EntityType.FALLING_BLOCK, level);
        var ordinary = EntityType.PIG.create(level);
        try {
            for (int fireTicks : new int[]{0, 200}) {
                legacyFalling.setRemainingFireTicks(fireTicks); nativeFalling.setRemainingFireTicks(fireTicks);
                ordinary.setRemainingFireTicks(fireTicks);
                check(ordinary.displayFireAnimation() == (fireTicks > 0), "ordinary entity control exercises actual fire-state predicate");
                check(!nativeFalling.displayFireAnimation() && !legacyFalling.displayFireAnimation(),
                        "old canRenderOnFire=false maps to native falling display flag in both burn states");
                check(legacyFalling.getRemainingFireTicks() == fireTicks && legacyFalling.isOnFire() == (fireTicks > 0),
                        "display-only flag must not grant fire immunity or modify burn timer");
            }
        } finally { legacyFalling.discard(); nativeFalling.discard(); ordinary.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingWalkingEmission")
    public static void legacyFallingMovementSkipsWalkingEmissionLikeNativeFallingBlocks(GameTestHelper helper) {
        var level = helper.getLevel(); var first = helper.absolutePos(new BlockPos(2, 4, 3));
        var saved = new LinkedHashMap<BlockPos, BlockState>();
        for (int x = 0; x < 7; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 2; y++) {
            var pos = first.offset(x, y, z); saved.put(pos, level.getBlockState(pos));
            level.setBlock(pos, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        }
        var nativeFalling = new net.minecraft.world.entity.item.FallingBlockEntity(EntityType.FALLING_BLOCK, level);
        var legacyFalling = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.createNoDrop(level, first, Blocks.STONE.defaultBlockState());
        try {
            for (var entity : List.<net.minecraft.world.entity.Entity>of(nativeFalling, legacyFalling)) {
                entity.setPos(first.getX() + .5, first.getY(), first.getZ() + .5);
                entity.setOnGround(true); entity.walkDist = 0; entity.moveDist = 0; entity.flyDist = 0;
                for (int step = 0; step < 3; step++) entity.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(1.25, -.1, 0));
                check(entity.getX() > first.getX() + 3 && entity.onGround(), "actual falling entity movement traverses supported stone without bypassing collisions");
                check(entity.walkDist == 0 && entity.moveDist == 0 && entity.flyDist == 0,
                        "source canTriggerWalking=false skips native step/emission distance accounting: " + entity.getClass().getSimpleName());
            }
        } finally {
            nativeFalling.discard(); legacyFalling.discard();
            saved.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_NONE));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "basaltOrePickState")
    public static void basaltOrePickSaveAndActualPlacementKeepAllFiveSourceVariants(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.ORE_BASALT.get();
        var item = (com.hbm.ntm.item.LegacyStateBlockItem) block.asItem();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "BasaltPickState"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        try {
            for (int variant = 0; variant < 5; variant++) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyBasaltOreBlock.VARIANT, variant);
                var picked = block.getCloneItemStack(level, pos, state);
                check(picked.is(item) && item.getVariant(picked) == variant,
                        "source basalt pick returns its block item and original variant, not mined mineral: " + variant);
                var stack = ItemStack.of(picked.save(new CompoundTag()));
                check(ItemStack.matches(picked, stack), "basalt picked variant survives item NBT roundtrip");
                level.removeBlock(pos, false); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false));
                check(item.place(context).consumesAction() && level.getBlockState(pos) == state, "saved basalt pick places exact source variant");
            }
        } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); player.getInventory().clearContent(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "redCableBoxPickState")
    public static void redCableBoxPickSavePlaceAndLootKeepAllSourceSizes(GameTestHelper helper) {
        checkVariantPickSavePlaceLoot(helper, ModBlocks.RED_CABLE_BOX.get(), com.hbm.ntm.block.RedCableBoxBlock.SIZE, 5);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cabinetPickState")
    public static void filingCabinetPickSavePlaceAndLootKeepBothSourceSkins(GameTestHelper helper) {
        checkVariantPickSavePlaceLoot(helper, ModBlocks.FILING_CABINET.get(), com.hbm.ntm.block.LegacyFileCabinetBlock.VARIANT, 2);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileDevicePickState")
    public static void mk2PileDevicePickSavePlaceAndLootKeepEverySourceKind(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.PILE_DEVICE.get();
        var item = (com.hbm.ntm.item.Mk2PileDeviceBlockItem) block.asItem();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "PilePickKind"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        try {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                var kind = state.getValue(com.hbm.ntm.block.Mk2PileDeviceBlock.KIND);
                var picked = block.getCloneItemStack(level, pos, state);
                check(picked.is(item) && com.hbm.ntm.item.Mk2PileDeviceBlockItem.kind(picked) == kind,
                        "source pile pick preserves kind independently of facing: " + state);
                check(picked.getTag() == null ? kind == com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.LOADER
                                : picked.getTag().getAllKeys().equals(Set.of(com.hbm.ntm.item.Mk2PileDeviceBlockItem.TAG_KIND)),
                        "pile pick carries only kind, no machine inventory or facing");
                var stack = ItemStack.of(picked.save(new CompoundTag()));
                level.removeBlock(pos, false); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false));
                check(item.place(context).consumesAction() && level.getBlockState(pos).is(block)
                                && level.getBlockState(pos).getValue(com.hbm.ntm.block.Mk2PileDeviceBlock.KIND) == kind,
                        "actual saved pile item places original kind");
                var drops = Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos));
                check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1
                                && com.hbm.ntm.item.Mk2PileDeviceBlockItem.kind(drops.get(0)) == kind,
                        "existing pile loot preserves kind without duplicating payload");
            }
        } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); player.getInventory().clearContent(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crashedBombPickState")
    public static void crashedBombPickSavePlaceKeepsSourceTypesWithoutOrdinaryLoot(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.CRASHED_BOMB.get();
        var item = (com.hbm.ntm.item.CrashedBombBlockItem) block.asItem();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "CrashedPickType"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        try {
            for (var type : com.hbm.ntm.block.CrashedBombType.values()) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.CrashedBombBlock.TYPE, type);
                var picked = block.getCloneItemStack(level, pos, state);
                check(picked.is(item) && com.hbm.ntm.item.CrashedBombBlockItem.getType(picked) == type,
                        "source crashed bomb pick preserves exact type " + type);
                var stack = ItemStack.of(picked.save(new CompoundTag()));
                level.removeBlock(pos, false); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false));
                check(item.place(context).consumesAction() && level.getBlockState(pos) == state, "saved crashed bomb item places original type");
                check(state.getDestroySpeed(level, pos) == -1 && Block.getDrops(state, level, pos, level.getBlockEntity(pos)).isEmpty(),
                        "recorded unbreakable/no ordinary loot boundary remains independent of pick");
            }
        } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); player.getInventory().clearContent(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "statefulBlockReload")
    public static void statefulBlockOrdinaryDropsHonorLiveEmptyAndMultiplePoolOverrides(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var blocks = List.of(ModBlocks.RAD_ABSORBER.get(), ModBlocks.WATZ_END.get(), ModBlocks.DECO_CRT.get(),
                ModBlocks.DECO_TOASTER.get(), ModBlocks.SELLAFIELD.get());
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true); Object previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        try {
            for (Block block : blocks) replacements.put(new LootDataId<>(LootDataType.TABLE, block.getLootTable()), LootTable.EMPTY);
            field.set(manager, Collections.unmodifiableMap(replacements));
            for (Block block : blocks) for (var state : block.getStateDefinition().getPossibleStates())
                check(Block.getDrops(state, level, pos, null).isEmpty(), "empty override suppresses every state without Java fallback " + state);
            for (Block block : blocks) replacements.put(new LootDataId<>(LootDataType.TABLE, block.getLootTable()), multi);
            for (Block block : blocks) for (var state : block.getStateDefinition().getPossibleStates()) {
                var drops = Block.getDrops(state, level, pos, null);
                check(total(drops) == 2 && countItem(drops, Items.EMERALD) == 1 && countItem(drops, Items.DIAMOND) == 1,
                        "replacement pools resolve immediately for every source state " + state);
            }
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crtPickState")
    public static void crtPickSavePlaceAndLootKeepAllFourSourceVariants(GameTestHelper helper) {
        checkVariantPickSavePlaceLoot(helper, ModBlocks.DECO_CRT.get(), com.hbm.ntm.block.DecoCrtBlock.VARIANT, 4);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "toasterPickState")
    public static void toasterPickSavePlaceAndLootKeepAllThreeSourceVariants(GameTestHelper helper) {
        checkVariantPickSavePlaceLoot(helper, ModBlocks.DECO_TOASTER.get(), com.hbm.ntm.block.DecoToasterBlock.VARIANT, 3);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sellafieldPickState")
    public static void sellafieldPickSavePlaceAndLootKeepAllSixSourceLevels(GameTestHelper helper) {
        checkVariantPickSavePlaceLoot(helper, ModBlocks.SELLAFIELD.get(), com.hbm.ntm.block.LegacySellafieldBlock.LEVEL, 6);
        helper.succeed();
    }

    private static void checkVariantPickSavePlaceLoot(GameTestHelper helper, Block block,
            net.minecraft.world.level.block.state.properties.IntegerProperty property, int variants) {
        var level = helper.getLevel(); var item = (com.hbm.ntm.item.LegacyStateBlockItem) block.asItem();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "SourcePickState"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3)); player.setYRot(0);
        try {
            for (int variant = 0; variant < variants; variant++) {
                var state = block.defaultBlockState().setValue(property, variant);
                var picked = block.getCloneItemStack(level, pos, state);
                check(picked.is(item) && item.getVariant(picked) == variant, "source pick retains variant " + variant + " of " + block);
                var stack = ItemStack.of(picked.save(new CompoundTag()));
                check(ItemStack.matches(picked, stack), "source item NBT survives save/read");
                level.removeBlock(pos, false); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false));
                check(item.place(context).consumesAction() && level.getBlockState(pos).is(block)
                                && level.getBlockState(pos).getValue(property) == variant,
                        "actual saved item places same source variant");
                var drops = Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos));
                check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1 && item.getVariant(drops.get(0)) == variant,
                        "ordinary loot retains source variant without duplicate inventory drops");
            }
        } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); player.getInventory().clearContent(); player.discard(); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "absorberItemState")
    public static void absorberPickSavePlaceAndLootPreserveEverySourceTier(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.RAD_ABSORBER.get();
        var item = (com.hbm.ntm.item.LegacyStateBlockItem) block.asItem();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "AbsorberTier"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        try {
            for (int tier = 0; tier < 4; tier++) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyRadAbsorberBlock.TIER, tier);
                var picked = block.getCloneItemStack(level, pos, state);
                check(picked.is(item) && item.getVariant(picked) == tier, "source pick retains absorber tier " + tier);
                var saved = picked.save(new CompoundTag()); var restored = ItemStack.of(saved);
                check(ItemStack.matches(picked, restored), "absorber item save/load preserves tier NBT");
                level.removeBlock(pos, false); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, restored);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        restored, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false));
                check(item.place(context).consumesAction() && level.getBlockState(pos) == state,
                        "actual saved absorber item places original source tier");
                var drops = Block.getDrops(state, level, pos, null);
                check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1 && item.getVariant(drops.get(0)) == tier,
                        "ordinary absorber loot retains picked source tier");
            }
        } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); player.getInventory().clearContent(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzEndItemState")
    public static void watzEndCreativePickSavePlaceAndLootKeepSourceRivetedState(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.WATZ_END.get();
        check(block.asItem() instanceof com.hbm.ntm.item.LegacyStateBlockItem, "registered Watz end item retains both source metadata variants");
        var item = (com.hbm.ntm.item.LegacyStateBlockItem) block.asItem();
        var creative = new ArrayList<ItemStack>(); item.addCreativeStacks((stack, visibility) -> creative.add(stack.copy()));
        check(creative.size() == 2, "Watz end creative output exposes exactly normal and riveted");
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "WatzEndState"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        try {
            for (int variant = 0; variant < 2; variant++) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.WatzEndBlock.RIVETED, variant == 1);
                var picked = block.getCloneItemStack(level, pos, state);
                check(picked.is(item) && item.getVariant(picked) == variant && item.getVariant(creative.get(variant)) == variant,
                        "Watz pick and creative preserve same source variant");
                var stack = ItemStack.of(picked.save(new CompoundTag()));
                level.removeBlock(pos, false); level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        stack, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5, 0), Direction.UP, pos.below(), false));
                check(item.place(context).consumesAction() && level.getBlockState(pos) == state, "Watz saved item places original riveted state");
                var drops = Block.getDrops(state, level, pos, null);
                check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1 && item.getVariant(drops.get(0)) == variant,
                        "Watz ordinary loot preserves state and does not refund conversion materials");
            }
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_NONE);
            var bolts = new ItemStack(ModItems.legacyItem("bolt_dura_steel").get(), 5);
            player.getInventory().clearContent(); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, bolts);
            var end = (com.hbm.ntm.block.WatzEndBlock) block;
            check(end.onToolUse(level, player, pos, Direction.UP, Vec3.atCenterOf(pos),
                            com.hbm.ntm.api.block.Toolable.ToolType.BOLT)
                            && bolts.getCount() == 1 && level.getBlockState(pos).getValue(com.hbm.ntm.block.WatzEndBlock.RIVETED),
                    "real source bolt conversion consumes exactly four and produces riveted state");
            var converted = block.getCloneItemStack(level, pos, level.getBlockState(pos));
            check(item.getVariant(converted) == 1 && !end.onToolUse(level, player, pos, Direction.UP, Vec3.atCenterOf(pos),
                            com.hbm.ntm.api.block.Toolable.ToolType.BOLT) && bolts.getCount() == 1,
                    "converted riveted pick remains riveted and repeated conversion consumes no extra bolts");
        } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); player.getInventory().clearContent(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steelScaffoldReload")
    public static void scaffoldDropsResolveLiveEmptyAndReplacementTables(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var block = ModBlocks.STEEL_SCAFFOLD.get();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true); Object previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        var key = new LootDataId<>(LootDataType.TABLE, block.getLootTable());
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        try {
            replacements.put(key, LootTable.EMPTY); field.set(manager, Collections.unmodifiableMap(replacements));
            for (var state : block.getStateDefinition().getPossibleStates())
                check(Block.getDrops(state, level, pos, null).isEmpty(), "scaffold empty override has no Java default fallback");
            replacements.put(key, LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD)))
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build());
            var drops = Block.getDrops(block.defaultBlockState(), level, pos, null);
            check(total(drops) == 2 && countItem(drops, Items.EMERALD) == 1 && countItem(drops, Items.DIAMOND) == 1,
                    "scaffold immediately evaluates replacement pools without caching or restoring self drop");
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steelScaffoldPlacement")
    public static void scaffoldActualPlacementKeepsFourColorsAndBothHorizontalOrientations(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.STEEL_SCAFFOLD.get();
        var variant = block.getStateDefinition().getProperty("variant");
        check(variant instanceof net.minecraft.world.level.block.state.properties.IntegerProperty,
                "source scaffold exposes all four colors instead of silently discarding item metadata");
        var colors = (net.minecraft.world.level.block.state.properties.IntegerProperty) variant;
        var crosswise = block.getStateDefinition().getProperty("crosswise");
        check(crosswise instanceof net.minecraft.world.level.block.state.properties.BooleanProperty,
                "source N/S and E/W side placements have distinct horizontal orientations");
        var horizontal = (net.minecraft.world.level.block.state.properties.BooleanProperty) crosswise;
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "ScaffoldPlacement"));
        player.setPos(Vec3.atCenterOf(pos).add(3, 0, 3));
        try {
            for (int color = 0; color < 4; color++) for (Direction face : Direction.values()) for (int yaw = 0; yaw < 4; yaw++) {
                level.removeBlock(pos, false);
                var support = pos.relative(face.getOpposite()); level.setBlock(support, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                var stack = new ItemStack(block, 2); stack.getOrCreateTag().putInt("hbmLegacyVariant", color);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack); player.setYRot(yaw * 90);
                var hit = new BlockHitResult(Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5)), face, support, false);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit);
                check(((BlockItem) stack.getItem()).place(context).consumesAction(), "actual scaffold BlockItem places successfully");
                var state = level.getBlockState(pos);
                var axis = face.getAxis().isVertical() ? (yaw % 2 == 0 ? Direction.Axis.Z : Direction.Axis.X) : Direction.Axis.Y;
                check(state.is(block) && state.getValue(colors) == color
                                && state.getValue(com.hbm.ntm.block.SteelScaffoldBlock.AXIS) == axis
                                && state.getValue(horizontal) == (face.getAxis() == Direction.Axis.Z)
                                && stack.getCount() == 1,
                        "source face/yaw/color survives actual placement: " + face + "/" + yaw + "/" + color);
                var expected = axis == Direction.Axis.X ? new AABB(.125, 0, 0, .875, 1, 1)
                        : axis == Direction.Axis.Y ? new AABB(0, .125, 0, 1, .875, 1) : new AABB(0, 0, .125, 1, 1, .875);
                check(state.getShape(level, pos).bounds().equals(expected) && state.getCollisionShape(level, pos).bounds().equals(expected),
                        "source selection and collision keep their axis-local bounds");
                var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), net.minecraft.nbt.NbtUtils.writeBlockState(state));
                check(restored == state, "all scaffold states survive modern NBT roundtrip");
                level.removeBlock(pos, false); level.removeBlock(support, false);
            }
            for (Direction.Axis axis : Direction.Axis.values()) {
                var data = new CompoundTag(); data.putString("Name", HbmNtm.MOD_ID + ":steel_scaffold");
                var properties = new CompoundTag(); properties.putString("axis", axis.getName()); data.put("Properties", properties);
                var restored = net.minecraft.nbt.NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), data);
                check(restored.getValue(com.hbm.ntm.block.SteelScaffoldBlock.AXIS) == axis && restored.getValue(colors) == 0
                                && !restored.getValue(horizontal), "existing axis-only modern saves retain their axis with neutral defaults");
            }
        } finally {
            level.removeBlock(pos, false); for (Direction face : Direction.values()) level.removeBlock(pos.relative(face), false);
            player.getInventory().clearContent(); player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steelScaffoldDrops")
    public static void scaffoldCreativeCloneAndActualLootKeepColorWithoutPlacementBits(GameTestHelper helper) {
        var level = helper.getLevel(); var block = ModBlocks.STEEL_SCAFFOLD.get();
        check(block.asItem() instanceof com.hbm.ntm.item.LegacyStateBlockItem, "registered scaffold item must carry four source colors");
        var item = (com.hbm.ntm.item.LegacyStateBlockItem) block.asItem();
        check(item.getVariants() == 4, "creative variants cover exactly the source colors");
        var creative = new ArrayList<ItemStack>();
        item.addCreativeStacks((stack, visibility) -> creative.add(stack.copy()));
        check(creative.size() == 4, "shared creative output contains four distinct scaffold stacks");
        var colors = (net.minecraft.world.level.block.state.properties.IntegerProperty) block.getStateDefinition().getProperty("variant");
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (int color = 0; color < 4; color++) {
            check(item.getVariant(creative.get(color)) == color, "creative order matches old metadata");
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (state.getValue(colors) != color) continue;
                var clone = block.getCloneItemStack(level, pos, state);
                check(clone.is(item) && item.getVariant(clone) == color, "pick block preserves color without direction bits");
                var drops = Block.getDrops(state, level, pos, null);
                check(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1
                                && item.getVariant(drops.get(0)) == color, "published ordinary loot preserves source color for every state");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingSpotlightIdentity")
    public static void fallingRejectsEverySourceSpotlightAndAirMarkerBeforeAdvancingTick(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        pos = new BlockPos(pos.getX(), level.getMaxBuildHeight() + 8, pos.getZ());
        var excluded = new ArrayList<Block>(); excluded.add(Blocks.AIR);
        for (String name : List.of("spotlight_incandescent", "spotlight_incandescent_off", "spotlight_fluoro",
                "spotlight_fluoro_off", "spotlight_halogen", "spotlight_halogen_off",
                "lamp_tritium_green_off", "lamp_tritium_green_on", "lamp_tritium_blue_off", "lamp_tritium_blue_on")) {
            excluded.add(ModBlocks.legacyBlock(name).get());
        }
        excluded.add(ModBlocks.SPOTLIGHT_BEAM.get()); excluded.add(ModBlocks.FLOODLIGHT_BEAM.get());
        for (Block block : excluded) {
            var entity = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.createNoDrop(level, pos, block.defaultBlockState());
            var data = entity.saveWithoutId(new CompoundTag()); data.putByte("Time", (byte) 2); entity.load(data);
            // load intentionally normalizes saved AIR to sand; exercise the public live-state guard after loading Time.
            entity.setBlockState(block.defaultBlockState());
            var before = entity.position(); var motion = new Vec3(.25, .5, .75); entity.setDeltaMovement(motion);
            try {
                entity.tick();
                check(entity.isRemoved() && entity.saveWithoutId(new CompoundTag()).getByte("Time") == 2
                                && entity.position().equals(before) && entity.getDeltaMovement().equals(motion),
                        "source air/ISpotlight carrier must discard before time, gravity or movement: " + block);
            } finally { entity.discard(); }
        }
        for (Block block : List.of(Blocks.STONE, ModBlocks.REINFORCED_LAMP_OFF.get(), ModBlocks.REINFORCED_LAMP_ON.get(),
                ModBlocks.legacyBlock("floodlight").get())) {
            var entity = com.hbm.ntm.entity.item.LegacyFallingBlockEntity.createNoDrop(level, pos, block.defaultBlockState());
            var data = entity.saveWithoutId(new CompoundTag()); data.putByte("Time", (byte) 2); entity.load(data);
            var before = entity.position();
            try {
                entity.tick();
                check(!entity.isRemoved() && entity.saveWithoutId(new CompoundTag()).getByte("Time") == 3
                                && entity.getY() < before.y,
                        "ordinary blocks, reinforced lamps and independent floodlight are not ISpotlight: " + block);
            } finally { entity.discard(); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tritiumBeamBackPropagation")
    public static void actualBeamNeighborCallbackFindsTritiumEmittersAndRestoresSourceLength(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        var source = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 20, anchor.getZ());
        var saved = new LinkedHashMap<BlockPos, BlockState>();
        for (int i = 0; i <= 9; i++) {
            var pos = source.east(i); saved.put(pos, level.getBlockState(pos));
            check(level.getBlockState(pos).isAir(), "beam callback fixture has clear air at current dimension height");
        }
        try {
            for (Block lamp : List.of(ModBlocks.LAMP_TRITIUM_GREEN_OFF.get(), ModBlocks.LAMP_TRITIUM_BLUE_OFF.get())) {
                level.setBlock(source, lamp.defaultBlockState(), Block.UPDATE_NONE);
                var first = source.east();
                level.setBlock(first, ModBlocks.SPOTLIGHT_BEAM.get().defaultBlockState(), Block.UPDATE_NONE);
                ((SpotlightBeamBlockEntity) level.getBlockEntity(first)).setDirection(Direction.EAST, true);
                level.setBlock(source.east(4), ModBlocks.SPOTLIGHT_BEAM.get().defaultBlockState(), Block.UPDATE_NONE);
                ((SpotlightBeamBlockEntity) level.getBlockEntity(source.east(4))).setDirection(Direction.SOUTH, true);
                var firstState = level.getBlockState(first);
                firstState.getBlock().neighborChanged(firstState, level, first, Blocks.STONE, first.above(), false);
                // Source getBeamLength() is 8; propagateBeam decrements before visiting, so exactly seven markers.
                for (int i = 1; i < 8; i++) {
                    check(level.getBlockState(source.east(i)).is(ModBlocks.SPOTLIGHT_BEAM.get())
                                    && level.getBlockEntity(source.east(i)) instanceof SpotlightBeamBlockEntity beam
                                    && new HashSet<>(beam.directions()).equals(i == 4
                                            ? Set.of(Direction.SOUTH, Direction.EAST) : Set.of(Direction.EAST)),
                            "real marker callback repropagates source tritium length and mask: " + lamp + " offset=" + i);
                }
                check(level.getBlockState(source.east(8)).isAir(), "length eight must not create an eighth marker");
                for (int i = 9; i >= 0; i--) level.removeBlock(source.east(i), false);
            }
            level.setBlock(source, ModBlocks.LAMP_TRITIUM_GREEN_OFF.get().defaultBlockState(), Block.UPDATE_NONE);
            level.setBlock(source.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            level.setBlock(source.east(2), ModBlocks.SPOTLIGHT_BEAM.get().defaultBlockState(), Block.UPDATE_NONE);
            ((SpotlightBeamBlockEntity) level.getBlockEntity(source.east(2))).setDirection(Direction.EAST, true);
            var blocked = level.getBlockState(source.east(2));
            blocked.getBlock().neighborChanged(blocked, level, source.east(2), Blocks.STONE, source.east(2).above(), false);
            check(level.getBlockState(source.east()).is(Blocks.STONE) && level.getBlockState(source.east(3)).isAir(),
                    "backward scan must stop at solid block even when a real tritium emitter exists behind it");
            for (int i = 9; i >= 0; i--) level.removeBlock(source.east(i), false);
            for (Block nonEmitter : List.of(ModBlocks.REINFORCED_LAMP_OFF.get(), Blocks.STONE)) {
                level.setBlock(source, nonEmitter.defaultBlockState(), Block.UPDATE_NONE);
                level.setBlock(source.east(), ModBlocks.SPOTLIGHT_BEAM.get().defaultBlockState(), Block.UPDATE_NONE);
                ((SpotlightBeamBlockEntity) level.getBlockEntity(source.east())).setDirection(Direction.EAST, true);
                var state = level.getBlockState(source.east());
                state.getBlock().neighborChanged(state, level, source.east(), Blocks.STONE, source.east().above(), false);
                check(level.getBlockState(source.east(2)).isAir(), "non-emitter stops backward scan without extending beam");
                for (int i = 9; i >= 0; i--) level.removeBlock(source.east(i), false);
            }
        } finally {
            for (int i = 9; i >= 0; i--) level.removeBlock(source.east(i), false);
            saved.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_NONE));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "colorDyeIdentity")
    public static void dyeColorsRequireDyeTagsAndPreserveEverySourcePaletteColor(GameTestHelper helper) {
        var holder = Items.PAPER.builtInRegistryHolder();
        var originalTags = holder.tags().toList();
        var input = new ItemStack(Items.PAPER, 2);
        try {
            for (DyeColor dye : DyeColor.values()) {
                int expected = com.hbm.ntm.util.HbmColorUtil.NAME_TO_COLOR.get(dye.getName().replace("_", ""));
                var actualDye = new ItemStack(DyeItem.byColor(dye));
                check(com.hbm.ntm.util.ColorUtil.getColorFromDye(actualDye) == expected
                                && com.hbm.util.ColorUtil.getColorFromDye(actualDye) == expected,
                        "shipped native dye keeps source RGB for " + dye);
                holder.bindTags(List.of(TagKey.create(Registries.ITEM,
                        new ResourceLocation("forge", "dyes/" + dye.getName()))));
                check(com.hbm.ntm.util.ColorUtil.getColorFromDye(input) == expected
                                && com.hbm.util.ColorUtil.getColorFromDye(input) == expected,
                        "tag-only modded dye keeps source RGB for " + dye);
                check(input.getCount() == 2, "lookup never consumes the dye carrier");
            }
            for (String tag : List.of("forge:wool/red", "forge:storage_blocks/red", "forge:ingots/blue",
                    "test:red", "test:green", "test:any/dyes/red", "forge:dyes", "forge:dye")) {
                holder.bindTags(List.of(TagKey.create(Registries.ITEM, new ResourceLocation(tag))));
                check(com.hbm.ntm.util.ColorUtil.getColorFromDye(input) == 0
                                && com.hbm.util.ColorUtil.getColorFromDye(input) == 0,
                        "non-dye tag must not become a coloring item: " + tag);
            }
            check(com.hbm.ntm.util.ColorUtil.getColorFromDye(ItemStack.EMPTY) == 0
                            && com.hbm.util.ColorUtil.getColorFromDye(null) == 0,
                    "modern empty/null carrier remains unrecognized");
        } finally { holder.bindTags(originalTags); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "colorPaletteMutation")
    public static void legacyColorPaletteMutationReachesLookupAndRealPylonConsumption(GameTestHelper helper) throws Exception {
        var legacy = com.hbm.util.ColorUtil.nameToColor;
        var modern = com.hbm.ntm.util.ColorUtil.nameToColor;
        var originalLegacy = new HashMap<>(legacy); var originalModern = new HashMap<>(modern);
        ServerLevel level = helper.getLevel(); BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "DyePalette"));
        try {
            legacy.put("red", 0x123456);
            check(com.hbm.util.ColorUtil.getColorFromDye(new ItemStack(Items.RED_DYE)) == 0x123456,
                    "old package public palette mutation changes its own lookup");
            check(com.hbm.ntm.util.ColorUtil.getColorFromDye(new ItemStack(Items.RED_DYE)) == 0x123456,
                    "both facade consumers use the same live palette");
            var field = com.hbm.util.ColorUtil.class.getField("nameToColor");
            check(!java.lang.reflect.Modifier.isFinal(field.getModifiers()), "source public palette reference remains writable");
            var replacement = new HashMap<>(legacy); replacement.put("red", 0x654321);
            field.set(null, replacement);
            check(com.hbm.ntm.util.ColorUtil.nameToColor == replacement
                            && com.hbm.util.ColorUtil.nameToColor == replacement
                            && com.hbm.util.ColorUtil.getColorFromDye(new ItemStack(Items.RED_DYE)) == 0x654321,
                    "replacing old public palette updates every facade without hidden state");
            level.setBlock(pos, ModBlocks.RED_PYLON.get().defaultBlockState(), Block.UPDATE_ALL);
            var node = (com.hbm.ntm.energy.HbmLegacyWireNode) level.getBlockEntity(pos);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE, 2));
            level.getBlockState(pos).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            check(node.getWireConnections().color() == 0x654321
                            && player.getMainHandItem().getCount() == 1
                            && com.hbm.util.ColorUtil.nameToColor.get("red") == 0x654321,
                    "actual registered pylon uses live shared palette and consumes exactly one dye");
            check(com.hbm.ntm.util.HbmColorUtil.NAME_TO_COLOR.get("red") == 11743532,
                    "modern dedicated constant palette remains unchanged");
        } finally {
            com.hbm.ntm.util.ColorUtil.nameToColor = modern;
            legacy.clear(); legacy.putAll(originalLegacy); modern.clear(); modern.putAll(originalModern);
            level.removeBlock(pos, false); player.getInventory().clearContent(); player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "wireDyeConsumer")
    public static void registeredWireFamiliesRejectNonDyesAndConsumeOnlyChangedColors(GameTestHelper helper) {
        var holder = Items.PAPER.builtInRegistryHolder(); var originalTags = holder.tags().toList();
        ServerLevel level = helper.getLevel(); BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "WireDye"));
        try {
            holder.bindTags(List.of(TagKey.create(Registries.ITEM, new ResourceLocation("test", "wool/red"))));
            for (Block block : List.of(ModBlocks.RED_CONNECTOR.get(), ModBlocks.RED_PYLON.get(),
                    ModBlocks.RED_PYLON_MEDIUM_WOOD.get(), ModBlocks.SUBSTATION.get())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var node = (com.hbm.ntm.energy.HbmLegacyWireNode) level.getBlockEntity(pos);
                check(node != null && node.getWireConnections().color() == 0, "fresh actual wire receiver");
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER, 2));
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                var result = level.getBlockState(pos).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                check(result == net.minecraft.world.InteractionResult.PASS && node.getWireConnections().color() == 0
                                && player.getMainHandItem().getCount() == 2,
                        "actual wire block must reject unrelated color tag without consuming: " + block);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE, 3));
                result = level.getBlockState(pos).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                check(result == net.minecraft.world.InteractionResult.CONSUME && node.getWireConnections().color() == 11743532
                                && player.getMainHandItem().getCount() == 2,
                        "actual wire block applies source dye RGB and consumes one");
                result = level.getBlockState(pos).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                check(result == net.minecraft.world.InteractionResult.PASS && player.getMainHandItem().getCount() == 2,
                        "same color does not consume another dye");
                level.removeBlock(pos, false);
            }
        } finally {
            holder.bindTags(originalTags); level.removeBlock(pos, false);
            player.getInventory().clearContent(); player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "weightedEntrySourceMutation")
    public static void weightedEntriesKeepMutableSourceFieldsLiveSelectionAndNamespaceCopyContracts(GameTestHelper helper) throws Exception {
        var generics = List.<com.hbm.ntm.util.HbmWeightedRandomGeneric<String>>of(
                new com.hbm.ntm.util.HbmWeightedRandomGeneric<>("original", 1),
                new com.hbm.ntm.util.WeightedRandomGeneric<>("original", 1),
                new com.hbm.util.WeightedRandomGeneric<>("original", 1));
        var random = new Random(17); var modernRandom = net.minecraft.util.RandomSource.create(17);
        for (var entry : generics) {
            check(!java.lang.reflect.Modifier.isFinal(entry.getClass().getField("itemWeight").getModifiers())
                            && !java.lang.reflect.Modifier.isFinal(entry.getClass().getField("item").getModifiers()),
                    "old-package generic source content and inherited weight stay writable without a hidden facade copy");
            entry.item = "replacement"; entry.itemWeight = 7;
            check(entry.get().equals("replacement") && entry.itemWeight() == 7, "get and weight interface read the same mutated fields");
            var other = new com.hbm.ntm.util.HbmWeightedRandomGeneric<>("other", 2);
            var pool = List.of(entry, other);
            check(com.hbm.ntm.util.HbmWeightedRandomUtil.totalWeight(pool) == 9, "total reads live changed weight");
            for (int roll = 0; roll < 9; roll++) check(com.hbm.ntm.util.HbmWeightedRandomUtil.getWeightedItem(pool, roll) == (roll < 7 ? entry : other), "exact updated interval boundary");
            entry.itemWeight = 0;
            for (int i = 0; i < 12; i++) check(com.hbm.ntm.util.HbmWeightedRandomUtil.getRandomItem(random, pool) == other
                    && com.hbm.ntm.util.HbmWeightedRandomUtil.getRandomItem(modernRandom, pool) == other, "both RNG entry points see zeroed weight immediately");
            entry.item = null; entry.itemWeight = 3; other.itemWeight = 0;
            check(com.hbm.ntm.util.HbmWeightedRandomUtil.getRandomItem(random, pool) == entry && entry.get() == null, "null source payload is a valid weighted entry");
        }
        var original = new ItemStack(Items.DIAMOND, 3); original.getOrCreateTag().putInt("sourceCopy", 7);
        var objects = List.<com.hbm.ntm.util.HbmWeightedRandomGeneric<Object>>of(
                new com.hbm.ntm.util.HbmWeightedRandomObject(original, 1),
                new com.hbm.ntm.util.WeightedRandomObject(original, 1),
                new com.hbm.util.WeightedRandomObject(original, 1));
        for (var entry : objects) {
            ItemStack copied = entry instanceof com.hbm.ntm.util.HbmWeightedRandomObject modern ? modern.asStack()
                    : ((com.hbm.ntm.util.WeightedRandomObject) entry).asStack();
            check(copied != original && ItemStack.matches(copied, original), "weighted stack access returns an independent exact NBT copy");
            copied.getOrCreateTag().putInt("sourceCopy", 99); copied.shrink(1);
            check(original.getCount() == 3 && original.getTag().getInt("sourceCopy") == 7, "copy cannot mutate source payload");
            entry.item = Items.EMERALD; entry.itemWeight = 11;
            if (entry instanceof com.hbm.ntm.util.HbmWeightedRandomObject modern) {
                check(modern.asItem() == Items.EMERALD && modern.asStack().isEmpty(), "modern-specific non-stack remains EMPTY");
            } else {
                var legacy = (com.hbm.ntm.util.WeightedRandomObject) entry;
                check(legacy.asItem() == Items.EMERALD && legacy.asStack() == null, "old-name non-stack remains null");
            }
            check(entry.itemWeight() == 11, "object weights retain live shared storage");
        }
        var first = new com.hbm.util.WeightedRandomObject(new ItemStack(Items.DIAMOND), 1);
        var second = new com.hbm.util.WeightedRandomObject(new ItemStack(Items.EMERALD), 1);
        first.itemWeight = 0; second.item = new ItemStack(Items.GOLD_INGOT, 2);
        var mob = EntityType.ZOMBIE.create(helper.getLevel());
        try {
            com.hbm.ntm.util.LegacyMobEquipmentFacade.assignItemsToEntity(mob, Map.of(0, List.of(first, second)), random);
            check(mob.getMainHandItem().is(Items.GOLD_INGOT) && mob.getMainHandItem().getCount() == 2,
                    "existing dynamic equipment consumer uses updated payload and zero-weight exclusion");
        } finally { mob.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tupleSourceHash")
    public static void tuplePairKeepsSourceHashAndSharedFacadeKeyInteroperability(GameTestHelper helper) {
        var pairs = List.of(new com.hbm.ntm.util.HbmTuple.Pair<String, Integer>(null, null),
                new com.hbm.ntm.util.Tuple.Pair<String, Integer>(null, null), new com.hbm.util.Tuple.Pair<String, Integer>(null, null));
        // Constants are the result of the legacy Pair's two prime iterations
        // from result=1, including signed Java int overflow.
        for (var pair : pairs) check(pair.hashCode() == -1518832199, "source empty Pair hash retains initial prime-squared term: " + pair.getClass());
        var modern = new com.hbm.ntm.util.HbmTuple.Pair<String, Integer>("a", 1);
        var intermediate = new com.hbm.ntm.util.Tuple.Pair<String, Integer>("a", 1);
        var legacy = new com.hbm.util.Tuple.Pair<String, Integer>("a", 1);
        check(modern.hashCode() == 1162678191 && intermediate.hashCode() == 1162678191 && legacy.hashCode() == 1162678191,
                "all source Pair entry points share exact source hash values");
        var map = new HashMap<com.hbm.ntm.util.HbmTuple.Pair<String, Integer>, String>(); map.put(modern, "one runtime map");
        check(modern.equals(legacy) && legacy.equals(modern) && intermediate.equals(legacy) && "one runtime map".equals(map.get(legacy)),
                "recorded modern facade key interoperability survives source hash correction");
        legacy.key = null; legacy.value = 13;
        check(legacy.hashCode() == -1518832186 && legacy.getKey() == null && legacy.getValue() == 13, "source public mutable fields remain observed by getters and hash");
        var negative = new com.hbm.util.Tuple.Pair<Integer, Integer>(Integer.MIN_VALUE, Integer.MAX_VALUE);
        check(negative.hashCode() == -1518832200, "source hash signed overflow preserved");
        var original = new com.hbm.util.Tuple.Quartet<String, String, String, String>("w", "x", "y", "z");
        var clone = original.clone(); original.mangle("changed", "x", "y", "z");
        check(clone.getClass() == original.getClass() && clone.getW().equals("w") && !original.equals(clone), "quartet facade clone and mangle remain independent");
        var first = new com.hbm.ntm.util.HbmTuple.Quintet<String, String, String, String, String>("v", "w", "x", "y", "z");
        var second = new com.hbm.util.Tuple.Quintet<String, String, String, String, String>("v", "w", "x", "y", "z");
        check(first.equals(second) && second.equals(first) && first.hashCode() == second.hashCode(),
                "preserve existing corrected quintet equivalence; do not reintroduce source v-versus-w error");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "creativeDeliveryRemainder")
    public static void sharedDeliveryPreservesCreativePartialAndDamagedRemaindersAtFallbackCoordinates(GameTestHelper helper) {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "DeliveryRemainder"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
        AABB region = player.getBoundingBox().inflate(12); var previous = itemIds(level, region);
        var fallback = player.position().add(2.125, .375, 1.625);
        try {
            for (boolean creative : new boolean[]{false, true}) for (boolean coordinateFallback : new boolean[]{false, true}) for (boolean damaged : new boolean[]{false, true}) {
                player.getInventory().clearContent(); fillMainInventory(player.getInventory()); player.getAbilities().instabuild = creative;
                var input = new ItemStack(damaged ? Items.DIAMOND_PICKAXE : Items.DIAMOND, damaged ? 1 : 65);
                if (damaged) input.setDamageValue(7);
                input.getOrCreateTag().putInt("remainderProbe", 8);
                if (!damaged) player.getInventory().setItem(5, input.copyWithCount(63));
                var original = input.copy();
                boolean accepted = coordinateFallback
                        ? com.hbm.ntm.util.HbmItemStackUtil.giveOrDrop(player, input, level, fallback.x, fallback.y, fallback.z)
                        : com.hbm.ntm.util.HbmItemStackUtil.giveOrDrop(player, input, false);
                var drops = newItemEntities(level, region, previous);
                check(!accepted && ItemStack.matches(input, original) && player.getAbilities().instabuild == creative,
                        "public delivery preserves caller stack, actual capacity result and ability state");
                check(drops.size() == 1 && drops.get(0).getItem().getCount() == (damaged ? 1 : 64)
                        && ItemStack.isSameItemSameTags(drops.get(0).getItem(), original), "unaccepted partial/damaged remainder drops exactly once with original NBT");
                check(damaged || player.getInventory().getItem(5).getCount() == 64, "one available merge slot accepts exactly one from 65");
                if (coordinateFallback) check(drops.get(0).position().equals(fallback), "explicit fallback retains exact supplied coordinates");
                drops.forEach(ItemEntity::discard);
            }
        } finally { player.getAbilities().instabuild = false; player.getInventory().clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingAnvilDirection")
    public static void legacyFallingAnvilDamageKeepsEverySourceOrientation(GameTestHelper helper) {
        var level = helper.getLevel();
        for (Direction facing : Direction.Plane.HORIZONTAL) for (Block stage : List.of(Blocks.ANVIL, Blocks.CHIPPED_ANVIL)) {
            var entity = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(level);
            entity.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
            entity.setBlockState(stage.defaultBlockState().setValue(AnvilBlock.FACING, facing)); entity.setCanHurtEntities(true);
            try {
                entity.causeFallDamage(100, 1, level.damageSources().fall()); // Source probability is > 1, so degradation is deterministic.
                Block expected = stage == Blocks.ANVIL ? Blocks.CHIPPED_ANVIL : Blocks.DAMAGED_ANVIL;
                check(entity.blockState().is(expected) && entity.blockState().getValue(AnvilBlock.FACING) == facing,
                        "source damage changes only anvil damage stage and preserves orientation: " + stage + " " + facing);
            } finally { entity.discard(); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingAnvilNativeLanding")
    public static void legacyFallingAnvilNativeLandingUsesPostFallDamageState(GameTestHelper helper) {
        var level = helper.getLevel(); var ground = helper.absolutePos(new BlockPos(3, 2, 3)); var landed = ground.above();
        var oldGround = level.getBlockState(ground); var oldLanded = level.getBlockState(landed);
        try {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                level.setBlock(ground, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                level.setBlock(landed, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                var entity = new com.hbm.ntm.entity.item.LegacyFallingBlockEntity(level);
                entity.setBlockState(Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, facing));
                entity.setCanHurtEntities(true); entity.setCanDrop(false);
                var saved = entity.saveWithoutId(new CompoundTag()); saved.putByte("Time", (byte) 2); entity.load(saved);
                entity.setPos(landed.getX() + .5, landed.getY() + .02, landed.getZ() + .5);
                entity.fallDistance = 100; entity.setDeltaMovement(0, -.2, 0);
                entity.tick();
                check(entity.isRemoved() && level.getBlockState(landed).is(Blocks.CHIPPED_ANVIL)
                                && level.getBlockState(landed).getValue(AnvilBlock.FACING) == facing,
                        "native move/fallOn damage must reach placed state in the same tick at current world height: " + facing
                                + " actual=" + level.getBlockState(landed));
                entity.discard();
            }
        } finally { level.setBlock(landed, oldLanded, Block.UPDATE_NONE); level.setBlock(ground, oldGround, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metalSyringeNativeCreative")
    public static void metalSyringeNativeCreativePreservesReloadedOutputCountsAndSourceReturn(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "MetalCreative"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
        AABB region = player.getBoundingBox().inflate(12); var previousItems = itemIds(level, region);
        var manager = level.getServer().getLootData(); Field field = consumptionLootField(); Object previous = field.get(manager);
        var multi = consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[
                {"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},{"function":"minecraft:set_nbt","tag":"{sourceProbe:14}"}]}]},
                {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald"}]}]}
                """);
        try (var config = new CommonConfigScope()) {
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL);
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/syringe_metal_use")), mode == 1 ? multi : LootTable.EMPTY);
                field.set(manager, replacement);
                for (int kind = 0; kind < 4; kind++) for (var hand : net.minecraft.world.InteractionHand.values())
                    for (int amount : new int[]{1, 2}) for (boolean full : new boolean[]{false, true}) {
                        player.removeAllEffects(); player.getInventory().clearContent(); player.getInventory().selected = 0;
                        if (full) fillMainInventory(player.getInventory());
                        Item needle = metalSyringes().get(kind); player.setItemInHand(hand, new ItemStack(needle, amount));
                        player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
                        var outputs = consumedDeliveries(level, player, region, previousItems);
                        check(countItem(outputs, ModItems.SYRINGE_METAL_EMPTY.get()) == (mode == 0 ? 1 : 0)
                                && countItem(outputs, Items.DIAMOND) == (mode == 1 ? 65 : 0)
                                && countItem(outputs, Items.EMERALD) == (mode == 1 ? 1 : 0),
                                "native creative use must preserve every declared output despite gameMode restoring returned-stack count: " + kind + " " + hand + " " + amount + " " + full + " mode=" + mode);
                        if (mode == 0 && amount == 1) check(player.getItemInHand(hand).is(ModItems.SYRINGE_METAL_EMPTY.get()), "native creative default last-use retains source replacement hand");
                        if (amount == 2) check(player.getItemInHand(hand).is(needle) && player.getItemInHand(hand).getCount() == 2, "native creative replenishes remaining input through platform rule");
                        check(player.hasEffect(ModEffects.POTION_SICKNESS.get()) == (amount > 1), "native creative does not change source last/stacked sickness phase");
                        check(player.getAbilities().instabuild && player.gameMode.isCreative(), "delivery preserves creative abilities and gameMode");
                        check(outputs.stream().filter(stack -> stack.is(Items.DIAMOND)).allMatch(stack -> stack.getTag().getInt("sourceProbe") == 14), "native creative preserves split output NBT");
                        newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
                    }
            }
        } finally {
            field.set(manager, previous); player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.getInventory().clearContent(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metalSyringeNativeUse")
    public static void metalSyringeNativeUseKeepsEveryContainerAndSourceEffect(GameTestHelper helper) {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "MetalUse"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        AABB region = player.getBoundingBox().inflate(12); var previous = itemIds(level, region);
        try (var config = new CommonConfigScope()) {
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.OFF);
            for (int kind = 0; kind < metalSyringes().size(); kind++) for (var hand : net.minecraft.world.InteractionHand.values())
                for (int amount : new int[]{1, 2}) for (boolean full : new boolean[]{false, true}) {
                    Item needle = metalSyringes().get(kind);
                    player.getInventory().clearContent(); player.removeAllEffects(); player.setHealth(40);
                    player.getInventory().selected = 0; if (full) fillMainInventory(player.getInventory());
                    var input = new ItemStack(needle, amount); input.getOrCreateTag().putInt("inputOnly", 13); player.setItemInHand(hand, input);
                    check(player.gameMode.useItem(player, level, input, hand).consumesAction(), "registered syringe native use succeeds");
                    var delivered = consumedDeliveries(level, player, region, previous);
                    check(countItem(delivered, ModItems.SYRINGE_METAL_EMPTY.get()) == 1
                            && countItem(delivered, ModItems.BOTTLE2_EMPTY.get()) == (kind == 4 ? 1 : 0)
                            && countItem(delivered, needle) == amount - 1,
                            "native use conserves every default syringe product: " + kind + " " + hand + " " + amount + " " + full);
                    check(delivered.stream().filter(stack -> stack.is(ModItems.SYRINGE_METAL_EMPTY.get()) || stack.is(ModItems.BOTTLE2_EMPTY.get()))
                            .noneMatch(ItemStack::hasTag), "default containers do not copy input NBT");
                    if (kind < 4 && amount == 1) check(player.getItemInHand(hand).is(ModItems.SYRINGE_METAL_EMPTY.get()),
                            "four metal needles return last-use replacement directly into the original hand");
                    checkMetalSyringeEffects(player, kind);
                    newItemEntities(level, region, previous).forEach(ItemEntity::discard);
                }
        } finally { player.getInventory().clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metalSyringeSourceOrder")
    public static void metalSyringeLastUseSkipsSicknessButStackedUseAndHitKeepIt(GameTestHelper helper) {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "MetalOrder"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
        AABB region = player.getBoundingBox().inflate(12); var previous = itemIds(level, region);
        try (var config = new CommonConfigScope()) {
            for (var mode : List.of(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL, com.hbm.ntm.config.PotionConfig.PotionSicknessMode.TERRARIA)) {
                com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(mode);
                int multiplier = mode == com.hbm.ntm.config.PotionConfig.PotionSicknessMode.TERRARIA ? 12 : 1;
                for (int kind = 0; kind < 4; kind++) for (var hand : net.minecraft.world.InteractionHand.values()) for (int amount : new int[]{1, 2}) {
                    player.getInventory().clearContent(); player.removeAllEffects(); player.setHealth(10);
                    player.setItemInHand(hand, new ItemStack(metalSyringes().get(kind), amount));
                    player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
                    var effect = player.getEffect(ModEffects.POTION_SICKNESS.get());
                    check(amount == 1 ? effect == null : effect != null && effect.getDuration() == (kind == 3 ? 15 : 5) * 20 * multiplier,
                            "source last-use early return skips sickness, stacked use retains post-delivery sickness: " + kind + " " + amount + " " + mode);
                    newItemEntities(level, region, previous).forEach(ItemEntity::discard);
                }
            }
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL);
            for (int kind = 0; kind < 4; kind++) {
                Item needle = metalSyringes().get(kind);
                player.getInventory().clearContent(); player.removeAllEffects();
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 200));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(needle, 2));
                check(!needle.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction()
                        && player.getMainHandItem().getCount() == 2 && countItem(inventoryItems(player.getInventory()), ModItems.SYRINGE_METAL_EMPTY.get()) == 0,
                        "sick use target blocks effects, consumption and reward");
                player.removeAllEffects(); player.getAbilities().instabuild = true;
                needle.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                check(player.getMainHandItem().getCount() == 1 && player.hasEffect(ModEffects.POTION_SICKNESS.get()), "item callback has no creative consumption exemption");
                player.getAbilities().instabuild = false;
            }
        } finally { player.getAbilities().instabuild = false; player.getInventory().clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metalSyringeHit")
    public static void metalSyringeNativeHitUsesTargetGateAndReturnsProductsToSource(GameTestHelper helper) {
        var level = helper.getLevel(); var attacker = helper.makeMockSurvivalPlayer();
        attacker.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
        AABB region = attacker.getBoundingBox().inflate(12); var previous = itemIds(level, region);
        try (var config = new CommonConfigScope()) {
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL);
            for (int kind = 0; kind < metalSyringes().size(); kind++) for (int amount : new int[]{1, 2}) for (boolean full : new boolean[]{false, true}) {
                Item needle = metalSyringes().get(kind);
                attacker.getInventory().clearContent(); attacker.getInventory().selected = 0;
                if (full) fillMainInventory(attacker.getInventory());
                attacker.removeAllEffects(); attacker.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 200));
                attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(needle, amount));
                var target = EntityType.PIG.create(level); target.setPos(attacker.position());
                target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100); target.setHealth(100);
                try {
                    attacker.attack(target);
                    var delivered = consumedDeliveries(level, attacker, region, previous);
                    check(countItem(delivered, ModItems.SYRINGE_METAL_EMPTY.get()) == 1
                            && countItem(delivered, ModItems.BOTTLE2_EMPTY.get()) == (kind == 4 ? 1 : 0) && countItem(delivered, needle) == amount - 1,
                            "native Player.attack returns containers to sick source and preserves remaining input: " + kind + " " + amount + " " + full);
                    check(kind == 4 ? !target.hasEffect(ModEffects.POTION_SICKNESS.get())
                            : target.getEffect(ModEffects.POTION_SICKNESS.get()).getDuration() == (kind == 3 ? 15 : 5) * 20,
                            "hit applies source sickness to target even with last input; TAINT has no sickness phase");
                } finally { target.discard(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
                attacker.getInventory().clearContent(); attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(needle));
                target = EntityType.PIG.create(level); target.setPos(attacker.position());
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 200));
                try {
                    needle.hurtEnemy(attacker.getMainHandItem(), target, attacker);
                    check(countItem(consumedDeliveries(level, attacker, region, previous), ModItems.SYRINGE_METAL_EMPTY.get()) == (kind == 4 ? 1 : 0)
                            && (kind == 4 ? attacker.getMainHandItem().isEmpty() : attacker.getMainHandItem().is(needle)), "sick target blocks four metal needles but never TAINT");
                } finally { target.discard(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
            }
            // Source non-player attackers receive no inventory container rewards.
            var source = EntityType.PIG.create(level); var target = EntityType.PIG.create(level);
            try {
                var input = new ItemStack(ModItems.SYRINGE_TAINT.get());
                ModItems.SYRINGE_TAINT.get().hurtEnemy(input, target, source);
                check(input.isEmpty() && target.hasEffect(ModEffects.TAINT.get()) && newItemEntities(level, region, previous).isEmpty(), "non-player source gets no container drops");
            } finally { source.discard(); target.discard(); }
            attacker.getInventory().clearContent(); attacker.removeAllEffects();
            var input = new ItemStack(ModItems.MED_BAG.get(), 2); attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, input);
            var bagTarget = EntityType.PIG.create(level); bagTarget.setHealth(5);
            try { check(!ModItems.MED_BAG.get().hurtEnemy(input, bagTarget, attacker) && input.getCount() == 2 && bagTarget.getHealth() == 5,
                    "medical bag has no hit action"); } finally { bagTarget.discard(); }
            attacker.getInventory().clearContent();
            input = new ItemStack(ModItems.SYRINGE_MKUNICORN.get()); attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, input);
            check(!ModItems.SYRINGE_MKUNICORN.get().use(level, attacker, net.minecraft.world.InteractionHand.MAIN_HAND).getResult().consumesAction()
                    && input.getCount() == 1, "existing MKU item has no self-use branch");
            var mkuTarget = EntityType.PIG.create(level);
            try {
                ModItems.SYRINGE_MKUNICORN.get().hurtEnemy(input, mkuTarget, attacker);
                check(input.isEmpty() && com.hbm.ntm.radiation.RadiationData.getStoredContagion(mkuTarget) == 3 * 60 * 60 * 20
                        && inventoryItems(attacker.getInventory()).isEmpty() && newItemEntities(level, region, previous).isEmpty(),
                        "existing MKU hit keeps source contagion duration and no container; no acquisition chain added");
            } finally { mkuTarget.discard(); }
        } finally { attacker.getInventory().clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metalSyringeLootOverrides")
    public static void metalSyringeLiveLootOverridesKeepUseHitAndSicknessContracts(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "MetalLoot"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
        AABB region = player.getBoundingBox().inflate(12); var previousItems = itemIds(level, region);
        var manager = level.getServer().getLootData(); Field field = consumptionLootField(); Object previous = field.get(manager);
        var multi = consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:match_tool","predicate":{"count":{"min":1}}}],
                "entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[{"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},
                {"function":"minecraft:set_nbt","tag":"{sourceProbe:12}"}]}]}, {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald"}]}]}
                """);
        try (var config = new CommonConfigScope()) {
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL);
            for (boolean empty : new boolean[]{true, false}) {
                @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                for (String action : List.of("syringe_metal_use", "syringe_taint_use")) replacement.put(new LootDataId<>(LootDataType.TABLE,
                        id("gameplay/consumables/" + action)), empty ? LootTable.EMPTY : multi);
                field.set(manager, replacement);
                for (int kind = 0; kind < metalSyringes().size(); kind++) for (int amount : new int[]{1, 2}) for (var hand : net.minecraft.world.InteractionHand.values()) {
                    player.getInventory().clearContent(); fillMainInventory(player.getInventory()); player.getInventory().selected = 0; player.removeAllEffects();
                    player.setItemInHand(hand, new ItemStack(metalSyringes().get(kind), amount));
                    player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
                    var delivered = consumedDeliveries(level, player, region, previousItems);
                    check(countItem(delivered, Items.DIAMOND) == (empty ? 0 : 65) && countItem(delivered, Items.EMERALD) == (empty ? 0 : 1)
                            && countItem(delivered, ModItems.SYRINGE_METAL_EMPTY.get()) == 0 && countItem(delivered, ModItems.BOTTLE2_EMPTY.get()) == 0,
                            "current empty or independent-pool action table replaces all hard-coded containers");
                    check(delivered.stream().filter(stack -> stack.is(Items.DIAMOND)).allMatch(stack -> stack.getTag().getInt("sourceProbe") == 12), "all split syringe outputs keep datapack NBT");
                    check(player.hasEffect(ModEffects.POTION_SICKNESS.get()) == (kind < 4 && amount > 1),
                            "source last-use early return depends on consumed input, never output count or empty loot");
                    if (kind < 4 && amount == 1) check(empty ? player.getItemInHand(hand).isEmpty()
                            : player.getItemInHand(hand).is(Items.DIAMOND) && player.getItemInHand(hand).getCount() == 64,
                            "last-use hand receives first split output; remaining pools delivered once or no fallback for empty table");
                    newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
                }
                for (int kind = 0; kind < metalSyringes().size(); kind++) {
                    player.getInventory().clearContent(); fillMainInventory(player.getInventory()); player.getInventory().selected = 0;
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(metalSyringes().get(kind)));
                    var target = EntityType.PIG.create(level); target.setPos(player.position());
                    try {
                        metalSyringes().get(kind).hurtEnemy(player.getMainHandItem(), target, player);
                        var delivered = consumedDeliveries(level, player, region, previousItems);
                        check(countItem(delivered, Items.DIAMOND) == (empty ? 0 : 65) && countItem(delivered, Items.EMERALD) == (empty ? 0 : 1)
                                && target.hasEffect(ModEffects.POTION_SICKNESS.get()) == (kind < 4), "hit uses current action table while retaining target sickness independent of output");
                    } finally { target.discard(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard); }
                }
            }
            field.set(manager, previous); player.removeAllEffects(); player.getInventory().clearContent();
            player.setHealth(5);
            var removed = List.of(net.minecraft.world.effect.MobEffects.BLINDNESS, net.minecraft.world.effect.MobEffects.CONFUSION,
                    net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN, net.minecraft.world.effect.MobEffects.HUNGER,
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, net.minecraft.world.effect.MobEffects.POISON,
                    net.minecraft.world.effect.MobEffects.WEAKNESS, net.minecraft.world.effect.MobEffects.WITHER, ModEffects.RADIATION.get());
            removed.forEach(effect -> player.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, 100)));
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.MED_BAG.get()));
            player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            check(player.getHealth() == player.getMaxHealth() && removed.stream().noneMatch(player::hasEffect)
                    && player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION)
                    && player.getEffect(ModEffects.POTION_SICKNESS.get()).getDuration() == 300
                    && inventoryItems(player.getInventory()).isEmpty() && newItemEntities(level, region, previousItems).isEmpty(), "medical bag retains heal and sickness with no container rewards");
        } finally { field.set(manager, previous); player.getInventory().clearContent(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    private static List<Item> metalSyringes() {
        return List.of(ModItems.SYRINGE_METAL_STIMPAK.get(), ModItems.SYRINGE_METAL_MEDX.get(), ModItems.SYRINGE_METAL_PSYCHO.get(),
                ModItems.SYRINGE_METAL_SUPER.get(), ModItems.SYRINGE_TAINT.get());
    }

    private static void checkMetalSyringeEffects(LivingEntity target, int kind) {
        switch (kind) {
            case 0 -> check(target.getHealth() == 45, "stimpak heals exactly five health");
            case 1 -> check(target.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE).getDuration() == 4800
                    && target.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE).getAmplifier() == 2, "medx keeps Resistance III for 240 seconds");
            case 2 -> check(target.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE).getDuration() == 2400
                    && target.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST).getDuration() == 2400
                    && target.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST).getAmplifier() == 0, "psycho keeps source effect pair");
            case 3 -> check(target.getHealth() == 65 && target.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN).getDuration() == 200,
                    "super heals 25 health and slows for ten seconds");
            case 4 -> check(target.getEffect(ModEffects.TAINT.get()).getDuration() == 1200
                    && target.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration() == 100, "taint keeps source effects");
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ragActionOverrides")
    public static void ragLiveActionTablesPreserveInputCountCarrierAndNativeUseWithoutFallback(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "RagLoot"));
        var pos = helper.absolutePos(new BlockPos(3, 3, 3)); player.setPos(Vec3.atCenterOf(pos.above(2)));
        AABB region = new AABB(pos).inflate(12); var previousItems = itemIds(level, region);
        var manager = level.getServer().getLootData(); Field field = consumptionLootField(); Object previous = field.get(manager);
        var multi = consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:match_tool","predicate":{"items":["hbm_ntm_rebirth:rag"],"count":{"min":1}}}],
                "entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[{"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},
                {"function":"minecraft:set_nbt","tag":"{sourceProbe:5}"}]}]}, {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald"}]}]}
                """);
        try {
            @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
            for (int mode = 0; mode < 2; mode++) {
                for (String action : List.of("rag_use", "rag_wet")) replacements.put(new LootDataId<>(LootDataType.TABLE,
                        id("gameplay/consumables/" + action)), mode == 0 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                for (var hand : net.minecraft.world.InteractionHand.values()) {
                    player.getInventory().clearContent(); fillMainInventory(player.getInventory()); player.getInventory().selected = 0;
                    player.setItemInHand(hand, new ItemStack(ModItems.RAG.get()));
                    player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
                    var outputs = consumedDeliveries(level, player, region, previousItems);
                    check(player.getItemInHand(hand).isEmpty() && countItem(outputs, Items.DIAMOND) == (mode == 0 ? 0 : 65)
                            && countItem(outputs, Items.EMERALD) == (mode == 0 ? 0 : 1), "native last-use obeys current empty/multi table without hard-coded output");
                    check(countItem(outputs, ModItems.legacyItem("rag_piss").get()) == 0, "no default use fallback under override");
                    newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
                }
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_NONE);
                var input = new ItemStack(ModItems.RAG.get(), 17); var carrier = new ItemEntity(level, pos.getX() + .5, pos.getY() + .2, pos.getZ() + .5, input);
                carrier.setDeltaMovement(.1, .2, .3); carrier.setCustomName(net.minecraft.network.chat.Component.literal("carrier"));
                var motion = carrier.getDeltaMovement(); var location = carrier.position();
                check(ModItems.RAG.get().onEntityItemUpdate(input, carrier), "source water conversion callback runs");
                var outputs = new ArrayList<ItemStack>();
                if (!carrier.isRemoved()) outputs.add(carrier.getItem());
                newItemEntities(level, region, previousItems).forEach(drop -> outputs.add(drop.getItem()));
                check(mode == 0 ? carrier.isRemoved() && outputs.isEmpty()
                        : !carrier.isRemoved() && countItem(outputs, Items.DIAMOND) == 65 && countItem(outputs, Items.EMERALD) == 1,
                        "wet conversion reuses first carrier, delivers every split/independent pool or consumes on empty override");
                if (mode == 1) {
                    check(carrier.position().equals(location) && carrier.getDeltaMovement().equals(motion)
                            && carrier.getCustomName().getString().equals("carrier"), "replacement keeps carrier motion, position and entity name");
                    check(outputs.stream().filter(stack -> stack.is(Items.DIAMOND)).allMatch(stack -> stack.getTag().getInt("sourceProbe") == 5), "wet split-stack NBT survives");
                    check(newItemEntities(level, region, previousItems).stream().allMatch(drop -> drop.position().equals(location)), "extra wet outputs use original exact coordinates");
                }
                carrier.discard(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
            }
            field.set(manager, previous);
            for (int amount : new int[]{1, 17, 65, 127}) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_NONE);
                var input = new ItemStack(ModItems.RAG.get(), amount); var carrier = new ItemEntity(level, pos.getX() + .5, pos.getY() + .2, pos.getZ() + .5, input);
                carrier.tick(); // Exercise Forge's real item callback, including early-return behavior.
                var outputs = new ArrayList<ItemStack>(); outputs.add(carrier.getItem());
                newItemEntities(level, region, previousItems).forEach(drop -> outputs.add(drop.getItem()));
                check(countItem(outputs, ModItems.legacyItem("rag_damp").get()) == amount, "default wet table preserves complete source amount including overstacked input: " + amount);
                carrier.tick();
                check(carrier.getItem().is(ModItems.legacyItem("rag_damp").get()), "next tick belongs to converted item rather than repeating rag reward");
                carrier.discard(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
            }
            if (level.getMinBuildHeight() < 0) {
                var negative = new BlockPos(pos.getX(), level.getMinBuildHeight() + 12, pos.getZ());
                var old = level.getBlockState(negative);
                try {
                    level.setBlock(negative, Blocks.WATER.defaultBlockState(), Block.UPDATE_NONE);
                    var carrier = new ItemEntity(level, negative.getX() + .25, negative.getY() + .25, negative.getZ() + .25, new ItemStack(ModItems.RAG.get(), 2));
                    carrier.tick(); check(carrier.getItem().is(ModItems.legacyItem("rag_damp").get()) && carrier.getItem().getCount() == 2, "negative-Y position uses current world boundaries"); carrier.discard();
                } finally { level.setBlock(negative, old, Block.UPDATE_NONE); }
            }
        } finally { field.set(manager, previous); player.getInventory().clearContent(); level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ragUseParity")
    public static void ragNativeUseKeepsLastOutputAndSourceCreativeCallbackConsumes(GameTestHelper helper) {
        var level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "RagUse"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3)))); var inventory = player.getInventory();
        AABB region = player.getBoundingBox().inflate(12); var previous = itemIds(level, region);
        try {
            var tooltip = new ArrayList<net.minecraft.network.chat.Component>();
            ModItems.RAG.get().appendHoverText(new ItemStack(ModItems.RAG.get()), level, tooltip, TooltipFlag.Default.NORMAL);
            check(tooltip.size() == 2 && tooltip.get(0).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents first
                    && first.getKey().equals("item.hbm_ntm_rebirth.rag.desc.0")
                    && tooltip.get(1).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents second
                    && second.getKey().equals("item.hbm_ntm_rebirth.rag.desc.1"), "source two-line tooltip remains client-localized through translated components");
            for (var hand : net.minecraft.world.InteractionHand.values()) for (int amount : new int[]{1, 2}) for (boolean full : new boolean[]{false, true}) {
                inventory.clearContent(); inventory.selected = 0; if (full) fillMainInventory(inventory);
                player.setItemInHand(hand, new ItemStack(ModItems.RAG.get(), amount));
                player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
                var outputs = consumedDeliveries(level, player, region, previous);
                check(countItem(outputs, ModItems.legacyItem("rag_piss").get()) == 1 && countItem(outputs, ModItems.RAG.get()) == amount - 1,
                        "source native rag use conserves output after consumed-hand cleanup: " + hand + " " + amount + " " + full);
                newItemEntities(level, region, previous).forEach(ItemEntity::discard);
            }
            inventory.clearContent(); player.getAbilities().instabuild = true;
            var input = new ItemStack(ModItems.RAG.get(), 2); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, input);
            ModItems.RAG.get().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(input.getCount() == 1, "source rag callback has no creative consumption exemption");
        } finally { player.getAbilities().instabuild = false; inventory.clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ragWaterParity")
    public static void ragWetConversionUsesWaterBlockMaterialIncludingFallingButNotWaterlogged(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 3, 3));
        var states = List.of(Blocks.WATER.defaultBlockState(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 4),
                Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8),
                Blocks.OAK_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true),
                Blocks.LAVA.defaultBlockState(), Blocks.AIR.defaultBlockState());
        try {
            for (int i = 0; i < states.size(); i++) {
                level.setBlock(pos, states.get(i), Block.UPDATE_NONE);
                var input = new ItemStack(ModItems.RAG.get(), 17); input.getOrCreateTag().putInt("inputOnly", 7);
                var carrier = new ItemEntity(level, pos.getX() + .5, pos.getY() + .2, pos.getZ() + .5, input);
                carrier.setDeltaMovement(.1, .2, .3); var motion = carrier.getDeltaMovement(); carrier.setUnlimitedLifetime();
                carrier.setCustomName(net.minecraft.network.chat.Component.literal("source carrier"));
                boolean result = ModItems.RAG.get().onEntityItemUpdate(input, carrier);
                check(result == (i < 3), "only source water block material converts: " + states.get(i));
                check(carrier.getItem().getCount() == 17 && (i >= 3 || carrier.getItem().is(ModItems.legacyItem("rag_damp").get())
                        && !carrier.getItem().hasTag()), "wet count retained and source input item NBT not copied");
                check(carrier.getDeltaMovement().equals(motion) && carrier.getCustomName().getString().equals("source carrier"), "conversion preserves entity carrier state");
                carrier.discard();
            }
        } finally { level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "siphonInventoryMatrix")
    public static void siphonActualTankModesHandsAndContainerStacksConserveEveryBucket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel(); var player = helper.makeMockSurvivalPlayer(); var inventory = player.getInventory();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 8, 3)); player.setPos(Vec3.atCenterOf(pos.above(3)));
        level.setBlock(pos, ModBlocks.MACHINE_FLUIDTANK.get().defaultBlockState(), Block.UPDATE_ALL);
        var machine = (FluidTankBlockEntity) level.getBlockEntity(pos); machine.getTank().setTankType(HbmFluids.LAVA);
        AABB region = player.getBoundingBox().inflate(12); var beforeItems = itemIds(level, region);
        try {
            for (int mode = 0; mode < 4; mode++) for (var hand : net.minecraft.world.InteractionHand.values())
                for (int buckets : new int[]{1, 2, 16, 17}) for (boolean full : new boolean[]{false, true}) {
                    inventory.clearContent(); inventory.selected = 0; if (full) fillMainInventory(inventory);
                    player.setItemInHand(hand, new ItemStack(ModItems.SIPHON.get())); inventory.setItem(5, new ItemStack(Items.BUCKET, buckets));
                    machine.setMode(mode); machine.getTank().setFill(buckets * 1000);
                    var result = player.getItemInHand(hand).useOn(new net.minecraft.world.item.context.UseOnContext(player, hand,
                            new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)));
                    boolean receiving = mode == FluidTankBlockEntity.MODE_INPUT || mode == FluidTankBlockEntity.MODE_BUFFER;
                    check(result.consumesAction() == receiving && machine.getTank().getFill() == (receiving ? 0 : buckets * 1000),
                            "source receiving-tank mode gate and exact debit: " + mode + " " + hand + " " + buckets + " full=" + full);
                    var outputs = consumedDeliveries(level, player, region, beforeItems);
                    check(countItem(outputs, Items.LAVA_BUCKET) == (receiving ? buckets : 0)
                            && countItem(outputs, Items.BUCKET) == (receiving ? 0 : buckets), "every converted bucket is retained in inventory or dropped once");
                    check(player.getItemInHand(hand).is(ModItems.SIPHON.get()) && player.getItemInHand(hand).getCount() == 1, "siphon tool is never consumed");
                    newItemEntities(level, region, beforeItems).forEach(ItemEntity::discard);
                }
            inventory.clearContent(); inventory.selected = 0; fillMainInventory(inventory);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.SIPHON.get()));
            var empty = new ItemStack(ModItems.FLUID_TANK_EMPTY.get()); inventory.setItem(5, empty);
            var expected = com.hbm.ntm.fluid.HbmFluidContainerRegistry.getFullContainer(empty, HbmFluids.LAVA);
            check(!expected.isEmpty(), "source registered HBM container exists for water fixture");
            machine.setMode(FluidTankBlockEntity.MODE_INPUT); machine.getTank().setFill(1000);
            player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
            check(machine.getTank().getFill() == 0 && ItemStack.matches(inventory.getItem(5), expected),
                    "registered container exact type/fill/pressure NBT survives exhausted-slot replacement");
        } finally { machine.getTank().setFill(0); inventory.clearContent(); newItemEntities(level, region, beforeItems).forEach(ItemEntity::discard); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "siphonTankOrder")
    public static void siphonKeepsReceivingTankOrderUnsiphonableAndLegacyPipetteRemainderRules(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel(); var player = helper.makeMockSurvivalPlayer(); var inventory = player.getInventory();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 8, 3))));
        AABB region = player.getBoundingBox().inflate(12); var beforeItems = itemIds(level, region);
        var first = new com.hbm.ntm.fluid.HbmFluidTank(HbmFluids.LAVA, 4000);
        var second = new com.hbm.ntm.fluid.HbmFluidTank(HbmFluids.XPJUICE, 4000);
        var scan = com.hbm.ntm.item.FluidSiphonItem.class.getDeclaredMethod("siphonFirstMatchingTank", net.minecraft.world.entity.player.Player.class, List.class);
        scan.setAccessible(true);
        try {
            inventory.clearContent(); inventory.setItem(5, new ItemStack(Items.BUCKET)); inventory.setItem(6, new ItemStack(Items.GLASS_BOTTLE, 10));
            first.setFill(1000); second.setFill(1000);
            check((boolean) scan.invoke(null, player, List.of(first, second)) && first.getFill() == 0 && second.getFill() == 1000
                    && countItem(inventoryItems(inventory), Items.LAVA_BUCKET) == 1 && countItem(inventoryItems(inventory), Items.GLASS_BOTTLE) == 10,
                    "first drained tank stops later fluid processing until another click");
            scan.invoke(null, player, List.of(first, second));
            check(second.getFill() == 0 && countItem(inventoryItems(inventory), Items.EXPERIENCE_BOTTLE) == 10, "next click can drain later tank");

            inventory.clearContent(); inventory.setItem(5, new ItemStack(Items.BUCKET)); inventory.setItem(6, new ItemStack(Items.GLASS_BOTTLE, 10));
            first.setFill(500); second.setFill(1000);
            check((boolean) scan.invoke(null, player, List.of(first, second)) && first.getFill() == 500 && second.getFill() == 0,
                    "nonmatching insufficient first tank does not consume container or block later tank");
            var water = new com.hbm.ntm.fluid.HbmFluidTank(HbmFluids.WATER, 4000); water.setFill(1000);
            check(HbmFluids.WATER.hasTrait(com.hbm.ntm.fluid.trait.SimpleFluidTraits.Unsiphonable.class), "source water is explicitly unsiphonable");
            inventory.clearContent(); inventory.setItem(5, new ItemStack(Items.BUCKET)); first.setFill(1000);
            check((boolean) scan.invoke(null, player, List.of(water, first)) && water.getFill() == 1000 && first.getFill() == 0,
                    "unsiphonable first tank is skipped without changing its fill");

            for (Item pipetteItem : List.of(ModItems.PIPETTE.get(), ModItems.PIPETTE_BORON.get(), ModItems.PIPETTE_LABORATORY.get())) {
                inventory.clearContent(); var pipette = (com.hbm.ntm.item.FluidPipetteItem) pipetteItem;
                var stack = new ItemStack(pipetteItem); inventory.setItem(2, stack); first.setFill(750);
                boolean moved = (boolean) scan.invoke(null, player, List.of(first));
                boolean ordinary = pipette.getKind() != com.hbm.ntm.item.FluidPipetteItem.Kind.LABORATORY;
                check(moved == ordinary && first.getFill() == (ordinary ? 0 : 750) && pipette.getFill(stack) == (ordinary ? 750 : 0),
                        "source pipette remainder excludes laboratory variant: " + pipette.getKind());
            }
            inventory.clearContent(); var pipetteStack = new ItemStack(ModItems.PIPETTE.get()); inventory.setItem(2, pipetteStack);
            inventory.setItem(5, new ItemStack(Items.BUCKET)); first.setFill(1750);
            scan.invoke(null, player, List.of(first));
            check(first.getFill() == 0 && ((com.hbm.ntm.item.FluidPipetteItem) pipetteStack.getItem()).getFill(pipetteStack) == 750
                    && countItem(inventoryItems(inventory), Items.LAVA_BUCKET) == 1, "normal container then remainder pipette follow source sequence");
            inventory.clearContent(); inventory.setItem(2, new ItemStack(ModItems.PIPETTE.get())); first.setFill(1000);
            check(!(boolean) scan.invoke(null, player, List.of(first)) && first.getFill() == 1000, "pipette remainder rule is strictly below 1000mB");
        } finally { inventory.clearContent(); newItemEntities(level, region, beforeItems).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "siphonReceiverParity")
    public static void siphonUseOnRecognizesActualModernStandardReceiverAndPreservesFilledBucket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel(); var player = helper.makeMockSurvivalPlayer();
        var inventory = player.getInventory(); inventory.clearContent(); inventory.selected = 0;
        BlockPos pos = helper.absolutePos(new BlockPos(3, 8, 3)); player.setPos(Vec3.atCenterOf(pos.above(3)));
        level.setBlock(pos, ModBlocks.MACHINE_FLUIDTANK.get().defaultBlockState(), Block.UPDATE_ALL);
        var machine = (FluidTankBlockEntity) level.getBlockEntity(pos); machine.setMode(FluidTankBlockEntity.MODE_INPUT);
        machine.getTank().setTankType(HbmFluids.LAVA); machine.getTank().setFill(1000);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.legacyItem("siphon").get()));
        inventory.setItem(5, new ItemStack(Items.BUCKET));
        try {
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            var result = player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,
                    net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            check(result.consumesAction(), "source siphon must recognize actual modern standard receiver rather than require its optional old-name subinterface: " + result);
            check(machine.getTank().getFill() == 0 && countItem(inventoryItems(inventory), Items.LAVA_BUCKET) == 1,
                    "exact 1000mB becomes one retained bucket through real registered useOn");
        } finally { machine.getTank().setFill(0); inventory.clearContent(); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "siphonContainerParity")
    public static void siphonContainerLoopCannotClearFilledContainerInsertedIntoExhaustedInputSlot(GameTestHelper helper) throws Exception {
        var player = helper.makeMockSurvivalPlayer(); var inventory = player.getInventory();
        inventory.clearContent(); fillMainInventory(inventory); inventory.selected = 0;
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.legacyItem("siphon").get()));
        inventory.setItem(5, new ItemStack(Items.BUCKET));
        var tank = new com.hbm.ntm.fluid.HbmFluidTank(HbmFluids.LAVA, 1000); tank.setFill(1000);
        var loop = com.hbm.ntm.item.FluidSiphonItem.class.getDeclaredMethod("siphonTankIntoInventory",
                net.minecraft.world.entity.player.Player.class, com.hbm.ntm.fluid.HbmFluidTank.class, com.hbm.ntm.fluid.FluidType.class);
        loop.setAccessible(true);
        try {
            check((boolean) loop.invoke(null, player, tank, HbmFluids.LAVA), "source container loop drains one matching empty bucket");
            check(tank.getFill() == 0 && inventory.getItem(5).is(Items.LAVA_BUCKET),
                    "filled bucket must remain in just-freed original slot instead of being cleared after insertion: " + inventory.getItem(5));
        } finally { inventory.clearContent(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "consumablePlayerXpCurve")
    public static void playerXpReadWriteUsesModernCurveWithoutTrustingStaleTotalCounter(GameTestHelper helper) {
        var player = helper.makeMockSurvivalPlayer();
        int[] values = {0, 1, 6, 7, 8, 99, 100, 125, 314, 315, 316, 1394, 1395, 1396, 1500, 10000};
        for (int xp : values) {
            player.experienceLevel = 0; player.experienceProgress = 0; player.totalExperience = 0;
            player.giveExperiencePoints(xp);
            player.totalExperience = -999; // Vanilla counters can cease to represent remaining usable XP.
            check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == xp,
                    "read native player XP across modern level-15/30 boundaries: " + xp);
            com.hbm.ntm.util.EnchantmentUtil.setExperience(player, xp);
            check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == xp, "silent set/read round trip: " + xp);
            com.hbm.ntm.util.EnchantmentUtil.addExperience(player, 100, true);
            check(com.hbm.util.EnchantmentUtil.getTotalExperience(player) == xp + 100, "legacy facade shares modern actual-player XP state");
        }
        check(com.hbm.util.EnchantmentUtil.xpBarCap(0) == 17 && com.hbm.util.EnchantmentUtil.xpBarCap(30) == 62
                && com.hbm.util.EnchantmentUtil.getLevelForExperience(17) == 1, "pure legacy curve helpers retain source arithmetic");
        player.experienceLevel = Integer.MAX_VALUE; player.experienceProgress = 0;
        check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == Integer.MAX_VALUE, "corrupt/extreme player level saturates without integer overflow or unbounded scan");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "consumableDrinkDefaults")
    public static void drinkDefaultsKeepNativeReturnsForBothHandsStacksCapacityAndGates(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel(); var player = helper.makeMockSurvivalPlayer();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        var inventory = player.getInventory(); AABB region = player.getBoundingBox().inflate(8); var previous = itemIds(level, region);
        String[] drinks = {"can_smart", "can_creature", "can_redbomb", "can_mrsugar", "can_overcharge", "can_bepis", "can_luna", "can_mug", "can_breen",
                "bottle_nuka", "bottle_cherry", "bottle_quantum", "bottle_sparkle", "bottle_rad", "bottle2_korl", "bottle2_fritz"};
        String[] caps = {"ring_pull", "ring_pull", "ring_pull", "ring_pull", "ring_pull", "ring_pull", "ring_pull", "ring_pull", "ring_pull",
                "cap_nuka", "cap_nuka", "cap_quantum", "cap_sparkle", "cap_rad", "cap_korl", "cap_fritz"};
        try {
            for (int i = 0; i < drinks.length; i++) for (var hand : net.minecraft.world.InteractionHand.values())
                for (int amount : new int[]{1, 2}) for (boolean full : new boolean[]{false, true}) {
                    inventory.clearContent(); player.removeAllEffects(); inventory.selected = 7;
                    if (full) fillMainInventory(inventory);
                    if (i >= 9) inventory.setItem(35, new ItemStack(ModItems.BOTTLE_OPENER.get()));
                    Item drink = ModItems.legacyItem(drinks[i]).get();
                    Item container = ModItems.legacyItem(i < 9 ? "can_empty" : i < 14 ? "bottle_empty" : "bottle2_empty").get();
                    player.setItemInHand(hand, new ItemStack(drink, amount));
                    finishNativeDrink(level, player, hand);
                    var delivered = consumedDeliveries(level, player, region, previous);
                    check(countItem(delivered, ModItems.legacyItem(caps[i]).get()) == 1 && countItem(delivered, container) == 1,
                            "source cap/container both preserved: " + drinks[i] + " " + hand + " amount=" + amount + " full=" + full);
                    check(amount == 1 ? player.getItemInHand(hand).is(container)
                            : player.getItemInHand(hand).is(drink) && player.getItemInHand(hand).getCount() == 1,
                            "native finish retains correct returned/remaining held stack");
                    check(drink.hasCraftingRemainingItem(new ItemStack(drink))
                            && drink.getCraftingRemainingItem(new ItemStack(drink)).is(container), "crafting remainder remains independent from action loot");
                    newItemEntities(level, region, previous).forEach(ItemEntity::discard);
                }
            for (var item : List.of(ModItems.COFFEE.get(), ModItems.COFFEE_RADIUM.get())) {
                inventory.clearContent(); player.removeAllEffects(); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(item));
                finishNativeDrink(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                check(inventoryItems(inventory).isEmpty() && newItemEntities(level, region, previous).isEmpty(), "coffee has no fabricated cap/container");
            }
            check(!ModItems.CHOCOLATE_MILK.get().hasCraftingRemainingItem(new ItemStack(ModItems.CHOCOLATE_MILK.get())),
                    "chocolate milk retains no-container contract without triggering its unchanged destructive explosion in this matrix");
            inventory.clearContent(); player.removeAllEffects();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.BOTTLE_NUKA.get()));
            check(ModItems.BOTTLE_NUKA.get().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND).getResult()
                    == net.minecraft.world.InteractionResult.FAIL && player.getMainHandItem().getCount() == 1, "bottle opener gate remains before consumption");
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 100));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.CAN_SMART.get()));
            check(ModItems.CAN_SMART.get().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND).getResult()
                    == net.minecraft.world.InteractionResult.FAIL && player.getMainHandItem().getCount() == 1, "potion sickness still blocks drink use");
            player.removeAllEffects(); player.getAbilities().instabuild = true;
            finishNativeDrink(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().is(ModItems.CAN_SMART.get()) && player.getMainHandItem().getCount() == 1
                    && countItem(consumedDeliveries(level, player, region, previous), ModItems.RING_PULL.get()) == 0,
                    "creative drink retains original stack and no cap/container reward");
            var fake = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "ConsumptionFake"));
            fake.setPos(player.getX(), level.getMaxBuildHeight() - 16, player.getZ());
            ItemStack fakeInput = new ItemStack(ModItems.CAN_SMART.get());
            ModItems.CAN_SMART.get().finishUsingItem(fakeInput, level, fake);
            check(fakeInput.isEmpty() && fake.getActiveEffects().isEmpty() && inventoryItems(fake.getInventory()).isEmpty(),
                    "fake-player branch consumes then explodes before normal drink effects/rewards");
        } finally {
            player.getAbilities().instabuild = false; player.stopUsingItem(); inventory.clearContent();
            newItemEntities(level, region, previous).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleConsumableDefaults")
    public static void simpleConsumableDefaultActionsKeepHealthXpPotionAndTargetContracts(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "ConsumableUse")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
        };
        var spawnProtection = net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
        spawnProtection.setAccessible(true); spawnProtection.setInt(player, 0);
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        var inventory = player.getInventory(); AABB region = player.getBoundingBox().inflate(8); var previous = itemIds(level, region);
        String[] inputs = {"iv_empty", "iv_blood", "iv_xp_empty", "iv_xp", "radaway", "radaway_strong", "radaway_flush", "syringe_antidote", "syringe_poison", "syringe_awesome"};
        String[] outputs = {"iv_blood", "iv_empty", "iv_xp", "iv_xp_empty", "iv_empty", "iv_empty", "iv_empty", "syringe_empty", "syringe_empty", "syringe_empty"};
        try (var config = new CommonConfigScope()) {
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL);
            for (int i = 0; i < inputs.length; i++) for (var hand : net.minecraft.world.InteractionHand.values()) for (int amount : new int[]{1, 2}) {
                player.removeAllEffects(); player.setHealth(40); player.invulnerableTime = 0;
                inventory.clearContent(); fillMainInventory(inventory); inventory.selected = 0;
                com.hbm.ntm.util.EnchantmentUtil.setExperience(player, 125);
                Item input = ModItems.legacyItem(inputs[i]).get(); player.setItemInHand(hand, new ItemStack(input, amount));
                check(player.gameMode.useItem(player, level, player.getItemInHand(hand), hand) == net.minecraft.world.InteractionResult.CONSUME,
                        "native instantaneous use succeeds: " + inputs[i]);
                var delivered = consumedDeliveries(level, player, region, previous);
                check(countItem(delivered, ModItems.legacyItem(outputs[i]).get()) == 1
                        && countItem(delivered, input) == amount - 1, "native use completion cannot clear last-unit reward: " + inputs[i] + " " + hand + " " + amount);
                if (i == 0 || i == 1) check(player.getHealth() == (i == 0 ? 35 : 45), "blood bag health change follows output phase");
                if (i == 2 || i == 3) check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == (i == 2 ? 25 : 225), "exact 100XP bag transfer");
                if (i >= 4 && i <= 6) check(player.getEffect(ModEffects.RADAWAY.get()).getDuration() == new int[]{140, 350, 500}[i - 4], "source Radaway duration");
                if (i == 7) check(player.hasEffect(ModEffects.POTION_SICKNESS.get()), "antidote retains post-clear sickness");
                if (i == 8) check(player.getHealth() == 10, "poison retains 30 damage before reward: actualHealth=" + player.getHealth());
                if (i == 9) check(player.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION).getAmplifier() == 9, "awesome retains source effect strength");
                newItemEntities(level, region, previous).forEach(ItemEntity::discard);
            }
            player.removeAllEffects(); inventory.clearContent(); com.hbm.ntm.util.EnchantmentUtil.setExperience(player, 99);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.IV_XP_EMPTY.get()));
            player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            check(player.getMainHandItem().is(ModItems.IV_XP_EMPTY.get()) && countItem(consumedDeliveries(level, player, region, previous), ModItems.IV_XP.get()) == 0
                    && com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == 99, "insufficient XP neither consumes nor evaluates output");
            inventory.clearContent(); com.hbm.ntm.util.EnchantmentUtil.setExperience(player, 100);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.IV_XP_EMPTY.get()));
            player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == 0
                    && countItem(consumedDeliveries(level, player, region, previous), ModItems.IV_XP.get()) == 1, "exactly 100XP can be stored down to zero");
            inventory.clearContent(); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.IV_XP.get()));
            player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == 100, "stored bag returns exactly 100XP without gain/loss");
            player.removeAllEffects(); inventory.clearContent();
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 100));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.RADAWAY.get(), 2));
            player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
            check(player.getEffect(ModEffects.RADAWAY.get()).getDuration() == 280
                    && countItem(consumedDeliveries(level, player, region, previous), ModItems.IV_EMPTY.get()) == 2,
                    "Radaway duration stacks twice and ignores potion sickness without losing either returned bag");
            newItemEntities(level, region, previous).forEach(ItemEntity::discard);

            var attacker = helper.makeMockSurvivalPlayer(); attacker.setPos(player.position());
            for (var needle : List.of(ModItems.SYRINGE_ANTIDOTE.get(), ModItems.SYRINGE_POISON.get(), ModItems.SYRINGE_AWESOME.get())) {
                attacker.removeAllEffects(); attacker.getInventory().clearContent(); fillMainInventory(attacker.getInventory()); attacker.getInventory().selected = 0;
                attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(needle));
                attacker.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 100));
                var target = EntityType.PIG.create(level); target.setPos(attacker.position());
                target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100); target.setHealth(100);
                attacker.attack(target);
                check(countItem(consumedDeliveries(level, attacker, region, previous), ModItems.SYRINGE_EMPTY.get()) == 1,
                        "actual Player.attack returns container to sick source when unsick target permits action");
                target.discard(); newItemEntities(level, region, previous).forEach(ItemEntity::discard);
            }
        } finally { inventory.clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "consumableDrinkOverrides")
    public static void drinkLiveLootOverridesPreserveSplitNbtAndConsumedHandSafety(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel(); var player = helper.makeMockSurvivalPlayer();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        var inventory = player.getInventory(); AABB region = player.getBoundingBox().inflate(8); var previousItems = itemIds(level, region);
        var manager = level.getServer().getLootData(); Field field = consumptionLootField(); Object previous = field.get(manager);
        LootTable cap = consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:match_tool","predicate":{"items":["hbm_ntm_rebirth:can_smart"],"count":{"min":1}}}],
                "entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[{"function":"minecraft:set_count","count":3},{"function":"minecraft:set_nbt","tag":"{sourceProbe:4}"}]}]}]}
                """);
        LootTable container = consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[
                {"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},{"function":"minecraft:set_nbt","tag":"{sourceProbe:4}"}]}]},
                {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald"}]}]}
                """);
        try {
            @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
            replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/energy_drink_cap")), cap);
            replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/energy_drink_container")), container); field.set(manager, replacement);
            for (var hand : net.minecraft.world.InteractionHand.values()) for (int amount : new int[]{1, 2}) for (boolean full : new boolean[]{false, true}) {
                inventory.clearContent(); player.removeAllEffects(); inventory.selected = 0; if (full) fillMainInventory(inventory);
                player.setItemInHand(hand, new ItemStack(ModItems.CAN_SMART.get(), amount)); finishNativeDrink(level, player, hand);
                var delivered = consumedDeliveries(level, player, region, previousItems);
                check(countItem(delivered, Items.DIAMOND) == 68 && countItem(delivered, Items.EMERALD) == 1
                                && countItem(delivered, ModItems.CAN_SMART.get()) == amount - 1,
                        "all cap/container pools and split returns survive native finish: " + hand + " " + amount + " " + full);
                check(delivered.stream().filter(stack -> stack.is(Items.DIAMOND)).allMatch(stack -> stack.getTag().getInt("sourceProbe") == 4), "split output NBT is preserved");
                newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
            }
            replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/energy_drink_container")), LootTable.EMPTY);
            replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/energy_drink_cap")), consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:can_smart",
                "functions":[{"function":"minecraft:set_nbt","tag":"{sourceProbe:9}"}]}]}]}
                """));
            inventory.clearContent(); fillMainInventory(inventory); player.removeAllEffects();
            var matchingInput = new ItemStack(ModItems.CAN_SMART.get()); matchingInput.getOrCreateTag().putInt("sourceProbe", 9);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, matchingInput);
            finishNativeDrink(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(countItem(consumedDeliveries(level, player, region, previousItems), ModItems.CAN_SMART.get()) == 1
                    && player.getMainHandItem().isEmpty(), "temporary reservation cannot swallow loot identical to the consumed item/NBT");
            newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
            replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/energy_drink_cap")), LootTable.EMPTY);
            inventory.clearContent(); player.removeAllEffects(); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.CAN_SMART.get()));
            finishNativeDrink(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(inventoryItems(inventory).isEmpty() && newItemEntities(level, region, previousItems).isEmpty()
                    && player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "empty action tables suppress products without suppressing source drink effects");
            check(ModItems.CAN_SMART.get().getCraftingRemainingItem(new ItemStack(ModItems.CAN_SMART.get())).is(ModItems.CAN_EMPTY.get()),
                    "loot override does not mutate crafting remainder");
        } finally { field.set(manager, previous); player.stopUsingItem(); inventory.clearContent(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "simpleConsumableOverrides")
    public static void simpleConsumableLootOverridesKeepGatesXpAndPublicDynamicHelperContracts(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel(); var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "ConsumableLoot"));
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        var inventory = player.getInventory(); AABB region = player.getBoundingBox().inflate(8); var previousItems = itemIds(level, region);
        String[] inputs = {"iv_empty", "iv_blood", "iv_xp_empty", "iv_xp", "radaway", "radaway_strong", "radaway_flush", "syringe_antidote", "syringe_poison", "syringe_awesome"};
        String[] actions = {"iv_empty_use", "iv_blood_use", "iv_xp_empty_use", "iv_xp_use", "radaway_use", "radaway_use", "radaway_use", "syringe_antidote_use", "syringe_poison_use", "syringe_awesome_use"};
        var manager = level.getServer().getLootData(); Field field = consumptionLootField(); Object previous = field.get(manager);
        LootTable multi = consumptionOverride("""
                {"type":"minecraft:fishing","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:match_tool","predicate":{"count":{"min":1}}}],
                "entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[{"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},
                {"function":"minecraft:set_nbt","tag":"{sourceProbe:5}"}]}]}, {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald"}]}]}
                """);
        try (var config = new CommonConfigScope()) {
            com.hbm.ntm.config.PotionConfig.POTION_SICKNESS.set(com.hbm.ntm.config.PotionConfig.PotionSicknessMode.NORMAL);
            for (int mode = 0; mode < 2; mode++) {
                @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                for (String action : actions) replacement.put(new LootDataId<>(LootDataType.TABLE, id("gameplay/consumables/" + action)), mode == 0 ? LootTable.EMPTY : multi);
                field.set(manager, replacement);
                for (int i = 0; i < inputs.length; i++) {
                    inventory.clearContent(); fillMainInventory(inventory); inventory.selected = 0;
                    player.removeAllEffects(); player.setHealth(40); player.invulnerableTime = 0;
                    com.hbm.ntm.util.EnchantmentUtil.setExperience(player, 125);
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.legacyItem(inputs[i]).get()));
                    player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
                    var delivered = consumedDeliveries(level, player, region, previousItems);
                    check(player.getMainHandItem().isEmpty() && countItem(delivered, Items.DIAMOND) == (mode == 0 ? 0 : 65)
                            && countItem(delivered, Items.EMERALD) == (mode == 0 ? 0 : 1), "current empty/multi consumption table applies at actual native use: " + inputs[i]);
                    check(delivered.stream().filter(stack -> stack.is(Items.DIAMOND)).allMatch(stack -> stack.getTag().getInt("sourceProbe") == 5), "all split action outputs keep NBT");
                    check(delivered.stream().allMatch(stack -> stack.is(Items.STONE) || stack.is(Items.DIAMOND) || stack.is(Items.EMERALD)), "no hard-coded remainder fallback");
                    if (i == 2 || i == 3) check(com.hbm.ntm.util.EnchantmentUtil.getTotalExperience(player) == (i == 2 ? 25 : 225), "table overrides cannot swallow XP side effect");
                    if (i >= 4 && i <= 6) check(player.hasEffect(ModEffects.RADAWAY.get()), "empty table cannot suppress Radaway effect");
                    newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
                }
                for (Item needle : List.of(ModItems.SYRINGE_ANTIDOTE.get(), ModItems.SYRINGE_AWESOME.get())) {
                    inventory.clearContent(); player.removeAllEffects(); player.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.POTION_SICKNESS.get(), 100));
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(needle));
                    player.gameMode.useItem(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
                    check(player.getMainHandItem().is(needle) && newItemEntities(level, region, previousItems).isEmpty(), "target sickness gate prevents consumption and all reward rolls");
                }
            }
            field.set(manager, previous); player.removeAllEffects(); inventory.clearContent(); fillMainInventory(inventory);
            var arbitrary = new ItemStack(Items.COAL); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, arbitrary);
            com.hbm.items.special.ItemSimpleConsumable.doRadaway(arbitrary, player, 17);
            check(arbitrary.isEmpty() && countItem(consumedDeliveries(level, player, region, previousItems), ModItems.IV_EMPTY.get()) == 1
                    && player.getEffect(ModEffects.RADAWAY.get()).getDuration() == 17, "public Radaway helper keeps action semantics for arbitrary caller-provided input");
            newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
            arbitrary = new ItemStack(Items.COAL); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, arbitrary);
            ItemStack dynamic = new ItemStack(Items.EMERALD, 3); dynamic.getOrCreateTag().putInt("publicProbe", 8);
            com.hbm.items.special.ItemSimpleConsumable.giveSoundAndDecrement(arbitrary, player, "hbm:item.syringe", dynamic);
            check(arbitrary.isEmpty() && dynamic.getCount() == 3 && countItem(consumedDeliveries(level, player, region, previousItems), Items.EMERALD) == 3,
                    "public explicit-container API still delivers supplied stack without mutating it or guessing an action table");
            newItemEntities(level, region, previousItems).forEach(ItemEntity::discard);
            arbitrary = new ItemStack(Items.COAL, 2); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, arbitrary);
            com.hbm.items.special.ItemSimpleConsumable.giveSoundAndDecrement(arbitrary, player, "hbm:item.syringe", null);
            check(arbitrary.getCount() == 1 && newItemEntities(level, region, previousItems).isEmpty(),
                    "public helper retains its existing nullable-container behavior");
        } finally { field.set(manager, previous); inventory.clearContent(); newItemEntities(level, region, previousItems).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    private static Field consumptionLootField() throws Exception {
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); return field;
    }

    private static LootTable consumptionOverride(String json) {
        var gson = net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create();
        return net.minecraftforge.common.ForgeHooks.loadLootTable(gson, id("test/consumption_override"), com.google.gson.JsonParser.parseString(json), true);
    }

    private static void finishNativeDrink(ServerLevel level, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand) throws Exception {
        check(player.getItemInHand(hand).getItem().use(level, player, hand).getResult() == net.minecraft.world.InteractionResult.CONSUME,
                "source drink starts use");
        var finish = LivingEntity.class.getDeclaredMethod("completeUsingItem"); finish.setAccessible(true); finish.invoke(player);
    }

    private static List<ItemStack> consumedDeliveries(ServerLevel level, net.minecraft.world.entity.player.Player player,
            AABB region, Set<UUID> previous) {
        var result = new ArrayList<>(inventoryItems(player.getInventory()));
        newItemEntities(level, region, previous).forEach(drop -> result.add(drop.getItem()));
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "consumableDrinkHand")
    public static void drinkLastUnitKeepsCapWhenReturnedContainerReplacesUsedHand(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel(); var player = helper.makeMockSurvivalPlayer();
        check(!(player instanceof FakePlayer), "drink regression must use normal player branch rather than fake-player explosion");
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        var inventory = player.getInventory(); inventory.clearContent(); fillMainInventory(inventory); inventory.selected = 0;
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.CAN_SMART.get()));
        AABB region = player.getBoundingBox().inflate(8); var previous = itemIds(level, region);
        try {
            check(ModItems.CAN_SMART.get().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND).getResult()
                    == net.minecraft.world.InteractionResult.CONSUME, "normal source drink starts using");
            var finish = LivingEntity.class.getDeclaredMethod("completeUsingItem"); finish.setAccessible(true); finish.invoke(player);
            check(player.getMainHandItem().is(ModItems.CAN_EMPTY.get()), "native finish installs returned empty can");
            var delivered = new ArrayList<>(inventoryItems(inventory));
            newItemEntities(level, region, previous).forEach(drop -> delivered.add(drop.getItem()));
            check(countItem(delivered, ModItems.RING_PULL.get()) == 1,
                    "last-unit ring pull must survive native returned-container hand replacement: "
                            + delivered.stream().map(stack -> stack.save(new CompoundTag())).toList());
        } finally { player.stopUsingItem(); inventory.clearContent(); newItemEntities(level, region, previous).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reactorDebrisPickup")
    public static void reactorDebrisDefaultPickupPreservesAllSourceTypesCapacityAndNativeOffhandMerges(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        var inventory = player.getInventory();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        String[][] sourceItems = {
                {"debris_metal", "debris_metal", "debris_fuel", "debris_metal", "debris_graphite", "rbmk_lid"},
                {"debris_metal", "debris_element", "debris_shrapnel", "debris_graphite", "debris_concrete", "debris_exchanger"}
        };
        int[] rawTypes = {0, 1, 2, 3, 4, 5, -1, -6, 13, Integer.MIN_VALUE, Integer.MAX_VALUE};
        for (int family = 0; family < 2; family++) for (int rawType : rawTypes) {
            int type = (int) (Math.abs((long) rawType) % 6);
            Item expected = ModItems.legacyItem(sourceItems[family][type]).get();
            for (var hand : net.minecraft.world.InteractionHand.values()) {
                inventory.clearContent();
                var debris = reactorDebris(level, family == 1, rawType, pos);
                check(debris.saveWithoutId(new CompoundTag()).getInt("debtype") == type,
                        "persisted type is normalized safely including Integer.MIN_VALUE");
                check(debris.interact(player, hand) == net.minecraft.world.InteractionResult.PASS,
                        "source interactFirst remains pass-through");
                check(debris.isRemoved() && inventoryItems(inventory).size() == 1
                                && inventoryItems(inventory).get(0).is(expected) && inventoryItems(inventory).get(0).getCount() == 1,
                        "exact source pickup for family=" + family + " raw=" + rawType + " hand=" + hand);
                debris.interact(player, hand);
                check(total(inventoryItems(inventory)) == 1, "removed debris cannot be collected twice");
            }
        }
        for (int family = 0; family < 2; family++) {
            Item item = ModItems.legacyItem("debris_metal").get();
            inventory.clearContent(); fillMainInventory(inventory);
            var debris = reactorDebris(level, family == 1, 0, pos);
            var before = inventorySnapshot(inventory);
            debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(!debris.isRemoved() && before.equals(inventorySnapshot(inventory)), "full inventory retains debris without writing any slots");
            inventory.setItem(5, ItemStack.EMPTY);
            debris.interact(player, net.minecraft.world.InteractionHand.OFF_HAND);
            check(debris.isRemoved() && inventory.getItem(5).is(item) && inventory.getItem(5).getCount() == 1,
                    "freed inventory slot accepts retained debris once");

            inventory.clearContent(); fillMainInventory(inventory);
            inventory.offhand.set(0, new ItemStack(item, item.getMaxStackSize(new ItemStack(item)) - 1));
            ItemStack unchanged = inventory.getItem(0);
            debris = reactorDebris(level, family == 1, 0, pos);
            debris.interact(player, net.minecraft.world.InteractionHand.OFF_HAND);
            check(debris.isRemoved() && inventory.offhand.get(0).getCount() == inventory.offhand.get(0).getMaxStackSize()
                    && inventory.getItem(0) == unchanged, "native offhand merge succeeds without replacing untouched stack identities");

            inventory.clearContent(); fillMainInventory(inventory); inventory.selected = 7;
            inventory.setItem(7, new ItemStack(item, new ItemStack(item).getMaxStackSize() - 1));
            debris = reactorDebris(level, family == 1, 0, pos);
            debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(debris.isRemoved() && inventory.getItem(7).getCount() == inventory.getItem(7).getMaxStackSize(),
                    "native selected-slot merge is preserved");

            inventory.clearContent(); fillMainInventory(inventory); player.getAbilities().instabuild = true;
            debris = reactorDebris(level, family == 1, 0, pos);
            debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(debris.isRemoved(), "source creative pickup follows vanilla add behavior even when full");
            player.getAbilities().instabuild = false;
        }
        inventory.clearContent(); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reactorDebrisPickup")
    public static void reactorDebrisReloadedOutputsAreAtomicAcrossPoolsEmptyTablesAndSplitNbtStacks(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer(); var inventory = player.getInventory();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var small = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)
                .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                        net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(4)))))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        var gson = net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create();
        var large = net.minecraftforge.common.ForgeHooks.loadLootTable(gson, id("test/debris_override"),
                com.google.gson.JsonParser.parseString("""
                {"type":"minecraft:gift","pools":[
                  {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[
                    {"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},{"function":"minecraft:set_nbt","tag":"{sourceProbe:1}"}]}]},
                  {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald"}]},
                  {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond_pickaxe","functions":[
                    {"function":"minecraft:set_nbt","tag":"{Damage:23,sourceProbe:9}"}]}]}
                ]}
                """), true);
        try {
            for (int family = 0; family < 2; family++) {
                ResourceLocation table = id("entities/actions/" + (family == 0 ? "rbmk" : "zirnox") + "_debris_pickup");
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                replacements.put(new LootDataId<>(LootDataType.TABLE, table), small); field.set(manager, replacements);
                inventory.clearContent(); fillMainInventory(inventory); inventory.setItem(0, new ItemStack(Items.DIAMOND, 60));
                var debris = reactorDebris(level, family == 1, 0, pos);
                var before = inventorySnapshot(inventory);
                for (int retry = 0; retry < 2; retry++) {
                    debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                    check(!debris.isRemoved() && before.equals(inventorySnapshot(inventory)),
                            "later pool cannot cause earlier fitting pool to be committed or duplicated on retry");
                }
                inventory.setItem(1, ItemStack.EMPTY);
                debris.interact(player, net.minecraft.world.InteractionHand.OFF_HAND);
                check(debris.isRemoved() && inventory.getItem(0).getCount() == 64 && inventory.getItem(1).is(Items.EMERALD),
                        "all pools commit once when every output fits");
                before = inventorySnapshot(inventory); debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                check(before.equals(inventorySnapshot(inventory)), "repeated callback after commit is inert");

                replacements.put(new LootDataId<>(LootDataType.TABLE, table), large);
                inventory.clearContent(); fillMainInventory(inventory);
                var partial = new ItemStack(Items.DIAMOND, 63); partial.getOrCreateTag().putInt("sourceProbe", 1);
                inventory.setItem(0, partial); before = inventorySnapshot(inventory);
                debris = reactorDebris(level, family == 1, 2, pos);
                debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                check(!debris.isRemoved() && before.equals(inventorySnapshot(inventory)),
                        "partially fitting split stack must not mutate original inventory");
                inventory.clearContent(); debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                var outputs = inventoryItems(inventory);
                check(debris.isRemoved() && total(outputs) == 67 && countItem(outputs, Items.DIAMOND) == 65
                        && countItem(outputs, Items.EMERALD) == 1 && countItem(outputs, Items.DIAMOND_PICKAXE) == 1,
                        "live override delivers all split stacks and all independent pools: removed=" + debris.isRemoved()
                                + " outputs=" + outputs.stream().map(stack -> stack.save(new CompoundTag())).toList());
                check(outputs.stream().filter(stack -> stack.is(Items.DIAMOND)).allMatch(stack -> stack.getTag().getInt("sourceProbe") == 1)
                        && outputs.stream().filter(stack -> stack.is(Items.DIAMOND_PICKAXE)).allMatch(stack -> stack.getDamageValue() == 23
                                && stack.getTag().getInt("sourceProbe") == 9), "NBT and damaged output survive native insertion");

                replacements.put(new LootDataId<>(LootDataType.TABLE, table), LootTable.EMPTY);
                inventory.clearContent(); fillMainInventory(inventory); before = inventorySnapshot(inventory);
                debris = reactorDebris(level, family == 1, 5, pos); debris.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                check(debris.isRemoved() && before.equals(inventorySnapshot(inventory)), "empty current table consumes debris without hard-coded fallback");
            }
        } finally { field.set(manager, previous); inventory.clearContent(); }
        helper.succeed();
    }

    private static net.minecraft.world.entity.Entity reactorDebris(ServerLevel level, boolean zirnox, int rawType, BlockPos pos) {
        net.minecraft.world.entity.Entity debris = zirnox ? new com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity(level)
                : new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        debris.setPos(Vec3.atCenterOf(pos));
        CompoundTag tag = debris.saveWithoutId(new CompoundTag()); tag.putInt("debtype", rawType); debris.load(tag);
        return debris;
    }

    private static void fillMainInventory(net.minecraft.world.entity.player.Inventory inventory) {
        for (int slot = 0; slot < inventory.items.size(); slot++) inventory.setItem(slot, new ItemStack(Items.STONE, 64));
    }

    private static List<ItemStack> inventoryItems(net.minecraft.world.entity.player.Inventory inventory) {
        return java.util.stream.IntStream.range(0, inventory.getContainerSize()).mapToObj(inventory::getItem)
                .filter(stack -> !stack.isEmpty()).toList();
    }

    private static List<CompoundTag> inventorySnapshot(net.minecraft.world.entity.player.Inventory inventory) {
        return java.util.stream.IntStream.range(0, inventory.getContainerSize())
                .mapToObj(slot -> inventory.getItem(slot).save(new CompoundTag())).toList();
    }

    private static final String[] PERSISTENT = {
            "machine_battery_redd", "machine_fensu", "machine_battery", "machine_battery_potato",
            "machine_dineutronium_battery", "machine_fluidtank", "machine_bat9000", "machine_bigasstank",
            "machine_well", "machine_pumpjack", "machine_fracking_tower", "machine_refinery", "machine_sawmill",
            "machine_stirling", "machine_stirling_steel", "machine_stirling_creative", "barrel_plastic",
            "barrel_steel", "barrel_tcalloy", "barrel_antimatter", "capacitor_copper", "capacitor_gold",
            "capacitor_niobium", "capacitor_tantalium", "capacitor_schrabidate"
    };

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkActualLidMeltdown")
    public static void actualHotRodMeltdownSuppressesIntactLidsAcrossConnectedColumnsAndRestoresAfterwards(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var providerField = com.hbm.ntm.neutron.NeutronHandler.class.getDeclaredField("rbmkRuntimeSettingsProvider");
        providerField.setAccessible(true); Object previousProvider = providerField.get(null);
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        // Entity queries require a ticking chunk, not merely terrain loaded by setBlock.
        BlockPos pos = helper.absolutePos(new BlockPos(3, 12, 3)); AABB region = new AABB(pos).inflate(12);
        var previousEntities = level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, region).stream()
                .map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        var lidEvaluations = new java.util.concurrent.atomic.AtomicInteger();
        try {
            com.hbm.ntm.neutron.NeutronHandler.setRBMKRuntimeSettingsProvider(ignored -> com.hbm.ntm.neutron.RBMKRuntimeSettings.legacyDefaults());
            for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-5, -1, -5), pos.offset(5, 12, 8))) {
                level.setBlock(cell, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            }
            @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
            replacements.put(new LootDataId<>(LootDataType.TABLE, id("blocks/actions/rbmk_lid")),
                    LootTable.lootTable().withPool(LootPool.lootPool().when(() -> new net.minecraft.world.level.storage.loot.predicates.LootItemCondition() {
                        @Override public boolean test(LootContext context) { lidEvaluations.incrementAndGet(); return true; }
                        @Override public net.minecraft.world.level.storage.loot.predicates.LootItemConditionType getType() {
                            return net.minecraft.world.level.storage.loot.predicates.LootItemConditions.RANDOM_CHANCE;
                        }
                    }).add(LootItem.lootTableItem(Items.EMERALD))).build());
            field.set(manager, replacements);
            var rodState = ModBlocks.RBMK_ROD.get().defaultBlockState().setValue(com.hbm.ntm.block.RBMKColumnBlock.LID,
                    com.hbm.ntm.block.RBMKColumnBlock.LidType.STANDARD);
            var blankState = ModBlocks.RBMK_BLANK.get().defaultBlockState().setValue(com.hbm.ntm.block.RBMKColumnBlock.LID,
                    com.hbm.ntm.block.RBMKColumnBlock.LidType.STANDARD);
            placeLidColumn(level, pos, rodState); placeLidColumn(level, pos.east(), blankState);
            var rod = (RBMKColumnBlockEntity) level.getBlockEntity(pos);
            var fuel = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
            var fuelState = item.getState(fuel); fuelState.setHullHeat(1600); fuelState.setCoreHeat(1600); item.setState(fuel, fuelState);
            check(rod.loadFuelRod(fuel) && rod.wouldTriggerLegacyBreakMeltdown(), "real loaded hot rod is above source break threshold");
            var existingItems = itemIds(level, region);
            var existingDebris = level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.RBMKDebrisEntity.class, region).stream()
                    .map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
            check(rod.triggerLegacyBreakMeltdown(), "real two-column meltdown executes");
            check(!level.getBlockState(pos).is(ModBlocks.RBMK_ROD.get()) && !level.getBlockState(pos.east()).is(ModBlocks.RBMK_BLANK.get()),
                    "meltdown mutates connected rod and blank columns");
            check(lidEvaluations.get() == 0, "real meltdown must never evaluate intact-lid table; evaluations=" + lidEvaluations.get());
            var meltdownItems = newItemEntities(level, region, existingItems);
            check(meltdownItems.isEmpty(), "meltdown must not create intact-lid items; new items="
                    + meltdownItems.stream().map(drop -> drop.getItem() + "@" + drop.position()).toList());
            var debris = level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.RBMKDebrisEntity.class, region).stream()
                    .filter(part -> !existingDebris.contains(part.getUUID())).toList();
            check(debris.stream().filter(part -> part.getDebrisType() == com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.LID).count() == 2,
                    "both source standard lids become debris entities rather than collectible intact lids; debris="
                            + debris.stream().map(part -> part.getDebrisType() + "@" + part.position()).toList());
            BlockPos normal = pos.south(6); placeLidColumn(level, normal, blankState); level.removeBlock(normal, false);
            var drops = newItemEntities(level, region, existingItems);
            check(drops.size() == 1 && drops.get(0).getItem().is(Items.EMERALD), "normal removal resumes current action table after actual meltdown");
            check(lidEvaluations.get() == 1, "normal post-meltdown removal evaluates lid action exactly once");
        } finally {
            field.set(manager, previous); providerField.set(null, previousProvider);
            com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> {
                for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-5, -1, -5), pos.offset(5, 12, 8)))
                    level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            });
            level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, region).stream()
                    .filter(entity -> !(entity instanceof net.minecraft.world.entity.player.Player) && !previousEntities.contains(entity.getUUID()))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidActionLoot")
    public static void rbmkLidTablesCoverScrewCommandCreativeSurvivalAndDummyRemovalOnce(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS); boolean previousRule = rule.get();
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 12, 3));
        var player = helper.makeMockSurvivalPlayer();
        try {
            rule.set(false, level.getServer());
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) replacements.put(new LootDataId<>(LootDataType.TABLE, id("blocks/actions/rbmk_lid")), mode == 1 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                for (var lid : com.hbm.ntm.block.RBMKColumnBlock.LidType.values()) for (int entry = 0; entry < 5; entry++) {
                    if (lid == com.hbm.ntm.block.RBMKColumnBlock.LidType.NONE && entry == 0) continue;
                    var existingItems = itemIds(level, new AABB(pos).inflate(16));
                    var block = (com.hbm.ntm.block.RBMKColumnBlock) ModBlocks.RBMK_BLANK.get();
                    var state = block.defaultBlockState().setValue(com.hbm.ntm.block.RBMKColumnBlock.LID, lid);
                    placeLidColumn(level, pos, state);
                    BlockPos top = com.hbm.ntm.neutron.RBMKStructureDimensions.columnTop(pos);
                    AABB region = new AABB(pos).expandTowards(0, top.getY() - pos.getY(), 0).inflate(2);
                    if (entry == 0) {
                        check(block.onToolUse(level, player, top, Direction.UP, Vec3.atCenterOf(top),
                                com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER), "top dummy screwdriver resolves core");
                        check(level.getBlockState(pos).getValue(com.hbm.ntm.block.RBMKColumnBlock.LID)
                                == com.hbm.ntm.block.RBMKColumnBlock.LidType.NONE, "screw clears installed lid");
                    } else if (entry == 1) level.removeBlock(pos, false);
                    else if (entry < 4) {
                        player.getAbilities().instabuild = entry == 3;
                        block.playerWillDestroy(level, pos, state, player); level.removeBlock(pos, false);
                    } else {
                        var dummy = level.getBlockState(top); dummy.getBlock().playerWillDestroy(level, top, dummy, player);
                        level.removeBlock(top, false);
                    }
                    var drops = newItemEntities(level, new AABB(pos).inflate(16), existingItems);
                    var stacks = drops.stream().map(ItemEntity::getItem).toList();
                    if (mode == 0) {
                        int expected = lid.hasLid() ? 1 : 0;
                        check(total(stacks) == expected && (expected == 0 || countItem(stacks,
                                lid == com.hbm.ntm.block.RBMKColumnBlock.LidType.GLASS ? ModItems.RBMK_LID_GLASS.get() : ModItems.RBMK_LID.get()) == 1),
                                "exactly one source lid independent of creative/gamerule: " + lid + " entry=" + entry);
                    } else assertActionOverride(stacks, mode, "RBMK lid " + entry);
                    check(drops.stream().allMatch(drop -> drop.position().equals(Vec3.atCenterOf(top))), "lid uses current dynamic column top center");
                    drops.forEach(ItemEntity::discard);
                    com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> level.removeBlock(pos, false));
                }
            }
        } finally {
            field.set(manager, previous); rule.set(previousRule, level.getServer());
            com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> level.removeBlock(pos, false));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidActionLoot")
    public static void rbmkMeltdownLidSuppressionIsNestedExceptionSafeAndRestoresNormalRemoval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 12, 3));
        var state = ModBlocks.RBMK_BLANK.get().defaultBlockState().setValue(com.hbm.ntm.block.RBMKColumnBlock.LID,
                com.hbm.ntm.block.RBMKColumnBlock.LidType.STANDARD);
        AABB region = new AABB(pos).inflate(16);
        var existingItems = itemIds(level, region);
        try {
            com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> {
                try {
                    com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> {
                        placeLidColumn(level, pos, state); level.removeBlock(pos, false);
                        throw new IllegalStateException("lid-suppression-test");
                    });
                } catch (IllegalStateException expected) { check(expected.getMessage().equals("lid-suppression-test"), "expected test exception"); }
                placeLidColumn(level, pos, state); level.removeBlock(pos, false);
                check(newItemEntities(level, region, existingItems).isEmpty(), "nested exception cannot enable lids inside outer meltdown scope");
            });
            placeLidColumn(level, pos, state); level.removeBlock(pos, false);
            var drops = newItemEntities(level, region, existingItems);
            check(drops.size() == 1 && drops.get(0).getItem().is(ModItems.RBMK_LID.get()), "normal lid removal restores after scope exits");
            check(drops.get(0).position().equals(Vec3.atCenterOf(com.hbm.ntm.neutron.RBMKStructureDimensions.columnTop(pos))),
                    "restored normal lid uses exact source top-center position");
        } finally {
            com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> level.removeBlock(pos, false));
            newItemEntities(level, region, existingItems).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    private static void placeLidColumn(ServerLevel level, BlockPos pos, BlockState state) {
        var block = (com.hbm.ntm.block.RBMKColumnBlock) state.getBlock();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        check(com.hbm.ntm.multiblock.MultiblockHelper.fillLayout(level, pos, block.getMultiblockLayout(state, level, pos)),
                "complete source RBMK column fixture at " + pos + "; problems="
                        + com.hbm.ntm.multiblock.MultiblockHelper.findLayoutProblems(level, pos, block.getMultiblockLayout(state, level, pos)));
    }

    private static Set<UUID> itemIds(ServerLevel level, AABB region) {
        return level.getEntitiesOfClass(ItemEntity.class, region).stream().map(ItemEntity::getUUID)
                .collect(java.util.stream.Collectors.toSet());
    }

    private static List<ItemEntity> newItemEntities(ServerLevel level, AABB region, Set<UUID> previous) {
        return level.getEntitiesOfClass(ItemEntity.class, region).stream().filter(drop -> !previous.contains(drop.getUUID())).toList();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "documentCoreActionLoot")
    public static void demonCoreGroundActionUsesReplacementAndToolTablesWithoutFallback(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)
                        .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(3)))))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 8, 3))); AABB region = AABB.ofSize(pos, 8, 8, 8);
        var item = (com.hbm.ntm.item.DemonCoreItem) ModItems.DEMON_CORE_OPEN.get();
        try {
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) for (String path : List.of("demon_core_close", "demon_core_tool"))
                    replacements.put(new LootDataId<>(LootDataType.TABLE, id("entities/actions/" + path)), mode == 1 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                ItemEntity carrier = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(item));
                level.addFreshEntity(carrier); carrier.setDeltaMovement(0.03, -0.02, 0.01); carrier.setOnGround(false);
                check(!item.onEntityItemUpdate(carrier.getItem(), carrier) && carrier.getItem().is(item), "airborne core does not evaluate action tables");
                carrier.setOnGround(true);
                check(item.onEntityItemUpdate(carrier.getItem(), carrier), "grounded callback handles core");
                var drops = level.getEntitiesOfClass(ItemEntity.class, region); var stacks = drops.stream().map(ItemEntity::getItem).toList();
                if (mode == 0) check(!carrier.isRemoved() && carrier.getItem().is(ModItems.DEMON_CORE_CLOSED.get())
                        && total(stacks) == 2 && countItem(stacks, ModItems.SCREWDRIVER.get()) == 1, "source closes existing carrier and emits one screwdriver");
                else if (mode == 1) check(carrier.isRemoved() && stacks.isEmpty(), "empty replacement consumes carrier and empty tool table has no fallback");
                else check(!carrier.isRemoved() && carrier.getItem().is(Items.DIAMOND) && carrier.getItem().getCount() == 3
                        && countItem(stacks, Items.DIAMOND) == 6 && countItem(stacks, Items.EMERALD) == 2,
                        "first replacement uses original carrier; all extra replacement and tool pools are delivered");
                check(drops.stream().allMatch(drop -> drop.position().equals(pos)), "source tool and extra outputs use core position");
                if (!carrier.isRemoved()) check(carrier.getDeltaMovement().equals(new Vec3(0.03, -0.02, 0.01)), "replacement preserves carrier motion");
                drops.forEach(ItemEntity::discard);
            }
        } finally { field.set(manager, previous); level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "documentCoreActionLoot")
    public static void telexPrintActionPreservesReceivedLinesAndComposesOverrideFunctions(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var gson = net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create();
        var json = com.google.gson.JsonParser.parseString("""
                {"type":"minecraft:chest","pools":[
                  {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald","functions":[
                    {"function":"minecraft:set_count","count":3},
                    {"function":"minecraft:set_name","name":{"text":"Custom Print"}},
                    {"function":"minecraft:set_nbt","tag":"{sourceProbe:1}"},
                    {"function":"hbm_ntm_rebirth:copy_printed_text"}]}]},
                  {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond"}]}]}
                """);
        var override = net.minecraftforge.common.ForgeHooks.loadLootTable(gson, id("test/telex_override"), json, true);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 8, 3)); AABB region = new AABB(pos).inflate(3);
        var telex = new com.hbm.ntm.api.redstoneoverradio.RTTYTelexState();
        CompoundTag received = new CompoundTag(); received.putString("rx0", "source first");
        received.putString("rx2", "source third"); received.putString("rx4", "source last"); telex.load(received);
        String[] snapshot = telex.rxCopy();
        CompoundTag command = new CompoundTag(); command.putString("cmd", "rxprt");
        try {
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) replacements.put(new LootDataId<>(LootDataType.TABLE, id("blocks/actions/radio_telex_print")),
                        mode == 1 ? LootTable.EMPTY : override);
                field.set(manager, replacements);
                telex.applyControl(command, level, pos);
                var drops = level.getEntitiesOfClass(ItemEntity.class, region); var stacks = drops.stream().map(ItemEntity::getItem).toList();
                if (mode == 1) check(stacks.isEmpty(), "empty print table has no paper fallback");
                else {
                    ItemStack document;
                    if (mode == 0) {
                        check(total(stacks) == 1 && stacks.get(0).is(Items.PAPER), "one default printed page"); document = stacks.get(0);
                        check(document.getHoverName().getString().equals(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.2f77668a9dfb").getString()),
                                "existing Message name bridge preserved");
                    } else {
                        check(total(stacks) == 4 && countItem(stacks, Items.EMERALD) == 3 && countItem(stacks, Items.DIAMOND) == 1, "all override outputs replace paper");
                        document = stacks.stream().filter(stack -> stack.is(Items.EMERALD)).findFirst().orElseThrow();
                        check(document.getTag().getInt("sourceProbe") == 1 && document.getHoverName().getString().equals("Custom Print"),
                                "copy_printed_text preserves earlier name and unrelated NBT");
                    }
                    var lore = document.getTagElement("display").getList("Lore", net.minecraft.nbt.Tag.TAG_STRING);
                    check(lore.size() == 3, "source ignores empty RX lines");
                    var expected = List.of("source first", "source third", "source last");
                    for (int i = 0; i < expected.size(); i++) check(net.minecraft.network.chat.Component.Serializer.fromJson(lore.getString(i))
                            .getString().endsWith(expected.get(i)), "printed RX text/order preserved");
                }
                check(Arrays.equals(telex.rxCopy(), snapshot), "printing never consumes received buffer");
                check(drops.stream().allMatch(drop -> drop.position().equals(new Vec3(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5))), "source print origin");
                drops.forEach(ItemEntity::discard);
            }
        } finally { field.set(manager, previous); level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "vehicleActionLoot")
    public static void boatAndDroneReturnActionsKeepVariantsCargoOffsetsAndOverrideContracts(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 8, 3)));
        var player = helper.makeMockSurvivalPlayer(); player.getAbilities().instabuild = false;
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOENTITYDROPS);
        boolean previousRule = rule.get();
        ItemStack cargo = new ItemStack(Items.GOLD_INGOT, 7); cargo.getOrCreateTag().putString("sourceProbe", "transport-cargo");
        var boatMulti = LootTable.lootTable()
                .withPool(LootPool.lootPool().when(net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition.killedByPlayer())
                        .add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().when(net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition.killedByPlayer())
                        .add(LootItem.lootTableItem(Items.EMERALD))).build();
        try {
            rule.set(false, level.getServer());
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) for (String path : List.of("rubber_boat_return", "delivery_drone_return", "request_drone_return"))
                    replacements.put(new LootDataId<>(LootDataType.TABLE, id("entities/actions/" + path)),
                            mode == 1 ? LootTable.EMPTY : path.equals("rubber_boat_return") ? boatMulti : multi);
                field.set(manager, replacements);
                var boat = ModEntityTypes.RUBBER_BOAT.get().create(level); boat.setPos(pos);
                var captured = new ArrayList<ItemEntity>(); boat.captureDrops(captured);
                boat.hurt(level.damageSources().playerAttack(player), 5);
                check(boat.isRemoved(), "noncreative damage consumes boat");
                var stacks = captured.stream().map(ItemEntity::getItem).toList();
                if (mode == 0) check(total(stacks) == 1 && countItem(stacks, ModItems.BOAT_RUBBER.get()) == 1, "source boat return regardless of entityDrops");
                else assertActionOverride(stacks, mode, "rubber boat");
                check(captured.stream().allMatch(drop -> drop.getY() == boat.getY()), "boat return offset0");
                boat.captureDrops(null); captured.clear();
                player.getAbilities().instabuild = true;
                var creativeBoat = ModEntityTypes.RUBBER_BOAT.get().create(level); creativeBoat.setPos(pos); creativeBoat.captureDrops(captured);
                creativeBoat.hurt(level.damageSources().playerAttack(player), 5);
                check(creativeBoat.isRemoved() && captured.isEmpty(), "creative boat destruction does not evaluate a reward");
                creativeBoat.captureDrops(null); player.getAbilities().instabuild = false;
                for (boolean express : List.of(false, true)) for (boolean chunkLoading : List.of(false, true)) {
                    var drone = ModEntityTypes.DELIVERY_DRONE.get().create(level); drone.setPos(pos); drone.setExpress(express); drone.setChunkLoading(chunkLoading);
                    drone.setCargo(0, cargo); drone.captureDrops(captured);
                    drone.hurt(level.damageSources().generic(), 100);
                    check(!drone.isRemoved() && captured.isEmpty(), "nonplayer cannot collect delivery drone");
                    drone.hurt(level.damageSources().playerAttack(player), 0);
                    check(drone.isRemoved() && captured.stream().allMatch(drop -> drop.getY() == drone.getY() + 1), "delivery consumes before offset1 handoff");
                    stacks = captured.stream().map(ItemEntity::getItem).toList();
                    check(countItem(stacks, Items.GOLD_INGOT) == 7 && stacks.stream().filter(s -> s.is(Items.GOLD_INGOT)).allMatch(s -> ItemStack.matches(s, cargo)),
                            "cargo count/NBT remain existing-stack transport");
                    var returned = stacks.stream().filter(s -> !s.is(Items.GOLD_INGOT)).toList();
                    if (mode == 0) {
                        var expected = chunkLoading ? express ? com.hbm.ntm.item.DroneItem.DroneType.PATROL_EXPRESS_CHUNKLOADING
                                : com.hbm.ntm.item.DroneItem.DroneType.PATROL_CHUNKLOADING
                                : express ? com.hbm.ntm.item.DroneItem.DroneType.PATROL_EXPRESS : com.hbm.ntm.item.DroneItem.DroneType.PATROL;
                        check(total(returned) == 1 && returned.get(0).is(ModItems.DRONE.get())
                                && com.hbm.ntm.item.DroneItem.typeOf(returned.get(0)) == expected, "all four drone variants survive discard");
                    } else assertActionOverride(returned, mode, "delivery drone");
                    int size = captured.size(); drone.hurt(level.damageSources().playerAttack(player), 1);
                    check(captured.size() == size, "duplicate delivery damage cannot return cargo again");
                    drone.captureDrops(null); captured.clear();
                }
                for (int reason = 0; reason < 3; reason++) {
                    var drone = ModEntityTypes.REQUEST_DRONE.get().create(level); drone.setPos(pos);
                    var tag = drone.saveWithoutId(new CompoundTag()); tag.put("held", cargo.save(new CompoundTag())); drone.load(tag);
                    drone.setTarget(pos.x, pos.y - 1, pos.z); drone.captureDrops(captured);
                    if (reason == 0) drone.hurt(level.damageSources().playerAttack(player), 0);
                    else {
                        if (reason == 2) drone.addDock();
                        for (int tick = 0; tick < 8 && !drone.isRemoved(); tick++) drone.tick();
                    }
                    check(drone.isRemoved(), "request return reason " + reason);
                    stacks = captured.stream().map(ItemEntity::getItem).toList();
                    check(countItem(stacks, Items.GOLD_INGOT) == (reason == 1 ? 0 : 7), "empty program discards cargo; hit/failed dock returns it");
                    var returned = stacks.stream().filter(s -> !s.is(Items.GOLD_INGOT)).toList();
                    if (mode == 0) check(total(returned) == 1 && returned.get(0).is(ModItems.DRONE.get())
                            && com.hbm.ntm.item.DroneItem.typeOf(returned.get(0)) == com.hbm.ntm.item.DroneItem.DroneType.REQUEST, "request variant");
                    else assertActionOverride(returned, mode, "request drone");
                    check(captured.stream().allMatch(drop -> drop.getY() == drone.getY() + 1), "all request source paths offset1");
                    int size = captured.size(); drone.hurt(level.damageSources().playerAttack(player), 1);
                    check(captured.size() == size, "duplicate request damage cannot return again");
                    drone.captureDrops(null); captured.clear();
                }
            }
        } finally { field.set(manager, previous); rule.set(previousRule, level.getServer()); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "vehicleActionLoot")
    public static void minecartReturnTablesKeepTwelveVariantsNamesAndCrateContentsWithEntityDropsDisabled(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOENTITYDROPS); boolean previousRule = rule.get();
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        try {
            rule.set(false, level.getServer());
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) for (String path : List.of("minecart_destroy", "crate_cart_destroy"))
                    replacements.put(new LootDataId<>(LootDataType.TABLE, id("entities/actions/" + path)), mode == 1 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                for (var type : List.of(ModEntityTypes.NTM_CART_ORE.get(), ModEntityTypes.NTM_CART_POWDER.get(),
                        ModEntityTypes.NTM_CART_SEMTEX.get(), ModEntityTypes.NTM_CART_DESTROYER.get())) {
                    for (var base : List.of(com.hbm.ntm.entity.cart.NtmMinecartBase.WOOD, com.hbm.ntm.entity.cart.NtmMinecartBase.STEEL,
                            com.hbm.ntm.entity.cart.NtmMinecartBase.PAINTED)) {
                        if (type == ModEntityTypes.NTM_CART_DESTROYER.get() && base == com.hbm.ntm.entity.cart.NtmMinecartBase.WOOD) continue;
                        var cart = type.create(level); cart.setBase(base); cart.setCustomName(net.minecraft.network.chat.Component.literal("Source Cart Name"));
                        var captured = new ArrayList<ItemEntity>(); cart.captureDrops(captured); var expected = cart.getCartItem();
                        cart.destroy(level.damageSources().generic()); check(cart.isRemoved(), "destroy consumes cart");
                        var stacks = captured.stream().map(ItemEntity::getItem).toList();
                        if (mode == 0) check(total(stacks) == 1 && stacks.get(0).is(expected.getItem()) && stacks.get(0).hasCustomHoverName()
                                && stacks.get(0).getHoverName().getString().equals("Source Cart Name"), "base/type identity and name: " + type + " " + base);
                        else assertActionOverride(stacks, mode, "cart");
                        cart.captureDrops(null);
                    }
                }
                var crate = ModEntityTypes.NTM_CART_CRATE.get().create(level);
                ItemStack cargo = new ItemStack(Items.GOLD_INGOT, 7); cargo.getOrCreateTag().putString("sourceProbe", "cart-content");
                crate.items().setStackInSlot(0, cargo); crate.items().setStackInSlot(53, new ItemStack(Items.BREAD, 3));
                crate.setCustomName(net.minecraft.network.chat.Component.literal("Source Crate Name"));
                var captured = new ArrayList<ItemEntity>(); crate.captureDrops(captured); crate.destroy(level.damageSources().generic());
                var stacks = captured.stream().map(ItemEntity::getItem).toList();
                if (mode == 0) {
                    check(total(stacks) == 1 && stacks.get(0).is(ModItems.CART_CRATE.get()), "crate item identity");
                    var tag = stacks.get(0).getTag();
                    check(ItemStack.matches(ItemStack.of(tag.getCompound("slot0")), cargo)
                            && ItemStack.of(tag.getCompound("slot53")).getCount() == 3
                            && stacks.get(0).getHoverName().getString().equals("Source Crate Name"), "crate preserves all indexed cargo NBT and name");
                } else assertActionOverride(stacks, mode, "crate cart");
                crate.captureDrops(null);
            }
            field.set(manager, previous);
            var oversized = ModEntityTypes.NTM_CART_CRATE.get().create(level);
            byte[] payload = new byte[12000]; new java.util.Random(17).nextBytes(payload);
            ItemStack cargo = new ItemStack(Items.GOLD_INGOT); cargo.getOrCreateTag().putByteArray("sourceProbe", payload);
            oversized.items().setStackInSlot(0, cargo); oversized.setCustomName(net.minecraft.network.chat.Component.literal("Oversized Source"));
            check(oversized.hasOversizedDrop(), "real compressed contents exceed source6000-byte bound");
            var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollEntityActionTable(level,
                    id("entities/actions/crate_cart_destroy"), oversized, level.damageSources().generic());
            check(drops.size() == 2 && drops.get(0).is(ModItems.CART_CRATE.get()) && !drops.get(0).hasTag(), "oversize extra plain cart precedes preserved contents");
            check(drops.get(1).hasCustomHoverName() && ItemStack.matches(ItemStack.of(drops.get(1).getTag().getCompound("slot0")), cargo),
                    "oversize still returns source content-carrying cart");
            oversized.discard();
        } finally { field.set(manager, previous); rule.set(previousRule, level.getServer()); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "weaponActionLoot")
    public static void weaponActionsKeepBeheaderFamiliesOwnerAndChainsawCeilingPhysics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 8, 3)));
        AABB region = AABB.ofSize(pos, 8, 8, 8);
        var captured = new ArrayList<ItemEntity>();
        try {
            for (EntityType<?> type : List.of(EntityType.SKELETON, EntityType.WITHER_SKELETON, EntityType.ZOMBIE,
                    EntityType.CREEPER, EntityType.MAGMA_CUBE, EntityType.SLIME, EntityType.COW)) {
                LivingEntity victim = (LivingEntity) type.create(level); victim.setPos(pos); victim.setHealth(0); victim.captureDrops(captured);
                com.hbm.ntm.ability.WeaponAbilities.BEHEADER.onHit(0, weaponContext(level, victim));
                var stacks = captured.stream().map(ItemEntity::getItem).toList();
                if (type == EntityType.SKELETON) check(total(stacks) == 1 && countItem(stacks, Items.SKELETON_SKULL) == 1, "skeleton skull");
                else if (type == EntityType.WITHER_SKELETON) check(total(stacks) == 1 && countItem(stacks, Items.WITHER_SKELETON_SKULL) == 1
                        || total(stacks) == 3 && countItem(stacks, Items.COAL) == 3, "wither branch is exclusive skull or coal");
                else if (type == EntityType.ZOMBIE) check(total(stacks) == 1 && countItem(stacks, Items.ZOMBIE_HEAD) == 1, "zombie head");
                else if (type == EntityType.CREEPER) check(total(stacks) == 1 && countItem(stacks, Items.CREEPER_HEAD) == 1, "creeper head");
                else if (type == EntityType.MAGMA_CUBE) check(total(stacks) == 3 && countItem(stacks, Items.MAGMA_CREAM) == 3, "magma branch excludes inherited slime");
                else if (type == EntityType.SLIME) check(total(stacks) == 3 && countItem(stacks, Items.SLIME_BALL) == 3, "slime output");
                else check(total(stacks) == 5 && countItem(stacks, Items.ROTTEN_FLESH) == 3 && countItem(stacks, Items.BONE) == 2,
                            "fallback emits both independent source stacks");
                check(captured.stream().allMatch(drop -> drop.getY() == pos.y), "beheader offset0");
                victim.captureDrops(null); captured.clear(); victim.discard();
            }
            var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "ability_profile")) {
                @Override public net.minecraft.network.chat.Component getDisplayName() {
                    return net.minecraft.network.chat.Component.literal("Source Display Owner");
                }
            };
            player.setPos(pos); player.setHealth(0); player.captureDrops(captured);
            com.hbm.ntm.ability.WeaponAbilities.BEHEADER.onHit(0, weaponContext(level, player));
            check(captured.size() == 1 && captured.get(0).getItem().is(Items.PLAYER_HEAD)
                    && captured.get(0).getItem().getTag().getString("SkullOwner").equals("Source Display Owner"),
                    "head uses source display name rather than an unrelated profile name");
            player.captureDrops(null); captured.clear(); player.discard();
            for (int abilityLevel = 0; abilityLevel <= 1; abilityLevel++) for (double maxHealth : new double[] {1, 10, 15, 15.01, 20, 30, 30.01, 1024}) {
                var victim = EntityType.COW.create(level); victim.setPos(pos);
                victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(maxHealth);
                victim.setHealth(0); victim.captureDrops(captured);
                com.hbm.ntm.ability.WeaponAbilities.CHAINSAW.onHit(abilityLevel, weaponContext(level, victim));
                int expected = (int) Math.ceil(victim.getMaxHealth() / (abilityLevel == 0 ? 15 : 10));
                check(captured.size() == expected && captured.stream().allMatch(drop -> drop.getItem().is(ModItems.legacyItem("nitra_small").get())
                        && drop.getItem().getCount() == 1 && drop.getY() == pos.y + 1), "individual chainsaw nitra, exact ceiling and source offset1");
                var orbs = level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, region);
                check(orbs.size() == expected && orbs.stream().allMatch(orb -> orb.getValue() == 1), "one source XP orb per original count");
                orbs.forEach(net.minecraft.world.entity.Entity::discard);
                victim.captureDrops(null); captured.clear(); victim.discard();
            }
        } finally {
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, region).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "weaponActionLoot")
    public static void weaponActionTablesMatchSourceIntegerChanceAndCeilingCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var victim = EntityType.ZOMBIE.create(level);
        var params = actionParams(level, victim);
        var table = level.getServer().getLootData().getLootTable(id("entities/actions/weapon_bobble"));
        var seeds = net.minecraft.util.RandomSource.create(0x776561706F6EL);
        for (int health : new int[] {20, 21}) {
            victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(health);
            int successes = 0; Set<Integer> variants = new HashSet<>();
            for (int i = 0; i < 60000; i++) {
                long seed = seeds.nextLong();
                boolean expected = net.minecraft.util.RandomSource.create(seed).nextInt(health > 20 ? 750 : 1000) == 0;
                var drops = table.getRandomItems(params, seed);
                check(!drops.isEmpty() == expected, "bobble exact integer chance and strict health threshold");
                if (expected) {
                    successes++;
                    check(total(drops) == 1 && drops.get(0).is(ModBlocks.legacyBlock("bobblehead").get().asItem()), "one bobble");
                    int variant = drops.get(0).getTag().getInt("Variant");
                    check(variant >= 1 && variant <= 24, "all source non-NONE variants only"); variants.add(variant);
                }
            }
            check(successes > 20 && variants.size() >= 10, "nondegenerate bobble distribution");
        }
        var wither = EntityType.WITHER_SKELETON.create(level);
        var beheader = level.getServer().getLootData().getLootTable(id("entities/actions/weapon_beheader"));
        for (int i = 0; i < 4000; i++) {
            long seed = seeds.nextLong(); boolean skull = net.minecraft.util.RandomSource.create(seed).nextInt(20) == 0;
            var drops = beheader.getRandomItems(actionParams(level, wither), seed);
            check(skull ? total(drops) == 1 && countItem(drops, Items.WITHER_SKELETON_SKULL) == 1
                    : total(drops) == 3 && countItem(drops, Items.COAL) == 3, "one source wither integer roll, exclusive fallback");
        }
        var gson = net.minecraft.world.level.storage.loot.Deserializers.createConditionSerializer().create();
        var context = new LootContext.Builder(params).withOptionalRandomSeed(5).create(null);
        for (int divisor : new int[] {10, 15}) for (double value : new double[] {0, 1, divisor, divisor + 0.01, divisor * 2, 10000}) {
            var json = new com.google.gson.JsonObject(); json.addProperty("type", HbmNtm.MOD_ID + ":ceil_divided");
            json.addProperty("value", value); json.addProperty("divisor", divisor); json.addProperty("maximum", 250);
            var number = gson.fromJson(json, net.minecraft.world.level.storage.loot.providers.number.NumberProvider.class);
            check(number.getInt(context) == Math.min((int) Math.ceil((float) value / divisor), 250), "ceiling division and cap250 at boundaries");
        }
        victim.discard(); wither.discard(); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "weaponActionLoot")
    public static void weaponActionEmptyAndMultipleOverridesPreserveMechanicsAndKillGate(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object previous = field.get(manager);
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 8, 3))); AABB region = AABB.ofSize(pos, 8, 8, 8);
        try {
            for (int mode : new int[] {1, 2}) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                for (String path : List.of("weapon_chainsaw_0", "weapon_chainsaw_1", "weapon_beheader", "weapon_bobble"))
                    replacements.put(new LootDataId<>(LootDataType.TABLE, id("entities/actions/" + path)), mode == 1 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                for (int index = 0; index < 4; index++) {
                    var victim = EntityType.ZOMBIE.create(level); victim.setPos(pos);
                    var captured = new ArrayList<ItemEntity>(); victim.captureDrops(captured);
                    var ability = index < 2 ? com.hbm.ntm.ability.WeaponAbilities.CHAINSAW
                            : index == 2 ? com.hbm.ntm.ability.WeaponAbilities.BEHEADER : com.hbm.ntm.ability.WeaponAbilities.BOBBLE;
                    ability.onHit(index < 2 ? index : 0, weaponContext(level, victim));
                    check(captured.isEmpty(), "living victims cannot produce weapon rewards even with unconditional override");
                    victim.setHealth(0); ability.onHit(index < 2 ? index : 0, weaponContext(level, victim));
                    assertActionOverride(captured.stream().map(ItemEntity::getItem).toList(), mode, "weapon action " + index);
                    var orbs = level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, region);
                    check(orbs.size() == (index < 2 ? 2 : 0), "item table override preserves source XP side effect");
                    orbs.forEach(net.minecraft.world.entity.Entity::discard); victim.captureDrops(null); victim.discard();
                }
            }
        } finally {
            field.set(manager, previous);
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, region).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    private static com.hbm.ntm.ability.WeaponHitContext weaponContext(ServerLevel level, LivingEntity victim) {
        return new com.hbm.ntm.ability.WeaponHitContext(level, null, victim, ItemStack.EMPTY);
    }

    private static LootParams actionParams(ServerLevel level, LivingEntity victim) {
        return new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, victim)
                .withParameter(LootContextParams.ORIGIN, victim.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "defuseActionLoot")
    public static void defuserActionsPreserveThirteenVariantsGamerulesAndDeliveryContracts(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true); Object previous = field.get(manager);
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean previousRule = rule.get();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 7, 3));
        AABB region = new AABB(pos).inflate(4);
        var player = helper.makeMockSurvivalPlayer(); player.getAbilities().instabuild = true;
        ItemStack defuser = new ItemStack(ModItems.DEFUSER.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, defuser);
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        List<String> names = List.of("mine_ap", "mine_he", "mine_shrap", "mine_fat", "mine_naval",
                "charge_dynamite", "charge_miner", "charge_c4", "charge_semtex", "dynamite", "tnt_ntm", "semtex", "c4");
        try {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) for (String name : names) replacements.put(new LootDataId<>(LootDataType.TABLE,
                        id("blocks/actions/" + name + "_defuse")), mode == 1 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                for (boolean doDrops : List.of(false, true)) for (String name : names) {
                    rule.set(doDrops, level.getServer());
                    Block block = ModBlocks.legacyBlock(name).get();
                    BlockState state = block.defaultBlockState();
                    boolean tnt = block instanceof com.hbm.ntm.block.LegacyTntBaseBlock;
                    if (tnt) state = state.setValue(com.hbm.ntm.block.LegacyTntBaseBlock.IGNITE_ON_BREAK, true);
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    check(((com.hbm.ntm.api.block.Toolable) block).onToolUse(level, player, pos, Direction.UP,
                            Vec3.atCenterOf(pos), com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER), "defuser handles " + name);
                    check(level.getBlockState(pos).isAir(), "all tables still remove " + name);
                    var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                    var stacks = drops.stream().map(ItemEntity::getItem).toList();
                    if (mode == 1 || tnt && !doDrops) check(stacks.isEmpty(), "source gamerule/empty table: " + name);
                    else if (mode == 0) check(total(stacks) == 1 && countItem(stacks, block.asItem()) == 1, "one source self-return: " + name);
                    else assertActionOverride(stacks, mode, name);
                    if (!tnt) for (var drop : drops) {
                        check(drop.getX() >= pos.getX() + 0.2D - 1E-6 && drop.getX() <= pos.getX() + 0.8D + 1E-6
                                && drop.getZ() >= pos.getZ() + 0.2D - 1E-6 && drop.getZ() <= pos.getZ() + 0.8D + 1E-6
                                && drop.getY() >= pos.getY() + 1D && drop.getY() <= pos.getY() + 1.2D + 1E-6,
                                "source dismantle position above block: " + name);
                        check(drop.saveWithoutId(new CompoundTag()).getShort("PickupDelay") == 0, "source dismantle has no added pickup delay");
                    }
                    check(defuser.getCount() == 1 && defuser.getDamageValue() == 0, "defuser remains intact");
                    drops.forEach(ItemEntity::discard);
                }
            }
            // A running charge is stopped on the first use; only the next use dismantles it.
            field.set(manager, previous); rule.set(false, level.getServer());
            for (String name : names.stream().filter(n -> n.startsWith("charge_")).toList()) {
                var block = ModBlocks.legacyBlock(name).get(); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var charge = (LegacyChargeBlockEntity) level.getBlockEntity(pos); charge.setStarted(true);
                ((com.hbm.ntm.api.block.Toolable) block).onToolUse(level, player, pos, Direction.UP,
                        Vec3.atCenterOf(pos), com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER);
                check(level.getBlockState(pos).is(block) && !charge.isStarted()
                        && level.getEntitiesOfClass(ItemEntity.class, region).isEmpty(), "first charge use only disarms: " + name);
                ((com.hbm.ntm.api.block.Toolable) block).onToolUse(level, player, pos, Direction.UP,
                        Vec3.atCenterOf(pos), com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER);
                var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                check(level.getBlockState(pos).isAir() && total(drops.stream().map(ItemEntity::getItem).toList()) == 1,
                        "second charge use returns self despite gamerule: " + name);
                drops.forEach(ItemEntity::discard);
            }
        } finally {
            field.set(manager, previous); rule.set(previousRule, level.getServer());
            // A failed fixture must be safely removed without exercising explosive break behavior.
            level.removeBlock(pos, false); level.removeBlock(pos.below(), false);
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorEffectActionLoot")
    public static void armorBangAndRadioboxActionsHonorDefaultsEmptyAndMultiplePoolOverrides(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        Object previous = field.get(manager);
        var mobRule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT);
        var blockRule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean previousMob = mobRule.get(), previousBlock = blockRule.get();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 8, 3));
        AABB region = new AABB(pos).inflate(4);
        var multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        try {
            mobRule.set(false, level.getServer()); blockRule.set(false, level.getServer());
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) for (String path : List.of("entities/actions/armor_ink", "entities/actions/armor_defuse",
                        "entities/actions/bang_cow", "blocks/actions/radiobox_remove"))
                    replacements.put(new LootDataId<>(LootDataType.TABLE, id(path)), mode == 1 ? LootTable.EMPTY : multi);
                field.set(manager, replacements);
                var cow = EntityType.COW.create(level);
                cow.setPos(Vec3.atCenterOf(pos));
                var captured = new ArrayList<ItemEntity>(); cow.captureDrops(captured);
                long successSeed = 0;
                while (net.minecraft.util.RandomSource.create(successSeed).nextInt(10) != 0) successSeed++;
                cow.getRandom().setSeed(successSeed);
                var event = new net.minecraftforge.event.entity.living.LivingHurtEvent(cow, level.damageSources().generic(), 7);
                ((com.hbm.ntm.armor.ArmorModItems.Ink) ModItems.INK.get()).onArmorModHurt(event, ItemStack.EMPTY, ItemStack.EMPTY);
                check(event.getAmount() == 0, "ink proc still nullifies damage with any output table");
                var stacks = captured.stream().map(ItemEntity::getItem).toList();
                if (mode == 0) {
                    var flowers = Set.of(Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM, Items.AZURE_BLUET,
                            Items.RED_TULIP, Items.ORANGE_TULIP, Items.WHITE_TULIP, Items.PINK_TULIP, Items.OXEYE_DAISY);
                    check(stacks.stream().filter(stack -> flowers.contains(stack.getItem())).mapToInt(ItemStack::getCount).sum() == 1
                            && total(stacks) == 1 + countItem(stacks, Items.DANDELION), "ink has one red-flower variant plus optional yellow flower");
                } else assertActionOverride(stacks, mode, "ink");
                check(captured.stream().allMatch(drop -> drop.getY() == cow.getY() + 1), "ink source offset1");
                cow.captureDrops(null); captured.clear(); cow.discard();

                var creeper = EntityType.CREEPER.create(level); creeper.setPos(Vec3.atCenterOf(pos));
                CompoundTag charged = creeper.saveWithoutId(new CompoundTag()); charged.putBoolean("powered", true); creeper.load(charged);
                check(creeper.isPowered(), "charged fixture"); creeper.captureDrops(captured);
                float health = creeper.getHealth();
                check(com.hbm.ntm.armor.ArmorModItems.Defuser.defuse(creeper, null, true), "null-actor source magic defuse succeeds");
                check(!creeper.isPowered() && creeper.getSwellDir() == -1, "defuse clears charged state and swell");
                check(creeper.getHealth() == health - 1 && creeper.getPersistentData().getBoolean("hfr_defused"), "source damage and persistent tag");
                stacks = captured.stream().map(ItemEntity::getItem).toList();
                if (mode == 0) check(total(stacks) == 1 && countItem(stacks, ModItems.legacyItem("safety_fuse").get()) == 1, "one source safety fuse");
                else assertActionOverride(stacks, mode, "defuse");
                int count = captured.size();
                check(!com.hbm.ntm.armor.ArmorModItems.Defuser.defuse(creeper, null, true)
                        && captured.size() == count && creeper.getHealth() == health - 1, "removed swell goal prevents repeat rewards/damage");
                charged = creeper.saveWithoutId(new CompoundTag()); charged.putBoolean("powered", true); creeper.load(charged);
                check(!com.hbm.ntm.armor.ArmorModItems.Defuser.defuse(creeper, null, false) && !creeper.isPowered(),
                        "source charged reset also occurs without a remaining swell goal");
                creeper.captureDrops(null); captured.clear(); creeper.discard();

                for (var type : List.of(EntityType.COW, EntityType.MOOSHROOM)) for (boolean baby : List.of(false, true)) {
                    var target = type.create(level); target.setPos(Vec3.atCenterOf(pos)); target.setBaby(baby);
                    new com.hbm.ntm.effect.BangMobEffect().applyEffectTick(target, 0);
                    check(target.isRemoved(), "Bang consumes cow");
                    // Forge's real death flow owns and clears its own capture list before the action.
                    var cheeseDrops = level.getEntitiesOfClass(ItemEntity.class, region);
                    stacks = cheeseDrops.stream().map(ItemEntity::getItem).toList();
                    if (mode == 0) check(total(stacks) == (baby ? 10 : 3) && countItem(stacks, ModItems.CHEESE.get()) == (baby ? 10 : 3),
                            "source cheese count including Mooshroom: " + type + " baby=" + baby);
                    else assertActionOverride(stacks, mode, "Bang cow");
                    check(cheeseDrops.stream().allMatch(drop -> drop.getY() == target.getY() + 1), "Bang offset1");
                    cheeseDrops.forEach(ItemEntity::discard);
                }
                for (boolean infinite : List.of(false, true)) {
                    level.setBlock(pos, ModBlocks.RADIOBOX.get().defaultBlockState(), Block.UPDATE_ALL);
                    ((RadioboxBlockEntity) level.getBlockEntity(pos)).setInfinite(infinite);
                    level.removeBlock(pos, false);
                    var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                    stacks = drops.stream().map(ItemEntity::getItem).toList();
                    if (mode == 0) check(total(stacks) == (infinite ? 1 : 0)
                            && countItem(stacks, ModItems.BATTERY_SPARK.get()) == (infinite ? 1 : 0), "snapshot tests infinite before BE removal");
                    else assertActionOverride(stacks, mode, "radiobox removal");
                    check(drops.stream().allMatch(drop -> drop.position().equals(Vec3.atCenterOf(pos))), "radiobox center independent of doTileDrops");
                    drops.forEach(ItemEntity::discard);
                }
            }
        } finally {
            field.set(manager, previous);
            mobRule.set(previousMob, level.getServer()); blockRule.set(previousBlock, level.getServer());
            if (level.getBlockEntity(pos) instanceof RadioboxBlockEntity box) box.setInfinite(false);
            level.removeBlock(pos, false); level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    private static void assertActionOverride(List<ItemStack> stacks, int mode, String source) {
        if (mode == 1) check(stacks.isEmpty(), "empty action table has no fallback: " + source);
        else check(total(stacks) == 2 && countItem(stacks, Items.DIAMOND) == 1 && countItem(stacks, Items.EMERALD) == 1,
                "all replacement pools delivered without Java defaults: " + source);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorEffectActionLoot")
    public static void inkLootPreservesIndependentYellowChanceAndNineFlowerWeights(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var entity = EntityType.COW.create(level);
        var params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, entity.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        var table = level.getServer().getLootData().getLootTable(id("entities/actions/armor_ink"));
        var red = List.of(Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM, Items.AZURE_BLUET, Items.RED_TULIP,
                Items.ORANGE_TULIP, Items.WHITE_TULIP, Items.PINK_TULIP, Items.OXEYE_DAISY);
        int yellow = 0; int[] frequencies = new int[9];
        var seeds = net.minecraft.util.RandomSource.create(0x696E6B5F6C6F6F74L);
        for (int i = 0; i < 9000; i++) {
            var drops = table.getRandomItems(params, seeds.nextLong());
            int redCount = 0;
            for (int j = 0; j < red.size(); j++) { int count = countItem(drops, red.get(j)); frequencies[j] += count; redCount += count; }
            int dandelion = countItem(drops, Items.DANDELION); yellow += dandelion;
            check(redCount == 1 && dandelion <= 1 && total(drops) == redCount + dandelion, "independent optional yellow and mandatory one red");
        }
        check(yellow > 750 && yellow < 1050, "source one-in-ten yellow flower frequency: " + yellow);
        for (int count : frequencies) check(count > 850 && count < 1150, "all nine red variants equal weight: " + Arrays.toString(frequencies));
        entity.discard(); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "actionLoot")
    public static void actionLootPigeonBurstAndPlasticBagPreserveSourceDelivery(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT);
        boolean previous = rule.get();
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 7, 3)));
        AABB region = AABB.ofSize(pos, 8, 8, 8);
        try {
            rule.set(false, level.getServer());
            var pigeon = ModEntityTypes.PIGEON.get().create(level);
            pigeon.setPos(pos);
            check(pigeon.hurt(level.damageSources().generic(), pigeon.getMaxHealth() * 2), "burst handles strong damage");
            check(pigeon.isRemoved(), "burst consumes pigeon without ordinary death loot");
            var feathers = level.getEntitiesOfClass(ItemEntity.class, region);
            check(feathers.size() == 10, "ten independent feather carriers even with doMobLoot disabled");
            Vec3 center = pos.add(0, pigeon.getBbHeight() / 2.0D, 0);
            for (var feather : feathers) {
                check(feather.getItem().is(Items.FEATHER) && feather.getItem().getCount() == 1, "one feather per roll");
                Vec3 offset = feather.position().subtract(center);
                check(Math.abs(offset.length() - 1) < 1.0E-6, "source normalized one-block burst offset");
                check(feather.getDeltaMovement().distanceTo(offset.scale(0.5D)) < 1.0E-6, "source half-speed burst");
            }
            feathers.forEach(ItemEntity::discard);
            var bag = ModEntityTypes.PLASTIC_BAG.get().create(level);
            bag.setPos(pos);
            var captured = new ArrayList<ItemEntity>();
            bag.captureDrops(captured);
            ItemStack payload = new ItemStack(Items.DIAMOND, 3);
            payload.getOrCreateTag().putString("sourceProbe", "buoyant-capture");
            var drop = bag.spawnAtLocation(payload, 0.75F);
            check(drop instanceof com.hbm.ntm.entity.item.BuoyantItemEntity && captured.size() == 1,
                    "public callback captures a buoyant carrier for any stack");
            check(ItemStack.matches(drop.getItem(), payload) && drop.getY() == pos.y + 0.75D,
                    "callback preserves count, NBT and offset");
            check(drop.saveWithoutId(new CompoundTag()).getShort("PickupDelay") == 10, "legacy pickup delay");
            check(drop.getDeltaMovement().y == 0.2D && Math.abs(drop.getDeltaMovement().x) <= 0.1D
                    && Math.abs(drop.getDeltaMovement().z) <= 0.1D, "position constructor restores initial throw");
            check(drop.lifespan == payload.getEntityLifespan(level), "Forge stack lifespan preserved");
            check(bag.spawnAtLocation(ItemStack.EMPTY, 2) == null && captured.size() == 1, "empty stack has no carrier");
            check(bag.hurt(level.damageSources().generic(), 0), "even zero damage handles plastic bag");
            check(bag.isRemoved() && captured.size() == 2 && captured.get(1).getItem().is(ModItems.PLASTIC_BAG.get())
                    && captured.get(1).getItem().getCount() == 1, "hurt shares captured buoyant delivery");
            check(level.getEntitiesOfClass(ItemEntity.class, region).isEmpty(), "capture never also spawns in world");
            bag.captureDrops(null);
        } finally {
            rule.set(previous, level.getServer());
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "actionLoot")
    public static void actionLootCrashedBombDefuseUsesFourSourceMaterialBranches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 6, 3));
        var player = helper.makeMockSurvivalPlayer();
        player.getAbilities().instabuild = true;
        ItemStack defuser = new ItemStack(ModItems.DEFUSER.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, defuser);
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean previous = rule.get();
        var block = (com.hbm.ntm.block.CrashedBombBlock) ModBlocks.CRASHED_BOMB.get();
        try {
            rule.set(false, level.getServer());
            for (var type : com.hbm.ntm.block.CrashedBombType.values()) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.CrashedBombBlock.TYPE, type);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                check(Block.getDrops(state, level, pos, level.getBlockEntity(pos)).isEmpty(), "ordinary break remains empty");
                block.use(state, level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                check(level.getBlockState(pos).isAir(), "defuse consumes crashed bomb");
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
                var stacks = drops.stream().map(ItemEntity::getItem).toList();
                int tnt = switch (type) { case CONVENTIONAL -> 16; case NUKE, SALTED -> 8; default -> 0; };
                int plutonium = switch (type) { case NUKE -> 4; case SALTED -> 2; default -> 0; };
                check(countItem(stacks, ModItems.legacyItem("ball_tnt").get()) == tnt, "source TNT count: " + type);
                check(countItem(stacks, ModItems.legacyItem("billet_plutonium").get()) == plutonium, "source plutonium: " + type);
                check(countItem(stacks, ModItems.COBALT_INGOT.get()) == (type == com.hbm.ntm.block.CrashedBombType.SALTED ? 12 : 0), "source cobalt");
                check(countItem(stacks, ModItems.legacyItem("egg_balefire_shard").get())
                        == (type == com.hbm.ntm.block.CrashedBombType.BALEFIRE ? 1 : 0), "source balefire shard");
                check(total(stacks) == tnt + plutonium + (type == com.hbm.ntm.block.CrashedBombType.SALTED ? 12 : 0)
                        + (type == com.hbm.ntm.block.CrashedBombType.BALEFIRE ? 1 : 0), "no extra branch outputs");
                check(drops.stream().allMatch(drop -> drop.position().equals(Vec3.atCenterOf(pos))), "source centered delivery");
                check(defuser.getCount() == 1 && defuser.getDamageValue() == 0, "defuser is not consumed or damaged");
                drops.forEach(ItemEntity::discard);
            }
        } finally {
            rule.set(previous, level.getServer());
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "actionLoot")
    public static void actionLootEmptyAndMultiOutputOverridesTakeEffectAtRealEntrypoints(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        Object previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 7, 3));
        AABB region = new AABB(pos).inflate(4);
        var player = helper.makeMockSurvivalPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(ModItems.DEFUSER.get()));
        var override = LootTable.lootTable()
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build();
        var toolCondition = net.minecraft.world.level.storage.loot.predicates.MatchTool.toolMatches(
                net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(ModItems.DEFUSER.get()));
        var blockOverride = LootTable.lootTable()
                .withPool(LootPool.lootPool().when(toolCondition).add(LootItem.lootTableItem(Items.EMERALD)))
                .withPool(LootPool.lootPool().when(toolCondition).add(LootItem.lootTableItem(Items.DIAMOND))).build();
        try {
            field.set(manager, replacements);
            for (var table : List.of(LootTable.EMPTY, override)) {
                for (String path : List.of("entities/actions/pigeon_burst", "entities/actions/plastic_bag_hurt",
                        "blocks/actions/crashed_bomb_defuse")) {
                    replacements.put(new LootDataId<>(LootDataType.TABLE, id(path)),
                            path.startsWith("blocks/") && table != LootTable.EMPTY ? blockOverride : table);
                    if (path.endsWith("pigeon_burst")) {
                        var pigeon = ModEntityTypes.PIGEON.get().create(level);
                        pigeon.setPos(Vec3.atCenterOf(pos));
                        pigeon.hurt(level.damageSources().generic(), pigeon.getMaxHealth() * 2);
                        check(pigeon.isRemoved(), "empty or overridden burst still consumes pigeon");
                    } else if (path.endsWith("plastic_bag_hurt")) {
                        var bag = ModEntityTypes.PLASTIC_BAG.get().create(level);
                        bag.setPos(Vec3.atCenterOf(pos));
                        bag.hurt(level.damageSources().generic(), 0);
                        check(bag.isRemoved(), "empty or overridden hurt still consumes bag");
                    } else {
                        var block = ModBlocks.CRASHED_BOMB.get();
                        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                        block.use(level.getBlockState(pos), level, pos, player, net.minecraft.world.InteractionHand.OFF_HAND,
                                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                        check(level.getBlockState(pos).isAir(), "empty or overridden defuse still consumes block");
                    }
                    var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                    if (table == LootTable.EMPTY) check(drops.isEmpty(), "empty table has no fallback: " + path);
                    else {
                        var stacks = drops.stream().map(ItemEntity::getItem).toList();
                        check(total(stacks) == 2 && countItem(stacks, Items.EMERALD) == 1
                                && countItem(stacks, Items.DIAMOND) == 1, "both replacement pools delivered: " + path);
                        if (path.endsWith("plastic_bag_hurt")) check(drops.stream().allMatch(
                                drop -> drop instanceof com.hbm.ntm.entity.item.BuoyantItemEntity), "override retains buoyant carrier");
                    }
                    drops.forEach(ItemEntity::discard);
                }
            }
        } finally {
            field.set(manager, previous);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "actionLoot")
    public static void buoyantItemTicksMatchSourceWaterMetadataAndModernBasePhysics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 6, 3));
        var water = Blocks.WATER.defaultBlockState();
        var waterlogged = Blocks.OAK_SLAB.defaultBlockState().setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true);
        try {
            for (BlockState state : List.of(water, water.setValue(LiquidBlock.LEVEL, 3),
                    water.setValue(LiquidBlock.LEVEL, 8), Blocks.AIR.defaultBlockState(), waterlogged)) {
                for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)))
                    level.setBlock(cell, state, Block.UPDATE_CLIENTS);
                var buoyant = new com.hbm.ntm.entity.item.BuoyantItemEntity(level,
                        pos.getX() + 0.5D, pos.getY() + 0.65D, pos.getZ() + 0.5D, new ItemStack(Items.FEATHER));
                var vanilla = new ItemEntity(level, buoyant.getX(), buoyant.getY(), buoyant.getZ(), new ItemStack(Items.FEATHER));
                for (var item : List.of(buoyant, vanilla)) {
                    item.setNoGravity(true);
                    item.setDeltaMovement(0, -0.02D, 0);
                    item.tick();
                }
                boolean floats = state.getBlock() instanceof LiquidBlock && state.getValue(LiquidBlock.LEVEL) < 8;
                double extra = buoyant.getDeltaMovement().y - vanilla.getDeltaMovement().y;
                check(Math.abs(extra - (floats ? 0.045D * 0.98D : 0)) < 1.0E-6,
                        "source water metadata force before shared vanilla tick: " + state + " extra=" + extra);
                buoyant.discard(); vanilla.discard();
            }
        } finally {
            for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)))
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityRecipeIngredientsAndBismoidAlternativesAreAvailable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String name : List.of("parts/photo_panel", "parts/catalytic_converter", "parts/powder_fertilizer_from_ash",
                "parts/powder_fertilizer_from_calcium", "blocks/spotlight_fluoro", "weapon/custom_fall",
                "parts/pellet_gas", "assembly_machine/x_satellite_death_ray")) {
            var recipe = level.getRecipeManager().byKey(id(name)).orElseThrow(() -> new AssertionError("Missing recipe " + name));
            recipe.getIngredients().stream().filter(ingredient -> ingredient != net.minecraft.world.item.crafting.Ingredient.EMPTY)
                    .forEach(ingredient -> check(ingredient.getItems().length > 0, "Empty ingredient in " + name + ": " + ingredient.toJson()));
        }
        for (String name : List.of("circuits/pcb", "any/ash", "dusts/calcium", "ingots/mercury", "plates/dineutronium")) {
            check(net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM,
                    new ResourceLocation("forge", name))).orElseThrow().size() > 0, "Missing published tag " + name);
        }
        var bismoid = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "ingots/any_bismoid"));
        check(new ItemStack(ModItems.legacyItem("ingot_bismuth").get()).is(bismoid), "Bismuth must be accepted");
        check(new ItemStack(ModItems.legacyItem("ingot_arsenic").get()).is(bismoid), "Arsenic must be accepted");
        var recipe = level.getRecipeManager().byKey(id("assembly_machine/x_satellite_death_ray")).orElseThrow();
        var assembly = (com.hbm.ntm.recipe.GenericMachineRecipe) recipe;
        check(assembly.getIngredients().stream().anyMatch(i -> i.test(new ItemStack(ModItems.legacyItem("billet_pu_mix").get()))),
                "PURG means PlutoniumRG, not PurpleGold");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityTrackerUnitsAndGlyphidSoundMatchSource(GameTestHelper helper) {
        for (EntityType<?> type : List.of(ModEntityTypes.NUKE_EXPLOSION_MK5.get(), ModEntityTypes.FALLOUT_RAIN.get(),
                ModEntityTypes.CLOUD_SOLINIUM.get(), ModEntityTypes.DIGAMMA_SPEAR.get(), ModEntityTypes.FALLING_NUKE.get(),
                ModEntityTypes.LEGACY_PRIMED_EXPLOSIVE.get(), ModEntityTypes.AIRSTRIKE_BOMBLET.get())) {
            check(type.clientTrackingRange() == 63, "1000 legacy blocks must map to 63 chunks: " + type);
        }
        for (EntityType<?> type : List.of(ModEntityTypes.BULLET_PROJECTILE.get(), ModEntityTypes.DYNAMITE_STICK.get(),
                ModEntityTypes.DISPERSER_CANISTER.get())) check(type.clientTrackingRange() == 16, "250 blocks => 16 chunks");
        check(!ModEntityTypes.BULLET_PROJECTILE.get().trackDeltas(), "Legacy MK3/MK4 velocity updates disabled");
        check(ModEntityTypes.C130.get().clientTrackingRange() == 16, "Preserve C130 factory 250-block override");
        for (Block block : List.of(ModBlocks.GLYPHID_BASE.get(), ModBlocks.GLYPHID_SPAWNER.get())) {
            SoundType sound = block.defaultBlockState().getSoundType();
            check(sound.getVolume() == 0.5F && sound.getPitch() == 1, "Flesh source volume/pitch");
            check(sound.getBreakSound() == ModSounds.BLOCK_FLESH.get() && sound.getPlaceSound() == ModSounds.BLOCK_FLESH.get()
                    && sound.getStepSound() == ModSounds.BLOCK_FLESH.get(), "Source flesh event for place/break/step");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityDispenserFiresAllThreeWeaponsInEveryDirection(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 4, 2));
        var accessor = DispenserBlock.class.getDeclaredMethod("getDispenseMethod", ItemStack.class);
        accessor.setAccessible(true);
        for (Direction facing : Direction.values()) {
            level.setBlock(pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing), Block.UPDATE_ALL);
            for (Item item : List.of(ModItems.GRENADE_UNIVERSAL.get(), ModItems.STICK_DYNAMITE.get(), ModItems.STICK_DYNAMITE_FISHING.get())) {
                ItemStack stack = new ItemStack(item, 2);
                stack.getOrCreateTag().putInt("shell", UniversalGrenadeItem.Shell.FRAG.ordinal());
                stack.getOrCreateTag().putString("sourceProbe", "retained");
                ItemStack original = stack.copyWithCount(1);
                DispenseItemBehavior behavior = (DispenseItemBehavior) accessor.invoke(Blocks.DISPENSER, stack);
                ItemStack remaining = behavior.dispense(new BlockSourceImpl(level, pos), stack);
                check(remaining.getCount() == 1, "Exactly one item consumed");
                var projectiles = level.getEntitiesOfClass(DynamiteStickEntity.class, new AABB(pos).inflate(3));
                check(projectiles.size() == 1, "Dispenser must spawn a live grenade, not an ItemEntity");
                var grenade = projectiles.get(0);
                check(ItemStack.isSameItemSameTags(grenade.getItem(), original), "Weapon identity/NBT retained");
                check(grenade.getOwner() == null && grenade.getLegacyTimer() == 0, "Ownerless fresh fuse");
                if (item == ModItems.GRENADE_UNIVERSAL.get()) {
                    Vec3 expected = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ())
                            .scale(UniversalGrenadeItem.getShell(original).yeetForce());
                    check(grenade.getDeltaMovement().distanceToSqr(expected) < 1E-12, "Source exact shell velocity");
                    check(grenade.position().distanceToSqr(Vec3.atCenterOf(pos).add(expected.normalize().scale(0.75))) < 1E-12,
                            "Source 0.75-block spawn offset");
                } else check(grenade.getDeltaMovement().length() > 0.5, "Projectile dispenser applies launch velocity");
                grenade.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityLootQueriesPreserveInventoryAndPersistentState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (String name : PERSISTENT) {
            Block block = ModBlocks.legacyBlock(name).get();
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            BlockEntity be = level.getBlockEntity(pos);
            check(be instanceof HbmPersistentBlockState, "Persistent owner " + name);
            if (be instanceof HbmEnergyBlockEntity energy) energy.setPower(1234);
            if (be instanceof FluidTankBlockEntity tank) {
                tank.getTank().setTankType(HbmFluids.WATER);
                tank.getTank().setFill(1234);
            }
            CompoundTag expected = new CompoundTag();
            ((HbmPersistentBlockState) be).writePersistentState(expected);
            for (int attempt = 0; attempt < 3; attempt++) {
                var drops = Block.getDrops(level.getBlockState(pos), level, pos, be);
                check(drops.size() == 1 && drops.get(0).getCount() == 1 && drops.get(0).is(block.asItem()), "One block drop " + name);
                if (!expected.isEmpty()) check(expected.equals(drops.get(0).getOrCreateTag().getCompound("persistent")),
                        "Persistent payload loss in " + name);
            }
            level.removeBlock(pos, false);
        }
        for (Block block : List.of(ModBlocks.MACHINE_EXCAVATOR.get(), ModBlocks.BARREL_STEEL.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            BlockEntity be = level.getBlockEntity(pos);
            var items = be instanceof ExcavatorBlockEntity excavator ? excavator.getItems() : ((FluidBarrelBlockEntity) be).getItems();
            ItemStack stored = new ItemStack(Items.DIAMOND, 7);
            stored.getOrCreateTag().putString("proof", "must survive query");
            items.setStackInSlot(0, stored.copy());
            for (int attempt = 0; attempt < 4; attempt++) {
                Block.getDrops(block.defaultBlockState(), level, pos, be);
                check(ItemStack.matches(items.getStackInSlot(0), stored), "Drop query consumed inventory");
            }
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
            level.destroyBlock(pos, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4));
            check(drops.stream().filter(e -> e.getItem().is(Items.DIAMOND)).mapToInt(e -> e.getItem().getCount()).sum() == 7,
                    "Real removal must release inventory exactly once");
            check(drops.stream().filter(e -> e.getItem().is(block.asItem())).mapToInt(e -> e.getItem().getCount()).sum() == 1,
                    "Real removal must release one machine");
            drops.forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityEntityLootKeepsSourceRangesAndConditions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        ItemStack old = player.getMainHandItem().copy();
        try {
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.enchant(Enchantments.MOB_LOOTING, 3);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
            var gold = ModEntityTypes.GOLD_CREEPER.get().create(level);
            Set<Integer> hitCounts = new HashSet<>();
            for (int i = 0; i < 256; i++) {
                var plain = roll(gold, null);
                check(total(plain) == 3, "Unhit gold creeper drops exactly 3 crystals");
                check(plain.stream().allMatch(s -> s.is(ModItems.legacyItem("crystal_gold").get())), "Only gold crystals");
                int hit = total(roll(gold, player));
                check(hit >= 5 && hit <= 16, "Gold source 5+nextInt(6+looting*2)");
                hitCounts.add(hit);
                var volatileDrops = roll(ModEntityTypes.VOLATILE_CREEPER.get().create(level), null);
                int sulfur = countItem(volatileDrops, ModItems.legacyItem("sulfur").get());
                int tnt = countItem(volatileDrops, ModItems.legacyItem("stick_tnt").get());
                check(sulfur >= 2 && sulfur <= 4 && tnt >= 1 && tnt <= 2, "Independent volatile creeper pools");
            }
            check(hitCounts.size() == 12, "All gold count outcomes retain reachability");
            EntityPigeon pigeon = ModEntityTypes.PIGEON.get().create(level);
            pigeon.setFat(true);
            pigeon.setSecondsOnFire(10);
            for (int i = 0; i < 64; i++) {
                var drops = roll(pigeon, player);
                check(countItem(drops, Items.COOKED_CHICKEN) == 3 && countItem(drops, Items.CHICKEN) == 0, "Fat burning pigeon meat");
                check(countItem(drops, Items.FEATHER) <= 5, "Pigeon feathers: nextInt(3)+nextInt(1+looting)");
            }
            var rad = ModEntityTypes.RAD_BEAST.get().create(level);
            check(roll(rad, null).isEmpty(), "RADBeast requires recent player hit");
            for (int i = 0; i < 64; i++) {
                var drops = roll(rad, player);
                check(countItem(drops, ModItems.legacyItem("nugget_polonium").get()) == 3, "RADBeast looting polonium");
                check(total(drops) >= 4 && total(drops) <= 6, "RADBeast 1..3 dry fuel rods plus looting");
            }
            check(roll(ModEntityTypes.GLYPHID_NUCLEAR.get().create(level), player).isEmpty(), "No nuclear Glyphid rewards");
        } finally { player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, old); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityLootUsesCurrentServerTablesAndAllowsEmptyOverrides(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        Field field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        Object previous = field.get(manager);
        @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        try {
            for (String name : PERSISTENT) {
                Block block = ModBlocks.legacyBlock(name).get();
                replacements.put(new LootDataId<>(LootDataType.TABLE, block.getLootTable()), LootTable.EMPTY);
            }
            var gold = ModEntityTypes.GOLD_CREEPER.get().create(level);
            replacements.put(new LootDataId<>(LootDataType.TABLE, gold.getLootTable()), LootTable.EMPTY);
            field.set(manager, Collections.unmodifiableMap(replacements));
            for (String name : PERSISTENT) {
                Block block = ModBlocks.legacyBlock(name).get();
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                check(Block.getDrops(block.defaultBlockState(), level, pos, level.getBlockEntity(pos)).isEmpty(),
                        "Empty override bypassed for " + name);
                level.removeBlock(pos, false);
            }
            check(roll(gold, null).isEmpty(), "Entity has no hardcoded fallback after override");
            replacements.put(new LootDataId<>(LootDataType.TABLE, gold.getLootTable()), LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build());
            check(countItem(roll(gold, null), Items.EMERALD) == 1, "Replacement resolved immediately, no cached LootTable");
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    private static List<ItemStack> roll(LivingEntity entity, FakePlayer player) {
        return roll(entity, player, 0L);
    }

    private static List<ItemStack> roll(LivingEntity entity, FakePlayer player, long seed) {
        ServerLevel level = (ServerLevel) entity.level();
        var source = player == null ? level.damageSources().generic() : level.damageSources().playerAttack(player);
        var builder = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, entity.position()).withParameter(LootContextParams.DAMAGE_SOURCE, source);
        if (player != null) builder.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .withParameter(LootContextParams.KILLER_ENTITY, player).withParameter(LootContextParams.DIRECT_KILLER_ENTITY, player);
        return level.getServer().getLootData().getLootTable(entity.getLootTable()).getRandomItems(builder.create(LootContextParamSets.ENTITY), seed)
                .stream().filter(stack -> !stack.isEmpty()).toList();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityManualContainerRemovalKeepsPayloadAndHonorsTables(GameTestHelper helper) throws Exception {
        try (var configScope = new CommonConfigScope()) {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
            var field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                    .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                    .findFirst().orElseThrow();
            field.setAccessible(true);
            var manager = level.getServer().getLootData();
            Object original = field.get(manager);
            var config = com.hbm.ntm.config.ServerConfig.CRATE_KEEP_CONTENTS;
            boolean oldConfig = config.get();
            try {
                for (String name : List.of("crate_iron", "crate_steel", "crate_desh", "crate_tungsten", "safe", "mass_storage",
                        "pneumatic_storage_mono", "pneumatic_storage_clutter", "vending_machine", "crate_supply")) {
                    Block block = ModBlocks.legacyBlock(name).get();
                    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                    var be = level.getBlockEntity(pos);
                    ItemStack content = new ItemStack(Items.DIAMOND, 7);
                    content.getOrCreateTag().putString("proof", "preserved");
                    ItemStack expected = null;
                    if (be instanceof StorageCrateBlockEntity crate) { crate.getItems().setStackInSlot(0, content); expected = crate.createDroppedStack(); }
                    if (be instanceof MassStorageBlockEntity mass) { mass.items().setStackInSlot(0, content); expected = mass.createDroppedStack(); }
                    if (be instanceof PneumaticStorageClutterBlockEntity clutter) { clutter.getItems().setStackInSlot(0, content); expected = clutter.createDroppedStack(block.asItem()); }
                    if (be instanceof PneumaticStorageMonoBlockEntity mono) expected = mono.createDroppedStack(block.asItem());
                    if (be instanceof SupplyCrateBlockEntity supply) { supply.addItems(List.of(content)); expected = supply.createDroppedStack(); }
                    config.set(true);
                    var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollRemovalTable(level, pos, block.defaultBlockState(), null);
                    check(drops.size() == 1 && drops.get(0).is(block.asItem()), "Manual table output " + name);
                    if (expected != null) check(ItemStack.isSameItemSameTags(drops.get(0), expected), "Manual container payload " + name);
                    if (be instanceof StorageCrateBlockEntity || be instanceof MassStorageBlockEntity) {
                        config.set(false);
                        drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollRemovalTable(level, pos, block.defaultBlockState(), null);
                        check(drops.size() == 1 && !drops.get(0).hasTag(), "No preservation when CRATE_KEEP_CONTENTS false");
                    }
                    @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) original);
                    replacement.put(new LootDataId<>(LootDataType.TABLE, block.getLootTable()), LootTable.EMPTY);
                    field.set(manager, replacement);
                    check(com.hbm.ntm.itempool.HbmItemPoolRegistry.rollRemovalTable(level, pos, block.defaultBlockState(), null).isEmpty(),
                            "Manual path must honor empty table " + name);
                    field.set(manager, original);
                    level.removeBlock(pos, false);
                }
            } finally { field.set(manager, original); config.set(oldConfig); }
            helper.succeed();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityWetFuelGlandsAndLiveDeathKeepSourceDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var wet = new com.hbm.ntm.entity.mob.EntityRADBeast(ModEntityTypes.RAD_BEAST.get(), level) {
            @Override public boolean isInWaterRainOrBubble() { return true; }
        };
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        ItemStack old = player.getMainHandItem().copy();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        try {
            for (int i = 0; i < 128; i++) {
                var drops = roll(wet, player);
                check(total(drops) >= 2 && total(drops) <= 6 && total(drops) % 2 == 0, "Wet RADBeast doubles waste counts");
                check(drops.stream().allMatch(s -> Set.of("waste_uranium", "waste_mox", "waste_plutonium").stream()
                        .anyMatch(n -> s.is(ModItems.legacyItem(n).get()))), "Wet branch may only produce waste");
                var behemoth = roll(ModEntityTypes.GLYPHID_BEHEMOTH.get().create(level), player);
                var acid = behemoth.stream().filter(s -> s.is(ModItems.GLYPHID_GLAND.get())).toList();
                check(acid.size() == 1 && ModItems.GLYPHID_GLAND.get() instanceof com.hbm.ntm.item.HbmFluidContainerItem,
                        "Behemoth always produces one real gland");
                var container = (com.hbm.ntm.item.HbmFluidContainerItem) ModItems.GLYPHID_GLAND.get();
                check(container.getFirstFluidType(acid.get(0)) == HbmFluids.SULFURIC_ACID && container.getFill(acid.get(0)) == 4000,
                        "Behemoth acid gland fluid payload");
            }
            var brenda = ModEntityTypes.GLYPHID_BRENDA.get().create(level);
            int glands = 0;
            for (int i = 0; i < 256; i++) {
                for (ItemStack stack : roll(brenda, player)) {
                    if (stack.is(ModItems.GLYPHID_GLAND.get())) {
                        glands++;
                        check(((com.hbm.ntm.item.HbmFluidContainerItem) stack.getItem()).getFirstFluidType(stack) == HbmFluids.PHEROMONE,
                                "Brenda gland is pheromone");
                    }
                }
            }
            check(glands > 0 && glands < 256, "Brenda retains independent chance, not guaranteed gland");
            var gold = ModEntityTypes.GOLD_CREEPER.get().create(level);
            gold.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))));
            AABB area = gold.getBoundingBox().inflate(3);
            level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
            gold.die(level.damageSources().generic());
            var captured = level.getEntitiesOfClass(ItemEntity.class, area);
            check(captured.stream().filter(e -> e.getItem().is(ModItems.legacyItem("crystal_gold").get()))
                    .mapToInt(e -> e.getItem().getCount()).sum() == 3, "Real death emits exactly one table evaluation");
            check(captured.stream().noneMatch(e -> e.getItem().is(Items.GUNPOWDER)), "No inherited vanilla creeper drops");
            captured.forEach(ItemEntity::discard);
        } finally { player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, old); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityBoilerCargoAndMetadataDropsRemainExact(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        level.setBlock(pos, ModBlocks.CARGO_ELEVATOR.get().defaultBlockState(), Block.UPDATE_ALL);
        CargoElevatorBlockEntity elevator = (CargoElevatorBlockEntity) level.getBlockEntity(pos);
        CompoundTag tag = elevator.saveWithoutMetadata();
        tag.putInt("height", 130);
        elevator.load(tag);
        var drops = Block.getDrops(level.getBlockState(pos), level, pos, elevator);
        check(total(drops) == 131 && drops.stream().allMatch(s -> s.getCount() <= 64), "Cargo height+1 must split, never truncate to 64");
        level.setBlock(pos, ModBlocks.MACHINE_BOILER.get().defaultBlockState(), Block.UPDATE_ALL);
        BoilerBlockEntity boiler = (BoilerBlockEntity) level.getBlockEntity(pos);
        check(countItem(Block.getDrops(level.getBlockState(pos), level, pos, boiler), ModBlocks.MACHINE_BOILER.get().asItem()) == 1,
                "Healthy boiler drops itself");
        tag = boiler.saveWithoutMetadata(); tag.putBoolean("exploded", true); boiler.load(tag);
        drops = Block.getDrops(level.getBlockState(pos), level, pos, boiler);
        check(countItem(drops, ModItems.STEEL_INGOT.get()) == 4 && countItem(drops, ModItems.COPPER_PLATE.get()) == 8
                && total(drops) == 12, "Exploded boiler only drops source salvage");
        for (Block block : List.of(ModBlocks.FLUID_DUCT_NEO.get(), ModBlocks.FLUID_DUCT_BOX.get(),
                ModBlocks.FLUID_DUCT_EXHAUST.get(), ModBlocks.FILING_CABINET.get())) {
            var property = block == ModBlocks.FLUID_DUCT_NEO.get() ? com.hbm.ntm.block.FluidPipeBlock.LEGACY_STYLE
                    : block == ModBlocks.FILING_CABINET.get() ? com.hbm.ntm.block.LegacyFileCabinetBlock.VARIANT
                    : com.hbm.ntm.block.FluidDuctBoxBlock.LEGACY_METADATA;
            for (int variant : property.getPossibleValues()) {
                BlockState state = block.defaultBlockState().setValue(property, variant);
                drops = Block.getDrops(state, level, pos, null);
                check(drops.size() == 1 && drops.get(0).is(block.asItem())
                        && drops.get(0).getOrCreateTag().getInt("hbmLegacyVariant") == variant, "Metadata table must preserve every legal variant");
            }
        }
        level.removeBlock(pos, false);
        helper.succeed();
    }
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityCrabEventLootRespectsHitLootingAndGameRule(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT);
        boolean previous = rule.get();
        rule.set(true, level.getServer());
        try {
            Set<Integer> counts = new HashSet<>();
            for (EntityType<?> type : List.of(ModEntityTypes.TAINT_CRAB.get(), ModEntityTypes.TESLA_CRAB.get())) {
                LivingEntity crab = (LivingEntity) type.create(level);
                for (int i = 0; i < 512; i++) {
                    var drops = eventDrops(crab, 3, false);
                    int copper = countItem(drops, ModItems.legacyItem("coil_copper").get());
                    if (type == ModEntityTypes.TAINT_CRAB.get()) {
                        check(total(drops) == copper && copper <= 5, "Taint base copper ranges without recent hit");
                        counts.add(copper);
                    } else check(drops.isEmpty(), "Unhit Tesla has no rare copper drop");
                    drops = eventDrops(crab, 195, true);
                    var rare = ModItems.legacyItem(type == ModEntityTypes.TAINT_CRAB.get()
                            ? "coil_magnetized_tungsten" : "coil_copper").get();
                    check(countItem(drops, rare) == 1, "Rare chance uses explicit event looting, including environmental last hit");
                }
            }
            check(counts.equals(Set.of(0, 1, 2, 3, 4, 5)), "Independent base and looting rolls remain reachable");
            rule.set(false, level.getServer());
            check(eventDrops(ModEntityTypes.TAINT_CRAB.get().create(level), 195, true).isEmpty(), "doMobLoot gates event loot");
        } finally { rule.set(previous, level.getServer()); }
        helper.succeed();
    }

    private static List<ItemStack> eventDrops(LivingEntity entity, int looting, boolean hit) {
        var captured = new ArrayList<ItemEntity>();
        com.hbm.ntm.event.CommonForgeEvents.onLivingDrops(new net.minecraftforge.event.entity.living.LivingDropsEvent(
                entity, entity.level().damageSources().generic(), captured, looting, hit));
        return captured.stream().map(ItemEntity::getItem).toList();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityRepairs")
    public static void parityPlayerContainerRemovalDropsExactlyOnce(GameTestHelper helper) {
        try (var configScope = new CommonConfigScope()) {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
            FakePlayer player = FakePlayerFactory.getMinecraft(level);
            boolean oldCreative = player.getAbilities().instabuild;
            var config = com.hbm.ntm.config.ServerConfig.CRATE_KEEP_CONTENTS;
            boolean oldConfig = config.get();
            try {
                for (String name : List.of("crate_iron", "safe", "mass_storage", "pneumatic_storage_mono", "pneumatic_storage_clutter", "crate_supply")) {
                    Block block = ModBlocks.legacyBlock(name).get();
                    for (boolean keep : List.of(false, true)) for (boolean creative : List.of(false, true)) for (boolean locked : List.of(false, true)) {
                        config.set(keep);
                        player.getAbilities().instabuild = creative;
                        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                        BlockEntity be = level.getBlockEntity(pos);
                        ItemStack content = new ItemStack(Items.DIAMOND, 7);
                        content.getOrCreateTag().putString("proof", "player removal");
                        ItemStack expected;
                        if (be instanceof StorageCrateBlockEntity crate) { crate.getItems().setStackInSlot(0, content.copy()); expected = crate.createDroppedStack(); }
                        else if (be instanceof MassStorageBlockEntity mass) { mass.items().setStackInSlot(0, content.copy()); expected = mass.createDroppedStack(); }
                        else if (be instanceof PneumaticStorageClutterBlockEntity clutter) { clutter.getItems().setStackInSlot(0, content.copy()); expected = clutter.createDroppedStack(block.asItem()); }
                        else if (be instanceof PneumaticStorageMonoBlockEntity mono) {
                            mono.getFilters().setStackInSlot(0, content.copyWithCount(1)); mono.addItem(0, 7);
                            expected = mono.createDroppedStack(block.asItem());
                        } else { var supply = (SupplyCrateBlockEntity) be; supply.addItems(List.of(content)); expected = supply.createDroppedStack(); }
                        boolean genericStorage = be instanceof StorageCrateBlockEntity || be instanceof MassStorageBlockEntity;
                        if (genericStorage && locked) {
                            var tag = be.saveWithoutMetadata(); tag.putInt("lock", 2); tag.putBoolean("isLocked", true); be.load(tag);
                            expected = be instanceof StorageCrateBlockEntity crate ? crate.createDroppedStack() : ((MassStorageBlockEntity) be).createDroppedStack();
                        }
                        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
                        player.gameMode.changeGameModeForPlayer(creative ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL);
                        check(player.gameMode.destroyBlock(pos), "Player removal succeeds: " + name);
                        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).stream().map(ItemEntity::getItem).toList();
                        check(countItem(drops, block.asItem()) == (creative ? 0 : 1), "One manual block drop: " + name);
                        if (!creative && (!genericStorage || keep)) {
                            ItemStack expectedDrop = expected;
                            check(drops.stream().anyMatch(stack -> ItemStack.isSameItemSameTags(stack, expectedDrop)), "Player path retains exact payload: " + name);
                            check(countItem(drops, Items.DIAMOND) == 0, "No duplicate loose inventory: " + name);
                        } else if (genericStorage && !keep) {
                            check(countItem(drops, Items.DIAMOND) == (locked ? 0 : 7), "Keep-off honors the original lock contract: " + name);
                        } else check(countItem(drops, Items.DIAMOND) == 0, "Creative removal clears preserved inventory: " + name);
                        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
                    }
                }
            } finally { config.set(oldConfig); player.gameMode.changeGameModeForPlayer(oldCreative ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL); }
            helper.succeed();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleEmptyRecipes")
    public static void crucibleEmptyDatapackDoesNotRestoreStaticRecipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = manager.getRecipes();
        var selected = com.hbm.ntm.recipe.CrucibleRecipeRuntime.recipes(manager).stream().findFirst().orElseThrow();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 4, 2));
        level.setBlock(pos, ModBlocks.MACHINE_CRUCIBLE.get().defaultBlockState(), Block.UPDATE_ALL);
        var crucible = (com.hbm.ntm.blockentity.CrucibleBlockEntity) level.getBlockEntity(pos);
        var player = FakePlayerFactory.getMinecraft(level);
        player.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        CompoundTag select = CrucibleBlockEntity.recipeSelectionTag(selected.internalName());
        check(crucible.selectRecipe(selected.internalName()) && crucible.canReceiveClientControl(player, select),
                "published default recipe can be selected through the real control receiver");
        try {
            var withoutCrucible = original.stream().filter(recipe -> recipe.getType() != ModRecipes.CRUCIBLE.type().get()).toList();
            manager.replaceRecipes(withoutCrucible);
            check(com.hbm.ntm.recipe.CrucibleRecipeRuntime.recipes(manager).isEmpty(),
                    "empty datapack enumeration must not revive Java defaults for selectors or JEI");
            check(com.hbm.ntm.recipe.CrucibleRecipeRuntime.find(level, selected.internalName()) == null
                    && crucible.getSelectedRecipeDefinition() == null, "existing selection stops resolving when removed");
            check(!crucible.selectRecipe(selected.internalName()) && !crucible.canReceiveClientControl(player, select),
                    "server control authorization rejects removed recipes");
            check(crucible.selectRecipe(com.hbm.ntm.recipe.CrucibleRecipeRuntime.NULL_RECIPE),
                    "an empty datapack still permits clearing a selection");
            check(!com.hbm.ntm.recipe.CrucibleRecipeRuntime.recipes().isEmpty(),
                    "worldless datagen source remains available without leaking into a live manager");
        } finally { manager.replaceRecipes(original); }
        check(crucible.selectRecipe(selected.internalName()) && crucible.getSelectedRecipeDefinition() != null,
                "restoring datapack definitions makes the original recipe available again");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocrafterLoad")
    public static void autocrafterLoadRestoresSelectedRecipeBeforeAndAfterLevelBinding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = manager.getRecipes();
        var definitions = new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        definitions.add(autocrafterRecipe("parity/autocrafter_first", Items.BARRIER, Items.DIAMOND));
        definitions.add(autocrafterRecipe("parity/autocrafter_second", Items.BARRIER, Items.EMERALD));
        manager.replaceRecipes(definitions);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
            var machine = new com.hbm.ntm.blockentity.AutocrafterBlockEntity(pos,
                    ModBlocks.MACHINE_AUTOCRAFTER.get().defaultBlockState());
            machine.setLevel(level);
            setAutocrafterTemplate(machine, Items.BARRIER);
            check(machine.getRecipeCount() == 2, "fixture exposes two selected-template recipes");
            machine.nextTemplate();
            check(machine.getRecipeIndex() == 1, "fixture chooses the second recipe");
            ItemStack expected = machine.getItems().getStackInSlot(machine.SLOT_TEMPLATE_OUTPUT).copy();
            machine.getItems().setStackInSlot(machine.SLOT_INPUT_START, new ItemStack(Items.BARRIER, 2));
            machine.setPower(1_000L);
            CompoundTag saved = machine.saveWithFullMetadata();
            for (boolean bindBeforeLoad : new boolean[] {false, true}) {
                var restored = new com.hbm.ntm.blockentity.AutocrafterBlockEntity(pos, machine.getBlockState());
                if (bindBeforeLoad) restored.setLevel(level);
                restored.load(saved.copy());
                if (!bindBeforeLoad) restored.setLevel(level);
                restored.onLoad();
                check(restored.getRecipeCount() == 2 && restored.getRecipeIndex() == 1,
                        "load rebuilds the recipe list and retains rec=1; bound=" + bindBeforeLoad);
                check(ItemStack.matches(expected, restored.getItems().getStackInSlot(machine.SLOT_TEMPLATE_OUTPUT)),
                        "load reconstructs the selected recipe preview");
                com.hbm.ntm.blockentity.AutocrafterBlockEntity.serverTick(level, pos, restored.getBlockState(), restored);
                check(ItemStack.matches(expected, restored.getItems().getStackInSlot(machine.SLOT_OUTPUT)),
                        "loaded machine actually crafts the saved selected recipe");
                check(restored.getItems().getStackInSlot(machine.SLOT_INPUT_START).getCount() == 1
                        && restored.getPower() == 900L, "one loaded craft consumes one ingredient and exactly 100 HE");
                restored.setRemoved();
            }
        } finally { manager.replaceRecipes(original); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocrafterReload", timeoutTicks = 400)
    public static void autocrafterRealReloadReplacesRemovesAndAddsTemplateRecipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var manager = level.getRecipeManager();
        var original = manager.getRecipes();
        var oakId = new ResourceLocation("minecraft", "oak_planks");
        var birchId = new ResourceLocation("minecraft", "birch_planks");
        check(manager.byKey(oakId).isPresent() && manager.byKey(birchId).isPresent(), "vanilla plank recipes exist");
        var definitions = new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>();
        for (var recipe : original) if (!recipe.getId().equals(oakId) && !recipe.getId().equals(birchId)) definitions.add(recipe);
        definitions.add(autocrafterRecipe(oakId, Items.OAK_LOG, Items.DIAMOND));
        definitions.add(autocrafterRecipe("parity/autocrafter_removed", Items.BARRIER, Items.EMERALD));
        manager.replaceRecipes(definitions);
        var machines = new java.util.ArrayList<com.hbm.ntm.blockentity.AutocrafterBlockEntity>();
        try {
            for (int index = 0; index < 3; index++) {
                BlockPos pos = helper.absolutePos(new BlockPos(2 + index * 2, 3, 2));
                level.setBlock(pos, ModBlocks.MACHINE_AUTOCRAFTER.get().defaultBlockState(), Block.UPDATE_ALL);
                var machine = (com.hbm.ntm.blockentity.AutocrafterBlockEntity) level.getBlockEntity(pos);
                machines.add(machine);
                Item input = index == 0 ? Items.OAK_LOG : index == 1 ? Items.BARRIER : Items.BIRCH_LOG;
                setAutocrafterTemplate(machine, input);
                machine.getItems().setStackInSlot(machine.SLOT_INPUT_START, new ItemStack(input));
                // No power: reload must still update previews before the next craft.
                machine.setPower(0L);
            }
            check(machines.get(0).getItems().getStackInSlot(9).is(Items.DIAMOND), "fixture has a replaced recipe");
            check(machines.get(1).getItems().getStackInSlot(9).is(Items.EMERALD), "fixture has a removable recipe");
            check(machines.get(2).getRecipeCount() == 0, "fixture starts without its birch recipe");
            var reload = server.reloadResources(server.getPackRepository().getSelectedIds());
            helper.succeedWhen(() -> {
                helper.assertTrue(reload.isDone(), "server reload is still running");
                reload.join();
                check(level.getRecipeManager() != manager, "real reload publishes a new RecipeManager");
                for (var machine : machines) com.hbm.ntm.blockentity.AutocrafterBlockEntity.serverTick(
                        level, machine.getBlockPos(), machine.getBlockState(), machine);
                check(machines.get(0).getItems().getStackInSlot(9).is(Items.OAK_PLANKS),
                        "same-id recipe replacement refreshes a powerless machine's preview");
                check(machines.get(1).getRecipeCount() == 0 && machines.get(1).getItems().getStackInSlot(9).isEmpty(),
                        "deleted recipe leaves no stale preview or executable recipe");
                check(machines.get(2).getItems().getStackInSlot(9).is(Items.BIRCH_PLANKS),
                        "newly available recipe refreshes a previously empty cache");
                for (var machine : machines) {
                    check(machine.getItems().getStackInSlot(10).getCount() == 1 && machine.getItems().getStackInSlot(19).isEmpty(),
                            "powerless refresh neither consumes ingredients nor creates output");
                    machine.setPower(1_000L);
                    com.hbm.ntm.blockentity.AutocrafterBlockEntity.serverTick(level, machine.getBlockPos(), machine.getBlockState(), machine);
                }
                check(machines.get(0).getItems().getStackInSlot(19).is(Items.OAK_PLANKS)
                        && machines.get(0).getItems().getStackInSlot(19).getCount() == 4
                        && machines.get(0).getPower() == 900L, "replacement crafts four planks, never the stale diamond");
                check(machines.get(1).getItems().getStackInSlot(10).getCount() == 1
                        && machines.get(1).getItems().getStackInSlot(19).isEmpty() && machines.get(1).getPower() == 1_000L,
                        "removed recipe cannot consume either input or HE");
                check(machines.get(2).getItems().getStackInSlot(19).is(Items.BIRCH_PLANKS)
                        && machines.get(2).getItems().getStackInSlot(19).getCount() == 4
                        && machines.get(2).getPower() == 900L, "newly available recipe crafts after the same reload");
                for (var machine : machines) level.removeBlock(machine.getBlockPos(), false);
            });
        } catch (Throwable error) {
            for (var machine : machines) level.removeBlock(machine.getBlockPos(), false);
            throw error;
        } finally {
            // reloadResources publishes a fresh manager; only restore the original if setup failed before that handoff.
            if (level.getRecipeManager() == manager) manager.replaceRecipes(original);
        }
    }

    private static void setAutocrafterTemplate(com.hbm.ntm.blockentity.AutocrafterBlockEntity machine, Item input) {
        machine.getItems().setStackInSlot(machine.SLOT_TEMPLATE_START, new ItemStack(input));
        machine.updatePatternSlot(machine.SLOT_TEMPLATE_START, machine.getItems().getStackInSlot(machine.SLOT_TEMPLATE_START));
    }

    private static net.minecraft.world.item.crafting.ShapelessRecipe autocrafterRecipe(String name, Item input, Item result) {
        return autocrafterRecipe(id(name), input, result);
    }

    private static net.minecraft.world.item.crafting.ShapelessRecipe autocrafterRecipe(ResourceLocation id, Item input, Item result) {
        return new net.minecraft.world.item.crafting.ShapelessRecipe(id, "",
                net.minecraft.world.item.crafting.CraftingBookCategory.MISC, new ItemStack(result),
                net.minecraft.core.NonNullList.of(net.minecraft.world.item.crafting.Ingredient.EMPTY,
                        net.minecraft.world.item.crafting.Ingredient.of(input)));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "parityReload", timeoutTicks = 400)
    public static void parityServerReloadRebuildsPublishedLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var id = ModBlocks.BARREL_STEEL.get().getLootTable();
        var previous = server.getLootData().getLootTable(id);
        var reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        helper.succeedWhen(() -> {
            helper.assertTrue(reload.isDone(), "Resource reload is still running");
            reload.join();
            check(server.getLootData().getLootTable(id) != previous, "Reload must replace the parsed table");
            check(total(roll(ModEntityTypes.GOLD_CREEPER.get().create(level), null)) == 3, "Custom loot operators survive server reload");
            check(total(eventDrops(ModEntityTypes.TESLA_CRAB.get().create(level), 195, true)) == 1, "Event context survives server reload");
            BlockPos foundryPos = helper.absolutePos(new BlockPos(3, 5, 3));
            level.setBlock(foundryPos, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            var foundry = prepareFoundry(level, foundryPos, 37);
            assertFoundryScrap(foundry.getScrapDrops(), 37);
            foundry.clearMaterial();
            level.removeBlock(foundryPos, false);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "creeperInheritance")
    public static void parityInheritedCreeperBaseLootRetainsIndependentIntegerRolls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getMainHandItem().copy();
        try {
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.enchant(Enchantments.MOB_LOOTING, 3);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
            for (EntityType<?> type : List.of(ModEntityTypes.NUCLEAR_CREEPER.get(), ModEntityTypes.TAINTED_CREEPER.get(), ModEntityTypes.PHOSGENE_CREEPER.get())) {
                LivingEntity creeper = (LivingEntity) type.create(level);
                int[] frequencies = new int[6];
                var sampleSeeds = net.minecraft.util.RandomSource.create(0x6C6567616379L);
                for (int i = 0; i < 6000; i++) {
                    var drops = roll(creeper, player, sampleSeeds.nextLong());
                    int count = total(drops);
                    check(count >= 0 && count <= 5, "Old nextInt(3)+nextInt(4) bounds: " + type);
                    check(drops.stream().allMatch(stack -> stack.is(type == ModEntityTypes.PHOSGENE_CREEPER.get() ? Items.GUNPOWDER : Items.TNT)), "Only source base loot: " + type);
                    frequencies[count]++;
                }
                // Sum of two independent integers is triangular with a two-bin plateau.
                int[] expected = {500, 1000, 1500, 1500, 1000, 500};
                for (int i = 0; i < expected.length; i++)
                    check(Math.abs(frequencies[i] - expected[i]) < 100, "Independent looting distribution bin " + i + " in " + type + ": " + Arrays.toString(frequencies));
                HbmNtm.LOGGER.info("Creeper integer loot bins for {}: {}", type, Arrays.toString(frequencies));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                Set<Integer> plain = new HashSet<>();
                for (int i = 0; i < 128; i++) plain.add(total(roll(creeper, null)));
                check(plain.equals(Set.of(0, 1, 2)), "Unlooted base count remains 0..2: " + type);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
            }
        } finally { player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "creeperInheritance")
    public static void paritySkeletonCreeperDeathsKeepOriginalRecordsAndGameRuleBoundary(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT);
        boolean previous = rule.get();
        var skeleton = EntityType.SKELETON.create(level);
        var arrow = EntityType.ARROW.create(level);
        var pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3)));
        Set<Item> records = Set.of(Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS,
                Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL, Items.MUSIC_DISC_MELLOHI,
                Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_STRAD, Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_11, Items.MUSIC_DISC_WAIT);
        try {
            for (EntityType<?> type : List.of(ModEntityTypes.GOLD_CREEPER.get(), ModEntityTypes.VOLATILE_CREEPER.get(), ModEntityTypes.NUCLEAR_CREEPER.get(), ModEntityTypes.TAINTED_CREEPER.get(), ModEntityTypes.PHOSGENE_CREEPER.get())) {
                Set<Item> observed = new HashSet<>();
                for (boolean mobLoot : List.of(false, true)) {
                    rule.set(mobLoot, level.getServer());
                    for (int i = 0; i < 128; i++) {
                        LivingEntity creeper = (LivingEntity) type.create(level); creeper.setPos(pos);
                        AABB area = creeper.getBoundingBox().inflate(3);
                        level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
                        creeper.die(level.damageSources().arrow(arrow, skeleton));
                        var drops = level.getEntitiesOfClass(ItemEntity.class, area);
                        var discs = drops.stream().filter(e -> records.contains(e.getItem().getItem())).toList();
                        check(discs.size() == 1 && discs.get(0).getItem().getCount() == 1, "Exactly one old record, even with doMobLoot=false: " + type);
                        observed.add(discs.get(0).getItem().getItem());
                        if (!mobLoot) check(drops.size() == 1, "Ordinary base pools respect doMobLoot=false: " + type);
                        check(drops.stream().noneMatch(e -> e.getItem().is(Items.CREEPER_HEAD)), "No modern head branch: " + type);
                        drops.forEach(ItemEntity::discard);
                    }
                }
                check(observed.equals(records), "All twelve original records remain reachable: " + type);
                rule.set(false, level.getServer());
                LivingEntity creeper = (LivingEntity) type.create(level); creeper.setPos(pos);
                creeper.die(level.damageSources().generic());
                check(level.getEntitiesOfClass(ItemEntity.class, creeper.getBoundingBox().inflate(3)).isEmpty(), "Non-skeleton death has no unconditional record");
            }
        } finally { rule.set(previous, level.getServer()); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "creeperInheritance")
    public static void parityCreeperDeathTableHonorsOverridesAndHasNoModernHeads(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        var field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        Object previous = field.get(manager);
        var pos = Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3)));
        var skeleton = EntityType.SKELETON.create(level);
        var lightning = EntityType.LIGHTNING_BOLT.create(level);
        var charged = EntityType.CREEPER.create(level);
        charged.thunderHit(level, lightning);
        try {
            for (EntityType<?> type : List.of(ModEntityTypes.GOLD_CREEPER.get(), ModEntityTypes.VOLATILE_CREEPER.get(), ModEntityTypes.NUCLEAR_CREEPER.get(), ModEntityTypes.TAINTED_CREEPER.get(), ModEntityTypes.PHOSGENE_CREEPER.get())) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                replacements.put(new LootDataId<>(LootDataType.TABLE, id("entities/shared/legacy_creeper_death")), LootTable.EMPTY);
                replacements.put(new LootDataId<>(LootDataType.TABLE, type.getDefaultLootTable()), LootTable.EMPTY);
                field.set(manager, replacements);
                for (LivingEntity killer : List.of(skeleton, charged)) {
                    LivingEntity creeper = (LivingEntity) type.create(level); creeper.setPos(pos);
                    AABB area = creeper.getBoundingBox().inflate(3);
                    level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
                    creeper.die(level.damageSources().mobAttack(killer));
                    check(level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "No Java record/head fallback after empty datapack override: " + type);
                }
                replacements.put(new LootDataId<>(LootDataType.TABLE, id("entities/shared/legacy_creeper_death")), LootTable.lootTable()
                        .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build());
                LivingEntity creeper = (LivingEntity) type.create(level); creeper.setPos(pos);
                creeper.die(level.damageSources().generic());
                var drops = level.getEntitiesOfClass(ItemEntity.class, creeper.getBoundingBox().inflate(3));
                check(drops.size() == 1 && drops.get(0).getItem().is(Items.EMERALD), "Death hook reads current server table: " + type);
                drops.forEach(ItemEntity::discard);
                field.set(manager, previous);
            }
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryLoot")
    public static void parityFoundryScrapQueriesAndShovelsPreserveMaterialExactlyOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (Block block : List.of(ModBlocks.FOUNDRY_CHANNEL.get(), ModBlocks.FOUNDRY_TANK.get(),
                ModBlocks.FOUNDRY_MOLD.get(), ModBlocks.FOUNDRY_BASIN.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var foundry = prepareFoundry(level, pos, 37);
            for (int repeat = 0; repeat < 3; repeat++) {
                assertFoundryScrap(foundry.getScrapDrops(), 37);
                check(foundry.getAmount() == 37, "Scrap queries preserve molten material");
                if (foundry instanceof FoundryCastingBlockEntity casting) {
                    assertFoundryScrap(casting.getDrops(), 37);
                    check(!casting.getMoldStack().isEmpty(), "Casting drop query preserves mold slot");
                }
            }
            player.getInventory().clearContent();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            block.use(level.getBlockState(pos), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            check(foundry.getAmount() == 0 && foundry.getMaterialType() == null, "Shovel clears molten state");
            assertFoundryScrap(inventoryStacks(player), 37);
            block.use(level.getBlockState(pos), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            assertFoundryScrap(inventoryStacks(player), 37);
            if (foundry instanceof FoundryCastingBlockEntity casting)
                check(!casting.getMoldStack().isEmpty(), "Shovel retains casting mold");
            level.removeBlock(pos, false);
            clearFoundryDrops(level, pos);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryRemoval")
    public static void parityFoundryPlayerAndAutomatedRemovalKeepDistinctLegacyContracts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                UUID.fromString("13901c40-1a73-4a8f-8079-99fe6a49b209"), "FoundryParity"));
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (Block block : List.of(ModBlocks.FOUNDRY_CHANNEL.get(), ModBlocks.FOUNDRY_TANK.get(),
                ModBlocks.FOUNDRY_MOLD.get(), ModBlocks.FOUNDRY_BASIN.get(), ModBlocks.FOUNDRY_SLAG.get())) {
            boolean slagBlock = block == ModBlocks.FOUNDRY_SLAG.get();
            for (boolean creative : List.of(false, true)) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                if (slagBlock) ((FoundrySlagBlockEntity) level.getBlockEntity(pos)).addMaterial(com.hbm.inventory.material.Mats.MAT_COPPER, 37);
                else prepareFoundry(level, pos, 37);
                clearFoundryDrops(level, pos);
                player.gameMode.changeGameModeForPlayer(creative ? net.minecraft.world.level.GameType.CREATIVE
                        : net.minecraft.world.level.GameType.SURVIVAL);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                check(player.gameMode.destroyBlock(pos), "Actual player removal succeeds");
                List<ItemStack> drops = foundryWorldDrops(level, pos);
                if (slagBlock && creative) check(drops.isEmpty(), "Creative slag harvest produces no material");
                else assertFoundryScrap(drops, 37);
                if (block == ModBlocks.FOUNDRY_MOLD.get() || block == ModBlocks.FOUNDRY_BASIN.get())
                    check(countItem(drops, ModItems.MOLD.get()) == 1, "Existing mold spills once, including creative");
                clearFoundryDrops(level, pos);
            }
        }
        var slagBlock = ModBlocks.FOUNDRY_SLAG.get();
        for (boolean drop : List.of(false, true)) {
            level.setBlock(pos, slagBlock.defaultBlockState(), Block.UPDATE_ALL);
            var slag = (FoundrySlagBlockEntity) level.getBlockEntity(pos);
            slag.addMaterial(com.hbm.inventory.material.Mats.MAT_COPPER, 37);
            for (int repeat = 0; repeat < 3; repeat++) assertFoundryScrap(Block.getDrops(level.getBlockState(pos), level, pos, slag), 37);
            check(slag.getAmount() == 37, "Slag loot query is pure");
            level.destroyBlock(pos, drop);
            if (drop) assertFoundryScrap(foundryWorldDrops(level, pos), 37);
            else check(foundryWorldDrops(level, pos).isEmpty(), "Flow/direct removal never emits slag scraps");
            clearFoundryDrops(level, pos);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryOverrides")
    public static void parityFoundryEmptyAndMultiStackOverridesUseCurrentServerTables(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var manager = level.getServer().getLootData();
        var field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        Object previous = field.get(manager);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        try {
            for (Block block : List.of(ModBlocks.FOUNDRY_CHANNEL.get(), ModBlocks.FOUNDRY_TANK.get(),
                    ModBlocks.FOUNDRY_MOLD.get(), ModBlocks.FOUNDRY_BASIN.get())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var foundry = prepareFoundry(level, pos, 37);
                var key = new LootDataId<>(LootDataType.TABLE, id("blocks/" + net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).getPath() + "_scrap"));
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                replacements.put(key, LootTable.EMPTY); field.set(manager, replacements);
                check(foundry.getScrapDrops().isEmpty() && foundry.getAmount() == 37, "Empty override has no fallback and does not drain query");
                check(foundry.drainScrapDrops().isEmpty() && foundry.getAmount() == 0, "Empty override still clears the real reservoir");
                field.set(manager, previous);
                level.removeBlock(pos, false); clearFoundryDrops(level, pos);
            }
            level.setBlock(pos, ModBlocks.FOUNDRY_CHANNEL.get().defaultBlockState(), Block.UPDATE_ALL);
            var foundry = prepareFoundry(level, pos, 37);
            @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
            replacements.put(new LootDataId<>(LootDataType.TABLE, id("blocks/foundry_channel_scrap")), LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)
                            .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                    net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(4)))))
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build());
            field.set(manager, replacements);
            var player = helper.makeMockSurvivalPlayer();
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 63));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
            var block = ModBlocks.FOUNDRY_CHANNEL.get();
            block.use(level.getBlockState(pos), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            check(countItem(inventoryStacks(player), Items.DIAMOND) == 64, "Only one diamond fits");
            check(countItem(foundryWorldDrops(level, pos), Items.DIAMOND) == 3
                    && countItem(foundryWorldDrops(level, pos), Items.EMERALD) == 1, "Only uninserted remainder drops, every pool delivered");
            check(foundry.getAmount() == 0, "Override drains once");
        } finally {
            field.set(manager, previous); level.removeBlock(pos, false); clearFoundryDrops(level, pos);
        }
        helper.succeed();
    }

    private static FoundryBaseBlockEntity prepareFoundry(ServerLevel level, BlockPos pos, int amount) {
        var foundry = (FoundryBaseBlockEntity) level.getBlockEntity(pos);
        if (foundry instanceof FoundryChannelBlockEntity channel) {
            FoundryChannelBlockEntity.serverTick(level, pos, level.getBlockState(pos), channel);
            com.hbm.ntm.uninos.networkproviders.FoundryNodespace.tick(level);
        }
        if (foundry instanceof FoundryCastingBlockEntity casting)
            check(casting.installMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(casting.getMoldSize() == 0 ? 2 : 10)), "Install source mold");
        foundry.pour(level, pos, Vec3.atCenterOf(pos), Direction.UP,
                new com.hbm.inventory.material.Mats.MaterialStack(com.hbm.inventory.material.Mats.MAT_COPPER, amount));
        check(foundry.getAmount() == amount, "Fixture accepts exact material quantity: " + foundry.getClass().getSimpleName()
                + " capacity=" + foundry.getCapacity() + " expected=" + amount + " actual=" + foundry.getAmount());
        return foundry;
    }

    private static void assertFoundryScrap(List<ItemStack> drops, int amount) {
        var scraps = drops.stream().filter(s -> s.is(ModItems.FOUNDRY_SCRAPS.get())).toList();
        check(scraps.size() == 1 && scraps.get(0).getCount() == 1, "One and only one scrap payload");
        var tag = scraps.get(0).getTag();
        check(tag != null && tag.getInt("mat") == com.hbm.inventory.material.Mats.MAT_COPPER.id
                && tag.getInt("amount") == amount && !tag.contains("liquid"), "Exact legacy solid mat/amount NBT");
    }

    private static List<ItemStack> inventoryStacks(net.minecraft.world.entity.player.Player player) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) stacks.add(player.getInventory().getItem(slot));
        return stacks;
    }
    private static List<ItemStack> foundryWorldDrops(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).stream().map(ItemEntity::getItem).toList();
    }
    private static void clearFoundryDrops(ServerLevel level, BlockPos pos) {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).forEach(ItemEntity::discard);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenHeight", timeoutTicks = 400)
    public static void paritySurfaceGeneratorsUseLiveHeightBelowZeroAndAboveLegacyCeiling(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        try (var scope = new CommonConfigScope()) {
            com.hbm.ntm.config.WorldgenConfig.BROADCASTER_SPAWN_CHUNKS.set(1);
            com.hbm.ntm.config.WorldgenConfig.LANDMINE_SPAWN_CHUNKS.set(1);
            com.hbm.ntm.config.WorldgenConfig.LANDMINE_SPAWNING_ENABLED.set(true);
            com.hbm.ntm.config.WorldgenConfig.CHLORINE_GEYSER_SPAWN_CHUNKS.set(1);
            com.hbm.ntm.config.WorldgenConfig.METEORITE_SPAWN_CHUNKS.set(1);
            com.hbm.ntm.config.RadiationConfig.ENABLE_GLYPHID_HIVES.set(true);
            com.hbm.ntm.config.RadiationConfig.GLYPHID_HIVE_SPAWN_CHUNKS.set(1);
            // Keep worldgen fixtures away from other suites' shared negative-Y cells.
            BlockPos origin = helper.absolutePos(new BlockPos(1001, 0, 1001));
            for (int x = -8; x <= 8; x += 4) for (int z = -8; z <= 8; z += 4)
                com.hbm.ntm.world.WorldUtil.setBiome(level, origin.getX() + x, origin.getZ() + z,
                        level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS));
            for (int surfaceY : new int[]{level.getMinBuildHeight() + 16, level.getMaxBuildHeight() - 24}) {
                for (String methodName : List.of("placeBroadcaster", "placeApMine", "placeBehemothLantern", "placeChlorineGeyser")) {
                    long seed = 0;
                    int bound = methodName.equals("placeBehemothLantern") ? 2000 : 1;
                    while (net.minecraft.util.RandomSource.create(seed).nextInt(bound) != 0) seed++;
                    var random = net.minecraft.util.RandomSource.create(seed); random.nextInt(bound);
                    int x = origin.getX() + random.nextInt(16) + (methodName.equals("placeApMine") ? 8 : 0);
                    int z = origin.getZ() + random.nextInt(16) + (methodName.equals("placeApMine") ? 8 : 0);
                    BlockPos target = new BlockPos(x, surfaceY, z);
                    prepareHeightColumn(level, target);
                    level.setBlock(target.below(), (methodName.equals("placeChlorineGeyser") ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState(), 2);
                    var method = com.hbm.ntm.worldgen.LegacySurfaceFixturesFeature.class.getDeclaredMethod(methodName,
                            net.minecraft.world.level.WorldGenLevel.class, net.minecraft.util.RandomSource.class, BlockPos.class);
                    method.setAccessible(true);
                    check((boolean) method.invoke(null, level, net.minecraft.util.RandomSource.create(seed), origin), "Source fixture places: " + methodName);
                    Block expected = switch (methodName) {
                        case "placeBroadcaster" -> ModBlocks.BROADCASTER_PC.get();
                        case "placeApMine" -> ModBlocks.MINE_AP.get();
                        case "placeBehemothLantern" -> ModBlocks.LANTERN_BEHEMOTH.get();
                        default -> ModBlocks.GEYSIR_CHLORINE.get();
                    };
                    check(level.getBlockState(methodName.equals("placeChlorineGeyser") ? target.below() : target).is(expected),
                            "Fixture uses soil under transparent roof at " + surfaceY + ": " + methodName);
                }
                var registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
                for (String name : List.of("ground_meteorite", "glyphid_hive")) {
                    var random = net.minecraft.util.RandomSource.create(0); random.nextInt(1);
                    int x = origin.getX() + random.nextInt(16) + 8;
                    int z = origin.getZ() + random.nextInt(16) + 8;
                    BlockPos target = new BlockPos(x, surfaceY, z);
                    prepareHeightColumn(level, target);
                    for (int dy = 1; dy <= 12; dy++) level.setBlock(target.below(dy), Blocks.STONE.defaultBlockState(), 2);
                    check(registry.get(id(name)).place(level, level.getChunkSource().getGenerator(),
                            net.minecraft.util.RandomSource.create(0), origin), "Actual configured feature places: " + name);
                    if (name.equals("glyphid_hive"))
                        check(level.getBlockState(target.above(2)).is(ModBlocks.GLYPHID_BASE.get()), "Hive roof follows actual surface at " + surfaceY);
                    else {
                        boolean meteor = false;
                        for (BlockPos cell : BlockPos.betweenClosed(target.offset(-3, -12, -3), target.offset(3, 3, 3))) {
                            var key = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(level.getBlockState(cell).getBlock());
                            meteor |= key != null && (key.getPath().startsWith("block_meteor") || key.getPath().startsWith("ore_meteor"));
                        }
                        check(meteor, "Ground meteorite is generated around source ground at " + surfaceY);
                    }
                }
            }
            BlockPos edge = origin.offset(40, 0, 40);
            for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) level.setBlock(edge.atY(y), Blocks.AIR.defaultBlockState(), 2);
            check(com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(level, edge.getX(), edge.getZ()) == level.getMinBuildHeight(), "Empty column returns actual dimension bottom");
            level.setBlock(edge.atY(level.getMinBuildHeight()), Blocks.STONE.defaultBlockState(), 2);
            check(com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(level, edge.getX(), edge.getZ()) == level.getMinBuildHeight() + 1, "Bottom layer is included");
            level.setBlock(edge.atY(level.getMaxBuildHeight() - 1), Blocks.STONE.defaultBlockState(), 2);
            check(com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(level, edge.getX(), edge.getZ()) == level.getMaxBuildHeight(), "Top bound is exclusive");
        }
        helper.succeed();
    }

    private static void prepareHeightColumn(ServerLevel level, BlockPos surface) {
        level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, surface.getX(), surface.getZ());
        for (int y = surface.getY(); y < level.getMaxBuildHeight(); y++) level.setBlock(surface.atY(y), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(surface.above(12), Blocks.GLASS.defaultBlockState(), 2);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "oilHeight")
    public static void parityOilHeightSeparatesOpaqueTerrainFromSandAnchor(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        Class<?> featureClass = com.hbm.ntm.worldgen.LegacyOreSetFeature.class;
        var feature = new com.hbm.ntm.worldgen.LegacyOreSetFeature(com.hbm.ntm.worldgen.LegacyOreSetFeature.Configuration.CODEC);
        var boundsMethod = featureClass.getDeclaredMethod("chunkBounds", BlockPos.class);
        boundsMethod.setAccessible(true);
        var boundsClass = Arrays.stream(featureClass.getDeclaredClasses()).filter(c -> c.getSimpleName().equals("ChunkBounds")).findFirst().orElseThrow();
        var damage = featureClass.getDeclaredMethod("addSurfaceOilDamage", net.minecraft.world.level.WorldGenLevel.class,
                net.minecraft.util.RandomSource.class, boundsClass, int.class, int.class, int.class, int.class, boolean.class);
        damage.setAccessible(true);
        var sandMethod = featureClass.getDeclaredMethod("findSurfaceSandY", net.minecraft.world.level.WorldGenLevel.class, int.class, int.class);
        sandMethod.setAccessible(true);
        BlockPos origin = helper.absolutePos(new BlockPos(1003, 0, 1003));
        for (int y : new int[]{level.getMinBuildHeight() + 8, level.getMaxBuildHeight() - 24}) {
            BlockPos target = origin.atY(y);
            for (boolean gradient : List.of(false, true)) {
                prepareHeightColumn(level, target);
                level.setBlock(target.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                level.setBlock(target.above(6), Blocks.WATER.defaultBlockState(), 2);
                check(com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(level, target.getX(), target.getZ()) == y + 7,
                        "Opacity height includes water");
                check(com.hbm.ntm.world.WorldUtil.legacyGetOpaqueSurfaceHeight(level, target.getX(), target.getZ()) == y,
                        "Terrain generator skips transparent glass and water");
                check((boolean) damage.invoke(feature, level, net.minecraft.util.RandomSource.create(0),
                        boundsMethod.invoke(null, target), target.getX(), target.getZ(), 0, 1, gradient), "Oil surface feedback places");
                check(level.getBlockState(target.below()).is(ModBlocks.legacyBlock(gradient ? "dirt_dead" : "dirt_oily").get())
                                || level.getBlockState(target.below()).is(ModBlocks.legacyBlock("dirt_dead").get()),
                        "Oil reaches actual opaque ground at " + y);
            }
            prepareHeightColumn(level, target);
            level.setBlock(target.below(), Blocks.SAND.defaultBlockState(), 2);
            check((int) sandMethod.invoke(null, level, target.getX(), target.getZ()) == y - 1,
                    "Modern sand scan starts from live surface at " + y);
        }
        helper.succeed();
    }

    /** Keep test overrides off NightConfig's auto-saving Windows file/watcher path. */
    private static final class CommonConfigScope implements AutoCloseable {
        private final com.electronwill.nightconfig.core.CommentedConfig previous;
        private CommonConfigScope() {
            var spec = com.hbm.ntm.config.HbmCommonConfig.SPEC;
            try {
                var field = net.minecraftforge.common.ForgeConfigSpec.class.getDeclaredField("childConfig");
                field.setAccessible(true);
                previous = (com.electronwill.nightconfig.core.CommentedConfig) field.get(spec);
            } catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
            spec.setConfig(copyConfig(previous));
        }
        @Override public void close() { com.hbm.ntm.config.HbmCommonConfig.SPEC.setConfig(previous); }
    }

    private static com.electronwill.nightconfig.core.CommentedConfig copyConfig(
            com.electronwill.nightconfig.core.UnmodifiableConfig source) {
        var copy = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        source.valueMap().forEach((key, value) -> copy.valueMap().put(key,
                value instanceof com.electronwill.nightconfig.core.UnmodifiableConfig nested ? copyConfig(nested) : value));
        return copy;
    }

    private static int total(List<ItemStack> stacks) { return stacks.stream().mapToInt(ItemStack::getCount).sum(); }
    private static int countItem(List<ItemStack> stacks, Item item) { return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum(); }
    private static ResourceLocation id(String path) { return new ResourceLocation(HbmNtm.MOD_ID, path); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static List<com.google.gson.JsonObject> falloutR2bFamilies() {
        var result = new ArrayList<com.google.gson.JsonObject>();
        for (String data : FalloutR2bStateFixtures.FAMILIES) result.add(com.google.gson.JsonParser.parseString(data).getAsJsonObject());
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bInput")
    public static void falloutR2bSourceStatesRejectWrongBitsAndKeepCollisionBoundaries(GameTestHelper helper) {
        int states = 0, cases = 0;
        for (var family : falloutR2bFamilies()) {
            var block = falloutFamilyFixtureState(family.getAsJsonArray("rows").get(0).getAsJsonObject()).getBlock();
            for (var state : block.getStateDefinition().getPossibleStates()) {
                var sourceValues = new HashSet<Integer>();
                for (var element : family.getAsJsonArray("rows")) if (falloutFamilyFixtureMatches(element.getAsJsonObject(), state)) sourceValues.add(element.getAsJsonObject().get("meta").getAsInt());
                for (int meta = -2; meta <= 16; meta++) {
                    boolean expected = meta == -1 || sourceValues.size() == 1 && sourceValues.contains(meta);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, meta) == expected,
                            "source bits, independent derived fields and ambiguous inverse: " + state + " selector=" + meta + " source=" + sourceValues); cases++;
                }
                states++;
            }
        }
        HbmNtm.LOGGER.info("FALLOUT_R2B_INPUT_STATES={} CASES={}", states, cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bOutput")
    public static void falloutR2bCanonicalOutputsKeepSourceFieldsBeforeNativeCallbacks(GameTestHelper helper) throws Exception {
        var owner = com.hbm.ntm.radiation.LegacyFalloutConversions.class;
        var resolve = owner.getDeclaredMethod("resolveOutcome", String.class, int.class, int.class, List.class, int.class); resolve.setAccessible(true);
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        try {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            for (var family : falloutR2bFamilies()) for (var element : family.getAsJsonArray("rows")) {
                var row = element.getAsJsonObject(); String source = family.get("source").getAsString();
                if (List.of("hbm_ntm_rebirth:pwr_block", "hbm_ntm_rebirth:icf_block", "hbm_ntm_rebirth:pile_block", "hbm_ntm_rebirth:pile_device").contains(source)) continue;
                var warnings = new ArrayList<String>(); var outcome = resolve.invoke(null, source, row.get("meta").getAsInt(), 1, warnings, 0);
                if (source.contains("_double_slab") && row.get("meta").getAsInt() != 0) {
                    check(outcome == null && warnings.size() == 1, "unapproved double-slab raw output remains rejected rather than silently losing bit8: " + row); continue;
                }
                check(outcome != null && warnings.isEmpty(), "source canonical output resolves: " + row);
                var stateMethod = outcome.getClass().getDeclaredMethod("state"); stateMethod.setAccessible(true);
                @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) stateMethod.invoke(outcome);
                check(falloutFamilyFixtureMatches(row, function.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState()))), "output retains source-owned fields: " + row); cases++;
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        HbmNtm.LOGGER.info("FALLOUT_R2B_CANONICAL_OUTPUTS={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bShared")
    public static void falloutR2bJsonAndManualRejectBeforeRandomAndKeepExplicitRaw(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (String path : List.of("basalt", "block_slag_broken", "concrete_stairs", "deco_crt", "deco_toaster", "red_cable_box", "steel_scaffold", "mass_storage")) {
                var family = falloutR2bFamilies().stream().filter(f -> f.get("source").getAsString().equals(HbmNtm.MOD_ID + ":" + path)).findFirst().orElseThrow();
                var row = family.getAsJsonArray("rows").get(family.getAsJsonArray("rows").size() - 1).getAsJsonObject(); var state = falloutFamilyFixtureState(row); int raw = row.get("meta").getAsInt();
                for (int selector : new int[]{raw, raw == 0 ? 1 : 0}) for (int route = 0; route < 3; route++) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE); boolean expected = selector == raw;
                    long seed = 27133L + cases; var reference = seedSourceFalloutSelection(seed); if (expected) reference.nextInt(1); level.random.setSeed(seed);
                    scope.custom(falloutLogRule(family.get("source").getAsString(), selector, "minecraft:gold_block"));
                    boolean actual = route == 0 ? com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched()
                            : route == 1 ? new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(state.getBlock()).mM(selector).prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1)).eval(level, pos, state, 20D)
                            : com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, selector, 20D).matched();
                    if (route == 2 && !expected) reference.nextInt(1);
                    check(actual == (route == 2 || expected), "named JSON/manual/explicit raw use shared source gate: " + path + " route=" + route);
                    check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong(), "source rejection occurs before selection RNG");
                    check(level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "source metadata lookup never touches world RNG"); cases++;
                }
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 48, "eight mechanisms x two selectors x three routes, including equal-valued VARIANT properties with different owners"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bNoop")
    public static void falloutR2bActualSameSourceOutputPreservesNoteAndDerivedStates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos);
        try {
            var note = Blocks.NOTE_BLOCK.defaultBlockState().setValue(NoteBlock.NOTE, 12);
            level.setBlock(pos, note, Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), Blocks.NOTE_BLOCK, 0), "selected note output accepted despite different explicit input");
            check(level.getBlockState(pos) == note, "old note metadata0 no-op preserves pitch12 rather than resetting it");
            try (var scope = new FalloutLogConfigScope()) {
                scope.custom(falloutLogRule("minecraft:stone", null, "minecraft:noteblock"));
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty()
                        && com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                        && level.getBlockState(pos) == note, "exact old noteblock name shares source meta0 no-op through JSON");
            }
            var scaffold = ModBlocks.legacyBlock("steel_scaffold").get().defaultBlockState().setValue(com.hbm.ntm.block.SteelScaffoldBlock.AXIS, Direction.Axis.X).setValue(com.hbm.ntm.block.SteelScaffoldBlock.CROSSWISE, true);
            level.setBlock(pos, scaffold, Block.UPDATE_NONE);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), scaffold.getBlock(), 8) && level.getBlockState(pos) == scaffold, "same source metadata8 retains independent X-axis crosswise flag");
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bTrinket")
    public static void falloutR2bTrinketUsesLoadedYawAndPreservesVariantAtModernHeights(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        for (String path : List.of("bobblehead", "plushie", "snowglobe")) for (int y : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(y); var previous = level.getBlockState(pos); var block = ModBlocks.legacyBlock(path).get();
            try {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_NONE); var be = (TrinketBlockEntity) level.getBlockEntity(pos); be.setVariant(2);
                for (int yaw = 0; yaw < 16; yaw++) {
                    be.setYawSteps(yaw);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, pos, level.getBlockState(pos), yaw), "matching actual BE supplies exact yaw");
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, pos, level.getBlockState(pos), yaw ^ 1), "variant is not world yaw");
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(block.defaultBlockState(), yaw), "bare state has no yaw");
                    int output = (yaw + 3) & 15;
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, output), "existing yaw setter accepts selected source output");
                    check(level.getBlockEntity(pos) == be && be.yawSteps() == output && be.variant() == 2, "changing yaw preserves BE identity and Variant"); cases++;
                }
                var far = pos.offset(160000, 0, 160000);
                check(!level.hasChunkAt(far) && !com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, far, block.defaultBlockState(), 0) && !level.hasChunkAt(far), "context lookup does not load chunks");
            } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        }
        check(cases == 144, "three carriers x three dynamic heights x sixteen yaw values"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bPlacement")
    public static void falloutR2bSelectedStatePlacementUsesBothJsonBranchesAndManualAtModernHeights(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (String path : List.of("block_slag_broken", "concrete_stairs", "deco_crt", "deco_toaster", "red_cable_box", "steel_scaffold", "mass_storage")) {
                var family = falloutR2bFamilies().stream().filter(f -> f.get("source").getAsString().equals(HbmNtm.MOD_ID + ":" + path)).findFirst().orElseThrow();
                var row = family.getAsJsonArray("rows").get(family.getAsJsonArray("rows").size() - 1).getAsJsonObject(); int meta = row.get("meta").getAsInt();
                var block = falloutFamilyFixtureState(row).getBlock(); String source = path.equals("block_slag_broken") ? "hbm:tile.block_slag" : family.get("source").getAsString();
                for (int y : explosionBarkHeights(level, anchor)) {
                    var pos = anchor.atY(y); var previous = level.getBlockState(pos);
                    try {
                        for (int route = 0; route < 3; route++) {
                            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                            var rule = falloutLogRule("minecraft:stone", null, source); rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(meta));
                            if (route == 1) { rule.addProperty("chance", 0D); rule.add("secondarySubstitutions", rule.remove("primarySubstitution")); }
                            scope.custom(rule);
                            boolean result = route == 2 ? new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(Blocks.STONE).prim(new com.hbm.util.Tuple.Triplet<>(block, meta, 1)).eval(level, pos, Blocks.STONE.defaultBlockState(), 20D)
                                    : com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched();
                            check(result && falloutFamilyFixtureMatches(row, level.getBlockState(pos)), "actual placement retains chosen source fields after native callbacks: " + path + " route=" + route + " y=" + y); cases++;
                        }
                    } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
                }
            }
        }
        check(cases == 63, "seven source mechanisms x three dynamic heights x JSON primary/secondary/manual placement");
        HbmNtm.LOGGER.info("FALLOUT_R2B_ACTUAL_PLACEMENTS={}", cases); helper.succeed();
    }

    private static List<com.google.gson.JsonObject> falloutR2bNativeRows() {
        var rows = new ArrayList<com.google.gson.JsonObject>();
        for (String text : FalloutR2bNativeFixtures.ROWS) rows.add(com.google.gson.JsonParser.parseString(text).getAsJsonArray().get(0).getAsJsonObject());
        return rows;
    }

    private static Set<Integer> falloutR2bNativeValues(List<com.google.gson.JsonObject> rows, BlockState state) {
        var values = new HashSet<Integer>();
        for (var row : rows) if (falloutFamilyFixtureMatches(row, state)) values.add(row.get("meta").getAsInt());
        return values;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bNativeInput")
    public static void falloutR2bNativeMetadataSeparatesExactFieldsCollisionsAndFluidBoundaries(GameTestHelper helper) {
        var rows = falloutR2bNativeRows(); int states = 0, cases = 0;
        for (var id : com.google.gson.JsonParser.parseString(FalloutR2bNativeFixtures.SCOPE).getAsJsonArray()) {
            var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id.getAsString()));
            for (var state : block.getStateDefinition().getPossibleStates()) {
                var values = falloutR2bNativeValues(rows, state);
                for (int meta = -2; meta <= 16; meta++) {
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, meta) == (meta == -1 || values.size() == 1 && values.contains(meta)),
                            "native stored fields versus source identity/provenance loss: " + state + " meta=" + meta + " source=" + values); cases++;
                }
                states++;
            }
        }
        HbmNtm.LOGGER.info("FALLOUT_R2B_NATIVE_STATES={} SELECTORS={}", states, cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bNativeNames")
    public static void falloutR2bNativeSourceNamesUseIdentityWithoutInventingUnknownMetadata(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var rows = falloutR2bNativeRows(); int cases = 0;
        var families = new LinkedHashMap<String, List<com.google.gson.JsonObject>>();
        for (var row : rows) {
            String status = row.get("status").getAsString();
            if (status.equals("collision_red_brown_source_identity") || status.equals("native_numeric_level_identity_unresolved")) continue;
            families.computeIfAbsent(row.get("source").getAsString(), key -> new ArrayList<>()).add(row);
        }
        try (var scope = new FalloutLogConfigScope()) {
            for (var family : families.entrySet()) {
                var blocks = new HashSet<Block>(); family.getValue().forEach(row -> blocks.add(falloutFamilyFixtureState(row).getBlock()));
                for (int meta : new int[]{-2, -1, 0, 1, 2, 5, 8, 9, 14, 15, 16}) {
                    scope.custom(falloutLogRule(family.getKey(), meta, "minecraft:gold_block"));
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.loadReport().warnings().isEmpty(), "reviewed native source name loads: " + family.getKey());
                    var predicate = falloutLoadedPredicate(falloutLoadedEntries().get(0));
                    for (var block : blocks) for (var state : block.getStateDefinition().getPossibleStates()) {
                        boolean identity = family.getValue().stream().anyMatch(row -> falloutFamilyFixtureMatches(row, state));
                        var values = falloutR2bNativeValues(rows, state);
                        check(predicate.test(falloutLoadedContext(level, pos, state)) == (identity && (meta == -1 || values.size() == 1 && values.contains(meta))),
                                "source identity and raw selector remain independent: " + family.getKey() + " meta=" + meta + " state=" + state); cases++;
                    }
                }
            }
        }
        HbmNtm.LOGGER.info("FALLOUT_R2B_NATIVE_NAMED_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bNativeOutputs")
    public static void falloutR2bNativeSourceOutputsKeepExactFieldsAndRejectLossyAliases(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos);
        var resolve = com.hbm.ntm.radiation.LegacyFalloutConversions.class.getDeclaredMethod("resolveOutcome", String.class, int.class, int.class, List.class, int.class); resolve.setAccessible(true);
        int outputs = 0, rejected = 0;
        try {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            for (var row : falloutR2bNativeRows()) {
                String status = row.get("status").getAsString();
                if (row.get("source").getAsString().equals("minecraft:flower_pot") && !status.equals("exact_natural_empty_pot")) continue;
                var warnings = new ArrayList<String>();
                var outcome = resolve.invoke(null, row.get("source").getAsString(), row.get("meta").getAsInt(), 1, warnings, 0);
                if (status.startsWith("collision")) {
                    check(outcome == null && !warnings.isEmpty(), "source information loss cannot silently approve an output: " + row); rejected++; continue;
                }
                check(outcome != null && warnings.isEmpty(), "exact source output resolves: " + row);
                var method = outcome.getClass().getDeclaredMethod("state"); method.setAccessible(true);
                @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) method.invoke(outcome);
                check(falloutFamilyFixtureMatches(row, function.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState()))), "canonical fields before native callbacks: " + row); outputs++;
            }
            for (var id : com.google.gson.JsonParser.parseString(FalloutR2bNativeFixtures.SCOPE).getAsJsonArray()) {
                String name = id.getAsString();
                if (List.of("minecraft:moving_piston", "minecraft:dirt", "minecraft:furnace", "minecraft:redstone_torch", "minecraft:redstone_wall_torch", "minecraft:iron_door").contains(name)) continue;
                var warnings = new ArrayList<String>(); var outcome = resolve.invoke(null, name, 0, 1, warnings, 0);
                check(outcome != null && warnings.isEmpty(), "literal split/native default0 keeps existing published output contract: " + name);
                var method = outcome.getClass().getDeclaredMethod("state"); method.setAccessible(true);
                @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) method.invoke(outcome);
                check(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(function.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())).getBlock()).toString().equals(name), "literal modern output does not become another subtype: " + name);
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        HbmNtm.LOGGER.info("FALLOUT_R2B_NATIVE_OUTPUTS={} LOSSY_REJECTED={}", outputs, rejected); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bNativeIdentity")
    public static void falloutR2bNativeOutputChecksActualSourceIdentityAndSharedDefaultNoop(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        for (int y : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(y); var previous = level.getBlockState(pos);
            try (var scope = new FalloutLogConfigScope()) {
                var furnace = Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.EAST).setValue(FurnaceBlock.LIT, true);
                level.setBlock(pos, furnace, Block.UPDATE_NONE);
                var rule = falloutLogRule("minecraft:stone", null, "minecraft:furnace"); rule.getAsJsonArray("primarySubstitution").get(0).getAsJsonArray().set(1, new com.google.gson.JsonPrimitive(5)); scope.custom(rule);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                        && !level.getBlockState(pos).getValue(FurnaceBlock.LIT) && level.getBlockState(pos).getValue(FurnaceBlock.FACING) == Direction.EAST, "same metadata does not imply same old lit/unlit source ID"); cases++;
                var note = Blocks.NOTE_BLOCK.defaultBlockState().setValue(NoteBlock.NOTE, 12); level.setBlock(pos, note, Block.UPDATE_NONE);
                var factory = com.hbm.ntm.radiation.LegacyFalloutConversions.class.getDeclaredMethod("block", Block.class, int.class); factory.setAccessible(true);
                var outcome = factory.invoke(null, Blocks.NOTE_BLOCK, 1); var method = outcome.getClass().getDeclaredMethod("state"); method.setAccessible(true);
                @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) method.invoke(outcome);
                check(function.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState())) == note, "shared default-table outcome preserves actual source equivalence as well as JSON/manual"); cases++;
                level.setBlock(pos, Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), Block.UPDATE_NONE);
                scope.custom(falloutLogRule("minecraft:stone", null, "minecraft:double_stone_slab"));
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, Blocks.STONE.defaultBlockState(), 20D).matched()
                        && level.getBlockState(pos).getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE,
                        "same metadata0 does not merge old single/double slab source identity"); cases++;
                for (Block modern : List.of(Blocks.STONE_SLAB, Blocks.STONE_STAIRS)) {
                    level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), modern, 0)
                            && level.getBlockState(pos).is(modern), "literal later Block argument keeps its existing modern identity despite an old-name collision"); cases++;
                }
            } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        }
        check(cases == 15, "shared source identity/no-op and literal-modern-ID contracts at three dimension heights"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bLostLayers")
    public static void falloutR2bRestoredLayerCarriersKeepSourceHeightCollisionAndSupport(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        for (String path : List.of("leaves_layer", "oil_spill")) for (int y : explosionBarkHeights(level, anchor)) {
            var block = ModBlocks.legacyBlock(path).get(); var property = block.getStateDefinition().getProperty("layers");
            check(property != null, "old stored low3 layer bits need an actual typed carrier: " + path);
            var pos = anchor.atY(y); var previous = level.getBlockState(pos); var below = level.getBlockState(pos.below());
            try {
                for (int meta = 0; meta < 8; meta++) {
                    var row = new com.google.gson.JsonObject(); row.addProperty("block", HbmNtm.MOD_ID + ":" + path); var props = new com.google.gson.JsonObject(); props.addProperty("layers", meta + 1); row.add("properties", props); var state = falloutFamilyFixtureState(row);
                    check(Math.abs(state.getShape(level, pos).max(Direction.Axis.Y) - (meta + 1) / 8D) < 1e-9, "source selection/render height uses(meta+1)/8");
                    var collision = state.getCollisionShape(level, pos); check(meta == 0 ? collision.isEmpty() : Math.abs(collision.max(Direction.Axis.Y) - meta / 8D) < 1e-9, "source collision is one layer below selection");
                    level.setBlock(pos.below(), state, Block.UPDATE_NONE);
                    check(state.canSurvive(level, pos) == (meta == 7), "only full same-layer support is valid; geometry cannot be ignored");
                    level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE); level.setBlock(pos, state, Block.UPDATE_NONE);
                    var query = new AABB(pos.getX() + .25D, pos.getY() + .01D, pos.getZ() + .25D,
                            pos.getX() + .75D, pos.getY() + .02D, pos.getZ() + .75D);
                    check(level.getBlockCollisions(null, query).iterator().hasNext() == (meta > 0), "entity collision query sees source layer thickness, not only an isolated shape getter");
                    for (int selector = -2; selector <= 16; selector++) check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, selector) == (selector == -1 || selector == meta), "layer carrier is source canonical low3, raw bit8 not invented");
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, meta) && level.getBlockState(pos) == state, "same source layer output stays exact"); cases++;
                }
            } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); level.setBlock(pos.below(), below, Block.UPDATE_NONE); }
        }
        check(cases == 48, "two carriers x three heights x eight source levels"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bLostDirection")
    public static void falloutR2bRestoredDirectionsRetainSourceYawAndCrateInventory(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int cases = 0;
        try {
            var player = FakePlayerFactory.getMinecraft(level);
            float yaw = player.getYRot();
            try {
                for (String path : List.of("crate_iron", "crate_steel", "crate_desh", "crate_tungsten", "steel_beam")) {
                    var block = ModBlocks.legacyBlock(path).get(); check(block.getStateDefinition().getProperty("facing") != null || block.getStateDefinition().getProperty("source_state") != null, "source placement needs its actual typed carrier: " + path);
                    for (int quadrant = 0; quadrant < 4; quadrant++) {
                        player.setYRot(quadrant * 90F); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_NONE);
                        block.setPlacedBy(level, pos, block.defaultBlockState(), player, new ItemStack(block));
                        int expected = (path.equals("steel_beam") ? new int[]{3,4,2,5} : new int[]{2,5,3,4})[quadrant];
                        check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level.getBlockState(pos), expected), "crate and DecoBlock have opposite source yaw arrays");
                        var be = level.getBlockEntity(pos);
                        if (be instanceof StorageCrateBlockEntity crate) crate.asContainerView().setItem(0, new ItemStack(Items.DIAMOND, 7));
                        check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, expected), "source direction output resolves without re-running placement yaw");
                        check(level.getBlockEntity(pos) == be, "orientation metadata does not replace existing BE");
                        if (be instanceof StorageCrateBlockEntity crate) { check(crate.asContainerView().getItem(0).getCount() == 7, "crate contents survive orientation/no-op"); crate.clearItems(); }
                        cases++;
                    }
                }
            } finally { player.setYRot(yaw); }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(cases == 20, "five missing direction carriers with independent source yaw arrays"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bLostBeamColor")
    public static void falloutR2bBeamColorRemainsIndependentOfIncomingMaskAndLampSource(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4));
        var beam = ModBlocks.SPOTLIGHT_BEAM.get(); var color = beam.getStateDefinition().getProperty("color"); check(color != null, "world beam color0/1/2 must not be confused with BE direction mask");
        var propagate = com.hbm.ntm.block.LegacySpotlightBlock.class.getDeclaredMethod("propagateBeam", net.minecraft.world.level.Level.class, BlockPos.class, Direction.class, int.class, int.class);
        var saved = new LinkedHashMap<BlockPos, BlockState>();
        saved.put(anchor, level.getBlockState(anchor));
        for (Direction direction : Direction.values()) for (int offset = 1; offset <= 8; offset++) {
            var pos = anchor.relative(direction, offset); saved.put(pos, level.getBlockState(pos));
        }
        try {
            for (int metadata = 0; metadata < 3; metadata++) {
                for (var pos : saved.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                propagate.invoke(null, level, anchor, Direction.EAST, 5, metadata);
                for (int x = 1; x < 5; x++) {
                    var pos = anchor.east(x); var state = level.getBlockState(pos); check(state.is(beam) && com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, metadata), "propagation writes source world color independently of travel direction");
                    var entity = (SpotlightBeamBlockEntity) level.getBlockEntity(pos); entity.setDirection(Direction.UP, true);
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, metadata) && entity.directions().containsAll(List.of(Direction.EAST, Direction.UP)), "new direction does not mutate color");
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), beam, metadata) && level.getBlockEntity(pos) == entity, "same color output retains mask owner");
                }
            }
            for (int metadata = 1; metadata <= 2; metadata++) {
                for (var pos : saved.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                Block source = metadata == 1 ? ModBlocks.LAMP_TRITIUM_GREEN_ON.get() : ModBlocks.LAMP_TRITIUM_BLUE_ON.get();
                level.setBlock(anchor, source.defaultBlockState(), Block.UPDATE_NONE);
                for (Direction direction : Direction.values()) for (int offset = 1; offset < 8; offset++) {
                    var state = level.getBlockState(anchor.relative(direction, offset));
                    check(state.is(beam) && com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, metadata), "actual tritium onPlace supplies its green/blue color on all six source directions");
                }
            }
        } finally { for (var entry : saved.entrySet()) level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bTungstenStoredState")
    public static void falloutR2bTungstenTickReplacesPlacementDirectionWithStoredColdHotState(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        var block = ModBlocks.CRATE_TUNGSTEN.get();
        for (int y : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(y); var previous = level.getBlockState(pos);
            try {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_NONE);
                var crate = (StorageCrateBlockEntity) level.getBlockEntity(pos);
                crate.asContainerView().setItem(0, new ItemStack(Items.DIAMOND, 7));
                for (int direction = 2; direction <= 5; direction++) {
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, direction), "transient tungsten placement direction is representable");
                    crate.tick();
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level.getBlockState(pos), 0)
                            && !com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level.getBlockState(pos), direction), "first server tick overwrites direction with source cold0, not a retained fictitious facing"); cases++;
                }
                crate.addEnergy(level, pos, 1L, Direction.UP);
                for (int tick = 1; tick <= 5; tick++) {
                    crate.tick(); int expected = tick < 5 ? 1 : 0;
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level.getBlockState(pos), expected)
                            && crate.isHot() == (expected == 1), "old five-tick timer decrements before writing exact hot1/cold0: tick=" + tick); cases++;
                }
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, 1)
                        && !crate.isHot() && com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level.getBlockState(pos), 1), "configured raw world hot1 does not fabricate heatTimer; next native tick owns recomputation");
                crate.tick(); check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level.getBlockState(pos), 0), "native tick recomputes cold after external hot-state write");
                check(level.getBlockEntity(pos) == crate && crate.asContainerView().getItem(0).getCount() == 7, "all transient/heat state writes preserve one inventory BE"); crate.clearItems();
            } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        }
        check(cases == 27, "three heights x four transient directions and five heat ticks"); helper.succeed();
    }

    private static List<com.google.gson.JsonObject> falloutR2bFacingFamilies() {
        var families = new ArrayList<com.google.gson.JsonObject>();
        for (String text : FalloutR2bFacingFixtures.FAMILIES) families.add(com.google.gson.JsonParser.parseString(text).getAsJsonObject());
        return families;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bFacingInput")
    public static void falloutR2bFacingUsesActualReaderProjectionInsteadOfFacingOrdinal(GameTestHelper helper) {
        int states = 0, comparisons = 0;
        for (var family : falloutR2bFacingFamilies()) {
            var block = falloutFamilyFixtureState(family.getAsJsonArray("rows").get(0).getAsJsonObject()).getBlock();
            for (var state : block.getStateDefinition().getPossibleStates()) {
                var values = new HashSet<Integer>();
                for (var element : family.getAsJsonArray("rows")) if (falloutFamilyFixtureMatches(element.getAsJsonObject(), state)) values.add(element.getAsJsonObject().get("meta").getAsInt());
                check(values.size() <= 1, "reviewed natural reader domain never assigns conflicting metadata; extra modern directions stay unrepresented: " + state);
                for (int selector = -2; selector <= 16; selector++) {
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, selector) == (selector == -1 || values.contains(selector)), "source reader projection: " + state + " source=" + values + " selector=" + selector); comparisons++;
                }
                states++;
            }
        }
        check(states == 478 && comparisons == 9082, "fixed100 identities and all478 registered states x19 source selectors");
        HbmNtm.LOGGER.info("FALLOUT_R2B_FACING_STATES={} SELECTORS={}", states, comparisons); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bFacingOutput")
    public static void falloutR2bFacingCanonicalOutputPreservesSourceIdentityAndIndependentFields(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos); int outputs = 0;
        var resolve = com.hbm.ntm.radiation.LegacyFalloutConversions.class.getDeclaredMethod("resolveOutcome", String.class, int.class, int.class, List.class, int.class); resolve.setAccessible(true);
        try {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            for (var family : falloutR2bFacingFamilies()) for (var element : family.getAsJsonArray("rows")) {
                var row = element.getAsJsonObject(); if (row.get("input_only").getAsBoolean()) continue;
                var warnings = new ArrayList<String>(); var selected = resolve.invoke(null, family.get("source").getAsString(), row.get("meta").getAsInt(), 1, warnings, 0);
                check(selected != null && warnings.isEmpty(), "canonical source direction output loads: " + row);
                var method = selected.getClass().getDeclaredMethod("state"); method.setAccessible(true);
                @SuppressWarnings("unchecked") var function = (java.util.function.Function<Object, BlockState>) method.invoke(selected);
                check(falloutFamilyFixtureMatches(row, function.apply(falloutLoadedContext(level, pos, Blocks.STONE.defaultBlockState()))), "output sets source-owned facing before native callbacks: " + row); outputs++;
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(outputs == 454, "456reader rows, two blast-door opposite-axis input duplicates have canonical N/E outputs");
        HbmNtm.LOGGER.info("FALLOUT_R2B_FACING_OUTPUTS={}", outputs); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bFacingShared")
    public static void falloutR2bFacingJsonManualAndExplicitRawShareReaderGateBeforeRandom(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        try (var scope = new FalloutLogConfigScope()) {
            for (String path : List.of("block_c4", "deco_computer", "capacitor_gold", "nuke_mike", "barbed_wire", "anvil_iron", "machine_thresher", "safe")) {
                var family = falloutR2bFacingFamilies().stream().filter(f -> f.get("source").getAsString().equals(HbmNtm.MOD_ID + ":" + path)).findFirst().orElseThrow();
                var row = family.getAsJsonArray("rows").get(0).getAsJsonObject(); var state = falloutFamilyFixtureState(row); int meta = row.get("meta").getAsInt();
                for (int y : explosionBarkHeights(level, anchor)) {
                    var pos = anchor.atY(y); var previous = level.getBlockState(pos);
                    try {
                        for (int selector : new int[]{meta, 16}) for (int route = 0; route < 3; route++) {
                            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE); boolean expected = selector == meta || route == 2;
                            scope.custom(falloutLogRule(family.get("source").getAsString(), selector, "minecraft:gold_block"));
                            long seed = 17333L + cases; var reference = seedSourceFalloutSelection(seed); if (expected) reference.nextInt(1); level.random.setSeed(seed);
                            boolean actual = route == 0 ? com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, 20D).matched()
                                    : route == 1 ? new com.hbm.config.FalloutConfigJSON.FalloutEntry().mB(state.getBlock()).mM(selector).prim(new com.hbm.util.Tuple.Triplet<>(Blocks.GOLD_BLOCK, 0, 1)).eval(level, pos, state, 20D)
                                    : com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, state, selector, 20D).matched();
                            check(actual == expected && level.getBlockState(pos).is(expected ? Blocks.GOLD_BLOCK : Blocks.STONE), "JSON/manual/raw share reader mapping at dynamic height: " + path + " y=" + y);
                            check(com.hbm.config.FalloutConfigJSON.rand.nextLong() == reference.nextLong() && level.random.nextLong() == net.minecraft.util.RandomSource.create(seed).nextLong(), "reader rejection precedes source weight RNG and does not touch world RNG"); cases++;
                        }
                    } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
                }
            }
        }
        check(cases == 144, "eight source mappings x three heights x two selectors x three routes"); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bFacingPlacement")
    public static void falloutR2bFacingActualOutputsAndUnknownReadersKeepNativeOwnership(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos);
        try {
            for (String path : List.of("capacitor_gold", "deco_computer", "safe", "anvil_iron", "machine_battery", "nuke_mike")) {
                var family = falloutR2bFacingFamilies().stream().filter(f -> f.get("source").getAsString().equals(HbmNtm.MOD_ID + ":" + path)).findFirst().orElseThrow();
                var rows = family.getAsJsonArray("rows"); var first = rows.get(0).getAsJsonObject(); var next = rows.get(rows.size() - 1).getAsJsonObject(); var block = falloutFamilyFixtureState(first).getBlock();
                level.setBlock(pos, falloutFamilyFixtureState(first), Block.UPDATE_NONE); var entity = level.getBlockEntity(pos);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, next.get("meta").getAsInt()) && falloutFamilyFixtureMatches(next, level.getBlockState(pos)), "actual chosen output uses reader direction: " + path);
                check(level.getBlockEntity(pos) == entity, "same-block direction update retains original BE: " + path);
            }
            for (String path : List.of("crane_extractor", "crane_grabber", "crane_boxer", "crane_inserter", "crane_unboxer")) {
                var block = ModBlocks.legacyBlock(path).get();
                check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(block.defaultBlockState(), 2), "unapproved bare-state reader is not guessed from FACING: " + path);
                check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(block.defaultBlockState(), -1), "wildcard preserves explicit block identity while specific bits remain unknown");
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bFacingAdditional")
    public static void falloutR2bRemainingPureStatesUseSourceCanonicalFieldsAndProtectedMatrices(GameTestHelper helper) {
        int families = 0, states = 0;
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4)); var previous = level.getBlockState(pos);
        try {
            for (String text : FalloutR2bFacingFixtures.ADDITIONAL) {
                var family = com.google.gson.JsonParser.parseString(text).getAsJsonObject(); var rows = family.getAsJsonArray("rows");
                var block = falloutFamilyFixtureState(rows.get(0).getAsJsonObject()).getBlock();
                for (var state : block.getStateDefinition().getPossibleStates()) {
                    var values = new HashSet<Integer>(); for (var element : rows) if (falloutFamilyFixtureMatches(element.getAsJsonObject(), state)) values.add(element.getAsJsonObject().get("meta").getAsInt());
                    check(values.size() == 1, "resolved source reader covers each extra modern facing or source direction exactly once: " + state);
                    for (int selector = -2; selector <= 16; selector++) check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, selector) == (selector == -1 || values.contains(selector)), "source canonical fields versus protected modern directions: " + state + " selector=" + selector);
                    level.setBlock(pos, state, Block.UPDATE_NONE); var entity = level.getBlockEntity(pos); int metadata = values.iterator().next();
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, metadata) && level.getBlockState(pos) == state && level.getBlockEntity(pos) == entity, "actual same source output preserves modern facing/BE: " + family.get("source"));
                    states++;
                }
                families++;
            }
        } finally { level.setBlock(pos, previous, Block.UPDATE_NONE); }
        check(families == 23, "13 ordinary source0 and10 reader directions, separately from five BE contexts");
        HbmNtm.LOGGER.info("FALLOUT_R2B_ADDITIONAL_FAMILIES={} STATES={}", families, states); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bCraneOwner")
    public static void falloutR2bCraneActualMetadataAndExactSetterPreserveOverridesAndRejectDetachedState(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(4, 4, 4)); int cases = 0;
        for (String path : List.of("crane_extractor", "crane_grabber", "crane_boxer", "crane_inserter", "crane_unboxer")) for (int y : explosionBarkHeights(level, anchor)) {
            var pos = anchor.atY(y); var previous = level.getBlockState(pos); var block = ModBlocks.legacyBlock(path).get();
            try {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_NONE); var owner = (CraneLogisticsBlockEntity) level.getBlockEntity(pos);
                for (int override = -1; override < 6; override++) for (int source = 0; source < 6; source++) {
                    check(owner.setLegacyInputSide(source), "exact setter supports six canonical source states");
                    var saved = owner.saveWithoutMetadata(); saved.putByte("CraneOutputOverride", (byte) override); owner.load(saved);
                    // Deliberately retain an inconsistent blockstate: source metadata is the actual runtime BE input.
                    level.setBlock(pos, level.getBlockState(pos).setValue(com.hbm.ntm.block.CraneLogisticsBlock.FACING, Direction.from3DDataValue((source + 1) % 6)), Block.UPDATE_NONE);
                    BlockState mismatched = level.getBlockState(pos); int oldOverride = owner.getOutputOverrideOrdinal();
                    for (int selector = -2; selector <= 6; selector++) check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, pos, mismatched, selector) == (selector == -1 || selector == source), "actual own inputSide wins over stale FACING");
                    check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(mismatched, source), "bare crane state cannot stand in for actual BE metadata");
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, source)
                            && level.getBlockState(pos) == mismatched && owner.getOutputOverrideOrdinal() == oldOverride && level.getBlockEntity(pos) == owner, "same source no-op does not repair stale FACING or materialize output override");
                    int requested = (source + 2) % 6;
                    check(com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, requested)
                            && owner.getInputSide().get3DDataValue() == requested && level.getBlockState(pos).getValue(com.hbm.ntm.block.CraneLogisticsBlock.FACING) == Direction.from3DDataValue(requested)
                            && owner.getOutputOverrideOrdinal() == oldOverride && level.getBlockEntity(pos) == owner, "exact world-meta output changes one owner field without screwdriver toggle/swap"); cases++;
                }
                check(!owner.setLegacyInputSide(-1) && !owner.setLegacyInputSide(6), "exact setter rejects wrap/clamp directions");
                var far = pos.offset(160000, 0, 160000);
                check(!level.hasChunkAt(far) && !com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, far, block.defaultBlockState(), 0) && !level.hasChunkAt(far), "context gate does not load an absent chunk");
                level.removeBlockEntity(pos);
                var chunk = level.getChunkAt(pos); var actual = level.getBlockState(pos);
                check(!chunk.getBlockEntities().containsKey(pos), "missing-owner fixture has no live native owner");
                check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, pos, actual, 0)
                        && !chunk.getBlockEntities().containsKey(pos), "metadata query does not lazily create a native owner");
                check(!com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, 0)
                        && !chunk.getBlockEntities().containsKey(pos), "same crane ID without its native owner does not fabricate one");
                var wrong = new CraneLogisticsBlockEntity(pos, actual, CraneLogisticsBlockEntity.Kind.ROUTER);
                level.setBlockEntity(wrong);
                check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, pos, actual, 0)
                        && !com.hbm.ntm.radiation.LegacyFalloutConversions.applyLegacyBuilderOutcome(level, pos, Blocks.STONE.defaultBlockState(), block, 0)
                        && chunk.getBlockEntities().get(pos) == wrong, "wrong-kind native owner is rejected without replacement");
                wrong.setRemoved();
                check(!com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(level, pos, actual, 0)
                        && chunk.getBlockEntities().get(pos) == wrong, "removed owner is rejected without cleanup or creation");
            } finally { level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE); level.setBlock(pos, previous, Block.UPDATE_NONE); }
        }
        check(cases == 630, "five kinds x three dynamic heights x seven override states x six actual inputs");
        HbmNtm.LOGGER.info("FALLOUT_R2B_CRANE_OWNER_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "falloutR2bOwnerShapes")
    public static void falloutR2bSourceShapesAndSixWayPneumaticCarrierAgreeWithRuntimeDirections(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 4, 4));
        for (String path : List.of("foundry_outlet", "foundry_slagtap")) for (Direction direction : Direction.Plane.HORIZONTAL) {
            var block = ModBlocks.legacyBlock(path).get(); var state = block.defaultBlockState().setValue(com.hbm.ntm.block.FoundryOutletBlock.FACING, direction);
            var shape = state.getShape(level, pos).bounds();
            check(direction == Direction.NORTH ? shape.minZ == 10D / 16D : direction == Direction.SOUTH ? shape.maxZ == 6D / 16D : direction == Direction.WEST ? shape.minX == 10D / 16D : shape.maxX == 6D / 16D, "foundry geometry and inputSide use one old cardinal metadata convention");
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, direction.get3DDataValue()), "foundry source side gate matches runtime orientation");
        }
        for (String path : List.of("steel_wall", "steel_corner")) for (Direction direction : Direction.Plane.HORIZONTAL) {
            var state = ModBlocks.legacyBlock(path).get().defaultBlockState().setValue(com.hbm.ntm.block.LegacySteelStructureBlock.FACING, direction);
            check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(state, direction.get3DDataValue()), "steel placement/screw/shape share source cardinal identity");
            if (path.endsWith("corner")) check(state.getShape(level, pos).bounds().equals(new AABB(0, 0, 0, 1, 1, 1)) && state.getCollisionShape(level, pos).toAabbs().size() > 1, "corner source full-cube selection differs from three-piece collision");
            else {
                var box = state.getCollisionShape(level, pos).bounds();
                check(direction == Direction.EAST ? box.maxX == 2D / 16D : direction != Direction.WEST || box.minX == 14D / 16D, "steel wall E/W collision obeys old bounds");
            }
        }
        var pneumatic = ModBlocks.legacyBlock("pneumatic_storage_access").get();
        check(pneumatic.getStateDefinition().getPossibleStates().size() == 6, "access preserves both old vertical directions");
        for (Direction direction : Direction.values()) check(com.hbm.ntm.radiation.LegacyFalloutConversions.matchesKnownLegacyMetadata(pneumatic.defaultBlockState().setValue(com.hbm.ntm.block.PneumaticStorageAccessBlock.FACING, direction), direction.get3DDataValue()), "six-way access is exact source ordinal");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "focusedConfigNamespace")
    public static void resistanceConfigExplicitNamespacesDoNotOverwriteHbmItems(GameTestHelper helper) throws Exception {
        for (Class<?> config : List.of(com.hbm.ntm.radiation.HazmatResistanceConfig.class,
                com.hbm.ntm.damage.DamageResistanceConfig.class)) {
            var resolve = config.getDeclaredMethod("item", String.class);
            resolve.setAccessible(true);
            for (String id : List.of("minecraft:hazmat_helmet", "othermod:hazmat_helmet")) {
                check(resolve.invoke(null, id) == null, config.getSimpleName() + " must not redirect " + id + " to HBM armor");
            }
            check(resolve.invoke(null, "minecraft:iron_ingot") == Items.IRON_INGOT,
                    "explicit vanilla item retains its exact registry identity");
            for (String id : List.of("hazmat_helmet", "hbm:hazmat_helmet", HbmNtm.MOD_ID + ":hazmat_helmet")) {
                check(resolve.invoke(null, id) == ModItems.HAZMAT_HELMET.get(), "existing HBM aliases remain valid: " + id);
            }
            for (String id : List.of("minecraft:air", "othermod:missing_item", "INVALID ITEM", "")) {
                check(resolve.invoke(null, id) == null, "missing or invalid item stays rejected: " + id);
            }
        }
        helper.succeed();
    }

    private ParityRepairGameTests() { }
}
