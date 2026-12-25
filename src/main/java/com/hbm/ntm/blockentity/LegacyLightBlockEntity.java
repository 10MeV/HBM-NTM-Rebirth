package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.LegacyDirectionalShapeBlock;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class LegacyLightBlockEntity extends BlockEntity {
    public static final long FLOODLIGHT_MAX_POWER = 5_000L;
    private static final long FLOODLIGHT_CONSUMPTION = 100L;
    private static final int FLOODLIGHT_BEAM_COUNT = 15;
    private static final int FLOODLIGHT_RANGE = 63;
    private static final int FLOODLIGHT_RESTART_DELAY = 60;

    private float rotation;
    private long power;
    private int delay;
    private boolean on;
    private Direction lastSubscribedInputSide;
    private final BlockPos[] lightPos = new BlockPos[FLOODLIGHT_BEAM_COUNT];
    private LazyOptional<IEnergyStorage> energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter((HbmEnergyReceiver) this, true, false, live));

    public LegacyLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEGACY_LIGHT.get(), pos, state);
    }

    public static LegacyLightBlockEntity create(BlockPos pos, BlockState state) {
        return isFloodlight(state) ? new FloodlightBlockEntity(pos, state) : new LegacyLightBlockEntity(pos, state);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        // Finite envelope of the source OBJ around its attachment/pivot, including modular roll.
        if (isFloodlight(getBlockState()))
            return new net.minecraft.world.phys.AABB(worldPosition).inflate(1.5);
        Direction face=getBlockState().getValue(LegacyDirectionalShapeBlock.FACE);
        Vec3 anchor=Vec3.atCenterOf(worldPosition).add(-face.getStepX()*.5,-face.getStepY()*.5,-face.getStepZ()*.5);
        // Largest spotlight vertex: fluorescent (.125, .3125, .5), radius < .603.
        return new net.minecraft.world.phys.AABB(anchor,anchor).inflate(.603);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LegacyLightBlockEntity blockEntity) {
        if (level.isClientSide || !isFloodlight(state) || !(blockEntity instanceof HbmEnergyReceiver receiver)) {
            return;
        }

        Direction inputSide = state.getValue(LegacyDirectionalShapeBlock.FACE).getOpposite();
        // Floodlight's legacy TileEntity retries its one back-side receiver
        // every server tick, including immediately after a cable replacement.
        HbmEnergyUtil.subscribeReceiverToNeighborNetwork(level, pos, inputSide, receiver);
        blockEntity.lastSubscribedInputSide = inputSide;

        if (blockEntity.delay > 0) {
            blockEntity.delay--;
            if (blockEntity.delay == 0 || level.getGameTime() % 20L == 0L) {
                blockEntity.setChanged();
            }
            return;
        }

        if (blockEntity.power >= FLOODLIGHT_CONSUMPTION) {
            blockEntity.power -= FLOODLIGHT_CONSUMPTION;
            if (!blockEntity.on) {
                blockEntity.on = true;
                blockEntity.castLights();
                blockEntity.setChangedAndSync();
            } else if (level.getGameTime() % 5L == 0L) {
                int index = (int) Math.abs((level.getGameTime() / 5L) % blockEntity.lightPos.length);
                blockEntity.castLight(index);
                blockEntity.setChanged();
            }
            return;
        }

        if (blockEntity.on) {
            blockEntity.on = false;
            blockEntity.delay = FLOODLIGHT_RESTART_DELAY;
            blockEntity.destroyLights();
            blockEntity.setChangedAndSync();
        }
    }

    public float rotation() {
        return rotation;
    }

    public long power() {
        return power;
    }

    public long getPower() {
        return power;
    }

    public int delay() {
        return delay;
    }

    public boolean isOn() {
        return on;
    }

    public void setPower(long power) {
        long clamped = Math.max(0L, Math.min(FLOODLIGHT_MAX_POWER, power));
        if (this.power != clamped) {
            this.power = clamped;
            setChanged();
        }
    }

    public long getMaxPower() {
        return FLOODLIGHT_MAX_POWER;
    }

    public void setDelay(int delay) {
        this.delay = Math.max(0, delay);
        setChangedAndSync();
    }

    public void setOn(boolean on) {
        this.on = on;
        setChangedAndSync();
    }

    public void setRotationFromPlacement(float playerPitch, float playerYaw, Direction face) {
        setRotationFromPlayer(playerPitch, playerYaw, face);
    }

    public void setRotationFromPlayer(float playerPitch, float playerYaw, Direction face) {
        float result = playerPitch;
        if (face == Direction.DOWN || face == Direction.UP) {
            int quadrant = LegacyDirectionalShapeBlock.legacyYawQuadrant(playerYaw);
            if (face == Direction.UP && (quadrant == 0 || quadrant == 1)) {
                result = 180.0F - result;
            }
            if (face == Direction.DOWN && (quadrant == 0 || quadrant == 3)) {
                result = 180.0F - result;
            }
        }
        rotation = -Math.round(result / 5.0F) * 5.0F;
        if (on) {
            destroyLights();
        }
        setChangedAndSync();
    }

    public BlockPos lightPos(int index) {
        return index >= 0 && index < lightPos.length ? lightPos[index] : null;
    }

    private void castLight(int index) {
        BlockPos newPos = getRayEndpoint(index);
        BlockPos oldPos = lightPos[index];
        lightPos[index] = null;

        if (newPos == null || !newPos.equals(oldPos)) {
            destroyLightAt(index, oldPos);
        }

        if (newPos == null || level == null || !level.isInWorldBounds(newPos)) {
            return;
        }

        BlockState state = level.getBlockState(newPos);
        // TileEntityFloodlight#castLight only replaced vanilla air.  A
        // replaceable non-air state is still an occupied legacy endpoint and
        // must neither be consumed nor become a temporary beam carrier.
        if (state.isAir()) {
            level.setBlock(newPos, ModBlocks.FLOODLIGHT_BEAM.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(newPos) instanceof FloodlightBeamBlockEntity beam) {
                beam.setSource(this, index);
            }
            lightPos[index] = newPos;
        } else if (state.is(ModBlocks.FLOODLIGHT_BEAM.get())) {
            if (level.getBlockEntity(newPos) instanceof FloodlightBeamBlockEntity beam) {
                beam.setSource(this, index);
            }
            lightPos[index] = newPos;
        }
    }

    private BlockPos getRayEndpoint(int index) {
        if (level == null || index < 0 || index >= lightPos.length) {
            return null;
        }

        int meta = legacyMeta(getBlockState());
        Vec3 dir = new Vec3(1.0D, 0.0D, 0.0D);
        double[] angles = variation(index);

        float adjustedRotation = rotation;
        if (meta == 1 || meta == 7) {
            adjustedRotation = 180.0F - adjustedRotation;
        }
        if (meta == 6) {
            adjustedRotation = 180.0F - adjustedRotation;
        }
        dir = rotateAroundZ(dir, adjustedRotation * Mth.DEG_TO_RAD + angles[0]);

        if (meta == 6 || meta == 7 || meta == 2) {
            dir = rotateAroundY(dir, Math.PI / 2.0D);
        }
        if (meta == 3) {
            dir = rotateAroundY(dir, -Math.PI / 2.0D);
        }
        if (meta == 4) {
            dir = rotateAroundY(dir, Math.PI);
        }
        dir = rotateAroundY(dir, angles[1]);

        for (int i = 1; i <= FLOODLIGHT_RANGE; i++) {
            BlockPos scan = rayPos(dir, i);
            if (scan.equals(worldPosition)) {
                continue;
            }
            if (!level.isInWorldBounds(scan)) {
                return null;
            }
            BlockState state = level.getBlockState(scan);
            if (state.getLightBlock(level, scan) < 127) {
                continue;
            }
            return i > 1 ? rayPos(dir, i - 1) : null;
        }

        return null;
    }

    private BlockPos rayPos(Vec3 dir, int distance) {
        return new BlockPos(
                (int) Math.floor(worldPosition.getX() + 0.5D + dir.x * distance),
                (int) Math.floor(worldPosition.getY() + 0.5D + dir.y * distance),
                (int) Math.floor(worldPosition.getZ() + 0.5D + dir.z * distance));
    }

    private void castLights() {
        for (int i = 0; i < lightPos.length; i++) {
            castLight(i);
        }
    }

    private void destroyLight(int index) {
        destroyLightAt(index, lightPos[index]);
        lightPos[index] = null;
    }

    private void destroyLightAt(int index, @Nullable BlockPos pos) {
        if (level == null || pos == null || !level.isLoaded(pos) || !level.getBlockState(pos).is(ModBlocks.FLOODLIGHT_BEAM.get())) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof FloodlightBeamBlockEntity beam) {
            BlockPos recorded = lightPos(index);
            if (recorded == null || recorded.equals(pos)) {
                level.removeBlock(pos, false);
            }
        }
    }

    private void destroyLights() {
        for (int i = 0; i < lightPos.length; i++) {
            destroyLight(i);
        }
    }

    private static double[] variation(int index) {
        return new double[] {
                ((index / 3) - 2) * 7.5D * Mth.DEG_TO_RAD,
                ((index % 3) - 1) * 15.0D * Mth.DEG_TO_RAD
        };
    }

    private static Vec3 rotateAroundZ(Vec3 vec, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(vec.x * cos - vec.y * sin, vec.y * cos + vec.x * sin, vec.z);
    }

    private static Vec3 rotateAroundY(Vec3 vec, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(vec.x * cos + vec.z * sin, vec.y, vec.z * cos - vec.x * sin);
    }

    private static int legacyMeta(BlockState state) {
        int meta = state.getValue(LegacyDirectionalShapeBlock.FACE).get3DDataValue();
        if ((meta == 0 || meta == 1) && state.getValue(LegacyDirectionalShapeBlock.TOP_BOTTOM_ROTATED)) {
            return meta + 6;
        }
        return meta;
    }

    private static boolean isFloodlight(BlockState state) {
        return state.getBlock() == ModBlocks.legacyBlock("floodlight").get();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putFloat("rotation", rotation);
        tag.putLong("power", power);
        tag.putInt("delay", delay);
        tag.putBoolean("isOn", on);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        rotation = tag.getFloat("rotation");
        power = tag.getLong("power");
        delay = tag.getInt("delay");
        on = tag.getBoolean("isOn");
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter((HbmEnergyReceiver) this, true, false, live));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ENERGY && this instanceof HbmEnergyReceiver && isFloodlight(getBlockState())
                && (side == null || side == getBlockState().getValue(LegacyDirectionalShapeBlock.FACE).getOpposite())) {
            return energyHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientSyncTag(tag);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        readClientSyncTag(packet.getTag());
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("rotation", rotation);
        tag.putLong("power", power);
        tag.putInt("delay", delay);
        tag.putBoolean("isOn", on);
        return tag;
    }

    private void readClientSyncTag(CompoundTag tag) {
        if (tag == null) {
            return;
        }
        rotation = tag.getFloat("rotation");
        power = tag.getLong("power");
        delay = Math.max(0, tag.getInt("delay"));
        on = tag.getBoolean("isOn");
    }
}
