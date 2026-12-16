package com.hbm.ntm.energy;

import com.hbm.ntm.api.tile.LoadedTile;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.level.block.entity.BlockEntity;

public class HbmPowerNet extends HbmNodeNet<HbmEnergyReceiver, HbmEnergyProvider, HbmEnergyNode> {
    public static final long DEFAULT_TIMEOUT_MS = 3_000L;

    private final long timeoutMs;

    private long energyTracker;

    public HbmPowerNet() {
        this(DEFAULT_TIMEOUT_MS);
    }

    public HbmPowerNet(long timeoutMs) {
        this.timeoutMs = Math.max(0L, timeoutMs);
    }

    public synchronized void resetTrackers() {
        energyTracker = 0L;
    }

    public synchronized long getEnergyTracker() {
        return energyTracker;
    }

    public synchronized int getReceiverCount() {
        pruneStale(System.currentTimeMillis());
        return receiverEntries.size();
    }

    public synchronized int getProviderCount() {
        pruneStale(System.currentTimeMillis());
        return providerEntries.size();
    }

    public synchronized DebugSnapshot createDebugSnapshot() {
        long timestamp = System.currentTimeMillis();
        pruneStale(timestamp);

        long providerPower = 0L;
        long providerRate = 0L;
        long oldestProviderAgeMs = 0L;
        for (HbmEnergyProvider provider : providerEntries.keySet()) {
            providerPower += Math.max(0L, provider.getPower());
            providerRate += Math.max(0L, provider.getProviderSpeed());
        }
        for (Long lastSeen : providerEntries.values()) {
            oldestProviderAgeMs = Math.max(oldestProviderAgeMs, Math.max(0L, timestamp - lastSeen));
        }

        long receiverDemand = 0L;
        long receiverRate = 0L;
        long oldestReceiverAgeMs = 0L;
        Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiversByPriority =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        for (HbmEnergyReceiver.ConnectionPriority priority : HbmEnergyReceiver.ConnectionPriority.values()) {
            receiversByPriority.put(priority, 0);
        }
        for (HbmEnergyReceiver receiver : receiverEntries.keySet()) {
            receiverDemand += Math.min(Math.max(0L, receiver.getMaxPower() - receiver.getPower()), receiver.getReceiverSpeed());
            receiverRate += Math.max(0L, receiver.getReceiverSpeed());
            HbmEnergyReceiver.ConnectionPriority priority = receiver.getPriority();
            receiversByPriority.put(priority, receiversByPriority.get(priority) + 1);
        }
        for (Long lastSeen : receiverEntries.values()) {
            oldestReceiverAgeMs = Math.max(oldestReceiverAgeMs, Math.max(0L, timestamp - lastSeen));
        }

        return new DebugSnapshot(
                isValid(),
                linkCount(),
                providerEntries.size(),
                receiverEntries.size(),
                providerPower,
                providerRate,
                receiverDemand,
                receiverRate,
                energyTracker,
                receiversByPriority,
                timeoutMs,
                oldestProviderAgeMs,
                oldestReceiverAgeMs);
    }

    public synchronized boolean isSubscribed(HbmEnergyReceiver receiver) {
        return receiverEntries.containsKey(receiver);
    }

    public synchronized void addReceiver(HbmEnergyReceiver receiver) {
        if (receiver != null) {
            receiverEntries.put(receiver, System.currentTimeMillis());
        }
    }

    public synchronized void removeReceiver(HbmEnergyReceiver receiver) {
        receiverEntries.remove(receiver);
    }

    public synchronized boolean isProvider(HbmEnergyProvider provider) {
        return providerEntries.containsKey(provider);
    }

    public synchronized void addProvider(HbmEnergyProvider provider) {
        if (provider != null) {
            providerEntries.put(provider, System.currentTimeMillis());
        }
    }

    public synchronized void removeProvider(HbmEnergyProvider provider) {
        providerEntries.remove(provider);
    }

    public synchronized void clearSubscriptions() {
        receiverEntries.clear();
        providerEntries.clear();
        energyTracker = 0L;
    }

    @Override
    protected void onLegacyReap() {
        clearSubscriptions();
    }

    @Override
    public synchronized void destroy() {
        super.destroy();
        clearSubscriptions();
    }

    @Override
    public synchronized void joinNetwork(
            com.hbm.ntm.uninos.HbmNodeNet<HbmEnergyReceiver, HbmEnergyProvider, HbmEnergyNode> network) {
        if (!(network instanceof HbmPowerNet powerNet) || powerNet == this) {
            super.joinNetwork(network);
            return;
        }

        List<HbmEnergyReceiver> receivers = new ArrayList<>(powerNet.receiverEntries.keySet());
        List<HbmEnergyProvider> providers = new ArrayList<>(powerNet.providerEntries.keySet());
        super.joinNetwork(network);
        for (HbmEnergyReceiver receiver : receivers) {
            addReceiver(receiver);
        }
        for (HbmEnergyProvider provider : providers) {
            addProvider(provider);
        }
    }

    public synchronized long update() {
        if (providerEntries.isEmpty() || receiverEntries.isEmpty()) {
            return 0L;
        }

        long timestamp = System.currentTimeMillis();
        HbmEnergyProvider single = null;
        List<Entry<HbmEnergyProvider>> providers = null;
        long powerAvailable = 0L;
        var iterator = providerEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            HbmEnergyProvider provider = entry.getKey();
            if (isExpired(timestamp, entry.getValue()) || !isValidProvider(provider)) {
                iterator.remove();
                continue;
            }
            long available = Math.min(provider.getPower(), provider.getProviderSpeed());
            if (available <= 0L) {
                continue;
            }
            if (single == null) {
                single = provider;
            } else {
                if (providers == null) {
                    providers = new ArrayList<>(providerEntries.size());
                    providers.add(new Entry<>(single, powerAvailable));
                }
                providers.add(new Entry<>(provider, available));
            }
            powerAvailable += available;
        }

        long energyUsed = receiverEntries.size() == 1
                ? distributeSingle(timestamp, powerAvailable)
                : collectReceivers(timestamp, powerAvailable).distribute(powerAvailable, false);
        if (energyUsed > 0L && single != null) {
            if (providers == null && energyUsed <= (1L << 53)) {
                // The only provider has weight one, with no double rounding or random remainder.
                single.usePower(energyUsed);
            } else {
                if (providers == null) {
                    providers = List.of(new Entry<>(single, powerAvailable));
                }
                removeFromProviders(providers, powerAvailable, energyUsed);
            }
        }
        energyTracker += energyUsed;
        return energyUsed;
    }

    public synchronized long sendPowerDiode(long power) {
        if (receiverEntries.isEmpty()) {
            return power;
        }

        long timestamp = System.currentTimeMillis();
        ReceiverDemand demand = new ReceiverDemand();
        var iterator = receiverEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            HbmEnergyReceiver receiver = entry.getKey();
            // Legacy diodes check only the timeout for native receivers and keep signed demand.
            if (isExpired(timestamp, entry.getValue())
                    || receiver instanceof ForgeEnergyReceiver input && !input.isEnergyLoaded()) {
                iterator.remove();
                continue;
            }
            demand.add(receiver, Math.min(receiver.getMaxPower() - receiver.getPower(), receiver.getReceiverSpeed()));
        }
        long energyUsed = demand.distribute(power, true);
        energyTracker += energyUsed;
        return power - energyUsed;
    }

    private long distributeSingle(long timestamp, long available) {
        var iterator = receiverEntries.entrySet().iterator();
        var entry = iterator.next();
        HbmEnergyReceiver receiver = entry.getKey();
        if (isExpired(timestamp, entry.getValue()) || !isValidReceiver(receiver)) {
            iterator.remove();
            return 0L;
        }
        if (receiver instanceof ForgeEnergyReceiver input) {
            return input.receiveAvailable(available);
        }
        long demand = Math.min(Math.max(0L, receiver.getMaxPower() - receiver.getPower()), receiver.getReceiverSpeed());
        if (demand <= 0L) {
            return 0L;
        }
        receiver.getPriority(); // Preserve MK2 callback order even without competing receivers.
        // Weight is one. Preserve the original double rounding above 2^53 and zero-power calls.
        long toSend = Math.min((long) Math.max((double) Math.min(available, demand), 0D), demand);
        return toSend - receiver.transferPower(toSend);
    }

    private ReceiverDemand collectReceivers(long timestamp, long available) {
        ReceiverDemand result = new ReceiverDemand();
        var iterator = receiverEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            HbmEnergyReceiver receiver = entry.getKey();
            if (isExpired(timestamp, entry.getValue()) || !isValidReceiver(receiver)) {
                iterator.remove();
                continue;
            }
            if (available == 0L && receiver instanceof ForgeEnergyReceiver) {
                continue;
            }
            long demand = Math.min(Math.max(0L, receiver.getMaxPower() - receiver.getPower()), receiver.getReceiverSpeed());
            if (demand > 0L) {
                result.add(receiver, demand);
            }
        }
        return result;
    }

    private void removeFromProviders(List<Entry<HbmEnergyProvider>> providers, long powerAvailable, long energyUsed) {
        long leftover = energyUsed;
        for (Entry<HbmEnergyProvider> entry : providers) {
            double weight = powerAvailable > 0L ? (double) entry.amount / (double) powerAvailable : 0D;
            long toUse = (long) Math.max(energyUsed * weight, 0D);
            entry.value.usePower(toUse);
            leftover -= toUse;
        }

        int iterationsLeft = 100;
        while (iterationsLeft > 0 && leftover > 0L && !providers.isEmpty()) {
            iterationsLeft--;
            HbmEnergyProvider provider = providers.get(rand.nextInt(providers.size())).value;
            long toUse = Math.min(leftover, provider.getPower());
            provider.usePower(toUse);
            leftover -= toUse;
        }
    }

    private void pruneStale(long timestamp) {
        providerEntries.entrySet().removeIf(entry -> isExpired(timestamp, entry.getValue()) || !isValidProvider(entry.getKey()));
        receiverEntries.entrySet().removeIf(entry -> isExpired(timestamp, entry.getValue()) || !isValidReceiver(entry.getKey()));
    }

    private boolean isExpired(long timestamp, long lastSeen) {
        return timeoutMs > 0L && timestamp - lastSeen > timeoutMs;
    }

    protected boolean isValidProvider(HbmEnergyProvider provider) {
        return isValidSubscriber(provider);
    }

    protected boolean isValidReceiver(HbmEnergyReceiver receiver) {
        return isValidSubscriber(receiver);
    }

    private static boolean isValidSubscriber(Object subscriber) {
        if (subscriber == null) {
            return false;
        }
        if (subscriber instanceof LoadedTile loadedTile && !loadedTile.isLoaded()) {
            return false;
        }
        if (subscriber instanceof HbmLoadedEnergy loadedEnergy && !loadedEnergy.isEnergyLoaded()) {
            return false;
        }
        return !(subscriber instanceof BlockEntity blockEntity) || (!blockEntity.isRemoved() && blockEntity.getLevel() != null);
    }

    private static final class Entry<T> {
        private final T value;
        private final long amount;

        private Entry(T value, long amount) {
            this.value = value;
            this.amount = amount;
        }
    }

    // Keep allocations local to the settlement. Diodes can re-enter the network during transfer.
    private static final class ReceiverDemand {
        private static final int PRIORITY_COUNT = HbmEnergyReceiver.ConnectionPriority.values().length;
        private final PriorityGroup[] groups = new PriorityGroup[PRIORITY_COUNT];
        private long total;

        void add(HbmEnergyReceiver receiver, long amount) {
            int priority = receiver.getPriority().ordinal();
            PriorityGroup group = groups[priority];
            if (group == null) {
                groups[priority] = group = new PriorityGroup();
            }
            group.receivers.add(new Entry<>(receiver, amount));
            group.demand += amount;
            total += amount;
        }

        long distribute(long available, boolean diode) {
            long toTransfer = Math.min(available, total);
            long energyUsed = 0L;
            for (int i = groups.length - 1; i >= 0; i--) {
                PriorityGroup group = groups[i];
                if (group == null) {
                    continue;
                }
                energyUsed += group.distribute(toTransfer, diode);
                toTransfer -= energyUsed;
            }
            return energyUsed;
        }
    }

    private static final class PriorityGroup {
        private final List<Entry<HbmEnergyReceiver>> receivers = new ArrayList<>();
        private long demand;

        long distribute(long toTransfer, boolean diode) {
            long used = 0L;
            for (Entry<HbmEnergyReceiver> entry : receivers) {
                double weight = (double) entry.amount / (double) demand;
                long weightedTransfer = (long) Math.max(toTransfer * weight, 0D);
                long toSend = diode ? weightedTransfer : Math.min(weightedTransfer, entry.amount);
                // Avoid losing the final FE to floating-point roundoff when supply covers this tier.
                if (entry.value instanceof ForgeEnergyReceiver && toTransfer == demand) {
                    toSend = entry.amount;
                }
                used += toSend - entry.value.transferPower(toSend);
            }
            return used;
        }
    }

    public record DebugSnapshot(
            boolean valid,
            int links,
            int providers,
            int receivers,
            long providerPower,
            long providerRate,
            long receiverDemand,
            long receiverRate,
            long lastTransfer,
            Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiversByPriority,
            long timeoutMs,
            long oldestProviderAgeMs,
            long oldestReceiverAgeMs) {
    }
}
