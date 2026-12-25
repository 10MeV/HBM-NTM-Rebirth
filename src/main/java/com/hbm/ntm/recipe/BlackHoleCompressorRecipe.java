package com.hbm.ntm.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

/** Reloadable, counted compression inputs; black-hole fuel belongs to the machine lifecycle. */
public final class BlackHoleCompressorRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final List<HbmIngredient> inputs;
    private final List<ItemStack> outputs;
    private final BigDecimal durationSeconds;
    private final long durationMillis;

    public BlackHoleCompressorRecipe(ResourceLocation id, List<HbmIngredient> inputs,
            List<ItemStack> outputs, long durationMillis) {
        this(id, inputs, outputs, BigDecimal.valueOf(durationMillis, 3));
    }

    public BlackHoleCompressorRecipe(ResourceLocation id, List<HbmIngredient> inputs,
            List<ItemStack> outputs, BigDecimal durationSeconds) {
        if (inputs.isEmpty() || inputs.size() > 2 || inputs.stream().anyMatch(input ->
                input == null || input.count() < 1 || input.count() > BlackHoleCompressorBlockEntity.INPUT_CAPACITY))
            throw new IllegalArgumentException("Black-hole compression requires one or two counted inputs");
        if (outputs.isEmpty() || outputs.size() > 2 || outputs.stream().anyMatch(stack ->
                stack == null || stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()))
            throw new IllegalArgumentException("Black-hole compression requires one or two stack-sized outputs");
        if (durationSeconds.signum() <= 0) throw new IllegalArgumentException("Compression duration must be positive");
        this.id = id;
        this.inputs = List.copyOf(inputs);
        this.outputs = outputs.stream().map(ItemStack::copy).toList();
        this.durationSeconds = durationSeconds;
        this.durationMillis = durationSeconds.movePointRight(3).setScale(0, RoundingMode.CEILING).longValueExact();
    }

    public List<HbmIngredient> inputs() { return inputs; }
    public List<ItemStack> outputs() { return outputs.stream().map(ItemStack::copy).toList(); }
    public long durationMillis() { return durationMillis; }
    public BigDecimal durationSeconds() { return durationSeconds; }

    /** Apply the locked stage before the sole rounding step, including sub-millisecond base durations. */
    public long durationMillisAtStage(int stage) {
        if (stage < 0 || stage > BlackHoleCompressorBlockEntity.LAST_STAGE)
            throw new IllegalArgumentException("Invalid black-hole stage");
        return Math.max(BlackHoleCompressorBlockEntity.TICK_MILLIS,
                durationSeconds.movePointRight(3).divide(new BigDecimal("1.2").pow(stage), 0, RoundingMode.CEILING).longValueExact());
    }

    /** A single ingredient may span both raw slots when their items and tags match. */
    @Nullable
    public int[] inputDebits(ItemStack first, ItemStack second) {
        if (inputs.size() == 1) {
            var input = inputs.get(0);
            if (input.test(first)) return new int[] {input.count(), 0};
            if (input.test(second)) return new int[] {0, input.count()};
            if (!first.isEmpty() && ItemStack.isSameItemSameTags(first, second)
                    && (long) first.getCount() + second.getCount() >= input.count() && input.test(first, true)) {
                return new int[] {first.getCount(), input.count() - first.getCount()};
            }
            return null;
        }
        HbmIngredient a = inputs.get(0), b = inputs.get(1);
        if (a.test(first) && b.test(second)) return new int[] {a.count(), b.count()};
        if (a.test(second) && b.test(first)) return new int[] {b.count(), a.count()};
        return null;
    }

    @Override public boolean matches(Container inventory, Level level) {
        return inventory.getContainerSize() >= 2 && inputDebits(inventory.getItem(0), inventory.getItem(1)) != null;
    }
    @Override public ItemStack assemble(Container inventory, RegistryAccess access) { return outputs.get(0).copy(); }
    @Override public ItemStack getResultItem(RegistryAccess access) { return outputs.get(0).copy(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= inputs.size(); }
    @Override public boolean isSpecial() { return true; }
    @Override public ResourceLocation getId() { return id; }
    @Override public ItemStack getToastSymbol() { return new ItemStack(ModBlocks.BLACK_HOLE_COMPRESSOR.get()); }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.BLACK_HOLE_COMPRESSOR.serializer().get(); }
    @Override public RecipeType<?> getType() { return ModRecipes.BLACK_HOLE_COMPRESSOR.type().get(); }
    @Override public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> result = NonNullList.create();
        inputs.forEach(input -> result.add(input.ingredient()));
        return result;
    }

    public static final class Serializer implements RecipeSerializer<BlackHoleCompressorRecipe> {
        @Override public BlackHoleCompressorRecipe fromJson(ResourceLocation id, JsonObject json) {
            return fromJson(id, json, null);
        }

        @Override public BlackHoleCompressorRecipe fromJson(ResourceLocation id, JsonObject json,
                @Nullable ICondition.IContext context) {
            JsonArray inputJson = GsonHelper.getAsJsonArray(json, "inputs");
            JsonArray outputJson = GsonHelper.getAsJsonArray(json, "outputs");
            if (inputJson.isEmpty() || inputJson.size() > 2 || outputJson.isEmpty() || outputJson.size() > 2)
                throw new JsonSyntaxException("Black-hole compression requires one or two inputs and outputs");
            List<HbmIngredient> inputs = new ArrayList<>(2);
            for (var element : inputJson) {
                var input = GsonHelper.convertToJsonObject(element, "compression input");
                int count = GsonHelper.getAsInt(input, "count", 1);
                if (count < 1 || count > BlackHoleCompressorBlockEntity.INPUT_CAPACITY)
                    throw new JsonSyntaxException("Compression input count must be 1.." + BlackHoleCompressorBlockEntity.INPUT_CAPACITY);
                inputs.add(HbmIngredient.fromJson(input));
            }
            List<ItemStack> outputs = new ArrayList<>(2);
            for (var element : outputJson) {
                var output = HbmItemOutput.fromJson(GsonHelper.convertToJsonObject(element, "compression output"), context);
                if (output.oneOf() || output.entries().size() != 1 || output.entries().get(0).chance() != 1.0F)
                    throw new JsonSyntaxException("Compression outputs must be deterministic item stacks");
                outputs.add(output.representativeStack());
            }
            try {
                // Parse the JSON decimal directly: binary floating point must not add a millisecond.
                BigDecimal seconds = new BigDecimal(GsonHelper.getAsString(json, "duration_seconds"));
                return new BlackHoleCompressorRecipe(id, inputs, outputs, seconds);
            } catch (IllegalArgumentException | ArithmeticException exception) {
                throw new JsonSyntaxException("Invalid black-hole compression duration or item stack", exception);
            }
        }

        @Override public BlackHoleCompressorRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            int inputCount = readCount(buffer);
            List<HbmIngredient> inputs = new ArrayList<>(inputCount);
            for (int i = 0; i < inputCount; i++) inputs.add(HbmIngredient.fromNetwork(buffer));
            int outputCount = readCount(buffer);
            List<ItemStack> outputs = new ArrayList<>(outputCount);
            for (int i = 0; i < outputCount; i++) outputs.add(buffer.readItem());
            return new BlackHoleCompressorRecipe(id, inputs, outputs, new BigDecimal(buffer.readUtf()));
        }

        private static int readCount(FriendlyByteBuf buffer) {
            int count = buffer.readVarInt();
            if (count < 1 || count > 2) throw new IllegalArgumentException("Invalid compression slot count");
            return count;
        }

        @Override public void toNetwork(FriendlyByteBuf buffer, BlackHoleCompressorRecipe recipe) {
            buffer.writeVarInt(recipe.inputs.size());
            recipe.inputs.forEach(input -> networkIngredient(input).toNetwork(buffer));
            buffer.writeVarInt(recipe.outputs.size());
            recipe.outputs.forEach(buffer::writeItem);
            buffer.writeUtf(recipe.durationSeconds.toString());
        }

        private static HbmIngredient networkIngredient(HbmIngredient input) {
            // Only the separate VarInt is a quantity. ItemStack's wire Count is a byte.
            Ingredient identity = input.ingredient().isVanilla()
                    ? Ingredient.of(input.displayStacks().stream().map(stack -> stack.copyWithCount(1)))
                    : input.ingredient();
            ItemStack exact = input.exactStack();
            return new HbmIngredient(identity, input.count(), exact.isEmpty() ? exact : exact.copyWithCount(1),
                    input.partialNbt(), input.legacyId(), input.legacyMeta(), input.legacyWildcard(),
                    input.legacyOreName(), input.fluidContainerType(), input.fluidContainerAmount());
        }
    }
}
