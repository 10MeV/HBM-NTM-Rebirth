package com.hbm.ntm.item;

import java.util.function.Consumer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Source-backed custom inventory model; placement remains the ordinary single block path. */
public final class CranePartitionerBlockItem extends BlockItem {
    public CranePartitionerBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ClientItemRendererBridge.accept("acceptCranePartitioner", consumer);
    }
}
