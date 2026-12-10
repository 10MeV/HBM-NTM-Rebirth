package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.ability.ToolAbilityConfiguration;
import com.hbm.ntm.ability.ToolAreaAbilities;
import com.hbm.ntm.ability.ToolHarvestAbilities;
import com.hbm.ntm.ability.ToolPreset;
import com.hbm.ntm.item.HbmAbilityToolItem;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class AbilityToolGameTests {
    private AbilityToolGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(AbilityToolGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMaterialSpeed")
    public static void registeredToolsRetainLegacyMaterialSpeedsWithoutSilk(GameTestHelper helper) {
        ItemStack pickaxe = plainStack(ModItems.SCHRABIDIUM_PICKAXE.get());
        for (Block block : List.of(Blocks.GLASS, Blocks.GLASS_PANE, Blocks.BLUE_STAINED_GLASS,
                Blocks.GLOWSTONE, Blocks.BEACON, Blocks.ICE, Blocks.RAIL, Blocks.DETECTOR_RAIL,
                Blocks.POWERED_RAIL, Blocks.ACTIVATOR_RAIL)) {
            expectSpeed(pickaxe, block, true);
        }
        for (Block block : List.of(Blocks.DANDELION, Blocks.VINE, Blocks.OAK_LOG, Blocks.PUMPKIN,
                Blocks.JACK_O_LANTERN)) expectSpeed(plainStack(ModItems.CMB_AXE.get()), block, true);
        expectSpeed(plainStack(ModItems.BISMUTH_PICKAXE.get()), Blocks.HAY_BLOCK, true);
        expectSpeed(plainStack(ModItems.BISMUTH_PICKAXE.get()), Blocks.GLASS, true);
        expectSpeed(plainStack(ModItems.BISMUTH_PICKAXE.get()), Blocks.DANDELION, false);
        expectSpeed(plainStack(ModItems.BISMUTH_PICKAXE.get()), Blocks.VINE, false);
        expectSpeed(plainStack(ModItems.CMB_SHOVEL.get()), Blocks.HAY_BLOCK, false);
        expectSpeed(plainStack(ModItems.CMB_SHOVEL.get()), Blocks.GRASS_BLOCK, true);
        expectSpeed(plainStack(ModItems.CMB_SHOVEL.get()), Blocks.MYCELIUM, true);
        expectSpeed(plainStack(ModItems.CMB_AXE.get()), Blocks.GLASS, false);
        expectSpeed(pickaxe, Blocks.OAK_LOG, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMaterialArea")
    public static void materialOnlyTargetsParticipateInRealRegisteredToolAreaHarvest(GameTestHelper helper) {
        verifyRecursion(helper, ModItems.SCHRABIDIUM_PICKAXE.get(), Blocks.GLASS);
        verifyRecursion(helper, ModItems.CMB_AXE.get(), Blocks.DANDELION);
        verifyRecursion(helper, ModItems.BISMUTH_PICKAXE.get(), Blocks.HAY_BLOCK);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMinerSnow")
    public static void registeredMinerUsesDeclaredShovelTierForSnowDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MinerSnow"));
        ItemStack stack = plainStack(ModItems.BISMUTH_PICKAXE.get());
        var tool = (HbmAbilityToolItem) stack.getItem();
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.setGameMode(GameType.SURVIVAL);
        var spawned = new java.util.ArrayList<ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item) spawned.add(item);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            for (Block block : List.of(Blocks.SNOW, Blocks.SNOW_BLOCK)) {
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(pos, block.defaultBlockState(), 3);
                if (!stack.isCorrectToolForDrops(level.getBlockState(pos))) {
                    throw new AssertionError("MINER declares shovel harvest tier and must harvest snow normally: " + block);
                }
                boolean handled = tool.handleAbilityBlockBreak(new BlockEvent.BreakEvent(level, pos,
                        level.getBlockState(pos), player));
                int expectedSnowballs = block == Blocks.SNOW ? 1 : 4;
                int actualSnowballs = spawned.stream().filter(item -> item.getItem().is(net.minecraft.world.item.Items.SNOWBALL))
                        .mapToInt(item -> item.getItem().getCount()).sum();
                if (!handled || !level.getBlockState(pos).isAir() || actualSnowballs != expectedSnowballs) {
                    throw new AssertionError("registered MINER snow harvest must preserve native shovel drops: block="
                            + block + " handled=" + handled + " drops=" + spawned.stream().map(ItemEntity::getItem).toList());
                }
                spawned.forEach(ItemEntity::discard); spawned.clear();
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
            spawned.forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        }
        helper.succeed();
    }

    private static ItemStack plainStack(Item item) {
        ItemStack stack = new ItemStack(item);
        var tool = (HbmAbilityToolItem) item;
        var configuration = new ToolAbilityConfiguration();
        configuration.presets().add(new ToolPreset());
        tool.setConfiguration(stack, configuration);
        return stack;
    }

    private static void expectSpeed(ItemStack stack, Block block, boolean effective) {
        float speed = stack.getDestroySpeed(block.defaultBlockState());
        if (effective ? speed <= 1.0F : speed != 1.0F) {
            throw new AssertionError("legacy material speed differs for " + stack.getItem() + " / " + block + ": " + speed);
        }
        if (((HbmAbilityToolItem) stack.getItem()).getConfiguration(stack).getActivePreset().harvestAbility
                != ToolHarvestAbilities.NONE) throw new AssertionError("material check must not rely on SILK");
    }

    private static void verifyRecursion(GameTestHelper helper, Item item, Block target) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 3, 2));
        BlockPos extra = origin.east();
        var region = new AABB(origin).inflate(4);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MaterialArea"));
        ItemStack stack = plainStack(item);
        var tool = (HbmAbilityToolItem) item;
        var configuration = new ToolAbilityConfiguration();
        configuration.presets().add(new ToolPreset(ToolAreaAbilities.RECURSION, 0, ToolHarvestAbilities.NONE, 0));
        tool.setConfiguration(stack, configuration);
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
        try {
            if (tool.getConfiguration(stack).getActivePreset().areaAbility != ToolAreaAbilities.RECURSION) {
                throw new AssertionError("registered tool must support tested recursion preset: " + item);
            }
            level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(extra.below(), Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(origin, target.defaultBlockState(), 3);
            level.setBlock(extra, target.defaultBlockState(), 3);
            boolean handled = tool.handleAbilityBlockBreak(new BlockEvent.BreakEvent(level, origin,
                    level.getBlockState(origin), player));
            if (!handled || !level.getBlockState(origin).isAir() || !level.getBlockState(extra).isAir()) {
                throw new AssertionError("source material target must enter real ordinary and extra-block harvest: " + item + " / " + target);
            }
        } finally {
            level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(extra, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(origin.below(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(extra.below(), Blocks.AIR.defaultBlockState(), 3);
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            player.discard();
        }
    }
}
