package com.hbm.ntm.menu;

import com.hbm.ntm.blockentity.ArcWelderBlockEntity;
import com.hbm.ntm.blockentity.AssemblyMachineBlockEntity;
import com.hbm.ntm.blockentity.BlastFurnaceBlockEntity;
import com.hbm.ntm.blockentity.ChemicalPlantBlockEntity;
import com.hbm.ntm.blockentity.ElectrolyserBlockEntity;
import com.hbm.ntm.blockentity.FusionPlasmaForgeBlockEntity;
import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.blockentity.LiquefactorBlockEntity;
import com.hbm.ntm.blockentity.MixerBlockEntity;
import com.hbm.ntm.blockentity.ProcessingMachineBlockEntity;
import com.hbm.ntm.blockentity.PyroOvenBlockEntity;
import com.hbm.ntm.blockentity.RotaryFurnaceBlockEntity;
import com.hbm.ntm.blockentity.ShredderBlockEntity;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.recipe.BlastFurnaceRecipe;
import com.hbm.ntm.recipe.AmmoPressRecipe;
import com.hbm.ntm.recipe.ElectrolyserMetalRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipe.Machine;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.LiquefactionRecipe;
import com.hbm.ntm.recipe.MixerRecipe;
import com.hbm.ntm.recipe.PyroOvenRecipe;
import com.hbm.ntm.recipe.RotaryFurnaceRecipe;
import java.util.List;
import java.util.ArrayList;
import java.util.stream.IntStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** Resolve physical inputs from the current recipe. Fluids, blueprints and service slots stay in place. */
public interface IndustrialRecipeTransfer extends RecipeTransferMenu {
    @Override
    default ResourceLocation transferAction() {
        return HbmNetworkActions.INDUSTRIAL_TRANSFER;
    }

    @Override
    default Result fillRecipe(Player player, CompoundTag request, boolean commit) {
        if (player.isSpectator() || !(this instanceof AbstractContainerMenu menu)) return Result.UNAVAILABLE;
        var recipe = RecipeTransferMenu.currentRecipe(player, request);
        boolean max = request.getBoolean("Max");
        if (menu instanceof AmmoPressMenu press && recipe instanceof AmmoPressRecipe ammo) {
            // The NEI-style display omits empty cells; the machine uses a fixed 3x3 grid.
            // Preserve the explicit selector and reserve a complete counted batch.
            if (press.getBlockEntity().getSelectedRecipe() != ammo) return Result.UNAVAILABLE;
            var inputs = new ArrayList<com.hbm.ntm.recipe.HbmIngredient>();
            var slots = new ArrayList<Integer>();
            for (int slot = 0; slot < AmmoPressRecipe.INPUT_SLOTS; slot++) {
                if (ammo.input(slot) == null) {
                    if (menu.getSlot(slot).hasItem()) return Result.OCCUPIED;
                } else {
                    inputs.add(ammo.input(slot));
                    slots.add(slot);
                }
            }
            return CountedRecipeTransfer.fill(menu, inputs, slots.stream().mapToInt(Integer::intValue).toArray(),
                    player, max, commit);
        }
        if (recipe instanceof GenericMachineRecipe generic) {
            if (menu instanceof ArcWelderMenu && generic.getMachine() == Machine.ARC_WELDER
                    && generic.getItemOutputEntries().size() == 1 && generic.getPools().isEmpty()) {
                return CountedRecipeTransfer.fillGroups(menu, player, max, commit,
                        new CountedRecipeTransfer.Group(ArcWelderBlockEntity.SLOT_INPUT_0,
                                ArcWelderBlockEntity.SLOT_OUTPUT, generic.getItemInputs()));
            }
            return fillSelected(menu, generic, player, max, commit);
        }
        if (menu instanceof RotaryFurnaceMenu && recipe instanceof RotaryFurnaceRecipe rotary) {
            return CountedRecipeTransfer.fillGroups(menu, player, max, commit,
                    new CountedRecipeTransfer.Group(RotaryFurnaceBlockEntity.SLOT_INPUT_0,
                            RotaryFurnaceBlockEntity.SLOT_FLUID_ID, rotary.inputs()));
        }
        if (menu instanceof BlastFurnaceMenu && recipe instanceof BlastFurnaceRecipe blast) {
            return CountedRecipeTransfer.fillGroups(menu, player, max, commit,
                    new CountedRecipeTransfer.Group(BlastFurnaceBlockEntity.SLOT_INPUT_1,
                            BlastFurnaceBlockEntity.SLOT_OUTPUT_1, blast.inputs()));
        }
        if (menu instanceof ProcessingMachineMenu processing && recipe instanceof ItemProcessingRecipe item
                && processing.getBlockEntity().kind() == ProcessingMachineBlockEntity.Kind.CRYSTALLIZER
                && item.machine() == ItemProcessingRecipe.Machine.CRYSTALLIZER) {
            return CountedRecipeTransfer.fill(menu, List.of(item.input()), new int[]{0}, player, max, commit);
        }
        if (menu instanceof ShredderMenu && recipe instanceof ItemProcessingRecipe item
                && item.machine() == ItemProcessingRecipe.Machine.SHREDDER) {
            // Each slot runs independently. Complete a partial batch or fill one empty slot.
            int free = -1;
            Result result = Result.OCCUPIED;
            for (int i = ShredderBlockEntity.SLOT_INPUT_START; i <= ShredderBlockEntity.SLOT_INPUT_END; i++) {
                var slot = menu.getSlot(i);
                if (!slot.isActive()) continue;
                if (!slot.hasItem()) {
                    if (free < 0) free = i;
                } else if (slot.getItem().getCount() < item.input().count() && item.input().test(slot.getItem(), true)) {
                    result = CountedRecipeTransfer.fill(menu, List.of(item.input()), new int[]{i}, player, max, commit);
                    if (result == Result.READY) return result;
                }
            }
            return free < 0 ? result : CountedRecipeTransfer.fill(menu, List.of(item.input()),
                    new int[]{free}, player, max, commit);
        }
        if (menu instanceof MixerMenu && recipe instanceof MixerRecipe mixer && mixer.solidInput().isPresent()) {
            return CountedRecipeTransfer.fill(menu, List.of(mixer.solidInput().get()),
                    new int[]{MixerBlockEntity.SLOT_SOLID_INPUT}, player, max, commit);
        }
        if (menu instanceof PyroOvenMenu && recipe instanceof PyroOvenRecipe pyro && pyro.inputItem().isPresent()) {
            return CountedRecipeTransfer.fill(menu, List.of(pyro.inputItem().get()),
                    new int[]{PyroOvenBlockEntity.SLOT_INPUT}, player, max, commit);
        }
        if (menu instanceof LiquefactorMenu && recipe instanceof LiquefactionRecipe liquid) {
            return CountedRecipeTransfer.fill(menu, List.of(liquid.input()),
                    new int[]{LiquefactorBlockEntity.SLOT_INPUT}, player, max, commit);
        }
        if (menu instanceof ElectrolyserMenu && recipe instanceof ElectrolyserMetalRecipe metal) {
            // Independent input on both pages. A page change would discard fluid buffers.
            return CountedRecipeTransfer.fill(menu, List.of(metal.input()),
                    new int[]{ElectrolyserBlockEntity.SLOT_METAL_INPUT}, player, max, commit);
        }
        return Result.UNAVAILABLE;
    }

    private static Result fillSelected(AbstractContainerMenu menu, GenericMachineRecipe recipe, Player player,
                                       boolean max, boolean commit) {
        GenericMachineRecipe selected;
        int start;
        if (menu instanceof AssemblyMachineMenu assembly && recipe.getMachine() == Machine.ASSEMBLY_MACHINE) {
            selected = assembly.getBlockEntity().getSelectedRecipeDefinition();
            start = AssemblyMachineBlockEntity.SLOT_INPUT_START;
        } else if (menu instanceof ChemicalPlantMenu plant && recipe.getMachine() == Machine.CHEMICAL_PLANT) {
            selected = plant.getBlockEntity().getSelectedRecipeDefinition();
            start = ChemicalPlantBlockEntity.SLOT_ITEM_INPUT_START;
        } else if (menu instanceof PrecassMenu precass && recipe.getMachine() == Machine.PRECASS) {
            selected = precass.getBlockEntity().getSelectedRecipeDefinition();
            start = LegacyGenericSelectorMachineBlockEntity.SLOT_UPGRADE_END + 1;
        } else if (menu instanceof FusionPlasmaForgeMenu forge && recipe.getMachine() == Machine.PLASMA_FORGE) {
            selected = forge.getBlockEntity().getSelectedRecipeDefinition();
            start = FusionPlasmaForgeBlockEntity.SLOT_INPUT_START;
        } else return Result.UNAVAILABLE;

        // All four menus keep the blueprint in slot 1. Never change the selection during transfer.
        var blueprint = menu.getSlot(1).getItem();
        var inputs = recipe.getItemInputs();
        if (selected == null || inputs.isEmpty() || inputs.size() > recipe.getMachine().inputItemLimit()
                || !GenericMachineRecipeSelector.isAllowedByBlueprint(selected, blueprint)
                || !GenericMachineRecipeSelector.isAllowedByBlueprint(recipe, blueprint)) return Result.UNAVAILABLE;
        int[] slots = IntStream.range(start, start + inputs.size()).toArray();
        return CountedRecipeTransfer.fill(menu, inputs, slots, player, max, commit, first -> selected == recipe
                || GenericMachineRecipeRuntime.findAutoSwitchRecipe(player.level(), recipe.getMachine(),
                        selected, first, blueprint) == recipe);
    }
}
