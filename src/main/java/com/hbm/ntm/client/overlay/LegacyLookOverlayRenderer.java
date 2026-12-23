package com.hbm.ntm.client.overlay;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayBlockProvider;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.api.entity.LegacyLookOverlayEntityProvider;
import com.hbm.ntm.api.item.LegacyLookOverlayItemProvider;
import com.hbm.ntm.client.HudLayout;
import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.config.HudPanel;
import com.hbm.ntm.multiblock.MultiblockHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.List;

public final class LegacyLookOverlayRenderer {
    /**
     * Render from the whole-HUD post event.  A per-overlay Post event is not
     * delivered when that overlay's Pre event is cancelled (for example by a
     * custom weapon crosshair), which used to make machine look text flicker
     * on and off while the player changed held items.
     */
    public static void render(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.options.hideGui
                || (minecraft.screen != null && !HudLayout.editing())) {
            return;
        }
        if (!HbmClientConfig.legacyLookOverlay()) {
            return;
        }
        HitResult hitResult = minecraft.hitResult;
        if (hitResult == null) {
            return;
        }

        LegacyLookOverlay overlay = resolveOverlay(minecraft, hitResult);
        if (overlay != null) {
            renderPanel(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(),
                    event.getWindow().getGuiScaledHeight(), HudPanel.LOOK, overlay);
        }

        // Keep the legacy event ordering: the optional block-state diagnostic was
        // rendered after ILookOverlay#printHook, rather than replacing it.
        if (hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK
                && HbmClientConfig.showBlockStateOverlay()) {
            renderPanel(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(),
                    event.getWindow().getGuiScaledHeight(), HudPanel.BLOCK_STATE,
                    debugBlockStateOverlay(minecraft.level.getBlockState(blockHit.getBlockPos())));
        }
    }

    private static LegacyLookOverlay resolveOverlay(Minecraft minecraft, HitResult hitResult) {
        if (hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockState state = minecraft.level.getBlockState(blockHit.getBlockPos());
            // In 1.7.10, merely holding an ILookOverlay item selected its
            // printHook branch. A null/no-op item hook did not fall through to
            // the viewed block's hook.
            if (hasHeldItemOverlayProvider(minecraft)) {
                return resolveHeldItemOverlay(minecraft, blockHit);
            }
            LegacyLookOverlay overlay = resolveBlockOverlay(minecraft, blockHit, state);
            if (overlay == null) {
                overlay = resolveBlockEntityOverlay(minecraft, blockHit);
            }
            return overlay;
        }
        if (hitResult instanceof EntityHitResult entityHit && entityHit.getType() == HitResult.Type.ENTITY) {
            return resolveEntityOverlay(minecraft, entityHit);
        }
        return null;
    }

    private static LegacyLookOverlay debugBlockStateOverlay(BlockState state) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(String.valueOf(ForgeRegistries.BLOCKS.getKey(state.getBlock()))));
        state.getValues().forEach((property, value) ->
                lines.add(Component.literal(property.getName() + ": " + value)));
        return LegacyLookOverlay.withTitle(Component.translatable("text.hbm_ntm_rebirth.0ffd43f5886b"), 0xFFFF00, 0x404000, lines);
    }

    private static LegacyLookOverlay resolveHeldItemOverlay(Minecraft minecraft, BlockHitResult hit) {
        ItemStack stack = minecraft.player.getMainHandItem();
        if (!stack.isEmpty() && stack.getItem() instanceof LegacyLookOverlayItemProvider provider) {
            return provider.getLookOverlay(minecraft.level, minecraft.player, stack, hit);
        }
        return null;
    }

    private static boolean hasHeldItemOverlayProvider(Minecraft minecraft) {
        ItemStack stack = minecraft.player.getMainHandItem();
        return !stack.isEmpty() && stack.getItem() instanceof LegacyLookOverlayItemProvider;
    }

    private static LegacyLookOverlay resolveBlockOverlay(Minecraft minecraft, BlockHitResult hit, BlockState state) {
        if (state.getBlock() instanceof LegacyLookOverlayBlockProvider provider) {
            return provider.getLookOverlay(minecraft.level, minecraft.player, hit.getBlockPos(), state);
        }
        return null;
    }

    private static LegacyLookOverlay resolveBlockEntityOverlay(Minecraft minecraft, BlockHitResult hit) {
        BlockEntity blockEntity = MultiblockHelper.resolveOperationalCoreBlockEntity(minecraft.level,
                hit.getBlockPos());
        if (!(blockEntity instanceof LegacyLookOverlayProvider provider)) {
            return null;
        }
        return provider.getLookOverlay(minecraft.level, minecraft.player, hit.getBlockPos());
    }

    private static LegacyLookOverlay resolveEntityOverlay(Minecraft minecraft, EntityHitResult hit) {
        Entity entity = hit.getEntity();
        if (entity instanceof LegacyLookOverlayEntityProvider provider) {
            return provider.getLookOverlay(minecraft.level, minecraft.player, hit);
        }
        return null;
    }

    public static void renderPanel(GuiGraphics graphics, int width, int height, HudPanel panel, LegacyLookOverlay overlay) {
        Font font = Minecraft.getInstance().font;
        int x = width / 2 + 8;
        int y = height / 2;
        if (HudLayout.needsLayout(panel)) {
            int longest = font.width(overlay.title());
            for (Component line : overlay.lines()) longest = Math.max(longest, font.width(line));
            HudLayout.Box box = HudLayout.place(panel, width, height, x, y - 10,
                    longest + 1, (overlay.lines().size() + 1) * 10);
            x = box.x();
            y = box.y() + 10;
        }
        graphics.drawString(font, overlay.title(), x + 1, y - 9, overlay.titleShadowColor(), false);
        graphics.drawString(font, overlay.title(), x, y - 10, overlay.titleColor(), false);
        for (net.minecraft.network.chat.Component line : overlay.lines()) {
            graphics.drawString(font, line, x, y, 0xFFFFFF, true);
            y += 10;
        }
    }

    private LegacyLookOverlayRenderer() {
    }
}
