package com.hbm.ntm.recipe;

import com.hbm.ntm.util.HbmRegistryUtil;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidContainerRegistry;
import com.hbm.ntm.fluid.HbmFluidJsonUtil;
import com.hbm.ntm.fluid.HbmFluids;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;

public record HbmIngredient(Ingredient ingredient, int count, ItemStack exactStack,
        CompoundTag partialNbt, @Nullable ResourceLocation legacyId, int legacyMeta, boolean legacyWildcard,
        @Nullable String legacyOreName, @Nullable FluidType fluidContainerType, int fluidContainerAmount) {
    public static final int WILDCARD_META = Short.MAX_VALUE;

    public HbmIngredient {
        count = Math.max(1, count);
        exactStack = exactStack == null ? ItemStack.EMPTY : exactStack.copy();
        partialNbt = partialNbt == null ? new CompoundTag() : partialNbt.copy();
        legacyOreName = legacyOreName == null || legacyOreName.isBlank() ? null : legacyOreName;
        if (fluidContainerType == HbmFluids.NONE) {
            fluidContainerType = null;
        }
        fluidContainerAmount = Math.max(0, fluidContainerAmount);
    }

    public static HbmIngredient of(ItemLike item, int count) {
        return new HbmIngredient(Ingredient.of(item), count, ItemStack.EMPTY, new CompoundTag(), null, -1, false, null,
                null, 0);
    }

    public static HbmIngredient of(TagKey<Item> tag, int count) {
        return new HbmIngredient(Ingredient.of(tag), count, ItemStack.EMPTY, new CompoundTag(), null, -1, false, null,
                null, 0);
    }

    public static HbmIngredient of(Ingredient ingredient, int count) {
        return new HbmIngredient(ingredient, count, ItemStack.EMPTY, new CompoundTag(), null, -1, false, null,
                null, 0);
    }

    public static HbmIngredient legacyOre(String legacyOreName, int count) {
        return legacyOre(legacyOreName, Ingredient.of(LegacyOreDictionaryMappings.itemTag(legacyOreName)), count);
    }

    public static HbmIngredient legacyOre(String legacyOreName, Ingredient ingredient, int count) {
        return new HbmIngredient(ingredient, count, ItemStack.EMPTY, new CompoundTag(), null, -1, false,
                legacyOreName, null, 0);
    }

    public static HbmIngredient legacyItem(ResourceLocation legacyId, int legacyMeta, ItemStack stack) {
        ItemStack safeStack = stack == null ? ItemStack.EMPTY : stack.copy();
        if (safeStack.isEmpty()) {
            throw new IllegalArgumentException("Legacy item provenance needs a non-empty modern stack: "
                    + legacyId + " meta " + legacyMeta);
        }
        ItemStack exactStack = safeStack.hasTag() && !safeStack.getTag().isEmpty() ? safeStack : ItemStack.EMPTY;
        return new HbmIngredient(Ingredient.of(safeStack), safeStack.getCount(), exactStack, new CompoundTag(),
                legacyId, legacyMeta, false, null, null, 0);
    }

    public static HbmIngredient exact(ItemStack stack) {
        return new HbmIngredient(Ingredient.of(stack), stack.getCount(), stack, new CompoundTag(), null, -1, false,
                null, null, 0);
    }

    public static HbmIngredient partialNbt(ItemStack stack) {
        CompoundTag tag = stack.hasTag() ? stack.getTag().copy() : new CompoundTag();
        ItemStack displayStack = stack.copy();
        displayStack.setTag(null);
        return new HbmIngredient(Ingredient.of(displayStack), stack.getCount(), ItemStack.EMPTY, tag, null, -1,
                false, null, null, 0);
    }

    public static HbmIngredient legacyMeta(ResourceLocation legacyId, int legacyMeta, int count) {
        if (legacyMeta == WILDCARD_META) {
            return legacyWildcard(legacyId, count);
        }
        ItemStack stack = LegacyMetaItemMappings.stack(legacyId, legacyMeta, count)
                .orElseThrow(() -> new IllegalStateException("Missing legacy item mapping: " + legacyId
                        + " meta " + legacyMeta));
        ItemStack exactStack = stack.hasTag() && !stack.getTag().isEmpty() ? stack : ItemStack.EMPTY;
        return new HbmIngredient(Ingredient.of(stack), count, exactStack, new CompoundTag(), legacyId,
                legacyMeta, false, null, null, 0);
    }

    public static HbmIngredient legacyWildcard(ResourceLocation legacyId, int count) {
        List<ItemStack> stacks = LegacyMetaItemMappings.stacks(legacyId, count);
        if (stacks.isEmpty()) {
            throw new IllegalStateException("Missing legacy wildcard item mapping: " + legacyId);
        }
        return new HbmIngredient(Ingredient.of(stacks.toArray(ItemStack[]::new)), count, ItemStack.EMPTY, new CompoundTag(), legacyId,
                WILDCARD_META, true, null, null, 0);
    }

    public static HbmIngredient fluidContainer(FluidType type, int amount, int count) {
        return fluidContainer(type, amount, count, null);
    }

    public static HbmIngredient fluidContainer(FluidType type, int amount, int count,
            @Nullable String legacyOreName) {
        List<ItemStack> stacks = fluidContainerStacks(type, amount, 1);
        if (stacks.isEmpty()) {
            throw new IllegalStateException("Missing fluid container mapping: " + type.getName() + " " + amount + "mB");
        }
        return new HbmIngredient(Ingredient.of(stacks.toArray(ItemStack[]::new)), count, ItemStack.EMPTY,
                new CompoundTag(), null, -1, false, legacyOreName, type, amount);
    }

    /** Legacy slot-first matching. The result maps each ingredient to one distinct slot in this group. */
    @Nullable
    public static int[] matchUnordered(List<HbmIngredient> ingredients, int slotCount, IntFunction<ItemStack> stackAt) {
        if (ingredients.size() > slotCount) {
            return null;
        }
        int[] slots = new int[ingredients.size()];
        Arrays.fill(slots, -1);
        int matched = 0;
        for (int slot = 0; slot < slotCount; slot++) {
            ItemStack stack = stackAt.apply(slot);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int i = 0;
            while (i < slots.length && (slots[i] != -1 || !ingredients.get(i).test(stack))) {
                i++;
            }
            if (i == slots.length) {
                return null;
            }
            slots[i] = slot;
            matched++;
        }
        return matched == slots.length ? slots : null;
    }

    static boolean matchesUnordered(List<HbmIngredient> ingredients, ItemStack... stacks) {
        return matchUnordered(ingredients, stacks.length, i -> stacks[i]) != null;
    }

    /** Admit a partial delivery only if this item can eventually fill a standard machine slot. */
    public boolean canAccumulateInSlot(ItemStack stack) {
        return !stack.isEmpty() && count <= Math.min(64, stack.getMaxStackSize()) && test(stack, true);
    }

    public boolean test(ItemStack stack) {
        return test(stack, false);
    }

    public boolean test(ItemStack stack, boolean ignoreSize) {
        if (!ignoreSize && stack.getCount() < count) {
            return false;
        }
        if (!matchesCurrentIngredient(stack)) {
            return false;
        }
        if (legacyId != null && !legacyWildcard && LegacyMetaItemMappings.isDamageValueBacked(legacyId)
                && stack.getDamageValue() != legacyMeta) {
            return false;
        }
        if (!exactStack.isEmpty() && !ItemStack.isSameItemSameTags(exactStack, stack)) {
            return false;
        }
        if (!partialNbt.isEmpty() && !matchesPartialNbt(stack)) {
            return false;
        }
        return fluidContainerType == null || HbmFluidContainerRegistry.getFluidType(stack) == fluidContainerType
                && HbmFluidContainerRegistry.getFluidContent(stack, fluidContainerType) == fluidContainerAmount;
    }

    public boolean hasExactStack() {
        return !exactStack.isEmpty();
    }

    @Override
    public ItemStack exactStack() {
        return exactStack.copy();
    }

    @Override
    public CompoundTag partialNbt() {
        return partialNbt.copy();
    }

    public boolean hasPartialNbt() {
        return !partialNbt.isEmpty();
    }

    public Optional<ItemStack> mappedLegacyStack() {
        if (legacyId == null) {
            return Optional.empty();
        }
        if (legacyWildcard) {
            return LegacyMetaItemMappings.stack(legacyId, 0, count);
        }
        return LegacyMetaItemMappings.stack(legacyId, legacyMeta, count);
    }

    public List<ItemStack> displayStacks() {
        if (legacyId != null) {
            if (legacyWildcard) {
                return LegacyMetaItemMappings.stacks(legacyId, count);
            }
            Optional<ItemStack> mapped = mappedLegacyStack();
            if (mapped.isPresent()) {
                return List.of(mapped.get());
            }
            if (legacyMeta != 0) {
                return List.of();
            }
        }
        if (hasExactStack()) {
            return List.of(exactStack());
        }
        if (fluidContainerType != null) {
            return fluidContainerStacks(fluidContainerType, fluidContainerAmount, count);
        }
        List<JsonObject> alternatives = liveTagAlternatives();
        if (alternatives != null) {
            var stacks = new LinkedHashMap<Item, ItemStack>();
            for (JsonObject alternative : alternatives) {
                if (alternative.has("tag")) {
                    for (ItemStack stack : currentTagStacks(alternative.get("tag").getAsString())) {
                        stacks.putIfAbsent(stack.getItem(), stack);
                    }
                } else {
                    HbmRegistryUtil.item(new ResourceLocation(alternative.get("item").getAsString()))
                            .filter(item -> item != net.minecraft.world.item.Items.AIR)
                            .ifPresent(item -> stacks.putIfAbsent(item, displayStack(new ItemStack(item))));
                }
            }
            return List.copyOf(stacks.values());
        }
        return Arrays.stream(ingredient.getItems())
                .map(this::displayStack)
                // A union ingredient can also contain Forge's synthetic
                // empty-tag barrier alongside its real alternatives.
                .filter(stack -> !stack.isEmpty() && !stack.is(net.minecraft.world.item.Items.BARRIER)
                        && !stack.is(com.hbm.ntm.registry.ModItems.NOTHING.get()))
                .toList();
    }

    public boolean hasDisplayStacks() {
        return !displayStacks().isEmpty();
    }

    public boolean unresolvedDisplayInput() {
        return displayStacks().isEmpty();
    }

    public String diagnosticName() {
        if (legacyOreName != null) {
            return "legacy ore " + legacyOreName + " -> #" + LegacyOreDictionaryMappings.itemTagId(legacyOreName);
        }
        if (fluidContainerType != null) {
            return count + "x fluid container " + fluidContainerAmount + "mB " + fluidContainerType.getName();
        }
        if (legacyId != null) {
            return legacyWildcard
                    ? "legacy wildcard " + legacyId
                    : "legacy item " + legacyId + " meta " + legacyMeta;
        }
        if (hasExactStack()) {
            return HbmRegistryUtil.itemKey(exactStack.getItem()).toString();
        }
        String tagId = ingredientTagId();
        if (tagId != null) {
            return "tag #" + tagId;
        }
        String itemId = ingredientItemId();
        if (itemId != null) {
            return "item " + itemId;
        }
        return ingredient.toJson().toString();
    }

    public String diagnosticKey() {
        if (legacyOreName != null) {
            return "legacy_ore:" + legacyOreName + "->" + LegacyOreDictionaryMappings.itemTagId(legacyOreName);
        }
        if (fluidContainerType != null) {
            return "fluid_container:" + fluidContainerType.getName() + ":" + fluidContainerAmount;
        }
        if (legacyId != null) {
            return legacyWildcard
                    ? "legacy_meta:" + legacyId + ":*"
                    : "legacy_meta:" + legacyId + ":" + legacyMeta;
        }
        if (hasExactStack()) {
            return "item:" + HbmRegistryUtil.itemKey(exactStack.getItem());
        }
        String tagId = ingredientTagId();
        if (tagId != null) {
            return "tag:" + tagId;
        }
        String itemId = ingredientItemId();
        if (itemId != null) {
            return "item:" + itemId;
        }
        return "ingredient:" + ingredient.toJson();
    }

    public boolean isSingleItemIngredient() {
        return ingredientItemId() != null;
    }

    public boolean isTagIngredient() {
        return liveTagAlternatives() != null;
    }

    public boolean exceedsStackLimit() {
        // Every item permits at least one. Do not expand tags or dynamic fluid
        // container lists during datapack reload to prove this trivial case.
        return count > 1 && stackLimit().filter(limit -> count > limit).isPresent();
    }

    public List<ItemStack> remainingItems(ItemStack stack) {
        if (!test(stack)) {
            return List.of();
        }
        ItemStack consumed = stack.copyWithCount(1);
        return HbmFluidContainerRegistry.getCraftingRemainders(consumed, count);
    }

    public Optional<Integer> stackLimit() {
        List<ItemStack> stacks = displayStacks();
        if (stacks.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(stacks.stream()
                .mapToInt(stack -> stack.getItem().getMaxStackSize(stack))
                .max()
                .orElse(64));
    }

    public JsonObject toJson() {
        JsonObject entry = new JsonObject();
        entry.add("ingredient", fluidContainerType == null
                ? ingredient.toJson()
                : HbmFluidContainerIngredient.of(fluidContainerType, fluidContainerAmount).toJson());
        entry.addProperty("count", count);
        if (hasExactStack() && exactStack.hasTag() && !exactStack.getTag().isEmpty()) {
            entry.add("exact_stack", itemStackJson(exactStack));
        }
        if (hasPartialNbt()) {
            entry.addProperty("partial_nbt", partialNbt.toString());
        }
        if (legacyId != null) {
            entry.addProperty("legacy_id", legacyId.toString());
            entry.addProperty("legacy_meta", legacyMeta);
            if (legacyWildcard) {
                entry.addProperty("legacy_wildcard", true);
            }
        }
        if (legacyOreName != null) {
            entry.addProperty("legacy_ore", legacyOreName);
        }
        if (fluidContainerType != null) {
            JsonObject fluidContainer = new JsonObject();
            fluidContainer.addProperty("fluid", new ResourceLocation(HbmNtm.MOD_ID, fluidContainerType.toPath()).toString());
            fluidContainer.addProperty("amount", fluidContainerAmount);
            entry.add("fluid_container", fluidContainer);
        }
        return entry;
    }

    public static HbmIngredient fromJson(JsonObject object) {
        Ingredient ingredient = Ingredient.fromJson(object.get("ingredient"));
        int count = object.has("count") ? object.get("count").getAsInt() : 1;
        ItemStack exactStack = object.has("exact_stack")
                ? readItemStack(object.getAsJsonObject("exact_stack"), "exact stack")
                : ItemStack.EMPTY;
        CompoundTag partialNbt = object.has("partial_nbt")
                ? readNbtString(object.get("partial_nbt").getAsString(), "partial_nbt")
                : new CompoundTag();
        if (!exactStack.isEmpty() && !partialNbt.isEmpty()) {
            throw new JsonSyntaxException("HBM ingredient cannot define both exact_stack and partial_nbt");
        }
        ResourceLocation legacyId = object.has("legacy_id") ? new ResourceLocation(object.get("legacy_id").getAsString()) : null;
        int legacyMeta = object.has("legacy_meta") ? object.get("legacy_meta").getAsInt() : 0;
        boolean legacyWildcard = object.has("legacy_wildcard") && object.get("legacy_wildcard").getAsBoolean();
        String legacyOreName = object.has("legacy_ore") ? object.get("legacy_ore").getAsString() : null;
        FluidType fluidContainerType = null;
        int fluidContainerAmount = 0;
        if (object.has("fluid_container")) {
            JsonObject fluidContainer = object.getAsJsonObject("fluid_container");
            fluidContainerType = HbmFluidJsonUtil.requireFluidReference(fluidContainer.get("fluid"),
                    "HBM fluid container ingredient");
            fluidContainerAmount = fluidContainer.get("amount").getAsInt();
            if (fluidContainerType == null || fluidContainerType == HbmFluids.NONE || fluidContainerAmount <= 0) {
                throw new JsonSyntaxException("Invalid HBM fluid container ingredient");
            }
        }
        return decoded(ingredient, count, exactStack, partialNbt, legacyId, legacyMeta, legacyWildcard,
                legacyOreName, fluidContainerType, fluidContainerAmount, "JSON");
    }

    public void toNetwork(FriendlyByteBuf buffer) {
        if (liveTagAlternatives() != null) {
            // Vanilla serializes getItems(), whose cache can have been populated before
            // datapack tags were bound. Send the same current members used by matching
            // and JEI instead of freezing stale members or empty-tag barriers on clients.
            // Count, NBT, metadata and container constraints travel separately below.
            Ingredient.of(displayStacks().stream().map(stack -> new ItemStack(stack.getItem())))
                    .toNetwork(buffer);
        } else {
            // Custom ingredients own their wire format and predicate.
            ingredient.toNetwork(buffer);
        }
        buffer.writeVarInt(count);
        buffer.writeBoolean(hasExactStack());
        if (hasExactStack()) {
            buffer.writeItem(exactStack);
        }
        buffer.writeBoolean(hasPartialNbt());
        if (hasPartialNbt()) {
            buffer.writeNbt(partialNbt);
        }
        buffer.writeBoolean(legacyId != null);
        if (legacyId != null) {
            buffer.writeResourceLocation(legacyId);
            buffer.writeVarInt(legacyMeta);
            buffer.writeBoolean(legacyWildcard);
        }
        buffer.writeBoolean(legacyOreName != null);
        if (legacyOreName != null) {
            buffer.writeUtf(legacyOreName);
        }
        buffer.writeBoolean(fluidContainerType != null);
        if (fluidContainerType != null) {
            buffer.writeUtf(fluidContainerType.getName());
            buffer.writeVarInt(fluidContainerAmount);
        }
    }

    public static HbmIngredient fromNetwork(FriendlyByteBuf buffer) {
        Ingredient ingredient = Ingredient.fromNetwork(buffer);
        int count = buffer.readVarInt();
        ItemStack exactStack = buffer.readBoolean() ? buffer.readItem() : ItemStack.EMPTY;
        CompoundTag partialNbt = buffer.readBoolean() ? buffer.readNbt() : new CompoundTag();
        ResourceLocation legacyId = null;
        int legacyMeta = -1;
        boolean legacyWildcard = false;
        if (buffer.readBoolean()) {
            legacyId = buffer.readResourceLocation();
            legacyMeta = buffer.readVarInt();
            legacyWildcard = buffer.readBoolean();
        }
        String legacyOreName = buffer.readBoolean() ? buffer.readUtf() : null;
        FluidType fluidContainerType = null;
        int fluidContainerAmount = 0;
        if (buffer.readBoolean()) {
            fluidContainerType = HbmFluids.fromName(buffer.readUtf());
            fluidContainerAmount = buffer.readVarInt();
        }
        return decoded(ingredient, count, exactStack, partialNbt, legacyId, legacyMeta, legacyWildcard,
                legacyOreName, fluidContainerType, fluidContainerAmount, "network");
    }

    private static HbmIngredient decoded(Ingredient ingredient, int count, ItemStack exactStack,
            CompoundTag partialNbt, @Nullable ResourceLocation legacyId, int legacyMeta, boolean legacyWildcard,
            @Nullable String legacyOreName, @Nullable FluidType fluidContainerType, int fluidContainerAmount,
            String source) {
        // Old AStack JSON encoded a wildcard solely as meta 32767. Accept that canonical legacy spelling even when a
        // pre-provenance datapack has no separate legacy_wildcard flag.
        legacyWildcard |= legacyId != null && legacyMeta == WILDCARD_META;
        if (legacyWildcard && legacyId == null) {
            throw new JsonSyntaxException("HBM ingredient from " + source + " has legacy_wildcard without legacy_id");
        }
        if (legacyId != null && legacyWildcard && LegacyMetaItemMappings.stacks(legacyId, count).isEmpty()) {
            throw new JsonSyntaxException("Missing legacy wildcard item mapping: " + legacyId);
        }
        if (legacyId != null && !legacyWildcard && LegacyMetaItemMappings.hasMapping(legacyId, legacyMeta)) {
            ItemStack mapped = LegacyMetaItemMappings.stack(legacyId, legacyMeta, count).orElseThrow();
            if (!ingredient.toJson().equals(Ingredient.of(mapped).toJson())) {
                throw new JsonSyntaxException("HBM ingredient from " + source + " declares legacy item " + legacyId
                        + " meta " + legacyMeta + " but does not match its mapped modern item");
            }
        } else if (legacyId != null && !legacyWildcard && legacyMeta != 0) {
            throw new JsonSyntaxException("Missing legacy item mapping: " + legacyId + " meta " + legacyMeta);
        }
        return new HbmIngredient(ingredient, count, exactStack, partialNbt, legacyId, legacyMeta, legacyWildcard,
                legacyOreName, fluidContainerType, fluidContainerAmount);
    }

    private boolean matchesPartialNbt(ItemStack stack) {
        if (!stack.hasTag()) {
            return false;
        }
        CompoundTag stackTag = stack.getTag();
        for (String key : partialNbt.getAllKeys()) {
            Tag wanted = partialNbt.get(key);
            Tag actual = stackTag.get(key);
            if (actual == null || !wanted.equals(actual)) {
                return false;
            }
        }
        return true;
    }

    /** Use the generation-aware native cache on the machine matching path. */
    private boolean matchesCurrentIngredient(ItemStack stack) {
        if (ingredient.checkInvalidation()) {
            // Forge's public stacking-ID path marks the refreshed ingredient valid.
            // Check explicitly first: getStackingIds() skips its own check when its
            // ID cache is still null, even if getItems() already cached old tags.
            ingredient.getStackingIds();
        }
        if (!ingredient.test(stack)) {
            return false;
        }
        if (!stack.is(net.minecraft.world.item.Items.BARRIER)) {
            return true;
        }
        // Forge represents empty tags with a synthetic barrier stack. Distinguish
        // that display placeholder from a barrier explicitly declared as an input.
        // Ordinary matching must not serialize and parse ingredient JSON every tick.
        List<JsonObject> alternatives = liveTagAlternatives();
        if (alternatives == null) {
            return true;
        }
        for (JsonObject alternative : alternatives) {
            if (alternative.has("tag")) {
                if (stack.is(TagKey.create(Registries.ITEM,
                        new ResourceLocation(alternative.get("tag").getAsString())))) {
                    return true;
                }
            } else if (HbmRegistryUtil.item(new ResourceLocation(alternative.get("item").getAsString()))
                    .filter(stack::is).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** Only ordinary tag/item alternatives are OR; custom ingredients own their predicate. */
    @Nullable
    private List<JsonObject> liveTagAlternatives() {
        List<JsonObject> alternatives = new ArrayList<>();
        if (!collectSimpleAlternatives(ingredient.toJson(), alternatives)
                || alternatives.stream().noneMatch(value -> value.has("tag"))) {
            return null;
        }
        return alternatives;
    }

    private static boolean collectSimpleAlternatives(JsonElement json, List<JsonObject> alternatives) {
        if (json.isJsonArray()) {
            for (JsonElement child : json.getAsJsonArray()) {
                if (!collectSimpleAlternatives(child, alternatives)) {
                    return false;
                }
            }
            return true;
        }
        if (!json.isJsonObject()) {
            return false;
        }
        JsonObject object = json.getAsJsonObject();
        if (object.size() != 1 || !object.has("tag") && !object.has("item")) {
            return false;
        }
        alternatives.add(object);
        return true;
    }

    private List<ItemStack> currentTagStacks(String tagId) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, new ResourceLocation(tagId));
        return HbmRegistryUtil.itemTagStacks(tag).stream()
                .map(this::displayStack)
                .filter(stack -> !stack.isEmpty())
                .toList();
    }

    private ItemStack displayStack(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(count);
        if (hasPartialNbt()) {
            copy.setTag(partialNbt());
        }
        return copy;
    }

    private static ItemStack readItemStack(JsonObject object, String name) {
        String itemName = object.get("item").getAsString();
        ResourceLocation itemId = new ResourceLocation(itemName);
        Item item = HbmRegistryUtil.item(itemId)
                .orElseThrow(() -> new JsonSyntaxException("Unknown item '" + itemName + "' in " + name));
        int count = object.has("count") ? object.get("count").getAsInt() : 1;
        if (count < 1) {
            throw new JsonSyntaxException("Invalid item count " + count + " in " + name);
        }
        ItemStack stack = new ItemStack(item, count);
        if (object.has("nbt")) {
            try {
                CompoundTag tag = TagParser.parseTag(object.get("nbt").getAsString());
                stack.setTag(tag);
            } catch (CommandSyntaxException exception) {
                throw new JsonSyntaxException("Invalid item NBT in " + name + ": " + exception.getMessage(), exception);
            }
        }
        return stack;
    }

    private static CompoundTag readNbtString(String nbt, String name) {
        try {
            return TagParser.parseTag(nbt);
        } catch (CommandSyntaxException exception) {
            throw new JsonSyntaxException("Invalid item NBT in " + name + ": " + exception.getMessage(), exception);
        }
    }

    private static JsonObject itemStackJson(ItemStack stack) {
        JsonObject object = new JsonObject();
        object.addProperty("item", HbmRegistryUtil.itemKey(stack.getItem()).toString());
        if (stack.getCount() > 1) {
            object.addProperty("count", stack.getCount());
        }
        if (stack.hasTag() && !stack.getTag().isEmpty()) {
            object.addProperty("nbt", stack.getTag().toString());
        }
        return object;
    }

    private static List<ItemStack> fluidContainerStacks(FluidType type, int amount, int count) {
        if (type == null || type == HbmFluids.NONE || amount <= 0) {
            return List.of();
        }
        return HbmFluidContainerRegistry.getContainers(type).stream()
                .filter(entry -> entry.content() == amount)
                .map(HbmFluidContainerRegistry.ContainerEntry::copyFullContainer)
                .filter(stack -> !stack.isEmpty())
                .map(stack -> {
                    ItemStack copy = stack.copy();
                    copy.setCount(count);
                    return copy;
                })
                .toList();
    }

    @Nullable
    private String ingredientTagId() {
        JsonObject object = singleIngredientObject();
        return object != null && object.has("tag") ? object.get("tag").getAsString() : null;
    }

    @Nullable
    private String ingredientItemId() {
        JsonObject object = singleIngredientObject();
        return object != null && object.has("item") ? object.get("item").getAsString() : null;
    }

    @Nullable
    private JsonObject singleIngredientObject() {
        JsonElement json = ingredient.toJson();
        return json.isJsonObject() ? json.getAsJsonObject() : null;
    }
}
