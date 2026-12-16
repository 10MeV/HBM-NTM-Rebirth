package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.blockentity.HbmEnergyBlockEntity;
import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.blockentity.MachineBatteryBlockEntity;
import com.hbm.ntm.blockentity.RedCablePaintableBlockEntity;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.gametest.CleanroomPercentageGameTests.Fixture;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;

/** Production durations and published datapack recipes. Each stage receives the previous stage's actual output. */
@PrefixGameTestTemplate(false)
public final class SemiconductorProductionGameTests {
    private record Crystal(String crystal, String wafer, List<ItemStack> ingredients) { }
    private record Exposure(int color, String source, long power, String wafer, String chip, int count) { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorUtilityFeed")
    public static void cleanroomSawStartsOnExternalPowerAndFilteredWater(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 9, 5, 7, 1)) {
            var level = room.level;
            var saw = place(room, ModBlocks.WAFER_SAW.get(), 3, 1, 2);
            var filter = place(room, ModBlocks.ULTRAPURE_WATER_MACHINE.get(), 10, 1, 2);
            for (var machine : List.of(saw, filter)) {
                var block = (com.hbm.ntm.block.SemiconductorMachineBlock) machine.getBlockState().getBlock();
                var layout = block.getMultiblockLayout(machine.getBlockState(), level, machine.getBlockPos());
                check(MultiblockHelper.fillLayout(level, machine.getBlockPos(), layout)
                        && MultiblockHelper.isLayoutComplete(level, machine.getBlockPos(), layout), "complete " + machine.kind());
            }
            // The saw's east inlet and south cable cross different sealed walls. Filtration stays outside.
            for (int x : new int[]{7, 8, 9, 15}) {
                var pos = room.corner.offset(x, 1, x == 15 ? 4 : 3);
                level.setBlock(pos, ModBlocks.FLUID_DUCT_PAINTABLE.get().defaultBlockState(), Block.UPDATE_ALL);
                var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pos);
                pipe.setFluidType(x == 15 ? HbmFluids.WATER : HbmFluids.ULTRAPURE_WATER);
                FluidPipeBlockEntity.serverTick(level, pos, pipe.getBlockState(), pipe);
            }
            var sourcePos = room.corner.offset(16, 1, 4);
            level.setBlock(sourcePos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
            var source = (FluidTankBlockEntity) level.getBlockEntity(sourcePos);
            source.setMode(FluidTankBlockEntity.MODE_OUTPUT);
            source.setIdentifiedType(HbmFluids.WATER);
            source.getTank().setFill(8000);
            for (var pos : List.of(room.corner.offset(5, 1, 5), room.corner.offset(5, 1, 6), room.corner.offset(15, 1, 2))) {
                level.setBlock(pos, ModBlocks.RED_CABLE_PAINTABLE.get().defaultBlockState(), Block.UPDATE_ALL);
                ((RedCablePaintableBlockEntity) level.getBlockEntity(pos)).refreshEnergyNode();
            }
            var batteries = new ArrayList<MachineBatteryBlockEntity>();
            for (var pos : List.of(room.corner.offset(5, 1, 7), room.corner.offset(16, 1, 2))) {
                level.setBlock(pos, ModBlocks.MACHINE_DINEUTRONIUM_BATTERY.get().defaultBlockState(), Block.UPDATE_ALL);
                var battery = (MachineBatteryBlockEntity) level.getBlockEntity(pos);
                while (battery.getRedLow() != MachineBatteryBlockEntity.MODE_OUTPUT) battery.cycleRedLowMode();
                battery.setPower(2_000_000L);
                batteries.add(battery);
            }
            feed(filter.inventory(), 0, new ItemStack(ModItems.ULTRAPURE_WATER_FILTER.get()));
            feed(saw.inventory(), 0, item("silicon_monocrystal", 1));
            var pure = saw.getAllTanks().get(0);
            check(saw.getPower() == 0 && filter.getPower() == 0 && pure.isEmpty()
                    && filter.getAllTanks().stream().allMatch(HbmFluidTank::isEmpty), "unfed production buffers");
            room.finish();
            room.fuel();
            room.handles.get(0).purify(1);
            int paid = 0;
            for (int t = 0; t < 500 && paid < 10; t++) {
                room.ticks(1);
                FluidTankBlockEntity.serverTick(level, sourcePos, source.getBlockState(), source);
                for (var battery : batteries)
                    MachineBatteryBlockEntity.serverTick(level, battery.getBlockPos(), battery.getBlockState(), battery);
                filter.tick();
                saw.tick();
                HbmEnergyNodespace.tick(level);
                HbmFluidNodespace.tick(level);
                if (saw.hasRecipeCycle()) paid++;
            }
            var tanks = filter.getAllTanks();
            check(paid == 10 && saw.getRecipeProgress() == 10.0 / 7200 && saw.inventory().getStackInSlot(0).isEmpty(),
                    "saw start: ticks=" + paid + " HE=" + saw.getPower() + " water=" + pure.getFill()
                            + " clean=" + saw.cleanroomEnvironment() + " filter HE=" + filter.getPower()
                            + " tanks=" + tanks.stream().map(HbmFluidTank::getFill).toList());
            check(source.getTank().isEmpty() && tanks.get(0).isEmpty() && tanks.get(1).getFill() == 200
                    && tanks.get(2).isEmpty() && pure.getFill() == 7800 - 10 * 20
                    && filter.inventory().getStackInSlot(0).getDamageValue() == 1, "one filtered batch crosses the wall");
            check(batteries.get(0).getPower() + saw.getPower() == 2_000_000L - 10 * 50_000
                    && batteries.get(1).getPower() + filter.getPower() == 2_000_000L - 400 * 2500,
                    "external batteries pay for filtration and cutting exactly once");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "semiconductorProduction",
            timeoutTicks = 1000000)
    public static void semiconductorProductionFromThreeCrystalsToSixChips(GameTestHelper helper) {
        var colors = List.of(
                new Crystal("silicon_monocrystal", "silicon_wafer", List.of(item("ingot_silicon", 64))),
                new Crystal("silicon_monocrystal_phosphorus_doped", "silicon_wafer_phosphorus_doped",
                        List.of(item("ingot_arsenic", 1), item("ingot_silicon", 64), item("powder_fire", 2))),
                new Crystal("silicon_monocrystal_sa326_doped", "wafer_sa326_doped",
                        List.of(item("pellet_charged", 4), item("powder_fire", 4), item("powder_schrabidium", 2),
                                item("ingot_silicon", 64))));
        var designs = List.of(
                new Exposure(0, "light_source_near_uv", 100_000, "wafer_cpu", "silicon_chip_cpu", 16),
                new Exposure(0, "light_source_near_uv", 100_000, "wafer_ram", "silicon_chip_ram", 128),
                new Exposure(0, "light_source_near_uv", 100_000, "wafer_soc", "silicon_chip_soc", 64),
                new Exposure(1, "light_source_duv", 400_000, "wafer_nand", "silicon_chip_nand", 48),
                new Exposure(1, "light_source_duv", 400_000, "silicon_wafer_high_performance_cpu",
                        "silicon_chip_high_performance_cpu", 16),
                new Exposure(2, "light_source_euv", 1_600_000, "wafer_quantum_processor", "silicon_chip_quantum_processor", 8));
        try (Fixture room = new Fixture(helper, 17, 5, 13, 2)) {
            var assemblyPos = room.corner.offset(13, 1, 9);
            room.level.setBlock(assemblyPos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            var assembly = (LegacyGenericSelectorMachineBlockEntity) room.level.getBlockEntity(assemblyPos);
            check(assembly.selectRecipe("precass.microchip"), "select public precision microchip recipe");
            var growers = new ArrayList<SemiconductorMachineBlockEntity>();
            var saws = new ArrayList<SemiconductorMachineBlockEntity>();
            var exposures = new ArrayList<EuvLithographyBlockEntity>();
            var dicers = new ArrayList<SemiconductorMachineBlockEntity>();
            for (int i = 0; i < colors.size(); i++) {
                int x = 2 + i * 4;
                var grower = place(room, ModBlocks.SILICON_CRYSTAL_GROWER.get(), x, 1, 1);
                var materials = colors.get(i).ingredients();
                for (int j = 0; j < materials.size(); j++) feed(grower.inventory(), j, materials.get(j).copy());
                growers.add(grower);
                saws.add(place(room, ModBlocks.WAFER_SAW.get(), x, 2, 1));
            }
            for (int i = 0; i < designs.size(); i++) {
                int x = 2 + i % 3 * 4, z = 5 + i / 3 * 4;
                var pos = room.corner.offset(x, 1, z);
                room.level.setBlock(pos, ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
                var machine = (EuvLithographyBlockEntity) room.level.getBlockEntity(pos);
                var design = designs.get(i);
                var saved = machine.saveWithoutMetadata();
                saved.putString("Selection", "euv." + design.wafer());
                machine.load(saved);
                check(machine.selectedRecipe() != null, "published exposure " + design.wafer());
                feed(machine.inventory(), 0, item(design.source(), 1));
                exposures.add(machine);
                dicers.add(place(room, ModBlocks.WAFER_DICER.get(), x, 3, z));
            }
            room.finish();
            room.fuel();
            room.handles.get(0).purify(1);
            room.ticks(1);
            long start = room.level.getGameTime();
            var totals = new Usage();
            // The four stages plus packaging outlast a purifier's 16,000 maintenance ticks.
            // Keep the room supplied independently of the measured production buffers.
            for (int tick = 1; tick <= 7200; tick++) {
                room.suppliedTicks(1);
                for (int i = 0; i < colors.size(); i++) {
                    var grower = growers.get(i);
                    totals.run(grower, tick, 7200, 100_000, HbmFluids.XENON, 1);
                    if (tick == 1 || tick == 7199) {
                        var ingredients = colors.get(i).ingredients();
                        for (int j = 0; j < ingredients.size(); j++)
                            check(grower.isRecipeSlotLocked(j)
                                    && ItemStack.matches(grower.inventory().getStackInSlot(j), ingredients.get(j)),
                                    "growth holds its full input until settlement");
                    }
                }
            }
            for (int i = 0; i < colors.size(); i++) {
                var slots = growers.get(i).inventory();
                var crystal = slots.extractItem(4, 64, false);
                check(ItemStack.matches(crystal, item(colors.get(i).crystal(), 1)), "one matching crystal per grower");
                empty(slots);
                feed(saws.get(i).inventory(), 0, crystal);
            }
            for (int tick = 1; tick <= 7200; tick++) {
                room.suppliedTicks(1);
                for (var saw : saws) totals.run(saw, tick, 7200, 50_000, HbmFluids.ULTRAPURE_WATER, 20);
            }
            for (int i = 0; i < colors.size(); i++)
                check(ItemStack.matches(saws.get(i).inventory().getStackInSlot(1), item(colors.get(i).wafer(), 16)),
                        "each crystal yields sixteen matching wafers");
            for (int i = 0; i < designs.size(); i++) {
                var unit = exposures.get(i);
                feed(unit.inventory(), 2, saws.get(designs.get(i).color()).inventory().extractItem(1, 1, false));
                feed(unit.inventory(), 3, new ItemStack(Items.GOLD_NUGGET));
                unit.getAllTanks().get(1).fill(HbmFluids.PHOTORESIST, 40, 0, false);
            }
            for (int i = 0; i < colors.size(); i++) {
                var slots = saws.get(i).inventory();
                check(ItemStack.matches(slots.extractItem(1, 64, false), item(colors.get(i).wafer(), 13 + i)),
                        "thirteen gray, fourteen orange and fifteen blue wafers remain");
                empty(slots);
            }
            for (int tick = 1; tick <= 1800; tick++) {
                room.suppliedTicks(1);
                for (int i = 0; i < designs.size(); i++) {
                    var unit = exposures.get(i);
                    var resist = unit.getAllTanks().get(1);
                    int before = resist.getFill();
                    totals.run(unit, tick, 1800, designs.get(i).power(), HbmFluids.ULTRAPURE_WATER, 10);
                    totals.resist += before - resist.getFill();
                    check(!unit.isInterrupted() && resist.getFill() == 20 && unit.inventory().getStackInSlot(2).isEmpty()
                            && unit.inventory().getStackInSlot(3).isEmpty(), "wafer, gold and resist paid once at exposure start");
                }
            }
            for (int i = 0; i < designs.size(); i++) {
                var slots = exposures.get(i).inventory();
                var etched = slots.extractItem(1, 64, false);
                check(ItemStack.matches(etched, item(designs.get(i).wafer(), 1)), "single matching etched wafer");
                check(ItemStack.matches(slots.extractItem(0, 64, false), item(designs.get(i).source(), 1)), "reusable light");
                empty(slots);
                feed(dicers.get(i).inventory(), 0, etched);
            }
            for (int tick = 1; tick <= 1800; tick++) {
                room.suppliedTicks(1);
                for (var dicer : dicers) totals.run(dicer, tick, 1800, 50_000, HbmFluids.ULTRAPURE_WATER, 20);
            }
            int chips = 0;
            for (int i = 0; i < designs.size(); i++) {
                var design = designs.get(i);
                var slots = dicers.get(i).inventory();
                if (design.chip().equals("silicon_chip_ram"))
                    check(ItemStack.matches(slots.getStackInSlot(1), item(design.chip(), 64))
                            && ItemStack.matches(slots.getStackInSlot(2), item(design.chip(), 64)),
                            "a clean RAM run fills two 64-chip slots");
                int produced = 0;
                for (int slot = 1; slot <= 9; slot++) {
                    var stack = slots.extractItem(slot, 64, false);
                    if (stack.isEmpty()) continue;
                    check(ItemStack.matches(stack, item(design.chip(), stack.getCount())), "wrong chip " + design.chip());
                    produced += stack.getCount();
                    if (design.chip().equals("silicon_chip_soc")) feed(assembly.getItems(), 4, stack);
                }
                empty(slots);
                check(produced == design.count(), design.chip() + " yield " + produced);
                chips += produced;
            }
            check(chips == 280 && room.level.getGameTime() - start == 18_000, "four stages, eighteen batches and six designs");
            check(totals.energy == 8_640_000_000L && totals.xenon == 21_600 && totals.water == 756_000 && totals.resist == 120,
                    "measured process totals HE=" + totals.energy + " xenon=" + totals.xenon
                            + " water=" + totals.water + " resist=" + totals.resist);
            var slots = assembly.getItems();
            feed(slots, 5, item("ingot_polymer", 4));
            feed(slots, 6, item("wire_gold", 4));
            for (int batch = 1; batch <= 4; batch++) {
                assembly.setPower(80_000);
                for (int tick = 1; tick <= 400; tick++) {
                    room.suppliedTicks(1);
                    LegacyGenericSelectorMachineBlockEntity.serverTick(room.level, assemblyPos, assembly.getBlockState(), assembly);
                    if (tick == 1) {
                        check(slots.getStackInSlot(4).getCount() == 16 * (4 - batch)
                                && slots.getStackInSlot(5).getCount() == 4 - batch
                                && slots.getStackInSlot(6).getCount() == 4 - batch, "one debit per batch " + batch);
                    }
                }
                check(assembly.getPower() == 0 && assembly.getProgress() == 0
                        && ItemStack.matches(slots.getStackInSlot(13), item("circuit_chip", 16 * batch)),
                        "one SoC wafer packages in four consecutive batches, batch " + batch);
            }
            check(ItemStack.matches(slots.extractItem(13, 64, false), item("circuit_chip", 64)),
                    "one complete SoC wafer yields 64 packaged microchips");
            empty(slots);
        }
        helper.succeed();
    }

    private static final class Usage {
        long energy;
        int xenon, water, resist;

        void run(HbmEnergyBlockEntity machine, int tick, int duration, long power, FluidType fluid, int rate) {
            var lithography = machine instanceof EuvLithographyBlockEntity;
            var euv = lithography ? (EuvLithographyBlockEntity) machine : null;
            var unit = lithography ? null : (SemiconductorMachineBlockEntity) machine;
            HbmFluidTank tank = lithography ? euv.getAllTanks().get(0) : unit.getAllTanks().get(0);
            // Supply small lots through the real buffers, including a partial final lot.
            int remaining = duration - tick + 1;
            if (machine.getPower() == 0) machine.setPower(Math.min(40, remaining) * power);
            if (tank.isEmpty()) tank.fill(fluid, Math.min(400, remaining) * rate, 0, false);
            long before = machine.getPower();
            int fill = tank.getFill();
            if (lithography) euv.tick(); else unit.tick();
            long used = before - machine.getPower();
            int drained = fill - tank.getFill();
            boolean active = lithography ? euv.hasRecipeCycle() : unit.hasRecipeCycle();
            if (used != power || drained != rate || active != (tick < duration))
                throw new AssertionError(machine.getBlockPos() + " tick " + tick + " HE=" + used
                        + " mB=" + drained + " active=" + active);
            energy += used;
            if (fluid == HbmFluids.XENON) xenon += drained; else water += drained;
            if (tick == duration) check(machine.getPower() == 0 && tank.isEmpty(), "exact final payment");
        }
    }

    private static SemiconductorMachineBlockEntity place(Fixture room, Block block, int x, int y, int z) {
        var pos = room.corner.offset(x, y, z);
        room.level.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH),
                Block.UPDATE_CLIENTS);
        return (SemiconductorMachineBlockEntity) room.level.getBlockEntity(pos);
    }

    private static ItemStack item(String path, int count) {
        return new ItemStack(HbmRegistryUtil.item(new ResourceLocation(HbmNtm.MOD_ID, path)).orElseThrow(), count);
    }

    private static void feed(ItemStackHandler slots, int slot, ItemStack stack) {
        check(!stack.isEmpty() && slots.insertItem(slot, stack, false).isEmpty(), "could not supply " + stack);
    }

    private static void empty(ItemStackHandler slots) {
        for (int i = 0; i < slots.getSlots(); i++) check(slots.getStackInSlot(i).isEmpty(), "unexpected remainder in slot " + i);
    }

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private SemiconductorProductionGameTests() { }
}
