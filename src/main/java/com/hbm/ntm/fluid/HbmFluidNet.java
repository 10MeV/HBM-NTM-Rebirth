package com.hbm.ntm.fluid;

import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmNodeNet;
import com.hbm.ntm.api.tile.LoadedTile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;

public class HbmFluidNet extends HbmNodeNet<HbmFluidReceiver, HbmFluidProvider, HbmFluidNode> {
    public static final long DEFAULT_TIMEOUT_MS = 3_000L;

    private final FluidType type;
    private final long timeoutMs;
    private long fluidTracker;
    private final long[] lastAttemptedByPressure = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
    private final long[] lastTransferredByPressure = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
    private final long[] lastProviderUseByPressure = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
    private final long[] lastUnaccountedByPressure = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];

    public HbmFluidNet(FluidType type) {
        this(type, DEFAULT_TIMEOUT_MS);
    }

    public HbmFluidNet(FluidType type, long timeoutMs) {
        this.type = type == null ? HbmFluids.NONE : type;
        this.timeoutMs = Math.max(0L, timeoutMs);
    }

    public FluidType getFluidType() {
        return type;
    }

    public synchronized void resetTrackers() {
        fluidTracker = 0L;
        Arrays.fill(lastAttemptedByPressure, 0L);
        Arrays.fill(lastTransferredByPressure, 0L);
        Arrays.fill(lastProviderUseByPressure, 0L);
        Arrays.fill(lastUnaccountedByPressure, 0L);
    }

    public synchronized long getFluidTracker() {
        return fluidTracker;
    }

    public synchronized int getReceiverCount() {
        pruneExpired(System.currentTimeMillis());
        return receiverEntries.size();
    }

    public synchronized int getProviderCount() {
        pruneExpired(System.currentTimeMillis());
        return providerEntries.size();
    }

    record EndpointCounts(int links, int providers, int receivers) {}

    synchronized EndpointCounts endpointCounts() {
        pruneExpired(System.currentTimeMillis());
        return new EndpointCounts(linkCount(), providerEntries.size(), receiverEntries.size());
    }

    private record DiagnosticState(boolean valid, int links, List<HbmFluidProvider> providers,
            List<HbmFluidReceiver> receivers, long transferred, long[] attemptedByPressure,
            long[] transferredByPressure, long[] providerUseByPressure, long[] unaccountedByPressure) {}

    // Machine callbacks can inspect a multiblock and request chunks. Never
    // invoke them under the subscription monitor while building a report.
    private synchronized DiagnosticState captureDiagnosticState() {
        pruneExpired(System.currentTimeMillis());
        return new DiagnosticState(isValid(), linkCount(), new ArrayList<>(providerEntries.keySet()),
                new ArrayList<>(receiverEntries.keySet()), fluidTracker, lastAttemptedByPressure.clone(),
                lastTransferredByPressure.clone(), lastProviderUseByPressure.clone(), lastUnaccountedByPressure.clone());
    }

    public DebugSnapshot createDebugSnapshot() {
        DiagnosticState state = captureDiagnosticState();
        long[] providerAvailable = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        long[] providerRate = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        long[] receiverDemand = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        long[] receiverRate = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiversByPriority =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        for (HbmEnergyReceiver.ConnectionPriority priority : HbmEnergyReceiver.ConnectionPriority.values()) {
            receiversByPriority.put(priority, 0);
        }

        for (HbmFluidProvider provider : state.providers()) {
            if (!isValidProvider(provider)) {
                continue;
            }
            int[] range = pressureRange(provider.getProvidingPressureRange(type));
            for (int pressure = range[0]; pressure <= range[1]; pressure++) {
                providerAvailable[pressure] += Math.max(0L, provider.getFluidAvailable(type, pressure));
                providerRate[pressure] += Math.max(0L, provider.getProviderSpeed(type, pressure));
            }
        }

        for (HbmFluidReceiver receiver : state.receivers()) {
            if (!isValidReceiver(receiver)) {
                continue;
            }
            HbmEnergyReceiver.ConnectionPriority priority = receiver.getFluidPriority();
            receiversByPriority.put(priority, receiversByPriority.get(priority) + 1);
            int[] range = pressureRange(receiver.getReceivingPressureRange(type));
            for (int pressure = range[0]; pressure <= range[1]; pressure++) {
                receiverDemand[pressure] += Math.max(0L, receiver.getDemand(type, pressure));
                receiverRate[pressure] += Math.max(0L, receiver.getReceiverSpeed(type, pressure));
            }
        }

        return new DebugSnapshot(
                state.valid(),
                type.getName(),
                state.links(),
                state.providers().size(),
                state.receivers().size(),
                providerAvailable,
                providerRate,
                receiverDemand,
                receiverRate,
                state.transferred(),
                state.attemptedByPressure(),
                state.transferredByPressure(),
                state.providerUseByPressure(),
                state.unaccountedByPressure(),
                receiversByPriority);
    }

    public PressureBalanceSnapshot createPressureBalanceSnapshot() {
        DiagnosticState state = captureDiagnosticState();
        PressureBalanceAccumulator[] balances = new PressureBalanceAccumulator[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        for (int pressure = 0; pressure < balances.length; pressure++) {
            balances[pressure] = new PressureBalanceAccumulator(pressure);
        }

        for (HbmFluidProvider provider : state.providers()) {
            if (!isValidProvider(provider)) {
                continue;
            }
            int[] range = pressureRange(provider.getProvidingPressureRange(type));
            for (int pressure = range[0]; pressure <= range[1]; pressure++) {
                long available = Math.max(0L, provider.getFluidAvailable(type, pressure));
                long rate = Math.max(0L, provider.getProviderSpeed(type, pressure));
                balances[pressure].addProvider(available, rate);
            }
        }

        for (HbmFluidReceiver receiver : state.receivers()) {
            if (!isValidReceiver(receiver)) {
                continue;
            }
            int[] range = pressureRange(receiver.getReceivingPressureRange(type));
            HbmEnergyReceiver.ConnectionPriority priority = receiver.getFluidPriority();
            for (int pressure = range[0]; pressure <= range[1]; pressure++) {
                long demand = Math.max(0L, receiver.getDemand(type, pressure));
                long rate = Math.max(0L, receiver.getReceiverSpeed(type, pressure));
                balances[pressure].addReceiver(priority, demand, rate);
            }
        }

        PressureBalance[] pressureBalances = new PressureBalance[balances.length];
        for (int pressure = 0; pressure < balances.length; pressure++) {
            pressureBalances[pressure] = balances[pressure].toBalance();
        }

        return new PressureBalanceSnapshot(
                state.valid(),
                type.getName(),
                state.links(),
                state.providers().size(),
                state.receivers().size(),
                pressureBalances,
                state.transferred(),
                state.attemptedByPressure(),
                state.transferredByPressure(),
                state.providerUseByPressure(),
                state.unaccountedByPressure());
    }

    public synchronized void addReceiver(HbmFluidReceiver receiver) {
        if (receiver != null) {
            receiverEntries.put(receiver, System.currentTimeMillis());
        }
    }

    public synchronized boolean isSubscribed(HbmFluidReceiver receiver) {
        return receiverEntries.containsKey(receiver);
    }

    public synchronized void removeReceiver(HbmFluidReceiver receiver) {
        receiverEntries.remove(receiver);
    }

    public synchronized void addProvider(HbmFluidProvider provider) {
        if (provider != null) {
            providerEntries.put(provider, System.currentTimeMillis());
        }
    }

    public synchronized boolean isProvider(HbmFluidProvider provider) {
        return providerEntries.containsKey(provider);
    }

    public synchronized void removeProvider(HbmFluidProvider provider) {
        providerEntries.remove(provider);
    }

    public synchronized void clearSubscriptions() {
        receiverEntries.clear();
        providerEntries.clear();
        fluidTracker = 0L;
    }

    @Override
    protected void onLegacyReap() {
        clearSubscriptions();
    }

    public synchronized List<HbmFluidReceiver> getSubscribedReceivers() {
        pruneExpired(System.currentTimeMillis());
        return List.copyOf(receiverEntries.keySet());
    }

    public synchronized int damageSubscribedReceiversFromOverpressure() {
        pruneExpired(System.currentTimeMillis());
        int damaged = 0;
        for (HbmFluidReceiver receiver : List.copyOf(receiverEntries.keySet())) {
            if (receiver instanceof BlockEntity blockEntity && HbmFluidOverpressure.damageReceiver(blockEntity)) {
                damaged++;
            }
        }
        return damaged;
    }

    @Override
    public synchronized void destroy() {
        super.destroy();
        clearSubscriptions();
    }

    @Override
    public synchronized void joinNetwork(
            com.hbm.ntm.uninos.HbmNodeNet<HbmFluidReceiver, HbmFluidProvider, HbmFluidNode> network) {
        if (!(network instanceof HbmFluidNet fluidNet) || fluidNet == this) {
            super.joinNetwork(network);
            return;
        }

        List<HbmFluidReceiver> receivers = new ArrayList<>(fluidNet.receiverEntries.keySet());
        List<HbmFluidProvider> providers = new ArrayList<>(fluidNet.providerEntries.keySet());
        super.joinNetwork(network);
        for (HbmFluidReceiver receiver : receivers) {
            addReceiver(receiver);
        }
        for (HbmFluidProvider provider : providers) {
            addProvider(provider);
        }
    }

    public synchronized long update() {
        if (type == HbmFluids.NONE || providerEntries.isEmpty() || receiverEntries.isEmpty()) {
            return 0L;
        }

        long timestamp = System.currentTimeMillis();
        PressureDistribution providers = collectProviders(timestamp);
        PressureDemand receivers = collectReceivers(timestamp);
        long[] received = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        long[] leftover = new long[received.length];
        long transferred = 0L;

        for (int pressure = 0; pressure <= HbmFluidUser.HIGHEST_VALID_PRESSURE; pressure++) {
            long available = providers.available[pressure];
            if (available <= 0L || receivers.totalDemand[pressure] <= 0L) {
                continue;
            }
            long attempted = Math.min(available, receivers.totalDemand[pressure]);
            lastAttemptedByPressure[pressure] = attempted;
            long used = distributePressure(receivers, pressure, attempted);
            received[pressure] = used;
            lastTransferredByPressure[pressure] = used;
            transferred += used;
        }

        // FluidNetMK2 completes every pressure's receiver pass before debiting
        // any provider, then settles all proportional debits before rounding.
        for (int pressure = 0; pressure < received.length; pressure++) {
            leftover[pressure] = removeFromProviders(providers.providers[pressure],
                    providers.available[pressure], received[pressure], pressure);
        }
        for (int pressure = 0; pressure < received.length; pressure++) {
            long unaccounted = removeProviderRemainder(providers.providers[pressure], leftover[pressure], pressure);
            lastProviderUseByPressure[pressure] = received[pressure] - unaccounted;
            lastUnaccountedByPressure[pressure] = Math.max(0, unaccounted);
        }

        fluidTracker += transferred;
        return transferred;
    }

    private PressureDistribution collectProviders(long timestamp) {
        PressureDistribution result = new PressureDistribution();
        Iterator<Map.Entry<HbmFluidProvider, Long>> iterator = providerEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<HbmFluidProvider, Long> entry = iterator.next();
            if (isExpired(timestamp, entry.getValue()) || !isValidProvider(entry.getKey())) {
                iterator.remove();
                continue;
            }
            HbmFluidProvider provider = entry.getKey();
            int[] range = pressureRange(provider.getProvidingPressureRange(type));
            for (int pressure = range[0]; pressure <= range[1]; pressure++) {
                long available = Math.min(Math.max(0L, provider.getFluidAvailable(type, pressure)),
                        Math.max(0L, provider.getProviderSpeed(type, pressure)));
                result.providers[pressure].add(new Entry<>(provider, available));
                result.available[pressure] += available;
            }
        }
        return result;
    }

    private PressureDemand collectReceivers(long timestamp) {
        PressureDemand result = new PressureDemand();
        Iterator<Map.Entry<HbmFluidReceiver, Long>> iterator = receiverEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<HbmFluidReceiver, Long> entry = iterator.next();
            if (isExpired(timestamp, entry.getValue()) || !isValidReceiver(entry.getKey())) {
                iterator.remove();
                continue;
            }
            HbmFluidReceiver receiver = entry.getKey();
            int[] range = pressureRange(receiver.getReceivingPressureRange(type));
            HbmEnergyReceiver.ConnectionPriority priority = receiver.getFluidPriority();
            for (int pressure = range[0]; pressure <= range[1]; pressure++) {
                long demand = Math.min(Math.max(0L, receiver.getDemand(type, pressure)),
                        Math.max(0L, receiver.getReceiverSpeed(type, pressure)));
                result.receivers[pressure].get(priority).add(new Entry<>(receiver, demand));
                result.demand[pressure].put(priority, result.demand[pressure].get(priority) + demand);
                result.totalDemand[pressure] += demand;
            }
        }
        return result;
    }

    private long distributePressure(PressureDemand receivers, int pressure, long toTransfer) {
        long used = 0L;
        HbmEnergyReceiver.ConnectionPriority[] priorities = HbmEnergyReceiver.ConnectionPriority.values();
        for (int i = priorities.length - 1; i >= 0; i--) {
            HbmEnergyReceiver.ConnectionPriority priority = priorities[i];
            List<Entry<HbmFluidReceiver>> priorityReceivers = receivers.receivers[pressure].get(priority);
            long priorityDemand = receivers.demand[pressure].get(priority);
            if (priorityReceivers.isEmpty() || priorityDemand <= 0L || toTransfer <= 0L) {
                continue;
            }

            long priorityBudget = Math.min(priorityDemand, toTransfer);
            for (Entry<HbmFluidReceiver> entry : priorityReceivers) {
                double weight = (double) entry.amount / (double) priorityDemand;
                long toSend = (long) Math.max(priorityBudget * weight, 0D);
                long accepted = toSend - entry.value.transferFluid(type, pressure, toSend);
                used += accepted;
            }

            toTransfer -= used;
        }
        return used;
    }

    private long removeFromProviders(List<Entry<HbmFluidProvider>> providers, long available, long used, int pressure) {
        long leftover = used;
        for (Entry<HbmFluidProvider> entry : providers) {
            double weight = available > 0L ? (double) entry.amount / (double) available : 0D;
            long toUse = (long) Math.max(used * weight, 0D);
            entry.value.useUpFluid(type, pressure, toUse);
            leftover -= toUse;
        }
        return leftover;
    }

    private long removeProviderRemainder(List<Entry<HbmFluidProvider>> providers, long leftover, int pressure) {
        int iterationsLeft = 100;
        while (iterationsLeft > 0 && leftover > 0L && !providers.isEmpty()) {
            iterationsLeft--;
            HbmFluidProvider provider = providers.get(rand.nextInt(providers.size())).value;
            long toUse = Math.min(leftover, provider.getFluidAvailable(type, pressure));
            provider.useUpFluid(type, pressure, toUse);
            leftover -= toUse;
        }
        return leftover;
    }

    private void pruneExpired(long timestamp) {
        providerEntries.entrySet().removeIf(entry -> isExpired(timestamp, entry.getValue()));
        receiverEntries.entrySet().removeIf(entry -> isExpired(timestamp, entry.getValue()));
    }

    private boolean isExpired(long timestamp, long lastSeen) {
        return timeoutMs > 0L && timestamp - lastSeen > timeoutMs;
    }

    protected boolean isValidProvider(HbmFluidProvider provider) {
        return isValidSubscriber(provider);
    }

    protected boolean isValidReceiver(HbmFluidReceiver receiver) {
        return isValidSubscriber(receiver);
    }

    private static boolean isValidSubscriber(Object subscriber) {
        if (subscriber == null) {
            return false;
        }
        if (subscriber instanceof LoadedTile loadedTile && !loadedTile.isLoaded()) {
            return false;
        }
        return !(subscriber instanceof BlockEntity blockEntity)
                || (!blockEntity.isRemoved() && blockEntity.getLevel() != null);
    }

    private int[] pressureRange(int[] range) {
        if (range == null || range.length < 2) {
            return HbmFluidUser.DEFAULT_PRESSURE_RANGE;
        }
        int low = HbmFluidTank.clampPressure(Math.min(range[0], range[1]));
        int high = HbmFluidTank.clampPressure(Math.max(range[0], range[1]));
        return new int[] {low, high};
    }

    private static final class Entry<T> {
        private final T value;
        private final long amount;

        private Entry(T value, long amount) {
            this.value = value;
            this.amount = amount;
        }
    }

    public record DebugSnapshot(
            boolean valid,
            String fluid,
            int links,
            int providers,
            int receivers,
            long[] providerAvailable,
            long[] providerRate,
            long[] receiverDemand,
            long[] receiverRate,
            long lastTransfer,
            long[] lastAttemptedByPressure,
            long[] lastTransferredByPressure,
            long[] lastProviderUseByPressure,
            long[] lastUnaccountedByPressure,
            Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiversByPriority) {
    }

    public record PressureBalanceSnapshot(
            boolean valid,
            String fluid,
            int links,
            int providers,
            int receivers,
            PressureBalance[] pressures,
            long lastTransfer,
            long[] lastAttemptedByPressure,
            long[] lastTransferredByPressure,
            long[] lastProviderUseByPressure,
            long[] lastUnaccountedByPressure) {
        public PressureBalanceSnapshot {
            pressures = pressures == null ? new PressureBalance[0] : pressures.clone();
            lastAttemptedByPressure = lastAttemptedByPressure == null ? new long[0] : lastAttemptedByPressure.clone();
            lastTransferredByPressure = lastTransferredByPressure == null ? new long[0] : lastTransferredByPressure.clone();
            lastProviderUseByPressure = lastProviderUseByPressure == null ? new long[0] : lastProviderUseByPressure.clone();
            lastUnaccountedByPressure = lastUnaccountedByPressure == null ? new long[0] : lastUnaccountedByPressure.clone();
        }

        @Override
        public PressureBalance[] pressures() {
            return pressures.clone();
        }

        @Override
        public long[] lastAttemptedByPressure() {
            return lastAttemptedByPressure.clone();
        }

        @Override
        public long[] lastTransferredByPressure() {
            return lastTransferredByPressure.clone();
        }

        @Override
        public long[] lastProviderUseByPressure() {
            return lastProviderUseByPressure.clone();
        }

        @Override
        public long[] lastUnaccountedByPressure() {
            return lastUnaccountedByPressure.clone();
        }
    }

    public record PressureBalance(
            int pressure,
            int providers,
            int receivers,
            long providerAvailable,
            long providerRate,
            long providerOffered,
            long receiverDemand,
            long receiverRate,
            long receiverRequested,
            long possibleTransfer,
            Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiverCountsByPriority,
            Map<HbmEnergyReceiver.ConnectionPriority, Long> receiverDemandByPriority,
            Map<HbmEnergyReceiver.ConnectionPriority, Long> receiverRequestedByPriority) {
        public PressureBalance {
            receiverCountsByPriority = copyPriorityMap(receiverCountsByPriority, 0);
            receiverDemandByPriority = copyPriorityMap(receiverDemandByPriority, 0L);
            receiverRequestedByPriority = copyPriorityMap(receiverRequestedByPriority, 0L);
        }
    }


    private static final class PressureBalanceAccumulator {
        private final int pressure;
        private final Map<HbmEnergyReceiver.ConnectionPriority, Integer> receiverCountsByPriority =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        private final Map<HbmEnergyReceiver.ConnectionPriority, Long> receiverDemandByPriority =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        private final Map<HbmEnergyReceiver.ConnectionPriority, Long> receiverRequestedByPriority =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        private int providers;
        private int receivers;
        private long providerAvailable;
        private long providerRate;
        private long providerOffered;
        private long receiverDemand;
        private long receiverRate;
        private long receiverRequested;

        private PressureBalanceAccumulator(int pressure) {
            this.pressure = pressure;
            for (HbmEnergyReceiver.ConnectionPriority priority : HbmEnergyReceiver.ConnectionPriority.values()) {
                receiverCountsByPriority.put(priority, 0);
                receiverDemandByPriority.put(priority, 0L);
                receiverRequestedByPriority.put(priority, 0L);
            }
        }

        private void addProvider(long available, long rate) {
            providers++;
            providerAvailable += available;
            providerRate += rate;
            providerOffered += Math.min(available, rate);
        }

        private void addReceiver(HbmEnergyReceiver.ConnectionPriority priority, long demand, long rate) {
            HbmEnergyReceiver.ConnectionPriority resolvedPriority =
                    priority == null ? HbmEnergyReceiver.ConnectionPriority.NORMAL : priority;
            long requested = Math.min(demand, rate);
            receivers++;
            receiverDemand += demand;
            receiverRate += rate;
            receiverRequested += requested;
            receiverCountsByPriority.put(resolvedPriority, receiverCountsByPriority.get(resolvedPriority) + 1);
            receiverDemandByPriority.put(resolvedPriority, receiverDemandByPriority.get(resolvedPriority) + demand);
            receiverRequestedByPriority.put(
                    resolvedPriority, receiverRequestedByPriority.get(resolvedPriority) + requested);
        }

        private PressureBalance toBalance() {
            return new PressureBalance(
                    pressure,
                    providers,
                    receivers,
                    providerAvailable,
                    providerRate,
                    providerOffered,
                    receiverDemand,
                    receiverRate,
                    receiverRequested,
                    Math.min(providerOffered, receiverRequested),
                    receiverCountsByPriority,
                    receiverDemandByPriority,
                    receiverRequestedByPriority);
        }
    }

    private static <T> Map<HbmEnergyReceiver.ConnectionPriority, T> copyPriorityMap(
            Map<HbmEnergyReceiver.ConnectionPriority, T> source, T defaultValue) {
        Map<HbmEnergyReceiver.ConnectionPriority, T> copy =
                new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
        for (HbmEnergyReceiver.ConnectionPriority priority : HbmEnergyReceiver.ConnectionPriority.values()) {
            copy.put(priority, source == null ? defaultValue : source.getOrDefault(priority, defaultValue));
        }
        return Map.copyOf(copy);
    }

    @SuppressWarnings("unchecked")
    private static final class PressureDistribution {
        private final long[] available = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        private final List<Entry<HbmFluidProvider>>[] providers = new List[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];

        private PressureDistribution() {
            for (int i = 0; i < providers.length; i++) {
                providers[i] = new ArrayList<>();
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static final class PressureDemand {
        private final long[] totalDemand = new long[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        private final Map<HbmEnergyReceiver.ConnectionPriority, List<Entry<HbmFluidReceiver>>>[] receivers =
                new Map[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];
        private final Map<HbmEnergyReceiver.ConnectionPriority, Long>[] demand =
                new Map[HbmFluidUser.HIGHEST_VALID_PRESSURE + 1];

        private PressureDemand() {
            for (int pressure = 0; pressure < receivers.length; pressure++) {
                receivers[pressure] = new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
                demand[pressure] = new EnumMap<>(HbmEnergyReceiver.ConnectionPriority.class);
                for (HbmEnergyReceiver.ConnectionPriority priority : HbmEnergyReceiver.ConnectionPriority.values()) {
                    receivers[pressure].put(priority, new ArrayList<>());
                    demand[pressure].put(priority, 0L);
                }
            }
        }
    }
}
