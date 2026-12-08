package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.block.HeatBoilerBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.api.tile.HeatSource;
import com.hbm.ntm.config.BoilerConfig;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidThermalExchange;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmStandardFluidSender;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingStep;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType;
import com.hbm.ntm.explosion.vnt.ExplosionVnt;
import com.hbm.ntm.explosion.vnt.standard.EntityProcessorStandard;
import com.hbm.ntm.explosion.vnt.standard.ExplosionEffectStandard;
import com.hbm.ntm.explosion.vnt.standard.PlayerProcessorStandard;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModSounds;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.world.saveddata.TomImpactSavedData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class BoilerBlockEntity extends HbmFluidNetworkBlockEntity implements HbmStandardFluidReceiver, HbmStandardFluidSender, HeatSource, RORValueProvider {
    public static final int FEED_TANK = 0;
    public static final int STEAM_TANK = 1;

    private final BoilerProfile profile;
    private final HbmFluidTank feedTank;
    private final HbmFluidTank steamTank;
    private final RORDispatcher ror;
    private int heat;
    private boolean active;
    private boolean hasExploded;
    // The legacy boilers built their binary sync payload during the server tick,
    // before boiling consumed feed/heat and before remote ports drained steam.
    private int legacyPacketHeat;
    private boolean legacyPacketExploded;
    private HbmFluidTank legacyPacketFeedTank;
    private HbmFluidTank legacyPacketSteamTank;
    private Object audioLoop;
    private int audioTime;

    public BoilerBlockEntity(BlockPos pos, BlockState state) {
        this(
                pos,
                state,
                profileFromState(state)
        );
    }

    private BoilerBlockEntity(BlockPos pos, BlockState state, BoilerProfile profile) {
        this(pos, state, profile, new HbmFluidTank(HbmFluids.WATER, profile.feedCapacity),
                new HbmFluidTank(HbmFluids.STEAM, profile.feedCapacity * 100));
    }

    private BoilerBlockEntity(BlockPos pos, BlockState state, BoilerProfile profile,
            HbmFluidTank feedTank, HbmFluidTank steamTank) {
        super(ModBlockEntities.BOILER.get(), pos, state, List.of(feedTank, steamTank));
        this.profile = profile;
        this.feedTank = feedTank;
        this.steamTank = steamTank;
        this.ror = RORDispatcher.builder()
                .value("input", () -> Integer.toString(this.feedTank.getFill()))
                .value("output", () -> Integer.toString(this.steamTank.getFill()))
                .build();
        this.feedTank.conform(new HbmFluidStack(HbmFluids.WATER, 0));
        this.steamTank.conform(new HbmFluidStack(HbmFluids.STEAM, 0));
        captureLegacyPacketPreConversion();
        legacyPacketSteamTank = copyPacketTank(steamTank);
    }

    public HbmFluidTank getFeedTank() {
        return feedTank;
    }

    public HbmFluidTank getSteamTank() {
        return steamTank;
    }

    public int getHeat() {
        return heat;
    }

    public boolean isActive() {
        return active;
    }

    public boolean hasExploded() {
        return hasExploded;
    }

    public int getSteamFill() {
        return steamTank.getFill();
    }

    public int getSteamMaxFill() {
        return steamTank.getMaxFill();
    }

    public void setFeedTankType(FluidType type) {
        if (type == null || type == HbmFluids.NONE) {
            return;
        }
        HeatableFluidTrait trait = type.getTrait(HeatableFluidTrait.class);
        if (trait == null || trait.getEfficiency(HeatingType.BOILER) <= 0.0D) {
            return;
        }
        feedTank.setTankType(type);
        prepareOutputTank();
        onFluidContentsChanged();
        setChanged();
        if (level != null) {
            BlockState state = syncVisualBlockState(level, worldPosition, getBlockState());
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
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
        if (hasExploded) {
            return null;
        }
        return LegacyLookOverlay.forBlock(this, List.of(
                LegacyLookOverlayLines.heatTu(heat),
                LegacyLookOverlayLines.tank(true, feedTank),
                LegacyLookOverlayLines.tank(false, steamTank)));
    }

    @Override
    public int getHeatStored() {
        return heat;
    }

    @Override
    public void useUpHeat(int heat) {
        this.heat = Math.max(0, this.heat - Math.max(0, heat));
    }

    public void addHeat(int heat) {
        this.heat = Math.min(maxHeat(), Math.max(0, this.heat + Math.max(0, heat)));
    }

    public HbmFluidThermalExchange.ThermalResult previewBoiling() {
        prepareOutputTank();
        return HbmFluidThermalExchange.heat(feedTank, steamTank, HeatingType.BOILER, heat, true);
    }

    public HbmFluidThermalExchange.ThermalResult tryBoil(int availableHeat, boolean simulate) {
        if (!simulate) {
            prepareOutputTank();
        }
        HbmFluidThermalExchange.ThermalResult result = HbmFluidThermalExchange.heat(feedTank, steamTank, HeatingType.BOILER, availableHeat, simulate);
        if (!simulate && result.converted()) {
            heat = Math.max(0, heat - result.heatUsed());
            onFluidContentsChanged();
        }
        return result;
    }

    private void prepareOutputTank() {
        HeatableFluidTrait trait = feedTank.getTankType().getTrait(HeatableFluidTrait.class);
        HeatingStep step = trait == null || trait.getEfficiency(HeatingType.BOILER) <= 0.0D ? null : trait.getFirstStep();
        if (step == null || step.amountRequired() <= 0 || step.amountProduced() <= 0) {
            steamTank.setTankType(HbmFluids.NONE);
            return;
        }
        steamTank.setTankType(step.producedType());
        steamTank.changeTankSize(feedTank.getMaxFill() * step.amountProduced() / step.amountRequired());
    }

    private BlockState syncVisualBlockState(Level level, BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide || profile.industrial || !state.hasProperty(HeatBoilerBlock.VISUAL)) {
            return state;
        }
        HeatBoilerBlock.BoilerVisualState visual = HeatBoilerBlock.visualState(
                hasExploded, steamTank.getFill(), steamTank.getMaxFill());
        if (state.getValue(HeatBoilerBlock.VISUAL) == visual) {
            return state;
        }
        BlockState updated = state.setValue(HeatBoilerBlock.VISUAL, visual);
        level.setBlock(pos, updated, Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
        return updated;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BoilerBlockEntity blockEntity) {
        if (level.isClientSide) {
            return;
        }
        if (blockEntity.hasExploded) {
            blockEntity.active = false;
            blockEntity.legacyPacketExploded = true;
            state = blockEntity.syncVisualBlockState(level, pos, state);
            blockEntity.networkPackNT(25);
            return;
        }
        blockEntity.normalizeConfigState();
        blockEntity.prepareOutputTank();
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, blockEntity);
        blockEntity.pullHeatFromBelow(level, pos);
        blockEntity.captureLegacyPacketPreConversion();
        blockEntity.pullHeatFromTomFire(level, pos);
        HeatableFluidTrait heating = blockEntity.feedTank.getTankType().getTrait(HeatableFluidTrait.class);
        HeatingStep step = heating == null ? null : heating.getFirstStep();
        boolean outputBlocked = heating != null && heating.getEfficiency(HeatingType.BOILER) > 0.0D
                && step != null && step.amountProduced() > 0
                && blockEntity.steamTank.getMaxFill() - blockEntity.steamTank.getFill() < step.amountProduced();
        HbmFluidThermalExchange.ThermalResult result = blockEntity.tryBoil(blockEntity.heat, false);
        blockEntity.active = result.converted();
        blockEntity.legacyPacketSteamTank = copyPacketTank(blockEntity.steamTank);
        if (blockEntity.active && level.random.nextInt(400) == 0) {
            level.playSound(null, pos.getX() + 0.5D, pos.getY() + 2.0D, pos.getZ() + 0.5D,
                    ModSounds.BLOCK_BOILER_GROAN.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
        }
        // The source tests outputOps before conversion, including a remainder
        // smaller than one complete output step (not only an exactly full tank).
        if (!blockEntity.profile.industrial && blockEntity.steamTank.getMaxFill() > 0
                && outputBlocked
                && BoilerConfig.canExplode()) {
            blockEntity.burst(level, pos);
            state = blockEntity.syncVisualBlockState(level, pos, state);
            blockEntity.networkPackNT(25);
            blockEntity.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            return;
        }
        if (blockEntity.steamTank.getTankType() != HbmFluids.NONE && blockEntity.steamTank.getFill() > 0) {
            blockEntity.tryProvideFluidToPorts(blockEntity.steamTank.getTankType(), blockEntity.steamTank.getPressure(), blockEntity);
        }
        state = blockEntity.syncVisualBlockState(level, pos, state);
        if (result.converted()) {
            blockEntity.setChanged();
        }
        blockEntity.networkPackNT(25);
    }

    @Override
    protected void onFluidContentsChanged() {
        // The legacy per-tick binary packet owns runtime values. A parallel
        // UPDATE_CLIENTS snapshot samples after conversion/output and alternates
        // with the source pre-conversion/pre-output sample in the overlay.
        setChanged();
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BoilerBlockEntity blockEntity) {
        if (!level.isClientSide) {
            return;
        }
        if (blockEntity.active && !blockEntity.hasExploded) {
            blockEntity.audioTime = 20;
        }
        boolean audible = blockEntity.audioTime > 0 && !blockEntity.hasExploded;
        if (blockEntity.audioTime > 0) {
            blockEntity.audioTime--;
        }
        blockEntity.audioLoop = LegacyMachineAudioBridge.updateLoop(blockEntity.audioLoop, blockEntity,
                "hbm:block.boiler", audible, Double.POSITIVE_INFINITY, 10.0F,
                blockEntity.getVolume(1.0F), 1.0F, 0.0D, 0.0D, 0.0D);
    }

    private void normalizeConfigState() {
        heat = Math.min(maxHeat(), Math.max(0, heat));
        feedTank.changeTankSize(profile.feedCapacity);
    }

    private void pullHeatFromBelow(Level level, BlockPos pos) {
        BlockEntity sourceBlockEntity = level.getBlockEntity(pos.below());
        if (sourceBlockEntity instanceof HeatSource source) {
            int diff = source.getHeatStored() - heat;
            if (diff > 0) {
                int transferred = (int) Math.ceil(diff * BoilerConfig.diffusion());
                transferred = Math.min(transferred, maxHeat() - heat);
                if (transferred > 0) {
                    source.useUpHeat(transferred);
                    heat = Math.min(maxHeat(), heat + transferred);
                }
                // Source diff > 0 returns even if a full boiler accepts zero heat.
                return;
            }
            if (diff == 0) {
                return;
            }
        }
        if (heat > 0) {
            heat = Math.max(heat - Math.max(heat / 1000, 1), 0);
        }
    }

    private void pullHeatFromTomFire(Level level, BlockPos pos) {
        if (level.getBrightness(LightLayer.SKY, pos) <= 7) {
            return;
        }
        TomImpactSavedData.forLevel(level).ifPresent(data -> {
            if (data.fire() > 1.0e-5F) {
                heat += (int) ((maxHeat() - heat) * 0.000005D);
                heat = Math.min(maxHeat(), Math.max(0, heat));
            }
        });
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(feedTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(steamTank);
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
        return type != HbmFluids.NONE && type == feedTank.getTankType();
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type != HbmFluids.NONE && type == steamTank.getTankType();
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        if (profile.industrial) {
            return List.of(
                    FluidPort.of(2, 0, 0, Direction.EAST),
                    FluidPort.of(-2, 0, 0, Direction.WEST),
                    FluidPort.of(0, 0, 2, Direction.SOUTH),
                    FluidPort.of(0, 0, -2, Direction.NORTH),
                    FluidPort.of(0, 5, 0, Direction.UP));
        }
        Direction rot = getBlockState().hasProperty(HorizontalMachineBlock.FACING)
                ? getBlockState().getValue(HorizontalMachineBlock.FACING).getClockWise()
                : Direction.WEST;
        return List.of(
                FluidPort.of(rot.getStepX() * 2, 0, rot.getStepZ() * 2, rot),
                FluidPort.of(-rot.getStepX() * 2, 0, -rot.getStepZ() * 2, rot.getOpposite()),
                FluidPort.of(0, 4, 0, Direction.UP));
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityHeatBoiler and TileEntityHeatBoilerIndustrial retried
        // their remote WATER/STEAM endpoints during every server tick.
        return true;
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return List.of(feedTank);
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return List.of(steamTank);
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("heat", heat);
        tag.putBoolean("exploded", hasExploded);
        feedTank.writeToNbt(tag, "water");
        steamTank.writeToNbt(tag, "steam");
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        normalizeConfigState();
        if (tag.contains("water")) {
            feedTank.readFromNbt(tag, "water");
        }
        if (tag.contains("steam")) {
            steamTank.readFromNbt(tag, "steam");
        }
        prepareOutputTank();
        heat = Math.min(maxHeat(), Math.max(0, tag.getInt("heat")));
        hasExploded = tag.getBoolean("exploded");
        readRuntimeSync(tag);
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeRuntimeSync(tag);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readRuntimeSync(tag);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            handleClientSyncTag(tag);
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // The two 1.7.10 boiler tiles deliberately have different hand-written packets.
        // Neither calls TileEntityLoadedBase#serialize, so there is no loaded-tile prefix here.
        if (profile.industrial) {
            // TileEntityHeatBoilerIndustrial#serialize: heat, water, steam, isOn, muffled.
            data.writeInt(legacyPacketHeat);
            LegacyFluidTankPacket.write(data, legacyPacketFeedTank);
            LegacyFluidTankPacket.write(data, legacyPacketSteamTank);
            data.writeBoolean(active);
            data.writeBoolean(isMuffled());
            return;
        }
        // TileEntityHeatBoiler#serialize: exploded guard; normal state then heat, water, steam, muffled, isOn.
        data.writeBoolean(legacyPacketExploded);
        if (!legacyPacketExploded) {
            data.writeInt(legacyPacketHeat);
            LegacyFluidTankPacket.write(data, legacyPacketFeedTank);
            LegacyFluidTankPacket.write(data, legacyPacketSteamTank);
            data.writeBoolean(isMuffled());
            data.writeBoolean(active);
        }
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        if (profile.industrial) {
            heat = Math.max(0, data.readInt());
            LegacyFluidTankPacket.read(data, feedTank);
            LegacyFluidTankPacket.read(data, steamTank);
            active = data.readBoolean();
            setMuffled(data.readBoolean());
            return;
        }
        hasExploded = data.readBoolean();
        if (!hasExploded) {
            heat = Math.max(0, data.readInt());
            LegacyFluidTankPacket.read(data, feedTank);
            LegacyFluidTankPacket.read(data, steamTank);
            setMuffled(data.readBoolean());
            active = data.readBoolean();
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    private void readRuntimeSync(CompoundTag tag) {
        if (tag.contains("heat")) {
            heat = Math.min(maxHeat(), Math.max(0, tag.getInt("heat")));
        }
        if (tag.contains("exploded")) {
            hasExploded = tag.getBoolean("exploded");
        }
        if (tag.contains("isOn")) {
            active = tag.getBoolean("isOn");
        }
    }

    private void writeRuntimeSync(CompoundTag tag) {
        // TileEntityHeatBoilerIndustrial#serialize writes heat after its two
        // tanks; the parent snapshot already supplies both tanks and muffling.
        tag.putInt("heat", heat);
        tag.putBoolean("exploded", hasExploded);
        tag.putBoolean("isOn", active);
    }

    private void captureLegacyPacketPreConversion() {
        legacyPacketExploded = hasExploded;
        legacyPacketHeat = heat;
        legacyPacketFeedTank = copyPacketTank(feedTank);
    }

    private static HbmFluidTank copyPacketTank(HbmFluidTank source) {
        HbmFluidTank copy = new HbmFluidTank(source.getTankType(), source.getMaxFill());
        copy.withPressure(source.getPressure());
        copy.setFill(source.getFill());
        return copy;
    }

    private int maxHeat() {
        return BoilerConfig.maxHeat(profile.industrial);
    }

    private void burst(Level level, BlockPos pos) {
        hasExploded = true;
        active = false;
        MultiblockHelper.removeOffsets(level, pos, basicBoilerBurstOffsets());
        // TileEntityHeatBoiler deliberately configured ExplosionVNT without a
        // block allocator or block processor. Only the explicitly listed burst
        // dummies disappear; the source core survives to publish/render the
        // boiler_burst state on the following production tick.
        new ExplosionVnt(level, pos.getX() + 0.5D, pos.getY() + 2.0D, pos.getZ() + 0.5D, 5.0F)
                .setEntityProcessor(new EntityProcessorStandard().withRangeMod(3.0F))
                .setPlayerProcessor(new PlayerProcessorStandard())
                .setSFX(new ExplosionEffectStandard())
                .explode();
    }

    private static List<BlockPos> basicBoilerBurstOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        offsets.add(new BlockPos(0, 1, 0));
        for (int x = -1; x <= 1; x++) {
            for (int y = 2; y <= 3; y++) {
                for (int z = -1; z <= 1; z++) {
                    offsets.add(new BlockPos(x, y, z));
                }
            }
        }
        return offsets;
    }

    private static BoilerProfile profileFromState(BlockState state) {
        return state.is(ModBlocks.MACHINE_INDUSTRIAL_BOILER.get())
                ? BoilerProfile.INDUSTRIAL
                : BoilerProfile.BASIC;
    }

    private enum BoilerProfile {
        BASIC(false, 16_000),
        INDUSTRIAL(true, 64_000);

        private final boolean industrial;
        private final int feedCapacity;

        BoilerProfile(boolean industrial, int feedCapacity) {
            this.industrial = industrial;
            this.feedCapacity = feedCapacity;
        }
    }
}
