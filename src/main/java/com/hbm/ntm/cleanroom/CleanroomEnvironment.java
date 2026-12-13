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
import org.jetbrains.annotations.Nullable;

/** Public environment API shared by datapack recipe gates and machine runtimes. */
public final class CleanroomEnvironment {
    public static final TagKey<Block> READERS = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/environment_readers"));
    private CleanroomEnvironment() { }
    private static final java.util.function.BiPredicate<ServerLevel, BlockPos> CLEAN_PROVIDER =
            (level, root) -> level.hasChunkAt(root)
                    && level.getBlockEntity(root) instanceof AirPurifierBlockEntity purifier && purifier.isRoomClean();
    private static final java.util.function.BiPredicate<ServerLevel, BlockPos> POWERED_PROVIDER =
            (level, root) -> level.hasChunkAt(root)
                    && level.getBlockEntity(root) instanceof AirPurifierBlockEntity purifier && purifier.isEnvironmentPowered();
    private static final java.util.function.BiPredicate<ServerLevel, BlockPos> SUPPLIED_PROVIDER =
            (level, root) -> level.hasChunkAt(root)
                    && level.getBlockEntity(root) instanceof AirPurifierBlockEntity purifier && purifier.hasDoorRevalidationPower();

    public record Sample(boolean sealed, boolean powered, int volume, double percent) {
        public static final Sample NONE = new Sample(false, false, 0, 0);
        public boolean clean() { return meets(100); }
        public boolean meets(double minimumPercent) {
            validateThreshold(minimumPercent);
            return sealed && powered && volume > 0 && percent >= minimumPercent;
        }
        /** Legacy display estimate, not an independently stored progress counter. */
        @Deprecated public int purified() { return (int) (percent / 100.0 * volume); }
    }

    /** Only a verified sample carries a live provider. The fraction includes this tick's passive
     * loss before any purifier contributions. Neither waiting nor failure is a zero reading. */
    public record CycleSample(boolean waiting, double fraction, @Nullable BlockPos provider) {
        public static final CycleSample WAITING = new CycleSample(true, Double.NaN, null);
        public static final CycleSample FAILED = new CycleSample(false, Double.NaN, null);
        public boolean verified() { return provider != null; }
    }

    /** The saved root identifies a pending proof across world reloads. It never grants authority. */
    public static CycleSample cycleSample(BlockEntity machine, @Nullable BlockPos previousProvider) {
        if (machine == null || !(machine.getLevel() instanceof ServerLevel server)) return CycleSample.FAILED;
        if (!server.getServer().isSameThread() || !server.hasChunkAt(machine.getBlockPos())) return CycleSample.WAITING;
        if (!installedReader(machine, server)) return CycleSample.FAILED;
        return SealedRoomManager.get(server).cycleSampleAt(machine.getBlockPos(), previousProvider);
    }

    public static boolean isClean(Level level, BlockPos pos) {
        return pos != null && level instanceof ServerLevel server && server.getServer().isSameThread() && server.hasChunkAt(pos)
                && SealedRoomManager.get(server).anyAt(pos, CleanroomBoundary.INSTANCE, CLEAN_PROVIDER);
    }

    public static Sample at(Level level, BlockPos pos) {
        if (pos == null || !(level instanceof ServerLevel server) || !server.getServer().isSameThread() || !server.hasChunkAt(pos)) return Sample.NONE;
        return SealedRoomManager.get(server).cleanroomSampleAt(pos);
    }

    /** NaN is unavailable, never a zero-cleanliness observation. Caller records only actual processing ticks. */
    public static double verifiedCleanlinessFraction(BlockEntity machine) {
        ServerLevel server = readerLevel(machine);
        if (server == null) return Double.NaN;
        return SealedRoomManager.get(server).verifiedCleanlinessFractionAt(machine.getBlockPos(), POWERED_PROVIDER);
    }

    /** A detached or replaced block entity must not borrow another machine's verified position. */
    private static ServerLevel readerLevel(BlockEntity machine) {
        if (machine == null || !(machine.getLevel() instanceof ServerLevel server)
                || !server.getServer().isSameThread() || !server.hasChunkAt(machine.getBlockPos())) return null;
        return installedReader(machine, server) ? server : null;
    }

    /** Called on the server thread only, after the chunk availability check. */
    private static boolean installedReader(BlockEntity machine, ServerLevel server) {
        return !machine.isRemoved() && machine.getBlockState().is(READERS)
                && server.getBlockEntity(machine.getBlockPos()) == machine;
    }

    public static double cleanlinessPercent(Level level, BlockPos pos) { return at(level, pos).percent(); }
    /** Defer destructive quality decisions during door-only proof, without granting processing permission. */
    public static boolean isDoorRevalidating(Level level, BlockPos pos) {
        return pos != null && level instanceof ServerLevel server && server.getServer().isSameThread() && server.hasChunkAt(pos)
                && SealedRoomManager.get(server).revalidatingDoorAt(pos, SUPPLIED_PROVIDER);
    }
    /** Preserve existing progress and sensitive stacks while a previously clean room is being verified. */
    public static boolean isRevalidating(Level level, BlockPos pos) {
        return pos != null && level instanceof ServerLevel server && server.getServer().isSameThread() && server.hasChunkAt(pos)
                && SealedRoomManager.get(server).revalidatingAt(pos, SUPPLIED_PROVIDER, false);
    }
    public static boolean meets(Level level, BlockPos pos, double minimumPercent) {
        validateThreshold(minimumPercent);
        return pos != null && level instanceof ServerLevel server && server.getServer().isSameThread() && server.hasChunkAt(pos)
                && SealedRoomManager.get(server).meetsAt(pos, CleanroomBoundary.INSTANCE, minimumPercent, POWERED_PROVIDER);
    }
    private static void validateThreshold(double value) {
        if (!Double.isFinite(value) || value < 0 || value > 100) throw new IllegalArgumentException("Cleanliness threshold must be finite and within 0..100");
    }

    public static boolean permits(BlockEntity machine, double minimumPercent) {
        validateThreshold(minimumPercent);
        ServerLevel server = readerLevel(machine);
        return server != null && SealedRoomManager.get(server).meetsAt(machine.getBlockPos(),
                CleanroomBoundary.INSTANCE, minimumPercent, POWERED_PROVIDER);
    }

    public static boolean permits(Level level, BlockPos machinePos, double minimumPercent) {
        validateThreshold(minimumPercent);
        return level instanceof ServerLevel server && server.getServer().isSameThread() && machinePos != null && level.hasChunkAt(machinePos)
                && level.getBlockState(machinePos).is(READERS) && meets(level, machinePos, minimumPercent);
    }

    /** Recipe gates use the same pre-contribution low as paid cycles. A full display
     * after a purifier tick cannot authorize a recipe earlier in one tick order. */
    public static boolean permits(BlockEntity machine, boolean requiresCleanroom) {
        return !requiresCleanroom || verifiedCleanlinessFraction(machine) == 1;
    }

    public static boolean permits(Level level, BlockPos machinePos, boolean requiresCleanroom) {
        if (!requiresCleanroom) return true;
        return level instanceof ServerLevel server && server.getServer().isSameThread() && machinePos != null && level.hasChunkAt(machinePos)
                && level.getBlockState(machinePos).is(READERS)
                && SealedRoomManager.get(server).verifiedCleanlinessFractionAt(machinePos, POWERED_PROVIDER) == 1;
    }
}
