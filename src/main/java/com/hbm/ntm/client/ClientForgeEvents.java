package com.hbm.ntm.client;

import com.hbm.ntm.client.renderer.ModularJetpackRenderer;
import com.hbm.ntm.client.plume.PlumeLibrary;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.armor.ArmorModHandler;
import com.hbm.ntm.armor.ArmorModItem;
import com.hbm.ntm.armor.ArmorModItems;
import com.hbm.ntm.client.anim.LegacyHbmAnimations;
import com.hbm.ntm.client.light.ClientBlockLightOverrides;
import com.hbm.ntm.client.overlay.LegacyHelmetOverlayRenderer;
import com.hbm.ntm.client.overlay.LegacyAshExposureOverlay;
import com.hbm.ntm.client.overlay.LegacyHevHudRenderer;
import com.hbm.ntm.client.overlay.LegacyLookOverlayRenderer;
import com.hbm.ntm.client.obj.ObjArmorModels;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.LegacyWavefrontModel.RenderBackendClearReason;
import com.hbm.ntm.client.overlay.LegacyItemHudRenderer;
import com.hbm.ntm.client.particle.HbmDeferredParticleRenderer;
import com.hbm.ntm.client.render.HbmBlackHoleEffects;
import com.hbm.ntm.client.render.HbmClientGeometryInvalidation;
import com.hbm.ntm.client.render.HbmOverheadMarkers;
import com.hbm.ntm.client.render.HbmThermalVisionRenderer;
import com.hbm.ntm.client.render.HbmVatsRenderer;
import com.hbm.ntm.client.render.HbmRenderEffects;
import com.hbm.ntm.client.renderer.RebarFillRenderBudget;
import com.hbm.ntm.client.render.HbmRenderFrameLight;
import com.hbm.ntm.client.render.HbmRenderFrameFlags;
import com.hbm.ntm.client.render.ConveyorRoutePreview;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter.PresentStage;
import com.hbm.ntm.client.render.culling.HbmRenderFrameCulling;
import com.hbm.ntm.client.render.shader.HbmIrisRenderBatch;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.client.render.LegacyMultiblockHighlightRenderer;
import com.hbm.ntm.client.render.LegacyMultiblockPlacementPreview;
import com.hbm.ntm.client.render.DrillGunHighlightRenderer;
import com.hbm.ntm.client.renderer.LegacyAccessoryRenderHelper;
import com.hbm.ntm.client.renderer.LegacyArmorCapeRenderer;
import com.hbm.ntm.client.renderer.LegacyHeadArmorRenderer;
import com.hbm.ntm.client.renderer.LegacyJetpackRenderer;
import com.hbm.ntm.client.renderer.LegacyLightSampleCache;
import com.hbm.ntm.client.renderer.LegacyObjArmorRenderer;
import com.hbm.ntm.client.renderer.LegacySpecialAccessoryRenderer;
import com.hbm.ntm.client.renderer.LegacyRenderLighting;
import com.hbm.ntm.client.renderer.LegacyScreenQuadRenderer;
import com.hbm.ntm.client.renderer.LegacySkyboxRenderer;
import com.hbm.ntm.client.renderer.NukeTorexRenderer;
import com.hbm.ntm.client.screen.ArmorTableScreen;
import com.hbm.ntm.client.screen.WeaponTableScreen;
import com.hbm.ntm.client.renderer.SednaGunHudRenderer;
import com.hbm.ntm.client.renderer.SednaGunItemRenderer;
import com.hbm.ntm.client.renderer.LegacyItemRendererBridge;
import com.hbm.ntm.client.renderer.PowerArmorWeaponItemRenderer;
import com.hbm.ntm.client.sound.LegacyMovingEntitySound;
import com.hbm.ntm.client.sound.LegacyNullSoundRedirects;
import com.hbm.ntm.client.sound.SoundLoopSiren;
import com.hbm.ntm.blockentity.CustomNukeBlockEntity;
import com.hbm.ntm.blockentity.LegacyMachineRenderBounds;
import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.config.RadiationConfig;
import com.hbm.ntm.damage.DamageResistanceTooltipUtil;
import com.hbm.ntm.entity.effect.BlackHoleEntity;
import com.hbm.ntm.entity.effect.QuasarEntity;
import com.hbm.ntm.entity.effect.RagingVortexEntity;
import com.hbm.ntm.entity.effect.VortexEntity;
import com.hbm.ntm.api.item.HazardClass;
import com.hbm.ntm.api.item.HoldableWeapon;
import com.hbm.ntm.item.SednaGunItem;
import com.hbm.ntm.item.PowerArmorWeaponItem;
import com.hbm.ntm.item.FsbArmorItem;
import com.hbm.ntm.item.StingerGunItem;
import com.hbm.ntm.bullet.SednaWeaponModInstallManager;
import com.hbm.ntm.network.packet.EntitySyncPacket;
import com.hbm.ntm.network.packet.TileSyncPacket;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.radiation.ArmorRegistry;
import com.hbm.ntm.radiation.ArmorUtil;
import com.hbm.ntm.radiation.CraterBiomeUtil;
import com.hbm.ntm.radiation.HazardTooltipUtil;
import com.hbm.ntm.recipe.LegacyBlueprintPools;
import com.hbm.ntm.registry.ModCreativeTabs;
import com.hbm.ntm.registry.ModParticleTypes;
import com.hbm.ntm.util.HbmShadyUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private static final TagKey<Item> LEGACY_DFC = TagKey.create(Registries.ITEM,
            new ResourceLocation(HbmNtm.MOD_ID, "legacy_dfc"));
    private static final ResourceLocation OVERLAY_MISC_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/overlay_misc.png");
    private static final UUID PU_238 = UUID.fromString(HbmShadyUtil.PU_238);
    private static final Random PU_AURA_RANDOM = new Random();
    private static boolean hadLevel;
    private static boolean renderDeepReeds;
    private static int renderedRbmkHeight;
    private static boolean pushedNukeHudShake;
    private static float renderSoot;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0D);
    private static PoseStack torexCloudletPose = new PoseStack();
    private static final int NOTICE_EMPTY_GAS_MASK_FILTER = 1;
    private static final int NOTICE_EMPTY_GAS_MASK_FILTER_MILLIS = 1_500;
    private static final Map<Integer, Long> VANISHED_ENTITIES = new HashMap<>();
    private static final Map<Integer, LegacyObjArmorRenderer.PartVisibilityState> LEGACY_PART_VISIBILITY = new HashMap<>();

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().is(LEGACY_DFC)) {
            event.getToolTip().add(Component.translatable("tooltip.hbm_ntm_rebirth.dfc.legacy")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        ClientMachineUpgradeTooltip.appendForcefieldInfo(event.getItemStack(), event.getToolTip());
        com.hbm.ntm.util.BlockBlastInformation.appendTooltip(event.getItemStack(), event.getToolTip());
        HazardTooltipUtil.addHazardInformation(event.getItemStack(), event.getToolTip(), event.getEntity());
        DamageResistanceTooltipUtil.addResistanceInformation(event.getItemStack(), event.getToolTip());
        addHazmatProtectionInformation(event.getItemStack(), event.getToolTip());
        addCustomNukeInformation(event.getItemStack(), event.getToolTip());
        addInstalledArmorModInformation(event);
        addItemTagInformation(event);
        addWeaponTableRecognizedMods(event);
    }

    /** Exact old GUIWeaponTable-only recognizedMods tooltip visibility and red line layout. */
    private static void addWeaponTableRecognizedMods(ItemTooltipEvent event) {
        if (!(Minecraft.getInstance().screen instanceof WeaponTableScreen)
                || !(event.getItemStack().getItem() instanceof SednaGunItem)) {
            return;
        }
        List<ItemStack> recognized = SednaWeaponModInstallManager.recognizedUpgradeItems(event.getItemStack(), 0);
        if (recognized.isEmpty()) {
            return;
        }
        event.getToolTip().add(Component.translatable("gui.weapon.accepts").append(":")
                .withStyle(ChatFormatting.RED));
        for (ItemStack mod : recognized) {
            event.getToolTip().add(Component.literal("  ").append(mod.getHoverName())
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static void addInstalledArmorModInformation(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ArmorItem) || !ArmorModHandler.hasMods(stack)) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (!Screen.hasShiftDown() && !(minecraft.screen instanceof ArmorTableScreen)) {
            event.getToolTip().add(Component.translatable("text.hbm_ntm_rebirth.174fd0e7e3ff")
                    .append(Component.translatable("key.keyboard.left.shift").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC))
                    .append(Component.translatable("text.hbm_ntm_rebirth.6cc06ed46e50"))
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            return;
        }

        event.getToolTip().add(Component.translatable("text.hbm_ntm_rebirth.a3c163b02564").withStyle(ChatFormatting.YELLOW));
        ItemStack[] mods = ArmorModHandler.pryMods(stack);
        for (int i = 0; i < ArmorModHandler.battery; i++) {
            ItemStack mod = mods[i];
            if (mod.getItem() instanceof ArmorModItem armorMod) {
                armorMod.appendInstalledArmorModTooltip(mod, stack, event.getToolTip(), event.getFlags());
            }
        }
    }

    private static void addItemTagInformation(ItemTooltipEvent event) {
        if (!event.getFlags().isAdvanced() || !HbmClientConfig.itemTagTooltips()) {
            return;
        }
        List<ResourceLocation> tags = event.getItemStack().getTags()
                .map(tag -> tag.location())
                .sorted(Comparator.comparing(ResourceLocation::toString))
                .toList();
        if (tags.isEmpty()) {
            return;
        }
        event.getToolTip().add(Component.translatable("text.hbm_ntm_rebirth.63a5236fb696").withStyle(ChatFormatting.BLUE));
        for (ResourceLocation tag : tags) {
            event.getToolTip().add(Component.literal(" -" + tag).withStyle(ChatFormatting.AQUA));
        }
    }

    private static void addCustomNukeInformation(ItemStack stack, List<Component> tooltip) {
        if (!HbmClientConfig.customNukeTooltips()) {
            return;
        }
        CustomNukeBlockEntity.CustomNukeTooltipEntry entry = CustomNukeBlockEntity.getTooltipEntry(stack);
        if (entry == null) {
            return;
        }
        if (!tooltip.isEmpty()) {
            tooltip.add(Component.empty());
        }
        String prefix = entry.multiplier() ? Component.translatable("text.hbm_ntm_rebirth.2ceb6f160e5c").getString() : Component.translatable("text.hbm_ntm_rebirth.06ef9a041ff7").getString();
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.4e08b13d4f26", (prefix + entry.value()), Component.translatable(entry.stage()))
                .withStyle(ChatFormatting.GOLD));
    }

    private static void addHazmatProtectionInformation(ItemStack stack, List<Component> tooltip) {
        List<HazardClass> protections = ArmorRegistry.hazardClasses.get(stack.getItem());
        if (protections == null || protections.isEmpty()) {
            return;
        }

        if (!Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.hbm_ntm_rebirth.protection.hold_shift",
                    Component.translatable("key.keyboard.left.shift").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC))
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            return;
        }

        tooltip.add(Component.translatable("hazard.prot").withStyle(ChatFormatting.GOLD));
        for (HazardClass hazardClass : protections) {
            tooltip.add(Component.literal("  ")
                    .append(Component.translatable(hazardClass.translationKey()))
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null) {
            sound = event.getOriginalSound();
        }
        if (LegacyNullSoundRedirects.handle(sound)) {
            event.setSound(null);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof PowerArmorWeaponItem powerArmorWeapon
                && powerArmorWeapon.kind() == PowerArmorWeaponItem.Kind.MELEE) {
            Minecraft minecraft = Minecraft.getInstance();
            Player player = minecraft.player;
            if (player != null && PowerArmorWeaponItemRenderer.INSTANCE.renderFirstPerson(stack, player,
                    event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), event.getPartialTick())) {
                event.setCanceled(true);
            }
            return;
        }
        if (!(stack.getItem() instanceof SednaGunItem gun)) {
            return;
        }
        // The old standalone FireExt renderer uses the vanilla item-hand root.
        if ("gun_fireext".equals(gun.gunConfig().legacyName())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) {
            return;
        }

        event.setCanceled(true);
        if ("gun_m2".equals(gun.gunConfig().legacyName()) && player.getItemInHand(event.getHand()).is(gun)) {
            // The hand renderer can still hold a copy from before the last shot.
            stack = player.getItemInHand(event.getHand());
        }
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        ItemDisplayContext context = arm == HumanoidArm.LEFT
                ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        LegacySednaFirstPersonMotion.apply(minecraft, stack, poseStack, event.getPartialTick());
        LegacyItemRendererBridge.withDisplayContext(SednaGunItemRenderer.INSTANCE).renderByItem(
                stack, context, poseStack, event.getMultiBufferSource(),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    // Legacy RenderInfoSystem receives CROSSHAIRS even when another overlay cancels it.
    // Player notices (including "HUD off") are independent of the equipment HUD.
    @SubscribeEvent(receiveCanceled = true)
    public static void onPlayerNotices(RenderGuiOverlayEvent.Pre event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && !minecraft.options.hideGui) {
            ClientInformMessages.render(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(),
                    event.getWindow().getGuiScaledHeight());
        }
    }

    @SubscribeEvent
    public static void onOverlayPre(RenderGuiOverlayEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (LegacyHevHudRenderer.handlePre(event)) {
            return;
        }
        if (!ClientHbmPlayerProperties.shouldRenderHud()) {
            popNukeHudShake(event.getGuiGraphics());
            return;
        }

        if (event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && NukeHudEffects.hasFlash()) {
            renderNukeFlash(event);
        }

        if (event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            renderSednaCrosshair(event, minecraft);
        }

        if (event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            if (NukeHudEffects.hasShake()) {
                event.getGuiGraphics().pose().pushPose();
                pushedNukeHudShake = true;
                NukeHudEffects.translateShake(event.getGuiGraphics());
            }
            if (RadiationHud.hasGeigerCounter(minecraft.player)) {
                RadiationHud.render(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(),
                        event.getWindow().getGuiScaledHeight());
            }
        }
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (event.getOverlay().id().equals(VanillaGuiOverlay.HELMET.id())) {
            LegacyHelmetOverlayRenderer.render(event);
            return;
        }
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }
        if (!ClientHbmPlayerProperties.shouldRenderHud()) {
            return;
        }
        SednaGunHudRenderer.render(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(),
                event.getWindow().getGuiScaledHeight(), player);
        ArmorModuleHud.render(event.getGuiGraphics(), event.getWindow().getGuiScaledWidth(),
                event.getWindow().getGuiScaledHeight(), player);
        DashHud.render(event.getGuiGraphics(), event.getWindow().getGuiScaledHeight());
    }

    private static void renderSednaCrosshair(RenderGuiOverlayEvent.Pre event, Minecraft minecraft) {
        Player player = minecraft.player;
        if (player == null || !HbmClientConfig.customCrosshairsEnabled()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof HoldableWeapon holdable && !(stack.getItem() instanceof SednaGunItem)) {
            event.setCanceled(true);
            LegacyScreenQuadRenderer.renderCrosshair(OVERLAY_MISC_TEXTURE, event.getGuiGraphics(),
                    event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight(), holdable.getCrosshair());
            return;
        }
        if (!(stack.getItem() instanceof SednaGunItem gun)) {
            return;
        }
        event.setCanceled(true);
        if (gun instanceof StingerGunItem stinger) {
            if (!LegacySednaAimProgress.fullyAimed()) {
                return;
            }
            int screenWidth = event.getWindow().getGuiScaledWidth();
            int screenHeight = event.getWindow().getGuiScaledHeight();
            LegacyScreenQuadRenderer.renderCrosshair(OVERLAY_MISC_TEXTURE, event.getGuiGraphics(),
                    screenWidth, screenHeight, stinger.currentCrosshair(stack));
            LegacyScreenQuadRenderer.renderStingerLockon(OVERLAY_MISC_TEXTURE, event.getGuiGraphics(),
                    screenWidth, screenHeight, LegacyStingerLockonProgress.current());
            return;
        }
        if (gun.shouldHideCrosshair(stack) && LegacySednaAimProgress.fullyAimed()) {
            return;
        }
        LegacyScreenQuadRenderer.renderCrosshair(OVERLAY_MISC_TEXTURE, event.getGuiGraphics(),
                event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight(),
                gun.currentCrosshair(stack));
    }

    @SubscribeEvent
    public static void onGuiPost(RenderGuiEvent.Post event) {
        popNukeHudShake(event.getGuiGraphics());
        // Render these after the complete HUD pass. Forge does not emit an
        // overlay Post event when a Pre event was cancelled, which is expected
        // for custom weapon crosshairs. Keeping the shared look/item HUDs on
        // the whole-HUD Post event makes their visibility independent of that
        // replacement path.
        LegacyLookOverlayRenderer.render(event);
        if (ClientHbmPlayerProperties.shouldRenderHud()) {
            LegacyItemHudRenderer.renderCrosshair(event);
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (HbmIrisRenderBatch.isActiveShadowPass() && !HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
            HbmIrisRenderBatch.closePersistentIfActive();
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }

        boolean endBackendFrame = event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL;

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY
                && !HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
            LegacySkyboxRenderer.renderDigammaStar(minecraft, event);
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            PlumeLibrary.beginFrame();
            HbmRenderFrameLight.beginFrame();
            HbmRenderFrameFlags.beginEntityFrame(minecraft, event);
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            PlumeLibrary.finishSubmission(event);
            HbmRenderFrameFlags.endEntityFrame(event.getProjectionMatrix());
            HbmRenderFrameFlags.beginFrame(minecraft, event);
            HbmRenderFrameCulling.beginFrame(minecraft, event);
            LegacyLightSampleCache.beginFrame();
            LegacyRenderLighting.beginFrame();
            LegacyMachineEffectPresenter.beginFrame();
            RebarFillRenderBudget.beginFrame();
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            LegacyMachineEffectPresenter.presentAfterBlockEntities(event.getProjectionMatrix());
            LegacyMachineRenderBounds.endBlockEntityPass();
            LegacyLightSampleCache.endBlockEntityPass();
            LegacyRenderLighting.endBlockEntityPass();
            PlumeLibrary.beforeTranslucent();
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            PlumeLibrary.afterTranslucent();
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            // Some replacement chunk renderers skip the per-layer event for an empty pass.
            PlumeLibrary.afterTranslucent();
            LegacyMachineEffectPresenter.captureLateWorldDepth();
            PlumeLibrary.afterParticles();
            if (!HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
                DrillGunHighlightRenderer.renderWorld(event);
            }
        }

        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            PlumeLibrary.afterWeather();
            ConveyorRoutePreview.render(event);
            HbmRenderEffects.render(event);
            HbmOverheadMarkers.render(event);
            HbmThermalVisionRenderer.render(event);
            ModularJetpackRenderer.renderReticle(minecraft.player, OVERLAY_MISC_TEXTURE, event.getPartialTick());
            return;
        }

        if (endBackendFrame) {
            PlumeLibrary.afterLevel();
            Runnable particles = () -> {
                LegacyMachineEffectPresenter.present(PresentStage.AFTER_LEVEL);
                HbmDeferredParticleRenderer.renderAfterLevel(event.getCamera(), event.getPartialTick(),
                        minecraft.renderBuffers().bufferSource());
            };
            if (HbmDeferredParticleRenderer.requiresTerrainDepth()) {
                LegacyMachineEffectPresenter.presentLateWorldEffects(particles);
            } else {
                particles.run();
            }
            PoseStack torexPoseStack = resetTorexCloudletPose();
            LegacyPoseRotations.rotateXDegrees(torexPoseStack, event.getCamera().getXRot());
            LegacyPoseRotations.rotateYDegrees(torexPoseStack, event.getCamera().getYRot() + 180.0F);
            NukeTorexRenderer.renderCloudletsAfterLevel(minecraft.level, event.getCamera(), event.getPartialTick(),
                    torexPoseStack, minecraft.renderBuffers().bufferSource());
        }

        if (HbmBlackHoleEffects.isRenderStage(event.getStage())) {
            updateBlackHoleShaders(event.getPartialTick());
            HbmBlackHoleEffects.render(event);
        }

        if (endBackendFrame) {
            LegacyWavefrontModel.endRenderBackendFrame();
            LegacyRenderLighting.clearCurrentProbe();
            HbmRenderFrameCulling.endFrame();
            HbmRenderFrameFlags.endFrame();
        }
    }

    private static PoseStack resetTorexCloudletPose() {
        PoseStack poseStack = torexCloudletPose;
        if (!poseStack.clear()) {
            poseStack = new PoseStack();
            torexCloudletPose = poseStack;
        } else {
            poseStack.setIdentity();
        }
        return poseStack;
    }

    @SubscribeEvent
    public static void onRenderBlockHighlight(RenderHighlightEvent.Block event) {
        if (LegacyMultiblockPlacementPreview.render(event)) {
            return;
        }
        if (DrillGunHighlightRenderer.render(event)) {
            return;
        }
        LegacyMultiblockHighlightRenderer.render(event);
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            com.hbm.ntm.client.anim.LegacyHbmAnimations.beginRenderFrame();
            LegacySednaVisualRecoil.render(Minecraft.getInstance(), event.renderTickTime);
        } else {
            com.hbm.ntm.client.anim.LegacyHbmAnimations.endRenderFrame();
        }
    }

    @SubscribeEvent
    public static void onClientPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !event.player.level().isClientSide) return;
        Player player = event.player;
        if (PU_238.equals(player.getUUID()) && !player.isInvisible() && !player.isShiftKeyDown()) {
            Vec3 offset = new Vec3(3.0D * PU_AURA_RANDOM.nextDouble(), 0.0D, 0.0D)
                    .zRot((float) (PU_AURA_RANDOM.nextDouble() * Math.PI))
                    .yRot((float) (PU_AURA_RANDOM.nextDouble() * Math.PI * 2.0D));
            double baseY = player.isLocalPlayer() ? player.getEyeY() : player.getY();
            player.level().addParticle(ModParticleTypes.TOWN_AURA.get(),
                    player.getX() + offset.x, baseY + 1.0D + offset.y, player.getZ() + offset.z,
                    0.0D, 0.0D, 0.0D);
        }
        if (player.getAbilities().flying) return;
        var pos = net.minecraft.core.BlockPos.containing(player.getX(), player.getY() - 0.01D, player.getZ());
        var state = player.level().getBlockState(pos);
        if (state.getBlock() instanceof com.hbm.ntm.block.LegacySpeedyBlock
                || state.getBlock() instanceof com.hbm.ntm.block.LegacySpeedyStairsBlock
                || state.getBlock() instanceof com.hbm.ntm.block.LegacyMultiSlabBlock slab
                        && slab.materialState(state).getBlock() instanceof com.hbm.ntm.block.LegacySpeedyBlock) {
            com.hbm.ntm.block.LegacySpeedyBlock.onPlayerStep(player);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        // Legacy ModEventHandlerRenderer advances this interpolation on WorldTick START.
        // Keep that phase separate from the other client maintenance work below, which is END-only.
        if (event.phase == TickEvent.Phase.START) {
            RadiationHud.tick(Minecraft.getInstance());
            com.hbm.ntm.client.render.HbmChunkVertexCompatibility.ensureFullPrecision();
            LegacySednaVisualRecoil.beginTick(Minecraft.getInstance());
            LegacySednaAimProgress.tick(Minecraft.getInstance());
            LegacyStingerLockonProgress.tick(Minecraft.getInstance());
            LegacyAshExposureOverlay.tick(Minecraft.getInstance());
            updateSootFog();
            return;
        }
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        LegacySednaFirstPersonMotion.tick(Minecraft.getInstance());
        LegacyEquippedItemState.tick(Minecraft.getInstance());
        RemoteDesktopMouseCapture.tick(Minecraft.getInstance());
        WindowsImeCharInputBridge.tick(Minecraft.getInstance());
        ClientHbmPlayerProperties.registerListener();
        LegacyHbmAnimations.tick();
        LegacySednaVisualRecoil.tick(Minecraft.getInstance());
        HbmClientKeybinds.tick();
        ClientMuzzleFlashEffects.tick();
        ClientSednaGunEffects.tick(Minecraft.getInstance());
        HbmRenderEffects.tick();
        HbmOverheadMarkers.tick();
        ConveyorRoutePreview.tick();
        HbmBlackHoleEffects.tick();
        ClientInformMessages.tick();
        HbmShaderCompatibilityDetector.processPendingChunkInvalidation();
        HbmClientGeometryInvalidation.processPendingInvalidations();
        showEmptyGasMaskFilterWarning();
        pruneNetworkTransfers();
        pruneVanishedEntities();

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ConveyorRoutePreview.clear();
            HbmDeferredParticleRenderer.clear();
            HbmClientGeometryInvalidation.clearPending();
            HbmRenderFrameCulling.clear();
            LegacyLightSampleCache.clear();
            LegacyMachineEffectPresenter.clear();
            if (hadLevel) {
                clearNetworkState();
                hadLevel = false;
            }
            return;
        }
        // Forge stores local/global BER membership when compiling each section.
        boolean deep = HbmClientConfig.renderReeds();
        // RBMK caps and pipe pads are baked into section meshes. Rebuild only
        // when the synchronized column height actually changes.
        int rbmkHeight = com.hbm.ntm.neutron.RBMKDialRuntime.clientColumnHeightAbove();
        if (hadLevel && (renderDeepReeds != deep || renderedRbmkHeight != rbmkHeight)) {
            minecraft.levelRenderer.allChanged();
        }
        renderDeepReeds = deep;
        renderedRbmkHeight = rbmkHeight;
        hadLevel = true;
        ClientHbmPlayerProperties.mirrorToPlayer(minecraft.player);
        HbmPlayerProperties.tickClientRuntime(minecraft.player);
        ClientBlockLightOverrides.tick(minecraft.level);
        ClientBlockLightOverrides.tickNo9(minecraft.level, minecraft.player);
        tickClientFsbArmor(minecraft.player);
        tickClientArmorMods(minecraft);
        spawnCraterTownAura(minecraft);
    }

    @SubscribeEvent
    public static void onClientChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) {
            HbmClientGeometryInvalidation.noteWorldGeometryChanged();
        }
    }

    @SubscribeEvent
    public static void onClientChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            HbmClientGeometryInvalidation.noteWorldGeometryChanged();
        }
    }

    @SubscribeEvent
    public static void onClientLevelLoad(LevelEvent.Load event) {
        if (event.getLevel().isClientSide()) {
            HbmClientGeometryInvalidation.noteWorldGeometryChanged();
        }
    }

    @SubscribeEvent
    public static void onClientLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clearNetworkState();
            // Entity ids are scoped to this client level. Stop and discard every
            // Sedna loop before another level can reuse one of those ids.
            SednaGunItem.clearClientRuntimeState();
            ConveyorRoutePreview.clear();
            ClientBlockLightOverrides.clear();
            HbmClientGeometryInvalidation.clearPending();
            HbmClientGeometryInvalidation.noteWorldGeometryChanged();
        }
    }

    // JEI rebuilds the creative lists during this same event at NORMAL priority.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRecipesUpdated(RecipesUpdatedEvent event) {
        ModCreativeTabs.updateBlueprintPools(LegacyBlueprintPools.creativePools(event.getRecipeManager()));
    }

    @SubscribeEvent
    public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ModCreativeTabs.updateBlueprintPools(List.of());
        // A disconnect can happen before the no-level client tick fallback.
        clearNetworkState(true);
        SednaGunItem.clearClientRuntimeState();
    }

    private static void tickClientArmorMods(Minecraft minecraft) {
        Player player = minecraft.player;
        if (player == null) {
            return;
        }
        tickClientArmorMods(player);
        tickClientDirectWearablePlateMod(player);
        // Old ModEventHandler#onLivingUpdate dispatched ItemArmorMod#modUpdate for
        // every client-side EntityLivingBase, not just the local player. This keeps
        // remote WD40 hurt particles and installed-jetpack prediction on that same
        // one existing client module hook.
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living != player) {
                tickClientArmorMods(living);
                if (living instanceof Player remote && remote.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ModularJetpackItem) {
                    ModularJetpackItem.tickClient(remote, remote.getItemBySlot(EquipmentSlot.CHEST));
                }
            }
        }
    }

    private static void tickClientArmorMods(LivingEntity entity) {
        // Equipment-change events are server-side. Drop the old client pose after unequipping.
        if (entity instanceof Player player) HbmPlayerProperties.clearUnequippedJetpack(player);
        for (ItemStack armor : entity.getArmorSlots()) {
            if (!ArmorModHandler.hasMods(armor)) {
                continue;
            }
            for (ItemStack mod : ArmorModHandler.pryMods(armor)) {
                if (mod.getItem() instanceof ArmorModItem armorMod) {
                    armorMod.onClientArmorModTick(entity, armor, mod);
                }
            }
        }
    }

    /**
     * {@code JetpackBase} and {@code WingsMurk} were also valid direct chest-slot items in 1.7.10.
     * Their movement code ran client-side, while their particles remained server-originated.
     */
    private static void tickClientDirectWearablePlateMod(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof ModularJetpackItem) {
            ModularJetpackItem.tickClient(player, chest);
        } else if (chest.getItem() instanceof ArmorModItems.Jetpack jetpack) {
            jetpack.tickClientJetpack(player, chest);
        } else if (chest.getItem() instanceof ArmorModItems.Wings wings) {
            wings.tickWings(player);
        }
    }

    private static void showEmptyGasMaskFilterWarning() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && ArmorUtil.isWearingEmptyMask(minecraft.player)) {
            ClientInformMessages.show(Component.translatable("info.gasmask.no_filter").withStyle(ChatFormatting.RED),
                    NOTICE_EMPTY_GAS_MASK_FILTER, NOTICE_EMPTY_GAS_MASK_FILTER_MILLIS);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        float soot = visibleSoot();
        if (!(soot > 0.0F)) {
            return;
        }

        float farPlaneDistance = Minecraft.getInstance().options.renderDistance().get() * 16.0F;
        float fogDistance = farPlaneDistance
                / (1.0F + soot * 5.0F / RadiationConfig.pollutionSootFogDivisor());
        event.setNearPlaneDistance(0.0F);
        event.setFarPlaneDistance(fogDistance);
        event.setCanceled(true);
    }

    private static void tickClientFsbArmor(Player player) {
        if (player == null) {
            return;
        }
        FsbArmorItem.tickLegacyContributorPoweredStep(player);
        ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chestplate.getItem() instanceof FsbArmorItem armor) {
            armor.tickClientEquippedArmor(chestplate, player);
        } else if (chestplate.getItem() instanceof com.hbm.ntm.item.EuphemiumArmorItem armor) {
            // ArmorEuphemium's descent cap ran on both sides, like the powered jetpack prediction.
            armor.tickEquippedArmor(chestplate, player.level(), player);
        }
    }

    /** Modern Forge equivalent of ModEventHandlerClient#setupFOV for legacy Sedna weapon renderers. */
    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        event.setFOV(LegacySednaAimProgress.applyLegacyViewFov(player.getMainHandItem(), event.getFOV(),
                (float) event.getPartialTick()));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float soot = visibleSoot();
        if (!(soot > 0.0F)) {
            return;
        }

        float interpolation = Math.min(soot / RadiationConfig.pollutionSootFogDivisor(), 1.0F);
        float sootColor = 0.15F;
        event.setRed(Mth.lerp(interpolation, event.getRed(), sootColor));
        event.setGreen(Mth.lerp(interpolation, event.getGreen(), sootColor));
        event.setBlue(Mth.lerp(interpolation, event.getBlue(), sootColor));
    }

    private static void spawnCraterTownAura(Minecraft minecraft) {
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        ResourceKey<Biome> biome = minecraft.level.getBiome(player.blockPosition()).unwrapKey().orElse(null);
        if (!CraterBiomeUtil.CRATER.equals(biome) && !CraterBiomeUtil.CRATER_INNER.equals(biome)) {
            return;
        }
        ParticleStatus particleStatus = minecraft.options.particles().get();
        if (particleStatus == ParticleStatus.MINIMAL) {
            return;
        }
        RandomSource random = player.getRandom();
        int count = particleStatus == ParticleStatus.ALL ? 3 : 1;
        for (int i = 0; i < count; i++) {
            ParticleUtil.spawnTownAura(minecraft.level,
                    player.getX() + random.nextGaussian() * 3.0D,
                    player.getY() + random.nextGaussian() * 2.0D,
                    player.getZ() + random.nextGaussian() * 3.0D);
        }
    }

    private static void pruneNetworkTransfers() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level.getGameTime() % 100L != 0L) {
            return;
        }
        ClientTileBinaryData.pruneExpired(minecraft.level.getGameTime());
    }

    private static void updateBlackHoleShaders(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof VortexEntity vortex) {
                float size = Math.max(0.05F, vortex.getSize());
                int lifetime = Math.max(1, (int) Math.ceil(size / Math.max(0.0001F, vortex.shrinkRate())) + 2);
                float intensity = Mth.clamp(size / 1.5F, 0.05F, 1.0F) * 1.35F;
                HbmBlackHoleEffects.updateTrackedBlackHole(vortex.getId(), renderX(vortex, partialTick),
                        renderY(vortex, partialTick), renderZ(vortex, partialTick),
                        HbmBlackHoleEffects.BlackHoleSpec.ofConfigured(size, lifetime,
                                0.0F, Math.max(1, lifetime - 20),
                                0.01F, (vortex.getId() % 90 - 45) * DEG_TO_RAD, intensity,
                                1.6F, 0.45F, 0.6F,
                                1.0F, 0.35F,
                                0.45F, 0.85F, 1.0F,
                                0.85F, 1.35F, 1.6F,
                                0.05F, 0.45F, 1.0F),
                        0);
            } else if (entity instanceof RagingVortexEntity ragingVortex) {
                float size = Math.max(0.05F, ragingVortex.getSize());
                HbmBlackHoleEffects.updateTrackedBlackHole(ragingVortex.getId(), renderX(ragingVortex, partialTick),
                        renderY(ragingVortex, partialTick), renderZ(ragingVortex, partialTick),
                        HbmBlackHoleEffects.BlackHoleSpec.ofConfigured(size, 20 * 60,
                                0.0F, 20 * 60 - 20,
                                0.01F, (ragingVortex.getId() % 90 - 45) * DEG_TO_RAD, 1.45F,
                                1.45F, 0.55F, 0.6F,
                                1.0F, 0.35F,
                                0.82F, 0.68F, 1.0F,
                                1.55F, 1.25F, 2.0F,
                                0.45F, 0.18F, 0.95F),
                        0);
            } else if (entity instanceof QuasarEntity quasar) {
                float size = Math.max(0.05F, quasar.getSize());
                HbmBlackHoleEffects.updateTrackedBlackHole(quasar.getId(), renderX(quasar, partialTick),
                        renderY(quasar, partialTick), renderZ(quasar, partialTick),
                        HbmBlackHoleEffects.BlackHoleSpec.ofConfigured(size, 20 * 60,
                                0.0F, 20 * 60 - 20,
                                0.01F, (quasar.getId() % 90 - 45) * DEG_TO_RAD, 1.35F,
                                1.35F, 0.7F, 0.6F,
                                1.0F, 0.35F,
                                1.0F, 0.08F, 0.05F,
                                1.8F, 0.1F, 0.05F,
                                0.45F, 0.0F, 0.0F),
                        0);
            } else if (entity instanceof BlackHoleEntity blackHole) {
                float size = Math.max(0.05F, blackHole.getSize());
                HbmBlackHoleEffects.updateTrackedBlackHole(blackHole.getId(), renderX(blackHole, partialTick),
                        renderY(blackHole, partialTick), renderZ(blackHole, partialTick),
                        HbmBlackHoleEffects.BlackHoleSpec.ofConfigured(size, 20 * 60,
                                0.0F, 20 * 60 - 20,
                                0.01F, (blackHole.getId() % 90 - 45) * DEG_TO_RAD, 1.2F,
                                1.35F, 0.7F, 0.6F,
                                1.0F, 0.35F,
                                1.0F, 0.99F, 0.9F,
                                2.0F, 1.95F, 1.68F,
                                1.0F, 0.88F, 0.46F),
                        0);
            }
        }
    }

    private static double renderX(Entity entity, float partialTick) {
        return Mth.lerp(partialTick, entity.xOld, entity.getX());
    }

    private static double renderY(Entity entity, float partialTick) {
        return Mth.lerp(partialTick, entity.yOld, entity.getY());
    }

    private static double renderZ(Entity entity, float partialTick) {
        return Mth.lerp(partialTick, entity.zOld, entity.getZ());
    }

    private static void clearNetworkState() {
        clearNetworkState(false);
    }

    private static void clearNetworkState(boolean disconnected) {
        HbmClientKeybinds.resetInput();
        HbmPlayerProperties.clearClientRuntime();
        ClientTileBinaryData.clearAll();
        ClientPermaSyncData.clearAll();
        ClientPollutionData.clearAll();
        ClientTomImpactData.clearAll();
        ClientHbmPlayerProperties.clearAll();
        ClientHbmLivingProperties.clearAll();
        RadiationHud.clearSamples();
        if (disconnected) {
            ClientPanelData.clearAll();
        } else {
            ClientPanelData.clearLevelData();
        }
        ClientInformMessages.clearAll();
        ClientMuzzleFlashEffects.clearAll();
        ClientSednaGunEffects.clearAll();
        LegacySednaVisualRecoil.clear();
        SednaGunItem.clearClientRuntimeState();
        PlumeLibrary.clear();
        HbmRenderEffects.clearAll();
        HbmOverheadMarkers.clearAll();
        HbmBlackHoleEffects.clearAll();
        LegacyWavefrontModel.clearRenderBackend(RenderBackendClearReason.CLIENT_DISCONNECT);
        LegacyRenderLighting.clearCurrentProbe();
        HbmRenderFrameFlags.endFrame();
        LegacyMovingEntitySound.clearAll();
        SoundLoopSiren.clearAll();
        NukeHudEffects.clearAll();
        TileSyncPacket.clearClientResyncRequests();
        ClientTileBinaryData.clearClientResyncRequests();
        EntitySyncPacket.clearClientResyncRequests();
        LegacyHbmAnimations.clearAll();
        VANISHED_ENTITIES.clear();
        renderSoot = 0.0F;
    }

    private static void updateSootFog() {
        if (!RadiationConfig.pollutionSootFogEnabled()) {
            return;
        }

        float target = ClientPollutionData.getSoot();
        float step = 0.05F;
        if (Math.abs(renderSoot - target) < step) {
            renderSoot = target;
        } else if (renderSoot < target) {
            renderSoot += step;
        } else if (renderSoot > target) {
            renderSoot -= step;
        }
    }

    private static float visibleSoot() {
        if (!RadiationConfig.pollutionSootFogEnabled()) {
            return 0.0F;
        }
        return Math.max(0.0F, renderSoot - RadiationConfig.pollutionSootFogThreshold());
    }

    private static void renderNukeFlash(RenderGuiOverlayEvent.Pre event) {
        GuiGraphics graphics = event.getGuiGraphics();
        boolean restoreShake = pushedNukeHudShake;
        if (restoreShake) {
            graphics.pose().popPose();
            pushedNukeHudShake = false;
        }
        NukeHudEffects.renderFlash(graphics, event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight());
        if (restoreShake) {
            graphics.pose().pushPose();
            pushedNukeHudShake = true;
            NukeHudEffects.translateShake(graphics);
        }
    }

    private static void popNukeHudShake(GuiGraphics graphics) {
        if (!pushedNukeHudShake) {
            return;
        }
        graphics.pose().popPose();
        pushedNukeHudShake = false;
    }

    public static void vanishEntity(int entityId) {
        vanishEntity(entityId, 2_000);
    }

    public static void vanishEntity(int entityId, int durationMillis) {
        if (entityId <= 0 || durationMillis <= 0) {
            return;
        }
        VANISHED_ENTITIES.put(entityId, System.currentTimeMillis() + durationMillis);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGliderPre(RenderPlayerEvent.Pre event) {
        ModularJetpackRenderer.beginGlide(event.getEntity(), event.getPoseStack(), event.getPartialTick());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGliderPost(RenderPlayerEvent.Post event) {
        ModularJetpackRenderer.endGlide(event.getPoseStack());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (isVanished(event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (event.getRenderer().getModel() instanceof HumanoidModel<?> humanoid) {
            // Forge 1.20.1 AddLayers only exposes the skin names, not the renderer map.
            // Install once before vanilla iterates layers, including armor stands and custom humanoids.
            com.hbm.ntm.client.renderer.LegacyArmorLayer.ensureInstalled(event.getRenderer());
            LEGACY_PART_VISIBILITY.put(event.getEntity().getId(),
                    LegacyObjArmorRenderer.hideLegacyPlayerParts(event.getEntity(), humanoid));
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        LegacyObjArmorRenderer.PartVisibilityState visibility = LEGACY_PART_VISIBILITY.remove(event.getEntity().getId());
        try {
            HbmVatsRenderer.render(event.getEntity(), event.getPoseStack(), event.getMultiBufferSource());
        } finally {
            LegacyObjArmorRenderer.restoreLegacyPlayerParts(visibility);
        }
    }

    public static void renderLegacyArmorLayer(LivingEntity entity, HumanoidModel<?> humanoid, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, float partialTick) {
        LegacyObjArmorRenderer.renderEquippedArmor(entity, humanoid, poseStack, buffer, packedLight);
        LegacyArmorCapeRenderer.renderEquippedCape(entity, poseStack, buffer, packedLight);
        LegacyHeadArmorRenderer.renderEquippedHeadArmor(entity, humanoid, poseStack, buffer, packedLight);
        if (entity instanceof Player player) {
            // All four accessories use the same exclusive plate slot. Decode its NBT only once per layer.
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            ItemStack back = chest.getItem() instanceof ArmorModItem ? chest
                    : ArmorModHandler.pryMod(chest, ArmorModHandler.plate_only);
            if (back.getItem() instanceof ModularJetpackItem) {
                ModularJetpackRenderer.renderEquipped(player, back, humanoid, poseStack, buffer, packedLight, partialTick);
            } else if (back.getItem() instanceof ArmorModItems.Jetpack jetpack) {
                LegacyJetpackRenderer.renderEquippedJetpack(jetpack, humanoid, poseStack, buffer, packedLight);
            } else if (back.getItem() instanceof ArmorModItems.BackTesla && back != chest) {
                renderBackTesla(humanoid, poseStack, buffer, packedLight);
            } else if (back.getItem() instanceof ArmorModItems.Wings wings) {
                renderWings(player, wings, humanoid, poseStack, buffer, packedLight);
            }
            LegacySpecialAccessoryRenderer.render(player, humanoid, poseStack, buffer, packedLight, partialTick);
        }
    }

    private static void renderBackTesla(HumanoidModel<?> humanoid, PoseStack poseStack,
                                        MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        humanoid.body.translateAndRotate(poseStack);
        poseStack.scale(LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE,
                LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE,
                LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE);
        ObjArmorModels.MOD_TESLA.renderAll(ObjArmorModels.MOD_TESLA_TEXTURE, poseStack, buffer,
                packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static void renderWings(Player player, ArmorModItems.Wings wings, HumanoidModel<?> humanoid,
                                    PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        humanoid.body.translateAndRotate(poseStack);
        poseStack.scale(LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE,
                LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE,
                LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE);
        renderWingModel(player, poseStack, buffer, packedLight, wings.isMurky() ? 0 : 1);
        poseStack.popPose();
    }

    private static void renderWingModel(Player player, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                        int legacyMode) {
        double rot = Math.sin(player.tickCount * 0.2D) * 20.0D;
        double rot2 = Math.sin(player.tickCount * 0.2D - Math.PI * 0.5D) * 50.0D + 30.0D;
        if (legacyMode != 1 && player.onGround()) {
            rot = 20.0D;
            rot2 = 160.0D;
        }
        if (legacyMode == 1) {
            if (player.onGround()) {
                rot = 30.0D;
                rot2 = -30.0D;
            } else if (player.getDeltaMovement().y < -0.1D) {
                rot = 0.0D;
                rot2 = 10.0D;
            } else {
                rot = 30.0D;
                rot2 = 20.0D;
            }
        }

        poseStack.translate(0.0D, -2.0D, 0.0D);
        renderLeftWing(player, poseStack, buffer, packedLight, rot, rot2);
        renderRightWing(player, poseStack, buffer, packedLight, rot, rot2);
    }

    private static void renderLeftWing(Player player, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                       double rot, double rot2) {
        poseStack.pushPose();
        LegacyPoseRotations.rotateYDegrees(poseStack, -10.0F);
        poseStack.translate(1.0D, 5.0D, 3.0D);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (rot * 0.5D));
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (rot + 5.0D));
        LegacyPoseRotations.rotateXDegrees(poseStack, 45.0F);
        poseStack.translate(-1.0D, -5.0D, -3.0D);
        poseStack.translate(1.0D, 5.0D, 3.0D);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) rot);
        poseStack.translate(-1.0D, -5.0D, -3.0D);
        ObjArmorModels.renderPartCull(ObjArmorModels.WINGS, "LeftBase", ObjArmorModels.WINGS_MURK_TEXTURE,
                poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.translate(16.0D, 5.0D, 2.0D);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) rot2);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (rot2 * 0.25D + 5.0D));
        poseStack.translate(-16.0D, -5.0D, -2.0D);
        ObjArmorModels.renderPartCull(ObjArmorModels.WINGS, "LeftTip", ObjArmorModels.WINGS_MURK_TEXTURE,
                poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static void renderRightWing(Player player, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                        double rot, double rot2) {
        poseStack.pushPose();
        LegacyPoseRotations.rotateYDegrees(poseStack, 10.0F);
        poseStack.translate(-1.0D, 5.0D, 3.0D);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (-rot * 0.5D));
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (-rot - 5.0D));
        LegacyPoseRotations.rotateXDegrees(poseStack, 45.0F);
        poseStack.translate(1.0D, -5.0D, -3.0D);
        poseStack.translate(-1.0D, 5.0D, 3.0D);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) -rot);
        poseStack.translate(1.0D, -5.0D, -3.0D);
        ObjArmorModels.renderPartCull(ObjArmorModels.WINGS, "RightBase", ObjArmorModels.WINGS_MURK_TEXTURE,
                poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.translate(-16.0D, 5.0D, 2.0D);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) -rot2);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (-rot2 * 0.25D - 5.0D));
        poseStack.translate(16.0D, -5.0D, -2.0D);
        ObjArmorModels.renderPartCull(ObjArmorModels.WINGS, "RightTip", ObjArmorModels.WINGS_MURK_TEXTURE,
                poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static boolean isVanished(LivingEntity entity) {
        Long until = VANISHED_ENTITIES.get(entity.getId());
        return until != null && until > System.currentTimeMillis();
    }

    private static void pruneVanishedEntities() {
        if (VANISHED_ENTITIES.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<Integer, Long>> iterator = VANISHED_ENTITIES.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue() <= now) {
                iterator.remove();
            }
        }
    }

    private ClientForgeEvents() {
    }
}
