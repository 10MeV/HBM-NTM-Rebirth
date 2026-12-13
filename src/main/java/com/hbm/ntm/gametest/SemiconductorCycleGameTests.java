package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.blockentity.SolderingStationBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomYield;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.gametest.CleanroomPercentageGameTests.Fixture;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.SealedRoomManager;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SemiconductorCycleGameTests {
    private SemiconductorCycleGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void precassCpuProcessorFeedsAdvancedBoard(GameTestHelper helper) {
        verifyProcessorPackaging(helper, "cpu_processor", 4, 400, "silicon_chip_high_performance_cpu", List.of(
                item("silicon_chip_cpu").copyWithCount(4), item("silicon_chip_ram").copyWithCount(32),
                item("silicon_chip_soc").copyWithCount(8), item("wire_gold").copyWithCount(8), item("ingot_polymer")));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void precassHighPerformanceCpuFeedsMultifunctionBoard(GameTestHelper helper) {
        verifyProcessorPackaging(helper, "high_performance_cpu", 4, 800, "silicon_chip_cpu", List.of(
                item("silicon_chip_high_performance_cpu").copyWithCount(4), item("silicon_chip_nand").copyWithCount(16),
                item("silicon_chip_ram").copyWithCount(64), item("wire_gold").copyWithCount(16),
                item("silicon_chip_soc").copyWithCount(8), item("ingot_pc")));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void precassQuantumProcessorSingleYield(GameTestHelper helper) {
        verifyProcessorPackaging(helper, "quantum_processor", 1, 800, "silicon_chip_cpu", List.of(
                item("silicon_chip_quantum_processor"), item("silicon_chip_high_performance_cpu").copyWithCount(2),
                item("silicon_chip_nand").copyWithCount(8), item("silicon_chip_ram").copyWithCount(64),
                item("wire_gold").copyWithCount(8), item("ingot_pc")));
    }

    private static void verifyProcessorPackaging(GameTestHelper helper, String product, int count, int power,
                                                 String wrongDie, List<ItemStack> inputs) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var pos = room.corner.offset(2, 2, 2);
            var stationPos = room.corner.offset(4, 2, 2);
            room.level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            room.level.setBlock(stationPos, ModBlocks.MACHINE_SOLDERING_STATION.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            var unit = (LegacyGenericSelectorMachineBlockEntity) room.level.getBlockEntity(pos);
            var station = (SolderingStationBlockEntity) room.level.getBlockEntity(stationPos);
            check(unit.selectRecipe("precass." + product), "CPU packaging available without blueprint");
            var recipe = SemiconductorSlotGameTests.networkCopy(unit.getSelectedRecipeDefinition());
            var items = unit.getItems();
            check(recipe.requiresCleanroom() && recipe.getDuration() == 800 && recipe.getPower() == power
                    && recipe.getItemInputs().size() == inputs.size() && recipe.getFluidInputs().isEmpty()
                    && recipe.getFluidOutputs().isEmpty() && recipe.getItemOutputs().size() == 1
                    && ItemStack.matches(recipe.getItemOutputs().get(0), item(product).copyWithCount(count)),
                    "synchronized CPU packaging recipe");
            check(!items.isItemValid(4, item(wrongDie)), "reject incorrect CPU die");
            int plasticIndex = inputs.size() - 1;
            int plasticSlot = 4 + plasticIndex;
            boolean standard = product.equals("cpu_processor");
            var alternate = item(standard ? "ingot_bakelite" : "ingot_pvc");
            var plastic = recipe.getItemInputs().get(plasticIndex);
            check(plastic.count() == 1 && plastic.test(alternate), "accept alternate processor plastic");
            for (String wrong : standard ? List.of("ingot_pc", "ingot_pvc") : List.of("ingot_polymer", "ingot_bakelite")) {
                check(!plastic.test(item(wrong)) && !items.isItemValid(plasticSlot, item(wrong)), "reject " + wrong);
            }
            for (int i = 0; i < inputs.size(); i++) {
                var ingredient = recipe.getItemInputs().get(i);
                var stack = inputs.get(i);
                check(ingredient.test(stack) && !ingredient.test(stack.copyWithCount(stack.getCount() - 1)),
                        "exact CPU ingredient " + i);
            }
            room.finish();
            room.fuel();
            room.ticks(1);
            for (int batch = 0; batch < 3; batch++) {
                for (int i = 0; i < inputs.size(); i++) {
                    var stack = batch == 1 && i == plasticIndex ? alternate : inputs.get(i);
                    check(items.insertItem(4 + i, stack.copy(), false).isEmpty(), "load CPU ingredient " + i);
                }
                unit.setPower(power);
                if (batch == 0) {
                    tickPrecass(unit);
                    check(unit.getProgress() == 0 && unit.getPower() == power, "dirty start consumes no energy");
                    for (int i = 0; i < inputs.size(); i++)
                        check(ItemStack.matches(items.getStackInSlot(4 + i), inputs.get(i)), "dirty start retains CPU inputs");
                }
                full(room);
                if (batch == 0) {
                    var missing = items.extractItem(plasticSlot, 1, false);
                    tickPrecass(unit);
                    check(unit.getProgress() == 0 && unit.getPower() == power, "missing plastic blocks clean start");
                    check(items.insertItem(plasticSlot, missing, false).isEmpty(), "restore processor plastic");
                }
                boolean singleFailure = batch == 1 && count == 1;
                int duration = batch == 2 ? 1 : singleFailure ? 2 : 800;
                for (int tick = 1; tick <= duration; tick++) {
                    room.ticks(1);
                    unit.setPower(power);
                    tickPrecass(unit);
                    if (singleFailure && tick == 2) {
                        check(unit.getProgress() == 0 && unit.getPower() == power
                                && ItemStack.matches(items.getStackInSlot(13), item("scrap")),
                                "one contaminated processor fails immediately without another power debit");
                    } else {
                        check(unit.getPower() == 0, "exact power per CPU processing tick");
                        if (tick < 800) for (int slot : unit.kind().outputSlots())
                            check(items.getStackInSlot(slot).isEmpty(), "no partial processor output or scrap before completion");
                    }
                    if (tick == 1) {
                        for (int slot : unit.kind().inputSlots()) check(items.getStackInSlot(slot).isEmpty(), "CPU materials paid once");
                    }
                    if (tick == 400) unit.load(unit.saveWithoutMetadata());
                    if (batch == 1 && tick == 1) {
                        var marker = room.corner.offset(3, 1, 2);
                        room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                        room.finish();
                        CleanroomAsyncTestSupport.advance(room.level, 210);
                    }
                    if (batch == 1 && tick == 2) {
                        double quality = CleanroomEnvironment.cycleSample(unit, null).fraction();
                        check(quality > .75 && quality < .8, "transient loss grades the processor batch");
                        room.level.setBlock(room.corner.offset(3, 1, 2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        full(room);
                    }
                }
                if (batch == 2) {
                    room.ticks(1);
                    tickPrecass(unit);
                }
                check(unit.getProgress() == 0, "CPU cycle settled");
                if (batch == 0) {
                    var processors = items.extractItem(13, 64, false);
                    check(ItemStack.matches(processors, item(product).copyWithCount(count)), "finished processors");
                    if (!product.equals("quantum_processor"))
                        verifyProcessorBoard(room, station, processors, product.equals("high_performance_cpu"));
                } else if (batch == 1 && count == 4) {
                    check(ItemStack.matches(items.extractItem(13, 64, false), item(product).copyWithCount(3))
                            && ItemStack.matches(items.extractItem(14, 64, false), item("scrap")), "three processors and one scrap");
                } else {
                    check(ItemStack.matches(items.extractItem(13, 64, false), item("scrap").copyWithCount(count)),
                            "interruption or single-processor contamination scraps the entire batch");
                }
                for (int slot : unit.kind().outputSlots()) check(items.getStackInSlot(slot).isEmpty(), "no extra CPU output");
            }
        }
        helper.succeed();
    }

    private static void verifyProcessorBoard(Fixture room, SolderingStationBlockEntity station,
                                             ItemStack processors, boolean highPerformance) {
        var board = station.getItems();
        check(board.insertItem(0, processors, false).isEmpty(), "feed packaged CPUs to soldering station");
        if (highPerformance) {
            board.setStackInSlot(1, item("circuit_chip").copyWithCount(16));
            board.setStackInSlot(2, item("circuit_capacitor").copyWithCount(24));
            board.setStackInSlot(3, item("circuit_pcb").copyWithCount(12));
            board.setStackInSlot(4, item("ingot_pc").copyWithCount(2));
            board.setStackInSlot(5, item("wire_fine_lead").copyWithCount(12));
            station.getTank().setTankType(HbmFluids.SOLVENT);
        } else {
            board.setStackInSlot(1, item("circuit_capacitor").copyWithCount(4));
            board.setStackInSlot(3, item("circuit_pcb").copyWithCount(8));
            board.setStackInSlot(4, item("ingot_rubber").copyWithCount(2));
            board.setStackInSlot(5, item("wire_fine_lead").copyWithCount(8));
            station.getTank().setTankType(HbmFluids.SULFURIC_ACID);
        }
        station.getTank().setFill(1_000);
        int duration = highPerformance ? 400 : 300;
        int power = highPerformance ? 10_000 : 1_000;
        var expected = item(highPerformance ? "circuit_bismoid" : "circuit_advanced");
        // Let the unpowered station size its buffer to the selected recipe before supplying power.
        SolderingStationBlockEntity.serverTick(room.level, station.getBlockPos(), station.getBlockState(), station);
        check(station.getProgress() == 0 && station.getConsumption() == power && station.getProcessTime() == duration
                && ItemStack.matches(station.getDisplayStack(), expected), "recognize processor board before charging");
        for (int i = 0; i < duration; i++) {
            station.setPower(power);
            SolderingStationBlockEntity.serverTick(room.level, station.getBlockPos(), station.getBlockState(), station);
            check(station.getPower() == 0, "exact power per soldering tick");
        }
        var remaining = highPerformance ? item("high_performance_cpu").copyWithCount(2) : ItemStack.EMPTY;
        check(ItemStack.matches(board.getStackInSlot(0), remaining) && ItemStack.matches(board.getStackInSlot(6), expected),
                "consume exactly the required packaged processors for one " + expected);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void precassMicrochipCleanroomCycles(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var pos = room.corner.offset(2, 2, 2);
            var marker = room.corner.offset(3, 1, 2);
            room.level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            var unit = (LegacyGenericSelectorMachineBlockEntity) room.level.getBlockEntity(pos);
            var id = new ResourceLocation(HbmNtm.MOD_ID, "precass/microchip");
            var recipe = (GenericMachineRecipe) room.level.getRecipeManager().byKey(id).orElseThrow();
            check(recipe.requiresCleanroom() && recipe.getDuration() == 400 && recipe.getPower() == 200
                    && recipe.getItemInputs().size() == 3 && unit.selectRecipe(recipe.getInternalName())
                    && unit.getSelectedRecipeDefinition() == recipe, "published cleanroom microchip recipe");
            room.finish();
            room.fuel();
            room.ticks(1);
            stockMicrochips(unit, "ingot_polymer");
            var sample = CleanroomEnvironment.cycleSample(unit, null);
            check(sample.verified() && sample.fraction() < 1, "powered room is still purifying");
            tickPrecass(unit);
            var items = unit.getItems();
            check(unit.getPower() == 80_000 && unit.getProgress() == 0
                    && ItemStack.matches(items.getStackInSlot(4), item("silicon_chip_soc").copyWithCount(16))
                    && ItemStack.matches(items.getStackInSlot(5), item("ingot_polymer"))
                    && ItemStack.matches(items.getStackInSlot(6), item("wire_gold")), "dirty start costs nothing");

            full(room);
            tickPrecass(unit);
            check(unit.getPower() == 79_800 && unit.getProgress() > 0, "first microchip work tick costs 200 HE");
            for (int slot : unit.kind().inputSlots())
                check(items.getStackInSlot(slot).isEmpty(), "all inputs paid once at start");
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            room.finish();
            CleanroomAsyncTestSupport.advance(room.level, 210);
            room.tickSameTime();
            check(Math.abs(CleanroomEnvironment.cycleSample(unit, null).fraction() - .79) < 1e-12,
                    "sample real 79% contamination");
            tickPrecass(unit);
            check(unit.getPower() == 79_600, "transient contamination still advances");
            room.level.setBlock(marker, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            full(room);
            double progress = unit.getProgress();
            var chunk = new ChunkPos(room.units.get(0).getBlockPos());
            SealedRoomManager.chunkUnloaded(room.level, chunk);
            try {
                unit.load(unit.saveWithoutMetadata());
                CleanroomAsyncTestSupport.advance(room.level, 30);
                tickPrecass(unit);
                check(unit.getPower() == 79_600 && unit.getProgress() == progress, "unloaded room freezes paid work");
                checkMicrochipOutputs(unit, 0, 0);
            } finally { SealedRoomManager.chunkLoaded(room.level, chunk); }
            room.finish();
            CleanroomAsyncTestSupport.advance(room.level, 1);
            tickPrecass(unit);
            check(unit.getPower() == 79_600 && unit.getProgress() == progress, "revalidation awaits paid purifier");
            full(room);
            finishMicrochips(room, unit, 2);
            checkMicrochipOutputs(unit, 12, 4);
            clearPrecass(unit);

            stockMicrochips(unit, "ingot_bakelite");
            finishMicrochips(room, unit, 0);
            checkMicrochipOutputs(unit, 16, 0);
            clearPrecass(unit);

            stockMicrochips(unit, "ingot_polymer");
            room.ticks(1);
            tickPrecass(unit);
            unit.setPower(0);
            room.ticks(1);
            tickPrecass(unit);
            check(unit.getProgress() == 0, "power loss resets immediately");
            checkMicrochipOutputs(unit, 0, 16);
            clearPrecass(unit);

            stockMicrochips(unit, "ingot_bakelite");
            room.ticks(1);
            tickPrecass(unit);
            for (int slot : unit.kind().outputSlots()) items.setStackInSlot(slot, new ItemStack(Items.DIRT, 64));
            room.ticks(1);
            tickPrecass(unit);
            check(unit.getProgress() == 0 && unit.getPower() == 79_800, "blocked output interrupts without extra charge");
            unit.load(unit.saveWithoutMetadata());
            for (int slot : unit.kind().outputSlots())
                check(ItemStack.matches(items.extractItem(slot, 64, false), new ItemStack(Items.DIRT, 64)),
                        "pending rejects do not overwrite existing stacks");
            room.ticks(1);
            tickPrecass(unit);
            checkMicrochipOutputs(unit, 0, 16);
            clearPrecass(unit);
            unit.load(unit.saveWithoutMetadata());
            room.ticks(1);
            tickPrecass(unit);
            checkMicrochipOutputs(unit, 0, 0);
        }
        helper.succeed();
    }

    private static void stockMicrochips(LegacyGenericSelectorMachineBlockEntity unit, String plastic) {
        var items = unit.getItems();
        check(items.insertItem(4, item("silicon_chip_soc").copyWithCount(16), false).isEmpty()
                && items.insertItem(5, item(plastic), false).isEmpty()
                && items.insertItem(6, item("wire_gold"), false).isEmpty(), "load microchip components with " + plastic);
        unit.setPower(80_000);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void precassPaidWorkSurvivesUpgradeChangesAndRemoval(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var pos = room.corner.offset(2, 2, 2);
            room.level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            var unit = (LegacyGenericSelectorMachineBlockEntity) room.level.getBlockEntity(pos);
            check(unit.selectRecipe("precass.microchip"), "select microchip recipe");
            full(room);
            stockMicrochips(unit, "ingot_bakelite");
            var items = unit.getItems();
            check(items.insertItem(2, item("upgrade_speed_1"), false).isEmpty(), "speed upgrade");
            tickPrecass(unit);
            check(unit.getProgress() == 1.0 / 300 && unit.getPower() == 79_600, "first upgraded tick");
            check(!unit.selectRecipe("precass.blueprints") && !unit.selectRecipe("")
                    && unit.getSelectedRecipeName().equals("precass.microchip"), "paid work cannot switch recipes");
            unit.load(unit.saveWithoutMetadata());
            for (int i = 0; i < 2; i++) {
                room.ticks(1);
                tickPrecass(unit);
            }
            check(unit.getProgress() == .01 && unit.getPower() == 78_800,
                    "three speed-I ticks give exactly four ticks of work across reload");
            items.extractItem(2, 1, false);
            unit.setPower(79_200);
            finishMicrochips(room, unit, 4);
            checkMicrochipOutputs(unit, 16, 0);
            clearPrecass(unit);
            stockMicrochips(unit, "ingot_polymer");
            room.ticks(1);
            tickPrecass(unit);
            stockMicrochips(unit, "ingot_bakelite");
            var drops = unit.getDrops();
            for (var expected : List.of(item("silicon_chip_soc").copyWithCount(16), item("ingot_bakelite"),
                    item("wire_gold"), item("scrap").copyWithCount(16))) {
                check(drops.stream().filter(stack -> ItemStack.matches(stack, expected)).count() == 1,
                        "only paid work is scrapped on removal, preserving queued supplies " + expected);
            }
            check(drops.size() == 4 && unit.getDrops().isEmpty(), "no repeated core drops or unearned microchips");
        }
        helper.succeed();
    }

    private static void tickPrecass(LegacyGenericSelectorMachineBlockEntity unit) {
        LegacyGenericSelectorMachineBlockEntity.serverTick(unit.getLevel(), unit.getBlockPos(), unit.getBlockState(), unit);
    }

    private static void finishMicrochips(Fixture room, LegacyGenericSelectorMachineBlockEntity unit, int paid) {
        for (int tick = paid + 1; tick <= 400; tick++) {
            room.ticks(1);
            tickPrecass(unit);
            check(unit.getPower() == (400 - tick) * 200L, "one payment per microchip tick " + tick);
            if (tick == 399) checkMicrochipOutputs(unit, 0, 0);
        }
        check(unit.getProgress() == 0, "complete microchip production in exactly 400 ticks");
    }

    private static void clearPrecass(LegacyGenericSelectorMachineBlockEntity unit) {
        for (int slot : unit.kind().outputSlots()) unit.getItems().extractItem(slot, 64, false);
    }

    private static void checkMicrochipOutputs(LegacyGenericSelectorMachineBlockEntity unit, int good, int rejects) {
        var chip = item("circuit_chip");
        var scrap = item("scrap");
        for (int slot : unit.kind().outputSlots()) {
            var stack = unit.getItems().getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            if (ItemStack.isSameItemSameTags(stack, chip)) good -= stack.getCount();
            else if (ItemStack.isSameItemSameTags(stack, scrap)) rejects -= stack.getCount();
            else throw new AssertionError("unexpected microchip output " + stack);
        }
        check(good == 0 && rejects == 0, "microchip count mismatch: good delta " + good + ", scrap delta " + rejects);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "exposureFault")
    public static void lithographyMigratesIdleAndPaidLegacyTanksOnce(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var unit = lithography(room, "wafer_cpu", "silicon_wafer");
            var client = new EuvLithographyBlockEntity(unit.getBlockPos(), unit.getBlockState());
            full(room);
            for (int paid = 0; paid <= 1; paid++) {
                var water = unit.getAllTanks().get(0);
                var resist = unit.getAllTanks().get(1);
                var legacy = unit.saveWithoutMetadata();
                legacy.remove("WaterFirst");
                resist.writeToNbt(legacy, "Tank0");
                water.writeToNbt(legacy, "Tank1");
                water.resetTank();
                resist.resetTank();
                unit.load(legacy);
                check(water.getTankType() == HbmFluids.ULTRAPURE_WATER && water.getFill() == 1000 - paid * 10
                        && resist.getTankType() == HbmFluids.PHOTORESIST && resist.getFill() == 100 - paid * 20
                        && unit.hasRecipeCycle() == (paid > 0) && unit.getRecipeProgress() == paid / 1800.0,
                        "old exposure saves restore both tanks and paid progress");
                var migrated = unit.saveWithoutMetadata();
                check(migrated.getBoolean("WaterFirst") && migrated.getInt("Tank0") == water.getFill()
                        && migrated.getInt("Tank1") == resist.getFill(), "save the new physical order once");
                unit.load(migrated);
                client.handleClientSyncTag(unit.getClientSyncTag());
                check(client.getAllTanks().get(0).snapshot().equals(water.snapshot())
                        && client.getAllTanks().get(1).snapshot().equals(resist.snapshot()),
                        "client sees left water and right photoresist after reload");
                room.ticks(1);
                unit.tick();
                check(unit.hasRecipeCycle() && !unit.isInterrupted() && unit.getRecipeProgress() == (paid + 1) / 1800.0
                        && water.getFill() == 1000 - (paid + 1) * 10 && resist.getFill() == 80
                        && unit.getPower() == 64_000_000 - (paid + 1) * 100_000 && unit.inventory().getStackInSlot(1).isEmpty()
                        && unit.inventory().getStackInSlot(2).getCount() == 3 && unit.inventory().getStackInSlot(9).getCount() == 3,
                        "migration never repeats a batch payment or interrupts an active exposure");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "exposureFault")
    public static void lithographyInterruptedAlarmPersistsUntilPaidRestart(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 2)) {
            var unit = lithography(room, "wafer_quantum_processor", "wafer_sa326_doped");
            var items = unit.inventory();
            var water = unit.getAllTanks().get(0);
            var resist = unit.getAllTanks().get(1);
            room.ticks(1);
            unit.tick();
            check(!unit.hasRecipeCycle() && !unit.isInterrupted() && resist.getFill() == 100
                    && water.getFill() == 1000 && items.getStackInSlot(2).getCount() == 4, "unverified start is free");
            full(room);
            for (String source : List.of("light_source_near_uv", "light_source_duv", "empty")) {
                items.setStackInSlot(0, source.equals("empty") ? ItemStack.EMPTY : item(source));
                unit.setPower(unit.getMaxPower());
                unit.load(unit.saveWithoutMetadata());
                room.ticks(1);
                unit.tick();
                check(!unit.hasRecipeCycle() && !unit.isInterrupted() && unit.selection().equals("euv.wafer_quantum_processor")
                                && unit.getPower() == unit.getMaxPower() && items.getStackInSlot(2).getCount() == 4
                                && items.getStackInSlot(9).getCount() == 4 && resist.getFill() == 100 && water.getFill() == 1000,
                        "blue wafer rejects " + source);
            }
            items.setStackInSlot(0, item("light_source_euv"));
            unit.setPower(64_000_000);
            room.ticks(1);
            unit.tick();
            check(unit.hasRecipeCycle() && unit.animationMillis(0) == 0 && unit.getPower() == 62_400_000
                    && water.getFill() == 990 && resist.getFill() == 80 && items.getStackInSlot(2).getCount() == 3
                    && items.getStackInSlot(9).getCount() == 3, "one paid blue exposure starts at zero");
            room.units.get(0).setPower(0);
            room.ticks(1);
            unit.tick();
            check(unit.animationMillis(0) == 50 && unit.isAnimationPlaying(), "one paid peer keeps the line running");
            double progress = unit.getRecipeProgress();
            var chunk = new ChunkPos(room.units.get(1).getBlockPos());
            SealedRoomManager.chunkUnloaded(room.level, chunk);
            try {
                CleanroomAsyncTestSupport.advance(room.level, 200);
                unit.tick();
                check(!unit.isAnimationPlaying() && unit.animationMillis(0) == 50 && unit.getRecipeProgress() == progress
                        && !unit.isInterrupted() && water.getFill() == 980, "unavailable proof freezes the exact pose");
                var saved = unit.saveWithoutMetadata();
                check(saved.contains("SemiconductorBatch") && !unit.getClientSyncTag().contains("SemiconductorBatch"),
                        "server-only locked outcome");
                unit.load(saved);
            } finally { SealedRoomManager.chunkLoaded(room.level, chunk); }
            room.finish();
            CleanroomAsyncTestSupport.advance(room.level, 1);
            unit.tick();
            check(unit.getRecipeProgress() == progress && !unit.isInterrupted(), "unpaid after load waits");
            // Neither an empty buffer before the first real provider tick nor an arbitrarily long
            // delay in scheduling the provider can authorize a destructive result.
            long savedPower = room.units.get(1).getPower();
            room.units.get(1).setPower(0);
            CleanroomAsyncTestSupport.advance(room.level, 10_000);
            unit.tick();
            check(unit.hasRecipeCycle() && !unit.isInterrupted() && unit.getRecipeProgress() == progress
                    && water.getFill() == 980 && items.getStackInSlot(1).isEmpty(), "no timeout while awaiting first operation");
            room.units.get(1).setPower(savedPower);
            room.ticks(1);
            unit.tick();
            check(unit.animationMillis(0) == 100 && unit.getPower() == 59_200_000 && water.getFill() == 970
                    && resist.getFill() == 80, "restored progress does not restart or recharge materials");

            water.setFill(9);
            room.ticks(1);
            unit.tick();
            check(unit.isInterrupted() && !unit.hasRecipeCycle() && !unit.isAnimationPlaying()
                    && unit.animationMillis(0) == 0 && unit.getRecipeProgress() == 0 && unit.getPower() == 59_200_000
                    && water.getFill() == 9 && ItemStack.matches(items.getStackInSlot(1), item("wafer_scrapped")),
                    "water shortage latches a red lamp and produces exactly one reject");
            var copy = new EuvLithographyBlockEntity(unit.getBlockPos(), unit.getBlockState());
            copy.handleClientSyncTag(unit.getClientSyncTag());
            check(copy.isInterrupted() && copy.isAlarmLampLit() && copy.animationMillis(.5f) == 0,
                    "late observer receives the lit alarm and reset pose");
            unit.load(unit.saveWithoutMetadata());
            unit.toggleAnimation();
            unit.startRecipeAnimation();
            items.extractItem(1, 64, false);
            for (int i = 0; i < 5; i++) { room.ticks(1); unit.tick(); }
            check(unit.isInterrupted() && unit.animationMillis(0) == 0 && items.getStackInSlot(1).isEmpty(),
                    "preview, reload, emptying the outlet and idle ticks cannot clear or duplicate");
            water.setFill(1000);
            room.ticks(1);
            unit.tick();
            check(!unit.isInterrupted() && unit.hasRecipeCycle() && unit.animationMillis(0) == 0
                    && resist.getFill() == 60 && water.getFill() == 990, "only an actual new batch clears the alarm");
            copy.handleClientSyncTag(unit.getClientSyncTag());
            check(!copy.isAlarmLampLit(), "paid restart immediately stops the fault lamp");
            unit.setPower(0);
            room.ticks(1);
            unit.tick();
            check(unit.isInterrupted() && ItemStack.matches(items.getStackInSlot(1), item("wafer_scrapped")),
                    "machine power loss also latches one failed wafer");
            items.extractItem(1, 64, false);
            unit.setPower(64_000_000);
            room.ticks(1);
            unit.tick();
            check(unit.hasRecipeCycle() && !unit.isInterrupted(), "third paid start");
            room.level.removeBlock(room.corner.offset(0, 2, 2), false);
            CleanroomAsyncTestSupport.advance(room.level, 1);
            unit.tick();
            check(unit.isInterrupted() && ItemStack.matches(items.getStackInSlot(1), item("wafer_scrapped")),
                    "confirmed breach interrupts without waiting for a worker");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "exposureFault")
    public static void lithographyWaitsForFullRecoveryAfterRejectExtraction(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var unit = lithography(room, "wafer_cpu", "silicon_wafer");
            var items = unit.inventory();
            var water = unit.getAllTanks().get(0);
            var resist = unit.getAllTanks().get(1);
            var marker = room.corner.offset(3, 1, 2);
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            full(room);
            unit.tick();
            long charge = unit.getPower();
            room.units.get(0).setPower(0);
            room.ticks(1);
            unit.tick();
            check(unit.isInterrupted() && !unit.hasRecipeCycle()
                    && ItemStack.matches(items.extractItem(1, 64, false), item("wafer_scrapped")),
                    "an automated outlet removes the single reject immediately after purifier failure");

            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            CleanroomAsyncTestSupport.advance(room.level, 200);
            room.fuel();
            for (int i = 0; i < 80; i++) {
                // The small room can refill to a displayed 100% on every tick despite the ongoing loss.
                if (i == 40) room.handles.get(0).purify(1);
                if (i == 60) unit.load(unit.saveWithoutMetadata());
                room.ticks(1);
                var sample = CleanroomEnvironment.cycleSample(unit, null);
                check(sample.verified() && sample.fraction() < 1 && room.units.get(0).isRoomClean() == (i >= 40),
                        "verified recovery includes both partial and same-tick full display readings");
                unit.tick();
                check(unit.isInterrupted() && !unit.hasRecipeCycle() && !unit.isAnimationPlaying()
                        && unit.getPower() == charge && water.getFill() == 990 && resist.getFill() == 80
                        && items.getStackInSlot(1).isEmpty() && items.getStackInSlot(2).getCount() == 3
                        && items.getStackInSlot(9).getCount() == 3, "a free outlet cannot trigger repeated payments or scrap");
            }
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            water.setFill(9);
            room.ticks(1);
            unit.tick();
            check(CleanroomEnvironment.permits(unit, true) && unit.isInterrupted() && !unit.hasRecipeCycle()
                    && unit.getPower() == charge && resist.getFill() == 80, "clean air alone cannot restart without water");
            water.setFill(990);
            room.ticks(1);
            unit.tick();
            check(!unit.isInterrupted() && unit.hasRecipeCycle() && unit.animationMillis(0) == 0
                    && unit.getPower() == charge - 100_000 && water.getFill() == 980 && resist.getFill() == 60
                    && items.getStackInSlot(1).isEmpty() && items.getStackInSlot(2).getCount() == 2
                    && items.getStackInSlot(9).getCount() == 2, "full recovery automatically starts exactly one new batch");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "exposureFault")
    public static void lithographyContaminationScrapsOneAndResetsNextBatch(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var unit = lithography(room, "wafer_nand", "silicon_wafer_phosphorus_doped");
            var items = unit.inventory();
            var water = unit.getAllTanks().get(0);
            var resist = unit.getAllTanks().get(1);
            var marker = room.corner.offset(3, 1, 2);
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            full(room);
            items.setStackInSlot(0, item("light_source_near_uv"));
            unit.tick();
            check(!unit.hasRecipeCycle() && !unit.isInterrupted() && unit.getPower() == 4_000_000
                    && resist.getFill() == 100 && water.getFill() == 1000 && items.getStackInSlot(2).getCount() == 4
                    && items.getStackInSlot(9).getCount() == 4, "near UV cannot start or charge the doped wafer");

            items.setStackInSlot(0, item("light_source_duv"));
            unit.setPower(16_000_000);
            room.ticks(1);
            unit.tick();
            check(unit.hasRecipeCycle() && unit.getRecipeProgress() == 1.0 / 1800
                    && unit.getPower() == 15_600_000 && water.getFill() == 990 && resist.getFill() == 80,
                    "one paid DUV exposure");
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            room.ticks(1);
            check(room.units.get(0).isRoomClean() && Math.abs(CleanroomEnvironment.cycleSample(unit, null).fraction() - .999) < 1e-12,
                    "purification cannot hide even one contaminated tick");
            unit.tick();
            check(unit.isInterrupted() && !unit.hasRecipeCycle() && !unit.isAnimationPlaying()
                    && unit.getRecipeProgress() == 0 && unit.animationMillis(0) == 0
                    && unit.getPower() == 15_600_000 && water.getFill() == 990 && resist.getFill() == 80
                    && items.getStackInSlot(2).getCount() == 3 && items.getStackInSlot(9).getCount() == 3
                    && ItemStack.matches(items.extractItem(1, 64, false), item("wafer_scrapped")),
                    "contamination immediately scraps one wafer and resets the exposure without another work debit");
            unit.load(unit.saveWithoutMetadata());
            room.ticks(1);
            unit.tick();
            check(unit.isInterrupted() && !unit.hasRecipeCycle() && items.getStackInSlot(1).isEmpty()
                    && unit.getPower() == 15_600_000 && water.getFill() == 990 && resist.getFill() == 80,
                    "ongoing pollution cannot clear the fault or charge a second batch after reload");

            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            var source = item("light_source_euv");
            items.setStackInSlot(0, source.copy());
            unit.setPower(16_000_000);
            water.setFill(1000);
            for (int tick = 1; tick <= 1800; tick++) {
                room.ticks(1);
                if (unit.getPower() == 0) unit.setPower(16_000_000);
                if (water.isEmpty()) water.setFill(1000);
                long before = unit.getPower();
                int fill = water.getFill();
                unit.tick();
                check(!unit.isInterrupted() && unit.getPower() == before - 400_000 && water.getFill() == fill - 10
                        && unit.hasRecipeCycle() == (tick < 1800) && (tick == 1800 || items.getStackInSlot(1).isEmpty()),
                        "clean NAND exposure pays each work tick");
                if (tick <= 2) {
                    var batch = unit.saveWithoutMetadata().getCompound("SemiconductorBatch");
                    check(batch.getCompound("Quality").getDouble("Minimum") == 1
                            && unit.animationMillis(0) == (tick - 1) * 50 && unit.getRecipeProgress() == tick / 1800.0,
                            "the new exposure starts at zero with a fresh minimum");
                }
            }
            check(ItemStack.matches(items.extractItem(1, 64, false), item("wafer_nand"))
                    && ItemStack.matches(items.getStackInSlot(0), source) && !unit.isRecipeSlotLocked(0)
                    && items.getStackInSlot(2).getCount() == 2 && items.getStackInSlot(9).getCount() == 2
                    && resist.getFill() == 60 && water.isEmpty() && unit.getPower() == 0
                    && unit.getRecipeProgress() == 0 && unit.animationMillis(0) == 0,
                    "one clean NAND wafer after the immediate reject");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void restoredSawResumesBelowSavedMinimumWithoutRecharging(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var unit = place(room, ModBlocks.WAFER_SAW.get(), 2);
            unit.inventory().setStackInSlot(0, item("silicon_monocrystal").copyWithCount(2));
            var marker = room.corner.offset(3, 1, 2);
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            full(room);
            unit.tick();
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            CleanroomAsyncTestSupport.advance(room.level, 200);
            room.tickSameTime();
            unit.tick();
            var saved = unit.saveWithoutMetadata();
            var batch = saved.getCompound("SemiconductorBatch");
            double minimum = batch.getCompound("Quality").getDouble("Minimum");
            check(Math.abs(minimum - .8) < 1e-12 && batch.getInt("Ticks") == 2,
                    "save a paid multi-wafer batch with a real sub-full minimum");
            unit.load(saved);
            long charge = unit.getPower();
            CleanroomAsyncTestSupport.advance(room.level, 12);
            room.tickSameTime();
            double lower = CleanroomEnvironment.cycleSample(unit, null).fraction();
            check(lower > .78 && lower < minimum, "verified air is below the saved minimum");
            unit.tick();
            var resumed = unit.saveWithoutMetadata().getCompound("SemiconductorBatch");
            check(resumed.getCompound("Quality").getDouble("Minimum") == lower
                    && unit.getRecipeProgress() == 3.0 / 7200 && unit.isAnimationPlaying() && unit.animationMillis(0) == 100
                    && unit.getPower() == charge - 50_000 && unit.getAllTanks().get(0).getFill() == 15940
                    && unit.inventory().getStackInSlot(0).getCount() == 1
                    && count(unit, "silicon_wafer") == 0 && count(unit, "wafer_scrapped") == 0,
                    "resume immediately at lower quality without recharging the crystal or paying out early");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorBlockage")
    public static void dirtyMultiOutputBatchesFailFullyOnPowerOrWaterLoss(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var saw = place(room, ModBlocks.WAFER_SAW.get(), 2);
            var dicer = place(room, ModBlocks.WAFER_DICER.get(), 4);
            var marker = room.corner.offset(3, 1, 2);
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            saw.inventory().setStackInSlot(0, item("silicon_monocrystal"));
            dicer.inventory().setStackInSlot(0, item("wafer_ram"));
            full(room);
            saw.tick();
            dicer.tick();
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            CleanroomAsyncTestSupport.advance(room.level, 200);
            room.tickSameTime();
            saw.tick();
            dicer.tick();
            check(Math.abs(CleanroomEnvironment.cycleSample(saw, null).fraction() - .8) < 1e-12
                    && saw.getRecipeProgress() == 2.0 / 7200 && dicer.getRecipeProgress() == 2.0 / 1800
                    && count(saw, "silicon_wafer") == 0 && count(saw, "wafer_scrapped") == 0
                    && count(dicer, "silicon_chip_ram") == 0 && count(dicer, "silicon_chip_scrapped") == 0,
                    "partial quality cannot pay out good items or rejects before completion");
            saw.setPower(50_000);
            dicer.getAllTanks().get(0).setFill(39);
            room.ticks(1);
            saw.tick();
            dicer.tick();
            check(saw.getPower() == 0 && saw.getRecipeProgress() == 3.0 / 7200 && dicer.getRecipeProgress() == 3.0 / 1800
                    && dicer.getAllTanks().get(0).getFill() == 19 && count(saw, "wafer_scrapped") == 0
                    && count(dicer, "silicon_chip_scrapped") == 0, "last affordable tick advances both machines on buffers alone");
            long charge = dicer.getPower();
            room.ticks(1);
            saw.tick();
            dicer.tick();
            check(!saw.hasRecipeCycle() && saw.getRecipeProgress() == 0 && saw.getAllTanks().get(0).getFill() == 15940
                    && count(saw, "silicon_wafer") == 0 && count(saw, "wafer_scrapped") == 16,
                    "power loss discards the entire saw batch even after a partial quality reading");
            check(!dicer.hasRecipeCycle() && dicer.getRecipeProgress() == 0 && dicer.getPower() == charge
                    && dicer.getAllTanks().get(0).getFill() == 19
                    && count(dicer, "silicon_chip_ram") == 0 && count(dicer, "silicon_chip_scrapped") == 128,
                    "water loss discards both stacks of chips even after a partial quality reading");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorChunkReload")
    public static void sawWaitsAcrossProviderChunkUnloadAndReload(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 21, 5, 5, 1)) {
            var saw = place(room, ModBlocks.WAFER_SAW.get(), 18);
            var provider = room.units.get(0).getBlockPos();
            var chunk = new ChunkPos(provider);
            check(!chunk.equals(new ChunkPos(saw.getBlockPos())), "provider and saw occupy different chunks");
            var marker = room.corner.offset(18, 1, 2);
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            saw.inventory().setStackInSlot(0, item("silicon_monocrystal").copyWithCount(2));
            full(room);
            saw.tick();
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            CleanroomAsyncTestSupport.advance(room.level, 200);
            room.tickSameTime();
            saw.tick();
            room.level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            long charge = saw.getPower();
            var water = saw.getAllTanks().get(0);
            double minimum = saw.saveWithoutMetadata().getCompound("SemiconductorBatch").getCompound("Quality").getDouble("Minimum");
            check(Math.abs(minimum - .8) < 1e-12 && saw.getRecipeProgress() == 2.0 / 7200, "paid saw records a low before unload");
            SealedRoomManager.chunkUnloaded(room.level, chunk);
            try {
                for (int i = 0; i < 200; i++) {
                    CleanroomAsyncTestSupport.advance(room.level, 1);
                    if (i == 100) saw.load(saw.saveWithoutMetadata());
                    saw.tick();
                    check(saw.hasRecipeCycle() && !saw.isAnimationPlaying() && saw.animationMillis(0) == 50
                            && saw.getRecipeProgress() == 2.0 / 7200 && saw.getPower() == charge && water.getFill() == 15960
                            && saw.inventory().getStackInSlot(0).getCount() == 1 && count(saw, "wafer_scrapped") == 0,
                            "the loaded saw waits without spending supplies, restarting or scrapping the batch");
                }
            } finally { SealedRoomManager.chunkLoaded(room.level, chunk); }
            room.finish();
            CleanroomAsyncTestSupport.advance(room.level, 1);
            saw.tick();
            check(CleanroomEnvironment.cycleSample(saw, provider).waiting() && saw.getPower() == charge
                    && water.getFill() == 15960 && saw.getRecipeProgress() == 2.0 / 7200,
                    "a verified shell still needs a new provider payment");
            room.ticks(1);
            saw.tick();
            var quality = saw.saveWithoutMetadata().getCompound("SemiconductorBatch").getCompound("Quality");
            check(quality.getDouble("Minimum") == minimum && saw.getRecipeProgress() == 3.0 / 7200
                    && saw.isAnimationPlaying() && saw.animationMillis(0) == 100 && saw.getPower() == charge - 50_000
                    && water.getFill() == 15940 && saw.inventory().getStackInSlot(0).getCount() == 1
                    && count(saw, "wafer_scrapped") == 0, "resume the saved batch at its original minimum for one tick of supplies");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorYield")
    public static void sawAndDicerRememberTheirMinimumAndDeliverLargeBatches(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 9, 5, 6, 1)) {
            var saw = place(room, ModBlocks.WAFER_SAW.get(), 2);
            var dicer = place(room, ModBlocks.WAFER_DICER.get(), 3);
            var late = place(room, ModBlocks.WAFER_SAW.get(), 4);
            saw.inventory().setStackInSlot(0, item("silicon_monocrystal"));
            dicer.inventory().setStackInSlot(0, item("wafer_ram"));
            late.inventory().setStackInSlot(0, item("silicon_monocrystal"));
            full(room);
            saw.tick();
            dicer.tick();
            check(saw.hasRecipeCycle() && dicer.hasRecipeCycle() && saw.inventory().getStackInSlot(0).isEmpty()
                    && dicer.inventory().getStackInSlot(0).isEmpty(), "both inputs committed");
            long charge = dicer.getPower();
            dicer.tick();
            check(dicer.getPower() == charge && dicer.animationMillis(0) == 0, "duplicate tick cannot pay or animate twice");

            // A valid but dirty interior lowers quality. A pending topology proof cannot consume supplies.
            var marker = room.corner.offset(2, 1, 3);
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            room.finish();
            CleanroomAsyncTestSupport.advance(room.level, 210);
            double dirty = room.units.get(0).cleanlinessPercent() / 100.0;
            room.tickSameTime();
            check(Math.abs(dirty - .79) < 1e-12, "sample before the first purifier contribution " + dirty);
            saw.tick();
            dicer.tick();
            late.tick();
            check(saw.getRecipeProgress() == 2.0 / 7200 && dicer.getRecipeProgress() == 2.0 / 1800
                    && !late.hasRecipeCycle() && late.inventory().getStackInSlot(0).getCount() == 1,
                    "existing recipes advance while a new clean recipe is gated");
            check(dicer.getAllTanks().get(0).getFill() == 15960, "strictly per-processing-tick water");
            room.level.setBlock(marker, Blocks.AIR.defaultBlockState(), 2);
            room.finish();
            full(room);
            var save = dicer.saveWithoutMetadata();
            var batch = save.getCompound("SemiconductorBatch");
            check(batch.getCompound("Quality").getDouble("Minimum") == dirty
                    || Math.abs(batch.getCompound("Quality").getDouble("Minimum") - dirty) < 1e-12, "persist exact minimum");
            dicer.load(save);
            saw.load(saw.saveWithoutMetadata());
            // A datapack reload cannot replace or reprice the paid snapshot.
            var manager = room.level.getRecipeManager();
            var original = List.copyOf(manager.getRecipes());
            try {
                manager.replaceRecipes(List.of());
                for (int i = 2; i < 7200; i++) {
                    room.ticks(1);
                    feedAndTick(saw);
                    if (i < 1800) feedAndTick(dicer);
                    if (i == 1798) check(count(dicer, "silicon_chip_ram") == 0 && count(dicer, "silicon_chip_scrapped") == 0,
                            "even the penultimate dicing tick has no early output");
                    if (i == 7198) check(count(saw, "silicon_wafer") == 0 && count(saw, "wafer_scrapped") == 0,
                            "even the penultimate sawing tick has no early output");
                }
            } finally { manager.replaceRecipes(original); }
            check(count(saw, "silicon_wafer") == 12 && count(saw, "wafer_scrapped") == 4, "16 wafers graded once");
            check(count(dicer, "silicon_chip_ram") == 101 && count(dicer, "silicon_chip_scrapped") == 27,
                    "single 128-chip grade before splitting into stacks");
            check(!saw.hasRecipeCycle() && !dicer.hasRecipeCycle() && saw.animationMillis(0) == 0
                    && dicer.animationMillis(0) == 0, "end of both clocks");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorBlockage")
    public static void failedBatchesAreBoundedAndCannotBePaidTwice(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var unit = place(room, ModBlocks.WAFER_DICER.get(), 2);
            unit.inventory().setStackInSlot(0, item("wafer_ram"));
            full(room);
            for (int i = 2; i <= 9; i++) unit.inventory().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
            long charge = unit.getPower();
            int water = unit.getAllTanks().get(0).getFill();
            unit.tick();
            check(!unit.hasRecipeCycle() && unit.getPower() == charge && unit.getAllTanks().get(0).getFill() == water
                    && ItemStack.matches(unit.inventory().getStackInSlot(0), item("wafer_ram")),
                    "one free stack is insufficient for RAM and cannot cost a wafer, energy or water");
            unit.inventory().extractItem(2, 64, false);
            room.ticks(1);
            unit.tick();
            check(unit.hasRecipeCycle(), "two free stacks are sufficient for the RAM recipe");
            room.ticks(1);
            unit.tick();
            check(unit.animationMillis(0) == 50, "dicing source advanced");
            for (int i = 1; i <= 9; i++) unit.inventory().setStackInSlot(i, new ItemStack(Items.DIRT, 64));
            room.ticks(1);
            unit.tick();
            check(!unit.hasRecipeCycle() && unit.animationMillis(0) == 0 && !unit.isAnimationPlaying()
                    && count(unit, "silicon_chip_scrapped") == 0, "output obstruction resets the cycle without overwriting");
            check(unit.saveWithoutMetadata().contains("SemiconductorPending")
                    && !unit.getClientSyncTag().contains("SemiconductorPending"), "pending is durable and server-only");
            unit.load(unit.saveWithoutMetadata());
            unit.inventory().extractItem(4, 64, false);
            room.ticks(1);
            unit.tick();
            check(count(unit, "silicon_chip_scrapped") == 64, "partial delivery");
            unit.load(unit.saveWithoutMetadata());
            unit.inventory().extractItem(9, 64, false);
            for (int i = 0; i < 25; i++) { room.ticks(1); unit.tick(); }
            check(count(unit, "silicon_chip_scrapped") == 128 && count(unit, "silicon_chip_ram") == 0
                    && !unit.saveWithoutMetadata().contains("SemiconductorPending"), "only undelivered portion survives reload");
            var saw = place(room, ModBlocks.WAFER_SAW.get(), 3);
            saw.inventory().setStackInSlot(0, item("silicon_monocrystal_phosphorus_doped"));
            full(room);
            saw.tick();
            room.ticks(1);
            saw.tick();
            room.units.get(0).setPower(0);
            room.ticks(1);
            saw.tick();
            check(count(saw, "wafer_scrapped") == 16 && !saw.hasRecipeCycle() && !saw.isAnimationPlaying()
                    && saw.animationMillis(.5f) == 0 && saw.getRecipeProgress() == 0,
                    "real purifier outage gives 16 rejects, no good items or residual motion");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorGrowth")
    public static void growthRollPreservesItemsAndOnlyChargesAdvancingTicks(GameTestHelper helper) {
        check(CleanroomYield.goodCount(100, .29) == 29 && CleanroomYield.goodCount(1, Math.nextDown(1.0)) == 0,
                "quality floors without rounding a single reject back to good");
        var random = RandomSource.create(1800);
        var control = RandomSource.create(1800);
        check(!CleanroomYield.growthSucceeded(0, random) && CleanroomYield.growthSucceeded(1, random),
                "zero and full endpoints");
        for (int i = 0; i < 500; i++) {
            double minimum = (i % 99 + 1) / 100.0;
            check(CleanroomYield.growthSucceeded(minimum, random) == (control.nextDouble() < minimum),
                    "exactly one draw at the actual minimum " + minimum);
        }
        try (Fixture room = new Fixture(helper, 9, 5, 6, 1)) {
            var grower = place(room, ModBlocks.SILICON_CRYSTAL_GROWER.get(), 2);
            var raw = item("ingot_silicon").copyWithCount(64);
            raw.getOrCreateTag().putString("Lot", "retain-on-failure");
            grower.inventory().setStackInSlot(0, raw.copy());
            var xenon = grower.getAllTanks().get(0);
            xenon.setFill(2);
            full(room);
            grower.tick();
            check(xenon.getFill() == 1 && grower.isRecipeSlotLocked(0)
                    && ItemStack.matches(grower.inventory().getStackInSlot(0), raw), "first tick keeps input and uses one mB");
            room.ticks(1);
            grower.tick();
            long charge = grower.getPower();
            room.ticks(1);
            grower.tick();
            check(!grower.hasRecipeCycle() && !grower.isRecipeSlotLocked(0) && !grower.isAnimationPlaying()
                    && grower.animationMillis(.5f) == 0 && grower.inventory().getStackInSlot(4).isEmpty()
                    && ItemStack.matches(grower.inventory().getStackInSlot(0), raw) && grower.getPower() == charge
                    && xenon.isEmpty(), "gas interruption preserves exact input without a refund stack");
            xenon.setFill(7200);
            room.ticks(1);
            grower.tick();
            check(grower.animationMillis(0) == 0 && grower.hasRecipeCycle(), "the next growth starts at zero");
            var marker = room.corner.offset(3, 2, 3);
            room.level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            room.finish();
            CleanroomAsyncTestSupport.advance(room.level, 1001);
            room.tickSameTime();
            CleanroomAsyncTestSupport.advance(room.level, 1);
            check(room.units.get(0).cleanlinessPercent() == 0, "passive loss reaches real zero before next payment");
            grower.tick();
            check(grower.getRecipeProgress() == 2.0 / 7200, "zero is a valid, advancing sample");
            room.level.setBlock(marker, Blocks.AIR.defaultBlockState(), 2);
            room.finish();
            full(room);
            grower.load(grower.saveWithoutMetadata());
            for (int i = 2; i < 7200; i++) {
                room.ticks(1);
                grower.setPower(grower.getMaxPower());
                grower.tick();
            }
            check(!grower.hasRecipeCycle() && grower.inventory().getStackInSlot(4).isEmpty() && xenon.isEmpty()
                    && ItemStack.matches(grower.inventory().getStackInSlot(0), raw), "saved zero minimum fails without spending items");
            check(ItemStack.matches(grower.inventory().extractItem(0, 64, false), raw)
                    && grower.inventory().extractItem(0, 1, false).isEmpty(), "only the original stack can be recovered");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorGrowth")
    public static void growerSparseDopantsKeepTheirSlotsAcrossReload(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 1)) {
            var grower = place(room, ModBlocks.SILICON_CRYSTAL_GROWER.get(), 2);
            var items = grower.inventory();
            var xenon = grower.getAllTanks().get(0);
            xenon.setFill(7200);
            items.setStackInSlot(0, item("ingot_silicon").copyWithCount(64));
            items.setStackInSlot(2, item("powder_fire").copyWithCount(2));
            full(room);
            grower.tick();
            check(!grower.hasRecipeCycle() && grower.getPower() == grower.getMaxPower() && xenon.getFill() == 7200
                    && items.getStackInSlot(0).getCount() == 64 && items.getStackInSlot(2).getCount() == 2,
                    "partial dopants block fallback to the plain crystal recipe");
            items.setStackInSlot(3, item("ingot_bismuth"));
            room.ticks(1);
            grower.tick();
            var saved = grower.saveWithoutMetadata();
            check(grower.hasRecipeCycle() && saved.getCompound("SemiconductorBatch").getInt("ReservedMask") == 0b1101
                    && xenon.getFill() == 7199 && items.getStackInSlot(1).isEmpty(), "unordered sparse dopants start");
            grower.load(saved);
            var client = new SemiconductorMachineBlockEntity(grower.getBlockPos(), grower.getBlockState());
            client.handleClientSyncTag(grower.getClientSyncTag());
            for (int slot = 0; slot < 4; slot++) {
                check(grower.isRecipeSlotLocked(slot) == (slot != 1) && client.isRecipeSlotLocked(slot) == (slot != 1),
                        "saved reservation keeps physical slot " + slot);
                if (slot != 1) check(items.extractItem(slot, 1, false).isEmpty(), "reserved material cannot be taken");
            }
            check(items.insertItem(1, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "unused slot stays independent");
            for (int tick = 2; tick <= 7200; tick++) {
                room.ticks(1);
                if (grower.getPower() == 0) grower.setPower(grower.getMaxPower());
                grower.tick();
                if (tick == 7199) check(items.getStackInSlot(0).getCount() == 64 && items.getStackInSlot(2).getCount() == 2
                        && items.getStackInSlot(3).getCount() == 1 && items.getStackInSlot(4).isEmpty(),
                        "all dopants held through the penultimate tick");
            }
            check(!grower.hasRecipeCycle() && grower.getPower() == 0 && xenon.isEmpty()
                    && items.getStackInSlot(0).isEmpty() && items.getStackInSlot(2).isEmpty() && items.getStackInSlot(3).isEmpty()
                    && ItemStack.matches(items.getStackInSlot(1), new ItemStack(Items.IRON_INGOT))
                    && ItemStack.matches(items.getStackInSlot(4), item("silicon_monocrystal_phosphorus_doped")),
                    "successful growth consumes exactly the three original stacks");
        }
        helper.succeed();
    }

    private static SemiconductorMachineBlockEntity place(Fixture room, Block block, int x) {
        var pos = room.corner.offset(x, 2, 2);
        room.level.setBlock(pos, block.defaultBlockState(), 2);
        var unit = (SemiconductorMachineBlockEntity) room.level.getBlockEntity(pos);
        unit.setPower(unit.getMaxPower());
        unit.getAllTanks().get(0).setFill(16000);
        return unit;
    }

    private static void feedAndTick(SemiconductorMachineBlockEntity unit) {
        unit.setPower(unit.getMaxPower());
        unit.getAllTanks().get(0).setFill(16000);
        unit.tick();
    }

    private static int count(SemiconductorMachineBlockEntity machine, String product) {
        int total = 0;
        var target = item(product);
        for (int i = 1; i <= 9; i++) {
            ItemStack stack = machine.inventory().getStackInSlot(i);
            check(stack.getCount() <= stack.getMaxStackSize(), "never produce oversized stacks");
            if (ItemStack.isSameItemSameTags(stack, target)) total += stack.getCount();
        }
        return total;
    }

    private static EuvLithographyBlockEntity lithography(Fixture room, String product, String wafer) {
        var pos = room.corner.offset(2, 2, 2);
        room.level.setBlock(pos, ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var unit = (EuvLithographyBlockEntity) room.level.getBlockEntity(pos);
        var saved = unit.saveWithoutMetadata();
        saved.putString("Selection", "euv." + product);
        unit.load(saved);
        check(unit.selectedRecipe() != null, "published " + product);
        unit.inventory().setStackInSlot(0, item("light_source_euv"));
        unit.inventory().setStackInSlot(2, item(wafer).copyWithCount(4));
        unit.inventory().setStackInSlot(9, new ItemStack(Items.GOLD_NUGGET, 4));
        unit.getAllTanks().get(0).fill(HbmFluids.ULTRAPURE_WATER, 1000, 0, false);
        unit.getAllTanks().get(1).fill(HbmFluids.PHOTORESIST, 100, 0, false);
        unit.setPower(unit.getMaxPower());
        return unit;
    }

    private static void full(Fixture room) {
        room.finish();
        room.fuel();
        room.handles.get(0).purify(1);
        room.ticks(1);
    }

    private static ItemStack item(String path) {
        return new ItemStack(HbmRegistryUtil.item(new ResourceLocation(HbmNtm.MOD_ID, path)).orElseThrow());
    }

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
