package com.hbm.ntm.client.guide;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.screen.LegacyGuiElements;
import com.hbm.ntm.registry.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** The legacy QMAW layout, with Unicode-safe wrapping for the Chinese resource pages. */
public final class QmawScreen extends Screen {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/gui_wiki.png");
    private static final ResourceLocation FLIX = new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/gui_wiki_flix.png");
    private static final Pattern TOKENS = Pattern.compile("<br>|\\[\\[(.*?)]]|<item:([a-z0-9_.-]+:[a-z0-9_./-]+)>|[^<\\[]+|.", Pattern.DOTALL);
    private static final Pattern WORDS = Pattern.compile("\\S+\\s*|\\s+");
    private static final int WIDTH = 340, HEIGHT = 224, TEXT_WIDTH = 311;
    private Component tutorialLabel;
    private final String pageName;
    private final List<String> back = new ArrayList<>(), forward = new ArrayList<>();
    private final List<List<Element>> lines = new ArrayList<>();
    private final List<LinkHit> hits = new ArrayList<>();
    private QmawLibrary.Page page;
    private int left, top, scroll;
    private boolean dragging;
    private long generation;
    private String language;

    public QmawScreen(QmawLibrary.Page page) {
        super(Component.literal(page.title(net.minecraft.client.Minecraft.getInstance().getLanguageManager().getSelected())));
        pageName = page.name();
        this.page = page;
    }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        layout();
    }

    private void layout() {
        generation = QmawLibrary.generation();
        language = minecraft.getLanguageManager().getSelected();
        QmawLibrary.Page updated = QmawLibrary.page(pageName);
        if (updated != null) page = updated;
        tutorialLabel = Component.translatable(page.source().has("tutorial_label")
                ? page.source().get("tutorial_label").getAsString() : "gui.hbm_ntm_rebirth.guide.ports");
        lines.clear();
        lines.add(new ArrayList<>());
        BreakIterator breaks = language.equals("zh_cn") ? BreakIterator.getLineInstance(Locale.SIMPLIFIED_CHINESE) : null;
        var matcher = TOKENS.matcher(page.content(language));
        while (matcher.find()) {
            String token = matcher.group();
            if (token.equals("<br>")) {
                lines.add(new ArrayList<>());
            } else if (matcher.group(1) != null) {
                String link = matcher.group(1);
                int pipe = link.indexOf('|');
                String target = pipe < 0 ? link : link.substring(pipe + 1);
                String label = pipe < 0 ? link : link.substring(0, pipe);
                var destination = QmawLibrary.page(target);
                append(label, target, destination == null ? ItemStack.EMPTY : destination.icon());
            } else if (matcher.group(2) != null) {
                // Use the inventory model and translated item name even without a wiki page.
                var id = new ResourceLocation(matcher.group(2));
                var item = ForgeRegistries.ITEMS.getValue(id);
                ItemStack stack = item == null ? ItemStack.EMPTY : item.getDefaultInstance();
                append(stack.isEmpty() ? id.toString() : stack.getHoverName().getString(), null, stack);
            } else if (breaks != null) {
                // Chinese can wrap between characters. Don't move an entire clause just
                // because the previous link or a Latin model name used part of the line.
                breaks.setText(token);
                int start = breaks.first();
                for (int end = breaks.next(); end != BreakIterator.DONE; start = end, end = breaks.next()) {
                    append(token.substring(start, end), null, ItemStack.EMPTY);
                }
            } else {
                var words = WORDS.matcher(token);
                while (words.find()) append(words.group(), null, ItemStack.EMPTY);
            }
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, lines.size() - 1));
    }

    private void append(String text, String link, ItemStack icon) {
        while (!text.isEmpty()) {
            List<Element> line = lines.get(lines.size() - 1);
            int used = line.stream().mapToInt(Element::width).sum();
            int iconWidth = icon.isEmpty() ? 0 : 18;
            int available = TEXT_WIDTH - used - iconWidth;
            int width = font.width(text);
            if (width > available && used > 0) {
                lines.add(new ArrayList<>());
                continue;
            }
            if (used == 0 && text.isBlank()) return;
            String part = width <= available ? text : font.plainSubstrByWidth(text, Math.max(1, available));
            if (part.isEmpty()) part = text.substring(0, Character.charCount(text.codePointAt(0)));
            int partWidth = part.length() == text.length() ? width : font.width(part);
            // Keep CJK line breaks granular without submitting a draw call per character.
            if (link == null && icon.isEmpty() && !line.isEmpty() && line.get(line.size() - 1).link() == null
                    && line.get(line.size() - 1).icon().isEmpty()) {
                Element previous = line.remove(line.size() - 1);
                line.add(new Element(previous.text() + part, null, ItemStack.EMPTY, previous.width() + partWidth));
            } else {
                line.add(new Element(part, link, icon, partWidth + iconWidth));
            }
            text = text.substring(part.length());
            icon = ItemStack.EMPTY;
            if (!text.isEmpty()) lines.add(new ArrayList<>());
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (generation != QmawLibrary.generation() || !language.equals(minecraft.getLanguageManager().getSelected())) layout();
        graphics.fill(0, 0, width, height, 0xE0000000);
        graphics.blit(TEXTURE, left, top, 0, 0, 170, HEIGHT);
        graphics.blit(TEXTURE, left + 170, top, 52, 0, 30, HEIGHT);
        graphics.blit(TEXTURE, left + 200, top, 52, 0, 140, HEIGHT);
        if (!back.isEmpty()) graphics.blit(TEXTURE, left + 3, top + 3, 204, 0, 18, 18);
        if (!forward.isEmpty()) graphics.blit(TEXTURE, left + 21, top + 3, 222, 0, 18, 18);
        int slider = 25 + (lines.size() <= 1 ? 0 : (int) (180D * scroll / (lines.size() - 1)));
        graphics.blit(TEXTURE, left + WIDTH - 15, top + slider, 192, 0, 12, 16);
        hits.clear();
        if (atEnd()) {
            graphics.blit(FLIX, left + 60, top + HEIGHT - 84, 0, 0, 80, 80);
            graphics.blit(FLIX, left + 140, top + HEIGHT - 60, 0, 80, 77, 39);
        } else {
            int y = top + 30;
            graphics.enableScissor(left + 7, top + 25, left + 318, top + 219);
            for (int i = scroll; i < lines.size(); i++) {
                List<Element> line = lines.get(i);
                int lineHeight = line.stream().mapToInt(e -> e.icon().isEmpty() ? font.lineHeight : 16).max().orElse(font.lineHeight);
                if (y + lineHeight > top + 219) break;
                int x = left + 7;
                for (Element element : line) {
                    int ey = y + (lineHeight - (element.icon().isEmpty() ? font.lineHeight : 16)) / 2;
                    boolean over = inside(mouseX, mouseY, x, ey, element.width(), Math.max(font.lineHeight, element.icon().isEmpty() ? 0 : 16));
                    int color = 0xFFFFFF;
                    if (element.link() != null) {
                        color = QmawLibrary.page(element.link()) == null ? 0xFF7F7F : over ? 0xFFD800 : 0x0094FF;
                        hits.add(new LinkHit(x, ey, element.width(), lineHeight, element.link()));
                    }
                    int tx = x;
                    if (!element.icon().isEmpty()) {
                        graphics.renderItem(element.icon(), x, ey - 1);
                        graphics.renderItemDecorations(font, element.icon(), x, ey - 1);
                        tx += 18;
                        ey += (16 - font.lineHeight) / 2;
                    }
                    graphics.drawString(font, element.text(), tx, ey, color, false);
                    x += element.width();
                }
                y += lineHeight + 2;
            }
            graphics.disableScissor();
        }
        int titleX = left + 43, titleY = top + 5;
        if (!page.icon().isEmpty()) {
            graphics.renderItem(page.icon(), titleX, top + 4);
            graphics.renderItemDecorations(font, page.icon(), titleX, top + 4);
            titleX += 18;
            titleY += (16 - font.lineHeight) / 2;
        }
        int titleEnd = left + WIDTH - 8;
        if (page.tutorial() != null) {
            int x = titleEnd - font.width(tutorialLabel);
            graphics.drawString(font, tutorialLabel, x, top + 8, overPorts(mouseX, mouseY) ? 0xFFD800 : 0x0094FF, false);
            titleEnd = x - 6;
        }
        String heading = page.title(language);
        float titleScale = Math.min(1F, (float) (titleEnd - titleX) / Math.max(1, font.width(heading)));
        graphics.pose().pushPose();
        graphics.pose().translate(titleX, titleY, 0);
        graphics.pose().scale(titleScale, titleScale, 1F);
        graphics.drawString(font, heading, 0, 0, 0xFFFFFF, false);
        graphics.pose().popPose();
    }

    private boolean atEnd() { return lines.size() > 1 && scroll == lines.size() - 1; }
    private boolean overPorts(double x, double y) {
        int w = font.width(tutorialLabel);
        return inside(x, y, left + WIDTH - 8 - w, top + 4, w, 16);
    }
    private static boolean inside(double x, double y, int bx, int by, int w, int h) {
        return x >= bx && x < bx + w && y >= by && y < by + h;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        var tutorial = page.tutorial();
        if (tutorial != null && overPorts(x, y)) {
            LegacyGuiElements.playClickSound();
            minecraft.setScreen(new JarTutorialScreen(tutorial, this));
            return true;
        }
        if (inside(x, y, left + 3, top + 3, 18, 18)) { history(false); return true; }
        if (inside(x, y, left + 21, top + 3, 18, 18)) { history(true); return true; }
        if (inside(x, y, left + WIDTH - 15, top + 25, 12, 191)) {
            dragging = true; drag(y); return true;
        }
        if (atEnd() && inside(x, y, left + 60, top + HEIGHT - 84, 80, 80)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.ALARM_SINGER.get(), 1F));
            return true;
        }
        for (LinkHit hit : hits) {
            if (inside(x, y, hit.x(), hit.y(), hit.width(), hit.height())) {
                var target = QmawLibrary.page(hit.link());
                if (target != null) {
                    QmawScreen next = new QmawScreen(target);
                    next.back.addAll(back);
                    next.back.add(pageName);
                    LegacyGuiElements.playClickSound();
                    minecraft.setScreen(next);
                }
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    private void history(boolean ahead) {
        List<String> source = ahead ? forward : back;
        if (source.isEmpty()) return;
        var target = QmawLibrary.page(source.get(source.size() - 1));
        if (target == null) return;
        QmawScreen next = new QmawScreen(target);
        next.back.addAll(back);
        next.forward.addAll(forward);
        (ahead ? next.forward : next.back).remove(source.size() - 1);
        (ahead ? next.back : next.forward).add(pageName);
        LegacyGuiElements.playClickSound();
        minecraft.setScreen(next);
    }

    private void drag(double y) { scroll = Mth.clamp((int) Math.round((lines.size() - 1) * Mth.clamp((y - top - 33) / 175D, 0D, 1D)), 0, lines.size() - 1); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragging && button == 0) { drag(y); return true; }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) dragging = false;
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseScrolled(double x, double y, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, lines.size() - 1);
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_LEFT) { history(false); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT) { history(true); return true; }
        if (minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }
    private record Element(String text, String link, ItemStack icon, int width) { }
    private record LinkHit(int x, int y, int width, int height, String link) { }
}
