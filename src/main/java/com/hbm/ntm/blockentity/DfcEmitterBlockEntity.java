package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.Laserable;
import com.hbm.ntm.block.DfcMachineBlock;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.menu.DfcEmitterMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacySoundPlayer;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class DfcEmitterBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, HbmStandardFluidReceiver, Laserable, HbmLegacyButtonReceiver, com.hbm.ntm.api.redstoneoverradio.RORInteractive {
    public static final long MAX_POWER = 1_000_000_000L;
    public static final int CRYOGEL_CAPACITY = 64_000;
    public static final int RANGE = 50;
    public static final int CONTROL_SET_WATTS = 0;
    public static final int CONTROL_TOGGLE = 1;

    private static final List<FluidPort> FLUID_PORTS = HbmFluidPortLayouts.allAdjacent();
    private static final String TAG_WATTS = "watts";
    private static final String TAG_PREV = "prev";
    private static final String TAG_BEAM = "beam";
    private static final String TAG_ON = "isOn";

    private final HbmFluidTank cryogel;
    private int watts = 1;
    private int beam;
    private long joules;
    private long prev;
    private boolean isOn;

    public DfcEmitterBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.CRYOGEL, CRYOGEL_CAPACITY));
    }

    private DfcEmitterBlockEntity(BlockPos pos, BlockState state, HbmFluidTank cryogel) {
        super(ModBlockEntities.DFC_EMITTER.get(), pos, state, new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L),
                List.of(cryogel));
        this.cryogel = cryogel;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DfcEmitterBlockEntity emitter) {
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, emitter);
        emitter.tickServer(level, pos, state);
    }

    private void tickServer(Level level, BlockPos pos, BlockState state) {
        for (Direction direction : Direction.values()) {
            HbmEnergyUtil.subscribeReceiverToNeighborNetwork(level, pos, direction, energy);
        }
        watts = Mth.clamp(watts, 1, 100);
        long demand = MAX_POWER * watts / 2000L;
        beam = 0;
        if (joules > 0L || prev > 0L) {
            if (cryogel.getFill() >= 20) {
                cryogel.setFill(cryogel.getFill() - 20);
            } else {
                level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
                return;
            }
        }
        if (isOn) {
            if (energy.getPower() >= demand) {
                energy.setPower(energy.getPower() - demand);
                joules += watts * 100L;
            }
            prev = joules;
            if (joules > 0L) {
                emitLaser(level, pos);
                joules = 0L;
            }
        } else {
            joules = 0L;
            prev = 0L;
        }
        networkPackNT(250);
        setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    private void emitLaser(Level level, BlockPos pos) {
        long out = joules * 95L / 100L;
        Direction direction = facing();
        for (int i = 1; i <= RANGE; i++) {
            beam = i;
            BlockPos target = pos.relative(direction, i);
            BlockEntity targetEntity = level.getBlockEntity(target);
            BlockState targetState = level.getBlockState(target);
            if (targetState.getBlock() instanceof Laserable laserable) {
                laserable.addEnergy(level, target, out, direction);
                break;
            }
            if (targetEntity instanceof Laserable laserable) {
                laserable.addEnergy(level, target, out, direction);
                break;
            }
            if (targetEntity instanceof DfcCoreBlockEntity core) {
                out = core.burn(out);
                continue;
            }
            if (!targetState.isAir()) {
                if (com.hbm.ntm.explosion.LegacyExplosionFluidCleanup.isLegacyLiquidBlock(targetState)) {
                    LegacySoundPlayer.playSoundEffect(level, target, "random.fizz", 1.0F, 1.0F);
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                } else if (com.hbm.ntm.util.HbmBlockStateUtil.rawExplosionResistance(targetState, level, target) < 6000.0F
                        && level.random.nextInt(20) == 0) {
                    level.destroyBlock(target, false);
                }
                break;
            }
        }
        AABB box = beamBox(pos, direction, beam);
        for (Entity entity : level.getEntities(null, box)) {
            entity.hurt(ModDamageSources.source(level, ModDamageSources.AMS_CORE), 50.0F);
            entity.setSecondsOnFire(10);
        }
    }

    private static AABB beamBox(BlockPos pos, Direction direction, int beam) {
        BlockPos end = pos.relative(direction, beam);
        return new AABB(
                Math.min(pos.getX(), end.getX()) + 0.2D,
                Math.min(pos.getY(), end.getY()) + 0.2D,
                Math.min(pos.getZ(), end.getZ()) + 0.2D,
                Math.max(pos.getX(), end.getX()) + 0.8D,
                Math.max(pos.getY(), end.getY()) + 0.8D,
                Math.max(pos.getZ(), end.getZ()) + 0.8D);
    }

    private Direction facing() {
        return getBlockState().hasProperty(DfcMachineBlock.FACING)
                ? getBlockState().getValue(DfcMachineBlock.FACING)
                : Direction.NORTH;
    }

    @Override
    public void addEnergy(Level level, BlockPos pos, long energy, @Nullable Direction side) {
        if (side == null || side.getOpposite() != facing()) {
            joules += energy;
            setChanged();
        }
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_SET_WATTS) {
            watts = Mth.clamp(value, 1, 100);
        } else if (id == CONTROL_TOGGLE) {
            isOn = !isOn;
        }
        setChanged();
    }

    @Override
    public String[] getFunctionInfo() {
        return new String[] { "FUN:setpower!percent", "FUN:toggle", "FUN:switch!on/off" };
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        if ("FUN:setpower".equals(name) && params.length > 0) {
            watts = com.hbm.ntm.api.redstoneoverradio.RORInteractive.parseInt(params[0], 0, 100);
            setChanged();
        } else if ("FUN:toggle".equals(name)) {
            isOn = !isOn;
            setChanged();
        } else if ("FUN:switch".equals(name) && params.length > 0) {
            if ("on".equals(params[0]) || "off".equals(params[0])) {
                isOn = "on".equals(params[0]);
                setChanged();
            }
        }
        return null;
    }

    public HbmFluidTank getCryogelTank() { return cryogel; }
    public int getWatts() { return watts; }
    public int getBeam() { return beam; }
    public long getPrev() { return prev; }
    public boolean isOn() { return isOn; }
    public int getWattsScaled(int width) { return watts * width / 100; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.dfcEmitter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new DfcEmitterMenu(containerId, inventory, this);
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(cryogel);
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == cryogel.getTankType();
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return FLUID_PORTS;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.INPUT;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-RANGE, -RANGE, -RANGE), worldPosition.offset(RANGE + 1, RANGE + 1, RANGE + 1));
        }
        return cachedRenderBounds;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("power", energy.getPower());
        tag.putInt("watts", watts);
        tag.putLong("joules", joules);
        tag.putLong("prev", prev);
        tag.putBoolean("isOn", isOn);
        cryogel.writeToNbt(tag, "tank");
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("power")) energy.setPower(tag.getLong("power"));
        watts = tag.getInt("watts");
        joules = tag.getLong("joules");
        prev = tag.getLong("prev");
        isOn = tag.getBoolean("isOn");
        cryogel.readFromNbt(tag, "tank");
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putInt(TAG_WATTS, watts);
        tag.putLong(TAG_PREV, prev);
        tag.putInt(TAG_BEAM, beam);
        tag.putBoolean(TAG_ON, isOn);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        watts = tag.getInt(TAG_WATTS);
        prev = tag.getLong(TAG_PREV);
        beam = tag.getInt(TAG_BEAM);
        isOn = tag.getBoolean(TAG_ON);
    }
}
