package com.hbm.ntm.api.redstoneoverradio;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** A stored visual program. Edges use list indices. Node zero starts each cycle. */
public record AutocalGraph(List<Node> nodes) {
    public static final int LIMIT = 32;
    public static final String KEY = "autocalGraph";
    public static final String[] COMPARISONS = {">", ">=", "<", "<=", "=", "!="};
    public static final String[] OPERATIONS = {"+", "-", "*", "/", "%"};
    // MS-ES1 puts the constant on the LEFT of the comparison.
    private static final String[] TEST = {"ltb", "leb", "gtb", "geb", "eq", "eq"};

    public enum Kind {
        READ, TEST, OUTPUT, MATH, VALUE, SEND, WAIT, STORE, LOAD;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public int modes() {
            return switch (this) {
                case READ -> 2;
                case TEST -> COMPARISONS.length;
                case MATH -> OPERATIONS.length;
                default -> 1;
            };
        }

        public int maxLength() {
            return switch (this) {
                case OUTPUT, READ, SEND -> 15;
                case WAIT -> 0;
                case STORE, LOAD -> 16;
                default -> 48;
            };
        }

        public Node create(int x, int y) {
            String value = switch (this) {
                case READ -> "level";
                case OUTPUT, SEND -> "out";
                case TEST -> "500";
                case MATH -> "1";
                case STORE, LOAD -> "A";
                case VALUE -> "0";
                case WAIT -> "";
            };
            return new Node(this, x, y, 0, value, this == OUTPUT ? "15" : "", -1, -1);
        }
    }

    public record Node(Kind kind, int x, int y, int mode, String a, String b, int next, int no) {
        public Node move(int x, int y) {
            return new Node(kind, Math.max(-4096, Math.min(4096, x)), Math.max(-4096, Math.min(4096, y)),
                    mode, a, b, next, no);
        }
        public Node parameters(int mode, String a, String b) {
            return new Node(kind, x, y, mode, a, b, next, no);
        }
        public Node edge(boolean alternate, int to) {
            return new Node(kind, x, y, mode, a, b, alternate ? next : to, alternate ? to : no);
        }
        public Node removed(int index) {
            return edge(false, shifted(next, index)).edge(true, shifted(no, index));
        }
        private static int shifted(int target, int removed) {
            return target == removed ? -1 : target > removed ? target - 1 : target;
        }
    }

    public AutocalGraph {
        nodes = List.copyOf(nodes);
    }

    public static AutocalGraph example() {
        return new AutocalGraph(List.of(
                Kind.READ.create(15, 49).edge(false, 1),
                Kind.TEST.create(113, 49).edge(false, 2).edge(true, 3),
                Kind.OUTPUT.create(211, 16),
                Kind.OUTPUT.create(211, 82).parameters(0, "out", "0")));
    }

    public record Problem(String key, int index) { }

    public Problem check() {
        int size = nodes.size();
        if (size == 0 || size > LIMIT) return new Problem("size", -1);
        for (int i = 0; i < size; i++) {
            Node n = nodes.get(i);
            if (n.x < -4096 || n.x > 4096 || n.y < -4096 || n.y > 4096 || n.mode < 0 || n.mode >= n.kind.modes()
                    || !safe(n.a, n.kind.maxLength()) || !safe(n.b, 48)
                    || (n.kind == Kind.WAIT ? !n.a.isEmpty() : n.a.isEmpty())
                    || (n.kind == Kind.OUTPUT) != !n.b.isEmpty()) return new Problem("field", i);
            if ((n.kind == Kind.STORE || n.kind == Kind.LOAD) && !n.a.matches("[a-zA-Z0-9_]+"))
                return new Problem("field", i);
            if (n.kind == Kind.MATH || (n.kind == Kind.TEST && n.mode < 4)) {
                if (!n.a.matches("-?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)") || !Double.isFinite(Double.parseDouble(n.a)))
                    return new Problem("number", i);
                if (n.kind == Kind.MATH && n.mode >= 3 && Double.parseDouble(n.a) == 0) return new Problem("zero", i);
            }
            if (n.next < -1 || n.next >= size || n.no < -1 || n.no >= size || (n.kind != Kind.TEST && n.no != -1))
                return new Problem("link", i);
            if (n.kind == Kind.TEST && (n.next < 0 || n.no < 0)) return new Problem("branches", i);
            if (n.next < 0 && n.kind != Kind.OUTPUT && n.kind != Kind.SEND && n.kind != Kind.WAIT)
                return new Problem("link", i);
        }
        byte[] visited = new byte[size];
        int cycle = visit(0, visited);
        if (cycle >= 0) return new Problem("cycle", cycle);
        for (int i = 0; i < size; i++) if (visited[i] == 0) return new Problem("loose", i);
        return null;
    }

    private static boolean safe(String s, int max) {
        return s.length() <= max && s.equals(s.strip()) && s.indexOf('$') < 0 && s.chars().noneMatch(Character::isISOControl);
    }

    // Repetition is implicit at a leaf. Every pass crosses an endtick, even at maximum clock.
    private int visit(int at, byte[] visited) {
        if (at < 0 || visited[at] == 2) return -1;
        if (visited[at] == 1) return at;
        visited[at] = 1;
        int cycle = visit(nodes.get(at).next, visited);
        if (cycle == -1) cycle = visit(nodes.get(at).no, visited);
        visited[at] = 2;
        return cycle;
    }

    public String compile(int maxClock) {
        Problem failure = check();
        if (failure != null) throw new IllegalArgumentException(failure.key);
        List<String> code = new ArrayList<>();
        code.add("clockspeed " + Math.max(1, Math.min(100, maxClock)));
        for (int i = 0; i < nodes.size(); i++) {
            Node n = nodes.get(i);
            code.add("dest node" + i);
            switch (n.kind) {
                case READ -> {
                    // Both listen and poll leave the buffer untouched on a miss.
                    code.add("buffer 0");
                    code.add((n.mode == 0 ? "poll " : "listen ") + n.a);
                }
                case VALUE -> code.add("buffer " + n.a);
                case WAIT -> code.add("endtick");
                case STORE -> code.add("save " + n.a);
                case LOAD -> code.add("load " + n.a);
                case MATH -> code.add("eval ($buffer$)" + OPERATIONS[n.mode] + "(" + n.a + ")");
                case OUTPUT -> {
                    code.add("buffer " + n.b);
                    code.add("send " + n.a);
                }
                case SEND -> code.add("send " + n.a);
                case TEST -> {
                    // Preserve the sampled value for downstream calculations and outputs.
                    code.add("save ~sample");
                    code.add(TEST[n.mode] + " " + n.a);
                    code.add((n.mode == 5 ? "jmpnot " : "jmpif ") + "yes" + i);
                    code.add("load ~sample");
                    code.add("jmp node" + n.no);
                    code.add("dest yes" + i);
                    code.add("load ~sample");
                }
            }
            if (n.next < 0) {
                if (n.kind != Kind.WAIT) code.add("endtick");
                code.add("jmp node0");
            } else if (n.next != i + 1) {
                code.add("jmp node" + n.next);
            }
        }
        return String.join("\n", code);
    }

    public CompoundTag save() {
        CompoundTag graph = new CompoundTag();
        graph.putInt("version", 1);
        ListTag list = new ListTag();
        for (Node n : nodes) {
            CompoundTag tag = new CompoundTag();
            tag.putString("kind", n.kind.name());
            tag.putInt("x", n.x);
            tag.putInt("y", n.y);
            tag.putInt("mode", n.mode);
            tag.putString("a", n.a);
            tag.putString("b", n.b);
            tag.putInt("next", n.next);
            tag.putInt("no", n.no);
            list.add(tag);
        }
        graph.put("nodes", list);
        return graph;
    }

    public static AutocalGraph read(CompoundTag graph) {
        if (graph.getInt("version") != 1) return null;
        ListTag list = graph.getList("nodes", Tag.TAG_COMPOUND);
        if (list.isEmpty() || list.size() > LIMIT) return null;
        List<Node> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            if (!t.contains("next", Tag.TAG_INT) || !t.contains("no", Tag.TAG_INT)
                    || !t.contains("mode", Tag.TAG_INT) || !t.contains("x", Tag.TAG_INT)
                    || !t.contains("y", Tag.TAG_INT) || !t.contains("a", Tag.TAG_STRING)
                    || !t.contains("b", Tag.TAG_STRING)) return null;
            Kind kind;
            try { kind = Kind.valueOf(t.getString("kind")); }
            catch (IllegalArgumentException invalidKind) { return null; }
            result.add(new Node(kind, t.getInt("x"), t.getInt("y"), t.getInt("mode"),
                    t.getString("a"), t.getString("b"), t.getInt("next"), t.getInt("no")));
        }
        AutocalGraph value = new AutocalGraph(result);
        return value.check() == null ? value : null;
    }
}
