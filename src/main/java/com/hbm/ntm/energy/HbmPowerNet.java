package com.hbm.ntm.energy;

import com.hbm.ntm.api.tile.LoadedTile;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.world.level.block.entity.BlockEntity;

public class HbmPowerNet extends HbmNodeNet<HbmEnergyReceiver, HbmEnergyProvider, HbmEnergyNode> {
    public static final long DEFAULT_TIMEOUT_MS = 3_000L;

    private final long timeoutMs;

    private long energyTracker;
    private boolean committingExternal;
    private CableEnergyExchange exchange;
    private boolean suppliedByHE;
    // Only an EXECUTE callback that withdraws its load and refuses the refund
    // can leave an outstanding delivery. Settle it before any new extraction.
    private long undeliveredFE;

    void deferExtractedEnergy(int amount) {
        undeliveredFE += amount;
    }

    private CableEnergyExchange exchange() {
        if (exchange == null) exchange = new CableEnergyExchange(this);
        return exchange;
    }

    synchronized void addCableSource(ForgeEnergyReceiver face) {
        exchange().attach(face);
    }

    synchronized void removeCableSource(ForgeEnergyReceiver face) {
        if (exchange != null) exchange.detach(face);
    }

    public synchronized int receiveFromCable(int amount, boolean simulate) {
        if (amount <= 0 || !isValid() || committingExternal || suppliedByHE || undeliveredFE > 0 || receiverEntries.isEmpty()) return 0;
        return (int) importEnergy(amount, simulate);
    }

    private long importEnergy(int amount, boolean simulate) {
        committingExternal = true;
        try {
            if (amount > 0 && !providerEntries.isEmpty() && hasLiveSupply()) return 0;
            boolean retry = undeliveredFE > 0;
            long moved = exchange().transfer(retry ? HbmEnergyUtil.toForgeInt(undeliveredFE) : amount, simulate);
            if (retry) undeliveredFE -= moved;
            if (!simulate) energyTracker += moved;
            return moved;
        } finally {
            committingExternal = false;
        }
    }

    // A machine may push before the first network update or immediately after
    // another machine has advertised power. Do not let tick order pick the source.
    private boolean hasLiveSupply() {
        long now = System.currentTimeMillis();
        for (var entry : providerEntries.entrySet()) {
            HbmEnergyProvider provider = entry.getKey();
            if (!isExpired(now, entry.getValue()) && isValidProvider(provider)
                    && provider.getPower() > 0 && provider.getProviderSpeed() > 0) return true;
        }
        return false;
    }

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

    /** Read-only endpoint snapshot for the legacy network separator's downstream survey. */
    public synchronized List<HbmEnergyReceiver> getReceiverSnapshot() {
        pruneStale(System.currentTimeMillis());
        return List.copyOf(receiverEntries.keySet());
    }

    public synchronized DebugSnapshot createDebugSnapshot() {
        long timestamp = System.currentTimeMillis();
        pruneStale(timestamp);
        // External demand probes may synchronously remove a conductor. Finish
        // every live-map traversal before invoking the first such callback.
        List<HbmEnergyProvider> providers = List.copyOf(providerEntries.keySet());
        List<HbmEnergyReceiver> receivers = List.copyOf(receiverEntries.keySet());
        long oldestReceiverAgeMs = 0L;
        for (Long lastSeen : receiverEntries.values()) {
            oldestReceiverAgeMs = Math.max(oldestReceiverAgeMs, Math.max(0L, timestamp - lastSeen));
        }

        long providerPower = 0L;
        long providerRate = 0L;
        long oldestProviderAgeMs = 0L;
        for (HbmEnergyProvider provider : providers) {
            providerPower += Math.max(0L, provider.getPower());
            providerRate += Math.max(0L, provider.getProviderSpeed());
        }
        for (Long lastSeen : providerEntries.values()) {
            oldestProviderAgeMs = Math.max(oldestProviderAgeMs, Math.max(0L, timestamp - lastSeen));
        }

        long receiverDemand = 0L;
        long receiverRate = 0L;
        Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiversByPriority =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        for (HbmEnergyReceiver.ConnectionPriority priority : HbmEnergyReceiver.ConnectionPriority.values()) {
            receiversByPriority.put(priority, 0);
        }
        for (HbmEnergyReceiver receiver : receivers) {
            receiverDemand += Math.min(Math.max(0L, receiver.getMaxPower() - receiver.getPower()), receiver.getReceiverSpeed());
            receiverRate += Math.max(0L, receiver.getReceiverSpeed());
            HbmEnergyReceiver.ConnectionPriority priority = receiver.getPriority();
            receiversByPriority.put(priority, receiversByPriority.get(priority) + 1);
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
        exchange = null;
        suppliedByHE = false;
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
        undeliveredFE += powerNet.undeliveredFE;
        powerNet.undeliveredFE = 0;
        if (powerNet.exchange != null) exchange().merge(powerNet.exchange);
        super.joinNetwork(network);
        for (HbmEnergyReceiver receiver : receivers) {
            addReceiver(receiver);
        }
        for (HbmEnergyProvider provider : providers) {
            addProvider(provider);
        }
    }

    public synchronized long update() {
        if (committingExternal) return 0L;
        suppliedByHE = false;
        boolean canPull = exchange != null && exchange.beginPass();
        if (receiverEntries.isEmpty()) return 0L;
        long moved = providerEntries.isEmpty() ? 0L : providerEntries.size() == 1 ? updateSingle() : updateMultiple();
        return (canPull || undeliveredFE > 0) && !suppliedByHE && moved == 0 && isValid() ? importEnergy(0, false) : moved;
    }

    /** Keep the overwhelmingly common one-source/one-load HE path small enough for JIT inlining. */
    private long updateSingle() {
        long timestamp = System.currentTimeMillis();
        var providers = providerEntries.entrySet().iterator();
        var source = providers.next();
        HbmEnergyProvider provider = source.getKey();
        long available = 0L;
        if (isExpired(timestamp, source.getValue()) || !isValidProvider(provider)) {
            providers.remove();
            provider = null;
        } else if (HbmEnergyPendingOutputs.containsPending(provider)) {
            provider = null;
        } else {
            available = Math.min(provider.getPower(), provider.getProviderSpeed());
            if (available <= 0L) {
                provider = null;
                available = 0L;
            }
        }
        suppliedByHE = available > 0;
        // A native provider getter may itself update subscriptions. Retain the
        // original choice of single versus grouped receivers after those calls.
        if (receiverEntries.size() != 1) {
            ReceiverDemand demand = collectReceivers(timestamp, available);
            if (demand.hasExternal()) return settleExternal(provider, null, available, null, demand);
            return finishSingleProvider(provider, available, demand.distribute(available, false, this));
        }
        var receivers = receiverEntries.entrySet().iterator();
        var target = receivers.next();
        if (target.getKey() instanceof ForgeEnergyReceiver input) {
            if (isExpired(timestamp, target.getValue()) || !isValidReceiver(input)) {
                receivers.remove();
                return 0L;
            }
            return settleExternal(provider, null, available, input, null);
        }
        long used = distributeSingle(timestamp, available, receivers, target);
        return finishSingleProvider(provider, available, used);
    }

    private long finishSingleProvider(HbmEnergyProvider provider, long available, long used) {
        if (used > 0L && provider != null) {
            if (used <= (1L << 53)) provider.usePower(used);
            else removeFromProviders(List.of(new Entry<>(provider, available)), available, used);
        }
        energyTracker += used;
        return used;
    }

    private long updateMultiple() {
        long timestamp = System.currentTimeMillis();
        HbmEnergyProvider single = null;
        List<Entry<HbmEnergyProvider>> providers = null;
        long powerAvailable = 0L;
        var pending = HbmEnergyPendingOutputs.anyPending() ? HbmEnergyPendingOutputs.current() : null;
        var iterator = providerEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            HbmEnergyProvider provider = entry.getKey();
            if (isExpired(timestamp, entry.getValue()) || !isValidProvider(provider)) {
                iterator.remove();
                continue;
            }
            if (pending != null && pending.contains(provider)) continue;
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

        suppliedByHE = powerAvailable > 0;
        long energyUsed;
        if (receiverEntries.size() == 1) {
            var receivers = receiverEntries.entrySet().iterator();
            var entry = receivers.next();
            HbmEnergyReceiver receiver = entry.getKey();
            if (receiver instanceof ForgeEnergyReceiver input) {
                if (isExpired(timestamp, entry.getValue()) || !isValidReceiver(receiver)) {
                    receivers.remove();
                    return 0L;
                }
                return settleExternal(single, providers, powerAvailable, input, null);
            }
            energyUsed = distributeSingle(timestamp, powerAvailable, receivers, entry);
        } else {
            ReceiverDemand demand = collectReceivers(timestamp, powerAvailable);
            if (demand.hasExternal()) return settleExternal(single, providers, powerAvailable, null, demand);
            energyUsed = demand.distribute(powerAvailable, false, this);
        }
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

    /** Forge simulations run after the subscriber traversal; holds end only after HE is debited. */
    private long settleExternal(HbmEnergyProvider single, List<Entry<HbmEnergyProvider>> providers,
            long original, ForgeEnergyReceiver lone, ReceiverDemand demand) {
        var pending = HbmEnergyPendingOutputs.current();
        int depth = pending.size();
        if (providers == null) {
            if (single != null) pending.hold(single);
        } else {
            for (var entry : providers) pending.hold(entry.value);
        }
        committingExternal = true;
        try {
            long token = lone == null ? 0L : lone.prepare(this, original);
            if (demand != null) demand.simulateExternal(this);
            long available = 0L;
            if (providers == null) {
                if (single != null && providerEntries.containsKey(single) && isValidProvider(single)) {
                    available = Math.max(0L, Math.min(original, Math.min(single.getPower(), single.getProviderSpeed())));
                }
            } else {
                int kept = 0;
                for (int i = 0; i < providers.size(); i++) {
                    var entry = providers.get(i);
                    if (!providerEntries.containsKey(entry.value) || !isValidProvider(entry.value)) continue;
                    entry.amount = Math.max(0L, Math.min(entry.amount,
                            Math.min(entry.value.getPower(), entry.value.getProviderSpeed())));
                    available += entry.amount;
                    providers.set(kept++, entry);
                }
                if (kept < providers.size()) providers.subList(kept, providers.size()).clear();
            }
            long used = lone != null ? lone.commitPrepared(this, token, available)
                    : demand.distribute(available, false, this);
            if (used > 0L && single != null) {
                if (providers == null && used <= (1L << 53)) single.usePower(used);
                else removeFromProviders(providers == null ? List.of(new Entry<>(single, available)) : providers, available, used);
            }
            energyTracker += used;
            return used;
        } finally {
            pending.release(depth);
            committingExternal = false;
        }
    }

    public synchronized long sendPowerDiode(long power) {
        if (committingExternal || receiverEntries.isEmpty()) {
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
            if (receiver instanceof ForgeEnergyReceiver input) demand.defer(input);
            else demand.add(receiver, Math.min(receiver.getMaxPower() - receiver.getPower(), receiver.getReceiverSpeed()));
        }
        if (demand.hasExternal()) {
            committingExternal = true;
            try {
                demand.simulateExternal(this);
                long used = demand.distribute(power, true, this);
                energyTracker += used;
                return power - used;
            } finally {
                committingExternal = false;
            }
        }
        long energyUsed = demand.distribute(power, true, this);
        energyTracker += energyUsed;
        return power - energyUsed;
    }

    private long distributeSingle(long timestamp, long available,
            Iterator<Map.Entry<HbmEnergyReceiver, Long>> iterator, Map.Entry<HbmEnergyReceiver, Long> entry) {
        HbmEnergyReceiver receiver = entry.getKey();
        if (isExpired(timestamp, entry.getValue()) || !isValidReceiver(receiver)) {
            iterator.remove();
            return 0L;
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
            if (receiver instanceof ForgeEnergyReceiver input) {
                if (available != 0L) result.defer(input);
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

    boolean isExpired(long timestamp, long lastSeen) {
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

    private static class Entry<T> {
        private final T value;
        private long amount;

        private Entry(T value, long amount) {
            this.value = value;
            this.amount = amount;
        }
    }

    private static final class ExternalEntry extends Entry<HbmEnergyReceiver> {
        private long token;

        ExternalEntry(ForgeEnergyReceiver input) { super(input, 0L); }
    }

    // Keep allocations local to the settlement. Diodes can re-enter the network during transfer.
    private static final class ReceiverDemand {
        private static final int PRIORITY_COUNT = HbmEnergyReceiver.ConnectionPriority.values().length;
        // Five compressed references and six occupy the same aligned array size.
        // The last slot records external work without enlarging ReceiverDemand.
        private final PriorityGroup[] groups = new PriorityGroup[PRIORITY_COUNT + 1];
        private long total;

        void defer(ForgeEnergyReceiver receiver) {
            int priority = receiver.getPriority().ordinal();
            PriorityGroup group = groups[priority];
            if (group == null) groups[priority] = group = new PriorityGroup();
            groups[PRIORITY_COUNT] = group;
            group.receivers.add(new ExternalEntry(receiver));
        }

        boolean hasExternal() { return groups[PRIORITY_COUNT] != null; }

        void simulateExternal(HbmPowerNet net) {
            for (int priority = 0; priority < PRIORITY_COUNT; priority++) {
                PriorityGroup group = groups[priority];
                if (group == null) continue;
                for (var entry : group.receivers) {
                    if (!(entry instanceof ExternalEntry external)) continue;
                    var receiver = (ForgeEnergyReceiver) entry.value;
                    external.token = receiver.prepare(net, Integer.MAX_VALUE);
                    entry.amount = (int) external.token;
                    group.demand += entry.amount;
            total += entry.amount;
                }
            }
        }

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

        long distribute(long available, boolean diode, HbmPowerNet net) {
            long toTransfer = Math.min(available, total);
            long energyUsed = 0L;
            for (int i = PRIORITY_COUNT - 1; i >= 0; i--) {
                PriorityGroup group = groups[i];
                if (group == null) {
                    continue;
                }
                energyUsed += group.distribute(toTransfer, diode, net);
                toTransfer -= energyUsed;
            }
            return energyUsed;
        }
    }

    private static final class PriorityGroup {
        private final List<Entry<HbmEnergyReceiver>> receivers = new ArrayList<>();
        private long demand;

        long distribute(long toTransfer, boolean diode, HbmPowerNet net) {
            long used = 0L;
            for (Entry<HbmEnergyReceiver> entry : receivers) {
                double weight = (double) entry.amount / (double) demand;
                long weightedTransfer = (long) Math.max(toTransfer * weight, 0D);
                long toSend = diode ? weightedTransfer : Math.min(weightedTransfer, entry.amount);
                // Avoid losing the final FE to floating-point roundoff when supply covers this tier.
                if (entry.value instanceof ForgeEnergyReceiver && toTransfer == demand) {
                    toSend = entry.amount;
                }
                if (entry instanceof ExternalEntry external) {
                    used += ((ForgeEnergyReceiver) entry.value).commitPrepared(net, external.token, toSend);
                } else {
                    used += toSend - entry.value.transferPower(toSend);
                }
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
