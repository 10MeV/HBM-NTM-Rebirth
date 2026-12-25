package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Kind;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Node;
import com.hbm.ntm.api.redstoneoverradio.RTTYAutocalState;
import com.hbm.ntm.api.redstoneoverradio.RORChinese;
import com.hbm.ntm.blockentity.RadioChannelDirectory;
import com.hbm.ntm.menu.RadioAutocalMenu;
import com.hbm.ntm.network.ModMessages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

public class RadioAutocalScreen extends AbstractContainerScreen<RadioAutocalMenu> implements RadioModuleTray.Host {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_autocal_flow.png");
    private static final Kind[] KINDS = Kind.values();
    private static final int[] TOP = {164, 184, 204, 230, 250, 270, 290};
    private static final String[] ACTIONS = {"on", "ignore", "auto", "graph", "monitor", "help", "save",
            "undo", "home", "new", "delete", "paste", "copy", "example", "library"};
    private static final int[] COLORS = {0x77D9EB, 0xFFC95C, 0x9CE67C, 0xFEC76A, 0x75CBDC,
            0xA6DF6F, 0xD6CEBB, 0xDDACDE, 0xDDACDE};
    private static final int GREEN = 0xABF48C, AMBER = 0xFFD378, RED = 0xFF9075;
    private static final int CX = 8, CY = 50, CW = 300, CH = 122;

    private final AutocalDraft draft;
    private boolean monitor;
    private int source = -1, dragging = -1;
    private boolean alternate, panning, moved, editing;
    private int grabX, grabY, scroll;
    private String confirmation = "", notice = "";
    private int timeout;
    private AutocalGraph sent;
    private String pendingText;
    private RadioModuleTray tray;
    private int replaceIndex = -1;
    private boolean raw;

    public RadioAutocalScreen(RadioAutocalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 316;
        imageHeight = 232;
        draft = new AutocalDraft(state().graph());
        monitor = state().graph() == null && !state().scriptText().isBlank();
        draft.home();
    }

    private RTTYAutocalState state() { return menu.getBlockEntity().autocalState(); }

    private static String tr(String key, Object... args) {
        return Component.translatable("autocal.flow." + key, args).getString();
    }

    @Override
    protected void init() {
        super.init();
        tray = null;
        replaceIndex = -1;
        inspector();
    }

    private void inspector() {
        setFocused(null);
        clearWidgets();
        editing = false;
        Node n = draft.current();
        if (monitor || n == null || n.kind() == Kind.WAIT) return;
        field(90, 98, n.kind().maxLength(), n.a(), false);
        if (n.kind() == Kind.OUTPUT && !actionButton(n)) field(203, 74, 48, n.b(), true);
    }

    private void field(int x, int width, int limit, String value, boolean second) {
        EditBox field = LegacyGuiElements.createLegacyTextField(font, leftPos + x, topPos + 193,
                width, 10, limit, value, GREEN);
        field.setResponder(text -> {
            if (!editing) draft.checkpoint();
            editing = true;
            clearNotice();
            Node n = draft.current();
            if (second) raw = true;
            draft.replace(n.parameters(n.mode(), second ? n.a() : text, second ? text : n.b()));
        });
        addRenderableWidget(field);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (timeout > 0 && --timeout == 0) clearNotice();
        if (sent != null && sent.equals(state().graph())) {
            draft.saved(sent);
            sent = null;
            if (!draft.changed()) message("saved");
        }
        if (pendingText != null && state().graph() == null && pendingText.equals(state().scriptText())) {
            pendingText = null;
            if (!draft.changed()) draft.loadExample();
            message("uploaded");
        }
        for (var child : children()) if (child instanceof EditBox field) field.tick();
    }

    private void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(TEXTURE, leftPos + x, topPos + y, u, v, w, h, 512, 256);
    }

    private void text(GuiGraphics g, String line, int x, int y, int width, int color) {
        g.drawString(font, font.plainSubstrByWidth(line, width), leftPos + x, topPos + y, color, false);
    }

    private void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, 0xff000000 | color);
    }

    private void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.renderOutline(leftPos + x, topPos + y, w, h, 0xff000000 | color);
    }

    private static boolean hit(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private int button(int mx, int my) {
        for (int i = 0; i < TOP.length; i++) {
            if (hit(mx, my, TOP[i], 5, 18, 18) && (!monitor || i != 6)) return i;
        }
        if (monitor) {
            if (hit(mx, my, 269, 28, 18, 18)) return 11;
            if (hit(mx, my, 289, 28, 18, 18)) return 12;
            return -1;
        }
        for (int i = 0; i < KINDS.length; i++) if (hit(mx, my, 8 + i * 20, 28, 18, 18)) return 20 + i;
        for (int i = 0; i < 4; i++) if (hit(mx, my, 229 + i * 20, 28, 18, 18)) return 7 + i;
        if (hit(mx, my, 286, 185, 18, 18)) return 13;
        if (hit(mx, my, 8, 178, 74, 26)) return 14;
        return -1;
    }

    private void icon(GuiGraphics g, int x, int y, int id, boolean lit) {
        sprite(g, x, y, 320 + id % 10 * 19, id / 10 * 19, 18, 18);
        if (lit) outline(g, x, y, 18, 18, AMBER);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        sprite(g, 0, 0, 0, 0, imageWidth, imageHeight);
        var runtime = state();
        int status = runtime.isSuspended() ? 2 : runtime.isOn() ? 1 : 0;
        sprite(g, 109, 10, 478, 81 + status * 10, 8, 8);
        text(g, tr(status == 2 ? "hold" : status == 1 ? "run" : "off"), 121, 10, 38, status == 2 ? AMBER : GREEN);
        int hover = button(mx, my);
        int[] icons = {runtime.isOn() ? 33 : 30, runtime.ignoreError() ? 31 : 34, runtime.autoReboot() ? 32 : 35,
                13, 14, 15, 16};
        for (int i = 0; i < icons.length; i++) {
            if (monitor && i == 6) continue;
            icon(g, TOP[i], 5, icons[i], i == hover || (monitor ? i == 4 : i == 3));
        }
        if (monitor) {
            renderMonitor(g, hover);
        } else {
            for (int i = 0; i < KINDS.length; i++) icon(g, 8 + 20 * i, 28, i, hover == 20 + i);
            String count = draft.size() + "/" + AutocalGraph.LIMIT;
            text(g, count, 207 - font.width(count) / 2, 33, 31, GREEN);
            for (int i = 0; i < 4; i++) icon(g, 229 + i * 20, 28, i == 2 ? 12 : i == 3 ? 11 : 9 + i, hover == 7 + i);
            renderGraph(g, mx, my);
            if (tray != null) {
                tray.update(menu.getBlockEntity().ports());
                tray.draw(g, mx, my, partialTick);
                text(g, tray.help(), 23, 214, 260, AMBER);
                return;
            }
            renderInspector(g, mx, my);
        }
        String hint = monitor ? "monitorHint" : source >= 0 ? "connect" : draft.changed() ? "unsaved"
                : state().graph() == null ? "draft" : "hint";
        String line = notice.isEmpty() ? tr(hint) : notice;
        if (!monitor && notice.isEmpty() && source < 0 && !draft.changed() && runtime.isOn() && runtime.graph() != null) {
            String sample = runtime.historyCopy()[0];
            if (sample.startsWith("Buffer: ")) {
                line = Component.translatable("gui.hbm_ntm_rebirth.autocal.buffer", sample.substring(8)).getString();
            }
        }
        text(g, line, 23, 214, 260, notice.isEmpty() && source < 0 ? GREEN : AMBER);
    }

    private void renderMonitor(GuiGraphics g, int hover) {
        box(g, 7, 28, 256, 18, 0x363630);
        text(g, "MS-ES1   /   " + tr("history"), 12, 33, 245, GREEN);
        icon(g, 269, 28, 36, hover == 11);
        icon(g, 289, 28, 37, hover == 12);
        boolean chinese = "zh_cn".equals(minecraft.getLanguageManager().getSelected());
        var history = state().historyCopy();
        for (int i = 0; i < history.length; i++) {
            String line = history[i];
            line = historyLine(line);
            text(g, line, 16, 55 + i * 11, 285, state().isSuspended() ? AMBER : GREEN);
        }
        box(g, 12, 121, 292, 1, 0x506344);
        String[] script = state().scriptCopy();
        scroll = Mth.clamp(scroll, 0, Math.max(0, script.length - 4));
        for (int i = 0; i < 4 && i + scroll < script.length; i++) {
            String code = script[scroll + i];
            text(g, (scroll + i) + "  " + (chinese ? RORChinese.instructionLabel(code) : code), 16, 125 + i * 11, 284, 0xA6CFB8);
        }
        text(g, tr("lines"), 13, 181, 64, AMBER);
        text(g, Integer.toString(script.length), 13, 193, 64, GREEN);
        text(g, tr(state().graph() == null ? "legacy" : "compiled"), 89, 182, 212, 0x241E18);
        text(g, tr("scroll"), 89, 194, 212, 0x393024);
    }

    private static String mode(Node n) {
        return switch (n.kind()) {
            case READ -> tr(n.mode() == 0 ? "fresh" : "cached");
            case TEST -> AutocalGraph.COMPARISONS[n.mode()];
            case MATH -> AutocalGraph.OPERATIONS[n.mode()];
            default -> "";
        };
    }

    private boolean actionButton(Node n) {
        return !raw && !RadioModule.describe(n.b()).equals(n.b());
    }

    private static String summary(Node n) {
        return switch (n.kind()) {
            case TEST, MATH -> mode(n) + " " + n.a();
            case OUTPUT -> n.a() + ":" + RadioModule.describe(n.b());
            case WAIT -> "1 tick";
            default -> n.a();
        };
    }

    private void renderInspector(GuiGraphics g, int mx, int my) {
        Node n = draft.current();
        g.blit(RadioPortScreen.PANEL, leftPos + 8, topPos + 178, 282, 140, 74, 26, 512, 256);
        text(g, tr("library"), 27, 182, 53, AMBER);
        text(g, "RoR  " + menu.getBlockEntity().ports().size(), 27, 193, 53, GREEN);
        if (button(mx, my) == 14) outline(g, 8, 178, 74, 26, AMBER);
        if (n != null) {
            if (n.kind() == Kind.WAIT) {
                text(g, tr("yield"), 89, 189, 193, 0x29261E);
            } else {
                String label = switch (n.kind()) {
                    case READ, SEND, OUTPUT -> "channel";
                    case LOAD, STORE -> "variable";
                    case TEST -> n.mode() >= 4 ? "literal" : "threshold";
                    default -> "valueLabel";
                };
                text(g, tr(label), 87, 179, 104, 0x29261E);
                sprite(g, 86, 189, 0, 234, 106, 15);
                if (n.kind() == Kind.OUTPUT) {
                    if (actionButton(n)) {
                        text(g, RadioPortScreen.tr("action"), 200, 179, 81, 0x29261E);
                        sprite(g, 199, 189, 190, 234, 82, 15);
                        text(g, RadioModule.describe(n.b()), 202, 193, 76, 0xFFF3C8);
                    } else {
                        text(g, tr("valueLabel"), 200, 179, 81, 0x29261E);
                        sprite(g, 199, 189, 107, 234, 82, 15);
                    }
                } else if (n.kind().modes() > 1) {
                    text(g, tr("mode"), 200, 179, 80, 0x29261E);
                    sprite(g, 199, 189, 190, 234, 82, 15);
                    text(g, mode(n), 238 - font.width(mode(n)) / 2, 193, 62, 0xFFF3C8);
                    for (int i = 0; i < 4; i++) box(g, 269 + i, 193 + i, 1, 7 - 2 * i, 0xFFF3C8);
                    if (hit(mx, my, 199, 189, 82, 15)) outline(g, 199, 189, 82, 15, AMBER);
                }
            }
        } else {
            text(g, tr("empty"), 89, 189, 192, 0x29261E);
        }
        icon(g, 286, 185, 13, button(mx, my) == 13);
    }

    private int x(Node node) { return CX + node.x() + draft.panX; }
    private int y(Node node) { return CY + node.y() + draft.panY; }
    private int portY(Node n, boolean no) { return y(n) + (n.kind() == Kind.TEST ? (no ? 21 : 7) : 14); }

    private void wire(GuiGraphics g, int sx, int sy, int tx, int ty, int color) {
        int mid = (sx + tx) / 2;
        if (tx > sx + 10) {
            box(g, sx, sy, mid - sx + 1, 1, color);
            box(g, mid, Math.min(sy, ty), 1, Math.abs(sy - ty) + 1, color);
            box(g, mid, ty, tx - mid, 1, color);
        } else {
            int route = Math.min(sy, ty) - 24;
            if (route < CY + 1) route = Math.max(sy, ty) + 24;
            box(g, sx, sy, 7, 1, color);
            box(g, sx + 6, Math.min(sy, route), 1, Math.abs(sy - route) + 1, color);
            box(g, tx - 8, route, sx - tx + 15, 1, color);
            box(g, tx - 8, Math.min(ty, route), 1, Math.abs(ty - route) + 1, color);
            box(g, tx - 8, ty, 9, 1, color);
        }
        for (int i = 1; i <= 2; i++) {
            box(g, tx - 3 - i, ty - i, 1, 1, color);
            box(g, tx - 3 - i, ty + i, 1, 1, color);
        }
    }

    private void renderGraph(GuiGraphics g, int mx, int my) {
        g.enableScissor(leftPos + CX, topPos + CY, leftPos + CX + CW, topPos + CY + CH);
        for (int i = 0; i < draft.size(); i++) {
            Node n = draft.get(i);
            if (n.next() >= 0) {
                Node to = draft.get(n.next());
                wire(g, x(n) + 70, portY(n, false), x(to), y(to) + 14, n.kind() == Kind.TEST ? GREEN : 0x84DADF);
            }
            if (n.no() >= 0) {
                Node to = draft.get(n.no());
                wire(g, x(n) + 70, portY(n, true), x(to), y(to) + 14, RED);
            }
        }
        if (source >= 0) {
            Node from = draft.get(source);
            wire(g, x(from) + 70, portY(from, alternate), mx, my, AMBER);
        }
        for (int i = 0; i < draft.size(); i++) if (i != draft.selected) chip(g, i);
        if (draft.selected >= 0) chip(g, draft.selected);
        if (draft.size() == 0) text(g, tr("empty"), 22, 104, 273, GREEN);
        g.disableScissor();
    }

    private void chip(GuiGraphics g, int i) {
        Node n = draft.get(i);
        int x = x(n), y = y(n), type = n.kind().ordinal();
        sprite(g, x, y, 320 + type % 2 * 76, 80 + type / 2 * 32, 70, 28);
        if (draft.selected == i) outline(g, x - 1, y - 1, 72, 30, AMBER);
        String action = n.kind() == Kind.OUTPUT ? RadioModule.describe(n.b()) : n.b();
        boolean command = !action.equals(n.b());
        text(g, command ? action : tr(n.kind().id()), x + 6, y + 3, 44, COLORS[type]);
        text(g, Integer.toString(i + 1), x + 51, y + 3, 13, 0xE4DEBD);
        text(g, command ? n.a() : summary(n), x + 6, y + 16, 56, 0xE0F4C6);
        if (i == 0) {
            for (int j = 0; j < 4; j++) box(g, x - 6 + j, y + 11 + j, 1, 7 - j * 2, AMBER);
        } else {
            jack(g, x, y + 14, 0x84DADF);
        }
        boolean branch = n.kind() == Kind.TEST;
        jack(g, x + 69, portY(n, false), branch ? GREEN : 0x84DADF);
        if (branch) jack(g, x + 69, portY(n, true), RED);
    }

    private void jack(GuiGraphics g, int x, int y, int color) {
        int radius = color == GREEN || color == RED ? 3 : 2;
        box(g, x - radius - 1, y - radius - 1, 2 * radius + 3, 2 * radius + 3, 0x0C120F);
        outline(g, x - radius, y - radius, 2 * radius + 1, 2 * radius + 1, color);
        if (color == GREEN || color == RED) box(g, x - 1, y, 3, 1, color);
        if (color == GREEN) box(g, x, y - 1, 1, 3, color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        RadioTooltips.beginFrame(this);
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (tray != null) {
            tray.tooltip(g, mx, my);
            return;
        }
        int hover = button(mx, my);
        Node selected = draft.current();
        if (hover == 5) {
            RadioTooltips.show(g, font, mouseX, mouseY, Component.literal(tr("help")),
                    Component.literal(tr("help1")), Component.literal(tr("help2")), Component.literal(tr("help3")),
                    Component.literal(tr("help4")), Component.literal(tr("help5")));
        } else if (hover >= 20) {
            Kind kind = KINDS[hover - 20];
            RadioTooltips.show(g, font, mouseX, mouseY, Component.literal(tr("add", tr(kind.id()))),
                    kindHelp(kind), RadioTooltips.text("ac.draft"));
        } else if (hover >= 0) {
            Component detail = switch (hover) {
                case 0 -> RadioTooltips.text("ac.status." + (state().isSuspended() ? "hold" : state().isOn() ? "run" : "off"));
                case 1, 2 -> RadioTooltips.text("ac.flag", RadioTooltips.text(
                        (hover == 1 ? state().ignoreError() : state().autoReboot()) ? "ac.enabled" : "ac.disabled"));
                default -> RadioTooltips.text("ac.action." + ACTIONS[hover]);
            };
            RadioTooltips.show(g, font, mouseX, mouseY, Component.literal(tr(ACTIONS[hover])), detail);
        } else if (hit(mx, my, 106, 5, 56, 18)) {
            RadioTooltips.show(g, font, mouseX, mouseY,
                    RadioTooltips.text("ac.status." + (state().isSuspended() ? "hold" : state().isOn() ? "run" : "off")));
        } else if (monitor) {
            renderMonitorTooltip(g, mx, my, mouseX, mouseY);
        } else if (selected != null && hit(mx, my, 86, 178, 106, 26) && selected.kind() != Kind.WAIT) {
            RadioTooltips.show(g, font, mouseX, mouseY, parameterHelp(selected),
                    Component.literal(selected.a()), RadioTooltips.text("ac.limit", selected.kind().maxLength()));
        } else if (selected != null && selected.kind() == Kind.OUTPUT && hit(mx, my, 199, 178, 82, 26)) {
            RadioTooltips.show(g, font, mouseX, mouseY, Component.literal(RadioModule.describe(selected.b())),
                    Component.literal(selected.b()), RadioTooltips.text(actionButton(selected) ? "ac.editAction" : "ac.message"), RadioTooltips.text("ac.limit", 48));
        } else if (selected != null && selected.kind().modes() > 1 && hit(mx, my, 199, 178, 82, 26)) {
            RadioTooltips.show(g, font, mouseX, mouseY, Component.literal(mode(selected)),
                    RadioTooltips.text("ac.mode." + selected.kind().id()), RadioTooltips.text("ac.cycleMode"));
        } else if (selected != null && selected.kind() == Kind.WAIT && hit(mx, my, 86, 178, 196, 26)) {
            RadioTooltips.show(g, font, mouseX, mouseY, kindHelp(Kind.WAIT));
        } else if (hit(mx, my, 190, 28, 35, 18)) {
            RadioTooltips.show(g, font, mouseX, mouseY, RadioTooltips.text("ac.count", draft.size(), AutocalGraph.LIMIT));
        } else if (source < 0 && dragging < 0 && hit(mx, my, CX, CY, CW, CH)) {
            int index = at(mx, my);
            if (index < 0) {
                RadioTooltips.show(g, font, mouseX, mouseY, RadioTooltips.text("ac.canvas"));
                return;
            }
            Node n = draft.get(index);
            if (mx >= x(n) + 63) {
                String key = n.kind() != Kind.TEST ? "port" : my < y(n) + 14 ? "yes" : "no";
                int target = n.kind() == Kind.TEST && my >= y(n) + 14 ? n.no() : n.next();
                RadioTooltips.show(g, font, mouseX, mouseY, Component.literal(tr(key)),
                        RadioTooltips.text("ac.socket"), target < 0 ? RadioTooltips.text("ac.unconnected")
                                : RadioTooltips.text("ac.target", target + 1));
            } else {
                var lines = new ArrayList<Component>();
                lines.add(RadioTooltips.text("ac.node", index + 1, tr(n.kind().id())));
                lines.add(kindHelp(n.kind()));
                if (n.kind() != Kind.WAIT) lines.add(Component.literal(summary(n)));
                if (n.kind() == Kind.OUTPUT && !RadioModule.describe(n.b()).equals(n.b()))
                    lines.add(Component.literal(n.b()));
                lines.add(RadioTooltips.text(index == 0 ? "ac.entry" : "ac.nodeEdit"));
                RadioTooltips.show(g, font, mouseX, mouseY, lines.toArray(Component[]::new));
            }
        } else if (hit(mx, my, 20, 210, 282, 17)) {
            RadioTooltips.show(g, font, mouseX, mouseY,
                    Component.literal(notice.isEmpty() ? tr(draft.changed() ? "unsaved" : "hint") : notice));
        }
    }

    static Component kindHelp(Kind kind) {
        return RadioTooltips.text("ac.kind." + kind.id());
    }

    private static Component parameterHelp(Node node) {
        String key = switch (node.kind()) {
            case READ, OUTPUT, SEND -> "channel";
            case STORE, LOAD -> "variable";
            case TEST -> node.mode() >= 4 ? "literal" : "number";
            case MATH -> "number";
            default -> "value";
        };
        return RadioTooltips.text("ac.parameter." + key);
    }

    private String historyLine(String line) {
        if (line.startsWith("text.hbm_ntm_rebirth.") || line.startsWith("autocal."))
            return Component.translatable(line).getString();
        if (line.startsWith("Buffer: "))
            return Component.translatable("gui.hbm_ntm_rebirth.autocal.buffer", line.substring(8)).getString();
        if (RadioPortScreen.chinese() && line.indexOf(": ") > 0) {
            int start = line.indexOf(": ") + 2;
            return line.substring(0, start) + RORChinese.instructionLabel(line.substring(start));
        }
        return line;
    }

    private void renderMonitorTooltip(GuiGraphics g, int mx, int my, int mouseX, int mouseY) {
        if (hit(mx, my, 12, 54, 292, 66)) {
            int row = (my - 54) / 11;
            String[] history = state().historyCopy();
            if (row < history.length) RadioTooltips.show(g, font, mouseX, mouseY,
                    RadioTooltips.text("ac.history"), Component.literal(historyLine(history[row])));
        } else if (hit(mx, my, 12, 123, 292, 46)) {
            int row = (my - 123) / 11;
            String[] script = state().scriptCopy();
            int index = scroll + row;
            if (row < 4 && index < script.length) RadioTooltips.show(g, font, mouseX, mouseY,
                    RadioTooltips.text("ac.code", index), Component.literal(script[index]),
                    Component.literal(RadioPortScreen.chinese() ? RORChinese.instructionLabel(script[index]) : ""),
                    RadioTooltips.text("ac.scroll"));
            else RadioTooltips.show(g, font, mouseX, mouseY, RadioTooltips.text("ac.scroll"));
        } else if (hit(mx, my, 8, 178, 296, 26)) {
            RadioTooltips.show(g, font, mouseX, mouseY,
                    RadioTooltips.text("ac.installed", state().scriptCopy().length), RadioTooltips.text("ac.scroll"));
        } else if (hit(mx, my, 7, 28, 256, 18)) {
            RadioTooltips.show(g, font, mouseX, mouseY, RadioTooltips.text("ac.history"));
        } else if (hit(mx, my, 20, 210, 282, 17)) {
            RadioTooltips.show(g, font, mouseX, mouseY,
                    Component.literal(notice.isEmpty() ? tr("monitorHint") : notice));
        }
    }

    private int at(int mx, int my) {
        if (draft.selected >= 0 && over(draft.current(), mx, my)) return draft.selected;
        for (int i = draft.size() - 1; i >= 0; i--) if (over(draft.get(i), mx, my)) return i;
        return -1;
    }

    private boolean over(Node n, int mx, int my) {
        return hit(mx, my, x(n) - 3, y(n), 77, 28);
    }

    private void clearNotice() { notice = confirmation = ""; }

    private void message(String key) {
        notice = tr(key);
        timeout = 100;
    }

    private boolean confirm(String key) {
        if (confirmation.equals(key)) {
            clearNotice();
            return true;
        }
        message(key);
        confirmation = key;
        return false;
    }

    private void save() {
        AutocalGraph graph = draft.graph();
        var failure = graph.check();
        if (failure != null) {
            if (failure.index() >= 0) {
                draft.selected = failure.index();
                draft.reveal();
                inspector();
            }
            message("error." + failure.key());
            return;
        }
        if (graph.equals(state().graph())) {
            draft.saved(graph);
            message("same");
            return;
        }
        if ((!state().scriptText().isBlank() || state().isOn()) && !confirm("overwrite")) return;
        CompoundTag data = new CompoundTag();
        data.put(AutocalGraph.KEY, graph.save());
        pendingText = null;
        sent = graph;
        ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), data);
        message("waiting");
    }

    // NBT strings use DataOutput.writeUTF with a 16-bit modified UTF-8 byte count.
    private static boolean fitsNbtString(String value) {
        int bytes = 0;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            bytes += ch >= 1 && ch <= 127 ? 1 : ch < 2048 ? 2 : 3;
            if (bytes > 65535) return false;
        }
        return true;
    }

    private void action(int id) {
        LegacyGuiElements.playClickSound();
        source = -1;
        if (id != 6 && id != 11) clearNotice();
        dragging = -1;
        panning = false;
        raw = false;
        if (id >= 20) {
            if (draft.size() == AutocalGraph.LIMIT) message("error.size");
            else draft.add(KINDS[id - 20]);
        } else switch (id) {
            case 0, 1, 2 -> {
                CompoundTag data = new CompoundTag();
                data.putBoolean(ACTIONS[id], true);
                ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), data);
            }
            case 3, 4 -> monitor = id == 4;
            case 5 -> message("hint");
            case 6 -> save();
            case 7 -> draft.undo();
            case 8 -> draft.home();
            case 9, 13 -> draft.reset(id == 13);
            case 10 -> draft.remove();
            case 14 -> {
                openTray(0);
                return;
            }
            case 11 -> {
                String payload = minecraft.keyboardHandler.getClipboard();
                if (payload == null || payload.isBlank() || !fitsNbtString(payload)) {
                    message("clipboard");
                } else if (confirm("replace")) {
                    CompoundTag data = new CompoundTag();
                    data.putString("payload", payload);
                    ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), data);
                    scroll = 0;
                    sent = null;
                    pendingText = String.join("\n", java.util.Arrays.stream(payload.split("\n")).map(String::trim).toList());
                    message("waiting");
                }
            }
            case 12 -> {
                minecraft.keyboardHandler.setClipboard(state().scriptText());
                message("copied");
            }
        }
        inspector();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX - leftPos, my = (int) mouseY - topPos;
        if (tray != null) {
            tray.click(mx, my, button);
            return true;
        }
        LegacyGuiElements.unfocusTextFieldOutside(this, mouseX, mouseY);
        editing = false;
        int id = button(mx, my);
        if (id >= 0 && button == 0) {
            action(id);
            return true;
        }
        clearNotice();
        if (!monitor && hit(mx, my, CX, CY, CW, CH)) {
            raw = false;
            int index = at(mx, my);
            if (source >= 0) {
                if (index > 0 && index != source && button == 0) {
                    draft.checkpoint();
                    draft.selected = source;
                    draft.replace(draft.current().edge(alternate, index));
                } else if (index >= 0 && button == 0) message("error.cycle");
                source = -1;
            } else if (index < 0) {
                panning = true;
                grabX = mx - draft.panX;
                grabY = my - draft.panY;
            } else {
                draft.selected = index;
                Node n = draft.current();
                if (mx >= x(n) + 63) {
                    alternate = n.kind() == Kind.TEST && my >= y(n) + 14;
                    if (button == 1) {
                        draft.checkpoint();
                        draft.replace(n.edge(alternate, -1));
                    } else source = index;
                } else if (button == 0) {
                    dragging = index;
                    moved = false;
                    grabX = mx - x(n);
                    grabY = my - y(n);
                }
            }
            inspector();
            return true;
        }
        Node n = draft.current();
        if (!monitor && n != null && n.kind() == Kind.OUTPUT && actionButton(n)
                && hit(mx, my, 199, 189, 82, 15)) {
            if (button == 1) {
                raw = true;
                inspector();
            } else {
                openTray(1);
                replaceIndex = draft.selected;
                tray.searchFor(n.a());
            }
            return true;
        }
        if (!monitor && n != null && n.kind().modes() > 1 && hit(mx, my, 199, 189, 82, 15)) {
            draft.checkpoint();
            draft.replace(n.parameters(Math.floorMod(n.mode() + (button == 1 ? -1 : 1), n.kind().modes()), n.a(), n.b()));
            inspector();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        int mx = (int) mouseX - leftPos, my = (int) mouseY - topPos;
        if (tray != null) {
            tray.drag(mx, my);
            return true;
        }
        if (panning) {
            draft.panX = Mth.clamp(mx - grabX, -4096, 4300);
            draft.panY = Mth.clamp(my - grabY, -4096, 4180);
            return true;
        }
        if (dragging >= 0 && dragging == draft.selected) {
            if (!moved) draft.checkpoint();
            moved = true;
            draft.replace(draft.current().move(Mth.clamp(mx - CX - grabX, 5, 225) - draft.panX,
                    Mth.clamp(my - CY - grabY, 4, 90) - draft.panY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = -1;
        panning = false;
        if (tray != null) {
            if (button == 0) tray.release((int) mouseX - leftPos, (int) mouseY - topPos);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (tray != null) {
            tray.scroll(delta);
            return true;
        }
        if (monitor) {
            scroll = Math.max(0, scroll + (delta > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (tray != null) {
            tray.key(key, scan, modifiers);
            return true;
        }
        if (LegacyGuiElements.handleTextFieldKey(getFocused(), key, scan, modifiers)) return true;
        if (key == GLFW.GLFW_KEY_ESCAPE && (source >= 0 || getFocused() != null)) {
            setFocused(null);
            source = -1;
            return true;
        }
        if (!monitor && (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_Z && hasControlDown())) {
            action(key == GLFW.GLFW_KEY_DELETE ? 10 : 7);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        if (tray == null) return super.charTyped(ch, modifiers);
        tray.type(ch, modifiers);
        return true;
    }

    private void openTray(int tab) {
        setFocused(null);
        clearWidgets();
        replaceIndex = -1;
        raw = false;
        tray = new RadioModuleTray(this, leftPos, topPos, tab, menu.getBlockEntity().ports());
        refreshPorts();
    }

    @Override
    public void refreshPorts() {
        CompoundTag request = new CompoundTag();
        request.putBoolean(RadioChannelDirectory.KEY, true);
        ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), request);
    }

    @Override
    public void closeTray() {
        tray = null;
        replaceIndex = -1;
        inspector();
    }

    @Override
    public void place(RadioModule module, String payload, int mx, int my) {
        int index = mx < 0 ? replaceIndex : at(mx, my);
        boolean replace = index >= 0 && draft.get(index).kind() == module.kind() && !module.channel().isEmpty();
        if (replace) {
            draft.checkpoint();
            draft.selected = index;
        } else {
            if (draft.size() >= AutocalGraph.LIMIT) {
                closeTray();
                message("error.size");
                return;
            }
            draft.add(module.kind());
            if (mx >= 0 && index < 0) {
                draft.replace(draft.current().move(Mth.clamp(mx - CX - 35, 5, 225) - draft.panX,
                        Mth.clamp(my - CY - 14, 4, 90) - draft.panY));
            }
        }
        if (!module.channel().isEmpty()) {
            draft.replace(draft.current().parameters(module.cached() ? 1 : 0, module.channel(), payload));
        }
        closeTray();
        clearNotice();
        LegacyGuiElements.playClickSound();
    }

    @Override
    public void onClose() {
        if (tray != null) {
            closeTray();
            return;
        }
        if (draft.changed() && !confirm("discard")) return;
        super.onClose();
    }
}
