package com.hbm.ntm.itempool;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.recipe.LegacyBlueprintPools;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Source folder semantics: choose uniformly among distinct live recipe-pool names. */
final class BlueprintPoolFunction extends LootItemConditionalFunction {
    private final String prefix;

    private BlueprintPoolFunction(LootItemCondition[] conditions, String prefix) {
        super(conditions);
        this.prefix = prefix;
    }

    @Override
    public LootItemFunctionType getType() {
        return LegacyLootOperators.BLUEPRINT_POOL.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        var pools = LegacyBlueprintPools.matchingPools(context.getLevel().getRecipeManager(), prefix);
        if (pools.isEmpty()) {
            return ItemStack.EMPTY;
        }
        stack.getOrCreateTag().putString("pool", pools.get(context.getRandom().nextInt(pools.size())));
        return stack;
    }

    static final class Serializer extends LootItemConditionalFunction.Serializer<BlueprintPoolFunction> {
        @Override
        public BlueprintPoolFunction deserialize(JsonObject json, JsonDeserializationContext context,
                LootItemCondition[] conditions) {
            String prefix = GsonHelper.getAsString(json, "prefix");
            if (!prefix.equals(LegacyBlueprintPools.PREFIX_ALT)
                    && !prefix.equals(LegacyBlueprintPools.PREFIX_DISCOVER)
                    && !prefix.equals(LegacyBlueprintPools.PREFIX_SECRET)) {
                throw new JsonSyntaxException("Invalid blueprint pool prefix: " + prefix);
            }
            return new BlueprintPoolFunction(conditions, prefix);
        }

        @Override
        public void serialize(JsonObject json, BlueprintPoolFunction function, JsonSerializationContext context) {
            super.serialize(json, function, context);
            json.addProperty("prefix", function.prefix);
        }
    }
}
