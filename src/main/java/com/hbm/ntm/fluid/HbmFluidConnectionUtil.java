package com.hbm.ntm.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.EnumSet;
import java.util.Set;

public final class HbmFluidConnectionUtil {
    /** RenderFluidBarrel / Library.canConnectFluid, using only the local world. */
    public static boolean canRenderConnection(Level level, BlockPos origin, Direction direction, FluidType type) {
        if (direction == null || type == null || type == HbmFluids.NONE || !HbmFluidUtil.isLoadedBlock(level, origin)) {
            return false;
        }
        BlockPos target = origin.relative(direction);
        if (level.isOutsideBuildHeight(target) || !HbmFluidUtil.isLoadedBlock(level, target)) {
            return false;
        }
        Direction side = direction.getOpposite();
        if (level.getBlockState(target).getBlock() instanceof HbmFluidConnectorBlock block
                && block.canConnectFluid(level, target, type, side)) {
            return true;
        }
        BlockEntity neighbor = level.getBlockEntity(target);
        return neighbor instanceof HbmFluidConnector connector
                ? connector.canConnectFluid(type, side)
                : ForgeFluidReceiver.canConnect(neighbor, side, type);
    }

    public static Set<Direction> collectNodeConnections(BlockGetter level, BlockPos pos, FluidType type, HbmFluidConnector connector) {
        EnumSet<Direction> connections = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            if (canConnect(level, pos, type, connector, direction)) {
                connections.add(direction);
            }
        }
        return connections;
    }

    public static boolean canConnect(BlockGetter level, BlockPos pos, FluidType type, HbmFluidConnector connector, Direction direction) {
        if (level == null || pos == null || connector == null || direction == null || !connector.canConnectFluid(type, direction)) {
            return false;
        }

        BlockPos neighborPos = pos.relative(direction);
        if (!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, neighborPos)) {
            return false;
        }
        Direction neighborSide = direction.getOpposite();
        BlockEntity neighborEntity = level.getBlockEntity(neighborPos);
        if (neighborEntity instanceof HbmFluidConnector neighborConnector
                && neighborConnector.canConnectFluid(type, neighborSide)) {
            return true;
        }

        if (level.getBlockState(neighborPos).getBlock() instanceof HbmFluidConnectorBlock connectorBlock) {
            return connectorBlock.canConnectFluid(level, neighborPos, type, neighborSide);
        }

        if (HbmFluidUtil.hasRemoteVisualPortConnection(level, pos, type, direction)) {
            return true;
        }
        // Only conductor arms advertise Forge inputs. A receiver (such as an
        // air-powered pneumatic tube) cannot obtain fluid from another input.
        if (neighborEntity == null || connector instanceof HbmFluidUser) {
            return false;
        }
        HbmFluidNode node = connector instanceof HbmFluidNodeHost host ? host.getFluidNode() : null;
        return node != null && node.getFluidType() == type && node.connectsToExternalInput(neighborEntity, direction)
                || ForgeFluidReceiver.canConnect(neighborEntity, neighborSide, type);
    }

    private HbmFluidConnectionUtil() {
    }
}
