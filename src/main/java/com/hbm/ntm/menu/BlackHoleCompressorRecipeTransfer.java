package com.hbm.ntm.menu;

import com.hbm.ntm.menu.RecipeTransferMenu.Result;
import com.hbm.ntm.recipe.BlackHoleCompressorRecipe;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Reserve a complete bulk charge across normal player stacks before changing either inventory. */
final class BlackHoleCompressorRecipeTransfer {
    private BlackHoleCompressorRecipeTransfer() { }
    private record Plan(ItemStack[] inputs, int[] taken) { }

    static Result fill(BlackHoleCompressorMenu menu, BlackHoleCompressorRecipe recipe, Player player,
            boolean max, boolean commit) {
        if (player.isSpectator()) return Result.UNAVAILABLE;
        ItemStack[] stored = {menu.bulkStack(0), menu.bulkStack(1)};
        ItemStack[] stock = new ItemStack[36];
        List<ItemStack> variants = new ArrayList<>();
        for (int i = 0; i < stock.length; i++) {
            var source = menu.getSlot(BlackHoleCompressorMenu.MACHINE_SLOTS + i);
            stock[i] = source.mayPickup(player) ? source.getItem().copy() : ItemStack.EMPTY;
            ItemStack sample = stock[i];
            if (!sample.isEmpty() && variants.stream().noneMatch(stack -> ItemStack.isSameItemSameTags(stack, sample)))
                variants.add(sample.copyWithCount(1));
        }
        if (recipe.inputs().size() == 1) {
            if (!max && recipe.inputDebits(stored[0], stored[1]) != null) return Result.READY;
            Plan single = single(menu, recipe, stored, stock, variants, max);
            return single == null ? Result.MISSING : apply(menu, player, stored, single, commit);
        }
        int[][] layouts = {{0, 1}, {1, 0}};
        int batchLimit = max ? recipe.inputs().stream().mapToInt(input ->
                BlackHoleCompressorBlockEntity.INPUT_CAPACITY / input.count()).min().orElse(1) : 1;
        boolean compatible = false;
        Plan best = null;
        int bestBatches = 0;
        for (int[] layout : layouts) {
            boolean accepts = true;
            for (int i = 0; i < layout.length; i++) {
                ItemStack held = stored[layout[i]];
                if (!held.isEmpty() && !recipe.inputs().get(i).test(held, true)) accepts = false;
            }
            if (!accepts) continue;
            compatible = true;
            // Feasibility is monotonic. Search batch counts rather than trying thousands of decrements.
            int low = bestBatches + 1, high = batchLimit;
            while (low <= high) {
                int batches = low + (high - low) / 2;
                Plan candidate = plan(menu, recipe, layout, batches, stored, stock, variants,
                        0, new int[36], new ItemStack[] {stored[0].copy(), stored[1].copy()});
                if (candidate == null) high = batches - 1;
                else {
                    best = candidate;
                    bestBatches = batches;
                    low = batches + 1;
                }
            }
        }
        if (best != null) return apply(menu, player, stored, best, commit);
        return compatible ? Result.MISSING : Result.OCCUPIED;
    }

    private static Result apply(BlackHoleCompressorMenu menu, Player player, ItemStack[] stored, Plan plan, boolean commit) {
        if (!commit) return Result.READY;
        if (player.level().isClientSide) return Result.UNAVAILABLE;
        for (int i = 0; i < plan.taken.length; i++) {
            if (plan.taken[i] > 0) menu.getSlot(BlackHoleCompressorMenu.MACHINE_SLOTS + i).remove(plan.taken[i]);
        }
        for (int i = 0; i < 2; i++)
            if (!ItemStack.matches(stored[i], plan.inputs[i])) menu.machine().inventory().setStackInSlot(i, plan.inputs[i]);
        player.getInventory().setChanged();
        menu.broadcastChanges();
        return Result.READY;
    }

    private static Plan single(BlackHoleCompressorMenu menu, BlackHoleCompressorRecipe recipe, ItemStack[] stored,
            ItemStack[] stock, List<ItemStack> available, boolean max) {
        var input = recipe.inputs().get(0);
        List<ItemStack> choices = new ArrayList<>(available);
        for (ItemStack held : stored) {
            if (!held.isEmpty() && choices.stream().noneMatch(stack -> ItemStack.isSameItemSameTags(stack, held)))
                choices.add(held.copyWithCount(1));
        }
        Plan best = null;
        int bestBatches = 0;
        for (ItemStack choice : choices) {
            if (!input.test(choice, true)) continue;
            int current = 0, capacity = 0, offered = 0;
            for (int i = 0; i < 2; i++) {
                if (!stored[i].isEmpty() && !ItemStack.isSameItemSameTags(stored[i], choice)) continue;
                if (!menu.getSlot(i).mayPlace(choice)) continue;
                current += stored[i].getCount();
                capacity += menu.getSlot(i).getMaxStackSize();
            }
            for (ItemStack stack : stock) if (ItemStack.isSameItemSameTags(stack, choice)) offered += stack.getCount();
            int batches = Math.min(capacity, current + offered) / input.count();
            if (!max) batches = Math.min(1, batches);
            if (batches <= bestBatches) continue;
            int remaining = Math.max(0, batches * input.count() - current);
            int[] taken = new int[stock.length];
            if (reserveItems(stock, choice, remaining, taken) > 0) continue;
            ItemStack[] proposed = {stored[0].copy(), stored[1].copy()};
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 2 && remaining > 0; i++) {
                if (pass == 0 ? stored[i].isEmpty() : !stored[i].isEmpty()) continue;
                if (!stored[i].isEmpty() && !ItemStack.isSameItemSameTags(stored[i], choice)) continue;
                if (!menu.getSlot(i).mayPlace(choice)) continue;
                int amount = Math.min(remaining, menu.getSlot(i).getMaxStackSize() - stored[i].getCount());
                proposed[i] = choice.copyWithCount(stored[i].getCount() + amount);
                remaining -= amount;
            }
            if (remaining == 0 && recipe.inputDebits(proposed[0], proposed[1]) != null) {
                best = new Plan(proposed, taken);
                bestBatches = batches;
            }
        }
        return best;
    }

    private static int reserveItems(ItemStack[] stock, ItemStack choice, int remaining, int[] reserved) {
        for (int i = 0; i < stock.length && remaining > 0; i++) {
            if (!ItemStack.isSameItemSameTags(stock[i], choice)) continue;
            int amount = Math.min(remaining, stock[i].getCount() - reserved[i]);
            reserved[i] += amount;
            remaining -= amount;
        }
        return remaining;
    }

    private static Plan plan(BlackHoleCompressorMenu menu, BlackHoleCompressorRecipe recipe, int[] layout,
            int batches, ItemStack[] stored, ItemStack[] stock, List<ItemStack> variants,
            int inputIndex, int[] taken, ItemStack[] proposed) {
        if (inputIndex == layout.length)
            return recipe.inputDebits(proposed[0], proposed[1]) == null ? null : new Plan(proposed.clone(), taken.clone());
        int slot = layout[inputIndex];
        var input = recipe.inputs().get(inputIndex);
        ItemStack held = stored[slot];
        int needed = Math.max(0, input.count() * batches - held.getCount());
        if (needed == 0) return plan(menu, recipe, layout, batches, stored, stock, variants,
                inputIndex + 1, taken, proposed);
        List<ItemStack> choices = held.isEmpty() ? variants : List.of(held);
        for (ItemStack choice : choices) {
            if (!input.test(choice, true) || !menu.getSlot(slot).mayPlace(choice)) continue;
            int[] reserved = taken.clone();
            if (reserveItems(stock, choice, needed, reserved) > 0) continue;
            proposed[slot] = choice.copyWithCount(held.getCount() + needed);
            Plan result = plan(menu, recipe, layout, batches, stored, stock, variants,
                    inputIndex + 1, reserved, proposed);
            if (result != null) return result;
            proposed[slot] = held.copy();
        }
        return null;
    }
}
