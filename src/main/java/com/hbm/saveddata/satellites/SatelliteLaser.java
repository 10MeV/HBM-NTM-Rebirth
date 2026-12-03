package com.hbm.saveddata.satellites;

import com.hbm.ntm.entity.logic.DeathBlastEntity;
import com.hbm.ntm.satellite.LegacySatelliteType;
import com.hbm.ntm.world.WorldUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

public class SatelliteLaser extends SatelliteBase {
    public static final String CMD_FIRE = "fire";
    public static final String CMD_CANFIRE = "canfire";
    public static final int CHARGE_TIME = 5 * 60 * 20;
    public long lastShot;
    public long lastOp;

    @Override
    public String getType() {
        return "ORBITAL_FUN_PLATFORM_:)";
    }

    public SatelliteLaser() {
        this.ifaceAcs.add(InterfaceActions.HAS_MAP);
        this.ifaceAcs.add(InterfaceActions.SHOW_COORDS);
        this.ifaceAcs.add(InterfaceActions.CAN_CLICK);
        this.satIface = Interfaces.SAT_PANEL;
    }

    @Override
    public LegacySatelliteType type() {
        return LegacySatelliteType.LASER;
    }

    @Override
    public void save(CompoundTag tag) {
        super.save(tag);
        tag.putLong("lastShot", lastShot);
        tag.putLong("lastOp", lastOp);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        lastShot = tag.getLong("lastShot");
        lastOp = tag.getLong("lastOp");
    }

    @Override
    public long lastOperationMillis() {
        return lastOp;
    }

    @Override
    public void setLastOperationMillis(long timeMillis) {
        lastOp = timeMillis;
    }

    @Override
    public void onClick(ServerLevel level, int x, int z) {
        tryClick(level, x, z);
    }

    @Override
    public void onCommandImpl(ServerLevel level, String... command) {
        if (command == null || command.length == 0) {
            return;
        }
        if (CMD_FIRE.equals(command[0])) {
            deathBlast(level, targetX, targetZ);
        } else if (CMD_CANFIRE.equals(command[0])) {
            tx = Boolean.toString(lastShot + CHARGE_TIME < level.getGameTime()).toUpperCase(java.util.Locale.US);
        }
    }

    @Override
    public void onCoordAction(ServerLevel level, net.minecraft.server.level.ServerPlayer player, int x, int y, int z) {
        setTarget(x, z);
        deathBlast(level, x, z);
    }

    public void deathBlast(ServerLevel level, int x, int z) {
        if (lastShot + CHARGE_TIME < level.getGameTime()) {
            lastShot = level.getGameTime();
            level.getChunk(x >> 4, z >> 4);
            DeathBlastEntity blast = new DeathBlastEntity(level);
            blast.setPos(x, WorldUtil.legacyGetHeightValue(level, x, z), z);
            level.addFreshEntity(blast);
        }
    }

    @Override
    public boolean tryClick(ServerLevel level, int x, int z) {
        if (lastOp + 10_000L >= System.currentTimeMillis()) {
            return false;
        }
        lastOp = System.currentTimeMillis();

        int y = WorldUtil.legacyGetHeightValue(level, x, z);
        DeathBlastEntity blast = new DeathBlastEntity(level);
        blast.setPos(x, y, z);
        level.addFreshEntity(blast);
        return true;
    }
}
