package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.datagen.HbmBlockLootProvider;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Verifies actual datagen dispatch cannot replace the reviewed published rules. */
@PrefixGameTestTemplate(false)
public final class ReviewedLootDatagenGameTests {
    private static final List<String> REVIEWED = List.of(
            "glyphid_spawner",
            "barricade",
            "block_cap_fritz",
            "block_cap_korl",
            "block_cap_nuka",
            "block_cap_quantum",
            "block_cap_rad",
            "block_cap_sparkle",
            "block_meteor_molten",
            "block_meteor_treasure",
            "burning_earth",
            "cluster_depth_iron",
            "cluster_depth_titanium",
            "cluster_depth_tungsten",
            "deepslate_ore_alexandrite",
            "deepslate_ore_cobalt",
            "deepslate_ore_fluorite",
            "deepslate_ore_niter",
            "deepslate_ore_sulfur",
            "frozen_dirt",
            "frozen_grass",
            "frozen_log",
            "glyphid_base",
            "impact_dirt",
            "lox_barrel",
            "mush_block",
            "mush_block_stem",
            "oil_pipe",
            "ore_alexandrite",
            "ore_cobalt",
            "ore_depth_borax",
            "ore_depth_cinnebar",
            "ore_depth_nether_neodymium",
            "ore_depth_zirconium",
            "ore_fluorite",
            "ore_nether_coal",
            "ore_nether_cobalt",
            "ore_nether_fire",
            "ore_nether_sulfur",
            "ore_niter",
            "ore_sellafield_diamond",
            "ore_sellafield_emerald",
            "ore_sellafield_radgem",
            "ore_sulfur",
            "pink_barrel",
            "red_barrel",
            "stone_resource_malachite",
            "taint_barrel",
            "waste_earth",
            "waste_log",
            "waste_mycelium",
            "waste_trinitite",
            "waste_trinitite_red");

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reviewedLootDatagen", timeoutTicks = 1200)
    public static void datagenPreservesAllReviewedOrdinaryLootTables(GameTestHelper helper) throws Exception {
        var generated = new HashMap<ResourceLocation, LootTable>();
        new HbmBlockLootProvider().generate((id, builder) -> generated.put(id, builder.build()));
        var gson = net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create();
        for (String name : REVIEWED) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "blocks/" + name);
            try (var stream = ReviewedLootDatagenGameTests.class.getResourceAsStream("/data/" + HbmNtm.MOD_ID + "/loot_tables/blocks/" + name + ".json")) {
                helper.assertTrue(stream != null, "Published reviewed table " + id);
                var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
                var published = net.minecraftforge.common.ForgeHooks.loadLootTable(gson, id, json, true);
                helper.assertTrue(generated.containsKey(id), "Datagen emits reviewed table " + id);
                helper.assertTrue(gson.toJsonTree(published).equals(gson.toJsonTree(generated.get(id))),
                        "Datagen must preserve serialized conditions/functions/counts: " + id);
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_REVIEWED_DATAGEN_TABLES={}", REVIEWED.size());
        helper.succeed();
    }
}
