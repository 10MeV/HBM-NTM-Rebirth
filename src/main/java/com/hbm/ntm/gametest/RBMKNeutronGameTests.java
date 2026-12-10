package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.blockentity.RBMKColumnBlockEntity;
import com.hbm.ntm.neutron.NeutronNodeWorld;
import com.hbm.ntm.neutron.RBMKFluxReceiver;
import com.hbm.ntm.neutron.RBMKNeutronHandler;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

/** Regression coverage for source-backed RBMK neutron-stream interactions. */
@PrefixGameTestTemplate(false)
public final class RBMKNeutronGameTests {
    private static final double TEST_FLUX = 100.0D;
    private static final double TEST_CONTROL_LEVEL = 0.25D;

    private RBMKNeutronGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdown")
    public static void dyatlovMeltsEveryConnectedColumnFromCoreAndDummy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        var tool = new ItemStack(com.hbm.ntm.registry.ModItems.MELTDOWN_TOOL.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
        var variants = List.of(ModBlocks.RBMK_BLANK, ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR,
                ModBlocks.RBMK_ROD, ModBlocks.RBMK_BOILER, ModBlocks.RBMK_CONTROL,
                ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_HEATER, ModBlocks.RBMK_STORAGE);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 12, 2));
        for (boolean dummy : List.of(false, true)) {
            for (int i = 0; i < variants.size(); i++) {
                placeColumn(level, origin.offset(i % 3, 0, i / 3), variants.get(i));
            }
            BlockPos isolated = origin.east(4);
            placeColumn(level, isolated, ModBlocks.RBMK_BLANK);
            BlockPos clicked = dummy ? RBMKStructureDimensions.columnTop(origin) : origin;
            tool.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,
                    net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked),
                            net.minecraft.core.Direction.UP, clicked, false)));
            for (int i = 0; i < variants.size(); i++) {
                BlockPos pos = origin.offset(i % 3, 0, i / 3);
                assertTrue(level.getBlockState(pos).is(ModBlocks.PRIBRIS.get())
                                || level.getBlockState(pos).is(ModBlocks.PRIBRIS_BURNING.get()),
                        "Dyatlov must melt every connected column: dummy=" + dummy + ", pos=" + pos
                                + ", actual=" + level.getBlockState(pos));
            }
            assertTrue(level.getBlockState(isolated).is(ModBlocks.RBMK_BLANK.get()),
                    "source flood fill must not cross an air gap");
        }
        helper.succeed();
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(RBMKNeutronGameTests.class);
        event.register(RBMKFluidGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdown")
    public static void dyatlovFloodFillDoesNotStopAtIncompleteColumns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 12, 2));
        for (boolean incompleteOrigin : List.of(false, true)) {
            placeColumn(level, origin, ModBlocks.RBMK_BLANK);
            var middle = placeColumn(level, origin.east(), ModBlocks.RBMK_MODERATOR);
            placeColumn(level, origin.east(2), ModBlocks.RBMK_BLANK);
            com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, middle.getBlockPos(), () ->
                    level.setBlock(middle.getBlockPos().above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
            assertTrue(!middle.hasOperationalLayout() && level.getBlockEntity(middle.getBlockPos()) == middle,
                    "fixture has a live RBMK core whose damaged structure cannot be repaired");
            var player = helper.makeMockSurvivalPlayer();
            var tool = new ItemStack(com.hbm.ntm.registry.ModItems.MELTDOWN_TOOL.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
            BlockPos clicked = incompleteOrigin ? middle.getBlockPos() : origin;
            tool.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,
                    net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked),
                            net.minecraft.core.Direction.UP, clicked, false)));
            for (int x = 0; x < 3; x++) {
                assertTrue(level.getBlockState(origin.east(x)).is(ModBlocks.PRIBRIS.get())
                                || level.getBlockState(origin.east(x)).is(ModBlocks.PRIBRIS_BURNING.get()),
                        "legacy getFF follows adjacent RBMK cores even when a column is incomplete: x=" + x
                                + ", actual=" + level.getBlockState(origin.east(x)));
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkInventory")
    public static void nonFuelRodMenuContentsSurviveTicksAndStateSync(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rbmk_inventory"));
        int variant = 0;
        for (var block : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD,
                ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD)) {
            BlockPos pos = helper.absolutePos(new BlockPos(variant++ * 3, 5, 0));
            var column = placeColumn(level, pos, block);
            var menu = new com.hbm.ntm.menu.RBMKRodMenu(1, player.getInventory(), column);
            player.containerMenu = menu;
            for (int action = 0; action < 3; action++) {
                var offered = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
                offered.getOrCreateTag().putString("rbmk_inventory", block.getId() + ":" + action);
                if (action == 0) {
                    menu.setCarried(offered.copy());
                    menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                    assertTrue(menu.getCarried().isEmpty(), "ordinary click deposits the whole stack");
                } else if (action == 1) {
                    player.getInventory().setItem(9, offered.copy());
                    assertTrue(ItemStack.matches(offered, menu.quickMoveStack(player, 1)),
                            "Shift returns the original moved stack");
                    assertTrue(player.getInventory().getItem(9).isEmpty(), "Shift debits the player once");
                } else {
                    player.getInventory().setItem(0, offered.copy());
                    menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.SWAP, player);
                    assertTrue(player.getInventory().getItem(0).isEmpty(), "number key debits the hotbar once");
                }
                assertTrue(ItemStack.matches(offered, menu.getSlot(0).getItem()), "menu accepts source ordinary items");
                for (int tick = 0; tick < 5; tick++) {
                    RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                    assertTrue(ItemStack.matches(offered, menu.getSlot(0).getItem()),
                            "non-fuel item/count/NBT must survive actual tick: " + block.getId() + "/" + action);
                }
                assertTrue(!column.hasFuelRod() && column.lastFluxQuantity() == 0,
                        "ordinary items do not become active fuel");
                var receiver = new RBMKColumnBlockEntity(pos, column.getBlockState());
                receiver.load(column.saveWithoutMetadata());
                assertTrue(ItemStack.matches(offered, ItemStack.of(receiver.saveWithoutMetadata()
                        .getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD))), "save/load preserves ordinary stack NBT");
                receiver.handleClientSyncTag(column.getClientSyncTag());
                assertTrue(ItemStack.matches(offered, ItemStack.of(receiver.saveWithoutMetadata()
                        .getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD))), "initial sync preserves ordinary stack");
                var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    column.serializeLegacyBufPacket(buffer);
                    receiver.deserializeLegacyBufPacket(buffer);
                    assertTrue(buffer.readableBytes() == 0, "binary state packet is fully consumed");
                    assertTrue(ItemStack.matches(offered, ItemStack.of(receiver.saveWithoutMetadata()
                            .getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD))),
                            "inactive-fuel binary sync must not erase menu inventory");
                } finally {
                    buffer.release();
                }
                menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                assertTrue(ItemStack.matches(offered, menu.getCarried()) && menu.getSlot(0).getItem().isEmpty(),
                        "ordinary items can be retrieved intact after ticks");
                menu.setCarried(ItemStack.EMPTY);
                buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    column.serializeLegacyBufPacket(buffer);
                    receiver.deserializeLegacyBufPacket(buffer);
                    assertTrue(!receiver.saveWithoutMetadata().contains(RBMKColumnBlockEntity.TAG_FUEL_ROD)
                                    && buffer.readableBytes() == 0,
                            "empty inventory sync clears the previously displayed stack");
                } finally {
                    buffer.release();
                }
            }
            var merge = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3);
            merge.getOrCreateTag().putString("rbmk_inventory", block.getId() + ":partial-merge");
            menu.getSlot(0).set(merge.copyWithCount(63));
            player.getInventory().setItem(9, merge.copy());
            assertTrue(ItemStack.matches(merge, menu.quickMoveStack(player, 1)), "partial Shift returns original stack");
            assertTrue(ItemStack.matches(merge.copyWithCount(64), menu.getSlot(0).getItem())
                            && ItemStack.matches(merge.copyWithCount(2), player.getInventory().getItem(9)),
                    "partial Shift must store the debited item in the actual inventory, preserving NBT");
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            assertTrue(menu.getSlot(0).getItem().getCount() == 64, "full ordinary stack survives tick");
            menu.getSlot(0).set(ItemStack.EMPTY);
            player.getInventory().clearContent();

            var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            menu.getSlot(0).set(fuel);
            var activeState = column.saveWithoutMetadata();
            activeState.putDouble("fluxQuantity", 31.0D);
            activeState.putDouble("fluxMod", 0.5D);
            column.load(activeState);
            var beforeCapacityQuery = column.saveWithoutMetadata();
            var beforeCapacityDiagnostics = column.diagnosticData();
            assertEquals(31, beforeCapacityDiagnostics.getDouble("fluxSlow")
                    + beforeCapacityDiagnostics.getDouble("fluxFast"), "capacity fixture has pending neutron flux");
            menu.getSlot(0).getMaxStackSize(fuel);
            assertTrue(beforeCapacityQuery.equals(column.saveWithoutMetadata())
                            && beforeCapacityDiagnostics.equals(column.diagnosticData()),
                    "reading slot capacity must not mutate the fuel or its incoming neutron state");

            var dropped = merge.copyWithCount(11);
            menu.getSlot(0).set(dropped);
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            menu.removed(player);
            column.getBlockState().getBlock().playerWillDestroy(level, pos, column.getBlockState(), player);
            level.destroyBlock(pos, true);
            int recovered = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(2.0D)).stream()
                    .map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(stack -> ItemStack.isSameItemSameTags(stack, dropped)).mapToInt(ItemStack::getCount).sum();
            assertEquals(11, recovered, "breaking a column returns retained ordinary contents exactly once");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkShielding")
    public static void shieldingSegmentsUseOpacityAndLinearHeightLeakage(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var previous = RBMKNeutronHandler.settings(); double[] leaked = {0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(previous.moderatorEfficiency(), previous.reflectorEfficiency(),
                    previous.absorberEfficiency(), previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, where, amount) -> leaked[0] += amount));
            var root = helper.absolutePos(new BlockPos(1, 4, 1)); clearStreamCorridor(level, root);
            var origin = placeColumn(level, root, ModBlocks.RBMK_BLANK); var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, origin); world.addNode(node);
            var stream = new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1D, 0D, 0D), 100D, 1D);
            var sample = root.east(2); int height = previous.columnHeight();
            for (var material : List.of(ModBlocks.legacyBlock("block_lead").get().defaultBlockState(),
                    ModBlocks.legacyBlock("block_steel").get().defaultBlockState(), ModBlocks.GLASS_LEAD.get().defaultBlockState(), Blocks.WATER.defaultBlockState())) {
                for (int h = 0; h < height; h++) level.setBlock(sample.above(h), material, Block.UPDATE_NONE);
                int expected = material.is(ModBlocks.GLASS_LEAD.get()) || material.is(Blocks.WATER) ? 0 : height;
                assertTrue(stream.getHits(level, sample) == expected, "source RBMK barrier uses opacity, not a lead-material bonus: " + material);
            }
            var leak = stream.getClass().getDeclaredMethod("leakFromFlux", net.minecraft.world.level.Level.class, BlockPos.class, int.class); leak.setAccessible(true);
            for (int hits = 0; hits <= height; hits++) {
                for (int h = 0; h < height; h++) level.setBlock(sample.above(h), h < hits ? ModBlocks.legacyBlock("block_lead").get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                int actual = stream.getHits(level, sample); assertTrue(actual == hits, "each opaque vertical segment contributes exactly one hit");
                leaked[0] = 0D; leak.invoke(stream, level, sample, actual);
                float expected = (float) (5D * (1D - (double) hits / height));
                assertEquals(expected, leaked[0], "partial shielding linearly reduces source leakage by covered height");
            }
        } finally { RBMKNeutronHandler.setSettings(previous); NeutronNodeWorld.unloadLevel(level); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkPerformance")
    public static void cachedColumnLayoutStillRejectsChangedOrMissingDummy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity column = placeColumn(level, pos, ModBlocks.RBMK_CONTROL);
        RBMKColumnBlock block = (RBMKColumnBlock) column.getBlockState().getBlock();
        var layout = block.getMultiblockLayout(column.getBlockState(), level, pos);
        assertTrue(layout == block.getMultiblockLayout(column.getBlockState(), level, pos),
                "immutable column layout is reused");
        assertTrue(layout.checkOffsets() == layout.checkOffsets(), "immutable check union is reused");
        assertTrue(column.hasOperationalLayout(), "complete cached layout must operate");
        BlockPos top = pos.above(RBMKStructureDimensions.columnHeightAboveCore());
        var dummy = (com.hbm.ntm.blockentity.MultiblockDummyBlockEntity) level.getBlockEntity(top);
        dummy.configure(pos, com.hbm.ntm.multiblock.LegacyProxyMode.passive().withFluid(true), true);
        assertTrue(!column.hasOperationalLayout(), "cached descriptor must reject wrong live proxy mode");
        assertTrue(com.hbm.ntm.multiblock.MultiblockHelper.ensureOperationalCoreLayoutComplete(level, pos),
                "normal repair must reconfigure a mismatched live proxy");
        assertTrue(column.hasOperationalLayout(), "reconfigured proxy must work immediately");
        level.removeBlockEntity(top);
        assertTrue(!column.hasOperationalLayout(), "cached descriptor must reject missing live dummy BE");
        var restored = new com.hbm.ntm.blockentity.MultiblockDummyBlockEntity(top, level.getBlockState(top));
        level.setBlockEntity(restored);
        restored.configure(pos, layout.proxyMode(top.subtract(pos)), true);
        assertTrue(column.hasOperationalLayout(), "reloaded dummy must be checked live rather than cached invalid");
        assertTrue(column.getReceivingTanks().isEmpty() && column.getSendingTanks().isEmpty(),
                "legacy control column has no fluid tank ports");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkPerformance")
    public static void cachedDialsObserveSameTickGameRuleChanges(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var field = com.hbm.ntm.neutron.RBMKDialRuntime.class.getDeclaredField("RULES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var keys = (java.util.Map<com.hbm.ntm.neutron.RBMKDialPlanner.DialKey,
                net.minecraft.world.level.GameRules.Key<?>>) field.get(null);
        @SuppressWarnings("unchecked")
        var speedKey = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.CONTROL_SPEED_MOD);
        @SuppressWarnings("unchecked")
        var boolKey = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.REASIM_BOILERS);
        int originalSpeed = level.getGameRules().getInt(speedKey);
        boolean originalBoilers = level.getGameRules().getBoolean(boolKey);
        try {
            var first = com.hbm.ntm.neutron.RBMKDialRuntime.settings(level);
            assertTrue(first == com.hbm.ntm.neutron.RBMKDialRuntime.settings(level),
                    "unchanged raw rules reuse parsed dials");
            level.getGameRules().getRule(speedKey).set(2_000_000, level.getServer());
            level.getGameRules().getRule(boolKey).set(!originalBoilers, level.getServer());
            var changed = com.hbm.ntm.neutron.RBMKDialRuntime.settings(level);
            assertEquals(2.0D, changed.toRuntimeSettings().controlSpeedModifier(),
                    "scaled numeric gamerule change is visible in the same tick");
            assertTrue(changed.toRuntimeSettings().reasimBoilers() != originalBoilers,
                    "boolean gamerule change is visible in the same tick");
            assertTrue(changed == com.hbm.ntm.neutron.RBMKDialRuntime.settings(level),
                    "updated raw rules establish the new cache entry");
        } finally {
            level.getGameRules().getRule(speedKey).set(originalSpeed, level.getServer());
            level.getGameRules().getRule(boolKey).set(originalBoilers, level.getServer());
        }
        assertEquals(Math.max(0.0D, originalSpeed / 1_000_000.0D),
                com.hbm.ntm.neutron.RBMKDialRuntime.settings(level).toRuntimeSettings().controlSpeedModifier(),
                "restoring gamerule invalidates cached numeric settings immediately");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void cachedNeutronNodesFollowStandardAndGlassLidState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var previous = RBMKNeutronHandler.settings();
        double[] leaked = {0.0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(
                    previous.moderatorEfficiency(), previous.reflectorEfficiency(), 1.0D,
                    previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, pos, radiation) -> leaked[0] += radiation));
            BlockPos originPos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, originPos);
            RBMKColumnBlockEntity origin = placeColumn(level, originPos, ModBlocks.RBMK_BLANK);
            BlockPos targetPos = originPos.east();
            RBMKColumnBlockEntity target = placeColumn(level, targetPos, ModBlocks.RBMK_ABSORBER);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var originNode = RBMKNeutronHandler.makeNode(world, origin);
            world.addNode(originNode);
            var targetNode = RBMKNeutronHandler.makeNode(world, target);
            world.addNode(targetNode);
            runLidStream(level, world, originNode);
            assertEquals(TEST_FLUX * 0.05D, leaked[0], "uncovered absorbing column leaks once before absorption");
            for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID, lid),
                        Block.UPDATE_ALL);
                assertTrue(target.hasRBMKLid(), "core state has installed " + lid);
                leaked[0] = 0.0D;
                runLidStream(level, world, originNode);
                assertEquals(0.0D, leaked[0], "cached stream node must respect installed " + lid);
                level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID,
                        RBMKColumnBlock.LidType.NONE), Block.UPDATE_ALL);
                leaked[0] = 0.0D;
                runLidStream(level, world, originNode);
                assertEquals(TEST_FLUX * 0.05D, leaked[0], "removing " + lid + " restores leakage immediately");
            }
            // A newly loaded core at the same position must never inherit the old tile's lid snapshot.
            level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID,
                    RBMKColumnBlock.LidType.GLASS), Block.UPDATE_ALL);
            var replacement = RBMKColumnBlockEntity.create(targetPos, level.getBlockState(targetPos));
            level.removeBlockEntity(targetPos);
            level.setBlockEntity(replacement);
            var refreshed = RBMKNeutronHandler.makeNode(world, replacement);
            assertTrue(refreshed.getBlockEntity() == replacement && refreshed.hasLid(),
                    "node reuse must follow the current loaded core and its glass lid");
        } finally {
            RBMKNeutronHandler.setSettings(previous);
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    private static void runLidStream(ServerLevel level, NeutronNodeWorld.StreamWorld world,
            RBMKNeutronHandler.RBMKNeutronNode origin) {
        new RBMKNeutronHandler.RBMKNeutronStream(origin, new Vec3(1.0D, 0.0D, 0.0D), TEST_FLUX, 1.0D)
                .runStreamInteraction(level, world);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void topDummyLidsStopFuelColumnLeakWithoutStoppingEscapedFlux(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var previous = RBMKNeutronHandler.settings();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        ItemStack originalHeld = player.getMainHandItem().copy();
        double[] leaked = {0.0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(
                    previous.moderatorEfficiency(), previous.reflectorEfficiency(), previous.absorberEfficiency(),
                    previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, pos, radiation) -> leaked[0] += radiation));
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, pos);
            var column = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("rod", fuel.save(new net.minecraft.nbt.CompoundTag()));
            tag.putBoolean("hasRod", true);
            tag.putDouble("heat", 20.0D);
            column.load(tag);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, column);
            world.addNode(node);
            var block = (RBMKColumnBlock) column.getBlockState().getBlock();
            BlockPos top = pos.above(RBMKStructureDimensions.columnHeightAboveCore());
            for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0),
                        TEST_FLUX, 1.0D));
                leaked[0] = 0.0D;
                RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                assertEquals(TEST_FLUX * 0.05D, leaked[0], "uncovered fuel tick uses legacy 5% leak");
                world.removeAllStreams();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(
                        lid == RBMKColumnBlock.LidType.GLASS ? com.hbm.ntm.registry.ModItems.RBMK_LID_GLASS.get()
                                : com.hbm.ntm.registry.ModItems.RBMK_LID.get()));
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(top),
                        net.minecraft.core.Direction.UP, top, false);
                assertTrue(level.getBlockState(top).use(level, player,
                        net.minecraft.world.InteractionHand.MAIN_HAND, hit).consumesAction(),
                        "install " + lid + " through the real top dummy interaction");
                assertTrue(column.hasRBMKLid() && node.hasLid(), "installed lid updates core and cached node");
                column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0),
                        TEST_FLUX, 1.0D));
                leaked[0] = 0.0D;
                RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                assertEquals(0.0D, leaked[0], "covered fuel tick stops local leakage for " + lid);
                world.removeAllStreams();
                runLidStream(level, world, node);
                assertTrue(leaked[0] > 0.0D, "lid must not mute unshielded horizontal escaped flux");
                assertTrue(block.onToolUse(level, player, top, net.minecraft.core.Direction.UP,
                        Vec3.atCenterOf(top), com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER),
                        "remove " + lid + " through top tool forwarding");
                assertTrue(!column.hasRBMKLid() && !node.hasLid(), "removal restores open core and cached node");
            }
        } finally {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, originalHeld);
            RBMKNeutronHandler.setSettings(previous);
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    /** Legacy control tiles were not flux receivers; type wins over the shared modern interface. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNeutron")
    public static void everyControlColumnAttenuatesFluxDespiteSharedReceiverInterface(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        List<RegistryObject<Block>> controlBlocks = List.of(
                ModBlocks.RBMK_CONTROL,
                ModBlocks.RBMK_CONTROL_MOD,
                ModBlocks.RBMK_CONTROL_AUTO,
                ModBlocks.RBMK_CONTROL_REASIM,
                ModBlocks.RBMK_CONTROL_REASIM_AUTO);

        for (int index = 0; index < controlBlocks.size(); index++) {
            BlockPos originPos = helper.absolutePos(new BlockPos(2, 2, 2 + index * 2));
            BlockPos controlPos = originPos.east();
            clearStreamCorridor(level, originPos);
            RBMKColumnBlockEntity origin = placeColumn(level, originPos, ModBlocks.RBMK_BLANK);
            RBMKColumnBlockEntity control = placeColumn(level, controlPos, controlBlocks.get(index));
            control.controlState().setLevel(TEST_CONTROL_LEVEL);

            assertTrue(control instanceof RBMKFluxReceiver,
                    "fixture must retain the shared modern flux-receiver interface overlap");
            assertTrue(control.controlLevel() == TEST_CONTROL_LEVEL,
                    "control layout and level must be operational before the stream test");

            NeutronNodeWorld.StreamWorld streamWorld = NeutronNodeWorld.getOrAddWorld(level);
            RBMKNeutronHandler.RBMKNeutronNode originNode = RBMKNeutronHandler.makeNode(streamWorld, origin);
            streamWorld.addNode(originNode);
            RBMKNeutronHandler.RBMKNeutronStream stream = new RBMKNeutronHandler.RBMKNeutronStream(
                    originNode, new Vec3(1.0D, 0.0D, 0.0D), TEST_FLUX, 1.0D);

            stream.runStreamInteraction(level, streamWorld);
            assertEquals(TEST_FLUX * TEST_CONTROL_LEVEL, stream.getFluxQuantity(),
                    "control column " + control.kind() + " must apply its legacy extraction multiplier");
        }

        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void nonFuelColumnsDoNotEvictActiveNeutronCache(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            assertTrue(rod.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "load the source-backed fuel rod");
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var source = RBMKNeutronHandler.makeNode(world, rod);
            world.addNode(source);
            rod.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(source, new Vec3(1, 0, 0), 100, 1));
            RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
            world.removeAllStreams();
            assertEquals(100, rod.lastFluxQuantity(), "source must be active before cleanup");
            for (var block : List.of(ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_AUTO,
                    ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR, ModBlocks.RBMK_ABSORBER,
                    ModBlocks.RBMK_BLANK, ModBlocks.RBMK_BOILER)) {
                RBMKColumnBlockEntity neighbor = placeColumn(level, pos.east(), block);
                var node = RBMKNeutronHandler.makeNode(world, neighbor);
                world.addNode(node);
                for (int cleanup = 0; cleanup < 3; cleanup++) {
                    world.cleanNodes();
                    assertTrue(world.getNode(pos) == source,
                            neighbor.kind() + " must not invalidate the active fuel node");
                    assertTrue(world.getNode(pos.east()) == node,
                            neighbor.kind() + " must retain its cache near active fuel");
                }
            }
            // An actually inactive ordinary rod still clears only its straight paths.
            rod.manualUnloadFuelRod();
            var diagonalColumn = placeColumn(level, pos.offset(1, 0, 1), ModBlocks.RBMK_BLANK);
            var diagonal = RBMKNeutronHandler.makeNode(world, diagonalColumn);
            world.addNode(diagonal);
            List<BlockPos> stale = source.collectStaleNodePositions(world);
            assertTrue(stale.contains(pos.east()), "inactive ordinary rod clears cardinal neighbors");
            assertTrue(!stale.contains(diagonal.getPos()), "ordinary rod must not use ReaSim disk invalidation");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fuelHeatAndBinarySnapshotsFollowLegacyTickOrder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 300);
        rod.load(data);
        var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
        var state = item.getState(fuel);
        state.setCoreHeat(500);
        state.setHullHeat(500);
        item.setState(fuel, state);
        assertTrue(rod.loadFuelRod(fuel), "load heated test rod");
        rod.setCraneIndicator(10);
        // Hand-evaluated from 1.7.10: provision = (hull-column)/2 * .2;
        // diffusion = (core-hull)/2 * .02; then isolated passive cooling = 2.5.
        double[] columnTrace = {317.5, 331.27, 342.07187};
        double[] hullTrace = {480, 463.93, 450.98683};
        var sync = new com.hbm.ntm.network.HbmTileBinarySyncState();
        var receiver = RBMKColumnBlockEntity.create(pos, rod.getBlockState());
        double expectedCore = 500;
        double expectedHull = 500;
        double expectedColumn = 300;
        for (int tick = 0; tick < 120; tick++) {
            double transfer = Math.max(0, (expectedCore - expectedHull) / 2) * 0.02;
            expectedCore -= transfer;
            expectedHull += transfer;
            double provision = Math.max(0, (expectedHull - expectedColumn) / 2) * 0.2;
            expectedHull -= provision;
            expectedColumn = Math.max(20, expectedColumn + provision - 2.5);
            if (tick < columnTrace.length) {
                assertNear(columnTrace[tick], expectedColumn, "hand-evaluated source column trace");
                assertNear(hullTrace[tick], expectedHull, "hand-evaluated source hull trace");
            }
            RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
            assertNear(expectedColumn, rod.heat(), "source column heat at tick " + tick);
            assertNear(expectedHull, item.getState(rod.rodMenuItems().getStackInSlot(0)).hullHeat(),
                    "source hull heat at tick " + tick);
            assertEquals(Math.max(0, 9 - tick), rod.craneIndicator(), "thermal callback must preserve crane countdown");
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                rod.serializeLegacyBufPacket(buffer);
                byte[] bytes = new byte[buffer.readableBytes()];
                buffer.getBytes(buffer.readerIndex(), bytes);
                assertTrue(sync.shouldSend(bytes, tick), "changed numerical snapshots send every tick");
                receiver.deserializeLegacyBufPacket(buffer);
                assertNear(expectedColumn, receiver.heat(), "binary snapshot carries current column heat");
                assertTrue(buffer.readableBytes() == 0, "fuel snapshot consumes the full packet");
                // Inspect the decoded state without requiring an operational
                // world layout on this unattached client-side packet receiver.
                var saved = receiver.saveWithoutMetadata();
                var syncedFuel = ItemStack.of(saved.getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD));
                assertTrue(syncedFuel.getItem() == item, "fuel identity must survive binary state sync");
                assertNear(expectedHull, item.getState(syncedFuel).hullHeat(),
                        "fuel hull values must update without reopening a menu or reloading the chunk");
                assertNear(expectedCore, item.getState(syncedFuel).coreHeat(), "synced fuel core heat at tick " + tick);
            } finally {
                buffer.release();
            }
        }
        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fuelColumnCoolsBeforeCheckingMeltdown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
        RBMKColumnBlockEntity neighbor = placeColumn(level, pos.east(), ModBlocks.RBMK_BLANK);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 1499);
        rod.load(data);
        var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
        var state = item.getState(fuel);
        state.setCoreHeat(2000);
        state.setHullHeat(2000);
        item.setState(fuel, state);
        assertTrue(rod.loadFuelRod(fuel), "load boundary test rod");
        RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
        assertTrue(level.getBlockEntity(pos) == rod && rod.hasFuelRod(), "source thermal step prevents premature meltdown");
        assertNear(1394.29, rod.heat(), "1549.1 after provision, 1396.19 after diffusion, 1394.29 after cooling");
        assertNear(172.91, neighbor.heat(), "neighbor receives heat provided in this same tick");
        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void boilerAndAutomaticControlRunBeforeBaseCooling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 120);
        boiler.load(data);
        boiler.boilerFeedTank().setFill(1000);
        RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
        assertEquals(800, boiler.boilerFeedTank().getFill(), "boil at 120C before base cooling");
        assertEquals(20000, boiler.boilerSteamTank().getFill(), "legacy steam output at 120C");
        assertNear(97.5, boiler.heat(), "boiler then passively cools from 100C");
        var control = placeColumn(level, pos.offset(3, 0, 0), ModBlocks.RBMK_CONTROL_AUTO);
        data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 400);
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT_LOWER, 100);
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT_UPPER, 500);
        data.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_LOWER, 0);
        data.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_UPPER, 100);
        data.putInt(RBMKColumnBlockEntity.TAG_FUNCTION, 0);
        control.load(data);
        RBMKColumnBlockEntity.serverTick(level, control.getBlockPos(), control.getBlockState(), control);
        assertNear(0.75, control.controlState().targetLevel(), "automatic control samples heat before cooling");
        assertNear(397.5, control.heat(), "control still receives base cooling");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void reasimCoolingPrecedesBoiling(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var field = com.hbm.ntm.neutron.RBMKDialRuntime.class.getDeclaredField("RULES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var keys = (java.util.Map<com.hbm.ntm.neutron.RBMKDialPlanner.DialKey,
                net.minecraft.world.level.GameRules.Key<?>>) field.get(null);
        @SuppressWarnings("unchecked")
        var key = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.REASIM_BOILERS);
        boolean original = level.getGameRules().getBoolean(key);
        try {
            level.getGameRules().getRule(key).set(true, level.getServer());
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            var column = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            var data = new net.minecraft.nbt.CompoundTag();
            data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 102);
            data.putInt(RBMKColumnBlockEntity.TAG_REASIM_WATER, 100);
            column.load(data);
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            assertNear(99.5, column.heat(), "cooling crosses boiling threshold first");
            assertEquals(100, column.reasimWater(), "no boiling below 100C after passive cooling");
            assertEquals(0, column.reasimSteam(), "no steam generated below cooled threshold");
        } finally {
            level.getGameRules().getRule(key).set(original, level.getServer());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fullBoilerVentsBeforeCapacityClamp(GameTestHelper helper) {
        var settings = com.hbm.ntm.neutron.RBMKRuntimeSettings.legacyDefaults();
        var thermal = new com.hbm.ntm.neutron.RBMKThermalState();
        thermal.setHeat(120);
        var boiler = new com.hbm.ntm.neutron.RBMKBoilerState();
        boiler.setFeedFill(1000);
        boiler.setSteamFill(boiler.steamMax());
        var tick = com.hbm.ntm.neutron.RBMKBoilerRuntime.tickBoiler(settings, thermal, boiler, () -> 23);
        assertTrue(tick.vented(), "full boiler must vent produced excess steam");
        assertEquals(boiler.steamMax(), boiler.steamFill(), "steam remains at capacity");
        assertEquals(23, boiler.ventDelay(), "legacy vent cooldown is scheduled");
        thermal.setHeat(120);
        assertTrue(!com.hbm.ntm.neutron.RBMKBoilerRuntime.tickBoiler(settings, thermal, boiler, () -> 29).vented(),
                "full boiler respects vent cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void neutronStreamsRunAtServerStartForAllTypes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            var column = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            int[] interactions = {0};
            for (var type : List.of(com.hbm.ntm.neutron.NeutronType.RBMK, com.hbm.ntm.neutron.NeutronType.PILE)) {
                var node = new com.hbm.ntm.neutron.NeutronNode(column, type) {};
                new com.hbm.ntm.neutron.NeutronStream(node, new Vec3(1, 0, 0), 1, 1, type) {
                    @Override
                    public void runStreamInteraction(net.minecraft.world.level.Level world,
                            NeutronNodeWorld.StreamWorld streams) {
                        interactions[0]++;
                    }
                };
            }
            var event = new net.minecraftforge.event.TickEvent.ServerTickEvent(
                    net.minecraftforge.event.TickEvent.Phase.START, () -> true, level.getServer());
            com.hbm.ntm.event.CommonForgeEvents.onServerTick(event);
            assertEquals(2, interactions[0], "RBMK and PILE queued streams are consumed before column ticks");
            assertEquals(0, NeutronNodeWorld.getDiagnostics(level).streams(), "consumed streams are cleared");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void previousTickFluxUsesControlBeforeItsNextMovement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, pos);
            var origin = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var control = placeColumn(level, pos.east(), ModBlocks.RBMK_CONTROL);
            var target = placeColumn(level, pos.east(2), ModBlocks.RBMK_ROD);
            assertTrue(origin.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "origin has fuel");
            assertTrue(target.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "target has fuel");
            control.controlState().setLevel(0.25);
            control.controlState().setTargetLevel(1);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var source = RBMKNeutronHandler.makeNode(world, origin);
            world.addNode(source);
            new RBMKNeutronHandler.RBMKNeutronStream(source, new Vec3(1, 0, 0), 100, 1);
            com.hbm.ntm.event.CommonForgeEvents.onServerTick(new net.minecraftforge.event.TickEvent.ServerTickEvent(
                    net.minecraftforge.event.TickEvent.Phase.START, () -> true, level.getServer()));
            RBMKColumnBlockEntity.serverTick(level, control.getBlockPos(), control.getBlockState(), control);
            assertTrue(control.controlLevel() > 0.25, "control has moved during this tick");
            RBMKColumnBlockEntity.serverTick(level, target.getBlockPos(), target.getBlockState(), target);
            assertEquals(25, target.lastFluxQuantity(), "fuel consumes previous tick's flux before control movement");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebris")
    public static void coriumDoesNotTrapReactorDebrisLaunch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 3, 0));
        BlockState corium = ModBlocks.CORIUM_BLOCK.get().defaultBlockState();
        for (int x = -3; x <= 5; x++) {
            for (int z = -3; z <= 5; z++) {
                for (int y = 0; y <= 8; y++) {
                    level.setBlock(origin.offset(x, y, z), y < 4 ? corium : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
        }
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.values()) {
            var debris = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level,
                    origin.getX() + 0.5, origin.getY() + 0.2, origin.getZ() + 0.5, type);
            assertDebrisEscapesCorium(debris, corium, origin);
        }
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.ZirnoxDebrisType.values()) {
            var debris = new com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity(level,
                    origin.getX() + 0.5, origin.getY() + 0.2, origin.getZ() + 0.5, type);
            assertDebrisEscapesCorium(debris, corium, origin);
        }
        helper.succeed();
    }

    private static void assertDebrisEscapesCorium(net.minecraft.world.entity.Entity debris,
            BlockState corium, BlockPos origin) {
        // Exercise the real CoriumFinite collision callback before movement,
        // as happens to scrap born inside the newly melted fuel column.
        corium.entityInside(debris.level(), origin, debris);
        debris.setDeltaMovement(0.35, 0.8, 0.15);
        for (int tick = 1; tick <= 8; tick++) {
            Vec3 before = debris.position();
            debris.tick();
            Vec3 moved = debris.position().subtract(before);
            assertNear(0.35, moved.x, "corium must not shrink or reverse debris X velocity");
            assertNear(0.8 - 0.04 * tick, moved.y, "corium must not trap debris above the molten core");
            assertNear(0.15, moved.z, "corium must not shrink or reverse debris Z velocity");
        }
        assertTrue(debris.getY() > origin.getY() + 4, "scrap must fly out of the corium column");
        debris.discard();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebris")
    public static void rbmkDebrisStopsRotatingAfterLandingAndReboundsOffWalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 3, 0));
        for (int x = -2; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                for (int y = 1; y <= 7; y++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
        }
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.values()) {
            var debris = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level,
                    origin.getX() + 0.5, origin.getY() + 4, origin.getZ() + 0.5, type);
            float rotation = debris.debrisRotation;
            debris.tick();
            assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(debris.debrisRotation - rotation) - 10) < 0.0001,
                    "source debris tumbles while airborne");
            for (int tick = 0; tick < 40 && !debris.onGround(); tick++) debris.tick();
            assertTrue(debris.onGround(), "all RBMK debris sizes must land on a solid surface");
            rotation = debris.debrisRotation;
            double landedY = debris.getY();
            for (int tick = 0; tick < 20; tick++) debris.tick();
            assertNear(rotation, debris.debrisRotation, "landed debris must stop rotating");
            assertNear(rotation, debris.debrisRotationO, "landed renderer interpolation must also stop");
            assertNear(landedY, debris.getY(), "landed debris must stay at rest");
            debris.discard();
        }
        level.setBlock(origin.offset(2, 2, 0), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
        var debris = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level,
                origin.getX() + 1.5, origin.getY() + 2, origin.getZ() + 0.5,
                com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.FUEL);
        debris.setDeltaMovement(1, 0, 0);
        debris.tick();
        assertNear(-0.75, debris.getDeltaMovement().x, "real walls keep the legacy horizontal rebound");
        debris.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebris")
    public static void rbmkDebrisTypePacketsRefreshCollisionDimensions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var source = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        var replica = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        assertNear(0.5, replica.getBbWidth(), "default BLANK collision width is ready before metadata arrives");
        assertNear(0.5, replica.getBbHeight(), "default BLANK collision height is ready before metadata arrives");
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.values()) {
            source.setDebrisType(type);
            var updates = source.getEntityData().packDirty();
            if (updates != null) replica.getEntityData().assignValues(updates);
            var plan = com.hbm.ntm.neutron.RBMKDebrisPlanner.rbmk(type);
            assertNear(plan.width(), replica.getBbWidth(), "synced debris type must update collision width");
            assertNear(plan.height(), replica.getBbHeight(), "synced debris type must update collision height");
        }
        source.discard();
        replica.discard();
        helper.succeed();
    }

    private static void assertNear(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 1.0E-8 || !Double.isFinite(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdownPerformance", timeoutTicks = 600)
    public static void largeMeltdownPreservesBlocksDebrisAndRandomSequence(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var chunks = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        for (int size : new int[]{8, 16, 32}) {
            BlockPos origin = helper.absolutePos(new BlockPos(128 + size * 4, 30, 128));
            for (int x = (origin.getX() - 2) >> 4; x <= (origin.getX() + size + 2) >> 4; x++) {
                for (int z = (origin.getZ() - 2) >> 4; z <= (origin.getZ() + size + 2) >> 4; z++) {
                    var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                    chunks.add(chunk);
                    level.setChunkForced(x, z, true);
                }
            }
        }
        helper.startSequence().thenWaitUntil(() -> {
            for (var chunk : chunks) {
                helper.assertTrue(level.isPositionEntityTicking(chunk.getMiddleBlockPosition(80)),
                        "large meltdown fixture waits for real entity-ticking chunks: " + chunk);
            }
        }).thenExecute(() -> {
            try {
                runLargeMeltdownParityScenarios(helper);
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            } finally {
                for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false);
            }
        }).thenSucceed();
    }

    private static void runLargeMeltdownParityScenarios(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        try (var recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"))) {
            recording.setName("RBMK large meltdown");
            recording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(2));
            recording.start();
            for (int size : new int[]{8, 16, 32}) {
                BlockPos origin = helper.absolutePos(new BlockPos(128 + size * 4, 30, 128));
                var columns = new java.util.ArrayList<RBMKColumnBlockEntity>();
                for (int x = -1; x <= size; x++) {
                    for (int z = -1; z <= size; z++) {
                        for (int y = 0; y <= 9; y++) {
                            level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                        }
                    }
                }
                for (int x = 0; x < size; x++) {
                    for (int z = 0; z < size; z++) {
                        var block = switch ((x + z) % 4) {
                            case 0 -> ModBlocks.RBMK_ROD_MOD;
                            case 1 -> ModBlocks.RBMK_BOILER;
                            case 2 -> ModBlocks.RBMK_MODERATOR;
                            default -> ModBlocks.RBMK_CONTROL;
                        };
                        var column = placeColumn(level, origin.offset(x, 0, z), block);
                        if (block == ModBlocks.RBMK_ROD_MOD) {
                            assertTrue(column.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                                    "performance fixture loads real fuel");
                        }
                        columns.add(column);
                    }
                }
                level.random.setSeed(0x52424d4bL + size);
                long started = System.nanoTime();
                columns.get(0).triggerLegacyMeltdown();
                long elapsed = System.nanoTime() - started;
                var region = new net.minecraft.world.phys.AABB(origin.offset(-2, -2, -2), origin.offset(size + 2, 15, size + 2));
                var debris = new java.util.ArrayList<com.hbm.ntm.entity.projectile.RBMKDebrisEntity>();
                // The fixture waits for real entity-ticking chunks before spawning.
                for (var entity : level.getAllEntities()) {
                    if (entity instanceof com.hbm.ntm.entity.projectile.RBMKDebrisEntity part && region.contains(part.position())) debris.add(part);
                }
                assertTrue(debris.size() > size * size, "large meltdown retains every source debris spawn");
                var outcomes = new java.util.ArrayList<String>();
                for (int x = 0; x < size; x++) {
                    for (int z = 0; z < size; z++) {
                        assertTrue(level.getBlockEntity(origin.offset(x, 0, z)) == null, "every connected column melts in the original call");
                        for (int y = 0; y <= RBMKStructureDimensions.columnHeightAboveCore() + 1; y++) {
                            outcomes.add(x + "," + y + "," + z + ":" + level.getBlockState(origin.offset(x, y, z)));
                        }
                    }
                }
                var counts = new java.util.EnumMap<com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType, Integer>(
                        com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.class);
                for (var part : debris) {
                    Vec3 position = part.position().subtract(Vec3.atLowerCornerOf(origin));
                    outcomes.add(part.getDebrisType() + ":" + position + ":" + part.getDeltaMovement());
                    counts.merge(part.getDebrisType(), 1, Integer::sum);
                }
                outcomes.sort(String::compareTo);
                var digest = java.security.MessageDigest.getInstance("SHA-256");
                for (String outcome : outcomes) digest.update((outcome + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                String hash = java.util.HexFormat.of().formatHex(digest.digest());
                long randomSuccessor = level.random.nextLong();
                String expectedHash = switch (size) {
                    case 8 -> "6cb403c89b9c6f09b36eac3ce3c1ca157c5fa55a754f421b584e1f8ec66d65d5";
                    case 16 -> "7b9a0d78321f42028130c5520017a56746feec93cf4fec972f14425605669055";
                    case 32 -> "6293d9a5142affc796e4d496e6496e79fc8ea53a9776d1a076e66290d2be861b";
                    default -> throw new IllegalArgumentException("Missing pre-optimization baseline for " + size);
                };
                long expectedRandom = switch (size) {
                    case 8 -> -7190878592890999775L;
                    case 16 -> -7293611734622630785L;
                    case 32 -> 1853386917958191966L;
                    default -> throw new IllegalArgumentException();
                };
                assertTrue(expectedHash.equals(hash), "large meltdown preserves the recorded pre-optimization blocks and every debris type/position/velocity: size="
                        + size + ", actual=" + hash);
                assertTrue(expectedRandom == randomSuccessor, "large meltdown preserves RNG consumption: size=" + size);
                long debrisStarted = System.nanoTime();
                for (int tick = 0; tick < 12; tick++) {
                    for (var part : debris) if (!part.isRemoved()) part.tick();
                }
                long debrisElapsed = System.nanoTime() - debrisStarted;
                long steadyStarted = System.nanoTime();
                var threadBean = java.lang.management.ManagementFactory.getThreadMXBean();
                long steadyCpuStarted = threadBean.getCurrentThreadCpuTime();
                for (int tick = 0; tick < 120; tick++) {
                    for (var part : debris) if (!part.isRemoved()) part.tick();
                }
                long steadyElapsed = System.nanoTime() - steadyStarted;
                long steadyCpu = threadBean.getCurrentThreadCpuTime() - steadyCpuStarted;
                com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_PROFILE size={} columns={} meltdownMs={} debris={} debris12TicksMs={} counts={} outcome={} nextRandom={}",
                        size, columns.size(), elapsed / 1_000_000.0, debris.size(), debrisElapsed / 1_000_000.0, counts, hash, randomSuccessor);
                com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_STEADY_PROFILE size={} debris={} ticks=120 wallMs={} cpuMs={}",
                        size, debris.size(), steadyElapsed / 1_000_000.0, steadyCpu / 1_000_000.0);
                for (var part : debris) part.discard();
            }
            recording.stop();
            recording.dump(java.nio.file.Path.of("rbmk-large-meltdown.jfr"));
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdownPerformance")
    public static void sharedMeltdownNetworksAreReadOnceWithoutChangingDamageSnapshots(GameTestHelper helper) throws Exception {
        var water = com.hbm.ntm.fluid.HbmFluids.WATER;
        class CountingNet extends com.hbm.ntm.fluid.HbmFluidNet {
            int linkReads;
            int receiverReads;
            CountingNet() { super(water); }
            @Override public java.util.Set<com.hbm.ntm.fluid.HbmFluidNode> getLinks() {
                linkReads++;
                return super.getLinks();
            }
            @Override public synchronized java.util.List<com.hbm.ntm.fluid.HbmFluidReceiver> getSubscribedReceivers() {
                receiverReads++;
                return super.getSubscribedReceivers();
            }
        }
        var first = new CountingNet();
        var second = new CountingNet();
        var invalid = new CountingNet(); invalid.invalidate();
        for (int i = 0; i < 4096; i++) {
            var node = new com.hbm.ntm.fluid.HbmFluidNode(new BlockPos(i, 100, 0), water, java.util.Set.of());
            (i < 3072 ? first : second).forceJoinLink(node);
        }
        var receiverA = placeColumn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 10, 1)), ModBlocks.RBMK_BOILER);
        var receiverB = placeColumn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 10, 1)), ModBlocks.RBMK_BOILER);
        first.addReceiver(receiverA); first.addReceiver(receiverB); second.addReceiver(receiverB);
        var expectedNodes = new java.util.LinkedHashSet<com.hbm.ntm.fluid.HbmFluidNode>();
        var expectedReceivers = new java.util.LinkedHashSet<net.minecraft.world.level.block.entity.BlockEntity>();
        var columns = new java.util.ArrayList<RBMKColumnBlockEntity>();
        for (int i = 0; i < 1024; i++) {
            var net = switch (i % 4) { case 0 -> second; case 1 -> invalid; default -> first; };
            columns.add(new RBMKColumnBlockEntity(new BlockPos(i, 0, 0), ModBlocks.RBMK_BOILER.get().defaultBlockState()) {
                @Override protected java.util.List<com.hbm.ntm.fluid.FluidType> getFluidNodeTypes() { return java.util.List.of(water); }
                @Override public com.hbm.ntm.fluid.HbmFluidNet getFluidNet(com.hbm.ntm.fluid.FluidType type) { return net; }
            });
        }
        long referenceStarted = System.nanoTime();
        for (var column : columns) {
            var net = column.getFluidNet(water);
            if (!net.isValid()) continue;
            expectedNodes.addAll(net.getLinks());
            for (var receiver : net.getSubscribedReceivers()) {
                if (receiver instanceof net.minecraft.world.level.block.entity.BlockEntity be) expectedReceivers.add(be);
            }
        }
        long referenceNanos = System.nanoTime() - referenceStarted;
        int oldReads = first.linkReads + second.linkReads;
        first.linkReads = second.linkReads = first.receiverReads = second.receiverReads = 0;
        var collect = RBMKColumnBlockEntity.class.getDeclaredMethod("collectMeltdownFluidNetworks", java.util.List.class);
        collect.setAccessible(true);
        long optimizedStarted = System.nanoTime();
        Object snapshot = collect.invoke(receiverA, columns);
        long optimizedNanos = System.nanoTime() - optimizedStarted;
        var nodes = snapshot.getClass().getDeclaredMethod("pipeNodes"); nodes.setAccessible(true);
        var receivers = snapshot.getClass().getDeclaredMethod("receivers"); receivers.setAccessible(true);
        assertTrue(expectedNodes.equals(nodes.invoke(snapshot)), "shared-net optimization keeps exactly the same overpressure pipe union");
        assertTrue(expectedReceivers.equals(receivers.invoke(snapshot)), "shared-net optimization keeps exactly the same receiver union");
        assertTrue(expectedReceivers.size() == 2, "source shared receivers stay available for overpressure damage");
        assertTrue(first.linkReads == 1 && second.linkReads == 1 && first.receiverReads == 1 && second.receiverReads == 1,
                "each distinct valid network is copied once regardless of connected column count");
        assertTrue(invalid.linkReads == 0 && invalid.receiverReads == 0, "invalid networks remain excluded");
        com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_NETWORK_PROFILE columns={} nodes={} oldSnapshotReads={} newSnapshotReads={} referenceMs={} optimizedMs={}",
                columns.size(), expectedNodes.size(), oldReads, first.linkReads + second.linkReads,
                referenceNanos / 1_000_000.0, optimizedNanos / 1_000_000.0);
        helper.succeed();
    }

    private static RBMKColumnBlockEntity placeColumn(ServerLevel level, BlockPos pos,
            RegistryObject<Block> blockObject) {
        Block block = blockObject.get();
        assertTrue(block instanceof RBMKColumnBlock, "RBMK column registry object must use RBMKColumnBlock");
        RBMKColumnBlock columnBlock = (RBMKColumnBlock) block;
        // The empty GameTest template sits in generated terrain. Give the
        // source-backed vertical column the same replaceable space as an
        // ordinary player placement before asking setPlacedBy to fill it.
        for (int height = 0; height <= RBMKStructureDimensions.columnHeightAboveCore(); height++) {
            level.setBlock(pos.above(height), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        columnBlock.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        assertTrue(level.getBlockEntity(pos) instanceof RBMKColumnBlockEntity,
                "RBMK column placement must create its shared block entity at " + pos + ", got "
                        + level.getBlockState(pos));
        return (RBMKColumnBlockEntity) level.getBlockEntity(pos);
    }

    private static void clearStreamCorridor(ServerLevel level, BlockPos originPos) {
        for (int distance = 0; distance <= RBMKNeutronHandler.settings().fluxRange(); distance++) {
            BlockPos base = originPos.east(distance);
            for (int height = 0; height < RBMKStructureDimensions.neutronScanSegments(); height++) {
                level.setBlock(base.above(height), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebrisCollisionIndex")
    public static void debrisCollisionIndexPreservesNativeShapesOrderAndNestedQueries(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var section = new net.minecraft.world.level.entity.EntitySection<net.minecraft.world.entity.Entity>(
                net.minecraft.world.entity.Entity.class, net.minecraft.world.level.entity.Visibility.TICKING);
        var storageField = java.util.Arrays.stream(section.getClass().getDeclaredFields())
                .filter(field -> net.minecraft.util.ClassInstanceMultiMap.class.isAssignableFrom(field.getType())).findFirst().orElseThrow();
        storageField.setAccessible(true);
        assertTrue(storageField.get(section) instanceof com.hbm.ntm.util.HbmCollisionClassInstanceMultiMap,
                "production EntitySection coremod must install the native collision candidate index");
        var all = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        for (int i = 0; i < 256; i++) {
            var part = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
            part.setPos(0.5, 1, 0.5); all.add(part); section.add(part);
        }
        var zirnox = new com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity(level);
        zirnox.setPos(0.5, 1, 0.5); all.add(zirnox); section.add(zirnox);
        var boat = net.minecraft.world.entity.EntityType.BOAT.create(level);
        boat.setPos(0.5, 1, 0.5); all.add(boat); section.add(boat);
        // Subclasses are deliberately retained: mods may override solidity.
        var solidSubclass = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level) {
            @Override public boolean canBeCollidedWith() { return true; }
        };
        solidSubclass.setPos(0.5, 1, 0.5); all.add(solidSubclass); section.add(solidSubclass);
        net.minecraft.world.level.EntityGetter getter = new net.minecraft.world.level.EntityGetter() {
            @Override public java.util.List<net.minecraft.world.entity.Entity> getEntities(net.minecraft.world.entity.Entity except,
                    net.minecraft.world.phys.AABB bounds, java.util.function.Predicate<? super net.minecraft.world.entity.Entity> predicate) {
                var result = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
                section.getEntities(bounds, entity -> {
                    if (entity != except && predicate.test(entity)) result.add(entity);
                    return net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                });
                return result;
            }
            @Override public <T extends net.minecraft.world.entity.Entity> java.util.List<T> getEntities(
                    net.minecraft.world.level.entity.EntityTypeTest<net.minecraft.world.entity.Entity, T> type,
                    net.minecraft.world.phys.AABB bounds, java.util.function.Predicate<? super T> predicate) {
                var result = new java.util.ArrayList<T>();
                section.getEntities(type, bounds, entity -> {
                    if (predicate.test(entity)) result.add(entity);
                    return net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                });
                return result;
            }
            @Override public java.util.List<? extends net.minecraft.world.entity.player.Player> players() { return java.util.List.of(); }
        };
        var bounds = new net.minecraft.world.phys.AABB(-2, 0, -2, 2, 4, 2);
        var mover = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        var nativeMover = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level) {};
        for (int pass = 0; pass < 3; pass++) {
            var nativeShapes = getter.getEntityCollisions(nativeMover, bounds).stream().map(net.minecraft.world.phys.shapes.VoxelShape::bounds).toList();
            var indexedShapes = getter.getEntityCollisions(mover, bounds).stream().map(net.minecraft.world.phys.shapes.VoxelShape::bounds).toList();
            assertTrue(nativeShapes.equals(indexedShapes), "indexed and native collision shapes/order match through lifecycle changes");
            assertTrue(((net.minecraft.world.level.EntityGetter) getter).getEntities((net.minecraft.world.entity.Entity) null, bounds, entity -> true).size() == all.size(), "ordinary queries still include every scrap");
            int[] predicateCalls = {0};
            var indexed = com.hbm.ntm.util.HbmDebrisCollisionQuery.getEntities(getter, mover, bounds, entity -> {
                predicateCalls[0]++;
                assertTrue(((net.minecraft.world.level.EntityGetter) getter).getEntities((net.minecraft.world.entity.Entity) null, bounds, nested -> true).size() == all.size(),
                        "nested predicate queries see all scraps without leaking the optimization scope");
                return mover.canCollideWith(entity);
            });
            assertTrue(indexed.size() == nativeShapes.size(), "indexed predicate preserves every real collider");
            assertTrue(predicateCalls[0] <= 3, "collision broad-phase must not rescan the 257 non-solid scraps");
            if (pass == 0) {
                section.remove(boat); all.remove(boat);
            } else if (pass == 1) {
                section.add(boat); all.add(boat);
                boat.setPos(100, 1, 100);
                section.remove(boat); all.remove(boat);
                boat.setPos(0.5, 1, 0.5); section.add(boat); all.add(boat);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNaturalMeltdown", timeoutTicks = 600)
    public static void largeMeltdownNaturalTicksKeepAllAftermathActive(GameTestHelper helper) {
        var level = helper.getLevel();
        int size = 32;
        BlockPos origin = helper.absolutePos(new BlockPos(192, 30, 192));
        var chunks = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        for (int x = (origin.getX() - 16) >> 4; x <= (origin.getX() + size + 16) >> 4; x++) {
            for (int z = (origin.getZ() - 16) >> 4; z <= (origin.getZ() + size + 16) >> 4; z++) {
                var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                chunks.add(chunk); level.setChunkForced(x, z, true);
            }
        }
        jdk.jfr.Recording[] recording = {null};
        helper.startSequence().thenWaitUntil(() -> {
            for (var chunk : chunks) helper.assertTrue(level.isPositionEntityTicking(chunk.getMiddleBlockPosition(80)),
                    "natural meltdown fixture waits for ticking chunks");
        }).thenExecute(() -> {
            for (int x = -1; x <= size; x++) {
                for (int z = -1; z <= size; z++) {
                    level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    for (int y = 0; y <= 10; y++) level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
            RBMKColumnBlockEntity trigger = null;
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    var block = switch ((x + z) % 4) {
                        case 0 -> ModBlocks.RBMK_ROD_MOD;
                        case 1 -> ModBlocks.RBMK_BOILER;
                        case 2 -> ModBlocks.RBMK_MODERATOR;
                        default -> ModBlocks.RBMK_CONTROL;
                    };
                    var column = placeColumn(level, origin.offset(x, 0, z), block);
                    if (block == ModBlocks.RBMK_ROD_MOD) helper.assertTrue(column.loadFuelRod(
                            new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())), "natural fixture loads real fuel");
                    if (trigger == null) trigger = column;
                }
            }
            try {
                recording[0] = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
                recording[0].start();
            } catch (Exception exception) { throw new RuntimeException(exception); }
            trigger.triggerLegacyMeltdown();
            long count = 0;
            for (var entity : level.getAllEntities()) {
                if (entity instanceof com.hbm.ntm.entity.projectile.RBMKDebrisEntity) count++;
            }
            helper.assertTrue(count > 2500, "natural meltdown retains thousands of full entities");
        }).thenIdle(140).thenExecute(() -> {
            var times = level.getServer().tickTimes.clone();
            java.util.Arrays.sort(times);
            double mean = java.util.Arrays.stream(times).average().orElseThrow() / 1_000_000;
            int count = 0;
            for (var entity : level.getAllEntities()) {
                if (entity instanceof com.hbm.ntm.entity.projectile.RBMKDebrisEntity) count++;
            }
            helper.assertTrue(count > 2500, "natural simulation must not cull scrap to meet a performance target");
            com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_NATURAL_PROFILE columns=1024 ticks=100 meanMs={} p95Ms={} maxMs={} debris={}",
                    mean, times[94] / 1_000_000.0, times[99] / 1_000_000.0, count);
            try {
                recording[0].stop(); recording[0].dump(java.nio.file.Path.of("rbmk-natural-meltdown.jfr")); recording[0].close();
            } catch (Exception exception) { throw new RuntimeException(exception); }
            finally { for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false); }
        }).thenSucceed();
    }

    private static void assertEquals(double expected, double actual, String message) {
        if (Double.compare(expected, actual) != 0) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
