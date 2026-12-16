package com.hbm.ntm.uninos.networkproviders;

import com.hbm.ntm.uninos.HbmSubscribableNodeNet;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;

public class PlasmaNetwork extends HbmSubscribableNodeNet<Object, Object, PlasmaNode> {
    /** Only the first active subscriber on each torus outlet counts towards its output fraction. */
    @Nullable
    public Object firstLiveReceiver() {
        if (!receiverEntries.isEmpty()) {
            for (Object receiver : receiverEntries.keySet()) {
                if (isValidSubscriber(receiver)) {
                    return receiver;
                }
            }
        }
        return null;
    }

    /** Leave the passive network's subscriptions intact, but skip unloaded machines for this delivery. */
    public List<Object> liveReceivers() {
        if (receiverEntries.isEmpty()) {
            return List.of();
        }
        if (receiverEntries.size() == 1) {
            Object receiver = firstLiveReceiver();
            return receiver == null ? List.of() : List.of(receiver);
        }
        // Delivery callbacks can change subscriptions, so take a snapshot before invoking them.
        List<Object> receivers = new ArrayList<>(receiverEntries.size());
        for (Object receiver : receiverEntries.keySet()) {
            if (isValidSubscriber(receiver)) {
                receivers.add(receiver);
            }
        }
        return receivers;
    }

    @Override
    protected void pruneStale(long timestamp) {
        // Legacy PlasmaNetwork#update is deliberately empty.
    }
}
