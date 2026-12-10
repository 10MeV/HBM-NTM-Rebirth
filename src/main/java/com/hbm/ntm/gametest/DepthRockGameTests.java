package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.ability.ToolAbilityConfiguration;
import com.hbm.ntm.ability.ToolAreaAbilities;
import com.hbm.ntm.ability.ToolHarvestAbilities;
import com.hbm.ntm.ability.ToolPreset;
import com.hbm.ntm.block.LegacyDepthBlock;
import com.hbm.ntm.item.HbmAbilityToolItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** BlockDepth / BlockDepthOre contracts, not a restriction on commands or creative world editing. */
@PrefixGameTestTemplate(false)
public final class DepthRockGameTests {
    private static final List<String> DEPTH_IDS = List.of("stone_depth", "ore_depth_cinnebar",
            "ore_depth_zirconium", "ore_depth_borax", "cluster_depth_iron", "cluster_depth_titanium",
            "cluster_depth_tungsten", "ore_alexandrite", "depth_brick", "depth_tiles", "depth_nether_brick",
            "depth_nether_tiles", "depth_dnt", "stone_depth_nether", "ore_depth_nether_neodymium",
            "deepslate_ore_alexandrite");

    private DepthRockGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "depthBlockIdentity")
    public static void allDepthCarriersAreUnbreakableAndOnlyDedicatedToolsAdvance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        FakePlayer player = player(level, "DepthProgress");
        try {
            for (String id : DEPTH_IDS) {
                Block block = ModBlocks.legacyBlock(id).get();
                if (!(block instanceof LegacyDepthBlock)) throw new AssertionError("source BlockDepth carrier missing: " + id);
                level.setBlock(pos, block.defaultBlockState(), 2);
                var state = level.getBlockState(pos);
                if (state.getDestroySpeed(level, pos) != -1.0F) throw new AssertionError("source depth hardness must remain -1: " + id);
                for (Item item : List.of(Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE,
                        ModItems.SCHRABIDIUM_PICKAXE.get())) {
                    player.setItemSlot(EquipmentSlot.MAINHAND, plain(item));
                    if (state.getDestroyProgress(player, level, pos) != 0.0F) {
                        throw new AssertionError("ordinary tool must not advance depth mining: " + id + " / " + item);
                    }
                }
                for (Item item : specialTools()) {
                    player.setItemSlot(EquipmentSlot.MAINHAND, plain(item));
                    if (state.getDestroyProgress(player, level, pos) != 0.02F) {
                        throw new AssertionError("dedicated depth tool must retain 50-tick progress: " + id + " / " + item);
                    }
                }
            }
        } finally {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "depthNativeHarvest")
    public static void dedicatedToolsHarvestDepthThroughNativePlayerPathAndPreserveLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        FakePlayer player = player(level, "DepthHarvest");
        List<ItemEntity> drops = new ArrayList<>();
        Consumer<EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item) drops.add(item);
        };
        MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            for (Item item : specialTools()) {
                for (String id : List.of("stone_depth", "ore_alexandrite", "deepslate_ore_alexandrite")) {
                    Block block = ModBlocks.legacyBlock(id).get();
                    player.setItemSlot(EquipmentSlot.MAINHAND, plain(item));
                    level.setBlock(pos, block.defaultBlockState(), 2);
                    if (level.getBlockState(pos).getDestroyProgress(player, level, pos) != 0.02F) {
                        throw new AssertionError("native harvest fixture must first establish legal depth mining progress: " + id);
                    }
                    player.gameMode.destroyBlock(pos);
                    Item expected = id.equals("stone_depth") ? block.asItem() : ModItems.legacyItem("gem_alexandrite").get();
                    int count = drops.stream().filter(drop -> drop.getItem().is(expected)).mapToInt(drop -> drop.getItem().getCount()).sum();
                    if (!level.getBlockState(pos).isAir() || count != 1 || drops.stream().anyMatch(drop -> !drop.getItem().is(expected))) {
                        throw new AssertionError("native dedicated depth harvest output differs: " + id + " / " + item + " drops="
                                + drops.stream().map(ItemEntity::getItem).toList());
                    }
                    drops.forEach(ItemEntity::discard); drops.clear();
                }
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
            drops.forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "depthAreaProtection")
    public static void ordinarySaSilkAndAreaPresetsCannotBypassDepthProgressOrBedrock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(3, 3, 3));
        Block depth = ModBlocks.legacyBlock("stone_depth").get();
        FakePlayer player = player(level, "DepthArea");
        ItemStack sa = plain(ModItems.SCHRABIDIUM_PICKAXE.get());
        HbmAbilityToolItem tool = (HbmAbilityToolItem) sa.getItem();
        try {
            for (ToolPreset preset : List.of(new ToolPreset(ToolAreaAbilities.NONE, 0, ToolHarvestAbilities.SILK, 0),
                    new ToolPreset(ToolAreaAbilities.HAMMER, 0, ToolHarvestAbilities.NONE, 0),
                    new ToolPreset(ToolAreaAbilities.RECURSION, 0, ToolHarvestAbilities.NONE, 0))) {
                configure(tool, sa, preset);
                player.setItemSlot(EquipmentSlot.MAINHAND, sa);
                level.setBlock(center, depth.defaultBlockState(), 2);
                if (level.getBlockState(center).getDestroyProgress(player, level, center) != 0.0F) {
                    throw new AssertionError("SA presets must not advance unbreakable depth mining");
                }
                // Call the existing ability hook, not native destroyBlock, which trusts completed mining packets.
                tool.handleAbilityBlockBreak(new BlockEvent.BreakEvent(level, center, level.getBlockState(center), player));
                if (!level.getBlockState(center).is(depth)) throw new AssertionError("SA ability hook bypassed depth mining gate");
            }
            for (Item item : specialTools()) {
                ItemStack stack = plain(item);
                player.setItemSlot(EquipmentSlot.MAINHAND, stack);
                level.setBlock(center, Blocks.BEDROCK.defaultBlockState(), 2);
                if (level.getBlockState(center).getDestroyProgress(player, level, center) != 0.0F) {
                    throw new AssertionError("depth capability must not grant bedrock mining: " + item);
                }
                ((HbmAbilityToolItem) item).handleAbilityBlockBreak(new BlockEvent.BreakEvent(level, center,
                        level.getBlockState(center), player));
                if (!level.getBlockState(center).is(Blocks.BEDROCK)) throw new AssertionError("depth ability hook bypassed bedrock");
            }
            configure(tool, sa, new ToolPreset(ToolAreaAbilities.HAMMER, 0, ToolHarvestAbilities.SILK, 0));
            player.setItemSlot(EquipmentSlot.MAINHAND, sa);
            level.setBlock(center, Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(center.east(), depth.defaultBlockState(), 2);
            player.gameMode.destroyBlock(center);
            if (!level.getBlockState(center.east()).is(depth)) throw new AssertionError("SA area harvested adjacent depth without capability");
        } finally {
            level.setBlock(center, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(center.east(), Blocks.AIR.defaultBlockState(), 2);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "depthCanceledHarvest")
    public static void depthCapabilityDoesNotBypassForgePlayerBreakCancellation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        Block depth = ModBlocks.legacyBlock("stone_depth").get();
        FakePlayer player = player(level, "DepthVeto");
        ItemStack stack = plain(ModItems.BISMUTH_PICKAXE.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        int[] calls = {0};
        Consumer<BlockEvent.BreakEvent> veto = event -> {
            if (event.getLevel() == level && event.getPlayer() == player && event.getPos().equals(pos)) {
                calls[0]++; event.setCanceled(true);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, BlockEvent.BreakEvent.class, veto);
        try {
            level.setBlock(pos, depth.defaultBlockState(), 2);
            boolean result = player.gameMode.destroyBlock(pos);
            if (result || calls[0] != 1 || !level.getBlockState(pos).is(depth)) {
                throw new AssertionError("dedicated depth mining must honor native Forge protection cancellation");
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(veto);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            player.discard();
        }
        helper.succeed();
    }

    private static FakePlayer player(ServerLevel level, String name) {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name));
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static ItemStack plain(Item item) {
        ItemStack stack = new ItemStack(item);
        if (item instanceof HbmAbilityToolItem tool) configure(tool, stack, new ToolPreset());
        return stack;
    }

    private static void configure(HbmAbilityToolItem tool, ItemStack stack, ToolPreset preset) {
        ToolAbilityConfiguration config = new ToolAbilityConfiguration();
        config.presets().add(preset);
        tool.setConfiguration(stack, config);
    }

    private static List<Item> specialTools() {
        return List.of(ModItems.BISMUTH_PICKAXE.get(), ModItems.VOLCANIC_PICKAXE.get(),
                ModItems.CHLOROPHYTE_PICKAXE.get(), ModItems.MESE_PICKAXE.get());
    }
}
