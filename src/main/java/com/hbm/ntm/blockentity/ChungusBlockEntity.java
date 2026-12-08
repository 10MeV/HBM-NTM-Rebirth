package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmGeneratedEnergyStorage;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.HbmTurbineConversion.TurbineResult;
import com.hbm.ntm.fluid.trait.CoolableFluidTrait;
import com.hbm.ntm.fluid.trait.CoolableFluidTrait.CoolingType;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ChungusBlockEntity extends LegacySteamTurbineBlockEntity implements RORValueProvider {
    private static final int TANK_CAPACITY = 1_000_000_000;
    private static final double EFFICIENCY = 0.85D;
    private static final double CONSUMPTION_PERCENT = 1.0D;
    private static final int TURN_TIMER_ACTIVE = 25;
    private static final String TAG_TURN_TIMER = "turnTimer";
    private int turnTimer;
    private float rotor;
    private float lastRotor;
    private float fanAcceleration;
    private Object audioLoop;
    private int audioTailTicks;
    private final float audioDesync;
    private final RORDispatcher ror;

    public ChungusBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHUNGUS.get(), pos, state, new HbmGeneratedEnergyStorage(), TANK_CAPACITY, TANK_CAPACITY);
        this.audioDesync = (Math.floorMod(pos.asLong(), 1000L) / 1000.0F) * 0.05F;
        this.ror = RORDispatcher.builder()
                .value("output", () -> Long.toString(getLastPowerProduced()))
                .build();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChungusBlockEntity chungus) {
        tickTurbine(level, pos, state, chungus);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, ChungusBlockEntity chungus) {
        boolean skipAnimation = LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos);
        chungus.lastRotor = chungus.rotor;
        if (!skipAnimation) {
            chungus.rotor += chungus.fanAcceleration;
            if (chungus.rotor >= 360.0F) {
                chungus.rotor -= 360.0F;
                chungus.lastRotor -= 360.0F;
            }
        }

        if (chungus.turnTimer > 0) {
            chungus.fanAcceleration = Math.max(0.0F,
                    Math.min(25.0F, chungus.fanAcceleration + 0.075F + chungus.audioDesync));
            if (!skipAnimation) {
                chungus.spawnClouds(level, pos, state);
            }
        } else {
            chungus.fanAcceleration = Math.max(0.0F, Math.min(25.0F, chungus.fanAcceleration - 0.1F));
        }
        chungus.updateAudioLoop();
    }

    @Override
    protected double getEfficiency() {
        return EFFICIENCY;
    }

    @Override
    protected double getConsumptionPercent() {
        return CONSUMPTION_PERCENT;
    }

    @Override
    protected void beforeTurbineTick() {
        energy.setPower(0L);
    }

    @Override
    protected TurbineResult runConversion() {
        TurbineResult result = super.runConversion();
        if (!result.converted()) return result;
        CoolableFluidTrait trait = result.inputType().getTrait(CoolableFluidTrait.class);
        int operations = result.inputUsed() / trait.getAmountRequired();
        // TurbineBase multiplies two ints before applying the double efficiency.
        // Keep its signed transient budget, including a full high-grade tank's overflow.
        long power = (long) (operations * trait.getHeatEnergy()
                * (trait.getEfficiency(CoolingType.TURBINE) * getEfficiency()));
        return new TurbineResult(result.inputType(), result.outputType(), result.inputUsed(), result.outputProduced(), power);
    }

    @Override
    protected void applyGeneratedPower(long power) {
        energy.setPower(power);
    }

    @Override
    protected void afterTurbineTick() {
        turnTimer--;
        if (isOperational()) {
            turnTimer = TURN_TIMER_ACTIVE;
        }
    }

    @Override
    protected void normalizeConfigState() {
        normalizeTankCapacity(TANK_CAPACITY, TANK_CAPACITY);
    }

    @Override
    public boolean canConnectEnergy(Direction side) {
        // This is the untyped HE overload; the typed fluid overload stays six-sided.
        return side != null && side.getAxis().isHorizontal();
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(Direction side) {
        return side == null || side.getAxis().isHorizontal() ? HbmEnergySideMode.OUTPUT : HbmEnergySideMode.NONE;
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
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public float getRotor(float partialTick) {
        return lastRotor + (rotor - lastRotor) * partialTick;
    }

    public float getFanAcceleration() {
        return fanAcceleration;
    }

    public float getLeverAngle() {
        return 15.0F - (legacySteamOrdinal(inputTank.getTankType()) - 2) * 10.0F;
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntityTurbineBase#serialize, then TileEntityChungus#serialize.
        writeLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.write(data, inputTank);
        LegacyFluidTankPacket.write(data, outputTank);
        data.writeLong(energy.getPower());
        data.writeInt(turnTimer);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.read(data, inputTank);
        LegacyFluidTankPacket.read(data, outputTank);
        energy.setPower(data.readLong());
        turnTimer = data.readInt();
    }

    /**
     * The legacy turbine packet appends {@code turnTimer} after its inherited
     * tanks and power buffer.  The timer is the authoritative active-state
     * input for the client-local rotor, smoke and looped sound, so include it
     * in the modern chunk/block-update snapshot as well as the periodic
     * legacy binary packet.
     */
    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putInt(TAG_TURN_TIMER, turnTimer);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains(TAG_TURN_TIMER)) {
            turnTimer = tag.getInt(TAG_TURN_TIMER);
        }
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
        return LegacyLookOverlay.forBlock(this, List.of(
                LegacyLookOverlayLines.tank(true, inputTank),
                LegacyLookOverlayLines.tank(false, outputTank),
                LegacyLookOverlayLines.energyOut(energy.getPower())));
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        Direction facing = facing();
        Direction rot = rotatedFacing();
        return List.of(
                fluidPort(facing, facing.getStepX() * 5, 2, facing.getStepZ() * 5),
                fluidPort(rot, rot.getStepX() * 3, 0, rot.getStepZ() * 3),
                fluidPort(rot.getOpposite(), -rot.getStepX() * 3, 0, -rot.getStepZ() * 3));
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        Direction facing = facing();
        return List.of(energyPort(facing.getOpposite(), -facing.getStepX() * 11, 0, -facing.getStepZ() * 11));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_TURN_TIMER, turnTimer);
        inputTank.writeToNbt(tag, "water");
        outputTank.writeToNbt(tag, "steam");
        tag.putLong("power", energy.getPower());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("water")) {
            inputTank.readFromNbt(tag, "water");
        }
        if (tag.contains("steam")) {
            outputTank.readFromNbt(tag, "steam");
        }
        if (tag.contains("power")) {
            energy.setPower(tag.getLong("power"));
        }
        turnTimer = tag.getInt(TAG_TURN_TIMER);
        rotor = 0.0F;
        lastRotor = 0.0F;
        fanAcceleration = 0.0F;
        normalizeConfigState();
    }

    private void spawnClouds(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.hasProperty(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                ? state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        Direction side = facing.getClockWise();
        for (int i = 0; i < 10; i++) {
            level.addParticle(ParticleTypes.CLOUD,
                    pos.getX() + 0.5D + facing.getStepX() * (level.random.nextDouble() + 1.25D)
                            + level.random.nextGaussian() * side.getStepX() * 0.65D,
                    pos.getY() + 2.5D + level.random.nextGaussian() * 0.65D,
                    pos.getZ() + 0.5D + facing.getStepZ() * (level.random.nextDouble() + 1.25D)
                            + level.random.nextGaussian() * side.getStepZ() * 0.65D,
                    -facing.getStepX() * 0.2D, 0.0D, -facing.getStepZ() * 0.2D);
        }
    }

    private void updateAudioLoop() {
        float turbineSpeed = fanAcceleration / 25.0F;
        boolean driven = turnTimer > 0;
        if (driven) {
            // Legacy refreshes its 20-tick keepalive only in the driven branch.
            // AudioDynamic stops after timeSinceKA > 20, i.e. the 22nd unrefreshed sound tick.
            audioTailTicks = 22;
        } else if (audioTailTicks > 0) {
            audioTailTicks--;
        }
        boolean active = driven || fanAcceleration > 0.0F && audioTailTicks > 0;
        audioLoop = LegacyMachineAudioBridge.updateLoop(audioLoop, this, "hbm:block.chungusTurbineRunning",
                active, Double.POSITIVE_INFINITY, 20.0F, getVolume(0.5F * turbineSpeed),
                0.25F + 0.75F * turbineSpeed, 0.0D, 0.0D, 0.0D);
    }

    private static int legacySteamOrdinal(FluidType type) {
        if (type == HbmFluids.STEAM) {
            return 2;
        }
        if (type == HbmFluids.HOTSTEAM) {
            return 3;
        }
        if (type == HbmFluids.SUPERHOTSTEAM) {
            return 4;
        }
        if (type == HbmFluids.ULTRAHOTSTEAM) {
            return 5;
        }
        return 2;
    }
}
