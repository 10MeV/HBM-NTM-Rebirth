package com.hbm.ntm.room;

import com.hbm.ntm.HbmNtm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public enum CleanroomBoundary implements RoomBoundaryPolicy {
    INSTANCE;
    public static final TagKey<Block> WALLS = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/walls"));
    public static final TagKey<Block> SEALED_CONNECTIONS = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/sealed_connections"));

    @Override public Cell classify(ServerLevel level, BlockPos pos, BlockState state) {
        if (airVolume(state)) return Cell.AIR;
        if (solidBoundary(level, pos, state)) return Cell.WALL;
        if ((state.hasBlockEntity() || state.getBlock() instanceof com.hbm.ntm.block.LegacyModDoorBlock)
                && RoomDoors.closed(level, pos)) return Cell.WALL;
        return com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level, pos, state) ? Cell.INTERIOR : Cell.CONTAMINATING;
    }

    static boolean solidBoundary(ServerLevel level, BlockPos pos, BlockState state) {
        return (state.is(WALLS) || state.is(SEALED_CONNECTIONS))
                && Block.isShapeFullBlock(state.getCollisionShape(level, pos));
    }

    public static boolean airVolume(BlockState state) {
        return state.isAir() || state.is(com.hbm.ntm.registry.ModBlocks.SPOTLIGHT_BEAM.get());
    }
}
