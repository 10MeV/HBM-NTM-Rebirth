package com.hbm.ntm.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.BobMathUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class GenericMachineRecipe implements Recipe<Container>, com.hbm.ntm.cleanroom.CleanroomRecipeRequirement {
    public static final int UNSPECIFIED_SOURCE_ORDER = Integer.MAX_VALUE;
    public static final Comparator<GenericMachineRecipe> LEGACY_ORDER =
            Comparator.comparingInt(GenericMachineRecipe::getSourceOrder)
                    .thenComparing(recipe -> recipe.getId().toString());

    private final ResourceLocation id;
    private final Machine machine;
    private final String internalName;
    private final int duration;
    @Nullable private final String semiconductorDuration;
    @Nullable private final String semiconductorPower;
    private final long power;
    private final List<HbmIngredient> itemInputs;
    private final List<HbmFluidStack> fluidInputs;
    private final List<HbmItemOutput> itemOutputs;
    private final List<HbmFluidStack> fluidOutputs;
    private final List<String> pools;
    private final ItemStack icon;
    private final boolean customLocalization;
    private final GenericMachineRecipeExtraData extraData;
    @Nullable
    private final String autoSwitchGroup;
    @Nullable
    private final String nameWrapper;
    private final int sourceOrder;
    private boolean requiresCleanroom;
    private boolean exactDuration;
    private int minimumLightTier;
    private int ultrapureWaterPerTick;
    private int xenonPerTick;

    public boolean requiresCleanroom() { return requiresCleanroom; }
    public boolean exactDuration() { return exactDuration; }
    public int getMinimumLightTier() { return minimumLightTier; }
    public int getUltrapureWaterPerTick() { return ultrapureWaterPerTick; }
    public int getXenonPerTick() { return xenonPerTick; }
    int requiredInputTanks() {
        return fluidInputs.size() + (ultrapureWaterPerTick > 0 || xenonPerTick > 0 ? 1 : 0);
    }

    public GenericMachineRecipe(ResourceLocation id, Machine machine, String internalName, int duration, long power,
            List<HbmIngredient> itemInputs, List<HbmFluidStack> fluidInputs,
            List<HbmItemOutput> itemOutputs, List<HbmFluidStack> fluidOutputs,
            List<String> pools, ItemStack icon, boolean customLocalization,
            GenericMachineRecipeExtraData extraData, @Nullable String autoSwitchGroup, @Nullable String nameWrapper) {
        this(id, machine, internalName, duration, power, itemInputs, fluidInputs, itemOutputs, fluidOutputs,
                pools, icon, customLocalization, extraData, autoSwitchGroup, nameWrapper, UNSPECIFIED_SOURCE_ORDER);
    }

    public GenericMachineRecipe(ResourceLocation id, Machine machine, String internalName, int duration, long power,
            List<HbmIngredient> itemInputs, List<HbmFluidStack> fluidInputs,
            List<HbmItemOutput> itemOutputs, List<HbmFluidStack> fluidOutputs,
            List<String> pools, ItemStack icon, boolean customLocalization,
            GenericMachineRecipeExtraData extraData, @Nullable String autoSwitchGroup, @Nullable String nameWrapper,
            int sourceOrder) {
        this.id = id;
        this.machine = machine;
        this.internalName = internalName.isBlank() ? id.toString() : internalName;
        this.duration = Math.max(0, duration);
        this.semiconductorDuration = switch (machine) {
            case EUV_LITHOGRAPHY, SILICON_CRYSTAL_GROWER, WAFER_SAW, WAFER_DICER, ULTRAPURE_WATER_MACHINE ->
                    this.duration % 20 == 0 ? (this.duration / 20) + "s" : secondsLabel(this.duration);
            default -> null;
        };
        this.power = Math.max(0L, power);
        this.semiconductorPower = semiconductorDuration == null ? null : perSecondPowerLabel(this.power);
        this.itemInputs = List.copyOf(itemInputs);
        this.fluidInputs = List.copyOf(fluidInputs);
        this.itemOutputs = List.copyOf(itemOutputs);
        this.fluidOutputs = List.copyOf(fluidOutputs);
        this.pools = List.copyOf(pools);
        this.icon = icon == null ? ItemStack.EMPTY : icon.copy();
        this.customLocalization = customLocalization;
        this.extraData = extraData == null ? GenericMachineRecipeExtraData.EMPTY : extraData;
        this.autoSwitchGroup = autoSwitchGroup;
        this.nameWrapper = nameWrapper;
        this.sourceOrder = sourceOrder < 0 ? UNSPECIFIED_SOURCE_ORDER : sourceOrder;
    }

    public Machine getMachine() {
        return machine;
    }

    public String getInternalName() {
        return internalName;
    }

    public int getDuration() {
        return duration;
    }

    /** Preserve legacy JEI units for other machines. Processing and network data always use ticks. */
    public String getRecipeTimeLabel() {
        return semiconductorDuration != null ? semiconductorDuration : BobMathUtil.getShortNumber(duration) + " ticks";
    }

    public long getPower() {
        return power;
    }

    /** Display only. Recipes, packets and machines store and consume HE per tick. */
    public String getRecipePowerLabel() {
        return semiconductorPower != null ? semiconductorPower : BobMathUtil.getShortNumber(power) + "HE/t";
    }

    private static String perSecondPowerLabel(long perTick) {
        if (perTick > Long.MAX_VALUE / 20L) {
            return java.math.BigInteger.valueOf(perTick).multiply(java.math.BigInteger.valueOf(20)) + "HE/s";
        }
        String amount = BobMathUtil.getShortNumber(perTick * 20L);
        return amount.replaceFirst("\\.0(?=[kMGTPE]$)", "") + "HE/s";
    }

    public List<HbmIngredient> getItemInputs() {
        return itemInputs;
    }

    public List<List<ItemStack>> getDisplayItemInputs() {
        return itemInputs.stream()
                .map(HbmIngredient::displayStacks)
                .toList();
    }

    public List<HbmFluidStack> getFluidInputs() {
        return fluidInputs;
    }

    public List<ItemStack> getItemOutputs() {
        return itemOutputs.stream()
                .map(HbmItemOutput::representativeStack)
                .toList();
    }

    public List<HbmItemOutput> getItemOutputEntries() {
        return itemOutputs;
    }

    public List<List<ItemStack>> getDisplayItemOutputs() {
        return itemOutputs.stream()
                .map(HbmItemOutput::displayStacks)
                .toList();
    }

    public List<HbmFluidStack> getFluidOutputs() {
        return fluidOutputs;
    }

    public List<String> getPools() {
        return pools;
    }

    public GenericMachineRecipeExtraData getExtraData() {
        return extraData;
    }

    public int getSourceOrder() {
        return sourceOrder;
    }

    public ItemStack getIcon() {
        if (!icon.isEmpty()) {
            return icon.copy();
        }
        if (!itemOutputs.isEmpty()) {
            return itemOutputs.get(0).representativeStack();
        }
        if (!fluidOutputs.isEmpty()) {
            ItemStack fluidIcon = fluidIcon(fluidOutputs.get(0));
            if (!fluidIcon.isEmpty()) {
                return fluidIcon;
            }
        }
        return new ItemStack(ModItems.NOTHING.get());
    }

    private static ItemStack fluidIcon(HbmFluidStack fluid) {
        FluidType type = fluid.type();
        if (type == null || type == HbmFluids.NONE) {
            return ItemStack.EMPTY;
        }
        // GenericRecipe#getIcon uses ItemFluidIcon; container exceptions belong to the recipe's icon.
        return ModItems.FLUID_ICON.isPresent()
                ? FluidIconItem.make(type, Math.max(1, fluid.amount()), fluid.pressure()) : ItemStack.EMPTY;
    }

    public Component getDisplayName() {
        Component name = customLocalization
                ? Component.translatableWithFallback(internalName, getIcon().getHoverName().getString())
                : getIcon().getHoverName();
        if (nameWrapper != null) {
            return Component.translatableWithFallback(nameWrapper, "%s", name);
        }
        return name;
    }

    public List<Component> getDisplayLines() {
        return getDisplayLines(false);
    }

    public List<Component> getDisplayLines(boolean showInternalName) {
        List<Component> lines = new ArrayList<>();
        lines.add(getDisplayName().copy().withStyle(ChatFormatting.YELLOW));
        if (showInternalName) {
            lines.add(Component.translatable("text.hbm_ntm_rebirth.3deb516dbddd", getInternalName()).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (autoSwitchGroup != null) {
            addAutoSwitchLines(lines);
        }
        if (duration > 0) {
            lines.add(Component.translatable("gui.recipe.duration")
                    .append(Component.literal(": " + (semiconductorDuration != null ? semiconductorDuration : secondsLabel(duration))))
                    .withStyle(ChatFormatting.RED));
        }
        if (power > 0) {
            lines.add(Component.translatable("gui.recipe.consumption")
                    .append(Component.literal(": " + getRecipePowerLabel()))
                    .withStyle(ChatFormatting.RED));
        }
        addExtraDisplayLines(lines);
        if (requiresCleanroom) lines.add(Component.translatable("cleanroom.hbm_ntm_rebirth.required").withStyle(ChatFormatting.AQUA));
        if (minimumLightTier > 0) {
            lines.add(Component.literal("≥ ").append(ModItems.LITHOGRAPHY_LIGHT_SOURCES.get(minimumLightTier - 1).get().getDescription())
                    .withStyle(ChatFormatting.AQUA));
        }

        lines.add(Component.translatable("gui.recipe.input")
                .append(Component.literal(":")).withStyle(ChatFormatting.BOLD));
        for (HbmIngredient input : itemInputs) {
            lines.add(Component.literal("  ").append(inputDisplayName(input)).withStyle(ChatFormatting.GRAY));
        }
        if (ultrapureWaterPerTick > 0) {
            lines.add(Component.literal("  " + ultrapureWaterPerTick + "mB/t ")
                    .append(HbmFluids.ULTRAPURE_WATER.getDisplayName()).withStyle(ChatFormatting.BLUE));
        }
        if (xenonPerTick > 0) {
            lines.add(Component.literal("  " + xenonPerTick + "mB/t ")
                    .append(HbmFluids.XENON.getDisplayName()).withStyle(ChatFormatting.BLUE));
        }
        for (HbmFluidStack fluid : fluidInputs) {
            lines.add(Component.literal("  ").append(fluidDisplayName(fluid)).withStyle(ChatFormatting.BLUE));
        }

        lines.add(Component.translatable("gui.recipe.output")
                .append(Component.literal(":")).withStyle(ChatFormatting.BOLD));
        for (HbmItemOutput output : itemOutputs) {
            for (String label : output.displayLabels()) {
                lines.add(Component.literal("  " + label).withStyle(ChatFormatting.GRAY));
            }
        }
        for (HbmFluidStack fluid : fluidOutputs) {
            lines.add(Component.literal("  ").append(fluidDisplayName(fluid)).withStyle(ChatFormatting.BLUE));
        }
        for (MaterialStack stack : extraData.arcMaterialOutputs()) {
            lines.add(Component.literal("  ").append(materialDisplayName(stack)).withStyle(ChatFormatting.GOLD));
        }
        return List.copyOf(lines);
    }

    public boolean matchesSearch(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        return getDisplayName().getString().toLowerCase(Locale.US).contains(query.toLowerCase(Locale.US));
    }

    public boolean hasCustomLocalization() {
        return customLocalization;
    }

    private void addExtraDisplayLines(List<Component> lines) {
        extraData.plasmaForge().ifPresent(plasma -> lines.add(
                Component.translatable("gui.recipe.plasmaIn")
                        .append(Component.literal(": " + BobMathUtil.getShortNumber(plasma.ignitionTemp()) + "TU/t"))
                        .withStyle(ChatFormatting.LIGHT_PURPLE)));
        extraData.fusion().ifPresent(fusion -> {
            lines.add(Component.translatable("gui.recipe.fusionIn")
                    .append(Component.translatable("text.hbm_ntm_rebirth.3d84694c84ac", BobMathUtil.getShortNumber(fusion.ignitionTemp())))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            lines.add(Component.translatable("gui.recipe.fusionOut")
                    .append(Component.literal(": " + BobMathUtil.getShortNumber(fusion.outputTemp()) + "TU/t"))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            lines.add(Component.translatable("gui.recipe.fusionFlux")
                    .append(Component.translatable("text.hbm_ntm_rebirth.06ddfa415eb3", (int) (fusion.outputFlux() * 10.0D) / 10.0D))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        });
    }

    private void addAutoSwitchLines(List<Component> lines) {
        Component groupName = Component.translatable(autoSwitchGroup);
        String text = Component.translatable("autoswitch", groupName)
                .getString();
        for (String line : text.split("\\$")) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GOLD));
        }
    }

    @Nullable
    public String getAutoSwitchGroup() {
        return autoSwitchGroup;
    }

    @Nullable
    public String getNameWrapper() {
        return nameWrapper;
    }

    @Override
    public boolean matches(Container container, Level level) {
        return fluidInputs.isEmpty() && matchesItemInputs(container);
    }

    public boolean matchesItemInputs(Container container) {
        if (itemInputs.isEmpty() || itemInputs.size() > container.getContainerSize()) {
            return false;
        }
        for (int i = 0; i < itemInputs.size(); i++) {
            if (!itemInputs.get(i).test(container.getItem(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return itemOutputs.isEmpty() ? ItemStack.EMPTY : itemOutputs.get(0).representativeStack();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return itemOutputs.isEmpty() ? ItemStack.EMPTY : itemOutputs.get(0).representativeStack();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        itemInputs.forEach(input -> ingredients.add(input.ingredient()));
        return ingredients;
    }

    @Override
    public ItemStack getToastSymbol() {
        return switch (machine) {
            case ASSEMBLY_MACHINE -> new ItemStack(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get());
            case CHEMICAL_PLANT -> new ItemStack(ModBlocks.MACHINE_CHEMICAL_PLANT.get());
            case PUREX -> new ItemStack(ModBlocks.MACHINE_PUREX.get());
            case PRECASS -> new ItemStack(ModBlocks.MACHINE_PRECASS.get());
            case ARC_WELDER -> new ItemStack(ModBlocks.MACHINE_ARC_WELDER.get());
            case ARC_FURNACE -> new ItemStack(ModBlocks.MACHINE_ARC_FURNACE.get());
            case FUSION_REACTOR -> new ItemStack(ModBlocks.FUSION_TORUS.get());
            case PLASMA_FORGE -> new ItemStack(ModBlocks.FUSION_PLASMA_FORGE.get());
            case EUV_LITHOGRAPHY -> new ItemStack(ModBlocks.EUV_LITHOGRAPHY.get());
            case SILICON_CRYSTAL_GROWER -> new ItemStack(ModBlocks.SILICON_CRYSTAL_GROWER.get());
            case WAFER_SAW -> new ItemStack(ModBlocks.WAFER_SAW.get());
            case WAFER_DICER -> new ItemStack(ModBlocks.WAFER_DICER.get());
            case ULTRAPURE_WATER_MACHINE -> new ItemStack(ModBlocks.ULTRAPURE_WATER_MACHINE.get());
        };
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return machine.serializer();
    }

    @Override
    public RecipeType<?> getType() {
        return machine.type();
    }

    public enum Machine {
        // One wafer inlet and seven utility slots. The lamp and battery are equipment.
        EUV_LITHOGRAPHY(8, 2, 1, 2),
        CHEMICAL_PLANT(3, 3, 3, 3),
        ASSEMBLY_MACHINE(12, 1, 1, 1),
        PUREX(3, 3, 6, 1),
        PRECASS(9, 1, 9, 1),
        ARC_WELDER(3, 1, 1, 0),
        ARC_FURNACE(1, 0, 1, 0),
        FUSION_REACTOR(0, 3, 1, 11),
        PLASMA_FORGE(12, 1, 1, 0),
        SILICON_CRYSTAL_GROWER(4, 1, 1, 0),
        WAFER_SAW(1, 1, 9, 0),
        WAFER_DICER(1, 1, 9, 0),
        ULTRAPURE_WATER_MACHINE(1, 1, 0, 2);

        private final int inputItemLimit;
        private final int inputFluidLimit;
        private final int outputItemLimit;
        private final int outputFluidLimit;

        Machine(int inputItemLimit, int inputFluidLimit, int outputItemLimit, int outputFluidLimit) {
            this.inputItemLimit = inputItemLimit;
            this.inputFluidLimit = inputFluidLimit;
            this.outputItemLimit = outputItemLimit;
            this.outputFluidLimit = outputFluidLimit;
        }

        public int inputItemLimit() {
            return inputItemLimit;
        }

        public int inputFluidLimit() {
            return inputFluidLimit;
        }

        public int outputItemLimit() {
            return outputItemLimit;
        }

        public int outputFluidLimit() {
            return outputFluidLimit;
        }

        public ResourceLocation serializerId() {
            return switch (this) {
                case CHEMICAL_PLANT -> ModRecipes.CHEMICAL_PLANT.serializer().getId();
                case ASSEMBLY_MACHINE -> ModRecipes.ASSEMBLY_MACHINE.serializer().getId();
                case PUREX -> ModRecipes.PUREX.serializer().getId();
                case PRECASS -> ModRecipes.PRECASS.serializer().getId();
                case ARC_WELDER -> ModRecipes.ARC_WELDER.serializer().getId();
                case ARC_FURNACE -> ModRecipes.ARC_FURNACE.serializer().getId();
                case FUSION_REACTOR -> ModRecipes.FUSION_REACTOR.serializer().getId();
                case PLASMA_FORGE -> ModRecipes.PLASMA_FORGE.serializer().getId();
                case EUV_LITHOGRAPHY -> ModRecipes.EUV_LITHOGRAPHY.serializer().getId();
                case SILICON_CRYSTAL_GROWER -> ModRecipes.SILICON_CRYSTAL_GROWER.serializer().getId();
                case WAFER_SAW -> ModRecipes.WAFER_SAW.serializer().getId();
                case WAFER_DICER -> ModRecipes.WAFER_DICER.serializer().getId();
                case ULTRAPURE_WATER_MACHINE -> ModRecipes.ULTRAPURE_WATER_MACHINE.serializer().getId();
            };
        }

        public void validateRecipeLimits(ResourceLocation id, int itemInputs, int fluidInputs, int itemOutputs, int fluidOutputs) {
            validateLimit(id, "item inputs", itemInputs, inputItemLimit);
            validateLimit(id, "fluid inputs", fluidInputs, inputFluidLimit);
            validateLimit(id, "item outputs", itemOutputs, outputItemLimit);
            validateLimit(id, "fluid outputs", fluidOutputs, outputFluidLimit);
        }

        void validateRecipeLimits(ResourceLocation id, int itemInputs, int fluidInputs,
                                  List<HbmItemOutput> itemOutputs, int fluidOutputs) {
            validateRecipeLimits(id, itemInputs, fluidInputs, itemOutputs.size(), fluidOutputs);
            if (this != EUV_LITHOGRAPHY && this != SILICON_CRYSTAL_GROWER && this != WAFER_SAW && this != WAFER_DICER) {
                return;
            }
            // Each output occupies one physical slot and every alternative is synced as an ItemStack.
            for (int i = 0; i < itemOutputs.size(); i++) {
                HbmItemOutput output = itemOutputs.get(i);
                for (int j = 0; j < output.entries().size(); j++) {
                    ItemStack stack = output.entries().get(j).stack();
                    int limit = Math.min(64, stack.getMaxStackSize());
                    if (stack.getCount() > limit) {
                        String path = "output_items[" + i + "]" + (output.oneOf() ? ".entries[" + j + "]" : "") + ".count";
                        throw new JsonSyntaxException("HBM machine recipe " + id + " has " + path + " = " + stack.getCount()
                                + " above the stack limit " + limit + ". Reduce the count or split it across available output slots.");
                    }
                }
            }
        }

        public RecipeType<GenericMachineRecipe> type() {
            return switch (this) {
                case CHEMICAL_PLANT -> ModRecipes.CHEMICAL_PLANT.type().get();
                case ASSEMBLY_MACHINE -> ModRecipes.ASSEMBLY_MACHINE.type().get();
                case PUREX -> ModRecipes.PUREX.type().get();
                case PRECASS -> ModRecipes.PRECASS.type().get();
                case ARC_WELDER -> ModRecipes.ARC_WELDER.type().get();
                case ARC_FURNACE -> ModRecipes.ARC_FURNACE.type().get();
                case FUSION_REACTOR -> ModRecipes.FUSION_REACTOR.type().get();
                case PLASMA_FORGE -> ModRecipes.PLASMA_FORGE.type().get();
                case EUV_LITHOGRAPHY -> ModRecipes.EUV_LITHOGRAPHY.type().get();
                case SILICON_CRYSTAL_GROWER -> ModRecipes.SILICON_CRYSTAL_GROWER.type().get();
                case WAFER_SAW -> ModRecipes.WAFER_SAW.type().get();
                case WAFER_DICER -> ModRecipes.WAFER_DICER.type().get();
                case ULTRAPURE_WATER_MACHINE -> ModRecipes.ULTRAPURE_WATER_MACHINE.type().get();
            };
        }

        public RecipeSerializer<GenericMachineRecipe> serializer() {
            return switch (this) {
                case CHEMICAL_PLANT -> ModRecipes.CHEMICAL_PLANT.serializer().get();
                case ASSEMBLY_MACHINE -> ModRecipes.ASSEMBLY_MACHINE.serializer().get();
                case PUREX -> ModRecipes.PUREX.serializer().get();
                case PRECASS -> ModRecipes.PRECASS.serializer().get();
                case ARC_WELDER -> ModRecipes.ARC_WELDER.serializer().get();
                case ARC_FURNACE -> ModRecipes.ARC_FURNACE.serializer().get();
                case FUSION_REACTOR -> ModRecipes.FUSION_REACTOR.serializer().get();
                case PLASMA_FORGE -> ModRecipes.PLASMA_FORGE.serializer().get();
                case EUV_LITHOGRAPHY -> ModRecipes.EUV_LITHOGRAPHY.serializer().get();
                case SILICON_CRYSTAL_GROWER -> ModRecipes.SILICON_CRYSTAL_GROWER.serializer().get();
                case WAFER_SAW -> ModRecipes.WAFER_SAW.serializer().get();
                case WAFER_DICER -> ModRecipes.WAFER_DICER.serializer().get();
                case ULTRAPURE_WATER_MACHINE -> ModRecipes.ULTRAPURE_WATER_MACHINE.serializer().get();
            };
        }

        private static void validateLimit(ResourceLocation id, String label, int actual, int limit) {
            if (limit >= 0 && actual > limit) {
                throw new JsonSyntaxException("HBM machine recipe " + id + " has too many " + label
                        + ": " + actual + " > " + limit);
            }
        }
    }

    private static Component inputDisplayName(HbmIngredient input) {
        List<ItemStack> stacks = input.displayStacks();
        ItemStack stack = stacks.isEmpty() ? new ItemStack(ModItems.NOTHING.get()) : cyclingDisplayStack(stacks, 20);
        return Component.literal(stack.getCount() + "x ").append(stack.getHoverName());
    }

    private static ItemStack cyclingDisplayStack(List<ItemStack> stacks, int cycle) {
        cycle *= 50;
        return stacks.get((int) (System.currentTimeMillis() % (cycle * stacks.size()) / cycle));
    }

    private static Component fluidDisplayName(HbmFluidStack fluid) {
        Component base = Component.literal(fluid.amount() + "mB ").append(fluid.type().getDisplayName());
        if (fluid.pressure() != 0) {
            base = base.copy()
                    .append(Component.literal(" "))
                    .append(Component.translatable("gui.recipe.atPressure"))
                    .append(Component.translatable("text.hbm_ntm_rebirth.5651a88735e0", fluid.pressure()).withStyle(ChatFormatting.RED));
        }
        return base;
    }

    private static Component materialDisplayName(MaterialStack stack) {
        return Component.literal(stack.amount + "q " + stack.material.names[0]);
    }

    private static String secondsLabel(int ticks) {
        return Double.toString(ticks / 20.0D) + "s";
    }

    public static class Serializer implements RecipeSerializer<GenericMachineRecipe> {
        // Keep the old boolean byte unchanged for recipes without extra process requirements.
        private static final int CLEANROOM = 1;
        private static final int LIGHT_TIER_SHIFT = 1;
        private static final int LIGHT_TIER_MASK = 3;
        private static final int WATER_PER_TICK = 8;
        private static final int XENON_PER_TICK = 16;
        private static final int EXACT_DURATION = 32;
        private final Machine machine;

        public Serializer(Machine machine) {
            this.machine = machine;
        }

        @Override
        public GenericMachineRecipe fromJson(ResourceLocation id, JsonObject json) {
            String internalName = LegacyGenericRecipeFormat.internalName(id, json);
            int duration = json.has("duration") ? json.get("duration").getAsInt() : 0;
            long power = json.has("power") ? json.get("power").getAsLong() : 0L;
            List<HbmIngredient> itemInputs = LegacyGenericRecipeFormat.readItemInputs(json);
            List<HbmFluidStack> fluidInputs = LegacyGenericRecipeFormat.readFluidInputs(json);
            List<HbmItemOutput> itemOutputs = LegacyGenericRecipeFormat.readItemOutputs(json);
            List<HbmFluidStack> fluidOutputs = LegacyGenericRecipeFormat.readFluidOutputs(json);
            List<String> pools = LegacyGenericRecipeFormat.readPools(json);
            ItemStack icon = LegacyGenericRecipeFormat.readIcon(json);
            boolean customLocalization = LegacyGenericRecipeFormat.readCustomLocalization(json);
            String autoSwitchGroup = LegacyGenericRecipeFormat.readAutoSwitchGroup(json);
            String nameWrapper = LegacyGenericRecipeFormat.readNameWrapper(json);
            int sourceOrder = LegacyGenericRecipeFormat.readSourceOrder(json);
            GenericMachineRecipeExtraData extraData = GenericMachineRecipeExtraData.fromJson(json);
            if (!extraData.arcMaterialOutputs().isEmpty() && machine != Machine.ARC_FURNACE) {
                throw new JsonSyntaxException("HBM machine recipe " + id
                        + " has arc_material_outputs but is not an arc furnace recipe");
            }
            validateItemInputStackLimits(id, itemInputs);
            GenericMachineRecipe recipe = new GenericMachineRecipe(id, machine, internalName, duration, power, itemInputs, fluidInputs, itemOutputs, fluidOutputs,
                    pools, icon, customLocalization, extraData, autoSwitchGroup, nameWrapper, sourceOrder);
            recipe.requiresCleanroom = net.minecraft.util.GsonHelper.getAsBoolean(json, "requires_cleanroom", false);
            recipe.exactDuration = net.minecraft.util.GsonHelper.getAsBoolean(json, "exact_duration", false);
            if (recipe.exactDuration && machine != Machine.ASSEMBLY_MACHINE)
                throw new JsonSyntaxException("exact_duration requires assembly machine timing: " + id);
            ProcessRequirements process = readProcessRequirements(machine, id, json);
            recipe.minimumLightTier = process.lightTier();
            recipe.ultrapureWaterPerTick = process.water();
            recipe.xenonPerTick = process.xenon();
            // The continuous supply reserves its own input tank, separately from the batch inputs.
            machine.validateRecipeLimits(id, itemInputs.size(), recipe.requiredInputTanks(),
                    itemOutputs, fluidOutputs.size());
            return recipe;
        }

        record ProcessRequirements(int lightTier, int water, int xenon) { }

        static ProcessRequirements readProcessRequirements(Machine machine, ResourceLocation id, JsonObject json) {
            int maxWater = switch (machine) {
                case EUV_LITHOGRAPHY, WAFER_SAW, WAFER_DICER -> Integer.MAX_VALUE;
                default -> 0;
            };
            return new ProcessRequirements(
                    readRequirement(id, json, "minimum_light_tier", machine == Machine.EUV_LITHOGRAPHY ? 3 : 0),
                    readRequirement(id, json, "ultrapure_water_per_tick", maxWater),
                    readRequirement(id, json, "xenon_per_tick", machine == Machine.SILICON_CRYSTAL_GROWER ? Integer.MAX_VALUE : 0));
        }

        private static int readRequirement(ResourceLocation id, JsonObject json, String key, int max) {
            if (!json.has(key)) return 0;
            if (json.get(key).isJsonPrimitive() && json.getAsJsonPrimitive(key).isNumber()) {
                try {
                    int value = json.get(key).getAsBigDecimal().intValueExact();
                    if (value >= 0 && value <= max) return value;
                } catch (ArithmeticException | NumberFormatException ignored) {
                    // Fractions and out-of-range numbers must not truncate to a lower requirement.
                }
            }
            throw new JsonSyntaxException("HBM machine recipe " + id + " requires integer " + key + " in [0, " + max + "]");
        }

        private static void validateItemInputStackLimits(ResourceLocation id, List<HbmIngredient> itemInputs) {
            for (HbmIngredient input : itemInputs) {
                if (input.exceedsStackLimit()) {
                    int limit = input.stackLimit().orElse(64);
                    throw new JsonSyntaxException("HBM machine recipe " + id + " input count exceeds stack limit: "
                            + input.count() + " > " + limit);
                }
            }
        }

        @Nullable
        @Override
        public GenericMachineRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            String internalName = buffer.readUtf();
            int duration = buffer.readVarInt();
            long power = buffer.readVarLong();
            List<HbmIngredient> itemInputs = buffer.readList(HbmIngredient::fromNetwork);
            List<HbmFluidStack> fluidInputs = buffer.readList(Serializer::readFluidStack);
            List<HbmItemOutput> itemOutputs = buffer.readList(HbmItemOutput::fromNetwork);
            List<HbmFluidStack> fluidOutputs = buffer.readList(Serializer::readFluidStack);
            List<String> pools = buffer.readList(FriendlyByteBuf::readUtf);
            ItemStack icon = buffer.readItem();
            boolean customLocalization = buffer.readBoolean();
            GenericMachineRecipeExtraData extraData = GenericMachineRecipeExtraData.fromNetwork(buffer);
            String autoSwitchGroup = buffer.readBoolean() ? buffer.readUtf() : null;
            String nameWrapper = buffer.readBoolean() ? buffer.readUtf() : null;
            int sourceOrder = buffer.readVarInt();
            GenericMachineRecipe recipe = new GenericMachineRecipe(id, machine, internalName, duration, power, itemInputs, fluidInputs, itemOutputs, fluidOutputs,
                    pools, icon, customLocalization, extraData, autoSwitchGroup, nameWrapper, sourceOrder);
            int requirements = buffer.readUnsignedByte();
            recipe.requiresCleanroom = (requirements & CLEANROOM) != 0;
            recipe.exactDuration = (requirements & EXACT_DURATION) != 0;
            recipe.minimumLightTier = (requirements >> LIGHT_TIER_SHIFT) & LIGHT_TIER_MASK;
            if ((requirements & WATER_PER_TICK) != 0) recipe.ultrapureWaterPerTick = buffer.readVarInt();
            if ((requirements & XENON_PER_TICK) != 0) recipe.xenonPerTick = buffer.readVarInt();
            return recipe;
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, GenericMachineRecipe recipe) {
            buffer.writeUtf(recipe.internalName);
            buffer.writeVarInt(recipe.duration);
            buffer.writeVarLong(recipe.power);
            buffer.writeCollection(recipe.itemInputs, (output, input) -> input.toNetwork(output));
            buffer.writeCollection(recipe.fluidInputs, Serializer::writeFluidStack);
            buffer.writeCollection(recipe.itemOutputs, (output, itemOutput) -> itemOutput.toNetwork(output));
            buffer.writeCollection(recipe.fluidOutputs, Serializer::writeFluidStack);
            buffer.writeCollection(recipe.pools, FriendlyByteBuf::writeUtf);
            buffer.writeItem(recipe.icon);
            buffer.writeBoolean(recipe.customLocalization);
            recipe.extraData.toNetwork(buffer);
            buffer.writeBoolean(recipe.autoSwitchGroup != null);
            if (recipe.autoSwitchGroup != null) {
                buffer.writeUtf(recipe.autoSwitchGroup);
            }
            buffer.writeBoolean(recipe.nameWrapper != null);
            if (recipe.nameWrapper != null) {
                buffer.writeUtf(recipe.nameWrapper);
            }
            buffer.writeVarInt(recipe.sourceOrder);
            buffer.writeByte((recipe.requiresCleanroom ? CLEANROOM : 0)
                    | (recipe.exactDuration ? EXACT_DURATION : 0)
                    | (recipe.minimumLightTier << LIGHT_TIER_SHIFT)
                    | (recipe.ultrapureWaterPerTick > 0 ? WATER_PER_TICK : 0)
                    | (recipe.xenonPerTick > 0 ? XENON_PER_TICK : 0));
            if (recipe.ultrapureWaterPerTick > 0) buffer.writeVarInt(recipe.ultrapureWaterPerTick);
            if (recipe.xenonPerTick > 0) buffer.writeVarInt(recipe.xenonPerTick);
        }

        private static HbmFluidStack readFluidStack(FriendlyByteBuf buffer) {
            return new HbmFluidStack(HbmFluids.fromName(buffer.readUtf()), buffer.readVarInt(), buffer.readVarInt());
        }

        private static void writeFluidStack(FriendlyByteBuf buffer, HbmFluidStack stack) {
            buffer.writeUtf(stack.type().getName());
            buffer.writeVarInt(stack.amount());
            buffer.writeVarInt(stack.pressure());
        }
    }
}
