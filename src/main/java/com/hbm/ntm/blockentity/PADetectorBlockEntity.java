package com.hbm.ntm.blockentity;

import com.hbm.saveddata.satellites.SatelliteDetector;
import com.hbm.saveddata.satellites.SatelliteDetector.BurstIntensity;
import com.hbm.saveddata.satellites.SatelliteRayScan;
import com.hbm.saveddata.satellites.SatelliteRayScan.RayEvent;
import com.hbm.ntm.block.ParticleAcceleratorBlock;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.recipe.ParticleAcceleratorRecipeRegistry;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.AchievementHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

public class PADetectorBlockEntity extends PABlockEntity implements PAParticleUser {
    public static final int SLOT_CONTAINER_1 = 1;
    public static final int SLOT_CONTAINER_2 = 2;
    public static final int SLOT_OUTPUT_1 = 3;
    public static final int SLOT_OUTPUT_2 = 4;
    public static final long USAGE = 1_000_000L;
    public static final long MAX_POWER = 10_000_000L;
    private static final Map<Direction, PortLayout> PORTS = horizontalPorts(PADetectorBlockEntity::createPorts);

    public PADetectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PA_DETECTOR.get(), pos, state, ParticleAcceleratorBlock.Variant.DETECTOR,
                5, MAX_POWER);
    }

    @Override
    public long getUsage() {
        return USAGE;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return super.isItemValid(slot, stack) || slot == SLOT_CONTAINER_1 || slot == SLOT_CONTAINER_2;
    }

    @Override
    protected PortLayout portLayout() {
        return PORTS.get(facing());
    }

    private static List<FluidPort> createPorts(Direction facing) {
        Direction side = facing.getClockWise();
        Direction out = side.getOpposite();
        BlockPos far = rel(side, -5);
        return List.of(
                fluidPort(far, out),
                fluidPort(far.above(), out),
                fluidPort(far.below(), out),
                fluidPort(far.offset(rel(facing, 1)), out),
                fluidPort(far.offset(rel(facing, -1)), out));
    }

    @Override
    public boolean canParticleEnter(PASourceBlockEntity.Particle particle, Direction dir, BlockPos entryPos) {
        Direction beam = beamSide(facing());
        return worldPosition.relative(beam.getOpposite(), 4).equals(entryPos) && beam == dir;
    }

    @Override
    public void onParticleEnter(PASourceBlockEntity.Particle particle, Direction dir) {
        // Source consumes the particle before validation. A matching recipe
        // reports SUCCESS even when full outputs prevent its product writes.
        particle.invalidate();
        if (particle.defocus() > 0) {
            particle.crash(PASourceBlockEntity.PAState.CRASH_DEFOCUS);
            return;
        }
        if (getPower() < USAGE) {
            particle.crash(PASourceBlockEntity.PAState.CRASH_NOPOWER);
            return;
        }
        if (!isCool()) {
            particle.crash(PASourceBlockEntity.PAState.CRASH_NOCOOL);
            return;
        }
        setPower(getPower() - USAGE);

        ParticleAcceleratorRecipeRegistry.Recipe recipe =
                ParticleAcceleratorRecipeRegistry.getOutput(level, particle.input1(), particle.input2());
        if (recipe == null) {
            particle.crash(PASourceBlockEntity.PAState.CRASH_NORECIPE);
            return;
        }
        if (particle.momentum() < recipe.momentum()) {
            particle.crash(PASourceBlockEntity.PAState.CRASH_UNDERSPEED);
            return;
        }
        ItemStack output1 = recipe.output1Stack();
        ItemStack output2 = recipe.output2Stack();
        if (canAccept(recipe)) {
            consumeOutputContainer(SLOT_CONTAINER_1, output1);
            consumeOutputContainer(SLOT_CONTAINER_2, output2);
            addOutput(SLOT_OUTPUT_1, output1);
            addOutput(SLOT_OUTPUT_2, output2);
        }
        if (output1.is(ModItems.PARTICLE_DIGAMMA.get()) || output2.is(ModItems.PARTICLE_DIGAMMA.get())) {
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
                    AABB.ofSize(Vec3.atCenterOf(worldPosition), 200.0D, 100.0D, 200.0D))) {
                AchievementHandler.award(player, AchievementHandler.OMEGA12);
            }
        }
        SatelliteDetector.reportEvent(level, SatelliteDetector.DURATION_MEDIUM, BurstIntensity.MEDIUM,
                worldPosition.getX(), worldPosition.getZ());
        SatelliteRayScan.reportEvent(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                RayEvent.INFO_PARTICLE, 600);
        particle.crash(PASourceBlockEntity.PAState.SUCCESS);
        setChanged();
    }

    public boolean canAccept(ParticleAcceleratorRecipeRegistry.Recipe recipe) {
        ItemStack output1 = recipe.output1Stack();
        ItemStack output2 = recipe.output2Stack();
        return canFit(SLOT_OUTPUT_1, output1) && canFit(SLOT_OUTPUT_2, output2)
                && hasMatchingContainer(SLOT_CONTAINER_1, output1)
                && hasMatchingContainer(SLOT_CONTAINER_2, output2);
    }

    private boolean canFit(int slot, ItemStack output) {
        if (output.isEmpty()) {
            return true;
        }
        ItemStack current = items.getStackInSlot(slot);
        return current.isEmpty() || com.hbm.ntm.util.LegacyPatternMatcher.matchesLegacyExact(current, output)
                && current.getCount() + output.getCount() <= current.getMaxStackSize();
    }

    private boolean hasMatchingContainer(int slot, ItemStack output) {
        if (output.isEmpty() || !output.hasCraftingRemainingItem()) {
            return true;
        }
        ItemStack expected = output.getCraftingRemainingItem();
        ItemStack current = items.getStackInSlot(slot);
        return !expected.isEmpty() && com.hbm.ntm.util.LegacyPatternMatcher.matchesLegacyExact(current, expected);
    }

    private void consumeOutputContainer(int slot, ItemStack output) {
        if (!output.isEmpty() && output.hasCraftingRemainingItem()) {
            items.extractItem(slot, 1, false);
        }
    }

    private void addOutput(int slot, ItemStack output) {
        if (output.isEmpty()) {
            return;
        }
        ItemStack current = items.getStackInSlot(slot);
        if (current.isEmpty()) {
            items.setStackInSlot(slot, output.copy());
        } else if (com.hbm.ntm.util.LegacyPatternMatcher.matchesLegacyExact(current, output)) {
            current.grow(output.getCount());
        }
    }

    @Override
    public BlockPos getParticleExitPos(PASourceBlockEntity.Particle particle) {
        return null;
    }
}
