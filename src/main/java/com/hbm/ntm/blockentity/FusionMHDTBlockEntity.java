package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.config.HbmCommonConfig;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fusion.FusionPowerReceiver;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.uninos.networkproviders.PlasmaNetwork;
import com.hbm.ntm.uninos.networkproviders.PlasmaNode;
import com.hbm.ntm.uninos.networkproviders.PlasmaNodespace;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class FusionMHDTBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements HbmStandardFluidTransceiver, FusionPowerReceiver, LegacyLookOverlayProvider {
    public static final int TANK_CAPACITY = 4_000;
    public static final int COOLANT_USE = 50;
    public static final long MINIMUM_PLASMA = 5_000_000L;
    public static final double PLASMA_EFFICIENCY = 1.35D;
    public static final float ROTOR_ACCELERATION = 0.125F;
    private static final String TAG_PLASMA_ENERGY_SYNC = "plasmaEnergySync";

    private final HbmFluidTank coldTank;
    private final HbmFluidTank hotTank;
    private PlasmaNode plasmaNode;
    private long plasmaEnergy;
    private long plasmaEnergySync;
    private float rotor;
    private float prevRotor;
    private float rotorSpeed;
    private Object audio;

    public FusionMHDTBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.PERFLUOROMETHYL_COLD, TANK_CAPACITY),
                new HbmFluidTank(HbmFluids.PERFLUOROMETHYL, TANK_CAPACITY));
    }

    private FusionMHDTBlockEntity(BlockPos pos, BlockState state, HbmFluidTank coldTank, HbmFluidTank hotTank) {
        super(ModBlockEntities.FUSION_MHDT.get(), pos, state,
                new LegacyGeneratedEnergyStorage(),
                List.of(coldTank, hotTank));
        this.coldTank = coldTank;
        this.hotTank = hotTank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FusionMHDTBlockEntity mhdt) {
        boolean changed = mhdt.tickServer(level);
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, mhdt);
        mhdt.networkPackNT(150);
        if (changed) {
            mhdt.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, FusionMHDTBlockEntity mhdt) {
        boolean spinning = mhdt.displayedPlasmaEnergy() > 0L && mhdt.isCool();
        mhdt.rotorSpeed += spinning ? ROTOR_ACCELERATION : -ROTOR_ACCELERATION;
        mhdt.rotorSpeed = Math.max(0.0F,
                Math.min(mhdt.hasMinimumPlasma() ? 15.0F : 10.0F, mhdt.rotorSpeed));
        mhdt.prevRotor = mhdt.rotor;
        if (!LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            mhdt.rotor += mhdt.rotorSpeed;
            if (mhdt.rotor >= 360.0F) {
                mhdt.rotor -= 360.0F;
                mhdt.prevRotor -= 360.0F;
            }
        }
        float speed = mhdt.rotorSpeed / 15.0F;
        mhdt.audio = LegacyMachineAudioBridge.updateLoop(mhdt.audio, mhdt, "TURBINE_LARGE_LOOP",
                mhdt.rotorSpeed > 0.0F, 30.0D, 20.0F, mhdt.getVolume(speed), speed,
                0.5D, 1.5D, 0.5D);
    }

    public HbmFluidTank getColdTank() {
        return coldTank;
    }

    public HbmFluidTank getHotTank() {
        return hotTank;
    }

    public long getPlasmaEnergySync() {
        return displayedPlasmaEnergy();
    }

    public float getRotor(float partialTick) {
        return prevRotor + (rotor - prevRotor) * partialTick;
    }

    public boolean hasMinimumPlasma() {
        return displayedPlasmaEnergy() >= HbmCommonConfig.fusionMhdtMinimumPlasma();
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        boolean hasPlasma = hasMinimumPlasma();
        boolean cool = isCool();
        long power = displayedPower();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(LegacyLookOverlayLines.shortNumber(displayedPlasmaEnergy())
                        + "TU/t / " + LegacyLookOverlayLines.shortNumber(HbmCommonConfig.fusionMhdtMinimumPlasma())
                        + "TU/t").withStyle(hasPlasma ? ChatFormatting.RESET : ChatFormatting.GOLD)));
        lines.add(Component.literal("<- ").withStyle(ChatFormatting.RED)
                .append(Component.literal(LegacyLookOverlayLines.shortNumber(cool ? power : 0L) + "HE/t")));
        lines.add(LegacyLookOverlayLines.compactTank(true, coldTank));
        lines.add(LegacyLookOverlayLines.compactTank(false, hotTank));
        if (displayedPlasmaEnergy() > 0L && !hasPlasma) {
            int color = System.currentTimeMillis() % 1000L < 500L ? 0xFF8000 : 0xFFFF00;
            lines.add(Component.translatable("text.hbm_ntm_rebirth.2a7cdcefa2a0").withStyle(style -> style.withColor(color)));
        }
        if (!cool) {
            lines.add(LegacyLookOverlayLines.blinkingWarning(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.d59d0256b769").getString()));
        }
        return LegacyLookOverlay.forBlock(this, lines);
    }

    @Override
    public boolean receivesFusionPower() {
        return true;
    }

    @Override
    public void receiveFusionPower(long fusionPower, double neutronPower, float r, float g, float b) {
        plasmaEnergy = fusionPower;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return List.of(coldTank, hotTank);
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(coldTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(hotTank);
    }

    @Override
    public boolean supportsFluidSettingsCopy() {
        return false;
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidTransceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        Direction facing = facing();
        Direction rot = facing.getClockWise();
        return List.of(
                FluidPort.of(facing.getStepX() * 4 + rot.getStepX() * 4, 0,
                        facing.getStepZ() * 4 + rot.getStepZ() * 4, rot),
                FluidPort.of(facing.getStepX() * 4 - rot.getStepX() * 4, 0,
                        facing.getStepZ() * 4 - rot.getStepZ() * 4, rot.getOpposite()),
                FluidPort.of(facing.getStepX() * 8, 1, facing.getStepZ() * 8, facing));
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        Direction facing = facing();
        Direction rot = facing.getClockWise();
        return List.of(
                EnergyPort.of(facing.getStepX() * 4 + rot.getStepX() * 4, 0,
                        facing.getStepZ() * 4 + rot.getStepZ() * 4, rot),
                EnergyPort.of(facing.getStepX() * 4 - rot.getStepX() * 4, 0,
                        facing.getStepZ() * 4 - rot.getStepZ() * 4, rot.getOpposite()),
                EnergyPort.of(facing.getStepX() * 8, 1, facing.getStepZ() * 8, facing));
    }

    @Override
    protected boolean shouldUseRemotePortFluidNode(FluidType type) {
        return true;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type != HbmFluids.NONE && type == coldTank.getTankType();
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type == hotTank.getTankType() && hotTank.getFill() > 0;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.OUTPUT;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.offset(-7, 0, -7), worldPosition.offset(8, 4, 8));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.remove("Energy");
        coldTank.writeToNbt(tag, "t0");
        hotTank.writeToNbt(tag, "t1");
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        setPower(0L);
        syncEnergyCapacityToCurrentPower();
        if (hasTankTag(tag, "t0")) {
            coldTank.readFromNbt(tag, "t0");
        }
        if (hasTankTag(tag, "t1")) {
            hotTank.readFromNbt(tag, "t1");
        }
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putLong(TAG_PLASMA_ENERGY_SYNC, plasmaEnergySync);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains(TAG_PLASMA_ENERGY_SYNC)) {
            plasmaEnergy = tag.getLong(TAG_PLASMA_ENERGY_SYNC);
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        data.writeLong(plasmaEnergySync);
        writeTank(data, coldTank);
        writeTank(data, hotTank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        plasmaEnergy = data.readLong();
        readTank(data, coldTank);
        readTank(data, hotTank);
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        super.provideExtraInfo(data);
        data.putBoolean(CompatEnergyControl.B_ACTIVE, displayedPlasmaEnergy() > 0L && isCool());
        data.putLong(CompatEnergyControl.L_PLASMA_TU, displayedPlasmaEnergy());
        data.putDouble(CompatEnergyControl.D_OUTPUT_HE, isCool() ? displayedPower() : 0L);
        CompatEnergyControl.putTankAmountInfo(data, CompatEnergyControl.S_FUSION_COLD_COOLANT, coldTank);
        CompatEnergyControl.putTankAmountInfo(data, CompatEnergyControl.S_FUSION_HOT_COOLANT, hotTank);
    }

    @Override
    public void setRemoved() {
        destroyNode();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
    }

    private void destroyNode() {
        if (level != null && !level.isClientSide && plasmaNode != null) {
            PlasmaNodespace.destroyNode(level, plasmaNode);
        }
        plasmaNode = null;
    }

    private boolean tickServer(Level level) {
        long previousPower = energy.getPower();
        int previousCold = coldTank.getFill();
        int previousHot = hotTank.getFill();
        plasmaEnergySync = plasmaEnergy;
        if (isCool()) {
            setGeneratedPower(displayedPower());
            coldTank.setFill(coldTank.getFill() - COOLANT_USE);
            hotTank.setFill(hotTank.getFill() + COOLANT_USE);
        } else {
            syncEnergyCapacityToCurrentPower();
        }
        tryProvideEnergyToPorts();
        syncEnergyCapacityToCurrentPower();
        if (coldTank.getTankType() != HbmFluids.NONE) {
            refreshTrackedReceiverFluidPorts(coldTank, this);
        }
        if (hotTank.getFill() > 0) {
            tryProvideFluidToPorts(hotTank.getTankType(), hotTank.getPressure(), this);
        }
        ensureNode(level);
        plasmaEnergy = 0L;
        return previousPower != energy.getPower()
                || previousCold != coldTank.getFill()
                || previousHot != hotTank.getFill();
    }

    private void setGeneratedPower(long power) {
        energy.setMaxPower(power);
        energy.setTransferRates(0L, power);
        energy.setPower(power);
    }

    private void syncEnergyCapacityToCurrentPower() {
        long currentPower = energy.getPower();
        energy.setMaxPower(currentPower);
        energy.setTransferRates(0L, currentPower);
    }

    private boolean isCool() {
        return coldTank.getFill() >= COOLANT_USE && hotTank.getFill() + COOLANT_USE <= hotTank.getMaxFill();
    }

    private long displayedPower() {
        long generated = (long) Math.floor(displayedPlasmaEnergy() * PLASMA_EFFICIENCY);
        if (!hasMinimumPlasma()) {
            generated /= 2L;
        }
        return generated;
    }

    private void ensureNode(Level level) {
        Direction direction = facing().getOpposite();
        BlockPos nodePos = worldPosition.relative(direction, 6).above(2);
        if (plasmaNode == null || plasmaNode.isExpired()) {
            PlasmaNode existing = PlasmaNodespace.getNode(level, nodePos);
            plasmaNode = existing == null
                    ? PlasmaNodespace.createNode(level, new PlasmaNode(nodePos, Set.of(direction)))
                    : existing;
        }
        PlasmaNetwork network = plasmaNode.getPlasmaNet();
        if (network != null) {
            network.addReceiver(this);
        }
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private long displayedPlasmaEnergy() {
        return level != null && level.isClientSide ? plasmaEnergy : plasmaEnergySync;
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private static final class LegacyGeneratedEnergyStorage extends HbmEnergyStorage {
        private long power;
        private long maxPower;
        private long maxExtract;

        private LegacyGeneratedEnergyStorage() {
            super(0L, 0L, 0L);
        }

        @Override
        public long getPower() {
            return power;
        }

        @Override
        public void setPower(long power) {
            this.power = power;
        }

        @Override
        public long getMaxPower() {
            return maxPower;
        }

        @Override
        public void setMaxPower(long maxPower) {
            this.maxPower = maxPower;
        }

        @Override
        public void setTransferRates(long maxReceive, long maxExtract) {
            this.maxExtract = maxExtract;
        }

        @Override
        public long getProviderSpeed() {
            return maxExtract;
        }

        @Override
        public long usePower(long power) {
            if (power <= 0L || this.power <= 0L) {
                return 0L;
            }
            long used = Math.min(power, this.power);
            if (used > 0L) {
                this.power -= used;
            }
            return used;
        }

        @Override
        public CompoundTag serializeNBT() {
            CompoundTag tag = new CompoundTag();
            tag.putLong(DEFAULT_POWER_TAG, power);
            return tag;
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            power = tag.getLong(DEFAULT_POWER_TAG);
        }
    }

    private static void writeTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, tank);
    }

    private static void readTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, tank);
    }
}
