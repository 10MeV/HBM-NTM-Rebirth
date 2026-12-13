package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.config.SteamEngineConfig;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmStandardFluidSender;
import com.hbm.ntm.fluid.HbmTurbineConversion;
import com.hbm.ntm.fluid.HbmTurbineConversion.TurbineResult;
import com.hbm.ntm.multiblock.LegacyMultiblockOffsets;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacySoundPlayer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public class SteamEngineBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyProvider, HbmStandardFluidReceiver, HbmStandardFluidSender {
    private static final long MAX_POWER = 1_000_000L;

    private final HbmFluidTank steamTank;
    private final HbmFluidTank spentSteamTank;
    private float rotor;
    private float lastRotor;
    private float syncRotor;
    private int turnProgress;
    private float acceleration;
    private long lastPowerProduced;
    // TileEntitySteamEngine's temporary packet buffer was completed before
    // remote energy/fluid output, not from the end-of-tick runtime state.
    private HbmFluidTank legacyPacketSteamTank;
    private HbmFluidTank legacyPacketSpentSteamTank;
    private long legacyPacketPower;
    private float legacyPacketRotor;

    public SteamEngineBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmEnergyStorage(MAX_POWER, 0L, MAX_POWER),
                new HbmFluidTank(HbmFluids.STEAM, SteamEngineConfig.steamCapacity()),
                new HbmFluidTank(HbmFluids.SPENTSTEAM, SteamEngineConfig.spentSteamCapacity()));
    }

    private SteamEngineBlockEntity(BlockPos pos, BlockState state, HbmEnergyStorage energy,
            HbmFluidTank steamTank, HbmFluidTank spentSteamTank) {
        super(ModBlockEntities.STEAM_ENGINE.get(), pos, state, energy, List.of(steamTank, spentSteamTank));
        this.steamTank = steamTank;
        this.spentSteamTank = spentSteamTank;
        legacyPacketSteamTank = copyPacketTank(steamTank);
        legacyPacketSpentSteamTank = copyPacketTank(spentSteamTank);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SteamEngineBlockEntity engine) {
        if (level.isClientSide) {
            return;
        }
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, engine);
        engine.steamTank.setTankType(HbmFluids.STEAM);
        engine.spentSteamTank.setTankType(HbmFluids.SPENTSTEAM);
        engine.normalizeConfigCapacity();
        engine.energy.setPower(0L);

        engine.legacyPacketSteamTank = copyPacketTank(engine.steamTank);
        TurbineResult result = engine.runConversion();
        engine.lastPowerProduced = result.powerProduced();
        engine.energy.setMaxPower(Math.max(MAX_POWER, result.powerProduced()));
        if (result.powerProduced() > 0L) {
            engine.energy.setPower(Math.min(engine.energy.getMaxPower(), engine.energy.getPower() + result.powerProduced()));
            engine.acceleration = Math.min(engine.acceleration + 0.1F, 40.0F);
        } else {
            engine.acceleration = Math.max(engine.acceleration - 0.1F, 0.0F);
        }
        engine.rotor += engine.acceleration;
        if (engine.rotor >= 360.0F) {
            engine.rotor -= 360.0F;
            LegacySoundPlayer.playSoundEffect(level, pos.getX(), pos.getY(), pos.getZ(),
                    "hbm:block.steamEngineOperate", SoundSource.BLOCKS, engine.getVolume(1.0F),
                    0.5F + engine.acceleration / 80.0F);
        }
        engine.legacyPacketPower = engine.energy.getPower();
        engine.legacyPacketRotor = engine.rotor;
        engine.legacyPacketSpentSteamTank = copyPacketTank(engine.spentSteamTank);

        if (engine.energy.getPower() > 0L) {
            engine.tryProvideEnergyToPorts();
        }
        if (engine.spentSteamTank.getFill() > 0) {
            engine.tryProvideFluidToPorts(engine.spentSteamTank.getTankType(), engine.spentSteamTank.getPressure(), engine);
        }

        if (result.converted()) {
            engine.setChanged();
        }
        // TileEntitySteamEngine's binary packet is the client-side visual
        // snapshot for this tick. Keep it after the modern update-tag path so
        // the pre-output STEAM/power/rotor/SPENTSTEAM sample remains the final
        // authority even when the real spent-steam tank was drained into a
        // receiver before the update tag was built.
        engine.networkPackNT(150);
    }

    @Override
    protected void onFluidContentsChanged() {
        // Runtime tank/rotor state is sent once through the legacy tick snapshot.
        // Do not reset interpolation with an additional post-output update tag.
        setChanged();
    }

    private TurbineResult runConversion() {
        return HbmTurbineConversion.run(steamTank, spentSteamTank, SteamEngineConfig.efficiency(), Integer.MAX_VALUE, false);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SteamEngineBlockEntity engine) {
        if (!level.isClientSide) {
            return;
        }
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            engine.rotor = engine.syncRotor;
            engine.lastRotor = engine.rotor;
            engine.turnProgress = 0;
            return;
        }
        engine.lastRotor = engine.rotor;
        if (engine.turnProgress > 0) {
            float delta = Mth.wrapDegrees(engine.syncRotor - engine.rotor);
            engine.rotor += delta / engine.turnProgress;
            engine.turnProgress--;
        } else {
            engine.rotor = engine.syncRotor;
        }
    }

    private void normalizeConfigCapacity() {
        steamTank.changeTankSize(SteamEngineConfig.steamCapacity());
        spentSteamTank.changeTankSize(SteamEngineConfig.spentSteamCapacity());
    }

    public HbmFluidTank getSteamTank() {
        return steamTank;
    }

    public HbmFluidTank getSpentSteamTank() {
        return spentSteamTank;
    }

    public float getRotor() {
        return rotor;
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        // Replace the legacy infinite box with this machine's finite full layout.
        return LegacyMachineRenderBounds.visibleMultiblockOrGet(this,
                () -> new net.minecraft.world.phys.AABB(worldPosition.offset(-3, 0, -3),
                        worldPosition.offset(4, 4, 4)));
    }

    public float getLastRotor() {
        return lastRotor;
    }

    public float getAcceleration() {
        return acceleration;
    }

    public long getLastPowerProduced() {
        return lastPowerProduced;
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        super.provideExtraInfo(data);
        data.putBoolean(CompatEnergyControl.B_ACTIVE, lastPowerProduced > 0L);
        data.putDouble(CompatEnergyControl.D_OUTPUT_HE, lastPowerProduced);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_STEAM_ENGINE_STEAM, steamTank);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_STEAM_ENGINE_SPENT, spentSteamTank);
    }

    @Nullable
    @Override
    public HbmFluidTank getTankToPasteFluidSettings() {
        return null;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        return LegacyLookOverlay.forBlock(this, List.of(
                LegacyLookOverlayLines.tank(true, steamTank),
                LegacyLookOverlayLines.tank(false, spentSteamTank)));
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(steamTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(spentSteamTank);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        HbmStandardFluidSender.super.useUpFluid(type, pressure, amount);
        if (amount > 0L) {
            onFluidContentsChanged();
        }
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == steamTank.getTankType();
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type == spentSteamTank.getTankType() && spentSteamTank.getFill() > 0;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntitySteamEngine updates both STEAM input and SPENTSTEAM output at every legacy port each tick.
        return true;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        Direction facing = facing();
        Direction rot = LegacyMultiblockOffsets.legacyUpSide(facing);
        return List.of(
                FluidPort.of(rot.getStepX() * 2, 1, rot.getStepZ() * 2, rot),
                FluidPort.of(rot.getStepX() * 2 + facing.getStepX(), 1,
                        rot.getStepZ() * 2 + facing.getStepZ(), rot),
                FluidPort.of(rot.getStepX() * 2 - facing.getStepX(), 1,
                        rot.getStepZ() * 2 - facing.getStepZ(), rot));
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        Direction facing = facing();
        Direction rot = LegacyMultiblockOffsets.legacyUpSide(facing);
        return List.of(
                EnergyPort.of(rot.getStepX() * 2, 1, rot.getStepZ() * 2, rot),
                EnergyPort.of(rot.getStepX() * 2 + facing.getStepX(), 1,
                        rot.getStepZ() * 2 + facing.getStepZ(), rot),
                EnergyPort.of(rot.getStepX() * 2 - facing.getStepX(), 1,
                        rot.getStepZ() * 2 - facing.getStepZ(), rot));
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return List.of(steamTank);
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return List.of(spentSteamTank);
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        // TileEntitySteamEngine#canConnect rejects ForgeDirection.UP/DOWN;
        // its actual HBM output remains the three horizontal remote ports.
        return side == Direction.UP || side == Direction.DOWN
                ? HbmEnergySideMode.NONE : HbmEnergySideMode.OUTPUT;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putFloat("acceleration", acceleration);
        tag.putLong("powerBuffer", energy.getPower());
        steamTank.writeToNbt(tag, "s");
        spentSteamTank.writeToNbt(tag, "w");
    }

    @Override
    public void load(CompoundTag tag) {
        float previousRotor = rotor;
        super.load(tag);
        normalizeConfigCapacity();
        if (tag.contains("powerBuffer")) {
            energy.setMaxPower(Math.max(MAX_POWER, tag.getLong("powerBuffer")));
            energy.setPower(tag.getLong("powerBuffer"));
        }
        if (tag.contains("s")) {
            steamTank.readFromNbt(tag, "s");
        }
        if (tag.contains("w")) {
            spentSteamTank.readFromNbt(tag, "w");
        }
        float incomingRotor = tag.contains("rotor") ? tag.getFloat("rotor") : rotor;
        if (level != null && level.isClientSide) {
            rotor = previousRotor;
            lastRotor = previousRotor;
            syncRotor = incomingRotor;
            turnProgress = 3;
        } else {
            rotor = incomingRotor;
            lastRotor = tag.contains("lastRotor") ? tag.getFloat("lastRotor") : rotor;
            syncRotor = incomingRotor;
            turnProgress = 0;
        }
        acceleration = Math.max(0.0F, tag.getFloat("acceleration"));
        readRuntimeSync(tag);
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putFloat("rotor", rotor);
        tag.putFloat("lastRotor", lastRotor);
        tag.putLong("lastPowerProduced", lastPowerProduced);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        float previousRotor = rotor;
        super.handleClientSyncTag(tag);
        if (tag.contains("rotor")) {
            float incomingRotor = tag.getFloat("rotor");
            if (level != null && level.isClientSide) {
                rotor = previousRotor;
                lastRotor = previousRotor;
                syncRotor = incomingRotor;
                turnProgress = 3;
            } else {
                rotor = incomingRotor;
                lastRotor = tag.contains("lastRotor") ? tag.getFloat("lastRotor") : rotor;
                syncRotor = incomingRotor;
                turnProgress = 0;
            }
        }
        readRuntimeSync(tag);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntitySteamEngine writes these runtime fields directly, without a loaded-tile prefix.
        LegacyFluidTankPacket.write(data, legacyPacketSteamTank);
        data.writeLong(legacyPacketPower);
        data.writeFloat(legacyPacketRotor);
        LegacyFluidTankPacket.write(data, legacyPacketSpentSteamTank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        LegacyFluidTankPacket.read(data, steamTank);
        energy.setPower(data.readLong());
        syncRotor = data.readFloat();
        LegacyFluidTankPacket.read(data, spentSteamTank);
        turnProgress = 3;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    private void readRuntimeSync(CompoundTag tag) {
        if (tag.contains("lastPowerProduced")) {
            lastPowerProduced = Math.max(0L, tag.getLong("lastPowerProduced"));
        }
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private static HbmFluidTank copyPacketTank(HbmFluidTank source) {
        HbmFluidTank copy = new HbmFluidTank(source.getTankType(), source.getMaxFill());
        copy.withPressure(source.getPressure());
        copy.setFill(source.getFill());
        return copy;
    }
}
