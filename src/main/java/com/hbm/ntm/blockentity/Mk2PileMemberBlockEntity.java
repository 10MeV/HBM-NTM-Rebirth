package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.block.Mk2PileStructureBlock;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Old TileEntityPileBaseMK2 equivalent: only tracks its owning dynamic core. */
public final class Mk2PileMemberBlockEntity extends BlockEntity implements LegacyLookOverlayProvider {
    private BlockPos corePos = new BlockPos(0, -999, 0);

    public Mk2PileMemberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MK2_PILE_MEMBER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, Mk2PileMemberBlockEntity member) {
        if (level.isClientSide || member.corePos.getY() < level.getMinBuildHeight()
                || !level.hasChunk(member.corePos.getX() >> 4, member.corePos.getZ() >> 4)) return;
        if (!(level.getBlockEntity(member.corePos) instanceof Mk2PileCoreBlockEntity core) || core.isRemoved()) {
            level.setBlock(pos, com.hbm.ntm.registry.ModBlocks.PILE_BRICK.get().defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    public void setCorePos(BlockPos corePos) {
        this.corePos = corePos == null ? BlockPos.ZERO : corePos.immutable();
        setChanged();
    }

    public BlockPos corePos() {
        return corePos;
    }

    /**
     * BlockPile#printHook is role-local.  This dynamic pile deliberately does not use a fixed
     * MultiblockCoreBlock layout, so a hit member must provide its own source-backed port line.
     */
    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        if (!worldPosition.equals(viewedPos)) {
            return null;
        }
        Mk2PileStructureBlock.Role role = getBlockState().getValue(Mk2PileStructureBlock.ROLE);
        String line = switch (role) {
            case FUEL_IN -> "display.hbm_ntm_rebirth.pile.fuel_in";
            case FUEL_OUT -> "display.hbm_ntm_rebirth.pile.fuel_out";
            case AIR_IN -> "display.hbm_ntm_rebirth.pile.air_in";
            case AIR_OUT -> "display.hbm_ntm_rebirth.pile.air_out";
            case CONTROL -> "display.hbm_ntm_rebirth.pile.control";
            default -> null;
        };
        return line == null ? null : LegacyLookOverlay.forBlock(this, List.of(Component.translatable(line)));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) Mk2PileStructureBlock.refreshConnectedTextureNeighborhood(level, worldPosition);
    }

    @Override
    public void setRemoved() {
        if (level != null) Mk2PileStructureBlock.refreshConnectedTextureNeighborhood(level, worldPosition);
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("cX", corePos.getX());
        tag.putInt("cY", corePos.getY());
        tag.putInt("cZ", corePos.getZ());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        corePos = new BlockPos(tag.getInt("cX"), tag.getInt("cY"), tag.getInt("cZ"));
    }
}
