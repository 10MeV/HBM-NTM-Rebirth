package com.hbm.ntm.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Development inventory of the actual registry, not inferred from filenames or datagen. */
@PrefixGameTestTemplate(false)
public final class AllBlockMiningGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockInventory", timeoutTicks = 1000)
    public static void allRegisteredBlocksExposeMiningAndLootInventory(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var rows = new JsonArray();
        int stateCount = 0;
        for (var id : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!id.getNamespace().equals(HbmNtm.MOD_ID)) continue;
            Block block = BuiltInRegistries.BLOCK.get(id);
            var row = new JsonObject();
            row.addProperty("id", id.toString());
            row.addProperty("class", block.getClass().getName());
            row.addProperty("item", BuiltInRegistries.ITEM.getKey(block.asItem()).toString());
            row.addProperty("loot_table", block.getLootTable().toString());
            row.addProperty("raw_blast_resistance", Float.toString(block.getExplosionResistance()));
            var ancestry = new JsonArray();
            for (Class<?> type = block.getClass(); type != null; type = type.getSuperclass()) ancestry.add(type.getName());
            row.add("class_ancestry", ancestry);
            var methods = new JsonArray();
            for (String name : List.of("getDrops", "playerDestroy", "onDestroyedByPlayer", "playerWillDestroy",
                    "onRemove", "spawnAfterBreak", "getExpDrop", "canHarvestBlock", "getDestroyProgress",
                    "getDestroySpeed", "canDropFromExplosion", "wasExploded")) {
                var owners = new TreeSet<String>();
                for (var method : block.getClass().getMethods()) if (method.getName().equals(name)) owners.add(method.getDeclaringClass().getName());
                for (String owner : owners) methods.add(name + ":" + owner);
            }
            row.add("method_owners", methods);
            var states = new JsonArray();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                var entry = new JsonObject();
                entry.addProperty("state", state.toString());
                entry.addProperty("hardness_at_probe", Float.toString(state.getDestroySpeed(level, pos)));
                entry.addProperty("requires_correct_tool", state.requiresCorrectToolForDrops());
                entry.addProperty("has_block_entity", state.hasBlockEntity());
                var tags = new JsonArray();
                state.getTags().map(tag -> tag.location().toString()).sorted().forEach(tags::add);
                entry.add("tags", tags);
                var tools = new JsonObject();
                for (var tool : List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE,
                        Items.NETHERITE_PICKAXE, Items.WOODEN_AXE, Items.IRON_AXE, Items.WOODEN_SHOVEL,
                        Items.IRON_SHOVEL, Items.SHEARS, Items.WOODEN_HOE, Items.AIR)) {
                    var stack = new ItemStack(tool);
                    var data = new JsonObject();
                    data.addProperty("correct", !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state));
                    data.addProperty("speed", stack.getDestroySpeed(state));
                    tools.add(BuiltInRegistries.ITEM.getKey(tool).toString(), data);
                }
                entry.add("tools", tools);
                states.add(entry); stateCount++;
            }
            row.add("states", states); rows.add(row);
        }
        var report = new JsonObject();
        report.addProperty("block_count", rows.size()); report.addProperty("state_count", stateCount);
        report.addProperty("source", "Actual Forge server registry and bound datapack tags; hardness is a probe, not a gameplay assertion");
        report.add("blocks", rows);
        var vanilla = new JsonArray();
        for (var blockId : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!blockId.getNamespace().equals("minecraft")) continue;
            var block = BuiltInRegistries.BLOCK.get(blockId); var entry = new JsonObject();
            entry.addProperty("id", blockId.toString());
            entry.addProperty("item", BuiltInRegistries.ITEM.getKey(block.asItem()).toString());
            entry.addProperty("loot_table", block.getLootTable().toString());
            var possible = new JsonArray();
            for (var state : block.getStateDefinition().getPossibleStates()) possible.add(state.toString());
            entry.add("states", possible); vanilla.add(entry);
        }
        report.add("vanilla_blocks", vanilla);
        Path output = Path.of("../build-codex-all-block-mining/runtime-block-manifest.json");
        Files.createDirectories(output.getParent());
        Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n", StandardCharsets.UTF_8);
        HbmNtm.LOGGER.info("ALL_BLOCK_MINING_INVENTORY blocks={} states={} output={}", rows.size(), stateCount, output.toAbsolutePath());
        long registered = com.hbm.ntm.registry.ModBlocks.BLOCKS.getEntries().size();
        helper.assertTrue(rows.size() == registered, "Inventory matches every actual DeferredRegister block: " + registered);
        helper.succeed();
    }
}
