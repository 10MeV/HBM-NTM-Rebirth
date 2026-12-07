package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.energy.HbmEnergyNode;
import com.hbm.ntm.energy.HbmPowerNet;
import com.hbm.ntm.network.HbmLegacyBufPacketReceiver;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class RedCableGaugeBlockEntity extends HbmEnergyNodeBlockEntity
        implements LegacyLookOverlayProvider, RORValueProvider, HbmLegacyBufPacketReceiver {
    private static final String TAG_DELTA_TICK = "deltaTick";
    private static final String TAG_DELTA_LAST_SECOND = "deltaLastSecond";
    private final RORDispatcher ror;

    private long deltaTick;
    private long deltaSecond;
    private long deltaLastSecond;

    public RedCableGaugeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RED_CABLE_GAUGE.get(), pos, state);
        this.ror = RORDispatcher.builder()
                .value("deltatick", () -> Long.toString(deltaTick))
                .value("deltasecond", () -> Long.toString(deltaLastSecond))
                .build();
    }

    /** Legacy TileEntityCableGauge inherits TileEntityCableBaseNT's six-way node. */
    @Override
    protected HbmEnergyNode createEnergyNode() {
        return HbmEnergyNode.withStandardLegacyConnections(worldPosition);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RedCableGaugeBlockEntity gauge) {
        if (level.isClientSide) {
            return;
        }

        // TileEntityCableGauge#updateEntity runs TileEntityCableBaseNT's
        // null/expired PowerNode recovery before observing its network tracker.
        HbmEnergyNodeBlockEntity.serverTick(level, pos, state, gauge);
        HbmEnergyNode node = gauge.getEnergyNode();
        HbmPowerNet net = node == null ? null : node.getPowerNet();
        // BlockCableGauge.TileEntityCableGauge only touches these counters while
        // it belongs to a power network.  It also closes a 20-tick window before
        // adding the tick on the boundary, so the first new sample becomes part
        // of the next displayed second.
        if (net != null) {
            gauge.deltaTick = Math.max(0L, net.getEnergyTracker());
            if (level.getGameTime() % 20L == 0L) {
                gauge.deltaLastSecond = gauge.deltaSecond;
                gauge.deltaSecond = 0L;
                gauge.setChanged();
            }
            gauge.deltaSecond += gauge.deltaTick;
        }
        gauge.networkPackNT(25);
    }

    public long getDeltaTick() {
        return deltaTick;
    }

    public long getDeltaLastSecond() {
        return deltaLastSecond;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        return LegacyLookOverlay.forBlock(this, List.of(
                LegacyLookOverlayLines.shortRate(deltaTick, "HE/t"),
                LegacyLookOverlayLines.shortRate(deltaLastSecond, "HE/s")));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // Source observation windows belong to a live network, not the world save.
        deltaTick = 0L;
        deltaSecond = 0L;
        deltaLastSecond = 0L;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        deltaTick = Math.max(0L, tag.getLong(TAG_DELTA_TICK));
        deltaLastSecond = Math.max(0L, tag.getLong(TAG_DELTA_LAST_SECOND));
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) handleUpdateTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        // BlockCableGauge#serialize sends precisely the two displayed rates.
        CompoundTag tag = new CompoundTag();
        tag.putLong(TAG_DELTA_TICK, deltaTick);
        tag.putLong(TAG_DELTA_LAST_SECOND, deltaLastSecond);
        return tag;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void serialize(FriendlyByteBuf data) {
        data.writeLong(deltaTick);
        data.writeLong(deltaLastSecond);
    }

    @Override
    public void deserialize(FriendlyByteBuf data) {
        deltaTick = Math.max(data.readLong(), 0L);
        deltaLastSecond = Math.max(data.readLong(), 0L);
    }

    @Override
    public String[] getFunctionInfo() {
        return ror.getFunctionInfo();
    }

    @Override
    public String provideRORValue(String name) {
        return ror.provideValue(name);
    }
}
