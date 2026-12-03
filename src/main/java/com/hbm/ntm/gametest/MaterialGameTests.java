package com.hbm.ntm.gametest;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.CrucibleSmeltingRecipeRuntime;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/** Source-backed coverage for legacy Mats identity and crucible fallback routing. */
@PrefixGameTestTemplate(false)
public final class MaterialGameTests {
    private MaterialGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(MaterialGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void legacySmeltableMaterialsReachCrucibleFallback(GameTestHelper helper) {
        assertFallback("ingot_meteorite", Mats.MAT_METEORICIRON);
        assertFallback("ingot_u233", Mats.MAT_U233);
        assertFallback("ingot_u235", Mats.MAT_U235);
        assertFallback("ingot_pu_mix", Mats.MAT_RGP);
        assertFallback("ingot_pu238", Mats.MAT_PU238);
        assertFallback("ingot_pu239", Mats.MAT_PU239);
        assertFallback("ingot_pu240", Mats.MAT_PU240);
        assertFallback("ingot_pu241", Mats.MAT_PU241);
        assertFallback("ingot_am_mix", Mats.MAT_RGA);
        assertFallback("ingot_am241", Mats.MAT_AM241);
        assertFallback("ingot_am242", Mats.MAT_AM242);
        assertFallback("ingot_neptunium", Mats.MAT_NEPTUNIUM);
        assertFallback("ingot_actinium", Mats.MAT_ACTINIUM);
        assertFallback("ingot_co60", Mats.MAT_CO60);
        assertFallback("ingot_au198", Mats.MAT_AU198);
        assertFallback("ingot_pb209", Mats.MAT_PB209);
        assertFallback("ingot_solinium", Mats.MAT_SOLINIUM);
        assertFallback("ingot_schrabidate", Mats.MAT_SCHRABIDATE);
        assertFallback("ingot_schraranium", Mats.MAT_SCHRARANIUM);
        assertFallback("ingot_gh336", Mats.MAT_GHIORSIUM);
        assertFallback("ingot_osmiridium", Mats.MAT_OSMIRIDIUM);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void legacyIngotRawCarriersRemainMaterialMapped(GameTestHelper helper) {
        assertIngotCarrier("ingot_neodymium", Mats.MAT_NEODYMIUM);
        assertIngotCarrier("ingot_borax", Mats.MAT_BORAX);
        assertIngotCarrier("ingot_sodium", Mats.MAT_SODIUM);
        assertIngotCarrier("ingot_strontium", Mats.MAT_STRONTIUM);
        assertIngotCarrier("ingot_slag", Mats.MAT_SLAG);
        helper.succeed();
    }

    private static void assertFallback(String path, NTMMaterial expectedMaterial) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
        if (item == null) {
            throw new AssertionError("missing registered material item: " + path);
        }
        ItemStack input = new ItemStack(item);
        assertSingle(path + " raw identity", Mats.getMaterialsFromItem(input), expectedMaterial);
        assertSingle(path + " crucible fallback", CrucibleSmeltingRecipeRuntime.baseMaterials((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial);
        assertSingle(path + " smelting fallback", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackGlyphidUsesLegacyLocomotionAndRejectsSolidSpawns(GameTestHelper helper) {
        var glyphid = new com.hbm.entity.mob.glyphid.EntityGlyphid(helper.getLevel());
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        glyphid.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        glyphid.setOnGround(true);
        for (double input : new double[] {0.65D, 1.0D, 2.0D}) {
            glyphid.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                    .setBaseValue(input);
            glyphid.getMoveControl().setWantedPosition(glyphid.getX(), glyphid.getY(), glyphid.getZ() + 4, 1);
            glyphid.getMoveControl().tick();
            assertNear("old AI acceleration", 0.1F, glyphid.getSpeed());
            assertNear("old AI forward input", (float) input, glyphid.zza);
        }
        helper.getLevel().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        if (glyphid.getCanSpawnHere()) throw new AssertionError("glyphid accepted a solid spawn");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackHeatingPreservesWholeStepsAndSimulation(GameTestHelper helper) {
        int checked = 0;
        for (var type : com.hbm.ntm.fluid.HbmFluids.all()) {
            var trait = type.getTrait(com.hbm.ntm.fluid.trait.HeatableFluidTrait.class);
            var method = com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType.BOILER;
            if (trait == null || trait.getEfficiency(method) <= 0 || trait.getFirstStep() == null) continue;
            var step = trait.getFirstStep();
            int heat = Math.max((int) (step.heatRequired() / trait.getEfficiency(method)), 1);
            var input = new com.hbm.ntm.fluid.HbmFluidTank(type, step.amountRequired() * 3);
            var output = new com.hbm.ntm.fluid.HbmFluidTank(step.producedType(), step.amountProduced() * 3);
            input.setFill(input.getMaxFill());
            var preview = com.hbm.ntm.fluid.HbmFluidThermalExchange.heat(input, output, method, heat, true);
            if (preview.inputUsed() != step.amountRequired() || preview.outputProduced() != step.amountProduced()
                    || input.getFill() != input.getMaxFill() || output.getFill() != 0) {
                throw new AssertionError(type.getName() + " simulation changed storage or rejected an affordable step");
            }
            var actual = com.hbm.ntm.fluid.HbmFluidThermalExchange.heat(input, output, method, heat, false);
            if (!preview.equals(actual) || input.getFill() != step.amountRequired() * 2
                    || output.getFill() != step.amountProduced()) {
                throw new AssertionError(type.getName() + " conversion differs from preview or violates step quantities");
            }
            output.setFill(output.getMaxFill() - step.amountProduced() + 1);
            if (com.hbm.ntm.fluid.HbmFluidThermalExchange.heat(input, output, method, heat, false).converted()) {
                throw new AssertionError(type.getName() + " accepted a partial output step");
            }
            checked++;
        }
        if (checked == 0) throw new AssertionError("no boiler heating traits checked");
        HbmNtm.LOGGER.info("Feedback heating boundary checks passed for {} boiler fluids", checked);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackRadiationUsesSourceValuesAndTickExposure(GameTestHelper helper) {
        var target = net.minecraft.world.entity.EntityType.COW.create(helper.getLevel());
        for (String path : List.of("ingot_u238", "powder_yellowcake")) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
            ItemStack stack = new ItemStack(item);
            float expected = path.equals("ingot_u238") ? 0.25F : 1.05F;
            var entries = com.hbm.ntm.radiation.HazardRegistry.getHazards(stack).stream()
                    .filter(entry -> entry.type() == com.hbm.ntm.radiation.HazardType.RADIATION).toList();
            if (entries.size() != 1) throw new AssertionError(path + " radiation entries: " + entries);
            assertNear(path + " single", expected,
                    com.hbm.ntm.radiation.HazardRegistry.getStackRadiation(stack));
            var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
            com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(stack, tooltip);
            String expectedText = path.equals("ingot_u238") ? "0.25RAD/s" : "1.05RAD/s";
            if (tooltip.stream().noneMatch(line -> line.getString().equals(expectedText))) {
                throw new AssertionError(path + " source tooltip missing " + expectedText + ": " + tooltip);
            }
            stack.setCount(16);
            assertNear(path + " stack", expected * 16,
                    com.hbm.ntm.radiation.HazardRegistry.getStackRadiation(stack));
            com.hbm.ntm.radiation.RadiationData.setRadiation(target, 0);
            for (int tick = 0; tick < 20; tick++) {
                com.hbm.ntm.radiation.HazardExposureUtil.applyHazards(target, stack);
            }
            assertNear(path + " 20 ticks", expected * 16,
                    com.hbm.ntm.radiation.RadiationData.getRadiation(target));
            HbmNtm.LOGGER.info("Feedback radiation verified {} single={} stack16={} exposure20ticks={}",
                    path, expected, expected * 16,
                    com.hbm.ntm.radiation.RadiationData.getRadiation(target));
        }
        ItemStack rod = new ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("rbmk_fuel_ueu").get());
        var modifier = new com.hbm.ntm.radiation.RbmkRadiationModifier(60, false);
        assertNear("fresh rod", 1, modifier.modify(rod, null, 1));
        rod.getOrCreateTag().putString("unrelated", "display-only");
        assertNear("fresh rod with unrelated NBT", 1, modifier.modify(rod, null, 1));
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackFuelAndGasUpgradeUseSourceContracts(GameTestHelper helper) {
        var fuel = new com.hbm.ntm.fuel.LegacyBurnTimeModule();
        if (fuel.getAshFromFuel(new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS))
                != com.hbm.ntm.fuel.LegacyBurnTimeModule.FuelAsh.WOOD) {
            throw new AssertionError("planks must produce wood ash");
        }
        var diesel = com.hbm.ntm.fluid.HbmFluids.DIESEL
                .getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class);
        if (diesel.getHeatEnergyPerBucket() != 550_000L) {
            throw new AssertionError("source diesel heat: " + diesel.getHeatEnergyPerBucket());
        }
        var cent = new com.hbm.ntm.blockentity.GasCentBlockEntity(net.minecraft.core.BlockPos.ZERO,
                com.hbm.ntm.registry.ModBlocks.MACHINE_GASCENT.get().defaultBlockState());
        cent.getItems().setStackInSlot(com.hbm.ntm.blockentity.GasCentBlockEntity.SLOT_UPGRADE,
                new ItemStack(com.hbm.ntm.registry.ModItems.UPGRADE_SPEED_1.get()));
        if (cent.getProcessingSpeed() != 150) throw new AssertionError("generic speed upgrade accepted");
        cent.getItems().setStackInSlot(com.hbm.ntm.blockentity.GasCentBlockEntity.SLOT_UPGRADE,
                new ItemStack(com.hbm.ntm.registry.ModItems.UPGRADE_GC_SPEED.get()));
        if (cent.getProcessingSpeed() != 80 || cent.getConsumption() != 300) {
            throw new AssertionError("gas centrifuge upgrade contract");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackCastingHasNoSentinelsAndRecipesAreMaterialized(GameTestHelper helper) {
        var alternatives = net.minecraft.world.item.crafting.Ingredient.fromJson(
                com.google.gson.JsonParser.parseString("[{\"tag\":\"hbm_ntm_rebirth:feedback_missing\"},"
                        + "{\"item\":\"minecraft:diamond\"}]"));
        var visible = com.hbm.ntm.recipe.HbmIngredient.of(alternatives, 1).displayStacks();
        if (visible.size() != 1 || !visible.get(0).is(net.minecraft.world.item.Items.DIAMOND)) {
            throw new AssertionError("missing union tag leaked a sentinel: " + visible);
        }
        for (NTMMaterial material : Mats.orderedList) {
            for (var mold : com.hbm.ntm.item.FoundryMoldItem.molds()) {
                ItemStack output = mold.getOutput(material);
                if (output.is(net.minecraft.world.item.Items.BARRIER)
                        || output.is(com.hbm.ntm.registry.ModItems.NOTHING.get())) {
                    throw new AssertionError("nonexistent casting " + material.names[0] + " / " + mold.name());
                }
            }
        }
        var recipes = helper.getLevel().getRecipeManager();
        var steel = (com.hbm.ntm.recipe.BlastFurnaceRecipe) recipes.byKey(
                new ResourceLocation(HbmNtm.MOD_ID, "blast_furnace/steel_from_ore")).orElseThrow();
        ItemStack slag = steel.outputs().get(1).representativeStack();
        if (!slag.is(com.hbm.ntm.registry.ModItems.legacyItem("ingot_slag").get()) || slag.getCount() != 2) {
            throw new AssertionError("source ore recipe must yield two slag ingots: " + slag);
        }
        for (String path : List.of("parts/billet_uranium_from_nuggets", "parts/billet_uranium_from_ingots",
                "parts/nugget_uranium_from_billet", "parts/ingot_uranium_from_billets", "parts/upgrade_gc_speed")) {
            if (recipes.byKey(new ResourceLocation(HbmNtm.MOD_ID, path)).isEmpty()) {
                throw new AssertionError("missing published recipe " + path);
            }
        }
        helper.succeed();
    }

    private static void assertNear(String subject, float expected, float actual) {
        if (Math.abs(expected - actual) > 0.0001F) {
            throw new AssertionError(subject + " expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertIngotCarrier(String path, NTMMaterial expectedMaterial) {
        if (!expectedMaterial.autogen.contains(MaterialShapes.INGOT)) {
            throw new AssertionError(path + " is missing legacy INGOT autogen shape");
        }
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
        if (item == null) {
            throw new AssertionError("missing registered material item: " + path);
        }
        ItemStack input = new ItemStack(item);
        assertSingle(path + " raw identity", Mats.getMaterialsFromItem(input), expectedMaterial, MaterialShapes.INGOT.q(1));
        assertSingle(path + " crucible fallback", CrucibleSmeltingRecipeRuntime.baseMaterials((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial, MaterialShapes.INGOT.q(1));
        assertSingle(path + " smelting fallback", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial, MaterialShapes.INGOT.q(1));
    }

    private static void assertSingle(String subject, List<MaterialStack> stacks, NTMMaterial expectedMaterial) {
        if (stacks.size() != 1 || stacks.get(0).material != expectedMaterial) {
            throw new AssertionError(subject + " expected " + expectedMaterial.names[0] + " but got " + stacks);
        }
    }

    private static void assertSingle(String subject, List<MaterialStack> stacks, NTMMaterial expectedMaterial, int expectedAmount) {
        if (stacks.size() != 1 || stacks.get(0).material != expectedMaterial || stacks.get(0).amount != expectedAmount) {
            throw new AssertionError(subject + " expected " + expectedMaterial.names[0] + " x" + expectedAmount + " but got " + stacks);
        }
    }
}
