package com.hbm.ntm.util;

import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** BlockDummyable and the three persistent single-block classes drop before removing their BE. */
public final class LegacyPlayerHarvest {
    /** Only modern carriers of the audited source onBlockHarvested contract. */
    public static boolean ownsPreRemovalHarvest(Block block) {
        // These modern multiblock carriers came from plain BlockContainer,
        // which did not inherit BlockDummyable's pre-removal player callback.
        if (block instanceof com.hbm.ntm.block.CustomMissileLauncherBlock
                || block instanceof com.hbm.ntm.block.RtgBlock
                || block instanceof com.hbm.ntm.block.SatelliteDockBlock) return false;
        return block instanceof com.hbm.ntm.block.LegacyXrMultiblockBlock
                || block instanceof com.hbm.ntm.block.LegacyOffsetMultiblockBlock
                || block instanceof com.hbm.ntm.block.RBMKColumnBlock
                || block instanceof com.hbm.ntm.block.RBMKAutoloaderBlock
                || block instanceof com.hbm.ntm.block.FluidBarrelBlock
                || block instanceof com.hbm.ntm.block.MachineBatteryBlock
                || block instanceof com.hbm.ntm.block.CapacitorBlock
                || block instanceof com.hbm.ntm.block.LegacyLanternBlock
                || block instanceof com.hbm.ntm.block.IndustrialGeneratorBlock
                || block instanceof com.hbm.ntm.block.LegacySmallPylonBlock;
    }

    public static void dropBeforeRemoval(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && !player.getAbilities().instabuild) {
            // Their onBlockHarvested explicitly used fortune=0 and bypassed silk harvest.
            HbmItemPoolRegistry.rollBlockActionTable(server, state.getBlock().getLootTable(), pos, state,
                    player, ItemStack.EMPTY).forEach(stack -> Block.popResource(level, pos, stack));
        }
    }

    public static void finishHarvest(Player player, BlockState state) {
        player.awardStat(Stats.BLOCK_MINED.get(state.getBlock()));
        player.causeFoodExhaustion(0.025F);
    }

    private LegacyPlayerHarvest() { }
}
