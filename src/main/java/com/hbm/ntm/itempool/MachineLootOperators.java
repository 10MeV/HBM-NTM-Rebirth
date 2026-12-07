package com.hbm.ntm.itempool;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import com.hbm.config.VersatileConfig;
import com.hbm.ntm.HbmNtm;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Context/config bridges; conversion identities and probabilities remain in current loot tables. */
public final class MachineLootOperators {
    private static final DeferredRegister<LootItemConditionType> CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, HbmNtm.MOD_ID);
    private static final DeferredRegister<LootItemFunctionType> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, HbmNtm.MOD_ID);
    private static final RegistryObject<LootItemConditionType> CONFIGURED_ZERO = CONDITIONS.register(
            "configured_random_int_zero", () -> new LootItemConditionType(new ConfiguredZeroSerializer()));
    private static final RegistryObject<LootItemFunctionType> COPY_TOOL_METADATA = FUNCTIONS.register(
            "copy_tool_metadata", () -> new LootItemFunctionType(new CopyToolMetadataSerializer()));

    private MachineLootOperators() { }

    public static void register(IEventBus bus) {
        CONDITIONS.register(bus);
        FUNCTIONS.register(bus);
    }

    private record ConfiguredZero(String config, int divisor) implements LootItemCondition {
        @Override public LootItemConditionType getType() { return CONFIGURED_ZERO.get(); }
        @Override public boolean test(LootContext context) {
            int sourceChance = switch (config) {
                case "waste_long" -> VersatileConfig.getLongDecayChance();
                case "waste_short" -> VersatileConfig.getShortDecayChance();
                default -> throw new IllegalStateException("Unvalidated machine loot config " + config);
            };
            int bound = sourceChance / divisor;
            return bound > 0 && context.getRandom().nextInt(bound) == 0;
        }
    }

    private static final class ConfiguredZeroSerializer implements Serializer<ConfiguredZero> {
        @Override public ConfiguredZero deserialize(JsonObject json, JsonDeserializationContext context) {
            String config = GsonHelper.getAsString(json, "config");
            int divisor = GsonHelper.getAsInt(json, "divisor", 1);
            if (!Set.of("waste_long", "waste_short").contains(config) || divisor <= 0) {
                throw new JsonSyntaxException("Invalid configured machine random-int chance " + config + "/" + divisor);
            }
            return new ConfiguredZero(config, divisor);
        }
        @Override public void serialize(JsonObject json, ConfiguredZero value, JsonSerializationContext context) {
            json.addProperty("config", value.config());
            json.addProperty("divisor", value.divisor());
        }
    }

    private static final class CopyToolMetadata extends LootItemConditionalFunction {
        private CopyToolMetadata(LootItemCondition[] conditions) { super(conditions); }
        @Override public LootItemFunctionType getType() { return COPY_TOOL_METADATA.get(); }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() { return Set.of(LootContextParams.TOOL); }
        @Override protected ItemStack run(ItemStack stack, LootContext context) {
            ItemStack input = context.getParamOrNull(LootContextParams.TOOL);
            if (input != null) stack.setDamageValue(input.getDamageValue());
            return stack;
        }
    }

    private static final class CopyToolMetadataSerializer extends LootItemConditionalFunction.Serializer<CopyToolMetadata> {
        @Override public CopyToolMetadata deserialize(JsonObject json, JsonDeserializationContext context,
                LootItemCondition[] conditions) { return new CopyToolMetadata(conditions); }
    }
}
