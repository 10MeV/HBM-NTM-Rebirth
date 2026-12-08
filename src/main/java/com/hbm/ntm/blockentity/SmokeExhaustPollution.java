package com.hbm.ntm.blockentity;

import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.FluidReleaseType;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.PollutingFluidTrait;
import com.hbm.ntm.fluid.trait.PollutingFluidTrait.PollutionKind;
import com.hbm.ntm.pollution.PollutionManager;
import com.hbm.ntm.pollution.PollutionType;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

final class SmokeExhaustPollution {
    static final FluidType[] SMOKES = {
            HbmFluids.SMOKE,
            HbmFluids.SMOKE_LEADED,
            HbmFluids.SMOKE_POISON
    };

    static boolean isSmoke(FluidType type) {
        return type == HbmFluids.SMOKE || type == HbmFluids.SMOKE_LEADED || type == HbmFluids.SMOKE_POISON;
    }

    static void pollute(Level level, BlockPos pos, FluidType type, long amountMb) {
        pollute(level, pos, type, amountMb, 1.0D);
    }

    static void pollute(Level level, BlockPos pos, FluidType type, long amountMb, double multiplier) {
        PollutionType pollutionType = toPollutionType(type);
        if (pollutionType == null || level == null || pos == null
                || !Double.isFinite(multiplier) || multiplier < 0.0D) {
            return;
        }
        // TileEntityChimneyBase uses `long fluid; fluid *= getPollutionMod()`:
        // Java narrows to long before the legacy float division, even for tiny transfers.
        long emittedMb = (long) (amountMb * multiplier);
        PollutionManager.incrementPollution(level, pos, pollutionType, emittedMb / 100.0F);
    }

    static boolean polluteBuffered(Level level, BlockPos pos, HbmFluidTank tank, PollutionType type, float amount) {
        return polluteBuffered(level, pos, tank, type, amount, true);
    }

    static boolean polluteBuffered(Level level, BlockPos pos, HbmFluidTank tank, PollutionType type, float amount,
            boolean playHiss) {
        FluidType smokeType = toSmokeType(type);
        if (smokeType == null || tank == null || amount <= 0.0F || !Float.isFinite(amount)) {
            return false;
        }
        int fluidAmount = (int) Math.ceil(amount * 100.0F);
        int accepted = tank.fill(smokeType, fluidAmount, 0, false);
        int overflow = fluidAmount - accepted;
        if (overflow > 0) {
            if (level != null && pos != null) {
                PollutionManager.incrementPollution(level, pos, type, overflow / 100.0F);
                if (playHiss) {
                    playOverflowHiss(level, pos);
                }
            }
            return true;
        }
        return false;
    }

    static boolean polluteBuffered(Level level, BlockPos pos, HbmFluidTank sootTank, HbmFluidTank heavyMetalTank,
            HbmFluidTank poisonTank, FluidType fluid, FluidReleaseType release, float ignoredAmountMb) {
        FluidType type = fluid == null ? HbmFluids.NONE : fluid;
        if (type == HbmFluids.NONE || release == FluidReleaseType.VOID) {
            return false;
        }
        PollutingFluidTrait trait = type.getTrait(PollutingFluidTrait.class);
        if (trait == null) {
            return false;
        }

        Map<PollutionKind, Float> source = release == FluidReleaseType.BURN
                ? trait.getBurnPollution()
                : trait.getReleasePollution();
        boolean overflowed = false;
        for (Map.Entry<PollutionKind, Float> entry : source.entrySet()) {
            PollutionType pollutionType = entry.getKey().pollutionType();
            HbmFluidTank tank = tankFor(pollutionType, sootTank, heavyMetalTank, poisonTank);
            overflowed |= polluteBuffered(level, pos, tank, pollutionType, entry.getValue());
        }
        return overflowed;
    }

    private static PollutionType toPollutionType(FluidType type) {
        if (type == HbmFluids.SMOKE) {
            return PollutionType.SOOT;
        }
        if (type == HbmFluids.SMOKE_LEADED) {
            return PollutionType.HEAVYMETAL;
        }
        if (type == HbmFluids.SMOKE_POISON) {
            return PollutionType.POISON;
        }
        return null;
    }

    private static FluidType toSmokeType(PollutionType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case SOOT -> HbmFluids.SMOKE;
            case HEAVYMETAL -> HbmFluids.SMOKE_LEADED;
            // TileEntityMachinePolluting's final ternary branch handled every
            // non-soot/non-heavy-metal type through smoke_poison.  Preserve
            // that legacy fallback for dynamically configured FALLOUT traits.
            case POISON, FALLOUT -> HbmFluids.SMOKE_POISON;
        };
    }

    private static HbmFluidTank tankFor(PollutionType type, HbmFluidTank sootTank, HbmFluidTank heavyMetalTank,
            HbmFluidTank poisonTank) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case SOOT -> sootTank;
            case HEAVYMETAL -> heavyMetalTank;
            // Matches the old `type == SOOT ? ... : type == HEAVYMETAL ? ...
            // : smoke_poison` selection exactly.
            case POISON, FALLOUT -> poisonTank;
        };
    }

    private static void playOverflowHiss(Level level, BlockPos pos) {
        if (level.random.nextInt(3) == 0) {
            level.playSound(null, pos.getX(), pos.getY(), pos.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.1F, 1.5F);
        }
    }

    private SmokeExhaustPollution() {
    }
}
