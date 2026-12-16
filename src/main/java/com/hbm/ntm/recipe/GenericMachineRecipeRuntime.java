package com.hbm.ntm.recipe;

import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidRecipeIO;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.util.HbmInventoryUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class GenericMachineRecipeRuntime {
    public static final String NULL_RECIPE = "null";

    private GenericMachineRecipeRuntime() {
    }

    public static List<GenericMachineRecipe> recipes(Level level, GenericMachineRecipe.Machine machine) {
        return level.getRecipeManager().getAllRecipesFor(machine.type()).stream()
                .filter(recipe -> recipe.getMachine() == machine)
                .sorted(GenericMachineRecipe.LEGACY_ORDER)
                .toList();
    }

    public static Index index(Level level, GenericMachineRecipe.Machine machine) {
        return Index.build(recipes(level, machine));
    }

    public static Audit audit(Level level, GenericMachineRecipe.Machine machine) {
        return index(level, machine).audit();
    }

    public static List<String> recipeNames(Level level, GenericMachineRecipe.Machine machine) {
        return index(level, machine).recipeNames();
    }

    public static boolean hasRecipe(Level level, GenericMachineRecipe.Machine machine, String internalName) {
        return findByInternalName(level, machine, internalName) != null;
    }

    @Nullable
    public static GenericMachineRecipe findByInternalName(Level level, GenericMachineRecipe.Machine machine, String internalName) {
        if (internalName == null || internalName.isBlank() || NULL_RECIPE.equals(internalName)) {
            return null;
        }
        // A name lookup needs the first entry in LEGACY_ORDER, not the complete
        // blueprint/duplicate index. Keep stable-sort ties in manager order and
        // read a fresh recipe snapshot so reloads need no separate cache lifetime.
        GenericMachineRecipe selected = null;
        for (GenericMachineRecipe recipe : level.getRecipeManager().getAllRecipesFor(machine.type())) {
            if (recipe.getMachine() == machine && internalName.equals(recipe.getInternalName())
                    && (selected == null || GenericMachineRecipe.LEGACY_ORDER.compare(recipe, selected) < 0)) {
                selected = recipe;
            }
        }
        return selected;
    }

    public static List<GenericMachineRecipe> findByPool(Level level, GenericMachineRecipe.Machine machine, String pool) {
        if (pool == null || pool.isBlank()) {
            return List.of();
        }
        return index(level, machine).byPool().getOrDefault(pool, List.of());
    }

    public static List<GenericMachineRecipe> search(Level level, GenericMachineRecipe.Machine machine, String query) {
        return index(level, machine).recipes().stream()
                .filter(recipe -> recipe.matchesSearch(query))
                .toList();
    }

    @Nullable
    public static GenericMachineRecipe findAutoSwitchRecipe(Level level, GenericMachineRecipe.Machine machine,
            GenericMachineRecipe currentRecipe, ItemStack firstInput) {
        return findAutoSwitchRecipe(level, machine, currentRecipe, firstInput, null);
    }

    @Nullable
    public static GenericMachineRecipe findAutoSwitchRecipe(Level level, GenericMachineRecipe.Machine machine,
            GenericMachineRecipe currentRecipe, ItemStack firstInput, @Nullable ItemStack blueprint) {
        String group = currentRecipe.getAutoSwitchGroup();
        if (group == null || firstInput.isEmpty() || acceptsSwitchInput(currentRecipe, firstInput)) {
            return null;
        }
        // Selectors persist a name. A shadowed duplicate cannot be selected, and overlapping
        // alternatives must not bounce between two valid recipes every tick.
        return GenericMachineRecipeSelector.selectable(level, machine, blueprint)
                .filter(recipe -> !recipe.getInternalName().equals(currentRecipe.getInternalName()))
                .filter(recipe -> group.equals(recipe.getAutoSwitchGroup()))
                .filter(recipe -> acceptsSwitchInput(recipe, firstInput))
                .findFirst()
                .orElse(null);
    }

    private static boolean acceptsSwitchInput(GenericMachineRecipe recipe, ItemStack stack) {
        if (recipe.getItemInputs().isEmpty()) return false;
        HbmIngredient input = recipe.getItemInputs().get(0);
        return input.test(stack) || (stack.getCount() < input.count() && input.canAccumulateInSlot(stack));
    }

    public static boolean canProcess(GenericMachineRecipe recipe, ItemStackHandler items, int[] inputSlots, int[] outputSlots,
            List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks) {
        return hasInputs(recipe, items, inputSlots, inputTanks)
                && canFitItemOutputs(recipe, items, outputSlots)
                && canFitFluidOutputs(recipe, outputTanks);
    }

    public static boolean hasInputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] inputSlots,
            List<HbmFluidTank> inputTanks) {
        return hasItemInputs(recipe, items, inputSlots) && hasFluidInputs(recipe, inputTanks);
    }

    public static ProcessingResult update(Level level, GenericMachineRecipe.Machine machine, String selectedRecipe,
            double progress, ItemStack blueprint, HbmEnergyStorage energy, ItemStackHandler items, int[] inputSlots,
            int[] outputSlots, List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks,
            ProcessingFactors factors, boolean extraCondition, int defaultTankCapacity) {
        return update(level, machine, selectedRecipe, progress, blueprint, energy, items, inputSlots, outputSlots,
                inputTanks, outputTanks, factors, extraCondition, defaultTankCapacity, null);
    }

    public static ProcessingResult update(Level level, GenericMachineRecipe.Machine machine, String selectedRecipe,
            double progress, ItemStack blueprint, HbmEnergyStorage energy, ItemStackHandler items, int[] inputSlots,
            int[] outputSlots, List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks,
            ProcessingFactors factors, boolean extraCondition, int defaultTankCapacity,
            @Nullable net.minecraft.core.BlockPos machinePos) {
        GenericMachineRecipe recipe = findByInternalName(level, machine, selectedRecipe);
        if (recipe != null && !GenericMachineRecipeSelector.isAllowedByBlueprint(recipe, blueprint)) {
            return new ProcessingResult(NULL_RECIPE, 0.0D, false, true, null, false);
        }
        setupTanks(recipe, inputTanks, outputTanks, defaultTankCapacity);

        if (recipe == null) {
            return new ProcessingResult(normalize(selectedRecipe), 0.0D, false, false, null, false);
        }

        // Legacy ModuleMachineBase gates canProcess (including auto-switch) on cooling or ignition.
        GenericMachineRecipe switchedRecipe = extraCondition && inputSlots.length > 0
                ? findAutoSwitchRecipe(level, machine, recipe, items.getStackInSlot(inputSlots[0]), blueprint)
                : null;
        if (switchedRecipe != null) {
            setupTanks(switchedRecipe, inputTanks, outputTanks, defaultTankCapacity);
            return new ProcessingResult(switchedRecipe.getInternalName(), 0.0D, false, true, switchedRecipe, false);
        }

        boolean permitted = extraCondition && com.hbm.ntm.cleanroom.CleanroomRecipeRules.permits(level, machinePos, recipe);
        if (!permitted && progress > 0 && extraCondition && machinePos != null
                && com.hbm.ntm.cleanroom.CleanroomEnvironment.isRevalidating(level, machinePos)
                && level.getBlockState(machinePos).is(com.hbm.ntm.cleanroom.CleanroomEnvironment.READERS)
                && canProcess(recipe, items, inputSlots, outputSlots, inputTanks, outputTanks)
                && hasPower(energy, recipe, factors.powerMultiplier())) {
            return new ProcessingResult(recipe.getInternalName(), progress, false, false, recipe, false);
        }

        boolean canProcess = permitted
                && canProcess(recipe, items, inputSlots, outputSlots, inputTanks, outputTanks)
                && hasPower(energy, recipe, factors.powerMultiplier());
        if (!canProcess) {
            return new ProcessingResult(recipe.getInternalName(), 0.0D, false, progress != 0.0D, recipe, false);
        }

        energy.setPower(energy.getPower() - requiredPower(recipe, factors.powerMultiplier()));
        double nextProgress = progress + Math.min(factors.speedMultiplier() / recipe.getDuration(), 1.0D);
        if (recipe.exactDuration() && recipe.getDuration() > 0) {
            // Assembler speeds are thirds of a tick, optionally quartered by ROR or doubled in a factory.
            // Snap paid work to those units without changing the accumulation of legacy recipes.
            double units = recipe.getDuration() * 12.0D;
            nextProgress = Math.rint(nextProgress * units) / units;
        }
        boolean completed = false;
        if (nextProgress >= 1.0D) {
            previewRecipeFluidIoOrThrow(recipe, inputTanks, outputTanks);
            consumeItemInputs(recipe, items, inputSlots);
            produceItemOutputs(recipe, items, outputSlots);
            processRecipeFluidIoOrThrow(recipe, inputTanks, outputTanks);
            completed = true;
            if (canProcess(recipe, items, inputSlots, outputSlots, inputTanks, outputTanks)
                    && hasPower(energy, recipe, factors.powerMultiplier())) {
                nextProgress -= 1.0D;
            } else {
                nextProgress = 0.0D;
            }
        }

        return new ProcessingResult(recipe.getInternalName(), nextProgress, true, true, recipe, completed);
    }

    public static void setupTanks(@Nullable GenericMachineRecipe recipe, List<HbmFluidTank> inputTanks,
            List<HbmFluidTank> outputTanks, int defaultCapacity) {
        if (recipe != null) {
            HbmFluidRecipeIO.setupRecipeTanksChanged(
                    recipe.getFluidInputs(), recipe.getFluidOutputs(), inputTanks, outputTanks, defaultCapacity);
        }
    }

    public static HbmFluidRecipeIO.RecipeTankSetupReport setupTanksReport(@Nullable GenericMachineRecipe recipe,
            List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks, int defaultCapacity) {
        if (recipe == null) {
            return new HbmFluidRecipeIO.RecipeTankSetupReport(List.of(), List.of(), 0, 0);
        }
        return HbmFluidRecipeIO.setupRecipeTanks(
                recipe.getFluidInputs(), recipe.getFluidOutputs(), inputTanks, outputTanks, defaultCapacity);
    }

    public static boolean isItemValidForCurrentRecipe(GenericMachineRecipe recipe, GenericMachineRecipe.Machine machine,
            Level level, int slot, ItemStack stack, int[] inputSlots) {
        return isItemValidForCurrentRecipe(recipe, machine, level, slot, stack, inputSlots, null);
    }

    /** Recipe-only queries omit the blueprint. Live inventories pass their module's actual slot, even when empty. */
    public static boolean isItemValidForCurrentRecipe(GenericMachineRecipe recipe, GenericMachineRecipe.Machine machine,
            Level level, int slot, ItemStack stack, int[] inputSlots, @Nullable ItemStack blueprint) {
        if (recipe == null || recipe.getItemInputs().isEmpty() || stack.isEmpty()
                || blueprint != null && !GenericMachineRecipeSelector.isAllowedByBlueprint(recipe, blueprint)) {
            return false;
        }
        boolean inputSlot = false;
        for (int candidate : inputSlots) {
            if (candidate == slot) {
                inputSlot = true;
                break;
            }
        }
        if (!inputSlot) {
            return false;
        }
        List<HbmIngredient> inputs = recipe.getItemInputs();
        for (int i = 0; i < Math.min(inputSlots.length, inputs.size()); i++) {
            if (inputSlots[i] == slot && inputs.get(i).canAccumulateInSlot(stack)) {
                return true;
            }
        }
        if (recipe.getAutoSwitchGroup() == null || inputSlots.length == 0 || inputSlots[0] != slot) {
            return false;
        }
        return GenericMachineRecipeSelector.selectable(level, machine, blueprint)
                .filter(candidate -> recipe.getAutoSwitchGroup().equals(candidate.getAutoSwitchGroup()))
                .filter(candidate -> !candidate.getItemInputs().isEmpty())
                .anyMatch(candidate -> candidate.getItemInputs().get(0).canAccumulateInSlot(stack));
    }

    public static boolean isSlotClogged(GenericMachineRecipe recipe, GenericMachineRecipe.Machine machine, Level level,
            ItemStackHandler items, int slot, int[] inputSlots) {
        boolean inputSlot = false;
        for (int candidate : inputSlots) {
            if (candidate == slot) {
                inputSlot = true;
                break;
            }
        }
        if (!inputSlot) {
            return false;
        }
        ItemStack stack = items.getStackInSlot(slot);
        return !stack.isEmpty() && !isItemValidForCurrentRecipe(recipe, machine, level, slot, stack, inputSlots);
    }

    public static void consumeInputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] inputSlots,
            List<HbmFluidTank> inputTanks) {
        consumeItemInputs(recipe, items, inputSlots);
        List<HbmFluidStack> fluidInputs = recipe.getFluidInputs();
        if (!HbmFluidRecipeIO.consumeInputs(fluidInputs, inputTanks, false)) {
            throw new IllegalStateException("Generic machine fluid inputs no longer match after canProcess: " + recipe.getId());
        }
    }

    public static void produceOutputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] outputSlots,
            List<HbmFluidTank> outputTanks) {
        produceItemOutputs(recipe, items, outputSlots);

        List<HbmFluidStack> fluidOutputs = recipe.getFluidOutputs();
        if (!HbmFluidRecipeIO.produceOutputs(fluidOutputs, outputTanks, false)) {
            throw new IllegalStateException("Generic machine fluid output no longer fits after canProcess: " + recipe.getId());
        }
    }

    private static void consumeItemInputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] inputSlots) {
        ItemInputMatchPlan itemPlan = matchItemInputs(recipe, items, inputSlots);
        if (itemPlan == null) {
            throw new IllegalStateException("Generic machine inputs no longer match after canProcess: " + recipe.getId());
        }
        List<HbmIngredient> itemInputs = recipe.getItemInputs();
        int[] matchedSlots = itemPlan.matchedSlots();
        int itemCount = Math.min(itemInputs.size(), matchedSlots.length);
        for (int i = 0; i < itemCount; i++) {
            HbmInventoryUtil.consumeMatchedInput(items, matchedSlots[i], itemInputs.get(i).count());
        }
    }

    private static void processRecipeFluidIoOrThrow(GenericMachineRecipe recipe, List<HbmFluidTank> inputTanks,
            List<HbmFluidTank> outputTanks) {
        if (!HbmFluidRecipeIO.processRecipeIo(recipe.getFluidInputs(), recipe.getFluidOutputs(),
                inputTanks, outputTanks, false)) {
            throw new IllegalStateException("Generic machine fluid IO no longer matches after canProcess: " + recipe.getId());
        }
    }

    private static void previewRecipeFluidIoOrThrow(GenericMachineRecipe recipe, List<HbmFluidTank> inputTanks,
            List<HbmFluidTank> outputTanks) {
        if (!HbmFluidRecipeIO.canProcessRecipeIo(recipe.getFluidInputs(), recipe.getFluidOutputs(),
                inputTanks, outputTanks)) {
            throw new IllegalStateException("Generic machine fluid IO no longer matches before completion: " + recipe.getId());
        }
    }

    private static void produceItemOutputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] outputSlots) {
        List<ItemStack> itemOutputs = collapseItemOutputs(recipe, RandomSource.create());
        int itemCount = itemOutputs.size();
        if (itemCount > outputSlots.length) {
            throw new IllegalStateException("Generic machine output no longer fits after canProcess: " + recipe.getId());
        }
        for (int i = 0; i < itemCount; i++) {
            ItemStack output = itemOutputs.get(i);
            if (output.isEmpty()) {
                continue;
            }
            int outputSlot = outputSlots[i];
            ItemStack current = items.getStackInSlot(outputSlot);
            if (current.isEmpty()) {
                items.setStackInSlot(outputSlot, output.copy());
            } else if (isSameLegacyOutputStack(current, output)
                    && current.getCount() + output.getCount() <= Math.min(current.getMaxStackSize(), items.getSlotLimit(outputSlot))) {
                ItemStack merged = current.copy();
                merged.grow(output.getCount());
                items.setStackInSlot(outputSlot, merged);
            } else {
                throw new IllegalStateException("Generic machine output no longer fits after canProcess: " + recipe.getId());
            }
        }
    }

    public static List<ItemStack> collapseItemOutputs(GenericMachineRecipe recipe, RandomSource random) {
        return recipe.getItemOutputEntries().stream()
                .map(output -> output.collapse(random))
                .toList();
    }

    private static boolean isSameLegacyOutputStack(ItemStack current, ItemStack output) {
        // ModuleMachineBase compares legacy item + metadata and keeps existing output NBT.
        return com.hbm.ntm.util.LegacyPatternMatcher.matchesLegacyExact(current, output);
    }

    public static boolean hasItemInputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] inputSlots) {
        return matchItemInputs(recipe, items, inputSlots) != null;
    }

    @Nullable
    private static ItemInputMatchPlan matchItemInputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] inputSlots) {
        List<HbmIngredient> itemInputs = recipe.getItemInputs();
        if (itemInputs.size() > inputSlots.length) {
            return null;
        }
        int itemCount = itemInputs.size();
        if (recipe.getMachine() == GenericMachineRecipe.Machine.ARC_WELDER) {
            int[] slots = HbmIngredient.matchUnordered(itemInputs, inputSlots.length,
                    i -> items.getStackInSlot(inputSlots[i]));
            if (slots == null) {
                return null;
            }
            for (int i = 0; i < slots.length; i++) {
                slots[i] = inputSlots[slots[i]];
            }
            return new ItemInputMatchPlan(slots);
        }
        int[] matchedSlots = new int[itemCount];
        for (int i = 0; i < itemCount; i++) {
            int inputSlot = inputSlots[i];
            if (!itemInputs.get(i).test(items.getStackInSlot(inputSlot))) {
                return null;
            }
            matchedSlots[i] = inputSlot;
        }
        return new ItemInputMatchPlan(matchedSlots);
    }

    public static boolean hasPower(HbmEnergyStorage energy, GenericMachineRecipe recipe, double powerMultiplier) {
        if (powerMultiplier == 1.0D) {
            return energy.getPower() >= recipe.getPower();
        }
        // ModuleMachineBase checks the fractional cost before truncating the actual debit.
        return switch (recipe.getMachine()) {
            case ASSEMBLY_MACHINE, CHEMICAL_PLANT, PRECASS, PUREX -> energy.getPower() >= recipe.getPower() * powerMultiplier;
            default -> energy.getPower() >= requiredPower(recipe, powerMultiplier);
        };
    }

    private static long requiredPower(GenericMachineRecipe recipe, double powerMultiplier) {
        return requiredPower(recipe.getPower(), powerMultiplier);
    }

    public static long requiredPower(long basePower, double powerMultiplier) {
        return powerMultiplier == 1.0D ? basePower : (long) (basePower * powerMultiplier);
    }

    private static String normalize(String selectedRecipe) {
        return selectedRecipe == null || selectedRecipe.isBlank() ? NULL_RECIPE : selectedRecipe;
    }

    public record ProcessingFactors(double speedMultiplier, double powerMultiplier) {
        public static ProcessingFactors normal() {
            return new ProcessingFactors(1.0D, 1.0D);
        }
    }

    public record ProcessingResult(String selectedRecipe, double progress, boolean didProcess, boolean changed,
                                   @Nullable GenericMachineRecipe recipe, boolean completed) {
    }

    private static boolean hasFluidInputs(GenericMachineRecipe recipe, List<HbmFluidTank> inputTanks) {
        return HbmFluidRecipeIO.canConsumeInputs(recipe.getFluidInputs(), inputTanks);
    }

    private static boolean canFitItemOutputs(GenericMachineRecipe recipe, ItemStackHandler items, int[] outputSlots) {
        List<HbmItemOutput> outputs = recipe.getItemOutputEntries();
        if (outputs.size() > outputSlots.length) {
            return false;
        }
        for (int i = 0; i < outputs.size(); i++) {
            if (!HbmInventoryUtil.canFitLegacyModuleProduct(items, outputSlots[i], outputs.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean canFitFluidOutputs(GenericMachineRecipe recipe, List<HbmFluidTank> outputTanks) {
        return HbmFluidRecipeIO.canProduceOutputs(recipe.getFluidOutputs(), outputTanks);
    }

    public record Index(List<GenericMachineRecipe> recipes,
                        Map<String, GenericMachineRecipe> byInternalName,
                        Map<String, List<GenericMachineRecipe>> duplicates,
                        Map<String, List<GenericMachineRecipe>> byPool,
                        Map<LegacyBlueprintPools.Kind, List<GenericMachineRecipe>> byPoolKind) {
        private static Index build(List<GenericMachineRecipe> recipes) {
            Map<String, List<GenericMachineRecipe>> grouped = recipes.stream()
                    .collect(Collectors.groupingBy(GenericMachineRecipe::getInternalName, LinkedHashMap::new, Collectors.toList()));
            Map<String, GenericMachineRecipe> byName = new LinkedHashMap<>();
            Map<String, List<GenericMachineRecipe>> duplicates = new LinkedHashMap<>();
            for (Map.Entry<String, List<GenericMachineRecipe>> entry : grouped.entrySet()) {
                byName.put(entry.getKey(), entry.getValue().get(0));
                if (entry.getValue().size() > 1) {
                    duplicates.put(entry.getKey(), List.copyOf(entry.getValue()));
                }
            }

            Map<String, List<GenericMachineRecipe>> byPool = new LinkedHashMap<>();
            for (GenericMachineRecipe recipe : recipes) {
                for (String pool : recipe.getPools()) {
                    byPool.computeIfAbsent(pool, ignored -> new java.util.ArrayList<>()).add(recipe);
                }
            }
            byPool.replaceAll((pool, poolRecipes) -> List.copyOf(poolRecipes));
            Map<LegacyBlueprintPools.Kind, List<GenericMachineRecipe>> byPoolKind = new LinkedHashMap<>();
            for (GenericMachineRecipe recipe : recipes) {
                for (String pool : recipe.getPools()) {
                    byPoolKind.computeIfAbsent(LegacyBlueprintPools.kind(pool), ignored -> new java.util.ArrayList<>()).add(recipe);
                }
            }
            byPoolKind.replaceAll((kind, poolRecipes) -> List.copyOf(poolRecipes));
            return new Index(
                    List.copyOf(recipes),
                    Collections.unmodifiableMap(new LinkedHashMap<>(byName)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(duplicates)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(byPool)),
                    Collections.unmodifiableMap(new LinkedHashMap<>(byPoolKind)));
        }

        @Nullable
        public GenericMachineRecipe byInternalName(String internalName) {
            return byInternalName.get(internalName);
        }

        public List<String> recipeNames() {
            return List.copyOf(byInternalName.keySet());
        }

        public Audit audit() {
            List<GenericMachineRecipe> emptyOutputs = recipes.stream()
                    .filter(recipe -> recipe.getItemOutputs().isEmpty()
                            && recipe.getFluidOutputs().isEmpty()
                            && recipe.getExtraData().arcMaterialOutputs().isEmpty())
                    .toList();
            List<GenericMachineRecipe> emptyInputs = recipes.stream()
                    .filter(recipe -> recipe.getItemInputs().isEmpty() && recipe.getFluidInputs().isEmpty())
                    .toList();
            List<GenericMachineRecipe> invalidDurations = recipes.stream()
                    .filter(recipe -> recipe.getDuration() <= 0)
                    .toList();
            List<GenericMachineRecipe> invalidWeightedOutputs = recipes.stream()
                    .filter(GenericMachineRecipeRuntime::hasInvalidWeightedOutput)
                    .toList();
            List<GenericMachineRecipe> overLimit = recipes.stream()
                    .filter(GenericMachineRecipeRuntime::exceedsMachineLimits)
                    .toList();
            List<GenericMachineRecipe> oversizedItemInputs = recipes.stream()
                    .filter(GenericMachineRecipeRuntime::hasOversizedItemInput)
                    .toList();
            List<GenericMachineRecipe> unresolvedItemInputs = recipes.stream()
                    .filter(GenericMachineRecipeRuntime::hasUnresolvedItemInput)
                    .toList();
            List<UnresolvedItemInput> unresolvedItemInputDetails = new ArrayList<>();
            Map<String, UnresolvedInputGroup> unresolvedItemInputGroups = new LinkedHashMap<>();
            for (GenericMachineRecipe recipe : recipes) {
                List<HbmIngredient> inputs = recipe.getItemInputs();
                for (int slot = 0; slot < inputs.size(); slot++) {
                    HbmIngredient input = inputs.get(slot);
                    if (!input.unresolvedDisplayInput()) {
                        continue;
                    }
                    UnresolvedItemInput detail = new UnresolvedItemInput(recipe, slot, input);
                    unresolvedItemInputDetails.add(detail);
                    String key = input.diagnosticKey();
                    unresolvedItemInputGroups
                            .computeIfAbsent(key, ignored -> new UnresolvedInputGroup(key, input.diagnosticName(), new ArrayList<>()))
                            .entries()
                            .add(detail);
                }
            }
            unresolvedItemInputGroups.replaceAll((key, group) ->
                    new UnresolvedInputGroup(key, group.diagnosticName(), List.copyOf(group.entries())));
            return new Audit(duplicates, emptyInputs, emptyOutputs, invalidDurations, invalidWeightedOutputs,
                    overLimit, oversizedItemInputs, unresolvedItemInputs, List.copyOf(unresolvedItemInputDetails),
                    Collections.unmodifiableMap(new LinkedHashMap<>(unresolvedItemInputGroups)));
        }
    }

    public record Audit(Map<String, List<GenericMachineRecipe>> duplicateInternalNames,
                        List<GenericMachineRecipe> emptyInputs,
                        List<GenericMachineRecipe> emptyOutputs,
                        List<GenericMachineRecipe> invalidDurations,
                        List<GenericMachineRecipe> invalidWeightedOutputs,
                        List<GenericMachineRecipe> overLimit,
                        List<GenericMachineRecipe> oversizedItemInputs,
                        List<GenericMachineRecipe> unresolvedItemInputs,
                        List<UnresolvedItemInput> unresolvedItemInputDetails,
                        Map<String, UnresolvedInputGroup> unresolvedItemInputGroups) {
        public boolean hasProblems() {
            return !duplicateInternalNames.isEmpty()
                    || !emptyInputs.isEmpty()
                    || !emptyOutputs.isEmpty()
                    || !invalidDurations.isEmpty()
                    || !invalidWeightedOutputs.isEmpty()
                    || !overLimit.isEmpty()
                    || !oversizedItemInputs.isEmpty()
                    || !unresolvedItemInputs.isEmpty();
        }

        public int problemCount() {
            return duplicateInternalNames.values().stream().mapToInt(List::size).sum()
                    + emptyInputs.size()
                    + emptyOutputs.size()
                    + invalidDurations.size()
                    + invalidWeightedOutputs.size()
                    + overLimit.size()
                    + oversizedItemInputs.size()
                    + unresolvedItemInputs.size();
        }
    }

    public record UnresolvedItemInput(GenericMachineRecipe recipe, int inputIndex, HbmIngredient ingredient) {
    }

    public record UnresolvedInputGroup(String key, String diagnosticName, List<UnresolvedItemInput> entries) {
        public int recipeCount() {
            return entries.stream()
                    .map(entry -> entry.recipe().getId())
                    .collect(Collectors.toSet())
                    .size();
        }
    }

    private static boolean hasInvalidWeightedOutput(GenericMachineRecipe recipe) {
        for (HbmItemOutput output : recipe.getItemOutputEntries()) {
            if (!output.hasValidWeightedChoices()) {
                return true;
            }
        }
        return false;
    }

    private static boolean exceedsMachineLimits(GenericMachineRecipe recipe) {
        GenericMachineRecipe.Machine machine = recipe.getMachine();
        return recipe.getItemInputs().size() > machine.inputItemLimit()
                || recipe.requiredInputTanks() > machine.inputFluidLimit()
                || recipe.getItemOutputEntries().size() > machine.outputItemLimit()
                || recipe.getFluidOutputs().size() > machine.outputFluidLimit();
    }

    private static boolean hasOversizedItemInput(GenericMachineRecipe recipe) {
        return recipe.getItemInputs().stream().anyMatch(HbmIngredient::exceedsStackLimit);
    }

    private static boolean hasUnresolvedItemInput(GenericMachineRecipe recipe) {
        return recipe.getItemInputs().stream().anyMatch(HbmIngredient::unresolvedDisplayInput);
    }

    private record ItemInputMatchPlan(int[] matchedSlots) {
        private ItemInputMatchPlan {
            matchedSlots = matchedSlots.clone();
        }

        @Override
        public int[] matchedSlots() {
            return matchedSlots.clone();
        }
    }
}
