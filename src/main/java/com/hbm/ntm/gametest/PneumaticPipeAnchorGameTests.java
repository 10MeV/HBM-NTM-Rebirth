package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.PneumaticPipeAnchorBlock;
import com.hbm.ntm.blockentity.FluidPipeAnchorBlockEntity;
import com.hbm.ntm.blockentity.PipeAnchor;
import com.hbm.ntm.blockentity.PneumaticPipeAnchorBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageAccessBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageExporterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageImporterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity;
import com.hbm.ntm.blockentity.PneumaticTubeBlockEntity;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.uninos.HbmNetworkNode.NodeConnection;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache.StackIdentity;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class PneumaticPipeAnchorGameTests {
    private PneumaticPipeAnchorGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorPlacement")
    public static void pneumaticAnchorSixFacesExposeOnlyTheMountAndKeepCollision(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(11, 6, 9));
        var block = ModBlocks.PIPE_ANCHOR_PNEUMATIC.get();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack hand = player.getMainHandItem();
        try {
            level.setBlock(base, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (Direction facing : Direction.values()) {
                var pos = base.relative(facing);
                var mount = facing.getOpposite();
                var stack = new ItemStack(block);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var hit = new BlockHitResult(Vec3.atCenterOf(base).relative(facing, 0.5D), facing, base, false);
                var placement = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
                var state = block.getStateForPlacement(placement);
                check(state != null && state.getValue(PneumaticPipeAnchorBlock.FACING) == facing,
                        "actual placement follows clicked face " + facing);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var anchor = (PneumaticPipeAnchorBlockEntity) level.getBlockEntity(pos);
                tick(anchor);
                var node = PneumaticNodespace.getNode(level, pos);
                check(node != null && node.getConnectionPoints().equals(Set.of(NodeConnection.point(pos),
                        new NodeConnection(base, mount))), "one self point and one physical connection " + facing);
                var shape = state.getShape(level, pos).bounds();
                check(shape.equals(state.getCollisionShape(level, pos).bounds()), "collision follows outline");
                for (Direction side : Direction.values()) {
                    check(anchor.canConnectPneumatic(side) == (side == mount), "only the mounted face accepts a tube");
                    check(shape.contains(new Vec3(.5, .5, .5).relative(side, .45)) == (side == mount),
                            "only mount reaches the edge " + facing + "/" + side);
                    check(!anchor.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent()
                                    && !anchor.getCapability(ForgeCapabilities.FLUID_HANDLER, side).isPresent(),
                            "no inventory or fluid capability on anchor");
                }
                check(HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR) == null, "anchor consumes no AIR");
                level.removeBlock(pos, false);
                check(node.isExpired() && PneumaticNodespace.getNode(level, pos) == null, "removed node retired");
            }
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            level.removeBlock(base, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorTools")
    public static void pneumaticAnchorWrenchHonoursTypeThreeDimensionalRangeAndMultipleLinks(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(12, 4, 9));
        var first = place(level, pos, Direction.UP);
        var edge = place(level, pos.offset(6, 0, 8), Direction.WEST);
        var far = place(level, pos.offset(6, 1, 8), Direction.WEST);
        var branch = place(level, pos.above(5), Direction.DOWN);
        BlockPos fluidPos = pos.south(4);
        level.setBlock(fluidPos, ModBlocks.PIPE_ANCHOR.get().defaultBlockState(), Block.UPDATE_ALL);
        var fluid = (FluidPipeAnchorBlockEntity) level.getBlockEntity(fluidPos);
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack hand = player.getMainHandItem();
        boolean sneaking = player.isShiftKeyDown();
        try {
            var wrench = new ItemStack(ModItems.WRENCH.get());
            wrench.getOrCreateTag().putString("owner", "preserve");
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            player.setShiftKeyDown(true);
            check(!click(player, pos) && !wrench.getTag().contains("x"), "shift does not select an anchor");
            player.setShiftKeyDown(false);
            check(PipeAnchor.canLink(first, far) == PipeAnchor.LinkResult.TOO_FAR
                            && PipeAnchor.canLink(first, first) == PipeAnchor.LinkResult.SAME_BLOCK
                            && PipeAnchor.canLink(first, fluid) == PipeAnchor.LinkResult.INCOMPATIBLE,
                    "distance includes height and different networks are incompatible");
            for (BlockPos invalid : List.of(pos, far.getBlockPos(), fluidPos)) {
                connect(player, pos, invalid);
                check(!first.hasRemoteConnections() && !fluid.hasRemoteConnections() && !far.hasRemoteConnections(),
                        "invalid second click never alters either network");
            }
            connect(player, fluidPos, pos);
            check(!fluid.hasRemoteConnections() && fluid.getFluidType() == HbmFluids.NONE, "reverse type mismatch");
            connect(player, pos, edge.getBlockPos());
            connect(player, pos, edge.getBlockPos());
            connect(player, pos, branch.getBlockPos());
            check(wrench.getDamageValue() == 0 && "preserve".equals(wrench.getTag().getString("owner")),
                    "wrench connection leaves durability and unrelated state untouched");
            check(first.getRemoteConnections().equals(Set.of(edge.getBlockPos(), branch.getBlockPos()))
                            && edge.hasRemoteConnection(pos) && branch.hasRemoteConnection(pos),
                    "exactly ten metres and multiple distinct remote links are legal");
            PneumaticNodespace.tick(level);
            check(PneumaticNodespace.getNetwork(level, pos).linkCount() == 3, "three anchors share one network");
            level.removeBlock(edge.getBlockPos(), false);
            PneumaticNodespace.tick(level);
            check(first.getRemoteConnections().equals(Set.of(branch.getBlockPos()))
                            && PneumaticNodespace.getNetwork(level, pos).linkCount() == 2,
                    "removing one branch retains the remaining pair");
            check(click(player, pos), "select start before its removal");
            level.removeBlock(pos, false);
            check(click(player, branch.getBlockPos()) && !wrench.getTag().contains("x")
                            && !branch.hasRemoteConnections(), "missing start resets wrench and surviving endpoint");
        } finally {
            player.setShiftKeyDown(sneaking);
            player.setItemInHand(InteractionHand.MAIN_HAND, hand);
            for (BlockPos p : List.of(pos, edge.getBlockPos(), far.getBlockPos(), branch.getBlockPos(), fluidPos)) {
                level.removeBlock(p, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorDisk")
    public static void pneumaticAnchorPersistsReciprocalTopologyAcrossPacketsRotationAndReload(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(10, 4, 6));
        BlockPos remote = pos.offset(3, 4, 5);
        var a = place(level, pos, Direction.EAST);
        var b = place(level, remote, Direction.WEST);
        try {
            check(PipeAnchor.link(a, b) == PipeAnchor.LinkResult.CONNECTED, "link anchors");
            PneumaticNodespace.tick(level);
            var original = PneumaticNodespace.getNode(level, pos);
            var saved = a.saveWithoutMetadata();
            check(saved.getInt("conCount") == 1 && saved.getIntArray("con0").length == 3,
                    "legacy-shaped link positions persist");
            var client = new PneumaticPipeAnchorBlockEntity(pos, a.getBlockState());
            client.handleUpdateTag(a.getUpdateTag());
            check(client.hasRemoteConnection(remote) && client.getRenderBoundingBox().contains(Vec3.atCenterOf(remote)),
                    "initial chunk snapshot includes link and finite render bounds");
            var state = a.getBlockState();
            a.onChunkUnloaded();
            level.removeBlockEntity(pos);
            check(!original.isExpired() && b.hasRemoteConnection(pos), "chunk release keeps graph topology");
            var reloaded = new PneumaticPipeAnchorBlockEntity(pos, state);
            reloaded.load(saved);
            level.setBlockEntity(reloaded);
            reloaded.onLoad();
            tick(reloaded);
            check(PneumaticNodespace.getNode(level, pos) == original && reloaded.hasRemoteConnection(remote),
                    "fresh host reuses retained node without duplicating a link");
            level.setBlock(pos, state.setValue(PneumaticPipeAnchorBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
            PneumaticNodespace.tick(level);
            var rotated = PneumaticNodespace.getNode(level, pos);
            check(original.isExpired() && rotated.getConnections().equals(Set.of(Direction.UP))
                            && rotated.getPneumaticNet() == PneumaticNodespace.getNetwork(level, remote),
                    "rotation replaces only the physical side, not the bidirectional link");
            PneumaticNodespace.destroyNode(level, pos);
            tick(reloaded);
            PneumaticNodespace.tick(level);
            check(PneumaticNodespace.getNetwork(level, pos).linkCount() == 2, "new node restores saved direct edge");
            level.removeBlock(remote, false);
            client.onDataPacket(null, reloaded.getUpdatePacket());
            check(!client.hasRemoteConnections() && !client.getRenderBoundingBox().contains(Vec3.atCenterOf(remote)),
                    "packet removes the stale pipe and contracts the render bounds");
            var replacement = place(level, remote, Direction.UP);
            PneumaticNodespace.tick(level);
            check(!replacement.hasRemoteConnections() && PneumaticNodespace.getNetwork(level, pos)
                    != PneumaticNodespace.getNetwork(level, remote), "replacement at old coordinates inherits no edge");
        } finally {
            level.removeBlock(remote, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticAnchorChunkOrder")
    public static void pneumaticAnchorRechecksSavedLinksWhenRemoteChunkLoadsLater(GameTestHelper helper) {
        var level = helper.getLevel();
        // Keep the loaded host six blocks away from its eastern chunk boundary.
        BlockPos pos = new BlockPos(179_210, 216, 173_128);
        BlockPos remote = pos.east(10);
        var anchor = place(level, pos, Direction.UP);
        try {
            check(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, remote),
                    "the adjacent chunk must still be absent");
            var saved = new net.minecraft.nbt.CompoundTag();
            saved.putInt("conCount", 1);
            saved.putIntArray("con0", new int[] {remote.getX(), remote.getY(), remote.getZ()});
            var state = anchor.getBlockState();
            anchor.onChunkUnloaded();
            level.removeBlockEntity(pos);
            var host = new PneumaticPipeAnchorBlockEntity(pos, state);
            host.load(saved);
            level.setBlockEntity(host);
            host.onLoad();
            for (int i = 0; i < 25; i++) tick(host);
            check(host.hasRemoteConnection(remote) && !com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, remote),
                    "pending validation neither removes a saved link nor requests a chunk");
            level.getChunkAt(remote);
            check(level.isEmptyBlock(remote), "former partner was removed while the host was unloaded");
            for (int i = 0; i < 20; i++) tick(host);
            check(!host.hasRemoteConnections() && host.saveWithoutMetadata().getInt("conCount") == 0
                            && !PneumaticNodespace.getNode(level, pos).getConnectionPoints()
                            .contains(NodeConnection.direct(remote, pos)),
                    "the first retry with both chunks present retires a one-sided saved edge");
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorTransport", timeoutTicks = 130)
    public static void pneumaticAnchorRealTubesRespectPressureAndOnlyDebitSuccessfulDelivery(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(10, 4, 10));
        BlockPos remote = pos.east(8);
        BlockPos source = pos.west(2), destination = remote.east(2);
        level.setBlock(source, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(destination, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var from = (ChestBlockEntity) level.getBlockEntity(source);
        var to = (ChestBlockEntity) level.getBlockEntity(destination);
        level.setBlock(pos.west(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(remote.east(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        var sender = (PneumaticTubeBlockEntity) level.getBlockEntity(pos.west());
        var receiver = (PneumaticTubeBlockEntity) level.getBlockEntity(remote.east());
        sender.cycleInsertionDirection();
        receiver.cycleEjectionDirection();
        check(sender.getInsertionDirection() == Direction.WEST && receiver.getEjectionDirection() == Direction.EAST,
                "normal and paintable tube find the two real chests");
        var a = place(level, pos, Direction.EAST);
        var b = place(level, remote, Direction.WEST);
        check(PipeAnchor.link(a, b) == PipeAnchor.LinkResult.CONNECTED, "span the eight-block gap");
        ItemStack cargo = new ItemStack(Items.IRON_INGOT, 39);
        cargo.getOrCreateTag().putString("shipment", "pneumatic");
        from.setItem(0, cargo.copy());
        sender.compair().setFill(300);
        helper.runAfterDelay(25, () -> {
            var net = PneumaticNodespace.getNetwork(level, pos);
            check(net != null && net.linkCount() == 4 && net.getReceiverCount() == 1
                            && net == PneumaticNodespace.getNetwork(level, remote.east()),
                    "two anchors and two tubes form a single native graph");
            check(ItemStack.matches(from.getItem(0), cargo) && to.isEmpty() && sender.compair().getFill() == 300,
                    "PU1 cannot reach the other chest twelve metres away, no air or cargo lost");
            sender.compair().withPressure(2).setFill(300);
            receiver.setWhitelist(true);
            receiver.setFilterStack(0, new ItemStack(Items.GOLD_INGOT));
        });
        helper.runAfterDelay(40, () -> {
            check(ItemStack.matches(from.getItem(0), cargo) && to.isEmpty() && sender.compair().getFill() == 300,
                    "receiver rejection preserves stock and AIR even at sufficient pressure");
            receiver.setWhitelist(false);
        });
        helper.runAfterDelay(62, () -> {
            check(from.isEmpty() && ItemStack.matches(to.getItem(0), cargo) && sender.compair().getFill() == 250,
                    "one real successful transfer charges 50 AIR and preserves stack count and NBT");
            level.removeBlock(remote, false);
            from.setItem(0, new ItemStack(Items.DIAMOND, 5));
        });
        helper.runAfterDelay(82, () -> {
            check(!a.hasRemoteConnections() && from.getItem(0).getCount() == 5
                            && to.getItem(1).isEmpty() && sender.compair().getFill() == 250,
                    "removing the far anchor cuts transport and retires stale receiver leases");
            from.clearContent();
            to.clearContent();
            for (BlockPos p : List.of(source, destination, pos.west(), remote.east(), pos)) {
                level.removeBlock(p, false);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorStorage")
    public static void pneumaticAnchorRebuildsLiveCacheWithoutRefillingAndKeepsExactStock(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(10, 4, 11));
        BlockPos remote = pos.east(7);
        var a = place(level, pos, Direction.EAST);
        var b = place(level, remote, Direction.WEST);
        level.setBlock(pos.west(), ModBlocks.PNEUMATIC_STORAGE_ACCESS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(remote.east(), ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var access = (PneumaticStorageAccessBlockEntity) level.getBlockEntity(pos.west());
        var storage = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(remote.east());
        var stack = new ItemStack(Items.DIAMOND, 42);
        stack.getOrCreateTag().putString("shipment", "clutter");
        storage.compair().setFill(4000);
        storage.getItems().setStackInSlot(0, stack.copy());
        try {
            updateCaches(level, access, storage);
            check(stock(access, stack) == 0, "separate graphs do not share stock");
            for (int round = 0; round < 3; round++) {
                check(PipeAnchor.link(a, b) == PipeAnchor.LinkResult.CONNECTED, "connect two existing graphs");
                updateCaches(level, access, storage);
                check(stock(access, stack) == 42 - round * 7
                                && access.getCache().consumeItemsAndReturnQuantity(stack, 7) == 7,
                        "visible stock is registered once and can be consumed across remote edge");
                updateCaches(level, access, storage);
                check(stock(access, stack) == 35 - round * 7 && stock(access, stack) == storage.getAmountAt(0),
                        "physical and displayed stock agree");
                var old = access.getCache();
                level.removeBlock(remote, false);
                updateCaches(level, access, storage);
                check(old.hasExpired() && stock(access, stack) == 0 && storage.compair().getFill() > 0,
                        "split retires old cache and leaves storage continuously supplied");
                b = place(level, remote, Direction.WEST);
                updateCaches(level, access, storage);
                check(stock(access, stack) == 0, "replacing an anchor does not silently relink it");
            }
            check(storage.getAmountAt(0) == 21, "three deliveries debit physical stock exactly once each");
        } finally {
            storage.clearForRemoval();
            for (BlockPos p : List.of(pos.west(), remote.east(), pos, remote)) {
                level.removeBlock(p, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorRoundTrip", timeoutTicks = 250)
    public static void pneumaticAnchorAllFiveDevicesResumePendingInputAfterReconnection(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos near = helper.absolutePos(new BlockPos(10, 4, 10)), far = near.east(9);
        BlockPos local = near.west(), remote = far.east(), signal = local.south(2);
        var a = place(level, near, Direction.EAST);
        var b = place(level, far, Direction.WEST);
        level.setBlock(local, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(remote, ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(local.west(), ModBlocks.PNEUMATIC_STORAGE_ACCESS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(local.north(), ModBlocks.PNEUMATIC_STORAGE_IMPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(local.south(), ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(remote.east(), ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(remote.south(), ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var access = (PneumaticStorageAccessBlockEntity) level.getBlockEntity(local.west());
        var importer = (PneumaticStorageImporterBlockEntity) level.getBlockEntity(local.north());
        var exporter = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(local.south());
        var mono = (PneumaticStorageMonoBlockEntity) level.getBlockEntity(remote.east());
        var clutter = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(remote.south());
        var input = importer.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
        var output = exporter.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElseThrow(AssertionError::new);
        var plain = new ItemStack(Items.IRON_INGOT);
        var marked = plain.copy();
        marked.getOrCreateTag().putString("shipment", "reserved");
        mono.getFilters().setStackInSlot(0, plain.copy());
        mono.addItem(0, 3);
        clutter.getItems().setStackInSlot(0, marked.copyWithCount(4));
        exporter.getItems().setStackInSlot(0, plain.copyWithCount(7));
        for (var storage : List.of(mono, clutter)) {
            check(storage.transferFluid(HbmFluids.AIR, 1, 4000) == 0, "fill both tanks at PU1");
        }
        check(PipeAnchor.link(a, b) == PipeAnchor.LinkResult.CONNECTED, "connect nine-block span");
        helper.runAfterDelay(25, () -> {
            var network = access.getPneumaticNet();
            check(network != null && network.linkCount() == 9 && network.getAccessorCount() == 3
                            && network.getStorageCount() == 2 && network == exporter.getPneumaticNet()
                            && network == importer.getPneumaticNet() && network == mono.getRelevantNetwork()
                            && network == clutter.getRelevantNetwork(), "all five devices join the same graph");
            check(stock(access, plain) == 0 && stock(access, marked) == 0 && mono.getAmount(0) == 3
                            && clutter.getAmountAt(0) == 4, "PU1 keeps both distant stores outside terminal range");
            var pressure = new CompoundTag();
            pressure.putBoolean("pressure", true);
            for (var storage : List.of(mono, clutter)) {
                storage.receiveControl(FakePlayerFactory.getMinecraft(level), pressure);
                check(storage.transferFluid(HbmFluids.AIR, 2, 4000) == 0, "switch to PU2 through storage control");
            }
        });
        helper.runAfterDelay(35, () -> {
            check(stock(access, plain) == 3 && stock(access, marked) == 4, "PU2 exposes both remote identities");
            check(input.insertItem(0, plain.copyWithCount(28), false).isEmpty()
                            && input.insertItem(1, marked.copyWithCount(6), false).isEmpty(), "feed real importer side");
        });
        helper.runAfterDelay(48, () -> {
            check(input.getStackInSlot(0).isEmpty() && input.getStackInSlot(1).isEmpty()
                            && stock(access, plain) == 31 && stock(access, marked) == 10
                            && mono.getAmount(0) == 31 && ItemStack.matches(clutter.getSlotAt(0), marked.copyWithCount(10)),
                    "normal ticks route the two NBT identities into distinct stores");
            level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(60, () -> {
            check(ItemStack.matches(output.getStackInSlot(0), plain.copyWithCount(7)) && stock(access, plain) == 24,
                    "one pulse debits exactly seven through the anchor");
            level.removeBlock(signal, false);
            level.removeBlock(far, false);
            check(input.insertItem(0, plain.copyWithCount(5), false).isEmpty(), "stage input during outage");
        });
        helper.runAfterDelay(75, () -> {
            check(stock(access, plain) == 0 && stock(access, marked) == 0 && importer.getDelay()[0] > 0
                            && input.getStackInSlot(0).getCount() == 5, "unlinked input waits for the source retry");
            level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(87, () -> {
            check(output.getStackInSlot(0).getCount() == 7 && mono.getAmount(0) == 24 && clutter.getAmountAt(0) == 10,
                    "offline pulse cannot access either remote store");
            level.removeBlock(signal, false);
            var replacement = place(level, far, Direction.WEST);
            check(PipeAnchor.link(a, replacement) == PipeAnchor.LinkResult.CONNECTED, "reconnect without changing AIR");
        });
        helper.runAfterDelay(106, () -> {
            check(stock(access, plain) == 24 && stock(access, marked) == 10 && input.getStackInSlot(0).getCount() == 5,
                    "both caches repopulate before the hundred-tick importer retry");
        });
        helper.runAfterDelay(185, () -> {
            check(stock(access, plain) == 29 && input.getStackInSlot(0).isEmpty()
                            && mono.compair().getFill() > 0 && clutter.compair().getFill() > 0,
                    "pending input resumes automatically while both stores remain pressurized");
            level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(200, () -> {
            check(ItemStack.matches(output.extractItem(0, 64, false), plain.copyWithCount(14))
                            && output.getStackInSlot(0).isEmpty() && mono.getAmount(0) == 22 && stock(access, plain) == 22
                            && stock(access, marked) == 10 && ItemStack.matches(clutter.getSlotAt(0), marked.copyWithCount(10)),
                    "conserve all 36 ordinary and 10 marked ingots across the outage");
            mono.clearForRemoval();
            clutter.clearForRemoval();
            for (var pos : List.of(signal, local.north(), local.south(), local.west(), remote.south(), remote.east(),
                    local, remote, near, far)) level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticAnchorData")
    public static void pneumaticAnchorPublishedRecipeAndLootAreUsableInSurvival(GameTestHelper helper) {
        var level = helper.getLevel();
        var block = ModBlocks.PIPE_ANCHOR_PNEUMATIC.get();
        var id = new ResourceLocation(HbmNtm.MOD_ID, "fluid_network/pipe_anchor_pneumatic");
        var recipe = (ShapedRecipe) level.getRecipeManager().byKey(id).orElseThrow();
        var player = FakePlayerFactory.getMinecraft(level);
        var grid = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        var copper = BuiltInRegistries.ITEM.get(new ResourceLocation(HbmNtm.MOD_ID, "plate_welded_copper"));
        grid.setItem(1, new ItemStack(copper));
        grid.setItem(4, new ItemStack(copper));
        for (String rubber : List.of("ingot_rubber", "ingot_biorubber")) {
            grid.setItem(7, new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(HbmNtm.MOD_ID, rubber))));
            check(recipe.matches(grid, level)
                            && ItemStack.matches(recipe.assemble(grid, level.registryAccess()), new ItemStack(block, 2)),
                    "two welded plates plus " + rubber + " craft two anchors");
        }
        grid.setItem(4, new ItemStack(Items.COPPER_INGOT));
        check(!recipe.matches(grid, level), "copper ingot cannot replace the welded plate");
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 9));
        var anchor = place(level, pos, Direction.UP);
        var state = anchor.getBlockState();
        check(state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.requiresCorrectToolForDrops()
                        && state.is(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/allowed_logistics")))
                        && !state.is(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "cleanroom/sealed_connections"))),
                "mineable and allowed indoors without sealing the cleanroom wall");
        var drops = Block.getDrops(state, level, pos, anchor, player, new ItemStack(Items.IRON_PICKAXE));
        check(drops.size() == 1 && ItemStack.matches(drops.get(0), new ItemStack(block)), "published anchor self drop");
        check(block.asItem() instanceof BlockItem item && item.getBlock() == block, "dropped item places the same anchor");
        for (String route : List.of("falling", "actions/excavator_silk")) {
            var table = new ResourceLocation(HbmNtm.MOD_ID, "blocks/" + route + "/pipe_anchor_pneumatic");
            for (var facing : Direction.values()) {
                var oriented = state.setValue(PneumaticPipeAnchorBlock.FACING, facing);
                var result = HbmItemPoolRegistry.rollBlockActionTable(level, table, pos, oriented, player, ItemStack.EMPTY);
                check(result.size() == 1 && ItemStack.matches(result.get(0), new ItemStack(block)),
                        "published " + route + " drop for " + facing);
            }
        }
        level.removeBlock(pos, false);
        helper.succeed();
    }

    private static void updateCaches(ServerLevel level, PneumaticStorageAccessBlockEntity access,
            PneumaticStorageClutterBlockEntity storage) {
        for (int i = 0; i < 4; i++) {
            PneumaticNodespace.tick(level);
            PneumaticStorageAccessBlockEntity.serverTick(level, access.getBlockPos(), access.getBlockState(), access);
            PneumaticStorageClutterBlockEntity.serverTick(level, storage.getBlockPos(), storage.getBlockState(), storage);
        }
    }

    private static long stock(PneumaticStorageAccessBlockEntity access, ItemStack stack) {
        var slot = access.getCache().getCacheSlots().get(StackIdentity.of(stack));
        return slot == null ? 0L : slot.getStackSize();
    }

    private static PneumaticPipeAnchorBlockEntity place(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlock(pos, ModBlocks.PIPE_ANCHOR_PNEUMATIC.get().defaultBlockState()
                .setValue(PneumaticPipeAnchorBlock.FACING, facing), Block.UPDATE_ALL);
        var anchor = (PneumaticPipeAnchorBlockEntity) level.getBlockEntity(pos);
        tick(anchor);
        return anchor;
    }

    private static void tick(PneumaticPipeAnchorBlockEntity anchor) {
        PneumaticPipeAnchorBlockEntity.serverTick(anchor.getLevel(), anchor.getBlockPos(), anchor.getBlockState(), anchor);
    }

    private static boolean click(Player player, BlockPos pos) {
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction();
    }

    private static void connect(Player player, BlockPos start, BlockPos end) {
        check(click(player, start), "select wrench start");
        var tag = player.getMainHandItem().getTag();
        check(tag != null && tag.getInt("x") == start.getX() && tag.getInt("y") == start.getY()
                && tag.getInt("z") == start.getZ(), "wrench stores actual start");
        check(click(player, end), "select wrench end");
        var after = player.getMainHandItem().getTag();
        check(after == null || !after.contains("x") && !after.contains("y") && !after.contains("z"),
                "second click clears start even on failure");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
