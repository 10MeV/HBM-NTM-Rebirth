package com.hbm.ntm.util;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Delivery physics from 1.7.10 BlockBase#dismantle and Landmine's identical callback.
 * Output identities and counts have already been resolved by the action loot table.
 */
public final class HbmBlockDropDelivery {
    public static void dismantled(ServerLevel level, BlockPos pos, List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            float x = level.random.nextFloat() * 0.6F + 0.2F;
            float y = level.random.nextFloat() * 0.2F;
            float z = level.random.nextFloat() * 0.6F + 0.2F;
            ItemEntity item = new ItemEntity(level, pos.getX() + x, pos.getY() + y + 1,
                    pos.getZ() + z, stack);
            float speed = 0.05F;
            item.setDeltaMovement((float) level.random.nextGaussian() * speed,
                    (float) level.random.nextGaussian() * speed + 0.2F,
                    (float) level.random.nextGaussian() * speed);
            level.addFreshEntity(item);
        }
    }

    private HbmBlockDropDelivery() { }
}
