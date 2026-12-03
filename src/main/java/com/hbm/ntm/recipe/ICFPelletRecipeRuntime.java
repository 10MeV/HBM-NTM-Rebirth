package com.hbm.ntm.recipe;

import com.hbm.ntm.item.ICFPelletItem;
import com.hbm.ntm.item.ICFPelletItem.FuelType;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FluidIconItem;
import java.util.EnumMap;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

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
        for (int first = 0; first < fuels.length; first++) {
            for (int second = first + 1; second < fuels.length; second++) {
                recipes.add(new DisplayPellet(fuels[first], fuels[second], false,
                        List.copyOf(inputs.get(fuels[first])), List.copyOf(inputs.get(fuels[second]))));
                recipes.add(new DisplayPellet(fuels[first], fuels[second], true,
                        List.copyOf(inputs.get(fuels[first])), List.copyOf(inputs.get(fuels[second]))));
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
