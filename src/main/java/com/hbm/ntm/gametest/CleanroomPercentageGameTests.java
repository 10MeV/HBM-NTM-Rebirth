package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomCycleMinimum;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomState;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class CleanroomPercentageGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomCycleSampling")
    public static void cycleSamplesFollowPaidProvidersAndPreserveMinimum(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 2)) {
            var level = room.level;
            var pos = room.corner.offset(2, 2, 2);
            level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), 2);
            var machine = level.getBlockEntity(pos);
            room.finish();
            room.fuel();
            var a = room.units.get(0);
            var b = room.units.get(1);
            var previous = a.getBlockPos();
            b.setPower(0);
            room.handles.get(0).purify(1);
            check(CleanroomEnvironment.cycleSample(machine, previous).waiting(), "fresh seal needs payment");
            room.ticks(1);
            var start = CleanroomEnvironment.cycleSample(machine, null);
            check(start.verified() && !start.waiting() && previous.equals(start.provider()), "only the paid root qualifies");
            var minimum = new CleanroomCycleMinimum();
            for (double invalid : new double[]{Double.NaN, -1, 0, .999, 1.1, Double.POSITIVE_INFINITY})
                check(!minimum.begin(invalid), "only an exact full sample starts a cycle");
            check(minimum.begin(start.fraction()) && !minimum.begin(1), "single full start");
            for (double invalid : new double[]{Double.NaN, -1, 1.1, Double.POSITIVE_INFINITY})
                check(!minimum.recordProgress(invalid) && minimum.minimumFraction() == 1, "invalid progress ignored");

            CleanroomAsyncTestSupport.advance(level, 1);
            long before = a.getPower();
            int gas = a.getCompressedAirTank().getFill();
            for (int i = 0; i < 8; i++)
                check(start.equals(CleanroomEnvironment.cycleSample(machine, previous)), "same sample before payment");
            check(a.getPower() == before && a.getCompressedAirTank().getFill() == gas, "queries never charge");
            room.tickSameTime();
            check(start.equals(CleanroomEnvironment.cycleSample(machine, previous)) && a.getPower() == before - 5
                    && a.getCompressedAirTank().getFill() == gas - 50, "one maintenance payment, stable permission");

            a.setPower(0);
            b.setPower(100_000);
            check(CleanroomEnvironment.cycleSample(machine, previous).waiting(), "newly supplied peer still unpaid");
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
            room.finish();
            CleanroomAsyncTestSupport.advance(level, 200);
            room.tickSameTime();
            var dirty = CleanroomEnvironment.cycleSample(machine, previous);
            check(dirty.verified() && b.getBlockPos().equals(dirty.provider()), "paid peer replaces stopped root");
            near(dirty.fraction(), .8, "cycle samples passive loss before the first contribution");
            near(b.cleanlinessPercent() / 100, .8 + .05 / room.volume(), "display includes the paid contribution");
            check(minimum.recordProgress(dirty.fraction()) && !new CleanroomCycleMinimum().begin(dirty.fraction()),
                    "low concentration allows progress but not a new start");
            previous = dirty.provider();
            var chunk = new net.minecraft.world.level.ChunkPos(previous);
            SealedRoomManager.chunkUnloaded(level, chunk);
            try {
                CleanroomAsyncTestSupport.advance(level, 200);
                var unknown = CleanroomEnvironment.cycleSample(machine, previous);
                check(unknown.waiting() && !unknown.verified() && !minimum.recordProgress(unknown.fraction()),
                        "unknown low room is deferred, never sampled as zero");
            } finally { SealedRoomManager.chunkLoaded(level, chunk); }
            check(CleanroomEnvironment.cycleSample(machine, previous).waiting(), "low room waits during revalidation");
            room.finish();
            check(CleanroomEnvironment.cycleSample(machine, previous).waiting(), "low room waits for new payment");
            room.tickSameTime();
            var recovered = CleanroomEnvironment.cycleSample(machine, previous);
            check(recovered.verified() && minimum.recordProgress(recovered.fraction())
                    && minimum.minimumFraction() == dirty.fraction(), "recovery never erases the low");

            CleanroomAsyncTestSupport.advance(level, 1);
            b.setPower(499);
            check(CleanroomEnvironment.cycleSample(machine, previous) == CleanroomEnvironment.CycleSample.FAILED,
                    "insufficient purification energy fails before the provider tick");
            b.setPower(100_000);
            b.getCompressedAirTank().setFill(49);
            room.tickSameTime();
            check(CleanroomEnvironment.cycleSample(machine, previous) == CleanroomEnvironment.CycleSample.FAILED,
                    "all providers stopped by real supply loss");
            room.ticks(1);
            check(CleanroomEnvironment.cycleSample(machine, previous).verified(), "fresh payment resumes sampling");
            level.removeBlock(room.corner.offset(0, 2, 2), false);
            check(CleanroomEnvironment.cycleSample(machine, previous) == CleanroomEnvironment.CycleSample.FAILED,
                    "real wall breach fails immediately, even before a worker scans");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomCycleSampling")
    public static void cycleMinimumIgnoresPurifierTickOrderButNeverOutages(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 6, 6, 2)) {
            var level = room.level;
            var left = room.corner.offset(2, 2, 2);
            var right = room.corner.offset(4, 2, 2);
            var marker = room.corner.offset(3, 2, 2);
            level.setBlock(left, ModBlocks.WAFER_SAW.get().defaultBlockState(), 2);
            level.setBlock(right, ModBlocks.WAFER_DICER.get().defaultBlockState(), 2);
            level.setBlock(marker, Blocks.STONE.defaultBlockState(), 2);
            var early = level.getBlockEntity(left);
            var late = level.getBlockEntity(right);
            room.finish();
            room.fuel();
            var a = room.units.get(0);
            var b = room.units.get(1);
            // In 75 air cells one contribution partially offsets the loss. Two restore full concentration.
            check(room.volume() == 75, "two purifiers, two machines and one contaminant");
            room.handles.get(0).purify(1);
            room.tickSameTime();
            var start = CleanroomEnvironment.cycleSample(early, null);
            var recorder = new CleanroomCycleMinimum();
            check(start.verified() && start.fraction() == 1 && recorder.begin(late), "paid full room starts both machines");
            long charge = a.getPower();
            CleanroomAsyncTestSupport.advance(level, 1);
            var before = CleanroomEnvironment.cycleSample(early, start.provider());
            near(before.fraction(), .999, "passive loss precedes both providers");
            AirPurifierBlockEntity.serverTick(level, a.getBlockPos(), a.getBlockState(), a);
            var between = CleanroomEnvironment.cycleSample(late, start.provider());
            near(a.cleanlinessPercent() / 100, .999 + .05 / 75, "first paid contribution");
            AirPurifierBlockEntity.serverTick(level, b.getBlockPos(), b.getBlockState(), b);
            var after = CleanroomEnvironment.cycleSample(late, start.provider());
            check(before.verified() && between.verified() && after.verified()
                    && before.fraction() == between.fraction() && before.fraction() == after.fraction()
                    && recorder.recordProgress(late) && recorder.minimumFraction() == before.fraction(),
                    "both cycle APIs retain the same low before, between and after contributions");
            check(a.isRoomClean() && b.isRoomClean() && a.getPower() == charge - 500 && b.getPower() == charge - 500,
                    "both contributions and full-rate charges remain visible immediately");
            check(CleanroomEnvironment.cycleSample(late, null).fraction() == before.fraction()
                    && !new CleanroomCycleMinimum().begin(late)
                    && !CleanroomEnvironment.permits(late, true) && !CleanroomEnvironment.permits(level, left, true)
                    && CleanroomEnvironment.permits(late, 100.0) && CleanroomEnvironment.isClean(level, left),
                    "same-tick refill restores instantaneous readings but cannot hide contamination at startup");
            level.setBlock(marker, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            room.ticks(1);
            check(CleanroomEnvironment.cycleSample(late, null).fraction() == 1 && new CleanroomCycleMinimum().begin(early)
                    && CleanroomEnvironment.permits(late, true) && CleanroomEnvironment.permits(level, left, true)
                    && recorder.minimumFraction() == before.fraction(), "a new full tick can start without erasing the prior low");
            a.setPower(0);
            b.setPower(0);
            check(CleanroomEnvironment.cycleSample(late, start.provider()) == CleanroomEnvironment.CycleSample.FAILED
                    && !recorder.recordProgress(late) && !new CleanroomCycleMinimum().begin(early),
                    "a full reading cannot authorize work after real power loss in the same tick");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomCycleColdStart")
    public static void savedCycleProviderWaitsForColdProofButCannotOverrideGeometry(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            var level = room.level;
            var pos = room.corner.offset(3, 2, 2);
            level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), 2);
            var machine = level.getBlockEntity(pos);
            room.finish();
            room.fuel();
            room.handles.get(0).purify(1);
            room.ticks(1);
            var paid = CleanroomEnvironment.cycleSample(machine, null);
            check(paid.verified() && paid.fraction() == 1, "save a real provider position");
            BlockPos root = paid.provider();
            var saved = room.units.get(0).saveWithoutMetadata();
            // Drop only this fixture's handles and history, keeping other dimension users intact.
            room.handles.remove(0).close();
            level.removeBlock(root, false);
            check(CleanroomEnvironment.cycleSample(machine, root) == CleanroomEnvironment.CycleSample.FAILED,
                    "removed provider in a known chunk cannot keep a cycle pending");
            level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
            var restored = (AirPurifierBlockEntity) level.getBlockEntity(root);
            restored.load(saved);
            room.units.set(0, restored);
            room.handles.add(room.manager.register(root, CleanroomBoundary.INSTANCE));
            check(CleanroomEnvironment.cycleSample(machine, root).waiting(), "cold root waits before capture");
            room.manager.tick();
            check(CleanroomEnvironment.cycleSample(machine, root).waiting(), "initial proof cannot authorize");
            room.finish();
            check(CleanroomEnvironment.cycleSample(machine, root).waiting(), "cold seal waits for payment");
            room.ticks(1);
            var fresh = CleanroomEnvironment.cycleSample(machine, root);
            check(fresh.verified() && root.equals(fresh.provider()), "fresh provider verified");
            near(fresh.fraction(), 0, "saved root does not restore unverified concentration");
            near(restored.cleanlinessPercent() / 100, .05 / room.volume(), "first cold payment raises real concentration");
            room.suppliedTicks(room.volume() * 20 - 1);
            check(restored.isRoomClean() && CleanroomEnvironment.cycleSample(machine, root).fraction() < 1,
                    "a cold room must refill completely before a full cycle sample");
            room.ticks(1);
            check(CleanroomEnvironment.cycleSample(machine, root).fraction() == 1, "full sample returns after cold recovery");
            for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++)
                level.setBlock(room.corner.offset(2, y, z), ModBlocks.CONCRETE.get().defaultBlockState(), 2);
            room.finish();
            check(room.volume() > 0 && !room.handles.get(0).contains(pos)
                    && CleanroomEnvironment.cycleSample(machine, root) == CleanroomEnvironment.CycleSample.FAILED,
                    "sealed provider behind a partition cannot defer forever");
            for (int x = 1; x < 4; x++) for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) {
                var cell = room.corner.offset(x, y, z);
                if (!cell.equals(pos) && !cell.equals(root)) level.setBlock(cell, ModBlocks.CRATE_IRON.get().defaultBlockState(), 2);
            }
            room.finish();
            check(room.volume() == 0 && room.handles.get(0).contains(pos)
                    && CleanroomEnvironment.cycleSample(machine, root) == CleanroomEnvironment.CycleSample.FAILED,
                    "sealed zero-air compartment has no usable provider");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomCycleColdStart")
    public static void coldPeerDefersFailureOnlyInsideVerifiedCompartment(GameTestHelper helper) throws Exception {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 2)) {
            var level = room.level;
            var pos = room.corner.offset(2, 2, 2);
            level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), 2);
            var machine = level.getBlockEntity(pos);
            room.finish();
            room.fuel();
            room.handles.get(0).purify(1);
            room.units.get(0).getCompressedAirTank().setFill(50);
            room.units.get(1).setPower(0);
            room.tickSameTime();
            var paid = CleanroomEnvironment.cycleSample(machine, null);
            check(room.units.get(0).getBlockPos().equals(paid.provider()), "last paid tick selects the first root");
            long peerCharge = AirPurifierBlockEntity.ENERGY_CAPACITY;
            room.units.get(1).setPower(peerCharge);
            // Clear only these two providers' histories and restore their actual supply buffers.
            CleanroomAsyncTestSupport.advance(level, 1);
            for (int i = 0; i < 2; i++) {
                var previous = room.units.get(i);
                var root = previous.getBlockPos();
                var saved = previous.saveWithoutMetadata();
                room.handles.get(i).close();
                level.removeBlock(root, false);
                level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
                var fresh = (AirPurifierBlockEntity) level.getBlockEntity(root);
                fresh.load(saved);
                room.units.set(i, fresh);
                room.handles.set(i, room.manager.register(root, CleanroomBoundary.INSTANCE));
            }
            var peer = room.units.get(1);
            CleanroomAsyncGameTests.commitOne(room.manager, room.handles.get(0));
            check(room.units.get(0).getCompressedAirTank().isEmpty() && !room.handles.get(1).environmentVerified(),
                    "depleted root finishes proof before the supplied peer");
            for (int i = 0; i < 16; i++) {
                check(CleanroomEnvironment.cycleSample(machine, paid.provider()).waiting(),
                        "same-room cold peer defers failure without granting work");
            }
            check(peer.getPower() == peerCharge && peer.getCompressedAirTank().getFill() == 8000,
                    "waiting never spends a pending provider's supplies");
            peer.getCompressedAirTank().setFill(49);
            check(CleanroomEnvironment.cycleSample(machine, paid.provider()) == CleanroomEnvironment.CycleSample.FAILED,
                    "an unsupplied cold peer cannot defer failure");
            CleanroomAsyncTestSupport.supplyAir(peer);
            for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++)
                level.setBlock(room.corner.offset(3, y, z), ModBlocks.CONCRETE.get().defaultBlockState(), 2);
            CleanroomAsyncGameTests.commitOne(room.manager, room.handles.get(0));
            check(CleanroomEnvironment.cycleSample(machine, paid.provider()) == CleanroomEnvironment.CycleSample.FAILED,
                    "a peer beyond a proven partition cannot defer failure");
            level.removeBlock(room.corner.offset(3, 2, 2), false);
            room.finish();
            room.tickSameTime();
            var recovered = CleanroomEnvironment.cycleSample(machine, paid.provider());
            check(peer.getBlockPos().equals(recovered.provider()) && peer.getPower() == peerCharge - 500
                    && peer.getCompressedAirTank().getFill() == 7950, "only the proven peer's actual payment resumes work");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomMergeAudit")
    public static void rapidResplitPreservesFirstConfirmedMixture(GameTestHelper helper) throws Exception {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 2)) {
            var left = room.handles.get(0);
            var right = room.handles.get(1);
            var partition = room.corner.offset(3, 1, 1);
            for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++)
                room.level.setBlock(partition.offset(0, y, z), ModBlocks.CONCRETE.get().defaultBlockState(), 2);
            room.finish();
            left.purify(.5);
            right.purify(1);
            room.level.removeBlock(partition, false);
            // One worker proves the whole merged component while the other is still queued.
            CleanroomAsyncGameTests.commitOne(room.manager, left);
            double mixed = 100.0 * (17 * .5 + 17) / 35;
            near(left.cleanlinessPercent(), mixed, "new opening mixes both known volumes once");
            check(!right.environmentVerified(), "a late root cannot use its peer's paid authority");
            room.level.setBlock(partition, ModBlocks.CONCRETE.get().defaultBlockState(), 2);
            room.finish();
            near(left.cleanlinessPercent(), mixed, "first root retains mixture on quick split");
            near(right.cleanlinessPercent(), mixed, "late root cannot recover pre-merge air");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomStackAudit")
    public static void sharedTariffAndSupplyAreIndependentOfProviderOrder(GameTestHelper helper) {
        for (boolean reversed : new boolean[]{false, true}) {
            try (Fixture room = new Fixture(helper, 5, 5, 5, 2)) {
                if (reversed) java.util.Collections.reverse(room.units);
                var a = room.units.get(0);
                var b = room.units.get(1);
                room.fuel();
                long initial = a.getPower();
                // 25 air cells: each paid device contributes 0.2 percentage points.
                b.getCompressedAirTank().setFill(49);
                CleanroomAsyncTestSupport.advance(room.level, 1);
                room.tickSameTime();
                near(a.cleanlinessPercent(), .2, "only supplied provider contributes");
                check(b.getPower() == initial && b.getCompressedAirTank().getFill() == 49, "no partial charge");
                a.setPower(499);
                CleanroomAsyncTestSupport.supplyAir(b);
                CleanroomAsyncTestSupport.advance(room.level, 1);
                room.tickSameTime();
                near(a.cleanlinessPercent(), .4, "insufficient energy cannot borrow a peer's contribution");
                check(a.getCompressedAirTank().getFill() == 7950 && a.getPower() == 499, "unpaid provider retains resources");
                room.fuel();
                room.handles.get(0).purify(.995);
                near(b.cleanlinessPercent(), 99.9, "one contribution will fill the last gap");
                CleanroomAsyncTestSupport.advance(room.level, 1);
                room.tickSameTime();
                room.tickSameTime();
                for (var unit : room.units) {
                    check(unit.isRoomClean() && unit.getPower() == initial - 500
                            && unit.getCompressedAirTank().getFill() == 7950, "same rate on crossing tick, paid only once");
                }
                CleanroomAsyncTestSupport.advance(room.level, 1);
                room.tickSameTime();
                for (var unit : room.units) {
                    check(unit.getPower() == initial - 505 && unit.getCompressedAirTank().getFill() == 7900,
                            "maintenance starts together next tick");
                }
                long[] revisions = room.handles.stream().mapToLong(SealedRoomManager.Handle::revision).toArray();
                room.level.setBlock(room.corner.offset(0, 2, 2), Blocks.AIR.defaultBlockState(), 2);
                for (int i = 0; i < 2; i++) check(room.handles.get(i).revision() == revisions[i] + 1,
                        "one wall mutation revokes each provider exactly once");
                CleanroomAsyncTestSupport.advance(room.level, 4);
                near(b.cleanlinessPercent(), 90, "shared leak charged once");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomSupplyAudit")
    public static void previousPaymentCannotCoverInsufficientNextTick(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            var unit = room.units.get(0);
            room.fuel();
            for (int cost : new int[]{500, 5}) {
                if (cost == 5) room.handles.get(0).purify(1);
                unit.setPower(2L * cost - 1);
                room.ticks(1);
                check(unit.isEnvironmentPowered(), "paid tick with positive reserve is valid");
                CleanroomAsyncTestSupport.advance(room.level, 1);
                check(!CleanroomEnvironment.meets(room.level, unit.getBlockPos(), 0),
                        "previous payment must not authorize a new tick with only " + unit.getPower() + " HE");
                int gas = unit.getCompressedAirTank().getFill();
                room.tickSameTime();
                check(!unit.isEnvironmentPowered() && gas == unit.getCompressedAirTank().getFill(),
                        "machine order cannot change permission or waste air");
                unit.setPower(2L * cost);
                room.ticks(1);
                CleanroomAsyncTestSupport.advance(room.level, 1);
                check(!unit.isEnvironmentPowered(), "exact next payment leaves zero reserve");
                room.tickSameTime();
                check(!unit.isEnvironmentPowered() && unit.getPower() == 0, "zero reserve consistent after payment");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomShellAudit")
    public static void legalShellChangesDoNotVentAir(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 2)) {
            room.fuel();
            room.handles.get(0).purify(1);
            room.ticks(1);
            var wall = room.corner.offset(0, 2, 2);
            var crate = ModBlocks.CRATE_DESH.get().defaultBlockState();
            room.level.setBlock(wall, crate, 2);
            CleanroomAsyncTestSupport.advance(room.level, 8);
            room.finish();
            near(room.handles.get(0).cleanlinessPercent(), 100, "sealed replacement cannot vent");
            room.level.setBlock(room.corner.offset(2, 1, 2), crate, 2);
            CleanroomAsyncTestSupport.advance(room.level, 8);
            room.finish();
            check(room.volume() == 24, "interior crate displaces one cell");
            near(room.handles.get(1).cleanlinessPercent(), 100, "placing a crate cannot open the shell");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomReloadAudit")
    public static void unchangedTagReloadDoesNotDrainCleanroom(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            room.fuel();
            room.handles.get(0).purify(1);
            room.ticks(1);
            long revision = room.handles.get(0).revision();
            SealedRoomEvents.tags(new net.minecraftforge.event.TagsUpdatedEvent(room.level.registryAccess(), true, true));
            check(room.handles.get(0).revision() == revision, "client tag sync cannot invalidate the server");
            SealedRoomEvents.tags(new net.minecraftforge.event.TagsUpdatedEvent(room.level.registryAccess(), false, false));
            check(!room.units.get(0).isRoomClean(), "tag reload revokes permission pending proof");
            CleanroomAsyncTestSupport.advance(room.level, 20);
            room.finish();
            near(room.handles.get(0).cleanlinessPercent(), 100, "unchanged tags cannot cost 50 percentage points");
            room.ticks(1);
            check(room.units.get(0).isRoomClean(), "fresh payment restores permission");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomDoorAudit")
    public static void unrelatedDummyCannotSealWithRemoteDoor(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(1, 2, 1));
        var cell = core.offset(6, 1, 6);
        level.setBlock(core, ModBlocks.BLAST_DOOR.get().defaultBlockState(), 2);
        level.setBlock(cell, ModBlocks.BLAST_DOOR_DUMMY.get().defaultBlockState(), 2);
        ((com.hbm.ntm.blockentity.BlastDoorDummyBlockEntity)level.getBlockEntity(cell)).setCorePos(core);
        check(!RoomDoors.closed(level, cell), "remote blast dummy cannot seal");
        level.setBlock(core, ModBlocks.SLIDING_SEAL_DOOR.get().defaultBlockState(), 2);
        level.setBlock(cell, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), 2);
        ((com.hbm.ntm.blockentity.MultiblockDummyBlockEntity)level.getBlockEntity(cell)).setCorePos(core);
        check(!RoomDoors.closed(level, cell), "remote generic dummy cannot seal");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomAir", timeoutTicks = 1000000)
    public static void purifierRequiresAirAndPaysFixedPerDeviceCosts(GameTestHelper helper) {
        try(Fixture room=new Fixture(helper,5,5,5,1)) {
            var level=room.level;var unit=room.units.get(0);var root=unit.getBlockPos();
            long charge = unit.getMaxPower();
            unit.setPower(charge);
            for(int i=0;i<20;i++) { CleanroomAsyncTestSupport.advance(level,1);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit); }
            check(unit.getPower()==charge&&unit.cleanlinessPercent()==0,"missing air consumes no power and cannot purify");
            check(unit.transferFluid(com.hbm.ntm.fluid.HbmFluids.WATER,0,100)==100,"wrong fluid rejected");
            check(unit.transferFluid(com.hbm.ntm.fluid.HbmFluids.AIR,1,100)==100,"intake pressure zero required");
            check(unit.transferFluid(com.hbm.ntm.fluid.HbmFluids.AIR,0,9000)==1000&&unit.getCompressedAirTank().getFill()==8000,"AIR buffer bounded at8000");
            for(int i=0;i<20;i++) { CleanroomAsyncTestSupport.advance(level,1);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit); }
            check(unit.getPower()==charge-10_000&&unit.getCompressedAirTank().getFill()==7000,"one device pays10000HE and1000mB per20ticks");
            near(unit.cleanlinessPercent(),100.0/26,"air supply preserves volume-based purification speed");
            long paid=unit.getPower();int air=unit.getCompressedAirTank().getFill();
            AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit);
            check(unit.getPower()==paid&&unit.getCompressedAirTank().getFill()==air,"duplicate same-tick call charges neither resource twice");
            room.handles.get(0).purify(1);
            for(int i=0;i<20;i++) { CleanroomAsyncTestSupport.advance(level,1);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit); }
            check(unit.getPower()==charge-10_100&&unit.getCompressedAirTank().getFill()==6000,"full cleanliness pays100HE but still1000mB each second");
            var tag=unit.saveWithoutMetadata();var copy=new AirPurifierBlockEntity(root,unit.getBlockState());copy.load(tag);
            check(copy.getCompressedAirTank().getFill()==6000&&copy.getPower()==unit.getPower(),"save preserves both buffers");
            check(!copy.isRoomClean(),"save cannot grant unverified authority");
            unit.setPower(0);int before=unit.getCompressedAirTank().getFill();
            CleanroomAsyncTestSupport.advance(level,1);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit);
            check(unit.getCompressedAirTank().getFill()==before,"no energy does not waste air");
            unit.setPower(charge);unit.getCompressedAirTank().setFill(49);
            CleanroomAsyncTestSupport.advance(level,1);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit);
            check(!unit.isRoomClean()&&unit.getPower()==charge&&unit.getCompressedAirTank().getFill()==49,"partial tick supply neither runs nor partially pays");
            unit.getCompressedAirTank().setFill(50);
            CleanroomAsyncTestSupport.advance(level,1);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit);
            check(unit.isRoomClean()&&unit.getCompressedAirTank().getFill()==0,"last50mB pays exactly one tick");
            check(unit.hasDoorRevalidationPower(), "door on last paid tick cannot require another 50mB");
            CleanroomAsyncTestSupport.advance(level,1);
            check(!unit.isRoomClean(),"empty buffer immediately denies next tick before machine tick order");
            unit.getCompressedAirTank().setFill(8000);
            SealedRoomManager.chunkUnloaded(level,new net.minecraft.world.level.ChunkPos(root));
            paid=unit.getPower();
            CleanroomAsyncTestSupport.advance(level,100);AirPurifierBlockEntity.serverTick(level,root,unit.getBlockState(),unit);
            check(unit.getPower()==paid&&unit.getCompressedAirTank().getFill()==8000,"unknown room consumes neither supply");
            SealedRoomManager.chunkLoaded(level,new net.minecraft.world.level.ChunkPos(root));room.finish();
            var cap=unit.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER,net.minecraft.core.Direction.UP).orElseThrow(AssertionError::new);
            check(cap.drain(1,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(),"air tank input only");
            unit.getCompressedAirTank().setFill(0);
            var stack=com.hbm.ntm.fluid.HbmFluidForgeMappings.toForge(com.hbm.ntm.fluid.HbmFluids.AIR,1000);
            check(cap.fill(stack,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)==1000&&unit.getCompressedAirTank().getFill()==0,"Forge simulated fill has no effects");
            check(cap.fill(stack,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)==1000,"Forge fills same AIR buffer");
            var fe = unit.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY);
            var cached = fe.orElseThrow(AssertionError::new);
            unit.invalidateCaps();
            check(!fe.isPresent() && cached.receiveEnergy(5, false) == 0, "invalid FE input refuses charges");
            unit.reviveCaps();
            var revived = unit.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY)
                    .orElseThrow(AssertionError::new);
            check(revived.receiveEnergy(5, false) == 5 && !revived.canExtract(), "revived energy input works");
            check(unit.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER).isPresent(),
                    "revived AIR input works");
            unit.onChunkUnloaded();
            check(revived.receiveEnergy(5, false) == 0, "unloaded FE input refuses charges");
            check(!unit.transferFluidReport(com.hbm.ntm.fluid.HbmFluids.AIR, 0, 1000).moved(),
                    "unloaded reporting interface refuses air");
            check(cap.fill(stack,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)==0
                    &&unit.transferFluid(com.hbm.ntm.fluid.HbmFluids.AIR,0,1000)==1000,"cached handlers refuse after unload");
        }
        helper.succeed();
    }
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomInterior", timeoutTicks = 1000000)
    public static void interiorPermissionPenaltyAndIncrementalUpdatesAreShared(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 2)) {
            var level = room.level;
            BlockPos cell = room.corner.offset(3,1,2), second = cell.east();
            level.setBlock(cell,Blocks.STONE.defaultBlockState(),2);
            room.finish();
            room.handles.get(0).purify(1); room.tickSameTime();
            double start=room.units.get(0).cleanlinessPercent();
            CleanroomAsyncTestSupport.advance(level,20);
            near(room.units.get(0).cleanlinessPercent(),start-2,"one contaminant loses exactly two percentage points in one second");
            near(room.units.get(1).cleanlinessPercent(),start-2,"two providers share one loss");
            level.setBlock(second,Blocks.DIRT.defaultBlockState(),2);room.finish();
            room.handles.get(0).purify(1);
            CleanroomAsyncTestSupport.advance(level,20);
            near(room.units.get(0).cleanlinessPercent(),98,"multiple contaminants do not multiply loss");
            long revision=room.handles.get(0).revision();
            level.setBlock(cell,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);
            check(room.handles.get(0).revision()==revision,"same-topology permission update does not scan");
            level.setBlock(second,ModBlocks.CRATE_STEEL.get().defaultBlockState(),2);
            double stopped=room.units.get(0).cleanlinessPercent();
            CleanroomAsyncTestSupport.advance(level,40);
            near(room.units.get(0).cleanlinessPercent(),stopped,"removing last contaminant stops loss immediately");
            BlockPos marker=room.corner.offset(2,2,3);
            long markerRevision=room.handles.get(0).revision();int markerVolume=room.handles.get(0).volume();
            level.setBlock(marker,ModBlocks.SPOTLIGHT_BEAM.get().defaultBlockState(),2);
            check(room.handles.get(0).revision()==markerRevision&&room.handles.get(0).volume()==markerVolume,
                    "invisible lamp light marker preserves air volume and avoids rescanning");
            level.setBlock(marker,Blocks.AIR.defaultBlockState(),2);
            check(com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level,cell,level.getBlockState(cell)),"iron storage crate permitted");
            var machine=ModBlocks.MACHINE_PRECASS.get().defaultBlockState();
            level.setBlock(cell,machine,2);
            check(com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level,cell,machine),"designated interior machine permitted");
            var dummy=ModBlocks.DUMMY_BLOCK.get().defaultBlockState();
            var block=(com.hbm.ntm.multiblock.MultiblockCoreBlock)machine.getBlock();
            var layout=block.getMultiblockLayout(machine,level,cell);
            BlockPos offset=layout.offsets().stream().filter(p->!p.equals(BlockPos.ZERO)).findFirst().orElseThrow();
            BlockPos proxy=cell.offset(offset);level.getChunkAt(proxy);
            level.setBlock(proxy,dummy,2);
            var entity=(com.hbm.ntm.blockentity.MultiblockDummyBlockEntity)level.getBlockEntity(proxy);
            check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level,proxy,dummy),"orphan shared dummy not whitelisted");
            entity.setCorePos(cell);
            check(com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level,proxy,dummy),"legal machine proxy inherits core permission");
            entity.setCorePos(cell.offset(100,0,0));
            check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level,proxy,dummy),"wrong owner rejected");
            level.setBlock(cell,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);
            level.setBlock(proxy,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);
            room.finish();
            // Unknown chunks freeze the one shared interior loss, and never qualify a cycle sample.
            level.setBlock(cell,Blocks.STONE.defaultBlockState(),2);room.finish();room.handles.get(0).purify(1);
            var chunk=new net.minecraft.world.level.ChunkPos(cell);
            SealedRoomManager.chunkUnloaded(level,chunk);
            CleanroomAsyncTestSupport.advance(level,40);
            near(room.units.get(0).cleanlinessPercent(),100,"interior loss freezes while unloaded");
            SealedRoomManager.chunkLoaded(level,chunk);room.finish();
            CleanroomAsyncTestSupport.advance(level,20);
            near(room.units.get(0).cleanlinessPercent(),98,"interior loss resumes once after revalidation");
            level.setBlock(cell,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);room.finish();
            // Different lamp block IDs switch power without changing membership or contaminating.
            for(String id:List.of("spotlight_incandescent","spotlight_fluoro","spotlight_halogen",
                    "spotlight_incandescent_off","spotlight_fluoro_off","spotlight_halogen_off")) {
                var lamp=ModBlocks.legacyBlock(id).get().defaultBlockState();
                check(com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(lamp),"allowed lamp "+id);
            }
            for(var item:net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues()) {
                var state=item.defaultBlockState();
                if(state.is(com.hbm.ntm.cleanroom.CleanroomInterior.ALLOWED))
                    check(com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(state),"all explicit interior tag entries recognized");
                boolean logistics=item instanceof com.hbm.ntm.api.conveyor.IConveyorBelt && !(item instanceof com.hbm.ntm.multiblock.DummyBlock)
                        || item instanceof com.hbm.ntm.block.CraneLogisticsBlock
                        || item instanceof com.hbm.ntm.block.PneumaticTubeBlock
                        || item instanceof com.hbm.ntm.block.PneumaticStorageAccessBlock
                        || item instanceof com.hbm.ntm.block.PneumaticStorageClutterBlock
                        || item instanceof com.hbm.ntm.block.PneumaticStorageMonoBlock
                        || item instanceof com.hbm.ntm.block.PneumaticStorageImporterBlock
                        || item instanceof com.hbm.ntm.block.PneumaticStorageExporterBlock
                        || item==ModBlocks.PISTON_INSERTER.get();
                if(logistics&&item!=ModBlocks.MACHINE_CONVEYOR_PRESS.get())for(var variant:item.getStateDefinition().getPossibleStates())
                    check(com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(variant),"all logistics states allowed: "+variant);
            }
            var allowedMachineIds=java.util.Set.of("machine_precass","euv_lithography","silicon_crystal_grower",
                    "wafer_saw","wafer_dicer","machine_soldering_station");
            for(var candidate:net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues()) {
                var state=candidate.defaultBlockState();
                if(!state.is(CleanroomEnvironment.READERS))continue;
                String id=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(candidate).getPath();
                check(com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(state)==allowedMachineIds.contains(id),
                        "recipe readers do not automatically qualify as interior equipment: "+id);
            }
            for(String id:allowedMachineIds)
                check(com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(ModBlocks.legacyBlock(id).get().defaultBlockState()),
                        "all six designated machines permitted: "+id);
            for(String id:List.of("machine_assembly_machine","ultrapure_water_machine","machine_conveyor_press",
                    "drone_waypoint","drone_waypoint_request","drone_crate","drone_dock","drone_crate_provider",
                    "drone_crate_requester","cargo_elevator","sat_dock","safe","mass_storage")) {
                var excluded=ModBlocks.legacyBlock(id).get().defaultBlockState();
                check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(excluded),"excluded interior device: "+id);
                level.setBlock(cell,excluded,2);room.finish();room.handles.get(0).purify(1);
                CleanroomAsyncTestSupport.advance(level,20);
                near(room.units.get(0).cleanlinessPercent(),98,"excluded device applies one room penalty: "+id);
                level.setBlock(cell,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);room.finish();
            }
            var shulkerTag=net.minecraft.tags.BlockTags.SHULKER_BOXES;
            for(var candidate:net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues())
                if(candidate.defaultBlockState().is(shulkerTag))
                    check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(candidate.defaultBlockState()),
                            "shulker opening expands physical collision and is not allowed: "+candidate);
            level.setBlock(cell,Blocks.SHULKER_BOX.defaultBlockState(),2);room.finish();room.handles.get(0).purify(1);
            CleanroomAsyncTestSupport.advance(level,20);
            near(room.units.get(0).cleanlinessPercent(),98,"shulker applies the room pollution penalty");
            level.setBlock(cell,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);room.finish();
            for(var container:List.of(Blocks.CHEST,Blocks.TRAPPED_CHEST,Blocks.ENDER_CHEST,Blocks.BARREL)) {
                check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(container.defaultBlockState()),
                        "only storage crates qualify as item storage: "+container);
                level.setBlock(cell,container.defaultBlockState(),2);room.finish();room.handles.get(0).purify(1);
                CleanroomAsyncTestSupport.advance(level,20);
                near(room.units.get(0).cleanlinessPercent(),98,"unapproved box applies room penalty: "+container);
            }
            for(var crate:List.of(ModBlocks.CRATE_IRON.get(),ModBlocks.CRATE_STEEL.get(),ModBlocks.CRATE_SUPPLY.get(),
                    ModBlocks.CRATE_DESH.get(),ModBlocks.CRATE_TUNGSTEN.get())) {
                for(var state:crate.getStateDefinition().getPossibleStates())
                    check(com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(state),"all crate variants permitted: "+state);
                level.setBlock(cell,crate.defaultBlockState(),2);room.finish();room.handles.get(0).purify(1);
                CleanroomAsyncTestSupport.advance(level,20);
                near(room.units.get(0).cleanlinessPercent(),100,"approved crate has no pollution: "+crate);
            }
            for(var logistics:List.of(ModBlocks.PNEUMATIC_TUBE.get(),ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get(),
                    ModBlocks.CONVEYOR.get(),ModBlocks.CONVEYOR_LIFT.get(),ModBlocks.CRANE_ROUTER.get(),
                    ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get(),ModBlocks.PNEUMATIC_STORAGE_MONO.get())) {
                level.setBlock(cell,logistics.defaultBlockState(),2);room.finish();room.handles.get(0).purify(1);
                CleanroomAsyncTestSupport.advance(level,20);
                near(room.units.get(0).cleanlinessPercent(),100,"actual pneumatic/conveyor room has no pollution: "+logistics);
            }
            check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(Blocks.FURNACE.defaultBlockState()),"ordinary machine not automatically permitted");
            check(!com.hbm.ntm.cleanroom.CleanroomInterior.allowedState(Blocks.TORCH.defaultBlockState()),"other light not permitted");
            // Scalar oracle: fixed rate, additive purifier contribution, no duplicate time, unload freezes.
            var scalar=new CleanroomState(1,0,false);scalar.setContaminated(true,0);
            near(scalar.concentration(20),.98,"scalar exact loss");
            near(scalar.concentration(20),.98,"same tick not charged twice");
            scalar.suspend(20);near(scalar.concentration(200),.98,"unknown freezes interior loss");
            scalar.resume(200);scalar.add(.01,200);near(scalar.concentration(210),.98,"purification additive to loss");
            scalar.setContaminated(false,210);near(scalar.concentration(1000),.98,"allowed interior no loss");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomDoorVolume", timeoutTicks = 1000000)
    public static void cleanInternalDoorsKeepVolumeAndConcentrationThroughAnimation(GameTestHelper helper) {
        var level = helper.getLevel();
        long oldTime = level.getGameTime();
        var manager = SealedRoomManager.get(level);
        var beforeRecipes = new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(level.getRecipeManager().getRecipes());
        var probe = new com.hbm.ntm.recipe.GenericMachineRecipe.Serializer(com.hbm.ntm.recipe.GenericMachineRecipe.Machine.ASSEMBLY_MACHINE)
                .fromJson(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"test/door_progress"),
                        com.google.gson.JsonParser.parseString("""
                                {"internal_name":"door_progress","duration":100,"power":10,"requires_cleanroom":true,
                                 "input_items":[{"ingredient":{"item":"minecraft:iron_ingot"},"count":1}],
                                 "output_items":[{"item":"minecraft:gold_ingot"}]}
                                """).getAsJsonObject());
        var testRecipes = new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(beforeRecipes);
        testRecipes.add(probe); level.getRecipeManager().replaceRecipes(testRecipes);
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.fromString("ef3082c0-b276-40fa-861b-10b1f3bf2cf2"),"CleanDoorProbe"));
        player.getInventory().clearContent();
        var blocks = List.of(ModBlocks.BLAST_DOOR.get(), ModBlocks.SLIDING_BLAST_DOOR.get(),
                ModBlocks.ROUND_AIRLOCK_DOOR.get(), ModBlocks.SLIDING_SEAL_DOOR.get(), ModBlocks.TRANSITION_SEAL.get());
        try {
            for (int which = 0; which < blocks.size(); which++) {
                BlockPos c = helper.absolutePos(new BlockPos(64 + which * 32, 150, 64));
                for (int x = 0; x < 17; x++) for (int y = 0; y < 28; y++) for (int z = 0; z < 29; z++) {
                    boolean wall = x == 0 || x == 16 || y == 0 || y == 27 || z == 0 || z == 28 || x == 8;
                    level.setBlock(c.offset(x,y,z), wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
                BlockPos doorPos = c.offset(8,1,14);
                var block = blocks.get(which);
                var state = block.defaultBlockState();
                if (state.hasProperty(com.hbm.ntm.block.HorizontalMachineBlock.FACING))
                    state = state.setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, net.minecraft.core.Direction.EAST);
                level.setBlock(doorPos, state, 2);
                if (block instanceof com.hbm.ntm.block.GenericDoorBlock generic) {
                    for (BlockPos offset : generic.getMultiblockLayout(state, level, doorPos).offsets()) {
                        if (!offset.equals(BlockPos.ZERO)) level.setBlock(doorPos.offset(offset), Blocks.AIR.defaultBlockState(), 2);
                    }
                    check(com.hbm.ntm.multiblock.MultiblockHelper.fillOffsets(level, doorPos,
                            generic.getMultiblockLayout(state, level, doorPos).offsets()), "door fixture fills " + block);
                } else {
                    for (int y=1;y<=6;y++) {
                        level.setBlock(doorPos.above(y), ModBlocks.BLAST_DOOR_DUMMY.get().defaultBlockState(), 2);
                        ((com.hbm.ntm.blockentity.BlastDoorDummyBlockEntity)level.getBlockEntity(doorPos.above(y))).setCorePos(doorPos);
                    }
                }
                BlockPos a=c.offset(3,2,7), b=c.offset(13,2,7);
                level.setBlock(a,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
                level.setBlock(b,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
                BlockPos machinePos=c.offset(3,2,8);
                level.setBlock(machinePos,ModBlocks.MACHINE_PRECASS.get().defaultBlockState(),2);
                var first=(AirPurifierBlockEntity)level.getBlockEntity(a);
                var second=(AirPurifierBlockEntity)level.getBlockEntity(b);
                var left=manager.register(a,CleanroomBoundary.INSTANCE);
                var right=manager.register(b,CleanroomBoundary.INSTANCE);
                try {
                    CleanroomAsyncTestSupport.finish(manager,List.of(left,right));
                    check(left.status()==RoomStatus.SEALED && right.status()==RoomStatus.SEALED,"both closed spaces sealed "+block);
                    // Geometry fixture: scalar rates have separate natural-tick regressions.
                    left.purify(1); right.purify(1);
                    first.setPower(first.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(first); second.setPower(second.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(second);
                    CleanroomAsyncTestSupport.tick(level,first,second);
                    int combined=left.volume()+right.volume();
                    for(int cycle=0;cycle<2;cycle++) {
                        var door=level.getBlockEntity(doorPos);
                        if(door instanceof com.hbm.ntm.blockentity.GenericDoorBlockEntity generic) generic.open();
                        else check(((com.hbm.ntm.blockentity.BlastDoorBlockEntity)door).tryToggle(null),"blast opens");
                        check(!CleanroomEnvironment.isClean(level,a),"door proof does not authorize processing");
                        check(CleanroomEnvironment.isDoorRevalidating(level,a),"door proof is not confirmed contamination");
                        var inputs = new net.minecraftforge.items.ItemStackHandler(2);
                        inputs.setStackInSlot(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
                        var charge=new com.hbm.ntm.energy.HbmEnergyStorage(1000); charge.setPower(1000);
                        var paused=com.hbm.ntm.recipe.GenericMachineRecipeRuntime.update(level,probe.getMachine(),probe.getInternalName(),.5,
                                net.minecraft.world.item.ItemStack.EMPTY,charge,inputs,new int[]{0},new int[]{1},List.of(),List.of(),
                                com.hbm.ntm.recipe.GenericMachineRecipeRuntime.ProcessingFactors.normal(),true,1000,machinePos);
                        check(paused.progress()==.5 && !paused.didProcess() && charge.getPower()==1000,
                                "door proof preserves in-flight progress without energy use");
                        player.setPos(a.getCenter());
                        player.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("wafer_cpu").get()));
                        com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
                        check(player.getInventory().getItem(0).is(com.hbm.ntm.registry.ModItems.legacyItem("wafer_cpu").get()),
                                "door proof does not destroy carried wafer");
                        int ticks=door instanceof com.hbm.ntm.blockentity.GenericDoorBlockEntity generic ? generic.definition().timeToOpen()+1 : 101;
                        var ticker=((net.minecraft.world.level.block.EntityBlock)block).getTicker(level,state,door.getType());
                        for(int tick=0;tick<ticks;tick++) {
                            CleanroomAsyncTestSupport.advance(level,1);
                            tickDoor(ticker,level,doorPos,state,door);
                            manager.tick();
                        }
                        CleanroomAsyncTestSupport.finish(manager,List.of(left,right));
                        check(left.volume()==combined && right.volume()==combined,"opening adds no aperture volume "+block+" got="+left.volume()+" expected="+combined);
                        near(left.cleanlinessPercent(),100,"opening clean rooms preserves 100 "+block);
                        near(right.cleanlinessPercent(),100,"joined provider retains 100");
                        com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
                        check(player.getInventory().getItem(0).is(com.hbm.ntm.registry.ModItems.legacyItem("wafer_cpu").get()),
                                "verified door proof waits for paid tick without scrapping wafer");
                        CleanroomAsyncTestSupport.tick(level,first,second);
                        check(first.isRoomClean() && second.isRoomClean(),"fresh paid tick resumes authority");
                        if(door instanceof com.hbm.ntm.blockentity.GenericDoorBlockEntity generic) generic.close();
                        else check(((com.hbm.ntm.blockentity.BlastDoorBlockEntity)door).tryToggle(null),"blast closes");
                        for(int tick=0;tick<ticks;tick++) {
                            CleanroomAsyncTestSupport.advance(level,1);
                            tickDoor(ticker,level,doorPos,state,door);
                            manager.tick();
                        }
                        CleanroomAsyncTestSupport.finish(manager,List.of(left,right));
                        check(left.volume()+right.volume()==combined,"closing removes no aperture volume "+block);
                        near(left.cleanlinessPercent(),100,"closing preserves left100");
                        near(right.cleanlinessPercent(),100,"closing preserves right100");
                        CleanroomAsyncTestSupport.tick(level,first,second);
                    }
                    level.setBlock(c.offset(0,2,7),Blocks.AIR.defaultBlockState(),2);
                    check(!CleanroomEnvironment.isDoorRevalidating(level,a),"real breach overrides deferred door proof");
                    CleanroomAsyncTestSupport.advance(level,10);
                    near(left.cleanlinessPercent(),75,"real breach still loses 50pp per second");
                    com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
                    check(player.getInventory().getItem(0).is(com.hbm.ntm.registry.ModItems.legacyItem("wafer_scrapped").get()),
                            "confirmed breach still destroys carried wafer");
                    level.setBlock(c.offset(0,2,7),ModBlocks.CONCRETE.get().defaultBlockState(),2);
                    CleanroomAsyncTestSupport.finish(manager,List.of(left,right));
                    double mixed=(left.cleanlinessPercent()*left.volume()+right.cleanlinessPercent()*right.volume())/combined;
                    var mixDoor=level.getBlockEntity(doorPos);
                    if(mixDoor instanceof com.hbm.ntm.blockentity.GenericDoorBlockEntity generic) generic.open();
                    else check(((com.hbm.ntm.blockentity.BlastDoorBlockEntity)mixDoor).tryToggle(null),"blast joins unequal rooms");
                    var mixTicker=((net.minecraft.world.level.block.EntityBlock)block).getTicker(level,state,mixDoor.getType());
                    int mixTicks=mixDoor instanceof com.hbm.ntm.blockentity.GenericDoorBlockEntity generic ? generic.definition().timeToOpen()+1 : 101;
                    for(int tick=0;tick<mixTicks;tick++) {
                        CleanroomAsyncTestSupport.advance(level,1); tickDoor(mixTicker,level,doorPos,state,mixDoor); manager.tick();
                    }
                    CleanroomAsyncTestSupport.finish(manager,List.of(left,right));
                    near(left.cleanlinessPercent(),mixed,"unequal-room dilution remains physical without door surcharge");
                    near(right.cleanlinessPercent(),mixed,"unequal rooms share weighted mixture");
                } finally {
                    left.close(); right.close();
                    level.removeBlock(a,false); level.removeBlock(b,false);
                }
            }
            helper.succeed();
        } finally {
            player.getInventory().clearContent(); level.getRecipeManager().replaceRecipes(beforeRecipes);
            ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void tickDoor(net.minecraft.world.level.block.entity.BlockEntityTicker ticker, ServerLevel level,
            BlockPos pos, net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.block.entity.BlockEntity door) {
        ticker.tick(level,pos,state,door);
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static void near(double actual, double expected, String message) {
        check(Math.abs(actual - expected) < 1E-8, message + ": " + actual + " expected " + expected);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomPercentage", timeoutTicks = 1000000)
    public static void scalarLeakIsLazyExactAndHasNoWorldEffects(GameTestHelper helper) {
        int volume = 32 * 32 * 32;
        CleanroomState large = new CleanroomState(0, 0, false);
        for (int i = 1; i < 20 * volume; i++) large.add(.05 / volume, i);
        check(large.concentration(20 * volume - 1) < 1, "large room cannot qualify a tick early");
        large.add(.05 / volume, 20 * volume);
        check(large.concentration(20 * volume) == 1, "large room reaches exactly full after 20V contributions");
        CleanroomState almost = new CleanroomState(1 - 5e-13, 0, false);
        almost.add(1e-13, 1);
        check(almost.concentration(1) < 1, "genuine sub-full concentration never rounds to permission");
        CleanroomState state = new CleanroomState(1, 0, false);
        near(state.concentration(100), 1, "sealed state remains physical without power");
        state.leak(100);
        near(state.concentration(100), 1, "leak revokes immediately but does not instantly erase scalar");
        near(state.concentration(110), .75, "ten ticks lose25 percentage points");
        near(state.concentration(120), .5, "one second loses50 percentage points");
        near(state.add(1, 120), 0, "unverified state cannot recover");
        near(state.concentration(140), 0, "two seconds reach zero");
        near(state.concentration(Long.MAX_VALUE), 0, "clamped below");
        for (double invalid : new double[] {-1, 101, Double.NaN, Double.POSITIVE_INFINITY}) {
            boolean rejected = false;
            try { CleanroomEnvironment.meets(null, BlockPos.ZERO, invalid); }
            catch (IllegalArgumentException expected) { rejected = true; }
            check(rejected, "invalid threshold rejected");
        }
        check(!CleanroomEnvironment.meets(null, BlockPos.ZERO, 0), "zero threshold still needs environment");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPercentage", timeoutTicks = 1000000)
    public static void sharedPercentageScalesWithVolumeAndPaysPerDevice(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 2)) {
            check(room.volume() == 25, "two devices leave25 air cells");
            room.fuel();
            long before = room.units.get(0).getPower();
            room.ticks(20);
            for (var unit : room.units) {
                near(unit.cleanlinessPercent(), 8, "two devices each add4pp/s in25 cells");
                check(before - unit.getPower() == 10_000, "each device pays10000HE per second independent of volume");
            }
            double percent = room.units.get(0).cleanlinessPercent();
            long power = room.units.get(0).getPower();
            room.tickSameTime();
            near(room.units.get(0).cleanlinessPercent(), percent, "same tick cannot double contribute");
            check(power == room.units.get(0).getPower(), "same tick cannot double charge");
            near(CleanroomEnvironment.cleanlinessPercent(room.level, room.corner.offset(3, 1, 3)), 8, "position query shares scalar");
            check(CleanroomEnvironment.meets(room.level, room.units.get(1).getBlockPos(), 7.9), "custom threshold permits");
            check(!CleanroomEnvironment.isClean(room.level, room.units.get(0).getBlockPos()), "old recipe still needs100%");
            room.units.get(0).setPower(0);
            room.ticks(20);
            near(room.units.get(0).cleanlinessPercent(), 12, "only powered device contributes but both see same value");
            room.units.get(1).setPower(0);
            check(!CleanroomEnvironment.meets(room.level, room.units.get(0).getBlockPos(), 1), "last provider power loss immediately denies");
            room.ticks(20);
            near(room.units.get(0).cleanlinessPercent(), 12, "power loss does not erase physical scalar");
            room.fuel();
            room.ticks(1);
            near(room.units.get(0).cleanlinessPercent(), 12.4, "power resumes additive contributions");
            for (var unit : room.units) { unit.setPower(499); CleanroomAsyncTestSupport.supplyAir(unit); }
            room.ticks(1);
            near(room.units.get(0).cleanlinessPercent(), 12.4, "insufficient500HE payment cannot contribute");
            room.units.get(0).setPower(500); room.ticks(1);
            near(room.units.get(0).cleanlinessPercent(), 12.6, "exact payment contributes once");
            check(!CleanroomEnvironment.meets(room.level, room.units.get(0).getBlockPos(), 0), "zero remaining reserve immediately denies");
        }
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            room.fuel(); room.ticks(20);
            check(room.volume() == 26, "single device volume");
            near(room.units.get(0).cleanlinessPercent(), 100.0 / 26, "one cell per second in26-cell room");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPercentage", timeoutTicks = 1000000)
    public static void machinePercentageThresholdRequiresOptInAndServerThread(GameTestHelper helper) throws Exception {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            BlockPos pos = room.corner.offset(2, 2, 2);
            room.level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), 2);
            room.finish(); room.fuel(); room.ticks(50);
            var machine = room.level.getBlockEntity(pos);
            near(CleanroomEnvironment.cleanlinessPercent(room.level, pos), 10, "50ticks in25 cells reaches10%");
            var detached = machine.getType().create(pos, machine.getBlockState());
            detached.setLevel(room.level);
            check(!CleanroomEnvironment.permits(detached, 1)
                    && Double.isNaN(CleanroomEnvironment.verifiedCleanlinessFraction(detached)),
                    "detached reader cannot borrow an installed machine's position");
            check(java.util.concurrent.CompletableFuture.supplyAsync(() ->
                    Double.isNaN(CleanroomEnvironment.verifiedCleanlinessFraction(machine))
                    && !CleanroomEnvironment.permits(machine, 0)).get(), "worker machine query fails closed");
            var recorder = new com.hbm.ntm.cleanroom.CleanroomCycleMinimum();
            var corrupt = new net.minecraft.nbt.CompoundTag();
            corrupt.putBoolean("Active", true);
            recorder.load(corrupt);
            check(!recorder.active(), "missing minimum cannot restore an active cycle");
            for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -1, 1.1}) {
                corrupt.putDouble("Minimum", invalid);
                recorder.load(corrupt);
                check(!recorder.active(), "invalid minimum cannot manufacture valid progress");
            }
            corrupt.putDouble("Minimum", 0);
            recorder.load(corrupt);
            check(recorder.active() && recorder.minimumFraction() == 0, "a real zero remains a valid sample");
            check(CleanroomEnvironment.permits(machine, 9.9) && CleanroomEnvironment.permits(room.level, pos, 9.9), "reader accepts custom threshold through both APIs");
            check(!CleanroomEnvironment.permits(machine, true) && !CleanroomEnvironment.permits(machine, 10.1), "100% recipe and higher threshold remain denied");
            check(!CleanroomEnvironment.permits(room.level, room.units.get(0).getBlockPos(), 1), "ordinary nonreader cannot opt in implicitly");
            check(!java.util.concurrent.CompletableFuture.supplyAsync(() -> CleanroomEnvironment.meets(room.level, pos, 0)).get(), "worker query fails closed");
            room.handles.get(0).requestRescan();
            check(!CleanroomEnvironment.permits(machine, 0), "unverified geometry cannot authorize0 threshold");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPercentage", timeoutTicks = 1000000)
    public static void fullMaintenanceRoundsExactlyAndSyncsPercentage(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 2)) {
            room.suppliedTicks(250); //2 devices *250/(20*25)=100%
            near(room.units.get(0).cleanlinessPercent(), 100, "reaches exactly100 at specified capacity");
            room.fuel();
            room.ticks(20);
            for (var unit : room.units) check(unit.getPower() == AirPurifierBlockEntity.ENERGY_CAPACITY - 100,
                    "maintenance exactly100HE/s independent of volume");
            var unit = room.units.get(0);
            room.ticks(1);
            var saved = unit.saveWithoutMetadata();
            var copy = new AirPurifierBlockEntity(unit.getBlockPos(), unit.getBlockState());
            copy.load(saved);
            check(copy.getCompressedAirTank().getFill()==unit.getCompressedAirTank().getFill(), "air buffer persists");
            check(!copy.isRoomClean(), "loaded display never authorizes an unverified room");
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                unit.serializeLegacyBufPacket(buf); copy.deserializeLegacyBufPacket(buf);
                near(copy.cleanlinessPercent(), 100, "binary sync carries percentage");
                check(buf.readableBytes() == 0 && unit.getClientSyncTag().equals(copy.getClientSyncTag()), "sync transports all UI fields");
            } finally { buf.release(); }
            unit.setPower(0); room.units.get(1).setPower(0);
            check(!CleanroomEnvironment.isClean(room.level, unit.getBlockPos()), "full room immediately denies without power");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPercentage", timeoutTicks = 1000000)
    public static void miningPlacingMachinesAndBreakingShellRevalidateVolume(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            var level = room.level; var unit = room.units.get(0); var root = unit.getBlockPos();
            room.suppliedTicks(520);
            check(CleanroomEnvironment.isClean(level, root), "initial100%");
            BlockPos machine = room.corner.offset(2, 1, 2);
            level.setBlock(machine, Blocks.FURNACE.defaultBlockState(), 2);
            check(!CleanroomEnvironment.isClean(level, root), "placing machine immediately revokes until volume verified");
            near(unit.cleanlinessPercent(), 100, "placement does not erase scalar");
            room.finish(); check(room.volume() == 25 && room.handles.get(0).contains(machine), "machine occupies air but remains traversable room member");
            check(!CleanroomEnvironment.isClean(level, root), "new geometry requires fresh paid tick");
            room.ticks(1); check(unit.isRoomClean(), "sealed machine placement resumes");
            long revision = room.handles.get(0).revision();
            level.setBlock(machine, level.getBlockState(machine).setValue(net.minecraft.world.level.block.FurnaceBlock.LIT, true), 2);
            check(room.handles.get(0).revision() == revision && unit.isRoomClean(), "machine animation does not rescan");
            level.destroyBlock(machine, false);
            check(!unit.isRoomClean(), "mining machine revokes stale volume");
            room.finish(); check(room.volume() == 26, "mining machine restores air volume"); room.ticks(1);
            near(unit.cleanlinessPercent(), 100.0 * 25 / 26 + 5.0 / 26, "new air dilutes concentration before purification");
            double preLeak = unit.cleanlinessPercent();
            BlockPos wall = room.corner.offset(0, 2, 2);
            level.getChunkAt(wall).setBlockState(wall, Blocks.AIR.defaultBlockState(), false);
            check(!CleanroomEnvironment.meets(level, root, 0), "native shell removal immediately denies even0 threshold");
            near(unit.cleanlinessPercent(), preLeak, "loss begins at previous concentration");
            CleanroomAsyncTestSupport.advance(level, 10);
            near(CleanroomEnvironment.cleanlinessPercent(level, machine), preLeak - 25, "last membership reports decay");
            level.setBlock(wall, ModBlocks.CONCRETE.get().defaultBlockState(), 2);
            room.finish(); near(unit.cleanlinessPercent(), preLeak - 25, "reseal retains remaining value");
            room.ticks(1); near(unit.cleanlinessPercent(), preLeak - 25 + 5.0/26, "recovery uses volume-scaled fraction");
            level.setBlock(wall, Blocks.FURNACE.defaultBlockState(), 2); room.finish();
            check(room.handles.get(0).status() != RoomStatus.SEALED, "machine cannot replace shell");
            CleanroomAsyncTestSupport.advance(level, 40);
            near(unit.cleanlinessPercent(), 0, "persistent leak reaches zero");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPercentage", timeoutTicks = 1000000)
    public static void sharedProvidersSplitMergeJoinAndUnregisterSafely(GameTestHelper helper) {
        try (Fixture room = new Fixture(helper, 7, 5, 5, 2)) {
            room.fuel(); room.ticks(100);
            var first = room.units.get(0); var second = room.units.get(1);
            near(first.cleanlinessPercent(), second.cleanlinessPercent(), "initial shared state");
            room.handles.get(0).requestRescan();
            check(!room.handles.get(1).environmentVerified(), "shared state invalidation revalidates every peer"); room.finish();
            for (int y=1;y<4;y++) for(int z=1;z<4;z++) room.level.setBlock(room.corner.offset(3,y,z), ModBlocks.CONCRETE.get().defaultBlockState(),2);
            room.finish();
            check(!room.handles.get(0).contains(second.getBlockPos()), "partition separates geometry");
            second.setPower(0); double before = second.cleanlinessPercent(); room.ticks(20);
            near(second.cleanlinessPercent(), before, "split component no longer receives first contribution");
            check(first.cleanlinessPercent() > second.cleanlinessPercent(), "split independent scalars");
            double expectedMerged = (first.cleanlinessPercent() + second.cleanlinessPercent()) * room.handles.get(0).volume() / 43;
            var sample = CleanroomEnvironment.at(room.level, second.getBlockPos());
            near(sample.percent(), second.cleanlinessPercent(), "old first membership cannot leak into second sample");
            for (int y=1;y<4;y++) for(int z=1;z<4;z++) room.level.setBlock(room.corner.offset(3,y,z), Blocks.AIR.defaultBlockState(),2);
            room.finish();
            near(first.cleanlinessPercent(), expectedMerged, "merge weights known air and dilutes new air");
            near(second.cleanlinessPercent(), first.cleanlinessPercent(), "merged roots share same state again");
            first.setRemoved(); room.handles.get(0).close();
            check(room.handles.get(1).environmentVerified(), "unregistering provider alone does not vent physical room");
            room.handles.remove(0); room.units.remove(0);
            room.level.removeBlock(first.getBlockPos(), false); room.finish();
            // A new machine placed in the remaining room inherits, rather than resetting it.
            BlockPos extra = room.corner.offset(2, 1, 2);
            room.level.setBlock(extra, ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
            var joined = (AirPurifierBlockEntity) room.level.getBlockEntity(extra);
            room.units.add(joined); room.handles.add(room.manager.register(extra, CleanroomBoundary.INSTANCE)); room.finish();
            near(joined.cleanlinessPercent(), second.cleanlinessPercent(), "new provider inherits shared concentration");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "lithography", timeoutTicks = 400)
    public static void lithographyInventoryConvertsAllSensitiveMaterialsAndPreservesStacks(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.fromString("bc093a71-bffa-47db-b891-0944e9260910"), "LithographyTest"));
        player.setPos(helper.absolutePos(new BlockPos(2, 3, 2)).getCenter());
        var inventory = player.getInventory();
        inventory.clearContent();
        int sensitive = 0;
        try {
            check(com.hbm.ntm.registry.ModItems.PARTS_TAB_ITEMS.containsAll(com.hbm.ntm.registry.ModItems.LITHOGRAPHY_ITEMS), "all21 materials belong to HBM resources/parts tab");
            for (var registered : com.hbm.ntm.registry.ModItems.LITHOGRAPHY_ITEMS) {
                var item = registered.get();
                var stack = new net.minecraft.world.item.ItemStack(item, 37);
                stack.getOrCreateTag().putString("trace", "retain");
                inventory.setItem(12, stack); // Ordinary backpack, not selected hotbar.
                float hazard = com.hbm.ntm.radiation.HazardRegistry.getHazardLevel(stack,
                        com.hbm.ntm.radiation.HazardType.CLEANROOM_SENSITIVE);
                com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
                var result = inventory.getItem(12);
                if (hazard > 0) {
                    sensitive++;
                    check(result.is(com.hbm.ntm.registry.ModItems.legacyItem(hazard >= 2 ? "silicon_chip_scrapped" : "wafer_scrapped").get()), "correct scrap for " + registered.getId());
                } else check(result == stack, "exempt material must remain intact: " + registered.getId());
                check(result.getCount() == 37 && "retain".equals(result.getTag().getString("trace")), "count and NBT preserved");
            }
            check(sensitive == 15, "nine wafers and six dies registered");
            inventory.setItem(0, new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("wafer_cpu").get(), 64));
            inventory.offhand.set(0, new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("silicon_chip_cpu").get(), 18));
            inventory.setItem(2, new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("circuit_chip").get()));
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(inventory.getItem(0).is(com.hbm.ntm.registry.ModItems.legacyItem("wafer_scrapped").get()) && inventory.getItem(0).getCount() == 64, "hotbar whole stack");
            check(inventory.offhand.get(0).is(com.hbm.ntm.registry.ModItems.legacyItem("silicon_chip_scrapped").get()) && inventory.offhand.get(0).getCount() == 18, "offhand whole stack");
            check(inventory.getItem(2).is(com.hbm.ntm.registry.ModItems.legacyItem("circuit_chip").get()), "legacy packaged circuit remains intact");
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(inventory.getItem(0).getCount() == 64, "scrap is stable on repeated exposure");
        } finally { inventory.clearContent(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "lithography", timeoutTicks = 1000000)
    public static void lithographyRequiresFullVerifiedPoweredCleanroom(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.fromString("bc093a71-bffa-47db-b891-0944e9260911"), "LithographyRoom"));
        player.getInventory().clearContent();
        try (Fixture room = new Fixture(helper, 5, 5, 5, 1)) {
            player.setPos(room.corner.offset(2, 1, 2).getCenter());
            room.suppliedTicks(519);
            check(!CleanroomEnvironment.isClean(room.level, player.blockPosition()), "just below100 is insufficient");
            var wafer = com.hbm.ntm.registry.ModItems.legacyItem("wafer_cpu").get();
            var scrap = com.hbm.ntm.registry.ModItems.legacyItem("wafer_scrapped").get();
            player.getInventory().setItem(15, new net.minecraft.world.item.ItemStack(wafer));
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(player.getInventory().getItem(15).is(scrap), "below100 scraps");
            room.ticks(1);
            check(CleanroomEnvironment.isClean(room.level, player.blockPosition()), "exact100 authorizes");
            var landed = new net.minecraft.world.entity.item.ItemEntity(room.level,
                    player.getX(), player.getY(), player.getZ(), new net.minecraft.world.item.ItemStack(wafer, 9));
            landed.setOnGround(true);
            check(com.hbm.ntm.radiation.HazardExposureUtil.updateDroppedItem(landed)
                    && landed.getItem().is(scrap) && landed.getItem().getCount() == 9, "even100% cleanroom cannot protect landed wafer");
            for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new net.minecraft.world.item.ItemStack(wafer, 64));
            player.getInventory().offhand.set(0, new net.minecraft.world.item.ItemStack(wafer));
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(player.getInventory().items.stream().allMatch(s -> s.is(wafer)) && player.getOffhandItem().is(wafer), "full inventory survives at100");
            var chunk = new net.minecraft.world.level.ChunkPos(room.units.get(0).getBlockPos());
            SealedRoomManager.chunkUnloaded(room.level, chunk);
            try {
                CleanroomAsyncTestSupport.advance(room.level, 20);
                com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
                check(!CleanroomEnvironment.isClean(room.level, player.blockPosition()) && player.getOffhandItem().is(wafer),
                        "waiting for chunks cannot process or destroy material");
            } finally { SealedRoomManager.chunkLoaded(room.level, chunk); }
            room.finish();
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(player.getOffhandItem().is(wafer), "waiting for first paid tick preserves carried material");
            room.ticks(1);
            check(!CleanroomEnvironment.isRevalidating(room.level, player.blockPosition()), "payment ends deferral");
            com.hbm.hazard.HazardSystem.applyHazards(player.getInventory().getItem(15), player);
            check(player.getInventory().getItem(15).is(wafer), "legacy facade recognizes cleanroom hazard without losing safe stack");
            double[] timings = new double[512];
            for (int i = -128; i < timings.length; i++) {
                long start = System.nanoTime();
                com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
                if (i >= 0) timings[i] = (System.nanoTime() - start) / 1_000_000.0;
            }
            java.util.Arrays.sort(timings);
            HbmNtm.LOGGER.info("Lithography full36+offhand inventory exposure ms p50={} p95={} p99={} max={}",
                    timings[256], timings[486], timings[506], timings[511]);
            room.units.get(0).setPower(0);
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(player.getInventory().items.stream().allMatch(s -> s.is(scrap)), "power loss denies on next pass, no stale cache");
            room.fuel(); room.ticks(1);
            player.getInventory().setItem(15, new net.minecraft.world.item.ItemStack(wafer));
            room.handles.get(0).requestRescan();
            com.hbm.ntm.radiation.HazardExposureUtil.updatePlayerInventory(player);
            check(player.getInventory().getItem(15).is(scrap), "unverified geometry immediately denies");
        } finally { player.getInventory().clearContent(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "lithography", timeoutTicks = 200)
    public static void lithographyNaturalLandingUsesExistingHazardTracker(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 3, 3));
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("silicon_chip_cpu").get(), 23);
        stack.getOrCreateTag().putString("trace", "drop");
        var dropped = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, stack);
        dropped.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        dropped.setPickUpDelay(200);
        level.addFreshEntity(dropped);
        check(!com.hbm.ntm.radiation.HazardExposureUtil.updateDroppedItem(dropped) && dropped.getItem() == stack, "airborne item stays intact");
        helper.runAtTickTime(30, () -> {
            check(dropped.onGround(), "actual entity physics landed");
            check(dropped.getItem().is(com.hbm.ntm.registry.ModItems.legacyItem("silicon_chip_scrapped").get()), "existing tracker scraps landed die");
            check(dropped.getItem().getCount() == 23 && "drop".equals(dropped.getItem().getTag().getString("trace")), "landing preserves count/NBT");
            dropped.discard();
            helper.succeed();
        });
    }

    static final class Fixture implements AutoCloseable {
        final ServerLevel level; final BlockPos corner; final SealedRoomManager manager; final long oldTime;
        final List<AirPurifierBlockEntity> units = new ArrayList<>();
        final List<SealedRoomManager.Handle> handles = new ArrayList<>();
        Fixture(GameTestHelper helper, int sx, int sy, int sz, int providers) {
            level = helper.getLevel(); oldTime = level.getGameTime(); corner = helper.absolutePos(new BlockPos(1, 2, 1)); manager = SealedRoomManager.get(level);
            for(int x=0;x<sx;x++) for(int y=0;y<sy;y++) for(int z=0;z<sz;z++) {
                boolean wall=x==0||y==0||z==0||x==sx-1||y==sy-1||z==sz-1;
                level.setBlock(corner.offset(x,y,z), wall?ModBlocks.CONCRETE.get().defaultBlockState():Blocks.AIR.defaultBlockState(),2);
            }
            for(int i=0;i<providers;i++) {
                BlockPos pos=corner.offset(i==0?1:sx-2,2,2);
                level.setBlock(pos,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
                units.add((AirPurifierBlockEntity)level.getBlockEntity(pos)); handles.add(manager.register(pos,CleanroomBoundary.INSTANCE));
            }
            finish(); check(handles.stream().allMatch(h->h.status()==RoomStatus.SEALED),"fixture sealed");
        }
        int volume() { return handles.get(0).volume(); }
        void finish() { CleanroomAsyncTestSupport.finish(manager,handles); }
        void fuel() { for(var unit:units) { unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit); } }
        void ticks(int count) { for(int i=0;i<count;i++) CleanroomAsyncTestSupport.tick(level,units.toArray(AirPurifierBlockEntity[]::new)); }
        void suppliedTicks(int count) {
            var providers = units.toArray(AirPurifierBlockEntity[]::new);
            for (int i = 0; i < count; i++) {
                for (var unit : providers) unit.setPower(unit.getMaxPower());
                CleanroomAsyncTestSupport.tick(level, providers);
            }
        }
        void tickSameTime() { for(var unit:units) AirPurifierBlockEntity.serverTick(level,unit.getBlockPos(),unit.getBlockState(),unit); }
        @Override public void close() { handles.forEach(SealedRoomManager.Handle::close); for(var unit:units) level.removeBlock(unit.getBlockPos(),false); ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime); }
    }
}
