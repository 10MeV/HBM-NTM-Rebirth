package com.hbm.saveddata.satellites;

import com.hbm.ntm.satellite.LegacySatelliteType;
import com.hbm.ntm.entity.projectile.TomProjectileEntity;
import com.hbm.ntm.satellite.SatelliteSavedData;
import com.hbm.ntm.util.AchievementHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class SatelliteHorizons extends SatelliteBase {
    public static final String CMD_FIRE = "fire";
    // The current legacy source deliberately uses this spelling for CANFIRE.
    public static final String CMD_CANFIRE = "settarget";

    @Override
    public String getType() {
        return "PAYLOAD_UNKNOWN";
    }

    boolean used = false;

    public SatelliteHorizons() {
        this.satIface = Interfaces.SAT_COORD;
    }

    @Override
    public LegacySatelliteType type() {
        return LegacySatelliteType.HORIZONS;
    }

    @Override
    public void onOrbit(ServerLevel level, double x, double y, double z) {
        super.onOrbit(level, x, y, z);
        for (ServerPlayer player : level.players()) {
            AchievementHandler.award(player, AchievementHandler.HORIZONS_START);
        }
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putBoolean("used", used);
    }

    @Override
    public void load(CompoundTag tag) {
        used = tag.getBoolean("used");
    }

    public boolean used() {
        return used;
    }

    @Override
    public void onCommandImpl(ServerLevel level, String... command) {
        if (command == null || command.length == 0) {
            return;
        }
        if (CMD_FIRE.equals(command[0])) {
            tryCoordAction(level, null, targetX, -1, targetZ);
        } else if (CMD_CANFIRE.equals(command[0])) {
            tx = Boolean.toString(!used).toUpperCase(java.util.Locale.US);
        }
    }

    @Override
    public void onCoordAction(ServerLevel level, ServerPlayer player, int x, int y, int z) {
        tryCoordAction(level, player, x, y, z);
    }

    @Override
    public boolean tryCoordAction(ServerLevel level, ServerPlayer player, int x, int y, int z) {
        setTarget(x, z);
        return launchTom(level, x, z);
    }

    /** Public source entry point used by the satellite command path. */
    public void theHorizons(ServerLevel level, int x, int z) {
        launchTom(level, x, z);
    }

    private boolean launchTom(ServerLevel level, int x, int z) {
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return false;
        }
        if (used) {
            return false;
        }
        used = true;
        SatelliteSavedData.get(level).markDirty();

        TomProjectileEntity tom = new TomProjectileEntity(level);
        tom.setPos(x + 0.5D, 600.0D, z + 0.5D);
        level.getChunk(x >> 4, z >> 4);
        level.addFreshEntity(tom);

        for (ServerPlayer worldPlayer : level.players()) {
            AchievementHandler.award(worldPlayer, AchievementHandler.HORIZONS_END);
        }
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("text.hbm_ntm_rebirth.fd46d514f5a0").withStyle(ChatFormatting.RED), false);
        return true;
    }
}
