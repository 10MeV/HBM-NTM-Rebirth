package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.config.SteamTurbineConfig;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmGeneratedEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.HbmTurbineConversion;
import com.hbm.ntm.fluid.trait.CoolableFluidTrait;
import com.hbm.ntm.fluid.trait.CoolableFluidTrait.CoolingType;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class IndustrialSteamTurbineBlockEntity extends LegacySteamTurbineBlockEntity implements RORValueProvider {
    private static final String[] SPIN_BLOCKS = new String[] {"▖ ", "▘ ", " ▘", " ▖"};
    private static final double CONSUMPTION_PERCENT = 0.2D;
    private static final double FLYWHEEL_MAX_ENERGY = 50_000_000D;

    private double spin;
    private double rotor;
    private double lastRotor;
    private long lastPowerTarget;
    private long flywheelEnergy;
    private long maxPowerTarget;
    private Object audioLoop;
    private final float audioDesync;
    private final RORDispatcher ror;

    public IndustrialSteamTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INDUSTRIAL_STEAM_TURBINE.get(), pos, state, new HbmGeneratedEnergyStorage(),
                SteamTurbineConfig.industrialInputTankSize(), SteamTurbineConfig.industrialOutputTankSize());
        this.audioDesync = new Random(pos.asLong()).nextFloat() * 0.05F;
        this.ror = RORDispatcher.builder()
                .value("output", () -> Long.toString(lastPowerTarget))
                .value("flywheel", () -> Integer.toString((int) (spin * 100.0D)))
                .build();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, IndustrialSteamTurbineBlockEntity turbine) {
        tickTurbine(level, pos, state, turbine);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, IndustrialSteamTurbineBlockEntity turbine) {
        turbine.lastRotor = turbine.rotor;
        if (!LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            double speed = turbine.spin >= 0.5D ? 30.0D : Math.sqrt(Math.max(0.0D, turbine.spin) * 2.0D) * 30.0D;
            turbine.rotor += speed;
            if (turbine.rotor >= 360.0D) {
                turbine.lastRotor -= 360.0D;
                turbine.rotor -= 360.0D;
            }
        }
        turbine.updateAudioLoop();
    }

    @Override
    protected double getEfficiency() {
        return SteamTurbineConfig.industrialEfficiency();
    }

    @Override
    protected double getConsumptionPercent() {
        return CONSUMPTION_PERCENT;
    }

    @Override
    protected void applyGeneratedPower(long power) {
        // TileEntityTurbineBase only invokes generatePower after an actual conversion.
        if (getLastInputUsed() > 0) {
            maxPowerTarget = HbmTurbineConversion.previewMaxPowerForPercent(inputTank, getEfficiency(),
                    CONSUMPTION_PERCENT);
        }
        if (power > 0L) {
            flywheelEnergy = Math.min(Long.MAX_VALUE - power, flywheelEnergy) + power;
        }
    }

    @Override
    protected void normalizeConfigState() {
        normalizeTankCapacity(resizedCapacity(SteamTurbineConfig.industrialInputTankSize(), inputTank.getTankType()),
                resizedCapacity(SteamTurbineConfig.industrialOutputTankSize(), inputTank.getTankType()));
    }

    @Override
    protected void afterTurbineTick() {
        spin = Math.max(0.0D, flywheelEnergy / FLYWHEEL_MAX_ENERGY);
        lastPowerTarget = Math.min((long) (Math.max(spin, 0.05D) * maxPowerTarget), flywheelEnergy);
        flywheelEnergy -= lastPowerTarget;
        energy.setPower(lastPowerTarget);
    }

    public void onLeverPull() {
        FluidType type = inputTank.getTankType();
        if (type == HbmFluids.STEAM) {
            inputTank.setTankType(HbmFluids.HOTSTEAM);
            outputTank.setTankType(HbmFluids.STEAM);
        } else if (type == HbmFluids.HOTSTEAM) {
            inputTank.setTankType(HbmFluids.SUPERHOTSTEAM);
            outputTank.setTankType(HbmFluids.HOTSTEAM);
        } else if (type == HbmFluids.SUPERHOTSTEAM) {
            inputTank.setTankType(HbmFluids.ULTRAHOTSTEAM);
            outputTank.setTankType(HbmFluids.SUPERHOTSTEAM);
        } else {
            inputTank.setTankType(HbmFluids.STEAM);
            outputTank.setTankType(HbmFluids.SPENTSTEAM);
        }
        normalizeConfigState();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    public double getSpin() {
        return spin;
    }

    public double getRotor() {
        return rotor;
    }

    public double getLastRotor() {
        return lastRotor;
    }

    public long getLastPowerTarget() {
        return lastPowerTarget;
    }

    public long getFlywheelEnergy() {
        return flywheelEnergy;
    }

    public long getMaxPowerTarget() {
        return maxPowerTarget;
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putLong("lastPowerTarget", Math.max(0L, lastPowerTarget));
        tag.putDouble("spin", Math.max(0.0D, spin));
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains("lastPowerTarget")) {
            lastPowerTarget = Math.max(0L, tag.getLong("lastPowerTarget"));
            energy.setPower(lastPowerTarget);
        }
        if (tag.contains("spin")) {
            spin = Math.max(0.0D, tag.getDouble("spin"));
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntityTurbineBase#serialize, then TileEntityMachineIndustrialTurbine#serialize.
        writeLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.write(data, inputTank);
        LegacyFluidTankPacket.write(data, outputTank);
        // The legacy powerBuffer is captured before output transfer.  It is the
        // value printed by MachineIndustrialTurbine#printHook, not the remaining
        // storage after the modern port transfer has run.
        data.writeLong(Math.max(0L, lastPowerTarget));
        data.writeDouble(spin);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.read(data, inputTank);
        LegacyFluidTankPacket.read(data, outputTank);
        lastPowerTarget = Math.max(0L, data.readLong());
        energy.setPower(lastPowerTarget);
        spin = Math.max(0.0D, data.readDouble());
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        super.provideExtraInfo(data);
        data.putDouble(CompatEnergyControl.D_OUTPUT_TARGET_HE, lastPowerTarget);
        data.putDouble(CompatEnergyControl.D_TURBINE_PERCENT, spin * 100.0D);
        data.putLong("flywheelEnergy", flywheelEnergy);
        data.putLong("maxPowerTarget", maxPowerTarget);
    }

    private void updateAudioLoop() {
        double spinNum = Math.min(1.0D, Math.max(0.0D, spin) * 2.0D);
        audioLoop = LegacyMachineAudioBridge.updateLoop(audioLoop, this, "hbm:block.largeTurbineRunning",
                spin > 0.0D, Math.nextUp(35.0D), 20.0F,
                getVolume((float) (0.25D + spinNum * 0.75D)),
                (float) (0.5D + spinNum * 0.5D) + audioDesync);
    }

    private static int resizedCapacity(int baseCapacity, FluidType type) {
        int divisor = steamCompressionDivisor(type);
        return Math.max(1, baseCapacity / divisor);
    }

    private static int steamCompressionDivisor(FluidType type) {
        // Modern balance: both fluid buffers and their 20%-of-fill throughput
        // shrink by five per steam grade (see 2026-12-13 balance record).
        if (type == HbmFluids.HOTSTEAM) {
            return 5;
        }
        if (type == HbmFluids.SUPERHOTSTEAM) {
            return 25;
        }
        if (type == HbmFluids.ULTRAHOTSTEAM) {
            return 125;
        }
        return 1;
    }

    @Override
    public String[] getFunctionInfo() {
        return ror.getFunctionInfo();
    }

    @Override
    public String provideRORValue(String name) {
        return ror.provideValue(name);
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        int spinner = lastPowerTarget <= 0L ? 0 : (int) ((level.getGameTime() / 4L) % 4L);
        int spinPercent = (int) Math.round(spin * 100.0D);
        FluidType inputType = inputTank.getTankType();
        CoolableFluidTrait trait = inputType.getTrait(CoolableFluidTrait.class);
        FluidType outputType = trait != null && trait.getEfficiency(CoolingType.TURBINE) > 0.0D
                ? trait.getCoolsTo()
                : HbmFluids.NONE;
        return LegacyLookOverlay.forBlock(this, List.of(
                LegacyLookOverlayLines.groupedCompactTank(true, inputTank),
                LegacyLookOverlayLines.groupedCompactTank(false, outputType, outputTank.getFill(),
                        outputTank.getMaxFill()),
                LegacyLookOverlayLines.industrialTurbineEnergyOut(lastPowerTarget, SPIN_BLOCKS[spinner],
                        spinPercent, spin)));
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        Direction facing = facing();
        Direction rot = rotatedFacing();
        return List.of(
                fluidPort(rot, facing.getStepX() * 3 + rot.getStepX() * 2, 0,
                        facing.getStepZ() * 3 + rot.getStepZ() * 2),
                fluidPort(rot.getOpposite(), facing.getStepX() * 3 - rot.getStepX() * 2, 0,
                        facing.getStepZ() * 3 - rot.getStepZ() * 2),
                fluidPort(rot, -facing.getStepX() + rot.getStepX() * 2, 0,
                        -facing.getStepZ() + rot.getStepZ() * 2),
                fluidPort(rot.getOpposite(), -facing.getStepX() - rot.getStepX() * 2, 0,
                        -facing.getStepZ() - rot.getStepZ() * 2),
                fluidPort(Direction.UP, facing.getStepX() * 3, 3, facing.getStepZ() * 3),
                fluidPort(Direction.UP, -facing.getStepX(), 3, -facing.getStepZ()));
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        Direction facing = facing();
        return List.of(energyPort(facing.getOpposite(), -facing.getStepX() * 4, 1, -facing.getStepZ() * 4));
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        // TileEntityMachineIndustrialTurbine#canConnect only accepts the
        // machine's back side for direct HE connectivity.
        return side == null || side == facing().getOpposite()
                ? HbmEnergySideMode.OUTPUT : HbmEnergySideMode.NONE;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        // The legacy fluid connector rejected only the front and back faces.
        return side == null || side != facing() && side != facing().getOpposite()
                ? HbmFluidSideMode.BOTH : HbmFluidSideMode.NONE;
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return super.canConnectFluid(type, side)
                && (type.hasTrait(CoolableFluidTrait.class) || type == HbmFluids.SPENTSTEAM)
                && side != facing() && side != facing().getOpposite();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putDouble("spin", spin);
        tag.putLong("lastPowerTarget", lastPowerTarget);
        tag.putLong("flywheelEnergy", flywheelEnergy);
        tag.putLong("maxPowerTarget", maxPowerTarget);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        spin = Math.max(0.0D, tag.getDouble("spin"));
        lastPowerTarget = Math.max(0L, tag.getLong("lastPowerTarget"));
        flywheelEnergy = Math.max(0L, tag.getLong("flywheelEnergy"));
        maxPowerTarget = Math.max(0L, tag.getLong("maxPowerTarget"));
    }
}
