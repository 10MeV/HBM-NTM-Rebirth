package com.hbm.ntm.client.screen;

import com.hbm.ntm.api.redstoneoverradio.AutocalGraph;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Kind;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Node;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Client-side working copy. Edits never touch the running machine. */
final class AutocalDraft {
    private record Snapshot(AutocalGraph graph, int selected) {}
    private final ArrayDeque<Snapshot> undo = new ArrayDeque<>();
    private final List<Node> nodes = new ArrayList<>();
    private AutocalGraph initial;
    int selected;
    int panX, panY;

    AutocalDraft(AutocalGraph graph) {
        initial = graph == null ? AutocalGraph.example() : graph;
        nodes.addAll(initial.nodes());
    }

    int size() { return nodes.size(); }
    Node get(int index) { return nodes.get(index); }
    Node current() { return selected < 0 ? null : get(selected); }
    AutocalGraph graph() { return new AutocalGraph(nodes); }
    boolean changed() { return !nodes.equals(initial.nodes()); }
    void saved(AutocalGraph graph) { initial = graph; }

    void checkpoint() {
        if (undo.size() >= 64) undo.removeFirst();
        undo.addLast(new Snapshot(graph(), selected));
    }

    void undo() {
        if (undo.isEmpty()) return;
        Snapshot last = undo.removeLast();
        nodes.clear();
        nodes.addAll(last.graph.nodes());
        selected = last.selected;
        reveal();
    }

    void loadExample() {
        reset(true);
        initial = graph();
    }

    void reset(boolean example) {
        checkpoint();
        nodes.clear();
        if (example) nodes.addAll(AutocalGraph.example().nodes());
        selected = example ? 0 : -1;
        panX = panY = 0;
    }

    void replace(Node value) {
        nodes.set(selected, value);
    }

    void remove() {
        if (selected < 0) return;
        checkpoint();
        nodes.remove(selected);
        nodes.replaceAll(node -> node.removed(selected));
        selected = Math.min(selected, size() - 1);
        reveal();
    }

    void add(Kind kind) {
        if (size() >= AutocalGraph.LIMIT) return;
        checkpoint();
        // Prefer a free position in the visible viewport, then expand below.
        for (int y = 10; y < 496; y += 36) {
            for (int x = 12; x < 230; x += 100) {
                Node candidate = kind.create(Math.max(-4096, Math.min(3800, -panX)) + x,
                        Math.max(-4096, Math.min(3600, -panY)) + y);
                if (nodes.stream().anyMatch(n -> Math.abs(n.x() - candidate.x()) < 78
                        && Math.abs(n.y() - candidate.y()) < 32)) continue;
                selected = nodes.size();
                nodes.add(candidate);
                reveal();
                return;
            }
        }
    }

    void reveal() {
        if (current() == null) return;
        int x = current().x() + panX, y = current().y() + panY;
        if (x < 5 || x > 225 || y < 4 || y > 90) {
            panX = 115 - current().x();
            panY = 47 - current().y();
        }
    }

    void home() {
        panX = panY = 0;
        selected = nodes.isEmpty() ? -1 : 0;
        reveal();
    }
}
