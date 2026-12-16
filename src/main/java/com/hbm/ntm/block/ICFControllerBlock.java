package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.ICFAssembledBlockEntity;
import com.hbm.ntm.blockentity.ICFControllerBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class ICFControllerBlock extends HorizontalMachineBlock implements EntityBlock {
    public static final int MAX_SIZE = 1024;
    private static final Direction[] SCAN_ORDER = {Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN,
            Direction.SOUTH, Direction.NORTH};

    public ICFControllerBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ICFControllerBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof ICFControllerBlockEntity controller) {
            if (!controller.isAssembled()) {
                assemble(level, pos, state, controller, player instanceof ServerPlayer ? (ServerPlayer) player : null);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ICFControllerBlockEntity controller) {
            controller.restoreAssembly();
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (type != ModBlockEntities.ICF_CONTROLLER.get()) {
            return null;
        }
        if (level.isClientSide) {
            return (tickLevel, tickPos, tickState, blockEntity) ->
                    ICFControllerBlockEntity.clientTick(tickLevel, tickPos, tickState,
                            (ICFControllerBlockEntity) blockEntity);
        }
        return (tickLevel, tickPos, tickState, blockEntity) ->
                ICFControllerBlockEntity.serverTick(tickLevel, tickPos, tickState,
                        (ICFControllerBlockEntity) blockEntity);
    }

    private void assemble(Level level, BlockPos pos, BlockState state, ICFControllerBlockEntity controller,
            @Nullable ServerPlayer player) {
        AssemblyResult result = scanAssembly(level, pos, state);
        if (result.ok()) {
            BlockPos error = convertParts(level, pos, state, controller, result.parts());
            if (error != null) {
                result = AssemblyResult.error(error, "text.hbm_ntm_rebirth.f0f8679dada3");
            }
        }
        if (result.ok()) {
            controller.setup(result.parts().keySet(), result.ports(), result.cells(), result.emitters(), result.capacitors(),
                    result.turbochargers());
        } else {
            controller.clearAssembly();
            if (player != null) {
                sendErrorMarker(player, result.errorPos(), result.error());
            }
        }
    }

    @Nullable
    private static BlockPos convertParts(Level level, BlockPos pos, BlockState state,
            ICFControllerBlockEntity controller, Map<BlockPos, PartState> parts) {
        // Neighbor updates during placement can replace the controller or an already placed part.
        // Retain the actual instances so rollback never touches another assembly at the same coordinates.
        var converted = new ArrayDeque<ICFAssembledBlockEntity>();
        BlockPos error = null;
        for (Map.Entry<BlockPos, PartState> entry : parts.entrySet()) {
            BlockPos partPos = entry.getKey();
            PartState part = entry.getValue();
            boolean port = part.part() == ICFPart.PORT;
            BlockState target = ModBlocks.ICF_BLOCK.get().defaultBlockState().setValue(ICFAssembledBlock.PORT, port);
            if (controller.isRemoved() || !HbmRegistryUtil.isBlockLoaded(level, partPos)
                    || level.getBlockState(partPos) != part.state()
                    || !level.setBlock(partPos, target, Block.UPDATE_ALL)) {
                error = partPos;
                break;
            }
            BlockEntity placed = level.getBlockEntity(partPos);
            if (!(placed instanceof ICFAssembledBlockEntity facade) || level.getBlockState(partPos) != target) {
                if (placed == null && level.getBlockState(partPos) == target) {
                    level.setBlock(partPos, part.state(), Block.UPDATE_ALL);
                }
                error = partPos;
                break;
            }
            facade.setOriginal(part.state(), pos, port);
            converted.push(facade);
        }
        if (error == null && (controller.isRemoved() || level.getBlockState(pos) != state
                || level.getBlockEntity(pos) != controller)) {
            error = pos;
        }
        if (error == null) {
            for (var facade : converted) {
                if (facade.isRemoved() || !facade.isLinkedTo(pos)) {
                    error = facade.getBlockPos();
                    break;
                }
            }
        }
        if (error != null) {
            for (var facade : converted) {
                BlockPos at = facade.getBlockPos();
                if (!facade.isRemoved() && facade.isLinkedTo(pos) && HbmRegistryUtil.isBlockLoaded(level, at)
                        && level.getBlockEntity(at) == facade) {
                    facade.restoreOriginalBlock();
                }
            }
        }
        return error;
    }

    private AssemblyResult scanAssembly(Level level, BlockPos controllerPos, BlockState controllerState) {
        Direction dir = controllerState.getValue(FACING).getOpposite();
        Map<BlockPos, PartState> parts = new LinkedHashMap<>();
        Set<BlockPos> ports = new HashSet<>();
        Set<BlockPos> cells = new HashSet<>();
        Set<BlockPos> emitters = new HashSet<>();
        Set<BlockPos> capacitors = new HashSet<>();
        Set<BlockPos> turbochargers = new HashSet<>();
        // Keep the source depth-first order for the first error marker without recursive stack growth.
        var pending = new ArrayDeque<BlockPos>();
        pending.push(controllerPos.relative(dir));
        while (!pending.isEmpty()) {
            BlockPos pos = pending.pop();
            if (pos.equals(controllerPos) || parts.containsKey(pos)) continue;
            if (parts.size() + 1 >= MAX_SIZE) {
                return AssemblyResult.error(pos, "text.hbm_ntm_rebirth.77156dc0636b");
            }
            if (!HbmRegistryUtil.isBlockLoaded(level, pos)) {
                return AssemblyResult.error(pos, "");
            }
            BlockState state = level.getBlockState(pos);
            ICFPart part = ICFPart.fromBlock(state.getBlock());
            if (part == null) {
                return AssemblyResult.error(pos, "text.hbm_ntm_rebirth.f0f8679dada3");
            }
            parts.put(pos, new PartState(part, state));
            switch (part) {
                case PORT -> {
                    ports.add(pos);
                    continue;
                }
                case CELL -> cells.add(pos);
                case EMITTER -> emitters.add(pos);
                case CAPACITOR -> capacitors.add(pos);
                case TURBO -> turbochargers.add(pos);
                case CASING -> {
                    continue;
                }
            }
            for (int i = SCAN_ORDER.length - 1; i >= 0; i--) {
                pending.push(pos.relative(SCAN_ORDER[i]));
            }
        }
        return AssemblyResult.success(parts, ports, cells, emitters, capacitors, turbochargers);
    }

    private static void sendErrorMarker(ServerPlayer player, BlockPos pos, String message) {
        CompoundTag data = new CompoundTag();
        data.putString("type", ParticleUtil.TYPE_MARKER);
        data.putInt("color", 0xff0000);
        data.putInt("expires", 5_000);
        data.putDouble("dist", 128D);
        if (message != null && !message.isBlank()) {
            data.putString("label", message);
        }
        ModMessages.sendAuxParticle(player, pos.getX(), pos.getY(), pos.getZ(), data);
    }

    public enum ICFPart {
        CASING,
        PORT,
        CELL,
        EMITTER,
        CAPACITOR,
        TURBO;

        public static ICFPart fromBlock(Block block) {
            if (block == ModBlocks.ICF_LASER_CASING.get()) return CASING;
            if (block == ModBlocks.ICF_LASER_PORT.get()) return PORT;
            if (block == ModBlocks.ICF_LASER_CELL.get()) return CELL;
            if (block == ModBlocks.ICF_LASER_EMITTER.get()) return EMITTER;
            if (block == ModBlocks.ICF_LASER_CAPACITOR.get()) return CAPACITOR;
            if (block == ModBlocks.ICF_LASER_TURBO.get()) return TURBO;
            return null;
        }
    }

    private record PartState(ICFPart part, BlockState state) {
    }

    private record AssemblyResult(boolean ok, String error, BlockPos errorPos, Map<BlockPos, PartState> parts,
            Set<BlockPos> ports, Set<BlockPos> cells, Set<BlockPos> emitters, Set<BlockPos> capacitors,
            Set<BlockPos> turbochargers) {
        private static AssemblyResult success(Map<BlockPos, PartState> parts, Set<BlockPos> ports, Set<BlockPos> cells,
                Set<BlockPos> emitters, Set<BlockPos> capacitors, Set<BlockPos> turbochargers) {
            return new AssemblyResult(true, "", BlockPos.ZERO, parts, ports, cells, emitters, capacitors,
                    turbochargers);
        }

        private static AssemblyResult error(BlockPos pos, String message) {
            return new AssemblyResult(false, message, pos, Map.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
        }
    }
}
