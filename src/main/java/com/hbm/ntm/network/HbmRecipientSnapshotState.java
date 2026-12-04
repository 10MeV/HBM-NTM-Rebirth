package com.hbm.ntm.network;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Last successfully sent immutable state per recipient. Only suitable for
 * replacement snapshots, never events, animation triggers or keep-alives.
 * Callers must forget recipients when their client receiver is recreated.
 * Confined to the server thread. Callers must prune departed recipients and
 * clear the state on owner removal; recipient equality is deliberately ignored.
 */
public final class HbmRecipientSnapshotState<R, S> {
    // Entity.equals compares numeric entity IDs, which can survive respawn.
    // A replacement ServerPlayer must always have independent delivery state.
    private final Map<R, S> sent = new IdentityHashMap<>();

    public boolean sendIfChanged(R recipient, S snapshot, Consumer<S> sender) {
        Objects.requireNonNull(recipient);
        Objects.requireNonNull(snapshot);
        if (snapshot.equals(sent.get(recipient))) {
            return false;
        }
        sender.accept(snapshot);
        // A failed send must not suppress the next attempt.
        sent.put(recipient, snapshot);
        return true;
    }

    public void retainRecipients(Predicate<R> eligible) {
        sent.keySet().removeIf(recipient -> !eligible.test(recipient));
    }

    public void forget(R recipient) {
        sent.remove(recipient);
    }

    public void clear() {
        sent.clear();
    }
}
