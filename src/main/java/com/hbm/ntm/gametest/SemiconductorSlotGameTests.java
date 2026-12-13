package com.hbm.ntm.gametest;

import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.EuvLithographyBlock;
import com.hbm.ntm.block.SemiconductorMachineBlock;
import com.hbm.ntm.blockentity.AssemblyMachineBlockEntity;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.blockentity.ProcessingMachineBlockEntity;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.menu.EuvLithographyMenu;
import com.hbm.ntm.menu.SemiconductorMachineMenu;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipe.Machine;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.hbm.ntm.cleanroom.CleanroomYield;
import com.hbm.ntm.recipe.LegacyGenericRecipeImporter;
import com.hbm.ntm.recipe.LegacyMetaItemMappings;
import com.hbm.ntm.recipe.SolderingStationRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

/** Published semiconductor data and ordinary processing outside a cleanroom. */
@PrefixGameTestTemplate(false)
public final class SemiconductorSlotGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_assembly")
    public static void lithographyProcessorsReplaceLegacyCircuitInputs(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        var circuit = LegacyMetaItemMappings.CIRCUIT;
        check(LegacyMetaItemMappings.item(circuit, 4).isEmpty(), "no pressed wafer mapping");
        Map.of(5, "circuit_chip", 6, "high_performance_cpu", 9, "circuit_advanced",
                11, "circuit_bismoid", 15, "circuit_quantum", 16, "quantum_computing_unit",
                17, "circuit_controller_quantum", 19, "circuit_numitron").forEach((meta, name) ->
                check(item(name, 1).is(LegacyMetaItemMappings.requireItem(circuit, meta).get()), "circuit " + meta));
        var cpu = item("high_performance_cpu", 1);
        var quantum = item("quantum_computing_unit", 1);
        for (var entry : Map.of("circuit_bismoid", 2, "circuit_controller_advanced", 8,
                "circuit_quantum", 8, "circuit_controller_quantum", 24).entrySet()) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "soldering_station/" + entry.getKey());
            var solder = (SolderingStationRecipe) recipes.byKey(id).orElseThrow();
            int units = switch (entry.getKey()) {
                case "circuit_quantum" -> 2;
                case "circuit_controller_quantum" -> 8;
                default -> 0;
            };
            var input = solder.toppings().get(units > 0 ? 1 : 0);
            check(input.count() == entry.getValue() && input.test(cpu.copyWithCount(input.count())), "CPU count " + id);
            if (units > 0) {
                var first = solder.toppings().get(0);
                check(first.count() == units && first.test(quantum.copyWithCount(units)), "quantum unit count " + id);
            }
        }
        for (var entry : Map.of("vacuum_refinery", 2, "capacitorbismuth", 1, "capacitorspark", 8).entrySet()) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "assembly_machine/" + entry.getKey());
            var inputs = networkCopy((GenericMachineRecipe) recipes.byKey(id).orElseThrow()).getItemInputs();
            var expected = entry.getKey().equals("vacuum_refinery") ? cpu : quantum;
            check(inputs.stream().anyMatch(i -> i.count() == entry.getValue() && i.test(expected.copyWithCount(i.count()))),
                    "assembly processor input " + id);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_assembly", timeoutTicks = 200)
    public static void assembleSemiconductorMachineBodies(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 160, 8));
        var block = ModBlocks.MACHINE_ASSEMBLY_MACHINE.get();
        var state = block.defaultBlockState();
        level.getChunkAt(pos);
        level.setBlock(pos, state, 3);
        try {
            ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block)
                    .completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var machine = (AssemblyMachineBlockEntity) level.getBlockEntity(pos);
            assembleBody(machine, "transistor", 80, List.of(
                    item("plate_polymer", 4), item("wire_fine_copper", 2), item("billet_silicon", 1)));
            check(machine.getPower() == 92_000L, "one transistor costs exactly 80 processing ticks");
            assembleBody(machine, "ultrapure_water_machine", 400, List.of(
                    item("plate_steel", 12), item("tank_steel", 2), item("pipes_copper", 4),
                    item("motor", 2), item("circuit_basic", 1), new ItemStack(Items.GLASS, 4)));
            assembleBody(machine, "silicon_crystal_grower", 900, List.of(
                    item("plate_cast_steel", 8), item("plate_titanium", 8), item("motor", 2),
                    item("coil_tungsten", 4), item("pipes_steel", 4), item("circuit_advanced", 2),
                    new ItemStack(Items.PISTON, 2), new ItemStack(Items.QUARTZ_BLOCK, 8)));
            assembleBody(machine, "wafer_saw", 600, List.of(
                    item("plate_cast_steel", 6), item("plate_titanium", 16), item("gear_large_steel", 1),
                    item("motor_desh", 2), item("wire_fine_tungsten", 64), item("wire_fine_tungsten", 64),
                    item("pipes_copper", 8), item("circuit_advanced", 2), item("powder_diamond", 4)));
            assembleBody(machine, "wafer_dicer", 800, List.of(
                    item("plate_cast_steel", 6), item("plate_titanium", 16), item("gear_large_steel", 1),
                    item("motor_desh", 2), item("blades_desh", 1), item("pipes_copper", 4),
                    item("circuit_advanced", 2), item("powder_diamond", 2)));
            assembleBody(machine, "euv_lithography", 1_200, List.of(
                    item("plate_cast_steel", 12), item("plate_titanium", 32), item("motor_desh", 8),
                    item("coil_gold", 8), item("wire_dense_gold", 16), item("circuit_advanced", 4),
                    item("ingot_beryllium", 16), item("plate_aluminium", 32),
                    new ItemStack(Items.SPYGLASS), new ItemStack(Items.SPYGLASS),
                    new ItemStack(Items.TINTED_GLASS, 8), new ItemStack(Items.QUARTZ_BLOCK, 4)));
            var filter = assembleBody(machine, "ultrapure_water_filter", 200, List.of(
                    item("ingot_polymer", 16), item("ingot_fiberglass", 8),
                    item("filter_coal", 16), item("ingot_rubber", 8)));
            check(filter.getMaxDamage() == 1_200 && filter.getDamageValue() == 0
                    && machine.getPower() == 80_000L, "new RO filter has full durability and costs 20,000 HE");
            for (String plastic : List.of("ingot_polymer", "ingot_bakelite")) {
                assembleBody(machine, "light_source_near_uv", 400, List.of(
                        item("bolt_tungsten", 2), item("circuit_advanced", 2), item(plastic, 8),
                        item("glass_quartz", 4), item("crystal_diamond", 1)), new HbmFluidStack(HbmFluids.XENON, 100));
            }
            var crystals = acidizeSchrabidium(level, pos.above(12));
            for (String plastic : List.of("ingot_pc", "ingot_pvc")) {
                assembleBody(machine, "quantum_computing_unit", 800, List.of(
                        item("wire_dense_bscco", 1), item("quantum_processor", 1), item("high_performance_cpu", 2),
                        item("circuit_pcb", 2), item(plastic, 2), item("wire_gold", 8)),
                        new HbmFluidStack(HbmFluids.NONE, 0), 800);
                assembleBody(machine, "light_source_duv", 600, List.of(
                        item("laser_crystal_bismuth", 1), item("lithium", 1), item("circuit_advanced", 16),
                        item("motor_desh", 2), item(plastic, 8), item("glass_quartz", 8), item("wire_dense_gold", 2)));
                assembleBody(machine, "light_source_euv", 1_200, List.of(
                        crystals.split(1), item("wire_dense_gold", 2), item("circuit_bismoid", 8),
                        item("motor_desh", 4), item(plastic, 16), item("glass_quartz", 16),
                        item("ingot_beryllium", 8), item("plate_aluminium", 8)));
            }
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static ItemStack acidizeSchrabidium(ServerLevel level, BlockPos pos) {
        var state = ModBlocks.MACHINE_CRYSTALLIZER.get().defaultBlockState();
        level.setBlock(pos, state, 2);
        try {
            var acidizer = (ProcessingMachineBlockEntity) level.getBlockEntity(pos);
            var tank = acidizer.getCrystallizerTank();
            tank.setTankType(HbmFluids.SULFURIC_ACID);
            tank.setFill(1_000);
            var items = acidizer.getItems();
            check(items.insertItem(0, item("ore_schrabidium", 2), false).isEmpty(), "accept Schrabidium Ore");
            for (int tick = 0; tick < 1_202; tick++) {
                acidizer.getEnergyStorage().setPower(1_000);
                ProcessingMachineBlockEntity.serverTick(level, pos, state, acidizer);
            }
            var crystals = items.extractItem(2, 64, false);
            check(ItemStack.matches(crystals, item("crystal_schrabidium", 2))
                    && items.getStackInSlot(0).isEmpty() && tank.getFill() == 0, "acidize ore for two EUV sources");
            return crystals;
        } finally {
            level.removeBlock(pos, false);
        }
    }

    private static ItemStack assembleBody(AssemblyMachineBlockEntity machine, String product, int ticks, List<ItemStack> inputs) {
        return assembleBody(machine, product, ticks, inputs, new HbmFluidStack(HbmFluids.NONE, 0));
    }

    private static ItemStack assembleBody(AssemblyMachineBlockEntity machine, String product, int ticks,
                                          List<ItemStack> inputs, HbmFluidStack fluid) {
        return assembleBody(machine, product, ticks, inputs, fluid, 100);
    }

    private static ItemStack assembleBody(AssemblyMachineBlockEntity machine, String product, int ticks,
                                          List<ItemStack> inputs, HbmFluidStack fluid, long power) {
        var level = machine.getLevel();
        var id = new ResourceLocation(HbmNtm.MOD_ID, "assembly_machine/" + product);
        var recipe = (GenericMachineRecipe) level.getRecipeManager().byKey(id).orElseThrow();
        check(machine.selectRecipe(recipe.getInternalName()) && machine.getSelectedRecipeDefinition() == recipe,
                product + " selectable without blueprint");
        var items = machine.getItems();
        var copy = networkCopy(recipe);
        if ("light_source_euv".equals(product)) {
            var crystal = copy.getItemInputs().get(0);
            check(!crystal.test(item("laser_crystal_cmb", 1)) && !crystal.test(item("crystal_schraranium", 1)),
                    "EUV uses Schrabidium Crystals only");
        }
        if ("transistor".equals(product)) {
            check(copy.exactDuration() && !copy.getItemInputs().get(2).test(item("silicon_wafer", 1)),
                    "transistor uses the legacy silicon slice, without any lithography wafer");
        }
        if ("quantum_computing_unit".equals(product)) {
            check(copy.exactDuration() && !copy.getItemInputs().get(1).test(item("silicon_chip_quantum_processor", 1))
                    && !copy.getItemInputs().get(2).test(item("silicon_chip_high_performance_cpu", 2))
                    && !copy.getItemInputs().get(2).test(item("cpu_processor", 2))
                    && !copy.getItemInputs().get(4).test(item("ingot_polymer", 2))
                    && !copy.getItemInputs().get(4).test(item("ingot_bakelite", 2)),
                    "quantum unit requires packaged processors and hard plastic");
        }
        check(copy.getDuration() == ticks && copy.getPower() == power && !copy.requiresCleanroom()
                && copy.getFluidInputs().equals(fluid.isEmpty() ? List.of() : List.of(fluid))
                && copy.getFluidOutputs().isEmpty()
                && copy.getItemInputs().size() == inputs.size(), product + " assembly parameters");
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack stack = inputs.get(i);
            var ingredient = copy.getItemInputs().get(i);
            check(ingredient.count() == stack.getCount() && ingredient.test(stack)
                    && items.insertItem(AssemblyMachineBlockEntity.INPUT_SLOTS[i], stack, false).isEmpty(),
                    product + " assembly input " + i);
        }
        machine.getEnergyStorage().setPower(100_000L);
        var tank = machine.getInputTank();
        if (!fluid.isEmpty()) {
            check(tank.getTankType() == fluid.type() && tank.getFill() == 0, product + " input tank lock");
            check(tank.fill(fluid.type(), fluid.amount() - 1, fluid.pressure(), false) == fluid.amount() - 1
                    && !machine.canProcessSelectedRecipe(), product + " cannot start one mB short");
            check(tank.fill(fluid.type(), 1, fluid.pressure(), false) == 1, product + " accepts final mB");
        }
        for (int index = 0; index < inputs.size(); index++) {
            int slot = AssemblyMachineBlockEntity.INPUT_SLOTS[index];
            var missing = items.extractItem(slot, 1, false);
            check(!machine.canProcessSelectedRecipe(), product + " requires full input at " + index);
            check(items.insertItem(slot, missing, false).isEmpty(), product + " accepts missing component");
        }
        check(machine.canProcessSelectedRecipe(), product + " ready with exact components");
        int output = AssemblyMachineBlockEntity.SLOT_OUTPUT;
        int elapsed = 0;
        long supplied = machine.getPower();
        while (elapsed <= ticks && items.getStackInSlot(output).isEmpty()) {
            if (machine.getPower() < copy.getPower()) {
                machine.getEnergyStorage().setPower(100_000L);
                supplied += machine.getPower();
            }
            AssemblyMachineBlockEntity.serverTick(level, machine.getBlockPos(), machine.getBlockState(), machine);
            elapsed++;
        }
        HbmNtm.LOGGER.info("Assembly verification {} took {} ticks and {} HE", product, elapsed, supplied - machine.getPower());
        check((copy.exactDuration() ? elapsed == ticks : elapsed >= ticks) && machine.getPower() == supplied - elapsed * power
                && ItemStack.matches(items.getStackInSlot(output), item(product, 1)), product + " complete assembly");
        for (int slot : AssemblyMachineBlockEntity.INPUT_SLOTS)
            check(items.getStackInSlot(slot).isEmpty(), product + " consumes exactly one batch");
        check(tank.getFill() == 0, product + " consumes exact fluid input");
        return items.extractItem(output, 1, false);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void lithographyRecipeLimitsMatchPhysicalSlots(GameTestHelper helper) {
        var id = new ResourceLocation(HbmNtm.MOD_ID, "test/euv_limits");
        var machine = Machine.EUV_LITHOGRAPHY;
        var json = JsonParser.parseString("""
                {"duration":1800, "minimum_light_tier":1, "ultrapure_water_per_tick":10,
                 "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"}}],
                 "input_fluids":[{"fluid":"PHOTORESIST","amount":20}],
                 "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                """).getAsJsonObject();
        var auxiliary = JsonParser.parseString("""
                {"ingredient":{"item":"minecraft:gold_nugget"}}
                """);
        for (int i = 0; i < 7; i++) json.getAsJsonArray("input_items").add(auxiliary);
        var imported = LegacyGenericRecipeImporter.toModernJson(machine, id, json);
        var recipe = machine.serializer().fromJson(id, imported);
        check(recipe.getItemInputs().size() == 8 && recipe.getItemOutputs().size() == 1
                && recipe.getMinimumLightTier() == 1 && recipe.getUltrapureWaterPerTick() == 10,
                "one wafer, seven auxiliary inputs, one output and both tanks fit");
        for (String key : List.of("input_items", "output_items", "input_fluids")) {
            var excess = json.deepCopy();
            var array = excess.getAsJsonArray(key);
            array.add(array.get(0));
            for (boolean legacy : new boolean[] {false, true}) {
                try {
                    if (legacy) LegacyGenericRecipeImporter.toModernJson(machine, id, excess);
                    else machine.serializer().fromJson(id, excess);
                    throw new AssertionError("accepted more " + key + " than the physical slots allow");
                } catch (JsonSyntaxException expected) {
                    check(expected.getMessage().contains("too many"), "unexpected recipe failure " + expected);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void semiconductorOutputCountsRejectOversizedAlternatives(GameTestHelper helper) {
        var id = new ResourceLocation(HbmNtm.MOD_ID, "test/semiconductor_stack_limits");
        record Excess(String output, String path, int count, int limit) { }
        var single = new Excess("""
                {"item":"hbm_ntm_rebirth:silicon_chip_ram","count":128}
                """, "output_items[0].count", 128, 64);
        var choice = new Excess("""
                {"type":"one_of","entries":[{"item":"minecraft:stone","weight":1},
                    {"item":"minecraft:ender_pearl","count":17,"weight":1}]}
                """, "output_items[0].entries[1].count", 17, 16);
        for (var excess : List.of(single, choice)) {
            var json = JsonParser.parseString("{\"output_items\":[" + excess.output() + "]}").getAsJsonObject();
            for (var machine : List.of(Machine.EUV_LITHOGRAPHY, Machine.SILICON_CRYSTAL_GROWER,
                    Machine.WAFER_SAW, Machine.WAFER_DICER)) {
                for (boolean legacy : new boolean[] {false, true}) {
                    try {
                        if (legacy) LegacyGenericRecipeImporter.toModernJson(machine, id, json);
                        else machine.serializer().fromJson(id, json);
                        throw new AssertionError(machine + " accepted oversized " + excess.path());
                    } catch (JsonSyntaxException expected) {
                        String message = expected.getMessage();
                        check(message.contains(id.toString()) && message.contains(excess.path())
                                && message.contains(Integer.toString(excess.count()))
                                && message.contains(Integer.toString(excess.limit())) && message.contains("split"),
                                "unexpected output count diagnostic " + expected);
                    }
                }
            }
            if (excess == choice) {
                var imported = LegacyGenericRecipeImporter.toModernJson(Machine.ASSEMBLY_MACHINE, id, json);
                var assembly = Machine.ASSEMBLY_MACHINE.serializer().fromJson(id, imported);
                check(assembly.getItemOutputEntries().get(0).entries().get(1).stack().getCount() == 17,
                        "unrelated machine output parsing stays compatible");
            }
        }
        var split = JsonParser.parseString("""
                {"output_items":[{"item":"hbm_ntm_rebirth:silicon_chip_ram","count":64},
                                 {"item":"hbm_ntm_rebirth:silicon_chip_ram","count":64}]}
                """).getAsJsonObject();
        var imported = LegacyGenericRecipeImporter.toModernJson(Machine.WAFER_DICER, id, split);
        var stacks = networkCopy(Machine.WAFER_DICER.serializer().fromJson(id, imported)).getItemOutputs();
        check(stacks.size() == 2 && stacks.stream().allMatch(stack -> stack.getCount() == 64),
                "two full RAM output slots survive import and recipe sync");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void ramHasTwoNormalStacksAndOneYieldCalculation(GameTestHelper helper) {
        var recipe = publishedByOutput(helper, Machine.WAFER_DICER).get("silicon_chip_ram");
        var chips = item("silicon_chip_ram", 64);
        var scrap = item("silicon_chip_scrapped", 64);
        for (var copy : List.of(recipe, networkCopy(recipe))) {
            var stacks = copy.getItemOutputs();
            check(stacks.size() == 2 && ItemStack.matches(stacks.get(0), chips) && ItemStack.matches(stacks.get(1), chips),
                    "RAM is two ordinary 64-chip slots in the datapack and the synced recipe");
            var partial = CleanroomYield.graded(stacks, .79, scrap.getItem());
            check(partial.size() == 3 && ItemStack.matches(partial.get(0), chips)
                    && ItemStack.matches(partial.get(1), chips.copyWithCount(37))
                    && ItemStack.matches(partial.get(2), scrap.copyWithCount(27)), "79% yields 64 + 37 and 27 rejects");
            var failed = CleanroomYield.graded(stacks, 0, scrap.getItem());
            check(failed.size() == 2 && ItemStack.matches(failed.get(0), scrap) && ItemStack.matches(failed.get(1), scrap),
                    "full failure yields two ordinary reject stacks");
            stacks.get(1).getOrCreateTag().putInt("variant", 2);
            var distinct = CleanroomYield.graded(stacks, .79, scrap.getItem());
            check(distinct.size() == 3 && ItemStack.matches(distinct.get(0), chips.copyWithCount(50))
                    && ItemStack.matches(distinct.get(1), stacks.get(1).copyWithCount(50))
                    && ItemStack.matches(distinct.get(2), scrap.copyWithCount(28)), "distinct metadata stays separate");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void euvPublishedRecipesAndNetworkDefaults(GameTestHelper helper) {
        record Exposure(String input, int tier, long power) { }
        var gray = new Exposure("silicon_wafer", 1, 100_000);
        var yellow = new Exposure("silicon_wafer_phosphorus_doped", 2, 400_000);
        var blue = new Exposure("wafer_sa326_doped", 3, 1_600_000);
        var expected = Map.of("wafer_cpu", gray, "wafer_ram", gray, "wafer_soc", gray,
                "wafer_nand", yellow, "silicon_wafer_high_performance_cpu", yellow, "wafer_quantum_processor", blue);
        var recipes = publishedByOutput(helper, Machine.EUV_LITHOGRAPHY);
        check(recipes.keySet().equals(expected.keySet()), "published EUV wafer mapping " + recipes.keySet());
        for (String product : expected.keySet()) {
            var recipe = recipes.get(product);
            String id = recipe.getId().toString();
            var spec = expected.get(product);
            for (var copy : List.of(recipe, networkCopy(recipe))) {
                check(copy.requiresCleanroom() && copy.getDuration() == 1800
                        && copy.getPower() == spec.power() && copy.getMinimumLightTier() == spec.tier(),
                        id + " cleanroom, duration, energy and light tier");
                checkDuration(copy, "90s");
                checkPowerLabel(copy, switch (spec.tier()) {
                    case 1 -> "2MHE/s";
                    case 2 -> "8MHE/s";
                    default -> "32MHE/s";
                });
                check(copy.getFluidInputs().equals(List.of(new HbmFluidStack(HbmFluids.PHOTORESIST, 20)))
                        && copy.getUltrapureWaterPerTick() == 10 && copy.getXenonPerTick() == 0 && copy.getFluidOutputs().isEmpty(),
                        id + " 20 mB photoresist once and 10 mB ultrapure water per tick");
                var inputs = copy.getItemInputs();
                check(inputs.size() == 2 && inputs.get(0).count() == 1 && inputs.get(0).displayStacks().size() == 1
                        && inputs.get(0).test(item(spec.input(), 1)) && inputs.get(1).count() == 1
                        && inputs.get(1).displayStacks().size() == 1 && inputs.get(1).test(new ItemStack(Items.GOLD_NUGGET)),
                        id + " requires exactly one matching wafer and one gold nugget in order");
                checkOutputAndDisplay(copy, product, 1);
            }
        }
        for (var kind : List.of(Machine.EUV_LITHOGRAPHY, Machine.SILICON_CRYSTAL_GROWER, Machine.WAFER_SAW, Machine.WAFER_DICER)) {
            var normal = kind.serializer().fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/defaults"),
                    JsonParser.parseString("{\"duration\":4}").getAsJsonObject());
            for (var copy : List.of(normal, networkCopy(normal))) {
                checkDuration(copy, "0.2s");
                check(!copy.requiresCleanroom() && copy.getMinimumLightTier() == 0 && copy.getUltrapureWaterPerTick() == 0
                                && copy.getXenonPerTick() == 0,
                        kind + " ordinary recipes retain defaults");
            }
        }
        var assembly = Machine.ASSEMBLY_MACHINE.serializer().fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/legacy_time"),
                JsonParser.parseString("{\"duration\":1800,\"power\":100}").getAsJsonObject());
        check(assembly.getRecipeTimeLabel().endsWith(" ticks"), "other machine categories keep legacy JEI time units");
        checkPowerLabel(assembly, "100HE/t");
        helper.succeed();
    }

    private static void checkPowerLabel(GenericMachineRecipe recipe, String expected) {
        check(expected.equals(recipe.getRecipePowerLabel())
                && recipe.getDisplayLines().stream().anyMatch(line -> line.getString().endsWith(": " + expected)),
                recipe.getId() + " shows " + expected + " on the recipe card and tooltip");
    }

    private static void checkDuration(GenericMachineRecipe recipe, String expected) {
        check(expected.equals(recipe.getRecipeTimeLabel())
                && recipe.getDisplayLines().stream().anyMatch(line -> line.getString().endsWith(": " + expected)),
                recipe.getId() + " shows " + expected + " on the recipe card and tooltip");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void growerSawAndDicerPublishedRecipesAndNetwork(GameTestHelper helper) {
        var silicon = item("ingot_silicon", 64);
        checkProcessingRecipes(helper, Machine.SILICON_CRYSTAL_GROWER, Map.of(
                "silicon_monocrystal", List.of(silicon),
                "silicon_monocrystal_phosphorus_doped", List.of(item("ingot_bismuth", 1), silicon, item("powder_fire", 2)),
                "silicon_monocrystal_sa326_doped", List.of(item("pellet_charged", 4), item("powder_fire", 4),
                        item("powder_schrabidium", 2), silicon)));
        checkProcessingRecipes(helper, Machine.WAFER_SAW, Map.of(
                "silicon_wafer", List.of(item("silicon_monocrystal", 1)),
                "silicon_wafer_phosphorus_doped", List.of(item("silicon_monocrystal_phosphorus_doped", 1)),
                "wafer_sa326_doped", List.of(item("silicon_monocrystal_sa326_doped", 1))));
        checkProcessingRecipes(helper, Machine.WAFER_DICER, Map.of(
                "silicon_chip_cpu", List.of(item("wafer_cpu", 1)),
                "silicon_chip_nand", List.of(item("wafer_nand", 1)),
                "silicon_chip_ram", List.of(item("wafer_ram", 1)),
                "silicon_chip_soc", List.of(item("wafer_soc", 1)),
                "silicon_chip_quantum_processor", List.of(item("wafer_quantum_processor", 1)),
                "silicon_chip_high_performance_cpu", List.of(item("silicon_wafer_high_performance_cpu", 1))));
        helper.succeed();
    }

    private static Map<String, GenericMachineRecipe> publishedByOutput(GameTestHelper helper, Machine machine) {
        var recipes = new HashMap<String, GenericMachineRecipe>();
        var names = new HashSet<String>();
        for (var recipe : helper.getLevel().getRecipeManager().getAllRecipesFor(machine.type())) {
            if (!recipe.getId().getNamespace().equals(HbmNtm.MOD_ID)) continue;
            check(names.add(recipe.getInternalName()), recipe.getId() + " duplicate internal name");
            var outputs = recipe.getItemOutputs();
            check(!outputs.isEmpty() && outputs.stream().allMatch(stack -> ItemStack.isSameItemSameTags(stack, outputs.get(0))),
                    recipe.getId() + " must have a single product type");
            var key = ForgeRegistries.ITEMS.getKey(outputs.get(0).getItem());
            check(key != null && key.getNamespace().equals(HbmNtm.MOD_ID)
                    && recipes.putIfAbsent(key.getPath(), recipe) == null, recipe.getId() + " unexpected or duplicate " + key);
        }
        return recipes;
    }

    private static void checkProcessingRecipes(GameTestHelper helper, Machine machine, Map<String, List<ItemStack>> expected) {
        var recipes = publishedByOutput(helper, machine);
        check(recipes.keySet().equals(expected.keySet()), machine + " published outputs " + recipes.keySet());
        boolean grower = machine == Machine.SILICON_CRYSTAL_GROWER;
        for (String product : expected.keySet()) {
            var recipe = recipes.get(product);
            var materials = expected.get(product);
            for (var copy : List.of(recipe, networkCopy(recipe))) {
                check(copy.requiresCleanroom() && copy.getDuration() == (machine == Machine.WAFER_DICER ? 1800 : 7200)
                        && copy.getPower() == (grower ? 100_000 : 50_000) && copy.getMinimumLightTier() == 0,
                        product + " cleanroom, duration and power");
                checkDuration(copy, machine == Machine.WAFER_DICER ? "90s" : "360s");
                checkPowerLabel(copy, grower ? "2MHE/s" : "1MHE/s");
                check(copy.getXenonPerTick() == (grower ? 1 : 0) && copy.getUltrapureWaterPerTick() == (grower ? 0 : 20)
                        && copy.getFluidInputs().isEmpty() && copy.getFluidOutputs().isEmpty(),
                        product + " continuous supply without a batch fluid charge");
                var inputs = copy.getItemInputs();
                check(inputs.size() == materials.size(), product + " ingredient count");
                for (int i = 0; i < inputs.size(); i++) {
                    var input = inputs.get(i);
                    var material = materials.get(i);
                    check(input.count() == material.getCount() && input.test(material), product + " ingredient " + i);
                    if (i == 0 && product.equals("silicon_monocrystal_phosphorus_doped")) {
                        check(input.test(item("ingot_arsenic", 1)) && !input.test(item("powder_bismuth", 1))
                                && !input.test(item("nugget_arsenic", 1)), "one bismuth or arsenic ingot only");
                        if (copy == recipe) check(input.diagnosticKey().equals("tag:forge:ingots/any_bismoid"),
                                "the dopant must use the shared tag");
                    } else check(input.displayStacks().size() == 1, product + " unexpected alternative for ingredient " + i);
                }
                int count = switch (product) {
                    case "silicon_chip_ram" -> 128;
                    case "silicon_chip_soc" -> 64;
                    case "silicon_chip_nand" -> 48;
                    case "silicon_chip_quantum_processor" -> 8;
                    default -> grower ? 1 : 16;
                };
                checkOutputAndDisplay(copy, product, count);
            }
        }
    }

    private static void checkOutputAndDisplay(GenericMachineRecipe recipe, String product, int count) {
        var outputs = recipe.getItemOutputEntries();
        check(outputs.size() == (count + 63) / 64
                && outputs.stream().allMatch(output -> output.entries().size() == 1 && output.entries().get(0).chance() == 1
                        && ItemStack.matches(output.representativeStack(), item(product, Math.min(count, 64))))
                && outputs.stream().mapToInt(output -> output.representativeStack().getCount()).sum() == count,
                recipe.getId() + " must always produce " + count + " " + product);
        var lines = recipe.getDisplayLines(true).stream().map(line -> line.getString()).toList();
        int rate = recipe.getXenonPerTick() + recipe.getUltrapureWaterPerTick();
        check(lines.stream().anyMatch(line -> line.contains(rate + "mB/t")), product + " continuous fluid tooltip");
        if (recipe.getMinimumLightTier() > 0) {
            String source = List.of("light_source_near_uv", "light_source_duv", "light_source_euv")
                    .get(recipe.getMinimumLightTier() - 1);
            String name = item(source, 1).getItem().getDescription().getString();
            check(lines.stream().anyMatch(line -> line.contains(name)), product + " light source tooltip");
        }
    }

    static GenericMachineRecipe networkCopy(GenericMachineRecipe recipe) {
        var serializer = recipe.getMachine().serializer();
        var data = new FriendlyByteBuf(Unpooled.buffer());
        try {
            serializer.toNetwork(data, recipe);
            var copy = serializer.fromNetwork(recipe.getId(), data);
            check(copy != null && data.readableBytes() == 0 && copy.getMachine() == recipe.getMachine()
                    && copy.getInternalName().equals(recipe.getInternalName()), "recipe wire format " + recipe.getId());
            return copy;
        } finally {
            data.release();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void growerReservedSlotsAndRepeatCycles(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 150, 32));
        var state = ModBlocks.SILICON_CRYSTAL_GROWER.get().defaultBlockState();
        var recipe = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.SILICON_CRYSTAL_GROWER)
                .fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/grower_slots"), JsonParser.parseString("""
                        {"internal_name":"grower_slots","duration":4,"power":10,"requires_cleanroom":false,
                         "input_items":[{"ingredient":{"item":"minecraft:iron_ingot"},"count":2},
                                        {"ingredient":{"item":"minecraft:gold_ingot"},"count":1},
                                        {"ingredient":{"item":"minecraft:copper_ingot"},"count":1},
                                        {"ingredient":{"item":"minecraft:coal"},"count":1}],
                         "input_fluids":[{"fluid":"XENON","amount":100}],
                         "output_items":[{"item":"hbm_ntm_rebirth:silicon_monocrystal"}]}
                        """).getAsJsonObject());
        var original = List.copyOf(level.getRecipeManager().getRecipes());
        long before = level.getGameTime();
        try {
            level.getRecipeManager().replaceRecipes(List.of(recipe));
            level.getChunkAt(pos);
            level.setBlock(pos, state, 2);
            var machine = (SemiconductorMachineBlockEntity) level.getBlockEntity(pos);
            var player = playerAt(level, pos);
            var menu = new SemiconductorMachineMenu(0, player.getInventory(), machine);
            var port = machine.getLegacyProxyDelegate(pos.offset(SemiconductorMachineBlock.rotateOffset(
                    machine.kind().ports().get(0).cell(), state.getValue(SemiconductorMachineBlock.FACING))))
                    .getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElseThrow(AssertionError::new);
            var materials = List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.COAL);
            for (int i = 0; i < 4; i++)
                check(port.insertItem(i, new ItemStack(materials.get(i), i == 0 ? 4 : 2), false).isEmpty(), "grower feed " + i);
            var xenon = machine.getAllTanks().get(0);
            xenon.fill(HbmFluids.XENON, 200, 0, false);
            machine.setPower(1000);
            var client = new SemiconductorMachineBlockEntity(pos, state);
            for (int batch = 1; batch <= 2; batch++) {
                step(level, machine::tick);
                check(machine.hasRecipeCycle() && machine.getRecipeProgress() == .25 && machine.animationMillis(0) == 0,
                        "grower starts each batch at animation zero");
                check(xenon.getFill() == 200 - 100 * batch && machine.getPower() == 990 - 40 * (batch - 1),
                        "grower pays all xenon and one tick of energy on start");
                client.handleClientSyncTag(machine.getClientSyncTag());
                check(client.hasRecipeCycle() && client.getRecipeProgress() == .25, "grower active snapshot");
                for (int i = 0; i < 4; i++) {
                    check(machine.isRecipeSlotLocked(i) && client.isRecipeSlotLocked(i), "grower locks ingredient " + i);
                    check(port.getStackInSlot(i).getCount() == (3 - batch) * (i == 0 ? 2 : 1), "grower reserves until success");
                    checkMenuLock(menu, player, i, 6);
                    checkHandlerLock(port, i);
                    checkHandlerLock(machine.inventory(), i);
                }
                step(level, machine::tick);
                check(machine.animationMillis(0) > 0, "grower animation advances");
                machine.load(machine.saveWithoutMetadata());
                check(machine.getRecipeProgress() == .5 && machine.isRecipeSlotLocked(0), "grower reload retains reservation");
                checkHandlerLock(port, 0);
                step(level, machine::tick);
                check(port.getStackInSlot(4).isEmpty(), "grower cannot output before completion");
                step(level, machine::tick);
                client.handleClientSyncTag(machine.getClientSyncTag());
                check(!machine.hasRecipeCycle() && machine.getRecipeProgress() == 0 && machine.animationMillis(0) == 0
                        && !client.hasRecipeCycle() && !client.isRecipeSlotLocked(0), "grower clears finished cycle");
                for (int i = 0; i < 4; i++)
                    check(!machine.isRecipeSlotLocked(i) && port.getStackInSlot(i).getCount() == (2 - batch) * (i == 0 ? 2 : 1),
                            "grower consumes reserved ingredient exactly once " + i);
                check(xenon.getFill() == 200 - 100 * batch && machine.getPower() == 1000 - 40 * batch,
                        "grower reload never repeats xenon or energy payment");
                check(ItemStack.matches(port.extractItem(4, 64, false), item("silicon_monocrystal", 1)), "one crystal per batch");
            }
        } finally {
            level.getRecipeManager().replaceRecipes(original);
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void euvLegacyTanksResolveAfterWorldAttachment(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(68, 150, 68));
        var state = ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState();
        var published = publishedByOutput(helper, Machine.EUV_LITHOGRAPHY).get("wafer_cpu");
        var custom = Machine.EUV_LITHOGRAPHY.serializer().fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/euv_batch_only"),
                JsonParser.parseString("""
                        {"internal_name":"euv_batch_only","duration":4,"power":10,
                         "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"}}],
                         "input_fluids":[{"fluid":"PHOTORESIST","amount":20},{"fluid":"ULTRAPURE_WATER","amount":50}],
                         "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                        """).getAsJsonObject());
        var seed = new EuvLithographyBlockEntity(pos, state);
        int capacity = seed.getAllTanks().get(0).getMaxFill();
        var water = new HbmFluidTank(HbmFluids.ULTRAPURE_WATER, capacity);
        var resist = new HbmFluidTank(HbmFluids.PHOTORESIST, capacity);
        var defaults = List.of(water.snapshot(), resist.snapshot());
        water.setFill(3456);
        resist.setFill(789);
        var legacy = seed.saveWithoutMetadata();
        legacy.remove("WaterFirst");
        resist.writeToNbt(legacy, "Tank0");
        water.writeToNbt(legacy, "Tank1");
        var original = List.copyOf(level.getRecipeManager().getRecipes());
        long before = level.getGameTime();
        try {
            level.getChunkAt(pos);
            for (var recipe : List.of(published, custom)) {
                if (recipe == custom) level.getRecipeManager().replaceRecipes(List.of(custom));
                legacy.putString("Selection", recipe.getInternalName());
                var machine = new EuvLithographyBlockEntity(pos, state);
                check(machine.getLevel() == null && !legacy.contains("SemiconductorBatch"), "unpaid chunk load");
                machine.load(legacy.copy());
                machine.setLevel(level);
                machine.onLoad();
                check(machine.selectedRecipe() == recipe, "resolve the selection after attaching the level");
                var expected = recipe == custom ? List.of(resist.snapshot(), water.snapshot()) : List.of(water.snapshot(), resist.snapshot());
                checkIdleTanks(machine, recipe.getInternalName(), expected);
                var migrated = machine.saveWithoutMetadata();
                check(migrated.getBoolean("WaterFirst"), "resolved order survives subsequent loads");
                machine.load(migrated);
                checkIdleTanks(machine, recipe.getInternalName(), expected);
            }

            // The sole available recipe must not determine the empty tank defaults before selection.
            level.setBlock(pos, state, 2);
            var idle = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
            var player = playerAt(level, pos);
            player.containerMenu = new EuvLithographyMenu(0, player.getInventory(), idle);
            String none = GenericMachineRecipeSelector.normalize(null);
            checkIdleTanks(idle, none, defaults);
            step(level, idle::tick);
            checkIdleTanks(idle, none, defaults);
            idle.inventory().setStackInSlot(0, item("light_source_near_uv", 1));
            idle.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(custom.getInternalName()));
            step(level, idle::tick);
            checkIdleTanks(idle, custom.getInternalName(), List.of(defaults.get(1), defaults.get(0)));
            idle.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(null));
            checkIdleTanks(idle, none, defaults);
            for (int i = 0; i <= 20; i++) step(level, idle::tick);
            checkIdleTanks(idle, none, defaults);
            idle.load(idle.saveWithoutMetadata());
            checkIdleTanks(idle, none, defaults);
        } finally {
            level.getRecipeManager().replaceRecipes(original);
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void euvMenuKeepsBothTanksAcrossAllPublishedMasks(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(62, 150, 62));
        var state = ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState();
        var masks = publishedByOutput(helper, Machine.EUV_LITHOGRAPHY);
        check(masks.size() == 6, "six published lithography masks");
        long before = level.getGameTime();
        try {
            level.getChunkAt(pos);
            level.setBlock(pos, state, 2);
            var machine = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
            var client = new EuvLithographyBlockEntity(pos, state);
            var player = playerAt(level, pos);
            player.containerMenu = new EuvLithographyMenu(0, player.getInventory(), machine);
            var water = machine.getAllTanks().get(0);
            var resist = machine.getAllTanks().get(1);
            check(water.fill(HbmFluids.ULTRAPURE_WATER, 4321, 0, false) == 4321
                    && resist.fill(HbmFluids.PHOTORESIST, 987, 0, false) == 987, "load unequal supplies");
            var expected = List.of(water.snapshot(), resist.snapshot());
            var sources = List.of(ItemStack.EMPTY, item("light_source_near_uv", 1), item("light_source_duv", 1),
                    item("light_source_euv", 1));
            var tiers = Map.of("wafer_cpu", 1, "wafer_ram", 1, "wafer_soc", 1, "wafer_nand", 2,
                    "silicon_wafer_high_performance_cpu", 2, "wafer_quantum_processor", 3);
            for (int tier = 0; tier < sources.size(); tier++) {
                machine.inventory().setStackInSlot(0, sources.get(tier).copy());
                for (var entry : tiers.entrySet()) {
                    var mask = masks.get(entry.getKey());
                    var tag = GenericMachineRecipeSelector.selectionTag(mask.getInternalName());
                    boolean permitted = tier >= entry.getValue();
                    check(machine.hasRequiredLight(mask) == permitted && machine.canReceiveClientControl(player, tag) == permitted,
                            "mask availability at tier " + tier + " for " + entry.getKey());
                    machine.handleClientControl(player, tag);
                    check(machine.selectedRecipe() == (permitted ? mask : null), "server enforces mask tier");
                    machine.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(null));
                    checkIdleTanks(machine, GenericMachineRecipeSelector.normalize(null), expected);
                }
            }
            for (var product : masks.keySet().stream().sorted().toList()) {
                var mask = masks.get(product);
                // The last selection also switches directly to the next mask on the following iteration.
                for (var choice : new GenericMachineRecipe[] {mask, null, mask}) {
                    var tag = GenericMachineRecipeSelector.selectionTag(choice == null ? null : choice.getInternalName());
                    var selection = GenericMachineRecipeSelector.readSelection(tag);
                    check(machine.canReceiveClientControl(player, tag), "valid menu selection " + selection);
                    machine.handleClientControl(player, tag);
                    step(level, machine::tick);
                    check(machine.selectedRecipe() == choice, "menu applies mask " + selection);
                    checkIdleTanks(machine, selection, expected);
                    machine.load(machine.saveWithoutMetadata());
                    checkIdleTanks(machine, selection, expected);
                    client.handleClientSyncTag(machine.getClientSyncTag());
                    checkIdleTanks(client, selection, expected);
                }
            }
        } finally {
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static void checkIdleTanks(EuvLithographyBlockEntity machine, String selection,
                                       List<HbmFluidTank.TankState> expected) {
        check(machine.selection().equals(selection) && machine.getPower() == 0 && !machine.hasRecipeCycle()
                && !machine.isInterrupted() && machine.getRecipeProgress() == 0
                && machine.getAllTanks().stream().map(HbmFluidTank::snapshot).toList().equals(expected),
                "unpowered mask change preserves both tank states for " + selection);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void euvReservedSourceAndRepeatCycles(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(56, 150, 56));
        var state = ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState();
        var recipe = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.EUV_LITHOGRAPHY)
                .fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/euv_slots"), JsonParser.parseString("""
                        {"internal_name":"euv_slots","duration":4,"power":10,"requires_cleanroom":false,
                         "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"},"count":1},
                                        {"ingredient":{"item":"minecraft:redstone"},"count":2}],
                         "input_fluids":[{"fluid":"WATER","amount":100},{"fluid":"ULTRAPURE_WATER","amount":50}],
                         "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                        """).getAsJsonObject());
        var exposure = publishedByOutput(helper, Machine.EUV_LITHOGRAPHY).get("wafer_cpu");
        var original = List.copyOf(level.getRecipeManager().getRecipes());
        long before = level.getGameTime();
        try {
            level.getRecipeManager().replaceRecipes(List.of(recipe, exposure));
            level.getChunkAt(pos);
            level.setBlock(pos, state, 2);
            var machine = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
            var player = playerAt(level, pos);
            var menu = new EuvLithographyMenu(0, player.getInventory(), machine);
            player.containerMenu = menu;
            var facing = state.getValue(EuvLithographyBlock.FACING);
            var input = machine.getLegacyProxyDelegate(pos.offset(EuvLithographyBlock.rotateOffset(new BlockPos(1, 0, 0), facing)))
                    .getCapability(ForgeCapabilities.ITEM_HANDLER, facing).orElseThrow(AssertionError::new);
            var output = machine.getLegacyProxyDelegate(pos.offset(EuvLithographyBlock.rotateOffset(new BlockPos(2, 0, 0), facing)))
                    .getCapability(ForgeCapabilities.ITEM_HANDLER, facing).orElseThrow(AssertionError::new);
            var utility = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElseThrow(AssertionError::new);
            var source = item("light_source_euv", 1);
            menu.setCarried(source.copy());
            menu.clicked(0, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty() && machine.getMaxPower() == 64_000_000L, "EUV light installed via GUI");
            machine.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(recipe.getInternalName()));
            check(machine.selectedRecipe() == recipe, "EUV selects the ordinary recipe before starting");
            machine.setPower(8_000_000L);
            check(menu.getSlot(0).getMaxStackSize(source) > 0 && machine.getPower() == 8_000_000L,
                    "probing an unlocked light slot must preserve charge above 4M");
            check(input.insertItem(0, item("silicon_wafer", 2), false).isEmpty(), "EUV wafer port");
            check(utility.getSlots() == 7 && utility.insertItem(0, new ItemStack(Items.REDSTONE, 4), false).isEmpty(),
                    "EUV utility port feeds the first auxiliary slot");
            var water = machine.getAllTanks().get(0);
            var pure = machine.getAllTanks().get(1);
            water.fill(HbmFluids.WATER, 198, 0, false);
            pure.fill(HbmFluids.ULTRAPURE_WATER, 98, 0, false);
            var legacy = machine.saveWithoutMetadata();
            legacy.remove("WaterFirst");
            machine.load(legacy);
            check(water.getTankType() == HbmFluids.WATER && water.getFill() == 198
                    && pure.getTankType() == HbmFluids.ULTRAPURE_WATER && pure.getFill() == 98,
                    "legacy two-input recipes without continuous supply retain their JSON tank order");
            var inlet = machine.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElseThrow(AssertionError::new);
            machine.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(exposure.getInternalName()));
            step(level, machine::tick);
            checkLegacyInlets(machine, inlet, false);
            check(machine.selectedRecipe() == exposure && !machine.hasRecipeCycle() && machine.getPower() == 8_000_000L
                    && water.getTankType() == HbmFluids.WATER && water.getFill() == 198
                    && pure.getTankType() == HbmFluids.ULTRAPURE_WATER && pure.getFill() == 98,
                    "selecting a different process cannot erase incompatible batch fluids");
            machine.setPower(0);
            machine.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(recipe.getInternalName()));
            step(level, machine::tick);
            checkLegacyInlets(machine, inlet, true);
            check(water.getFill() == 200 && pure.getFill() == 100, "both inlets reopen for the matching batch recipe");
            machine.setPower(8_000_000L);
            var client = new EuvLithographyBlockEntity(pos, state);
            for (int batch = 1; batch <= 2; batch++) {
                step(level, machine::tick);
                check(machine.hasRecipeCycle() && machine.getRecipeProgress() == .25 && machine.animationMillis(0) == 0,
                        "EUV starts each batch at animation zero");
                check(input.getStackInSlot(0).getCount() == 2 - batch && utility.getStackInSlot(0).getCount() == 4 - 2 * batch
                        && water.getFill() == 200 - 100 * batch && pure.getFill() == 100 - 50 * batch,
                        "EUV charges wafer, auxiliary items and both fluids on start");
                client.handleClientSyncTag(machine.getClientSyncTag());
                check(machine.isRecipeSlotLocked(0) && client.isRecipeSlotLocked(0) && client.hasRecipeCycle()
                        && client.getRecipeProgress() == .25, "EUV source reservation reaches client");
                checkMenuLock(menu, player, 0, 11);
                checkHandlerLock(machine.inventory(), 0);
                machine.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(null));
                check(machine.selectedRecipe() == recipe && machine.getPower() == 7_999_990L - 40 * (batch - 1),
                        "EUV retains selection and charge while locked");
                step(level, machine::tick);
                check(machine.animationMillis(0) > 0, "EUV animation advances");
                machine.load(machine.saveWithoutMetadata());
                check(machine.getRecipeProgress() == .5 && machine.isRecipeSlotLocked(0), "EUV reload retains source lock");
                checkMenuLock(menu, player, 0, 11);
                step(level, machine::tick);
                check(output.getStackInSlot(0).isEmpty(), "EUV cannot output before completion");
                step(level, machine::tick);
                client.handleClientSyncTag(machine.getClientSyncTag());
                check(!machine.hasRecipeCycle() && !machine.isInterrupted() && !machine.isRecipeSlotLocked(0)
                        && machine.getRecipeProgress() == 0 && machine.animationMillis(0) == 0
                        && !client.hasRecipeCycle() && !client.isRecipeSlotLocked(0), "EUV clears finished cycle");
                check(ItemStack.matches(menu.getSlot(0).getItem(), source) && menu.getSlot(0).mayPickup(player)
                        && machine.getPower() == 8_000_000L - 40 * batch, "EUV releases source with exact energy balance");
                check(input.getStackInSlot(0).getCount() == 2 - batch && utility.getStackInSlot(0).getCount() == 4 - 2 * batch
                        && water.getFill() == 200 - 100 * batch && pure.getFill() == 100 - 50 * batch,
                        "EUV reload never repeats the starting payment");
                check(ItemStack.matches(output.extractItem(0, 64, false), item("wafer_cpu", 1)), "one etched wafer per batch");
            }
        } finally {
            level.getRecipeManager().replaceRecipes(original);
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static void checkLegacyInlets(EuvLithographyBlockEntity machine, IFluidHandler inlet, boolean open) {
        int accepted = open ? 1 : 0;
        var types = List.of(HbmFluids.WATER, HbmFluids.ULTRAPURE_WATER);
        for (int i = 0; i < types.size(); i++) {
            var type = types.get(i);
            var tank = machine.getAllTanks().get(i);
            int before = tank.getFill();
            var offer = HbmFluidForgeMappings.toForge(type, 1);
            check(!offer.isEmpty() && inlet.isFluidValid(i, offer) == open
                    && machine.getDemand(type, 0) == (open ? tank.getSpace() : 0)
                    && machine.previewTransferFluid(type, 0, 1).movedMb() == accepted
                    && inlet.fill(offer, FluidAction.SIMULATE) == accepted && tank.getFill() == before,
                    "native and Forge previews agree for legacy tank " + i + " open=" + open);
            check(machine.transferFluid(type, 0, 1) == 1 - accepted && tank.getFill() == before + accepted
                    && inlet.fill(offer, FluidAction.EXECUTE) == accepted && tank.getFill() == before + 2 * accepted,
                    "native and cached Forge transfers follow the selected recipe for legacy tank " + i + " open=" + open);
        }
    }

    private static void checkMenuLock(AbstractContainerMenu menu, FakePlayer player, int index, int firstPlayerSlot) {
        var slot = menu.getSlot(index);
        var original = slot.getItem().copy();
        check(!original.isEmpty() && !slot.mayPickup(player) && !slot.mayPlace(original)
                && !menu.canDragTo(slot) && !menu.canTakeItemForPickAll(original, slot), "reserved menu slot " + index);
        menu.clicked(index, 0, ClickType.PICKUP, player);
        menu.clicked(index, 0, ClickType.SWAP, player);
        check(menu.getCarried().isEmpty() && player.getInventory().getItem(0).isEmpty()
                && menu.quickMoveStack(player, index).isEmpty(), "pickup, swap and shift-click blocked");
        var extra = original.copyWithCount(1);
        player.getInventory().setItem(9, extra.copy());
        check(menu.quickMoveStack(player, firstPlayerSlot).isEmpty() && ItemStack.matches(player.getInventory().getItem(9), extra)
                && ItemStack.matches(slot.getItem(), original), "shift-merge cannot modify a reserved stack");
        player.getInventory().setItem(9, ItemStack.EMPTY);
    }

    private static void checkHandlerLock(IItemHandler items, int index) {
        var original = items.getStackInSlot(index).copy();
        var extra = original.copyWithCount(1);
        for (boolean simulate : new boolean[]{true, false}) {
            check(items.extractItem(index, 1, simulate).isEmpty()
                    && ItemStack.matches(items.insertItem(index, extra.copy(), simulate), extra)
                    && ItemStack.matches(items.getStackInSlot(index), original), "handler respects reservation " + index);
        }
    }

    private static FakePlayer playerAt(ServerLevel level, BlockPos pos) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SlotFixture"));
        player.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        return player;
    }

    private static void step(ServerLevel level, Runnable tick) {
        CleanroomAsyncTestSupport.advance(level, 1);
        tick.run();
    }

    private static ItemStack item(String name, int count) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, name)), count);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private SemiconductorSlotGameTests() { }
}
