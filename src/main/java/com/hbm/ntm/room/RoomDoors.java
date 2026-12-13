package com.hbm.ntm.room;

import com.hbm.ntm.block.LegacyModDoorBlock;
import com.hbm.ntm.HbmNtm;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import com.hbm.ntm.blockentity.BlastDoorBlockEntity;
import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

/** Supported HBM door carriers use the actual core state and an explicit allowlist. */
public final class RoomDoors {
    public static final TagKey<Block> DOORS = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/doors"));
    private RoomDoors() { }

    public static @Nullable BlockPos core(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LegacyModDoorBlock) {
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.immutable();
        }
        if (!state.hasBlockEntity()) return null;
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof GenericDoorBlockEntity || entity instanceof BlastDoorBlockEntity) return pos.immutable();
        if (entity instanceof MultiblockDummyBlockEntity dummy && dummy.getCorePos() != null) {
            BlockPos core = dummy.getCorePos();
            if (!level.hasChunkAt(core)) return null;
            BlockEntity owner = level.getBlockEntity(core);
            if (owner instanceof GenericDoorBlockEntity
                    && com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, pos) != null) return core;
        }
        // The original blast-door's dummy has its own carrier.
        if (entity instanceof com.hbm.ntm.blockentity.BlastDoorDummyBlockEntity dummy) {
            BlockPos core = dummy.corePos();
            if (core.getX() == pos.getX() && core.getZ() == pos.getZ()
                    && pos.getY() > core.getY() && pos.getY() <= core.getY() + 6
                    && level.hasChunkAt(core) && level.getBlockEntity(core) instanceof BlastDoorBlockEntity) return core;
        }
        return null;
    }

    public static boolean closed(Level level, BlockPos pos) {
        BlockPos core = core(level, pos);
        if (core == null || !level.hasChunkAt(core)) return false;
        BlockState state = level.getBlockState(core);
        if (!state.is(DOORS)) return false;
        if (state.getBlock() instanceof LegacyModDoorBlock) {
            if (!level.hasChunkAt(core.above())) return false;
            BlockState upper = level.getBlockState(core.above());
            return !state.getValue(DoorBlock.OPEN) && upper.is(state.getBlock())
                    && !upper.getValue(DoorBlock.OPEN);
        }
        BlockEntity entity = level.getBlockEntity(core);
        return entity instanceof GenericDoorBlockEntity generic && generic.state() == GenericDoorBlockEntity.STATE_CLOSED
                || entity instanceof BlastDoorBlockEntity blast && blast.state() == BlastDoorBlockEntity.STATE_CLOSED;
    }
}
