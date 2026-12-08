package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.FoundryOutletBlock;
import com.hbm.ntm.block.LegacyMachineRenderShapes;
import com.hbm.ntm.blockentity.FoundryBaseBlockEntity;
import com.hbm.ntm.blockentity.FoundryCastingBlockEntity;
import com.hbm.ntm.blockentity.FoundryChannelBlockEntity;
import com.hbm.ntm.blockentity.FoundryOutletBlockEntity;
import com.hbm.ntm.blockentity.FoundrySlagBlockEntity;
import com.hbm.ntm.blockentity.FoundryTankBlockEntity;
import com.hbm.ntm.client.obj.LegacyAtlasCuboidRenderer;
import com.hbm.ntm.client.obj.LegacyIsbrhBlockPlans;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter.PresentStage;
import com.hbm.ntm.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.util.RandomSource;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FoundryRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    private static final ResourceLocation LAVA = sprite("lava_gray");
    private static final TextureSet BASIN_TEXTURES = simpleTextures("basin");
    private static final TextureSet MOLD_TEXTURES = simpleTextures("mold");
    private static final TextureSet CHANNEL_TEXTURES = simpleTextures("channel");
    private static final TextureSet TANK_TEXTURES = tankTextures();
    private static final TextureSet OUTLET_TEXTURES = outletTextures("outlet", null, null);
    private static final TextureSet SLAGTAP_TEXTURES = outletTextures("slagtap",
            OUTLET_TEXTURES.filter(), OUTLET_TEXTURES.lock());

    public FoundryRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(T blockEntity, Vec3 cameraPos) {
        if (blockEntity instanceof FoundryCastingBlockEntity casting && !hasCastingBerVisuals(casting)) {
            return false;
        }
        if (blockEntity instanceof FoundryChannelBlockEntity channel && !hasChannelBerVisuals(channel)) {
            return false;
        }
        if (blockEntity instanceof FoundryTankBlockEntity tank && !hasTankBerVisuals(tank)) {
            return false;
        }
        if (blockEntity instanceof FoundryOutletBlockEntity outlet && !hasOutletBerVisuals(outlet)) {
            return false;
        }
        if (blockEntity instanceof FoundrySlagBlockEntity) {
            return false;
        }
        return BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public void render(T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        if (blockEntity instanceof FoundryCastingBlockEntity casting) {
            if (!hasCastingBerVisuals(casting)
                    || !LegacyBlockEntityRenderCulling.shouldRenderMachine(casting, getViewDistance())) {
                return;
            }
            try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(casting)) {
                int modelLight = LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()
                        ? LegacyRenderLighting.resolveBlockEntityLight(casting, packedLight)
                        : packedLight;
                renderCasting(casting, poseStack, buffer, modelLight, packedLight, packedOverlay);
            }
            return;
        }
        if (blockEntity instanceof FoundryChannelBlockEntity channel && !hasChannelBerVisuals(channel)) {
            return;
        }
        if (blockEntity instanceof FoundryTankBlockEntity tank && !hasTankBerVisuals(tank)) {
            return;
        }
        if (blockEntity instanceof FoundryOutletBlockEntity outlet && !hasOutletBerVisuals(outlet)) {
            return;
        }
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
            int modelLight = LegacyRenderLighting.resolveBlockEntityLight(blockEntity, packedLight);

            if (blockEntity instanceof FoundryChannelBlockEntity channel) {
                renderChannel(channel, poseStack, buffer, modelLight, packedOverlay);
            } else if (blockEntity instanceof FoundryTankBlockEntity tank) {
                renderTank(tank, poseStack, buffer, modelLight, packedOverlay);
            } else if (blockEntity instanceof FoundryOutletBlockEntity outlet) {
                renderOutlet(outlet, poseStack, buffer, modelLight, packedOverlay);
            }
        }
    }

    private static void renderCasting(FoundryCastingBlockEntity casting, PoseStack poseStack,
            MultiBufferSource buffer, int modelLight, int packedLight, int packedOverlay) {
        if (LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()) {
            LegacyIsbrhBlockPlans.FoundryOpenVesselRenderPlan plan = casting.getMoldSize() == 0
                    ? LegacyIsbrhBlockPlans.foundryMoldWorldPlan(0xFFFFFF, false)
                    : LegacyIsbrhBlockPlans.foundryBasinWorldPlan(0xFFFFFF, false);
            renderFaces(withBounds(plan.faces(), castingBounds(plan.kind())), plan.colorPlan(), textureSet(plan.kind()), poseStack, buffer, modelLight,
                    packedOverlay);
        }
        renderCastingItems(casting, poseStack, buffer, packedLight);
        renderCastingFluid(casting, poseStack, buffer, packedOverlay);
    }

    private static void renderChannel(FoundryChannelBlockEntity channel, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        Level level = channel.getLevel();
        BlockPos pos = channel.getBlockPos();
        boolean posX = canChannelConnect(level, pos, Direction.EAST);
        boolean negX = canChannelConnect(level, pos, Direction.WEST);
        boolean posZ = canChannelConnect(level, pos, Direction.SOUTH);
        boolean negZ = canChannelConnect(level, pos, Direction.NORTH);
        LegacyIsbrhBlockPlans.FoundryChannelRenderPlan plan = LegacyIsbrhBlockPlans.foundryChannelWorldPlan(
                0xFFFFFF, false, posX, negX, posZ, negZ,
                channel.getAmount(), channel.getCapacity(), channel.getMoltenColor());
        TextureSet textures = textureSet("channel");
        if (LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()) {
            renderFaces(plan.shellFaces(), plan.colorPlan(), textures, poseStack, buffer, packedLight, packedOverlay);
        }
        renderFluidSurfaces(plan.fluidSurfaces(), textures, poseStack, buffer, packedLight, packedOverlay);
    }

    private static void renderTank(FoundryTankBlockEntity tank, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        Level level = tank.getLevel();
        BlockPos pos = tank.getBlockPos();
        boolean posX = isTank(level, pos.relative(Direction.EAST));
        boolean negX = isTank(level, pos.relative(Direction.WEST));
        boolean posZ = isTank(level, pos.relative(Direction.SOUTH));
        boolean negZ = isTank(level, pos.relative(Direction.NORTH));
        boolean posY = isTank(level, pos.above());
        boolean negY = isTank(level, pos.below());
        LegacyIsbrhBlockPlans.FoundryTankRenderPlan plan = LegacyIsbrhBlockPlans.foundryTankWorldPlan(
                0xFFFFFF, false, posX, negX, posZ, negZ, posY, negY,
                isOutletFacing(level, pos.relative(Direction.EAST), Direction.EAST),
                isOutletFacing(level, pos.relative(Direction.WEST), Direction.WEST),
                isOutletFacing(level, pos.relative(Direction.SOUTH), Direction.SOUTH),
                isOutletFacing(level, pos.relative(Direction.NORTH), Direction.NORTH),
                tank.getRenderAmount(), FoundryTankBlockEntity.CELL_CAPACITY, tank.getMoltenColor());
        TextureSet textures = textureSet("tank");
        if (LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()) {
            renderFaces(plan.shellFaces(), plan.colorPlan(), textures, poseStack, buffer, packedLight, packedOverlay);
        }
        renderFluidSurfaces(plan.fluidSurfaces(), textures, poseStack, buffer, packedLight, packedOverlay);
    }

    private static void renderOutlet(FoundryOutletBlockEntity outlet, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        BlockState state = outlet.getBlockState();
        Direction facing = state.hasProperty(FoundryOutletBlock.FACING)
                ? state.getValue(FoundryOutletBlock.FACING)
                : Direction.NORTH;
        String kind = state.is(ModBlocks.FOUNDRY_SLAGTAP.get()) ? "slagtap" : "outlet";
        LegacyIsbrhBlockPlans.FoundryOutletRenderPlan plan = LegacyIsbrhBlockPlans.foundryOutletWorldPlan(
                legacyOutletMetadata(facing), outlet.getFilter() != null, outlet.isClosed(), 0xFFFFFF, false);
        renderOutletFaces(withBounds(plan.faces(), plan.coreBounds()), plan.colorPlan(), textureSet(kind), poseStack, buffer, packedLight,
                packedOverlay, LegacyMachineRenderShapes.renderChunkBakedStaticsInBer());
    }

    private static void renderCastingFluid(FoundryCastingBlockEntity casting, PoseStack poseStack,
            MultiBufferSource buffer, int packedOverlay) {
        if (casting.getMaterialType() == null || casting.getAmount() <= 0) {
            return;
        }
        double y = casting.getMoltenLevel();
        if (y <= 0.0D) {
            return;
        }
        double min = 0.125D;
        double max = 0.875D;
        int color = casting.getMaterialType().moltenColor;
        LegacyMachineEffectPresenter.enqueueAtlasSpriteQuadGroup(PresentStage.AFTER_BLOCK_ENTITIES, poseStack,
                buffer, LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL,
                quads -> LegacyTexturedQuadRenderer.spritePixelQuadDirect(LegacyTexturedQuadRenderer.blockSprite(LAVA), quads,
                LightTexture.FULL_BRIGHT, packedOverlay, 0.0F, 1.0F, 0.0F,
                min, y, min, min * 16, max * 16,
                min, y, max, max * 16, max * 16,
                max, y, max, max * 16, min * 16,
                max, y, min, min * 16, min * 16,
                color, 255));
        LegacyMachineEffectPresenter.enqueueAtlasSpriteQuadGroup(PresentStage.AFTER_BLOCK_ENTITIES, poseStack,
                buffer, LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE,
                quads -> LegacyTexturedQuadRenderer.spritePixelQuadDirect(LegacyTexturedQuadRenderer.blockSprite(LAVA), quads,
                        LightTexture.FULL_BRIGHT, packedOverlay, 0.0F, 1.0F, 0.0F,
                        min, y, min, min * 16, max * 16,
                        min, y, max, max * 16, max * 16,
                        max, y, max, max * 16, min * 16,
                        max, y, min, min * 16, min * 16,
                        0xFFFFFF, 77));
    }

    private static void renderCastingItems(FoundryCastingBlockEntity casting, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        ItemStack mold = casting.getMoldStack();
        if (!mold.isEmpty()) {
            renderFlatItem(mold, 0.13D, poseStack, buffer, packedLight, casting);
        }
        ItemStack output = casting.getOutputStack();
        if (!output.isEmpty()) {
            double height = casting.getMoldSize() == 0 ? 0.25D : 0.875D;
            if (output.getItem() instanceof BlockItem blockItem) {
                renderCastBlock(blockItem, height, poseStack, buffer, packedLight);
            } else {
                renderFlatItem(output, height, poseStack, buffer, packedLight, casting);
            }
        }
    }

    private static void renderCastBlock(BlockItem item, double height, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        // RenderFoundry#drawBlock uses the block's top icon, not its item model.
        BlockState state = item.getBlock().defaultBlockState();
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        var top = model.getQuads(state, Direction.UP, RandomSource.create(0), ModelData.EMPTY, null);
        TextureAtlasSprite sprite = top.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : top.get(0).getSprite();
        LegacyTexturedQuadRenderer.spritePixelQuadDirect(sprite, poseStack, buffer, packedLight,
                OverlayTexture.NO_OVERLAY, LegacyTexturedRenderMode.CUTOUT_NO_CULL, 0, 1, 0,
                .125, height, .125, 0, 16,
                .125, height, .875, 16, 16,
                .875, height, .875, 16, 0,
                .875, height, .125, 0, 0, 0xFFFFFF, 77);
    }

    private static void renderFlatItem(ItemStack stack, double height, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, BlockEntity blockEntity) {
        var itemRenderer = Minecraft.getInstance().getItemRenderer();
        var model = itemRenderer.getModel(stack, blockEntity == null ? null : blockEntity.getLevel(), null, 0);
        if (!model.isGui3d() && !model.isCustomRenderer()) {
            TextureAtlasSprite icon = model.getParticleIcon(ModelData.EMPTY);
            java.util.function.Consumer<LegacyTexturedQuadRenderer.SpritePixelQuadSink> draw =
                    quads -> LegacyTexturedQuadRenderer.spritePixelQuadDirect(icon, quads, packedLight,
                            OverlayTexture.NO_OVERLAY, 0, 1, 0,
                            .125, height, .125, 0, 0,
                            .125, height, .875, 0, 16,
                            .875, height, .875, 16, 16,
                            .875, height, .125, 16, 0, 0xFFFFFF, 255);
            if (blockEntity == null) draw.accept(LegacyTexturedQuadRenderer.spritePixelQuadSink(poseStack, buffer,
                    LegacyTexturedRenderMode.CUTOUT_NO_CULL));
            else LegacyMachineEffectPresenter.enqueueAtlasSpriteQuadGroup(PresentStage.AFTER_BLOCK_ENTITIES,
                    poseStack, buffer, LegacyTexturedRenderMode.CUTOUT_NO_CULL, draw);
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5D, height, 0.5D);
        LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
        // The source GUI image is 16 pixels at 12/256 block per pixel.
        // GUI Y grows downwards: its top edge maps to Z=.125 after Rx90.
        poseStack.scale(0.75F, -0.75F, 0.0001F);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI,
                packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer,
                blockEntity == null ? null : blockEntity.getLevel(), 0);
        poseStack.popPose();
    }

    /** Source WIAJ draws the same foundry plans against a display snapshot, without a live Level. */
    public static void renderPreviewShell(String kind, BlockState state, int amount, int color,
            boolean closed, PoseStack pose, MultiBufferSource buffer) {
        int light = LightTexture.FULL_BRIGHT, overlay = OverlayTexture.NO_OVERLAY;
        if (kind.equals("channel")) {
            var plan = LegacyIsbrhBlockPlans.foundryChannelWorldPlan(0xFFFFFF, false,
                    state.getValue(com.hbm.ntm.block.FoundryChannelBlock.EAST),
                    state.getValue(com.hbm.ntm.block.FoundryChannelBlock.WEST),
                    state.getValue(com.hbm.ntm.block.FoundryChannelBlock.SOUTH),
                    state.getValue(com.hbm.ntm.block.FoundryChannelBlock.NORTH), amount,
                    com.hbm.inventory.material.MaterialShapes.INGOT.q(2), color);
            renderFaces(plan.shellFaces(), plan.colorPlan(), CHANNEL_TEXTURES, pose, buffer, light, overlay);
            renderFluidSurfaces(plan.fluidSurfaces(), CHANNEL_TEXTURES, pose, buffer, light, overlay);
        } else if (kind.equals("tank")) {
            var plan = LegacyIsbrhBlockPlans.foundryTankWorldPlan(0xFFFFFF, false,
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.EAST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.WEST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.SOUTH),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.NORTH),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.UP),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.DOWN),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_EAST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_WEST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_SOUTH),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_NORTH), amount,
                    com.hbm.inventory.material.MaterialShapes.BLOCK.q(4), color);
            renderFaces(plan.shellFaces(), plan.colorPlan(), TANK_TEXTURES, pose, buffer, light, overlay);
            renderFluidSurfaces(plan.fluidSurfaces(), TANK_TEXTURES, pose, buffer, light, overlay);
        } else if (kind.equals("outlet")) {
            var plan = LegacyIsbrhBlockPlans.foundryOutletWorldPlan(legacyOutletMetadata(state.getValue(FoundryOutletBlock.FACING)),
                    false, closed, 0xFFFFFF, false);
            renderOutletFaces(withBounds(plan.faces(), plan.coreBounds()), plan.colorPlan(), OUTLET_TEXTURES, pose, buffer, light, overlay, true);
        } else {
            var plan = kind.equals("mold") ? LegacyIsbrhBlockPlans.foundryMoldWorldPlan(0xFFFFFF, false)
                    : LegacyIsbrhBlockPlans.foundryBasinWorldPlan(0xFFFFFF, false);
            renderFaces(withBounds(plan.faces(), castingBounds(kind)), plan.colorPlan(), textureSet(kind), pose, buffer, light, overlay);
        }
    }

    public static void renderPreviewCasting(String kind, ItemStack mold, ItemStack output, int amount, int color,
            PoseStack pose, MultiBufferSource buffer) {
        if (!mold.isEmpty()) renderFlatItem(mold, .13, pose, buffer, LightTexture.FULL_BRIGHT, null);
        if (!output.isEmpty()) {
            double height = kind.equals("mold") ? .25 : .875;
            if (output.getItem() instanceof BlockItem item) renderCastBlock(item, height, pose, buffer, LightTexture.FULL_BRIGHT);
            else renderFlatItem(output, height, pose, buffer, LightTexture.FULL_BRIGHT, null);
        }
        var installed = com.hbm.ntm.item.FoundryMoldItem.getMold(mold);
        if (installed == null || amount <= 0) return;
        double y = .125 + (kind.equals("mold") ? .25 : .75) * amount / installed.cost();
        previewSurface(pose, buffer, y, color, 255, LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL);
        previewSurface(pose, buffer, y, 0xFFFFFF, 77, LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE);
    }

    private static void previewSurface(PoseStack pose, MultiBufferSource buffer, double y, int color, int alpha,
            LegacyTexturedRenderMode mode) {
        LegacyTexturedQuadRenderer.spritePixelQuadDirect(LegacyTexturedQuadRenderer.blockSprite(LAVA), pose, buffer,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, mode, 0, 1, 0,
                .125, y, .125, 2, 14, .125, y, .875, 14, 14,
                .875, y, .875, 14, 2, .875, y, .125, 2, 2, color, alpha);
    }

    public static void renderStaticShell(String kind, BlockState state, boolean inventory, PoseStack poseStack,
            MultiBufferSource buffer) {
        Iterable<LegacyIsbrhBlockPlans.FoundryFaceDrawPlan> faces;
        LegacyIsbrhBlockPlans.FoundryColorPlan colors;
        if (kind.equals("channel")) {
            var plan = inventory ? LegacyIsbrhBlockPlans.foundryChannelInventoryPlan()
                    : LegacyIsbrhBlockPlans.foundryChannelWorldPlan(0xFFFFFF, false,
                            state.getValue(com.hbm.ntm.block.FoundryChannelBlock.EAST),
                            state.getValue(com.hbm.ntm.block.FoundryChannelBlock.WEST),
                            state.getValue(com.hbm.ntm.block.FoundryChannelBlock.SOUTH),
                            state.getValue(com.hbm.ntm.block.FoundryChannelBlock.NORTH), 0, 1, 0xFFFFFF);
            faces = plan.shellFaces();
            colors = plan.colorPlan();
        } else if (kind.equals("tank") && !inventory) {
            var plan = LegacyIsbrhBlockPlans.foundryTankWorldPlan(0xFFFFFF, false,
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.EAST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.WEST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.SOUTH),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.NORTH),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.UP),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.DOWN),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_EAST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_WEST),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_SOUTH),
                    state.getValue(com.hbm.ntm.block.FoundryTankBlock.OUTLET_NORTH), 0, 1, 0xFFFFFF);
            faces = plan.shellFaces();
            colors = plan.colorPlan();
        } else if (kind.equals("outlet") || kind.equals("slagtap")) {
            var plan = inventory ? LegacyIsbrhBlockPlans.foundryOutletInventoryPlan()
                    : LegacyIsbrhBlockPlans.foundryOutletWorldPlan(legacyOutletMetadata(state.getValue(FoundryOutletBlock.FACING)),
                            false, false, 0xFFFFFF, false);
            faces = withBounds(plan.faces(), plan.coreBounds());
            colors = plan.colorPlan();
        } else {
            // RenderFoundryTank's inventory shell is identical to the deep basin.
            var plan = kind.equals("mold") ? LegacyIsbrhBlockPlans.foundryMoldInventoryPlan()
                    : LegacyIsbrhBlockPlans.foundryBasinInventoryPlan();
            faces = withBounds(plan.faces(), castingBounds(kind));
            colors = plan.colorPlan();
        }
        if (inventory) {
            // Legacy inventory emits white faces and lets item lighting use their normals.
            colors = new LegacyIsbrhBlockPlans.FoundryColorPlan(0xFFFFFF, false, 0xFFFFFF,
                    1, 1, 1, 1, 1, 1, 1);
        }
        renderFaces(faces, colors, textureSet(kind), poseStack, buffer, 0, 0);
    }

    private static java.util.List<LegacyIsbrhBlockPlans.FoundryFaceDrawPlan> withBounds(
            java.util.List<LegacyIsbrhBlockPlans.FoundryFaceDrawPlan> faces,
            LegacyAtlasCuboidRenderer.CuboidBounds bounds) {
        if (bounds == null) return faces;
        return faces.stream().map(face -> new LegacyIsbrhBlockPlans.FoundryFaceDrawPlan(face.direction(),
                face.iconRole(), face.boundsOverride() == null ? bounds : face.boundsOverride(),
                face.offsetX(), face.offsetY(), face.offsetZ(), face.colorRole(),
                face.alternateUResetRequired(), face.fullBright())).toList();
    }

    private static LegacyAtlasCuboidRenderer.CuboidBounds castingBounds(String kind) {
        return new LegacyAtlasCuboidRenderer.CuboidBounds(0, 0, 0, 1, kind.equals("mold") ? .5 : 1, 1);
    }

    private static void renderFaces(Iterable<LegacyIsbrhBlockPlans.FoundryFaceDrawPlan> faces,
            LegacyIsbrhBlockPlans.FoundryColorPlan colors, TextureSet textures, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        LegacyTexturedQuadRenderer.SpriteQuadBatch batch = LegacyTexturedQuadRenderer.spriteQuadBatch(poseStack,
                buffer, shellRenderMode(), 255);
        for (LegacyIsbrhBlockPlans.FoundryFaceDrawPlan face : faces) {
            int light = face.fullBright() ? LightTexture.FULL_BRIGHT : packedLight;
            if (buffer instanceof com.hbm.ntm.client.model.LegacyStaticQuadCollector collector) {
                collector.sprite(textures.sprite(face.iconRole()), com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
            }
            renderFace(face, textures.sprite(face.iconRole()), batch, light, packedOverlay,
                    faceColor(colors, face.colorRole()));
        }
    }

    private static void renderOutletFaces(Iterable<LegacyIsbrhBlockPlans.FoundryFaceDrawPlan> faces,
            LegacyIsbrhBlockPlans.FoundryColorPlan colors, TextureSet textures, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, boolean renderCore) {
        LegacyTexturedQuadRenderer.SpriteQuadBatch batch = LegacyTexturedQuadRenderer.spriteQuadBatch(poseStack,
                buffer, shellRenderMode(), 255);
        for (LegacyIsbrhBlockPlans.FoundryFaceDrawPlan face : faces) {
            if (!renderCore && !isOutletDynamicFace(face)) {
                continue;
            }
            int light = face.fullBright() ? LightTexture.FULL_BRIGHT : packedLight;
            if (buffer instanceof com.hbm.ntm.client.model.LegacyStaticQuadCollector collector) {
                collector.sprite(textures.sprite(face.iconRole()), com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
            }
            renderFace(face, textures.sprite(face.iconRole()), batch, light, packedOverlay,
                    faceColor(colors, face.colorRole()));
        }
    }

    private static boolean isOutletDynamicFace(LegacyIsbrhBlockPlans.FoundryFaceDrawPlan face) {
        return "iconFilter".equals(face.iconRole()) || "iconLock".equals(face.iconRole());
    }

    private static LegacyTexturedRenderMode shellRenderMode() {
        // Source ISBRH shell faces already contain their directional shade colors.
        return com.hbm.ntm.client.render.LegacyModelViewRenderContext.hasGuiProjection()
                ? LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL : LegacyTexturedRenderMode.CUTOUT_NO_CULL;
    }

    private static void renderFluidSurfaces(Iterable<LegacyIsbrhBlockPlans.FoundryFluidSurfacePlan> surfaces,
            TextureSet textures, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        LegacyTexturedQuadRenderer.SpriteQuadBatch batch = LegacyTexturedQuadRenderer.spriteQuadBatch(poseStack,
                buffer, LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL, 255);
        for (LegacyIsbrhBlockPlans.FoundryFluidSurfacePlan surface : surfaces) {
            int light = surface.fullBright() ? LightTexture.FULL_BRIGHT : packedLight;
            LegacyAtlasCuboidRenderer.CuboidBounds bounds = surface.bounds();
            if (bounds == null) {
                continue;
            }
            for (Direction direction : surface.directions()) {
                renderFace(new LegacyIsbrhBlockPlans.FoundryFaceDrawPlan(direction, surface.iconRole(), bounds,
                                0, 0, 0, "top", false, surface.fullBright()),
                        textures.sprite(surface.iconRole()), batch, light, packedOverlay, surface.color());
            }
        }
    }

    private static void renderFace(LegacyIsbrhBlockPlans.FoundryFaceDrawPlan face, TextureAtlasSprite sprite,
            LegacyTexturedQuadRenderer.SpriteQuadBatch batch, int packedLight, int packedOverlay, int color) {
        var bounds = face.boundsOverride() == null
                ? new LegacyAtlasCuboidRenderer.CuboidBounds(0, 0, 0, 1, 1, 1) : face.boundsOverride();
        var quad = LegacyAtlasCuboidRenderer.croppedCuboidPlan(bounds).faces().stream()
                .filter(candidate -> candidate.direction() == face.direction()).findFirst().orElseThrow();
        var a = quad.vertices().get(0);
        var b = quad.vertices().get(1);
        var c = quad.vertices().get(2);
        var d = quad.vertices().get(3);
        LegacyTexturedQuadRenderer.spritePixelQuadDirect(sprite, batch, packedLight, packedOverlay,
                quad.normalX(), quad.normalY(), quad.normalZ(),
                a.x() + face.offsetX(), a.y() + face.offsetY(), a.z() + face.offsetZ(), a.u(), a.v(),
                b.x() + face.offsetX(), b.y() + face.offsetY(), b.z() + face.offsetZ(), b.u(), b.v(),
                c.x() + face.offsetX(), c.y() + face.offsetY(), c.z() + face.offsetZ(), c.u(), c.v(),
                d.x() + face.offsetX(), d.y() + face.offsetY(), d.z() + face.offsetZ(), d.u(), d.v(), color, 255);
    }

    private static int faceColor(LegacyIsbrhBlockPlans.FoundryColorPlan colors, String role) {
        float multiplier = switch (role) {
            case "bottom" -> colors.bottomMultiplier();
            case "x" -> colors.xMultiplier();
            case "z" -> colors.zMultiplier();
            default -> colors.topMultiplier();
        };
        return clamp(colors.red() * multiplier) << 16
                | clamp(colors.green() * multiplier) << 8
                | clamp(colors.blue() * multiplier);
    }

    private static int clamp(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }

    private static boolean canChannelConnect(Level level, BlockPos pos, Direction direction) {
        if (level == null) {
            return false;
        }
        BlockPos target = pos.relative(direction);
        BlockState state = level.getBlockState(target);
        if ((state.is(ModBlocks.FOUNDRY_OUTLET.get()) || state.is(ModBlocks.FOUNDRY_SLAGTAP.get()))
                && state.hasProperty(FoundryOutletBlock.FACING)) {
            return state.getValue(FoundryOutletBlock.FACING) == direction;
        }
        return state.is(ModBlocks.FOUNDRY_CHANNEL.get()) || state.is(ModBlocks.FOUNDRY_MOLD.get());
    }

    private static boolean isTank(Level level, BlockPos pos) {
        return level != null && level.getBlockState(pos).is(ModBlocks.FOUNDRY_TANK.get());
    }

    private static boolean isOutletFacing(Level level, BlockPos pos, Direction direction) {
        if (level == null) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return (state.is(ModBlocks.FOUNDRY_OUTLET.get()) || state.is(ModBlocks.FOUNDRY_SLAGTAP.get()))
                && state.hasProperty(FoundryOutletBlock.FACING)
                && state.getValue(FoundryOutletBlock.FACING) == direction;
    }

    private static int legacyOutletMetadata(Direction direction) {
        return direction.get3DDataValue();
    }

    private static boolean hasCastingBerVisuals(FoundryCastingBlockEntity casting) {
        return LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()
                || casting.getMaterialType() != null && casting.getAmount() > 0 && casting.getMoltenLevel() > 0.0D
                || !casting.getMoldStack().isEmpty()
                || !casting.getOutputStack().isEmpty();
    }

    private static boolean hasChannelBerVisuals(FoundryChannelBlockEntity channel) {
        return LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()
                || channel.getMaterialType() != null && channel.getAmount() > 0;
    }

    private static boolean hasTankBerVisuals(FoundryTankBlockEntity tank) {
        return LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()
                || tank.getMaterialType() != null && tank.getAmount() > 0;
    }

    private static boolean hasOutletBerVisuals(FoundryOutletBlockEntity outlet) {
        return LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()
                || outlet.getFilter() != null
                || outlet.isClosed();
    }

    private static TextureSet textureSet(String kind) {
        return switch (kind) {
            case "basin" -> BASIN_TEXTURES;
            case "mold" -> MOLD_TEXTURES;
            case "channel" -> CHANNEL_TEXTURES;
            case "tank" -> TANK_TEXTURES;
            case "slagtap" -> SLAGTAP_TEXTURES;
            default -> OUTLET_TEXTURES;
        };
    }

    private static ResourceLocation sprite(String name) {
        return new ResourceLocation(HbmNtm.MOD_ID, "block/" + name);
    }

    private static TextureSet simpleTextures(String kind) {
        return new TextureSet(
                sprite("foundry_" + kind + "_top"),
                sprite("foundry_" + kind + "_bottom"),
                sprite("foundry_" + kind + "_inner"),
                sprite("foundry_" + kind + "_side"),
                null, null, null, null, null, null, LAVA);
    }

    private static TextureSet tankTextures() {
        return new TextureSet(
                sprite("foundry_tank_top"),
                sprite("foundry_tank_bottom"),
                sprite("foundry_tank_inner"),
                sprite("foundry_tank_side"),
                sprite("foundry_tank_side_outlet"),
                sprite("foundry_tank_upper"),
                sprite("foundry_tank_upper_outlet"),
                null, null, null, LAVA);
    }

    private static TextureSet outletTextures(String kind, ResourceLocation filterFallback,
            ResourceLocation lockFallback) {
        return new TextureSet(
                sprite("foundry_" + kind + "_top"),
                sprite("foundry_" + kind + "_bottom"),
                sprite("foundry_" + kind + "_inner"),
                sprite("foundry_" + kind + "_side"),
                null, null, null,
                sprite("foundry_" + kind + "_front"),
                filterFallback == null ? sprite("foundry_" + kind + "_filter") : filterFallback,
                lockFallback == null ? sprite("foundry_" + kind + "_lock") : lockFallback,
                LAVA);
    }

    private record TextureSet(ResourceLocation top, ResourceLocation bottom, ResourceLocation inner,
            ResourceLocation side, ResourceLocation sideOutlet, ResourceLocation sideUpper,
            ResourceLocation sideUpperOutlet, ResourceLocation front, ResourceLocation filter,
            ResourceLocation lock, ResourceLocation lava) {
        TextureAtlasSprite sprite(String role) {
            return LegacyTexturedQuadRenderer.blockSprite(switch (role) {
                case "iconBottom" -> bottom;
                case "iconInner" -> inner;
                case "iconSide" -> side;
                case "iconSideOutlet" -> sideOutlet == null ? top : sideOutlet;
                case "iconSideUpper" -> sideUpper == null ? top : sideUpper;
                case "iconSideUpperOutlet" -> sideUpperOutlet == null ? top : sideUpperOutlet;
                case "iconFront" -> front == null ? top : front;
                case "iconFilter" -> filter == null ? top : filter;
                case "iconLock" -> lock == null ? top : lock;
                case "iconLava" -> lava;
                default -> top;
            });
        }
    }
}
