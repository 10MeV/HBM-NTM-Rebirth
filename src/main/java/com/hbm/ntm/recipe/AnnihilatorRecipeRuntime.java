package com.hbm.ntm.recipe;

import com.hbm.ntm.world.saveddata.AnnihilatorSavedData;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

public final class AnnihilatorRecipeRuntime {
    private static final RecipeSnapshot<Map<AnnihilatorSavedData.PoolKey, List<AnnihilatorRecipe>>> BY_POOL =
            new RecipeSnapshot<>(manager -> manager.getAllRecipesFor(ModRecipes.ANNIHILATOR.type().get()).stream()
                    .collect(Collectors.groupingBy(AnnihilatorRecipe::key)));

    private AnnihilatorRecipeRuntime() {
    }

    public static ItemStack findPayout(ServerLevel level, AnnihilatorSavedData.PoolKey key,
            AnnihilatorSavedData.IncrementResult increment, boolean alwaysPayOut) {
        if (level == null || key == null || increment == null) {
            return ItemStack.EMPTY;
        }
        BigInteger previous = previousForPayout(increment, alwaysPayOut);
        ItemStack highest = ItemStack.EMPTY;
        BigInteger highestAmount = BigInteger.ZERO;
        for (AnnihilatorRecipe recipe : BY_POOL.get(level.getRecipeManager()).getOrDefault(key, List.of())) {
            AnnihilatorRecipe.PayoutMatch match = recipe.highestPayoutMatch(previous, increment.current());
            ItemStack payout = match.payout();
            if (payout.isEmpty()) {
                continue;
            }
            if (match.amount().compareTo(highestAmount) > 0) {
                highestAmount = match.amount();
                highest = payout;
            }
        }
        return highest;
    }

    private static BigInteger previousForPayout(AnnihilatorSavedData.IncrementResult increment,
            boolean alwaysPayOut) {
        return alwaysPayOut && increment.hadPrevious() ? null : increment.previous();
    }
}
