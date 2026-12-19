package com.hbm.ntm.energy;

import com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.function.BiConsumer;
import net.minecraftforge.energy.IEnergyStorage;

/** One reusable settlement per cable network with external supply. No FE is stored in a cable. */
final class CableEnergyExchange implements BiConsumer<HbmEnergyReceiver, Long> {
    private final HbmPowerNet net;
    private final IdentityHashMap<ForgeEnergyReceiver, Long> sources = new IdentityHashMap<>(2);
    private final Reference2LongOpenHashMap<HbmEnergyReceiver> accepted = new Reference2LongOpenHashMap<>();
    private final Tier[] tiers = new Tier[ConnectionPriority.values().length];
    private ForgeEnergyReceiver[] faces = new ForgeEnergyReceiver[2];
    private long[] tokens = new long[2];
    private int size;
    private long now;
    private long requested;
    private ForgeEnergyReceiver soleSource;
    private long soleSeen;

    CableEnergyExchange(HbmPowerNet net) {
        this.net = net;
    }

    void attach(ForgeEnergyReceiver source) {
        long seen = System.currentTimeMillis();
        sources.put(source, seen);
        soleSource = sources.size() == 1 ? source : null;
        soleSeen = seen;
    }

    void detach(ForgeEnergyReceiver source) {
        sources.remove(source);
        if (soleSource == source) soleSource = null;
    }

    void merge(CableEnergyExchange other) {
        sources.putAll(other.sources);
        soleSource = null;
    }

    boolean beginPass() {
        accepted.clear();
        return !sources.isEmpty();
    }

    private long demand(HbmEnergyReceiver receiver) {
        long space = receiver.getMaxPower() - receiver.getPower();
        if (space <= 0) return 0;
        return Math.min(space, receiver.getReceiverSpeed() - accepted.getLong(receiver));
    }

    @Override
    public void accept(HbmEnergyReceiver receiver, Long seen) {
        // External storages are never sinks for imported energy. A buffer
        // advertising itself on this same network must not cycle its contents.
        if (receiver instanceof ForgeEnergyReceiver || net.isExpired(now, seen)
                || net.providerEntries.containsKey(receiver) || !net.isValidReceiver(receiver)) return;
        long amount = Math.min(Integer.MAX_VALUE, demand(receiver));
        if (amount <= 0) return;
        int priority = receiver.getPriority().ordinal();
        Tier tier = tiers[priority];
        if (tier == null) tiers[priority] = tier = new Tier();
        tier.add(receiver, amount);
        requested += amount;
    }

    long transfer(int pushed, boolean simulate) {
        now = System.currentTimeMillis();
        if (net.receiverEntries.size() == 1 && (pushed > 0 || soleSource != null)) {
            return transferSingle(pushed, simulate);
        }
        try {
            net.receiverEntries.forEach(this);
            if (requested == 0) return 0;
            boolean pull = pushed == 0;
            long available = pull ? probe() : Math.min(pushed, requested);
            if (simulate || available == 0) return available;
            long moved = 0;
            int index = 0;
            for (int p = tiers.length - 1; p >= 0 && moved < available; --p) {
                Tier tier = tiers[p];
                if (tier == null) continue;
                long remaining = tier.demand;
                long budget = Math.min(remaining, available - moved);
                for (int i = 0; i < tier.count && budget > 0; i++) {
                    HbmEnergyReceiver receiver = tier.receivers[i];
                    long share = budget >= remaining ? tier.amounts[i]
                            : (long) (budget * ((double) tier.amounts[i] / remaining));
                    remaining -= tier.amounts[i];
                    while (share > 0 && (!pull || index < size)) {
                        if (!live(receiver)) break;
                        int limit = (int) Math.min(share, Math.max(0L, demand(receiver)));
                        if (limit <= 0) break;
                        int used;
                        if (pull) {
                            long token = tokens[index];
                            int offer = Math.min(limit, (int) token);
                            used = extract(faces[index], token, receiver, offer);
                            if (used < offer || used == (int) token) index++;
                            else tokens[index] -= used;
                        } else {
                            used = deliver(receiver, limit);
                        }
                        if (used > 0) accepted.addTo(receiver, used);
                        budget -= used;
                        share -= used;
                        moved += used;
                        if (!pull) break;
                    }
                }
            }
            return moved;
        } finally {
            requested = 0;
            Arrays.fill(faces, 0, size, null);
            size = 0;
            for (Tier tier : tiers) if (tier != null) tier.clear();
        }
    }

    // A single load needs neither priority buckets nor a source snapshot.
    // Keep the same simulation, revalidation and refund rules as the grouped path.
    private HbmEnergyReceiver single;
    private long singleSeen;
    private final BiConsumer<HbmEnergyReceiver, Long> selectSingle = (receiver, seen) -> {
        single = receiver;
        singleSeen = seen;
    };

    private int transferSingle(int pushed, boolean simulate) {
        // HashMap.forEach reuses the selector even on cold, rarely active cables.
        net.receiverEntries.forEach(selectSingle);
        HbmEnergyReceiver receiver = single;
        single = null;
        if (receiver instanceof ForgeEnergyReceiver || net.isExpired(now, singleSeen)
                || net.providerEntries.containsKey(receiver) || !net.isValidReceiver(receiver)) return 0;
        int limit = HbmEnergyUtil.toForgeInt(demand(receiver));
        if (limit == 0) return 0;
        int used;
        if (pushed > 0) {
            int amount = Math.min(pushed, limit);
            if (simulate) return amount;
            used = deliver(receiver, amount);
        } else {
            ForgeEnergyReceiver face = soleSource;
            if (face == null || net.isExpired(now, soleSeen)) return 0;
            long token = face.simulateExtraction(net, limit);
            if ((int) token <= 0 || face != soleSource || !live(receiver)) return 0;
            int offer = Math.min((int) token, HbmEnergyUtil.toForgeInt(demand(receiver)));
            if (offer == 0) return 0;
            used = extract(face, token, receiver, offer);
        }
        if (used > 0) accepted.addTo(receiver, used);
        return used;
    }

    private int snapshotSize;
    private final BiConsumer<ForgeEnergyReceiver, Long> snapshot = this::snapshotSource;

    private void snapshotSource(ForgeEnergyReceiver face, Long seen) {
        if (net.isExpired(now, seen)) return;
        if (snapshotSize == faces.length) {
            faces = Arrays.copyOf(faces, snapshotSize * 2);
            tokens = Arrays.copyOf(tokens, snapshotSize * 2);
        }
        faces[snapshotSize++] = face;
    }

    private long probe() {
        // A Forge simulation can detach any face or replace its capability.
        snapshotSize = 0;
        sources.forEach(snapshot);
        int count = snapshotSize;
        if (count < sources.size()) sources.values().removeIf(seen -> net.isExpired(now, seen));
        long total = 0;
        for (int i = 0; i < count; i++) {
            ForgeEnergyReceiver face = faces[i];
            faces[i] = null;
            if (total >= requested) continue;
            long token = face.simulateExtraction(net, HbmEnergyUtil.toForgeInt(requested - total));
            if ((int) token > 0) {
                faces[size] = face;
                tokens[size++] = token;
                total += (int) token;
            }
        }
        return total;
    }

    private boolean live(HbmEnergyReceiver receiver) {
        return net.isValid() && net.isSubscribed(receiver) && !net.providerEntries.containsKey(receiver)
                && net.isValidReceiver(receiver);
    }

    private int extract(ForgeEnergyReceiver face, long token, HbmEnergyReceiver receiver, int offer) {
        if (face != soleSource && !sources.containsKey(face)) return 0;
        IEnergyStorage source = face.extractionView(net, token);
        if (source == null) return 0;
        int extracted = source.extractEnergy(offer, false);
        if (extracted <= 0) return 0;
        int used = live(receiver) ? deliver(receiver, Math.min(extracted, offer)) : 0;
        if (extracted > used) {
            int refund = extracted - used;
            int returned = source.canReceive() ? Math.max(0, source.receiveEnergy(refund, false)) : 0;
            if (returned < refund) {
                net.deferExtractedEnergy(refund - returned);
                // Do not accumulate more outstanding debits on a rejecting load.
                Arrays.fill(faces, 0, size, null);
                size = 0;
            }
        }
        return used;
    }

    private static int deliver(HbmEnergyReceiver receiver, int amount) {
        return amount - (int) Math.max(0, Math.min(amount, receiver.transferPower(amount)));
    }

    private static final class Tier {
        HbmEnergyReceiver[] receivers = new HbmEnergyReceiver[2];
        long[] amounts = new long[2];
        int count;
        long demand;

        void add(HbmEnergyReceiver receiver, long amount) {
            if (count == receivers.length) {
                receivers = Arrays.copyOf(receivers, count * 2);
                amounts = Arrays.copyOf(amounts, count * 2);
            }
            receivers[count] = receiver;
            amounts[count++] = amount;
            demand += amount;
        }

        void clear() {
            Arrays.fill(receivers, 0, count, null);
            count = 0;
            demand = 0;
        }
    }
}
