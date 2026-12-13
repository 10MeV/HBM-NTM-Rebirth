package com.hbm.ntm.dyson;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayBlockProvider;
import com.hbm.ntm.block.LegacyXrMultiblockBlock;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.LegacyProxyMode;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class DysonMachineBlock extends LegacyXrMultiblockBlock implements EntityBlock, LegacyLookOverlayBlockProvider {
    public enum Kind {
        LAUNCHER("dyson_launcher", "dyson_spinlaunch", new int[]{16,0,8,0,0,0}, 0),
        RECEIVER("dyson_receiver", "dyson_receiver", new int[]{2,0,4,2,2,2}, 2),
        HE("dyson_converter_he", "dyson_he_converter", new int[]{2,0,4,4,1,1}, 4),
        TU("dyson_converter_tu", "dyson_tu_converter", new int[]{2,0,1,6,1,1}, 6);
        public final String id, model;
        final int[] dimensions;
        final int offset;
        Kind(String id, String model, int[] dimensions, int offset) {
            this.id = id; this.model = model; this.dimensions = dimensions; this.offset = offset;
        }
    }
    public final Kind kind;
    public DysonMachineBlock(Properties properties, Kind kind) { super(properties); this.kind = kind; }
    @Override protected int[] getLegacyXrDimensions() { return kind.dimensions.clone(); }
    @Override protected int getLegacyOffset() { return kind.offset; }
    @Override public boolean canPlaceDirectMultiblock(Level level, BlockPos core, BlockPos temporary, BlockState state) {
        if (kind == Kind.RECEIVER) {
            // Source checkRequirement checks only getDimensions; fillSpace
            // subsequently writes the dish and tower without another preflight.
            return com.hbm.ntm.multiblock.MultiblockHelper.checkLayout(level, core,
                    LegacyMultiblockLayout.ofLegacyXrChecked(kind.dimensions,state.getValue(FACING)), temporary);
        }
        return super.canPlaceDirectMultiblock(level, core, temporary, state);
    }
    @Override protected boolean usesUncheckedLegacyDummyFill(BlockState state) { return kind == Kind.RECEIVER; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DysonMachineBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == ModBlockEntities.DYSON_MACHINE.get()
                ? (world, pos, blockState, tile) -> ((DysonMachineBlockEntity) tile).tick() : null;
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (resolveCoreBlockEntity(level, pos) instanceof DysonMachineBlockEntity machine)
            return machine.interact(player, hand);
        return InteractionResult.PASS;
    }
    @Override public LegacyLookOverlay getLookOverlay(Level level, BlockPos pos, BlockState state) {
        return resolveCoreBlockEntity(level, pos) instanceof DysonMachineBlockEntity machine ? machine.overlay() : null;
    }
    @Override protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof DysonMachineBlockEntity machine) machine.dropInventory();
    }

    @Override protected LegacyMultiblockLayout getLayout(BlockState state) {
        Direction dir = state.getValue(FACING);
        Direction rot = dir.getClockWise(); // ForgeDirection#getRotation(UP)
        var layout = kind == Kind.LAUNCHER ? LegacyMultiblockLayout.ofOffsets(List.of(BlockPos.ZERO))
                : LegacyMultiblockLayout.ofLegacyXrChecked(kind.dimensions, dir);
        if (kind == Kind.RECEIVER) {
            return layout.withLegacyXrFill(new int[]{1,0,8,-4,1,1}, dir)
                    .withLegacyXrFill(new int[]{4,0,4,0,1,1}, dir)
                    .withLegacyXrFill(new int[]{1,0,6,6,6,6}, dir, new BlockPos(0,10,0))
                    .withLegacyXrFill(new int[]{17,0,1,1,1,1}, dir);
        }
        if (kind == Kind.HE) return layout.withExtraProxyOffsets(List.of(BlockPos.ZERO.relative(dir, -4)), LegacyProxyMode.combo(false,true,false));
        if (kind == Kind.TU) return layout.withExtraProxyOffsets(List.of(new BlockPos(0,1,0),new BlockPos(0,2,0)), LegacyProxyMode.passive().heatProxy());
        // Exact MachineDysonLauncher fill/check slices, relative to the core.
        for (int side : new int[]{-1,1}) layout = layout.withLegacyXrCheckedFill(
                new int[]{0,14,1,0,side == 1 ? 6 : -5,side == 1 ? -5 : 6}, dir, BlockPos.ZERO.relative(dir,6).above(14));
        for (int i=0;i<5;i++) layout = layout.withLegacyXrCheckedFill(new int[]{2,0,0,3,i==0||i==4?2:3,i==0||i==4?2:3},dir,BlockPos.ZERO.relative(dir,2-i).above(7-i));
        layout = layout.withLegacyXrCheckedFill(new int[]{2,0,0,0,3,3},dir,BlockPos.ZERO.relative(dir,6).above(14))
                .withLegacyXrCheckedFill(new int[]{0,0,0,2,3,3},dir,BlockPos.ZERO.relative(dir,6).above(14));
        int[] widths={5,7,8,9,10,10,10,10,10,9};
        for(int i=0;i<10;i++) layout=layout.withLegacyXrCheckedFill(new int[]{2,0,0,2,i==9?9:10,widths[i]},dir,BlockPos.ZERO.relative(dir,5-i).above(13-i));
        layout=layout.withLegacyXrCheckedFill(new int[]{2,0,2,0,8,8},dir,BlockPos.ZERO.relative(dir,-3).above(3))
                .withLegacyXrCheckedFill(new int[]{2,0,2,0,7,7},dir,BlockPos.ZERO.relative(dir,-4).above(2))
                .withLegacyXrCheckedFill(new int[]{1,0,0,0,6,6},dir,BlockPos.ZERO.relative(dir,-7).above(2))
                .withLegacyXrCheckedFill(new int[]{0,0,8,-8,3,3},dir,new BlockPos(0,2,0))
                .withLegacyXrCheckedFill(new int[]{1,1,8,-8,1,1},dir,new BlockPos(0,1,0));
        for(int i=0;i<3;i++) layout=layout.withLegacyXrCheckedFill(new int[]{1,0,0,0,4+i,4+i},dir,BlockPos.ZERO.relative(dir,-7+i));
        layout=layout.withLegacyXrCheckedFill(new int[]{3,0,7,0,2,2},dir);
        List<BlockPos> ports=new ArrayList<>();
        for(int i=0;i<5;i++) ports.add(BlockPos.ZERO.relative(dir,-i).relative(rot,-2));
        return layout.withExtraProxyOffsets(ports,LegacyProxyMode.combo(false,true,false))
                .withExtraProxyOffsets(List.of(BlockPos.ZERO.relative(dir,-8)),LegacyProxyMode.combo(true,false,false));
    }
}
