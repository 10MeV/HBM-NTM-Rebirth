package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.redstoneoverradio.RTTYRelayState;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayList;
import java.util.List;

public class RadioTorchRelayBlockEntity extends RadioTorchBlockEntity {
    private final RTTYRelayState radio = new RTTYRelayState();

    public RadioTorchRelayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RADIO_TORCH_RELAY.get(), pos, state);
    }

    public RTTYRelayState relayState() { return radio; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadioTorchRelayBlockEntity torch) {
        // Legacy relay only sends its normal runtime snapshot; it does not
        // mark dirty or force block updates for every calculation.
        torch.radio.broadcast(level);
        torch.networkPackLegacyRadioTorch();
    }

    @Override protected int legacyNetworkPackRange() { return 15; }

    @Override public boolean applyRadioConfiguration(CompoundTag tag) {
        return finishRadioConfiguration(radio.applyControl(tag), false);
    }

    @Override public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        List<Component> lines = new ArrayList<>();
        if (!radio.channel().isEmpty()) lines.add(LegacyLookOverlayLines.freq(radio.channel()));
        lines.add(Component.translatable("text.hbm_ntm_rebirth.4d4374c11fc7", radio.lastState()).withStyle(ChatFormatting.RED));
        return LegacyLookOverlay.forBlock(this, lines);
    }

    @Override public List<Component> describeRadioConfiguration() {
        return List.of(Component.literal("c=" + radio.channel() + " e=" + radio.expression()
                + " p=" + radio.polling() + " m=" + radio.concat() + " l=" + radio.lastState()));
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        radio.save(tag);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        radio.load(tag);
    }

    @Override public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        radio.save(tag);
        tag.remove("v");
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag) { radio.load(tag); }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public void serializeLegacyBufPacket(FriendlyByteBuf data) { radio.writeLegacyWire(data); }
    @Override public void deserializeLegacyBufPacket(FriendlyByteBuf data) { radio.readLegacyWire(data); }
}
