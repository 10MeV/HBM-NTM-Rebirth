package com.hbm.ntm.client.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** ActorFancyPanel's source bevel, arrow atlas, text and item layout. */
final class JarPanelRenderer {
    static final ResourceLocation UTILITY = new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/gui_utility.png");
    private final Map<JsonObject, Layout> layouts = new IdentityHashMap<>();
    private final Font font;
    JarPanelRenderer(Font font) { this.font = font; }
    void draw(GuiGraphics graphics, JsonObject data, int width, int height, Matrix4fc view) {
        Layout layout = layouts.computeIfAbsent(data, this::layout);
        int anchorX, anchorY;
        String orientation = data.get("orientation").getAsString();
        var colors = data.getAsJsonArray("colors");
        int bright = colors.get(0).getAsInt(), frame = colors.get(1).getAsInt(), dark = colors.get(2).getAsInt(), bg = colors.get(3).getAsInt();
        if (data.has("highlight")) {
            // Opposite corners on a face shown head-on. Point to the outline, not over the opening.
            var box = data.getAsJsonArray("highlight");
            var a = project(view, box, 0);
            var b = project(view, box, 3);
            int left = Math.round(Math.min(a.x, b.x)), right = Math.round(Math.max(a.x, b.x));
            int top = Math.round(Math.min(a.y, b.y)), bottom = Math.round(Math.max(a.y, b.y));
            graphics.renderOutline(left - 1, top - 1, right - left + 3, bottom - top + 3, bg);
            graphics.renderOutline(left, top, right - left + 1, bottom - top + 1, frame);
            anchorX = switch (orientation) {
                case "LEFT" -> right + 1;
                case "RIGHT" -> left - 1;
                default -> (left + right) / 2;
            };
            anchorY = switch (orientation) {
                case "TOP" -> bottom + 1;
                case "BOTTOM" -> top - 1;
                default -> (top + bottom) / 2;
            };
        } else if (data.has("anchor")) {
            // Project the coupling face through the very same camera used for the machine.
            var projected = project(view, data.getAsJsonArray("anchor"), 0);
            anchorX = Math.round(projected.x);
            anchorY = Math.round(projected.y);
        } else {
            anchorX = width / 2 + data.get("x").getAsInt();
            anchorY = height / 2 + data.get("y").getAsInt();
        }
        int x = anchorX, y = anchorY;
        switch (orientation) {
            case "TOP" -> { x -= layout.width / 2; y += 15; }
            case "BOTTOM" -> { x -= layout.width / 2; y -= layout.height + 15; }
            case "LEFT" -> { x += 15; y -= layout.height / 2; }
            case "RIGHT" -> { x -= layout.width + 15; y -= layout.height / 2; }
            default -> { x -= layout.width / 2; y -= layout.height / 2; }
        }
        int w = layout.width, h = layout.height;
        // Keep localized text inside the viewport while retaining the source pointer anchor.
        if (width >= w + 10) x = Math.max(5, Math.min(x, width - w - 5));
        int bottomMargin = data.has("anchor") || data.has("highlight") ? 46 : 5;
        if (height >= h + 5 + bottomMargin) y = Math.max(5, Math.min(y, height - h - bottomMargin));
        else if (height >= h + 10) y = Math.max(5, Math.min(y, height - h - 5));
        int pointerX = Math.max(x, Math.min(anchorX - 7, x + w - 14));
        int pointerY = Math.max(y, Math.min(anchorY - 7, y + h - 14));
        graphics.fill(x - 5, y - 5, x + w + 5, y + h + 5, frame);
        graphics.fill(x - 5, y - 5, x - 4, y + h + 4, bright);
        graphics.fill(x - 5, y - 5, x + w + 4, y - 4, bright);
        graphics.fill(x + w + 2, y - 2, x + w + 3, y + h + 3, bright);
        graphics.fill(x - 2, y + h + 2, x + w + 3, y + h + 3, bright);
        graphics.fill(x - 3, y - 3, x - 2, y + h + 2, dark);
        graphics.fill(x - 3, y - 3, x + w + 2, y - 2, dark);
        graphics.fill(x + w + 4, y - 4, x + w + 5, y + h + 5, dark);
        graphics.fill(x - 4, y + h + 4, x + w + 5, y + h + 5, dark);
        graphics.fill(x - 2, y - 2, x + w + 2, y + h + 2, bg);
        switch (orientation) {
            case "TOP" -> arrow(graphics, pointerX, y - 15, 40, 14, 14, 10, bright, frame, dark, bg);
            case "BOTTOM" -> arrow(graphics, pointerX, y + h + 5, 54, 14, 14, 10, bright, frame, dark, bg);
            case "LEFT" -> arrow(graphics, x - 15, pointerY, 40, 0, 10, 14, bright, frame, dark, bg);
            case "RIGHT" -> arrow(graphics, x + w + 5, pointerY, 50, 0, 10, 14, bright, frame, dark, bg);
            default -> { }
        }
        for (List<Element> line : layout.lines) {
            int lineHeight = line.stream().mapToInt(Element::height).max().orElse(font.lineHeight);
            int dx = 0;
            for (Element e : line) {
                if (dx > 0) dx += 2;
                if (e.stack != null) {
                    if (e.zero) {
                        graphics.fill(x + dx - 1, y + lineHeight / 2 - 9, x + dx + 17, y + lineHeight / 2 + 17, 0xFFFF0000);
                        graphics.fill(x + dx, y + lineHeight / 2 - 8, x + dx + 16, y + lineHeight / 2 + 16, 0xFFB0B0B0);
                    }
                    graphics.renderItem(e.stack, x + dx, y + lineHeight / 2 - 8);
                    graphics.renderItemDecorations(font, e.stack, x + dx, y + lineHeight / 2 - 8);
                } else graphics.drawString(font, e.text, x + dx, y + lineHeight / 2 - font.lineHeight / 2, 0xFFFFFF, false);
                dx += e.width;
            }
            y += lineHeight + 2;
        }
    }
    private static Vector3f project(Matrix4fc view, JsonArray points, int offset) {
        return view.transformPosition(points.get(offset).getAsFloat(), points.get(offset + 1).getAsFloat(),
                points.get(offset + 2).getAsFloat(), new Vector3f());
    }
    private void arrow(GuiGraphics g, int x, int y, int u, int v, int w, int h, int... colors) {
        for (int i = 0; i < colors.length; i++) {
            int c = colors[i];
            g.setColor((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F, (c >>> 24) / 255F);
            g.blit(UTILITY, x, y, u + 28 * i, v, w, h);
        }
        g.setColor(1, 1, 1, 1);
    }
    private String text(JsonElement e) {
        return e.isJsonObject() ? Component.translatable(e.getAsJsonObject().get("translate").getAsString()).getString() : e.getAsString();
    }
    private Layout layout(JsonObject data) {
        List<List<Element>> lines = new ArrayList<>();
        int wrap = data.get("wrap").getAsInt(), width = 0, height = 0;
        for (var raw : data.getAsJsonArray("lines")) {
            var line = raw.getAsJsonArray();
            if (wrap > 0 && line.size() == 1 && !(line.get(0).isJsonObject() && line.get(0).getAsJsonObject().has("id"))) {
                for (var fragment : font.split(Component.literal(text(line.get(0))), wrap)) lines.add(List.of(new Element(fragment, null, false, font.width(fragment), font.lineHeight)));
            } else {
                List<Element> elements = new ArrayList<>();
                for (var e : line) {
                    if (e.isJsonObject() && e.getAsJsonObject().has("id")) {
                        JsonObject stack = e.getAsJsonObject();
                        elements.add(new Element(null, GuideStackResolver.resolve(stack), stack.get("count").getAsInt() == 0, 18, 18));
                    } else {
                        String value = text(e);
                        elements.add(new Element(Component.literal(value).getVisualOrderText(), null, false, font.width(value), font.lineHeight));
                    }
                }
                lines.add(elements);
            }
        }
        for (var line : lines) {
            // Source getBlockWidth omits the 2px element gaps; preserve that layout.
            width = Math.max(width, line.stream().mapToInt(Element::width).sum());
            if (height > 0) height += 2;
            height += line.stream().mapToInt(Element::height).max().orElse(font.lineHeight);
        }
        return new Layout(lines, width, height);
    }
    static JsonObject title(String key, int y, int[] colors) {
        JsonObject obj = new JsonObject(); obj.addProperty("x", 40); obj.addProperty("y", y); obj.addProperty("wrap", 0); obj.addProperty("orientation", "LEFT");
        var colorArray = new com.google.gson.JsonArray(); for (int c : colors) colorArray.add(c); obj.add("colors", colorArray);
        var lines = new com.google.gson.JsonArray(); var line = new com.google.gson.JsonArray();
        JsonObject text = new JsonObject(); text.addProperty("translate", key); line.add(text); lines.add(line); obj.add("lines", lines);
        return obj;
    }
    private record Element(FormattedCharSequence text, ItemStack stack, boolean zero, int width, int height) { }
    private record Layout(List<List<Element>> lines, int width, int height) { }
}
