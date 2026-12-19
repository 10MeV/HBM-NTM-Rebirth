package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.ArcWelderBlockEntity;
import com.hbm.ntm.blockentity.AssemblyMachineBlockEntity;
import com.hbm.ntm.blockentity.ChemicalPlantBlockEntity;
import com.hbm.ntm.blockentity.ElectrolyserBlockEntity;
import com.hbm.ntm.blockentity.FusionPlasmaForgeBlockEntity;
import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.menu.RecipeTransferMenu;
import com.hbm.ntm.menu.RecipeTransferMenu.Result;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.recipe.BlastFurnaceRecipe;
import com.hbm.ntm.recipe.ElectrolyserMetalRecipe;
import com.hbm.ntm.recipe.ElectrolyserRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.LiquefactionRecipe;
import com.hbm.ntm.recipe.MixerRecipe;
import com.hbm.ntm.recipe.PyroOvenRecipe;
import com.hbm.ntm.recipe.RotaryFurnaceRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The same menu preview and server action as the JEI handler, using a fresh player per fixture. */
@PrefixGameTestTemplate(false)
public final class IndustrialRecipeTransferGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void ammoPressTransfersEveryDefaultIntoItsFixedGridAndProducesExactOutput(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_AMMO_PRESS.get())) {
            var press = (com.hbm.ntm.blockentity.AmmoPressBlockEntity) f.host;
            var recipes = com.hbm.ntm.recipe.AmmoPressRecipeRuntime.recipes(f.level);
            check(recipes.size() == 89, "89 published ammo press defaults");
            for (int index = 0; index < recipes.size(); index++) {
                var recipe = recipes.get(index);
                f.clear();
                press.setSelectedRecipeIndex(index);
                int source = f.inventory();
                for (var input : recipe.inputs()) if (input != null) f.set(source++, example(input));
                var before = f.snapshot();
                var request = RecipeTransferMenu.request(recipe);
                check(f.receiver().fillRecipe(f.player, request, false) == Result.READY,
                        "ammo preview " + recipe.getId());
                f.unchanged(before, "ammo preview is read only " + recipe.getId());
                f.send(request);
                check(recipe.matchesGrid(press.getItems()) && f.player.getInventory().isEmpty(),
                        "exact counted fixed grid " + recipe.getId());
                com.hbm.ntm.blockentity.AmmoPressBlockEntity.serverTick(f.level, f.pos, press.getBlockState(), press);
                check(ItemStack.matches(recipe.output(), f.stack(9)), "ammo output " + recipe.getId());
                for (int slot = 0; slot < 9; slot++) check(f.stack(slot).isEmpty(), "ammo exact debit " + slot);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void ammoPressTransferRejectsWrongSelectionAndReservesWholeMaximumBatches(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_AMMO_PRESS.get())) {
            var press = (com.hbm.ntm.blockentity.AmmoPressBlockEntity) f.host;
            var recipe = (com.hbm.ntm.recipe.AmmoPressRecipe) f.recipe("ammo_press/m357_bp");
            var request = RecipeTransferMenu.request(recipe);
            press.setSelectedRecipeIndex(-1);
            f.rejected(request, Result.UNAVAILABLE, "ammo requires explicit selection");
            press.setSelectedRecipeIndex(com.hbm.ntm.recipe.AmmoPressRecipeRuntime.recipes(f.level).indexOf(recipe));
            f.set(10, example(recipe.input(1)).copyWithCount(5));
            f.set(11, example(recipe.input(4)).copyWithCount(2));
            f.rejected(request, Result.MISSING, "missing casing cannot partially debit lead or powder");
            f.set(12, example(recipe.input(7)).copyWithCount(2));
            f.set(0, new ItemStack(Items.DIRT));
            f.rejected(request, Result.OCCUPIED, "unused ammo cell must be empty");
            f.set(0, ItemStack.EMPTY);
            f.set(9, new ItemStack(Items.STONE, 64));
            request.putBoolean("Max", true);
            f.send(request);
            check(f.stack(1).getCount() == 4 && f.stack(4).getCount() == 2 && f.stack(7).getCount() == 2
                    && f.stack(10).getCount() == 1 && f.stack(11).isEmpty() && f.stack(12).isEmpty()
                    && ItemStack.matches(f.stack(9), new ItemStack(Items.STONE, 64)),
                    "two complete batches; preserve output and one excess lead");
            f.set(9, ItemStack.EMPTY);
            com.hbm.ntm.blockentity.AmmoPressBlockEntity.serverTick(f.level, f.pos, press.getBlockState(), press);
            check(ItemStack.matches(f.stack(9), recipe.output().copyWithCount(32)), "both batches produce together");
            press.setSelectedRecipeIndex(-1);
            f.rejected(request, Result.UNAVAILABLE, "deselected ammo cannot transfer");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderTransfersCompleteRecipesAndExecutesMotor(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            var welder = (ArcWelderBlockEntity) f.host;
            var recipes = GenericMachineRecipeRuntime.recipes(f.level, GenericMachineRecipe.Machine.ARC_WELDER)
                    .stream().filter(recipe -> {
                        String path = recipe.getId().getPath();
                        return path.equals("arc_welder/motor") || path.startsWith("arc_welder/dense_wire_")
                                || path.startsWith("arc_welder/welded_plate_") || path.startsWith("arc_welder/lde_");
                    }).toList();
            check(recipes.size() == 17 && f.inventory() == 8, "expected 17 industrial recipes and eight welder slots");
            for (var recipe : recipes) {
                f.transferBatch(recipe, recipe.getItemInputs(), 0);
                check(welder.getSelectedRecipeDefinition() == recipe, "welder accepts " + recipe.getId());
                f.clear();
            }
            var request = RecipeTransferMenu.request(f.recipe("arc_welder/motor"));
            f.set(8, plate(3));
            f.set(43, wire(2));
            var before = f.snapshot();
            f.receiver().handleTypedMenuAction(f.player, HbmNetworkActions.INDUSTRIAL_TRANSFER, 7, request);
            f.unchanged(before, "stale container");
            f.send(RecipeTransferMenu.request(f.recipe("blast_furnace/firebrick")));
            f.unchanged(before, "wrong recipe type");
            f.send(request);
            check(ItemStack.matches(f.stack(0), plate(2)) && ItemStack.matches(f.stack(1), wire(2))
                    && f.stack(2).isEmpty() && ItemStack.matches(f.stack(8), plate(1))
                    && f.stack(43).isEmpty(), "ordinary transfer takes exactly two of each, including hotbar");
            before = f.snapshot();
            f.send(request);
            f.unchanged(before, "already complete");
            for (int tick = 1; tick <= 100; tick++) {
                welder.setPower(400);
                ArcWelderBlockEntity.serverTick(f.level, f.pos, welder.getBlockState(), welder);
                check(welder.isProcessing() && welder.getPower() == 0 && welder.getProgress() == tick % 100,
                        "motor work tick " + tick);
            }
            check(f.stack(0).isEmpty() && f.stack(1).isEmpty()
                    && ItemStack.matches(f.stack(3), new ItemStack(ModItems.MOTOR.get(), 2)),
                    "one transferred batch produces exactly two motors");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderShiftAndMaxTransferProtectExistingStacks(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            f.shift(8, 0, plate(5));
            f.shift(43, 1, wire(3));
            check(ItemStack.matches(f.menu.quickMoveStack(f.player, 0), plate(5))
                    && f.stack(0).isEmpty() && ItemStack.matches(f.stack(43), plate(5)), "shift back to hotbar");
            f.clear();
            f.shift(8, 4, new ItemStack(ModItems.BATTERY_REDSTONE.get()));
            f.shift(8, 5, new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get()));
            f.shift(8, 6, new ItemStack(ModItems.UPGRADE_SPEED_1.get()));
            f.shift(8, 7, new ItemStack(ModItems.UPGRADE_POWER_1.get()));
            f.set(3, new ItemStack(ModItems.MOTOR.get()));
            f.set(2, plate(1));
            f.set(8, wire(7));
            var request = RecipeTransferMenu.request(f.recipe("arc_welder/motor"));
            f.rejected(request, Result.MISSING, "one plate missing");
            var tagged = plate(8);
            tagged.getOrCreateTag().putString("owner", "other");
            f.set(9, tagged.copy());
            f.rejected(request, Result.MISSING, "distinct NBT cannot top up the occupied slot");
            f.set(10, plate(6));
            f.set(0, new ItemStack(Items.DIRT));
            f.rejected(request, Result.OCCUPIED, "foreign material");
            f.set(0, ItemStack.EMPTY);
            var before = f.snapshot();
            request.putBoolean("Max", true);
            check(f.receiver().fillRecipe(f.player, request, false) == Result.READY, "maximum preview");
            f.unchanged(before, "maximum preview");
            f.send(request);
            check(ItemStack.matches(f.stack(0), wire(6)) && f.stack(1).isEmpty()
                    && ItemStack.matches(f.stack(2), plate(6)) && ItemStack.matches(f.stack(8), wire(1))
                    && ItemStack.matches(f.stack(9), tagged) && ItemStack.matches(f.stack(10), plate(1)),
                    "three whole batches retain spare items and the original input slot");
            for (int i = 3; i < 8; i++) check(ItemStack.matches(before.get(i), f.stack(i)), "protected slot " + i);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderTransferChoosesAStackableAlternativeForTheWholeBatch(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            var manager = f.level.getRecipeManager();
            var saved = List.copyOf(manager.getRecipes());
            try {
                var choices = Ingredient.of(Items.ENDER_PEARL, Items.IRON_INGOT);
                for (int amount : new int[] { 17, 2 }) {
                    var recipe = new GenericMachineRecipe(new ResourceLocation("test", "welder_alternatives"),
                            GenericMachineRecipe.Machine.ARC_WELDER, "test.alternatives", 1, 1,
                            List.of(HbmIngredient.of(choices, amount)), List.of(),
                            List.of(HbmItemOutput.of(new ItemStack(Items.COPPER_INGOT))),
                            List.of(), List.of(), ItemStack.EMPTY, false, null, null, null);
                    manager.replaceRecipes(List.of(recipe));
                    var request = RecipeTransferMenu.request(recipe);
                    for (int slot = 8; slot < 11; slot++) f.set(slot, new ItemStack(Items.ENDER_PEARL, 16));
                    if (amount == 17) f.rejected(request, Result.MISSING, "a 16-stack cannot hold the required 17");
                    f.set(11, new ItemStack(Items.IRON_INGOT, 35));
                    if (amount == 17) {
                        f.send(request);
                        check(ItemStack.matches(f.stack(0), new ItemStack(Items.IRON_INGOT, 17))
                                && f.stack(11).getCount() == 18, "ordinary transfer skips an impossible tag member");
                    }
                    request.putBoolean("Max", true);
                    f.send(request);
                    check(ItemStack.matches(f.stack(0), new ItemStack(Items.IRON_INGOT, 34))
                            && f.stack(11).getCount() == 1, "maximum transfer uses actual slot capacity");
                    for (int slot = 8; slot < 11; slot++) check(f.stack(slot).getCount() == 16, "spare variants untouched");
                    var host = (ArcWelderBlockEntity) f.host;
                    host.setPower(1);
                    ArcWelderBlockEntity.serverTick(f.level, f.pos, host.getBlockState(), host);
                    check(f.stack(0).getCount() == 34 - amount && f.stack(3).is(Items.COPPER_INGOT),
                            "transfer and machine agree on batch size");
                    f.clear();
                }
            } finally {
                manager.replaceRecipes(saved);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderTransferLeavesSpecificInputsForTheirOwnSlots(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            var manager = f.level.getRecipeManager();
            var saved = List.copyOf(manager.getRecipes());
            try {
                var choices = Ingredient.of(Items.IRON_INGOT, Items.COPPER_INGOT);
                var recipe = new GenericMachineRecipe(new ResourceLocation("test", "welder_overlap"),
                        GenericMachineRecipe.Machine.ARC_WELDER, "test.overlap", 1, 1,
                        List.of(HbmIngredient.of(choices, 2), HbmIngredient.of(Items.IRON_INGOT, 1)),
                        List.of(), List.of(HbmItemOutput.of(new ItemStack(Items.GOLD_INGOT))),
                        List.of(), List.of(), ItemStack.EMPTY, false, null, null, null);
                manager.replaceRecipes(List.of(recipe));
                var request = RecipeTransferMenu.request(recipe);
                var host = (ArcWelderBlockEntity) f.host;
                for (boolean existing : new boolean[] {false, true}) {
                    f.set(existing ? 0 : 8, new ItemStack(Items.IRON_INGOT, existing ? 1 : 2));
                    f.set(9, new ItemStack(Items.COPPER_INGOT, 2));
                    f.send(request);
                    check(host.getSelectedRecipeDefinition() == recipe && f.stack(9).isEmpty()
                            && f.stack(8).getCount() == (existing ? 0 : 1),
                            "reserve iron for the exact ingredient, existing=" + existing);
                    host.setPower(1);
                    ArcWelderBlockEntity.serverTick(f.level, f.pos, host.getBlockState(), host);
                    check(f.stack(0).isEmpty() && f.stack(1).isEmpty() && f.stack(3).is(Items.GOLD_INGOT),
                            "the legacy slot-first matcher settles both positions");
                    f.clear();
                }
                f.set(8, new ItemStack(Items.IRON_INGOT, 9));
                f.set(9, new ItemStack(Items.COPPER_INGOT, 8));
                request.putBoolean("Max", true);
                f.send(request);
                check(ItemStack.matches(f.stack(0), new ItemStack(Items.COPPER_INGOT, 8))
                        && ItemStack.matches(f.stack(1), new ItemStack(Items.IRON_INGOT, 4))
                        && f.stack(8).getCount() == 5 && f.stack(9).isEmpty(), "four complete batches and five spare");
                f.clear();
                f.set(0, new ItemStack(Items.IRON_INGOT));
                f.set(1, new ItemStack(Items.COPPER_INGOT, 2));
                f.set(8, new ItemStack(Items.IRON_INGOT));
                f.set(9, new ItemStack(Items.COPPER_INGOT, 2));
                var before = f.snapshot();
                f.send(request);
                f.unchanged(before, "a second iron would make the first slot claim the wrong ingredient");
                check(host.getSelectedRecipeDefinition() == recipe, "the original batch must remain executable");
            } finally {
                manager.replaceRecipes(saved);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderMaxTransferChecksCompetingAlternatives(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            f.set(8, new ItemStack(Items.IRON_INGOT, 4));
            f.set(9, new ItemStack(Items.COPPER_INGOT, 4));
            f.set(10, new ItemStack(Items.GOLD_INGOT));
            runOverlappingBatches(f, List.of(
                    HbmIngredient.of(Ingredient.of(Items.IRON_INGOT, Items.COPPER_INGOT), 2),
                    HbmIngredient.of(Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT), 1)), 2);
            check(f.stack(8).getCount() == 2 && f.stack(9).isEmpty() && f.stack(10).getCount() == 1,
                    "only copper covers the first stack while preserving enough iron for the second");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderTransferRemapsSparseSharedIngredients(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            f.set(2, new ItemStack(Items.IRON_INGOT));
            f.set(8, new ItemStack(Items.COPPER_INGOT));
            runOverlappingBatches(f, List.of(
                    HbmIngredient.of(Ingredient.of(Items.IRON_INGOT, Items.COPPER_INGOT), 1),
                    HbmIngredient.of(Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT), 1)), 1);
            check(f.stack(8).isEmpty(), "use the existing iron for the second ingredient");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void arcWelderMaxTransferRunsEveryUnequalRepeatedBatch(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ARC_WELDER.get())) {
            f.set(0, new ItemStack(Items.IRON_INGOT));
            f.set(8, new ItemStack(Items.IRON_INGOT, 5));
            runOverlappingBatches(f, List.of(HbmIngredient.of(Items.IRON_INGOT, 2),
                    HbmIngredient.of(Items.IRON_INGOT, 1)), 2);
            check(f.stack(8).isEmpty(), "six ingots paid for both batches");
        }
        helper.succeed();
    }

    private static void runOverlappingBatches(Fixture f, List<HbmIngredient> inputs, int batches) {
        var manager = f.level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        try {
            var recipe = new GenericMachineRecipe(new ResourceLocation("test", "welder_competing_inputs"),
                    GenericMachineRecipe.Machine.ARC_WELDER, "test.competing", 1, 1, inputs, List.of(),
                    List.of(HbmItemOutput.of(new ItemStack(Items.EMERALD))),
                    List.of(), List.of(), ItemStack.EMPTY, false, null, null, null);
            manager.replaceRecipes(List.of(recipe));
            var request = RecipeTransferMenu.request(recipe);
            request.putBoolean("Max", batches > 1);
            var before = f.snapshot();
            check(f.receiver().fillRecipe(f.player, request, false) == Result.READY, "valid overlapping transfer");
            f.unchanged(before, "overlap preview");
            f.send(request);
            var welder = (ArcWelderBlockEntity) f.host;
            welder.setPower(batches);
            for (int n = 1; n <= batches; n++) {
                ArcWelderBlockEntity.serverTick(f.level, f.pos, welder.getBlockState(), welder);
                check(ItemStack.matches(f.stack(3), new ItemStack(Items.EMERALD, n))
                        && welder.getPower() == batches - n, "must execute the entire transfer, batch " + n);
            }
            check(f.stack(0).isEmpty() && f.stack(1).isEmpty() && f.stack(2).isEmpty(), "no stranded ingredients");
        } finally {
            manager.replaceRecipes(saved);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void industrialTransfersRespectUnorderedAndSingleInputs(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ROTARY_FURNACE.get())) {
            var recipe = (RotaryFurnaceRecipe) f.recipe("rotary_furnace/aluminium_flux");
            f.transferBatch(recipe, recipe.inputs(), 0);
        }
        try (var f = open(helper, ModBlocks.MACHINE_BLAST_FURNACE.get())) {
            var recipe = (BlastFurnaceRecipe) f.recipe("blast_furnace/firebrick");
            f.set(1, new ItemStack(Items.CLAY_BALL));
            f.set(5, new ItemStack(Items.CLAY_BALL, 6));
            f.set(6, example(recipe.inputs().get(0)));
            f.send(RecipeTransferMenu.request(recipe));
            check(recipe.matches(f.stack(1), f.stack(2)) && f.stack(1).getCount() == 7
                    && f.player.getInventory().isEmpty() && f.stack(0).isEmpty(), "reversed blast furnace inputs");
        }
        try (var f = open(helper, ModBlocks.MACHINE_PYROOVEN.get())) {
            var recipe = (PyroOvenRecipe) f.recipe("pyro_oven/soot_from_tar");
            f.transferBatch(recipe, List.of(recipe.inputItem().orElseThrow()), 1);
        }
        try (var f = open(helper, ModBlocks.MACHINE_MIXER.get())) {
            var recipe = (MixerRecipe) f.recipe("mixer/alumina_fluorite");
            f.transferBatch(recipe, List.of(recipe.solidInput().orElseThrow()), 1);
        }
        try (var f = open(helper, ModBlocks.MACHINE_CRYSTALLIZER.get())) {
            var recipe = (ItemProcessingRecipe) f.recipe("crystallizer/bedrock_ore_actinide_crumbs_slop");
            f.transferBatch(recipe, List.of(recipe.input()), 0);
            check(f.stack(0).getCount() == 64 && f.stack(0).hasTag(), "counted partial NBT input");
        }
        try (var f = open(helper, ModBlocks.MACHINE_CENTRIFUGE.get())) {
            var recipe = (ItemProcessingRecipe) f.recipe("crystallizer/bedrock_ore_actinide_crumbs_slop");
            f.set(f.inventory(), example(recipe.input()));
            f.rejected(RecipeTransferMenu.request(recipe), Result.UNAVAILABLE, "wrong processing machine");
        }
        try (var f = open(helper, ModBlocks.MACHINE_SHREDDER.get())) {
            for (String ore : List.of("iron", "copper", "gold")) {
                var recipe = (ItemProcessingRecipe) f.recipe("shredder/raw_" + ore);
                var input = example(recipe.input());
                check(input.getCount() == 2, "two raw materials per batch");
                f.set(0, input.copy());
                f.transferBatch(recipe, List.of(recipe.input()), 1);
                f.set(8, input.copyWithCount(1));
                f.set(30, input.copyWithCount(1));
                f.send(RecipeTransferMenu.request(recipe));
                check(ItemStack.matches(f.stack(8), input) && f.stack(2).isEmpty() && f.stack(30).isEmpty(),
                        "top up one incomplete batch before opening another slot");
                for (int i = 2; i < 8; i++) f.set(i, input.copy());
                f.set(30, input.copy());
                f.rejected(RecipeTransferMenu.request(recipe), Result.OCCUPIED, "preserve all nine complete stacks");
                f.clear();
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void industrialTransfersRespectSelectorsAndSharedSources(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ASSEMBLY_MACHINE.get())) {
            var recipe = (GenericMachineRecipe) f.recipe("assembly_machine/expensive_circuit");
            f.rejected(RecipeTransferMenu.request(recipe), Result.UNAVAILABLE, "no selected assembly recipe");
            check(((AssemblyMachineBlockEntity) f.host).selectRecipe(recipe.getInternalName()), "assembly selection");
            f.transferBatch(recipe, recipe.getItemInputs(), 4);
        }
        try (var f = open(helper, ModBlocks.MACHINE_CHEMICAL_PLANT.get())) {
            var plant = (ChemicalPlantBlockEntity) f.host;
            var locked = (GenericMachineRecipe) f.recipe("chemical_plant/aggregate");
            plant.setSelectedRecipe(locked.getInternalName());
            f.set(f.inventory(), example(locked.getItemInputs().get(0)));
            f.rejected(RecipeTransferMenu.request(locked), Result.UNAVAILABLE, "missing blueprint");
            f.clear();
            var recipe = (GenericMachineRecipe) f.recipe("chemical_plant/asphalt");
            check(plant.selectRecipe(recipe.getInternalName()), "plant selection");
            f.transferBatch(recipe, recipe.getItemInputs(), 4);
        }
        try (var f = open(helper, ModBlocks.MACHINE_PRECASS.get())) {
            var recipe = (GenericMachineRecipe) f.recipe("precass/beigeprints");
            check(((LegacyGenericSelectorMachineBlockEntity) f.host).selectRecipe(recipe.getInternalName()),
                    "precision assembly selection");
            f.transferBatch(recipe, recipe.getItemInputs(), 4);
        }
        try (var f = open(helper, ModBlocks.FUSION_PLASMA_FORGE.get())) {
            var forge = (FusionPlasmaForgeBlockEntity) f.host;
            var selected = (GenericMachineRecipe) f.recipe("plasma_forge/welded_plate_iron");
            var copper = (GenericMachineRecipe) f.recipe("plasma_forge/welded_plate_copper");
            check(forge.selectRecipe(selected.getInternalName()), "forge selection");
            f.transferBatch(copper, copper.getItemInputs(), 3);
            check(forge.getSelectedRecipeDefinition() == selected, "server tick owns automatic selection");
        }
        try (var f = open(helper, ModBlocks.MACHINE_BLAST_FURNACE.get())) {
            var manager = f.level.getRecipeManager();
            var saved = List.copyOf(manager.getRecipes());
            var repeated = new BlastFurnaceRecipe(new ResourceLocation("test", "shared_iron"),
                    List.of(HbmIngredient.of(Items.IRON_INGOT, 2), HbmIngredient.of(Items.IRON_INGOT, 2)),
                    List.of(HbmItemOutput.of(new ItemStack(Items.IRON_BLOCK))), 1);
            try {
                manager.replaceRecipes(List.of(repeated));
                var request = RecipeTransferMenu.request(repeated);
                request.putBoolean("Max", true);
                f.set(5, new ItemStack(Items.IRON_INGOT, 11));
                f.send(request);
                check(f.stack(1).getCount() == 4 && f.stack(2).getCount() == 4 && f.stack(5).getCount() == 3,
                        "both inputs draw from one source without overbooking");
            } finally {
                manager.replaceRecipes(saved);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void industrialTransferPreservesDistinctStacksAcrossTwelveInputs(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ASSEMBLY_MACHINE.get())) {
            var manager = f.level.getRecipeManager();
            var saved = List.copyOf(manager.getRecipes());
            try {
                var recipe = new GenericMachineRecipe(new ResourceLocation("test", "assembly_twelve"),
                        GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, "test.twelve", 1, 1,
                        java.util.Collections.nCopies(12, HbmIngredient.of(Items.IRON_INGOT, 2)), List.of(),
                        List.of(HbmItemOutput.of(new ItemStack(Items.IRON_BLOCK))),
                        List.of(), List.of(), ItemStack.EMPTY, false, null, null, null);
                manager.replaceRecipes(List.of(recipe));
                check(((AssemblyMachineBlockEntity) f.host).selectRecipe(recipe.getInternalName()), "select 12 inputs");
                var request = RecipeTransferMenu.request(recipe);
                request.putBoolean("Max", true);
                for (int i = 0; i < 12; i++) {
                    if (i == 11) f.rejected(request, Result.MISSING,
                            "33 items in 11 distinct stacks cannot fill 12 pairs");
                    var stack = new ItemStack(Items.IRON_INGOT, 3);
                    stack.getOrCreateTag().putInt("batch", i);
                    f.set(f.inventory() + i, stack);
                }
                f.send(request);
                for (int i = 0; i < 12; i++) {
                    var spare = f.stack(f.inventory() + i);
                    check(spare.getCount() == 1 && spare.getTag().getInt("batch") == i
                            && ItemStack.matches(f.stack(4 + i), spare.copyWithCount(2)),
                            "independent tagged pair and remainder " + i);
                }
            } finally {
                manager.replaceRecipes(saved);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void industrialTransferChoosesAnInputThatActuallySwitchesTheRecipe(GameTestHelper helper) {
        try (var f = open(helper, ModBlocks.MACHINE_ASSEMBLY_MACHINE.get())) {
            var manager = f.level.getRecipeManager();
            var saved = List.copyOf(manager.getRecipes());
            try {
                var selected = new GenericMachineRecipe(new ResourceLocation("test", "assembly_iron"),
                        GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, "test.iron", 1, 1,
                        List.of(HbmIngredient.of(Items.IRON_INGOT, 1)), List.of(),
                        List.of(HbmItemOutput.of(new ItemStack(Items.IRON_BLOCK))),
                        List.of(), List.of(), ItemStack.EMPTY, false, null, "test.switch", null);
                var other = new GenericMachineRecipe(new ResourceLocation("test", "assembly_copper"),
                        GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, "test.copper", 1, 1,
                        List.of(HbmIngredient.of(Ingredient.of(Items.IRON_INGOT, Items.COPPER_INGOT), 2)), List.of(),
                        List.of(HbmItemOutput.of(new ItemStack(Items.COPPER_BLOCK))),
                        List.of(), List.of(), ItemStack.EMPTY, false, null, "test.switch", null);
                manager.replaceRecipes(List.of(selected, other));
                var host = (AssemblyMachineBlockEntity) f.host;
                check(host.selectRecipe(selected.getInternalName()), "select first recipe");
                var request = RecipeTransferMenu.request(other);
                request.putBoolean("Max", true);
                f.set(17, new ItemStack(Items.IRON_INGOT, 10));
                f.rejected(request, Result.UNAVAILABLE, "iron would keep the current selection");
                f.set(18, new ItemStack(Items.COPPER_INGOT, 5));
                f.send(request);
                check(ItemStack.matches(f.stack(4), new ItemStack(Items.COPPER_INGOT, 4))
                        && f.stack(17).getCount() == 10 && f.stack(18).getCount() == 1
                        && host.getSelectedRecipeDefinition() == selected, "reserve two reachable batches");
                AssemblyMachineBlockEntity.serverTick(f.level, f.pos, host.getBlockState(), host);
                check(host.getSelectedRecipeDefinition() == other, "only the machine tick switches recipes");
            } finally {
                manager.replaceRecipes(saved);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "industrial_transfer")
    public static void industrialTransfersRespectReloadedLiquefactionAndMetalCounts(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var liquid = new LiquefactionRecipe(new ResourceLocation("test", "clay"),
                HbmIngredient.of(Items.CLAY_BALL, 3), new HbmFluidStack(HbmFluids.WATER, 137));
        var marked = new ItemStack(Items.IRON_INGOT, 3);
        marked.getOrCreateTag().putString("metal_grade", "pure");
        var metal = new ElectrolyserMetalRecipe(new ResourceLocation("test", "metal"), HbmIngredient.exact(marked),
                null, null, List.of(new ItemStack(Items.EMERALD)), 1);
        try {
            manager.replaceRecipes(List.of(liquid, metal));
            try (var f = open(helper, ModBlocks.MACHINE_LIQUEFACTOR.get())) {
                f.transferBatch(liquid, List.of(liquid.input()), 0);
            }
            try (var f = open(helper, ModBlocks.MACHINE_ELECTROLYSER.get())) {
                var cell = (ElectrolyserBlockEntity) f.host;
                var displayed = ElectrolyserRecipeRuntime.displayRecipes(manager).stream()
                        .filter(page -> !page.isFluid()).findFirst().orElseThrow().metal();
                check(metal.getId().equals(displayed.recipeId()), "display retains current metal recipe ID");
                var request = RecipeTransferMenu.request(displayed.recipeId());
                f.set(21, marked.copyWithCount(4));
                cell.getInputTank().setFill(37);
                f.send(request);
                check(ItemStack.matches(f.stack(14), marked) && f.stack(21).getCount() == 1
                        && cell.getLastSelectedGui() == ElectrolyserBlockEntity.MODE_FLUID
                        && cell.getInputTank().getFill() == 37, "transfer without switching or clearing the fluid page");
                f.clear();
                cell.handleLegacyButton(f.player, 0, ElectrolyserBlockEntity.CONTROL_METAL_MODE);
                f.transferBatch(metal, List.of(metal.input()), 14);
                f.clear();
                f.set(21, marked.copy());
                var single = new ElectrolyserMetalRecipe(metal.getId(), HbmIngredient.exact(marked.copyWithCount(1)),
                        null, null, metal.byproducts(), 1);
                manager.replaceRecipes(List.of(single));
                f.send(request);
                check(f.stack(14).getCount() == 1 && f.stack(21).getCount() == 2, "reload uses live single count");
                manager.replaceRecipes(List.of(liquid));
                f.rejected(request, Result.UNAVAILABLE, "obsolete metal page");
            }
        } finally {
            manager.replaceRecipes(saved);
        }
        helper.succeed();
    }

    private static Fixture open(GameTestHelper helper, Block block) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "IndustrialTest"));
        player.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        var host = level.getBlockEntity(pos);
        var menu = ((MenuProvider) host).createMenu(6, player.getInventory(), player);
        player.containerMenu = menu;
        check(menu.stillValid(player), "open machine " + block);
        return new Fixture(level, pos, host, player, menu);
    }

    private record Fixture(ServerLevel level, BlockPos pos, BlockEntity host, FakePlayer player,
                           AbstractContainerMenu menu) implements AutoCloseable {
        int inventory() { return menu.slots.size() - 36; }
        ItemStack stack(int index) { return menu.getSlot(index).getItem(); }
        void set(int index, ItemStack stack) { menu.getSlot(index).set(stack); }
        RecipeTransferMenu receiver() { return (RecipeTransferMenu) menu; }
        Recipe<?> recipe(String path) {
            return level.getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID, path))
                    .orElseThrow(() -> new AssertionError("Missing recipe " + path));
        }
        List<ItemStack> snapshot() {
            return menu.slots.stream().map(slot -> slot.getItem().copy()).toList();
        }
        void unchanged(List<ItemStack> before, String reason) {
            for (int i = 0; i < before.size(); i++) check(ItemStack.matches(before.get(i), stack(i)), reason + " " + i);
            check(menu.getCarried().isEmpty(), reason + " cursor");
        }
        void send(CompoundTag data) {
            receiver().handleTypedMenuAction(player, HbmNetworkActions.INDUSTRIAL_TRANSFER, menu.containerId, data);
        }
        void rejected(CompoundTag data, Result result, String reason) {
            var before = snapshot();
            check(receiver().fillRecipe(player, data, false) == result, reason);
            send(data);
            unchanged(before, reason);
        }
        void shift(int from, int to, ItemStack stack) {
            set(from, stack.copy());
            check(ItemStack.matches(menu.quickMoveStack(player, from), stack) && stack(from).isEmpty()
                    && ItemStack.matches(stack(to), stack), "shift " + from + " to " + to);
        }
        void transferBatch(Recipe<?> recipe, List<HbmIngredient> inputs, int start) {
            var request = RecipeTransferMenu.request(recipe);
            for (int i = 0; i < inputs.size(); i++) set(inventory() + i, example(inputs.get(i)));
            var before = snapshot();
            var chunk = level.getChunkAt(pos);
            chunk.setUnsaved(false);
            check(receiver().fillRecipe(player, request, false) == Result.READY, "preview " + recipe.getId());
            check(!chunk.isUnsaved(), "preview marked the chunk for saving " + recipe.getId());
            unchanged(before, "preview " + recipe.getId());
            send(request);
            check(chunk.isUnsaved(), "committed transfer must mark the chunk for saving " + recipe.getId());
            for (int i = 0; i < inventory(); i++) {
                int n = i - start;
                var expected = n >= 0 && n < inputs.size() ? before.get(inventory() + n) : before.get(i);
                check(ItemStack.matches(stack(i), expected), recipe.getId() + " slot " + i);
            }
            check(player.getInventory().isEmpty(), "exact batch " + recipe.getId());
        }
        void clear() {
            player.getInventory().clearContent();
            for (int i = 0; i < inventory(); i++) if (!stack(i).isEmpty()) set(i, ItemStack.EMPTY);
        }
        @Override public void close() {
            clear();
            player.containerMenu = player.inventoryMenu;
            level.removeBlock(pos, false);
        }
    }

    private static ItemStack example(HbmIngredient ingredient) {
        return ingredient.displayStacks().stream().map(stack -> stack.copyWithCount(ingredient.count()))
                .filter(ingredient::test).findFirst().orElseThrow(() -> new AssertionError("Missing input " + ingredient));
    }
    private static ItemStack plate(int count) { return new ItemStack(ModItems.STEEL_PLATE.get(), count); }
    private static ItemStack wire(int count) { return new ItemStack(ModItems.legacyItem("wire_dense_mingrade").get(), count); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private IndustrialRecipeTransferGameTests() {}
}
