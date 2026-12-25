package com.hbm.ntm.item;

import java.util.function.Consumer;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class BlackHoleCompressorBlockItem extends MultiblockBlockItem {
    public BlackHoleCompressorBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ClientItemRendererBridge.accept("acceptBlackHoleCompressor", consumer);
    }
}
