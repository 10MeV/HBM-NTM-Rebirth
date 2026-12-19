package com.hbm.ntm.client;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import net.minecraft.network.chat.Component;
import com.hbm.ntm.item.SednaGunItem;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.network.ModMessages;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class HbmClientKeybinds {
    private static final String CATEGORY = "key.categories." + HbmNtm.MOD_ID;
    private static final KeyMapping EDIT_HUD = new KeyMapping("key." + HbmNtm.MOD_ID + ".edit_hud",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    private static final Map<HbmKeybind, KeyMapping> MAPPINGS = new EnumMap<>(HbmKeybind.class);
    private static final Map<HbmKeybind, Boolean> STATES = new EnumMap<>(HbmKeybind.class);

    static {
        key(HbmKeybind.TOGGLE_JETPACK, "toggle_jetpack", GLFW.GLFW_KEY_C);
        key(HbmKeybind.CYCLE_JETPACK, "cycle_jetpack", GLFW.GLFW_KEY_F);
        key(HbmKeybind.THROTTLE_UP_JETPACK, "throttle_up_jetpack", GLFW.GLFW_KEY_UP);
        key(HbmKeybind.THROTTLE_DOWN_JETPACK, "throttle_down_jetpack", GLFW.GLFW_KEY_DOWN);
        mouse(HbmKeybind.GUN_JETPACK, "fire_jetpack", GLFW.GLFW_MOUSE_BUTTON_LEFT);
        key(HbmKeybind.TOGGLE_MAGNET, "toggle_magnet", GLFW.GLFW_KEY_Z);
        key(HbmKeybind.TOGGLE_HEAD, "toggle_head", GLFW.GLFW_KEY_V);
        key(HbmKeybind.DASH, "dash", GLFW.GLFW_KEY_LEFT_SHIFT);
        key(HbmKeybind.TRAIN, "train", GLFW.GLFW_KEY_R);
        key(HbmKeybind.CRANE_UP, "crane_up", GLFW.GLFW_KEY_UP);
        key(HbmKeybind.CRANE_DOWN, "crane_down", GLFW.GLFW_KEY_DOWN);
        key(HbmKeybind.CRANE_LEFT, "crane_left", GLFW.GLFW_KEY_LEFT);
        key(HbmKeybind.CRANE_RIGHT, "crane_right", GLFW.GLFW_KEY_RIGHT);
        key(HbmKeybind.CRANE_LOAD, "crane_load", GLFW.GLFW_KEY_ENTER);
        mouse(HbmKeybind.ABILITY_CYCLE, "ability_cycle", GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        key(HbmKeybind.ABILITY_ALT, "ability_alt", GLFW.GLFW_KEY_LEFT_ALT);
        key(HbmKeybind.TOOL_ALT, "tool_alt", GLFW.GLFW_KEY_LEFT_ALT);
        key(HbmKeybind.TOOL_CTRL, "tool_ctrl", GLFW.GLFW_KEY_LEFT_CONTROL);
        mouse(HbmKeybind.GUN_PRIMARY, "gun_primary", GLFW.GLFW_MOUSE_BUTTON_LEFT);
        mouse(HbmKeybind.GUN_SECONDARY, "gun_secondary", GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        mouse(HbmKeybind.GUN_TERTIARY, "gun_tertiary", GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
        key(HbmKeybind.RELOAD, "reload", GLFW.GLFW_KEY_R);
    }

    public static void register(RegisterKeyMappingsEvent event) {
        MAPPINGS.values().forEach(event::register);
        event.register(EDIT_HUD);
    }

    public static Component label(HbmKeybind key) {
        KeyMapping mapping = key == HbmKeybind.JETPACK ? Minecraft.getInstance().options.keyJump : MAPPINGS.get(key);
        return mapping.getTranslatedKeyMessage();
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        // This binding is local. Drain queued repeats even when focus or the screen has changed.
        boolean edit = EDIT_HUD.consumeClick();
        if (edit) {
            while (EDIT_HUD.consumeClick()) { }
        }
        if (!acceptsGameplayInput(minecraft)) {
            clearPressedStates();
            return;
        }
        if (edit) {
            clearPressedStates();
            minecraft.setScreen(new HudLayoutScreen());
            return;
        }

        // ClientProxy#getIsKeyPressed(JETPACK) used the vanilla jump binding.
        // Read the actual mapping so rebinding jump also rebinds every jetpack,
        // installed wing and powered chestplate using this shared input.
        updateState(HbmKeybind.JETPACK, minecraft.options.keyJump.isDown());
        for (Map.Entry<HbmKeybind, KeyMapping> entry : MAPPINGS.entrySet()) {
            HbmKeybind keybind = entry.getKey();
            boolean pressed = entry.getValue().isDown();
            if (pressed && isJetpackControl(keybind)) {
                pressed = ModularJetpackItem.equipped(minecraft.player);
            }
            updateState(keybind, pressed);
        }
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Post event) {
        handleGunInput(InputConstants.Type.MOUSE.getOrCreate(event.getButton()), event.getAction());
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        handleGunInput(InputConstants.getKey(event.getKey(), event.getScanCode()), event.getAction());
    }

    private static boolean isJetpackControl(HbmKeybind key) {
        return key == HbmKeybind.CYCLE_JETPACK || key == HbmKeybind.THROTTLE_UP_JETPACK
                || key == HbmKeybind.THROTTLE_DOWN_JETPACK || key == HbmKeybind.GUN_JETPACK;
    }

    private static void handleGunInput(InputConstants.Key input, int action) {
        Minecraft mc = Minecraft.getInstance();
        if (!acceptsGameplayInput(mc)) {
            clearPressedStates();
            return;
        }
        // Forge queues vanilla clicks on PRESS and REPEAT. Only consume a real overlap,
        // after the key lookup has resolved modifiers and the active conflict context.
        if ((action == GLFW.GLFW_PRESS || action == GLFW.GLFW_REPEAT)
                && MAPPINGS.get(HbmKeybind.CYCLE_JETPACK).isDown()
                && MAPPINGS.get(HbmKeybind.CYCLE_JETPACK).getKey().equals(input)
                && mc.options.keySwapOffhand.isDown() && mc.options.keySwapOffhand.getKey().equals(input)
                && ModularJetpackItem.equipped(mc.player)) {
            while (mc.options.keySwapOffhand.consumeClick()) { }
        }
        if (action != GLFW.GLFW_PRESS && action != GLFW.GLFW_RELEASE) return;
        for (Map.Entry<HbmKeybind, KeyMapping> entry : MAPPINGS.entrySet()) {
            KeyMapping mapping = entry.getValue();
            HbmKeybind key = entry.getKey();
            if ((isGunKey(key) || isJetpackControl(key) || key == HbmKeybind.TOGGLE_JETPACK)
                    && mapping.getKey().equals(input)) {
                // A GUI may have closed during this very click. Only dispatch edges
                // accepted by the game's key mapping, including overlapping bindings.
                boolean pressed = action == GLFW.GLFW_PRESS && mapping.isDown();
                if (pressed && isJetpackControl(key)) pressed = ModularJetpackItem.equipped(mc.player);
                if (action == GLFW.GLFW_RELEASE) mapping.setDown(false);
                updateState(key, pressed);
            }
        }
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!acceptsGameplayInput(minecraft)
                || !(minecraft.player.getMainHandItem().getItem() instanceof SednaGunItem)
                || (!event.isAttack() && !event.isPickBlock())) {
            return;
        }
        for (Map.Entry<HbmKeybind, KeyMapping> entry : MAPPINGS.entrySet()) {
            if (isGunKey(entry.getKey())
                    && entry.getValue().isActiveAndMatches(event.getKeyMapping().getKey())) {
                // HbmKeybinds.handleOverlap: shoot instead of attack, scope instead of pick.
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
        }
    }

    private static boolean isGunKey(HbmKeybind keybind) {
        return keybind == HbmKeybind.GUN_PRIMARY || keybind == HbmKeybind.GUN_SECONDARY
                || keybind == HbmKeybind.GUN_TERTIARY || keybind == HbmKeybind.RELOAD;
    }

    private static boolean acceptsGameplayInput(Minecraft minecraft) {
        return minecraft.player != null && minecraft.level != null && minecraft.screen == null
                && minecraft.getOverlay() == null && minecraft.isWindowActive();
    }

    private static void updateState(HbmKeybind keybind, boolean pressed) {
        com.hbm.ntm.player.HbmPlayerProperties.setClientKeyPressed(Minecraft.getInstance().player, keybind, pressed);
        if (pressed != STATES.getOrDefault(keybind, false)) {
            STATES.put(keybind, pressed);
            if (Minecraft.getInstance().getConnection() != null) {
                ModMessages.sendKeybind(keybind, pressed);
            }
        }
    }

    static void resetInput() {
        STATES.clear();
        com.hbm.ntm.player.HbmPlayerProperties.clearClientKeyStates();
    }

    private static void clearPressedStates() {
        for (Map.Entry<HbmKeybind, Boolean> entry : STATES.entrySet()) {
            if (entry.getValue() && Minecraft.getInstance().getConnection() != null) {
                ModMessages.sendKeybind(entry.getKey(), false);
            }
        }
        resetInput();
        // A release can be swallowed by a screen or focus change; do not resurrect it on close.
        MAPPINGS.values().forEach(mapping -> mapping.setDown(false));
    }

    private static void key(HbmKeybind keybind, String name, int keyCode) {
        MAPPINGS.put(keybind, new KeyMapping("key." + HbmNtm.MOD_ID + "." + name,
                KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, keyCode, CATEGORY));
    }

    private static void mouse(HbmKeybind keybind, String name, int button) {
        MAPPINGS.put(keybind, new KeyMapping("key." + HbmNtm.MOD_ID + "." + name,
                KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE, button, CATEGORY));
    }

    private HbmClientKeybinds() {
    }
}
