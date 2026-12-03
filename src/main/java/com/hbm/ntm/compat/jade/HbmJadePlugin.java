package com.hbm.ntm.compat.jade;

import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import net.minecraft.world.phys.BlockHitResult;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** User-authorized machine identity bridge; leaves the actual ray trace and collision intact. */
@WailaPlugin
public final class HbmJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addRayTraceCallback((hit, accessor, original) -> {
            if (!(accessor instanceof BlockAccessor block)
                    || !(block.getBlockEntity() instanceof MultiblockDummyBlockEntity)) {
                return accessor;
            }
            var core = MultiblockHelper.findCore(block.getLevel(), block.getPosition());
            if (core == null || core.pos().equals(block.getPosition())) {
                return accessor;
            }
            // Resolve the real loaded core, so Jade's name, icon and data providers all
            // refer to the machine. Do not mutate its world block or fake an item name.
            BlockHitResult coreHit = block.getHitResult().withPosition(core.pos());
            return registration.blockAccessor().from(block).hit(coreHit)
                    .blockState(block.getLevel().getBlockState(core.pos()))
                    .blockEntity(() -> block.getLevel().getBlockEntity(core.pos())).build();
        });
    }
}
