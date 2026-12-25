package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RTTYControllerState;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class RadioTorchControllerBlockEntity extends RadioTorchBlockEntity {
    private final RTTYControllerState radio = new RTTYControllerState();

    public RadioTorchControllerBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.RADIO_TORCH_CONTROLLER.get(), pos, state);
    }

    public RadioTorchControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public RTTYControllerState controllerState() {
        return radio;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadioTorchControllerBlockEntity torch) {
        String previous = torch.radio.previous();
        boolean receiving = torch.radio.receiving();
        BlockEntity attached = torch.radio.channel().isEmpty() ? null : torch.attachedBlockEntity(level);
        RORInteractive interactive = attached instanceof RORInteractive endpoint ? endpoint : null;
        RTTYSystem.RTTYChannel channel = interactive == null ? null : RTTYSystem.listen(level, torch.radio.channel());
        RTTYControllerState.ControllerRunResult result =
                torch.radio.runFromChannel(interactive, channel, level.getGameTime());
        if (result.selfDestruct()) {
            torch.selfDestruct();
            return;
        }
        if (!previous.equals(torch.radio.previous()) || receiving != torch.radio.receiving()) {
            torch.setChangedAndSync(false);
        }
        torch.networkPackLegacyRadioTorch();
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        return LegacyLookOverlay.forBlock(this, List.of(LegacyLookOverlayLines.freq(radio.channel())));
    }

    @Override
    public boolean applyRadioConfiguration(CompoundTag tag) {
        return finishRadioConfiguration(radio.applyControl(tag), false);
    }

    @Override
    public List<Component> describeRadioConfiguration() {
        return List.of(Component.translatable("text.hbm_ntm_rebirth.308560260886", radio.channel(), radio.polling(), radio.previous()));
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        radio.writeLegacyWire(data);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        radio.readLegacyWire(data);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        radio.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        radio.load(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        // Legacy runtime sync is polling + channel.  "previous" is only the
        // server-side controller de-duplication cache.
        CompoundTag tag = new CompoundTag();
        radio.save(tag);
        tag.remove("prev");
        tag.remove("r");
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        radio.load(tag);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
