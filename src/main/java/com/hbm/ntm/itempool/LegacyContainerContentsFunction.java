package com.hbm.ntm.itempool;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.hbm.ntm.util.HbmItemStackUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Vanilla set_contents entry semantics, encoded through the existing HBM items/slot carrier. */
final class LegacyContainerContentsFunction extends LootItemConditionalFunction {
    private final List<LootPoolEntryContainer> entries;

    private LegacyContainerContentsFunction(LootItemCondition[] conditions, List<LootPoolEntryContainer> entries) {
        super(conditions);
        this.entries = List.copyOf(entries);
    }

    @Override
    public LootItemFunctionType getType() {
        return LegacyLootOperators.LEGACY_CONTENTS.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        if (!stack.isEmpty()) {
            List<ItemStack> contents = new ArrayList<>();
            for (var entry : entries) {
                entry.expand(context, expanded -> expanded.createItemStack(
                        LootTable.createStackSplitter(context.getLevel(), contents::add), context));
            }
            HbmItemStackUtil.addStacksToNBT(stack, contents);
        }
        return stack;
    }

    @Override
    public void validate(ValidationContext context) {
        super.validate(context);
        for (int i = 0; i < entries.size(); i++) {
            entries.get(i).validate(context.forChild(".entry[" + i + "]"));
        }
    }

    static final class Serializer extends LootItemConditionalFunction.Serializer<LegacyContainerContentsFunction> {
        @Override
        public LegacyContainerContentsFunction deserialize(JsonObject json, JsonDeserializationContext context,
                LootItemCondition[] conditions) {
            var entries = GsonHelper.getAsObject(json, "entries", context, LootPoolEntryContainer[].class);
            return new LegacyContainerContentsFunction(conditions, Arrays.asList(entries));
        }

        @Override
        public void serialize(JsonObject json, LegacyContainerContentsFunction function, JsonSerializationContext context) {
            super.serialize(json, function, context);
            json.add("entries", context.serialize(function.entries));
        }
    }
}
