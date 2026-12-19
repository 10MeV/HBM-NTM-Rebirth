package com.hbm.ntm.client;

import com.hbm.ntm.client.renderer.SednaGunHudRenderer;
import com.hbm.ntm.config.HudPanel;
import com.hbm.ntm.config.HudPosition;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/** The caller supplies its real footprint in scaled GUI pixels, including any secondary rows. */
public final class HudLayout {
    private static final Box[] LAST = new Box[HudPanel.values().length];

    private HudLayout() {}

    public record Box(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }

        boolean overlaps(Box other) {
            return x < other.x + other.width && x + width > other.x
                    && y < other.y + other.height && y + height > other.y;
        }
    }

    private static HudLayoutScreen editor() {
        Minecraft client = Minecraft.getInstance();
        return client != null && client.screen instanceof HudLayoutScreen screen ? screen : null;
    }

    public static boolean editing() {
        return editor() != null;
    }

    private static boolean automatic(HudPanel panel) {
        HudLayoutScreen screen = editor();
        return (screen == null ? panel.position() : screen.position(panel)).equals(HudPosition.AUTO);
    }

    /** Only automatic lower corners move. Explicit coordinates win even while editing. */
    static boolean coversHotbar(HudPanel panel, int screenWidth, float left, float right) {
        int center = screenWidth / 2;
        boolean leftSide = left + right < center * 2;
        float distance = leftSide ? center - right : left - center;
        if (distance >= SednaGunHudRenderer.HOTBAR_EXTENT + 3 || !automatic(panel)) return false;
        if (distance < 94) return true;

        Minecraft client = Minecraft.getInstance();
        Player player = client.player;
        // Keep the attack indicator's space between attacks, so the HUD doesn't jump on each hit.
        boolean mainSide = (player.getMainArm() == HumanoidArm.LEFT) == leftSide;
        if (mainSide ? distance < 118 && client.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR
                : distance < 124 && !player.getOffhandItem().isEmpty()) return true;
        return SednaGunHudRenderer.hasPanel(player.getMainHandItem(), leftSide)
                && automatic(leftSide ? HudPanel.AMMO_LEFT : HudPanel.AMMO);
    }

    /** Skip measuring variable text in renderers that never needed that measurement by default. */
    public static boolean needsLayout(HudPanel panel) {
        return editing() || !panel.position().equals(HudPosition.AUTO);
    }

    public static Box place(HudPanel panel, int screenWidth, int screenHeight, int originalX, int originalY,
                            int width, int height) {
        HudLayoutScreen editor = editor();
        HudPosition position = editor == null ? panel.position() : editor.position(panel);
        int x = position.x(screenWidth, width, originalX);
        int y = position.y(screenHeight, height, originalY);
        int index = panel.ordinal();
        Box box = LAST[index];
        if (box == null || box.x != x || box.y != y || box.width != width || box.height != height) {
            LAST[index] = box = new Box(x, y, width, height);
        }
        if (editor != null) editor.capture(panel, box);
        return box;
    }
}
