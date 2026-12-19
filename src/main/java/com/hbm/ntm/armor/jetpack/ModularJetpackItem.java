package com.hbm.ntm.armor.jetpack;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.fluid.IFillableItem;
import com.hbm.ntm.armor.ArmorModHandler;
import com.hbm.ntm.armor.ArmorModItem;
import com.hbm.ntm.client.renderer.ModularJetpackRenderer;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFillableItemCapabilityProvider;
import com.hbm.ntm.fluid.HbmFluids;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

/** The same stack is used for a wearable frame and for the plate-only armor module. */
public final class ModularJetpackItem extends ArmorModItem implements IFillableItem {
    private static final String PLATE = ArmorModHandler.MOD_SLOT_KEY + ArmorModHandler.plate_only;
    private static final String ID = HbmNtm.MOD_ID + ":jetpack_modular";
    private static final String FUEL = "fuel";
    private static final String MODE = "mode";
    private static final String THROTTLE = "throttle";
    static final String COOLDOWN = "cooldown";
    static final String SHOTS = "shotsfired";

    public ModularJetpackItem() {
        super(new Properties(), ArmorModHandler.ArmorModSlot.PLATE_ONLY, false, true, false, false);
    }

    /** Check the serialized slot directly for input and equipment changes without constructing capabilities. */
    public static boolean present(ItemStack chest) {
        if (chest.getItem() instanceof ModularJetpackItem) return true;
        CompoundTag mods = chest.getTagElement(ArmorModHandler.MOD_COMPOUND_KEY);
        if (mods == null || !mods.contains(PLATE, net.minecraft.nbt.Tag.TAG_COMPOUND)) return false;
        CompoundTag module = mods.getCompound(PLATE);
        return ID.equals(module.getString("id")) && module.getByte("Count") > 0;
    }

    public static boolean equipped(LivingEntity entity) {
        return present(entity.getItemBySlot(EquipmentSlot.CHEST));
    }

    public static ItemStack fromChest(ItemStack chest) {
        if (chest.getItem() instanceof ModularJetpackItem) return chest;
        ItemStack mod = ArmorModHandler.pryMod(chest, ArmorModHandler.plate_only);
        return mod.getItem() instanceof ModularJetpackItem ? mod : ItemStack.EMPTY;
    }

    public static ItemStack worn(LivingEntity entity) {
        return fromChest(entity.getItemBySlot(EquipmentSlot.CHEST));
    }

    static void writeBack(ItemStack chest, ItemStack pack) {
        if (chest != pack) ArmorModHandler.applyMod(chest, pack);
    }

    static void givePart(Player player, JetpackPart part) {
        ItemStack returned = part.stack();
        if (!player.getInventory().add(returned)) player.drop(returned, false);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                for (JetpackPart part : JetpackPart.ALL) {
                    if (part.installed(held)) {
                        givePart(player, part);
                        held.getOrCreateTag().remove(part.key);
                    }
                }
                setFuel(held, 0);
                validateMode(held);
                player.getInventory().setChanged();
            }
        } else {
            if (!player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) return InteractionResultHolder.pass(held);
            player.setItemSlot(EquipmentSlot.CHEST, held.split(1));
        }
        return InteractionResultHolder.sidedSuccess(held.isEmpty() ? ItemStack.EMPTY : held, level.isClientSide);
    }

    @Override
    public boolean canEquip(ItemStack stack, EquipmentSlot slot, Entity entity) {
        return slot == EquipmentSlot.CHEST;
    }

    @Override
    public EquipmentSlot getEquipmentSlot(ItemStack stack) {
        return EquipmentSlot.CHEST;
    }

    public static JetpackMode mode(ItemStack pack) {
        int index = pack.hasTag() ? pack.getTag().getInt(MODE) : 0;
        return index >= 0 && index < JetpackMode.ALL.size() ? JetpackMode.ALL.get(index) : JetpackMode.TILT_CONTROLS;
    }

    static void validateMode(ItemStack pack) {
        if (!mode(pack).supported(pack)) pack.getOrCreateTag().putInt(MODE, JetpackMode.TILT_CONTROLS.ordinal());
    }

    public static void cycle(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack pack = fromChest(chest);
        if (pack.isEmpty()) return;
        int current = mode(pack).ordinal();
        int count = JetpackMode.ALL.size();
        for (int step = 1; step <= count; step++) {
            JetpackMode next = JetpackMode.ALL.get((current + step) % count);
            if (next.supported(pack)) {
                pack.getOrCreateTag().putInt(MODE, next.ordinal());
                writeBack(chest, pack);
                return;
            }
        }
    }

    public static double throttle(ItemStack pack) {
        double closed = pack.hasTag() ? pack.getTag().getDouble(THROTTLE) : 0;
        return Double.isFinite(closed) ? Mth.clamp(1 - closed, 0, 1) : 0;
    }

    public static void setThrottle(ItemStack pack, double value) {
        // 60 steps must reach both stops despite floating point accumulation.
        double open = value < 1e-12 ? 0 : value > 1 - 1e-12 ? 1 : value;
        pack.getOrCreateTag().putDouble(THROTTLE, 1 - open);
    }

    /** All quantities here are µB. Only the fluid interface and player readouts use mB. */
    public static int consumption(ItemStack pack) {
        JetpackPart engine = JetpackPart.in(pack, JetpackPart.Slot.ENGINE);
        return engine == null ? 0 : (int) Math.ceil(engine.consumption * throttle(pack));
    }

    public static int maxFuel(ItemStack pack) {
        JetpackPart tank = JetpackPart.in(pack, JetpackPart.Slot.TANK);
        return tank == null ? 0 : tank.capacity
                + (JetpackPart.EXTENSION_TANKS.installed(pack) ? JetpackPart.EXTENSION_TANKS.capacity : 0);
    }

    public static int getFuel(ItemStack pack) {
        return pack.hasTag() ? Math.max(0, pack.getTag().getInt(FUEL)) : 0;
    }

    static void setFuel(ItemStack pack, int fuel) {
        pack.getOrCreateTag().putInt(FUEL, Mth.clamp(fuel, 0, maxFuel(pack)));
    }

    @Override
    public boolean acceptsFluid(FluidType type, ItemStack pack) {
        JetpackPart tank = JetpackPart.in(pack, JetpackPart.Slot.TANK);
        return tank != null && tank.fuel == type;
    }

    @Override
    public int tryFill(FluidType type, int amount, ItemStack pack) {
        if (amount <= 0 || !acceptsFluid(type, pack)) return Math.max(0, amount);
        int stored = getFuel(pack);
        int moved = Math.min(amount, Math.max(0, maxFuel(pack) - stored) / 1000);
        if (moved > 0) setFuel(pack, stored + moved * 1000);
        return amount - moved;
    }

    @Override public boolean providesFluid(FluidType type, ItemStack stack) { return false; }
    @Override public int tryEmpty(FluidType type, int amount, ItemStack stack) { return 0; }
    @Override public FluidType getFirstFluidType(ItemStack stack) { return HbmFluids.NONE; }
    @Override public int getFill(ItemStack stack) { return getFuel(stack) / 1000; }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new HbmFillableItemCapabilityProvider(stack, this, pack -> maxFuel(pack) / 1000);
    }

    @Override
    public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
        if (entity instanceof Player player && JetpackFlight.tick(player, mod, true)) writeBack(armor, mod);
    }

    @Override
    public void onClientArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
        if (entity instanceof Player player && tickClient(player, mod)) writeBack(armor, mod);
    }

    public static boolean tickClient(Player player, ItemStack pack) {
        if (net.minecraft.client.Minecraft.getInstance().isPaused()) return false;
        return JetpackFlight.tick(player, pack, false);
    }

    private static Component fuelLine(ItemStack pack, JetpackPart tank) {
        return Component.translatable("jetpack.fuel", tank.fuel.getDisplayName(), getFuel(pack) / 1000, maxFuel(pack) / 1000);
    }

    @Override
    public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip, TooltipFlag flag) {
        JetpackPart tank = JetpackPart.in(mod, JetpackPart.Slot.TANK);
        Component name = tank == null ? mod.getHoverName() :
                Component.translatable("jetpack.installed", mod.getHoverName(), fuelLine(mod, tank));
        tooltip.add(name.copy().withStyle(ChatFormatting.RED));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        JetpackPart tank = JetpackPart.in(stack, JetpackPart.Slot.TANK);
        if (tank != null) tooltip.add(fuelLine(stack, tank).copy().withStyle(ChatFormatting.AQUA));
        for (JetpackPart part : JetpackPart.ALL) {
            if (part.installed(stack)) {
                tooltip.add(Component.literal("- ").append(part.stack().getHoverName()).withStyle(ChatFormatting.RED));
            }
        }
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("jetpack.install").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("jetpack.disassemble").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ModularJetpackRenderer.register(consumer);
    }
}
