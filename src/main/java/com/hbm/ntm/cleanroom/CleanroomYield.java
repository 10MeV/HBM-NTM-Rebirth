package com.hbm.ntm.cleanroom;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Quality is applied to the real, already rolled outputs, never to a displayed expectation. */
public final class CleanroomYield {
    private CleanroomYield() { }

    public static int goodCount(int count, double minimum) {
        if (count <= 0 || !(minimum > 0)) return 0;
        if (minimum >= 1) return count;
        // e.g. 100 * 0.29 must give 29. Never round 99.999...% up to a perfect run.
        return BigDecimal.valueOf(minimum).multiply(BigDecimal.valueOf(count)).intValue();
    }

    /** A single rolled item cannot recover from any verified loss. Ignore empty chance slots,
     * and leave fluid-only recipes and multiple items on the normal completion path. */
    public static boolean losesSingleItem(List<ItemStack> products, double minimum) {
        if (!(minimum < 1)) return false;
        boolean found = false;
        for (int i = 0; i < products.size(); i++) {
            ItemStack product = products.get(i);
            if (product.isEmpty()) continue;
            if (found || product.getCount() != 1) return false;
            found = true;
        }
        return found;
    }

    /** One pass/fail draw for the entire growth cycle, including a one-item result. */
    public static boolean growthSucceeded(double minimum, RandomSource random) {
        return minimum >= 1 || minimum > 0 && random.nextDouble() < minimum;
    }

    public static List<ItemStack> graded(List<ItemStack> products, double minimum, Item reject) {
        List<ItemStack> results = new ArrayList<>(products.size() + 1);
        // A physical stack boundary is not a new yield roll. Group identical products, including NBT,
        // so two stacks of 64 at 79% produce 101 good chips, not twice 50.
        boolean[] grouped = new boolean[products.size()];
        int lost = 0;
        for (int i = 0; i < products.size(); i++) {
            ItemStack product = products.get(i);
            if (grouped[i] || product.isEmpty()) continue;
            int total = product.getCount();
            for (int j = i + 1; j < products.size(); j++) {
                ItemStack next = products.get(j);
                if (!grouped[j] && !next.isEmpty() && ItemStack.isSameItemSameTags(product, next)) {
                    grouped[j] = true;
                    total += next.getCount();
                }
            }
            int good = goodCount(total, minimum);
            appendStacks(results, product, good);
            lost += total - good;
        }
        if (lost > 0) appendStacks(results, new ItemStack(reject), lost);
        return results;
    }

    private static void appendStacks(List<ItemStack> results, ItemStack template, int count) {
        int limit = template.getMaxStackSize();
        for (int remaining = count; remaining > 0; remaining -= limit)
            results.add(template.copyWithCount(Math.min(remaining, limit)));
    }
}
