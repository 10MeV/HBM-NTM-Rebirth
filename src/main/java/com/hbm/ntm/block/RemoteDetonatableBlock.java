package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public interface RemoteDetonatableBlock {
    BombReturnCode detonateFromRemote(Level level, BlockPos pos);

    /** The old detonators accepted IBomb, including a door's clicked dummy cell. */
    static RemoteDetonatableBlock find(Level level, BlockPos pos) {
        var block = level.getBlockState(pos).getBlock();
        if (block instanceof RemoteDetonatableBlock remote) {
            return remote;
        }
        if (block instanceof com.hbm.ntm.api.block.Bomb bomb) {
            return (world, target) -> BombReturnCode.valueOf(bomb.explode(world, target).name());
        }
        var core = com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, pos);
        if (core != null && core.state().getBlock() instanceof GenericDoorBlock door) {
            return (world, target) -> BombReturnCode.valueOf(door.explode(world, target).name());
        }
        return null;
    }

    enum BombReturnCode {
        UNDEFINED(false, ""),
        DETONATED(true, "bomb.detonated"),
        TRIGGERED(true, "bomb.triggered"),
        LAUNCHED(true, "bomb.launched"),
        ERROR_MISSING_COMPONENT(false, "bomb.missingComponent"),
        ERROR_INCOMPATIBLE(false, "bomb.incompatible"),
        ERROR_NO_BOMB(false, "bomb.nobomb");

        private final boolean successful;
        private final String translationKey;

        BombReturnCode(boolean successful, String translationKey) {
            this.successful = successful;
            this.translationKey = translationKey;
        }

        public boolean wasSuccessful() {
            return successful;
        }

        public String translationKey() {
            return translationKey;
        }
    }
}
