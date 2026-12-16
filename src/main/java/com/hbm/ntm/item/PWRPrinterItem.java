package com.hbm.ntm.item;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.PWRAssembledBlockEntity;
import com.hbm.ntm.blockentity.PWRControllerBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.network.packet.PWRPrinterSnapshotPacket;
import com.hbm.ntm.registry.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

public class PWRPrinterItem extends Item {
    private static final int MAX_SCAN = 4096;
    private static final Direction[] FACES = Direction.values();

    public PWRPrinterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        if (!(level.getBlockEntity(clicked) instanceof PWRControllerBlockEntity controller)
                || !controller.isAssembled()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.CONSUME;
        }
        PWRPrinterSnapshotPacket snapshot = collectSnapshot(level, clicked, controller, player);
        if (snapshot != null) {
            ModMessages.sendToPlayer(snapshot, player);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.4eb9b875df99"));
    }

    @Nullable
    private static PWRPrinterSnapshotPacket collectSnapshot(Level level, BlockPos controllerPos,
            PWRControllerBlockEntity controller, ServerPlayer player) {
        Direction direction = controller.getBlockState().hasProperty(HorizontalMachineBlock.FACING)
                ? controller.getBlockState().getValue(HorizontalMachineBlock.FACING).getOpposite()
                : Direction.NORTH;
        BlockPos.MutableBlockPos min = controllerPos.mutable();
        BlockPos.MutableBlockPos max = controllerPos.mutable();
        Map<BlockPos, BlockState> statesByPos = new HashMap<>();
        statesByPos.put(controllerPos.immutable(), controller.getBlockState());
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(controllerPos.relative(direction));
        LevelChunk chunk = null;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (statesByPos.containsKey(pos)) {
                continue;
            }
            int cx = pos.getX() >> 4;
            int cz = pos.getZ() >> 4;
            if (chunk == null || chunk.getPos().x != cx || chunk.getPos().z != cz) {
                // A missing neighbour might continue the structure. Neither force
                // it into memory nor silently export a partial diagram.
                chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    player.displayClientMessage(Component.translatable("argument.pos.unloaded"), true);
                    return null;
                }
            }
            BlockState state = chunk.getBlockState(pos);
            if (!state.is(ModBlocks.PWR_BLOCK.get())) {
                continue;
            }
            min.set(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
            max.set(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
            // The map already includes the controller. Check the growing bounds
            // before reading another proxy or allocating the dense state list.
            if (statesByPos.size() > MAX_SCAN || !PWRPrinterSnapshotPacket.isValidBounds(min, max)) {
                player.displayClientMessage(Component.translatable("text.hbm_ntm_rebirth.defdcf1cab90"), true);
                return null;
            }
            if (chunk.getBlockEntity(pos) instanceof PWRAssembledBlockEntity proxy && proxy.getOriginalState() != null) {
                state = proxy.getOriginalState();
            }
            statesByPos.put(pos, state);
            for (Direction face : FACES) {
                BlockPos next = pos.relative(face);
                if (!statesByPos.containsKey(next)) {
                    queue.add(next);
                }
            }
        }

        List<BlockState> states = new ArrayList<>(PWRPrinterSnapshotPacket.snapshotVolume(min, max));
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    states.add(statesByPos.getOrDefault(cursor.set(x, y, z), air));
                }
            }
        }
        return new PWRPrinterSnapshotPacket(min, max, direction, states);
    }
}
