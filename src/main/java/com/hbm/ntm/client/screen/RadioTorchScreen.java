package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.RTTYCounterState;
import com.hbm.ntm.blockentity.RadioTorchBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchCounterBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchDeviceBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchLogicBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchReaderBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchRelayBlockEntity;
import com.hbm.ntm.api.redstoneoverradio.RTTYDeviceState;
import com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity;
import com.hbm.ntm.menu.RadioTorchMenu;
import com.hbm.ntm.network.ModMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class RadioTorchScreen extends AbstractContainerScreen<RadioTorchMenu> {
    private static final ResourceLocation SENDER_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_rtty_sender.png");
    private static final ResourceLocation RECEIVER_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_rtty_receiver.png");
    private static final ResourceLocation LOGIC_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_rtty_logic_receiver.png");
    private static final ResourceLocation COUNTER_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_rtty_counter.png");

    private static final ResourceLocation RELAY_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_rtty_relay.png");

    private EditBox expressionField;
    private EditBox channelField;
    private final List<EditBox> mappingFields = new ArrayList<>();
    private final List<EditBox> counterChannelFields = new ArrayList<>();
    private final int[] conditions = new int[16];
    private boolean polling;
    private boolean customMap;
    private boolean descending;

    public static AbstractContainerScreen<RadioTorchMenu> create(RadioTorchMenu menu, Inventory inventory, Component title) {
        if (menu.getBlockEntity() instanceof RadioTorchReaderBlockEntity
                || menu.getBlockEntity() instanceof RadioTorchControllerBlockEntity) {
            return new RadioPortScreen(menu, inventory, title);
        }
        return new RadioTorchScreen(menu, inventory, title);
    }

    public RadioTorchScreen(RadioTorchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        if (menu.getBlockEntity() instanceof RadioTorchCounterBlockEntity) {
            imageWidth = 218;
            imageHeight = 238;
        } else if (menu.getBlockEntity() instanceof RadioTorchRelayBlockEntity) {
            imageWidth = 256;
            imageHeight = 78;
        } else {
            imageWidth = 256;
            imageHeight = 204;
        }
        titleLabelY = 6;
        inventoryLabelY = 1000;
    }

    @Override
    protected void init() {
        super.init();
        mappingFields.clear();
        counterChannelFields.clear();

        RadioTorchBlockEntity torch = menu.getBlockEntity();
        if (torch instanceof RadioTorchDeviceBlockEntity device) {
            initDevice(device);
        } else if (torch instanceof RadioTorchRelayBlockEntity relay) {
            polling = relay.relayState().polling();
            customMap = relay.relayState().concat();
            channelField = addTextBox(29, 21, 82, 14, 15, relay.relayState().channel());
            expressionField = addTextBox(11, 57, 212, 14, 100, relay.relayState().expression());
        } else if (torch instanceof RadioTorchLogicBlockEntity logic) {
            initLogic(logic);
        } else if (torch instanceof RadioTorchCounterBlockEntity counter) {
            initCounter(counter);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        RadioTorchBlockEntity torch = menu.getBlockEntity();
        ResourceLocation texture = texture();
        if (torch instanceof RadioTorchDeviceBlockEntity) {
            if (customMap) {
                graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
                graphics.blit(texture, leftPos + 137, topPos + 17, 0, 204, 18, 18);
                if (polling) {
                    graphics.blit(texture, leftPos + 173, topPos + 17, 0, 222, 18, 18);
                }
            } else {
                graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, 35);
                graphics.blit(texture, leftPos, topPos + 35, 0, 197, imageWidth, 7);
                if (polling) {
                    graphics.blit(texture, leftPos + 173, topPos + 17, 0, 222, 18, 18);
                }
            }
        } else {
            graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        }

        if (torch instanceof RadioTorchRelayBlockEntity) {
            if (polling) graphics.blit(texture, leftPos + 173, topPos + 17, 0, 78, 18, 18);
            if (customMap) graphics.blit(texture, leftPos + 137, topPos + 17, 18, 78, 18, 18);
        } else if (torch instanceof RadioTorchLogicBlockEntity logic) {
            if (descending) {
                graphics.blit(texture, leftPos + 137, topPos + 17, 0, 204, 18, 18);
            }
            if (polling) {
                graphics.blit(texture, leftPos + 173, topPos + 17, 0, 222, 18, 18);
            }
            for (int i = 0; i < conditions.length; i++) {
                int column = i / 8;
                int row = i % 8;
                int condition = conditions[i];
                if (logic.logicState().mapping(i).isEmpty()) {
                    if (condition != 0) {
                        graphics.blit(texture, leftPos + 7 + column * 130, topPos + 53 + row * 18,
                                18 + condition * 18, 222, 18, 18);
                    }
                } else {
                    graphics.blit(texture, leftPos + 7 + column * 130, topPos + 53 + row * 18,
                            18 + condition * 18, 204, 18, 18);
                    graphics.blit(texture, leftPos + 85 + column * 130, topPos + 57 + row * 18,
                            198, 204, 14, 10);
                }
            }
        } else if (torch instanceof RadioTorchCounterBlockEntity && polling) {
            graphics.blit(COUNTER_TEXTURE, leftPos + 193, topPos + 8, 218, 0, 18, 18);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        String name = title.getString();
        int center = menu.getBlockEntity() instanceof RadioTorchCounterBlockEntity ? 92 : imageWidth / 2;
        graphics.drawString(font, name, center - font.width(name) / 2, titleLabelY, 0x404040, false);
        if (menu.getBlockEntity() instanceof RadioTorchCounterBlockEntity) {
            graphics.drawString(font, playerInventoryTitle, 16, imageHeight - 94, 0x404040, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RadioTooltips.beginFrame(this);
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!(menu.getBlockEntity() instanceof RadioTorchCounterBlockEntity)
                || hoveredSlot == null || hoveredSlot.index >= RadioTorchCounterBlockEntity.FILTER_SLOT_COUNT) {
            renderTooltip(graphics, mouseX, mouseY);
        }
        renderControlTooltips(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        LegacyGuiElements.unfocusTextFieldOutside(this, mouseX, mouseY);
        RadioTorchBlockEntity torch = menu.getBlockEntity();
        if (torch instanceof RadioTorchDeviceBlockEntity || torch instanceof RadioTorchRelayBlockEntity) {
            if (hovering(137, 17, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                toggleCustom();
                return true;
            }
            if (hovering(173, 17, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                togglePolling();
                return true;
            }
            if (hovering(209, 17, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                save();
                return true;
            }
        } else if (torch instanceof RadioTorchLogicBlockEntity) {
            if (hovering(137, 17, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                toggleDescending();
                return true;
            }
            if (hovering(173, 17, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                togglePolling();
                return true;
            }
            if (hovering(209, 17, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                save();
                return true;
            }
            int condition = conditionAt(mouseX, mouseY);
            if (condition >= 0) {
                conditions[condition] = (conditions[condition] + 1) % 10;
                LegacyGuiElements.playClickSound();
                return true;
            }
        } else if (torch instanceof RadioTorchCounterBlockEntity) {
            if (hovering(193, 8, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                togglePolling();
                return true;
            }
            if (hovering(193, 30, 18, 18, mouseX, mouseY)) {
                LegacyGuiElements.playClickSound();
                save();
                return true;
            }
        }
        // Let the container handle text fields and counter slots only after the custom controls.
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return LegacyGuiElements.handleTextFieldKey(getFocused(), keyCode, scanCode, modifiers)
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (menu.getBlockEntity() instanceof RadioTorchLogicBlockEntity) {
            int condition = conditionAt(mouseX, mouseY);
            if (condition >= 0 && delta != 0.0D) {
                conditions[condition] = (conditions[condition] + (delta > 0.0D ? 1 : 9)) % 10;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private void initDevice(RadioTorchDeviceBlockEntity device) {
        polling = device.radioState().polling();
        customMap = device.radioState().customMap();
        channelField = addTextBox(29, 21, 82, 14, 15, device.radioState().channel());
        boolean sender = device instanceof RadioTorchSenderBlockEntity;
        for (int i = 0; i < 16; i++) {
            int column = i / 8;
            int row = i % 8;
            EditBox field = addTextBox((sender ? 29 : 11) + column * 130, 57 + row * 18,
                    82, 14, RTTYDeviceState.MAX_MAPPING_LENGTH, device.radioState().mapping(i));
            field.visible = customMap;
            field.active = customMap;
            mappingFields.add(field);
        }
    }

    private void initLogic(RadioTorchLogicBlockEntity logic) {
        polling = logic.logicState().polling();
        descending = logic.logicState().descending();
        channelField = addTextBox(29, 21, 82, 14, 15, logic.logicState().channel());
        for (int i = 0; i < 16; i++) {
            int column = i / 8;
            int row = i % 8;
            mappingFields.add(addTextBox(29 + column * 130, 57 + row * 18, 46, 14, 15,
                    logic.logicState().mapping(i)));
            conditions[i] = logic.logicState().condition(i);
        }
    }

    private void initCounter(RadioTorchCounterBlockEntity counter) {
        polling = counter.counterState().polling();
        for (int i = 0; i < RTTYCounterState.SLOT_COUNT; i++) {
            counterChannelFields.add(addTextBox(29, 21 + i * 44, 86, 14, 10, counter.counterState().channel(i)));
        }
    }

    private EditBox addTextBox(int x, int y, int width, int height, int maxLength, String value) {
        return addRenderableWidget(LegacyGuiElements.createLegacyTextField(font, leftPos + x, topPos + y,
                width, height, maxLength, value));
    }

    private void togglePolling() {
        polling = !polling;
        sendBoolean("p", polling);
    }

    private void toggleCustom() {
        customMap = !customMap;
        for (EditBox field : mappingFields) {
            field.visible = customMap;
            field.active = customMap;
        }
        sendBoolean("m", customMap);
    }

    private void toggleDescending() {
        descending = !descending;
        sendBoolean("d", descending);
    }

    private void sendBoolean(String key, boolean value) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(key, value);
        ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), tag);
    }

    private void save() {
        CompoundTag tag = new CompoundTag();
        RadioTorchBlockEntity torch = menu.getBlockEntity();
        // Mode switches send independently. Saving text must not overwrite another user's mode.
        if (torch instanceof RadioTorchDeviceBlockEntity) {
            tag.putString("c", text(channelField));
            putMapping(tag);
        } else if (torch instanceof RadioTorchRelayBlockEntity) {
            tag.putString("c", text(channelField));
            tag.putString("e", text(expressionField));
        } else if (torch instanceof RadioTorchLogicBlockEntity) {
            tag.putString("c", text(channelField));
            putMapping(tag);
            for (int i = 0; i < conditions.length; i++) {
                tag.putInt("c" + i, conditions[i]);
            }
        } else if (torch instanceof RadioTorchCounterBlockEntity) {
            for (int i = 0; i < counterChannelFields.size(); i++) {
                tag.putString("c" + i, text(counterChannelFields.get(i)));
            }
        }
        ModMessages.sendTileControl(torch.getBlockPos(), tag);
    }

    private void putMapping(CompoundTag tag) {
        for (int i = 0; i < mappingFields.size(); i++) {
            tag.putString("m" + i, text(mappingFields.get(i)));
        }
    }

    private ResourceLocation texture() {
        RadioTorchBlockEntity torch = menu.getBlockEntity();
        if (torch instanceof RadioTorchSenderBlockEntity) {
            return SENDER_TEXTURE;
        }
        if (torch instanceof RadioTorchDeviceBlockEntity) {
            return RECEIVER_TEXTURE;
        }
        if (torch instanceof RadioTorchLogicBlockEntity) {
            return LOGIC_TEXTURE;
        }
        if (torch instanceof RadioTorchRelayBlockEntity) {
            return RELAY_TEXTURE;
        }
        return COUNTER_TEXTURE;
    }

    private void renderControlTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        RadioTorchBlockEntity torch = menu.getBlockEntity();
        if (channelField != null && channelField.isMouseOver(mouseX, mouseY)) {
            RadioTooltips.show(graphics, font, mouseX, mouseY, RadioTooltips.text(
                    torch instanceof RadioTorchSenderBlockEntity || torch instanceof RadioTorchRelayBlockEntity
                            ? "channel.send" : "channel.receive", 15), Component.literal(channelField.getValue()),
                    RadioTooltips.text("save.required"));
            return;
        }
        if (expressionField != null && expressionField.isMouseOver(mouseX, mouseY)) {
            RadioTooltips.show(graphics, font, mouseX, mouseY, RadioTooltips.text("relay.expression"),
                    Component.literal(expressionField.getValue()), RadioTooltips.text(customMap ? "relay.concat" : "relay.calculate"),
                    RadioTooltips.text("save.required"));
            return;
        }
        for (int i = 0; i < mappingFields.size(); i++) {
            EditBox field = mappingFields.get(i);
            if (!field.visible || !field.isMouseOver(mouseX, mouseY)) continue;
            RadioTooltips.show(graphics, font, mouseX, mouseY, RadioTooltips.text(
                    torch instanceof RadioTorchSenderBlockEntity ? "mapping.send"
                            : torch instanceof RadioTorchLogicBlockEntity ? "mapping.logic" : "mapping.receive", i),
                    Component.literal(field.getValue()), RadioTooltips.text("save.required"));
            return;
        }
        for (int i = 0; i < counterChannelFields.size(); i++) {
            if (counterChannelFields.get(i).isMouseOver(mouseX, mouseY)) {
                RadioTooltips.show(graphics, font, mouseX, mouseY, RadioTooltips.text("counter.channel", i + 1),
                        RadioTooltips.text("channel.send", 10), Component.literal(counterChannelFields.get(i).getValue()),
                        RadioTooltips.text("save.required"));
                return;
            }
            if (hovering(137, 17 + 44 * i, 18, 18, mouseX, mouseY)
                    && torch instanceof RadioTorchCounterBlockEntity counter) {
                ItemStack stack = counter.getFilterItems().getStackInSlot(i);
                List<Component> help = stack.isEmpty() ? new ArrayList<>()
                        : new ArrayList<>(getTooltipFromContainerItem(stack));
                help.add(RadioTooltips.text("counter.filter", i + 1));
                RadioTooltips.show(graphics, font, mouseX, mouseY, help.toArray(Component[]::new));
                return;
            }
        }
        Component line = null;
        if (torch instanceof RadioTorchDeviceBlockEntity || torch instanceof RadioTorchRelayBlockEntity) {
            if (hovering(137, 17, 18, 18, mouseX, mouseY)) {
                if (torch instanceof RadioTorchRelayBlockEntity) {
                    line = Component.translatable(customMap ? "autocal.relay.concat" : "autocal.relay.calculate");
                } else {
                    line = Component.translatable(customMap ? "text.hbm_ntm_rebirth.a48e426ea310" : "text.hbm_ntm_rebirth.fa020ea30e6e");
                }
            } else if (hovering(173, 17, 18, 18, mouseX, mouseY)) {
                line = (polling ? Component.translatable("text.hbm_ntm_rebirth.78736a93beda") : Component.translatable("text.hbm_ntm_rebirth.36d137fbf90e"));
            } else if (hovering(209, 17, 18, 18, mouseX, mouseY)) {
                line = Component.translatable("text.hbm_ntm_rebirth.ec92e1dc9bb3");
            }
        } else if (torch instanceof RadioTorchLogicBlockEntity) {
            if (hovering(137, 17, 18, 18, mouseX, mouseY)) {
                line = (descending ? Component.translatable("text.hbm_ntm_rebirth.f56f860171ae") : Component.translatable("text.hbm_ntm_rebirth.fa5a12e1c71f"));
            } else if (hovering(173, 17, 18, 18, mouseX, mouseY)) {
                line = (polling ? Component.translatable("text.hbm_ntm_rebirth.78736a93beda") : Component.translatable("text.hbm_ntm_rebirth.36d137fbf90e"));
            } else if (hovering(209, 17, 18, 18, mouseX, mouseY)) {
                line = Component.translatable("text.hbm_ntm_rebirth.ec92e1dc9bb3");
            } else {
                int condition = conditionAt(mouseX, mouseY);
                if (condition >= 0) {
                    line = Component.translatable("desc.gui.rttyLogic.cond" + conditions[condition]);
                }
            }
        } else if (torch instanceof RadioTorchCounterBlockEntity) {
            if (hovering(193, 8, 18, 18, mouseX, mouseY)) {
                line = (polling ? Component.translatable("text.hbm_ntm_rebirth.78736a93beda") : Component.translatable("text.hbm_ntm_rebirth.36d137fbf90e"));
            } else if (hovering(193, 30, 18, 18, mouseX, mouseY)) {
                line = Component.translatable("text.hbm_ntm_rebirth.ec92e1dc9bb3");
            }
        }
        if (line != null) {
            Component detail = RadioTooltips.text("save.text");
            if (hovering(173, 17, 18, 18, mouseX, mouseY) || hovering(193, 8, 18, 18, mouseX, mouseY)) {
                detail = RadioTooltips.text(torch instanceof RadioTorchSenderBlockEntity
                        || torch instanceof RadioTorchCounterBlockEntity ? "polling.send"
                        : torch instanceof RadioTorchRelayBlockEntity ? "polling.relay" : "polling.receive");
            } else if (hovering(137, 17, 18, 18, mouseX, mouseY)) {
                detail = RadioTooltips.text(torch instanceof RadioTorchLogicBlockEntity ? "logic.order"
                        : torch instanceof RadioTorchRelayBlockEntity ? "relay.expression" : "mapping.mode");
            } else if (torch instanceof RadioTorchLogicBlockEntity && conditionAt(mouseX, mouseY) >= 0) {
                detail = RadioTooltips.text("logic.condition");
            }
            RadioTooltips.show(graphics, font, mouseX, mouseY, line, detail);
        }
    }

    private int conditionAt(double mouseX, double mouseY) {
        for (int i = 0; i < conditions.length; i++) {
            int column = i / 8;
            int row = i % 8;
            if (hovering(7 + column * 130, 53 + row * 18, 18, 18, mouseX, mouseY)) {
                return i;
            }
        }
        return -1;
    }

    private boolean hovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, x, y, width, height);
    }

    private static String conditionDescription(int condition) {
        return switch (condition) {
            case 0 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.b07fdd5249e7").getString();
            case 1 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.4a3445ecf856").getString();
            case 2 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e0b4273c73ec").getString();
            case 3 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.27ce8cce3949").getString();
            case 4 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.74935fb580a5").getString();
            case 5 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.c1ea7b959a8d").getString();
            case 6 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.721049e8625b").getString();
            case 7 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.ea490569d338").getString();
            case 8 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.08048ade52c7").getString();
            default -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.1ad4e3717254").getString();
        };
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        int slot = hoveredSlot == null ? -1 : hoveredSlot.index;
        return menu.getBlockEntity() instanceof RadioTorchCounterBlockEntity counter
                && slot >= 0 && slot < RadioTorchCounterBlockEntity.FILTER_SLOT_COUNT
                ? LegacyGuiElements.withPatternMode(lines, Component.literal(counter.filterModeLabel(slot))) : lines;
    }

    private static String text(EditBox box) {
        return box == null ? "" : box.getValue();
    }

}
