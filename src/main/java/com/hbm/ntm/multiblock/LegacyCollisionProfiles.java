package com.hbm.ntm.multiblock;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.ArrayList;
import java.util.List;

/** State-carried local collision for static legacy XR machines. */
public final class LegacyCollisionProfiles {
    private static final List<LegacyVisibleMultiblockMachineBlock> BLOCKS = new ArrayList<>();
    private LegacyCollisionProfiles() { }

    public static synchronized int register(LegacyVisibleMultiblockMachineBlock block, Direction direction) {
        int index = BLOCKS.indexOf(block);
        if (index < 0) { BLOCKS.add(block); index = BLOCKS.size() - 1; }
        int profile = index * 4 + direction.get2DDataValue() + 1;
        if (profile > 31) throw new IllegalStateException("Too many static legacy collision profiles");
        return profile;
    }

    public static VoxelShape shape(int profile, int part) {
        if (profile <= 0) return Shapes.block();
        var block = BLOCKS.get((profile - 1) / 4);
        var direction = Direction.from2DDataValue((profile - 1) & 3);
        var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, direction);
        var offsets = block.definition().layout(state).offsets();
        if (part < 0 || part >= offsets.size()) return Shapes.block();
        BlockPos offset = offsets.get(part);
        return Shapes.joinUnoptimized(block.definition().collisionShape(state).move(-offset.getX(), -offset.getY(), -offset.getZ()),
                Shapes.block(), BooleanOp.AND).optimize();
    }
}
