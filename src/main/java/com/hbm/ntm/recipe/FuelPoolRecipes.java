package com.hbm.ntm.recipe;

import com.hbm.ntm.item.DepletedFuelItem;
import com.hbm.ntm.item.RBMKFuelRodItem;
import com.hbm.ntm.neutron.RBMKFuelRodRegistry;
import com.hbm.ntm.neutron.RBMKFuelRodState;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

public final class FuelPoolRecipes {
    private static final Comparator<FuelPoolRecipe> RECIPE_ORDER =
            Comparator.comparingInt(FuelPoolRecipe::sourceOrder)
                    .thenComparing(recipe -> recipe.getId().toString());
    private static final RecipeSnapshot<List<FuelPoolRecipe>> RECIPES =
            RecipeSnapshot.ordered(() -> ModRecipes.FUEL_POOL.type().get(), RECIPE_ORDER);
    private static final StackRecipeCache<Optional<FuelPoolRecipe>> LOOKUPS =
            new StackRecipeCache<>(() -> ModRecipes.FUEL_POOL.type().get(), (level, stack) ->
                    Optional.ofNullable(findRecipe(RECIPES.get(level.getRecipeManager()), stack)));

    // The same two metadata states are used by datagen, legacy stack mapping
    // and the no-level catalogue. Runtime recipes still come from the level.
    public static final List<String> LEGACY_DEPLETED_WASTE_ITEMS = List.of(
            "waste_natural_uranium",
            "waste_uranium",
            "waste_thorium",
            "waste_mox",
            "waste_plutonium",
            "waste_u233",
            "waste_u235",
            "waste_schrabidium",
            "waste_zfb_mox",
            "waste_plate_u233",
            "waste_plate_u235",
            "waste_plate_mox",
            "waste_plate_pu239",
            "waste_plate_sa326",
            "waste_plate_ra226be",
            "waste_plate_pu238be");

    private FuelPoolRecipes() {
    }

    public static boolean isInput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (isHotLegacyWaste(stack)) {
            return true;
        }
        return pwrOutput(stack.getItem()) != null;
    }

    public static boolean isInput(Level level, ItemStack stack) {
        return level == null ? isInput(stack) : findRecipe(level, stack) != null;
    }

    public static ItemStack cool(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (isHotLegacyWaste(stack)) {
            return DepletedFuelItem.stack(stack.getItem(), DepletedFuelItem.COLD_DAMAGE);
        }
        Item output = pwrOutput(stack.getItem());
        return output == null ? ItemStack.EMPTY : new ItemStack(output, 1);
    }

    public static ItemStack cool(Level level, ItemStack stack) {
        if (level == null) {
            return cool(stack);
        }
        FuelPoolRecipe recipe = findRecipe(level, stack);
        return recipe == null ? ItemStack.EMPTY : recipe.cool();
    }

    public static boolean canExtract(ItemStack stack) {
        return canExtract(null, stack);
    }

    public static boolean canExtract(@Nullable Level level, ItemStack stack) {
        if (stack.getItem() instanceof RBMKFuelRodItem) {
            var heat = new RBMKFuelRodState();
            heat.loadHeat(stack.getTag());
            return RBMKFuelRodRegistry.isColdForCrafting(heat);
        }
        return !stack.isEmpty() && !isInput(level, stack);
    }

    public static Map<Item, Item> recipes() {
        Map<Item, Item> recipes = new LinkedHashMap<>();
        int count = Math.min(ModItems.PWR_FUEL_HOT_ITEMS.size(), ModItems.PWR_FUEL_DEPLETED_ITEMS.size());
        for (int i = 0; i < count; i++) {
            recipes.put(ModItems.PWR_FUEL_HOT_ITEMS.get(i).get(), ModItems.PWR_FUEL_DEPLETED_ITEMS.get(i).get());
        }
        return Collections.unmodifiableMap(recipes);
    }

    public static List<DisplayRecipe> displayRecipes() {
        List<DisplayRecipe> display = new ArrayList<>();
        for (String name : LEGACY_DEPLETED_WASTE_ITEMS) {
            RegistryObject<Item> item = ModItems.legacyItem(name);
            if (item != null) {
                display.add(new DisplayRecipe(
                        DepletedFuelItem.stack(item.get(), DepletedFuelItem.HOT_DAMAGE),
                        DepletedFuelItem.stack(item.get(), DepletedFuelItem.COLD_DAMAGE)));
            }
        }
        recipes().forEach((input, output) -> display.add(new DisplayRecipe(new ItemStack(input), new ItemStack(output))));
        appendRodCoolingDisplays(display);
        return List.copyOf(display);
    }

    public static List<DisplayRecipe> displayRecipes(Level level) {
        if (level == null) {
            return displayRecipes();
        }
        List<DisplayRecipe> display = new ArrayList<>();
        var recipes = RECIPES.get(level.getRecipeManager());
        for (FuelPoolRecipe recipe : recipes) {
            for (ItemStack input : recipe.input().displayStacks()) {
                // The drum processes one item per slot. Do not advertise a
                // shadowed mapping, or a fixed replacement for an RBMK rod.
                if (findRecipe(recipes, input) == recipe) {
                    display.add(new DisplayRecipe(input.copyWithCount(1), recipe.cool(), recipe.getId()));
                }
            }
        }
        appendRodCoolingDisplays(display);
        return List.copyOf(display);
    }

    private static void appendRodCoolingDisplays(List<DisplayRecipe> display) {
        // FuelPoolRecipes' old ComparableStackHeat entries describe WasteDrum's
        // continuous RBMK cooling branch; they are not inventory replacements.
        for (RBMKFuelRodRegistry.Entry entry : RBMKFuelRodRegistry.craftable()) {
            RegistryObject<Item> registered = ModItems.legacyItem(entry.legacyRodId());
            if (registered == null || !registered.isPresent()
                    || !(registered.get() instanceof RBMKFuelRodItem rod)) {
                continue;
            }
            ItemStack output = new ItemStack(rod);
            RBMKFuelRodState example = RBMKFuelRodRegistry.planCoolingPoolOutput(entry.legacyRodId()).outputState();
            rod.setState(output, example);
            ItemStack input = new ItemStack(rod);
            example.setCoreHeat(100.0D);
            example.setHullHeat(RBMKFuelRodRegistry.COLD_CRAFTING_HEAT_LIMIT);
            rod.setState(input, example);
            display.add(new DisplayRecipe(input, output));
        }
    }

    @Nullable
    public static FuelPoolRecipe findRecipe(Level level, ItemStack stack) {
        return level == null || stack.isEmpty() ? null
                : LOOKUPS.get(level, stack).orElse(null);
    }

    @Nullable
    private static FuelPoolRecipe findRecipe(List<FuelPoolRecipe> recipes, ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof RBMKFuelRodItem) {
            return null;
        }
        FuelPoolRecipe best = null;
        for (FuelPoolRecipe recipe : recipes) {
            if ((best == null || RECIPE_ORDER.compare(recipe, best) < 0) && recipe.matches(stack)) {
                best = recipe;
            }
        }
        return best;
    }

    private static boolean isHotLegacyWaste(ItemStack stack) {
        return stack.getItem() instanceof DepletedFuelItem
                && stack.getDamageValue() == DepletedFuelItem.HOT_DAMAGE
                && isLegacyDepletedWaste(stack.getItem());
    }

    private static boolean isLegacyDepletedWaste(Item item) {
        for (String name : LEGACY_DEPLETED_WASTE_ITEMS) {
            RegistryObject<Item> registered = ModItems.legacyItem(name);
            if (registered != null && registered.get() == item) {
                return true;
            }
        }
        return false;
    }

    private static Item pwrOutput(Item item) {
        int count = Math.min(ModItems.PWR_FUEL_HOT_ITEMS.size(), ModItems.PWR_FUEL_DEPLETED_ITEMS.size());
        for (int i = 0; i < count; i++) {
            if (ModItems.PWR_FUEL_HOT_ITEMS.get(i).get() == item) {
                return ModItems.PWR_FUEL_DEPLETED_ITEMS.get(i).get();
            }
        }
        return null;
    }

    public record DisplayRecipe(ItemStack input, ItemStack output, @Nullable ResourceLocation recipeId) {
        public DisplayRecipe(ItemStack input, ItemStack output) {
            this(input, output, null);
        }
    }
}
