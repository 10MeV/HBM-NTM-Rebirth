package com.hbm.ntm.multiblock;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** State-carried local collision for static legacy XR machines. */
public final class LegacyCollisionProfiles {
    private static final int PARTS = 32;
    // Profiles 1..28 retain the existing seven machines x four facings.
    private static final int FIRST_OVERFLOW = 29;
    private static final List<LegacyVisibleMultiblockMachineBlock> BLOCKS = new ArrayList<>();
    private LegacyCollisionProfiles() { }

    public static synchronized int register(LegacyVisibleMultiblockMachineBlock block, Direction direction) {
        int index = BLOCKS.indexOf(block);
        if (index < 0) { BLOCKS.add(block); index = BLOCKS.size() - 1; }
        int profile = index * 4 + direction.get2DDataValue() + 1;
        if (profile >= FIRST_OVERFLOW) throw new IllegalStateException("Too many static legacy collision profiles");
        return profile;
    }

    public static BlockState withCollision(BlockState state, int profile, BlockPos offset) {
        Integer key = Palette.CELLS.get(profile).get(offset);
        if (key == null) return state;
        return state.setValue(DummyBlock.LEGACY_COLLISION_PROFILE, key / PARTS)
                .setValue(DummyBlock.LEGACY_COLLISION_PART, key % PARTS);
    }

    public static VoxelShape shape(int profile, int part) {
        if (profile <= 0 || profile > 31 || part < 0 || part >= PARTS) return Shapes.block();
        var shape = Palette.SHAPES[profile * PARTS + part];
        return shape == null ? Shapes.block() : shape;
    }

    // Build after block registration in profile/offset order, never in chunk load order.
    private static final class Palette {
        private static final VoxelShape[] SHAPES = new VoxelShape[32 * PARTS];
        private static final List<Map<BlockPos, Integer>> CELLS = new ArrayList<>();

        static {
            CELLS.add(Map.of());
            for (int profile = 1; profile <= BLOCKS.size() * 4; profile++) {
                var block = BLOCKS.get((profile - 1) / 4);
                var direction = Direction.from2DDataValue((profile - 1) & 3);
                var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, direction);
                var offsets = block.definition().layout(state).offsets();
                var whole = block.definition().collisionShape(state);
                var cells = new HashMap<BlockPos, Integer>();
                for (int part = 0; part < offsets.size(); part++) {
                    var offset = offsets.get(part);
                    var local = Shapes.joinUnoptimized(whole.move(-offset.getX(), -offset.getY(), -offset.getZ()),
                            Shapes.block(), BooleanOp.AND).optimize();
                    int key = part < PARTS ? profile * PARTS + part : overflowKey(local);
                    SHAPES[key] = local;
                    cells.put(offset, key);
                }
                CELLS.add(Map.copyOf(cells));
            }
        }

        // Only cells beyond the original 32 slots share IDs. Compare occupied volume exactly.
        private static int overflowKey(VoxelShape local) {
            for (int key = FIRST_OVERFLOW * PARTS; key < SHAPES.length; key++) {
                if (SHAPES[key] == null || !Shapes.joinIsNotEmpty(SHAPES[key], local, BooleanOp.NOT_SAME)) {
                    return key;
                }
            }
            throw new IllegalStateException("Static dummy collision palette exhausted");
        }
    }
}
