package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.RadioChannelDirectory.Port;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import static com.hbm.ntm.client.screen.RadioPortScreen.PANEL;
import static com.hbm.ntm.client.screen.RadioPortScreen.tr;

/** A temporary overlay. While dragging, the list yields the full canvas as a drop target. */
final class RadioModuleTray {
    interface Host {
        void place(RadioModule module, String value, int x, int y);
        void closeTray();
        void refreshPorts();
    }

    private static final int LIME = 0xB4EA93, GOLD = 0xFFDC82, CYAN = 0x8EDCEB;
    private static final String[] TABS = {"inputs", "outputs", "logic", "data"};
    private final Host host;
    private final int left, top;
    private final Font font = Minecraft.getInstance().font;
    private final EditBox search;
    private final List<EditBox> args = new ArrayList<>();
    private List<Port> current;
    private List<RadioModule> modules = List.of(), results = List.of();
    private RadioModule picked;
    private int tab, scroll, downX, downY, dropX, dropY;
    private boolean dragging, form, invalid;

    void searchFor(String channel) {
        search.setValue(channel);
    }

    RadioModuleTray(Host host, int left, int top, int tab, List<Port> ports) {
        this.host = host;
        this.left = left;
        this.top = top;
        this.tab = tab;
        search = field(15, 76, 211, 48, "");
        search.setHint(Component.literal(tr("search")));
        search.setResponder(s -> filter());
        search.setFocused(true);
        update(ports);
    }

    void update(List<Port> ports) {
        if (ports == current) return;
        current = ports;
        modules = RadioModule.from(ports);
        filter();
    }

    private void filter() {
        scroll = 0;
        results = modules.stream().filter(m -> m.matches(tab, search.getValue())).toList();
    }

    private EditBox field(int x, int y, int width, int limit, String value) {
        return LegacyGuiElements.createLegacyTextField(font, left + x, top + y, width, 11, limit, value, LIME);
    }

    private void text(GuiGraphics g, String s, int x, int y, int w, int color) {
        g.drawString(font, font.plainSubstrByWidth(s, w), left + x, top + y, color, false);
    }

    private void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(left + x, top + y, left + x + w, top + y + h, 0xFF000000 | color);
    }

    private void sprite(GuiGraphics g, int x, int y, int v, int w) {
        g.blit(PANEL, left + x, top + y, 282, v, w, 18, 512, 256);
    }

    private void key(GuiGraphics g, int x, int y, int w, String label, int color) {
        box(g, x, y, w, 16, 0x948E7D);
        box(g, x + 1, y + 1, w - 2, 14, 0x434B41);
        text(g, label, x + (w - font.width(label)) / 2, y + 4, w, color);
    }

    String help() {
        if (invalid) return tr("invalid");
        return tr(form ? "confirmHint" : dragging ? "drop" : "drag");
    }

    void draw(GuiGraphics g, int mx, int my, float delta) {
        if (dragging) {
            int x = Mth.clamp(mx + 5, 9, 201), y = Mth.clamp(my - 20, 51, 151);
            box(g, x, y, 105, 17, 0x39473E);
            g.renderOutline(left + x, top + y, 105, 17, 0xFFFFD378);
            text(g, picked.channel().isEmpty() ? picked.label() : picked.channel(), x + 4, y + 5, 97, GOLD);
            return;
        }
        box(g, 8, 50, 300, 155, 0x14231B);
        if (form) {
            text(g, picked.channel() + "  /  " + picked.label(), 15, 58, 284, GOLD);
            for (int i = 0; i < args.size(); i++) {
                int y = 76 + i * 23;
                text(g, picked.parameterLabel(i), 15, y + 5, 96, CYAN);
                String value = args.get(i).getValue();
                String option = RadioModule.option(picked.payload(), value);
                sprite(g, 131, y, 100, 142);
                if (picked.range(i) != null) {
                    key(g, 111, y + 1, 17, "-", GOLD);
                    key(g, 276, y + 1, 17, "+", GOLD);
                }
                args.get(i).render(g, left + mx, top + my, delta);
                if (!option.equals(value)) text(g, option, 187, y + 5, 83, GOLD);
            }
            key(g, 11, 183, 73, tr("back"), GOLD);
            key(g, 227, 183, 73, tr("apply"), LIME);
            text(g, tr("step"), 89, 187, 135, CYAN);
            return;
        }
        for (int i = 0; i < 4; i++) {
            sprite(g, 10 + i * 74, 51, i == tab ? 60 : 22, 73);
            String name = tr(TABS[i]);
            text(g, name, 10 + i * 74 + (73 - font.width(name)) / 2, 56, 70, i == tab ? GOLD : 0xFFF4D0);
        }
        sprite(g, 10, 71, 120, 224);
        search.render(g, left + mx, top + my, delta);
        if (search.getValue().isEmpty() && search.isFocused()) text(g, tr("search"), 21, 76, 195, 0x839D88);
        key(g, 237, 72, 46, tr("refresh"), CYAN);
        key(g, 286, 72, 18, "X", GOLD);
        if (results.isEmpty()) {
            String key = !search.getValue().isBlank() ? "noMatch" : tab == 0 ? "noInput" : "noOutput";
            text(g, tr(key), 15, 113, 285, GOLD);
            text(g, tr("rescan"), 15, 131, 285, LIME);
        }
        for (int i = 0; i < 7 && scroll + i < results.size(); i++) {
            RadioModule row = results.get(scroll + i);
            int y = 91 + i * 16;
            boolean hover = mx >= 10 && mx < 301 && my >= y && my < y + 15;
            box(g, 10, y, 291, 15, hover ? 0x40554A : i % 2 == 0 ? 0x223329 : 0x19291F);
            box(g, 10, y, 2, 15, tab == 0 ? CYAN : tab == 1 ? LIME : GOLD);
            text(g, row.channel().isEmpty() ? row.label() : row.channel(), 16, y + 4, 106, hover ? GOLD : CYAN);
            text(g, row.channel().isEmpty() ? row.machine() : row.label(), 124, y + 4, 91, LIME);
            if (!row.channel().isEmpty()) {
                text(g, row.machine(), 218, y + 4, 81, 0xB8C4AF);
            }
        }
        if (results.size() > 7) box(g, 303, 91 + 94 * scroll / (results.size() - 7), 2, 16, LIME);
    }

    void tooltip(GuiGraphics g, int mx, int my) {
        if (dragging || picked != null && !form) return;
        int x = left + mx, y = top + my;
        if (form) {
            if (hit(mx, my, 11, 183, 73, 16)) {
                RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.back"));
            } else if (hit(mx, my, 227, 183, 73, 16)) {
                RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.apply"),
                        RadioTooltips.text(invalid ? "tray.invalid" : "tray.payloadLimit"));
            } else if (hit(mx, my, 15, 54, 284, 17)) {
                RadioTooltips.show(g, font, x, y, Component.literal(picked.channel() + " / " + picked.label()),
                        Component.literal(picked.machine() + " / " + picked.signature()));
            } else {
                for (int i = 0; i < args.size(); i++) {
                    int row = 76 + i * 23;
                    if (!hit(mx, my, 11, row, 289, 18)) continue;
                    int[] limits = picked.range(i);
                    var lines = new ArrayList<Component>();
                    lines.add(Component.literal(picked.parameterLabel(i) + " / " + picked.parameters().get(i)));
                    lines.add(Component.literal(args.get(i).getValue()));
                    if (limits != null) {
                        lines.add(RadioTooltips.text("tray.range", limits[0], limits[1]));
                        if (hit(mx, my, 111, row + 1, 17, 16) || hit(mx, my, 276, row + 1, 17, 16))
                            lines.add(RadioTooltips.text("tray.step", mx < 131 ? "-" : "+", mx < 131 ? "-" : "+"));
                    } else {
                        lines.add(RadioTooltips.text(picked.parameters().get(i).equals("returnchannel")
                                ? "tray.returnChannel" : "tray.parameter"));
                    }
                    String value = RadioModule.option(picked.payload(), args.get(i).getValue());
                    if (!value.equals(args.get(i).getValue())) lines.add(Component.literal(value));
                    lines.add(RadioTooltips.text("tray.payloadLimit"));
                    RadioTooltips.show(g, font, x, y, lines.toArray(Component[]::new));
                    return;
                }
            }
            return;
        }
        if (hit(mx, my, 10, 51, 296, 18)) {
            int selected = (mx - 10) / 74;
            RadioTooltips.show(g, font, x, y, Component.literal(tr(TABS[selected])),
                    RadioTooltips.text("tray.tab." + TABS[selected]));
        } else if (hit(mx, my, 10, 71, 224, 18)) {
            RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.search"));
        } else if (hit(mx, my, 237, 72, 46, 16)) {
            RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.refresh"));
        } else if (hit(mx, my, 286, 72, 18, 16)) {
            RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.close"));
        } else if (hit(mx, my, 302, 91, 5, 112) && results.size() > 7) {
            RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.scroll"));
        } else if (hit(mx, my, 10, 91, 291, 112)) {
            int index = scroll + (my - 91) / 16;
            if (index >= results.size()) {
                if (results.isEmpty()) RadioTooltips.show(g, font, x, y, RadioTooltips.text("tray.empty"));
                return;
            }
            RadioModule row = results.get(index);
            var lines = new ArrayList<Component>();
            lines.add(Component.literal(row.channel().isEmpty() ? row.label() : row.channel() + " / " + row.label()));
            if (row.channel().isEmpty()) lines.add(RadioAutocalScreen.kindHelp(row.kind()));
            else {
                lines.add(Component.literal(row.machine() + " / " + row.signature()));
                if (!row.payload().isEmpty()) lines.add(Component.literal(row.payload()));
                if (row.kind() == com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Kind.READ)
                    lines.add(RadioTooltips.text(row.cached() ? "tray.cached" : "tray.fresh"));
            }
            lines.add(RadioTooltips.text("tray.place"));
            RadioTooltips.show(g, font, x, y, lines.toArray(Component[]::new));
        }
    }

    private static boolean hit(int mx, int my, int x, int y, int width, int height) {
        return mx >= x && my >= y && mx < x + width && my < y + height;
    }

    private void step(int index, int direction) {
        int[] limits = picked.range(index);
        if (limits == null) return;
        EditBox box = args.get(index);
        try {
            long value = Long.parseLong(box.getValue());
            value += direction * (net.minecraft.client.gui.screens.Screen.hasShiftDown() ? 10L : 1L);
            box.setValue(Long.toString(Math.max(limits[0], Math.min(limits[1], value))));
        } catch (NumberFormatException ignored) {
            box.setValue(Integer.toString(limits[0]));
        }
    }

    void click(int x, int y, int button) {
        if (button != 0) {
            back();
            return;
        }
        invalid = false;
        if (form) {
            if (y >= 183 && y < 199) {
                if (x >= 11 && x < 84) back();
                else if (x >= 227 && x < 300) apply();
                return;
            }
            for (int i = 0; i < args.size(); i++) {
                EditBox box = args.get(i);
                box.setFocused(box.isMouseOver(left + x, top + y));
                box.mouseClicked(left + x, top + y, button);
                int row = 76 + i * 23;
                if (y >= row && y < row + 18) {
                    if (x >= 111 && x < 128) step(i, -1);
                    if (x >= 276 && x < 293) step(i, 1);
                }
            }
        } else if (y >= 51 && y < 69 && x >= 10 && x < 306) {
            tab = (x - 10) / 74;
            search.setValue("");
            filter();
        } else if (y >= 71 && y < 89) {
            if (x >= 286) host.closeTray();
            else if (x >= 237) host.refreshPorts();
            else {
                search.setFocused(true);
                search.mouseClicked(left + x, top + y, button);
            }
        } else if (y >= 91 && y < 203 && x >= 10 && x < 301) {
            int index = scroll + (y - 91) / 16;
            if (index < results.size()) {
                picked = results.get(index);
                downX = x;
                downY = y;
            }
        }
    }

    void drag(int x, int y) {
        if (picked != null && !form && Math.abs(x - downX) + Math.abs(y - downY) > 3) dragging = true;
    }

    void release(int x, int y) {
        if (picked == null || form) return;
        dropX = dragging ? x : -1;
        dropY = dragging ? y : -1;
        if (dragging && (x < 8 || x >= 308 || y < 50 || y >= 172)) {
            back();
            return;
        }
        dragging = false;
        if (picked.parameters().isEmpty()) {
            host.place(picked, picked.payload(), dropX, dropY);
            return;
        }
        form = true;
        search.setFocused(false);
        for (int i = 0; i < picked.parameters().size(); i++) {
            int[] range = picked.range(i);
            String value = range == null ? "" : Integer.toString(Math.max(0, range[0]));
            args.add(field(136, 81 + i * 23, 131, 48, value));
        }
        args.get(0).setFocused(true);
    }

    private void apply() {
        var values = new ArrayList<String>();
        for (int i = 0; i < args.size(); i++) {
            String v = args.get(i).getValue().strip();
            int[] limits = picked.range(i);
            if (v.isEmpty() || v.contains("$") || v.contains("!") || (picked.parameters().get(i).equals("returnchannel") && v.length() > 15)) {
                invalid = true;
                return;
            }
            if (limits != null) {
                try {
                    int n = Integer.parseInt(v);
                    if (n < limits[0] || n > limits[1]) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    invalid = true;
                    return;
                }
            }
            values.add(v);
        }
        String value = picked.encode(values);
        if (value.length() > 48) invalid = true;
        else host.place(picked, value, dropX, dropY);
    }

    private void back() {
        if (picked == null) {
            host.closeTray();
            return;
        }
        form = dragging = invalid = false;
        picked = null;
        args.clear();
        search.setFocused(true);
    }

    void scroll(double delta) {
        if (!form) scroll = Mth.clamp(scroll + (delta > 0 ? -1 : 1), 0, Math.max(0, results.size() - 7));
    }

    void key(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) back();
        else if (key == GLFW.GLFW_KEY_TAB && form) {
            int current = 0;
            for (int i = 0; i < args.size(); i++) {
                if (args.get(i).isFocused()) current = i;
                args.get(i).setFocused(false);
            }
            args.get((current + 1) % args.size()).setFocused(true);
        }
        else if (key == GLFW.GLFW_KEY_ENTER && form) apply();
        else if (key == GLFW.GLFW_KEY_ENTER && !results.isEmpty()) {
            picked = results.get(scroll);
            release(0, 0);
        } else if (form) {
            for (EditBox box : args) if (box.isFocused()) box.keyPressed(key, scan, modifiers);
        } else search.keyPressed(key, scan, modifiers);
    }

    void type(char ch, int modifiers) {
        if (!form) search.charTyped(ch, modifiers);
        else for (EditBox box : args) if (box.isFocused()) box.charTyped(ch, modifiers);
    }
}
