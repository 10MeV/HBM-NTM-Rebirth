package com.hbm.ntm.item;

import java.util.function.Consumer;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Uses the same multiblock placement and client-only renderer bridge as EUV. */
public final class SemiconductorMachineBlockItem extends MultiblockBlockItem {
    public SemiconductorMachineBlockItem(Block block, Properties properties) { super(block, properties); }

    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ClientItemRendererBridge.accept("acceptSemiconductorMachine", consumer);
    }
}
