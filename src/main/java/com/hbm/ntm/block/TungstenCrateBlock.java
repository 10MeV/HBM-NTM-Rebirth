package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.StorageCrateBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** One source state: placement direction is replaced by cold/hot on the next server tick. */
public final class TungstenCrateBlock extends CrateBlock {
    public static final EnumProperty<SourceState> SOURCE_STATE = EnumProperty.create("source_state", SourceState.class);

    public TungstenCrateBlock(Properties properties) {
        super(properties, StorageCrateBlockEntity.Kind.TUNGSTEN);
        registerDefaultState(defaultBlockState().setValue(SOURCE_STATE, SourceState.COLD));
    }

    @Override
    protected BlockState withPlacementDirection(BlockState state, Direction facing) {
        return state.setValue(SOURCE_STATE, SourceState.fromMetadata(facing.get3DDataValue()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SOURCE_STATE);
    }

    public enum SourceState implements StringRepresentable {
        COLD(0), HOT(1), NORTH(2), SOUTH(3), WEST(4), EAST(5);

        private final int metadata;

        SourceState(int metadata) {
            this.metadata = metadata;
        }

        public int metadata() {
            return metadata;
        }

        public static SourceState fromMetadata(int metadata) {
            return switch (metadata) {
                case 0 -> COLD; case 1 -> HOT; case 2 -> NORTH; case 3 -> SOUTH; case 4 -> WEST; case 5 -> EAST;
                default -> throw new IllegalArgumentException("No tungsten crate source state: " + metadata);
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
