package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.api.tile.HeatSource;
import com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.fluid.FluidReleaseType;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidCopiable;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.trait.FlammableFluidTrait;
import com.hbm.ntm.menu.OilburnerMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class OilburnerBlockEntity extends HbmFluidNetworkBlockEntity
        implements MenuProvider, HbmStandardFluidReceiver, HeatSource, HbmLegacyButtonReceiver,
        RORValueProvider, RORInteractive, HbmLegacyLoadedTile, LegacyUpgradeInfoProvider {
    public static final int SLOT_FLUID_INPUT = 0;
    public static final int SLOT_FLUID_OUTPUT = 1;
    public static final int SLOT_IDENTIFIER = 2;
    public static final int SLOT_UPGRADE = 3;
    public static final int SLOT_COUNT = 4;
    public static final int CONTROL_TOGGLE = 0;
    public static final int CONTROL_BURN_RATE = 1;
    public static final int MAX_HEAT = 500_000;
    public static final int BASE_MAX_HEAT = 500_000;

    private static final NumberFormat NUMBER_FORMAT = NumberFormat.getIntegerInstance(Locale.US);
    private static final List<FluidPort> FLUID_PORTS = HbmFluidPortLayouts.cardinal(2);
    private static final String TAG_IS_ON = "isOn";
    private static final String TAG_HEAT = "heatEnergy";
    private static final String TAG_SETTING = "setting";
    private static final String TAG_TANK = "tank";
    private static final String TAG_INVENTORY = "Inventory";

    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache = new LegacyMachineUpgradeManager.SlotCache(1);
    private final MachinePollutionBuffers pollution = new MachinePollutionBuffers(this, 100);

    @Override
    public void setRemoved() {
        pollution.detachFromNetworks();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        pollution.detachFromNetworks();
        super.onChunkUnloaded();
    }
    private final HbmFluidTank tank;
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot == SLOT_FLUID_INPUT || slot == SLOT_IDENTIFIER
                    || slot == SLOT_UPGRADE && stack.getItem() instanceof ItemMachineUpgrade;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);

    private boolean on;
    private int setting = 1;
    private int maxBurnRate = 10;
    private int maxHeatEnergy = BASE_MAX_HEAT;
    private int heatEnergy;
    private int lastBurned;
    private int lastHeatProduced;
    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();

    public OilburnerBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.HEATINGOIL, 16_000));
    }

    private OilburnerBlockEntity(BlockPos pos, BlockState state, HbmFluidTank tank) {
        super(ModBlockEntities.OILBURNER.get(), pos, state, List.of(tank));
        this.tank = tank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OilburnerBlockEntity burner) {
        if (level.isClientSide) {
            return;
        }
        int oldHeat = burner.heatEnergy;
        int oldFill = burner.tank.getFill();
        boolean oldOn = burner.on;
        int oldSetting = burner.setting;
        LegacyMachineUpgradeManager.Levels upgrades = burner.upgradeSlotCache.get(
                burner.items, 3, 3, java.util.Map.of(UpgradeType.OVERDRIVE, 3));
        int overdrive = upgrades.getLevel(UpgradeType.OVERDRIVE);
        burner.maxBurnRate = 10 * (overdrive + 1);
        burner.maxHeatEnergy = BASE_MAX_HEAT * (overdrive + 1);
        burner.setting = Math.min(burner.setting, burner.maxBurnRate);
        burner.heatEnergy = Math.min(burner.heatEnergy, burner.maxHeatEnergy);

        burner.lastBurned = 0;
        burner.lastHeatProduced = 0;
        boolean changed = burner.processFluidItemLoadTransfer(
                burner.items, SLOT_FLUID_INPUT, SLOT_FLUID_OUTPUT, burner.tank);
        changed |= burner.setFluidTankTypeFromIdentifierSlot(burner.items, SLOT_IDENTIFIER, burner.tank);
        // TileEntityHeaterOilburner loads against the old type, applies the identifier,
        // then subscribes its four ports using the final selection for this tick.
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, burner);

        for (FluidPort port : FLUID_PORTS) {
            BlockPos connector = pos.offset(port.offset());
            burner.pollution.sendSmoke(level, connector.getX(), connector.getY(), connector.getZ(), port.direction());
        }

        boolean shouldCool = true;
        if (burner.on && burner.heatEnergy < burner.maxHeatEnergy) {
            FlammableFluidTrait flammable = burner.tank.getTankType().getTrait(FlammableFluidTrait.class);
            if (flammable != null) {
                int toBurn = Math.min(burner.setting, burner.tank.getFill());
                if (toBurn > 0) {
                    burner.tank.drain(toBurn, false);
                    int heat = (int) (flammable.getHeatEnergyPerBucket() / 1_000L);
                    // TileEntityHeaterOilburner only gates entry on the pre-burn value being
                    // below maxHeatEnergy. Its final burn may cross that boundary, and that
                    // surplus is clamped by the source upgrade/capacity check next tick.
                    burner.heatEnergy += heat * toBurn;
                    burner.lastBurned = toBurn;
                    burner.lastHeatProduced = heat * toBurn;
                    if (level.getGameTime() % 5L == 0L) {
                        burner.pollution.polluteFluidRelease(level, pos, burner.tank.getTankType(),
                                FluidReleaseType.BURN, toBurn * 5.0F);
                    }
                    shouldCool = false;
                    changed = true;
                }
            }
        }
        if (burner.heatEnergy >= burner.maxHeatEnergy) {
            shouldCool = false;
        }
        if (shouldCool) {
            burner.heatEnergy = Math.max(burner.heatEnergy - Math.max(burner.heatEnergy / 1000, 1), 0);
        }

        changed |= oldHeat != burner.heatEnergy
                || oldFill != burner.tank.getFill()
                || oldOn != burner.on
                || oldSetting != burner.setting;
        if (changed) {
            burner.setChanged();
        }
        burner.networkPackNT(25);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public HbmFluidTank getTank() {
        return tank;
    }

    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return java.util.Map.of(UpgradeType.OVERDRIVE, 3);
    }

    @Override
    public void provideInfo(UpgradeType type, int level, List<Component> info, boolean extendedInfo) {
        if (!canProvideInfo(type, level, extendedInfo)) return;
        if (type == UpgradeType.OVERDRIVE) {
            info.add(Component.literal(">>> ").append(Component.translatable(getBlockState().getBlock().getDescriptionId()))
                    .append(" <<<").withStyle(ChatFormatting.YELLOW));
            info.add(Component.literal("YES").withStyle(ChatFormatting.RED));
            info.add(Component.translatable(KEY_CONSUMPTION, "x" + (level + 1)).withStyle(ChatFormatting.RED));
            info.add(Component.literal((BASE_MAX_HEAT * (level + 1)) + " TU / " + (10 * (level + 1)) + " mB/t"));
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public boolean isOn() {
        return on;
    }

    public int getSetting() {
        return setting;
    }

    public int getMaxBurnRate() { return maxBurnRate; }
    public int getMaxHeatEnergy() { return maxHeatEnergy; }

    public int getHeatEnergy() {
        return heatEnergy;
    }

    public int getLastBurned() {
        return lastBurned;
    }

    public int getLastHeatProduced() {
        return lastHeatProduced;
    }

    public int getCurrentHeatOutputPerTick() {
        FlammableFluidTrait flammable = tank.getTankType().getTrait(FlammableFluidTrait.class);
        return flammable == null ? 0 : (int) (flammable.getHeatEnergyPerBucket() * setting / 1_000L);
    }

    public void toggleOn() {
        on = !on;
        setChanged();
        onFluidContentsChanged();
    }

    public void toggleSetting() {
        setting++;
        if (setting > maxBurnRate) {
            setting = 1;
        }
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public int getHeatStored() {
        return heatEnergy;
    }

    @Override
    public void useUpHeat(int heat) {
        heatEnergy = Math.max(0, heatEnergy - Math.max(0, heat));
        setChanged();
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(tank);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return tank.getSpace();
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return FLUID_PORTS;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type != HbmFluids.NONE && type == tank.getTankType();
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.INPUT;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(setting + " mB/t").withStyle(ChatFormatting.RESET)));
        if (tank.getTankType().getTrait(FlammableFluidTrait.class) != null) {
            lines.add(Component.literal("<- ").withStyle(ChatFormatting.RED)
                    .append(Component.literal(NUMBER_FORMAT.format(getCurrentHeatOutputPerTick()) + " TU/t")
                            .withStyle(ChatFormatting.RESET)));
        }
        return LegacyLookOverlay.forBlock(this, lines);
    }

    @Override
    public CompoundTag getFluidSettings() {
        CompoundTag tag = new CompoundTag();
        int[] ids = getFluidIdsToCopy();
        if (ids.length > 0) {
            tag.putIntArray(HbmFluidCopiable.TAG_FLUID_IDS, ids);
        }
        tag.putInt("burnRate", setting);
        tag.putBoolean("isOn", on);
        return tag;
    }

    @Override
    public boolean pasteFluidSettings(CompoundTag tag, int index, @Nullable Player player, boolean recursive) {
        if (tag == null) {
            return false;
        }
        boolean changed = false;
        java.util.OptionalInt id = HbmFluidCopiable.copiedFluidIdAt(tag, index);
        if (id.isPresent()) {
            tank.setTankType(HbmFluids.fromId(id.getAsInt()));
            changed = true;
        }
        if (tag.contains("isOn")) {
            on = tag.getBoolean("isOn");
            changed = true;
        }
        if (tag.contains("burnRate")) {
            setting = Math.max(1, Math.min(maxBurnRate, tag.getInt("burnRate")));
            changed = true;
        }
        if (changed) {
            onFluidSettingsPasted();
        }
        return changed;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.heaterOilburner");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new OilburnerMenu(containerId, inventory, this);
    }

    @Override
    public boolean canReceiveLegacyButton(ServerPlayer player, int value, int id) {
        return (id == CONTROL_TOGGLE || id == CONTROL_BURN_RATE) && player.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) <= 256.0D;
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_TOGGLE) {
            toggleOn();
        } else if (id == CONTROL_BURN_RATE) {
            setting = Math.max(1, Math.min(maxBurnRate, value));
            setChanged();
        }
    }

    @Override
    public String[] getFunctionInfo() {
        return new String[] {
                RORInfo.PREFIX_VALUE + "heat",
                RORInfo.PREFIX_VALUE + "fuel",
                RORInfo.PREFIX_VALUE + "burnRate",
                RORInfo.PREFIX_VALUE + "state",
                RORInfo.PREFIX_FUNCTION + "setstate" + RORInteractive.NAME_SEPARATOR + "active",
                RORInfo.PREFIX_FUNCTION + "setburnrate" + RORInteractive.NAME_SEPARATOR + "rate"
        };
    }

    @Override
    public String provideRORValue(String name) {
        if ((RORInfo.PREFIX_VALUE + "heat").equals(name)) {
            return Integer.toString(heatEnergy);
        }
        if ((RORInfo.PREFIX_VALUE + "fuel").equals(name)) {
            return Integer.toString(tank.getFill());
        }
        if ((RORInfo.PREFIX_VALUE + "burnrate").equals(name)) {
            return Integer.toString(setting);
        }
        if ((RORInfo.PREFIX_VALUE + "state").equals(name)) {
            return on ? "1" : "0";
        }
        return null;
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        if ((RORInfo.PREFIX_FUNCTION + "setstate").equals(name)) {
            on = params.length > 0 && "1".equals(params[0]);
            setChanged();
            return null;
        }
        if ((RORInfo.PREFIX_FUNCTION + "setburnrate").equals(name)) {
            setting = RORInteractive.parseInt(params[0], 1, maxBurnRate);
            setChanged();
            return null;
        }
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        tank.writeToNbt(tag, TAG_TANK);
        pollution.writeLegacyNbt(tag);
        tag.putBoolean(TAG_IS_ON, on);
        tag.putInt(TAG_HEAT, heatEnergy);
        tag.putByte(TAG_SETTING, (byte) setting);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        loadItems(tag);
        upgradeSlotCache.invalidate();
        int overdrive = upgradeSlotCache.get(items, SLOT_UPGRADE, SLOT_UPGRADE, getValidUpgrades()).getLevel(UpgradeType.OVERDRIVE);
        maxBurnRate = 10 * (overdrive + 1);
        maxHeatEnergy = BASE_MAX_HEAT * (overdrive + 1);
        if (hasLegacyTankTag(tag, TAG_TANK)) {
            tank.readFromNbt(tag, TAG_TANK);
        }
        pollution.readLegacyNbt(tag);
        on = tag.getBoolean(TAG_IS_ON);
        heatEnergy = Math.max(0, tag.getInt(TAG_HEAT));
        setting = Math.max(1, Math.min(maxBurnRate, tag.contains(TAG_SETTING) ? tag.getByte(TAG_SETTING) : 1));
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeLegacyLoadedTileClientTag(tag);
        tag.putBoolean(TAG_IS_ON, on);
        tag.putInt(TAG_HEAT, heatEnergy);
        tag.putInt(TAG_SETTING, setting);
        tag.putInt("maxBurnRate", maxBurnRate);
        tag.putInt("maxHeatEnergy", maxHeatEnergy);
        tag.putInt("lastBurned", lastBurned);
        tag.putInt("lastHeatProduced", lastHeatProduced);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readLegacyLoadedTileClientTag(tag);
        if (tag.contains(TAG_IS_ON)) {
            on = tag.getBoolean(TAG_IS_ON);
        }
        if (tag.contains(TAG_HEAT)) {
            heatEnergy = Math.max(0, tag.getInt(TAG_HEAT));
        }
        maxBurnRate = Math.max(10, tag.getInt("maxBurnRate"));
        maxHeatEnergy = Math.max(BASE_MAX_HEAT, tag.getInt("maxHeatEnergy"));
        if (tag.contains(TAG_SETTING)) {
            setting = Math.max(1, Math.min(maxBurnRate, tag.getInt(TAG_SETTING)));
        }
        lastBurned = Math.max(0, tag.getInt("lastBurned"));
        lastHeatProduced = Math.max(0, tag.getInt("lastHeatProduced"));
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            handleClientSyncTag(tag);
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntityLoadedBase#serialize followed by TileEntityHeaterOilburner#serialize.
        writeLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.write(data, tank);
        data.writeBoolean(on);
        data.writeInt(heatEnergy);
        data.writeInt(maxHeatEnergy);
        data.writeByte(setting);
        data.writeByte(maxBurnRate);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.read(data, tank);
        on = data.readBoolean();
        heatEnergy = Math.max(0, data.readInt());
        maxHeatEnergy = data.readInt();
        setting = data.readByte();
        maxBurnRate = data.readByte();
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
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
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> items);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? itemHandler.cast() : LazyOptional.empty();
        }
        return super.getCapability(capability, side);
    }

    private void loadItems(CompoundTag tag) {
        if (tag.contains(HbmInventoryMenuHelper.LEGACY_ITEMS_TAG, Tag.TAG_LIST)
                || tag.contains("Items", Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
            return;
        }
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
    }

    private static boolean hasLegacyTankTag(CompoundTag tag, String key) {
        return tag.contains(key)
                || tag.contains(key + "_type")
                || tag.contains(key + "_type_id");
    }
}
