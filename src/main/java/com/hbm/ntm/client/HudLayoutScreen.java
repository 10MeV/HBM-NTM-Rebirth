package com.hbm.ntm.client;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import com.hbm.ntm.client.HudLayout.Box;
import com.hbm.ntm.client.overlay.LegacyHevHudRenderer;
import com.hbm.ntm.client.overlay.LegacyLookOverlayRenderer;
import com.hbm.ntm.client.overlay.ToolAbilityHudRenderer;
import com.hbm.ntm.client.renderer.SednaGunHudRenderer;
import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.config.HudPanel;
import com.hbm.ntm.config.HudPosition;
import com.hbm.ntm.registry.ModItems;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Real HUD passes report their bounds before the screen is drawn. Only the missing selection needs a sample. */
public final class HudLayoutScreen extends Screen {
    private static final HudPanel[] PANELS = HudPanel.values();
    private static final int GOLD = 0xFFFFC458;
    private static final int WARNING = 0xFFFF8667;
    private static final int TEXT = 0xFFF1F5F7;
    private static final int SOFT = 0xFFB5C5CD;
    private static final int DARK = 0xF2141B21;
    private static final int ROW = 16;
    private static final int BAR = 40;
    private static final String PREFIX = "gui.hbm_ntm_rebirth.hud_layout.";
    private final EnumMap<HudPanel, HudPosition> changes = new EnumMap<>(HudPanel.class);
    private final Component[] labels = new Component[PANELS.length];
    private final Component previewLabel = text("preview");
    private final Component warning = text("overlap");
    private final Component notice = text("notice");
    private final Box[] captured = new Box[PANELS.length];
    private final Box[] visible = new Box[PANELS.length];
    private final ItemStack ammo = new ItemStack(ModItems.AMMO_STANDARD_R556_FMJ.get());
    private final LegacyLookOverlay look = LegacyLookOverlay.withTitle(
            Component.translatable("block.hbm_ntm_rebirth.machine_solidifier"), List.of(Component.literal("12,500 / 25,000 HE")));
    private final LegacyLookOverlay state = LegacyLookOverlay.withTitle(
            Component.translatable("text.hbm_ntm_rebirth.0ffd43f5886b"), List.of(Component.literal("minecraft:stone")));

    private HudPanel selected = HudPanel.JETPACK;
    private Control selector;
    private Component guide;
    private int barLeft, barWidth, barTop, menuRow, cursor;
    private boolean bottom, menu, moving, sample, autoDock = true;
    private int grabX, grabY;

    public HudLayoutScreen() {
        super(text("title"));
        for (HudPanel panel : PANELS) labels[panel.ordinal()] = text("panel." + panel.id);
    }

    private static Component text(String key) {
        return Component.translatable(PREFIX + key);
    }

    HudPosition position(HudPanel panel) {
        HudPosition draft = changes.get(panel);
        return draft != null ? draft : panel.position();
    }

    void capture(HudPanel panel, Box bounds) {
        captured[panel.ordinal()] = bounds;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        // All feedback in the layout editor is visual. Leave the global narrator setting alone.
    }

    @Override
    protected void init() {
        Arrays.fill(captured, null);
        Arrays.fill(visible, null);
        moving = menu = false;
        autoDock = true;
        Component reset = text("reset");
        Component all = text("reset_all");
        int singleWidth = font.width(reset) + 12;
        int allWidth = font.width(all) + 12;
        int cancelWidth = font.width(CommonComponents.GUI_CANCEL) + 12;
        int doneWidth = Math.max(38, font.width(CommonComponents.GUI_DONE) + 14);
        int controls = singleWidth + allWidth + cancelWidth + doneWidth + 24;
        int selectorWidth = Math.max(116, Arrays.stream(labels).mapToInt(font::width).max().orElse(0) + 24);
        int brand = width >= controls + selectorWidth + 66 ? 50 : 0;
        selectorWidth = Math.min(selectorWidth, width - 8 - controls - brand);
        barWidth = controls + selectorWidth + brand;
        barLeft = (width - barWidth) / 2;
        int x = barLeft + 5 + brand;
        selector = addRenderableWidget(new Control(x, selectorWidth, labels[selected.ordinal()], this::toggleMenu, false));
        x += selectorWidth + 3;
        addRenderableWidget(new Control(x, singleWidth, reset, this::reset, false));
        x += singleWidth + 3;
        addRenderableWidget(new Control(x, allWidth, all, this::resetAll, false));
        x += allWidth + 5;
        addRenderableWidget(new Control(x, cancelWidth, CommonComponents.GUI_CANCEL, this::onClose, false));
        x += cancelWidth + 3;
        addRenderableWidget(new Control(x, doneWidth, CommonComponents.GUI_DONE, this::save, true));
        guide = text("guide");
        if (font.width(guide) > barWidth - 10) guide = text("compact");
        menuRow = Math.max(11, Math.min(ROW, (height - BAR - 18) / PANELS.length));
        dock(bottom);
    }

    private void dock(boolean below) {
        bottom = below;
        barTop = below ? height - BAR - 5 : 5;
        for (var child : children()) {
            if (child instanceof Control control) control.setY(barTop + 4);
        }
    }

    private void select(HudPanel panel) {
        selected = panel;
        selector.setMessage(labels[panel.ordinal()]);
        autoDock = true;
        menu = false;
    }

    private void toggleMenu() {
        menu = !menu;
        cursor = selected.ordinal();
    }

    private void reset() {
        changes.put(selected, HudPosition.AUTO);
        autoDock = true;
    }

    private void resetAll() {
        for (HudPanel panel : PANELS) changes.put(panel, HudPosition.AUTO);
        autoDock = true;
    }

    private void save() {
        HbmClientConfig.saveHudPositions(changes);
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (minecraft.player == null) return;
        // A release outside the window may never reach mouseReleased.
        if (moving && !minecraft.isWindowActive()) {
            moving = false;
            autoDock = true;
        }
        g.pose().pushPose();
        try {
            // Vanilla item icons can write depth well above z=0. Keep the editing controls on top.
            g.pose().translate(0, 0, 310);
            g.fill(0, 0, width, height, 0x45070C11);
            sample = captured[selected.ordinal()] == null;
            if (sample) preview(g);
            // An item in the preview may have written depth in front of the dropdown.
            g.pose().translate(0, 0, 210);
            System.arraycopy(captured, 0, visible, 0, visible.length);
            Arrays.fill(captured, null);
            Box box = visible[selected.ordinal()];
            if (box != null && autoDock) {
                if (box.x() < barLeft + barWidth && box.x() + box.width() > barLeft
                        && box.y() < barTop + BAR + 3 && box.y() + box.height() > barTop - 3) {
                    dock(!bottom);
                }
                autoDock = false;
            }
            HudPanel hover = menu || moving || overBar(mouseX, mouseY) ? null : panelAt(mouseX, mouseY);
            boolean overlap = false;
            for (HudPanel panel : PANELS) {
                Box bounds = visible[panel.ordinal()];
                if (bounds != null && panel != selected) {
                    boolean collision = box != null && box.overlaps(bounds);
                    overlap |= collision;
                    outline(g, bounds, collision ? WARNING : hover == panel ? TEXT : 0xAB96B2BD);
                }
            }
            if (box != null) {
                if (moving) guides(g, box);
                outline(g, box, overlap ? WARNING : GOLD);
                caption(g, selected, box, sample, overlap);
            }
            if (!overlap && hover != null && hover != selected) caption(g, hover, visible[hover.ordinal()], false, false);
            if (!moving) {
                g.fill(barLeft, barTop, barLeft + barWidth, barTop + BAR, DARK);
                g.renderOutline(barLeft, barTop, barWidth, BAR, 0xFF50606B);
                if (selector.getX() > barLeft + 5) {
                    g.drawString(font, "HBM", barLeft + 7, barTop + 10, GOLD, false);
                    g.drawString(font, "HUD", barLeft + 29, barTop + 10, TEXT, false);
                }
                g.drawString(font, guide, (width - font.width(guide)) / 2, barTop + 27, SOFT, false);
                super.render(g, mouseX, mouseY, partial);
                if (menu) renderMenu(g, mouseX, mouseY);
            }
        } finally {
            g.pose().popPose();
        }
    }

    private void preview(GuiGraphics g) {
        switch (selected) {
            case JETPACK -> ModularJetpackHud.render(g, width, height, minecraft.player, ModularJetpackItem.worn(minecraft.player));
            case GEIGER -> RadiationHud.draw(g, width, height, 365, 12);
            case ARMOR -> ArmorModuleHud.preview(g, width, height);
            case DASH -> DashHud.draw(g, width, height, 3, 75, true);
            case HEV -> LegacyHevHudRenderer.preview(g, width, height);
            case AMMO, AMMO_LEFT -> SednaGunHudRenderer.preview(g, width, height, selected, ammo);
            case TOOL -> ToolAbilityHudRenderer.preview(g, width, height);
            case NOTICES -> ClientInformMessages.preview(g, width, height, notice);
            case LOOK, BLOCK_STATE -> LegacyLookOverlayRenderer.renderPanel(g, width, height, selected,
                    selected == HudPanel.LOOK ? look : state);
        }
    }

    private static void outline(GuiGraphics g, Box box, int color) {
        g.renderOutline(box.x() - 2, box.y() - 2, box.width() + 4, box.height() + 4, color);
    }

    private void guides(GuiGraphics g, Box box) {
        int cx = box.x() + box.width() / 2;
        int cy = box.y() + box.height() / 2;
        int line = 0x86FFC458;
        if (Math.abs(cx - width / 2) <= 1) g.vLine(width / 2, 0, height, line);
        if (Math.abs(cy - height / 2) <= 1) g.hLine(0, width, height / 2, line);
    }

    private void caption(GuiGraphics g, HudPanel panel, Box box, boolean example, boolean overlap) {
        String caption = labels[panel.ordinal()].getString() + (example ? " · " + previewLabel.getString() : "")
                + (overlap ? " · " + warning.getString() : "")
                + "  " + box.x() + ", " + box.y();
        int w = font.width(caption) + 8;
        int x = Mth.clamp(box.x() - 2, 0, Math.max(0, width - w));
        int y = box.y() >= 16 ? box.y() - 15 : box.y() + box.height() + 2;
        y = Mth.clamp(y, 0, Math.max(0, height - 13));
        g.fill(x, y, x + w, y + 13, DARK);
        g.drawString(font, caption, x + 4, y + 3, overlap ? WARNING : panel == selected ? GOLD : TEXT, false);
    }

    private int menuTop() {
        return bottom ? barTop - 6 - PANELS.length * menuRow : barTop + BAR + 6;
    }

    private int menuIndex(double x, double y) {
        if (x < selector.getX() || x >= selector.getX() + selector.getWidth() || y < menuTop()) return -1;
        int index = (int) (y - menuTop()) / menuRow;
        return index < PANELS.length ? index : -1;
    }

    private void renderMenu(GuiGraphics g, int mouseX, int mouseY) {
        int left = selector.getX();
        int right = left + selector.getWidth();
        int top = menuTop();
        int hover = menuIndex(mouseX, mouseY);
        g.fill(left - 2, top - 2, right + 2, top + PANELS.length * menuRow + 2, 0xFF141B21);
        g.renderOutline(left - 2, top - 2, right - left + 4, PANELS.length * menuRow + 4, 0xFF667987);
        for (int i = 0; i < PANELS.length; i++) {
            int y = top + i * menuRow;
            boolean highlight = i == (hover >= 0 ? hover : cursor);
            if (highlight) g.fill(left, y, right, y + menuRow, 0xFF374753);
            if (visible[i] != null && (i != selected.ordinal() || !sample)) {
                g.fill(left + 4, y + menuRow / 2 - 2, left + 7, y + menuRow / 2 + 1, 0xFF79E6B4);
            }
            g.drawString(font, labels[i], left + 11, y + (menuRow - 8) / 2,
                    i == selected.ordinal() ? GOLD : highlight ? TEXT : SOFT, false);
        }
    }

    private HudPanel panelAt(double x, double y) {
        Box current = visible[selected.ordinal()];
        if (current != null && current.contains(x, y)) return selected;
        for (HudPanel panel : PANELS) {
            Box box = visible[panel.ordinal()];
            if (box != null && box.contains(x, y)) return panel;
        }
        return null;
    }

    private boolean overBar(double x, double y) {
        return x >= barLeft && x < barLeft + barWidth && y >= barTop && y < barTop + BAR;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (menu) {
            int index = menuIndex(x, y);
            menu = false;
            if (index >= 0) select(PANELS[index]);
            return true;
        }
        if (overBar(x, y)) return super.mouseClicked(x, y, button);
        HudPanel panel = panelAt(x, y);
        if (panel == null) return false;
        select(panel);
        Box box = visible[panel.ordinal()];
        grabX = (int) x - box.x();
        grabY = (int) y - box.y();
        moving = true;
        autoDock = false;
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!moving || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseDragged(x, y, button, dx, dy);
        move((int) x - grabX, (int) y - grabY, false);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (moving && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            moving = false;
            autoDock = true;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    private void move(int x, int y, boolean relative) {
        Box box = visible[selected.ordinal()];
        if (box == null) return;
        HudPosition previous = position(selected);
        int left = previous.x(width, box.width(), box.x());
        int top = previous.y(height, box.height(), box.y());
        if (relative) {
            x += left;
            y += top;
        }
        if (x == left && y == top) return;
        changes.put(selected, previous.moveTo(x, y, width - box.width(), height - box.height()));
        autoDock = !moving;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (menu) menu = false;
            else onClose();
            return true;
        }
        if (moving) return true;
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        if (menu) {
            if (enter) select(PANELS[cursor]);
            else if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_TAB) {
                boolean back = key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_TAB && shift;
                cursor = Math.floorMod(cursor + (back ? -1 : 1), PANELS.length);
            }
            return true;
        }
        int step = shift ? 10 : 1;
        switch (key) {
            case GLFW.GLFW_KEY_TAB -> select(PANELS[Math.floorMod(selected.ordinal() + (shift ? -1 : 1), PANELS.length)]);
            case GLFW.GLFW_KEY_LEFT -> move(-step, 0, true);
            case GLFW.GLFW_KEY_RIGHT -> move(step, 0, true);
            case GLFW.GLFW_KEY_UP -> move(0, -step, true);
            case GLFW.GLFW_KEY_DOWN -> move(0, step, true);
            case GLFW.GLFW_KEY_SPACE -> dock(!bottom);
            case GLFW.GLFW_KEY_R -> reset();
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> save();
            default -> { return super.keyPressed(key, scanCode, modifiers); }
        }
        return true;
    }

    private final class Control extends AbstractButton {
        private final Runnable action;
        private final boolean primary;

        Control(int x, int width, Component label, Runnable action, boolean primary) {
            super(x, 0, width, 19, label);
            this.action = action;
            this.primary = primary;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean hot = isHovered() || this == selector && menu;
            int x = getX();
            int y = getY();
            int color = primary ? 0xFF171D23 : hot ? GOLD : TEXT;
            g.fill(x, y, x + width, y + height, primary ? (hot ? 0xFFFFDD8D : GOLD) : hot ? 0xFF394854 : 0xFF26323C);
            if (!primary && hot) g.renderOutline(x, y, width, height, GOLD);
            int space = width - (this == selector ? 16 : 6);
            String label = font.plainSubstrByWidth(getMessage().getString(), space);
            g.drawString(font, label, x + 3 + (space - font.width(label)) / 2, y + 6, color, false);
            if (this == selector) {
                for (int i = 0; i < 3; i++) {
                    int dy = bottom == menu ? i : 2 - i;
                    g.hLine(x + width - 11 + i, x + width - 7 - i, y + 8 + dy, GOLD);
                }
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            // See HudLayoutScreen.updateNarrationState.
        }
    }
}
