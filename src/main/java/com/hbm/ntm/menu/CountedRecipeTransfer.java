package com.hbm.ntm.menu;

import com.hbm.ntm.menu.RecipeTransferMenu.Result;
import com.hbm.ntm.recipe.HbmIngredient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Reserve whole sets before touching either inventory. Each group has its own interchangeable slots. */
final class CountedRecipeTransfer {
    private CountedRecipeTransfer() {}

    record Group(int start, int end, List<HbmIngredient> inputs) {}

    static Result fillGroups(AbstractContainerMenu menu, Player player, boolean max, boolean commit, Group... groups) {
        List<HbmIngredient> inputs = new ArrayList<>();
        for (Group group : groups) {
            if (group.inputs.size() > group.end - group.start) return Result.UNAVAILABLE;
            inputs.addAll(group.inputs);
        }
        if (inputs.isEmpty()) return Result.UNAVAILABLE;
        List<int[]> layouts = List.of(new int[inputs.size()]);
        int offset = 0;
        for (Group group : groups) {
            int occupied = 0;
            for (int slot = group.start; slot < group.end; slot++) if (menu.getSlot(slot).hasItem()) occupied++;
            if (occupied == 0) {
                // With no existing stacks, recipe order already matches the machine's slot order.
                for (var layout : layouts)
                    for (int i = 0; i < group.inputs.size(); i++) layout[offset + i] = group.start + i;
            } else {
                if (occupied > group.inputs.size()) return Result.OCCUPIED;
                List<int[]> mapped = new ArrayList<>();
                for (var layout : layouts) map(menu, group, layout, offset, 0, occupied, mapped);
                if (mapped.isEmpty()) return Result.OCCUPIED;
                layouts = mapped;
            }
            offset += group.inputs.size();
        }
        return fill(menu, inputs, layouts, player, max, commit, first -> true, groups);
    }

    // Groups have at most four slots. An occupied stack may satisfy more than one ingredient.
    private static void map(AbstractContainerMenu menu, Group group, int[] layout, int offset, int index,
                            int occupied, List<int[]> mapped) {
        if (index == group.inputs.size()) {
            if (occupied == 0) mapped.add(layout.clone());
            return;
        }
        var input = group.inputs.get(index);
        for (int slot = group.start; slot < group.end; slot++) {
            boolean used = false;
            for (int i = 0; i < index; i++) if (layout[offset + i] == slot) used = true;
            if (used) continue;
            var held = menu.getSlot(slot).getItem();
            if (held.isEmpty()) {
                if (occupied == group.inputs.size() - index) continue;
            } else if (!input.test(held, true)) {
                continue;
            }
            layout[offset + index] = slot;
            map(menu, group, layout, offset, index + 1, occupied - (held.isEmpty() ? 0 : 1), mapped);
        }
    }

    static Result fill(AbstractContainerMenu menu, List<HbmIngredient> inputs, int[] slots,
                       Player player, boolean max, boolean commit) {
        return fill(menu, inputs, slots, player, max, commit, first -> true);
    }

    private record Choice(int source, int capacity) {}
    private record Target(int index, ItemStack held, int count, List<Choice> choices) {}
    private record Plan(int[] slots, ItemStack[] proposed, int[] taken, int batches, int[] destinations) {}

    static Result fill(AbstractContainerMenu menu, List<HbmIngredient> inputs, int[] slots,
                       Player player, boolean max, boolean commit, Predicate<ItemStack> acceptsFirst) {
        if (inputs.isEmpty() || inputs.size() != slots.length) return Result.UNAVAILABLE;
        for (int i = 0; i < slots.length; i++) {
            var held = menu.getSlot(slots[i]).getItem();
            if (!held.isEmpty() && !inputs.get(i).test(held, true)) return Result.OCCUPIED;
        }
        return fill(menu, inputs, List.of(slots), player, max, commit, acceptsFirst);
    }

    private static Result fill(AbstractContainerMenu menu, List<HbmIngredient> inputs, List<int[]> layouts,
                               Player player, boolean max, boolean commit, Predicate<ItemStack> acceptsFirst,
                               Group... groups) {
        int inventory = menu.slots.size() - 36;
        // Aggregate only mergeable stacks. Keep the source index for each real inventory slot.
        List<ItemStack> variants = new ArrayList<>();
        int[] source = new int[36];
        int[] stock = new int[36];
        Arrays.fill(source, -1);
        for (int i = 0; i < source.length; i++) {
            var slot = menu.getSlot(inventory + i);
            if (!slot.hasItem() || !slot.mayPickup(player)) continue;
            var stack = slot.getItem();
            int index = 0;
            while (index < variants.size() && !ItemStack.isSameItemSameTags(stack, variants.get(index))) index++;
            if (index == variants.size()) variants.add(stack);
            source[i] = index;
            stock[index] += stack.getCount();
        }

        // A shared tag may include both the current selection and the requested automatic switch.
        // Check each first-slot candidate before choosing a batch size.
        long excluded = 0L;
        if (groups.length == 0) {
            var first = menu.getSlot(layouts.get(0)[0]).getItem();
            if (!first.isEmpty() && !acceptsFirst.test(first)) return Result.UNAVAILABLE;
            if (first.isEmpty()) {
                for (int i = 0; i < variants.size(); i++) {
                    var option = variants.get(i);
                    if (inputs.get(0).test(option, true) && !acceptsFirst.test(option)) excluded |= 1L << i;
                }
            }
        }
        Plan best = null;
        for (int[] slots : layouts) {
            var plan = plan(menu, inputs, slots, groups, variants, stock, max, best == null ? 0 : best.batches, excluded);
            if (plan == null) continue;
            best = plan;
            if (!max || best.batches == 64) break;
        }
        if (best == null) return excluded == 0L ? Result.MISSING : Result.UNAVAILABLE;
        if (!commit) return Result.READY;
        for (int i = 0; i < source.length; i++) {
            int index = source[i];
            if (index < 0 || best.taken[index] == 0) continue;
            var slot = menu.getSlot(inventory + i);
            int amount = Math.min(best.taken[index], slot.getItem().getCount());
            slot.remove(amount);
            best.taken[index] -= amount;
        }
        for (int i = 0; i < best.slots.length; i++) {
            var slot = menu.getSlot(best.slots[i]);
            if (best.proposed[i].getCount() > slot.getItem().getCount()) slot.set(best.proposed[i]);
        }
        return Result.READY;
    }

    private static Plan plan(AbstractContainerMenu menu, List<HbmIngredient> inputs, int[] slots, Group[] groups,
                             List<ItemStack> variants, int[] stock, boolean max, int minimum, long excluded) {
        List<Target> targets = new ArrayList<>();
        int batches = max ? 64 : 1;
        for (int i = 0; i < slots.length; i++) {
            var target = menu.getSlot(slots[i]);
            HbmIngredient input = inputs.get(i);
            ItemStack held = target.getItem();
            // Forge's stack-specific limit temporarily clears a modifiable inventory even in previews.
            int capacity = target.getMaxStackSize();
            int limit = held.getCount();
            List<Choice> choices = new ArrayList<>();
            if (max || !input.test(held)) {
                for (int j = 0; j < variants.size(); j++) {
                    if (i == 0 && (excluded & (1L << j)) != 0) continue;
                    ItemStack option = variants.get(j);
                    if (!held.isEmpty() && !ItemStack.isSameItemSameTags(held, option)) continue;
                    int available = Math.min(Math.min(capacity, option.getMaxStackSize()), held.getCount() + stock[j]);
                    if (available < input.count() || !input.test(option, true) || !target.mayPlace(option)) continue;
                    choices.add(new Choice(j, available));
                    limit = Math.max(limit, available);
                }
            }
            batches = Math.min(batches, limit / input.count());
            if (batches <= minimum) return null;
            targets.add(new Target(i, held, input.count(), choices));
        }

        // Reserve specific ingredients before flexible ones without reordering the physical slots.
        targets.sort(Comparator.comparingInt((Target t) -> t.choices.size())
                .thenComparing(Comparator.comparingInt(Target::count).reversed()));
        ItemStack[] proposed = new ItemStack[slots.length];
        int[] taken = new int[stock.length];
        int[] destinations = groups.length == 0 && targets.size() > 1 ? new int[stock.length] : null;
        for (; batches > minimum; batches--) {
            if (destinations != null) {
                Arrays.fill(destinations, 0);
                for (Target target : targets) {
                    for (Choice choice : target.choices) {
                        if (choice.capacity >= target.count * batches) destinations[choice.source] |= 1 << target.index;
                    }
                }
            }
            Plan plan = new Plan(slots, proposed, taken, batches, destinations);
            if (reserve(menu, groups, targets, variants, stock, plan, 0)) return plan;
        }
        return null;
    }

    private static boolean reserve(AbstractContainerMenu menu, Group[] groups, List<Target> targets,
                                   List<ItemStack> variants, int[] stock, Plan plan, int next) {
        if (next == targets.size()) return matchesGroups(menu, groups, plan);
        Target target = targets.get(next);
        int total = target.count * plan.batches;
        int needed = total - target.held.getCount();
        if (needed <= 0) {
            plan.proposed[target.index] = target.held;
            return reserve(menu, groups, targets, variants, stock, plan, next + 1);
        }
        long tried = 0L;
        for (Choice choice : target.choices) {
            int i = choice.source;
            if (choice.capacity < total || stock[i] - plan.taken[i] < needed) continue;
            // Fixed slots only depend on which targets a source can fill and how much remains.
            // Avoid enumerating permutations of equally usable stacks with distinct tags.
            if (plan.destinations != null) {
                boolean duplicate = false;
                for (long bits = tried; bits != 0; bits &= bits - 1) {
                    int other = Long.numberOfTrailingZeros(bits);
                    if (plan.destinations[other] == plan.destinations[i]
                            && stock[other] - plan.taken[other] == stock[i] - plan.taken[i]) {
                        duplicate = true;
                        break;
                    }
                }
                if (duplicate) continue;
                tried |= 1L << i;
            }
            plan.taken[i] += needed;
            plan.proposed[target.index] = variants.get(i).copyWithCount(total);
            if (reserve(menu, groups, targets, variants, stock, plan, next + 1)) return true;
            plan.taken[i] -= needed;
        }
        return false;
    }

    private static boolean matchesGroups(AbstractContainerMenu menu, Group[] groups, Plan plan) {
        // Topping up a sparse stack can change which overlapping ingredient the legacy matcher picks.
        if (!(menu instanceof ArcWelderMenu || menu instanceof RotaryFurnaceMenu
                || menu instanceof SolderingStationMenu || menu instanceof BlastFurnaceMenu))
            return true;
        int start = 0;
        for (Group group : groups) {
            int base = start;
            start += group.inputs.size();
            if (group.inputs.size() < 2) continue;
            int[] actual = HbmIngredient.matchUnordered(group.inputs, group.end - group.start, offset -> {
                for (int i = base; i < base + group.inputs.size(); i++)
                    if (plan.slots[i] == group.start + offset) return plan.proposed[i];
                return ItemStack.EMPTY;
            });
            // A blast furnace also attempts the reverse order if the first permutation fails.
            if (actual == null) return menu instanceof BlastFurnaceMenu;
            // Multiplying the wrong per-slot amount can leave ingredients stranded after one cycle.
            for (int i = 0; i < actual.length; i++) {
                if (plan.proposed[base + i].getCount() < group.inputs.get(i).count() * plan.batches
                        || plan.slots[base + i] != group.start + actual[i]) return false;
            }
        }
        return true;
    }
}
