package com.hbm.saveddata.satellites;

import com.hbm.ntm.satellite.LegacySatelliteType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class SatelliteResonator extends SatelliteBase {
    @Override
    public String getType() {
        return "XEN_RELAY";
    }

    public SatelliteResonator() {
        this.coordAcs.add(CoordActions.HAS_Y);
        this.satIface = Interfaces.SAT_COORD;
    }

    @Override
    public LegacySatelliteType type() {
        return LegacySatelliteType.RESONATOR;
    }

    @Override
    public void onCoordAction(ServerLevel level, ServerPlayer player, int x, int y, int z) {
        tryCoordAction(level, player, x, y, z);
    }

    @Override
    public boolean tryCoordAction(ServerLevel level, ServerPlayer player, int x, int y, int z) {
        playTeleportSound(level, player);
        player.stopRiding();
        level.getChunk(x >> 4, z >> 4);
        // ItemSatInterface's old -1 sentinel was below the legacy world bottom.
        // Preserve that meaning while accepting every modern in-range negative Y.
        if (y < level.getMinBuildHeight()) {
            y = com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(level, x, z);
        }
        player.teleportTo(level, x + 0.5D, y, z + 0.5D, player.getYRot(), player.getXRot());
        playTeleportSound(level, player);
        return true;
    }
}
