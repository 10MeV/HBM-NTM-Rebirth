package com.hbm.ntm.recipe;

import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.ICFPelletItem;
import com.hbm.ntm.item.ICFPelletItem.FuelType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

public final class ICFPelletRecipeRuntime {
    private ICFPelletRecipeRuntime() {
    }

    public static List<DisplayPellet> displayPellets() {
        List<DisplayPellet> recipes = new ArrayList<>();
        EnumMap<FuelType, List<ItemStack>> inputs = new EnumMap<>(FuelType.class);
        for (FuelType fuel : FuelType.values()) {
            inputs.put(fuel, new ArrayList<>());
        }
        for (var fluid : HbmFluids.all()) {
            FuelType fuel = ICFPelletItem.fuelFromFluid(fluid);
            if (fuel != null) {
                inputs.get(fuel).add(FluidIconItem.make(fluid, 1000));
            }
        }
        // Use the same material/ingot contract as the press, including tag-backed ingots.
        for (var item : ForgeRegistries.ITEMS) {
            ItemStack stack = new ItemStack(item);
            FuelType fuel = ICFPelletItem.fuelFromItem(stack);
            if (fuel != null) {
                inputs.get(fuel).add(stack);
            }
        }
        FuelType[] fuels = FuelType.values();
        inputs.replaceAll((fuel, stacks) -> List.copyOf(stacks));
        // The two press feeds are ordered. JEI's subtype key includes both
        // positions, so a pellet made in reverse order needs its own recipe.
        for (FuelType first : fuels) {
            for (FuelType second : fuels) {
                if (first == second || inputs.get(first).isEmpty() || inputs.get(second).isEmpty()) {
                    continue;
                }
                recipes.add(new DisplayPellet(first, second, false, inputs.get(first), inputs.get(second)));
                recipes.add(new DisplayPellet(first, second, true, inputs.get(first), inputs.get(second)));
            }
        }
        return List.copyOf(recipes);
    }

    public record DisplayPellet(FuelType first, FuelType second, boolean muon,
            List<ItemStack> firstInputs, List<ItemStack> secondInputs) {
        public ItemStack output() {
            return ICFPelletItem.setup(first, second, muon);
        }

        public long maxDepletion() {
            return ICFPelletItem.getMaxDepletion(output());
        }

        public long fusingDifficulty() {
            return ICFPelletItem.getFusingDifficulty(output());
        }

        public double reactionMultiplier() {
            ItemStack stack = output();
            long heat = 1_000_000L;
            return ICFPelletItem.react(stack, heat) / (double) heat;
        }
    }
}
