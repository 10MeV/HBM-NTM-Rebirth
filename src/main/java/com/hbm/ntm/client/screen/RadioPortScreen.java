package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.RORChinese;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RTTYReaderState;
import com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchReaderBlockEntity;
import com.hbm.ntm.menu.RadioTorchMenu;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.network.ModMessages;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

/** Reader assignments and controller capabilities come from the attached RoR endpoint. */
final class RadioPortScreen extends AbstractContainerScreen<RadioTorchMenu> {
    static final ResourceLocation PANEL = new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_autocal_channels.png");
    private static final int GREEN = 0xAFF394, BLUE = 0x86D9ED, GOLD = 0xFFDC82;
    private final boolean reader;
    private final String[] channels;
    private final String[] fields = new String[RTTYReaderState.SLOT_COUNT];
    private final List<String> options = new ArrayList<>();
    private List<String> matches = List.of();
    private String machine = "";
    private int slot = -1, scroll, saved;
    private boolean polling;
    private EditBox search;

    RadioPortScreen(RadioTorchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 276;
        imageHeight = 218;
        reader = menu.getBlockEntity() instanceof RadioTorchReaderBlockEntity;
        if (menu.getBlockEntity() instanceof RadioTorchReaderBlockEntity device) {
            var state = device.readerState();
            polling = state.polling();
            channels = new String[fields.length];
            for (int i = 0; i < channels.length; i++) {
                channels[i] = state.channel(i);
                fields[i] = state.name(i);
            }
        } else {
            var state = ((RadioTorchControllerBlockEntity) menu.getBlockEntity()).controllerState();
            polling = state.polling();
            channels = new String[]{state.channel()};
        }
    }

    static String tr(String name, Object... args) {
        return Component.translatable("autocal.ports." + name, args).getString();
    }

    static boolean chinese() {
        return "zh_cn".equals(Minecraft.getInstance().getLanguageManager().getSelected());
    }

    static String label(String machine, String raw, boolean command) {
        if (!chinese()) return raw;
        if (command) return RORChinese.commandLabel(raw);
        String key = RORChinese.value(raw).toLowerCase(Locale.ROOT);
        if (key.equals("fill") || key.equals("fillpercent")) {
            String field = machine.contains("tank") ? "液位" : machine.contains("mass_storage") ? "库存" : "电量";
            return field + (key.equals("fill") ? "" : "百分比");
        }
        return RORChinese.valueLabel(key);
    }

    @Override
    protected void init() {
        super.init();
        var attached = MultiblockHelper.resolveOperationalCoreBlockEntity(minecraft.level, menu.getBlockEntity().attachedPos());
        machine = attached == null ? "" : attached.getBlockState().getBlock().getDescriptionId();
        options.clear();
        String prefix = reader ? RORInfo.PREFIX_VALUE : RORInfo.PREFIX_FUNCTION;
        if (attached instanceof RORInfo info) {
            String[] entries = info.getFunctionInfo();
            if (entries != null) for (String entry : entries) {
                if (entry != null && entry.startsWith(prefix)) options.add(entry.substring(prefix.length()));
            }
        }
        rebuild();
    }

    private void rebuild() {
        setFocused(null);
        clearWidgets();
        search = null;
        scroll = 0;
        if (slot >= 0) {
            search = input(11, 60, 113, 25, "");
            search.setHint(Component.literal(tr("search")));
            search.setResponder(this::filter);
            filter("");
            setFocused(search);
        } else {
            for (int i = 0; i < channels.length; i++) {
                int index = i;
                EditBox channel = input(29, 60 + i * 18, 96, 15, channels[i]);
                channel.setResponder(value -> {
                    channels[index] = value;
                    saved = 0;
                });
            }
            matches = List.copyOf(options);
        }
    }

    private void filter(String query) {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        matches = options.stream().filter(field -> (field + " " + label(machine, field, false))
                .toLowerCase(Locale.ROOT).contains(needle)).toList();
        scroll = 0;
    }

    private EditBox input(int x, int y, int w, int limit, String value) {
        return addRenderableWidget(LegacyGuiElements.createLegacyTextField(font, leftPos + x, topPos + y,
                w, 11, limit, value, GREEN));
    }

    private void text(GuiGraphics g, String s, int x, int y, int width, int color) {
        g.drawString(font, font.plainSubstrByWidth(s, width), leftPos + x, topPos + y, color, false);
    }

    private void fill(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + x + w, topPos + y + h, 0xFF000000 | color);
    }

    @Override
    protected void renderBg(GuiGraphics g, float delta, int mouseX, int mouseY) {
        int mx = mouseX - leftPos, my = mouseY - topPos;
        g.blit(PANEL, leftPos, topPos, 0, 0, 276, 218, 512, 256);
        g.blit(PANEL, leftPos + 224, topPos + 11, polling ? 301 : 282, 0, 18, 18, 512, 256);
        g.blit(PANEL, leftPos + 248, topPos + 11, 320, 0, 18, 18, 512, 256);
        text(g, title.getString(), 11, 9, 198, GOLD);
        String name = machine.isEmpty() ? tr("offline") : Component.translatable(machine).getString();
        text(g, name + "  /  " + tr(reader ? "readings" : "actions", options.size()), 11, 22, 201, BLUE);
        if (slot >= 0) {
            text(g, tr("select", slot + 1), 10, 43, 252, 0x302D23);
            fill(g, 6, 55, 123, 17, 0x142718);
            fill(g, 131, 55, 139, 17, 0x484C40);
            if (search.getValue().isEmpty() && search.isFocused()) text(g, tr("search"), 18, 60, 104, 0x839D88);
            text(g, tr("manual"), 135, 60, 67, GOLD);
            text(g, tr("back"), 211, 60, 55, GREEN);
        } else {
            text(g, tr("channel"), 12, 43, 114, 0x302D23);
            text(g, tr(reader ? "choose" : "receiver"), 135, 43, 133, 0x302D23);
            for (int i = 0; i < channels.length; i++) {
                int y = 55 + 18 * i;
                text(g, "" + (i + 1), 12, y + 5, 10, GOLD);
                if (reader) {
                    if (mx >= 131 && mx < 270 && my >= y && my < y + 17)
                        g.renderOutline(leftPos + 131, topPos + y, 139, 17, 0xFFFFD378);
                    boolean empty = fields[i].isBlank();
                    text(g, empty ? tr("pick") : label(machine, fields[i], false), 136, y + 5, 116, empty ? 0x91AF9A : GREEN);
                } else {
                    fill(g, 132, y + 1, 137, 15, 0x21322B);
                    text(g, tr(polling ? "repeat" : "change"), 136, y + 5, 130, GREEN);
                }
            }
        }
        if (slot >= 0 || !reader) {
            fill(g, 6, 73, 264, 126, 0x101E17);
            for (int i = 0; i < 7 && i + scroll < matches.size(); i++) {
                int y = 74 + i * 18;
                String key = matches.get(scroll + i);
                boolean hover = mx >= 6 && mx < 270 && my >= y && my < y + 17;
                fill(g, 7, y, 259, 17, hover ? 0x395040 : i % 2 == 0 ? 0x223329 : 0x19291F);
                String description = label(machine, key, !reader);
                if (!reader) description = description.replace("!", "  /  ").replace(":", " + ");
                text(g, description, 11, y + 5, reader ? 149 : 250, hover ? GOLD : GREEN);
                if (reader) text(g, key, 162, y + 5, 102, BLUE);
            }
            if (matches.isEmpty()) text(g, tr(options.isEmpty() ? "unavailable" : "noMatch"), 13, 91, 247, GOLD);
            if (matches.size() > 7) fill(g, 267, 74 + 107 * scroll / (matches.size() - 7), 2, 16, 0xB8CD9E);
        }
        String hint = saved > 0 ? "sent" : slot >= 0 ? "pickHint" : reader ? "assign" : "controlHint";
        if (options.isEmpty() && slot < 0) hint = "unavailable";
        text(g, tr(hint), 10, 204, 257, saved > 0 ? GOLD : GREEN);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int x, int y) {}

    @Override
    public void render(GuiGraphics g, int x, int y, float delta) {
        RadioTooltips.beginFrame(this);
        renderBackground(g);
        super.render(g, x, y, delta);
        int mx = x - leftPos, my = y - topPos;
        Component hint = null;
        Component detail = RadioTooltips.text("save.required");
        if (my >= 11 && my < 29 && mx >= 224 && mx < 242) {
            hint = Component.literal(tr(polling ? "repeat" : "change"));
            detail = RadioTooltips.text(reader ? "polling.reader" : "polling.controller");
        } else if (my >= 11 && my < 29 && mx >= 248 && mx < 266) {
            hint = Component.literal(tr("save"));
            detail = RadioTooltips.text("save.text");
        } else if (my >= 9 && my < 36 && mx >= 11 && mx < 216) {
            hint = Component.literal(machine.isEmpty() ? tr("offline") : Component.translatable(machine).getString());
            detail = RadioTooltips.text("ports.attached");
        } else if (slot >= 0 && search.isMouseOver(x, y)) {
            hint = RadioTooltips.text("ports.search");
            detail = RadioTooltips.text("ports.manual");
        } else if (slot >= 0 && my >= 55 && my < 72 && mx >= 131 && mx < 270) {
            hint = RadioTooltips.text(mx >= 206 ? "ports.back" : "ports.manual");
        } else if (slot < 0 && mx >= 25 && mx < 129 && my >= 55 && my < 55 + channels.length * 18) {
            hint = RadioTooltips.text(reader ? "ports.readerChannel" : "ports.controllerChannel", (my - 55) / 18 + 1);
            detail = RadioTooltips.text(reader ? "channel.send" : "channel.receive", 15);
        } else if (slot < 0 && !reader && mx >= 131 && mx < 270 && my >= 55 && my < 72) {
            hint = Component.literal(tr(polling ? "repeat" : "change"));
            detail = RadioTooltips.text("polling.controller");
        } else if (slot < 0 && reader && mx >= 131 && mx < 270 && my >= 55 && my < 199) {
            int row = (my - 55) / 18;
            String key = fields[row];
            hint = Component.literal(tr("select", row + 1) + " / "
                    + (key.isEmpty() ? tr("choose") : label(machine, key, false) + " / " + key));
            detail = RadioTooltips.text("ports.choose");
        } else if ((!reader || slot >= 0) && mx >= 6 && mx < 270 && my >= 74 && my < 199) {
            int index = scroll + (my - 74) / 18;
            if (index < matches.size()) {
                String key = matches.get(index);
                hint = Component.literal(label(machine, key, !reader) + " / " + key);
                if (!reader) detail = RadioTooltips.text("ports.command");
                else if (key.toLowerCase(Locale.ROOT).endsWith("percent")) detail = Component.literal(tr("percent"));
                else detail = switch (key) {
                    case "active", "anyactive", "connected", "blackhole", "compressing", "rawextract",
                            "greenhigh", "enabled", "batchenabled", "restartsignal" -> Component.literal(tr("binary"));
                    default -> RadioTooltips.text("ports.pick");
                };
            }
        } else if (my >= 73 && my < 199 && options.isEmpty()) {
            hint = Component.literal(tr("unavailable"));
            detail = RadioTooltips.text("ports.attached");
        } else if (my >= 202 && my < 216 && mx >= 10 && mx < 270) {
            hint = Component.literal(tr(saved > 0 ? "sent" : slot >= 0 ? "pickHint" : reader ? "assign" : "controlHint"));
        }
        if (hint != null) {
            Component value = Component.empty();
            if (slot >= 0 && search.isMouseOver(x, y)) value = Component.literal(search.getValue());
            else if (slot < 0 && mx >= 25 && mx < 129 && my >= 55 && my < 55 + channels.length * 18)
                value = Component.literal(channels[(my - 55) / 18]);
            RadioTooltips.show(g, font, x, y, hint, value, detail);
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int mx = (int) x - leftPos, my = (int) y - topPos;
        LegacyGuiElements.unfocusTextFieldOutside(this, x, y);
        if (slot >= 0) {
            if (my >= 74 && my < 199 && mx >= 6 && mx < 270) {
                int index = scroll + (my - 74) / 18;
                if (index < matches.size()) choose(matches.get(index));
                return true;
            }
            if (my >= 55 && my < 72 && mx >= 131 && mx < 270) {
                if (mx >= 206) choose(fields[slot]);
                else if (!search.getValue().isBlank()) choose(search.getValue().strip());
                return true;
            }
        } else if (reader && my >= 55 && my < 199 && mx >= 131 && mx < 270) {
            saved = 0;
            slot = (my - 55) / 18;
            if (button == 1) choose("");
            else rebuild();
            return true;
        } else if (my >= 11 && my < 29 && mx >= 224 && mx < 266) {
            CompoundTag tag = new CompoundTag();
            if (mx < 242) {
                polling = !polling;
                tag.putBoolean("p", polling);
            } else if (mx >= 248) {
                for (int i = 0; i < channels.length; i++) {
                    tag.putString(reader ? "c" + i : "c", channels[i]);
                    if (reader) tag.putString("n" + i, fields[i]);
                }
                saved = 60;
            } else return true;
            LegacyGuiElements.playClickSound();
            ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), tag);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    private void choose(String value) {
        fields[slot] = value;
        slot = -1;
        LegacyGuiElements.playClickSound();
        rebuild();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (!reader || slot >= 0) {
            scroll = Mth.clamp(scroll + (delta > 0 ? -1 : 1), 0, Math.max(0, matches.size() - 7));
            return true;
        }
        return super.mouseScrolled(x, y, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (slot >= 0 && key == GLFW.GLFW_KEY_ESCAPE) {
            choose(fields[slot]);
            return true;
        }
        if (slot >= 0 && key == GLFW.GLFW_KEY_ENTER && !matches.isEmpty()) {
            choose(matches.get(scroll));
            return true;
        }
        return LegacyGuiElements.handleTextFieldKey(getFocused(), key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (saved > 0) saved--;
        for (var child : children()) if (child instanceof EditBox box) box.tick();
    }
}
