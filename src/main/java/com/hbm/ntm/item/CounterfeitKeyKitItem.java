package com.hbm.ntm.item;

import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.blockentity.BlastDoorBlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;

/** ItemCounterfeitKeys item-use path, including crouching past a door's block interaction. */
public final class CounterfeitKeyKitItem extends LegacyLoreItem {
    public CounterfeitKeyKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var target = PadlockItem.resolveDoor(context.getLevel(), context.getClickedPos());
        if (target == null || player == null) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        var lock = target instanceof GenericDoorBlockEntity door ? door.lockState()
                : ((BlastDoorBlockEntity) target).lockState();
        return lock.tryCreateCounterfeitKeys(player, context.getHand())
                ? InteractionResult.CONSUME : InteractionResult.PASS;
    }
}
