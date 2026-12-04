package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import com.hbm.ntm.blockentity.TurbofanBlockEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Actual server entity regressions for the 1.7.10 turbofan contract. */
@PrefixGameTestTemplate(false)
public final class TurbofanGameTests {
    private TurbofanGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(TurbofanGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "turbofanRuntime")
    public static void airflowAndAfterburnerFollowModelInAllFacings(GameTestHelper helper) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            TurbofanBlockEntity turbine = turbofan(helper, facing);
            // Independent reference: RenderTurbofan transforms the OBJ's +Z intake.
            var block = (LegacyVisibleMultiblockMachineBlock) turbine.getBlockState().getBlock();
            double angle = Math.toRadians(block.definition().yRotation(turbine.getBlockState()));
            Vec3 axis = new Vec3(Math.rint(Math.sin(angle)), 0, Math.rint(Math.cos(angle)));
            Pig intake = pig(helper, turbine, axis.scale(6));
            Pig exhaust = pig(helper, turbine, axis.scale(-6));
            Pig side = pig(helper, turbine, new Vec3(axis.z * 6, 0, -axis.x * 6));
            turbine.getItems().setStackInSlot(TurbofanBlockEntity.SLOT_AFTERBURN,
                    new ItemStack(ModItems.UPGRADE_AFTERBURN_1.get()));
            tick(helper, turbine);
            assertMotion(intake, axis.scale(-0.2), facing + " intake");
            assertMotion(exhaust, axis.scale(-0.2), facing + " exhaust");
            assertMotion(side, Vec3.ZERO, facing + " side");
            equal(false, intake.isOnFire(), facing + " intake must not burn");
            equal(true, exhaust.isOnFire(), facing + " afterburner exhaust burns");
            equal(100, exhaust.getRemainingFireTicks(), "exhaust sets five seconds of fire");
            equal(5.0F, exhaust.getHealth(), "exhaust deals five onFire damage");
            equal(false, side.isOnFire(), facing + " side must not burn");
            equal(0, turbine.getBloodTank().getFill(), "exhaust damage does not collect blood");
            Pig bladeVictim = pig(helper, turbine, axis.scale(3.6));
            tick(helper, turbine);
            equal(false, bladeVictim.isAlive(), facing + " model intake blade kills");
            equal(50, turbine.getBloodTank().getFill(), facing + " model intake kill collects blood");
            bladeVictim.discard();
            intake.discard();
            exhaust.discard();
            side.discard();
            helper.getLevel().removeBlock(turbine.getBlockPos(), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "turbofanRuntime")
    public static void bladeKillsCollectOnceClampAndPersistBlood(GameTestHelper helper) {
        TurbofanBlockEntity turbine = turbofan(helper, Direction.EAST);
        Pig victim = pig(helper, turbine, new Vec3(0, 0, 3.6));
        tick(helper, turbine);
        equal(false, victim.isAlive(), "intake blade kills a living mob");
        equal(50, turbine.getBloodTank().getFill(), "one blade kill collects 50mB");
        equal(true, turbine.showsBlood(), "kill reveals blood gauge");
        tick(helper, turbine);
        equal(50, turbine.getBloodTank().getFill(), "corpse cannot be harvested twice");
        victim.discard();

        turbine.getBloodTank().setFill(23_980);
        Pig lastVictim = pig(helper, turbine, new Vec3(0, 0, 3.6));
        tick(helper, turbine);
        equal(false, lastVictim.isAlive(), "full tank does not disable blades");
        equal(24_000, turbine.getBloodTank().getFill(), "blood clamps to capacity");
        var restored = new TurbofanBlockEntity(turbine.getBlockPos(), turbine.getBlockState());
        restored.load(turbine.saveWithoutMetadata());
        equal(24_000, restored.getBloodTank().getFill(), "blood survives save/load");
        equal(HbmFluids.BLOOD, restored.getBloodTank().getTankType(), "persisted fluid is BLOOD");
        equal(true, restored.showsBlood(), "blood gauge survives save/load");
        var clientState = new TurbofanBlockEntity(turbine.getBlockPos(), turbine.getBlockState());
        clientState.handleClientSyncTag(turbine.getUpdateTag());
        equal(24_000, clientState.getBloodTank().getFill(), "chunk update carries blood");
        equal(true, clientState.showsBlood(), "chunk update carries blood gauge");
        FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            turbine.serializeLegacyBufPacket(wire);
            restored.deserializeLegacyBufPacket(wire);
            equal(24_000, restored.getBloodTank().getFill(), "blood reaches client binary state");
            equal(true, restored.showsBlood(), "blood gauge reaches client binary state");
            equal(0, wire.readableBytes(), "binary sync consumes complete packet");
        } finally {
            wire.release();
            lastVictim.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "turbofanRuntime")
    public static void upgradeFuelAndStopBoundaries(GameTestHelper helper) {
        TurbofanBlockEntity turbine = turbofan(helper, Direction.EAST);
        ItemStack[] upgrades = {ItemStack.EMPTY, new ItemStack(ModItems.UPGRADE_AFTERBURN_1.get()),
                new ItemStack(ModItems.UPGRADE_AFTERBURN_2.get()), new ItemStack(ModItems.UPGRADE_AFTERBURN_3.get())};
        for (int tier = 0; tier < upgrades.length; tier++) {
            turbine.getItems().setStackInSlot(TurbofanBlockEntity.SLOT_AFTERBURN, upgrades[tier]);
            turbine.getFuelTank().setFill(100);
            Pig exhaust = pig(helper, turbine, new Vec3(0, 0, -6));
            tick(helper, turbine);
            equal(tier, turbine.getAfterburner(), "afterburn upgrade tier");
            equal(99 - tier, turbine.getFuelTank().getFill(), "fuel consumption scales with tier");
            equal(tier > 0, exhaust.isOnFire(), "only afterburner ignites exhaust");
            exhaust.discard();
        }
        Pig intake = pig(helper, turbine, new Vec3(0, 0, 6));
        turbine.getFuelTank().setFill(0);
        tick(helper, turbine);
        equal(false, turbine.wasOn(), "empty fuel stops running flag");
        assertMotion(intake, Vec3.ZERO, "empty fuel stops suction");
        turbine.getFuelTank().setFill(100);
        BlockPos signal = turbine.getBlockPos().east(3);
        helper.getLevel().setBlockAndUpdate(signal, Blocks.REDSTONE_BLOCK.defaultBlockState());
        tick(helper, turbine);
        equal(100, turbine.getFuelTank().getFill(), "powered connector stops fuel consumption");
        assertMotion(intake, Vec3.ZERO, "redstone stops suction");
        helper.getLevel().removeBlock(signal, false);
        turbine.setPower(TurbofanBlockEntity.MAX_POWER);
        tick(helper, turbine);
        assertMotion(intake, new Vec3(0, 0, -0.2), "full energy buffer retains suction");
        intake.discard();
        helper.succeed();
    }

    private static TurbofanBlockEntity turbofan(GameTestHelper helper, Direction facing) {
        BlockPos pos = helper.absolutePos(new BlockPos(24, 4, 16));
        helper.getLevel().setBlockAndUpdate(pos, ModBlocks.MACHINE_TURBOFAN.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, facing));
        var turbine = (TurbofanBlockEntity) helper.getLevel().getBlockEntity(pos);
        turbine.getFuelTank().setFill(100);
        return turbine;
    }

    private static Pig pig(GameTestHelper helper, TurbofanBlockEntity turbine, Vec3 offset) {
        Pig pig = EntityType.PIG.create(helper.getLevel());
        Vec3 position = Vec3.atBottomCenterOf(turbine.getBlockPos()).add(offset).add(0, 0.1, 0);
        pig.setPos(position);
        pig.setNoAi(true);
        pig.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(pig);
        return pig;
    }

    private static void tick(GameTestHelper helper, TurbofanBlockEntity turbine) {
        TurbofanBlockEntity.serverTick(helper.getLevel(), turbine.getBlockPos(), turbine.getBlockState(), turbine);
    }

    private static void assertMotion(Pig pig, Vec3 expected, String message) {
        if (pig.getDeltaMovement().distanceToSqr(expected) > 1.0E-12) {
            throw new AssertionError(message + ": expected " + expected + ", got " + pig.getDeltaMovement());
        }
    }

    private static void equal(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }
}
