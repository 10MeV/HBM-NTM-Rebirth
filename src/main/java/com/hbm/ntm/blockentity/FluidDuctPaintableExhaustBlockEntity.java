package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.client.ClientGeometryInvalidationBridge;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnector;
import com.hbm.ntm.fluid.HbmFluidCopiable;
import com.hbm.ntm.fluid.HbmFluidNet;
import com.hbm.ntm.fluid.HbmFluidNode;
import com.hbm.ntm.fluid.HbmFluidNodeHost;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FluidDuctPaintableExhaustBlockEntity extends BlockEntity
        implements HbmFluidConnector, HbmFluidNodeHost, HbmFluidCopiable,
        PaintableDuctBlockEntity, LegacyLookOverlayProvider {
    private static final String TAG_PAINT_BLOCK = "block";
    private static final String TAG_PAINT_META = "meta";
    private static final String TAG_PAINT_BLOCK_NAME = "paint_block";

    private final HbmFluidNode[] nodes = new HbmFluidNode[SmokeExhaustPollution.SMOKES.length];
    @Nullable
    private BlockState paintedState;
    private int paintedMeta;

    public FluidDuctPaintableExhaustBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_DUCT_PAINTABLE_EXHAUST.get(), pos, state);
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state,
            FluidDuctPaintableExhaustBlockEntity exhaust) {
        if (!level.isClientSide) {
            exhaust.ensureFluidNodes();
            boolean changed = false;
            for (HbmFluidNode node : exhaust.nodes) {
                if (node != null) {
                    changed |= node.refreshExternalInputs(level, exhaust, true);
                }
            }
            if (changed && state.getBlock() instanceof HbmFluidNodeBlock block) {
                block.updateConnectionState(level, pos);
            }
        }
    }

    @Nullable
    @Override
    public BlockState getPaintedState() {
        return paintedState;
    }

    @Override
    public int getPaintedMeta() {
        return paintedMeta;
    }

    @Override
    public void setPaintedState(@Nullable BlockState state, int legacyMeta) {
        if (state != null && state.isAir()) {
            state = null;
        }
        paintedState = state;
        paintedMeta = legacyMeta & 15;
        setChanged();
        refreshPaintModelData();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public @NotNull ModelData getModelData() {
        return paintedState == null
                ? ModelData.EMPTY
                : ModelData.builder().with(PaintableDuctBlockEntity.PAINTED_STATE_PROPERTY, paintedState).build();
    }

    @Override
    public CompoundTag getFluidSettings() {
        return addPaintSettings(new CompoundTag());
    }

    @Override
    public boolean supportsFluidSettingsCopy() {
        return true;
    }

    @Override
    public boolean pasteFluidSettings(CompoundTag tag, int index, @Nullable Player player, boolean recursive) {
        return pastePaintSettings(tag);
    }

    @Override
    public List<Component> fluidSettingsDisplayInfo() {
        List<Component> lines = new ArrayList<>(paintSettingsDisplayInfo());
        if (lines.isEmpty()) {
            lines.addAll(LegacyLookOverlayLines.fluidNames(SmokeExhaustPollution.SMOKES));
        }
        return lines;
    }

    @Override
    public void setChanged() {
        NetworkBlockUpdates.markChanged(this);
    }

    @Override
    public HbmFluidNode getFluidNode() {
        return nodes[0];
    }

    public HbmFluidNet getFluidNet(FluidType type) {
        for (int i = 0; i < SmokeExhaustPollution.SMOKES.length; i++) {
            if (SmokeExhaustPollution.SMOKES[i] == type) {
                return nodes[i] == null ? null : nodes[i].getFluidNet();
            }
        }
        return null;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(net.minecraft.world.level.Level level, BlockPos viewedPos) {
        return LegacyLookOverlay.forBlock(this, LegacyLookOverlayLines.fluidNames(SmokeExhaustPollution.SMOKES));
    }

    @Override
    public void refreshFluidNode() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (int i = 0; i < SmokeExhaustPollution.SMOKES.length; i++) {
            FluidType type = SmokeExhaustPollution.SMOKES[i];
            if (nodes[i] != null) {
                HbmFluidNodespace.destroyNode(level, worldPosition, type);
                nodes[i] = null;
            }
            // TileEntityPipeExhaustPaintable inherits TileEntityPipeExhaust,
            // and therefore IFluidPipeMK2's unconditional six endpoint node.
            nodes[i] = HbmFluidNodespace.createNode(level, new HbmFluidNode(worldPosition, type));
        }
    }

    @Override
    public void removeFluidNode() {
        if (level != null && !level.isClientSide) {
            for (FluidType type : SmokeExhaustPollution.SMOKES) {
                HbmFluidNodespace.destroyNode(level, worldPosition, type);
            }
        }
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = null;
        }
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return side != null && SmokeExhaustPollution.isSmoke(type);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        savePaint(tag);
    }

    private void savePaint(CompoundTag tag) {
        if (paintedState == null) {
            tag.remove(TAG_PAINT_BLOCK);
            tag.remove(TAG_PAINT_BLOCK_NAME);
        } else {
            ResourceLocation key = ForgeRegistries.BLOCKS.getKey(paintedState.getBlock());
            if (key != null) {
                tag.putString(TAG_PAINT_BLOCK_NAME, key.toString());
            }
            int legacyId = Block.getId(paintedState);
            if (legacyId != 0) {
                tag.putInt(TAG_PAINT_BLOCK, legacyId);
            }
        }
        tag.putInt(TAG_PAINT_META, paintedMeta & 15);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        BlockState previous = paintedState;
        BlockState state = null;
        if (tag.contains(TAG_PAINT_BLOCK_NAME)) {
            ResourceLocation key = ResourceLocation.tryParse(tag.getString(TAG_PAINT_BLOCK_NAME));
            Block block = key == null ? null : ForgeRegistries.BLOCKS.getValue(key);
            if (block != null && block != Blocks.AIR) {
                state = PaintableDuctBlockEntity.stateFromLegacyMeta(block, tag.getInt(TAG_PAINT_META));
            }
        }
        if (state == null && tag.contains(TAG_PAINT_BLOCK)) {
            BlockState legacyState = Block.stateById(tag.getInt(TAG_PAINT_BLOCK));
            if (!legacyState.isAir()) {
                state = PaintableDuctBlockEntity.stateFromLegacyMeta(legacyState.getBlock(),
                        tag.getInt(TAG_PAINT_META));
            }
        }
        paintedState = state;
        paintedMeta = tag.getInt(TAG_PAINT_META) & 15;
        if (previous != paintedState) {
            refreshPaintModelData();
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    /** Exhaust nodes are server-only; only the legacy paint state is rendered client-side. */
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        savePaint(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientSyncTag(tag);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            readClientSyncTag(tag);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshFluidNode();
    }

    private void ensureFluidNodes() {
        for (HbmFluidNode node : nodes) {
            if (node == null || node.isExpired()) {
                refreshFluidNode();
                return;
            }
        }
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER && side != null && !isRemoved()) {
            for (HbmFluidNode node : nodes) {
                if (node != null) {
                    LazyOptional<IFluidHandler> output = node.pipeOutput(side);
                    if (output.isPresent()) {
                        return output.cast();
                    }
                }
            }
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        for (HbmFluidNode node : nodes) {
            if (node != null) {
                node.detachExternalInputs();
            }
        }
        super.invalidateCaps();
    }

    @Override
    public void setRemoved() {
        removeFluidNode();
        super.setRemoved();
    }

    private void refreshPaintModelData() {
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            ClientGeometryInvalidationBridge.schedule(worldPosition);
        }
    }

    private void readClientSyncTag(CompoundTag tag) {
        BlockState previous = paintedState;
        BlockState state = null;
        if (tag.contains(TAG_PAINT_BLOCK_NAME)) {
            ResourceLocation key = ResourceLocation.tryParse(tag.getString(TAG_PAINT_BLOCK_NAME));
            Block block = key == null ? null : ForgeRegistries.BLOCKS.getValue(key);
            if (block != null && block != Blocks.AIR) {
                state = PaintableDuctBlockEntity.stateFromLegacyMeta(block, tag.getInt(TAG_PAINT_META));
            }
        }
        if (state == null && tag.contains(TAG_PAINT_BLOCK)) {
            BlockState legacyState = Block.stateById(tag.getInt(TAG_PAINT_BLOCK));
            if (!legacyState.isAir()) {
                state = PaintableDuctBlockEntity.stateFromLegacyMeta(legacyState.getBlock(),
                        tag.getInt(TAG_PAINT_META));
            }
        }
        paintedState = state;
        paintedMeta = tag.getInt(TAG_PAINT_META) & 15;
        if (previous != paintedState) {
            refreshPaintModelData();
        }
    }
}
