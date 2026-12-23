package com.hbm.ntm.item;

import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.BulletAmmo;
import com.hbm.ntm.bullet.BulletCasingEjectUtil;
import com.hbm.ntm.bullet.BulletConfigSyncRegistry;
import com.hbm.ntm.bullet.BulletKinematicsUtil;
import com.hbm.ntm.bullet.BulletLaunchUtil;
import com.hbm.ntm.bullet.LegacySednaBulletConfigs;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.bullet.LegacySednaGunConfigs;
import com.hbm.ntm.bullet.SednaBulletConfig;
import com.hbm.ntm.bullet.SednaDamageScaling;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.bullet.SednaMagazineConfig;
import com.hbm.ntm.bullet.SednaReceiverConfig;
import com.hbm.ntm.bullet.SednaWeaponModEvaluator;
import com.hbm.ntm.config.WeaponConfig;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.network.HbmKeybindReceiver;
import com.hbm.ntm.network.HbmLegacyItemAnimationReceiver;
import com.hbm.ntm.network.HbmServerKeybinds;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.LegacyHbmStatistics;
import com.hbm.ntm.sound.AudioWrapper;
import com.hbm.ntm.sound.LegacySoundIds;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.HbmItemStackUtil;
import com.hbm.ntm.util.RayTraceUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.function.Consumer;

public class SednaGunItem extends Item implements HbmKeybindReceiver, HbmLegacyItemAnimationReceiver {
    private static final String KEY_AIMING = "aiming";
    private static final String M2_SIGHT = "m2Sight";
    private static final String M2_LOWERING = "m2SightLowering";
    private static final String M2_INSPECT_STOP = "m2InspectStop";
    private static final String KEY_PRIMARY = "mouse1_";
    private static final String KEY_SECONDARY = "mouse2_";
    private static final String KEY_TERTIARY = "mouse3_";
    private static final String KEY_RELOAD = "reload_";
    private static final String KEY_WEAR = "wear_";
    private static final String KEY_MODE = "mode_";
    private static final String KEY_TIMER = "timer_";
    private static final String KEY_STATE = "state_";
    private static final String KEY_LAST_ANIM = "lastanim_";
    private static final String KEY_ANIM_TIMER = "animtimer_";
    private static final String KEY_ANIM_SEQUENCE = "animseq_";
    private static final String KEY_CANCEL_RELOAD = "cancel";
    private static final String KEY_EQUIPPED = "eqipped";
    protected static final int LEGACY_ANIM_RELOAD = 0;
    protected static final int LEGACY_ANIM_RELOAD_CYCLE = 1;
    protected static final int LEGACY_ANIM_RELOAD_END = 2;
    protected static final int LEGACY_ANIM_CYCLE = 3;
    protected static final int LEGACY_ANIM_CYCLE_DRY = 5;
    protected static final int LEGACY_ANIM_ALT_CYCLE = 6;
    protected static final int LEGACY_ANIM_SPINUP = 7;
    protected static final int LEGACY_ANIM_EQUIP = 9;
    protected static final int LEGACY_ANIM_INSPECT = 10;
    protected static final int LEGACY_ANIM_JAMMED = 11;
    private static final double BAYONET_REACH = 3.0D;
    private static final float BAYONET_DAMAGE = 15.0F;
    private static final int BAYONET_DAMAGE_TIMER = 15;
    private static final ThreadLocal<DecimalFormat> LEGACY_DAMAGE_FORMAT = ThreadLocal.withInitial(
            () -> new DecimalFormat("#.##", new DecimalFormatSymbols(Locale.US)));
    /**
     * Client-local counterparts of the looped branches in
     * {@code Orchestras.ORCHESTRA_FLAMER}, {@code ORCHESTRA_CHEMTHROWER}, and
     * {@code ORCHESTRA_STINGER}. The old map was keyed by firing entity, so
     * preserve that ownership instead of tying a looping sound to an item
     * stack instance that may move between inventory slots.
     */
    private static final Map<Integer, AudioWrapper> LEGACY_CONTINUOUS_FIRE_SOUNDS = new HashMap<>();
    private static final Map<UUID, Map<Integer, ClientAnimationSyncState>> LEGACY_CLIENT_ANIMATION_SYNC = new HashMap<>();

    private final SednaGunConfig gunConfig;

    public SednaGunItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties.stacksTo(1));
        this.gunConfig = gunConfig;
    }

    public SednaGunConfig config() {
        return gunConfig;
    }

    /**
     * The animation de-duplication map belongs to a logged-in server player,
     * not to that player's UUID across later sessions.
     */
    public static void clearServerRuntimeState(UUID playerId) {
        if (playerId != null) {
            LEGACY_CLIENT_ANIMATION_SYNC.remove(playerId);
        }
    }

    /** Clears all server-side animation de-duplication state at server stop. */
    public static void clearAllServerRuntimeState() {
        LEGACY_CLIENT_ANIMATION_SYNC.clear();
    }

    /**
     * Stops client-local loop handles before discarding their entity-id keys.
     * AudioWrapper is a common-side facade, so this remains safe to invoke
     * from the client disconnect path without loading client classes on a
     * dedicated server.
     */
    public static void clearClientRuntimeState() {
        for (AudioWrapper sound : LEGACY_CONTINUOUS_FIRE_SOUNDS.values()) {
            if (sound != null && sound.isPlaying()) {
                sound.stopSound();
            }
        }
        LEGACY_CONTINUOUS_FIRE_SOUNDS.clear();
        TauCannonItem.clearClientRuntimeState();
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.hbm.ntm.client.DrillGunItemClient.clearRuntimeState());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide) {
            if (entity instanceof Player player && player.isLocalPlayer()) {
                tickLegacyContinuousFireSound(stack, level, entity, selected);
            }
            return;
        }
        if (!selected || !(entity instanceof ServerPlayer player)) {
            if (!level.isClientSide && entity instanceof ServerPlayer) {
                resetUnequippedState(stack);
            }
            return;
        }
        Optional<GunParts> parts = primaryParts(stack);
        if (parts.isEmpty()) {
            return;
        }
        handleEquipped(stack);
        if (!WeaponConfig.gunsEnabled()) {
            for (GunParts gun : allModeParts(stack)) {
                clearGunKeyStates(player, stack, gun.mode().configIndex());
            }
            return;
        }
        // The sight is independent of the firing clock and of double-speed armor reloads.
        if (gunConfig == LegacySednaGunConfigs.GUN_M2) tickM2Sight(player, stack);
        for (GunParts gun : allModeParts(stack)) {
            clearReleasedKeyStates(player, stack, gun.mode().configIndex());
            tickLegacyGunRuntime(player, stack, gun);
            if (TrenchmasterArmorItem.hasTrenchmasterFullSet(player)
                    && gunState(stack, gun.mode().configIndex()) == SednaGunConfig.GunState.RELOADING) {
                tickLegacyGunRuntime(player, stack, gun);
            }
        }
        syncLegacyClientAnimation(player, stack, slot);
    }

    @Override
    public void handleLegacyItemAnimation(ItemStack stack, int selectedSlot, short animationType, int receiverIndex,
            int itemIndex) {
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.hbm.ntm.client.SednaGunAnimationClient.handle(
                        stack, selectedSlot, animationType, receiverIndex, itemIndex));
    }

    private void syncLegacyClientAnimation(ServerPlayer player, ItemStack stack, int slot) {
        if (stack.getTag() == null) {
            return;
        }
        UUID playerId = player.getUUID();
        Map<Integer, ClientAnimationSyncState> byConfig = LEGACY_CLIENT_ANIMATION_SYNC.computeIfAbsent(playerId,
                ignored -> new HashMap<>());
        for (SednaGunConfig.GunModeConfig mode : gunConfig.configs()) {
            int configIndex = mode.configIndex();
            if (!stack.getTag().contains(KEY_LAST_ANIM + configIndex)) {
                continue;
            }
            int animation = legacyAnimation(stack, configIndex);
            int timer = legacyAnimationTimer(stack, configIndex);
            long sequence = stack.getTag().getLong(KEY_ANIM_SEQUENCE + configIndex);
            ClientAnimationSyncState previous = byConfig.get(configIndex);
            if (previous == null || previous.item() != this || previous.slot() != slot
                    || previous.animation() != animation || sequence != previous.sequence()
                    || timer < previous.timer()) {
                // HbmAnimationPacket(type, receiverIndex, gunIndex): configs are gun indices, not receivers.
                ModMessages.sendLegacyItemAnimation(player, animation, 0, configIndex);
            }
            byConfig.put(configIndex, new ClientAnimationSyncState(this, slot, animation, timer, sequence));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Player player = net.minecraftforge.fml.DistExecutor.unsafeRunForDist(
                () -> () -> com.hbm.ntm.client.renderer.SednaGunItemRendererBridge.tooltipPlayer(),
                () -> () -> null);
        appendLegacyWeaponInfo(stack, player, tooltip);
    }

    public SednaGunConfig gunConfig() {
        return gunConfig;
    }

    public com.hbm.ntm.api.item.Crosshair currentCrosshair(ItemStack stack) {
        return primaryParts(stack)
                .map(parts -> toApiCrosshair(parts.mode().crosshair()))
                .orElse(com.hbm.ntm.api.item.Crosshair.NONE);
    }

    public boolean shouldHideCrosshair(ItemStack stack) {
        return primaryParts(stack)
                .map(parts -> parts.mode().hideCrosshair() && isAiming(stack))
                .orElse(false);
    }

    public boolean legacyIsAiming(ItemStack stack) {
        return isAiming(stack);
    }

    public List<LegacyHudComponent> legacyHudComponents(ItemStack stack, Player player) {
        List<LegacyHudComponent> components = new ArrayList<>();
        for (SednaGunConfig.GunModeConfig mode : gunConfig.configs()) {
            if (mode.hudComponentNames().isEmpty()) {
                continue;
            }
            int bottomOffset = 0;
            for (String componentName : mode.hudComponentNames()) {
                if (isDurabilityHudComponent(componentName)) {
                    int durabilityLoss = legacyHudDurabilityLoss(stack, mode);
                    components.add(new LegacyHudComponent(componentName, mode.configIndex(), bottomOffset,
                            durabilityLoss, ItemStack.EMPTY, ""));
                } else if (isAmmoHudComponent(componentName)) {
                    int receiverIndex = LegacySednaGunConfigs.HUD_COMPONENT_AMMO_SECOND.equals(componentName) ? 1 : 0;
                    Optional<GunParts> parts = partsForReceiver(stack, mode.configIndex(), receiverIndex);
                    if (parts.isPresent()) {
                        SednaMagazineConfig magazine = parts.get().magazine();
                        components.add(new LegacyHudComponent(componentName, mode.configIndex(), bottomOffset, 0,
                                hudIconStack(stack, player, magazine), hudAmmoText(stack, player, magazine)));
                    }
                }
                bottomOffset += hudComponentHeight(componentName);
            }
        }
        return List.copyOf(components);
    }

    public int legacyHudDurabilityLoss(ItemStack stack, SednaGunConfig.GunModeConfig mode) {
        SednaGunConfig.GunModeConfig effectiveMode = stack.isEmpty() ? mode
                : SednaWeaponModEvaluator.effectiveMode(stack, gunConfig.legacyName(), mode);
        return effectiveMode.durability() <= 0.0F
                ? 50
                : (int) (50.0F * wear(stack, mode.configIndex()) / effectiveMode.durability());
    }

    public boolean fillLegacyHudAmmo(ItemStack stack, Player player, SednaGunConfig.GunModeConfig mode,
            int receiverIndex, LegacyHudAmmoScratch scratch) {
        if (scratch == null) {
            return false;
        }
        scratch.clear();
        SednaMagazineConfig magazine = legacyHudMagazine(stack, mode, receiverIndex);
        if (magazine == null) {
            return false;
        }
        BulletConfig bulletConfig = hudBulletConfigOrNull(stack, player, magazine);
        int amount = magazine.kind() == SednaMagazineConfig.Kind.BELT
                ? (bulletConfig == null ? 0 : beltAmmoCount(player, bulletConfig))
                : magazine.kind() == SednaMagazineConfig.Kind.INFINITE ? 9999 : magazineCount(stack, magazine);
        scratch.set(hudIconStack(stack, magazine, bulletConfig), hudAmmoText(magazine, amount));
        return true;
    }

    /** The source magazine amount used by model parts and animation snapshots. */
    public int legacyMagazineAmount(ItemStack stack, Player player, int configIndex, int receiverIndex) {
        SednaGunConfig.GunModeConfig mode = gunConfig.configs().stream()
                .filter(candidate -> candidate.configIndex() == configIndex).findFirst().orElse(null);
        if (mode == null) {
            return 0;
        }
        SednaMagazineConfig magazine = legacyHudMagazine(stack, mode, receiverIndex);
        if (magazine == null) {
            return 0;
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT) {
            if (player == null) {
                return 1;
            }
            BulletConfig selected = hudBulletConfigOrNull(stack, player, magazine);
            return selected == null ? 0 : beltAmmoCount(player, selected);
        }
        return magazine.kind() == SednaMagazineConfig.Kind.INFINITE ? 9999 : magazineCount(stack, magazine);
    }

    @Override
    public boolean canHandleKeybind(ServerPlayer player, ItemStack stack, HbmKeybind keybind) {
        return WeaponConfig.gunsEnabled()
                && (keybind == HbmKeybind.GUN_PRIMARY
                || keybind == HbmKeybind.GUN_SECONDARY
                || keybind == HbmKeybind.GUN_TERTIARY
                || keybind == HbmKeybind.RELOAD);
    }

    @Override
    public void handleKeybind(ServerPlayer player, ItemStack stack, HbmKeybind keybind, boolean pressed) {
        if (!WeaponConfig.gunsEnabled()) {
            return;
        }
        for (GunParts gun : allModeParts(stack)) {
            int configIndex = gun.mode().configIndex();
            switch (keybind) {
                case GUN_PRIMARY -> handlePrimaryKey(player, stack, gun, configIndex, pressed);
                case GUN_SECONDARY -> handleSecondaryKey(player, stack, gun, configIndex, pressed);
                case GUN_TERTIARY -> handleTertiaryKey(player, stack, gun, configIndex, pressed);
                case RELOAD -> handleReloadKey(player, stack, gun, configIndex, pressed);
                default -> {
                }
            }
        }
    }

    /**
     * Source: 1.7.10 {@code Orchestras.ORCHESTRA_FLAMER},
     * {@code ORCHESTRA_CHEMTHROWER}, and {@code ORCHESTRA_STINGER}. The fire
     * branches retain the old five-tick CYCLE keep-alive window; Stinger keeps
     * {@code GUN_LOCKON} alive only while its synchronized lock-on counter is
     * positive and the target is not yet locked.
     */
    private void tickLegacyContinuousFireSound(ItemStack stack, Level level, Entity entity, boolean selected) {
        // ItemGunBaseNT.onUpdate runs client orchestras only for the held stack.
        // A carried gun must not stop the selected gun's entity-owned loop handle.
        if (!selected) {
            return;
        }
        AudioWrapper running = LEGACY_CONTINUOUS_FIRE_SOUNDS.get(entity.getId());
        String orchestra = primaryParts(stack).map(parts -> parts.mode().orchestraName()).orElse("");
        boolean supportsContinuousFire = "Orchestras.ORCHESTRA_FLAMER".equals(orchestra)
                || "Orchestras.ORCHESTRA_CHEMTHROWER".equals(orchestra);
        boolean firing = selected && supportsContinuousFire
                && legacyAnimation(stack, 0) == LEGACY_ANIM_CYCLE
                && legacyAnimationTimer(stack, 0) < 5;
        boolean acquiringStingerLock = this instanceof StingerGunItem stinger
                && "Orchestras.ORCHESTRA_STINGER".equals(orchestra)
                && stinger.isLegacyStingerLockAcquiring(stack);
        if (!firing && !acquiringStingerLock) {
            if (running != null && running.isPlaying()) {
                running.stopSound();
            }
            LEGACY_CONTINUOUS_FIRE_SOUNDS.remove(entity.getId());
            return;
        }
        if (running == null || !running.isPlaying()) {
            String loopSound = acquiringStingerLock ? "GUN_LOCKON" : "GUN_FLAMER_LOOP";
            running = AudioWrapper.getLoopedSound(level, loopSound, entity.getX(), entity.getY(), entity.getZ(),
                    1.0F, 15.0F, 1.0F, 10);
            LEGACY_CONTINUOUS_FIRE_SOUNDS.put(entity.getId(), running);
            running.startSound();
            running.attachTo(entity);
        }
        if (running.isPlaying()) {
            running.keepAlive();
            running.attachTo(entity);
        }
    }

    /**
     * Legacy {@code EntityAIFireGun} support.  The old Sedna implementation
     * accepts an {@code EntityLiving} and a null inventory. Stored magazines
     * refill without inventory; belts and infinite magazines never consume.
     * Special configuration handlers still require their own source deciders.
     */
    public boolean supportsNpcGunRuntime(ItemStack stack) {
        List<GunParts> modes = allModeParts(stack);
        return !modes.isEmpty() && modes.size() == gunConfig.configs().size()
                && modes.stream().allMatch(gun -> {
                    String decider = gun.mode().deciderName();
                    boolean chemical = this instanceof ChemthrowerItem
                            && gun.magazine().kind() == SednaMagazineConfig.Kind.FLUID
                            && "ItemGunChemthrower.LAMBDA_CAN_FIRE".equals(gun.receiver().canFireHandlerName());
                    return ("GunStateDecider.LAMBDA_STANDARD_DECIDER".equals(decider)
                            || "XFactory9mm.LAMBDA_SECOND_UZI".equals(decider)
                            || "XFactory762mm.LAMBDA_SECOND_MINIGUN".equals(decider)
                            || "XFactory556mm.LAMBDA_STG77_DECIDER".equals(decider)
                            || "GunFactory.LAMBDA_DEBUG_DECIDER".equals(decider))
                            && (gun.mode().receivers().size() == 1
                            || (isDebugDecider(gun) && gun.mode().receivers().size() == 2
                            && partsForReceiver(stack, gun.mode().configIndex(), 1)
                                    .map(second -> second.magazine().kind() == SednaMagazineConfig.Kind.FULL_RELOAD)
                                    .orElse(false)))
                            && ("Lego.LAMBDA_STANDARD_RELOAD".equals(gun.mode().pressReloadHandlerName())
                            || (chemical && gun.mode().pressReloadHandlerName().isEmpty()))
                            && (gun.mode().pressPrimaryHandlerName().isEmpty()
                            || "Lego.LAMBDA_STANDARD_CLICK_PRIMARY".equals(gun.mode().pressPrimaryHandlerName()))
                            && (gun.mode().releasePrimaryHandlerName().isEmpty()
                            || "XFactoryAccelerator.LAMBDA_TAU_PRIMARY_RELEASE".equals(gun.mode().releasePrimaryHandlerName()))
                            && (gun.mode().pressTertiaryHandlerName().isEmpty()
                            || "Lego.LAMBDA_TOGGLE_AIM".equals(gun.mode().pressTertiaryHandlerName())
                            || "XFactoryFolly.LAMBDA_TOGGLE_AIM".equals(gun.mode().pressTertiaryHandlerName()))
                            && (gun.magazine().kind() == SednaMagazineConfig.Kind.FULL_RELOAD
                            || gun.magazine().kind() == SednaMagazineConfig.Kind.SINGLE_RELOAD
                            || gun.magazine().kind() == SednaMagazineConfig.Kind.BELT
                            || gun.magazine().kind() == SednaMagazineConfig.Kind.INFINITE || chemical);
                });
    }

    public boolean npcHasLoadedRound(ItemStack stack) {
        return primaryParts(stack).flatMap(gun -> npcLoadedRound(stack, gun.magazine())).isPresent();
    }

    public boolean npcIsIdle(ItemStack stack) {
        return primaryParts(stack).map(gun -> gunState(stack, gun.mode().configIndex())
                == SednaGunConfig.GunState.IDLE).orElse(false);
    }

    public float npcHipfireSpread(ItemStack stack) {
        return primaryParts(stack).map(gun -> gun.receiver().spreadHipfire()).orElse(0.0F);
    }

    public boolean npcPrimaryHeld(ItemStack stack) {
        return primaryParts(stack).map(gun -> stack.hasTag()
                && stack.getTag().getBoolean(KEY_PRIMARY + gun.mode().configIndex())).orElse(false);
    }

    public void npcHandlePrimary(LivingEntity shooter, LivingEntity target, ItemStack stack, boolean pressed) {
        npcHandleKeybind(shooter, target, stack, HbmKeybind.GUN_PRIMARY, pressed);
    }

    /** EntityAIFireGun updates all four inputs, in this order, for every bind. */
    public void npcHandleInput(LivingEntity shooter, LivingEntity target, ItemStack stack, @Nullable HbmKeybind bind) {
        npcHandleKeybind(shooter, target, stack, HbmKeybind.GUN_PRIMARY, bind == HbmKeybind.GUN_PRIMARY);
        npcHandleKeybind(shooter, target, stack, HbmKeybind.GUN_SECONDARY, bind == HbmKeybind.GUN_SECONDARY);
        npcHandleKeybind(shooter, target, stack, HbmKeybind.GUN_TERTIARY, bind == HbmKeybind.GUN_TERTIARY);
        npcHandleKeybind(shooter, target, stack, HbmKeybind.RELOAD, bind == HbmKeybind.RELOAD);
    }

    public void npcHandleKeybind(LivingEntity shooter, LivingEntity target, ItemStack stack,
            HbmKeybind keybind, boolean pressed) {
        if (!WeaponConfig.gunsEnabled() || shooter == null || shooter.level().isClientSide
                || stack.isEmpty() || !supportsNpcGunRuntime(stack)) {
            return;
        }
        String key = switch (keybind) {
            case GUN_PRIMARY -> KEY_PRIMARY;
            case GUN_SECONDARY -> KEY_SECONDARY;
            case GUN_TERTIARY -> KEY_TERTIARY;
            case RELOAD -> KEY_RELOAD;
            default -> null;
        };
        if (key == null) {
            return;
        }
        for (GunParts gun : allModeParts(stack)) {
            int index = gun.mode().configIndex();
            if (keyState(stack, key, index) == pressed) {
                continue;
            }
            String handler = switch (keybind) {
                case GUN_PRIMARY -> pressed ? gun.mode().pressPrimaryHandlerName() : gun.mode().releasePrimaryHandlerName();
                case GUN_SECONDARY -> pressed ? gun.mode().pressSecondaryHandlerName() : gun.mode().releaseSecondaryHandlerName();
                case GUN_TERTIARY -> pressed ? gun.mode().pressTertiaryHandlerName() : gun.mode().releaseTertiaryHandlerName();
                case RELOAD -> pressed ? gun.mode().pressReloadHandlerName() : gun.mode().releaseReloadHandlerName();
                default -> "";
            };
            switch (handler) {
                case "Lego.LAMBDA_STANDARD_CLICK_PRIMARY" -> npcClickReceiver(shooter, stack, gun);
                case "XFactory12ga.LAMBDA_SPAS_SECONDARY" -> npcClickSpecialSecondary(shooter, stack, gun, true);
                case "XFactory10ga.LAMBDA_DOUBLE_SECONDARY" -> npcClickSpecialSecondary(shooter, stack, gun, false);
                case "lambda:Lego.clickReceiver(receiver=1)" -> partsForReceiver(stack, index, 1)
                        .ifPresent(second -> npcClickReceiver(shooter, stack, second));
                case "Lego.LAMBDA_STANDARD_CLICK_SECONDARY" -> clickModeToggle(shooter, stack, index);
                case "XFactory44.SMACK_A_FUCKER" -> beginMeleeInspect(stack, gun);
                case "Lego.LAMBDA_STANDARD_RELOAD" -> npcBeginReload(stack, gun);
                case "Lego.LAMBDA_TOGGLE_AIM" -> toggleSight(shooter, stack, index);
                case "XFactoryFolly.LAMBDA_TOGGLE_AIM" -> toggleFollyAim(stack, index);
                case "XFactoryRocket.LAMBDA_STINGER_SECONDARY_PRESS" -> stack.getOrCreateTag().putBoolean("lockingon", true);
                case "XFactoryRocket.LAMBDA_STINGER_SECONDARY_RELEASE" -> stack.getOrCreateTag().putBoolean("lockingon", false);
                case "XFactoryAccelerator.LAMBDA_TAU_PRIMARY_RELEASE",
                     "XFactoryAccelerator.LAMBDA_TAU_SECONDARY_PRESS",
                     "XFactoryAccelerator.LAMBDA_TAU_SECONDARY_RELEASE" -> {
                    // Each source callback returns immediately for a null player.
                }
                default -> {
                    if (pressed && keybind == HbmKeybind.GUN_SECONDARY && hasBayonetUpgrade(stack, gun)) {
                        beginMeleeInspect(stack, gun);
                    }
                }
            }
            // Source callbacks observe the previous input state.
            stack.getOrCreateTag().putBoolean(key + index, pressed);
        }
    }

    public void tickNpcGunRuntime(LivingEntity shooter, LivingEntity target, ItemStack stack, boolean primaryHeld) {
        tickNpcGunRuntime(shooter, target, stack);
    }

    public void tickNpcGunRuntime(LivingEntity shooter, LivingEntity target, ItemStack stack) {
        if (!WeaponConfig.gunsEnabled() || shooter == null || target == null || stack.isEmpty()
                || shooter.level().isClientSide) {
            return;
        }
        if (!supportsNpcGunRuntime(stack)) {
            return;
        }
        setEquipped(stack, true);
        if (gunConfig == LegacySednaGunConfigs.GUN_M2) tickM2Sight(shooter, stack);
        for (GunParts gun : allModeParts(stack)) {
            int configIndex = gun.mode().configIndex();
            playLegacyOrchestra(shooter, stack, gun);
            incrementLegacyAnimationTimer(stack, configIndex);
            int remaining = timer(stack, configIndex);
            if (remaining > 0) {
                setTimer(stack, configIndex, remaining - 1);
            }
            if (remaining > 1) {
                continue;
            }
            switch (gunState(stack, configIndex)) {
                case DRAWING, JAMMED -> {
                    setGunState(stack, configIndex, SednaGunConfig.GunState.IDLE);
                    setTimer(stack, configIndex, 0);
                }
                case RELOADING -> {
                    finishNpcReload(shooter, stack, gun);
                    if (isDebugDecider(gun)) {
                        partsForReceiver(stack, configIndex, 1)
                                .ifPresent(second -> finishNpcReload(shooter, stack, second));
                    }
                }
                case COOLDOWN -> {
                    String decider = gun.mode().deciderName();
                    boolean secondary = "XFactory9mm.LAMBDA_SECOND_UZI".equals(decider)
                            || "XFactory762mm.LAMBDA_SECOND_MINIGUN".equals(decider)
                            || "XFactory556mm.LAMBDA_STG77_DECIDER".equals(decider);
                    finishNpcCooldown(shooter, target, stack, gun,
                            keyState(stack, secondary ? KEY_SECONDARY : KEY_PRIMARY, configIndex)
                                    && ("XFactory556mm.LAMBDA_STG77_DECIDER".equals(decider)
                                    || gunMode(stack, configIndex) == 0));
                    if (isDebugDecider(gun)) {
                        partsForReceiver(stack, configIndex, 1).ifPresent(second ->
                                finishNpcCooldown(shooter, target, stack, second,
                                        keyState(stack, KEY_SECONDARY, configIndex) && gunMode(stack, configIndex) == 0));
                    }
                }
                case IDLE -> {
                }
            }
        }
    }

    public boolean npcPressPrimary(LivingEntity shooter, LivingEntity target, ItemStack stack) {
        if (!WeaponConfig.gunsEnabled() || shooter == null || target == null || shooter.level().isClientSide) {
            return false;
        }
        if (!supportsNpcGunRuntime(stack)) {
            return false;
        }
        boolean fired = false;
        for (GunParts gun : allModeParts(stack)) {
            if ("Lego.LAMBDA_STANDARD_CLICK_PRIMARY".equals(gun.mode().pressPrimaryHandlerName())) {
                fired |= npcClickReceiver(shooter, stack, gun);
            }
        }
        return fired;
    }

    private boolean npcClickReceiver(LivingEntity shooter, ItemStack stack, GunParts gun) {
        SednaGunConfig.GunState state = gunState(stack, gun.mode().configIndex());
        if (state == SednaGunConfig.GunState.RELOADING) {
            setReloadCancel(stack, true);
        }
        if (state != SednaGunConfig.GunState.IDLE) {
            return false;
        }
        if (fireNpc(shooter, stack, gun)) {
            return true;
        }
        if (gun.receiver().doesDryFire()) {
            playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE_DRY);
            setGunState(stack, gun.mode().configIndex(), gun.receiver().refireAfterDry()
                    ? SednaGunConfig.GunState.COOLDOWN : SednaGunConfig.GunState.DRAWING);
            setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterDryFire());
        }
        return false;
    }

    public boolean npcBeginReload(ItemStack stack) {
        if (!supportsNpcGunRuntime(stack)) {
            return false;
        }
        boolean reloading = false;
        for (GunParts gun : allModeParts(stack)) {
            if ("Lego.LAMBDA_STANDARD_RELOAD".equals(gun.mode().pressReloadHandlerName())) {
                reloading |= npcBeginReload(stack, gun);
            }
        }
        return reloading;
    }

    private void npcClickSpecialSecondary(LivingEntity shooter, ItemStack stack, GunParts gun, boolean spas) {
        int index = gun.mode().configIndex();
        SednaGunConfig.GunState state = gunState(stack, index);
        if (state == SednaGunConfig.GunState.IDLE) {
            int fired = fireNpcRounds(shooter, stack, gun,
                    spas ? 1 + gun.receiver().roundsPerCycle() : 1, !spas);
            if (fired > 0) {
                if (spas) {
                    playNpcFireSound(shooter, gun.receiver(), fired > 1 ? 0.9F : 1.0F);
                }
                setGunState(stack, index, SednaGunConfig.GunState.COOLDOWN);
                setTimer(stack, index, spas ? 20 : gun.receiver().delayAfterFire());
            } else if (gun.receiver().doesDryFire()) {
                playLegacyAnimation(stack, index, LEGACY_ANIM_CYCLE_DRY);
                setGunState(stack, index, !spas && gun.receiver().refireAfterDry()
                        ? SednaGunConfig.GunState.COOLDOWN : SednaGunConfig.GunState.DRAWING);
                setTimer(stack, index, gun.receiver().delayAfterDryFire());
            }
        }
        if (state == SednaGunConfig.GunState.RELOADING) {
            setReloadCancel(stack, true);
        }
    }

    private boolean npcBeginReload(ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        int loaded = npcMagazineAmount(stack, gun.magazine());
        if (gunState(stack, configIndex) != SednaGunConfig.GunState.IDLE) {
            return false;
        }
        setAiming(stack, false);
        if (!npcCanReload(stack, gun.magazine())) {
            playLegacyAnimation(stack, configIndex, LEGACY_ANIM_INSPECT);
            if (!gun.mode().inspectCancel()) {
                setGunState(stack, configIndex, SednaGunConfig.GunState.DRAWING);
                setTimer(stack, configIndex, gun.mode().inspectDuration());
            }
            return false;
        }
        setAmountBeforeReload(stack, gun.magazine(), loaded);
        playLegacyAnimation(stack, configIndex, LEGACY_ANIM_RELOAD);
        setGunState(stack, configIndex, SednaGunConfig.GunState.RELOADING);
        setTimer(stack, configIndex, reloadBeginTicks(gun, loaded));
        return true;
    }

    private static int reloadBeginTicks(GunParts gun, int loaded) {
        if ("Orchestras.ORCHESTRA_M2".equals(gun.mode().orchestraName())
                && LegacySednaGunConfigs.m2BeltClearOfBox(loaded)) {
            return LegacySednaGunConfigs.M2_EMPTY_RELOAD_TICKS;
        }
        return gun.receiver().reloadBeginDuration() + (loaded <= 0 ? gun.receiver().reloadCockOnEmptyPre() : 0);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        acceptClientExtensions("com.hbm.ntm.client.renderer.SednaGunItemRendererBridge", consumer);
    }

    private static void acceptClientExtensions(String className, Consumer<IClientItemExtensions> consumer) {
        try {
            Class<?> bridge = Class.forName(className);
            bridge.getMethod("accept", Consumer.class).invoke(null, consumer);
        } catch (ReflectiveOperationException exception) {
            Throwable cause = exception instanceof InvocationTargetException invocation && invocation.getCause() != null
                    ? invocation.getCause()
                    : exception;
            throw new IllegalStateException("Unable to initialize Sedna gun client renderer", cause);
        }
    }

    private static com.hbm.ntm.api.item.Crosshair toApiCrosshair(SednaGunConfig.Crosshair crosshair) {
        if (crosshair == null) {
            return com.hbm.ntm.api.item.Crosshair.NONE;
        }
        try {
            return com.hbm.ntm.api.item.Crosshair.valueOf(crosshair.name());
        } catch (IllegalArgumentException ignored) {
            return com.hbm.ntm.api.item.Crosshair.NONE;
        }
    }

    private void appendLegacyWeaponInfo(ItemStack stack, @Nullable Player player, List<Component> tooltip) {
        for (SednaGunConfig.GunModeConfig mode : gunConfig.configs()) {
            SednaGunConfig.GunModeConfig effectiveMode =
                    SednaWeaponModEvaluator.effectiveMode(stack, gunConfig.legacyName(), mode);
            for (SednaReceiverConfig receiver : mode.receivers()) {
                partsForReceiver(stack, mode.configIndex(), receiver.receiverIndex())
                        .ifPresent(parts -> appendLegacyReceiverInfo(stack, player, tooltip, parts));
            }
            if (effectiveMode.durability() > 0.0F) {
                int condition = Mth.clamp(
                        (int) ((effectiveMode.durability() - wear(stack, mode.configIndex()))
                                * 100.0F / effectiveMode.durability()),
                        0, 100);
                tooltip.add(Component.translatable("gui.weapon.condition")
                        .append(": " + condition + "%")
                        .withStyle(ChatFormatting.GRAY));
            }
            appendLegacyInstalledMods(stack, tooltip, mode.configIndex());
        }
        tooltip.add(Component.translatable(legacyQualityTranslationKey())
                .withStyle(legacyQualityStyle()));
    }

    private void appendLegacyReceiverInfo(ItemStack stack, @Nullable Player player, List<Component> tooltip, GunParts gun) {
        BulletConfig bullet = player == null ? tooltipBulletConfig(stack, gun.magazine()).orElse(null)
                : hudBulletConfigOrNull(stack, player, gun.magazine());
        if (gun.magazine().kind() != SednaMagazineConfig.Kind.INFINITE) {
            ItemStack icon = hudIconStack(stack, gun.magazine(), bullet);
            String amount = player == null ? hudAmmoText(gun.magazine(), magazineCount(stack, gun.magazine()))
                    : hudAmmoText(stack, player, gun.magazine());
            tooltip.add(Component.translatable("gui.weapon.ammo").append(": ")
                    .append(icon.isEmpty() ? Component.empty() : icon.getHoverName())
                    .append(" " + amount).withStyle(ChatFormatting.GRAY));
        }
        float baseDamage = gun.receiver().baseDamage();
        tooltip.add(Component.translatable("gui.weapon.baseDamage")
                .append(": " + formatLegacyDamage(baseDamage))
                .withStyle(ChatFormatting.GRAY));
        Optional.ofNullable(bullet).ifPresent(config -> {
            int projectiles = (int) (config.bulletsMax() * gun.receiver().splitProjectiles());
            float damage = SednaDamageScaling.projectileDamage(baseDamage, config.damageMin(), projectiles);
            tooltip.add(Component.translatable("gui.weapon.damageWithAmmo")
                    .append(": " + formatLegacyDamage(damage) + legacyProjectileTooltipSuffix(config, gun))
                    .withStyle(ChatFormatting.GRAY));
        });
    }

    private void appendLegacyInstalledMods(ItemStack stack, List<Component> tooltip, int configIndex) {
        for (int id : SednaWeaponModEvaluator.installedModIds(stack, configIndex)) {
            SednaWeaponModEvaluator.legacyDisplayTranslationKey(id)
                    .ifPresent(key -> tooltip.add(Component.translatable(key).withStyle(ChatFormatting.YELLOW)));
        }
    }

    private String legacyQualityTranslationKey() {
        return switch (gunConfig.quality()) {
            case A_SIDE -> "gui.weapon.quality.aside";
            case B_SIDE -> "gui.weapon.quality.bside";
            case LEGENDARY -> "gui.weapon.quality.legendary";
            case SPECIAL -> "gui.weapon.quality.special";
            case UTILITY -> "gui.weapon.quality.utility";
            case SECRET -> "gui.weapon.quality.secret";
            case DEBUG -> "gui.weapon.quality.debug";
        };
    }

    private ChatFormatting legacyQualityStyle() {
        return switch (gunConfig.quality()) {
            case A_SIDE -> ChatFormatting.YELLOW;
            case B_SIDE -> ChatFormatting.GOLD;
            case LEGENDARY -> ChatFormatting.RED;
            case SPECIAL -> ChatFormatting.AQUA;
            case UTILITY -> ChatFormatting.GREEN;
            case SECRET -> legacyBlink() ? ChatFormatting.DARK_RED : ChatFormatting.RED;
            case DEBUG -> legacyBlink() ? ChatFormatting.YELLOW : ChatFormatting.GOLD;
        };
    }

    private static boolean legacyBlink() {
        return System.currentTimeMillis() % 1000L < 500L;
    }

    private Optional<BulletConfig> tooltipBulletConfig(ItemStack stack, SednaMagazineConfig magazine) {
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (accepted.isEmpty()) {
            return Optional.empty();
        }
        CompoundTag tag = stack.getTag();
        String legacyName = tag == null ? "" : tag.getString(magazine.nbtTypeKey());
        Optional<BulletConfig> stored = LegacySednaRuntimeBulletConfigs.byName(legacyName);
        if (stored.isPresent() && accepted.contains(stored.get())) {
            return stored;
        }
        return Optional.of(accepted.get(0));
    }

    private String legacyProjectileTooltipSuffix(BulletConfig config, GunParts gun) {
        int min = (int) (config.bulletsMin() * gun.receiver().splitProjectiles());
        int max = (int) (config.bulletsMax() * gun.receiver().splitProjectiles());
        if (min <= 1) {
            return "";
        }
        return " x" + (min != max ? min + "-" + max : min);
    }

    private static String formatLegacyDamage(float damage) {
        return LEGACY_DAMAGE_FORMAT.get().format(damage);
    }

    private void handlePrimaryKey(ServerPlayer player, ItemStack stack, GunParts gun, int configIndex, boolean pressed) {
        if (!handleEdgeKey(stack, KEY_PRIMARY, configIndex, pressed) || !pressed) {
            return;
        }
        if ("Lego.LAMBDA_STANDARD_CLICK_PRIMARY".equals(gun.mode().pressPrimaryHandlerName())) {
            clickPrimary(player, stack, gun);
        }
    }

    private void handleSecondaryKey(ServerPlayer player, ItemStack stack, GunParts gun, int configIndex,
            boolean pressed) {
        if (!handleEdgeKey(stack, KEY_SECONDARY, configIndex, pressed) || !pressed) {
            return;
        }
        String handler = gun.mode().pressSecondaryHandlerName();
        if ("XFactory44.SMACK_A_FUCKER".equals(handler) || hasBayonetUpgrade(stack, gun)) {
            beginMeleeInspect(stack, gun);
        } else if ("lambda:Lego.clickReceiver(receiver=1)".equals(handler)) {
            partsForReceiver(stack, configIndex, 1).ifPresent(receiverGun -> clickReceiver(player, stack, receiverGun));
        } else if ("Lego.LAMBDA_STANDARD_CLICK_PRIMARY".equals(handler)) {
            clickReceiver(player, stack, gun);
        } else if ("Lego.LAMBDA_STANDARD_CLICK_SECONDARY".equals(handler)) {
            clickModeToggle(player, stack, configIndex);
        } else if ("XFactory10ga.LAMBDA_DOUBLE_SECONDARY".equals(handler)) {
            clickDoubleSecondary(player, stack, gun);
        } else if ("XFactory12ga.LAMBDA_SPAS_SECONDARY".equals(handler)) {
            clickSpasSecondary(player, stack, gun);
        }
    }

    private void handleTertiaryKey(ServerPlayer player, ItemStack stack, GunParts gun, int configIndex, boolean pressed) {
        if (!handleEdgeKey(stack, KEY_TERTIARY, configIndex, pressed) || !pressed) {
            return;
        }
        if ("Lego.LAMBDA_TOGGLE_AIM".equals(gun.mode().pressTertiaryHandlerName())) {
            toggleSight(player, stack, configIndex);
        } else if ("XFactoryFolly.LAMBDA_TOGGLE_AIM".equals(gun.mode().pressTertiaryHandlerName())) {
            toggleFollyAim(stack, configIndex);
        }
    }

    private void toggleSight(LivingEntity shooter, ItemStack stack, int configIndex) {
        boolean aiming = !isAiming(stack);
        if (gunConfig == LegacySednaGunConfigs.GUN_M2) {
            SednaGunConfig.GunState state = gunState(stack, configIndex);
            if (state == SednaGunConfig.GunState.RELOADING
                    || state == SednaGunConfig.GunState.DRAWING && legacyAnimation(stack, configIndex) == LEGACY_ANIM_EQUIP)
                return;
            if (legacyAnimation(stack, configIndex) == LEGACY_ANIM_INSPECT
                    && legacyAnimationTimer(stack, configIndex) < LegacySednaGunConfigs.M2_INSPECT_TICKS) {
                // End the remaining inspection foley, retaining its interruption pose for the return.
                CompoundTag tag = stack.getOrCreateTag();
                tag.putInt(M2_INSPECT_STOP, legacyAnimationTimer(stack, configIndex));
                tag.putInt(KEY_ANIM_TIMER + configIndex, LegacySednaGunConfigs.M2_INSPECT_TICKS);
            }
            playLegacyOrchestraSound(shooter.level(), shooter, "hbm:weapon.reload.m2_shift",
                    aiming ? .37F : .32F, aiming ? 1.08F : .94F);
        }
        setAiming(stack, aiming);
    }

    private void tickM2Sight(LivingEntity shooter, ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        float previous = tag.getFloat(M2_SIGHT);
        boolean aiming = isAiming(stack);
        if (aiming ? previous >= 1 : previous <= 0) return;
        float current = LegacySednaGunConfigs.m2AdvanceAim(previous, aiming);
        // Reversing before the stop retraces the current Blender track. The
        // latch must only sound when the sight actually crosses its detent.
        if (previous == 1) tag.putBoolean(M2_LOWERING, true);
        float raisedStop = 12.0F / LegacySednaGunConfigs.M2_AIM_IN_TICKS;
        float foldedStop = (LegacySednaGunConfigs.M2_AIM_OUT_TICKS - 10.0F) / LegacySednaGunConfigs.M2_AIM_OUT_TICKS;
        if (previous < raisedStop && current >= raisedStop) {
            playLegacyOrchestraSound(shooter.level(), shooter, "hbm:weapon.reload.m2_sight", .52F, 1);
        } else if (previous > foldedStop && current <= foldedStop) {
            playLegacyOrchestraSound(shooter.level(), shooter, "hbm:weapon.reload.m2_sight", .43F, .87F);
        }
        if (current == 0 || current == 1) tag.remove(M2_LOWERING);
        if (current == 0) tag.remove(M2_SIGHT);
        else tag.putFloat(M2_SIGHT, current);
    }

    private void toggleFollyAim(ItemStack stack, int configIndex) {
        if (gunState(stack, configIndex) == SednaGunConfig.GunState.IDLE) {
            boolean wasAiming = isAiming(stack);
            setAiming(stack, !wasAiming);
            if (!wasAiming) {
                playLegacyAnimation(stack, configIndex, LEGACY_ANIM_SPINUP);
            }
        }
    }

    private void handleReloadKey(ServerPlayer player, ItemStack stack, GunParts gun, int configIndex, boolean pressed) {
        if (!handleEdgeKey(stack, KEY_RELOAD, configIndex, pressed) || !pressed) {
            return;
        }
        if ("Lego.LAMBDA_STANDARD_RELOAD".equals(gun.mode().pressReloadHandlerName())) {
            beginReloadOrInspect(player, stack, gun);
        }
    }

    private void clearGunKeyStates(ServerPlayer player, ItemStack stack, int configIndex) {
        handleEdgeKey(stack, KEY_PRIMARY, configIndex, false);
        handleEdgeKey(stack, KEY_SECONDARY, configIndex, false);
        handleEdgeKey(stack, KEY_TERTIARY, configIndex, false);
        handleEdgeKey(stack, KEY_RELOAD, configIndex, false);
        setReloadCancel(stack, false);
        if (HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_PRIMARY)
                || HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_SECONDARY)
                || HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_TERTIARY)
                || HbmServerKeybinds.isPressed(player, HbmKeybind.RELOAD)) {
            setAiming(stack, false);
        }
    }

    protected void clickPrimary(ServerPlayer player, ItemStack stack, GunParts gun) {
        clickReceiver(player, stack, gun);
    }

    protected void clickReceiver(ServerPlayer player, ItemStack stack, GunParts gun) {
        SednaGunConfig.GunState state = gunState(stack, gun.mode().configIndex());
        if (state == SednaGunConfig.GunState.IDLE) {
            LoadedRound round = getLoadedRound(player, stack, gun.magazine()).orElse(null);
            if (round != null && canFireRound(player, stack, gun)) {
                fire(player.level(), player, stack, gun, round);
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.COOLDOWN);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterFire());
            } else if (gun.receiver().doesDryFire()) {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE_DRY);
                setGunState(stack, gun.mode().configIndex(), gun.receiver().refireAfterDry()
                        ? SednaGunConfig.GunState.COOLDOWN
                        : SednaGunConfig.GunState.DRAWING);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterDryFire());
            }
        }
        if (state == SednaGunConfig.GunState.RELOADING) {
            setReloadCancel(stack, true);
        }
    }

    private void clickDoubleSecondary(ServerPlayer player, ItemStack stack, GunParts gun) {
        SednaGunConfig.GunState state = gunState(stack, gun.mode().configIndex());
        if (state == SednaGunConfig.GunState.IDLE) {
            LoadedRound round = getLoadedRound(player, stack, gun.magazine()).orElse(null);
            if (round != null) {
                if (fireLimited(player.level(), player, stack, gun, round, 1, false) > 0) {
                    playFireSound(player.level(), player, gun.receiver());
                }
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.COOLDOWN);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterFire());
            } else if (gun.receiver().doesDryFire()) {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE_DRY);
                setGunState(stack, gun.mode().configIndex(), gun.receiver().refireAfterDry()
                        ? SednaGunConfig.GunState.COOLDOWN
                        : SednaGunConfig.GunState.DRAWING);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterDryFire());
            }
        }
        if (state == SednaGunConfig.GunState.RELOADING) {
            setReloadCancel(stack, true);
        }
    }

    private void clickSpasSecondary(ServerPlayer player, ItemStack stack, GunParts gun) {
        SednaGunConfig.GunState state = gunState(stack, gun.mode().configIndex());
        if (state == SednaGunConfig.GunState.IDLE) {
            LoadedRound round = getLoadedRound(player, stack, gun.magazine()).orElse(null);
            if (round != null) {
                int shotsFired = fireLimited(player.level(), player, stack, gun, round,
                        1 + gun.receiver().roundsPerCycle(), false);
                if (shotsFired > 0) {
                    playFireSound(player.level(), player, gun.receiver(), shotsFired > 1 ? 0.9F : 1.0F);
                }
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.COOLDOWN);
                setTimer(stack, gun.mode().configIndex(), 20);
            } else if (gun.receiver().doesDryFire()) {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE_DRY);
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.DRAWING);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterDryFire());
            }
        }
        if (state == SednaGunConfig.GunState.RELOADING) {
            setReloadCancel(stack, true);
        }
    }

    private void clickModeToggle(LivingEntity player, ItemStack stack, int configIndex) {
        if (gunState(stack, configIndex) != SednaGunConfig.GunState.IDLE) {
            return;
        }
        int mode = gunMode(stack, 0);
        setGunMode(stack, configIndex, 1 - mode);
        LegacySoundPlayer.playLegacyWeaponSwitchMode(player, mode);
    }

    private void beginReloadOrInspect(ServerPlayer player, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        if (gunState(stack, configIndex) != SednaGunConfig.GunState.IDLE) {
            return;
        }
        setAiming(stack, false);
        if (canReload(player, stack, gun.magazine())) {
            int loaded = magazineCount(stack, gun.magazine());
            setAmountBeforeReload(stack, gun.magazine(), loaded);
            playLegacyAnimation(stack, configIndex, LEGACY_ANIM_RELOAD);
            setGunState(stack, configIndex, SednaGunConfig.GunState.RELOADING);
            setTimer(stack, configIndex, reloadBeginTicks(gun, loaded));
            if (gun.mode().reloadRequiresTypeChange()) {
                findReloadAmmo(player, stack, gun.magazine()).ifPresent(ammo ->
                        stack.getOrCreateTag().putString(gun.magazine().nbtTypeKey(),
                                ammo.config().legacyName()));
            }
            return;
        }
        playLegacyAnimation(stack, configIndex, LEGACY_ANIM_INSPECT);
        if (!gun.mode().inspectCancel()) {
            setGunState(stack, configIndex, SednaGunConfig.GunState.DRAWING);
            setTimer(stack, configIndex, gun.mode().inspectDuration());
        }
    }

    /** Source SMACK_A_FUCKER only starts INSPECT; the effective orchestra owns any hit. */
    private void beginMeleeInspect(ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        if (gunState(stack, configIndex) != SednaGunConfig.GunState.IDLE
                && legacyAnimation(stack, configIndex) != LEGACY_ANIM_CYCLE) {
            return;
        }
        setAiming(stack, false);
        setGunState(stack, configIndex, SednaGunConfig.GunState.DRAWING);
        setTimer(stack, configIndex, gun.mode().inspectDuration());
        playLegacyAnimation(stack, configIndex, LEGACY_ANIM_INSPECT);
    }

    private void applyLegacyMeleeStrike(ServerPlayer player, float damage, String sound) {
        HitResult hit = RayTraceUtil.getMouseOver(player, BAYONET_REACH);
        if (hit instanceof EntityHitResult entityHit) {
            Entity target = entityHit.getEntity();
            if (target == player) {
                return;
            }
            target.hurt(player.damageSources().playerAttack(player), damage);
            Vec3 motion = target.getDeltaMovement();
            target.setDeltaMovement(motion.x * 2.0D, motion.y, motion.z * 2.0D);
            playLegacyOrchestraSound(player.level(), target, sound, 0.9F + player.getRandom().nextFloat() * 0.2F);
            return;
        }
        if (hit instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = player.level().getBlockState(pos);
            SoundEvent stepSound = state.getSoundType(player.level(), pos, player).getStepSound();
            Vec3 location = blockHit.getLocation();
            player.level().playSound(null, location.x, location.y, location.z, stepSound, SoundSource.PLAYERS,
                    2.0F, 0.9F + player.getRandom().nextFloat() * 0.2F);
        }
    }

    private Optional<LoadedRound> npcLoadedRound(ItemStack stack, SednaMagazineConfig magazine) {
        if (this instanceof ChemthrowerItem && magazine.kind() == SednaMagazineConfig.Kind.FLUID) {
            return getLoadedRound(null, stack, magazine);
        }
        int count = npcMagazineAmount(stack, magazine);
        if (count <= 0) {
            return Optional.empty();
        }
        return npcMagazineType(stack, magazine).map(config -> new LoadedRound(config, count));
    }

    private Optional<BulletConfig> npcMagazineType(ItemStack stack, SednaMagazineConfig magazine) {
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT
                || magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            Optional<BulletConfig> first = accepted.stream().findFirst();
            if (magazine.kind() == SednaMagazineConfig.Kind.BELT) {
                first.ifPresent(config -> stack.getOrCreateTag().putString(magazine.nbtTypeKey(), config.legacyName()));
            }
            return first;
        }
        CompoundTag tag = stack.getTag();
        String legacyName = tag == null ? "" : tag.getString(magazine.nbtTypeKey());
        Optional<BulletConfig> stored = LegacySednaRuntimeBulletConfigs.byName(legacyName);
        if (stored.isPresent() && accepted.contains(stored.get())) {
            return stored;
        }
        return accepted.stream().findFirst();
    }

    private int npcMagazineAmount(ItemStack stack, SednaMagazineConfig magazine) {
        return switch (magazine.kind()) {
            case BELT -> 1;
            case INFINITE -> 9999;
            default -> magazineCount(stack, magazine);
        };
    }

    private boolean npcCanReload(ItemStack stack, SednaMagazineConfig magazine) {
        return (magazine.kind() == SednaMagazineConfig.Kind.FULL_RELOAD
                || magazine.kind() == SednaMagazineConfig.Kind.SINGLE_RELOAD)
                && npcMagazineAmount(stack, magazine) < magazine.capacity();
    }

    private void consumeNpcRound(ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() == SednaMagazineConfig.Kind.FULL_RELOAD
                || magazine.kind() == SednaMagazineConfig.Kind.SINGLE_RELOAD) {
            setMagazineCount(stack, magazine, Math.max(0, npcMagazineAmount(stack, magazine) - 1));
        }
    }

    private void finishNpcReload(LivingEntity shooter, ItemStack stack, GunParts gun) {
        SednaMagazineConfig magazine = gun.magazine();
        reloadNpcMagazine(stack, magazine);
        setAmountAfterReload(stack, magazine, npcMagazineAmount(stack, magazine));

        int configIndex = gun.mode().configIndex();
        if (jamChance(stack, gun) > shooter.getRandom().nextFloat()) {
            playLegacyAnimation(stack, configIndex, LEGACY_ANIM_JAMMED);
            setGunState(stack, configIndex, SednaGunConfig.GunState.JAMMED);
            setTimer(stack, configIndex, gun.receiver().jamDuration());
        } else {
            playLegacyAnimation(stack, configIndex, LEGACY_ANIM_RELOAD_END);
            setGunState(stack, configIndex, SednaGunConfig.GunState.DRAWING);
            setTimer(stack, configIndex, gun.receiver().reloadEndDuration()
                    + (amountBeforeReload(stack, magazine) <= 0
                    ? gun.receiver().reloadCockOnEmptyPost() : 0));
        }
        setReloadCancel(stack, false);
    }

    private boolean reloadNpcMagazine(ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() != SednaMagazineConfig.Kind.FULL_RELOAD
                && magazine.kind() != SednaMagazineConfig.Kind.SINGLE_RELOAD) {
            return false;
        }
        Optional<BulletConfig> current = npcMagazineType(stack, magazine);
        if (current.isEmpty()) {
            return false;
        }
        stack.getOrCreateTag().putString(magazine.nbtTypeKey(), current.get().legacyName());
        // standardReload(null) fills either kind at once, preserving a valid type.
        setMagazineCount(stack, magazine, magazine.capacity());
        return true;
    }

    private void reloadLegacyOrchestraMagazine(LivingEntity shooter, ItemStack stack, SednaMagazineConfig magazine) {
        if (shooter instanceof Player player) {
            // Source reloadAction does not own the decider's magafter snapshot.
            CompoundTag tag = stack.getOrCreateTag();
            String key = magazine.nbtAfterReloadKey();
            boolean hadSnapshot = tag.contains(key);
            int previous = tag.getInt(key);
            tryReload(stack, player, magazine);
            if (hadSnapshot) {
                tag.putInt(key, previous);
            } else {
                tag.remove(key);
            }
        } else {
            reloadNpcMagazine(stack, magazine);
        }
    }

    /** Source XFactory9mm.LAMBDA_FIRE_LAG; this stays inside the normal IDLE/can-fire dispatch. */
    private boolean isLagInspectSelfFire(ItemStack stack, GunParts gun) {
        return "XFactory9mm.LAMBDA_FIRE_LAG".equals(gun.receiver().fireHandlerName())
                && legacyAnimation(stack, gun.mode().configIndex()) == LEGACY_ANIM_INSPECT
                && legacyAnimationTimer(stack, gun.mode().configIndex()) > 20
                && legacyAnimationTimer(stack, gun.mode().configIndex()) < 60;
    }

    private void fireLagInspectSelf(ServerPlayer player, ItemStack stack, GunParts gun, LoadedRound round) {
        int configIndex = gun.mode().configIndex();
        LegacyHbmStatistics.awardBulletFired(player);
        consumeRound(player, stack, gun.magazine(), round.config());
        addWearClamped(stack, configIndex, round.config().wear(), gun.mode().durability());
        playFireSound(player.level(), player, gun.receiver());
        setGunState(stack, configIndex, SednaGunConfig.GunState.COOLDOWN);
        setTimer(stack, configIndex, gun.receiver().delayAfterFire());
        EntityDamageUtil.attackEntityFromNt(player, com.hbm.ntm.radiation.ModDamageSources.indirect(player.level(),
                        com.hbm.ntm.damage.DamageClass.PHYSICAL, player, player), 1_000.0F,
                true, false, 1.0D, 5.0F, 0.0F);
    }

    private void finishNpcCooldown(LivingEntity shooter, LivingEntity target, ItemStack stack, GunParts gun,
            boolean primaryHeld) {
        if (gun.receiver().refireOnHold() && primaryHeld) {
            if (!fireNpc(shooter, stack, gun)) {
                if (gun.receiver().doesDryFireAfterAuto()) {
                    playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE_DRY);
                    setGunState(stack, gun.mode().configIndex(), gun.receiver().refireAfterDry()
                            ? SednaGunConfig.GunState.COOLDOWN : SednaGunConfig.GunState.DRAWING);
                    setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterDryFire());
                } else {
                    setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.IDLE);
                    setTimer(stack, gun.mode().configIndex(), 0);
                }
            }
            return;
        }
        if (gun.receiver().reloadOnEmpty() && npcLoadedRound(stack, gun.magazine()).isEmpty()) {
            setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.IDLE);
            setAiming(stack, false);
            if (npcCanReload(stack, gun.magazine())) {
                npcBeginReload(stack, gun);
            } else {
                setTimer(stack, gun.mode().configIndex(), 0);
            }
            return;
        }
        setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.IDLE);
        setTimer(stack, gun.mode().configIndex(), 0);
    }

    private boolean fireNpc(LivingEntity shooter, ItemStack stack, GunParts gun) {
        if (this instanceof ChemthrowerItem chemthrower) {
            if (!chemthrower.fireChemicalCycle(shooter, stack, gun)) {
                return false;
            }
            setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.COOLDOWN);
            setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterFire());
            return true;
        }
        int fired = fireNpcRounds(shooter, stack, gun, gun.receiver().roundsPerCycle(), true);
        if (fired <= 0) {
            return false;
        }
        setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.COOLDOWN);
        setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterFire());
        return true;
    }

    private int fireNpcRounds(LivingEntity shooter, ItemStack stack, GunParts gun, int rounds,
            boolean soundAfterFirstRound) {
        int shotsFired = 0;
        int shots = Math.max(1, rounds);
        for (int shot = 0; shot < shots; shot++) {
            LoadedRound round = npcLoadedRound(stack, gun.magazine()).orElse(null);
            if (round == null || !canFireNpcRound(stack, gun)) {
                break;
            }
            playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE);
            boolean aimed = isAiming(stack);
            SednaReceiverConfig.Offset offset = aimed
                    ? gun.receiver().projectileOffsetScoped() : gun.receiver().projectileOffset();
            int projectiles = legacyProjectileCount(round.config(), gun, shooter.getRandom());
            boolean ballistic = LegacySednaBulletConfigs.byName(round.config().legacyName())
                    .map(config -> config.projectileType() == SednaBulletConfig.ProjectileType.BULLET
                            || config.projectileType() == SednaBulletConfig.ProjectileType.BULLET_CHUNKLOADING)
                    .orElse(false);
            float damage = standardFireDamage(stack, gun, round.config(), projectiles);
            for (int projectile = 0; projectile < projectiles; projectile++) {
                float spread = npcSpread(stack, round.config(), gun, aimed);
                BulletLaunchUtil.LaunchPlan plan = npcLaunchPlan(shooter, stack, gun, round.config(), offset, spread);
                if (!plan.valid()) {
                    continue;
                }
                BulletProjectileEntity bullet = BulletProjectileEntity.fromLaunchPlan(shooter.level(), plan, shooter,
                        damage);
                if (ballistic) applyLegacyShotLockon(shooter.level(), stack, bullet);
                if (ballistic && projectile == 0 && round.config().blackPowder()) {
                    ParticleUtil.spawnBlackPowder(shooter.level(), bullet.getX(), bullet.getY(), bullet.getZ(),
                            bullet.getDeltaMovement().x, bullet.getDeltaMovement().y, bullet.getDeltaMovement().z,
                            10, 0.25F, 0.5F, 10, 0.25F);
                }
                shooter.level().addFreshEntity(bullet);
            }
            consumeNpcRound(stack, gun.magazine());
            if (shouldApplyWear(gun)) {
                applyLegacyFireWear(stack, gun, round.config());
            }
            applyPanzerschreckNoShieldFire(shooter.level(), shooter, stack, gun);
            shotsFired++;
            if (shot == 0 && soundAfterFirstRound) {
                playNpcFireSound(shooter, gun.receiver());
            }
        }
        return shotsFired;
    }

    private boolean canFireNpcRound(ItemStack stack, GunParts gun) {
        // The source lock-on predicate applies to every shooter. Folly's
        // spin-up predicate, in contrast, is explicitly player-only.
        return !"Lego.LAMBDA_LOCKON_CAN_FIRE".equals(gun.receiver().canFireHandlerName())
                || stack.getOrCreateTag().getBoolean("lockedon");
    }

    private BulletLaunchUtil.LaunchPlan npcLaunchPlan(LivingEntity shooter, ItemStack stack,
            GunParts gun, BulletConfig config) {
        SednaReceiverConfig receiver = gun.receiver();
        SednaReceiverConfig.Offset offset = isAiming(stack)
                ? receiver.projectileOffsetScoped() : receiver.projectileOffset();
        return npcLaunchPlan(shooter, stack, gun, config, offset, npcSpread(stack, config, gun));
    }

    private BulletLaunchUtil.LaunchPlan npcLaunchPlan(LivingEntity shooter, ItemStack stack,
            GunParts gun, BulletConfig config, SednaReceiverConfig.Offset offset, float spread) {
        if (config.plink() == com.hbm.ntm.bullet.BulletPlink.ENERGY) {
            return BulletLaunchUtil.sednaBeamLaunchPlan(config,
                    new Vec3(shooter.getX(), shooter.getY() + shooter.getEyeHeight(), shooter.getZ()),
                    shooter.getYRot(), shooter.getXRot(), spread,
                    mainHandSide(shooter, offset.side()), offset.up(), offset.forward(), net.minecraft.util.RandomSource.create());
        }
        return BulletLaunchUtil.sednaBulletLaunchPlan(config,
                new Vec3(shooter.getX(), shooter.getY() + shooter.getEyeHeight(), shooter.getZ()),
                shooter.getYRot(), shooter.getXRot(), spread,
                mainHandSide(shooter, offset.side()), offset.up(), offset.forward(), net.minecraft.util.RandomSource.create());
    }

    private float npcSpread(ItemStack stack, BulletConfig config, GunParts gun) {
        return npcSpread(stack, config, gun, isAiming(stack));
    }

    private float npcSpread(ItemStack stack, BulletConfig config, GunParts gun, boolean aimed) {
        SednaReceiverConfig receiver = gun.receiver();
        float spread = config.spread() * receiver.spreadAmmoMultiplier() + receiver.spreadInnate()
                + (aimed ? 0.0F : receiver.spreadHipfire());
        if (shouldApplyWear(gun)) {
            spread += legacyStandardWearSpread(stack, gun.mode().durability(), gun.mode().configIndex())
                    * receiver.spreadDurability();
        }
        return spread;
    }

    private void playNpcFireSound(LivingEntity shooter, SednaReceiverConfig receiver) {
        playNpcFireSound(shooter, receiver, 1.0F);
    }

    private void playNpcFireSound(LivingEntity shooter, SednaReceiverConfig receiver, float pitchMultiplier) {
        if (receiver.fireSoundName().isEmpty()) {
            return;
        }
        SoundEvent sound = receiver.fireSoundLocation().map(ForgeRegistries.SOUND_EVENTS::getValue)
                .orElseGet(() -> LegacySoundIds.resolveEvent(receiver.fireSoundName()));
        if (sound != null) {
            shooter.level().playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), sound, SoundSource.HOSTILE,
                    receiver.fireVolume(), receiver.firePitch() * pitchMultiplier);
        } else {
            LegacySoundPlayer.playSoundEffect(shooter.level(), shooter.getX(), shooter.getY(), shooter.getZ(),
                    "weapon.shotgun", SoundSource.HOSTILE, receiver.fireVolume(), receiver.firePitch() * pitchMultiplier);
        }
    }

    protected void fire(Level level, Player player, ItemStack stack, GunParts gun, LoadedRound round) {
        fireLimited(level, player, stack, gun, round, Math.max(1, gun.receiver().roundsPerCycle()), true);
    }

    private int fireLimited(Level level, Player player, ItemStack stack, GunParts gun, LoadedRound round,
            int maxShots, boolean soundAfterFirstRound) {
        SednaReceiverConfig receiver = gun.receiver();
        int rounds = Math.max(1, maxShots);
        int shotsFired = 0;
        for (int shot = 0; shot < rounds; shot++) {
            // Lego re-evaluates canFire and the magazine's current type after
            // each round. A belt may advance to another ammo type, and ammo
            // conservation may leave the last round available for the next shot.
            LoadedRound current = shot == 0 ? round : getLoadedRound(player, stack, gun.magazine()).orElse(null);
            if (current == null || current.count() <= 0 || !canFireRound(player, stack, gun)) {
                break;
            }
            if (player instanceof ServerPlayer serverPlayer && isLagInspectSelfFire(stack, gun)) {
                fireLagInspectSelf(serverPlayer, stack, gun, current);
                shotsFired++;
                if (shot == 0 && soundAfterFirstRound) {
                    // clickReceiver also plays its receiver sound after the
                    // first onFire; LAG's inspect callback has its own sound.
                    playFireSound(level, player, receiver);
                }
                continue;
            }
            BulletConfig config = current.config();
            // 1.7.10 Lego.doStandardFire sends HbmAnimationPacket before
            // each invocation, including every round of a multi-round cycle.
            // Deliver the same packet immediately so each round drives its
            // own client recoil/animation instead of being collapsed by the
            // next inventory tick snapshot.
            if (player instanceof ServerPlayer serverPlayer) {
                playLegacyAnimationImmediate(serverPlayer, stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE);
            } else {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE);
            }
            boolean aimed = isAiming(stack);
            SednaReceiverConfig.Offset offset = aimed
                    ? receiver.projectileOffsetScoped() : receiver.projectileOffset();
            boolean ballistic = LegacySednaBulletConfigs.byName(config.legacyName())
                    .map(source -> source.projectileType() != SednaBulletConfig.ProjectileType.BEAM).orElse(false);
            int projectiles = legacyProjectileCount(config, gun, player.getRandom());
            float damage = standardFireDamage(stack, gun, config, projectiles);
            for (int i = 0; i < projectiles; i++) {
                float spread = spread(player, stack, config, gun, aimed);
                BulletProjectileEntity bullet = createBullet(level, player, stack, gun, config, receiver,
                        damage, offset, spread);
                if (bullet == null) {
                    continue;
                }
                // Lego fires the BlackPowderCreator payload only for a shot's first projectile.
                if (ballistic) applyLegacyShotLockon(level, stack, bullet);
                if (ballistic && i == 0 && config.blackPowder()) {
                    ParticleUtil.spawnBlackPowder(level, bullet.getX(), bullet.getY(), bullet.getZ(),
                            bullet.getDeltaMovement().x, bullet.getDeltaMovement().y, bullet.getDeltaMovement().z,
                            10, 0.25F, 0.5F, 10, 0.25F);
                }
                level.addFreshEntity(bullet);
            }
            // doStandardFire owns one round even when its projectile count is
            // zero; consumption/wear/statistics are outside the projectile loop.
            LegacyHbmStatistics.awardBulletFired(player);
            consumeRound(player, stack, gun.magazine(), config);
            if (shouldApplyWear(gun)) {
                applyLegacyFireWear(stack, gun, config);
            }
            applyPanzerschreckNoShieldFire(level, player, stack, gun);
            shotsFired++;
            // Lego.clickReceiver plays once after the first onFire, before
            // any remaining rounds; SPAS secondary owns its end-of-burst sound.
            if (shot == 0 && soundAfterFirstRound) {
                playFireSound(level, player, receiver);
            }
        }

        return shotsFired;
    }

    private static void applyLegacyShotLockon(Level level, ItemStack stack, BulletProjectileEntity bullet) {
        if (stack.getOrCreateTag().getBoolean("lockedon") && level instanceof ServerLevel serverLevel) {
            bullet.setHomingTargetEntity(serverLevel.getEntity(stack.getOrCreateTag().getInt("lockontarget")));
        }
    }

    private void applyLegacyFireWear(ItemStack stack, GunParts gun, BulletConfig config) {
        stack.getOrCreateTag().putFloat(KEY_WEAR + gun.mode().configIndex(),
                Math.min(wear(stack, gun.mode().configIndex()) + config.wear(), gun.mode().durability()));
    }

    /** Additional source receiver predicates, re-evaluated before each onFire invocation. */
    protected boolean canFireRound(Player player, ItemStack stack, GunParts gun) {
        return true;
    }

    protected boolean shouldApplyWear(GunParts gun) {
        String handler = gun.receiver().fireHandlerName();
        return !"Lego.LAMBDA_NOWEAR_FIRE".equals(handler)
                && !"XFactoryFolly.LAMBDA_FIRE".equals(handler);
    }

    private void applyPanzerschreckNoShieldFire(Level level, LivingEntity shooter, ItemStack stack, GunParts gun) {
        if (!gunConfig.legacyName().equals("gun_panzerschreck")
                || !SednaWeaponModEvaluator.hasUpgrade(stack, gun.mode().configIndex(),
                SednaWeaponModEvaluator.ID_NO_SHIELD)) {
            return;
        }
        HbmLivingProperties.addFire(shooter, 100);
        EntityDamageUtil.attackEntityFromNt(shooter, com.hbm.ntm.radiation.ModDamageSources.indirect(level,
                        com.hbm.ntm.damage.DamageClass.FIRE, shooter, shooter), 4.0F,
                true, false, 0.0D, 0.0F, 0.0F);
    }

    private void tickStandardStateMachine(ServerPlayer player, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        int timer = timer(stack, configIndex);
        if (timer > 0) {
            setTimer(stack, configIndex, timer - 1);
        }
        if (timer <= 1) {
            decideStandardState(player, stack, gun, gunState(stack, configIndex));
        }
    }

    private void tickLegacyGunRuntime(ServerPlayer player, ItemStack stack, GunParts gun) {
        playLegacyOrchestra(player, stack, gun);
        incrementLegacyAnimationTimer(stack, gun.mode().configIndex());
        tickStandardStateMachine(player, stack, gun);
    }

    protected void playLegacyOrchestra(LivingEntity player, ItemStack stack, GunParts gun) {
        playLegacyReloadOrchestra(player.level(), player, stack, gun);
        playLegacyCycleOrchestra(player, stack, gun);
        playLegacyDryfireOrchestra(player.level(), player, stack, gun);
        playLegacyJammedOrchestra(player.level(), player, stack, gun);
        playLegacyInspectOrchestra(player.level(), player, stack, gun);
        playLegacyEquipOrchestra(player.level(), player, stack, gun);
    }

    private void playLegacyReloadOrchestra(Level level, LivingEntity entity, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        int animation = legacyAnimation(stack, configIndex);
        if (animation == LEGACY_ANIM_RELOAD_CYCLE) {
            playLegacyReloadCycleOrchestra(level, entity, stack, gun);
            return;
        }
        if (animation == LEGACY_ANIM_RELOAD_END) {
            playLegacyReloadEndOrchestra(level, entity, stack, gun);
            return;
        }
        if (animation != LEGACY_ANIM_RELOAD) {
            return;
        }
        int elapsed = legacyAnimationTimer(stack, configIndex);
        String orchestra = gun.mode().orchestraName();
        switch (orchestra) {
            case "Orchestras.ORCHESTRA_M2" -> m2ReloadSounds(level, entity, elapsed,
                    LegacySednaGunConfigs.m2BeltClearOfBox(amountBeforeReload(stack, gun.magazine())));
            case "Orchestras.DEBUG_ORCHESTRA" -> {
                if (elapsed == 3) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                } else if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 16) {
                    for (int index = 0; index < gun.magazine().capacity(); index++) {
                        spawnLegacyCasing(entity, stack, gun, 0.25D, -0.125D, -0.125D,
                                -0.05D, 0.0D, 0.0D, 0.01D,
                                5.0F, 10.0F, false, 0, 0.0D, 0);
                    }
                } else if (elapsed == 34) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_NOPIP" -> {
                if (elapsed == 3) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                } else if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 16) {
                    for (int index = 0; index < gun.magazine().capacity(); index++) {
                        spawnLegacyCasing(entity, stack, gun, 0.25D, -0.125D, -0.125D,
                                -0.05D, 0.0D, 0.0D, 0.01D,
                                -6.5F + entity.getRandom().nextGaussian() * 3.0F,
                                entity.getRandom().nextGaussian() * 5.0F, false, 0, 0.0D, 0);
                    }
                } else if (elapsed == 34) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_PEPPERBOX" -> {
                if (elapsed == 24) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                } else if (elapsed == 55) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_SPIN", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_ATLAS", "Orchestras.ORCHESTRA_DANI" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 36) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                } else if (elapsed == 44) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_HENRY" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MARESLEG", "Orchestras.ORCHESTRA_MARESLEG_SHORT",
                 "Orchestras.ORCHESTRA_MARESLEG_AKIMBO" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.8F);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_LOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_GREASEGUN" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 24) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 36) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_FLAREGUN" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.8F);
                } else if (elapsed == 4) {
                    if (amountAfterReload(stack, gun.magazine()) > 0) {
                        spawnLegacyCasing(entity, stack, gun, 0.625D, -0.125D,
                                isAiming(stack) ? -0.125D : -0.375D,
                                -0.12D, 0.18D, 0.0D, 0.01D,
                                -15.0F + entity.getRandom().nextGaussian() * 7.5F,
                                entity.getRandom().nextGaussian() * 5.0F, true, 60, 0.5D, 20);
                        setAmountBeforeReload(stack, gun.magazine(), 0);
                    }
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_CANISTER_INSERT", 1.0F);
                } else if (elapsed == 24) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_CARBINE" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            // Server events follow the source default JSON timeline, without
            // reading a local client preference or adding a preference packet.
            case "Orchestras.ORCHESTRA_AM180" -> {
                if (elapsed == 6) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.25F, 1.0F);
                } else if (elapsed == 48) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 54) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_STG77" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 32) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.25F, 1.25F);
                } else if (elapsed == 38) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 43) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LAG" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_UZI", "Orchestras.ORCHESTRA_UZI_AKIMBO" -> {
                if (elapsed == 4) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 36) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_CONGOLAKE" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_GRENADE_RELOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LIBERATOR" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                } else if (elapsed == 4) {
                    int toEject = amountAfterReload(stack, gun.magazine())
                            - magazineCount(stack, gun.magazine());
                    for (int index = 0; index < toEject; index++) {
                        spawnLegacyCasing(entity, stack, gun, 0.625D, -0.1875D, -0.375D,
                                -0.12D, 0.18D, 0.0D, 0.01D,
                                -15.0F + entity.getRandom().nextGaussian() * 7.5F,
                                entity.getRandom().nextGaussian() * 5.0F, true, 60, 0.5D, 20);
                    }
                } else if (elapsed == 15) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SPAS" -> {
                if (magazineCount(stack, gun.magazine()) == 0) {
                    if (elapsed == 0) {
                        playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                    } else if (elapsed == 7) {
                        playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                    }
                }
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_LOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_STAR_F", "Orchestras.ORCHESTRA_STAR_F_AKIMBO" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 22) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.1F);
                }
            }
            case "Orchestras.ORCHESTRA_G3" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 4) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                } else if (elapsed == 32) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 36) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MK108" -> {
                if (elapsed == 0 || elapsed == 125) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.65F);
                } else if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.75F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 0.75F);
                } else if (elapsed == 60) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.5F, 1.0F);
                    reloadLegacyOrchestraMagazine(entity, stack, gun.magazine());
                } else if (elapsed == 90) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 0.75F);
                } else if (elapsed == 100) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 32) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER_SEXY" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                } else if (elapsed == 4) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.75F);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 55) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.5F, 1.0F);
                    reloadLegacyOrchestraMagazine(entity, stack, gun.magazine());
                } else if (elapsed == 65) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 74) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                } else if (elapsed == 88) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.75F);
                } else if (elapsed == 100) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MINIGUN", "Orchestras.ORCHESTRA_MINIGUN_DUAL" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_SPIN", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_PANERSCHRECK", "Orchestras.ORCHESTRA_QUADRO" -> {
                if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_CANISTER_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MISSILE_LAUNCHER" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.9F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_CANISTER_INSERT", 1.0F);
                } else if (elapsed == 42) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_AMAT" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 32) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.5F, 1.0F);
                } else if (elapsed == 41) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.5F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LASRIFLE" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 18) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.25F, 1.0F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 38) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LASER_PISTOL" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                } else if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F, 1.25F);
                } else if (elapsed == 34) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F, 1.25F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F, 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_COILGUN" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_COIL_RELOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_HANGMAN" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.8F);
                } else if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.8F);
                } else if (elapsed == 10) {
                    for (int index = 0; index < gun.magazine().capacity(); index++) {
                        spawnLegacyCasing(entity, stack, gun, 0.25D, -0.25D, -0.125D,
                                -0.05D, 0.0D, 0.0D, 0.01D,
                                -6.5F + entity.getRandom().nextGaussian() * 3.0F,
                                entity.getRandom().nextGaussian() * 5.0F, false, 0, 0.0D, 0);
                    }
                } else if (elapsed == 25) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                } else if (elapsed == 35) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_BOLTER" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_FATMAN" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_FATMAN_RELOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_FLAMER", "Orchestras.ORCHESTRA_FLAMER_DAYBREAKER",
                 "Orchestras.ORCHESTRA_DRILL" -> {
                if (elapsed == 15) {
                    playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", 1.0F);
                } else if (elapsed == 35) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.5F, 1.0F);
                } else if (elapsed == 60) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F, 0.75F);
                } else if (elapsed == 70) {
                    playLegacyOrchestraSound(level, entity, "GUN_CANISTER_INSERT", 1.0F);
                } else if (elapsed == 85) {
                    playLegacyOrchestraSound(level, entity, "GUN_VALVE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_FOLLY" -> {
                if (elapsed == 20 || elapsed == 120) {
                    playLegacyOrchestraSound(level, entity, "GUN_SCREW", 1.0F);
                } else if (elapsed == 80) {
                    playLegacyOrchestraSound(level, entity, "GUN_ROCKET_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_STINGER" -> {
                if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_CANISTER_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_FIREEXT" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_VALVE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_CHARGE_THROWER" -> {
                if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_ROCKET_INSERT", 1.0F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_DOUBLE_BARREL" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                } else if (elapsed == 12) {
                    int toEject = amountAfterReload(stack, gun.magazine())
                            - magazineCount(stack, gun.magazine());
                    for (int index = 0; index < toEject; index++) {
                        spawnLegacyCasing(entity, stack, gun, 0.0D, -0.1875D, -0.375D,
                                -0.24D, 0.18D, 0.0D, 0.01D,
                                -20.0F + entity.getRandom().nextGaussian() * 5.0F,
                                entity.getRandom().nextGaussian() * 2.5F, true, 60, 0.5D, 20);
                    }
                } else if (elapsed == 19) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 0.9F);
                } else if (elapsed == 29) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_ABERRATOR" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.75F);
                } else if (elapsed == 32) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 0.75F);
                } else if (elapsed == 42) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_MAS36" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 1.0F);
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_RIFLE_COCK", 1.0F);
                } else if (elapsed == 36) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 1.0F);
                }
            }
            default -> {
            }
        }
    }

    private static void m2ReloadSounds(Level level, LivingEntity entity, int elapsed, boolean clear) {
        // The cover opens at the same time. Only a connected belt needs to be withdrawn.
        if (elapsed == 3) playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", .78F, .85F);
        if (elapsed == 14) playLegacyOrchestraSound(level, entity, "GUN_IMPACT", .38F, 1.09F);
        if (!clear && elapsed == 17) playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_withdraw", .9F, 1);
        int delay = clear ? 0 : LegacySednaGunConfigs.M2_RELOAD_TICKS - LegacySednaGunConfigs.M2_EMPTY_RELOAD_TICKS;
        switch (elapsed - delay) {
            case 20 -> playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", .85F, .79F);
            case 29 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_shift", .46F, .91F);
            case 41 -> playLegacyOrchestraSound(level, entity, "GUN_IMPACT", .46F, .83F);
            case 52 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_shift", .56F, .97F);
            case 60 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_box", .9F, 1);
            case 69 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_thread", .95F, 1);
            case 96 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_cover", .92F, 1);
            case 104 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_handle", .82F, 1);
            case 109 -> playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", .6F, .92F);
            case 114 -> playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", .83F, .84F);
            case 124 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_shift", .39F, 1.03F);
        }
    }

    private void playLegacyReloadCycleOrchestra(Level level, Entity entity, ItemStack stack, GunParts gun) {
        int elapsed = legacyAnimationTimer(stack, gun.mode().configIndex());
        switch (gun.mode().orchestraName()) {
            case "Orchestras.ORCHESTRA_CONGOLAKE" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_GRENADE_RELOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_HENRY" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MARESLEG", "Orchestras.ORCHESTRA_MARESLEG_SHORT",
                 "Orchestras.ORCHESTRA_MARESLEG_AKIMBO" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_LOAD", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LIBERATOR" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SPAS" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_LOAD", 1.0F);
                }
            }
            default -> {
            }
        }
    }

    private void playLegacyReloadEndOrchestra(Level level, Entity entity, ItemStack stack, GunParts gun) {
        int elapsed = legacyAnimationTimer(stack, gun.mode().configIndex());
        switch (gun.mode().orchestraName()) {
            case "Orchestras.ORCHESTRA_HENRY" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.9F);
                } else if (elapsed == 12 && amountBeforeReload(stack, gun.magazine()) <= 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_LEVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MARESLEG", "Orchestras.ORCHESTRA_MARESLEG_SHORT",
                 "Orchestras.ORCHESTRA_MARESLEG_AKIMBO" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.7F);
                }
            }
            case "Orchestras.ORCHESTRA_CARBINE" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_LIBERATOR" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                }
            }
            default -> {
            }
        }
    }

    private static boolean hasLegacyCycleFlash(String orchestra) {
        return switch (orchestra) {
            case "Orchestras.DEBUG_ORCHESTRA", "Orchestras.ORCHESTRA_PEPPERBOX",
                 "Orchestras.ORCHESTRA_ATLAS", "Orchestras.ORCHESTRA_DANI", "Orchestras.ORCHESTRA_HENRY",
                 "Orchestras.ORCHESTRA_GREASEGUN", "Orchestras.ORCHESTRA_MARESLEG",
                 "Orchestras.ORCHESTRA_MARESLEG_SHORT", "Orchestras.ORCHESTRA_MARESLEG_AKIMBO",
                 "Orchestras.ORCHESTRA_NOPIP", "Orchestras.ORCHESTRA_CARBINE", "Orchestras.ORCHESTRA_AM180",
                 "Orchestras.ORCHESTRA_LIBERATOR", "Orchestras.ORCHESTRA_CONGOLAKE", "Orchestras.ORCHESTRA_LAG",
                 "Orchestras.ORCHESTRA_UZI", "Orchestras.ORCHESTRA_UZI_AKIMBO", "Orchestras.ORCHESTRA_SPAS",
                 "Orchestras.ORCHESTRA_PANERSCHRECK", "Orchestras.ORCHESTRA_STINGER", "Orchestras.ORCHESTRA_STAR_F",
                 "Orchestras.ORCHESTRA_STAR_F_AKIMBO", "Orchestras.ORCHESTRA_G3", "Orchestras.ORCHESTRA_MK108",
                 "Orchestras.ORCHESTRA_AMAT", "Orchestras.ORCHESTRA_M2", "Orchestras.ORCHESTRA_SHREDDER",
                 "Orchestras.ORCHESTRA_SHREDDER_SEXY", "Orchestras.ORCHESTRA_QUADRO",
                 "Orchestras.ORCHESTRA_MINIGUN", "Orchestras.ORCHESTRA_MINIGUN_DUAL",
                 "Orchestras.ORCHESTRA_MISSILE_LAUNCHER", "Orchestras.ORCHESTRA_LASER_PISTOL",
                 "Orchestras.ORCHESTRA_STG77", "Orchestras.ORCHESTRA_LASRIFLE", "Orchestras.ORCHESTRA_COILGUN",
                 "Orchestras.ORCHESTRA_HANGMAN", "Orchestras.ORCHESTRA_DOUBLE_BARREL",
                 "Orchestras.ORCHESTRA_ABERRATOR", "Orchestras.ORCHESTRA_MAS36" -> true;
            default -> false;
        };
    }

    private void playLegacyCycleOrchestra(LivingEntity player, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        int animation = legacyAnimation(stack, configIndex);
        boolean sourceSpasAlternate = animation == LEGACY_ANIM_ALT_CYCLE
                && "Orchestras.ORCHESTRA_SPAS".equals(gun.mode().orchestraName());
        if (animation != LEGACY_ANIM_CYCLE && !sourceSpasAlternate) {
            return;
        }
        int elapsed = legacyAnimationTimer(stack, configIndex);
        boolean aiming = isAiming(stack);
        Level level = player.level();
        String orchestra = gun.mode().orchestraName();
        // WeaponModGreasegun replaces only CYCLE: eject at tick 1, without
        // calling the base orchestra's flash packet. Other animations delegate.
        boolean refurbishedGreasegun = "Orchestras.ORCHESTRA_GREASEGUN".equals(orchestra)
                && SednaWeaponModEvaluator.hasUpgrade(stack, configIndex,
                        SednaWeaponModEvaluator.ID_GREASEGUN_CLEAN);
        // 1.7.10 Orchestras dispatches the clientbound MuzzleFlashPacket at the
        // first CYCLE tick. Keep the same 100-block broadcast contract; the
        // client effect cache deliberately owns the actual render timestamp.
        boolean flashAfterCasing = "Orchestras.ORCHESTRA_STAR_F".equals(orchestra)
                || "Orchestras.ORCHESTRA_STAR_F_AKIMBO".equals(orchestra)
                || "Orchestras.ORCHESTRA_G3".equals(orchestra);
        boolean sendsFlash = hasLegacyCycleFlash(orchestra)
                && (!"Orchestras.ORCHESTRA_COILGUN".equals(orchestra)
                || gunConfig.legacyName().equals("gun_n_i_4_n_i"));
        if (!refurbishedGreasegun && sendsFlash && !flashAfterCasing
                && elapsed == 0 && level instanceof ServerLevel serverLevel) {
            ModMessages.sendMuzzleFlash(serverLevel, player, 100.0D);
        }
        switch (orchestra) {
            case "Orchestras.DEBUG_ORCHESTRA", "Orchestras.ORCHESTRA_NOPIP" -> {
                if (elapsed == 11) {
                    playLegacyOrchestraSound(level, player, "GUN_REVOLVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_PEPPERBOX" -> {
                if (elapsed == 21) {
                    playLegacyOrchestraSound(level, player, "GUN_REVOLVER_COCK", 0.6F);
                }
            }
            case "Orchestras.ORCHESTRA_ATLAS", "Orchestras.ORCHESTRA_DANI" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, player, "GUN_REVOLVER_COCK", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_HENRY" -> {
                if (elapsed == 12) {
                    playLegacyOrchestraSound(level, player, "GUN_LEVER_COCK", 1.0F);
                } else if (elapsed == 14) {
                    spawnLegacyCasing(player, stack, gun, 0.5D, -0.125D, aiming ? -0.125D : -0.375D,
                            0.0D, 0.12D, -0.12D, 0.01D,
                            -7.5F + player.getRandom().nextGaussian() * 5.0F,
                            player.getRandom().nextGaussian() * 1.5F, true, 60, 0.5D, 20);
                }
            }
            case "Orchestras.ORCHESTRA_GREASEGUN" -> {
                if (elapsed == (refurbishedGreasegun ? 1 : 2)) {
                    spawnLegacyCasing(player, stack, gun, 0.55D, aiming ? 0.0D : -0.125D,
                            aiming ? 0.0D : -0.25D, 0.0D, 0.18D, -0.12D, 0.01D,
                            -7.5F + player.getRandom().nextGaussian() * 5.0F,
                            12.0F + player.getRandom().nextGaussian() * 5.0F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_MARESLEG", "Orchestras.ORCHESTRA_MARESLEG_SHORT",
                 "Orchestras.ORCHESTRA_MARESLEG_AKIMBO" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, player, "GUN_LEVER_COCK", 0.8F);
                } else if (elapsed == 14) {
                    boolean normal = "Orchestras.ORCHESTRA_MARESLEG".equals(orchestra);
                    int side = "Orchestras.ORCHESTRA_MARESLEG_AKIMBO".equals(orchestra)
                            ? (configIndex == 0 ? -1 : 1)
                            : 1;
                    spawnLegacyCasing(player, stack, gun, 0.3125D, -0.125D,
                            aiming ? -0.125D * side : -0.375D * side,
                            0.0D, normal ? 0.18D : -0.08D, normal ? -0.12D : 0.0D, 0.01D,
                            (normal ? -10.0F : -15.0F) + player.getRandom().nextGaussian() * 5.0F,
                            player.getRandom().nextGaussian() * 2.5F, true, 60, 0.5D, 20);
                }
            }
            case "Orchestras.ORCHESTRA_FLAREGUN" -> {
                if (elapsed == 12) {
                    playLegacyOrchestraSound(level, player, "GUN_REVOLVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_CONGOLAKE" -> {
                if (elapsed == 15) {
                    spawnLegacyCasing(player, stack, gun, 0.625D, aiming ? -0.0625D : -0.25D,
                            aiming ? 0.0D : -0.375D, 0.0D, 0.18D, 0.12D, 0.01D,
                            -5.0F + player.getRandom().nextGaussian() * 3.5F,
                            -10.0F + player.getRandom().nextFloat() * 5.0F, true, 60, 0.5D, 20);
                }
            }
            case "Orchestras.ORCHESTRA_CARBINE" -> {
                if (elapsed == 1) {
                    spawnLegacyCasing(player, stack, gun, 0.3125D, aiming ? 0.0D : -0.125D,
                            aiming ? 0.0D : -0.25D, 0.0D, 0.21D, -0.06D, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 2.5F,
                            2.5F + player.getRandom().nextGaussian() * 2.0F, true, 60, 0.5D, 20);
                }
            }
            case "Orchestras.ORCHESTRA_AM180" -> {
                if (elapsed == 0) {
                    spawnLegacyCasing(player, stack, gun, 0.4375D, aiming ? 0.0D : -0.125D,
                            aiming ? 0.0D : -0.25D, 0.0D, -0.06D, 0.0D, 0.01D,
                            player.getRandom().nextGaussian() * 10.0F,
                            player.getRandom().nextGaussian() * 10.0F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_LAG", "Orchestras.ORCHESTRA_UZI" -> {
                if (elapsed == 1) {
                    boolean lag = "Orchestras.ORCHESTRA_LAG".equals(orchestra);
                    spawnLegacyCasing(player, stack, gun, 0.375D, aiming ? 0.0D : (lag ? -0.0625D : -0.125D),
                            aiming ? 0.0D : -0.25D, 0.0D, 0.18D, -0.12D, 0.01D,
                            (lag ? -10.0F : -2.5F) + player.getRandom().nextGaussian() * 5.0F,
                            10.0F + player.getRandom().nextFloat() * (lag ? 10.0F : 15.0F), false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_UZI_AKIMBO" -> {
                if (elapsed == 1) {
                    int side = configIndex == 0 ? -1 : 1;
                    spawnLegacyCasing(player, stack, gun, 0.375D, -0.125D, -0.375D * side,
                            0.0D, 0.18D, -0.12D * side, 0.01D,
                            -2.5F + player.getRandom().nextGaussian() * 5.0F,
                            (10.0F + player.getRandom().nextFloat() * 15.0F) * side, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_SPAS" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, player, "GUN_SHOTGUN_COCK", 1.0F);
                } else if (elapsed == 10) {
                    spawnLegacyCasing(player, stack, gun, 0.375D, aiming ? 0.0D : -0.125D,
                            aiming ? 0.0D : -0.25D, 0.0D, 0.18D, -0.12D, 0.01D,
                            -3.0F + player.getRandom().nextGaussian() * 2.5F,
                            -15.0F + player.getRandom().nextFloat() * -5.0F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_STAR_F", "Orchestras.ORCHESTRA_STAR_F_AKIMBO" -> {
                if (elapsed == 0) {
                    int side = "Orchestras.ORCHESTRA_STAR_F_AKIMBO".equals(orchestra)
                            ? (configIndex == 0 ? -1 : 1)
                            : 1;
                    spawnLegacyCasing(player, stack, gun, 0.3125D, aiming ? 0.0D : -0.125D,
                            aiming ? 0.0D : -0.1875D * side,
                            0.0D, 0.18D, -0.12D * side, 0.01D,
                            player.getRandom().nextGaussian() * 5.0F,
                            12.5F + player.getRandom().nextFloat() * 5.0F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_G3" -> {
                if (elapsed == 0) {
                    boolean scoped = gunConfig.legacyName().equals("gun_g3_zebra")
                            || SednaWeaponModEvaluator.hasUpgrade(stack, 0, SednaWeaponModEvaluator.ID_SCOPE);
                    boolean localAiming = aiming && !scoped;
                    spawnLegacyCasing(player, stack, gun, 0.5D, localAiming ? 0.0D : -0.125D,
                            localAiming ? 0.0D : -0.25D, 0.0D, 0.18D, -0.12D, 0.01D,
                            player.getRandom().nextGaussian() * 5.0F,
                            12.5F + player.getRandom().nextFloat() * 5.0F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_AMAT" -> {
                if (elapsed == 7) {
                    playLegacyOrchestraSound(level, player, "GUN_BOLT_OPEN", 0.5F, 1.0F);
                } else if (elapsed == 12) {
                    spawnLegacyCasing(player, stack, gun, 0.375D, aiming ? 0.0D : -0.125D, -0.25D,
                            -0.05D, 0.2D, -0.025D, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 10.0F,
                            player.getRandom().nextGaussian() * 12.5F, true, 60, 0.5D, 10);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, player, "GUN_BOLT_CLOSE", 0.5F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MK108" -> {
                if (elapsed == 2) {
                    spawnLegacyCasing(player, stack, gun, 0.5D, aiming ? -0.125D : -0.3125D,
                            aiming ? -0.375D : -0.3125D, 0.0D, 0.18D, -0.12D, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 2.5F,
                            player.getRandom().nextGaussian() * -20.0F + 15.0F, true, 60, 0.5D, 10);
                }
            }
            case "Orchestras.ORCHESTRA_M2" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, player, "hbm:weapon.reload.m2_cycle", .48F, 1);
                    spawnLegacyCasing(player, stack, gun, 0.625D, aiming ? -0.125D : -0.25D,
                            aiming ? -0.125D : -0.375D, 0.0D, 0.06D, -0.18D, 0.01D,
                            player.getRandom().nextGaussian() * 20.0F,
                            12.5F + player.getRandom().nextGaussian() * 7.5F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, player, "GUN_SHREDDER_CYCLE", 0.25F, 1.5F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER_SEXY" -> {
                if (elapsed == 2) {
                    spawnLegacyCasing(player, stack, gun, 0.375D, aiming ? -0.0625D : -0.125D,
                            aiming ? -0.125D : -0.25D, 0.0D, 0.18D, -0.12D, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 2.5F,
                            player.getRandom().nextGaussian() * -20.0F + 15.0F,
                            false, 60, 0.5D, 20);
                }
            }
            case "Orchestras.ORCHESTRA_MINIGUN", "Orchestras.ORCHESTRA_MINIGUN_DUAL" -> {
                boolean dual = "Orchestras.ORCHESTRA_MINIGUN_DUAL".equals(orchestra);
                int side = dual && configIndex == 0 ? -1 : 1;
                if (elapsed == 0) {
                    int rounds = SednaWeaponModEvaluator.hasUpgrade(stack, configIndex,
                            SednaWeaponModEvaluator.ID_MINIGUN_SPEED) ? 3 : 1;
                    for (int i = 0; i < rounds; i++) {
                        spawnLegacyCasing(player, stack, gun, dual ? 0.25D : (aiming ? 0.125D : 0.5D),
                                dual ? -0.25D : (aiming ? -0.125D : -0.25D),
                                dual ? -0.5D * side : (aiming ? -0.25D : -0.5D),
                                0.0D, 0.18D, dual ? -0.12D * side : -0.12D, 0.01D,
                                player.getRandom().nextGaussian() * 15.0F,
                                player.getRandom().nextGaussian() * 15.0F, false, 0, 0.0D, 0);
                    }
                }
                int spinTimer = SednaWeaponModEvaluator.hasUpgrade(stack, 0,
                        SednaWeaponModEvaluator.ID_MINIGUN_SLOWDOWN) ? 3 : 1;
                if (elapsed == spinTimer) {
                    playLegacyOrchestraSound(level, player, "GUN_REVOLVER_SPIN", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_TESLA" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, player, "GUN_SHREDDER_CYCLE", 0.25F, 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_STG77" -> {
                if (elapsed == 0) {
                    spawnLegacyCasing(player, stack, gun, aiming ? 0.125D : 0.25D, aiming ? -0.125D : -0.25D,
                            aiming ? -0.125D : -0.25D,
                            0.0D, 0.18D, -0.12D, 0.01D,
                            player.getRandom().nextGaussian() * 5.0F,
                            7.5F + player.getRandom().nextFloat() * 5.0F, false, 0, 0.0D, 0);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, player, "GUN_DRY_FIRE", 0.25F, 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_BOLTER" -> {
                if (elapsed == 1) {
                    spawnLegacyCasing(player, stack, gun, 0.5D, aiming ? 0.0D : -0.125D,
                            aiming ? -0.0625D : -0.25D, 0.0D, 0.18D, -0.12D, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 5.0F,
                            10.0F + player.getRandom().nextFloat() * 10.0F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_ABERRATOR" -> {
                if (elapsed == 1) {
                    int side = gunConfig.legacyName().equals("gun_aberrator_eott") && configIndex == 0 ? -1 : 1;
                    spawnLegacyCasing(player, stack, gun, 0.5D, aiming ? 0.0D : -0.125D,
                            aiming ? -0.0625D : -0.25D * side,
                            -0.05D, 0.25D, -0.05D * side, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 10.0F,
                            player.getRandom().nextGaussian() * 12.5F, false, 0, 0.0D, 0);
                }
            }
            case "Orchestras.ORCHESTRA_MAS36" -> {
                boolean localAiming = aiming && !SednaWeaponModEvaluator.hasUpgrade(stack, 0,
                        SednaWeaponModEvaluator.ID_SCOPE);
                if (elapsed == 7) {
                    playLegacyOrchestraSound(level, player, "GUN_BOLT_OPEN", 0.5F, 1.0F);
                } else if (elapsed == 12) {
                    spawnLegacyCasing(player, stack, gun, 0.375D, localAiming ? 0.0D : -0.125D,
                            localAiming ? 0.0D : -0.25D,
                            -0.05D, 0.2D, -0.025D, 0.01D,
                            -10.0F + player.getRandom().nextGaussian() * 10.0F,
                            player.getRandom().nextGaussian() * 12.5F, true, 60, 0.5D, 10);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, player, "GUN_BOLT_CLOSE", 0.5F, 1.0F);
                }
            }
            default -> {
            }
        }
        if (!refurbishedGreasegun && sendsFlash && flashAfterCasing
                && elapsed == 0 && level instanceof ServerLevel serverLevel) {
            ModMessages.sendMuzzleFlash(serverLevel, player, 100.0D);
        }
    }

    private void spawnLegacyCasing(LivingEntity player, ItemStack stack, GunParts gun, double frontOffset,
            double heightOffset, double sideOffset, double frontMotion, double heightMotion, double sideMotion,
            double motionVariance, double momentumPitch, double momentumYaw, boolean smoking, int smokeLife,
            double smokeLift, int nodeLife) {
        currentCasingName(stack, player, gun.magazine()).ifPresent(casingName ->
                BulletCasingEjectUtil.execute(player.level(), BulletCasingEjectUtil.directFromShooter(player,
                        frontOffset, heightOffset, mainHandSide(player, sideOffset), frontMotion, heightMotion,
                        mainHandSide(player, sideMotion), motionVariance,
                        (float) momentumPitch, (float) mainHandSide(player, momentumYaw), casingName, smoking, smokeLife, smokeLift,
                        nodeLife, player.getRandom()), "gun_m2".equals(gunConfig.legacyName()) ? player.getId() : -1));
    }

    private Optional<String> currentCasingName(ItemStack stack, LivingEntity shooter, SednaMagazineConfig magazine) {
        return currentBulletConfig(stack, shooter instanceof Player player ? player : null, magazine)
                .map(BulletConfig::spentCasingName)
                .filter(name -> !name.isBlank());
    }

    private Optional<BulletConfig> currentBulletConfig(ItemStack stack, @Nullable Player player,
            SednaMagazineConfig magazine) {
        CompoundTag tag = stack.getTag();
        Optional<BulletConfig> stored = tag == null
                ? Optional.empty()
                : LegacySednaRuntimeBulletConfigs.byName(tag.getString(magazine.nbtTypeKey()));
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (player == null && (magazine.kind() == SednaMagazineConfig.Kind.BELT
                || magazine.kind() == SednaMagazineConfig.Kind.INFINITE)) {
            return accepted.stream().findFirst();
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT) {
            Optional<BulletConfig> inventoryConfig = findBeltAmmo(player, magazine).map(RuntimeAmmo::config);
            if (inventoryConfig.isPresent()) {
                return inventoryConfig;
            }
        }
        if (stored.isPresent() && accepted.contains(stored.get())) {
            return stored;
        }
        return accepted.isEmpty() ? Optional.empty() : Optional.of(accepted.get(0));
    }

    private static void playLegacyOrchestraSound(Level level, Entity entity, String legacyName, float pitch) {
        playLegacyOrchestraSound(level, entity, legacyName, 1.0F, pitch);
    }

    private static void playLegacyOrchestraSound(Level level, Entity entity, String legacyName, float volume, float pitch) {
        SoundEvent sound = LegacySoundIds.resolveEvent(legacyName);
        if (sound != null) {
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), sound, SoundSource.PLAYERS,
                    volume, pitch);
        }
    }

    private void playLegacyDryfireOrchestra(Level level, Entity entity, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        if (legacyAnimation(stack, configIndex) != LEGACY_ANIM_CYCLE_DRY) {
            return;
        }
        int elapsed = legacyAnimationTimer(stack, configIndex);
        switch (gun.mode().orchestraName()) {
            case "Orchestras.ORCHESTRA_M2" -> {
                if (elapsed == 0) playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", .75F, .76F);
            }
            case "Orchestras.DEBUG_ORCHESTRA", "Orchestras.ORCHESTRA_NOPIP" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 11) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_PEPPERBOX" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.8F);
                } else if (elapsed == 11) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.6F);
                }
            }
            case "Orchestras.ORCHESTRA_ATLAS", "Orchestras.ORCHESTRA_DANI" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_HENRY" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 12) {
                    playLegacyOrchestraSound(level, entity, "GUN_LEVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_GREASEGUN" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.8F);
                } else if (elapsed == 11) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_MARESLEG", "Orchestras.ORCHESTRA_MARESLEG_SHORT",
                 "Orchestras.ORCHESTRA_MARESLEG_AKIMBO" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_LEVER_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_FLAREGUN" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 12) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_CARBINE" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_AM180" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 6) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_LAG" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_UZI", "Orchestras.ORCHESTRA_UZI_AKIMBO" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SPAS" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_STAR_F", "Orchestras.ORCHESTRA_STAR_F_AKIMBO" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.9F);
                } else if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 1.1F);
                }
            }
            case "Orchestras.ORCHESTRA_G3" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.8F);
                } else if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_MK108" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_AMAT", "Orchestras.ORCHESTRA_MAS36" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.75F);
                } else if (elapsed == 7) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.5F, 1.0F);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.5F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHREDDER_CYCLE", 0.25F, 1.5F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER_SEXY" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MINIGUN", "Orchestras.ORCHESTRA_MINIGUN_DUAL" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.75F);
                } else if (elapsed == 1) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_SPIN", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_MISSILE_LAUNCHER" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_TESLA" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                } else if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHREDDER_CYCLE", 0.25F, 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_LASER_PISTOL", "Orchestras.ORCHESTRA_LASRIFLE" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.5F);
                }
            }
            case "Orchestras.ORCHESTRA_STG77" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.8F);
                } else if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.9F);
                } else if (elapsed == 40) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.25F, 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_HANGMAN", "Orchestras.ORCHESTRA_LIBERATOR" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_DOUBLE_BARREL" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_ABERRATOR" -> {
                if (elapsed == 1) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.75F);
                } else if (elapsed == 9) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_CHARGE_THROWER" -> {
                if (elapsed == 0 && entity instanceof ServerPlayer player
                        && player.level().getEntity(ChargeThrowerItem.getLastHook(stack)) == null) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.75F);
                }
            }
            default -> {
            }
        }
    }

    private void playLegacyJammedOrchestra(Level level, Entity entity, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        if (legacyAnimation(stack, configIndex) != LEGACY_ANIM_JAMMED) {
            return;
        }
        int elapsed = legacyAnimationTimer(stack, configIndex);
        switch (gun.mode().orchestraName()) {
            case "Orchestras.ORCHESTRA_AM180" -> {
                if (elapsed == 6) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_PEPPERBOX" -> {
                if (elapsed == 28) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.75F);
                } else if (elapsed == 45) {
                    playLegacyOrchestraSound(level, entity, "GUN_DRY_FIRE", 0.6F);
                }
            }
            case "Orchestras.ORCHESTRA_ATLAS", "Orchestras.ORCHESTRA_DANI" -> {
                if (elapsed == 12) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 34) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_HENRY" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.9F);
                } else if (elapsed == 12 || elapsed == 36 || elapsed == 44) {
                    playLegacyOrchestraSound(level, entity, "GUN_LEVER_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_GREASEGUN" -> {
                if (elapsed == 11 || elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_MARESLEG", "Orchestras.ORCHESTRA_MARESLEG_SHORT",
                 "Orchestras.ORCHESTRA_MARESLEG_AKIMBO" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.7F);
                } else if (elapsed == 17 || elapsed == 29) {
                    playLegacyOrchestraSound(level, entity, "GUN_LEVER_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_FLAREGUN" -> {
                if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.8F);
                } else if (elapsed == 29) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_CARBINE" -> {
                if (elapsed == 2 || elapsed == 31) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 0.8F);
                }
            }
            case "Orchestras.ORCHESTRA_LAG" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.5F, 1.6F);
                } else if (elapsed == 36) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_UZI", "Orchestras.ORCHESTRA_UZI_AKIMBO" -> {
                if (elapsed == 17 || elapsed == 31) {
                    playLegacyOrchestraSound(level, entity, "GUN_PISTOL_COCK", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LIBERATOR" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                } else if (elapsed == 12) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_SPAS" -> {
                if (elapsed == 18 || elapsed == 25) {
                    playLegacyOrchestraSound(level, entity, "GUN_WHACK", 1.0F);
                } else if (elapsed == 29) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MISSILE_LAUNCHER" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.9F);
                } else if (elapsed == 27) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_STAR_F", "Orchestras.ORCHESTRA_STAR_F_AKIMBO" -> {
                if (elapsed == 15 || elapsed == 23) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                } else if (elapsed == 19 || elapsed == 27) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.1F);
                }
            }
            case "Orchestras.ORCHESTRA_G3" -> {
                if (elapsed == 16 || elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                } else if (elapsed == 20 || elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_AMAT", "Orchestras.ORCHESTRA_MAS36" -> {
                if (elapsed == 5 || elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.5F, 1.0F);
                } else if (elapsed == 12 || elapsed == 23) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.5F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LASER_PISTOL" -> {
                if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                } else if (elapsed == 15) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.25F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.25F, 1.5F);
                }
            }
            case "Orchestras.ORCHESTRA_LASRIFLE" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 22) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_HANGMAN" -> {
                if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.8F);
                } else if (elapsed == 15) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 0.8F);
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                } else if (elapsed == 25) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                }
            }
            default -> {
            }
        }
    }

    private void playLegacyInspectOrchestra(Level level, LivingEntity entity, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        if (legacyAnimation(stack, configIndex) != LEGACY_ANIM_INSPECT) {
            return;
        }
        int elapsed = legacyAnimationTimer(stack, configIndex);
        // Both source bayonet mods replace INSPECT and return instead of
        // playing the base gun's bolt/magazine inspection sounds.
        if (hasBayonetUpgrade(stack, gun)) {
            if (elapsed == BAYONET_DAMAGE_TIMER && entity instanceof ServerPlayer player) {
                applyLegacyMeleeStrike(player, BAYONET_DAMAGE, "GUN_STAB_A_FUCKER");
            }
            return;
        }
        // SMACK_A_FUCKER itself only starts the animation; the base Hangman
        // orchestra, unlike the other base guns, owns a 10-damage hit at 16.
        if ("Orchestras.ORCHESTRA_HANGMAN".equals(gun.mode().orchestraName())) {
            if (elapsed == 16 && entity instanceof ServerPlayer player) {
                applyLegacyMeleeStrike(player, 10.0F, "GUN_SMACK");
            }
            return;
        }
        switch (gun.mode().orchestraName()) {
            case "Orchestras.ORCHESTRA_M2" -> {
                switch (elapsed) {
                    case 3 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_shift", .5F, .92F);
                    case 16 -> playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", .45F, 1.12F);
                    case 25 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_cover", .38F, 1.15F);
                    case 29 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_shift", .55F, 1.05F);
                    case 42 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_check", .57F, 1);
                    case 56 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_shift", .45F, .85F);
                }
            }
            case "Orchestras.DEBUG_ORCHESTRA", "Orchestras.ORCHESTRA_NOPIP" -> {
                if (elapsed == 3) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 1.0F);
                } else if (elapsed == 16) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_PEPPERBOX" -> {
                if (elapsed == 3) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_SPIN", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_ATLAS", "Orchestras.ORCHESTRA_DANI" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 24) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_GREASEGUN" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.8F);
                } else if (elapsed == 26) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_CARBINE" -> {
                if (elapsed == 6) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_AM180" -> {
                if (elapsed == 6) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 53) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_STG77" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                } else if (elapsed == 11) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 72) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_INSERT", 1.0F);
                } else if (elapsed == 84) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LIBERATOR" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                } else if (elapsed == 4) {
                    int toEject = amountAfterReload(stack, gun.magazine())
                            - magazineCount(stack, gun.magazine());
                    if (toEject > 0) {
                        for (int index = 0; index < toEject; index++) {
                            spawnLegacyCasing(entity, stack, gun, 0.625D, -0.1875D, -0.375D,
                                    -0.12D, 0.18D, 0.0D, 0.01D,
                                    -15.0F * entity.getRandom().nextGaussian() * 7.5F,
                                    entity.getRandom().nextGaussian() * 5.0F, true, 60, 0.5D, 20);
                        }
                        setAmountAfterReload(stack, gun.magazine(), 0);
                    }
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_CONGOLAKE" -> {
                if (elapsed == 9) {
                    playLegacyOrchestraSound(level, entity, "GUN_GRENADE_OPEN", 1.0F);
                } else if (elapsed == 27) {
                    playLegacyOrchestraSound(level, entity, "GUN_GRENADE_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SPAS" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_OPEN", 1.0F);
                } else if (elapsed == 18) {
                    playLegacyOrchestraSound(level, entity, "GUN_SHOTGUN_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_STAR_F", "Orchestras.ORCHESTRA_STAR_F_AKIMBO" -> {
                if (elapsed == 7) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                } else if (elapsed == 30) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.1F);
                }
            }
            case "Orchestras.ORCHESTRA_G3" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 28) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MK108" -> {
                if (elapsed == 9 || elapsed == 14 || elapsed == 19) {
                    playLegacyOrchestraSound(level, entity, "GUN_IMPACT", 0.5F, 1.5F);
                }
            }
            case "Orchestras.ORCHESTRA_AMAT" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.5F, 1.0F);
                } else if (elapsed == 45) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.5F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_MAS36" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.5F, 1.0F);
                } else if (elapsed == 17) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.5F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_REMOVE", 1.0F);
                } else if (elapsed == 28) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_SHREDDER_SEXY" -> {
                if (elapsed == 20 || elapsed == 25 || elapsed == 30 || elapsed == 35) {
                    playLegacyOrchestraSound(level, entity, "PLAYER_GULP", 1.0F);
                } else if (elapsed == 50) {
                    playLegacyOrchestraSound(level, entity, "PLAYER_GROAN", 1.0F);
                } else if (elapsed == 60) {
                    entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 2));
                    entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 2));
                    entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
                }
            }
            case "Orchestras.ORCHESTRA_MINIGUN", "Orchestras.ORCHESTRA_MINIGUN_DUAL" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_SPIN", 0.75F);
                }
            }
            case "Orchestras.ORCHESTRA_MISSILE_LAUNCHER" -> {
                if (elapsed == 0) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_OPEN", 0.9F);
                } else if (elapsed == 27) {
                    playLegacyOrchestraSound(level, entity, "GUN_BOLT_CLOSE", 0.9F);
                }
            }
            case "Orchestras.ORCHESTRA_TESLA" -> {
                if (elapsed == 12) {
                    playLegacyOrchestraSound(level, entity, "BLOCK_PLUSHY", 0.25F, 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_LASRIFLE" -> {
                if (elapsed == 2) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_SMALL_REMOVE", 1.0F);
                } else if (elapsed == 12) {
                    playLegacyOrchestraSound(level, entity, "GUN_MAG_INSERT", 1.0F);
                } else if (elapsed == 20) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_DOUBLE_BARREL" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.75F);
                } else if (elapsed == 19) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.8F);
                }
            }
            default -> {
            }
        }
    }

    private void playLegacyEquipOrchestra(Level level, Entity entity, ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        if (legacyAnimation(stack, configIndex) != LEGACY_ANIM_EQUIP) {
            return;
        }
        int elapsed = legacyAnimationTimer(stack, configIndex);
        switch (gun.mode().orchestraName()) {
            case "Orchestras.ORCHESTRA_GREASEGUN" -> {
                if (elapsed == 5) {
                    playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", 1.0F);
                }
            }
            case "Orchestras.ORCHESTRA_UZI", "Orchestras.ORCHESTRA_UZI_AKIMBO" -> {
                if (elapsed == 8) {
                    playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_AMAT" -> {
                if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_COCK", 0.5F, 1.25F);
                } else if (elapsed == 15) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 0.5F, 1.25F);
                }
            }
            case "Orchestras.ORCHESTRA_M2" -> {
                switch (elapsed) {
                    case 0 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_equip", .83F, 1);
                    case 8 -> playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", .55F, .87F);
                    case 16 -> playLegacyOrchestraSound(level, entity, "hbm:weapon.reload.m2_bipod", .84F, 1);
                }
            }
            case "Orchestras.ORCHESTRA_MAS36" -> {
                if (elapsed == 10) {
                    playLegacyOrchestraSound(level, entity, "GUN_LATCH_OPEN", 1.0F);
                } else if (elapsed == 18) {
                    playLegacyOrchestraSound(level, entity, "GUN_REVOLVER_CLOSE", 1.0F);
                }
            }
            default -> {
            }
        }
    }

    protected void playLegacyAnimation(ItemStack stack, int configIndex, int animation) {
        CompoundTag tag = stack.getOrCreateTag();
        if (gunConfig == LegacySednaGunConfigs.GUN_M2) {
            tag.remove(M2_INSPECT_STOP);
            // Remote hands receive the stack after consumption, including ammo-conserving shots.
            if (animation == LEGACY_ANIM_CYCLE) tag.putInt("m2FeedStart", tag.getInt("magcount0"));
        }
        tag.putInt(KEY_LAST_ANIM + configIndex, animation);
        tag.putInt(KEY_ANIM_TIMER + configIndex, 0);
        tag.putLong(KEY_ANIM_SEQUENCE + configIndex, tag.getLong(KEY_ANIM_SEQUENCE + configIndex) + 1L);
    }

    protected void playLegacyAnimationImmediate(ServerPlayer player, ItemStack stack, int configIndex, int animation) {
        playLegacyAnimation(stack, configIndex, animation);
        ModMessages.sendLegacyItemAnimation(player, animation, 0, configIndex);
        // Keep the tick-level de-duplication snapshot in step with the
        // immediate packet, otherwise the next inventory tick retransmits the
        // last round unnecessarily.
        LEGACY_CLIENT_ANIMATION_SYNC.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>())
                .put(configIndex, new ClientAnimationSyncState(this, player.getInventory().selected,
                        animation, legacyAnimationTimer(stack, configIndex),
                        stack.getTag() == null ? 0L : stack.getTag().getLong(KEY_ANIM_SEQUENCE + configIndex)));
    }

    protected int legacyAnimation(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getTag();
        return tag == null ? LEGACY_ANIM_CYCLE : tag.getInt(KEY_LAST_ANIM + configIndex);
    }

    protected int legacyAnimationTimer(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(KEY_ANIM_TIMER + configIndex);
    }

    private void incrementLegacyAnimationTimer(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getOrCreateTag();
        int elapsed = tag.getInt(KEY_ANIM_TIMER + configIndex) + 1;
        tag.putInt(KEY_ANIM_TIMER + configIndex, elapsed);
        if (gunConfig == LegacySednaGunConfigs.GUN_M2
                && elapsed == LegacySednaGunConfigs.M2_INSPECT_TICKS + LegacySednaGunConfigs.M2_INSPECT_RETURN_TICKS)
            tag.remove(M2_INSPECT_STOP);
    }

    private void decideStandardState(ServerPlayer player, ItemStack stack, GunParts gun,
            SednaGunConfig.GunState lastState) {
        int configIndex = gun.mode().configIndex();
        if (lastState == SednaGunConfig.GunState.DRAWING) {
            setGunState(stack, configIndex, SednaGunConfig.GunState.IDLE);
            setTimer(stack, configIndex, 0);
            return;
        }
        if (lastState == SednaGunConfig.GunState.JAMMED) {
            setGunState(stack, configIndex, SednaGunConfig.GunState.IDLE);
            setTimer(stack, configIndex, 0);
            return;
        }
        if (lastState == SednaGunConfig.GunState.RELOADING) {
            finishReloadCycle(player, stack, gun);
            if (isDebugDecider(gun)) {
                partsForReceiver(stack, configIndex, 1).ifPresent(second -> finishReloadCycle(player, stack, second));
            }
            return;
        }
        if (lastState == SednaGunConfig.GunState.COOLDOWN) {
            finishCooldown(player, stack, gun);
            if (isDebugDecider(gun)) {
                partsForReceiver(stack, configIndex, 1).ifPresent(second -> finishCooldown(player, stack, second));
            }
        }
    }

    private void finishReloadCycle(ServerPlayer player, ItemStack stack, GunParts gun) {
        SednaMagazineConfig magazine = gun.magazine();
        tryReload(stack, player, magazine);
        boolean cancel = reloadCancel(stack);
        if (!cancel && canReload(player, stack, magazine)) {
            playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_RELOAD_CYCLE);
            setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.RELOADING);
            setTimer(stack, gun.mode().configIndex(), gun.receiver().reloadCycleDuration());
        } else {
            if (jamChance(stack, gun) > player.getRandom().nextFloat()) {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_JAMMED);
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.JAMMED);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().jamDuration());
            } else {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_RELOAD_END);
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.DRAWING);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().reloadEndDuration()
                        + (amountBeforeReload(stack, magazine) <= 0
                        ? gun.receiver().reloadCockOnEmptyPost()
                        : 0));
            }
            setReloadCancel(stack, false);
        }
        setAmountAfterReload(stack, magazine, magazineCount(stack, magazine));
    }

    private void finishCooldown(ServerPlayer player, ItemStack stack, GunParts gun) {
        boolean refireHeld = shouldAutoRefire(player, stack, gun);
        if (gun.receiver().refireOnHold() && refireHeld) {
            LoadedRound round = getLoadedRound(player, stack, gun.magazine()).orElse(null);
            if (round != null && canFireRound(player, stack, gun)) {
                fire(player.level(), player, stack, gun, round);
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.COOLDOWN);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterFire());
            } else if (gun.receiver().doesDryFireAfterAuto()) {
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE_DRY);
                setGunState(stack, gun.mode().configIndex(), gun.receiver().refireAfterDry()
                        ? SednaGunConfig.GunState.COOLDOWN
                        : SednaGunConfig.GunState.DRAWING);
                setTimer(stack, gun.mode().configIndex(), gun.receiver().delayAfterDryFire());
            } else {
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.IDLE);
                setTimer(stack, gun.mode().configIndex(), 0);
            }
        } else if (gun.receiver().reloadOnEmpty() && magazineCount(stack, gun.magazine()) <= 0) {
            setAiming(stack, false);
            if (canReload(player, stack, gun.magazine())) {
                int loaded = magazineCount(stack, gun.magazine());
                setAmountBeforeReload(stack, gun.magazine(), loaded);
                playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_RELOAD);
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.RELOADING);
                setTimer(stack, gun.mode().configIndex(), reloadBeginTicks(gun, loaded));
            } else {
                setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.IDLE);
                setTimer(stack, gun.mode().configIndex(), 0);
            }
        } else {
            setGunState(stack, gun.mode().configIndex(), SednaGunConfig.GunState.IDLE);
            setTimer(stack, gun.mode().configIndex(), 0);
        }
    }

    private boolean shouldAutoRefire(ServerPlayer player, ItemStack stack, GunParts gun) {
        String decider = gun.mode().deciderName();
        boolean modeAllowsAuto = gunMode(stack, gun.mode().configIndex()) == 0;
        if ("XFactory556mm.LAMBDA_STG77_DECIDER".equals(decider)) {
            return HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_SECONDARY);
        }
        if ("GunFactory.LAMBDA_DEBUG_DECIDER".equals(decider)) {
            return modeAllowsAuto && (gun.receiver().receiverIndex() == 0
                    ? HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_PRIMARY)
                    : HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_SECONDARY));
        }
        if ("XFactory9mm.LAMBDA_SECOND_UZI".equals(decider)
                || "XFactory762mm.LAMBDA_SECOND_MINIGUN".equals(decider)) {
            return modeAllowsAuto && HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_SECONDARY);
        }
        return modeAllowsAuto && HbmServerKeybinds.isPressed(player, HbmKeybind.GUN_PRIMARY);
    }

    private static boolean isDebugDecider(GunParts gun) {
        return "GunFactory.LAMBDA_DEBUG_DECIDER".equals(gun.mode().deciderName());
    }

    @Nullable
    protected BulletProjectileEntity createBullet(Level level, Player player, ItemStack stack, GunParts gun,
            BulletConfig config, SednaReceiverConfig receiver, float overrideDamage) {
        SednaReceiverConfig.Offset offset = isAiming(stack)
                ? receiver.projectileOffsetScoped() : receiver.projectileOffset();
        return createBullet(level, player, stack, gun, config, receiver, overrideDamage, offset,
                spread(player, stack, config, gun));
    }

    protected BulletProjectileEntity createBullet(Level level, Player player, ItemStack stack, GunParts gun,
            BulletConfig config, SednaReceiverConfig receiver, float overrideDamage,
            SednaReceiverConfig.Offset offset, float spread) {
        BulletLaunchUtil.LaunchPlan plan = launchPlan(player, config, offset, spread);
        if (!plan.valid()) {
            return null;
        }
        return BulletProjectileEntity.fromLaunchPlan(level, plan, player, overrideDamage)
                .withBeamEmitter(stack.getItem(), gun.mode().configIndex());
    }

    protected BulletLaunchUtil.LaunchPlan launchPlan(Player player, ItemStack stack, BulletConfig config,
            GunParts gun) {
        SednaReceiverConfig receiver = gun.receiver();
        SednaReceiverConfig.Offset offset = isAiming(stack)
                ? receiver.projectileOffsetScoped()
                : receiver.projectileOffset();
        return launchPlan(player, config, offset, spread(player, stack, config, gun));
    }

    protected BulletLaunchUtil.LaunchPlan launchPlan(Player player, BulletConfig config,
            SednaReceiverConfig.Offset offset, float spread) {
        if (config.plink() == com.hbm.ntm.bullet.BulletPlink.ENERGY) {
            return BulletLaunchUtil.sednaBeamLaunchPlan(config,
                    new Vec3(player.getX(), player.getY() + player.getEyeHeight(), player.getZ()),
                    player.getYRot(), player.getXRot(), spread, mainHandSide(player, offset.side()),
                    offset.up(), offset.forward(), net.minecraft.util.RandomSource.create());
        }
        return BulletLaunchUtil.sednaBulletLaunchPlan(config,
                new Vec3(player.getX(), player.getY() + player.getEyeHeight(), player.getZ()),
                player.getYRot(), player.getXRot(), spread, mainHandSide(player, offset.side()),
                offset.up(), offset.forward(), net.minecraft.util.RandomSource.create());
    }

    /** Modern main-arm bridge for the source right-hand local coordinate system. */
    private static double mainHandSide(LivingEntity shooter, double side) {
        return shooter.getMainArm() == HumanoidArm.LEFT ? -side : side;
    }

    protected float spread(Player player, ItemStack stack, BulletConfig config, GunParts gun) {
        return spread(player, stack, config, gun, isAiming(stack));
    }

    protected float spread(Player player, ItemStack stack, BulletConfig config, GunParts gun, boolean aimed) {
        SednaReceiverConfig receiver = gun.receiver();
        float spread = config.spread() * receiver.spreadAmmoMultiplier() + receiver.spreadInnate();
        if (!(stack.getItem() instanceof SednaGunItem) || !aimed) {
            spread += receiver.spreadHipfire();
        }
        if (shouldApplyWear(gun)) {
            spread += legacyStandardWearSpread(stack, gun.mode().durability(), gun.mode().configIndex())
                    * receiver.spreadDurability();
        }
        return spread;
    }

    protected float standardFireDamage(ItemStack stack, GunParts gun, BulletConfig config, int projectiles) {
        float wearDamage = shouldApplyWear(gun)
                ? legacyStandardWearDamage(stack, gun.mode().durability(), gun.mode().configIndex())
                : 1.0F;
        return SednaDamageScaling.projectileDamage(gun.receiver().baseDamage(), config.damageMin(), projectiles)
                * wearDamage;
    }

    protected int legacyProjectileCount(BulletConfig config, GunParts gun, net.minecraft.util.RandomSource random) {
        int projectiles = config.bulletsMin();
        if (config.bulletsMax() > projectiles) {
            projectiles += random.nextInt(config.bulletsMax() - projectiles + 1);
        }
        return (int) (projectiles * gun.receiver().splitProjectiles());
    }

    protected float legacyStandardWearDamage(ItemStack stack, float durability, int configIndex) {
        float percent = wear(stack, configIndex) / durability;
        if (percent < 0.75F) {
            return 1.0F;
        }
        return 1.0F - (percent - 0.75F) * 2.0F;
    }

    protected float legacyStandardWearSpread(ItemStack stack, float durability, int configIndex) {
        float percent = wear(stack, configIndex) / durability;
        if (percent < 0.5F) {
            return 0.0F;
        }
        return (percent - 0.5F) * 2.0F;
    }

    protected void playFireSound(Level level, Player player, SednaReceiverConfig receiver) {
        playFireSound(level, player, receiver, 1.0F);
    }

    protected void playFireSound(Level level, Player player, SednaReceiverConfig receiver, float pitchMultiplier) {
        if (receiver.fireSoundName().isEmpty()) {
            return;
        }
        SoundEvent sound = receiver.fireSoundLocation()
                .map(ForgeRegistries.SOUND_EVENTS::getValue)
                .orElse(null);
        if (sound == null) {
            sound = LegacySoundIds.resolveEvent(receiver.fireSoundName());
        }
        if (sound == null) {
            LegacySoundPlayer.playLegacyShotgunShoot(player,
                    receiver.fireVolume(), receiver.firePitch() * pitchMultiplier);
            return;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS,
                receiver.fireVolume(), receiver.firePitch() * pitchMultiplier);
    }

    public static boolean tryReload(ItemStack gunStack, Player player, SednaMagazineConfig magazine) {
        Optional<RuntimeAmmo> ammo = findReloadAmmo(player, gunStack, magazine);
        if (ammo.isEmpty()) {
            return false;
        }

        int capacity = Math.max(1, magazine.capacity());
        int before = magazineCount(gunStack, magazine);
        if (before >= capacity) {
            return false;
        }
        int loadLimit = switch (magazine.kind()) {
            case SINGLE_RELOAD -> 1;
            case FULL_RELOAD -> capacity;
            default -> 1;
        };
        BulletConfig config = ammo.get().config();
        int ammoReloadCount = Math.max(1, config.ammoCount());
        int wantedItems = Mth.ceil((double) (capacity - before) / (double) ammoReloadCount);
        int itemsToLoad = Math.min(wantedItems, loadLimit);
        itemsToLoad = consumeReloadAmmoItems(player, magazine, config, itemsToLoad);
        if (itemsToLoad <= 0) {
            return false;
        }

        int loaded = Math.min(capacity - before, itemsToLoad * ammoReloadCount);
        int after = before + loaded;
        CompoundTag tag = gunStack.getOrCreateTag();
        tag.putString(magazine.nbtTypeKey(), config.legacyName());
        tag.putInt(magazine.nbtCountKey(), after);
        tag.putInt(magazine.nbtAfterReloadKey(), after);
        return true;
    }

    private static int consumeReloadAmmoItems(Player player, SednaMagazineConfig magazine, BulletConfig config, int amount) {
        int consumed = 0;
        while (consumed < amount) {
            Optional<RuntimeAmmo> source = findAmmoSource(player, List.of(config), magazine);
            if (source.isEmpty()) {
                break;
            }
            int toConsume = Math.min(amount - consumed, source.get().availableItemCount());
            if (toConsume <= 0) {
                break;
            }
            source.get().consumeItems(toConsume);
            consumed += toConsume;
        }
        return consumed;
    }

    private static Optional<RuntimeAmmo> findReloadAmmo(Player player, ItemStack gunStack, SednaMagazineConfig magazine) {
        List<BulletConfig> accepted = reloadRuntimeConfigs(gunStack, magazine);
        if (accepted.isEmpty()) {
            return Optional.empty();
        }
        return findAmmoSource(player, accepted, magazine);
    }

    protected Optional<LoadedRound> getLoadedRound(Player player, ItemStack stack, SednaMagazineConfig magazine) {
        return loadedRound(player, stack, magazine);
    }

    /** Inventory and stored magazines also feed externally mounted Sedna weapons. */
    public static Optional<LoadedRound> loadedRound(Player player, ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
            return accepted.isEmpty()
                    ? Optional.empty()
                    : Optional.of(new LoadedRound(accepted.get(0), Integer.MAX_VALUE));
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT) {
            Optional<RuntimeAmmo> ammo = findBeltAmmo(player, magazine);
            ammo.ifPresent(runtimeAmmo -> stack.getOrCreateTag().putString(magazine.nbtTypeKey(),
                    runtimeAmmo.config().legacyName()));
            return ammo.map(runtimeAmmo -> new LoadedRound(runtimeAmmo.config(),
                    beltAmmoCount(player, runtimeAmmo.config())));
        }
        int count = magazineCount(stack, magazine);
        if (count <= 0) {
            return Optional.empty();
        }
        CompoundTag tag = stack.getTag();
        String legacyName = tag == null ? "" : tag.getString(magazine.nbtTypeKey());
        Optional<BulletConfig> stored = LegacySednaRuntimeBulletConfigs.byName(legacyName);
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (stored.isPresent() && accepted.contains(stored.get())) {
            return Optional.of(new LoadedRound(stored.get(), count));
        }
        return accepted.isEmpty() ? Optional.empty() : Optional.of(new LoadedRound(accepted.get(0), count));
    }

    protected static int magazineCount(ItemStack stack, SednaMagazineConfig magazine) {
        CompoundTag tag = stack.getTag();
        return tag == null || magazine.nbtCountKey().isEmpty() ? 0 : tag.getInt(magazine.nbtCountKey());
    }

    protected static void setMagazineCount(ItemStack stack, SednaMagazineConfig magazine, int count) {
        stack.getOrCreateTag().putInt(magazine.nbtCountKey(), Math.max(0, count));
    }

    /**
     * Shared 1.7.10 magazine-consumption contract.  Specialized Sedna weapons
     * with a source-backed belt operation (for example Tau spinup) must use
     * this rather than shrinking their inventory source directly, so the
     * Trenchmaster, ammo-bag and casing-bag rules remain identical.
     */
    protected void consumeRound(Player player, ItemStack gunStack, SednaMagazineConfig magazine, BulletConfig config) {
        consumeRounds(player, gunStack, magazine, config, 1);
    }

    public static void consumeRounds(Player player, ItemStack gunStack, SednaMagazineConfig magazine,
                                     BulletConfig config, int amount) {
        if (magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            return;
        }
        if (magazine.affectedByTrenchmaster() && !TrenchmasterArmorItem.shouldUseUpTrenchmasterAmmo(player)) {
            return;
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT) {
            // One Trenchmaster roll for the entire burst, even if it crosses two inventory slots.
            for (int i = 0; i < amount && consumeBeltAmmo(player, magazine, config); i++) {
                handleCasingBag(player, config, 1);
            }
        } else {
            setMagazineCount(gunStack, magazine, Math.max(0, magazineCount(gunStack, magazine) - amount));
            handleCasingBag(player, config, amount);
        }
    }

    protected static Optional<RuntimeAmmo> findBeltAmmo(Player player, SednaMagazineConfig magazine) {
        return Optional.ofNullable(findBeltAmmoOrNull(player, magazine));
    }

    private static RuntimeAmmo findBeltAmmoOrNull(Player player, SednaMagazineConfig magazine) {
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (accepted.isEmpty()) {
            return null;
        }
        return findAmmoSourceOrNull(player, accepted, magazine);
    }

    private static ItemStack hudIconStack(ItemStack stack, Player player, SednaMagazineConfig magazine) {
        return hudIconStack(stack, magazine, hudBulletConfigOrNull(stack, player, magazine));
    }

    private static ItemStack hudIconStack(ItemStack stack, SednaMagazineConfig magazine, BulletConfig bulletConfig) {
        if (magazine.kind() == SednaMagazineConfig.Kind.FLUID) {
            int fluidId = stack.hasTag() ? stack.getTag().getInt(magazine.nbtTypeKey()) : 0;
            return FluidIconItem.make(HbmFluids.fromId(fluidId), 0);
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.LIQUID_ENGINE) {
            String fluidName = magazine.acceptedFluidNames().isEmpty() ? "" : magazine.acceptedFluidNames().get(0);
            return FluidIconItem.make(HbmFluids.fromName(fluidName), 0);
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.ELECTRIC_ENGINE) {
            return new ItemStack(ModItems.BATTERY_CREATIVE.get());
        }
        if (bulletConfig == null) {
            return ItemStack.EMPTY;
        }
        Item item = ForgeRegistries.ITEMS.getValue(bulletConfig.ammo().itemId());
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    public record MagazineDisplay(ItemStack icon, int amount, String text) {}

    public static MagazineDisplay magazineDisplay(ItemStack stack, Player player, SednaMagazineConfig magazine) {
        BulletConfig config = hudBulletConfigOrNull(stack, player, magazine);
        int count = switch (magazine.kind()) {
            case BELT -> config == null ? 0 : beltAmmoCount(player, config);
            case INFINITE -> 9999;
            default -> magazineCount(stack, magazine);
        };
        return new MagazineDisplay(hudIconStack(stack, magazine, config), count, hudAmmoText(magazine, count));
    }

    private static String hudAmmoText(ItemStack stack, Player player, SednaMagazineConfig magazine) {
        int amount = magazine.kind() == SednaMagazineConfig.Kind.BELT
                ? hudBulletConfig(stack, player, magazine).map(config -> beltAmmoCount(player, config)).orElse(0)
                : magazine.kind() == SednaMagazineConfig.Kind.INFINITE ? 9999 : magazineCount(stack, magazine);
        return hudAmmoText(magazine, amount);
    }

    private static String hudAmmoText(SednaMagazineConfig magazine, int amount) {
        return switch (magazine.hudStyle()) {
            case ROUNDS_WITH_CAPACITY -> amount + " / " + magazine.capacity();
            case BELT_COUNT -> "x" + amount;
            case INFINITE -> "\u221e";
            case FLUID_AMOUNT_ONLY -> amount + "mB";
            case ENGINE_FLUID_WITH_CAPACITY -> amount + "/" + magazine.capacity() + "mB";
            case ENGINE_ENERGY_WITH_CAPACITY -> shortNumber(amount) + "/" + shortNumber(magazine.capacity()) + "HE";
        };
    }

    private SednaMagazineConfig legacyHudMagazine(ItemStack stack, SednaGunConfig.GunModeConfig mode,
            int receiverIndex) {
        for (SednaReceiverConfig receiver : mode.receivers()) {
            if (receiver.receiverIndex() != receiverIndex) {
                continue;
            }
            SednaMagazineConfig magazine = receiver.magazineOrNull();
            if (magazine == null) {
                return null;
            }
            return stack.isEmpty()
                    ? magazine
                    : SednaWeaponModEvaluator.effectiveMagazine(stack, gunConfig.legacyName(),
                            mode.configIndex(), magazine);
        }
        return null;
    }

    private static Optional<BulletConfig> hudBulletConfig(ItemStack stack, Player player, SednaMagazineConfig magazine) {
        return Optional.ofNullable(hudBulletConfigOrNull(stack, player, magazine));
    }

    private static BulletConfig hudBulletConfigOrNull(ItemStack stack, Player player, SednaMagazineConfig magazine) {
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT && player != null) {
            RuntimeAmmo ammo = findBeltAmmoOrNull(player, magazine);
            if (ammo != null) {
                return ammo.config();
            }
            // MagazineBelt.getFirstConfig keeps the cached/default accepted
            // type visible even when no matching ammo remains in inventory.
        }
        if (magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
            return accepted.isEmpty() ? null : accepted.get(0);
        }
        CompoundTag tag = stack.getTag();
        String legacyName = tag == null ? "" : tag.getString(magazine.nbtTypeKey());
        Optional<BulletConfig> stored = LegacySednaRuntimeBulletConfigs.byName(legacyName);
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (stored.isPresent() && accepted.contains(stored.get())) {
            return stored.get();
        }
        return accepted.isEmpty() ? null : accepted.get(0);
    }

    private static boolean isDurabilityHudComponent(String componentName) {
        return LegacySednaGunConfigs.HUD_COMPONENT_DURABILITY.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_DURABILITY_MIRROR.equals(componentName);
    }

    private static boolean isAmmoHudComponent(String componentName) {
        return LegacySednaGunConfigs.HUD_COMPONENT_AMMO.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_MIRROR.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_NOCOUNTER.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_SECOND.equals(componentName);
    }

    private static int hudComponentHeight(String componentName) {
        if (isAmmoHudComponent(componentName)) {
            return 17;
        }
        if (isDurabilityHudComponent(componentName)) {
            return 5;
        }
        return 0;
    }

    private static String shortNumber(long value) {
        double result;
        String suffix;
        long abs = Math.abs(value);
        if (abs >= 1_000_000_000_000_000_000L) {
            result = value / 1_000_000_000_000_000_000.0D;
            suffix = "E";
        } else if (abs >= 1_000_000_000_000_000L) {
            result = value / 1_000_000_000_000_000.0D;
            suffix = "P";
        } else if (abs >= 1_000_000_000_000L) {
            result = value / 1_000_000_000_000.0D;
            suffix = "T";
        } else if (abs >= 1_000_000_000L) {
            result = value / 1_000_000_000.0D;
            suffix = "G";
        } else if (abs >= 1_000_000L) {
            result = value / 1_000_000.0D;
            suffix = "M";
        } else if (abs >= 1_000L) {
            result = value / 1_000.0D;
            suffix = "k";
        } else {
            return Long.toString(value);
        }
        double rounded = result <= -100.0D
                ? Math.round(result * 10.0D) / 10.0D
                : Math.round(result * 100.0D) / 100.0D;
        return rounded + suffix;
    }

    private static int beltAmmoCount(Player player, BulletConfig config) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (matchesAmmo(stack, config)) {
                count += stack.getCount();
            } else if (stack.is(ModItems.AMMO_BAG.get()) || stack.is(ModItems.AMMO_BAG_INFINITE.get())) {
                NonNullList<ItemStack> slots = HbmItemStackUtil.readStacksFromNbt(stack, AmmoBagItem.SLOT_COUNT);
                for (ItemStack slot : slots) {
                    if (matchesAmmo(slot, config)) {
                        if (stack.is(ModItems.AMMO_BAG_INFINITE.get())) {
                            return 9_999;
                        }
                        count += slot.getCount();
                    }
                }
            }
        }
        return count;
    }

    private static boolean consumeBeltAmmo(Player player, SednaMagazineConfig magazine, BulletConfig config) {
        Optional<RuntimeAmmo> source = findAmmoSource(player, List.of(config), magazine);
        if (source.isEmpty()) {
            return false;
        }
        source.get().consumeItems(1);
        return true;
    }

    private static void handleCasingBag(Player player, BulletConfig config, int shotsFired) {
        CasingBagItem.collect(player, config, shotsFired);
    }

    protected void addWear(ItemStack stack, int configIndex, float wear) {
        if (wear <= 0) {
            return;
        }
        String key = KEY_WEAR + configIndex;
        CompoundTag tag = stack.getOrCreateTag();
        tag.putFloat(key, tag.getFloat(key) + wear);
    }

    protected void addWearClamped(ItemStack stack, int configIndex, float wear, float durability) {
        if (wear <= 0) {
            return;
        }
        String key = KEY_WEAR + configIndex;
        CompoundTag tag = stack.getOrCreateTag();
        float next = tag.getFloat(key) + wear;
        tag.putFloat(key, durability > 0.0F ? Math.min(next, durability) : next);
    }

    protected float wear(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0.0F : tag.getFloat(KEY_WEAR + configIndex);
    }

    public boolean repairLegacyWearQuarter(ItemStack stack) {
        boolean repaired = false;
        for (SednaGunConfig.GunModeConfig mode : gunConfig.configs()) {
            SednaGunConfig.GunModeConfig effectiveMode = SednaWeaponModEvaluator.effectiveMode(stack,
                    gunConfig.legacyName(), mode);
            float maxDurability = effectiveMode.durability();
            if (maxDurability <= 0.0F) {
                continue;
            }
            int configIndex = mode.configIndex();
            float currentWear = Math.min(wear(stack, configIndex), maxDurability);
            if (currentWear > 0.0F) {
                stack.getOrCreateTag().putFloat(KEY_WEAR + configIndex,
                        Math.max(0.0F, wear(stack, configIndex) - maxDurability * 0.25F));
                repaired = true;
            }
        }
        return repaired;
    }

    private int gunMode(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(KEY_MODE + configIndex);
    }

    private void setGunMode(ItemStack stack, int configIndex, int mode) {
        stack.getOrCreateTag().putInt(KEY_MODE + configIndex, mode);
    }

    private float jamChance(ItemStack stack, GunParts gun) {
        if (gun.mode().durability() <= 0.0F) {
            return 0.0F;
        }
        float percent = wear(stack, gun.mode().configIndex()) / gun.mode().durability();
        if (percent < 0.66F) {
            return 0.0F;
        }
        return Math.min((percent - 0.66F) * 4.0F, 1.0F);
    }

    private boolean canReload(Player player, ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() == SednaMagazineConfig.Kind.BELT
                || magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            return false;
        }
        return magazineCount(stack, magazine) < Math.max(1, magazine.capacity())
                && findReloadAmmo(player, stack, magazine).isPresent();
    }

    private int amountBeforeReload(ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            return 9999;
        }
        CompoundTag tag = stack.getTag();
        return tag == null || magazine.nbtBeforeReloadKey().isEmpty() ? 0 : tag.getInt(magazine.nbtBeforeReloadKey());
    }

    private void setAmountBeforeReload(ItemStack stack, SednaMagazineConfig magazine, int count) {
        if (!magazine.nbtBeforeReloadKey().isEmpty()) {
            stack.getOrCreateTag().putInt(magazine.nbtBeforeReloadKey(), Math.max(0, count));
        }
    }

    private void setAmountAfterReload(ItemStack stack, SednaMagazineConfig magazine, int count) {
        if (!magazine.nbtAfterReloadKey().isEmpty()) {
            stack.getOrCreateTag().putInt(magazine.nbtAfterReloadKey(), Math.max(0, count));
        }
    }

    private int amountAfterReload(ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() == SednaMagazineConfig.Kind.INFINITE) {
            return 9999;
        }
        CompoundTag tag = stack.getTag();
        return tag == null || magazine.nbtAfterReloadKey().isEmpty() ? 0 : tag.getInt(magazine.nbtAfterReloadKey());
    }

    protected int timer(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(KEY_TIMER + configIndex);
    }

    protected void setTimer(ItemStack stack, int configIndex, int timer) {
        stack.getOrCreateTag().putInt(KEY_TIMER + configIndex, Math.max(0, timer));
    }

    protected SednaGunConfig.GunState gunState(ItemStack stack, int configIndex) {
        CompoundTag tag = stack.getTag();
        int ordinal = tag == null ? 0 : tag.getByte(KEY_STATE + configIndex);
        SednaGunConfig.GunState[] values = SednaGunConfig.GunState.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : SednaGunConfig.GunState.DRAWING;
    }

    protected void setGunState(ItemStack stack, int configIndex, SednaGunConfig.GunState state) {
        stack.getOrCreateTag().putByte(KEY_STATE + configIndex, (byte) state.ordinal());
    }

    private boolean reloadCancel(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(KEY_CANCEL_RELOAD);
    }

    private void setReloadCancel(ItemStack stack, boolean cancel) {
        stack.getOrCreateTag().putBoolean(KEY_CANCEL_RELOAD, cancel);
    }

    private boolean equipped(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(KEY_EQUIPPED);
    }

    private void setEquipped(ItemStack stack, boolean equipped) {
        stack.getOrCreateTag().putBoolean(KEY_EQUIPPED, equipped);
    }

    private void handleEquipped(ItemStack stack) {
        if (!equipped(stack)) {
            for (GunParts gun : allModeParts(stack)) {
                int configIndex = gun.mode().configIndex();
                handleEdgeKey(stack, KEY_PRIMARY, configIndex, false);
                handleEdgeKey(stack, KEY_SECONDARY, configIndex, false);
                handleEdgeKey(stack, KEY_TERTIARY, configIndex, false);
                handleEdgeKey(stack, KEY_RELOAD, configIndex, false);
                if (legacyAnimation(stack, configIndex) != LEGACY_ANIM_EQUIP
                        || legacyAnimationTimer(stack, configIndex) >= 5) {
                    playLegacyAnimation(stack, configIndex, LEGACY_ANIM_EQUIP);
                }
                if (gunState(stack, configIndex) == SednaGunConfig.GunState.DRAWING
                        && timer(stack, configIndex) == 0) {
                    setTimer(stack, configIndex, gun.mode().drawDuration());
                }
            }
        }
        setEquipped(stack, true);
    }

    private void resetUnequippedState(ItemStack stack) {
        if (gunConfig == LegacySednaGunConfigs.GUN_M2 && stack.hasTag()) {
            stack.getTag().remove(M2_SIGHT);
            stack.getTag().remove(M2_LOWERING);
            stack.getTag().remove(M2_INSPECT_STOP);
        }
        for (GunParts gun : allModeParts(stack)) {
            int configIndex = gun.mode().configIndex();
            if (gunState(stack, configIndex) != SednaGunConfig.GunState.JAMMED) {
                setGunState(stack, configIndex, SednaGunConfig.GunState.DRAWING);
                setTimer(stack, configIndex, gun.mode().drawDuration());
            }
            setAiming(stack, false);
            setReloadCancel(stack, false);
            setEquipped(stack, false);
            // ItemGunBaseNT's unselected branch sets the last animation only; it does not trigger one.
            stack.getOrCreateTag().putInt(KEY_LAST_ANIM + configIndex, LEGACY_ANIM_CYCLE);
        }
    }

    protected boolean isAiming(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(KEY_AIMING);
    }

    protected void setAiming(ItemStack stack, boolean aiming) {
        stack.getOrCreateTag().putBoolean(KEY_AIMING, aiming);
    }

    protected boolean handleEdgeKey(ItemStack stack, String key, int index, boolean pressed) {
        boolean previous = keyState(stack, key, index);
        if (previous == pressed) {
            return false;
        }
        stack.getOrCreateTag().putBoolean(key + index, pressed);
        return true;
    }

    private boolean keyState(ItemStack stack, String key, int index) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(key + index);
    }

    private boolean hasBayonetUpgrade(ItemStack stack, GunParts gun) {
        int configIndex = gun.mode().configIndex();
        return (gunConfig.legacyName().equals("gun_mas36")
                && SednaWeaponModEvaluator.hasUpgrade(stack, configIndex, SednaWeaponModEvaluator.ID_MAS_BAYONET))
                || (gunConfig.legacyName().equals("gun_carbine")
                && SednaWeaponModEvaluator.hasUpgrade(stack, configIndex,
                SednaWeaponModEvaluator.ID_CARBINE_BAYONET));
    }

    private void clearReleasedKeyStates(ServerPlayer player, ItemStack stack, int configIndex) {
        clearReleasedKeyState(player, stack, configIndex, HbmKeybind.GUN_PRIMARY, KEY_PRIMARY);
        clearReleasedKeyState(player, stack, configIndex, HbmKeybind.GUN_SECONDARY, KEY_SECONDARY);
        clearReleasedKeyState(player, stack, configIndex, HbmKeybind.GUN_TERTIARY, KEY_TERTIARY);
        clearReleasedKeyState(player, stack, configIndex, HbmKeybind.RELOAD, KEY_RELOAD);
    }

    private void clearReleasedKeyState(ServerPlayer player, ItemStack stack, int configIndex, HbmKeybind keybind,
            String key) {
        if (!HbmServerKeybinds.isPressed(player, keybind) && keyState(stack, key, configIndex)) {
            stack.getOrCreateTag().putBoolean(key + configIndex, false);
        }
    }

    protected static List<BulletConfig> acceptedRuntimeConfigs(SednaMagazineConfig magazine) {
        return magazine.acceptedBulletConfigNames().stream()
                .map(LegacySednaRuntimeBulletConfigs::byName)
                .flatMap(Optional::stream)
                .toList();
    }

    private static List<BulletConfig> reloadRuntimeConfigs(ItemStack gunStack, SednaMagazineConfig magazine) {
        List<BulletConfig> accepted = acceptedRuntimeConfigs(magazine);
        if (accepted.isEmpty() || magazineCount(gunStack, magazine) <= 0) {
            return accepted;
        }
        CompoundTag tag = gunStack.getTag();
        String legacyName = tag == null ? "" : tag.getString(magazine.nbtTypeKey());
        Optional<BulletConfig> stored = LegacySednaRuntimeBulletConfigs.byName(legacyName);
        if (stored.isPresent() && accepted.contains(stored.get())) {
            return List.of(stored.get());
        }
        return List.of(accepted.get(0));
    }

    private static Optional<RuntimeAmmo> findAmmoSource(Player player, List<BulletConfig> accepted,
            SednaMagazineConfig magazine) {
        return Optional.ofNullable(findAmmoSourceOrNull(player, accepted, magazine));
    }

    private static RuntimeAmmo findAmmoSourceOrNull(Player player, List<BulletConfig> accepted,
            SednaMagazineConfig magazine) {
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (stack.isEmpty()) {
                continue;
            }
            BulletConfig direct = firstMatchingAmmoOrNull(stack, accepted);
            if (direct != null) {
                return RuntimeAmmo.direct(direct, stack);
            }
            RuntimeAmmo bag = findAmmoBagSourceOrNull(stack, accepted, magazine);
            if (bag != null) {
                return bag;
            }
        }
        return null;
    }

    private Optional<RuntimeAmmo> findAmmoBagSource(ItemStack bagStack, List<BulletConfig> accepted,
            SednaMagazineConfig magazine) {
        return Optional.ofNullable(findAmmoBagSourceOrNull(bagStack, accepted, magazine));
    }

    private static RuntimeAmmo findAmmoBagSourceOrNull(ItemStack bagStack, List<BulletConfig> accepted,
            SednaMagazineConfig magazine) {
        boolean infinite = bagStack.is(ModItems.AMMO_BAG_INFINITE.get());
        boolean regular = bagStack.is(ModItems.AMMO_BAG.get());
        if ((!regular || !magazine.acceptsAmmoBag()) && (!infinite || !magazine.acceptsInfiniteAmmoBag())) {
            return null;
        }
        NonNullList<ItemStack> slots = HbmItemStackUtil.readStacksFromNbt(bagStack, AmmoBagItem.SLOT_COUNT);
        for (int slot = 0; slot < slots.size(); slot++) {
            ItemStack ammoStack = slots.get(slot);
            BulletConfig config = firstMatchingAmmoOrNull(ammoStack, accepted);
            if (config != null) {
                return RuntimeAmmo.bag(config, ammoStack, bagStack, slots, slot, infinite);
            }
        }
        return null;
    }

    private Optional<BulletConfig> firstMatchingAmmo(ItemStack stack, List<BulletConfig> accepted) {
        return Optional.ofNullable(firstMatchingAmmoOrNull(stack, accepted));
    }

    private static BulletConfig firstMatchingAmmoOrNull(ItemStack stack, List<BulletConfig> accepted) {
        if (stack.isEmpty()) {
            return null;
        }
        for (BulletConfig config : accepted) {
            if (matchesAmmo(stack, config)) {
                return config;
            }
        }
        return null;
    }

    private static boolean matchesAmmo(ItemStack stack, BulletConfig config) {
        Item item = ForgeRegistries.ITEMS.getValue(config.ammo().itemId());
        return item != null && !stack.isEmpty() && stack.is(item);
    }

    protected Optional<GunParts> primaryParts() {
        return partsForMode(ItemStack.EMPTY, 0);
    }

    protected Optional<GunParts> primaryParts(ItemStack stack) {
        return partsForMode(stack, 0);
    }

    private List<GunParts> allModeParts(ItemStack stack) {
        return gunConfig.configs().stream()
                .map(SednaGunConfig.GunModeConfig::configIndex)
                .map(index -> partsForMode(stack, index))
                .flatMap(Optional::stream)
                .toList();
    }

    protected Optional<GunParts> partsForMode(ItemStack stack, int configIndex) {
        return partsForReceiver(stack, configIndex, 0);
    }

    protected Optional<GunParts> partsForReceiver(ItemStack stack, int configIndex, int receiverIndex) {
        if (gunConfig.configs().isEmpty()) {
            return Optional.empty();
        }
        Optional<SednaGunConfig.GunModeConfig> modeOptional = gunConfig.configs().stream()
                .filter(candidate -> candidate.configIndex() == configIndex)
                .findFirst();
        if (modeOptional.isEmpty()) {
            return Optional.empty();
        }
        SednaGunConfig.GunModeConfig mode = modeOptional.get();
        SednaGunConfig.GunModeConfig effectiveMode = stack.isEmpty()
                ? mode
                : SednaWeaponModEvaluator.effectiveMode(stack, gunConfig.legacyName(), mode);
        Optional<SednaReceiverConfig> receiverOptional = mode.receivers().stream()
                .filter(candidate -> candidate.receiverIndex() == receiverIndex)
                .findFirst();
        if (receiverOptional.isEmpty()) {
            return Optional.empty();
        }
        SednaReceiverConfig receiver = receiverOptional.get();
        return receiver.magazine().map(magazine -> {
            SednaMagazineConfig effectiveMagazine = stack.isEmpty()
                    ? magazine
                    : SednaWeaponModEvaluator.effectiveMagazine(stack, gunConfig.legacyName(),
                            mode.configIndex(), magazine);
            SednaReceiverConfig effectiveReceiver = stack.isEmpty()
                    ? receiver
                    : SednaWeaponModEvaluator.effectiveReceiver(stack, gunConfig.legacyName(),
                            mode.configIndex(), receiver);
            return new GunParts(effectiveMode, effectiveReceiver, effectiveMagazine);
        });
    }

    protected record GunParts(
            SednaGunConfig.GunModeConfig mode,
            SednaReceiverConfig receiver,
            SednaMagazineConfig magazine) {
    }

    public record LegacyHudComponent(
            String componentName,
            int configIndex,
            int bottomOffset,
            int durabilityLoss,
            ItemStack ammoIcon,
            String ammoText) {
    }

    public static final class LegacyHudAmmoScratch {
        private ItemStack ammoIcon = ItemStack.EMPTY;
        private String ammoText = "";

        private void set(ItemStack ammoIcon, String ammoText) {
            this.ammoIcon = ammoIcon == null ? ItemStack.EMPTY : ammoIcon;
            this.ammoText = ammoText == null ? "" : ammoText;
        }

        public void clear() {
            this.ammoIcon = ItemStack.EMPTY;
            this.ammoText = "";
        }

        public ItemStack ammoIcon() {
            return ammoIcon;
        }

        public String ammoText() {
            return ammoText;
        }
    }

    private record ClientAnimationSyncState(SednaGunItem item, int slot, int animation, int timer, long sequence) {
    }

    protected record RuntimeAmmo(
            BulletConfig config,
            ItemStack stack,
            ItemStack bagStack,
            NonNullList<ItemStack> bagSlots,
            int bagSlot,
            boolean infiniteBag) {

        static RuntimeAmmo direct(BulletConfig config, ItemStack stack) {
            return new RuntimeAmmo(config, stack, ItemStack.EMPTY, NonNullList.create(), -1, false);
        }

        static RuntimeAmmo bag(BulletConfig config, ItemStack stack, ItemStack bagStack, NonNullList<ItemStack> bagSlots,
                int bagSlot, boolean infiniteBag) {
            return new RuntimeAmmo(config, stack, bagStack, bagSlots, bagSlot, infiniteBag);
        }

        int availableItemCount() {
            if (infiniteBag) {
                return 9_999;
            }
            return stack.isEmpty() ? 0 : stack.getCount();
        }

        void consumeItems(int amount) {
            if (infiniteBag || amount <= 0) {
                return;
            }
            stack.shrink(amount);
            if (!bagStack.isEmpty() && bagSlot >= 0 && bagSlot < bagSlots.size()) {
                bagSlots.set(bagSlot, stack.isEmpty() ? ItemStack.EMPTY : stack);
                HbmItemStackUtil.setStacksToNbt(bagStack, bagSlots, false);
            }
        }
    }

    public record LoadedRound(BulletConfig config, int count) {
    }
}
