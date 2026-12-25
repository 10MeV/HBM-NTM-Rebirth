package com.hbm.ntm.itempool;

import com.google.gson.*;
import com.hbm.entity.mob.glyphid.EntityGlyphid;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.blockentity.BoilerBlockEntity;
import com.hbm.ntm.blockentity.CargoElevatorBlockEntity;
import com.hbm.ntm.blockentity.FoundryBaseBlockEntity;
import com.hbm.ntm.blockentity.FoundrySlagBlockEntity;
import com.hbm.ntm.entity.mob.EntityPigeon;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.HbmFluidContainerItem;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.Serializer;
import net.minecraft.world.level.storage.loot.functions.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.level.storage.loot.predicates.*;
import net.minecraft.world.level.storage.loot.providers.number.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Context operators only: drop identities, counts, probabilities and branching belong to datapacks. */
public final class LegacyLootOperators {
    public static final LootContextParam<Boolean> RECENTLY_HIT = new LootContextParam<>(
            new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "recently_hit"));
    public static final LootContextParam<Integer> EVENT_LOOTING = new LootContextParam<>(
            new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "event_looting"));
    public static final LootContextParam<String[]> PRINTED_LINES = new LootContextParam<>(
            new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "printed_lines"));
    public static final LootContextParam<com.hbm.inventory.material.Mats.MaterialStack> FOUNDRY_MATERIAL =
            new LootContextParam<>(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "foundry_material"));
    private static final DeferredRegister<LootNumberProviderType> NUMBERS =
            DeferredRegister.create(Registries.LOOT_NUMBER_PROVIDER_TYPE, HbmNtm.MOD_ID);
    private static final DeferredRegister<LootItemConditionType> CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, HbmNtm.MOD_ID);
    private static final DeferredRegister<LootItemFunctionType> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, HbmNtm.MOD_ID);
    private static final RegistryObject<LootNumberProviderType> VALUE = NUMBERS.register("context_value",
            () -> new LootNumberProviderType(new ValueSerializer()));
    private static final RegistryObject<LootNumberProviderType> CEIL_DIVIDED = NUMBERS.register("ceil_divided",
            () -> new LootNumberProviderType(new CeilDividedSerializer()));
    private static final RegistryObject<LootNumberProviderType> INTEGER_RANGE = NUMBERS.register("integer_range",
            () -> new LootNumberProviderType(new IntegerRangeSerializer()));
    private static final RegistryObject<LootItemConditionType> STATE = CONDITIONS.register("context_state",
            () -> new LootItemConditionType(new StateSerializer()));
    private static final RegistryObject<LootItemConditionType> BLOCK_TAG = CONDITIONS.register("block_tag",
            () -> new LootItemConditionType(new BlockTagSerializer()));
    private static final RegistryObject<LootItemFunctionType> COPY_PERSISTENT = FUNCTIONS.register("copy_persistent_block",
            () -> new LootItemFunctionType(new FunctionSerializer("persistent")));
    private static final RegistryObject<LootItemFunctionType> COUNT = FUNCTIONS.register("set_unbounded_count",
            () -> new LootItemFunctionType(new FunctionSerializer("count")));
    private static final RegistryObject<LootItemFunctionType> FLUID = FUNCTIONS.register("fill_fluid",
            () -> new LootItemFunctionType(new FunctionSerializer("fluid")));
    private static final RegistryObject<LootItemFunctionType> CONTAINER = FUNCTIONS.register("copy_container_item",
            () -> new LootItemFunctionType(new FunctionSerializer("container")));
    private static final RegistryObject<LootItemFunctionType> FOUNDRY_SCRAP = FUNCTIONS.register("copy_foundry_scrap",
            () -> new LootItemFunctionType(new FunctionSerializer("foundry_scrap")));
    private static final RegistryObject<LootItemFunctionType> SKULL_OWNER = FUNCTIONS.register("copy_skull_owner",
            () -> new LootItemFunctionType(new FunctionSerializer("skull_owner")));
    private static final RegistryObject<LootItemFunctionType> CART_CONTENTS = FUNCTIONS.register("copy_cart_contents",
            () -> new LootItemFunctionType(new FunctionSerializer("cart_contents")));
    private static final RegistryObject<LootItemFunctionType> PRINTED_TEXT = FUNCTIONS.register("copy_printed_text",
            () -> new LootItemFunctionType(new FunctionSerializer("printed_text")));
    static final RegistryObject<LootItemFunctionType> LEGACY_CONTENTS = FUNCTIONS.register("set_legacy_contents",
            () -> new LootItemFunctionType(new LegacyContainerContentsFunction.Serializer()));
    static final RegistryObject<LootItemFunctionType> BLUEPRINT_POOL = FUNCTIONS.register("set_blueprint_pool",
            () -> new LootItemFunctionType(new BlueprintPoolFunction.Serializer()));
    private static final RegistryObject<LootItemConditionType> DYNAMIC_DROP_PRESENT = CONDITIONS.register("dynamic_drop_present",
            () -> new LootItemConditionType(new DynamicDropPresentSerializer()));

    public static void register(IEventBus bus) {
        MachineLootOperators.register(bus);
        NUMBERS.register(bus);
        CONDITIONS.register(bus);
        FUNCTIONS.register(bus);
    }

    private record Value(String field, float multiplier, float offset, float lootingMultiplier) implements NumberProvider {
        @Override public LootNumberProviderType getType() { return VALUE.get(); }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() {
            return switch (field) {
                case "glyphid_scale", "max_health" -> Set.of(LootContextParams.THIS_ENTITY);
                case "cargo_height" -> Set.of(LootContextParams.BLOCK_ENTITY);
                case "tool_count", "fortune" -> Set.of(LootContextParams.TOOL);
                default -> Set.of();
            };
        }
        @Override public float getFloat(LootContext context) {
            float value = switch (field) {
                case "looting" -> looting(context);
                case "tool_count" -> context.getParam(LootContextParams.TOOL).getCount();
                case "fortune" -> net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
                        net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE, context.getParam(LootContextParams.TOOL));
                case "max_health" -> context.getParamOrNull(LootContextParams.THIS_ENTITY)
                        instanceof net.minecraft.world.entity.LivingEntity living ? living.getMaxHealth() : 0;
                // The cast precedes multiplication in EntityGlyphid#dropFewItems.
                case "glyphid_scale" -> context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof EntityGlyphid glyphid
                        ? (int) glyphid.getScale() : 0;
                case "cargo_height" -> context.getParamOrNull(LootContextParams.BLOCK_ENTITY) instanceof CargoElevatorBlockEntity elevator
                        ? elevator.getHeight() : 0;
                default -> throw new IllegalStateException(field);
            };
            return value * multiplier + offset
                    + (lootingMultiplier == 0 ? 0 : looting(context) * lootingMultiplier);
        }
    }

    private static final class ValueSerializer implements Serializer<Value> {
        @Override public Value deserialize(JsonObject json, JsonDeserializationContext context) {
            String field = GsonHelper.getAsString(json, "field");
            if (!Set.of("looting", "glyphid_scale", "cargo_height", "max_health", "tool_count", "fortune").contains(field))
                throw new JsonSyntaxException("Unknown loot context field " + field);
            return new Value(field, GsonHelper.getAsFloat(json, "multiplier", 1),
                    GsonHelper.getAsFloat(json, "offset", 0), GsonHelper.getAsFloat(json, "looting_multiplier", 0));
        }
        @Override public void serialize(JsonObject json, Value value, JsonSerializationContext context) {
            json.addProperty("field", value.field());
            json.addProperty("multiplier", value.multiplier());
            json.addProperty("offset", value.offset());
            json.addProperty("looting_multiplier", value.lootingMultiplier());
        }
    }

    /** Generic integer draw with explicit gating and draw-order parameters declared by a datapack. */
    private record IntegerRange(NumberProvider min, NumberProvider max, NumberProvider enabled,
                                NumberProvider discardBound, NumberProvider factor,
                                int clampMin, int offset, int fallback, int resultMax, boolean factorAfterDraw) implements NumberProvider {
        @Override public LootNumberProviderType getType() { return INTEGER_RANGE.get(); }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() {
            var params = new java.util.HashSet<LootContextParam<?>>();
            for (NumberProvider provider : new NumberProvider[] {min, max, enabled, discardBound, factor})
                params.addAll(provider.getReferencedContextParams());
            return Set.copyOf(params);
        }
        @Override public float getFloat(LootContext context) { return getInt(context); }
        @Override public int getInt(LootContext context) {
            if (enabled.getInt(context) <= 0) return fallback;
            int multiplier = factorAfterDraw ? 1 : factor.getInt(context);
            int discard = discardBound.getInt(context);
            if (discard > 0) context.getRandom().nextInt(discard);
            int lower = min.getInt(context), upper = max.getInt(context);
            if (upper < lower || (long) upper - lower >= Integer.MAX_VALUE)
                throw new IllegalStateException("Invalid loot integer range " + lower + ".." + upper);
            int draw = lower == upper ? lower : lower + context.getRandom().nextInt(upper - lower + 1);
            if (factorAfterDraw) multiplier = factor.getInt(context);
            long result = ((long) Math.max(draw, clampMin) + offset) * multiplier;
            result = Math.min(result, resultMax);
            return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, result));
        }
    }

    private static final class IntegerRangeSerializer implements Serializer<IntegerRange> {
        @Override public IntegerRange deserialize(JsonObject json, JsonDeserializationContext context) {
            return new IntegerRange(context.deserialize(json.get("min"), NumberProvider.class),
                    context.deserialize(json.get("max"), NumberProvider.class),
                    json.has("enabled") ? context.deserialize(json.get("enabled"), NumberProvider.class) : ConstantValue.exactly(1),
                    json.has("discard_bound") ? context.deserialize(json.get("discard_bound"), NumberProvider.class) : ConstantValue.exactly(0),
                    json.has("factor") ? context.deserialize(json.get("factor"), NumberProvider.class) : ConstantValue.exactly(1),
                    GsonHelper.getAsInt(json, "clamp_min", Integer.MIN_VALUE), GsonHelper.getAsInt(json, "offset", 0),
                    GsonHelper.getAsInt(json, "fallback", 0), GsonHelper.getAsInt(json, "result_max", Integer.MAX_VALUE),
                    GsonHelper.getAsBoolean(json, "factor_after_draw", false));
        }
        @Override public void serialize(JsonObject json, IntegerRange value, JsonSerializationContext context) {
            json.add("min", context.serialize(value.min(), NumberProvider.class));
            json.add("max", context.serialize(value.max(), NumberProvider.class));
            json.add("enabled", context.serialize(value.enabled(), NumberProvider.class));
            json.add("discard_bound", context.serialize(value.discardBound(), NumberProvider.class));
            json.add("factor", context.serialize(value.factor(), NumberProvider.class));
            json.addProperty("clamp_min", value.clampMin());
            json.addProperty("offset", value.offset());
            json.addProperty("fallback", value.fallback());
            json.addProperty("result_max", value.resultMax());
            json.addProperty("factor_after_draw", value.factorAfterDraw());
        }
    }

    /** Division must precede ceiling, matching legacy float health/divider at integer boundaries. */
    private record CeilDivided(NumberProvider value, float divisor, int maximum) implements NumberProvider {
        @Override public LootNumberProviderType getType() { return CEIL_DIVIDED.get(); }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() { return value.getReferencedContextParams(); }
        @Override public float getFloat(LootContext context) {
            return Math.min((float) Math.ceil(value.getFloat(context) / divisor), maximum);
        }
    }

    private static final class CeilDividedSerializer implements Serializer<CeilDivided> {
        @Override public CeilDivided deserialize(JsonObject json, JsonDeserializationContext context) {
            float divisor = GsonHelper.getAsFloat(json, "divisor");
            int maximum = GsonHelper.getAsInt(json, "maximum", Integer.MAX_VALUE);
            if (!Float.isFinite(divisor) || divisor <= 0 || maximum < 0)
                throw new JsonSyntaxException("Invalid ceiling division bounds");
            return new CeilDivided(context.deserialize(json.get("value"), NumberProvider.class), divisor, maximum);
        }
        @Override public void serialize(JsonObject json, CeilDivided value, JsonSerializationContext context) {
            json.add("value", context.serialize(value.value()));
            json.addProperty("divisor", value.divisor()); json.addProperty("maximum", value.maximum());
        }
    }

    /** Matches the captured block state, without looking up a possibly changed world position. */
    private record BlockTag(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag) implements LootItemCondition {
        @Override public LootItemConditionType getType() { return BLOCK_TAG.get(); }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() { return Set.of(LootContextParams.BLOCK_STATE); }
        @Override public boolean test(LootContext context) {
            var state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
            return state != null && state.is(tag);
        }
    }

    private static final class BlockTagSerializer implements Serializer<BlockTag> {
        @Override public BlockTag deserialize(JsonObject json, JsonDeserializationContext context) {
            return new BlockTag(net.minecraft.tags.TagKey.create(Registries.BLOCK,
                    new net.minecraft.resources.ResourceLocation(GsonHelper.getAsString(json, "tag"))));
        }
        @Override public void serialize(JsonObject json, BlockTag value, JsonSerializationContext context) {
            json.addProperty("tag", value.tag().location().toString());
        }
    }

    /** Reads a captured native dynamic-drop provider; it must not roll a second table. */
    private record DynamicDropPresent(net.minecraft.resources.ResourceLocation name) implements LootItemCondition {
        @Override public LootItemConditionType getType() { return DYNAMIC_DROP_PRESENT.get(); }
        @Override public boolean test(LootContext context) {
            boolean[] present = {false};
            context.addDynamicDrops(name, stack -> { if (!stack.isEmpty()) present[0] = true; });
            return present[0];
        }
    }

    private static final class DynamicDropPresentSerializer implements Serializer<DynamicDropPresent> {
        @Override public DynamicDropPresent deserialize(JsonObject json, JsonDeserializationContext context) {
            return new DynamicDropPresent(new net.minecraft.resources.ResourceLocation(GsonHelper.getAsString(json, "name")));
        }
        @Override public void serialize(JsonObject json, DynamicDropPresent value, JsonSerializationContext context) {
            json.addProperty("name", value.name().toString());
        }
    }

    private record State(String state, boolean expected, int bound, int threshold) implements LootItemCondition {
        @Override public LootItemConditionType getType() { return STATE.get(); }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() {
            return switch (state) {
                case "wet", "fat", "player_random_int_zero", "baby", "cow", "max_health_above",
                        "skeleton", "wither_skeleton", "zombie", "creeper", "magma_cube", "slime", "player", "hostile", "player_reputation_at_least",
                        "drone_express", "drone_chunkloading", "cart_base", "cart_empty", "cart_powder", "cart_semtex",
                        "cart_destroyer", "crate_cart_oversized" -> Set.of(LootContextParams.THIS_ENTITY);
                case "boiler_exploded", "radiobox_infinite", "pneumatic_clutter_keeps_contents" -> Set.of(LootContextParams.BLOCK_ENTITY);
                case "rbmk_lid_standard", "rbmk_lid_glass" -> Set.of(LootContextParams.BLOCK_STATE);
                case "skeleton_killer" -> Set.of(LootContextParams.KILLER_ENTITY);
                default -> Set.of();
            };
        }
        @Override public boolean test(LootContext context) {
            Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
            boolean actual = switch (state) {
                case "wet" -> entity != null && entity.isInWaterRainOrBubble();
                case "fat" -> entity instanceof EntityPigeon pigeon && pigeon.isFat();
                case "baby" -> entity instanceof net.minecraft.world.entity.LivingEntity living && living.isBaby();
                case "cow" -> entity instanceof net.minecraft.world.entity.animal.Cow;
                case "max_health_above" -> entity instanceof net.minecraft.world.entity.LivingEntity living && living.getMaxHealth() > threshold;
                case "skeleton" -> entity instanceof net.minecraft.world.entity.monster.Skeleton;
                case "wither_skeleton" -> entity instanceof net.minecraft.world.entity.monster.WitherSkeleton;
                case "zombie" -> entity instanceof net.minecraft.world.entity.monster.Zombie;
                case "creeper" -> entity instanceof net.minecraft.world.entity.monster.Creeper;
                case "magma_cube" -> entity instanceof net.minecraft.world.entity.monster.MagmaCube;
                case "slime" -> entity instanceof net.minecraft.world.entity.monster.Slime;
                case "player" -> entity instanceof net.minecraft.world.entity.player.Player;
                case "hostile" -> entity instanceof net.minecraft.world.entity.monster.Enemy;
                case "player_reputation_at_least" -> entity instanceof net.minecraft.world.entity.player.Player player
                        && com.hbm.ntm.player.HbmPlayerProperties.hasReputationAtLeast(player, threshold);
                case "drone_express" -> entity instanceof com.hbm.ntm.entity.item.DeliveryDroneEntity drone && drone.express();
                case "drone_chunkloading" -> entity instanceof com.hbm.ntm.entity.item.DeliveryDroneEntity drone && drone.chunkLoading();
                case "cart_base" -> entity instanceof com.hbm.ntm.entity.cart.NtmMinecartEntity cart && cart.getBase().legacyId() == threshold;
                case "cart_empty" -> entity instanceof com.hbm.ntm.entity.cart.NtmMinecartEntity cart
                        && cart.cartType() == com.hbm.ntm.entity.cart.NtmMinecartType.EMPTY;
                case "cart_powder" -> entity instanceof com.hbm.ntm.entity.cart.NtmMinecartEntity cart
                        && cart.cartType() == com.hbm.ntm.entity.cart.NtmMinecartType.POWDER;
                case "cart_semtex" -> entity instanceof com.hbm.ntm.entity.cart.NtmMinecartEntity cart
                        && cart.cartType() == com.hbm.ntm.entity.cart.NtmMinecartType.SEMTEX;
                case "cart_destroyer" -> entity instanceof com.hbm.ntm.entity.cart.NtmMinecartEntity cart
                        && cart.cartType() == com.hbm.ntm.entity.cart.NtmMinecartType.DESTROYER;
                case "crate_cart_oversized" -> entity instanceof com.hbm.ntm.entity.cart.NtmCrateMinecartEntity cart && cart.hasOversizedDrop();
                case "rbmk_lid_standard", "rbmk_lid_glass" -> {
                    var blockState = context.getParamOrNull(LootContextParams.BLOCK_STATE);
                    yield blockState != null && blockState.hasProperty(com.hbm.ntm.block.RBMKColumnBlock.LID)
                            && blockState.getValue(com.hbm.ntm.block.RBMKColumnBlock.LID)
                            == (state.equals("rbmk_lid_glass") ? com.hbm.ntm.block.RBMKColumnBlock.LidType.GLASS
                                    : com.hbm.ntm.block.RBMKColumnBlock.LidType.STANDARD);
                }
                case "radiobox_infinite" -> context.getParamOrNull(LootContextParams.BLOCK_ENTITY)
                        instanceof com.hbm.ntm.blockentity.RadioboxBlockEntity box && box.isInfinite();
                case "boiler_exploded" -> context.getParamOrNull(LootContextParams.BLOCK_ENTITY) instanceof BoilerBlockEntity boiler
                        && boiler.hasExploded();
                case "crate_keep_contents" -> com.hbm.ntm.config.ServerConfig.crateKeepContentsEnabled();
                case "pneumatic_clutter_keeps_contents" -> context.getParamOrNull(LootContextParams.BLOCK_ENTITY)
                        instanceof com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity clutter
                        && clutter.keepsContentsInDrop();
                case "random_int_zero" -> context.getRandom().nextInt(bound) == 0;
                case "random_int_at_least" -> context.getRandom().nextInt(bound) >= threshold;
                case "player_random_int_zero" -> entity instanceof net.minecraft.world.entity.player.Player player
                        && player.getRandom().nextInt(bound) == 0;
                case "random_int_below_looting" -> context.getRandom().nextInt(bound) - looting(context) < threshold;
                case "recently_hit" -> Boolean.TRUE.equals(context.getParamOrNull(RECENTLY_HIT));
                case "skeleton_killer" -> context.getParamOrNull(LootContextParams.KILLER_ENTITY)
                        instanceof net.minecraft.world.entity.monster.AbstractSkeleton;
                default -> throw new IllegalStateException(state);
            };
            return actual == expected;
        }
    }

    private static final class StateSerializer implements Serializer<State> {
        @Override public State deserialize(JsonObject json, JsonDeserializationContext context) {
            String state = GsonHelper.getAsString(json, "state");
            int bound = GsonHelper.getAsInt(json, "bound", 1);
            if (!Set.of("wet", "fat", "boiler_exploded", "random_int_zero", "random_int_at_least", "player_random_int_zero", "crate_keep_contents", "pneumatic_clutter_keeps_contents",
                    "random_int_below_looting", "recently_hit", "skeleton_killer", "baby", "cow", "radiobox_infinite", "max_health_above",
                    "skeleton", "wither_skeleton", "zombie", "creeper", "magma_cube", "slime", "player", "hostile", "player_reputation_at_least",
                    "drone_express", "drone_chunkloading", "cart_base", "cart_empty", "cart_powder", "cart_semtex",
                    "cart_destroyer", "crate_cart_oversized", "rbmk_lid_standard", "rbmk_lid_glass").contains(state) || bound < 1)
                throw new JsonSyntaxException("Invalid loot context state " + state);
            return new State(state, GsonHelper.getAsBoolean(json, "expected", true), bound,
                    GsonHelper.getAsInt(json, "threshold", 0));
        }
        @Override public void serialize(JsonObject json, State value, JsonSerializationContext context) {
            json.addProperty("state", value.state());
            json.addProperty("expected", value.expected());
            json.addProperty("bound", value.bound());
            json.addProperty("threshold", value.threshold());
        }
    }

    private static final class Function extends LootItemConditionalFunction {
        private final String operation;
        private final NumberProvider count;
        private final String fluid;
        private final int amount;
        private Function(LootItemCondition[] conditions, String operation, NumberProvider count, String fluid, int amount) {
            super(conditions);
            this.operation = operation;
            this.count = count;
            this.fluid = fluid;
            this.amount = amount;
        }
        @Override public LootItemFunctionType getType() {
            return switch (operation) {
                case "persistent" -> COPY_PERSISTENT.get();
                case "count" -> COUNT.get();
                case "container" -> CONTAINER.get();
                case "foundry_scrap" -> FOUNDRY_SCRAP.get();
                case "skull_owner" -> SKULL_OWNER.get();
                case "cart_contents" -> CART_CONTENTS.get();
                case "printed_text" -> PRINTED_TEXT.get();
                default -> FLUID.get();
            };
        }
        @Override public Set<LootContextParam<?>> getReferencedContextParams() {
            return switch (operation) {
                case "persistent", "container", "foundry_scrap" -> Set.of(LootContextParams.BLOCK_ENTITY);
                case "count" -> count.getReferencedContextParams();
                case "skull_owner", "cart_contents" -> Set.of(LootContextParams.THIS_ENTITY);
                default -> Set.of();
            };
        }
        @Override protected ItemStack run(ItemStack stack, LootContext context) {
            switch (operation) {
                case "persistent" -> {
                    if (context.getParamOrNull(LootContextParams.BLOCK_ENTITY) instanceof HbmPersistentBlockState persistent)
                        persistent.writePersistentStateToStack(stack);
                }
                case "count" -> stack.setCount(Math.max(0, count.getInt(context)));
                case "skull_owner" -> {
                    if (context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof net.minecraft.world.entity.player.Player player)
                        stack.getOrCreateTag().putString("SkullOwner", player.getDisplayName().getString());
                }
                case "cart_contents" -> {
                    if (context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof com.hbm.ntm.entity.cart.NtmCrateMinecartEntity cart) {
                        var contents = cart.saveContentsToItemTag();
                        if (!contents.isEmpty()) stack.getOrCreateTag().merge(contents);
                    }
                }
                case "printed_text" -> {
                    String[] lines = context.getParamOrNull(PRINTED_LINES);
                    if (lines != null) {
                        ItemStack text = com.hbm.ntm.util.HbmItemStackUtil.addTooltipToStack(stack.copy(), lines);
                        stack.getOrCreateTagElement("display").put("Lore", text.getTagElement("display").get("Lore").copy());
                    }
                }
                case "container" -> {
                    var blockEntity = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
                    ItemStack snapshot = null;
                    if (blockEntity instanceof com.hbm.ntm.blockentity.StorageCrateBlockEntity crate)
                        snapshot = crate.createDroppedStack();
                    else if (blockEntity instanceof com.hbm.ntm.blockentity.MassStorageBlockEntity storage)
                        snapshot = storage.createDroppedStack();
                    else if (blockEntity instanceof com.hbm.ntm.blockentity.SupplyCrateBlockEntity supply)
                        snapshot = supply.createDroppedStack();
                    else if (blockEntity instanceof com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity mono)
                        snapshot = mono.createDroppedStack(stack.getItem());
                    else if (blockEntity instanceof com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity clutter)
                        snapshot = clutter.createDroppedStack(stack.getItem());
                    // Only copy state. Datapack-selected item/count/functions remain authoritative.
                    if (snapshot != null && snapshot.hasTag()) {
                        var merged = snapshot.getTag().copy();
                        if (stack.hasTag()) merged.merge(stack.getTag());
                        stack.setTag(merged);
                    }
                }
                case "foundry_scrap" -> {
                    var blockEntity = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
                    com.hbm.inventory.material.Mats.MaterialStack material = context.getParamOrNull(FOUNDRY_MATERIAL);
                    if (material == null && blockEntity instanceof FoundryBaseBlockEntity foundry
                            && foundry.getMaterialType() != null && foundry.getAmount() > 0) {
                        material = new com.hbm.inventory.material.Mats.MaterialStack(
                                foundry.getMaterialType(), foundry.getAmount());
                    } else if (material == null && blockEntity instanceof FoundrySlagBlockEntity slag
                            && slag.getMaterialType() != null && slag.getAmount() > 0) {
                        material = new com.hbm.inventory.material.Mats.MaterialStack(
                                slag.getMaterialType(), slag.getAmount());
                    }
                    if (material == null || material.isEmpty()) {
                        stack.setCount(0);
                    } else {
                        stack.getOrCreateTag().putInt("mat", material.material.id);
                        stack.getOrCreateTag().putInt("amount", material.amount);
                    }
                }
                case "fluid" -> {
                    if (stack.getItem() instanceof HbmFluidContainerItem container)
                        container.setFluid(stack, HbmFluids.fromName(fluid), amount, 0);
                }
                default -> throw new IllegalStateException(operation);
            }
            return stack;
        }
    }

    private static final class FunctionSerializer extends LootItemConditionalFunction.Serializer<Function> {
        private final String operation;
        private FunctionSerializer(String operation) { this.operation = operation; }
        @Override public Function deserialize(JsonObject json, JsonDeserializationContext context, LootItemCondition[] conditions) {
            NumberProvider count = operation.equals("count")
                    ? context.deserialize(json.get("count"), NumberProvider.class) : null;
            String fluid = operation.equals("fluid") ? GsonHelper.getAsString(json, "fluid") : null;
            int amount = operation.equals("fluid") ? GsonHelper.getAsInt(json, "amount") : 0;
            if (operation.equals("fluid") && (amount < 1 || HbmFluids.fromName(fluid) == HbmFluids.NONE))
                throw new JsonSyntaxException("Invalid loot fluid " + fluid);
            return new Function(conditions, operation, count, fluid, amount);
        }
        @Override public void serialize(JsonObject json, Function value, JsonSerializationContext context) {
            super.serialize(json, value, context);
            if (value.count != null) json.add("count", context.serialize(value.count));
            if (value.fluid != null) { json.addProperty("fluid", value.fluid); json.addProperty("amount", value.amount); }
        }
    }

    private static int looting(LootContext context) {
        Integer eventLevel = context.getParamOrNull(EVENT_LOOTING);
        return eventLevel == null ? context.getLootingModifier() : eventLevel;
    }

    private LegacyLootOperators() { }
}
