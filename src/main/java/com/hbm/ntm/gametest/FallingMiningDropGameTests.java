package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.entity.item.LegacyFallingBlockEntity;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Actual terminal falling tick and current datapack resolution, including table overrides. */
@PrefixGameTestTemplate(false)
public final class FallingMiningDropGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingProductionDomain", timeoutTicks = 1200)
    public static void everyRegisteredFallingTableResolvesAllStatesAndActualDefaultTimeout(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 10, 3));
        var age = LegacyFallingBlockEntity.class.getDeclaredField("fallingTicks"); age.setAccessible(true);
        int blocks = 0, states = 0, actualTicks = 0; var errors = new ArrayList<String>();
        for (var id : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!id.getNamespace().equals(HbmNtm.MOD_ID)) continue;
            var block = BuiltInRegistries.BLOCK.get(id); var tableId = tableId(id);
            helper.assertTrue(HbmItemPoolRegistry.hasTable(level, tableId), "Every registered carried block has an explicit falling table: " + id);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                var drops = HbmItemPoolRegistry.rollTable(level, tableId, params(helper, state, pos), RandomSource.create(17));
                if (drops.stream().mapToInt(ItemStack::getCount).sum() > 1) errors.add("Source direct path must produce at most one item: " + state + " " + drops);
                states++;
            }
            // Air-material beam markers/spotlights deliberately retire before any terminal drop.
            if (!com.hbm.ntm.block.LegacySpotlightBlock.isLegacySpotlight(block) && !id.getPath().equals("floodlight_beam")) {
                var state = block.defaultBlockState();
                var expected = HbmItemPoolRegistry.rollTable(level, tableId, params(helper, state, pos), RandomSource.create(17));
                var actual = timeout(helper, state, pos, age, 17);
                if (!same(actual, expected)) errors.add("Actual timeout does not use current source table: " + id + " actual=" + actual + " expected=" + expected);
                actualTicks++;
            }
            blocks++;
        }
        HbmNtm.LOGGER.info("ALL_FALLING_PRODUCTION blocks={} states={} actual_ticks={} errors={}", blocks, states, actualTicks, errors);
        helper.assertTrue(errors.isEmpty(), "Complete falling runtime dispatch: " + errors); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fallingProductionOverride")
    public static void fallingActualTimeoutHonorsEmptyAndMultiplePoolReloadWithoutFallback(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true);
        @SuppressWarnings("unchecked") Map<LootDataId<?>, Object> previous = (Map<LootDataId<?>, Object>) field.get(manager);
        var age = LegacyFallingBlockEntity.class.getDeclaredField("fallingTicks"); age.setAccessible(true);
        var pos = helper.absolutePos(new BlockPos(3, 10, 3)); var state = com.hbm.ntm.registry.ModBlocks.legacyBlock("ore_sulfur").get().defaultBlockState();
        var id = tableId(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        try {
            for (boolean empty : List.of(true, false)) {
                var replacement = new HashMap<>(previous);
                var table = empty ? LootTable.EMPTY : net.minecraftforge.common.ForgeHooks.loadLootTable(
                        Deserializers.createLootTableSerializer().create(), id, com.google.gson.JsonParser.parseString("""
                        {"type":"minecraft:block","pools":[
                         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[{"function":"hbm_ntm_rebirth:set_unbounded_count","count":65},{"function":"minecraft:set_nbt","tag":"{fallingAudit:7}"}]}]},
                         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald","functions":[{"function":"minecraft:set_count","count":3}]}]}]}
                        """), true);
                replacement.put(new LootDataId<>(LootDataType.TABLE, id), table); field.set(manager, Map.copyOf(replacement));
                var actual = timeout(helper, state, pos, age, 29);
                if (empty) helper.assertTrue(actual.isEmpty(), "Empty current falling table suppresses all Java fallback");
                else helper.assertTrue(actual.stream().filter(s -> s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == 65
                        && actual.stream().filter(s -> s.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum() == 3
                        && actual.stream().filter(s -> s.is(Items.DIAMOND)).allMatch(s -> s.hasTag() && s.getTag().getInt("fallingAudit") == 7),
                        "Actual terminal path delivers every pool, split count and NBT");
            }
        } finally { field.set(manager, previous); }
        helper.succeed();
    }

    private static ResourceLocation tableId(ResourceLocation block) {
        return new ResourceLocation(HbmNtm.MOD_ID, "blocks/falling/" + (block.getNamespace().equals(HbmNtm.MOD_ID) ? "" : block.getNamespace() + "/") + block.getPath());
    }
    private static LootParams params(GameTestHelper helper, BlockState state, BlockPos pos) {
        return new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, ItemStack.EMPTY).create(LootContextParamSets.BLOCK);
    }
    private static List<ItemStack> timeout(GameTestHelper helper, BlockState state, BlockPos pos, java.lang.reflect.Field age, long seed) throws Exception {
        var level = helper.getLevel(); var area = new AABB(pos).inflate(2); var before = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(ItemEntity::getUUID).collect(java.util.stream.Collectors.toSet());
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2); level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
        var entity = LegacyFallingBlockEntity.create(level, pos, state);
        var randomField = java.util.Arrays.stream(net.minecraft.world.entity.Entity.class.getDeclaredFields())
                .filter(f -> f.getType() == RandomSource.class).findFirst().orElseThrow(); randomField.setAccessible(true);
        ((RandomSource) randomField.get(entity)).setSeed(seed); age.setInt(entity, 600);
        try {
            entity.tick(); helper.assertTrue(entity.isRemoved(), "Actual falling terminal tick retires entity");
            return level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(e -> !before.contains(e.getUUID())).map(e -> e.getItem().copy()).toList();
        } finally { entity.discard(); level.getEntitiesOfClass(ItemEntity.class, area).stream().filter(e -> !before.contains(e.getUUID())).forEach(ItemEntity::discard); }
    }
    private static boolean same(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!ItemStack.matches(a.get(i), b.get(i))) return false;
        return true;
    }
}
