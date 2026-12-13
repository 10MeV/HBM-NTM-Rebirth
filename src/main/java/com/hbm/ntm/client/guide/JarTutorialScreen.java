package com.hbm.ntm.client.guide;

import com.google.gson.JsonObject;
import com.hbm.ntm.client.render.LegacyModelViewRenderContext;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.LegacyFixedFunctionLighting;
import com.hbm.ntm.client.renderer.FoundryRenderer;
import com.hbm.ntm.client.screen.LegacyGuiElements;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;

/** Legacy World in a Jar screen: scene controls and related tutorials around a scripted orthographic world. */
public final class JarTutorialScreen extends Screen {
    private final JarTutorialLibrary.Tutorial tutorial;
    private final QmawScreen article;
    public final JarTimeline timeline;
    private final JarDisplayWorld world;
    private JarPanelRenderer panels;
    private final List<JarTutorialLibrary.Tutorial> related = new ArrayList<>();
    private final List<JsonObject> titles = new ArrayList<>();

    public JarTutorialScreen(JarTutorialLibrary.Tutorial tutorial) {
        this(tutorial, null);
    }
    JarTutorialScreen(JarTutorialLibrary.Tutorial tutorial, QmawScreen article) {
        super(Component.translatable(tutorial.title()));
        this.tutorial = tutorial;
        this.article = article;
        timeline = new JarTimeline(tutorial.data());
        world = new JarDisplayWorld(timeline);
        for (String key : tutorial.seeAlso()) {
            var other = JarTutorialLibrary.get(key); if (other != null) related.add(other);
        }
    }
    @Override protected void init() {
        panels = new JarPanelRenderer(font);
        titles.clear();
        titles.add(JarPanelRenderer.title(tutorial.title(), 27, new int[]{0xFFFFFDE0, 0xFFFAD64A, 0xFFDC9613, 0xFF1A1F22}));
        for (int i = 0; i < related.size(); i++) titles.add(JarPanelRenderer.title(related.get(i).title(), 27 + 36 * (i + 1),
                new int[]{0xFFD1D1D1, 0xFF919191, 0xFF5D5D5D, 0xFF302E36}));
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics graphics, int mx, int my, float partialTick) {
        renderBackground(graphics);
        timeline.run();
        graphics.flush();
        RenderSystem.enableDepthTest();
        Lighting.setupFor3DItems();
        PoseStack pose = graphics.pose();
        Matrix4fc view;
        pose.pushPose();
        try (var context = LegacyModelViewRenderContext.enterGuiProjection()) {
            pose.translate(width / 2D, height / 2D, 400);
            LegacyPoseRotations.scaleUniform(pose, -10);
            pose.scale(1, 1, .5F);
            float zoom = (float) timeline.zoom();
            // Opt-in for model-space callouts only. Legacy panels have fixed screen coordinates.
            if (tutorial.data().has("reference_size")) {
                var size = tutorial.data().getAsJsonArray("reference_size");
                zoom *= Math.min(width / size.get(0).getAsFloat(), height / size.get(1).getAsFloat());
            }
            pose.scale(zoom, zoom, zoom);
            LegacyPoseRotations.rotateXDegrees(pose, (float) timeline.pitch());
            LegacyPoseRotations.rotateYDegrees(pose, (float) timeline.yaw());
            pose.translate(timeline.sizeX / -2D, timeline.sizeY / -2D, timeline.sizeZ / -2D);
            pose.translate(timeline.offsetX(), timeline.offsetY(), timeline.offsetZ());
            view = pose.last().pose();
            for (int x = 0; x < timeline.sizeX; x++) for (int y = 0; y < timeline.sizeY; y++) for (int z = 0; z < timeline.sizeZ; z++) {
                BlockPos pos = new BlockPos(x, y, z); BlockState state = world.getBlockState(pos);
                if (state.isAir()) continue;
                var fluid = state.getFluidState();
                if (!fluid.isEmpty()) {
                    pose.pushPose();
                    pose.translate(x & ~15, y & ~15, z & ~15);
                    PoseStack.Pose matrix = pose.last();
                    VertexConsumer transformed = new VertexConsumerWrapper(graphics.bufferSource().getBuffer(ItemBlockRenderTypes.getRenderLayer(fluid))) {
                        @Override public VertexConsumer vertex(double vx, double vy, double vz) { parent.vertex(matrix.pose(), (float) vx, (float) vy, (float) vz); return this; }
                        @Override public VertexConsumer normal(float nx, float ny, float nz) { parent.normal(matrix.normal(), nx, ny, nz); return this; }
                    };
                    minecraft.getBlockRenderer().renderLiquid(pos, world, transformed, state, fluid);
                    pose.popPose();
                }
                pose.pushPose(); pose.translate(x, y, z);
                JsonObject tile = world.tile(pos);
                boolean foundry = tile != null && List.of("channel", "tank", "mold", "basin", "outlet").contains(tile.get("kind").getAsString());
                if (foundry) {
                    FoundryRenderer.renderPreviewShell(tile.get("kind").getAsString(), state, tile.get("amount").getAsInt(),
                            JarActorRenderer.materialColor(tile), tile.get("closed").getAsBoolean(), pose, graphics.bufferSource());
                } else if (state.getRenderShape() != RenderShape.INVISIBLE && fluid.isEmpty()) {
                    var renderer = minecraft.getBlockRenderer(); var model = renderer.getBlockModel(state);
                    ModelData data = model.getModelData(world, pos, state, ModelData.EMPTY);
                    if (state.is(com.hbm.ntm.registry.ModBlocks.RED_WIRE_COATED.get())) data = data.derive().with(
                            com.hbm.ntm.blockentity.RedCableBlockEntity.RED_WIRE_COATED_CT_PROPERTY,
                            com.hbm.ntm.block.RedWireCoatedCt.compute(world, pos, state)).build();
                    for (RenderType type : model.getRenderTypes(state, RandomSource.create(0), data)) renderer.getModelRenderer().tesselateBlock(
                            world, model, state, pos, pose, graphics.bufferSource().getBuffer(type), true, RandomSource.create(0), state.getSeed(pos),
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, data, type);
                }
                pose.popPose();
            }
            graphics.flush();
            // glLight(GL_POSITION, directional vector) in the source is called after
            // setupRotation: transform lights by the position matrix, not the normal matrix.
            var linear = new org.joml.Matrix3f(pose.last().pose());
            var light0 = new org.joml.Vector3f(.2F, 1, -.7F).mul(linear).normalize();
            var light1 = new org.joml.Vector3f(-.2F, 1, .7F).mul(linear).normalize();
            RenderSystem.setShaderLights(light0, light1);
            for (var actor : timeline.actors.values()) {
                if (actor.renderer.equals("foundry") || actor.renderer.equals("panel")) {
                    JarActorRenderer.render(actor, timeline, world, pose, graphics.bufferSource());
                } else try (var lighting = LegacyFixedFunctionLighting.enter(light0, light1)) {
                    JarActorRenderer.render(actor, timeline, world, pose, graphics.bufferSource());
                }
                graphics.flush(); // Preserve each source actor's material/transparent ordering.
            }
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
        }
        // GuiGraphics render types own their depth state when flushed. Put source foreground
        // components ahead of the jar instead of relying on a global disableDepthTest().
        pose.pushPose();
        pose.translate(0, 0, 1000);
        try {
            RenderSystem.disableDepthTest();
            for (var actor : timeline.actors.values()) if (actor.renderer.equals("panel")) panels.draw(graphics, actor.definition, width, height, view);
            if (hasAltDown()) graphics.renderTooltip(font, Component.literal((mx - width / 2) + " / " + (my - height / 2)), mx, my);
            drawControl(graphics, mx, my, width / 2 - 12, timeline.paused() ? 64 : 40, false);
            drawControl(graphics, mx, my, width / 2 - 48, 88, timeline.scene() == 0);
            drawControl(graphics, mx, my, width / 2 + 24, 112, timeline.scene() >= timeline.sceneCount());
            for (int i = 0; i <= related.size(); i++) {
                int y = 15 + 36 * i;
                graphics.blit(JarPanelRenderer.UTILITY, 15, y, 136, i == 0 ? 48 : 72, 24, 24);
                var icon = i == 0 ? tutorial.icon() : related.get(i - 1).icon();
                graphics.renderItem(icon, 19, y + 4); graphics.renderItemDecorations(font, icon, 19, y + 4);
                if (inside(mx, my, 15, y)) panels.draw(graphics, titles.get(i), 0, 0, view);
            }
            graphics.flush();
        } finally { pose.popPose(); }
        RenderSystem.enableDepthTest();
        Lighting.setupFor3DItems();
    }
    private void drawControl(GuiGraphics g, int mx, int my, int x, int u, boolean disabled) {
        g.blit(JarPanelRenderer.UTILITY, x, height - 36, u, disabled ? 72 : inside(mx, my, x, height - 36) ? 24 : 48, 24, 24);
    }
    private static boolean inside(double x, double y, int bx, int by) { return x >= bx && x < bx + 24 && y > by && y <= by + 24; }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        if (inside(x, y, width / 2 - 12, height - 36)) { timeline.togglePause(); LegacyGuiElements.playClickSound(); return true; }
        if (inside(x, y, width / 2 - 48, height - 36) && timeline.scene() > 0) { timeline.skip(false); LegacyGuiElements.playClickSound(); return true; }
        if (inside(x, y, width / 2 + 24, height - 36) && timeline.scene() < timeline.sceneCount()) { timeline.skip(true); LegacyGuiElements.playClickSound(); return true; }
        for (int i = 0; i < related.size(); i++) if (inside(x, y, 15, 51 + 36 * i)) {
            LegacyGuiElements.playClickSound(); minecraft.setScreen(new JarTutorialScreen(related.get(i), article)); return true;
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public void onClose() {
        if (article != null) minecraft.setScreen(article);
        else super.onClose();
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
