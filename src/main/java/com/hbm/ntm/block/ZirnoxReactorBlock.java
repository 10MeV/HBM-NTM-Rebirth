package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.blockentity.ZirnoxReactorBlockEntity;
import com.hbm.ntm.multiblock.DummyBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class ZirnoxReactorBlock extends LegacyVisibleMultiblockMachineBlock {
    public static final BooleanProperty TILTED = BooleanProperty.create("tilted");
    private static final SignalProbe[] SIGNAL_PROBES = buildSignalProbes();

    public ZirnoxReactorBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
        registerDefaultState(defaultBlockState().setValue(TILTED, false));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ZirnoxReactorBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        if (state.hasProperty(TILTED) && state.getValue(TILTED)) {
            return super.getRenderShape(state);
        }
        return LegacyMachineRenderShapes.chunkBakedStaticOrEntity();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer
                && MultiblockHelper.resolveCoreBlockEntity(level, pos) instanceof ZirnoxReactorBlockEntity reactor) {
            NetworkHooks.openScreen(serverPlayer, reactor, reactor.getBlockPos());
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean moving) {
        super.neighborChanged(state, level, pos, block, fromPos, moving);
        updateRedstone(level, pos, block, fromPos);
    }

    @Override
    public void onMultiblockDummyNeighborChanged(BlockState state, Level level, BlockPos corePos,
            BlockPos dummyPos, Block changedBlock, BlockPos fromPos, boolean moving) {
        updateRedstone(level, corePos, changedBlock, fromPos);
    }

    private static void updateRedstone(Level level, BlockPos core, Block changedBlock, BlockPos fromPos) {
        if (level.isClientSide || !(level.getBlockEntity(core) instanceof ZirnoxReactorBlockEntity reactor)) {
            return;
        }
        // Binding our own shell produces many neighbour events. Sample the finished structure on its first tick.
        if (changedBlock instanceof DummyBlock && Math.abs(fromPos.getX() - core.getX()) <= 2
                && Math.abs(fromPos.getZ() - core.getZ()) <= 2
                && fromPos.getY() >= core.getY() && fromPos.getY() <= core.getY() + 4) {
            return;
        }
        reactor.refreshRedstone(level);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.ZIRNOX_REACTOR.get()) {
            return null;
        }
        return (tickLevel, tickPos, tickState, blockEntity) ->
                ZirnoxReactorBlockEntity.serverTick(tickLevel, tickPos, tickState,
                        (ZirnoxReactorBlockEntity) blockEntity);
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof ZirnoxReactorBlockEntity reactor) {
            for (ItemStack stack : reactor.getDrops()) {
                Block.popResource(level, pos, stack);
            }
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TILTED);
    }

    public static boolean scanRedstone(Level level, BlockPos core) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        Block dummyBlock = ModBlocks.DUMMY_BLOCK.get();
        for (SignalProbe probe : SIGNAL_PROBES) {
            cursor.setWithOffset(core, probe.offset());
            BlockState state = level.getBlockState(cursor);
            // Our standard dummy is non-conducting and this core emits no signal. Other owners can emit.
            if (state.is(Blocks.AIR) || (state.is(dummyBlock)
                    && level.getBlockEntity(cursor) instanceof MultiblockDummyBlockEntity dummy
                    && core.equals(dummy.getCorePos()))) {
                continue;
            }
            BlockPos source = cursor.immutable();
            for (Direction face : probe.faces()) {
                if (level.hasSignal(source, face) || level.getDirectSignal(source, face) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    // Group the six neighbours of each of the 98 surface cells, retaining every queried face.
    // Only relative geometry is shared. No world state or power result survives a notification.
    private static SignalProbe[] buildSignalProbes() {
        Map<BlockPos, EnumSet<Direction>> probes = new LinkedHashMap<>();
        Direction[] faces = Direction.values();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx != -2 && dx != 2 && dy != 0 && dy != 4 && dz != -2 && dz != 2) {
                        continue;
                    }
                    BlockPos cell = new BlockPos(dx, dy, dz);
                    for (Direction face : faces) {
                        probes.computeIfAbsent(cell.relative(face), key -> EnumSet.noneOf(Direction.class)).add(face);
                    }
                }
            }
        }
        return probes.entrySet().stream()
                .map(entry -> new SignalProbe(entry.getKey(), entry.getValue().toArray(Direction[]::new)))
                .toArray(SignalProbe[]::new);
    }

    private record SignalProbe(BlockPos offset, Direction[] faces) {}
}
