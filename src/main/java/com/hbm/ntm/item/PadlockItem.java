package com.hbm.ntm.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.blockentity.BlastDoorBlockEntity;
import com.hbm.ntm.blockentity.BlastDoorDummyBlockEntity;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;

public class PadlockItem extends KeyPinItem {
    private final double lockMod;

    public PadlockItem(Item.Properties properties, double lockMod) {
        super(properties, true);
        this.lockMod = lockMod;
    }

    public double lockMod() {
        return lockMod;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockEntity target = resolveDoor(context.getLevel(), context.getClickedPos());
        if (target == null) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        boolean applied = target instanceof GenericDoorBlockEntity door
                ? door.tryApplyPadlock(context.getPlayer(), context.getItemInHand())
                : ((BlastDoorBlockEntity) target).tryApplyPadlock(context.getPlayer(), context.getItemInHand());
        return applied ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /** Source ItemLock/CompatExternal lookup, limited to this door migration slice. */
    static BlockEntity resolveDoor(Level level, BlockPos pos) {
        BlockEntity target = level.getBlockEntity(pos);
        if (target instanceof BlastDoorDummyBlockEntity dummy) {
            target = level.getBlockEntity(dummy.corePos());
        } else if (target instanceof MultiblockDummyBlockEntity) {
            target = MultiblockHelper.resolveCoreBlockEntity(level, pos);
        }
        return target instanceof GenericDoorBlockEntity || target instanceof BlastDoorBlockEntity ? target : null;
    }
}
