package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.FireboxHeaterBlockEntity;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluidUtil;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.multiblock.LegacyMultiblockPlaceable;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import java.util.ArrayList;

import com.hbm.ntm.blockentity.AshpitBlockEntity;
import com.hbm.ntm.blockentity.BlastFurnaceBlockEntity;
import com.hbm.ntm.blockentity.BrickFurnaceBlockEntity;
import com.hbm.ntm.blockentity.ChimneyBlockEntity;
import com.hbm.ntm.blockentity.MachinePollutionBuffers;
import com.hbm.ntm.blockentity.RotaryFurnaceBlockEntity;
import com.hbm.ntm.config.RadiationConfig;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.pollution.PollutionManager;
import com.hbm.ntm.pollution.PollutionSavedData;
import com.hbm.ntm.pollution.PollutionSavedData.PollutionGridPos;
import com.hbm.ntm.pollution.PollutionSavedData.PollutionSample;
import com.hbm.ntm.pollution.PollutionType;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Behavior regressions using production BE, inventory, loot-data and SavedData paths. */
@PrefixGameTestTemplate(false)
public final class PollutionGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPortVisuals")
    public static void fireboxExhaustConnectionsSurviveEmptySmokeBuffers(GameTestHelper helper) throws Exception {
        assertStableHeaterExhaust(helper, ModBlocks.HEATER_FIREBOX.get());
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPortVisuals")
    public static void ovenExhaustConnectionsSurviveEmptySmokeBuffers(GameTestHelper helper) throws Exception {
        assertStableHeaterExhaust(helper, ModBlocks.HEATER_OVEN.get());
        helper.succeed();
    }

    private static void assertStableHeaterExhaust(GameTestHelper helper, Block heaterBlock) throws Exception {
        var level = helper.getLevel();
        int index = 0;
        for (Block duct : List.of(ModBlocks.FLUID_DUCT_EXHAUST.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get())) {
            int machineOffset = heaterBlock == ModBlocks.HEATER_OVEN.get() ? 128 : 0;
            // The template is intentionally small. Keep complete machines away
            // from other tests and from each other's out-of-template ducts.
            BlockPos core = helper.absolutePos(new BlockPos(143_000 + machineOffset + index++ * 16, 180, -137_000));
            for (int x : new int[] {-3, 3}) for (int z : new int[] {-3, 3}) level.getChunkAt(core.offset(x, 0, z));
            var state = heaterBlock.defaultBlockState();
            level.setBlock(core, state, Block.UPDATE_ALL);
            ((LegacyMultiblockPlaceable) heaterBlock)
                    .completeDirectMultiblockPlacement(level, core, state, null, new ItemStack(heaterBlock));
            var heater = (FireboxHeaterBlockEntity) level.getBlockEntity(core);
            var field = heater.getClass().getDeclaredField("pollution");
            field.setAccessible(true);
            var buffers = (MachinePollutionBuffers) field.get(heater);
            var ports = new ArrayList<FluidPort>();
            for (Direction direction : Direction.Plane.HORIZONTAL) for (int j = -1; j <= 1; j++) {
                BlockPos offset = BlockPos.ZERO.relative(direction, 2).relative(direction.getClockWise(), j);
                ports.add(new FluidPort(offset, direction));
                level.setBlock(core.offset(offset), duct.defaultBlockState(), Block.UPDATE_ALL);
            }
            FireboxHeaterBlockEntity.serverTick(level, core, state, heater);
            for (var port : ports) {
                check(HbmFluidUtil.hasRemoteVisualPortConnection(level,
                        port.connectorPos(core), HbmFluids.SMOKE, port.connectorSide()), "idle heater retains smoke face");
                var property = PipeBlock
                        .PROPERTY_BY_DIRECTION.get(port.connectorSide());
                check(level.getBlockState(port.connectorPos(core)).getValue(property),
                        "empty heater keeps rendered duct arm at " + port + " on " + duct);
            }
            for (var smoke : buffers.tanks()) {
                var sink = new PortTestTanks(new HbmFluidTank(smoke.getTankType(), 100));
                var first = ports.get(0);
                var net = HbmFluidNodespace.getNode(level,
                        first.connectorPos(core), smoke.getTankType()).getFluidNet();
                for (int cycle = 0; cycle < 4; cycle++) {
                    smoke.setFill(4);
                    FireboxHeaterBlockEntity.serverTick(level, core, state, heater);
                    net.addReceiver(sink);
                    equal(4, net.update(), "a smoke batch transfers exactly once");
                    equal(0, smoke.getFill(), "smoke buffer drained");
                    FireboxHeaterBlockEntity.serverTick(level, core, state, heater);
                    check(net == HbmFluidNodespace.getNode(level,
                            first.connectorPos(core), smoke.getTankType()).getFluidNet(),
                            "empty/full cycle preserves the network and physical face");
                    check(HbmFluidUtil.hasRemoteVisualPortConnection(level,
                            first.connectorPos(core), smoke.getTankType(), first.connectorSide()), "draining preserves the arm");
                    for (var port : ports) {
                        check(level.getBlockState(port.connectorPos(core)).getValue(
                                PipeBlock.PROPERTY_BY_DIRECTION.get(port.connectorSide())),
                                "every rendered arm remains connected between batches");
                    }
                }
                equal(16, sink.tank.getFill(), "no smoke duplicated or lost across batches");
            }
            level.removeBlock(core, false);
            for (var port : ports) for (var smoke : buffers.tanks()) {
                check(!HbmFluidUtil.hasRemoteVisualPortConnection(level,
                        port.connectorPos(core), smoke.getTankType(), port.connectorSide()), "removed heater releases visual faces");
            }
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPortVisuals")
    public static void outputPortVisualsFollowTypesLayoutReplacementAndDetach(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(143_256, 180, -137_000));
        var first = new FluidPort(new BlockPos(2, 0, 0), Direction.EAST);
        var second = new FluidPort(new BlockPos(4, 0, 0), Direction.EAST);
        var tracker = new HbmFluidPortSubscriptionTracker();
        var provider = new PortTestTanks(new HbmFluidTank(HbmFluids.WATER, 100));
        for (var port : List.of(first, second)) {
            level.getChunkAt(port.connectorPos(origin));
            level.setBlock(port.connectorPos(origin), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
            ((FluidPipeBlockEntity) level.getBlockEntity(port.connectorPos(origin)))
                    .setFluidType(HbmFluids.WATER);
        }
        tracker.refreshProviderNoReport(level, origin, first, provider.tank, provider);
        check(HbmFluidUtil.hasRemoteVisualPortConnection(level,
                first.connectorPos(origin), HbmFluids.WATER, first.connectorSide()), "empty typed output keeps physical arm");
        equal(0, HbmFluidNodespace.getNetworkProviderCount(level,
                first.connectorPos(origin), HbmFluids.WATER), "geometry does not register an empty provider");
        level.removeBlock(first.connectorPos(origin), false);
        level.setBlock(first.connectorPos(origin), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
        var replacement = (FluidPipeBlockEntity) level.getBlockEntity(first.connectorPos(origin));
        replacement.setFluidType(HbmFluids.WATER);
        tracker.refreshProviderNoReport(level, origin, first, provider.tank, provider);
        check(level.getBlockState(first.connectorPos(origin)).getValue(
                BlockStateProperties.WEST), "replacement duct restores its arm");
        tracker.refreshProviderAfterDirectTransfer(level, origin, List.of(second), provider.tank, provider);
        check(!HbmFluidUtil.hasRemoteVisualPortConnection(level,
                first.connectorPos(origin), HbmFluids.WATER, first.connectorSide()), "old layout face removed");
        check(HbmFluidUtil.hasRemoteVisualPortConnection(level,
                second.connectorPos(origin), HbmFluids.WATER, second.connectorSide()), "direct-transfer path retains empty face");
        provider.tank.setTankType(HbmFluids.STEAM);
        tracker.refreshProviderDetailed(level, origin, List.of(second), provider.getSendingTanks(), provider);
        check(!HbmFluidUtil.hasRemoteVisualPortConnection(level,
                second.connectorPos(origin), HbmFluids.WATER, second.connectorSide()), "changed type removes old arm");
        ((FluidPipeBlockEntity) level.getBlockEntity(second.connectorPos(origin)))
                .setFluidType(HbmFluids.STEAM);
        tracker.refreshTransceiverNoReport(level, origin, List.of(second),
                List.of(), provider.getSendingTanks(), provider);
        check(HbmFluidUtil.hasRemoteVisualPortConnection(level,
                second.connectorPos(origin), HbmFluids.STEAM, second.connectorSide()), "new matching type restores arm");
        tracker.detachAllTracked(level, origin, provider, provider);
        check(!HbmFluidUtil.hasRemoteVisualPortConnection(level,
                second.connectorPos(origin), HbmFluids.STEAM, second.connectorSide()), "unload detach releases empty face");
        helper.succeed();
    }

    private static final class PortTestTanks implements HbmStandardFluidTransceiver {
        private final HbmFluidTank tank;
        PortTestTanks(HbmFluidTank tank) { this.tank = tank; }
        @Override public List<HbmFluidTank> getAllTanks() { return List.of(tank); }
        @Override public List<HbmFluidTank> getSendingTanks() { return getAllTanks(); }
        @Override public List<HbmFluidTank> getReceivingTanks() { return getAllTanks(); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void pollutionBuffersPreserveThreeTypesOverflowAndNbt(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
            var buffers = new MachinePollutionBuffers(10);
            for (PollutionType type : new PollutionType[] {PollutionType.SOOT, PollutionType.HEAVYMETAL,
                    PollutionType.POISON}) {
                PollutionManager.setPollution(level, pos, type, 0);
                check(!buffers.pollute(level, pos, type, 0.04F), "first pulse fits");
                check(buffers.pollute(level, pos, type, 0.08F), "second pulse overflows");
                close(0.02F, PollutionManager.getPollution(level, pos, type), "only rejected 2 mB pollute");
                equal(10, buffers.tankFor(type).getFill(), "buffer remains full");
            }
            CompoundTag saved = new CompoundTag();
            buffers.writeLegacyNbt(saved);
            var restored = new MachinePollutionBuffers(10);
            restored.readLegacyNbt(saved);
            for (var tank : restored.getSmokeTanks()) equal(10, tank.getFill(), "all smoke NBT survives");
            check(restored.tankFor(PollutionType.FALLOUT) == restored.poison(), "legacy final branch uses poison");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void chimneysKeepIntegerEmissionAndRawAshInBothModes(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
            for (boolean rampant : new boolean[] {false, true}) {
                RadiationConfig.RAMPANT_MODE.set(rampant);
                RadiationConfig.RAMPANT_SMOKE_STACK_OVERRIDE.set(0.4D);
                for (boolean industrial : new boolean[] {false, true}) {
                    var block = industrial ? ModBlocks.CHIMNEY_INDUSTRIAL.get() : ModBlocks.CHIMNEY_BRICK.get();
                    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                    var chimney = (ChimneyBlockEntity) level.getBlockEntity(pos);
                    double factor = rampant ? (industrial ? 0.2D : 0.4D) : (industrial ? 0.1D : 0.25D);
                    var types = new PollutionType[] {PollutionType.SOOT, PollutionType.HEAVYMETAL, PollutionType.POISON};
                    var smokes = new com.hbm.ntm.fluid.FluidType[] {HbmFluids.SMOKE, HbmFluids.SMOKE_LEADED,
                            HbmFluids.SMOKE_POISON};
                    for (int i = 0; i < types.length; i++) {
                        for (long amount : new long[] {1, 3, 4, 9, 10, 101, 8000}) {
                            PollutionManager.setPollution(level, pos, types[i], 0);
                            equal(0, chimney.transferFluid(smokes[i], 0, amount), "chimney accepts all smoke");
                            float expected = (long) (amount * factor) / 100.0F * (rampant ? 3.0F : 1.0F);
                            close(expected, PollutionManager.getPollution(level, pos, types[i]), "legacy narrowing then /100F");
                        }
                    }
                    equal(20, chimney.getOnTicks(), "transfer activates particles");
                    level.removeBlock(pos, false);
                }
            }
            RadiationConfig.RAMPANT_MODE.set(false);
            for (boolean industrial : new boolean[] {false, true}) {
                var block = industrial ? ModBlocks.CHIMNEY_INDUSTRIAL.get() : ModBlocks.CHIMNEY_BRICK.get();
                level.setBlock(pos.below(), ModBlocks.MACHINE_ASHPIT.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var ashpit = (AshpitBlockEntity) level.getBlockEntity(pos.below());
                var chimney = (ChimneyBlockEntity) level.getBlockEntity(pos);
                chimney.transferFluid(HbmFluids.SMOKE_POISON, 0, 8000);
                equal(0, ashpit.saveWithoutMetadata().getInt("ashLevelFly"), "capture waits until machine tick");
                ChimneyBlockEntity.serverTick(level, pos, level.getBlockState(pos), chimney);
                equal(8000, ashpit.saveWithoutMetadata().getInt("ashLevelFly"), "fly ash uses raw smoke amount");
                equal(industrial ? 8000 : 0, ashpit.saveWithoutMetadata().getInt("ashLevelSoot"), "industrial-only soot");
                ChimneyBlockEntity.serverTick(level, pos, level.getBlockState(pos), chimney);
                equal(8000, ashpit.saveWithoutMetadata().getInt("ashLevelFly"), "capture is consumed once");
                AshpitBlockEntity.serverTick(level, pos.below(), ashpit.getBlockState(), ashpit);
                check(ashpit.getItems().getStackInSlot(0).is(ash("fly", 1).getItem()), "raw capture produces fly ash");
                if (industrial) {
                    check(ashpit.getItems().getStackInSlot(1).is(ash("soot", 1).getItem()),
                            "industrial capture produces actual soot item in the same tick");
                }
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void ashpitKeepsLegacySlotOrderDebitsAndFullBacklog(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
            level.setBlock(pos, ModBlocks.MACHINE_ASHPIT.get().defaultBlockState(), Block.UPDATE_ALL);
            var ashpit = (AshpitBlockEntity) level.getBlockEntity(pos);
            ItemStack coalAsh = ash("coal", 1);
            ashpit.getItems().setStackInSlot(1, coalAsh.copy());
            ashpit.addCoalAsh(4000);
            AshpitBlockEntity.serverTick(level, pos, level.getBlockState(pos), ashpit);
            equal(1, ashpit.getItems().getStackInSlot(0).getCount(), "first empty slot wins over later merge");
            equal(1, ashpit.getItems().getStackInSlot(1).getCount(), "later stack not merged");
            equal(2000, ashpit.saveWithoutMetadata().getInt("ashLevelCoal"), "one output per type/tick");
            equal(-2000, ashpit.saveWithoutMetadata().getInt("ashLevelWood"), "empty insertion source wood debit");
            AshpitBlockEntity.serverTick(level, pos, level.getBlockState(pos), ashpit);
            equal(2, ashpit.getItems().getStackInSlot(0).getCount(), "first matching stack grows");
            equal(-2000, ashpit.saveWithoutMetadata().getInt("ashLevelWood"), "merge has no extra wood debit");
            for (int i = 0; i < 5; i++) ashpit.getItems().setStackInSlot(i, ash("coal", 64));
            ashpit.addSoot(8000);
            AshpitBlockEntity.serverTick(level, pos, level.getBlockState(pos), ashpit);
            equal(8000, ashpit.saveWithoutMetadata().getInt("ashLevelSoot"), "full output retains backlog");
            ashpit.getItems().setStackInSlot(2, ItemStack.EMPTY);
            AshpitBlockEntity.serverTick(level, pos, level.getBlockState(pos), ashpit);
            check(ashpit.getItems().getStackInSlot(2).is(ash("soot", 1).getItem()), "soot resumes into freed slot");
            equal(0, ashpit.saveWithoutMetadata().getInt("ashLevelSoot"), "8000 raw smoke per soot");
            var external = ashpit.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH)
                    .orElseThrow(() -> new AssertionError("missing ash output capability"));
            equal(1, external.insertItem(2, coalAsh.copy(), false).getCount(), "automation cannot insert");
            equal(1, external.extractItem(2, 1, false).getCount(), "automation extracts any ash slot");
            level.removeBlock(pos, false);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void ashpitWoodDoubleDebitAndIntegerWrapMatchSource(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
            var ashpit = new AshpitBlockEntity(pos, ModBlocks.MACHINE_ASHPIT.get().defaultBlockState());
            ashpit.setLevel(level);
            ashpit.addWoodAsh(2000);
            AshpitBlockEntity.serverTick(level, pos, ashpit.getBlockState(), ashpit);
            equal(-2000, ashpit.saveWithoutMetadata().getInt("ashLevelWood"), "wood empty-slot debit occurs twice");
            ashpit.addSoot(Integer.MAX_VALUE);
            ashpit.addSoot(1);
            equal(Integer.MIN_VALUE, ashpit.saveWithoutMetadata().getInt("ashLevelSoot"), "old int += long wraps");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void chimneyAndAshpitDoNotPersistSessionCounters(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(5, 3, 5));
            var state = ModBlocks.CHIMNEY_INDUSTRIAL.get().defaultBlockState();
            var chimney = new ChimneyBlockEntity(pos, state);
            chimney.setLevel(level);
            chimney.transferFluid(HbmFluids.SMOKE, 0, 8000);
            var tag = chimney.saveWithoutMetadata();
            check(!tag.contains("ashTick") && !tag.contains("sootTick") && !tag.contains("onTicks"),
                    "legacy chimney does not save transient fields");
            var restored = new ChimneyBlockEntity(pos, state);
            restored.load(tag);
            equal(0, restored.getOnTicks(), "no stale smoke after reload");
            var ashpit = new AshpitBlockEntity(pos.below(), ModBlocks.MACHINE_ASHPIT.get().defaultBlockState());
            ashpit.addCoalAsh(1700);
            var saved = ashpit.saveWithoutMetadata();
            saved.putInt("playersUsing", 3); // Former modern data must not reopen a stale session.
            saved.putFloat("doorAngle", 135);
            ashpit.load(saved);
            equal(0, ashpit.getPlayersUsing(), "no persisted menu viewers");
            equal(1700, ashpit.saveWithoutMetadata().getInt("ashLevelCoal"), "actual ash counters survive");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void rotaryFullSmokeBufferStillEmitsOverflow(GameTestHelper helper) throws Exception {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(6, 2, 6));
            var furnace = new RotaryFurnaceBlockEntity(pos, ModBlocks.MACHINE_ROTARY_FURNACE.get().defaultBlockState());
            furnace.setLevel(level);
            furnace.getSmokeTank().setFill(furnace.getSmokeTank().getMaxFill());
            PollutionManager.setPollution(level, pos, PollutionType.SOOT, 0);
            try {
                Method pollute = RotaryFurnaceBlockEntity.class.getDeclaredMethod("pollute", PollutionType.class, float.class);
                pollute.setAccessible(true);
                pollute.invoke(furnace, PollutionType.SOOT, 1.0F / 250.0F);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            close(0.01F, PollutionManager.getPollution(level, pos, PollutionType.SOOT), "ceil(0.004*100)=1 mB overflow");
            check(furnace.isVenting(), "overflow sets source venting flag");
            var mirror = new RotaryFurnaceBlockEntity(pos, furnace.getBlockState());
            mirror.handleUpdateTag(furnace.getUpdateTag());
            check(mirror.isVenting(), "runtime snapshot conveys rotary overflow");
            var disk = furnace.saveWithoutMetadata();
            check(!disk.contains("isVenting"), "transient venting is excluded from disk");
            var restored = new RotaryFurnaceBlockEntity(pos, furnace.getBlockState());
            restored.load(disk);
            check(!restored.isVenting(), "reloaded furnace cannot repeat a previous overflow");
            equal(furnace.getSmokeTank().getMaxFill(), restored.getSmokeTank().getFill(), "full smoke buffer survives reload");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void blastFurnaceFullFlueBufferStillPollutes(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(7, 2, 7));
            level.setBlock(pos, ModBlocks.MACHINE_BLAST_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
            var furnace = (BlastFurnaceBlockEntity) level.getBlockEntity(pos);
            CompoundTag tag = furnace.saveWithoutMetadata();
            tag.putInt("fuel", 800);
            tag.putFloat("progress", 0.9999F);
            furnace.load(tag);
            furnace.getItems().setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 2));
            furnace.getItems().setStackInSlot(2, new ItemStack(Items.SAND));
            furnace.getFlueTank().setFill(furnace.getFlueTank().getMaxFill());
            PollutionManager.setPollution(level, pos, PollutionType.SOOT, 0);
            BlastFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            check(!furnace.getItems().getStackInSlot(3).isEmpty(), "real loaded recipe completed");
            close(0.5F, PollutionManager.getPollution(level, pos, PollutionType.SOOT), "100 mB flue spill writes old trait rate");
            level.removeBlock(pos, false);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void brickFurnaceProducesOneAshPerRefuel(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 8));
            level.setBlock(pos, ModBlocks.MACHINE_FURNACE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
            var furnace = (BrickFurnaceBlockEntity) level.getBlockEntity(pos);
            furnace.getItems().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
            furnace.getItems().setStackInSlot(1, new ItemStack(Items.COAL_BLOCK));
            BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            equal(1, furnace.getItems().getStackInSlot(3).getCount(), "single if, not a loop, for a coal block");
            check(!furnace.saveWithoutMetadata().contains("ashCoal"), "source does not persist brick ash remainder");
            // Refuelling again can use the remainder, but still only makes one item.
            furnace.getItems().setStackInSlot(1, new ItemStack(Items.COAL));
            try {
                var burn = BrickFurnaceBlockEntity.class.getDeclaredField("burnTime");
                burn.setAccessible(true);
                burn.setInt(furnace, 0);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            BrickFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
            equal(2, furnace.getItems().getStackInSlot(3).getCount(), "backlog waits for another fuel item");
            level.removeBlock(pos, false);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void woodFuelTagsRetainLegacyBurnBonusesAndAshTypes(GameTestHelper helper) {
        var module = new com.hbm.ntm.fuel.LegacyBurnTimeModule().setLogTimeMod(4).setWoodTimeMod(2);
        equal(1200, module.getBurnTime(new ItemStack(Items.OAK_LOG)), "old logWood x4");
        equal(600, module.getBurnTime(new ItemStack(Items.OAK_PLANKS)), "old plankWood x2");
        equal(com.hbm.ntm.fuel.LegacyBurnTimeModule.FuelAsh.WOOD.ordinal(),
                module.getAshFromFuel(new ItemStack(Items.OAK_PLANKS)).ordinal(), "planks produce wood ash");
        equal(com.hbm.ntm.fuel.LegacyBurnTimeModule.FuelAsh.COAL.ordinal(),
                module.getAshFromFuel(new ItemStack(Items.COAL)).ordinal(), "coal produces coal ash");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void bufferedFluidPollutionIgnoresAmountButExplicitSpillScales(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(10, 2, 10));
            var first = new MachinePollutionBuffers(50);
            var second = new MachinePollutionBuffers(50);
            first.polluteFluidRelease(level, pos, HbmFluids.DIESEL, com.hbm.ntm.fluid.FluidReleaseType.BURN, 0);
            second.polluteFluidRelease(level, pos, HbmFluids.DIESEL, com.hbm.ntm.fluid.FluidReleaseType.BURN, 10000);
            equal(1, first.soot().getFill(), "fixed trait entry ceil(0.001 * 100) buffers one mB");
            equal(1, second.soot().getFill(), "buffer overload ignores its amount as in 1.7.10");
            PollutionManager.setPollution(level, pos, PollutionType.SOOT, 0);
            PollutionManager.setPollution(level, pos, PollutionType.HEAVYMETAL, 12000);
            com.hbm.ntm.fluid.HbmFluidReleaseEffects.applyLegacyPollutingRelease(level, pos, HbmFluids.DIESEL,
                    com.hbm.ntm.fluid.FluidReleaseType.BURN, 1000);
            close(1, PollutionManager.getPollution(level, pos, PollutionType.SOOT), "explicit per-mB helper scales by amount");
            close(12000, PollutionManager.getPollution(level, pos, PollutionType.HEAVYMETAL),
                    "a soot-only trait must not clamp unrelated raw heavy metal");
            com.hbm.inventory.fluid.trait.FT_Polluting.pollute(level, pos, HbmFluids.DIESEL,
                    com.hbm.ntm.fluid.FluidReleaseType.BURN, -1000);
            close(0, PollutionManager.getPollution(level, pos, PollutionType.SOOT), "old facade keeps signed mB");
            com.hbm.inventory.fluid.trait.FT_Polluting.pollute(level, pos, HbmFluids.DIESEL,
                    com.hbm.ntm.fluid.FluidReleaseType.BURN, Float.POSITIVE_INFINITY);
            close(10000, PollutionManager.getPollution(level, pos, PollutionType.SOOT), "infinite scalar reaches legacy clamp");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void chimneyConstructionRecipesConsumeLegacyMaterialsAndTiers(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        try {
            for (boolean industrial : new boolean[] {false, true}) {
                String id = industrial ? "chimney_industrial" : "chimney_brick";
                int tier = industrial ? 3 : 2;
                var recipe = com.hbm.ntm.recipe.AnvilConstructionRecipeRuntime.recipeById(level,
                        new ResourceLocation(HbmNtm.MOD_ID, "anvil_construction/machines/" + id))
                        .orElseThrow(() -> new AssertionError("missing chimney construction recipe " + id));
                equal(tier, recipe.tierLower(), "legacy anvil tier");
                check(!recipe.isTierValid(tier - 1) && recipe.isTierValid(tier), "tier gating");
                player.getInventory().clearContent();
                player.getInventory().setItem(0, new ItemStack(ModItems.legacyItem("plate_steel").get(), industrial ? 16 : 4));
                player.getInventory().setItem(1, industrial
                        ? new ItemStack(ModBlocks.CONCRETE_ASBESTOS.get(), 64) : new ItemStack(Items.BRICKS, 16));
                player.getInventory().setItem(2, new ItemStack(ModBlocks.legacyBlock("steel_grate").get(), industrial ? 4 : 2));
                if (industrial) player.getInventory().setItem(3, new ItemStack(ModItems.legacyItem("filter_coal").get(), 4));
                check(com.hbm.ntm.recipe.AnvilConstructionRecipeRuntime.canCraft(player, recipe, tier),
                        "source ingredients match actual loaded tags");
                var result = com.hbm.ntm.recipe.AnvilConstructionRecipeRuntime.craft(player, recipe, tier, false);
                check(result.craftedAny(), "actual runtime crafts chimney");
                equal(1, player.getInventory().countItem(ModBlocks.legacyBlock(id).get().asItem()), "one chimney granted");
                equal(0, player.getInventory().countItem(ModItems.legacyItem("plate_steel").get()), "steel consumed");
            }
            var concrete = net.minecraft.tags.ItemTags.create(new ResourceLocation("forge", "any/concrete"));
            check(!new ItemStack(Items.COBBLESTONE).is(concrete), "cobblestone is not legacy anyConcrete");
            for (String name : new String[] {"concrete", "concrete_smooth", "concrete_asbestos", "ducrete",
                    "ducrete_smooth", "concrete_colored", "concrete_colored_ext"}) {
                check(new ItemStack(ModBlocks.legacyBlock(name).get()).is(concrete), "legacy anyConcrete member " + name);
            }
        } finally {
            player.getInventory().clearContent();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void fireboxAndOvenFeedAshFromUnscaledModuleBurnTime(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(11, 3, 11));
            for (var block : new net.minecraft.world.level.block.Block[] {
                    ModBlocks.HEATER_FIREBOX.get(), ModBlocks.HEATER_OVEN.get()}) {
                level.setBlock(pos.below(), ModBlocks.MACHINE_ASHPIT.get().defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var heater = (com.hbm.ntm.blockentity.FireboxHeaterBlockEntity) level.getBlockEntity(pos);
                var ashpit = (AshpitBlockEntity) level.getBlockEntity(pos.below());
                heater.getItems().setStackInSlot(0, new ItemStack(Items.COAL));
                com.hbm.ntm.blockentity.FireboxHeaterBlockEntity.serverTick(level, pos, heater.getBlockState(), heater);
                equal(2000, ashpit.saveWithoutMetadata().getInt("ashLevelCoal"), "1600 coal ticks times module 1.25");
                AshpitBlockEntity.serverTick(level, pos.below(), ashpit.getBlockState(), ashpit);
                check(ashpit.getItems().getStackInSlot(0).is(ash("coal", 1).getItem()),
                        "both heaters produce one coal ash regardless of oven timeMult 0.125");
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void storedPollutionDiffusesWhileNewPollutionIsDisabled(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            var data = new PollutionSavedData();
            var cell = new PollutionGridPos(-1000, -1000);
            data.set(cell, PollutionType.SOOT, 100);
            data.set(cell, PollutionType.POISON, 20);
            data.set(cell, PollutionType.HEAVYMETAL, 20);
            data.set(cell, PollutionType.FALLOUT, 20);
            level.getDataStorage().set(PollutionSavedData.DATA_NAME, data);
            RadiationConfig.ENABLE_POLLUTION.set(false);
            for (int i = 0; i < 60; i++) PollutionManager.tick(level);
            close(79.2F, data.get(cell, PollutionType.SOOT), "stored soot still diffuses/decays");
            close(18, data.get(cell, PollutionType.POISON), "stored poison still diffuses");
            close(19.99F, data.get(cell, PollutionType.HEAVYMETAL), "heavy metal decays in place");
            close(20, data.get(cell, PollutionType.FALLOUT), "fallout remains unchanged");
            close(5, data.get(new PollutionGridPos(-999, -1000), PollutionType.SOOT), "four-neighbor spread");
            close(0, PollutionManager.getPollution(level, cell, PollutionType.SOOT), "disabled API reads zero");
            RadiationConfig.ENABLE_POLLUTION.set(true);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void pollutionEquipmentTablesLoadAndBabyGearIsSkipped(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(9, 2, 9));
            for (String name : new String[] {"common_head", "common_chest", "common_legs", "common_feet",
                    "common_mainhand", "ranged_head", "ranged_chest", "ranged_feet", "full_hazmat",
                    "skeleton_gun", "gun_selection", "guns_0", "guns_1", "guns_2", "guns_3", "guns_4"}) {
                var id = new ResourceLocation(HbmNtm.MOD_ID, "pollution/equipment/" + name);
                check(HbmItemPoolRegistry.hasTable(level, id), "loaded gameplay loot table " + name);
                var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,
                        net.minecraft.world.phys.Vec3.atCenterOf(pos)).create(LootContextParamSets.COMMAND);
                HbmItemPoolRegistry.rollTable(level, id, params);
            }
            Zombie baby = EntityType.ZOMBIE.create(level);
            baby.setBaby(true);
            baby.moveTo(pos.getX(), pos.getY(), pos.getZ());
            baby.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT));
            for (int i = 0; i < 2000; i++) PollutionManager.decorateMob(baby);
            check(baby.getItemBySlot(EquipmentSlot.HEAD).is(Items.CARROT), "baby never enters old equipment branch");
            baby.discard();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void artilleryGasPollutionOnlyChangesSourceNamedTypes(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(12, 3, 12));
            var shells = new com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.ArtyShell[] {
                    com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_ARTY_CHLORINE,
                    com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_ARTY_PHOSGENE,
                    com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_ARTY_MUSTARD_GAS};
            int[] heavy = {5, 10, 15};
            int[] poison = {0, 15, 30};
            for (int i = 0; i < shells.length; i++) {
                for (boolean executor : new boolean[] {false, true}) {
                    PollutionManager.setPollution(level, pos, PollutionType.SOOT, 12000);
                    PollutionManager.setPollution(level, pos, PollutionType.FALLOUT, -17);
                    PollutionManager.setPollution(level, pos, PollutionType.HEAVYMETAL, 0);
                    PollutionManager.setPollution(level, pos, PollutionType.POISON, 0);
                    if (executor) {
                        // Exercise the production gas-effect branch independently of the
                        // separately audited explosion, so neighboring test fixtures remain intact.
                        var gas = shells[i].impactProfile().effects(
                                com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.GasMistEffect.class).get(0);
                        var profile = new com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.ImpactProfile(
                                com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.ImpactKind.GAS, java.util.List.of(gas));
                        com.hbm.ntm.artillery.LegacyArtilleryImpactExecutor.applyImpact(level,
                                net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.world.phys.Vec3.ZERO, null, profile);
                    } else {
                        check(com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.applyArtyImpactPollution(level, pos, shells[i]),
                                "catalog pollution helper applies named channels");
                    }
                    close(heavy[i], PollutionManager.getPollution(level, pos, PollutionType.HEAVYMETAL), "gas heavy metal");
                    close(poison[i], PollutionManager.getPollution(level, pos, PollutionType.POISON), "gas poison");
                    close(12000, PollutionManager.getPollution(level, pos, PollutionType.SOOT), "unrelated raw soot untouched");
                    close(-17, PollutionManager.getPollution(level, pos, PollutionType.FALLOUT), "unrelated raw fallout untouched");
                }
            }
            for (var mist : level.getEntitiesOfClass(com.hbm.entity.effect.EntityMist.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(40))) mist.discard();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionAudit")
    public static void nonFinitePollutionPreservesLegacyPositiveThresholdGates(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(13, 3, 13));
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,
                    net.minecraft.world.phys.Vec3.atCenterOf(pos)).create(LootContextParamSets.COMMAND);
            var suit = HbmItemPoolRegistry.rollTable(level,
                    new ResourceLocation(HbmNtm.MOD_ID, "pollution/equipment/hazmat_set"), params);
            equal(4, suit.size(), "one successful outer hazmat roll yields all four armor pieces");
            equal(4, suit.stream().map(net.minecraft.world.entity.Mob::getEquipmentSlotForItem).distinct().count(),
                    "set covers four distinct equipment slots");
            PollutionManager.setPollution(level, pos, PollutionType.SOOT, Float.NaN);
            PollutionManager.setPollution(level, pos, PollutionType.POISON, Float.NaN);
            PollutionManager.setPollution(level, pos, PollutionType.HEAVYMETAL, 0);
            Zombie zombie = EntityType.ZOMBIE.create(level);
            zombie.setBaby(true); // Equipment is unrelated to this source threshold test.
            zombie.moveTo(pos.getX(), pos.getY(), pos.getZ());
            float originalHealth = zombie.getMaxHealth();
            PollutionManager.decorateMob(zombie);
            close(originalHealth, zombie.getMaxHealth(), "NaN does not satisfy legacy soot > threshold");
            var pig = EntityType.PIG.create(level);
            pig.moveTo(pos.getX(), pos.getY(), pos.getZ());
            pig.tickCount = 60;
            PollutionManager.applyEntityPollutionEffects(pig);
            check(!pig.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)
                    && !pig.hasEffect(net.minecraft.world.effect.MobEffects.POISON),
                    "NaN does not satisfy legacy poison > 10");
            zombie.discard();
            pig.discard();
        });
    }


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void poisonWorldEffectsUseLegacyMaterialsThresholdAndNoDrops(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            var blocks = new net.minecraft.world.level.block.Block[] {
                    net.minecraft.world.level.block.Blocks.GRASS_BLOCK, net.minecraft.world.level.block.Blocks.DIRT,
                    net.minecraft.world.level.block.Blocks.DANDELION, net.minecraft.world.level.block.Blocks.WHEAT,
                    net.minecraft.world.level.block.Blocks.OAK_LEAVES, ModBlocks.MUSH_BLOCK.get(),
                    ModBlocks.MUSH_BLOCK_STEM.get(), ModBlocks.LEAVES_LAYER.get(), ModBlocks.MUSH.get(),
                    ModBlocks.WASTE_LEAVES.get(), ModBlocks.FLOODLIGHT_BEAM.get(), ModBlocks.SPOTLIGHT_BEAM.get(),
                    net.minecraft.world.level.block.Blocks.CACTUS, net.minecraft.world.level.block.Blocks.VINE,
                    net.minecraft.world.level.block.Blocks.STONE};
            BlockPos base = helper.absolutePos(new BlockPos(512, 124, 512));
            var cell = PollutionGridPos.ofBlock(base);
            for (var block : blocks) {
                var state = block.defaultBlockState();
                int verticalRoll = state.getLightBlock(level, base) != 0 ? 2 : 1;
                long seed = 0;
                java.util.Random reference;
                int x, z, roll;
                do {
                    reference = new java.util.Random(seed++);
                    x = (cell.x() << 6) + reference.nextInt(64);
                    z = (cell.z() << 6) + reference.nextInt(64);
                    roll = reference.nextInt(3);
                } while (roll != verticalRoll);
                BlockPos target = new BlockPos(x, base.getY(), z);
                level.setChunkForced(x >> 4, z >> 4, true);
                try {
                    // Forced terrain outside the packed template can rise above
                    // this fixture. Keep the real height scan on its controlled column.
                    for (int y = target.getY() + 1; y < level.getMaxBuildHeight(); y++) {
                        level.removeBlock(new BlockPos(x, y, z), false);
                    }
                    level.setBlock(target.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(target, state, 2);
                    equal(target.getY(), com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(level, x, z)
                            - roll + 1, "independent first sample hits " + block + " at " + target);
                    PollutionManager.setPollution(level, target, PollutionType.POISON, 14.999F);
                    level.random.setSeed(seed - 1);
                    invokeWorldDestruction(level);
                    check(level.getBlockState(target).is(block), "below 15 does not damage " + block);
                    PollutionManager.setPollution(level, target, PollutionType.POISON, 15);
                    level.random.setSeed(seed - 1);
                    invokeWorldDestruction(level);
                    if (block == net.minecraft.world.level.block.Blocks.GRASS_BLOCK
                            || block == net.minecraft.world.level.block.Blocks.DIRT) {
                        check(level.getBlockState(target).is(net.minecraft.world.level.block.Blocks.COARSE_DIRT),
                                "old dirt metadata 1 replacement");
                    } else if (block == net.minecraft.world.level.block.Blocks.STONE
                            || block == net.minecraft.world.level.block.Blocks.CACTUS
                            || block == net.minecraft.world.level.block.Blocks.VINE
                            || block == ModBlocks.FLOODLIGHT_BEAM.get() || block == ModBlocks.SPOTLIGHT_BEAM.get()) {
                        check(level.getBlockState(target).is(block), "source non-plants/leaves unchanged: " + block);
                    } else {
                        check(level.isEmptyBlock(target), "source plants/leaves removed: " + block);
                    }
                    check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(target).inflate(2)).isEmpty(), "pollution creates no item drops");
                } finally {
                    PollutionManager.clearPollutionData(level, target);
                    level.removeBlock(target, false);
                    level.removeBlock(target.below(), false);
                    level.setChunkForced(x >> 4, z >> 4, false);
                }
            }
        });
    }

    private static void invokeWorldDestruction(ServerLevel level) {
        try {
            Method destruction = PollutionManager.class.getDeclaredMethod("handleWorldDestruction", ServerLevel.class);
            destruction.setAccessible(true);
            destruction.invoke(null, level);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void poisonAndHeavyMetalEffectsKeepExactThresholdsAndCadence(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(14, 3, 14));
            var pig = EntityType.PIG.create(level);
            pig.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            boolean oldPoison = RadiationConfig.ENABLE_POLLUTION_POISON.get();
            boolean oldLead = RadiationConfig.ENABLE_POLLUTION_LEAD_POISONING.get();
            try {
                RadiationConfig.ENABLE_POLLUTION_POISON.set(true);
                RadiationConfig.ENABLE_POLLUTION_LEAD_POISONING.set(true);
                float[] values = {10, 10.001F, 24.999F, 25, 49.999F, 50, 75};
                for (float value : values) {
                    pig.removeAllEffects();
                    PollutionManager.setPollution(level, pos, PollutionType.POISON, value);
                    PollutionManager.setPollution(level, pos, PollutionType.HEAVYMETAL, value);
                    pig.tickCount = 59;
                    PollutionManager.applyEntityPollutionEffects(pig);
                    check(pig.getActiveEffects().isEmpty(), "no standing effects before the 60th tick");
                    pig.tickCount = 60;
                    PollutionManager.applyEntityPollutionEffects(pig);
                    if (value > 10) {
                        var effect = value < 50 ? net.minecraft.world.effect.MobEffects.POISON
                                : net.minecraft.world.effect.MobEffects.WITHER;
                        var instance = pig.getEffect(effect);
                        check(instance != null, "standing poison effect " + value);
                        equal(value < 25 ? 0 : value < 50 ? 1 : 2, instance.getAmplifier(), "poison amplifier");
                        equal(100, instance.getDuration(), "poison lasts 100 ticks");
                    } else check(pig.getActiveEffects().isEmpty(), "10 itself is not poisoned");
                    var lead = pig.getEffect(com.hbm.ntm.registry.ModEffects.LEAD.get());
                    check((lead != null) == (value > 25), "standing lead is strictly >25");
                    if (lead != null) {
                        equal(value < 50 ? 0 : 2, lead.getAmplifier(), "standing lead amplifier");
                        equal(100, lead.getDuration(), "lead lasts 100 ticks");
                    }
                }
                pig.removeAllEffects();
                RadiationConfig.ENABLE_POLLUTION_POISON.set(false);
                RadiationConfig.ENABLE_POLLUTION_LEAD_POISONING.set(false);
                check(!RadiationConfig.pollutionPoisonEnabled() && !RadiationConfig.pollutionLeadPoisoningEnabled(),
                        "independent switches changed before dispatch");
                PollutionManager.applyEntityPollutionEffects(pig);
                check(pig.getActiveEffects().isEmpty(), "independent effect switches respected");
            } finally {
                RadiationConfig.ENABLE_POLLUTION_POISON.set(oldPoison);
                RadiationConfig.ENABLE_POLLUTION_LEAD_POISONING.set(oldLead);
                pig.discard();
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void pollutionProtectionUsesHeadAndSeparatesDustFromGas(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
            var oldPosition = player.position();
            boolean creative = player.getAbilities().instabuild;
            var oldHead = player.getItemBySlot(EquipmentSlot.HEAD).copy();
            var oldChest = player.getItemBySlot(EquipmentSlot.CHEST).copy();
            boolean oldBlockLead = RadiationConfig.ENABLE_POLLUTION_LEAD_FROM_BLOCKS.get();
            BlockPos pos = helper.absolutePos(new BlockPos(15, 3, 15));
            try {
                player.getAbilities().instabuild = false;
                player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                RadiationConfig.ENABLE_POLLUTION_LEAD_FROM_BLOCKS.set(true);
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 80);
                PollutionManager.setPollution(level, pos, PollutionType.HEAVYMETAL, 50);
                close(80, (float) PollutionManager.getSootLungLoad(player), "unprotected player inhales soot");
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MASK_RAG.get()));
                close(0, (float) PollutionManager.getSootLungLoad(player), "rag stops coarse soot");
                check(!com.hbm.ntm.radiation.ArmorUtil.hasPollutionLeadProtection(player), "rag does not stop fine lead dust");
                check(!com.hbm.ntm.radiation.ArmorUtil.hasPollutionPoisonProtection(player), "rag does not stop blistering gas");
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.SCHRABIDIUM_HELMET.get()));
                close(80, (float) PollutionManager.getSootLungLoad(player), "helmet in wrong slot does not filter air");
                player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.SCHRABIDIUM_HELMET.get()));
                check(com.hbm.ntm.radiation.ArmorUtil.hasPollutionLeadProtection(player), "source helmet fine dust");
                check(com.hbm.ntm.radiation.ArmorUtil.hasPollutionPoisonProtection(player), "source helmet blistering gas");
                check(!PollutionManager.applyLeadFromBlockBreak(player, level, pos), "helmet prevents block-break lead");
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                float[] metals = {4.999F, 5, 9.999F, 10, 24.999F, 25};
                for (float value : metals) {
                    player.removeEffect(com.hbm.ntm.registry.ModEffects.LEAD.get());
                    PollutionManager.setPollution(level, pos, PollutionType.HEAVYMETAL, value);
                    boolean applied = PollutionManager.applyLeadFromBlockBreak(player, level, pos);
                    check(applied == (value >= 5), "block-break lead boundary differs from standing exposure");
                    if (applied) {
                        var effect = player.getEffect(com.hbm.ntm.registry.ModEffects.LEAD.get());
                        equal(value < 10 ? 0 : value < 25 ? 1 : 2, effect.getAmplifier(), "block-break lead amplifier");
                        equal(100, effect.getDuration(), "block-break lead duration");
                    }
                }
                var pig = EntityType.PIG.create(level);
                pig.moveTo(pos.getX(), pos.getY(), pos.getZ());
                close(0, (float) PollutionManager.getSootLungLoad(pig), "source soot cough affects players only");
                pig.discard();
            } finally {
                player.removeEffect(com.hbm.ntm.registry.ModEffects.LEAD.get());
                player.setItemSlot(EquipmentSlot.HEAD, oldHead);
                player.setItemSlot(EquipmentSlot.CHEST, oldChest);
                player.getAbilities().instabuild = creative;
                player.setPos(oldPosition);
                RadiationConfig.ENABLE_POLLUTION_LEAD_FROM_BLOCKS.set(oldBlockLead);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void sootBuffsEnemiesOnceAndDrivesGlyphidTargeting(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(16, 3, 16));
            boolean gear = RadiationConfig.ENABLE_MOB_GEAR.get();
            double threshold = RadiationConfig.POLLUTION_BUFF_MOB_THRESHOLD.get();
            double targeting = RadiationConfig.GLYPHID_TARGETING_THRESHOLD.get();
            boolean extended = RadiationConfig.RAMPANT_EXTENDED_TARGETING.get();
            var zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(pos.getX(), pos.getY(), pos.getZ());
            var health = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            var damage = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            try {
                RadiationConfig.ENABLE_MOB_GEAR.set(false);
                RadiationConfig.POLLUTION_BUFF_MOB_THRESHOLD.set(15.0D);
                RadiationConfig.GLYPHID_TARGETING_THRESHOLD.set(1.0D);
                RadiationConfig.RAMPANT_EXTENDED_TARGETING.set(false);
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 15);
                double oldHealth = health.getValue(), oldDamage = damage.getValue();
                PollutionManager.decorateMob(zombie);
                close((float) oldHealth, (float) health.getValue(), "soot exactly 15 does not buff");
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 15.001F);
                zombie.setHealth(1);
                PollutionManager.decorateMob(zombie);
                close((float) oldHealth * 2, (float) health.getValue(), "source +100% base max health");
                close((float) oldDamage * 2.5F, (float) damage.getValue(), "source +150% base damage");
                close(zombie.getMaxHealth(), zombie.getHealth(), "buff heals to max");
                PollutionManager.decorateMob(zombie);
                close((float) oldHealth * 2, (float) health.getValue(), "source UUID prevents stacking");
                var glyphid = com.hbm.ntm.registry.ModEntityTypes.GLYPHID.get().create(level);
                glyphid.moveTo(pos.getX(), pos.getY(), pos.getZ());
                float glyphidHealth = glyphid.getMaxHealth();
                PollutionManager.decorateMob(glyphid);
                close(glyphidHealth, glyphid.getMaxHealth(), "glyphids excluded from ordinary soot buff");
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 0.999F);
                check(!PollutionManager.shouldGlyphidUseExtendedTargeting(level, pos), "below targeting threshold");
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 1);
                check(PollutionManager.shouldGlyphidUseExtendedTargeting(level, pos), "inclusive glyphid threshold");
                RadiationConfig.RAMPANT_EXTENDED_TARGETING.set(true);
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 0);
                check(PollutionManager.shouldGlyphidUseExtendedTargeting(level, pos), "explicit rampant targeting override");
                glyphid.discard();
            } finally {
                RadiationConfig.ENABLE_MOB_GEAR.set(gear);
                RadiationConfig.POLLUTION_BUFF_MOB_THRESHOLD.set(threshold);
                RadiationConfig.GLYPHID_TARGETING_THRESHOLD.set(targeting);
                RadiationConfig.RAMPANT_EXTENDED_TARGETING.set(extended);
                zombie.discard();
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void lungDiseaseCoughUsesSootThresholdAndHeadProtection(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
            BlockPos pos = helper.absolutePos(new BlockPos(17, 3, 17));
            var position = player.position();
            var head = player.getItemBySlot(EquipmentSlot.HEAD).copy();
            boolean creative = player.getAbilities().instabuild;
            int blackLung = com.hbm.ntm.player.HbmLivingProperties.getBlackLung(player);
            int asbestos = com.hbm.ntm.player.HbmLivingProperties.getAsbestos(player);
            int originalId = player.getId();
            int[] coughs = {0};
            java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = event -> {
                if (event.getSound().value().getLocation().getPath().equals("player.cough")) coughs[0]++;
            };
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
            try {
                player.getAbilities().instabuild = false;
                player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                com.hbm.ntm.player.HbmLivingProperties.setBlackLung(player, 0);
                com.hbm.ntm.player.HbmLivingProperties.setAsbestos(player, 0);
                // For soot=100 with no permanent disease the source frequency is 50.
                player.setId((int) Math.floorMod(level.getGameTime(), 50L));
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 30);
                invokeLungDisease(player);
                equal(0, coughs[0], "30 itself does not trigger soot cough");
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 100);
                invokeLungDisease(player);
                equal(1, coughs[0], "soot cough reaches real sound event at source phase");
                equal(0, com.hbm.ntm.player.HbmLivingProperties.getBlackLung(player), "ambient soot does not invent permanent black lung");
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MASK_RAG.get()));
                invokeLungDisease(player);
                equal(1, coughs[0], "coarse particle mask stops ambient soot cough");
            } finally {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
                player.setItemSlot(EquipmentSlot.HEAD, head);
                player.setPos(position);
                player.getAbilities().instabuild = creative;
                com.hbm.ntm.player.HbmLivingProperties.setBlackLung(player, blackLung);
                com.hbm.ntm.player.HbmLivingProperties.setAsbestos(player, asbestos);
                player.setId(originalId);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void lungDiseaseAudioKeepsThresholdsAndEstablishedDiseaseBehindMasks(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            var player = new net.minecraftforge.common.util.FakePlayer(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LungAudio"));
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.tickCount = 201;
            player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(19, 3, 19))));
            PollutionManager.setPollution(level, player.blockPosition(), PollutionType.SOOT, 0);
            var sounds = new java.util.ArrayList<net.minecraftforge.event.PlayLevelSoundEvent.AtPosition>();
            java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent.AtPosition> listener = event -> {
                if (event.getLevel() == level && event.getSound().value().getLocation().getPath().equals("player.cough")) {
                    sounds.add(event);
                }
            };
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
            try {
                int coalQuarter = com.hbm.ntm.player.HbmLivingProperties.MAX_BLACK_LUNG / 4;
                int asbestosQuarter = com.hbm.ntm.player.HbmLivingProperties.MAX_ASBESTOS / 4;
                player.setId((int) Math.floorMod(level.getGameTime(), 762L));
                com.hbm.ntm.player.HbmLivingProperties.setBlackLung(player, coalQuarter + 1);
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(0, sounds.size(), "coal decay to exactly 25 percent stays quiet");
                com.hbm.ntm.player.HbmLivingProperties.setBlackLung(player, coalQuarter + 2);
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(1, sounds.size(), "coal above 25 percent emits through the real living event");
                com.hbm.ntm.player.HbmLivingProperties.setBlackLung(player, 0);
                com.hbm.ntm.player.HbmLivingProperties.setAsbestos(player, asbestosQuarter);
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(1, sounds.size(), "asbestos exactly 25 percent stays quiet");
                com.hbm.ntm.player.HbmLivingProperties.setAsbestos(player, asbestosQuarter + 1);
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(2, sounds.size(), "asbestos above 25 percent emits through the real living event");
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.MASK_RAG.get()));
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(3, sounds.size(), "wearing a mask does not silence established asbestos disease");
                com.hbm.ntm.player.HbmLivingProperties.setAsbestos(player, 0);
                com.hbm.ntm.player.HbmLivingProperties.setBlackLung(player, coalQuarter * 2);
                player.setId((int) Math.floorMod(level.getGameTime(), 525L));
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(4, sounds.size(), "wearing a mask does not silence established coal disease");
                for (var sound : sounds) {
                    check(sound.getSound().value() == com.hbm.ntm.registry.ModSounds.PLAYER_COUGH.get(), "registered cough event");
                    check(sound.getSource() == net.minecraft.sounds.SoundSource.PLAYERS, "legacy player mixer category");
                    check(sound.getNewVolume() == 1.0F && sound.getNewPitch() == 1.0F, "source cough volume and pitch");
                    check(sound.getPosition().equals(player.position()), "cough originates at exact entity position");
                }
                player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(player));
                equal(4, sounds.size(), "creative mode does not cough");
                equal(0, com.hbm.ntm.player.HbmLivingProperties.getBlackLung(player), "creative clears coal disease");
                equal(0, com.hbm.ntm.player.HbmLivingProperties.getAsbestos(player), "creative clears asbestos disease");
            } finally {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
            }
        });
    }

    private static void invokeLungDisease(net.minecraft.world.entity.LivingEntity entity) {
        try {
            Method lung = com.hbm.ntm.event.CommonForgeEvents.class.getDeclaredMethod("handleLungDisease",
                    net.minecraft.world.entity.LivingEntity.class);
            lung.setAccessible(true);
            lung.invoke(null, entity);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEnvironment")
    public static void rampantScoutRollKeepsLegacyOrderBeforeSootThreshold(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(1024, 250, 1024));
            boolean natural = RadiationConfig.RAMPANT_NATURAL_SCOUT_SPAWN.get();
            int chance = RadiationConfig.RAMPANT_SCOUT_SPAWN_CHANCE.get();
            double threshold = RadiationConfig.RAMPANT_SCOUT_SPAWN_THRESHOLD.get();
            level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
            try {
                RadiationConfig.RAMPANT_NATURAL_SCOUT_SPAWN.set(true);
                RadiationConfig.RAMPANT_SCOUT_SPAWN_CHANCE.set(7);
                RadiationConfig.RAMPANT_SCOUT_SPAWN_THRESHOLD.set(13.0D);
                check(level.canSeeSky(pos), "natural-spawn sky gate fixture");
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 0);
                long seed = 1234;
                var reference = new java.util.Random(seed);
                reference.nextInt(7); // Old natural-spawn roll happens even below the soot threshold.
                int expectedNext = reference.nextInt(100000);
                level.random.setSeed(seed);
                check(!PollutionManager.canTryRampantScoutSpawn(level, pos), "low soot blocks actual spawn");
                equal(expectedNext, level.random.nextInt(100000), "low soot must not skip the source random roll");
                RadiationConfig.RAMPANT_SCOUT_SPAWN_CHANCE.set(1);
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 13);
                check(PollutionManager.canTryRampantScoutSpawn(level, pos), "natural scout threshold is inclusive");
                RadiationConfig.ENABLE_POLLUTION.set(false);
                RadiationConfig.RAMPANT_SCOUT_SPAWN_THRESHOLD.set(0.0D);
                check(PollutionManager.canTryRampantScoutSpawn(level, pos), "source zero threshold still works with disabled reads");
            } finally {
                RadiationConfig.ENABLE_POLLUTION.set(true);
                RadiationConfig.RAMPANT_NATURAL_SCOUT_SPAWN.set(natural);
                RadiationConfig.RAMPANT_SCOUT_SPAWN_CHANCE.set(chance);
                RadiationConfig.RAMPANT_SCOUT_SPAWN_THRESHOLD.set(threshold);
                level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            }
        });
    }

    private static ItemStack ash(String type, int count) {
        return new ItemStack(ModItems.legacyItem("powder_ash_" + type).get(), count);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionDespawnBuff")
    public static void nativeDespawnChecksRetainLegacyIdleGateAndSootHealing(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            check(level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL, "native despawn fixture is not peaceful");
            RadiationConfig.ENABLE_MOB_GEAR.set(false);
            RadiationConfig.POLLUTION_BUFF_MOB_THRESHOLD.set(15.0D);
            int cases = 0, controls = 0;
            for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                BlockPos anchor = helper.absolutePos(new BlockPos(4, 3, 4));
                BlockPos pos = new BlockPos(anchor.getX(), y, anchor.getZ());
                PollutionManager.setPollution(level, pos, PollutionType.SOOT, 16);
                Zombie zombie = EntityType.ZOMBIE.create(level);
                zombie.moveTo(pos.getX(), pos.getY(), pos.getZ());
                var health = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                var damage = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                float baseHealth = zombie.getMaxHealth(), baseDamage = (float) damage.getValue();
                try {
                    for (int idle = 0; idle < 128; idle++) {
                        zombie.setNoActionTime(idle);
                        zombie.tickCount = idle + 7; // Deliberately differs from the source idle counter.
                        zombie.setHealth(1);
                        zombie.checkDespawn();
                        boolean gate = (idle & 31) == 31;
                        check(!zombie.isRemoved(), "native fixture remains available at idle=" + idle);
                        close(gate ? baseHealth * 2 : 1, zombie.getHealth(), "source idle gate controls heal at " + idle);
                        close(baseHealth * (idle >= 31 ? 2 : 1), zombie.getMaxHealth(), "UUID health modifier never stacks");
                        close(baseDamage * (idle >= 31 ? 2.5F : 1), (float) damage.getValue(), "UUID damage modifier never stacks");
                        equal(idle >= 31 ? 1 : 0, health.getModifiers().size(), "one health modifier only");
                        equal(idle >= 31 ? 1 : 0, damage.getModifiers().size(), "one damage modifier only");
                        cases++;
                    }
                    for (float soot : new float[] {0, 15, Float.NaN}) {
                        PollutionManager.setPollution(level, pos, PollutionType.SOOT, soot);
                        zombie.setNoActionTime(31); zombie.setHealth(1); zombie.checkDespawn();
                        close(1, zombie.getHealth(), "below/exact/NaN soot does not heal");
                        close(baseHealth * 2, zombie.getMaxHealth(), "source does not remove an existing permanent buff");
                        controls++;
                    }
                    PollutionManager.setPollution(level, pos, PollutionType.SOOT, 16);
                    RadiationConfig.ENABLE_POLLUTION.set(false);
                    zombie.setNoActionTime(31); zombie.setHealth(1); zombie.checkDespawn();
                    close(1, zombie.getHealth(), "disabled pollution skips repeated heal"); controls++;
                    RadiationConfig.ENABLE_POLLUTION.set(true);
                } finally { zombie.discard(); }
                for (boolean persistent : new boolean[] {false, true}) {
                    Zombie control = EntityType.ZOMBIE.create(level);
                    try {
                        control.moveTo(pos.getX(), pos.getY(), pos.getZ());
                        control.setBaby(true);
                        if (persistent) control.setPersistenceRequired();
                        float max = control.getMaxHealth(); control.setHealth(1); control.setNoActionTime(31);
                        control.checkDespawn();
                        close(persistent ? 1 : max * 2, control.getHealth(), "native persistence skips event; babies may receive soot buff");
                        close(persistent ? max : max * 2, control.getMaxHealth(), "persistence preserves native no-decoration branch");
                        if (persistent) equal(0, control.getNoActionTime(), "native persistence resets idle counter");
                        controls++;
                    } finally { control.discard(); }
                }
                for (var type : new EntityType<?>[] {EntityType.PIG, com.hbm.ntm.registry.ModEntityTypes.GLYPHID.get()}) {
                    var entity = (net.minecraft.world.entity.Mob) type.create(level);
                    try {
                        entity.moveTo(pos.getX(), pos.getY(), pos.getZ());
                        float max = entity.getMaxHealth(); entity.setHealth(1); entity.setNoActionTime(31);
                        net.minecraftforge.event.ForgeEventFactory.canEntityDespawn(entity, level);
                        close(1, entity.getHealth(), "source passive/glyphid exclusion does not heal");
                        close(max, entity.getMaxHealth(), "source passive/glyphid exclusion does not buff"); controls++;
                    } finally { entity.discard(); }
                }
            }
            HbmNtm.LOGGER.info("POLLUTION_NATIVE_DESPAWN_BUFF_IDLE_CASES={} SOURCE_CONTROLS={}", cases, controls);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionDespawnGear")
    public static void nativeDespawnEquipmentUsesIdleGateCurrentTablesAndWorldRandom(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            RadiationConfig.ENABLE_POLLUTION.set(false); // Gear is a separate source configuration branch.
            RadiationConfig.ENABLE_MOB_GEAR.set(true);
            var manager = level.getServer().getLootData();
            try {
                var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                        .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                        .findFirst().orElseThrow();
                field.setAccessible(true);
                @SuppressWarnings("unchecked") var previous = (Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) field.get(manager);
                var headId = new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                        new ResourceLocation(HbmNtm.MOD_ID, "pollution/equipment/common_head"));
                var changed = new java.util.HashMap<>(previous);
                for (String name : new String[] {"full_hazmat", "common_head", "common_chest", "common_legs", "common_feet", "common_mainhand"}) {
                    changed.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                            new ResourceLocation(HbmNtm.MOD_ID, "pollution/equipment/" + name)), net.minecraft.world.level.storage.loot.LootTable.EMPTY);
                }
                int cases = 0, controls = 0, sourceDraws = 0;
                try (var observed = WorldRandomObservation.install(level)) {
                    for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                        BlockPos anchor = helper.absolutePos(new BlockPos(5, 3, 5));
                        Zombie zombie = EntityType.ZOMBIE.create(level);
                        zombie.moveTo(anchor.getX(), y, anchor.getZ());
                        try {
                            for (int idle = 0; idle < 96; idle++) {
                                int mode = idle / 32;
                                var item = mode == 0 ? Items.DIAMOND_HELMET : Items.GOLDEN_HELMET;
                                var table = mode == 2 ? net.minecraft.world.level.storage.loot.LootTable.EMPTY
                                        : net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                                                net.minecraft.world.level.storage.loot.LootPool.lootPool()
                                                        .setRolls(net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(1, 3))
                                                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(item))).build();
                                changed.put(headId, table); field.set(manager, Map.copyOf(changed));
                                zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT));
                                zombie.setNoActionTime(idle); zombie.tickCount = idle + 7;
                                observed.arm("despawn head table mode=" + mode + " idle=" + idle);
                                zombie.checkDespawn();
                                observed.disarm();
                                var ownCalls = observed.calls().stream().filter(c -> c.thread().equals(Thread.currentThread().getName())).toList();
                                boolean selected = (idle & 31) == 31 && mode != 2;
                                var stack = zombie.getItemBySlot(EquipmentSlot.HEAD);
                                check(stack.is(selected ? item : Items.CARROT), "native despawn gear must follow source idle gate/live table at " + idle);
                                check(!selected || stack.getCount() >= 1 && stack.getCount() <= 3, "current uniform table result is retained");
                                equal(0, ownCalls.size(), "equipment slot tables use the source independent stream, including eligible idle checks");
                                check(ownCalls.isEmpty(), "current slot table never advances the world stream");
                                if (observed.totalCalls() != ownCalls.size()) observed.report("separate worker draws remain an open defect, not this server invocation");
                                sourceDraws += ownCalls.size(); cases++;
                            }
                            changed.put(headId, net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                                    net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                            net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND_HELMET))).build());
                            field.set(manager, Map.copyOf(changed));
                            for (int control = 0; control < 3; control++) {
                                zombie.setBaby(control == 0);
                                RadiationConfig.ENABLE_MOB_GEAR.set(control != 1);
                                if (control == 2) zombie.setPersistenceRequired();
                                zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT)); zombie.setNoActionTime(31);
                                zombie.checkDespawn();
                                check(zombie.getItemBySlot(EquipmentSlot.HEAD).is(Items.CARROT), "baby/config/native persistence skips gear"); controls++;
                            }
                        } finally { zombie.discard(); }
                        RadiationConfig.ENABLE_MOB_GEAR.set(true);
                        Zombie facadeMob = EntityType.ZOMBIE.create(level);
                        try {
                            facadeMob.moveTo(anchor.getX(), y, anchor.getZ());
                            for (Object facade : new Object[] {new com.hbm.main.ModEventHandler(), new com.hbm.handler.pollution.PollutionHandler()}) {
                                var method = facade.getClass().getMethod("decorateMob", net.minecraftforge.event.entity.living.MobSpawnEvent.AllowDespawn.class);
                                for (int idle : new int[] {30, 31}) {
                                    facadeMob.setNoActionTime(idle); facadeMob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT));
                                    var event = new net.minecraftforge.event.entity.living.MobSpawnEvent.AllowDespawn(facadeMob, level);
                                    method.invoke(facade, event);
                                    check(facadeMob.getItemBySlot(EquipmentSlot.HEAD).is(idle == 31 ? Items.DIAMOND_HELMET : Items.CARROT), "passive source facade uses the same idle gate");
                                    check(event.getResult() == net.minecraftforge.eventbus.api.Event.Result.DEFAULT, "decoration never changes native despawn result"); controls++;
                                }
                            }
                        } finally { facadeMob.discard(); }
                    }
                } finally { field.set(manager, previous); }
                HbmNtm.LOGGER.info("POLLUTION_NATIVE_DESPAWN_GEAR_IDLE_CASES={} SOURCE_CONTROLS={} WORLD_DRAWS={}", cases, controls, sourceDraws);
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionSpawnPositionOrigin")
    public static void nativeSpawnPositionRestoresOnlySourceNaturalDecorationStages(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel();
            check(!com.hbm.ntm.world.saveddata.TomImpactSavedData.forLevel(level).impact(), "spawn-origin fixture is outside Tom impact");
            int cases = 0, stages = 0, facades = 0;
            try (var scope = new SpawnOriginParityScope(level)) {
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (var entityType : java.util.List.of(EntityType.ZOMBIE, EntityType.SKELETON)) {
                        for (var reason : net.minecraft.world.entity.MobSpawnType.values()) {
                            var mob = scope.mob(entityType, helper.absolutePos(new BlockPos(6, 3, 6)), y);
                            try {
                                scope.head(Items.DIAMOND_HELMET, true);
                                scope.begin(mob, "position " + reason);
                                net.minecraftforge.event.ForgeEventFactory.checkSpawnPosition(mob, level, reason);
                                boolean natural = reason == net.minecraft.world.entity.MobSpawnType.NATURAL;
                                var snap = scope.end(natural, natural ? Items.DIAMOND_HELMET : Items.CARROT, 0);
                                check(snap.event().getResult() == net.minecraftforge.eventbus.api.Event.Result.DEFAULT,
                                        "source decoration does not decide native spawn position result");
                                cases++;
                            } finally { mob.discard(); }
                        }
                        for (boolean emptySecondTable : new boolean[] {false, true}) {
                            var mob = scope.mob(entityType, helper.absolutePos(new BlockPos(6, 3, 6)), y);
                            try {
                                scope.head(Items.DIAMOND_HELMET, true);
                                scope.begin(mob, "natural first source stage");
                                net.minecraftforge.event.ForgeEventFactory.checkSpawnPosition(mob, level, net.minecraft.world.entity.MobSpawnType.NATURAL);
                                scope.end(true, Items.DIAMOND_HELMET, 0);
                                scope.head(emptySecondTable ? null : Items.GOLDEN_HELMET, true);
                                scope.begin(mob, "natural second source stage empty=" + emptySecondTable);
                                net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()),
                                        net.minecraft.world.entity.MobSpawnType.NATURAL, null, null);
                                scope.end(true, emptySecondTable ? Items.DIAMOND_HELMET : Items.GOLDEN_HELMET, 0);
                                check(mob.getSpawnType() == net.minecraft.world.entity.MobSpawnType.NATURAL, "native finalize continuation still runs");
                                close(1, (float) mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                                        .getModifier(SPAWN_SOOT_HEALTH).getAmount(), "source health UUID is unchanged across both stages");
                                stages++;
                            } finally { mob.discard(); }
                        }
                    }
                    scope.head(Items.DIAMOND_HELMET, true);
                    for (var reason : new net.minecraft.world.entity.MobSpawnType[] {
                            net.minecraft.world.entity.MobSpawnType.NATURAL, net.minecraft.world.entity.MobSpawnType.COMMAND}) {
                        var mob = scope.mob(EntityType.ZOMBIE, helper.absolutePos(new BlockPos(6, 3, 6)), y);
                        try {
                            scope.begin(mob, "capture original position event for passive facades");
                            net.minecraftforge.event.ForgeEventFactory.checkSpawnPosition(mob, level, reason);
                            var first = scope.end(reason == net.minecraft.world.entity.MobSpawnType.NATURAL,
                                    reason == net.minecraft.world.entity.MobSpawnType.NATURAL ? Items.DIAMOND_HELMET : Items.CARROT,
                                    0);
                            for (Object facade : new Object[] {new com.hbm.main.ModEventHandler(), new com.hbm.handler.pollution.PollutionHandler()}) {
                                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT));
                                scope.begin(mob, "passive position facade " + reason);
                                facade.getClass().getMethod("decorateMob", net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck.class)
                                        .invoke(facade, first.event());
                                scope.observe(first.event());
                                scope.end(reason == net.minecraft.world.entity.MobSpawnType.NATURAL,
                                        reason == net.minecraft.world.entity.MobSpawnType.NATURAL ? Items.DIAMOND_HELMET : Items.CARROT,
                                        0);
                                facades++;
                            }
                        } finally { mob.discard(); }
                    }
                }
                // Source gun AI is attached during both natural callbacks, without duplicating its goal.
                RadiationConfig.ENABLE_MOB_WEAPONS.set(true);
                scope.head(Items.DIAMOND_HELMET, true);
                scope.table("skeleton_gun", net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                        net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(ModItems.GUN_PEPPERBOX.get()))).build());
                var skeleton = scope.mob(EntityType.SKELETON, helper.absolutePos(new BlockPos(6, 3, 6)), level.getMinBuildHeight() + 4);
                try {
                    scope.begin(skeleton, "natural skeleton gun first stage");
                    net.minecraftforge.event.ForgeEventFactory.checkSpawnPosition(skeleton, level, net.minecraft.world.entity.MobSpawnType.NATURAL);
                    var first = scope.end(true, Items.DIAMOND_HELMET, 0);
                    check(first.mainHand().is(ModItems.GUN_PEPPERBOX.get()) && first.gunGoals() == 1, "first source stage equips gun and one NPC goal");
                    scope.begin(skeleton, "natural skeleton gun second stage");
                    net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(skeleton, level, level.getCurrentDifficultyAt(skeleton.blockPosition()),
                            net.minecraft.world.entity.MobSpawnType.NATURAL, null, null);
                    var second = scope.end(true, Items.DIAMOND_HELMET, 0);
                    check(second.mainHand().is(ModItems.GUN_PEPPERBOX.get()) && second.gunGoals() == 1, "second source stage does not duplicate NPC goal");
                    check(skeleton.getMainHandItem().is(Items.BOW), "native skeleton default equipment still follows the source callback");
                } finally { skeleton.discard(); }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_POSITION_ORIGIN_CASES={} NATURAL_TWO_STAGE_CASES={} PASSIVE_POSITION_CASES={} NPC_GUN_STAGES=2", cases, stages, facades);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionSpawnFinalizeOrigin")
    public static void nativeFinalizeSpawnLimitsDecorationWithoutSkippingVanillaInitialization(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int cases = 0, facades = 0;
            try (var scope = new SpawnOriginParityScope(level)) {
                scope.head(Items.DIAMOND_HELMET, true);
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (var entityType : java.util.List.of(EntityType.ZOMBIE, EntityType.SKELETON)) {
                        for (var reason : net.minecraft.world.entity.MobSpawnType.values()) {
                            var mob = scope.mob(entityType, helper.absolutePos(new BlockPos(7, 3, 7)), y);
                            try {
                                scope.begin(mob, "finalize " + reason);
                                net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null, null);
                                boolean natural = reason == net.minecraft.world.entity.MobSpawnType.NATURAL;
                                var snap = scope.end(natural, natural ? Items.DIAMOND_HELMET : Items.CARROT, 0);
                                check(mob.getSpawnType() == reason, "every native finalize reason continues into Mob initialization: " + reason);
                                cases++;
                                if ((reason == net.minecraft.world.entity.MobSpawnType.NATURAL || reason == net.minecraft.world.entity.MobSpawnType.COMMAND)
                                        && mob instanceof net.minecraft.world.entity.monster.AbstractSkeleton) {
                                    for (Object facade : new Object[] {new com.hbm.main.ModEventHandler(), new com.hbm.handler.pollution.PollutionHandler()}) {
                                        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT));
                                        scope.begin(mob, "passive finalize facade " + reason);
                                        facade.getClass().getMethod("decorateMob", net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn.class)
                                                .invoke(facade, snap.event());
                                        scope.observe(snap.event());
                                        scope.end(natural, natural ? Items.DIAMOND_HELMET : Items.CARROT, 0);
                                        facades++;
                                    }
                                }
                            } finally { mob.discard(); }
                        }
                    }
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_FINALIZE_ORIGIN_CASES={} NATIVE_CONTINUATIONS={} PASSIVE_FINALIZE_CASES={}", cases, cases, facades);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionSpawnWorkerOrigin")
    public static void nativeWorldgenWorkerInitializationDoesNotEnterUnsupportedPollutionDecoration(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int cases = 0;
            try (var scope = new SpawnOriginParityScope(level)) {
                scope.head(Items.DIAMOND_HELMET, true);
                var anchor = helper.absolutePos(new BlockPos(8, 3, 8));
                var center = new net.minecraft.world.level.ChunkPos(anchor);
                var chunks = new java.util.ArrayList<net.minecraft.world.level.chunk.ChunkAccess>();
                for (int z = center.z - 1; z <= center.z + 1; z++) for (int x = center.x - 1; x <= center.x + 1; x++) chunks.add(level.getChunk(x, z));
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (var reason : new net.minecraft.world.entity.MobSpawnType[] {
                            net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION, net.minecraft.world.entity.MobSpawnType.STRUCTURE,
                            net.minecraft.world.entity.MobSpawnType.SPAWNER}) {
                        var mob = scope.mob(EntityType.SKELETON, anchor, y);
                        var region = new net.minecraft.server.level.WorldGenRegion(level, chunks, net.minecraft.world.level.chunk.ChunkStatus.FULL, 0);
                        var difficulty = level.getCurrentDifficultyAt(mob.blockPosition());
                        try {
                            java.util.concurrent.CompletableFuture.runAsync(() -> {
                                scope.begin(mob, "worker native origin " + reason);
                                if (reason == net.minecraft.world.entity.MobSpawnType.SPAWNER) {
                                    var event = net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawnSpawner(mob, region, difficulty, null, null, null);
                                    check(event != null, "native spawner event was not cancelled");
                                } else {
                                    net.minecraftforge.event.ForgeEventFactory.onFinalizeSpawn(mob, region, difficulty, reason, null, null);
                                    check(mob.getSpawnType() == reason && mob.getMainHandItem().is(Items.BOW), "native worker still initializes skeleton equipment");
                                }
                                scope.end(false, Items.CARROT, 0);
                            }).get(10, java.util.concurrent.TimeUnit.SECONDS);
                            cases++;
                        } finally { mob.discard(); }
                    }
                }
            } catch (Exception e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_NATIVE_WORKER_ORIGIN_CASES={} WORLDGEN_CONTINUATIONS=4 SPAWNER_EVENTS=2", cases);
        });
    }

    private static final java.util.UUID SPAWN_SOOT_HEALTH = java.util.UUID.fromString("25462f6c-2cb2-4ca8-9b47-3a011cc61207");

    private record SpawnOriginObservation(net.minecraftforge.event.entity.living.MobSpawnEvent event, ItemStack head,
            ItemStack mainHand, long gunGoals, boolean sootBuff, int reads, java.util.List<WorldRandomObservation.Call> calls) { }

    /** Existing GameTest-only live-table/transparent-observer fixture; no production registry or runtime state. */
    private static final class SpawnOriginParityScope implements AutoCloseable {
        private final ServerLevel level;
        private final net.minecraft.world.level.storage.loot.LootDataManager manager;
        private final java.lang.reflect.Field lootField;
        private final Object previousTables;
        private final java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object> tables;
        private final SpawnPollutionReadWitness data = new SpawnPollutionReadWitness();
        private final WorldRandomObservation observed;
        private final java.util.function.Consumer<net.minecraftforge.event.entity.living.MobSpawnEvent> listener = this::observe;
        private volatile net.minecraft.world.entity.Mob target;
        private volatile SpawnOriginObservation observation;
        private volatile String label;

        private SpawnOriginParityScope(ServerLevel level) throws ReflectiveOperationException {
            this.level = level; this.manager = level.getServer().getLootData();
            RadiationConfig.ENABLE_POLLUTION.set(true);
            RadiationConfig.POLLUTION_BUFF_MOB_THRESHOLD.set(15.0D);
            RadiationConfig.ENABLE_MOB_GEAR.set(true);
            RadiationConfig.ENABLE_MOB_WEAPONS.set(false);
            lootField = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                    .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();
            lootField.setAccessible(true); previousTables = lootField.get(manager);
            @SuppressWarnings("unchecked") var previous = (Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) previousTables;
            tables = new java.util.HashMap<>(previous);
            for (String name : new String[] {"full_hazmat", "common_head", "common_chest", "common_legs", "common_feet", "common_mainhand",
                    "ranged_head", "ranged_chest", "ranged_feet", "skeleton_gun", "gun_candidate"}) tables.put(tableId(name), net.minecraft.world.level.storage.loot.LootTable.EMPTY);
            observed = WorldRandomObservation.install(level);
            lootField.set(manager, Map.copyOf(tables));
            level.getDataStorage().set(PollutionSavedData.DATA_NAME, data);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, false,
                    net.minecraftforge.event.entity.living.MobSpawnEvent.class, listener);
        }

        private net.minecraft.world.level.storage.loot.LootDataId<net.minecraft.world.level.storage.loot.LootTable> tableId(String name) {
            return new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                    new ResourceLocation(HbmNtm.MOD_ID, "pollution/equipment/" + name));
        }

        private void table(String name, net.minecraft.world.level.storage.loot.LootTable table) throws IllegalAccessException {
            tables.put(tableId(name), table); lootField.set(manager, Map.copyOf(tables));
        }

        private void head(net.minecraft.world.item.Item item, boolean uniform) throws IllegalAccessException {
            var builder = net.minecraft.world.level.storage.loot.LootTable.lootTable();
            if (item != null) builder.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                    .setRolls(uniform ? net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(1, 3)
                            : net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                    .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(item)));
            var table = builder.build(); table("common_head", table); table("ranged_head", table);
        }

        private net.minecraft.world.entity.Mob mob(EntityType<? extends net.minecraft.world.entity.Mob> type, BlockPos anchor, int y) {
            var mob = type.create(level); mob.moveTo(anchor.getX(), y, anchor.getZ());
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARROT)); mob.setHealth(1);
            data.set(PollutionGridPos.ofBlock(mob.blockPosition()), PollutionType.SOOT, 16);
            return mob;
        }

        private void begin(net.minecraft.world.entity.Mob mob, String label) {
            target = mob; this.label = label; observation = null; data.reads.remove(Thread.currentThread()); observed.arm(label);
        }

        private void observe(net.minecraftforge.event.entity.living.MobSpawnEvent event) {
            if (event.getEntity() != target) return;
            var mob = event.getEntity();
            var health = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            observation = new SpawnOriginObservation(event, mob.getItemBySlot(EquipmentSlot.HEAD).copy(), mob.getMainHandItem().copy(),
                    mob.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).count(),
                    health != null && health.getModifier(SPAWN_SOOT_HEALTH) != null, data.readCount(),
                    observed.calls().stream().filter(c -> c.thread().equals(Thread.currentThread().getName())).toList());
        }

        private SpawnOriginObservation end(boolean natural, net.minecraft.world.item.Item head, int draws) {
            observed.disarm(); var snap = observation;
            boolean valid = snap != null && snap.head().is(head) && snap.sootBuff() == natural
                    && (natural ? snap.reads() > 0 : snap.reads() == 0) && snap.calls().size() == draws
                    && snap.calls().stream().allMatch(c -> c.method().equals("nextInt(3)"));
            if (!valid) {
                HbmNtm.LOGGER.error("POLLUTION_SPAWN_ORIGIN_OBSERVATION label={} thread={} expectedNatural={} head={} sootBuff={} pollutionReads={} worldCalls={}",
                        label, Thread.currentThread().getName(), natural, snap == null ? null : snap.head(), snap == null ? null : snap.sootBuff(),
                        snap == null ? null : snap.reads(), snap == null ? null : snap.calls());
                throw new AssertionError("source spawn origin mismatch: " + label);
            }
            if (snap.event() instanceof net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn event) {
                check(!event.isCanceled() && !event.isSpawnCancelled(), "source filtering never cancels native initialization or spawning");
            }
            return snap;
        }

        @Override public void close() throws ReflectiveOperationException {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
            try { observed.close(); } finally { lootField.set(manager, previousTables); }
            // configured() restores the original pollution snapshot and exact production config in finally.
        }
    }

    private static final class SpawnPollutionReadWitness extends PollutionSavedData {
        private final java.util.concurrent.ConcurrentMap<Thread, java.util.concurrent.atomic.AtomicInteger> reads = new java.util.concurrent.ConcurrentHashMap<>();
        private void read() { reads.computeIfAbsent(Thread.currentThread(), t -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet(); }
        private int readCount() { var n = reads.get(Thread.currentThread()); return n == null ? 0 : n.get(); }
        @Override public boolean isEmpty() { read(); return super.isEmpty(); }
        @Override public float get(PollutionGridPos pos, PollutionType type) { read(); return super.get(pos, type); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEmptyGunTable")
    public static void emptySkeletonGunTablePreservesVanillaBowAiAndDropChance(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int cases = 0, repeatedEmpty = 0;
            try (var scope = new SpawnOriginParityScope(level)) {
                RadiationConfig.ENABLE_POLLUTION.set(false);
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (var type : java.util.List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON)) {
                        for (int mode = 0; mode < 5; mode++) for (boolean gear : new boolean[] {false, true}) {
                            for (boolean weapons : new boolean[] {false, true}) {
                                RadiationConfig.ENABLE_MOB_GEAR.set(gear);
                                RadiationConfig.ENABLE_MOB_WEAPONS.set(weapons);
                                var key = scope.tableId("skeleton_gun");
                                if (mode == 1) {
                                    scope.tables.remove(key); scope.lootField.set(scope.manager, Map.copyOf(scope.tables));
                                } else {
                                    var table = net.minecraft.world.level.storage.loot.LootTable.lootTable();
                                    if (mode == 2) table.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                                            .when(net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition.randomChance(0))
                                            .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(ModItems.GUN_PEPPERBOX.get())));
                                    if (mode >= 3) {
                                        table.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(mode == 3 ? ModItems.GUN_PEPPERBOX.get() : Items.BOW)));
                                        if (mode == 4) table.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(ModItems.GUN_PEPPERBOX.get())));
                                    }
                                    scope.table("skeleton_gun", table.build());
                                }
                                var mob = scope.mob(type, helper.absolutePos(new BlockPos(10, 3, 10)), y);
                                try {
                                    ItemStack original = new ItemStack(Items.BOW); original.setDamageValue(17);
                                    original.getOrCreateTag().putString("sourceBow", "retain-empty-result");
                                    mob.setItemSlot(EquipmentSlot.MAINHAND, original.copy());
                                    mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CARROT, 3));
                                    mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F); mob.setDropChance(EquipmentSlot.OFFHAND, 0.62F);
                                    var before = skeletonHandDropChances(mob);
                                    PollutionManager.decorateMob(mob);
                                    boolean equipped = gear && weapons && mode >= 3;
                                    long goals = mob.goalSelector.getAvailableGoals().stream()
                                            .filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).count();
                                    var after = skeletonHandDropChances(mob);
                                    if (!equipped) {
                                        check(ItemStack.matches(original, mob.getMainHandItem()), "empty/rejected/missing/disabled table preserves bow NBT and damage");
                                        check(goals == 0 && before.equals(after), "empty skeleton gun table must not attach NPC AI or change hand drop chances: mode=" + mode
                                                + " gear=" + gear + " weapons=" + weapons + " goals=" + goals + " before=" + before + " after=" + after);
                                    } else {
                                        check(mob.getMainHandItem().is(mode == 3 ? ModItems.GUN_PEPPERBOX.get() : Items.BOW), "first nonempty current table result is equipped");
                                        equal(1, goals, "nonempty slot0 result attaches one source NPC goal, including datapack replacement bow");
                                        close(0, after.getFloat(0), "equipped slot0 result has zero mainhand drop chance");
                                        close(before.getFloat(1), after.getFloat(1), "offhand drop chance remains unchanged");
                                    }
                                    check(mob.getOffhandItem().is(Items.CARROT) && mob.getOffhandItem().getCount() == 3, "offhand item remains unchanged");
                                    ItemStack retained = mob.getMainHandItem().copy();
                                    scope.table("skeleton_gun", net.minecraft.world.level.storage.loot.LootTable.EMPTY);
                                    PollutionManager.decorateMob(mob);
                                    check(ItemStack.matches(retained, mob.getMainHandItem()) && after.equals(skeletonHandDropChances(mob)), "later live empty table preserves current item and drop chances");
                                    equal(goals, mob.goalSelector.getAvailableGoals().stream()
                                            .filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).count(), "empty result neither adds nor removes an existing source NPC goal");
                                    cases++; repeatedEmpty++;
                                } finally { mob.discard(); }
                            }
                        }
                    }
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_EMPTY_GUN_SOURCE_CASES={} REPEATED_LIVE_EMPTY_CASES={} SKELETON_FAMILIES=3 TABLE_MODES=5", cases, repeatedEmpty);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "npcGunReattachment")
    public static void npcGunReattachmentResetsDropChanceWithoutReplacingExistingGoal(GameTestHelper helper) {
        var level = helper.getLevel(); int firstCalls = 0, repeatCalls = 0;
        com.hbm.ntm.entity.ai.SednaGunMobAttackGoal.ensureAttached(null);
        for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
            for (var type : java.util.List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.ZOMBIE, EntityType.PIG)) {
                var mob = type.create(level); var target = EntityType.PIG.create(level);
                try {
                    BlockPos at = helper.absolutePos(new BlockPos(11, 3, 11));
                    mob.moveTo(at.getX(), y, at.getZ()); target.moveTo(at.getX() + 2, y, at.getZ());
                    ItemStack stack = new ItemStack(ModItems.GUN_PEPPERBOX.get());
                    stack.getOrCreateTag().putString("sourceExistingGun", "keep-stack-and-goal");
                    mob.setItemSlot(EquipmentSlot.MAINHAND, stack.copy());
                    mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.CARROT, 3));
                    var initialGoals = new java.util.HashSet<>(mob.goalSelector.getAvailableGoals());
                    mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F); mob.setDropChance(EquipmentSlot.OFFHAND, 0.62F);
                    com.hbm.ntm.entity.ai.SednaGunMobAttackGoal.ensureAttached(mob);
                    var installed = mob.goalSelector.getAvailableGoals().stream()
                            .filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).toList();
                    equal(1, installed.size(), "first source attachment installs exactly one goal");
                    var wrapped = installed.get(0);
                    equal(3, wrapped.getPriority(), "source attachment priority");
                    var goal = (com.hbm.ntm.entity.ai.SednaGunMobAttackGoal) wrapped.getGoal();
                    goal.maxRange = 37; goal.inaccuracy = 12; goal.attackMoveSpeed = 1.7D; goal.burstTime = 19;
                    close(0, skeletonHandDropChances(mob).getFloat(0), "first source attachment disables mainhand drop");
                    firstCalls++;
                    for (int repeat = 0; repeat < 8; repeat++) {
                        mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F);
                        com.hbm.ntm.entity.ai.SednaGunMobAttackGoal.ensureAttached(mob);
                        var after = skeletonHandDropChances(mob);
                        close(0, after.getFloat(0), "repeated source attachment must reset mainhand drop chance before duplicate check");
                        close(0.62F, after.getFloat(1), "repeat attachment preserves offhand drop chance");
                        equal(initialGoals.size() + 1, mob.goalSelector.getAvailableGoals().size(), "repeat attachment does not add another goal");
                        check(mob.goalSelector.getAvailableGoals().containsAll(initialGoals)
                                && mob.goalSelector.getAvailableGoals().contains(wrapped), "repeat attachment retains every original goal object");
                        check(goal.maxRange == 37 && goal.inaccuracy == 12 && goal.attackMoveSpeed == 1.7D && goal.burstTime == 19,
                                "repeat attachment preserves configured existing goal");
                        check(ItemStack.matches(stack, mob.getMainHandItem()) && mob.getOffhandItem().is(Items.CARROT)
                                && mob.getOffhandItem().getCount() == 3, "repeat attachment does not change item data");
                        mob.setTarget(target); check(goal.canUse(), "existing source goal uses actual supported gun/target");
                        mob.setTarget(null); check(!goal.canUse(), "reattached goal keeps native target gate");
                        repeatCalls++;
                    }
                } finally { mob.discard(); target.discard(); }
            }
        }
        HbmNtm.LOGGER.info("NPC_GUN_SOURCE_FIRST_ATTACHMENTS={} REPEAT_ATTACHMENTS={} MOB_FAMILIES=5", firstCalls, repeatCalls);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionGunReattachment")
    public static void pollutionNonemptyGunReattachmentResetsDropChanceWhileEmptyAndDisabledPreserveIt(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int repeats = 0, emptyControls = 0, disabledControls = 0;
            try (var scope = new SpawnOriginParityScope(level)) {
                RadiationConfig.ENABLE_POLLUTION.set(false);
                RadiationConfig.ENABLE_MOB_WEAPONS.set(true);
                var nonempty = net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                        net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(ModItems.GUN_PEPPERBOX.get()))).build();
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (var type : java.util.List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON)) {
                        var mob = scope.mob(type, helper.absolutePos(new BlockPos(12, 3, 12)), y);
                        try {
                            scope.table("skeleton_gun", nonempty);
                            mob.setDropChance(EquipmentSlot.OFFHAND, 0.62F);
                            PollutionManager.decorateMob(mob);
                            var originalGoal = mob.goalSelector.getAvailableGoals().stream()
                                    .filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).findFirst().orElseThrow();
                            for (int repetition = 0; repetition < 4; repetition++) {
                                RadiationConfig.ENABLE_MOB_WEAPONS.set(true); RadiationConfig.ENABLE_MOB_GEAR.set(true);
                                scope.table("skeleton_gun", nonempty); mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F);
                                PollutionManager.decorateMob(mob);
                                close(0, skeletonHandDropChances(mob).getFloat(0), "successful current gun re-equip resets source drop chance even with existing goal");
                                check(mob.getMainHandItem().is(ModItems.GUN_PEPPERBOX.get()), "current nonempty source table equips gun"); repeats++;
                                scope.table("skeleton_gun", net.minecraft.world.level.storage.loot.LootTable.EMPTY);
                                ItemStack kept = mob.getMainHandItem().copy(); mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F);
                                PollutionManager.decorateMob(mob);
                                close(0.37F, skeletonHandDropChances(mob).getFloat(0), "empty table must not call reattachment helper");
                                check(ItemStack.matches(kept, mob.getMainHandItem()), "empty current table preserves equipped stack"); emptyControls++;
                                scope.table("skeleton_gun", nonempty);
                                for (boolean gearOff : new boolean[] {false, true}) {
                                    RadiationConfig.ENABLE_MOB_GEAR.set(!gearOff); RadiationConfig.ENABLE_MOB_WEAPONS.set(gearOff);
                                    mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F); PollutionManager.decorateMob(mob);
                                    close(0.37F, skeletonHandDropChances(mob).getFloat(0), "disabled equipment branch must not reattach"); disabledControls++;
                                }
                                equal(1, mob.goalSelector.getAvailableGoals().stream()
                                        .filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).count(), "all source callbacks retain one goal");
                                check(mob.goalSelector.getAvailableGoals().contains(originalGoal), "callbacks retain actual existing goal identity");
                                close(0.62F, skeletonHandDropChances(mob).getFloat(1), "pollution repeat never changes offhand drop chance");
                            }
                        } finally { mob.discard(); }
                        RadiationConfig.ENABLE_MOB_GEAR.set(true); RadiationConfig.ENABLE_MOB_WEAPONS.set(true);
                    }
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_GUN_SUCCESSFUL_REATTACHMENTS={} LIVE_EMPTY_CONTROLS={} DISABLED_CONTROLS={}", repeats, emptyControls, disabledControls);
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacyNpcFireTaskBridge")
    public static void legacyMobFireTaskEntrypointsUseExistingModernAiAndPreserveGoalIdentity(GameTestHelper helper) {
        var level = helper.getLevel(); int firstCalls = 0, repeatCalls = 0;
        com.hbm.util.MobUtil.addFireTask(null);
        com.hbm.ntm.util.MobUtil.addFireTask(null);
        for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
            for (var type : java.util.List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.ZOMBIE, EntityType.PIG)) {
                for (boolean oldNamespace : new boolean[] {false, true}) {
                    var mob = type.create(level); var target = EntityType.PIG.create(level);
                    try {
                        BlockPos at = helper.absolutePos(new BlockPos(13, 3, 13));
                        mob.moveTo(at.getX(), y, at.getZ()); target.moveTo(at.getX() + 2, y, at.getZ());
                        ItemStack stack = new ItemStack(ModItems.GUN_PEPPERBOX.get());
                        stack.getOrCreateTag().putString("sourceFacadeGun", "same-runtime");
                        mob.setItemSlot(EquipmentSlot.MAINHAND, stack.copy());
                        mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F); mob.setDropChance(EquipmentSlot.OFFHAND, 0.62F);
                        var originalGoals = new java.util.HashSet<>(mob.goalSelector.getAvailableGoals());
                        if (oldNamespace) com.hbm.util.MobUtil.addFireTask(mob);
                        else com.hbm.ntm.util.MobUtil.addFireTask(mob);
                        var attached = mob.goalSelector.getAvailableGoals().stream()
                                .filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).toList();
                        equal(1, attached.size(), "authorized MobUtil addFireTask must attach the existing modern NPC goal for namespace=" + oldNamespace);
                        var wrapped = attached.get(0); var goal = (com.hbm.ntm.entity.ai.SednaGunMobAttackGoal) wrapped.getGoal();
                        equal(3, wrapped.getPriority(), "compat entry retains source priority3");
                        goal.maxRange = 41; goal.minWait = 17; goal.maxWait = 53; goal.inaccuracy = 9;
                        close(0, skeletonHandDropChances(mob).getFloat(0), "compat initial call disables mainhand drop"); firstCalls++;
                        for (int repeat = 0; repeat < 4; repeat++) {
                            mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F);
                            if (repeat % 2 == 0) com.hbm.util.MobUtil.addFireTask(mob);
                            else com.hbm.ntm.util.MobUtil.addFireTask(mob);
                            com.hbm.ntm.entity.ai.SednaGunMobAttackGoal.ensureAttached(mob);
                            close(0, skeletonHandDropChances(mob).getFloat(0), "mixed compat/modern reattachment disables mainhand drop");
                            close(0.62F, skeletonHandDropChances(mob).getFloat(1), "mixed entrypoints preserve offhand drop chance");
                            equal(originalGoals.size() + 1, mob.goalSelector.getAvailableGoals().size(), "mixed entrypoints install one goal only");
                            check(mob.goalSelector.getAvailableGoals().containsAll(originalGoals) && mob.goalSelector.getAvailableGoals().contains(wrapped), "mixed entrypoints preserve actual goal objects");
                            check(goal.maxRange == 41 && goal.minWait == 17 && goal.maxWait == 53 && goal.inaccuracy == 9,
                                    "compat reattachment preserves configured modern goal");
                            check(ItemStack.matches(stack, mob.getMainHandItem()), "compat entry preserves held gun data");
                            mob.setTarget(target); check(goal.canUse(), "compat entry invokes actual existing gun runtime gate");
                            mob.setTarget(null); check(!goal.canUse(), "compat entry preserves target gate"); repeatCalls++;
                        }
                    } finally { mob.discard(); target.discard(); }
                }
            }
        }
        HbmNtm.LOGGER.info("LEGACY_NPC_FIRETASK_FIRST_ATTACHMENTS={} MIXED_REPEAT_ATTACHMENTS={} NAMESPACES=2 MOB_FAMILIES=5", firstCalls, repeatCalls);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEquipmentWorldStages")
    public static void pollutionEquipmentWorldRandomRetainsSourceStageBoundaries(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int cases = 0; var failures = new java.util.ArrayList<String>();
            try (var scope = new SpawnOriginParityScope(level)) {
                @SuppressWarnings("unchecked") var published = (Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) scope.previousTables;
                scope.table("full_hazmat", (net.minecraft.world.level.storage.loot.LootTable) published.get(scope.tableId("full_hazmat")));
                scope.table("skeleton_gun", (net.minecraft.world.level.storage.loot.LootTable) published.get(scope.tableId("skeleton_gun")));
                // The next production adapter reads this live candidate stage; the old production
                // still reads only skeleton_gun, so this fixture never substitutes its result.
                scope.table("gun_candidate", net.minecraftforge.common.ForgeHooks.loadLootTable(
                        net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create(),
                        new ResourceLocation(HbmNtm.MOD_ID, "test/equipment_candidate"), com.google.gson.JsonParser.parseString("""
                        {"type":"minecraft:command","pools":[{"rolls":1,"conditions":[
                        {"condition":"hbm_ntm_rebirth:pollution_log_chance","pollution":"soot","weapon_soot_reduction":true,"factor":0.25}],
                        "entries":[{"type":"minecraft:loot_table","name":"hbm_ntm_rebirth:pollution/equipment/gun_selection"}]}]}
                        """), true));
                scope.head(Items.DIAMOND_HELMET, true);
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (var type : java.util.List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.WITHER_SKELETON, EntityType.STRAY)) {
                        for (boolean weapons : new boolean[] {false, true}) for (int sample = 0; sample < 4; sample++) {
                            RadiationConfig.ENABLE_MOB_WEAPONS.set(weapons);
                            var mob = scope.mob(type, helper.absolutePos(new BlockPos(17, 3, 17)), y);
                            try {
                                boolean zombie = mob instanceof Zombie;
                                scope.data.set(PollutionGridPos.ofBlock(mob.blockPosition()), PollutionType.SOOT, zombie ? 0 : Float.NaN);
                                long seed = 9301L + cases * 71L; level.random.setSeed(seed);
                                var expected = net.minecraft.util.RandomSource.create(seed); var methods = new java.util.ArrayList<String>();
                                if (zombie) { expected.nextFloat(); methods.add("nextFloat"); }
                                else if (weapons) { expected.nextDouble(); expected.nextInt(44); methods.add("nextDouble"); methods.add("nextInt(44)"); }
                                scope.observed.arm("source equipment world stages case=" + cases);
                                PollutionManager.decorateMob(mob); scope.observed.disarm();
                                var actual = scope.observed.calls().stream().filter(c -> c.thread().equals(Thread.currentThread().getName())).map(WorldRandomObservation.Call::method).toList();
                                boolean valid = actual.equals(methods) && level.random.nextLong() == expected.nextLong();
                                if (!valid) {
                                    String failure = "type=" + type + " y=" + y + " weapons=" + weapons + " expected=" + methods + " actual=" + actual;
                                    if (failures.size() < 3) scope.observed.report(failure);
                                    failures.add(failure);
                                }
                                cases++;
                            } finally { mob.discard(); }
                        }
                    }
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_EQUIPMENT_SOURCE_WORLD_STAGE_CASES={} MISMATCHES={}", cases, failures.size());
            check(failures.isEmpty(), "equipment world random must retain source stage order: " + failures.stream().limit(3).toList());
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEquipmentIndependentSlots")
    public static void pollutionEquipmentSlotsUseIndependentContinuousSourceOrder(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int cases = 0; var failures = new java.util.ArrayList<String>();
            try (var scope = new SpawnOriginParityScope(level)) {
                var slotNames = new String[] {"common_mainhand", "common_feet", "common_legs", "common_chest", "common_head"};
                var slots = new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
                var first = new net.minecraft.world.item.Item[] {Items.CARROT, Items.IRON_BOOTS, Items.IRON_LEGGINGS, Items.IRON_CHESTPLATE, Items.IRON_HELMET};
                var second = new net.minecraft.world.item.Item[] {Items.STICK, Items.GOLDEN_BOOTS, Items.GOLDEN_LEGGINGS, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_HELMET};
                for (int slot = 0; slot < slots.length; slot++) {
                    scope.table(slotNames[slot], net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                            net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                    net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(first[slot]).setWeight(1)).add(
                                    net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(second[slot]).setWeight(2))).build());
                }
                var randomFields = java.util.Arrays.stream(PollutionManager.class.getDeclaredFields())
                        .filter(f -> java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == net.minecraft.util.RandomSource.class).toList();
                net.minecraft.util.RandomSource independent = null;
                if (randomFields.size() == 1) { var field = randomFields.get(0); field.setAccessible(true); independent = (net.minecraft.util.RandomSource) field.get(null); }
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) for (int sample = 0; sample < 8; sample++) {
                    long slotSeed = 74191L + sample * 37L, worldSeed = 19201L + sample * 101L;
                    var expected = new java.util.Random(slotSeed); var expectedWorld = net.minecraft.util.RandomSource.create(worldSeed);
                    if (independent != null) independent.setSeed(slotSeed);
                    level.random.setSeed(worldSeed);
                    for (int repeat = 0; repeat < 4; repeat++) {
                        var mob = scope.mob(EntityType.ZOMBIE, helper.absolutePos(new BlockPos(18, 3, 18)), y);
                        try {
                            scope.observed.arm("source equipment independent slots case=" + cases); PollutionManager.decorateMob(mob); scope.observed.disarm();
                            var actual = scope.observed.calls().stream().filter(c -> c.thread().equals(Thread.currentThread().getName())).map(WorldRandomObservation.Call::method).toList();
                            boolean valid = actual.isEmpty();
                            for (int slot = 0; slot < slots.length; slot++) {
                                var item = expected.nextInt(3) == 0 ? first[slot] : second[slot];
                                valid &= mob.getItemBySlot(slots[slot]).is(item) && mob.getItemBySlot(slots[slot]).getCount() == 1;
                            }
                            if (!valid) {
                                String failure = "sample=" + sample + " repeat=" + repeat + " y=" + y + " worldCalls=" + actual;
                                if (failures.size() < 3) scope.observed.report(failure);
                                failures.add(failure);
                            }
                            cases++;
                        } finally { mob.discard(); }
                    }
                    if (independent == null || independent.nextLong() != expected.nextLong()) failures.add("missing or advanced independent slot stream sample=" + sample);
                    if (level.random.nextLong() != expectedWorld.nextLong()) failures.add("slot draws advanced the world stream sample=" + sample);
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_EQUIPMENT_SOURCE_SLOT_ORDER_CASES={} MISMATCHES={} CONSECUTIVE_CALLS=4", cases, failures.size());
            check(failures.isEmpty(), "equipment must use continuous independent source slot order: " + failures.stream().limit(3).toList());
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pollutionEquipmentCandidateStages")
    public static void pollutionSkeletonCandidateAndEmptySlotKeepBothSourceStreams(GameTestHelper helper) {
        configured(helper, () -> {
            var level = helper.getLevel(); int cases = 0, equipped = 0; var failures = new java.util.ArrayList<String>();
            try (var scope = new SpawnOriginParityScope(level)) {
                @SuppressWarnings("unchecked") var published = (Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) scope.previousTables;
                scope.table("skeleton_gun", (net.minecraft.world.level.storage.loot.LootTable) published.get(scope.tableId("skeleton_gun")));
                var randomFields = java.util.Arrays.stream(PollutionManager.class.getDeclaredFields())
                        .filter(f -> java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == net.minecraft.util.RandomSource.class).toList();
                net.minecraft.util.RandomSource independent = null;
                if (randomFields.size() == 1) { var field = randomFields.get(0); field.setAccessible(true); independent = (net.minecraft.util.RandomSource) field.get(null); }
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) for (boolean weapons : new boolean[] {false, true}) {
                    RadiationConfig.ENABLE_MOB_WEAPONS.set(weapons);
                    for (int mode = 0; mode < 5; mode++) {
                        var builder = net.minecraft.world.level.storage.loot.LootTable.lootTable();
                        if (mode == 0 || mode == 3 || mode == 4) builder.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.CARROT).setWeight(1)));
                        if (mode == 3) builder.withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.STICK)));
                        if (mode == 4) builder = net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
                                net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                                        net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.CARROT).setWeight(1)).add(
                                        net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.STICK).setWeight(2)));
                        if (mode == 2) { scope.tables.remove(scope.tableId("gun_candidate")); scope.lootField.set(scope.manager, Map.copyOf(scope.tables)); }
                        else scope.table("gun_candidate", builder.build());
                        boolean present = weapons && (mode == 0 || mode == 3 || mode == 4); int bound = present ? 51 : 50;
                        for (int target : new int[] {0, 1, bound - 2, bound - 1}) {
                            long slotSeed = 0; while (new java.util.Random(slotSeed).nextInt(bound) != target) slotSeed++;
                            var expectedSlots = new java.util.Random(slotSeed); equal(target, expectedSlots.nextInt(bound), "source selected boundary fixture");
                            var mob = scope.mob(EntityType.SKELETON, helper.absolutePos(new BlockPos(19, 3, 19)), y);
                            try {
                                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW)); mob.setDropChance(EquipmentSlot.MAINHAND, 0.37F);
                                long worldSeed = 53173L + cases * 43L; level.random.setSeed(worldSeed);
                                if (independent != null) independent.setSeed(slotSeed);
                                var expectedWorld = net.minecraft.util.RandomSource.create(worldSeed);
                                var expectedCandidate = weapons && mode == 4 && expectedWorld.nextInt(3) != 0 ? Items.STICK : Items.CARROT;
                                scope.observed.arm("source candidate/slot mode=" + mode + " weapons=" + weapons + " target=" + target);
                                PollutionManager.decorateMob(mob); scope.observed.disarm();
                                var actual = scope.observed.calls().stream().filter(c -> c.thread().equals(Thread.currentThread().getName())).map(WorldRandomObservation.Call::method).toList();
                                boolean selected = present && target == 50;
                                var expectedMethods = weapons && mode == 4 ? java.util.List.of("nextInt(3)") : java.util.List.<String>of();
                                boolean valid = actual.equals(expectedMethods) && mob.getMainHandItem().is(selected ? expectedCandidate : Items.BOW)
                                        && skeletonHandDropChances(mob).getFloat(0) == (selected ? 0.0F : 0.37F)
                                        && mob.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof com.hbm.ntm.entity.ai.SednaGunMobAttackGoal).count() == (selected ? 1 : 0);
                                valid &= independent != null && independent.nextLong() == expectedSlots.nextLong();
                                valid &= level.random.nextLong() == expectedWorld.nextLong();
                                if (!valid) {
                                    String failure = "mode=" + mode + " weapons=" + weapons + " target=" + target + " worldCalls=" + actual + " held=" + mob.getMainHandItem();
                                    if (failures.size() < 3) scope.observed.report(failure); failures.add(failure);
                                }
                                if (selected) equipped++; cases++;
                            } finally { mob.discard(); }
                        }
                    }
                }
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            HbmNtm.LOGGER.info("POLLUTION_SKELETON_CANDIDATE_SLOT_CASES={} EXPECTED_EQUIPS={} MISMATCHES={} LIVE_TABLE_MODES=5", cases, equipped, failures.size());
            check(failures.isEmpty(), "source candidate must precede independent slot draw, including empty/disabled/live replacements: " + failures.stream().limit(3).toList());
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tomWorldgenStorageThread")
    public static void tomWorldgenConsumersReadCurrentFlagsWithoutWorkerDataStorageAccess(GameTestHelper helper) {
        var overworld = helper.getLevel(); var nether = overworld.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        check(nether != null, "native second dimension exists"); int cases = 0;
        try (var first = new TomGenerationStorageScope(overworld); var second = new TomGenerationStorageScope(nether)) {
            for (var scope : java.util.List.of(first, second)) {
                BlockPos at = helper.absolutePos(new BlockPos(14, 3, 14));
                var center = new net.minecraft.world.level.ChunkPos(at);
                var chunks = new java.util.ArrayList<net.minecraft.world.level.chunk.ChunkAccess>();
                for (int z = center.z - 1; z <= center.z + 1; z++) for (int x = center.x - 1; x <= center.x + 1; x++) chunks.add(scope.level.getChunk(x, z));
                var region = new net.minecraft.server.level.WorldGenRegion(scope.level, chunks, net.minecraft.world.level.chunk.ChunkStatus.FULL, 0);
                for (int y : new int[] {scope.level.getMinBuildHeight() + 4, scope.level.getMaxBuildHeight() - 4}) {
                    for (boolean impact : new boolean[] {true, false, true, false}) {
                        // Direct public-field writes are part of the old API, not a snapshot setter.
                        scope.data.impact = impact; scope.data.dust = impact ? 0.8F : 0.2F;
                        var cached = com.hbm.ntm.world.saveddata.TomImpactSavedData.getLastCachedOrNull();
                        var mob = EntityType.PIG.create(scope.level); mob.moveTo(at.getX(), y, at.getZ());
                        BlockPos origin = new BlockPos(at.getX(), y, at.getZ());
                        try {
                            java.util.concurrent.CompletableFuture.runAsync(() -> {
                                scope.observer.arm();
                                long seed = 381;
                                while (net.minecraft.util.RandomSource.create(seed).nextInt(17) == 0) seed++;
                                var flower = new com.hbm.ntm.worldgen.LegacyFlowerPatchFeature(com.hbm.ntm.worldgen.LegacyFlowerPatchFeature.Configuration.CODEC);
                                var reeds = new com.hbm.ntm.worldgen.LegacyReedPatchFeature(com.hbm.ntm.worldgen.LegacyReedPatchFeature.Configuration.CODEC);
                                var flowerRandom = net.minecraft.util.RandomSource.create(seed); var expectedFlower = net.minecraft.util.RandomSource.create(seed);
                                if (!impact) expectedFlower.nextInt(17);
                                check(!flower.place(new net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<>(java.util.Optional.empty(), region,
                                        scope.level.getChunkSource().getGenerator(), flowerRandom, origin,
                                        new com.hbm.ntm.worldgen.LegacyFlowerPatchFeature.Configuration("foxglove", 17))), "impact or exact chance-reject flower fixture does not write blocks");
                                check(flowerRandom.nextLong() == expectedFlower.nextLong(), "source flower gate preserves context random stream");
                                var reedRandom = net.minecraft.util.RandomSource.create(seed); var expectedReed = net.minecraft.util.RandomSource.create(seed);
                                if (!impact) expectedReed.nextInt(17);
                                check(!reeds.place(new net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<>(java.util.Optional.empty(), region,
                                        scope.level.getChunkSource().getGenerator(), reedRandom, origin,
                                        new com.hbm.ntm.worldgen.LegacyReedPatchFeature.Configuration(17))), "impact or exact chance-reject reeds fixture does not write blocks");
                                check(reedRandom.nextLong() == expectedReed.nextLong(), "source reed gate preserves context random stream");
                                boolean day = com.hbm.ntm.world.TomImpactEnvironment.isDay(true, scope.level);
                                check(day == (scope.level.dimension() != net.minecraft.world.level.Level.OVERWORLD || !impact), "environment reads actual dust with source dimension guard");
                                var event = new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(mob, region,
                                        net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION, null);
                                com.hbm.ntm.event.CommonForgeEvents.onMobPositionCheck(event);
                                check(event.getResult() == (impact ? net.minecraftforge.eventbus.api.Event.Result.DENY : net.minecraftforge.eventbus.api.Event.Result.DEFAULT),
                                        "source population impact gate applies in this dimension");
                                check(mob.isRemoved() == impact, "source population deny/removal boundary");
                                scope.observer.assertNoTomCalls("native generation consumers impact=" + impact + " level=" + scope.level.dimension().location());
                            }).get(10, java.util.concurrent.TimeUnit.SECONDS);
                            check(com.hbm.ntm.world.saveddata.TomImpactSavedData.getLastCachedOrNull() == cached, "worker readers do not overwrite the legacy last-world cache");
                            cases += 4;
                        } finally { mob.discard(); }
                    }
                }
            }
            for (String field : new String[] {"impact", "dust", "fire"}) {
                check(java.lang.reflect.Modifier.isVolatile(com.hbm.ntm.world.saveddata.TomImpactSavedData.class.getField(field).getModifiers()),
                        "shared public TOM scalar has explicit Java cross-thread visibility: " + field);
            }
        } catch (Exception e) { throw new AssertionError(e); }
        HbmNtm.LOGGER.info("TOM_WORLDGEN_CURRENT_FLAG_CONSUMER_CASES={} DIMENSIONS=2 WORKER_STORAGE_CALLS=0", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tomExtinctionSourceBoundary")
    public static void tomExtinctionKeepsNativeSourceReasonsAndDimensionRules(GameTestHelper helper) {
        var overworld = helper.getLevel(); var nether = overworld.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        check(nether != null, "native second dimension exists"); int cases = 0, waterCases = 0;
        try (var first = new TomGenerationStorageScope(overworld); var second = new TomGenerationStorageScope(nether)) {
            for (var scope : java.util.List.of(first, second)) {
                var at = helper.absolutePos(new BlockPos(15, 3, 15));
                for (int y : new int[] {scope.level.getMinBuildHeight() + 4, scope.level.getMaxBuildHeight() - 4}) {
                    for (boolean impact : new boolean[] {false, true}) {
                        scope.data.impact = impact;
                        for (var reason : net.minecraft.world.entity.MobSpawnType.values()) for (int variant = 0; variant < 3; variant++) {
                            var mob = variant == 1 ? EntityType.RABBIT.create(scope.level) : EntityType.PIG.create(scope.level);
                            try {
                                if (variant == 2) ((net.minecraft.world.entity.animal.Pig) mob).setBaby(true);
                                mob.moveTo(at.getX(), y, at.getZ());
                                check(variant == 0 ? mob.getBbHeight() >= 0.85F : mob.getBbHeight() < 0.85F && mob.getBbWidth() < 0.85F,
                                        "native large/small/child source fixture dimensions");
                                var event = new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(mob, scope.level, reason, null);
                                com.hbm.ntm.world.TomImpactWorldEffects.handleExtinction(event);
                                boolean deny = impact && (reason == net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION
                                        || reason == net.minecraft.world.entity.MobSpawnType.NATURAL && scope.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && variant == 0);
                                check(event.getResult() == (deny ? net.minecraftforge.eventbus.api.Event.Result.DENY : net.minecraftforge.eventbus.api.Event.Result.DEFAULT)
                                                && mob.isRemoved() == deny,
                                        "source TOM event boundary: dimension=" + scope.level.dimension().location() + " reason=" + reason + " impact=" + impact + " variant=" + variant);
                                cases++;
                            } finally { mob.discard(); }
                        }
                    }
                    // The source creates an independent java.util.Random for each natural water check.
                    // Observe both outcomes, without replacing the world RNG or asserting a sampled percentage.
                    scope.data.impact = true; int denied = 0, allowed = 0;
                    for (int sample = 0; sample < 256; sample++) {
                        var squid = EntityType.SQUID.create(scope.level);
                        try {
                            squid.moveTo(at.getX(), y, at.getZ());
                            check(squid.getBbHeight() < 0.85F, "source water sample is below large-height gate");
                            var event = new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(squid, scope.level, net.minecraft.world.entity.MobSpawnType.NATURAL, null);
                            com.hbm.ntm.world.TomImpactWorldEffects.handleExtinction(event);
                            if (event.getResult() == net.minecraftforge.eventbus.api.Event.Result.DENY) denied++; else allowed++;
                            check(squid.isRemoved() == (event.getResult() == net.minecraftforge.eventbus.api.Event.Result.DENY), "source water removal follows denial"); waterCases++;
                        } finally { squid.discard(); }
                    }
                    check(denied > 0 && allowed > 0, "source natural water branch is active and is not unconditional, including outside overworld");
                }
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        HbmNtm.LOGGER.info("TOM_EXTINCTION_SOURCE_REASON_CASES={} NATURAL_WATER_OBSERVATIONS={} DIMENSIONS=2", cases, waterCases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tomCanonicalGenerationBinding")
    public static void tomGenerationReadersUseCanonicalObjectAcrossPublicSavedDataAliases(GameTestHelper helper) {
        var overworld = helper.getLevel(); var nether = overworld.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        check(nether != null, "native second dimension exists"); int cases = 0;
        try (var first = new TomGenerationStorageScope(overworld); var second = new TomGenerationStorageScope(nether)) {
            for (var scope : java.util.List.of(first, second)) {
                for (int alias = 0; alias < 8; alias++) {
                    if (alias == 2 && scope.level != overworld) continue;
                    var replacement = new com.hbm.saveddata.TomSaveData(com.hbm.ntm.world.saveddata.TomImpactSavedData.DATA_NAME);
                    replacement.impact = alias % 2 == 0; replacement.dust = replacement.impact ? 0.8F : 0.2F;
                    scope.observer.delegate.set(com.hbm.ntm.world.saveddata.TomImpactSavedData.DATA_NAME, replacement);
                    var server = scope.level.getServer();
                    Object result = switch (alias) {
                        case 0 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.forLevel(scope.level);
                        case 1 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.forLevel((net.minecraft.world.level.Level) scope.level).orElseThrow();
                        case 2 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.getData(server);
                        case 3 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.getData(server, scope.level.dimension()).orElseThrow();
                        case 4 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.getExisting(scope.level).orElseThrow();
                        case 5 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.getExisting((net.minecraft.world.level.Level) scope.level).orElseThrow();
                        case 6 -> com.hbm.ntm.world.saveddata.TomImpactSavedData.getExisting(server, scope.level.dimension()).orElseThrow();
                        default -> com.hbm.saveddata.TomSaveData.forWorld(scope.level);
                    };
                    check(result == replacement && !replacement.isDirty(), "public alias preserves exact named canonical TOM object and clean dirty state");
                    var mob = EntityType.PIG.create(scope.level); mob.moveTo(helper.absolutePos(new BlockPos(16, 3, 16)).getX(), scope.level.getMinBuildHeight() + 4,
                            helper.absolutePos(new BlockPos(16, 3, 16)).getZ());
                    try {
                        java.util.concurrent.CompletableFuture.runAsync(() -> {
                            scope.observer.arm();
                            var event = new net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck(mob, scope.level, net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION, null);
                            com.hbm.ntm.world.TomImpactWorldEffects.handleExtinction(event);
                            check((event.getResult() == net.minecraftforge.eventbus.api.Event.Result.DENY) == replacement.impact, "worker sees canonical replacement, not stale last-world cache");
                            check(com.hbm.ntm.world.TomImpactEnvironment.isDay(true, scope.level)
                                    == (scope.level.dimension() != net.minecraft.world.level.Level.OVERWORLD || replacement.dust < 0.75F), "worker environment uses this level's replacement");
                            scope.observer.assertNoTomCalls("canonical public alias");
                        }).get(10, java.util.concurrent.TimeUnit.SECONDS);
                        cases++;
                    } finally { mob.discard(); }
                }
            }
        } catch (Exception e) { throw new AssertionError(e); }
        HbmNtm.LOGGER.info("TOM_CANONICAL_GENERATION_ALIAS_CASES={} DIMENSIONS=2 COPIED_STATE_OBJECTS=0", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tomCacheResetApi")
    public static void tomCacheResetAliasesShareOneAuthority(GameTestHelper helper) {
        var saved = new java.util.LinkedHashMap<java.lang.reflect.Field, Object>();
        int cases = 0;
        try {
            // Preserve whichever private cache fields exist in this production version.
            for (var type : java.util.List.of(com.hbm.ntm.world.saveddata.TomImpactSavedData.class, com.hbm.saveddata.TomSaveData.class)) {
                for (var field : type.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(field.getModifiers())
                            && com.hbm.ntm.world.saveddata.TomImpactSavedData.class.isAssignableFrom(field.getType())) {
                        field.setAccessible(true); saved.put(field, field.get(null));
                    }
                }
            }
            var overworld = helper.getLevel(); var nether = overworld.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
            check(nether != null, "native second dimension exists");
            for (var level : java.util.List.of(overworld, nether, overworld, nether)) {
                for (boolean modernReset : new boolean[] {true, false}) {
                    var data = com.hbm.saveddata.TomSaveData.forWorld(level); boolean dirty = data.isDirty();
                    check(level.getDataStorage().get(com.hbm.ntm.world.saveddata.TomImpactSavedData::load,
                            com.hbm.ntm.world.saveddata.TomImpactSavedData.DATA_NAME) == data, "facade uses this world's canonical data");
                    check(com.hbm.saveddata.TomSaveData.getLastCachedOrNull() == data
                            && com.hbm.ntm.world.saveddata.TomImpactSavedData.getLastCachedOrNull() == data, "both getters share the latest canonical object");
                    if (modernReset) com.hbm.ntm.world.saveddata.TomImpactSavedData.resetLastCached();
                    else com.hbm.saveddata.TomSaveData.resetLastCached();
                    check(com.hbm.ntm.world.saveddata.TomImpactSavedData.getLastCachedOrNull() == null
                            && com.hbm.saveddata.TomSaveData.getLastCachedOrNull() == null, "either reset API clears both getters without a stale facade fallback");
                    check(level.getDataStorage().get(com.hbm.ntm.world.saveddata.TomImpactSavedData::load,
                            com.hbm.ntm.world.saveddata.TomImpactSavedData.DATA_NAME) == data && data.isDirty() == dirty,
                            "cache reset does not replace or dirty world data"); cases++;
                }
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        finally {
            for (var entry : saved.entrySet()) {
                try { entry.getKey().set(null, entry.getValue()); }
                catch (IllegalAccessException e) { throw new AssertionError(e); }
            }
        }
        HbmNtm.LOGGER.info("TOM_SHARED_CACHE_RESET_API_CASES={} DIMENSIONS=2 LIFECYCLE_EVENTS=0", cases);
        helper.succeed();
    }

    /** Transparent test-only observer around the actual native storage; values/IO stay with its delegate. */
    private static final class TomStorageObservation extends net.minecraft.world.level.storage.DimensionDataStorage {
        private final net.minecraft.world.level.storage.DimensionDataStorage delegate;
        private final java.util.List<String> calls = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        private volatile Thread watched;
        private TomStorageObservation(net.minecraft.world.level.storage.DimensionDataStorage delegate) throws ReflectiveOperationException {
            super(storageMember(delegate, java.io.File.class), storageMember(delegate, com.mojang.datafixers.DataFixer.class));
            this.delegate = delegate;
        }
        private static <T> T storageMember(Object storage, Class<T> type) throws ReflectiveOperationException {
            var field = java.util.Arrays.stream(net.minecraft.world.level.storage.DimensionDataStorage.class.getDeclaredFields())
                    .filter(f -> f.getType() == type).findFirst().orElseThrow(); field.setAccessible(true); return type.cast(field.get(storage));
        }
        private void arm() { calls.clear(); watched = Thread.currentThread(); }
        private void record(String operation, String name) {
            if (Thread.currentThread() == watched && name.equals(com.hbm.ntm.world.saveddata.TomImpactSavedData.DATA_NAME)) {
                calls.add(operation + "(" + name + ") thread=" + Thread.currentThread().getName() + " stack="
                        + StackWalker.getInstance().walk(s -> s.limit(10).map(StackWalker.StackFrame::toString).toList()));
            }
        }
        private void assertNoTomCalls(String label) {
            if (!calls.isEmpty()) {
                HbmNtm.LOGGER.error("TOM_GENERATION_STORAGE_OBSERVATION label={} calls={}", label, calls);
                throw new AssertionError("TOM worldgen must not enter native DimensionDataStorage from worker: " + label);
            }
        }
        @Override public <T extends net.minecraft.world.level.saveddata.SavedData> T get(java.util.function.Function<CompoundTag, T> loader, String name) {
            record("get", name); return delegate.get(loader, name);
        }
        @Override public <T extends net.minecraft.world.level.saveddata.SavedData> T computeIfAbsent(java.util.function.Function<CompoundTag, T> loader,
                java.util.function.Supplier<T> factory, String name) { record("computeIfAbsent", name); return delegate.computeIfAbsent(loader, factory, name); }
        @Override public void set(String name, net.minecraft.world.level.saveddata.SavedData data) { record("set", name); delegate.set(name, data); }
        @Override public CompoundTag readTagFromDisk(String name, int version) throws java.io.IOException { record("readTagFromDisk", name); return delegate.readTagFromDisk(name, version); }
        @Override public void save() { delegate.save(); }
    }

    private static final class TomGenerationStorageScope implements AutoCloseable {
        private final ServerLevel level;
        private final com.hbm.ntm.world.saveddata.TomImpactSavedData data;
        private final com.hbm.ntm.world.saveddata.TomImpactSavedData.Snapshot before;
        private final boolean dirty;
        private final java.lang.reflect.Field field;
        private final net.minecraft.server.level.ServerChunkCache holder;
        private final net.minecraft.world.level.storage.DimensionDataStorage original;
        private final TomStorageObservation observer;
        private TomGenerationStorageScope(ServerLevel level) throws ReflectiveOperationException {
            this.level = level; data = com.hbm.ntm.world.saveddata.TomImpactSavedData.forLevel(level); before = data.snapshot(); dirty = data.isDirty();
            holder = level.getChunkSource(); original = level.getDataStorage();
            field = java.util.Arrays.stream(net.minecraft.server.level.ServerChunkCache.class.getDeclaredFields())
                    .filter(f -> f.getType() == net.minecraft.world.level.storage.DimensionDataStorage.class).findFirst().orElseThrow();
            field.setAccessible(true); check(field.get(holder) == original, "native storage field identity");
            observer = new TomStorageObservation(original); field.set(holder, observer);
            check(level.getDataStorage() == observer, "native storage getter adopts transparent observer");
        }
        @Override public void close() throws ReflectiveOperationException {
            field.set(holder, original); check(level.getDataStorage() == original, "native storage exact identity restored");
            data.applySnapshot(before); data.setDirty(dirty); original.set(com.hbm.ntm.world.saveddata.TomImpactSavedData.DATA_NAME, data);
            check(com.hbm.ntm.world.saveddata.TomImpactSavedData.forLevel(level) == data, "canonical original restored without copy");
        }
    }

    private static net.minecraft.nbt.ListTag skeletonHandDropChances(net.minecraft.world.entity.Mob mob) {
        var tag = new CompoundTag(); mob.addAdditionalSaveData(tag);
        var list = tag.getList("HandDropChances", net.minecraft.nbt.Tag.TAG_FLOAT);
        equal(2, list.size(), "native saved hand drop chance count");
        return list.copy();
    }

    private static void configured(GameTestHelper helper, Runnable action) {
        // Forge's auto-saving FileConfig watcher can reload half a group of
        // synchronous test overrides. Keep this existing test helper in memory
        // for the call and restore the exact production config object afterwards.
        var spec = com.hbm.ntm.config.HbmCommonConfig.SPEC;
        com.electronwill.nightconfig.core.CommentedConfig productionConfig;
        try {
            var field = net.minecraftforge.common.ForgeConfigSpec.class.getDeclaredField("childConfig");
            field.setAccessible(true);
            productionConfig = (com.electronwill.nightconfig.core.CommentedConfig) field.get(spec);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        spec.setConfig(copyTestConfig(productionConfig));
        boolean enabled = RadiationConfig.ENABLE_POLLUTION.get();
        boolean rampant = RadiationConfig.RAMPANT_MODE.get();
        double multiplier = RadiationConfig.POLLUTION_MULT.get();
        double stackOverride = RadiationConfig.RAMPANT_SMOKE_STACK_OVERRIDE.get();
        ServerLevel level = helper.getLevel();
        Map<PollutionGridPos, PollutionSample> old = PollutionManager.pollutionSnapshot(level);
        try {
            RadiationConfig.ENABLE_POLLUTION.set(true);
            RadiationConfig.RAMPANT_MODE.set(false);
            RadiationConfig.POLLUTION_MULT.set(1.0D);
            action.run();
        } finally {
            RadiationConfig.ENABLE_POLLUTION.set(true);
            var restored = new PollutionSavedData();
            restored.replaceAll(old);
            level.getDataStorage().set(PollutionSavedData.DATA_NAME, restored);
            RadiationConfig.POLLUTION_MULT.set(multiplier);
            RadiationConfig.RAMPANT_SMOKE_STACK_OVERRIDE.set(stackOverride);
            RadiationConfig.RAMPANT_MODE.set(rampant);
            RadiationConfig.ENABLE_POLLUTION.set(enabled);
            spec.setConfig(productionConfig);
        }
        helper.succeed();
    }

    private static com.electronwill.nightconfig.core.CommentedConfig copyTestConfig(
            com.electronwill.nightconfig.core.UnmodifiableConfig source) {
        var result = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        source.valueMap().forEach((key, value) -> result.valueMap().put(key,
                value instanceof com.electronwill.nightconfig.core.UnmodifiableConfig nested
                        ? copyTestConfig(nested) : value));
        return result;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void equal(long expected, long actual, String message) {
        check(expected == actual, message + ": expected " + expected + ", got " + actual);
    }

    private static void close(float expected, float actual, String message) {
        check(Math.abs(expected - actual) < 0.00001F, message + ": expected " + expected + ", got " + actual);
    }

    private PollutionGameTests() { }
}
