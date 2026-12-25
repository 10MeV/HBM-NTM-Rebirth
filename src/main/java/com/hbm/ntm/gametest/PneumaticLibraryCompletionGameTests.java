package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.PneumaticAirBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity;
import com.hbm.ntm.blockentity.PneumaticTubeBlockEntity;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmFluidProvider;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticEndpoint;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticItemAccess;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNetwork;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNode;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticReceiver;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticSlotMonitor;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticSlotMonitorProvider;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

@PrefixGameTestTemplate(false)
public final class PneumaticLibraryCompletionGameTests {
    private PneumaticLibraryCompletionGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticRejectedExecutionReturnsCargoFromOutputOnlySource(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(6, 3, 6));
        var area = new net.minecraft.world.phys.AABB(pos).inflate(2);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var chest = (ChestBlockEntity) level.getBlockEntity(pos);
        for (int accepted : new int[] {0, 3}) {
            var cargo = new ItemStack(Items.DIAMOND, 16);
            cargo.getOrCreateTag().putString("return-cargo", "exact");
            chest.setItem(0, cargo.copy());
            var source = outputOnly(new InvWrapper(chest));
            int[] allowance = {accepted};
            var destination = new ItemStackHandler(1) {
                @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    if (simulate) return super.insertItem(slot, stack, true);
                    int count = Math.min(stack.getCount(), allowance[0]);
                    ItemStack offered = stack.copy();
                    offered.setCount(count);
                    int moved = count - super.insertItem(slot, offered, false).getCount();
                    allowance[0] -= moved;
                    ItemStack remaining = stack.copy();
                    remaining.shrink(moved);
                    return remaining;
                }
            };
            var network = new PneumaticNetwork();
            network.addReceiver(new PneumaticReceiver(destination, Direction.WEST, endpoint(pos.east()), null));
            boolean moved = network.send(new PneumaticItemAccess(source, pos, 64, chest), endpoint(pos),
                    PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                    entity -> ItemStack.isSameItemSameTags(entity.getItem(), cargo));
            require(moved == (accepted > 0) && destination.getStackInSlot(0).getCount() == accepted,
                    "only actual destination acceptance reports a chargeable send");
            require(chest.isEmpty() && drops.stream().mapToInt(entity -> entity.getItem().getCount()).sum() == 16 - accepted,
                    "rejected remainder returns intact at output-only source without bypassing its side restrictions");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
        }
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticPartialExecutionBudgetsOnlyActualDeliveredMass(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        var source = new ItemStackHandler(1);
        source.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        var destination = new ItemStackHandler(2) {
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot != 0 || simulate) return super.insertItem(slot, stack, simulate);
                ItemStack offer = stack.copy();
                offer.setCount(Math.min(3, offer.getCount()));
                int moved = offer.getCount() - super.insertItem(slot, offer, false).getCount();
                ItemStack remaining = stack.copy();
                remaining.shrink(moved);
                return remaining;
            }
        };
        destination.setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        destination.setStackInSlot(1, new ItemStack(Items.IRON_INGOT));
        var network = new PneumaticNetwork();
        network.addReceiver(new PneumaticReceiver(destination, Direction.WEST, endpoint(pos.east()), null));
        require(network.send(new PneumaticItemAccess(source, pos), endpoint(pos), PneumaticNetwork.SEND_FIRST,
                        PneumaticNetwork.RECEIVE_ROBIN, 32, 0), "partial execution still delivers");
        require(source.getStackInSlot(0).isEmpty() && destination.getStackInSlot(0).getCount() == 4
                        && destination.getStackInSlot(1).getCount() == 62 && network.getLastTransfer() == 64,
                "only actual delivered mass spends the 64-item budget and normal ownerless rollback remains supported");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticLibraryCompletion")
    public static void pneumaticTopsUpMatchingStacksBeforeEmptyAndHonorsMixedMass(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var cargo = new ItemStack(Items.IRON_INGOT, 5);
        cargo.getOrCreateTag().putInt("batch", 42);
        var source = new ItemStackHandler(4);
        source.setStackInSlot(0, cargo.copy());
        source.setStackInSlot(1, new ItemStack(Items.IRON_PICKAXE));
        source.setStackInSlot(2, new ItemStack(Items.ENDER_PEARL, 16));
        source.setStackInSlot(3, new ItemStack(Items.GOLD_INGOT, 12));
        var destination = new ItemStackHandler(6);
        destination.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 40));
        destination.setStackInSlot(3, cargo.copyWithCount(61));
        var network = new PneumaticNetwork();
        network.addReceiver(new PneumaticReceiver(destination, Direction.WEST, endpoint(pos.east()), null));
        require(network.send(new PneumaticItemAccess(source, pos), endpoint(pos), PneumaticNetwork.SEND_FIRST,
                        PneumaticNetwork.RECEIVE_ROBIN, 32, 0), "real mixed-stack transfer");
        require(ItemStack.matches(destination.getStackInSlot(0), cargo.copyWithCount(2))
                        && ItemStack.matches(destination.getStackInSlot(3), cargo.copyWithCount(64))
                        && destination.getStackInSlot(1).getCount() == 40,
                "a later partial stack with matching NBT takes priority over an earlier empty slot");
        require(source.getStackInSlot(0).isEmpty() && source.getStackInSlot(1).is(Items.IRON_PICKAXE)
                        && source.getStackInSlot(2).getCount() == 2 && source.getStackInSlot(3).getCount() == 9
                        && network.getLastTransfer() == 22,
                "5 ingots + 14 pearls at four mass + 3 ingots exhaust exactly 64 mass, skipping the heavy tool");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticChangedExtractionAndRemovedDestinationReturnExactCargo(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        var targetPos = pos.east(3);
        var area = new net.minecraft.world.phys.AABB(pos).inflate(2);
        for (boolean changeType : new boolean[] {true, false}) {
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(targetPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            var chest = (ChestBlockEntity) level.getBlockEntity(pos);
            var target = (ChestBlockEntity) level.getBlockEntity(targetPos);
            chest.setItem(0, new ItemStack(Items.DIAMOND, 9));
            var raw = new InvWrapper(chest) {
                @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                    if (!simulate) {
                        if (changeType) chest.setItem(slot, new ItemStack(Items.GOLD_INGOT, 9));
                        else level.removeBlock(targetPos, false);
                    }
                    return super.extractItem(slot, amount, simulate);
                }
            };
            var receiver = PneumaticUtil.itemAccess(level, targetPos, Direction.WEST).orElseThrow();
            var network = new PneumaticNetwork();
            network.addReceiver(new PneumaticReceiver(receiver.handler(), Direction.WEST, endpoint(targetPos), receiver));
            require(!network.send(new PneumaticItemAccess(outputOnly(raw), pos, 64, chest), endpoint(pos),
                            PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                    "changed real item or a destination removed during extraction is never credited as delivered");
            var expected = changeType ? Items.GOLD_INGOT : Items.DIAMOND;
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                    entity -> entity.getItem().is(expected));
            require(target.isEmpty() && chest.isEmpty()
                            && drops.stream().mapToInt(entity -> entity.getItem().getCount()).sum() == 9,
                    "the exact real extraction returns to source and no stale target object receives cargo");
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos, false);
            level.removeBlock(targetPos, false);
        }
        helper.succeed();
    }

    private static IItemHandler outputOnly(IItemHandler delegate) {
        return new IItemHandler() {
            @Override public int getSlots() { return delegate.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return delegate.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return delegate.extractItem(slot, amount, simulate);
            }
            @Override public int getSlotLimit(int slot) { return delegate.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        };
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticHostReload")
    public static void pneumaticHostsKeepOnlyTopologyWhenForgeReleasesTheOldBlockEntity(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        for (var block : List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get(),
                ModBlocks.PNEUMATIC_STORAGE_MONO.get(), ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var old = (PneumaticAirBlockEntity) level.getBlockEntity(pos);
            try {
                if (old instanceof PneumaticTubeBlockEntity tube) {
                    level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                    tube.cycleInsertionDirection();
                } else if (old instanceof PneumaticStorageMonoBlockEntity mono) {
                    mono.getFilters().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
                    mono.addItem(0, 37);
                } else if (old instanceof PneumaticStorageClutterBlockEntity clutter) {
                    clutter.getItems().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 37));
                }
                old.compair().setFill(4000);
                tickHost(old);
                PneumaticNodespace.tick(level);
                HbmFluidNodespace.tick(level);
                tickHost(old);
                var retained = PneumaticNodespace.getNode(level, pos);
                var air = HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR);
                var net = old.getPneumaticNet();
                var cache = new PneumaticStackCache(pos.north());
                net.addStackCache(cache);
                var iron = new ItemStack(Items.IRON_INGOT);
                var key = PneumaticStackCache.StackIdentity.of(iron);
                if (old instanceof PneumaticStorageBlockEntity) {
                    require(cache.getCacheSlots().get(key).getStackSize() == 37, "stock visible before release");
                }
                require(air != null && air.getFluidNet().isSubscribed(old), "original AIR receiver registered");
                air.getFluidNet().removeReceiver(old);
                tickHost(old);
                require(air.getFluidNet().isSubscribed(old), "lost subscription restored on next tick");
                var state = old.getBlockState();
                var data = old.saveWithoutMetadata();
                // Exercise a retained Forge reference in the unload -> setRemoved gap.
                // Forge has no pressure channel. Make a zero-pressure test port only after
                // saving the native pressurized state used to test the replacement.
                old.compair().withPressure(0);
                old.compair().setFill(3000);
                var forge = old.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
                var offer = HbmFluidForgeMappings.toForge(HbmFluids.AIR, 37);
                require(forge.fill(offer, FluidAction.SIMULATE) == 37, "live 0 PU AIR handler accepts a standard Forge stack on " + block);
                old.onChunkUnloaded();
                require(forge.fill(offer, FluidAction.SIMULATE) == 0 && forge.fill(offer, FluidAction.EXECUTE) == 0
                                && forge.drain(37, FluidAction.EXECUTE).isEmpty() && old.compair().getFill() == 3000,
                        "retained Forge AIR handler cannot affect a host after unload and before removal");
                level.removeBlockEntity(pos);
                require(old.isRemoved() && air.isExpired() && PneumaticNodespace.getNode(level, pos) == retained
                                && !retained.isExpired() && !cache.hasExpired(),
                        "Forge host release only retires AIR, not the pneumatic graph or its cache");
                if (old instanceof PneumaticStorageBlockEntity storage) {
                    require(!storage.isAvailable() && net.getStorageCount() == 0 && cache.consumeItemsAndReturnQuantity(iron, 1) == 0,
                            "old storage instance is detached before its replacement loads");
                }
                var fresh = (PneumaticAirBlockEntity) old.getType().create(pos, state);
                fresh.load(data);
                level.setBlockEntity(fresh);
                fresh.onLoad();
                HbmFluidNodespace.tick(level);
                tickHost(fresh);
                require(fresh.getPneumaticNet() == net && PneumaticNodespace.getNode(level, pos) == retained
                                && fresh.getFluidNet(HbmFluids.AIR).isSubscribed(fresh),
                        "a fresh physical host reuses the original pneumatic node with a new AIR port");
                if (fresh instanceof PneumaticStorageBlockEntity) {
                    require(net.getStorageCount() == 1 && cache.getCacheSlots().get(key).getStackSize() == 37,
                            "freshly restored provider contributes stock once");
                }
            } finally {
                if (level.getBlockEntity(pos) instanceof PneumaticStorageClutterBlockEntity clutter) clutter.clearForRemoval();
                level.removeBlock(pos, false);
                level.removeBlock(pos.east(), false);
            }
            require(PneumaticNodespace.getNode(level, pos) == null, "breaking the replacement retires the node");
        }
        helper.succeed();
    }

    private static void tickHost(PneumaticAirBlockEntity host) {
        var level = host.getLevel();
        var pos = host.getBlockPos();
        var state = host.getBlockState();
        if (host instanceof PneumaticStorageMonoBlockEntity mono)
            PneumaticStorageMonoBlockEntity.serverTick(level, pos, state, mono);
        else if (host instanceof PneumaticStorageClutterBlockEntity clutter)
            PneumaticStorageClutterBlockEntity.serverTick(level, pos, state, clutter);
        else PneumaticTubeBlockEntity.serverTick(level, pos, state, (PneumaticTubeBlockEntity) host);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticTubeReusesRetainedNodeAndKeepsNetworkWhenConfiguringEndpoints(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 3, 8));
        for (var block : List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get())) {
            // A retained node models the source's chunk-reload lookup path.
            var retained = PneumaticNodespace.createNode(level, new PneumaticNode(pos, PneumaticUtil.allConnections()));
            PneumaticNodespace.tick(level);
            var network = retained.getPneumaticNet();
            var cache = new PneumaticStackCache(pos.north());
            network.addStackCache(cache);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(pos);
            tube.refreshPneumaticNode();
            require(PneumaticNodespace.getNode(level, pos) == retained && tube.getPneumaticNet() == network,
                    "new tube host reuses the retained source node instead of overwriting its mapping");
            level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.west(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            tube.cycleInsertionDirection();
            tube.cycleEjectionDirection();
            require(tube.isCompressor() && tube.isEndpoint(), "both source-backed inventory endpoints are configured");
            require(PneumaticNodespace.getNode(level, pos) == retained && tube.getPneumaticNet() == network
                            && !cache.hasExpired() && network.getAccessorCount() == 1,
                    "endpoint screwdriver changes retain the six-way node, network and adjacent cache");
            tube.onChunkUnloaded();
            tube.onLoad();
            require(PneumaticNodespace.getNode(level, pos) == retained && !cache.hasExpired(),
                    "pneumatic topology survives the tube's separate AIR port unload/reload lifecycle");
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos.west(), false);
            level.removeBlock(pos, false);
            require(cache.hasExpired(), "actual tube removal still destroys its network and dissolves cache");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticStorageJoinsExistingCachesAndRejoinsAfterDestroy(GameTestHelper helper) {
        PneumaticNetwork[] network = {new PneumaticNetwork()};
        int[] notifications = {0};
        PneumaticSlotMonitor[] monitors = new PneumaticSlotMonitor[1];
        var storage = new PneumaticSlotMonitorProvider() {
            @Override public PneumaticSlotMonitor[] getMonitors() { return monitors; }
            @Override public ItemStack getSlotAt(int index) { return new ItemStack(Items.IRON_INGOT, 7); }
            @Override public long getAmountAt(int index) { return 7L; }
            @Override public boolean isAvailableToCache(PneumaticStackCache cache) { return true; }
            @Override public PneumaticNetwork getRelevantNetwork() { return network[0]; }
            @Override public void onNewCacheHasJoined(PneumaticStackCache cache, PneumaticNetwork current) {
                notifications[0]++;
                PneumaticSlotMonitorProvider.super.onNewCacheHasJoined(cache, current);
            }
        };
        monitors[0] = new PneumaticSlotMonitor(0, storage);
        monitors[0].checkUpdate();
        var identity = PneumaticStackCache.StackIdentity.of(new ItemStack(Items.IRON_INGOT));
        var first = new PneumaticStackCache(helper.absolutePos(new BlockPos(2, 2, 2)));
        network[0].addStackCache(first);
        network[0].addStorage(storage);
        require(first.getCacheSlots().get(identity).getStackSize() == 7L && notifications[0] == 1,
                "late storage immediately publishes its unchanged live monitor into existing cache");
        network[0].addStorage(storage);
        require(notifications[0] == 1 && first.getCacheSlots().get(identity).getStackSize() == 7L,
                "per-tick duplicate storage registration sends no extra callback and double counts nothing");
        var second = new PneumaticStackCache(helper.absolutePos(new BlockPos(3, 2, 2)));
        network[0].addStackCache(second);
        require(second.getCacheSlots().get(identity).getStackSize() == 7L && notifications[0] == 2,
                "cache joining existing storage uses the matching callback direction");
        network[0].destroy();
        require(first.hasExpired() && second.hasExpired(), "destroy dissolves both old cache views");
        network[0] = new PneumaticNetwork();
        var replacement = new PneumaticStackCache(helper.absolutePos(new BlockPos(4, 2, 2)));
        network[0].addStackCache(replacement);
        network[0].addStorage(storage);
        require(replacement.getCacheSlots().get(identity).getStackSize() == 7L && notifications[0] == 3,
                "new network reconnects unchanged available storage without an artificial AIR/type edge");
        network[0].destroy();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticSendSkipsItsOwnInventoryAcrossCapabilityWrappers(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var chest = (ChestBlockEntity) level.getBlockEntity(pos);
        chest.setItem(1, new ItemStack(Items.DIAMOND, 8));
        var source = PneumaticUtil.itemAccess(level, pos, Direction.NORTH).orElseThrow();
        var otherFace = new InvWrapper(chest);
        var receiverAccess = new PneumaticItemAccess(otherFace, pos, PneumaticNetwork.ITEMS_PER_TRANSFER, chest);
        var network = new PneumaticNetwork();
        var sender = endpoint(pos.west());
        network.addReceiver(new PneumaticReceiver(otherFace, Direction.SOUTH, endpoint(pos.south()), receiverAccess));
        require(!network.send(source, sender, PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "source inventory is skipped even when destination has another capability wrapper");
        require(chest.getItem(0).isEmpty() && chest.getItem(1).getCount() == 8,
                "self candidate never rearranges source slots or reports a chargeable transfer");
        var destination = new ItemStackHandler(1);
        network.addReceiver(new PneumaticReceiver(destination, Direction.WEST, endpoint(pos.east(3)),
                new PneumaticItemAccess(destination, pos.east(3))));
        require(network.send(source, sender, PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "self candidate consumes one attempt and the next actual receiver is still tried");
        require(chest.isEmpty() && destination.getStackInSlot(0).getCount() == 8,
                "the successful transfer conserves all eight items");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticReceiverFilterCarrierIsOptionalForValidInventories(GameTestHelper helper) {
        var origin = helper.absolutePos(new BlockPos(5, 3, 5));
        var network = new PneumaticNetwork();
        var source = new ItemStackHandler(2);
        source.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 11));
        source.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 7));
        var sender = new PneumaticEndpoint() {
            @Override public boolean matchesFilter(ItemStack stack) { return stack.is(Items.GOLD_INGOT); }
            @Override public boolean isWhitelist() { return true; }
            @Override public BlockPos getPneumaticPos() { return origin; }
        };
        var destination = new ItemStackHandler(2);
        var access = new PneumaticItemAccess(source, origin);
        network.addReceiver(new PneumaticReceiver(destination, Direction.EAST, null,
                new PneumaticItemAccess(destination, origin.east(11))));
        require(!network.send(access, sender, PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 10, 0)
                        && network.getReceiverCount() == 1 && destination.getStackInSlot(0).isEmpty(),
                "positioned inventory without a filter carrier retains its lease but still obeys range");
        network.addReceiver(new PneumaticReceiver(destination, Direction.WEST, null, null));
        require(network.getReceiverCount() == 1
                        && network.send(access, sender, PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 10, 0),
                "non-tile inventory can accept cargo without a receiver tube");
        require(source.getStackInSlot(0).getCount() == 11 && source.getStackInSlot(1).isEmpty()
                        && destination.getStackInSlot(0).is(Items.GOLD_INGOT) && destination.getStackInSlot(0).getCount() == 7
                        && destination.getStackInSlot(1).isEmpty(),
                "optional destination filter does not bypass the sender whitelist");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticNetworkKeepsFiveCandidateAttemptBudget(GameTestHelper helper) {
        var network = new PneumaticNetwork();
        var source = new ItemStackHandler(1);
        source.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 8));
        var origin = helper.absolutePos(new BlockPos(1, 2, 1));
        ItemStackHandler sixth = null;
        for (int index = 1; index <= 6; index++) {
            var target = new ItemStackHandler(1);
            if (index < 6) target.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 64));
            else sixth = target;
            var pos = origin.east(index);
            network.addReceiver(new PneumaticReceiver(target, Direction.EAST, endpoint(pos),
                    new PneumaticItemAccess(target, pos)));
        }
        require(!network.send(new PneumaticItemAccess(source, origin), endpoint(origin),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "one send may test only the five nearest candidates");
        require(source.getStackInSlot(0).getCount() == 8 && sixth.getStackInSlot(0).isEmpty(),
                "sixth candidate is not reached early");
        require(network.send(new PneumaticItemAccess(source, origin), endpoint(origin),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 1),
                "next round-robin start reaches the sixth receiver within five attempts");
        require(source.getStackInSlot(0).isEmpty() && sixth.getStackInSlot(0).getCount() == 8,
                "successful next attempt preserves exact quantity");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticReceiversTrackInventoryOwnerAcrossFacesAndRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var chest = (ChestBlockEntity) level.getBlockEntity(pos);
        var north = PneumaticUtil.itemAccess(level, pos, Direction.NORTH).orElseThrow();
        var south = PneumaticUtil.itemAccess(level, pos, Direction.SOUTH).orElseThrow();
        var network = new PneumaticNetwork();
        var first = endpoint(pos.north());
        var latest = endpoint(pos.south());
        network.addReceiver(new PneumaticReceiver(north.handler(), Direction.SOUTH, first, north));
        network.addReceiver(new PneumaticReceiver(south.handler(), Direction.NORTH, latest, south));
        require(network.getReceiverCount() == 1 && network.receivers.keySet().iterator().next().endpoint() == latest,
                "same actual inventory replaces receiver face/filter carrier instead of creating two targets");
        level.removeBlock(pos, false);
        var source = new ItemStackHandler(1);
        source.setStackInSlot(0, new ItemStack(Items.DIAMOND, 3));
        require(!network.send(new PneumaticItemAccess(source, pos.west()), endpoint(pos.west()),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "removed actual inventory is reaped before using its cached capability");
        require(chest.isEmpty() && source.getStackInSlot(0).getCount() == 3 && network.getReceiverCount() == 0,
                "removed chest object never receives items and source is unchanged");
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var replacement = PneumaticUtil.itemAccess(level, pos, Direction.NORTH).orElseThrow();
        network.addReceiver(new PneumaticReceiver(replacement.handler(), Direction.SOUTH, first, replacement));
        require(network.send(new PneumaticItemAccess(source, pos.west()), endpoint(pos.west()),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "replacement inventory obtains its own valid lease and accepts the transfer");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion", timeoutTicks = 160)
    public static void pneumaticAirTilePortRunsOutsideSendGateAndRetiresOnUnload(GameTestHelper helper) {
        var level = helper.getLevel();
        boolean[] ran = {false};
        helper.onEachTick(() -> {
            if (ran[0] || level.getGameTime() % 10L == 0L) return;
            ran[0] = true;
            int index = 0;
            for (var raw : List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get())) {
                var pos = helper.absolutePos(new BlockPos(8 + index++ * 12, 3, 8));
                level.setBlock(pos, raw.defaultBlockState(), Block.UPDATE_ALL);
                var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(pos);
                level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                CompoundTag state = tube.saveWithoutMetadata();
                state.putByte("insertionDir", (byte) Direction.EAST.ordinal());
                state.putByte("ejectionDir", (byte) -1);
                tube.load(state);
                var airPos = pos.north();
                level.setBlock(airPos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
                var air = (FluidPipeBlockEntity) level.getBlockEntity(airPos);
                air.setFluidType(HbmFluids.AIR);
                FluidPipeBlockEntity.serverTick(level, airPos, air.getBlockState(), air);
                HbmFluidNodespace.tick(level);
                level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                tube.setRedstone(false);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                HbmFluidNodespace.tick(level);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                var node = HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR);
                require(node != null && node.getConnections().size() == 6,
                        "latest TilePortShapes.around declares a six-way AIR node at either compressor variant");
                require(node.getFluidNet() == air.getFluidNet()
                                && HbmFluidNodespace.getNetworkReceiverCount(level, airPos, HbmFluids.AIR) == 1,
                        "AIR TilePort registers outside the redstone send gate and outside ten-tick boundaries");
                long[] available = {100L};
                var provider = new HbmFluidProvider() {
                    @Override public List<com.hbm.ntm.fluid.HbmFluidTank> getAllTanks() { return List.of(); }
                    @Override public int[] getProvidingPressureRange(com.hbm.ntm.fluid.FluidType type) {
                        return new int[] {1, 1};
                    }
                    @Override public long getFluidAvailable(com.hbm.ntm.fluid.FluidType type, int pressure) {
                        return type == HbmFluids.AIR && pressure == 1 ? available[0] : 0L;
                    }
                    @Override public void useUpFluid(com.hbm.ntm.fluid.FluidType type, int pressure, long amount) {
                        available[0] -= amount;
                    }
                };
                node.getFluidNet().addProvider(provider);
                node.getFluidNet().update();
                require(tube.compair().getFill() == 100L && available[0] == 0L,
                        "real AIR network transfer fills the paused compressor at the source receiver speed");
                tube.setRedstone(true);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                require(HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR) == node,
                        "redstone control does not rebuild the continuously connected AIR port");
                tube.onChunkUnloaded();
                require(node.isExpired() && HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR) == null,
                        "loaded-base unload disables and removes the AIR TilePort node");
                tube.onLoad();
                HbmFluidNodespace.tick(level);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                require(HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR) != null
                                && HbmFluidNodespace.getNetworkReceiverCount(level, airPos, HbmFluids.AIR) == 1,
                        "reload recreates the AIR node and its receiver without redstone or ten-tick prerequisites");
                CompoundTag disabled = tube.saveWithoutMetadata();
                disabled.putByte("insertionDir", (byte) -1);
                tube.load(disabled);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                require(HbmFluidNodespace.getNode(level, pos, HbmFluids.AIR) == null,
                        "disabling compressor destroys its AIR TilePort while retaining the pneumatic tube");
                level.removeBlock(pos.above(), false);
                level.removeBlock(airPos, false);
                level.removeBlock(pos.east(), false);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticTubeSelectionBoundsDoNotFillArmCollisionCorners(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        level.setBlock(pos, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.north(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.east(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        var state = level.getBlockState(pos);
        Vec3 corner = new Vec3(.9D, .5D, .1D);
        var outline = state.getShape(level, pos);
        var collision = state.getCollisionShape(level, pos);
        require(outline.toAabbs().stream().anyMatch(box -> box.contains(corner)),
                "legacy selected bounding AABB includes the space between north/east arms");
        require(collision.toAabbs().stream().noneMatch(box -> box.contains(corner)),
                "legacy per-arm collision leaves the corner free");
        level.removeBlock(pos.north(), false);
        level.removeBlock(pos.east(), false);
        level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(pos);
        CompoundTag settings = tube.saveWithoutMetadata();
        settings.putByte("insertionDir", (byte) Direction.EAST.ordinal());
        settings.putByte("ejectionDir", (byte) -1);
        tube.load(settings);
        Vec3 port = new Vec3(.9D, .5D, .5D);
        require(state.getShape(level, pos).toAabbs().stream().anyMatch(box -> box.contains(port)),
                "selected bounds include the configured item inventory port");
        require(state.getCollisionShape(level, pos).toAabbs().stream().noneMatch(box -> box.contains(port)),
                "legacy addCollisionBoxesToList did not add an arm solely for an item inventory endpoint");
        helper.succeed();
    }

    private static PneumaticEndpoint endpoint(BlockPos pos) {
        return new PneumaticEndpoint() {
            @Override public boolean matchesFilter(ItemStack stack) { return false; }
            @Override public boolean isWhitelist() { return false; }
            @Override public BlockPos getPneumaticPos() { return pos; }
        };
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
