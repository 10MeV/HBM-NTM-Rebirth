package com.hbm.ntm.pollution;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.config.RadiationConfig;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Shared datapack predicates for legacy pollution-dependent loot/equipment. */
public final class PollutionLootConditions {
    private static final DeferredRegister<LootItemConditionType> TYPES =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, HbmNtm.MOD_ID);
    private static final RegistryObject<LootItemConditionType> RANGE = TYPES.register("pollution_range",
            () -> new LootItemConditionType(new ConditionSerializer(false)));
    private static final RegistryObject<LootItemConditionType> LOG_CHANCE = TYPES.register("pollution_log_chance",
            () -> new LootItemConditionType(new ConditionSerializer(true)));

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    private record Condition(PollutionType pollution, boolean weaponReduction, Double min, Double max,
            boolean minExclusive, boolean maxExclusive, Double logFactor) implements LootItemCondition {
        @Override
        public LootItemConditionType getType() {
            return logFactor == null ? RANGE.get() : LOG_CHANCE.get();
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return Set.of(LootContextParams.ORIGIN);
        }

        @Override
        public boolean test(LootContext context) {
            float value = PollutionManager.getPollution(context.getLevel(),
                    BlockPos.containing(context.getParam(LootContextParams.ORIGIN)), pollution);
            if (weaponReduction) {
                value -= RadiationConfig.mobWeaponSootReduction();
            }
            if (min != null && !(minExclusive ? value > min : value >= min)) {
                return false;
            }
            if (max != null && !(maxExclusive ? value < max : value <= max)) {
                return false;
            }
            // Preserve getSkelegun's > rejection, including its NaN boundary.
            return logFactor == null || !(context.getRandom().nextDouble() > Math.log(value) * logFactor);
        }
    }

    private record ConditionSerializer(boolean logarithmic) implements Serializer<Condition> {
        @Override
        public void serialize(JsonObject json, Condition condition, JsonSerializationContext context) {
            json.addProperty("pollution", condition.pollution().id());
            json.addProperty("weapon_soot_reduction", condition.weaponReduction());
            if (condition.min() != null) json.addProperty("min", condition.min());
            if (condition.max() != null) json.addProperty("max", condition.max());
            json.addProperty("min_exclusive", condition.minExclusive());
            json.addProperty("max_exclusive", condition.maxExclusive());
            if (condition.logFactor() != null) json.addProperty("factor", condition.logFactor());
        }

        @Override
        public Condition deserialize(JsonObject json, JsonDeserializationContext context) {
            PollutionType type = PollutionType.byName(GsonHelper.getAsString(json, "pollution"));
            if (type == null) throw new com.google.gson.JsonSyntaxException("Unknown pollution type");
            return new Condition(type, GsonHelper.getAsBoolean(json, "weapon_soot_reduction", false),
                    json.has("min") ? GsonHelper.getAsDouble(json, "min") : null,
                    json.has("max") ? GsonHelper.getAsDouble(json, "max") : null,
                    GsonHelper.getAsBoolean(json, "min_exclusive", false),
                    GsonHelper.getAsBoolean(json, "max_exclusive", false),
                    logarithmic ? GsonHelper.getAsDouble(json, "factor") : null);
        }
    }

    private PollutionLootConditions() { }
}
