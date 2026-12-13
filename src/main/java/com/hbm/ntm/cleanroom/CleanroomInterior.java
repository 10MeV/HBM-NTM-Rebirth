package com.hbm.ntm.cleanroom;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.RoomDoors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Interior equipment permission is independent of its ability to seal an exterior wall. */
public final class CleanroomInterior {
    public static final TagKey<Block> ALLOWED = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/allowed_interior"));
    private CleanroomInterior() { }

    public static boolean allowedState(BlockState state) {
        return state.isAir() || state.is(ALLOWED)
                || state.is(CleanroomBoundary.WALLS) || state.is(CleanroomBoundary.SEALED_CONNECTIONS)
                || state.is(RoomDoors.DOORS);
    }

    public static boolean allowed(ServerLevel level, BlockPos pos, BlockState state) {
        if (allowedState(state)) return true;
        // Resolve ownership, never whitelist the shared dummy carrier itself.
        if (state.hasBlockEntity() && state.is(level.getBlockState(pos).getBlock())) {
            var lookup = MultiblockHelper.findCore(level, pos);
            if (lookup != null && !lookup.pos().equals(pos) && MultiblockHelper.ownsDummy(level, lookup, pos))
                return allowedState(lookup.state());
            // Original blast doors use a separate carrier, confined to six cells above their core.
            if (level.getBlockEntity(pos) instanceof com.hbm.ntm.blockentity.BlastDoorDummyBlockEntity dummy) {
                BlockPos door=dummy.corePos();
                return door.getX()==pos.getX() && door.getZ()==pos.getZ() && pos.getY()>door.getY()
                        && pos.getY()<=door.getY()+6 && level.hasChunkAt(door)
                        && level.getBlockState(door).is(RoomDoors.DOORS)
                        && level.getBlockEntity(door) instanceof com.hbm.ntm.blockentity.BlastDoorBlockEntity;
            }
        }
        return false;
    }
}
