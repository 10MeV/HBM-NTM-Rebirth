package com.hbm.ntm.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Compares delivered client state with an unfiltered every-tick sender. No game runtime required. */
public final class HbmRecipientSnapshotStateTest {
    private record Snapshot(int warhead, int fuselage, int fins, int thruster) {
    }

    private static final class Client {
        private Snapshot legacy;
        private Snapshot optimized;
        private boolean inRange;
        private int packets;
    }

    public static void main(String[] args) {
        stablePreview();
        transitionsAndReceiverLifecycle();
        failedSendRetries();
        equalRecipientsStayIndependent();
        randomizedTimelines();
        System.out.println("PASS: static preview, same-tick transitions, empty state, late join, range reentry,"
                + " chunk reload, reconnect, equal entity IDs, clear/load, failed send,"
                + " 100 x 10000 randomized state comparisons");
    }

    private static void stablePreview() {
        HbmRecipientSnapshotState<Client, Snapshot> state = new HbmRecipientSnapshotState<>();
        Client client = new Client();
        client.inRange = true;
        Snapshot snapshot = new Snapshot(1, 2, 3, 4);
        for (int tick = 0; tick < 1200; tick++) {
            deliver(state, List.of(client), snapshot);
        }
        check(client.packets == 1, "stable preview should send once instead of 1200 times");
    }

    private static void transitionsAndReceiverLifecycle() {
        HbmRecipientSnapshotState<Client, Snapshot> state = new HbmRecipientSnapshotState<>();
        Client first = new Client();
        Client late = new Client();
        first.inRange = true;
        List<Client> clients = new ArrayList<>(List.of(first, late));
        Snapshot full = new Snapshot(1, 2, 3, 4);
        Snapshot empty = new Snapshot(0, 0, 0, 0);
        deliver(state, clients, full);
        late.inRange = true;
        deliver(state, clients, full);
        check(late.packets == 1 && first.packets == 1, "late join must not depend on a global snapshot");
        deliver(state, clients, empty);
        deliver(state, clients, full);
        check(first.packets == 3, "both same-tick transitions, including removal, must arrive");
        first.inRange = false;
        deliver(state, clients, full);
        first.inRange = true;
        deliver(state, clients, full);
        check(first.packets == 4, "range reentry must immediately receive an unchanged snapshot");
        first.legacy = first.optimized = null;
        state.forget(first); // ChunkWatch after recreating the receiver.
        deliver(state, clients, full);
        check(first.packets == 5, "chunk reload must not be suppressed by an old recipient record");
        Client reconnected = new Client();
        reconnected.inRange = true;
        clients.set(0, reconnected);
        deliver(state, clients, full);
        check(reconnected.packets == 1, "a new connection must receive the snapshot immediately");
        state.clear(); // Machine load/removal.
        deliver(state, clients, full);
        check(reconnected.packets == 2, "machine lifecycle must reset recipient state");
    }

    private static void failedSendRetries() {
        HbmRecipientSnapshotState<Client, Snapshot> state = new HbmRecipientSnapshotState<>();
        Client client = new Client();
        Snapshot snapshot = new Snapshot(0, 0, 0, 0);
        try {
            state.sendIfChanged(client, snapshot, value -> { throw new IllegalStateException("send failed"); });
            throw new AssertionError("expected send failure");
        } catch (IllegalStateException expected) {
            check(state.sendIfChanged(client, snapshot, value -> client.optimized = value),
                    "a failed sender must not mark a snapshot as delivered");
        }
    }

    private static void randomizedTimelines() {
        for (int seed = 0; seed < 100; seed++) {
            Random random = new Random(seed);
            HbmRecipientSnapshotState<Client, Snapshot> state = new HbmRecipientSnapshotState<>();
            List<Client> clients = new ArrayList<>();
            for (int index = 0; index < 8; index++) {
                clients.add(new Client());
            }
            Snapshot snapshot = new Snapshot(0, 0, 0, 0);
            for (int tick = 0; tick < 10_000; tick++) {
                Client client = clients.get(random.nextInt(clients.size()));
                switch (random.nextInt(12)) {
                    case 0 -> client.inRange = !client.inRange;
                    case 1 -> { // Chunk reload even without ever leaving the network range.
                        client.legacy = client.optimized = null;
                        state.forget(client);
                    }
                    case 2 -> { // Disconnect/reconnect or dimension replacement.
                        state.forget(client);
                        clients.set(clients.indexOf(client), new Client());
                    }
                    case 3 -> state.clear();
                    case 4 -> snapshot = new Snapshot(random.nextInt(3), random.nextInt(3),
                            random.nextInt(3), random.nextInt(3));
                    default -> { }
                }
                deliver(state, clients, snapshot);
            }
        }
    }

    private static void equalRecipientsStayIndependent() {
        record Recipient(int entityId) { }
        HbmRecipientSnapshotState<Recipient, Snapshot> state = new HbmRecipientSnapshotState<>();
        Recipient oldPlayer = new Recipient(10);
        Recipient replacementPlayer = new Recipient(10);
        Snapshot snapshot = new Snapshot(0, 0, 0, 0);
        check(state.sendIfChanged(oldPlayer, snapshot, value -> { }), "original player must receive initial state");
        check(state.sendIfChanged(replacementPlayer, snapshot, value -> { }),
                "replacement player with the same entity ID must receive independent initial state");
        state.forget(oldPlayer);
        check(!state.sendIfChanged(replacementPlayer, snapshot, value -> { }),
                "forgetting an equal old player must not erase the current player's delivery record");
    }

    private static void deliver(HbmRecipientSnapshotState<Client, Snapshot> state, List<Client> clients,
                                Snapshot snapshot) {
        state.retainRecipients(client -> clients.contains(client) && client.inRange);
        for (Client client : clients) {
            if (client.inRange) {
                client.legacy = snapshot;
                state.sendIfChanged(client, snapshot, value -> {
                    client.optimized = value;
                    client.packets++;
                });
                check(client.legacy.equals(client.optimized), "client state differs from every-tick broadcasting");
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
