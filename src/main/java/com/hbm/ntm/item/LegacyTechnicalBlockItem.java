package com.hbm.ntm.item;

import java.util.Map;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Source technical ItemBlocks used by forced createStackedBlock, without remapping vanilla block items. */
public final class LegacyTechnicalBlockItem extends BlockItem {
    public LegacyTechnicalBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
        // Keep vanilla seeds/carrots and AIR identities intact for ordinary gameplay.
        // Only the explicit source forced-silk tables produce this hidden carrier.
    }
}
