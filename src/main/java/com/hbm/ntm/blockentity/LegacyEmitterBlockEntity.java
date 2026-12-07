package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.LegacyEmitterBlock;
import com.hbm.ntm.network.HbmLegacyBufPacketReceiver;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;

public class LegacyEmitterBlockEntity extends BlockEntity implements HbmLegacyBufPacketReceiver, com.hbm.ntm.network.HbmLegacyLoadedTile {
    private final com.hbm.ntm.network.HbmLegacyLoadedTileState legacyLoadedTile = new com.hbm.ntm.network.HbmLegacyLoadedTileState();
    @Override public com.hbm.ntm.network.HbmLegacyLoadedTileState getLegacyLoadedTileState() { return legacyLoadedTile; }
    private static final String TAG_BEAM = "beam";
    private static final String TAG_COLOR = "color";
    private static final String TAG_GIRTH = "girth";
    private static final String TAG_EFFECT = "effect";
    private static final int RANGE = 100;
    private static final int EFFECT_COUNT = 5;

    private int color;
    private int beam;
    private float girth = 0.5F;
    private int effect;

    public LegacyEmitterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEGACY_EMITTER.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LegacyEmitterBlockEntity emitter) {
        if (level.isClientSide || !state.hasProperty(LegacyEmitterBlock.FACING)) {
            return;
        }
        Direction direction = state.getValue(LegacyEmitterBlock.FACING);
        boolean changed = false;
        if (level.getGameTime() % 20L == 0L) {
            int previous = emitter.beam;
            emitter.beam = emitter.scanBeam(level, pos, direction);
            changed = previous != emitter.beam;
        }
        if (emitter.effect == 4 && emitter.beam > 0 && level.getGameTime() % 5L == 0L) {
            emitter.spawnPlasmaBlast(level, pos, direction);
        }
        if (changed) {
            emitter.setChangedAndSync();
        }
        // TileEntityEmitter networkPackNT(150) carried the live beam length
        // and effect presentation state every server tick.
        emitter.sendBufPacket(150);
    }

    private int scanBeam(Level level, BlockPos pos, Direction direction) {
        int result = 0;
        for (int i = 1; i <= RANGE; i++) {
            result = i;
            BlockPos beamPos = pos.relative(direction, i);
            BlockState beamState = level.getBlockState(beamPos);
            if (beamState.blocksMotion()) {
                break;
            }
        }
        return result;
    }

    private void spawnPlasmaBlast(Level level, BlockPos pos, Direction direction) {
        long step = level.getGameTime() / 5L;
        int x = (int) (direction.getStepX() * step % beam);
        int y = (int) (direction.getStepY() * step % beam);
        int z = (int) (direction.getStepZ() * step % beam);
        Vec3 position = Vec3.atCenterOf(pos.offset(x, y, z));
        int particleColor = color != 0
                ? color & 0xFFFFFF
                : Color.HSBtoRGB(level.getGameTime() / 50.0F, 0.5F, 0.25F) & 0xFFFFFF;
        ParticleUtil.spawnEmitterPlasmaBlast(level, position,
                particleColor, direction, girth);
    }

    public int getColor() {
        return color;
    }

    public int getBeam() {
        return beam;
    }

    public float getGirth() {
        return girth;
    }

    public int getEffect() {
        return effect;
    }

    public void setColor(int color) {
        this.color = color & 0xFFFFFF;
        setChangedAndSync();
    }

    public void adjustGirth(float amount) {
        girth = Math.max(0.125F, girth + amount);
        setChangedAndSync();
    }

    public void cycleEffect() {
        effect = (effect + 1) % EFFECT_COUNT;
        setChangedAndSync();
    }

    @Override
    public AABB getRenderBoundingBox() {
        AABB box = new AABB(worldPosition);
        BlockState state = getBlockState();
        if (!state.hasProperty(LegacyEmitterBlock.FACING)) {
            return box.inflate(1.0D);
        }
        int renderRange = beam - 1;
        if (renderRange <= 0) {
            return box.inflate(1.0D);
        }
        Direction direction = state.getValue(LegacyEmitterBlock.FACING);
        Vec3 start = Vec3.atCenterOf(worldPosition);
        Vec3 end = start.add(
                direction.getStepX() * (renderRange + 1.0D),
                direction.getStepY() * (renderRange + 1.0D),
                direction.getStepZ() * (renderRange + 1.0D));
        double pad = Math.max(1.0D, Math.max(girth, girth * 2.25D));
        return box.minmax(new AABB(start, end).inflate(pad));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        tag.putInt("color", color);
        tag.putFloat("girth", girth);
        tag.putInt("effect", effect);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        color = tag.getInt("color");
        girth = tag.contains("girth") ? Math.max(0.125F, tag.getFloat("girth")) : 0.5F;
        effect = Math.floorMod(tag.getInt("effect"), EFFECT_COUNT);
        if (tag.contains("beam")) {
            beam = tag.getInt("beam");
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return createRuntimeSnapshot();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) { applyRuntimeSnapshot(tag); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        applyRuntimeSnapshot(packet.getTag());
    }

    @Override
    public void serializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        // TileEntityEmitter#serialize order.
        data.writeInt(beam);
        data.writeInt(color);
        data.writeFloat(girth);
        data.writeInt(effect);
    }

    @Override
    public void deserializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        beam = Math.max(0, data.readInt());
        color = data.readInt() & 0xFFFFFF;
        girth = Math.max(0.125F, data.readFloat());
        effect = Math.floorMod(data.readInt(), EFFECT_COUNT);
    }

    private CompoundTag createRuntimeSnapshot() {
        CompoundTag tag = new CompoundTag();
        writeLegacyLoadedTileClientTag(tag);
        tag.putInt(TAG_BEAM, beam);
        tag.putInt(TAG_COLOR, color);
        tag.putFloat(TAG_GIRTH, girth);
        tag.putInt(TAG_EFFECT, effect);
        return tag;
    }

    private void applyRuntimeSnapshot(CompoundTag tag) {
        if (tag == null) {
            return;
        }
        readLegacyLoadedTileClientTag(tag);
        beam = Math.max(0, tag.getInt(TAG_BEAM));
        color = tag.getInt(TAG_COLOR) & 0xFFFFFF;
        girth = tag.contains(TAG_GIRTH) ? Math.max(0.125F, tag.getFloat(TAG_GIRTH)) : 0.5F;
        effect = Math.floorMod(tag.getInt(TAG_EFFECT), EFFECT_COUNT);
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
}
