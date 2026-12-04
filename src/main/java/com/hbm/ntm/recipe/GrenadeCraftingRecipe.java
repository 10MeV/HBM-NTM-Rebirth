package com.hbm.ntm.recipe;

import com.hbm.ntm.item.UniversalGrenadeItem;
import com.hbm.ntm.item.UniversalGrenadeItem.Extra;
import com.hbm.ntm.item.UniversalGrenadeItem.Filling;
import com.hbm.ntm.item.UniversalGrenadeItem.Fuze;
import com.hbm.ntm.item.UniversalGrenadeItem.Shell;
import com.hbm.ntm.registry.ModItems;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class GrenadeCraftingRecipe extends CustomRecipe {
    private final Set<Extra> excludedExtras;

    public GrenadeCraftingRecipe(ResourceLocation id, CraftingBookCategory category) {
        this(id, category, Set.of());
    }

    public GrenadeCraftingRecipe(ResourceLocation id, CraftingBookCategory category, Set<Extra> excludedExtras) {
        super(id, category);
        this.excludedExtras = Set.copyOf(excludedExtras);
    }

    public boolean allowsExtra(Extra extra) {
        return extra == null || !excludedExtras.contains(extra);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return !assemble(container, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        Shell shell = null;
        Filling filling = null;
        Fuze fuze = null;
        Extra extra = null;
        int itemCount = 0;

        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            itemCount++;
            if (itemCount > 4) {
                return ItemStack.EMPTY;
            }

            Item item = stack.getItem();
            Shell shellPart = UniversalGrenadeItem.shellFromItem(item);
            if (shellPart != null) {
                if (shell != null) {
                    return ItemStack.EMPTY;
                }
                shell = shellPart;
                continue;
            }

            Filling fillingPart = UniversalGrenadeItem.fillingFromItem(item);
            if (fillingPart != null) {
                if (filling != null) {
                    return ItemStack.EMPTY;
                }
                filling = fillingPart;
                continue;
            }

            Fuze fuzePart = UniversalGrenadeItem.fuzeFromItem(item);
            if (fuzePart != null) {
                if (fuze != null) {
                    return ItemStack.EMPTY;
                }
                fuze = fuzePart;
                continue;
            }

            Extra extraPart = UniversalGrenadeItem.extraFromItem(item);
            if (extraPart != null) {
                if (extra != null) {
                    return ItemStack.EMPTY;
                }
                extra = extraPart;
                continue;
            }

            return ItemStack.EMPTY;
        }

        if (shell == null || filling == null || fuze == null || !filling.compatible(shell)
                || !allowsExtra(extra)) {
            return ItemStack.EMPTY;
        }
        return UniversalGrenadeItem.make(shell, filling, fuze, extra);
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        // GrenadeCraftingHandler#getRecipeOutput exposes the default grenade;
        // the actual crafted stack still comes from the components in assemble.
        return new ItemStack(ModItems.GRENADE_UNIVERSAL.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.GRENADE_CRAFTING.get();
    }

    public static final class Serializer implements RecipeSerializer<GrenadeCraftingRecipe> {
        @Override
        public GrenadeCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
            CraftingBookCategory category = CraftingBookCategory.valueOf(
                    GsonHelper.getAsString(json, "category", "misc").toUpperCase(Locale.ROOT));
            Set<Extra> excluded = EnumSet.noneOf(Extra.class);
            if (json.has("excluded_extras")) {
                for (JsonElement element : GsonHelper.getAsJsonArray(json, "excluded_extras")) {
                    excluded.add(Extra.valueOf(element.getAsString().toUpperCase(Locale.ROOT)));
                }
            }
            return new GrenadeCraftingRecipe(id, category, excluded);
        }

        @Override
        public GrenadeCraftingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            CraftingBookCategory category = buffer.readEnum(CraftingBookCategory.class);
            Set<Extra> excluded = Set.copyOf(buffer.readList(input -> input.readEnum(Extra.class)));
            return new GrenadeCraftingRecipe(id, category, excluded);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, GrenadeCraftingRecipe recipe) {
            buffer.writeEnum(recipe.category());
            buffer.writeCollection(recipe.excludedExtras, (output, extra) -> output.writeEnum(extra));
        }
    }
}
