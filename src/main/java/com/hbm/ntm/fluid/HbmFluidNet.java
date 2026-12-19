package com.hbm.ntm.fluid;

import com.hbm.ntm.api.tile.LoadedTile;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmNodeNet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;

public class HbmFluidNet extends HbmNodeNet<HbmFluidReceiver, HbmFluidProvider, HbmFluidNode> {
    public static final long DEFAULT_TIMEOUT_MS = 3_000L;

    private static final int PRESSURE_COUNT = HbmFluidUser.HIGHEST_VALID_PRESSURE + 1;
    private static final int PRIORITY_COUNT = HbmEnergyReceiver.ConnectionPriority.values().length;

    private final FluidType type;
    private final long timeoutMs;
    private long fluidTracker;
    // A hint only. Legacy callers can still edit the subscriber map directly.
    private boolean forgeInputsOnly;
    private Long lastSubscription;
    private ForgeInputs spareInputs;
    private boolean hasForgePipe;
    private PipeSupply pipeSupply;
    private boolean nativeSupply;
    private long undeliveredFluid;

    // Retain only a refused refund from an interrupted EXECUTE. This balance
    // is never exposed to Forge and must be settled before drawing again.
    void deferExtractedFluid(int amount) {
        undeliveredFluid += amount;
    }

    private boolean committingExternal;
    private final long[] lastAttemptedByPressure = new long[PRESSURE_COUNT];
    private final long[] lastTransferredByPressure = new long[PRESSURE_COUNT];
    private final long[] lastProviderUseByPressure = new long[PRESSURE_COUNT];
    private final long[] lastUnaccountedByPressure = new long[PRESSURE_COUNT];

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
        long[] providerAvailable = new long[PRESSURE_COUNT];
        long[] providerRate = new long[PRESSURE_COUNT];
        long[] receiverDemand = new long[PRESSURE_COUNT];
        long[] receiverRate = new long[PRESSURE_COUNT];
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
            for (int pressure = range[0], high = range[1]; pressure <= high; pressure++) {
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
            for (int pressure = range[0], high = range[1]; pressure <= high; pressure++) {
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
            for (int pressure = range[0], high = range[1]; pressure <= high; pressure++) {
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
            for (int pressure = range[0], high = range[1]; pressure <= high; pressure++) {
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

    // Many ports refresh in the same millisecond. Preserve the exact wall
    // clock value while sharing its boxed form within the two subscriber maps.
    private Long subscriptionTime() {
        long now = System.currentTimeMillis();
        if (lastSubscription == null || lastSubscription != now) lastSubscription = now;
        return lastSubscription;
    }

    public synchronized void addReceiver(HbmFluidReceiver receiver) {
        if (receiver != null) {
            if (receiverEntries.isEmpty()) {
                forgeInputsOnly = receiver instanceof ForgeFluidReceiver;
            } else if (!(receiver instanceof ForgeFluidReceiver)) {
                forgeInputsOnly = false;
            }
            if (receiver instanceof ForgeFluidReceiver face && face.isPipeFace()) hasForgePipe = true;
            receiverEntries.put(receiver, subscriptionTime());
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
            providerEntries.put(provider, subscriptionTime());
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
        spareInputs = null;
        pipeSupply = null;
        hasForgePipe = false;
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

        if (type == fluidNet.type) {
            undeliveredFluid += fluidNet.undeliveredFluid;
            fluidNet.undeliveredFluid = 0;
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
        if (committingExternal || type == HbmFluids.NONE) return 0L;
        nativeSupply = false;
        if (pipeSupply != null) pipeSupply.accepted.clear();
        if (receiverEntries.isEmpty()) return 0L;
        if (providerEntries.isEmpty()) {
            return (hasForgePipe || undeliveredFluid > 0) && !forgeInputsOnly ? importFluid(0, false) : 0L;
        }
        long timestamp = System.currentTimeMillis();
        PressureGroup[] groups = collectProviders(timestamp);
        collectReceivers(timestamp, groups);
        PressureGroup standard = groups[0];
        nativeSupply = standard != null && standard.available > 0;
        if (standard == null || standard.totalDemand <= 0 || !standard.hasExternalInputs()) {
            long moved = settle(groups);
            if ((hasForgePipe || undeliveredFluid > 0) && !forgeInputsOnly && !nativeSupply) moved += importFluid(0, false);
            return moved;
        }
        // MK2 debits providers only after delivery at every pressure. No second
        // settlement may consume those outstanding amounts in a fill callback.
        var pending = ForgeFluidReceiver.pendingOutputs();
        int depth = pending.size();
        committingExternal = true;
        try {
            // Simulation can settle another network, or even the same network.
            // Only spend fluid still offered by the original providers.
            reserveSupply(standard, pending);
            return settle(groups);
        } finally {
            pending.release(depth);
            committingExternal = false;
        }
    }

    synchronized int receiveFromPipe(int amount, boolean simulate) {
        if (amount <= 0 || committingExternal || nativeSupply || undeliveredFluid > 0 || forgeInputsOnly || receiverEntries.isEmpty()) return 0;
        return (int) importFluid(amount, simulate);
    }

    private long importFluid(int pushed, boolean simulate) {
        boolean retry = undeliveredFluid > 0;
        if (!isValid() || (!retry && pushed == 0 && receiverEntries.size() < 2)) return 0;
        committingExternal = true;
        PipeSupply supply = pipeSupply;
        if (supply == null) pipeSupply = supply = new PipeSupply();
        try {
            if (pushed > 0 && !providerEntries.isEmpty() && hasLiveSupply()) return 0;
            long received = supply.transfer(retry ? (int) Math.min(Integer.MAX_VALUE, undeliveredFluid) : pushed, simulate);
            if (retry) undeliveredFluid -= received;
            if (simulate) return received;
            lastAttemptedByPressure[0] += supply.attempted;
            lastTransferredByPressure[0] += received;
            lastProviderUseByPressure[0] += received;
            lastUnaccountedByPressure[0] = 0;
            fluidTracker += received;
            return received;
        } finally {
            supply.clear();
            committingExternal = false;
        }
    }

    private boolean hasLiveSupply() {
        long now = System.currentTimeMillis();
        for (var entry : providerEntries.entrySet()) {
            HbmFluidProvider provider = entry.getKey();
            if (!isExpired(now, entry.getValue()) && isValidProvider(provider)
                    && pressureRange(provider.getProvidingPressureRange(type))[0] == 0
                    && provider.getFluidAvailable(type, 0) > 0 && provider.getProviderSpeed(type, 0) > 0) return true;
        }
        return false;
    }

    // Reuse the existing sided capabilities. No world scans or synthetic tanks.
    // Snapshot before calling either API: even a simulated drain may remove a port.
    private final class PipeSupply implements java.util.function.BiConsumer<HbmFluidReceiver, Long> {
        private ForgeFluidReceiver[] sources = new ForgeFluidReceiver[2];
        private int[] amounts = new int[2];
        private final PriorityGroup[] targets = new PriorityGroup[PRIORITY_COUNT];
        private final it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap<HbmFluidReceiver> accepted =
                new it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap<>();
        private int count;
        private int index;
        private long timestamp;
        private long attempted;

        @Override
        public void accept(HbmFluidReceiver receiver, Long lastSeen) {
            if (isExpired(timestamp, lastSeen)) return;
            if (receiver instanceof ForgeFluidReceiver source) {
                if (!source.isPipeFace()) return;
                if (count == sources.length) {
                    sources = Arrays.copyOf(sources, count * 2);
                    amounts = Arrays.copyOf(amounts, count * 2);
                }
                sources[count++] = source;
                return;
            }
            // A buffer also advertising supply on this net would immediately
            // send imported fluid back to the same Forge storage next tick.
            if (providerEntries.containsKey(receiver) || !isValidReceiver(receiver)) return;
            // A full machine has no demand at 0 PU. Avoid constructing the
            // receiver's pressure-range array until there is work to do.
            long demand = request(receiver);
            if (demand <= 0 || pressureRange(receiver.getReceivingPressureRange(type))[0] != 0) return;
            int priority = receiver.getFluidPriority().ordinal();
            PriorityGroup group = targets[priority];
            if (group == null) targets[priority] = group = new PriorityGroup(2);
            group.add(receiver, demand);
        }

        private long request(HbmFluidReceiver receiver) {
            long demand = receiver.getDemand(type, 0);
            if (demand <= 0) return 0;
            return Math.min(Integer.MAX_VALUE, Math.min(demand, receiver.getReceiverSpeed(type, 0) - accepted.getLong(receiver)));
        }

        long transfer(int pushed, boolean simulate) {
            timestamp = System.currentTimeMillis();
            receiverEntries.forEach(this);
            if (count == 0 && pushed == 0) return 0;
            long demand = 0;
            for (PriorityGroup group : targets) if (group != null) demand += group.demand;
            if (demand == 0) return 0;
            int scanned = 0;
            if (pushed > 0) {
                attempted = Math.min(demand, pushed);
                if (simulate) return attempted;
            }
            while (pushed == 0 && scanned < count && attempted < demand) {
                int limit = (int) Math.min(Integer.MAX_VALUE, demand - attempted);
                int available = sources[scanned].simulateDrain(HbmFluidNet.this, limit);
                amounts[scanned++] = available;
                attempted += available;
            }
            long received = 0;
            for (int p = targets.length - 1; p >= 0 && received < attempted; --p) {
                PriorityGroup group = targets[p];
                if (group == null || group.demand == 0) continue;
                long remaining = group.demand;
                long budget = Math.min(remaining, attempted - received);
                for (int i = 0; i < group.size && budget > 0 && (pushed > 0 || index < scanned); i++) {
                    HbmFluidReceiver receiver = group.receivers[i];
                    // Carry fractional remainders within the priority, so a one-mB
                    // supply can still reach one of several equally hungry inputs.
                    long share = budget >= remaining ? group.amounts[i]
                            : (long) (budget * ((double) group.amounts[i] / remaining));
                    remaining -= group.amounts[i];
                    if (pushed > 0 && share > 0 && isValid() && isSubscribed(receiver) && isValidReceiver(receiver)
                            && !providerEntries.containsKey(receiver)) {
                        long limit = Math.min(share, request(receiver));
                        if (limit <= 0) continue;
                        long moved = limit - Math.max(0, Math.min(limit, receiver.transferFluid(type, 0, limit)));
                        if (moved > 0) accepted.addTo(receiver, moved);
                        received += moved;
                        budget -= moved;
                        continue;
                    }
                    while (share > 0 && index < scanned) {
                        if (amounts[index] == 0) {
                            index++;
                            continue;
                        }
                        if (!isValid() || !isSubscribed(receiver) || !isValidReceiver(receiver)
                                || providerEntries.containsKey(receiver)) break;
                        int limit = (int) Math.min(amounts[index], Math.min(share, request(receiver)));
                        if (limit <= 0) break;
                        int moved = sources[index].drawInto(HbmFluidNet.this, receiver, limit);
                        if (moved > 0) accepted.addTo(receiver, moved);
                        received += moved;
                        budget -= moved;
                        share -= moved;
                        amounts[index] -= moved;
                        if (undeliveredFluid > 0) return received;
                        if (moved < limit || amounts[index] == 0) index++;
                    }
                }
            }
            return received;
        }

        void clear() {
            Arrays.fill(sources, 0, count, null);
            index = count = 0;
            attempted = 0;
            for (PriorityGroup group : targets) {
                if (group == null) continue;
                Arrays.fill(group.receivers, 0, group.size, null);
                group.size = 0;
                group.demand = 0;
            }
        }
    }

    private void reserveSupply(PressureGroup group, ForgeFluidReceiver.PendingOutputs pending) {
        if (group.providers == null) {
            pending.hold(group.firstProvider);
            group.available = remainingSupply(group.firstProvider, group.available);
            return;
        }
        int kept = 0;
        for (int i = 0, count = group.providers.size(); i < count; i++) {
            ProviderEntry entry = group.providers.get(i);
            pending.hold(entry.provider);
            long available = remainingSupply(entry.provider, entry.amount);
            group.available -= entry.amount - available;
            // An invalidated provider must not receive a random rounding debit.
            if (available == 0L && (entry.amount > 0L || !providerEntries.containsKey(entry.provider)
                    || !isValidProvider(entry.provider))) continue;
            if (available != entry.amount || kept != i) {
                group.providers.set(kept, available == entry.amount ? entry : new ProviderEntry(entry.provider, available));
            }
            kept++;
        }
        if (kept < group.providers.size()) {
            group.providers.subList(kept, group.providers.size()).clear();
        }
    }

    private long remainingSupply(HbmFluidProvider provider, long original) {
        if (original <= 0L || !providerEntries.containsKey(provider) || !isValidProvider(provider)) {
            return 0L;
        }
        return Math.min(original, Math.max(0L,
                Math.min(provider.getFluidAvailable(type, 0), provider.getProviderSpeed(type, 0))));
    }

    private long settle(PressureGroup[] groups) {
        long transferred = 0L;
        for (int pressure = 0; pressure < groups.length; pressure++) {
            PressureGroup group = groups[pressure];
            if (group == null || group.available <= 0L || group.totalDemand <= 0L) {
                continue;
            }
            long attempted = Math.min(group.available, group.totalDemand);
            lastAttemptedByPressure[pressure] = attempted;
            group.received = distributePressure(group, pressure, attempted);
            lastTransferredByPressure[pressure] = group.received;
            transferred += group.received;
        }
        if (groups[0] != null && groups[0].forgeInputs != null) {
            // Never hold onto a tile/capability between settlements. A nested
            // update cannot borrow these arrays until this transfer is complete.
            spareInputs = groups[0].forgeInputs;
            Arrays.fill(spareInputs.inputs, null);
        }

        // FluidNetMK2 completes every pressure's receiver pass before debiting
        // any provider, then settles all proportional debits before rounding.
        for (int pressure = 0; pressure < groups.length; pressure++) {
            PressureGroup group = groups[pressure];
            if (group != null) {
                group.leftover = removeFromProviders(group, pressure);
            }
        }
        for (int pressure = 0; pressure < groups.length; pressure++) {
            PressureGroup group = groups[pressure];
            long unaccounted = group == null ? 0L : removeProviderRemainder(group, pressure);
            lastProviderUseByPressure[pressure] = group == null ? 0L : group.received - unaccounted;
            lastUnaccountedByPressure[pressure] = Math.max(0L, unaccounted);
        }

        fluidTracker += transferred;
        return transferred;
    }

    private PressureGroup[] collectProviders(long timestamp) {
        PressureGroup[] groups = new PressureGroup[PRESSURE_COUNT];
        var pending = ForgeFluidReceiver.pendingOutputs();
        Iterator<Map.Entry<HbmFluidProvider, Long>> iterator = providerEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<HbmFluidProvider, Long> entry = iterator.next();
            if (isExpired(timestamp, entry.getValue()) || !isValidProvider(entry.getKey())) {
                iterator.remove();
                continue;
            }
            HbmFluidProvider provider = entry.getKey();
            // A callback from another output must not spend its outstanding
            // debit. Keep the subscription so the next pass can use it.
            if (pending.contains(provider)) continue;
            int[] range = pressureRange(provider.getProvidingPressureRange(type));
            for (int pressure = range[0], high = range[1]; pressure <= high; pressure++) {
                long available = Math.min(Math.max(0L, provider.getFluidAvailable(type, pressure)),
                        Math.max(0L, provider.getProviderSpeed(type, pressure)));
                PressureGroup group = groups[pressure];
                if (group == null) {
                    groups[pressure] = group = new PressureGroup(pressure == 0);
                }
                group.addProvider(provider, available);
            }
        }
        return groups;
    }

    private void collectReceivers(long timestamp, PressureGroup[] groups) {
        int receiverCount = receiverEntries.size();
        PressureGroup standard = groups[0];
        boolean hasSupply = standard != null && standard.available > 0L;
        if (hasSupply && forgeInputsOnly && receiverCount > 1) {
            ForgeInputs snapshot = spareInputs;
            spareInputs = null;
            if (snapshot == null || snapshot.inputs.length != receiverCount) {
                snapshot = new ForgeInputs(receiverCount, timeoutMs);
            }
            snapshot.timestamp = timestamp;
            snapshot.size = 0;
            receiverEntries.forEach(snapshot);
            if (snapshot.size == receiverCount) {
                standard.forgeInputs = snapshot;
                standard.totalDemand = snapshot.simulate(this);
                return;
            }
            // A mixed or expired subscription still follows the full MK2 path.
        }
        PriorityGroup forgePriority = null;
        boolean onlyExternal = true;
        Iterator<Map.Entry<HbmFluidReceiver, Long>> iterator = receiverEntries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<HbmFluidReceiver, Long> entry = iterator.next();
            if (isExpired(timestamp, entry.getValue())) {
                iterator.remove();
                continue;
            }
            HbmFluidReceiver receiver = entry.getKey();
            if (receiver instanceof ForgeFluidReceiver external) {
                if (hasSupply && receiverCount > 1) {
                    // A Forge simulation may reconfigure a neighbour and retire several
                    // faces. Finish traversing the live map before invoking any of them.
                    if (forgePriority == null) {
                        forgePriority = standard.priority(external.getFluidPriority(), receiverCount);
                        standard.mixedExternal = true;
                    }
                    // NORMAL at 0 PU always reserves space for all subscribers.
                    forgePriority.receivers[forgePriority.size++] = external;
                } else if (!isValidReceiver(external)) {
                    iterator.remove();
                } else if (hasSupply) {
                    // A lone sink never shares a budget. Avoid simulating an unbounded
                    // fill on virtual storage, and reuse this offer for its commit.
                    standard.offer = external.simulate(standard.available);
                    standard.totalDemand = standard.offer.getAmount();
                    standard.singleReceiver = external;
                }
                continue;
            }
            if (!isValidReceiver(receiver)) {
                iterator.remove();
                continue;
            }
            onlyExternal = false;
            int[] range = pressureRange(receiver.getReceivingPressureRange(type));
            HbmEnergyReceiver.ConnectionPriority priority = receiver.getFluidPriority();
            for (int pressure = range[0], high = range[1]; pressure <= high; pressure++) {
                long demand = Math.min(Math.max(0L, receiver.getDemand(type, pressure)),
                        Math.max(0L, receiver.getReceiverSpeed(type, pressure)));
                PressureGroup group = groups[pressure];
                if (group != null && group.available > 0L) {
                    if (receiverCount == 1) {
                        group.singleReceiver = receiver;
                    } else {
                        group.priority(priority, receiverCount).add(receiver, demand);
                    }
                    group.totalDemand += demand;
                }
            }
        }
        // The last native subscriber may have left or timed out. The next update
        // can use the flat Forge snapshot again without waiting for an empty net.
        forgeInputsOnly = onlyExternal;
        if (forgePriority != null) {
            // The common priority snapshot preserves native and Forge delivery order.
            // Each face is checked after any preceding simulation has run.
            long additionalDemand = 0L;
            HbmFluidReceiver[] receivers = forgePriority.receivers;
            long[] amounts = forgePriority.amounts;
            for (int i = 0, size = forgePriority.size; i < size; i++) {
                if (receivers[i] instanceof ForgeFluidReceiver external) {
                    if (!isValidReceiver(external)) {
                        removeReceiver(external);
                        continue;
                    }
                    long demand = external.simulateDemand();
                    amounts[i] = demand;
                    additionalDemand += demand;
                }
            }
            forgePriority.demand += additionalDemand;
            standard.totalDemand += additionalDemand;
        }
    }

    private long distributePressure(PressureGroup group, int pressure, long toTransfer) {
        if (group.forgeInputs != null) {
            return group.forgeInputs.deliver(this, group.totalDemand, toTransfer);
        }
        if (group.singleReceiver instanceof ForgeFluidReceiver external) {
            if (group.offer.getAmount() > toTransfer) {
                group.offer.setAmount((int) toTransfer);
            }
            return external.acceptOffer(this, group.offer);
        }
        if (group.singleReceiver != null) {
            // A sole receiver has weight one. Keep legacy double rounding above 2^53.
            long offer = (long) (double) toTransfer;
            return offer - group.singleReceiver.transferFluid(type, pressure, offer);
        }
        long used = 0L;
        for (int i = PRIORITY_COUNT - 1; i >= 0 && toTransfer > 0L; i--) {
            PriorityGroup priority = group.priorities[i];
            if (priority == null || priority.demand <= 0L) {
                continue;
            }

            long priorityDemand = priority.demand;
            long priorityBudget = Math.min(priorityDemand, toTransfer);
            HbmFluidReceiver[] receivers = priority.receivers;
            long[] amounts = priority.amounts;
            // Tanks with the same filter, capacity or transfer limit often report
            // identical demand. Compute their share once within this priority pass.
            long lastForgeDemand = -1L;
            int lastForgeShare = 0;
            for (int index = 0, size = priority.size; index < size; index++) {
                HbmFluidReceiver receiver = receivers[index];
                long demand = amounts[index];
                // A Forge offer is already expressed in whole mB. With enough supply,
                // avoid losing the final mB to double rounding (e.g. 13 / 23 * 23).
                if (receiver instanceof ForgeFluidReceiver external) {
                    if (demand != lastForgeDemand) {
                        lastForgeDemand = demand;
                        lastForgeShare = priorityBudget == priorityDemand ? (int) demand
                                : (int) (priorityBudget * ((double) demand / priorityDemand));
                    }
                    used += external.acceptShare(this, lastForgeShare);
                } else {
                    long toSend = (long) Math.max(priorityBudget * ((double) demand / priorityDemand), 0D);
                    used += toSend - receiver.transferFluid(type, pressure, toSend);
                }
            }

            toTransfer -= used;
        }
        return used;
    }

    private long removeFromProviders(PressureGroup group, int pressure) {
        if (group.providers == null) {
            // Preserve both the zero-amount callback and MK2's double conversion.
            long toUse = (long) Math.max((double) group.received, 0D);
            group.firstProvider.useUpFluid(type, pressure, toUse);
            return group.received - toUse;
        }
        long leftover = group.received;
        for (ProviderEntry entry : group.providers) {
            double weight = group.available > 0L ? (double) entry.amount / group.available : 0D;
            long toUse = (long) Math.max(group.received * weight, 0D);
            entry.provider.useUpFluid(type, pressure, toUse);
            leftover -= toUse;
        }
        return leftover;
    }

    private long removeProviderRemainder(PressureGroup group, int pressure) {
        long leftover = group.leftover;
        int iterationsLeft = 100;
        while (iterationsLeft > 0 && leftover > 0L) {
            iterationsLeft--;
            // Even a single provider consumes a random draw for a rounding remainder.
            int index = rand.nextInt(group.providers == null ? 1 : group.providers.size());
            HbmFluidProvider provider = group.providers == null ? group.firstProvider : group.providers.get(index).provider;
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
        return receiver instanceof ForgeFluidReceiver input ? input.isLoaded(this) : isValidSubscriber(receiver);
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
        if (range[0] >= 0 && range[0] <= range[1] && range[1] < PRESSURE_COUNT) {
            return range;
        }
        int low = HbmFluidTank.clampPressure(Math.min(range[0], range[1]));
        int high = HbmFluidTank.clampPressure(Math.max(range[0], range[1]));
        return new int[] {low, high};
    }

    private record ProviderEntry(HbmFluidProvider provider, long amount) {}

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

    // Per-update snapshots stay local so callbacks may inspect or change subscriptions.
    // Allocate only pressures and priorities participating in this transfer.
    private static final class PressureGroup {
        HbmFluidProvider firstProvider;
        List<ProviderEntry> providers;
        PriorityGroup[] priorities;
        HbmFluidReceiver singleReceiver;
        ForgeInputs forgeInputs;
        FluidStack offer;
        long available;
        long totalDemand;
        long received;
        long leftover;
        final boolean standardPressure;
        boolean mixedExternal;

        PressureGroup(boolean standardPressure) {
            this.standardPressure = standardPressure;
        }

        boolean hasExternalInputs() {
            return mixedExternal || forgeInputs != null || singleReceiver instanceof ForgeFluidReceiver;
        }

        void addProvider(HbmFluidProvider provider, long amount) {
            if (firstProvider == null) {
                firstProvider = provider;
            } else {
                if (providers == null) {
                    providers = new ArrayList<>(2);
                    providers.add(new ProviderEntry(firstProvider, available));
                }
                providers.add(new ProviderEntry(provider, amount));
            }
            available += amount;
        }

        PriorityGroup priority(HbmEnergyReceiver.ConnectionPriority priority, int receiverCount) {
            if (priorities == null) {
                priorities = new PriorityGroup[PRIORITY_COUNT];
            }
            int index = priority.ordinal();
            PriorityGroup group = priorities[index];
            if (group == null) {
                // A mixed network can have up to six pressures and five priorities.
                // Reserve the full array once, for the common standard-pressure group.
                priorities[index] = group = new PriorityGroup(priority == HbmEnergyReceiver.ConnectionPriority.NORMAL
                        && standardPressure ? receiverCount : Math.min(8, receiverCount));
            }
            return group;
        }
    }

    /** Standard pressure and NORMAL priority only. No callbacks inside the map traversal. */
    private static final class ForgeInputs implements java.util.function.BiConsumer<HbmFluidReceiver, Long> {
        private final ForgeFluidReceiver[] inputs;
        private final int[] amounts;
        private long timestamp;
        private final long timeout;
        private int size;
        private HbmFluidForgeMappings.ExportTemplate prototype;
        private int revision;

        ForgeInputs(int count, long timeout) {
            inputs = new ForgeFluidReceiver[count];
            amounts = new int[count];
            this.timeout = timeout;
        }

        @Override
        public void accept(HbmFluidReceiver receiver, Long lastSeen) {
            if (receiver instanceof ForgeFluidReceiver input && (timeout == 0L || timestamp - lastSeen <= timeout)) {
                inputs[size++] = input;
            }
        }

        long simulate(HbmFluidNet net) {
            long demand = 0L;
            for (int i = 0; i < inputs.length; i++) {
                ForgeFluidReceiver input = inputs[i];
                if (input.isLoaded(net)) {
                    int amount = input.simulateDemand();
                    amounts[i] = amount;
                    demand += amount;
                } else {
                    amounts[i] = 0;
                    net.removeReceiver(input);
                }
            }
            return demand;
        }

        long deliver(HbmFluidNet net, long demand, long budget) {
            if (prototype == null || revision != HbmFluidForgeMappings.exportRevision()) {
                var template = HbmFluidForgeMappings.exportTemplate(net.type);
                if (template == null) return 0L;
                prototype = template.duplicate();
                revision = HbmFluidForgeMappings.exportRevision();
            }
            // This batch is single-fluid. Size one private prototype for each
            // successive share, then hand every handler an independent copy.
            var offer = prototype;
            int last = -1;
            // Each offer is bounded by one simulated Forge fill (int).
            // Only the network totals and transfer budget need 64 bits.
            int share = 0;
            long used = 0L;
            for (int i = 0; i < inputs.length; i++) {
                int amount = amounts[i];
                if (amount == 0) continue;
                if (last != amount) {
                    last = amount;
                    share = budget == demand ? amount : (int) (budget * ((double) amount / demand));
                    if (share > 0) offer.setAmount(share);
                }
                if (share > 0) used += inputs[i].acceptShare(net, offer, share);
            }
            return used;
        }
    }

    private static final class PriorityGroup {
        // One flat snapshot per active priority, with no boxed amount or allocation per face.
        HbmFluidReceiver[] receivers;
        long[] amounts;
        int size;
        long demand;

        PriorityGroup(int receiverCount) {
            receivers = new HbmFluidReceiver[receiverCount];
            amounts = new long[receiverCount];
        }

        void add(HbmFluidReceiver receiver, long amount) {
            if (size == receivers.length) {
                receivers = Arrays.copyOf(receivers, size * 2);
                amounts = Arrays.copyOf(amounts, size * 2);
            }
            receivers[size] = receiver;
            amounts[size++] = amount;
            demand += amount;
        }
    }
}
