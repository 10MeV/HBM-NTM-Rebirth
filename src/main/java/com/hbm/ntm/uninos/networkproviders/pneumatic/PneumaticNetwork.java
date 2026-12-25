package com.hbm.ntm.uninos.networkproviders.pneumatic;

import com.hbm.ntm.uninos.HbmNodeNet;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class PneumaticNetwork extends HbmNodeNet<Object, Object, PneumaticNode> {
    public static final byte SEND_FIRST = 0;
    public static final byte SEND_LAST = 1;
    public static final byte SEND_RANDOM = 2;
    public static final byte RECEIVE_ROBIN = 0;
    public static final byte RECEIVE_RANDOM = 1;

    public static final int TIMEOUT_MS = 1_000;
    public static final int ITEMS_PER_TRANSFER = 64;

    /** Legacy-public instance random; legacy send itself did not consume it. */
    public Random rand = new Random();
    /** Current shuffle source, intentionally retained independently from legacy {@link #rand}. */
    private final Random random = new Random();
    /** Live legacy receiver timestamp map. */
    public Map<PneumaticReceiver, Long> receivers = new LinkedHashMap<>();
    /** Live legacy stack-cache collection. */
    public LinkedHashSet<PneumaticStackCache> accessors = new LinkedHashSet<>();
    /** Live legacy storage-provider collection. */
    public LinkedHashSet<PneumaticSlotMonitorProvider> storages = new LinkedHashSet<>();

    private int lastTransfer;

    public void addReceiver(PneumaticReceiver receiver) {
        if (receiver != null) {
            // The legacy HashMap was keyed by IInventory, so an endpoint that
            // registered the same destination later replaced its direction,
            // lease and filter carrier instead of creating a second target.
            receivers.keySet().removeIf(existing -> receiver.access().isSameInventory(existing.access()));
            receivers.put(receiver, System.currentTimeMillis());
        }
    }

    public void removeReceiver(PneumaticReceiver receiver) {
        receivers.remove(receiver);
    }

    public void addStackCache(PneumaticStackCache accessor) {
        if (accessor != null && accessors.add(accessor)) {
            for (PneumaticSlotMonitorProvider storage : storages) {
                storage.onNewCacheHasJoined(accessor, this);
            }
        }
    }

    public void removeStackCache(PneumaticStackCache accessor) {
        if (accessor != null) {
            accessors.remove(accessor);
        }
    }

    public void addStorage(PneumaticSlotMonitorProvider storage) {
        if (storage != null && storages.add(storage)) {
            for (PneumaticStackCache accessor : accessors) {
                storage.onNewCacheHasJoined(accessor, this);
            }
        }
    }

    public void removeStorage(PneumaticSlotMonitorProvider storage) {
        storages.remove(storage);
    }

    public int getReceiverCount() {
        pruneStale(System.currentTimeMillis());
        return receivers.size();
    }

    public int getAccessorCount() {
        accessors.removeIf(PneumaticStackCache::hasExpired);
        return accessors.size();
    }

    public int getStorageCount() {
        return storages.size();
    }

    public int getLastTransfer() {
        return lastTransfer;
    }

    public DebugSnapshot createDebugSnapshot() {
        pruneStale(System.currentTimeMillis());
        accessors.removeIf(PneumaticStackCache::hasExpired);
        return new DebugSnapshot(isValid(), linkCount(), receivers.size(), accessors.size(), storages.size(), lastTransfer, TIMEOUT_MS);
    }

    public LinkedHashSet<PneumaticStackCache> getAccessors() {
        return new LinkedHashSet<>(accessors);
    }

    @Override
    public void destroy() {
        super.destroy();
        receivers.clear();
        for (PneumaticStackCache accessor : accessors) {
            accessor.dissolveCache();
        }
        accessors.clear();
        storages.clear();
        lastTransfer = 0;
    }

    public void resetTrackers() {
        lastTransfer = 0;
    }

    public long update() {
        pruneStale(System.currentTimeMillis());
        accessors.removeIf(PneumaticStackCache::hasExpired);
        return 0L;
    }

    public boolean send(PneumaticItemAccess source, PneumaticEndpoint sender, int sendOrder, int receiveOrder, int maxRange, int nextReceiver) {
        if (source == null || source.handler() == null || !source.isLive() || sender == null) {
            return false;
        }

        pruneStale(System.currentTimeMillis());
        if (receivers.isEmpty()) {
            return false;
        }

        int[] sourceSlots = slotOrder(source.handler(), sendOrder, random);
        if (!hasSendableItem(source.handler(), sourceSlots, sender)) {
            return false;
        }

        List<Map.Entry<PneumaticReceiver, Long>> receiverList = new ArrayList<>(receivers.entrySet());
        if (receiveOrder == RECEIVE_ROBIN) {
            receiverList.sort(new ReceiverComparator(sender.getPneumaticPos()));
        } else if (receiveOrder == RECEIVE_RANDOM) {
            Collections.shuffle(receiverList, random);
        }

        int attempts = 0;
        int maxAttempts = Math.min(receiverList.size(), 5);
        while (attempts < maxAttempts && !receiverList.isEmpty()) {
            int index = receiveOrder == RECEIVE_ROBIN ? Math.floorMod(nextReceiver + attempts, receiverList.size()) : attempts;
            PneumaticReceiver receiver = receiverList.get(index).getKey();
            // Legacy compares the actual IInventory, not the sided access
            // wrapper. A compressor may also be registered as a destination
            // through a different face of its source inventory.
            if (source.isSameInventory(receiver.access())) {
                attempts++;
                continue;
            }
            if (!isValidReceiver(receiver)) {
                receivers.remove(receiver);
                attempts++;
                continue;
            }
            if (!inRange(source.pos(), receiver.access().pos(), maxRange)) {
                attempts++;
                continue;
            }

            int moved = moveItems(source, receiver, sender, sourceSlots);
            if (moved > 0) {
                lastTransfer = moved;
                return true;
            }
            if (!source.isLive()) return false;
            attempts++;
        }
        return false;
    }

    private int moveItems(PneumaticItemAccess sourceAccess, PneumaticReceiver receiver, PneumaticEndpoint sender, int[] sourceSlots) {
        IItemHandler source = sourceAccess.handler();
        int transferMassLeft = ITEMS_PER_TRANSFER;
        int movedItems = 0;
        // TileEntityMachineAutocrafter was the sole legacy special case and
        // was identified from the destination IInventory.  The capability
        // adapter preserves that target-owned limit in receiver.access().
        int itemHardCap = receiver.access().itemHardCap();

        for (int sourceSlot : sourceSlots) {
            ItemStack sourceStack = source.extractItem(sourceSlot, Integer.MAX_VALUE, true);
            if (sourceStack.isEmpty() || !passesFilter(sender, sourceStack)) {
                continue;
            }
            if (receiver.endpoint() != null && receiver.endpoint() != sender && !passesFilter(receiver.endpoint(), sourceStack)) {
                continue;
            }

            int proportionalValue = Math.max(1, Math.min(64, 64 / Math.max(1, sourceStack.getMaxStackSize())));
            int budget = transferMassLeft / proportionalValue;
            if (budget == 0) continue;
            int delivered = moveFromSlot(sourceAccess, sourceSlot, receiver, sender, sourceStack, budget, itemHardCap);
            transferMassLeft -= delivered * proportionalValue;
            movedItems += delivered;
            if (transferMassLeft <= 0 || !sourceAccess.isLive() || !isValidReceiver(receiver)) break;
        }
        return movedItems;
    }

    private static int moveFromSlot(PneumaticItemAccess source, int sourceSlot, PneumaticReceiver receiver,
            PneumaticEndpoint sender, ItemStack simulated, int budget, int itemHardCap) {
        IItemHandler destination = receiver.handler();
        // Forge permits a simulated extraction to share the original stack.
        // Keep an independent identity across every real extraction and return.
        ItemStack template = simulated.copy();
        int available = simulated.getCount();
        int moved = 0;
        // The source fills compatible partial stacks before visiting empty slots.
        for (int pass = 0; pass < 2; pass++) {
            for (int slot = 0; slot < destination.getSlots(); slot++) {
                ItemStack target = destination.getStackInSlot(slot);
                boolean fillingEmpty = pass == 1;
                if (target.isEmpty() != fillingEmpty) continue;
                if (!fillingEmpty && !ItemStack.isSameItemSameTags(template, target)) continue;
                int offer = Math.min(Math.min(available, budget - moved), itemHardCap);
                int accepted = simulateAccepted(destination, slot, template, offer);
                if (accepted <= 0) continue;
                moved += moveExact(source, sourceSlot, receiver, sender, slot, template, accepted);
                if (moved >= budget || !source.isLive() || !isValidReceiver(receiver)) return moved;
                ItemStack next = source.handler().extractItem(sourceSlot, Integer.MAX_VALUE, true);
                if (next.isEmpty() || !ItemStack.isSameItemSameTags(next, template)) return moved;
                available = next.getCount();
            }
        }
        return moved;
    }

    private static int simulateAccepted(IItemHandler destination, int destSlot, ItemStack template, int amount) {
        if (amount <= 0) {
            return 0;
        }
        ItemStack offer = template.copyWithCount(amount);
        ItemStack remaining = destination.insertItem(destSlot, offer, true);
        return amount - remaining.getCount();
    }

    private static int moveExact(PneumaticItemAccess source, int sourceSlot, PneumaticReceiver receiver,
            PneumaticEndpoint sender, int destSlot, ItemStack template, int amount) {
        if (!source.isLive() || !isValidReceiver(receiver)) {
            return 0;
        }
        ItemStack extracted = source.handler().extractItem(sourceSlot, amount, false);
        if (extracted.isEmpty()) {
            return 0;
        }
        // Simulation cannot reserve either capability. A source may change
        // type or the destination may be removed during the real extraction.
        if (!ItemStack.isSameItemSameTags(extracted, template) || !isValidReceiver(receiver)) {
            returnToSource(source, sourceSlot, sender, extracted);
            return 0;
        }
        if (extracted.getCount() > amount) {
            ItemStack excess = extracted.split(extracted.getCount() - amount);
            returnToSource(source, sourceSlot, sender, excess);
        }
        int offered = extracted.getCount();
        ItemStack remaining = receiver.handler().insertItem(destSlot, extracted, false);
        int moved = offered - remaining.getCount();
        returnToSource(source, sourceSlot, sender, remaining);
        return moved;
    }

    private static void returnToSource(PneumaticItemAccess source, int slot, PneumaticEndpoint sender, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remaining = source.isLive() ? source.handler().insertItem(slot, stack, false) : stack;
        if (remaining.isEmpty()) {
            return;
        }
        BlockEntity location = source.owner() != null ? source.owner()
                : sender instanceof BlockEntity blockEntity ? blockEntity : null;
        if (location != null && location.getLevel() != null && !location.getLevel().isClientSide) {
            BlockPos pos = source.pos() != null ? source.pos() : location.getBlockPos();
            // Return already extracted cargo through the existing item-drop
            // path. Never bypass an output-only capability with a raw setter.
            HbmItemStackUtil.dropStack(location.getLevel(), pos, remaining);
            return;
        }
        throw new IllegalStateException("Pneumatic source without a world owner rejected its transfer remainder: " + remaining);
    }

    private static boolean hasSendableItem(IItemHandler source, int[] sourceSlots, PneumaticEndpoint sender) {
        for (int slot : sourceSlots) {
            ItemStack stack = source.extractItem(slot, Integer.MAX_VALUE, true);
            if (!stack.isEmpty() && passesFilter(sender, stack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean passesFilter(PneumaticEndpoint endpoint, ItemStack stack) {
        boolean match = endpoint.matchesFilter(stack);
        return endpoint.isWhitelist() == match;
    }

    private void pruneStale(long timestamp) {
        Iterator<Map.Entry<PneumaticReceiver, Long>> iterator = receivers.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<PneumaticReceiver, Long> entry = iterator.next();
            if (timestamp - entry.getValue() > TIMEOUT_MS || !isValidReceiver(entry.getKey())) {
                iterator.remove();
            }
        }
    }

    private static boolean isValidReceiver(PneumaticReceiver receiver) {
        // NodeNet.isBadLink applies to the inventory. The optional tube only supplies a filter.
        return receiver != null && receiver.handler() != null && receiver.access().isLive();
    }

    private static boolean inRange(@Nullable BlockPos source, @Nullable BlockPos destination, int maxRange) {
        if (source == null || destination == null) {
            return true;
        }
        return source.distSqr(destination) <= (double) maxRange * (double) maxRange;
    }

    private static int[] slotOrder(IItemHandler handler, int order, Random random) {
        int[] slots = new int[handler.getSlots()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i;
        }
        if (order == SEND_LAST) {
            reverse(slots);
        } else if (order == SEND_RANDOM) {
            shuffle(slots, random);
        }
        return slots;
    }

    private static void reverse(int[] values) {
        for (int i = 0; i < values.length / 2; i++) {
            int other = values.length - i - 1;
            int temp = values[i];
            values[i] = values[other];
            values[other] = temp;
        }
    }

    private static void shuffle(int[] values, Random random) {
        for (int i = values.length - 1; i > 0; i--) {
            int index = random.nextInt(i + 1);
            int temp = values[index];
            values[index] = values[i];
            values[i] = temp;
        }
    }

    private static final class ReceiverComparator implements Comparator<Map.Entry<PneumaticReceiver, Long>> {
        private final BlockPos origin;

        private ReceiverComparator(BlockPos origin) {
            this.origin = origin;
        }

        @Override
        public int compare(Map.Entry<PneumaticReceiver, Long> first, Map.Entry<PneumaticReceiver, Long> second) {
            BlockPos firstPos = first.getKey().access().pos();
            BlockPos secondPos = second.getKey().access().pos();
            // Legacy ReceiverComparator gives positioned TileEntity targets
            // precedence over non-TileEntity inventories.
            if (firstPos == null && secondPos != null) {
                return 1;
            }
            if (firstPos != null && secondPos == null) {
                return -1;
            }
            if (firstPos == null) {
                return 0;
            }
            double firstDistance = firstPos.distSqr(origin);
            double secondDistance = secondPos.distSqr(origin);
            if (firstDistance == secondDistance) {
                return PneumaticUtil.identifier(firstPos) - PneumaticUtil.identifier(secondPos);
            }
            return Double.compare(firstDistance, secondDistance);
        }
    }

    public record DebugSnapshot(
            boolean valid,
            int links,
            int receivers,
            int accessors,
            int storages,
            int lastTransfer,
            int timeoutMs) {
    }
}
