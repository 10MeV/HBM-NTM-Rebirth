package com.hbm.ntm.client.guide;

import com.hbm.ntm.HbmNtm;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuideClientEvents {
    public static final KeyMapping GUIDE = new KeyMapping("key.hbm_ntm_rebirth.qmaw", KeyConflictContext.GUI,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F1, "key.categories.hbm_ntm_rebirth");
    private static QmawLibrary.Page lastPage;
    private static JarTutorialLibrary.Tutorial lastTutorial;
    private static long lastTooltipNanos;
    private static Screen tooltipScreen;

    private GuideClientEvents() { }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || mc.screen instanceof QmawScreen || mc.screen instanceof JarTutorialScreen) return;
        QmawLibrary.Page page = QmawLibrary.find(event.getItemStack());
        // Reset for every tooltip, including items without a guide.
        lastPage = page;
        lastTutorial = JarTutorialLibrary.find(event.getItemStack());
        tooltipScreen = mc.screen;
        lastTooltipNanos = System.nanoTime();
        if (page != null) event.getToolTip().add(Component.translatable("qmaw.tab", GUIDE.getTranslatedKeyMessage())
                .withStyle(ChatFormatting.YELLOW));
        if (lastTutorial != null) event.getToolTip().add(Component.translatable("cannery.f1",
                Component.translatable("key.keyboard.left.shift").append(" + ").append(GUIDE.getTranslatedKeyMessage()))
                .withStyle(ChatFormatting.GREEN));
    }

    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (!GUIDE.matches(event.getKeyCode(), event.getScanCode())) return;
        Minecraft mc = Minecraft.getInstance();
        boolean fresh = tooltipScreen == event.getScreen() && System.nanoTime() - lastTooltipNanos <= 100_000_000L;
        JarTutorialLibrary.Tutorial tutorial = fresh ? lastTutorial : null;
        // Source Shift+F1 falls back to the live container slot when its tooltip cache expires.
        if (Screen.hasShiftDown() && !fresh && event.getScreen() instanceof AbstractContainerScreen<?> container) {
            double x = mc.mouseHandler.xpos() * container.width / mc.getWindow().getScreenWidth() - container.getGuiLeft();
            double y = mc.mouseHandler.ypos() * container.height / mc.getWindow().getScreenHeight() - container.getGuiTop();
            for (var slot : container.getMenu().slots) {
                if (slot.isActive() && slot.hasItem() && x >= slot.x - 1 && x < slot.x + 17
                        && y >= slot.y - 1 && y < slot.y + 17) {
                    tutorial = JarTutorialLibrary.find(slot.getItem());
                    break;
                }
            }
        }
        Screen target = Screen.hasShiftDown() ? tutorial == null ? null : new JarTutorialScreen(tutorial)
                : !fresh || lastPage == null ? null : new QmawScreen(lastPage);
        if (target == null) return;
        if (mc.player != null) mc.player.closeContainer();
        mc.setScreen(target);
        lastPage = null;
        lastTutorial = null;
        event.setCanceled(true);
    }
}
