package com.hbm.ntm.recipe;

import com.hbm.ntm.HbmNtm;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Refreshes native ingredient expansions before Forge sends the normal recipe packet. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class RecipeIngredientSync {
    private RecipeIngredientSync() {}

    // Tags and the separately reloadable HBM container registry both affect matching.
    private static final java.util.concurrent.atomic.AtomicLong REVISION = new java.util.concurrent.atomic.AtomicLong();

    // Forge also allows integrations to call Ingredient.invalidateAll() outside a tags event.
    // Observe the same generation without touching a real recipe or exposing Forge internals.
    private static final class Generation extends Ingredient {
        private Generation() {
            super(java.util.stream.Stream.empty());
            markValid();
        }
    }

    private static volatile Generation generation = new Generation();

    public static long matchRevision() {
        if (generation.checkInvalidation()) {
            synchronized (RecipeIngredientSync.class) {
                if (generation.checkInvalidation()) {
                    Generation current = new Generation();
                    invalidateMatches();
                    generation = current;
                }
            }
        }
        return REVISION.get();
    }

    public static void invalidateMatches() {
        REVISION.incrementAndGet();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tagsUpdated(TagsUpdatedEvent event) {
        if (event.shouldUpdateStaticData()) {
            Ingredient.invalidateAll();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeDatapackSync(OnDatapackSyncEvent event) {
        prepare(event.getPlayerList().getServer().getRecipeManager().getRecipes());
    }

    public static void prepare(Iterable<? extends Recipe<?>> recipes) {
        for (Recipe<?> recipe : recipes) {
            for (Ingredient ingredient : recipe.getIngredients()) {
                refresh(ingredient);
            }
        }
    }

    public static void refresh(Ingredient ingredient) {
        // getStackingIds() marks the ingredient valid using Forge's public API.
        // Check first: its null-cache branch otherwise skips checkInvalidation()
        // and can mark an old getItems() expansion valid without clearing it.
        if (ingredient.checkInvalidation()) {
            ingredient.getStackingIds();
        }
    }
}
