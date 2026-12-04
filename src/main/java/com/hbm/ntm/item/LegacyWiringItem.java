package com.hbm.ntm.item;

import com.hbm.ntm.energy.HbmLegacyPowerNodeShapes;
import com.hbm.ntm.energy.HbmLegacyWireNode;
import com.hbm.ntm.multiblock.MultiblockHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class LegacyWiringItem extends Item {
    private static final String TAG_X = "x";
    private static final String TAG_Y = "y";
    private static final String TAG_Z = "z";

    public LegacyWiringItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        WireNodeLookup target = resolveWireNode(level, clickedPos);
        if (target == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = context.getItemInHand();
        CompoundTag tag = stack.getTag();
        if (!hasStoredPos(tag)) {
            tag = stack.getOrCreateTag();
            tag.putInt(TAG_X, target.pos().getX());
            tag.putInt(TAG_Y, target.pos().getY());
            tag.putInt(TAG_Z, target.pos().getZ());
            player.sendSystemMessage(Component.translatable("text.hbm_ntm_rebirth.8579628bb3df"));
        } else {
            BlockPos startPos = new BlockPos(tag.getInt(TAG_X), tag.getInt(TAG_Y), tag.getInt(TAG_Z));
            WireNodeLookup start = resolveWireNode(level, startPos);
            if (start == null) {
                player.sendSystemMessage(Component.translatable("text.hbm_ntm_rebirth.a5b0d5913951"));
            } else {
                HbmLegacyPowerNodeShapes.WireConnectionResult result = start.node().connectWireTo(target.node());
                player.sendSystemMessage(Component.translatable(messageFor(result)));
            }
            clearStoredPos(stack);
        }

        player.swing(context.getHand(), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (hasStoredPos(tag)) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.a9b7e997cb58", tag.getInt(TAG_X)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.c96099a6b140", tag.getInt(TAG_Y)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.6d39b4fbd08e", tag.getInt(TAG_Z)).withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.0b0fe8cd6320").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide || !(entity instanceof Player player) || !hasStoredPos(stack.getTag())) {
            return;
        }
        CompoundTag tag = stack.getTag();
        double dx = entity.getX() - tag.getInt(TAG_X);
        double dy = entity.getY() - tag.getInt(TAG_Y);
        double dz = entity.getZ() - tag.getInt(TAG_Z);
        int distance = (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
        player.displayClientMessage(Component.literal(stack.getHoverName().getString() + ": " + distance + "m"), true);
    }

    private static boolean hasStoredPos(@Nullable CompoundTag tag) {
        return tag != null && tag.contains(TAG_X) && tag.contains(TAG_Y) && tag.contains(TAG_Z);
    }

    @Nullable
    private static WireNodeLookup resolveWireNode(Level level, BlockPos pos) {
        if (!isLoadedBlock(level, pos)) {
            return null;
        }
        BlockEntity blockEntity = MultiblockHelper.resolveOperationalCoreBlockEntity(level, pos);
        if (blockEntity instanceof HbmLegacyWireNode wireNode
                && isLoadedBlock(level, blockEntity.getBlockPos())) {
            return new WireNodeLookup(blockEntity.getBlockPos(), wireNode);
        }
        return null;
    }

    private static void clearStoredPos(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(TAG_X);
        tag.remove(TAG_Y);
        tag.remove(TAG_Z);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
    }

    private static boolean isLoadedBlock(Level level, BlockPos pos) {
        return level != null && pos != null && level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static String messageFor(HbmLegacyPowerNodeShapes.WireConnectionResult result) {
        return switch (result) {
            case OK -> "text.hbm_ntm_rebirth.387b8ea43212";
            case TYPE_MISMATCH -> "text.hbm_ntm_rebirth.3b9153364119";
            case SAME_NODE -> "text.hbm_ntm_rebirth.8ad07f70bff1";
            case TOO_FAR -> "text.hbm_ntm_rebirth.2ea4945d30af";
        };
    }

    private record WireNodeLookup(BlockPos pos, HbmLegacyWireNode node) {
    }
}
