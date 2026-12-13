package com.hbm.ntm.menu;

import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.network.HbmTypedMenuActionReceiver;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmIngredient;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Counted grower charges and variable lithography inputs. The server resolves the recipe and every slot. */
public interface SemiconductorRecipeTransfer extends HbmTypedMenuActionReceiver {
    enum Result { READY, UNAVAILABLE, OCCUPIED, MISSING }

    @Override
    default boolean canReceiveTypedMenuAction(ServerPlayer player, ResourceLocation action, int id, CompoundTag data) {
        return HbmNetworkActions.SEMICONDUCTOR_TRANSFER.equals(action) && player.containerMenu == this
                && id == player.containerMenu.containerId && !player.isSpectator() && player.containerMenu.stillValid(player)
                && data.contains("Recipe", net.minecraft.nbt.Tag.TAG_STRING);
    }

    @Override
    default void handleTypedMenuAction(ServerPlayer player, ResourceLocation action, int id, CompoundTag data) {
        if (!canReceiveTypedMenuAction(player, action, id, data)) return;
        ResourceLocation key = ResourceLocation.tryParse(data.getString("Recipe"));
        if (key == null || !(player.level().getRecipeManager().byKey(key).orElse(null) instanceof GenericMachineRecipe recipe))
            return;
        fill(player.containerMenu, recipe, player, data.getBoolean("Max"), true);
    }

    static Result preview(AbstractContainerMenu menu, GenericMachineRecipe recipe, Player player, boolean max) {
        return fill(menu, recipe, player, max, false);
    }

    private static Result fill(AbstractContainerMenu menu, GenericMachineRecipe recipe, Player player,
                               boolean max, boolean commit) {
        if (recipe == null || !recipe.getPools().isEmpty() || player.isSpectator()) return Result.UNAVAILABLE;
        List<HbmIngredient> inputs = recipe.getItemInputs();
        int[] slots;
        if (menu instanceof SemiconductorMachineMenu grower
                && grower.machine().kind() == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER
                && recipe.getMachine() == GenericMachineRecipe.Machine.SILICON_CRYSTAL_GROWER
                && !grower.machine().hasRecipeCycle() && !inputs.isEmpty() && inputs.size() <= 4) {
            slots = new int[inputs.size()];
            Arrays.fill(slots, -1);
            if (!mapGrower(menu, inputs, slots, 0)) return Result.OCCUPIED;
        } else if (menu instanceof EuvLithographyMenu euv && !euv.machine().hasRecipeCycle()
                && recipe.getMachine() == GenericMachineRecipe.Machine.EUV_LITHOGRAPHY
                && euv.machine().hasRequiredLight(recipe) && euv.machine().selectedRecipe() == recipe && inputs.size() == 2) {
            int wafer = EuvLithographyBlockEntity.WAFER_INPUT_SLOT;
            int auxiliary = -1;
            for (int i = wafer + 1; i < EuvLithographyBlockEntity.BATTERY_SLOT; i++) {
                ItemStack stack = menu.getSlot(i).getItem();
                if (stack.isEmpty()) {
                    if (auxiliary < 0) auxiliary = i;
                } else if (inputs.get(1).test(stack, true)) {
                    auxiliary = i;
                    break;
                }
            }
            if (auxiliary < 0) return Result.OCCUPIED;
            slots = new int[] {wafer, auxiliary};
        } else return Result.UNAVAILABLE;

        int inventory = menu.slots.size() - 36;
        int[] taken = new int[36];
        ItemStack[] proposed = new ItemStack[slots.length];
        int batches = max ? 64 : 1;
        for (int i = 0; i < slots.length; i++) {
            var target = menu.getSlot(slots[i]);
            HbmIngredient input = inputs.get(i);
            ItemStack held = target.getItem();
            if (!held.isEmpty() && !input.test(held, true)) return Result.OCCUPIED;
            if (!max && input.test(held)) {
                proposed[i] = held;
                continue;
            }
            ItemStack source = held;
            int available = 0;
            // Prefer one fully stackable variant. Never combine distinct NBT or different tag members.
            for (int j = 0; j < taken.length; j++) {
                ItemStack option = menu.getSlot(inventory + j).getItem();
                if (option.isEmpty() || !input.test(option, true)
                        || !held.isEmpty() && !ItemStack.isSameItemSameTags(held, option)) continue;
                int count = 0;
                for (int k = j; k < taken.length; k++) {
                    var slot = menu.getSlot(inventory + k);
                    if (slot.mayPickup(player) && ItemStack.isSameItemSameTags(option, slot.getItem()))
                        count += slot.getItem().getCount() - taken[k];
                }
                if (count > available) {
                    source = option;
                    available = count;
                }
                if (available + held.getCount() >= (long) input.count() * batches) break;
            }
            if (source.isEmpty() || !target.mayPlace(source)) return Result.MISSING;
            int limit = Math.min(target.getMaxStackSize(source), held.getCount() + available);
            batches = Math.min(batches, limit / input.count());
            if (batches == 0) return Result.MISSING;
            proposed[i] = source;
            // Reserve only one set here. The full set count is known after the last input.
            if (!reserve(menu, inventory, player, source, input.count() - held.getCount(), taken)) return Result.MISSING;
        }
        if (!commit) return Result.READY;
        Arrays.fill(taken, 0);
        for (int i = 0; i < slots.length; i++) {
            int held = menu.getSlot(slots[i]).getItem().getCount();
            int count = Math.max(held, inputs.get(i).count() * batches);
            if (!reserve(menu, inventory, player, proposed[i], count - held, taken)) return Result.MISSING;
            proposed[i] = proposed[i].copyWithCount(count);
        }
        for (int i = 0; i < taken.length; i++)
            if (taken[i] > 0) menu.getSlot(inventory + i).remove(taken[i]);
        for (int i = 0; i < slots.length; i++)
            if (proposed[i].getCount() > menu.getSlot(slots[i]).getItem().getCount()) menu.getSlot(slots[i]).set(proposed[i]);
        return Result.READY;
    }

    private static boolean reserve(AbstractContainerMenu menu, int inventory, Player player, ItemStack source,
                                   int needed, int[] taken) {
        for (int i = 0; i < taken.length && needed > 0; i++) {
            var slot = menu.getSlot(inventory + i);
            if (!slot.mayPickup(player) || !ItemStack.isSameItemSameTags(source, slot.getItem())) continue;
            int amount = Math.min(needed, slot.getItem().getCount() - taken[i]);
            taken[i] += amount;
            needed -= amount;
        }
        return needed <= 0;
    }

    // Keep existing charges in their actual positions, including partially filled or sparse layouts.
    private static boolean mapGrower(AbstractContainerMenu menu, List<HbmIngredient> inputs, int[] slots, int slot) {
        if (slot == 4) {
            int free = 0;
            for (int i = 0; i < slots.length; i++) if (slots[i] < 0) {
                while (free < 4 && menu.getSlot(free).hasItem()) free++;
                if (free == 4) return false;
                slots[i] = free++;
            }
            return true;
        }
        ItemStack held = menu.getSlot(slot).getItem();
        if (held.isEmpty()) return mapGrower(menu, inputs, slots, slot + 1);
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] >= 0 || !inputs.get(i).test(held, true)) continue;
            slots[i] = slot;
            if (mapGrower(menu, inputs, slots, slot + 1)) return true;
            slots[i] = -1;
        }
        return false;
    }
}
