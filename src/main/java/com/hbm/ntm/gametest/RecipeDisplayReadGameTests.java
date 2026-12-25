package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.RecipeDisplayStacks;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeDisplayReadGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void displayTooltipsCannotMutateWorkbenchRecipeStacks(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        for (String path : List.of("armor/fau_plate", "watz/watz_pellet_mep", "parts/pellet_rtg",
                "tools/pipette", "armor/ncrpa_plate", "satellite/sat_designator", "tools/turret_chip",
                "armor/dieselsuit_plate", "armor_modules/neutrino_lens", "tools/elec_pickaxe")) {
            var recipe = helper.getLevel().getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID, path)).orElseThrow();
            var expected = recipe.getResultItem(access).copy();
            var original = recipe.getResultItem(access);
            original.getItem().appendHoverText(original, helper.getLevel(), new java.util.ArrayList<>(), TooltipFlag.NORMAL);
            check(ItemStack.matches(expected, recipe.getResultItem(access)), "recipe-book tooltip mutated shared result " + path);
            com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(original, new java.util.ArrayList<>());
            check(ItemStack.matches(expected, recipe.getResultItem(access)), "global hazard tooltip mutated shared result " + path);
            var preview = RecipeDisplayStacks.result(recipe, access);
            preview.getItem().appendHoverText(preview, helper.getLevel(), new java.util.ArrayList<>(), TooltipFlag.NORMAL);
            preview.getItem().isBarVisible(preview);
            check(ItemStack.matches(expected, recipe.getResultItem(access)), "tooltip mutated recipe output " + path);
            preview.getOrCreateTag().putBoolean("hbm_display_isolation_test", true);
            check(ItemStack.matches(expected, recipe.getResultItem(access)), "preview NBT aliases recipe " + path);
            var owned = recipe.getIngredients().stream().map(input -> java.util.Arrays.stream(input.getItems())
                    .map(stack -> stack.save(new CompoundTag()).toString()).toList()).toList();
            var inputs = RecipeDisplayStacks.inputs(recipe);
            for (var slot : inputs) for (var stack : slot) {
                if (!stack.isEmpty()) stack.getOrCreateTag().putBoolean("hbm_display_isolation_test", true);
            }
            var after = recipe.getIngredients().stream().map(input -> java.util.Arrays.stream(input.getItems())
                    .map(stack -> stack.save(new CompoundTag()).toString()).toList()).toList();
            check(owned.equals(after), "preview NBT aliases ingredient cache " + path);
        }
        helper.succeed();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
