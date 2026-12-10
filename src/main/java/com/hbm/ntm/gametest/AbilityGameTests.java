package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipeRuntime;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.ability.IToolHarvestAbility;
import com.hbm.ntm.ability.ToolAbilityConfiguration;
import com.hbm.ntm.ability.ToolAreaAbilities;
import com.hbm.ntm.ability.ToolHarvestAbilities;
import com.hbm.ntm.ability.ToolPreset;
import com.hbm.ntm.ability.ToolHarvestContext;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.item.HbmAbilityToolItem;
import com.hbm.ntm.item.HbmPoweredAbilityToolItem;
import com.hbm.ntm.network.HbmKeybind;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import java.util.Arrays;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source-backed regression coverage for harvest abilities that consume stateful block-item recipes. */
@PrefixGameTestTemplate(false)
public final class AbilityGameTests {
    private AbilityGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(AbilityGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityNativeHarvestAudit")
    public static void ordinaryHarvestRunsNativeStatisticsIceAndZeroHardnessCallbacks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        BlockPos origin = pos.offset(12, 0, 0);
        int[] minedStatistics = {0};
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "NativeAbility")) {
            @Override
            @SuppressWarnings("rawtypes")
            public void awardStat(net.minecraft.stats.Stat statistic, int amount) {
                if (statistic.equals(net.minecraft.stats.Stats.BLOCK_MINED.get(Blocks.STONE))) minedStatistics[0] += amount;
            }
        };
        ItemStack tool = new ItemStack(ModItems.CMB_PICKAXE.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, tool);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var spawned = new java.util.ArrayList<ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item) spawned.add(item);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            level.getChunkAt(origin);
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            ToolHarvestContext.create(level, pos, player, tool, level.getBlockState(pos), null, origin).harvestBlock(false);
            if (minedStatistics[0] != 1 || tool.getDamageValue() != 1) {
                throw new AssertionError("ordinary Ability must invoke native player harvest statistics and tool mining once");
            }
            if (spawned.size() != 1 || !spawned.get(0).getItem().is(Items.COBBLESTONE)
                    || spawned.get(0).position().distanceTo(Vec3.atCenterOf(origin)) > 1.0) {
                throw new AssertionError("native playerDestroy loot must retain the original area-harvest drop origin");
            }
            spawned.forEach(ItemEntity::discard); spawned.clear();
            level.setBlock(pos, Blocks.TORCH.defaultBlockState(), 2);
            ToolHarvestContext.create(level, pos, player, tool, level.getBlockState(pos), null, origin).harvestBlock(false);
            if (tool.getDamageValue() != 1) throw new AssertionError("ordinary zero-hardness harvest must not damage the tool");
            spawned.forEach(ItemEntity::discard); spawned.clear();
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.ICE.defaultBlockState(), 3);
            ToolHarvestContext.create(level, pos, player, tool, level.getBlockState(pos), null, origin).harvestBlock(false);
            if (!level.getBlockState(pos).is(Blocks.WATER) || tool.getDamageValue() != 2) {
                throw new AssertionError("ordinary ice harvest must run its native water replacement and one tool cost");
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityProcessingAudit")
    public static void processingHarvestRejectsScrapAndDoesNotFallbackAfterEmptyRecipeRoll(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var manager = level.getRecipeManager();
        var previous = List.copyOf(manager.getRecipes());
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ProcessAbility"));
        ItemStack tool = new ItemStack(ModItems.CMB_PICKAXE.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, tool);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var spawned = new java.util.ArrayList<ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item) spawned.add(item);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            var fixtureRecipes = new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(previous);
            fixtureRecipes.add(new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_shredder_scrap"),
                    ItemProcessingRecipe.Machine.SHREDDER, com.hbm.ntm.recipe.HbmIngredient.of(Blocks.STONE, 1),
                    List.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(ModItems.SCRAP.get()))),
                    java.util.Optional.empty(), 1, 1, -100));
            for (var machine : List.of(ItemProcessingRecipe.Machine.CENTRIFUGE, ItemProcessingRecipe.Machine.CRYSTALLIZER)) {
                fixtureRecipes.add(new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_empty_" + machine.name().toLowerCase(java.util.Locale.ROOT)),
                        machine, com.hbm.ntm.recipe.HbmIngredient.of(Blocks.STONE, 1),
                        List.of(com.hbm.ntm.recipe.HbmItemOutput.chance(new ItemStack(Items.DIAMOND), 0)),
                        java.util.Optional.empty(), 1, 1, -100));
            }
            manager.replaceRecipes(fixtureRecipes);
            for (IToolHarvestAbility ability : List.of(ToolHarvestAbilities.SHREDDER, ToolHarvestAbilities.CENTRIFUGE,
                    ToolHarvestAbilities.CRYSTALLIZER)) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                player.getRandom().setSeed(1234L);
                ability.onHarvestBlock(0, ToolHarvestContext.create(level, pos, player, tool, level.getBlockState(pos), null, pos));
                if (!level.getBlockState(pos).isAir()) throw new AssertionError("processing harvest must remove source block");
                if (ability == ToolHarvestAbilities.SHREDDER
                        ? spawned.size() != 1 || !spawned.get(0).getItem().is(Items.COBBLESTONE)
                        : !spawned.isEmpty()) {
                    throw new AssertionError("scrap rejection / empty matched recipe must follow source conversion gate: " + ability.getName());
                }
                spawned.forEach(ItemEntity::discard); spawned.clear();
            }
        } finally {
            manager.replaceRecipes(previous);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
            spawned.forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityBasaltHarvestAudit")
    public static void basaltHarvestUsesEachLegacyMetadataRecipeAndSmelterIgnoresFortune(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BasaltAbility"));
        ItemStack tool = new ItemStack(ModItems.CMB_PICKAXE.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, tool);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var spawned = new java.util.ArrayList<ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item) spawned.add(item);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            var basaltItem = (LegacyStateBlockItem) ModBlocks.ORE_BASALT.get().asItem();
            for (int variant = 0; variant < 5; variant++) {
                var input = LegacyStateBlockItem.createStack(basaltItem, variant);
                var recipe = ItemProcessingRecipeRuntime.find(level, ItemProcessingRecipe.Machine.SHREDDER, input);
                // Volcanic gem metadata has no source shredder result and must retain ordinary loot.
                var expected = recipe == null ? List.of(new ItemStack(ModItems.legacyItem("gem_volcanic").get()))
                        : recipe.outputStacks();
                if (recipe == null && variant != 3) throw new AssertionError("missing source-backed basalt processing recipe: " + variant);
                level.setBlock(pos, basaltItem.stateForVariant(variant), 3);
                ToolHarvestAbilities.SHREDDER.onHarvestBlock(0,
                        ToolHarvestContext.create(level, pos, player, tool, level.getBlockState(pos), null, pos));
                var actual = spawned.stream().map(ItemEntity::getItem).toList();
                if (actual.size() != expected.size()) throw new AssertionError("basalt metadata output slot mismatch: " + variant);
                for (int slot = 0; slot < expected.size(); slot++) {
                    if (!ItemStack.matches(actual.get(slot), expected.get(slot))) {
                        throw new AssertionError("basalt metadata must query its own recipe: variant=" + variant + " actual=" + actual + " expected=" + expected);
                    }
                }
                spawned.forEach(ItemEntity::discard); spawned.clear();
            }
            tool.enchant(Enchantments.BLOCK_FORTUNE, 9);
            level.setBlock(pos, Blocks.IRON_ORE.defaultBlockState(), 3);
            ToolHarvestAbilities.SMELTER.onHarvestBlock(0,
                    ToolHarvestContext.create(level, pos, player, tool, level.getBlockState(pos), null, pos));
            if (spawned.size() != 1 || !spawned.get(0).getItem().is(Items.IRON_INGOT)
                    || spawned.get(0).getItem().getCount() != 1
                    || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, tool) != 9) {
                throw new AssertionError("smelter must evaluate fortune-zero base drops without changing held enchantments");
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
            spawned.forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilitySupplyRemoval")
    public static void ordinaryAbilityHarvestRetainsSupplyCrateInventoryThroughPlayerRemoval(GameTestHelper helper) throws Exception {
        verifySupplyCratePlayerRemoval(helper, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityPlainAxeSupplyRemoval")
    public static void plainAxeAbilityHarvestRetainsSupplyCrateInventoryThroughPlayerRemoval(GameTestHelper helper) throws Exception {
        verifySupplyCratePlayerRemoval(helper, false);
        BlockState crate = ModBlocks.CRATE_SUPPLY.get().defaultBlockState();
        if (new ItemStack(Items.WOODEN_AXE).getDestroySpeed(crate) <= 1.0F
                || new ItemStack(Items.IRON_PICKAXE).getDestroySpeed(crate) != 1.0F) {
            throw new AssertionError("source wood crate must be effective for ordinary axes without making pickaxes effective");
        }
    }

    private static void verifySupplyCratePlayerRemoval(GameTestHelper helper, boolean silk) throws Exception {
        ServerLevel level = helper.getLevel();
        LootDataManager manager = level.getServer().getLootData();
        var field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true); Object previous = field.get(manager);
        var key = new LootDataId<>(LootDataType.TABLE, ModBlocks.CRATE_SUPPLY.get().getLootTable());
        LootTable multiple = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        int cases = 0;
        try {
            for (int mode = 0; mode < 3; mode++) {
                @SuppressWarnings("unchecked") var replacement = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                if (mode > 0) replacement.put(key, mode == 1 ? LootTable.EMPTY : multiple);
                field.set(manager, replacement);
                for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
                    for (boolean creative : new boolean[] {false, true}) {
                        BlockPos at = helper.absolutePos(new BlockPos(2, 4, 2));
                        BlockPos pos = new BlockPos(at.getX(), y, at.getZ());
                        AABB region = new AABB(pos).inflate(4);
                        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SupplyAbility"));
                        ItemStack stack = new ItemStack(ModItems.CMB_AXE.get());
                        HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
                        ToolAbilityConfiguration config = new ToolAbilityConfiguration();
                        config.presets().add(new ToolPreset(ToolAreaAbilities.NONE, 0,
                                silk ? ToolHarvestAbilities.SILK : ToolHarvestAbilities.NONE, 0));
                        tool.setConfiguration(stack, config);
                        player.setItemSlot(EquipmentSlot.MAINHAND, stack); player.getAbilities().instabuild = creative;
                        ItemStack stored = new ItemStack(Items.DIAMOND, 17);
                        stored.getOrCreateTag().putString("sourceInventory", "survive-removal");
                        ItemStack damaged = new ItemStack(Items.IRON_PICKAXE); damaged.setDamageValue(23);
                        var joined = new java.util.ArrayList<net.minecraftforge.event.entity.EntityJoinLevelEvent>();
                        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
                            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity) joined.add(event);
                        };
                        try {
                            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                            level.setBlock(pos, ModBlocks.CRATE_SUPPLY.get().defaultBlockState(), 3);
                            var crate = (com.hbm.ntm.blockentity.SupplyCrateBlockEntity) level.getBlockEntity(pos);
                            crate.addItems(List.of(stored, damaged));
                            boolean harvestableBefore = level.getBlockState(pos).canHarvestBlock(level, pos, player);
                            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
                            boolean handled;
                            try {
                                handled = tool.handleAbilityBlockBreak(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player));
                            } finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer); }
                            var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                            int count = creative || mode == 1 ? 0 : mode == 0 ? 1 : 2;
                            if (!handled || !level.getBlockState(pos).isAir() || drops.size() != count) {
                                reportItemVisibility(level, pos, joined, "supply mode=" + mode + " creative=" + creative
                                        + " handled=" + handled + " harvestable=" + harvestableBefore);
                                throw new AssertionError("ordinary ability must enter source supply-crate player-removal hook: mode=" + mode
                                        + " creative=" + creative + " drops=" + drops.stream().map(ItemEntity::getItem).toList());
                            }
                            if (!creative && mode == 0) {
                                ItemStack result = drops.get(0).getItem();
                                var nbt = result.getTag();
                                if (!result.is(ModBlocks.CRATE_SUPPLY.get().asItem()) || result.getCount() != 1 || nbt == null
                                        || nbt.getInt("amount") != 2 || !ItemStack.matches(ItemStack.of(nbt.getCompound("slot0")), stored)
                                        || !ItemStack.matches(ItemStack.of(nbt.getCompound("slot1")), damaged)) {
                                    throw new AssertionError("source supply crate inventory/NBT must survive ordinary ability removal exactly once");
                                }
                            }
                            if (!creative && mode == 2 && (drops.stream().filter(e -> e.getItem().is(Items.DIAMOND)).count() != 1
                                    || drops.stream().filter(e -> e.getItem().is(Items.EMERALD)).count() != 1)) {
                                throw new AssertionError("player-removal hook must use current server replacement pools");
                            }
                            if (stack.getDamageValue() != (creative ? 0 : 1)) throw new AssertionError("one source ordinary tool cost only");
                            cases++;
                        } finally {
                            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
                            joined.forEach(event -> event.getEntity().discard());
                            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3); player.discard();
                        }
                    }
                }
            }
        } finally { field.set(manager, previous); }
        HbmNtm.LOGGER.info("ABILITY_SUPPLY_CRATE_PLAYER_REMOVAL_INVENTORY_AND_LIVE_TABLE_CASES={} silk={}", cases, silk);
        helper.succeed();
    }

    private static void reportItemVisibility(ServerLevel level, BlockPos pos,
            List<net.minecraftforge.event.entity.EntityJoinLevelEvent> joined, String label) {
        HbmNtm.LOGGER.error("ABILITY_ITEM_VISIBILITY label={} pos={} finalState={} entitiesLoaded={} entityTicking={} fullStatus={} joined={}",
                label, pos, level.getBlockState(pos), level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pos)),
                level.isPositionEntityTicking(pos), level.getChunkAt(pos).getFullStatus(),
                joined.stream().map(event -> event.getEntity().getUUID() + " stack=" + ((ItemEntity) event.getEntity()).getItem()
                        + " position=" + event.getEntity().position() + " cancelled=" + event.isCanceled()
                        + " removed=" + event.getEntity().getRemovalReason()
                        + " visibleByUuid=" + (level.getEntity(event.getEntity().getUUID()) != null)).toList());
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityNativeRemovalCallbacks")
    public static void ordinaryAbilityRemovalMatchesNativeUnstableTntCallbacks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel(); int cases = 0;
        for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
            for (boolean creative : new boolean[] {false, true}) for (boolean unstable : new boolean[] {false, true}) {
                BlockPos at = helper.absolutePos(new BlockPos(2, 4, 2));
                BlockPos pos = new BlockPos(at.getX(), y, at.getZ()); AABB region = new AABB(pos).inflate(4);
                FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "NativeRemoval"));
                // Native TNT tests ServerPlayer.isCreative(), which reads game mode rather than instabuild.
                player.setGameMode(creative ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL);
                player.getAbilities().instabuild = creative;
                ItemStack stack = new ItemStack(ModItems.CMB_PICKAXE.get()); player.setItemSlot(EquipmentSlot.MAINHAND, stack);
                BlockState state = Blocks.TNT.defaultBlockState().setValue(net.minecraft.world.level.block.TntBlock.UNSTABLE, unstable);
                try {
                    level.setBlock(pos, state, 3);
                    boolean nativeRemoved = state.onDestroyedByPlayer(level, pos, player, !creative, level.getFluidState(pos));
                    if (nativeRemoved) state.getBlock().destroy(level, pos, state);
                    int nativePrimed = level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, region).size();
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, region).forEach(net.minecraft.world.entity.Entity::discard);
                    level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                    level.setBlock(pos, state, 3);
                    boolean removed = ToolHarvestContext.create(level, pos, player, stack, state, null, pos).harvestBlock(false);
                    int actual = level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, region).size();
                    if (!nativeRemoved || !removed || !level.getBlockState(pos).isAir() || actual != nativePrimed
                            || actual != (!creative && unstable ? 1 : 0)) {
                        throw new AssertionError("ordinary ability must preserve native TNT player-removal side effect: creative="
                                + creative + " unstable=" + unstable + " expected=" + nativePrimed + " got=" + actual);
                    }
                    cases++;
                } finally {
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.PrimedTnt.class, region).forEach(net.minecraft.world.entity.Entity::discard);
                    level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3); player.discard();
                }
            }
        }
        HbmNtm.LOGGER.info("ABILITY_NATIVE_TNT_PLAYER_REMOVAL_CALLBACK_CASES={}", cases); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityNativeRemovalFluid")
    public static void ordinaryAbilityRemovalRetainsNativeWaterloggedFluidAndSingleLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel(); int cases = 0;
        for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
            for (boolean creative : new boolean[] {false, true}) {
                BlockPos at = helper.absolutePos(new BlockPos(2, 4, 2)); BlockPos pos = new BlockPos(at.getX(), y, at.getZ());
                AABB region = new AABB(pos).inflate(3);
                FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FluidRemoval"));
                player.getAbilities().instabuild = creative;
                ItemStack stack = new ItemStack(ModItems.CMB_PICKAXE.get()); player.setItemSlot(EquipmentSlot.MAINHAND, stack);
                BlockState state = Blocks.STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true);
                try {
                    level.setBlock(pos, state, 3);
                    boolean removed = ToolHarvestContext.create(level, pos, player, stack, state, null, pos).harvestBlock(false);
                    var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                    if (!removed || !level.getFluidState(pos).isSource() || !level.getBlockState(pos).is(Blocks.WATER)
                            || drops.size() != (creative ? 0 : 1) || !creative && (!drops.get(0).getItem().is(Items.STONE_SLAB)
                            || drops.get(0).getItem().getCount() != 1) || stack.getDamageValue() != (creative ? 0 : 1)) {
                        throw new AssertionError("ordinary player removal must retain native fluid and one normal loot delivery");
                    }
                    cases++;
                } finally {
                    level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3); player.discard();
                }
            }
        }
        HbmNtm.LOGGER.info("ABILITY_NATIVE_WATERLOGGED_REMOVAL_CASES={}", cases); helper.succeed();
    }

    private static final ResourceLocation MERCURY_LOOT = new ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/ability_mercury");

    private static List<BlockState> mercuryStates() {
        return List.of(Blocks.REDSTONE_ORE.defaultBlockState(),
                Blocks.REDSTONE_ORE.defaultBlockState().setValue(RedStoneOreBlock.LIT, true),
                Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState(),
                Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState().setValue(RedStoneOreBlock.LIT, true),
                Blocks.REDSTONE_BLOCK.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.DIRT.defaultBlockState());
    }

    private static LootParams mercuryParams(ServerLevel level, BlockPos pos, BlockState state, ItemStack tool,
                                            net.minecraft.world.entity.player.Player player) {
        return new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, state).withParameter(LootContextParams.TOOL, tool)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.BLOCK);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMercuryTable")
    public static void mercuryPublishedTableMatchesSourceIntegerDrawAndContextState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (level.getServer().getLootData().getElement(new LootDataId<>(LootDataType.TABLE, MERCURY_LOOT)) == null) {
            throw new AssertionError("source Mercury rule must be materialized in published server loot data");
        }
        BlockPos pos = helper.absolutePos(new BlockPos(2, 4, 2));
        int cases = 0;
        for (int stateIndex = 0; stateIndex < mercuryStates().size(); stateIndex++) {
            BlockState state = mercuryStates().get(stateIndex);
            // The authoritative loot input is the captured state, not a second world lookup at the origin.
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            for (int seed = 0; seed < 256; seed++) {
                long actualSeed = seed * 0x65727263757279L;
                RandomSource expected = RandomSource.create(actualSeed), actual = RandomSource.create(actualSeed);
                int count = stateIndex < 4 ? expected.nextInt(5) + 4 : stateIndex == 4 ? expected.nextInt(7) + 8 : 0;
                var drops = HbmItemPoolRegistry.rollTable(level, MERCURY_LOOT,
                        mercuryParams(level, pos, state, new ItemStack(ModItems.CHLOROPHYTE_PICKAXE.get()), null), actual);
                if (count == 0 ? !drops.isEmpty() : drops.size() != 1 || !drops.get(0).is(ModItems.MERCURY_DROP.get())
                        || drops.get(0).getCount() != count) {
                    throw new AssertionError("source Mercury integer count differs: state=" + state + " seed=" + seed + " drops=" + drops);
                }
                if (actual.nextLong() != expected.nextLong()) throw new AssertionError("Mercury table must preserve caller RNG after exact source draw");
                cases++;
            }
        }
        HbmNtm.LOGGER.info("ABILITY_MERCURY_TABLE_EXACT_INTEGER_AND_NEXT_RNG_CASES={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMercuryRuntimeSource")
    public static void mercuryRuntimeRetainsSourceCountsOriginAndCreativeConversion(GameTestHelper helper) {
        int cases = 0;
        for (int y : new int[] {helper.getLevel().getMinBuildHeight() + 4, helper.getLevel().getMaxBuildHeight() - 4}) {
            for (int index = 0; index < mercuryStates().size(); index++) {
                for (int seed = 0; seed < 16; seed++) {
                    RandomSource expected = RandomSource.create(seed);
                    int count = index < 4 ? expected.nextInt(5) + 4 : index == 4 ? expected.nextInt(7) + 8 : 0;
                    verifyMercuryRuntime(helper, mercuryStates().get(index), y, seed,
                            count == 0 ? List.of() : List.of(new ItemStack(ModItems.MERCURY_DROP.get(), count)), expected.nextLong());
                    cases++;
                }
            }
        }
        HbmNtm.LOGGER.info("ABILITY_MERCURY_RUNTIME_SOURCE_ORIGIN_AND_NEXT_RNG_CASES={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMercuryReload")
    public static void mercuryRuntimeReadsLiveEmptyMissingAndMultipleTableReplacements(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        LootDataManager manager = level.getServer().getLootData();
        var field = Arrays.stream(LootDataManager.class.getDeclaredFields())
                .filter(f -> Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        Object previous = field.get(manager);
        LootTable diamond = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND))).build();
        LootTable multi = LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.DIAMOND)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(Items.EMERALD))).build();
        int cases = 0;
        try {
            for (int mode : new int[] {0, 1, 2, 3, 0, 2}) {
                @SuppressWarnings("unchecked") var replacements = new HashMap<>((Map<LootDataId<?>, Object>) previous);
                var key = new LootDataId<>(LootDataType.TABLE, MERCURY_LOOT);
                if (mode == 1) replacements.remove(key);
                else replacements.put(key, mode == 0 ? LootTable.EMPTY : mode == 2 ? diamond : multi);
                field.set(manager, replacements);
                for (BlockState state : List.of(Blocks.REDSTONE_ORE.defaultBlockState(), Blocks.STONE.defaultBlockState())) {
                    var expected = mode < 2 ? List.<ItemStack>of() : mode == 2 ? List.of(new ItemStack(Items.DIAMOND))
                            : List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD));
                    verifyMercuryRuntime(helper, state, level.getMinBuildHeight() + 4, 771, expected,
                            RandomSource.create(771).nextLong());
                    cases++;
                }
            }
        } finally {
            field.set(manager, previous);
        }
        RandomSource expected = RandomSource.create(771);
        verifyMercuryRuntime(helper, Blocks.REDSTONE_ORE.defaultBlockState(), level.getMaxBuildHeight() - 4, 771,
                List.of(new ItemStack(ModItems.MERCURY_DROP.get(), expected.nextInt(5) + 4)), expected.nextLong());
        HbmNtm.LOGGER.info("ABILITY_MERCURY_LIVE_TABLE_REPLACEMENT_CASES={} RESTORED_DEFAULT=1", cases);
        helper.succeed();
    }

    private static void verifyMercuryRuntime(GameTestHelper helper, BlockState state, int y, long seed,
                                              List<ItemStack> expectedDrops, long nextRandom) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(2, 4, 2));
        BlockPos pos = new BlockPos(anchor.getX(), y, anchor.getZ()), origin = pos.offset(3, 0, 0);
        AABB region = new AABB(pos).inflate(6);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MercuryHarvest"));
        ItemStack stack = new ItemStack(ModItems.CHLOROPHYTE_PICKAXE.get());
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.getAbilities().instabuild = true;
        player.setPos(Vec3.atCenterOf(pos).add(0, 1, 0));
        var joined = new java.util.ArrayList<net.minecraftforge.event.entity.EntityJoinLevelEvent>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity) joined.add(event);
        };
        try {
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            level.setBlock(pos, state, 3);
            player.getRandom().setSeed(seed);
            var context = ToolHarvestContext.create(level, pos, player, stack,
                    level.getBlockState(pos), level.getBlockEntity(pos), origin);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
            try {
                ToolHarvestAbilities.MERCURY.onHarvestBlock(0, context);
            } finally {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);
            }
            var drops = level.getEntitiesOfClass(ItemEntity.class, region);
            if (!level.getBlockState(pos).isAir() || drops.size() != expectedDrops.size()) {
                var table = level.getServer().getLootData().getElement(new LootDataId<>(LootDataType.TABLE, MERCURY_LOOT));
                HbmNtm.LOGGER.error("MERCURY_RUNTIME_OBSERVATION pos={} origin={} seed={} input={} tags={} originLoaded={} table={} joined={}",
                        pos, origin, seed, context.state(), context.state().getTags().map(Object::toString).toList(),
                        level.hasChunk(origin.getX() >> 4, origin.getZ() >> 4), table == null ? "MISSING"
                                : net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create().toJson(table, LootTable.class),
                        joined.stream().map(event -> event.getEntity().getUUID() + " stack=" + ((ItemEntity) event.getEntity()).getItem()
                                + " position=" + event.getEntity().position() + " cancelled=" + event.isCanceled()
                                + " removed=" + event.getEntity().getRemovalReason()
                                + " visibleByUuid=" + (level.getEntity(event.getEntity().getUUID()) != null)).toList());
                throw new AssertionError("Mercury actual removal/output differs for " + state + " expected=" + expectedDrops
                        + " got=" + drops.stream().map(ItemEntity::getItem).toList());
            }
            for (ItemStack expected : expectedDrops) {
                if (drops.stream().filter(entity -> ItemStack.matches(entity.getItem(), expected)).count() != 1) {
                    throw new AssertionError("Mercury actual live-table stack differs: expected=" + expected + " state=" + state);
                }
            }
            if (drops.stream().anyMatch(entity -> !entity.position().equals(Vec3.atCenterOf(origin)))) {
                throw new AssertionError("Mercury converted outputs must use original area-harvest drop origin");
            }
            if (stack.getDamageValue() != 0 || player.getRandom().nextLong() != nextRandom) {
                throw new AssertionError("Mercury creative conversion must preserve tool and exact source player RNG");
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);
            joined.forEach(event -> event.getEntity().discard());
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMercuryTagContract")
    public static void mercuryBlockTagConditionRoundTripsAndKeepsFirstMatchingAlternative(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var gson = net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create();
        var conditionType = net.minecraft.world.level.storage.loot.predicates.LootItemCondition.class;
        var json = com.google.gson.JsonParser.parseString("""
                {"condition":"hbm_ntm_rebirth:block_tag","tag":"forge:ores/redstone"}
                """).getAsJsonObject();
        var condition = gson.fromJson(json, conditionType);
        var serialized = gson.toJsonTree(condition, conditionType).getAsJsonObject();
        if (!serialized.equals(json) || !condition.getReferencedContextParams().equals(java.util.Set.of(LootContextParams.BLOCK_STATE))) {
            throw new AssertionError("generic block tag must round-trip tag identity and declare only captured BLOCK_STATE");
        }
        var roundTrip = gson.fromJson(serialized, conditionType);
        var emptyParams = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
        if (roundTrip.test(new net.minecraft.world.level.storage.loot.LootContext(emptyParams, RandomSource.create(1),
                level.getServer().getLootData()))) {
            throw new AssertionError("generic block tag must reject an absent captured state");
        }
        BlockPos pos = helper.absolutePos(new BlockPos(2, 4, 2));
        int conditionCases = 0;
        for (BlockState state : mercuryStates()) {
            var params = mercuryParams(level, pos, state, ItemStack.EMPTY, null);
            var context = new net.minecraft.world.level.storage.loot.LootContext(params, RandomSource.create(1), level.getServer().getLootData());
            if (roundTrip.test(context) != (state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE))) {
                throw new AssertionError("generic condition does not match captured current tag membership: " + state);
            }
            conditionCases++;
        }
        var published = level.getServer().getLootData().getLootTable(MERCURY_LOOT);
        var overlapJson = gson.toJsonTree(published, LootTable.class).getAsJsonObject();
        var entries = overlapJson.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries");
        var second = entries.get(0).getAsJsonObject().getAsJsonArray("children").get(1).getAsJsonObject();
        second.getAsJsonArray("conditions").get(0).getAsJsonObject().addProperty("tag", "forge:ores/redstone");
        var overlapping = net.minecraftforge.common.ForgeHooks.loadLootTable(gson,
                new ResourceLocation(HbmNtm.MOD_ID, "test/mercury_overlapping_tags"), overlapJson, true);
        for (int seed = 0; seed < 256; seed++) {
            RandomSource expected = RandomSource.create(seed), actual = RandomSource.create(seed);
            int count = expected.nextInt(5) + 4;
            var context = new net.minecraft.world.level.storage.loot.LootContext(
                    mercuryParams(level, pos, Blocks.REDSTONE_ORE.defaultBlockState(), ItemStack.EMPTY, null),
                    actual, level.getServer().getLootData());
            var drops = new java.util.ArrayList<ItemStack>();
            overlapping.getRandomItems(context, drops::add);
            if (drops.size() != 1 || !drops.get(0).is(ModItems.MERCURY_DROP.get()) || drops.get(0).getCount() != count
                    || actual.nextLong() != expected.nextLong()) {
                throw new AssertionError("overlapping tag alternatives must retain first-match output and one source draw");
            }
        }
        HbmNtm.LOGGER.info("ABILITY_MERCURY_TAG_ROUNDTRIP_STATE_CASES={} ABSENT_STATE=1 OVERLAPPING_ALTERNATIVE_CASES=256", conditionCases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMercurySurvivalEvent")
    public static void mercuryRegisteredToolKeepsSurvivalCostsAndOrdinaryFallbackThroughBreakEvent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(2, 4, 2));
        int cases = 0;
        for (int y : new int[] {level.getMinBuildHeight() + 4, level.getMaxBuildHeight() - 4}) {
            BlockPos pos = new BlockPos(anchor.getX(), y, anchor.getZ());
            AABB region = new AABB(pos).inflate(4);
            for (int index = 0; index < mercuryStates().size(); index++) {
                FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MercurySurvival"));
                ItemStack stack = new ItemStack(ModItems.CHLOROPHYTE_PICKAXE.get());
                HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
                ToolAbilityConfiguration configuration = new ToolAbilityConfiguration();
                configuration.presets().add(new ToolPreset(ToolAreaAbilities.NONE, 0, ToolHarvestAbilities.MERCURY, 0));
                tool.setConfiguration(stack, configuration);
                player.setItemSlot(EquipmentSlot.MAINHAND, stack);
                player.getAbilities().instabuild = false;
                player.setPos(Vec3.atCenterOf(pos).add(0, 1, 0));
                // Legacy CHLOROPHYTE has zero max uses, so damageItem does not damage this tool.
                int expectedDamage = stack.isDamageableItem() ? 1 : 0;
                var joined = new java.util.ArrayList<net.minecraftforge.event.entity.EntityJoinLevelEvent>();
                java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
                    if (event.getLevel() == level && event.getEntity() instanceof ItemEntity) joined.add(event);
                };
                try {
                    level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                    level.setBlock(pos, mercuryStates().get(index), 3);
                    RandomSource expected = RandomSource.create(index + y);
                    int count = index < 4 ? expected.nextInt(5) + 4 : index == 4 ? expected.nextInt(7) + 8 : 1;
                    Item item = index < 5 ? ModItems.MERCURY_DROP.get() : index == 5 ? Items.COBBLESTONE : Items.DIRT;
                    player.getRandom().setSeed(index + y);
                    if (tool.getConfiguration(stack).getActivePreset().harvestAbility != ToolHarvestAbilities.MERCURY) {
                        throw new AssertionError("real registered chlorophyte tool must support Mercury preset");
                    }
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
                    boolean handled;
                    try {
                        handled = tool.handleAbilityBlockBreak(new BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player));
                    } finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer); }
                    var drops = level.getEntitiesOfClass(ItemEntity.class, region);
                    if (!handled || !level.getBlockState(pos).isAir() || drops.size() != 1 || !drops.get(0).getItem().is(item)
                            || drops.get(0).getItem().getCount() != count || stack.getDamageValue() != expectedDamage) {
                        reportItemVisibility(level, pos, joined, "mercury survival index=" + index + " handled=" + handled);
                        throw new AssertionError("registered Mercury survival output/cost/fallback differs: index=" + index + " y=" + y
                                + " handled=" + handled + " drops=" + drops.stream().map(ItemEntity::getItem).toList()
                                + " expectedCount=" + count + " damage=" + stack.getDamageValue() + " expectedDamage=" + expectedDamage);
                    }
                    // Source conversion spawns at the centre; ordinary harvestBlock fallback uses
                    // native block.dropBlockAsItem offsets within the original block instead.
                    boolean sourcePosition = index < 5 ? drops.get(0).position().equals(Vec3.atCenterOf(pos))
                            : new AABB(pos).contains(drops.get(0).position());
                    long actualNextRandom = player.getRandom().nextLong();
                    long expectedNextRandom = expected.nextLong();
                    if (!sourcePosition || actualNextRandom != expectedNextRandom) {
                        throw new AssertionError("registered survival Mercury must preserve source origin and exact player RNG: index="
                                + index + " pos=" + drops.get(0).position() + " next=" + actualNextRandom + " expected=" + expectedNextRandom);
                    }
                    cases++;
                } finally {
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
                    joined.forEach(event -> event.getEntity().discard());
                    level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    player.discard();
                }
            }
        }
        HbmNtm.LOGGER.info("ABILITY_MERCURY_REAL_REGISTERED_SURVIVAL_BREAK_EVENT_CASES={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityInteractiveGuard")
    public static void interactiveBlocksPreserveAbilityPresetThroughActualRaytraceAndKeybind(GameTestHelper helper) {
        int cases = 0;
        for (int y : new int[] {helper.getLevel().getMinBuildHeight() + 3, helper.getLevel().getMaxBuildHeight() - 3}) {
            for (Block block : List.of(Blocks.CRAFTING_TABLE, Blocks.CHEST, Blocks.TRAPPED_CHEST,
                    Blocks.FURNACE, Blocks.OAK_BUTTON, Blocks.OAK_FENCE_GATE)) {
                for (boolean sneak : new boolean[] {false, true}) {
                    verifyAbilityCycle(helper, block, y, true, sneak, true);
                    cases++;
                }
            }
        }
        HbmNtm.LOGGER.info("ABILITY_INTERACTIVE_NATIVE_RAYTRACE_CASES={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityPlainCycle")
    public static void ordinaryBlocksMissesAndReleasedKeyRetainAbilityCycleControls(GameTestHelper helper) {
        int cases = 0;
        for (int y : new int[] {helper.getLevel().getMinBuildHeight() + 3, helper.getLevel().getMaxBuildHeight() - 3}) {
            for (Block block : List.of(Blocks.STONE, Blocks.OAK_PLANKS, Blocks.OAK_PRESSURE_PLATE, Blocks.AIR)) {
                for (boolean sneak : new boolean[] {false, true}) {
                    verifyAbilityCycle(helper, block, y, false, sneak, true);
                    verifyAbilityCycle(helper, block, y, false, sneak, false);
                    cases += 2;
                }
            }
        }
        HbmNtm.LOGGER.info("ABILITY_ORDINARY_MISS_AND_RELEASE_CONTROLS={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityNativeMethodOwner")
    public static void nativeInteractionSrgResolvesDeclaringOwnerAndInheritedOverrides(GameTestHelper helper) throws Exception {
        var vanilla = ObfuscationReflectionHelper.findMethod(BlockBehaviour.class, "m_6227_",
                net.minecraft.world.level.block.state.BlockState.class, net.minecraft.world.level.Level.class,
                BlockPos.class, net.minecraft.world.entity.player.Player.class,
                net.minecraft.world.InteractionHand.class, BlockHitResult.class);
        if (vanilla.getDeclaringClass() != BlockBehaviour.class
                || vanilla.getReturnType() != net.minecraft.world.InteractionResult.class) {
            throw new AssertionError("native SRG interaction method must resolve the actual vanilla owner/signature");
        }
        for (Block block : List.of(Blocks.STONE, Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.CRAFTING_TABLE)) {
            var actual = block.getClass().getMethod(vanilla.getName(), vanilla.getParameterTypes());
            if ((actual.getDeclaringClass() != vanilla.getDeclaringClass()) != (block != Blocks.STONE)) {
                throw new AssertionError("native declaration comparison must retain direct/inherited override semantics: " + block);
            }
            if (block == Blocks.TRAPPED_CHEST && actual.getDeclaringClass() == block.getClass()) {
                throw new AssertionError("trapped chest fixture must exercise inherited interaction override");
            }
        }
        HbmNtm.LOGGER.info("ABILITY_NATIVE_INTERACTION_OWNER={} METHOD={}", vanilla.getDeclaringClass().getName(), vanilla.getName());
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityMissInteractiveGuard")
    public static void raytraceMissEndingInOpenDoorCellDoesNotBlockAbilityCycle(GameTestHelper helper) {
        for (int y : new int[] {helper.getLevel().getMinBuildHeight() + 3, helper.getLevel().getMaxBuildHeight() - 3}) {
            for (boolean sneak : new boolean[] {false, true}) {
                verifyAbilityCycle(helper, Blocks.OAK_DOOR, y, false, sneak, true, true);
            }
        }
        HbmNtm.LOGGER.info("ABILITY_NATIVE_MISS_AT_INTERACTIVE_CELL_CASES=4");
        helper.succeed();
    }

    private static void verifyAbilityCycle(GameTestHelper helper, Block block, int y, boolean interactive,
                                           boolean sneak, boolean pressed) {
        verifyAbilityCycle(helper, block, y, interactive, sneak, pressed, false);
    }

    private static void verifyAbilityCycle(GameTestHelper helper, Block block, int y, boolean interactive,
                                           boolean sneak, boolean pressed, boolean missAtInteractiveCell) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(3, 4, 3));
        BlockPos pos = new BlockPos(anchor.getX(), y, anchor.getZ());
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AbilityCycle"));
        ItemStack stack = new ItemStack(ModItems.CMB_PICKAXE.get());
        HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
        ToolAbilityConfiguration configuration = new ToolAbilityConfiguration();
        configuration.reset(tool.availableAbilities());
        if (configuration.presets().size() < 3) throw new AssertionError("fixture needs distinct cycle and reset targets");
        configuration.setCurrentPreset(1);
        tool.setConfiguration(stack, configuration);
        stack.getOrCreateTag().putString("cycleSentinel", "preserve");
        var before = stack.getTag().copy();
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.setShiftKeyDown(sneak);
        var menuBefore = player.containerMenu;
        try {
            for (int z = -5; z <= 6; z++) level.setBlock(pos.offset(0, 0, z), Blocks.AIR.defaultBlockState(), 3);
            var fixtureState = missAtInteractiveCell ? block.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true)
                    .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.NORTH)
                    : block.defaultBlockState();
            level.setBlock(pos, fixtureState, missAtInteractiveCell ? 2 : 3);
            var placed = level.getBlockState(pos);
            var entityBefore = level.getBlockEntity(pos);
            double eyeY = pos.getY() + 0.5;
            if (block != Blocks.AIR) {
                AABB shape = placed.getShape(level, pos).bounds();
                eyeY = pos.getY() + (shape.minY + shape.maxY) * 0.5;
            }
            player.setPos(pos.getX() + 0.5, eyeY - player.getEyeHeight(), pos.getZ() - (missAtInteractiveCell ? 4.5 : 2.5));
            player.setXRot(0);
            player.setYRot(0);
            player.setOldPosAndRot();
            HitResult hit = player.pick(5.0D, 0.0F, false);
            if (block == Blocks.AIR || missAtInteractiveCell ? hit.getType() != HitResult.Type.MISS
                    : !(hit instanceof BlockHitResult target) || hit.getType() != HitResult.Type.BLOCK || !target.getBlockPos().equals(pos)) {
                throw new AssertionError("native raytrace must reach fixture: " + block + " hit=" + hit);
            }
            if (missAtInteractiveCell && (!(hit instanceof BlockHitResult miss) || !miss.getBlockPos().equals(pos)
                    || level.getBlockState(miss.getBlockPos()).getBlock() != Blocks.OAK_DOOR)) {
                throw new AssertionError("native MISS endpoint must be the open interactive door cell");
            }
            tool.handleKeybind(player, stack, HbmKeybind.ABILITY_CYCLE, pressed);
            int expected = !pressed || interactive ? 1 : sneak ? 0 : 2;
            if (tool.getConfiguration(stack).currentPreset() != expected) {
                throw new AssertionError("source cycle/interaction guard differs: " + block + " y=" + y
                        + " sneak=" + sneak + " pressed=" + pressed);
            }
            if ((!pressed || interactive) && !stack.getTag().equals(before)) {
                throw new AssertionError("blocked/released cycle must leave tool NBT byte-for-byte equivalent");
            }
            if (player.containerMenu != menuBefore || level.getBlockState(pos) != placed
                    || level.getBlockEntity(pos) != entityBefore) {
                throw new AssertionError("interaction guard must inspect declarations without invoking block interaction");
            }
            if (!stack.getTag().getString("cycleSentinel").equals("preserve")) {
                throw new AssertionError("cycle must preserve unrelated tool data");
            }
        } finally {
            for (int z = -5; z <= 6; z++) level.setBlock(pos.offset(0, 0, z), Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityCreativePlain")
    public static void creativeOrdinaryAbilityHarvestHasNoBlockLootOrToolCost(GameTestHelper helper) {
        for (Item item : List.of(ModItems.TITANIUM_PICKAXE.get(), ModItems.STEEL_PICKAXE.get(),
                ModItems.CMB_PICKAXE.get(), ModItems.ELEC_PICKAXE.get())) {
            verifyAbilityHarvest(helper, item, ToolHarvestAbilities.NONE, true, null);
        }
        HbmNtm.LOGGER.info("ABILITY_CREATIVE_PLAIN_TOOLS=4");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityCreativeEnchant")
    public static void creativeSilkAndLuckAbilityHarvestHasNoBlockLootOrToolCost(GameTestHelper helper) {
        for (IToolHarvestAbility ability : List.of(ToolHarvestAbilities.SILK, ToolHarvestAbilities.LUCK)) {
            verifyAbilityHarvest(helper, ModItems.CMB_PICKAXE.get(), ability, true, null);
        }
        HbmNtm.LOGGER.info("ABILITY_CREATIVE_TEMPORARY_ENCHANTMENTS=2");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilitySurvivalCreativeControls")
    public static void survivalHarvestAndCreativeSmelterRetainSourceOutputsAndCosts(GameTestHelper helper) {
        for (Item item : List.of(ModItems.TITANIUM_PICKAXE.get(), ModItems.STEEL_PICKAXE.get(),
                ModItems.CMB_PICKAXE.get(), ModItems.ELEC_PICKAXE.get())) {
            verifyAbilityHarvest(helper, item, ToolHarvestAbilities.NONE, false, Items.COBBLESTONE);
        }
        verifyAbilityHarvest(helper, ModItems.CMB_PICKAXE.get(), ToolHarvestAbilities.SILK, false, Items.STONE);
        verifyAbilityHarvest(helper, ModItems.CMB_PICKAXE.get(), ToolHarvestAbilities.SMELTER, false, Items.STONE);
        // Legacy converting abilities still deliver their result after harvestBlock(true), even in creative.
        verifyAbilityHarvest(helper, ModItems.CMB_PICKAXE.get(), ToolHarvestAbilities.SMELTER, true, Items.STONE);
        HbmNtm.LOGGER.info("ABILITY_SURVIVAL_CONTROLS=6 CREATIVE_SMELTER_CONTROLS=1");
        helper.succeed();
    }

    private static void verifyAbilityHarvest(GameTestHelper helper, Item item, IToolHarvestAbility ability,
                                              boolean creative, Item expectedDrop) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 3, 2));
        AABB region = new AABB(pos).inflate(3);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AbilityHarvest"));
        ItemStack stack = new ItemStack(item);
        HbmAbilityToolItem tool = (HbmAbilityToolItem) item;
        HbmPoweredAbilityToolItem powered = tool instanceof HbmPoweredAbilityToolItem value ? value : null;
        if (powered != null) powered.setCharge(stack, 100_000L);
        stack.enchant(Enchantments.BLOCK_EFFICIENCY, 2);
        var originalEnchantments = EnchantmentHelper.getEnchantments(stack);
        ToolAbilityConfiguration configuration = new ToolAbilityConfiguration();
        configuration.presets().add(new ToolPreset(ToolAreaAbilities.NONE, 0, ability, 0));
        tool.setConfiguration(stack, configuration);
        player.getAbilities().instabuild = creative;
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        int damageBefore = stack.getDamageValue();
        long chargeBefore = powered == null ? 0 : powered.getCharge(stack);
        String label = item + " " + ability.getName() + " creative=" + creative;
        try {
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
            if (tool.getConfiguration(stack).getActivePreset().harvestAbility != ability) {
                throw new AssertionError("fixture ability must be supported by real registered item: " + label);
            }
            boolean handled = tool.handleAbilityBlockBreak(new BlockEvent.BreakEvent(
                    level, pos, level.getBlockState(pos), player));
            if (!handled || !level.getBlockState(pos).isAir()) {
                throw new AssertionError("real ability event path must remove block: " + label);
            }
            var drops = level.getEntitiesOfClass(ItemEntity.class, region);
            if (expectedDrop == null ? !drops.isEmpty()
                    : drops.size() != 1 || !drops.get(0).getItem().is(expectedDrop)
                    || drops.get(0).getItem().getCount() != 1) {
                throw new AssertionError("source harvest outputs differ: " + label + " drops="
                        + drops.stream().map(ItemEntity::getItem).toList());
            }
            if (creative) {
                if (stack.getDamageValue() != damageBefore || powered != null && powered.getCharge(stack) != chargeBefore) {
                    throw new AssertionError("creative harvest must preserve durability and charge: " + label);
                }
            } else if (powered == null ? stack.getDamageValue() != damageBefore + 1
                    : powered.getCharge(stack) >= chargeBefore) {
                throw new AssertionError("survival harvest must pay original tool cost: " + label);
            }
            if (!EnchantmentHelper.getEnchantments(stack).equals(originalEnchantments)) {
                throw new AssertionError("temporary harvest enchantments must restore originals: " + label);
            }
        } finally {
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        }
    }

    /**
     * 1.7.10 ShredderRecipes maps Sellafield metadata 0..5 to nuclear scrap
     * quantities 1, 2, 3, 5, 7 and 15.  The modern ability bridge carries the
     * same metadata through {@link LegacyStateBlockItem#TAG_VARIANT}.
     */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityHarvest")
    public static void sellafieldVariantsResolveToLegacyShredderOutputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (!(ModBlocks.SELLAFIELD.get().asItem() instanceof LegacyStateBlockItem sellafieldItem)) {
            throw new AssertionError("sellafield must retain LegacyStateBlockItem variant data");
        }

        int[] expectedScrap = {1, 2, 3, 5, 7, 15};
        for (int variant = 0; variant < expectedScrap.length; variant++) {
            ItemStack input = LegacyStateBlockItem.createStack(sellafieldItem, variant);
            ItemProcessingRecipe recipe = ItemProcessingRecipeRuntime.find(level,
                    ItemProcessingRecipe.Machine.SHREDDER, input);
            if (recipe == null) {
                throw new AssertionError("missing sellafield shredder recipe for legacy variant " + variant);
            }
            if (recipe.input().partialNbt().getInt(LegacyStateBlockItem.TAG_VARIANT) != variant) {
                throw new AssertionError("sellafield recipe " + variant + " must retain its legacy variant predicate");
            }
            if (recipe.outputStacks().size() != 1) {
                throw new AssertionError("sellafield recipe " + variant + " must have exactly one output");
            }
            ItemStack output = recipe.outputStacks().get(0);
            if (!output.is(ModItems.legacyItem("scrap_nuclear").get()) || output.getCount() != expectedScrap[variant]) {
                throw new AssertionError("sellafield legacy variant " + variant + " expected scrap_nuclear x"
                        + expectedScrap[variant] + ", got " + output);
            }
        }
        helper.succeed();
    }
}
