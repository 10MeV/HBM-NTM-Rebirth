package com.hbm.ntm.ability;

import java.util.LinkedHashMap;
import java.util.Map;
import com.hbm.ntm.item.HbmAbilityToolItem;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public record ToolHarvestContext(Level level, BlockPos pos, Player player, ItemStack toolStack,
                                 BlockState state, @Nullable BlockEntity blockEntity, BlockPos dropOrigin,
                                 Map<Enchantment, Integer> originalEnchantments) {
    private static final ThreadLocal<ToolHarvestContext> ACTIVE_PLAYER_HARVEST = new ThreadLocal<>();

    public static ToolHarvestContext create(Level level, BlockPos pos, Player player, ItemStack toolStack,
                                            BlockState state, @Nullable BlockEntity blockEntity, BlockPos dropOrigin) {
        return new ToolHarvestContext(level, pos, player, toolStack, state, blockEntity, dropOrigin,
                new LinkedHashMap<>(EnchantmentHelper.getEnchantments(toolStack)));
    }

    public boolean harvestBlock(boolean skipDefaultDrops) {
        if (skipDefaultDrops) {
            // Source converters use setBlockToAir, not the ordinary player/destroy callbacks.
            boolean destroyed = level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            hurtTool();
            return destroyed;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }

        // Legacy standardDigPost enters the block's player-removal hook before ordinary loot.
        // This preserves container-owned drops, veto/replacement behavior and waterlogged fluid.
        serverLevel.levelEvent(player, 2001, pos, Block.getId(state));
        boolean creative = player.getAbilities().instabuild;
        boolean canHarvest = !creative && state.canHarvestBlock(serverLevel, pos, player);
        boolean destroyed = state.onDestroyedByPlayer(level, pos, player, canHarvest, level.getFluidState(pos));
        if (destroyed) {
            state.getBlock().destroy(level, pos, state);
        }
        if (creative) {
            serverPlayer.connection.send(new ClientboundBlockUpdatePacket(level, pos));
            return destroyed;
        }
        // The legacy tool callback runs after removal even if the block vetoed removal.
        // Keep a pre-damage copy for loot when the final use breaks the held stack.
        ItemStack harvestTool = toolStack.copy();
        if (!toolStack.isEmpty()) {
            toolStack.mineBlock(level, state, pos, player);
        }
        if (destroyed && canHarvest) {
            ToolHarvestContext previous = ACTIVE_PLAYER_HARVEST.get();
            ACTIVE_PLAYER_HARVEST.set(this);
            try {
                // Includes statistics, exhaustion and block-specific post-harvest behavior.
                // Forge's playerDestroy uses dropXp=false, as in the source Ability path.
                state.getBlock().playerDestroy(level, player, pos, state, blockEntity, harvestTool);
            } finally {
                if (previous == null) {
                    ACTIVE_PLAYER_HARVEST.remove();
                } else {
                    ACTIVE_PLAYER_HARVEST.set(previous);
                }
            }
        }
        return destroyed;
    }

    /** Retains the source captureDrops origin without replacing native playerDestroy or loot. */
    public static void relocatePlayerHarvestDrop(ItemEntity item) {
        ToolHarvestContext context = ACTIVE_PLAYER_HARVEST.get();
        if (context != null && item.level() == context.level && !context.pos.equals(context.dropOrigin)) {
            item.setPos(item.getX() + context.dropOrigin.getX() - context.pos.getX(),
                    item.getY() + context.dropOrigin.getY() - context.pos.getY(),
                    item.getZ() + context.dropOrigin.getZ() - context.pos.getZ());
        }
    }

    public void addTemporaryEnchantment(Enchantment enchantment, int level) {
        Map<Enchantment, Integer> enchantments = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(toolStack));
        enchantments.merge(enchantment, level, Math::max);
        EnchantmentHelper.setEnchantments(enchantments, toolStack);
    }

    public void restoreEnchantments() {
        EnchantmentHelper.setEnchantments(originalEnchantments, toolStack);
    }

    private void hurtTool() {
        if (!player.getAbilities().instabuild) {
            if (toolStack.getItem() instanceof HbmAbilityToolItem abilityTool) {
                abilityTool.hurtAbilityTool(toolStack, player);
                return;
            }
            toolStack.hurtAndBreak(1, player, owner -> owner.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        }
    }

    public void drop(ItemStack stack) {
        if (stack.isEmpty() || !(level instanceof ServerLevel)) {
            return;
        }
        HbmItemStackUtil.dropStack(level, dropOrigin, stack);
    }
}
