package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.ParticleAcceleratorBlock;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class PABeamlineBlockEntity extends PABlockEntity implements PAParticleUser, com.hbm.ntm.fluid.HbmFluidConnector {
    private static final String TAG_WINDOW = "window";
    private static final String TAG_DID_PASS = "didPass";
    private static final PortLayout PORTS = new PortLayout(List.of());

    private boolean window;
    private boolean didPass;
    private float light;
    private float prevLight;

    public PABeamlineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PA_BEAMLINE.get(), pos, state, ParticleAcceleratorBlock.Variant.BEAMLINE, 0, 0L);
    }

    @Override
    public void serverTick() {
        if (level != null && !level.isClientSide) {
            // Consecutive passes have identical bytes but each must restart the window flash.
            if (window && didPass) {
                sendBufPacketThreaded(150);
            } else {
                networkPackNT(150);
            }
        }
    }

    @Override
    public void serializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        data.writeBoolean(window);
        data.writeBoolean(didPass);
        didPass = false;
    }

    @Override
    public void deserializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        window = data.readBoolean();
        didPass = data.readBoolean();
        if (didPass) light = 2.0F;
    }

    public void clientTick() {
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, worldPosition)) {
            prevLight = 0.0F;
            light = 0.0F;
            return;
        }
        prevLight = light;
        if (light > 0.0F) {
            light -= 0.25F;
        }
        if (light > prevLight) {
            prevLight = light;
        }
    }

    public void toggleWindow() {
        window = !window;
        setChanged();
        syncWindowBlockState(true);
    }

    public boolean hasWindow() {
        return window;
    }

    public float getFlash(float partialTick) {
        return prevLight + (light - prevLight) * partialTick;
    }

    @Override
    protected PortLayout portLayout() {
        return PORTS;
    }

    @Override
    public boolean canConnectFluid(com.hbm.ntm.fluid.FluidType type, Direction side) {
        return false;
    }

    @Override
    public boolean canParticleEnter(PASourceBlockEntity.Particle particle, Direction dir, BlockPos entryPos) {
        Direction beam = beamSide(facing());
        return worldPosition.relative(beam.getOpposite()).equals(entryPos) && beam == dir;
    }

    @Override
    public void onParticleEnter(PASourceBlockEntity.Particle particle, Direction dir) {
        particle.addDistance(3);
        didPass = true;
    }

    @Override
    public BlockPos getParticleExitPos(PASourceBlockEntity.Particle particle) {
        return worldPosition.relative(beamSide(facing()), 2);
    }

    @Override
    protected void loadPa(CompoundTag tag) {
        window = tag.getBoolean(TAG_WINDOW);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        syncWindowBlockState(false);
    }

    @Override
    protected void savePa(CompoundTag tag) {
        tag.putBoolean(TAG_WINDOW, window);
    }

    @Override
    protected void writePaClientSync(CompoundTag tag) {
        tag.putBoolean(TAG_WINDOW, window);
        tag.putBoolean(TAG_DID_PASS, didPass);
    }

    @Override
    protected void readPaClientSync(CompoundTag tag) {
        if (tag.contains(TAG_WINDOW)) {
            window = tag.getBoolean(TAG_WINDOW);
        }
        didPass = tag.getBoolean(TAG_DID_PASS);
        if (level != null && level.isClientSide && didPass) {
            light = 2.0F;
        }
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition).inflate(1.0D, 0.0D, 1.0D);
        }
        return cachedRenderBounds;
    }

    private void syncWindowBlockState(boolean forcePacket) {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (state.hasProperty(ParticleAcceleratorBlock.WINDOW)
                && state.getValue(ParticleAcceleratorBlock.WINDOW) != window) {
            BlockState updated = state.setValue(ParticleAcceleratorBlock.WINDOW, window);
            level.setBlock(worldPosition, updated, Block.UPDATE_ALL);
            level.sendBlockUpdated(worldPosition, state, updated, Block.UPDATE_ALL);
        } else if (forcePacket) {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
        }
    }
}
