package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.redstoneoverradio.AutocalGraph;
import com.hbm.ntm.api.redstoneoverradio.RTTYAutocalState;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.config.ServerConfig;
import com.hbm.ntm.menu.RadioAutocalMenu;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.ModMessages;
import java.util.List;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class RadioAutocalBlockEntity extends BlockEntity implements MenuProvider, HbmLegacyLoadedTile, RORInteractive {
    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private final RTTYAutocalState autocal = new RTTYAutocalState();
    private long ticksExisted;
    private List<RadioChannelDirectory.Port> ports = List.of();
    private long lastDirectoryRequest = -20;

    public List<RadioChannelDirectory.Port> ports() { return ports; }

    private void sendPorts(ServerPlayer player) {
        CompoundTag data = new CompoundTag();
        data.put(RadioChannelDirectory.KEY, RadioChannelDirectory.snapshot(player.serverLevel()));
        ModMessages.sendToPlayer(ModMessages.tileSyncPacket(worldPosition, data), player);
    }

    public RadioAutocalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RADIO_AUTOCAL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadioAutocalBlockEntity blockEntity) {
        blockEntity.ticksExisted++;
        blockEntity.autocal.setMaxClockSpeed(ServerConfig.autocalMaxClockSpeed());
        blockEntity.autocal.context().setMaxBufferLength(ServerConfig.autocalMaxBufferLength());
        blockEntity.autocal.tick(level);
        if (blockEntity.ticksExisted % 60L == 0L) {
            blockEntity.setChanged();
        }
        blockEntity.networkPackNT(15);
    }

    public RTTYAutocalState autocalState() {
        return autocal;
    }

    @Override
    public String[] getFunctionInfo() {
        return new String[] {PREFIX_FUNCTION + "enable", PREFIX_FUNCTION + "disable",
                PREFIX_FUNCTION + "suspend", PREFIX_FUNCTION + "resume"};
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        autocal.runRORFunction(name);
        setChangedAndSync();
        return null;
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public void sendControl(CompoundTag tag) {
        if (tag.contains(AutocalGraph.KEY)) autocal.setMaxClockSpeed(ServerConfig.autocalMaxClockSpeed());
        if (autocal.applyControl(tag)) {
            setChangedAndSync();
            if (tag.contains(AutocalGraph.KEY) || tag.contains("payload", net.minecraft.nbt.Tag.TAG_STRING)) {
                syncToTracking();
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            syncToPlayer(serverPlayer);
            sendPorts(serverPlayer);
        }
        return new RadioAutocalMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        autocal.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        if (level != null && level.isClientSide) {
            autocal.loadClient(tag);
        } else {
            autocal.load(tag);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        writeLegacyLoadedTileClientTag(tag);
        autocal.saveClient(tag);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        if (tag.contains(RadioChannelDirectory.KEY)) {
            ports = RadioChannelDirectory.read(tag);
            return;
        }
        readLegacyLoadedTileClientTag(tag);
        autocal.loadClient(tag);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityRadioAUTOCAL#serialize: LoadedBase plus the four
        // execution flags and six client-visible history lines.
        writeLegacyLoadedTileBinary(data);
        autocal.writeLegacyWire(data);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        autocal.readLegacyWire(data);
    }

    @Override
    public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        // TileEntityRadioAUTOCAL#hasPermission: distanceSq <= 15 * 15,
        // measured from the machine's y + 1 center.
        return tag != null && !tag.isEmpty()
                && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 1.0D,
                worldPosition.getZ() + 0.5D) <= 225.0D;
    }

    @Override
    public void handleClientControl(ServerPlayer player, CompoundTag tag) {
        if (tag.contains(RadioChannelDirectory.KEY)) {
            if (player.containerMenu instanceof RadioAutocalMenu open && open.getBlockEntity() == this
                    && level.getGameTime() - lastDirectoryRequest >= 10) {
                lastDirectoryRequest = level.getGameTime();
                sendPorts(player);
            }
            return;
        }
        sendControl(tag);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            BlockPos pos = getBlockPos();
            cachedRenderBounds = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0D, pos.getY() + 2.0D,
                    pos.getZ() + 1.0D);
        }
        return cachedRenderBounds;
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            sendBufPacket(15);
        }
    }
}
