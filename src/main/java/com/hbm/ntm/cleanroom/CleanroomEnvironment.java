package com.hbm.ntm.cleanroom;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.SealedRoomManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Public environment API shared by datapack recipe gates and machine runtimes. */
public final class CleanroomEnvironment {
    public static final TagKey<Block> READERS = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/environment_readers"));
    private CleanroomEnvironment() { }
    private static final java.util.function.BiPredicate<ServerLevel, BlockPos> CLEAN_PROVIDER =
            (level, root) -> level.hasChunkAt(root)
                    && level.getBlockEntity(root) instanceof AirPurifierBlockEntity purifier && purifier.isRoomClean();

    public record Sample(boolean sealed, boolean clean, int volume, int purified) {
        public static final Sample NONE = new Sample(false, false, 0, 0);
    }

    public static boolean isClean(Level level, BlockPos pos) {
        return level instanceof ServerLevel server && server.hasChunkAt(pos)
                && SealedRoomManager.get(server).anyAt(pos, CleanroomBoundary.INSTANCE, CLEAN_PROVIDER);
    }

    public static Sample at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !server.hasChunkAt(pos)) return Sample.NONE;
        Sample best = Sample.NONE;
        for (SealedRoomManager.Handle room : SealedRoomManager.get(server).at(pos, CleanroomBoundary.INSTANCE)) {
            BlockPos root = room.root();
            if (!server.hasChunkAt(root) || !(server.getBlockEntity(root) instanceof AirPurifierBlockEntity purifier)) continue;
            if (purifier.isRoomClean()) return new Sample(true, true, room.volume(), purifier.purifiedVolume());
            if (!best.sealed() || purifier.purifiedVolume() > best.purified()) {
                best = new Sample(true, false, room.volume(), purifier.purifiedVolume());
            }
        }
        return best;
    }

    /** Both machine opt-in and per-recipe demand are checked, failing closed. */
    public static boolean permits(BlockEntity machine, boolean requiresCleanroom) {
        if (!requiresCleanroom) return true;
        return machine != null && machine.getLevel() != null && !machine.isRemoved()
                && machine.getBlockState().is(READERS) && isClean(machine.getLevel(), machine.getBlockPos());
    }

    public static boolean permits(Level level, BlockPos machinePos, boolean requiresCleanroom) {
        if (!requiresCleanroom) return true;
        return level instanceof ServerLevel && machinePos != null && level.hasChunkAt(machinePos)
                && level.getBlockState(machinePos).is(READERS) && isClean(level, machinePos);
    }
}
