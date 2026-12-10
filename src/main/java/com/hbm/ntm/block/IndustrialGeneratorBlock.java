package com.hbm.ntm.block;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayBlockProvider;
import com.hbm.ntm.blockentity.IndustrialGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The 1.7.10 industrial-generator memorial: a static model with its original look overlay. */
public class IndustrialGeneratorBlock extends LegacyVisibleMachineBlock implements LegacyLookOverlayBlockProvider {
    public IndustrialGeneratorBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
    }

    @Override
    public void playerWillDestroy(Level level, net.minecraft.core.BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        com.hbm.ntm.util.LegacyPlayerHarvest.dropBeforeRemoval(level, pos, state, player);
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void playerDestroy(Level level, net.minecraft.world.entity.player.Player player, net.minecraft.core.BlockPos pos,
            BlockState state, @Nullable BlockEntity blockEntity, net.minecraft.world.item.ItemStack tool) {
        com.hbm.ntm.util.LegacyPlayerHarvest.finishHarvest(player, state);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IndustrialGeneratorBlockEntity(pos, state);
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos, BlockState viewedState) {
        return LegacyLookOverlay.withTitle(Component.translatable("text.hbm_ntm_rebirth.aa10d5593ef9"), 0xFF8000, 0x804000,
                List.of(Component.translatable("text.hbm_ntm_rebirth.f75d0177d96b")));
    }
}
