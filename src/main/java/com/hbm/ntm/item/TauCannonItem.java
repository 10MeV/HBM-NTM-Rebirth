package com.hbm.ntm.item;

import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.bullet.LegacySednaMagazineConfigs;
import com.hbm.ntm.bullet.BulletLaunchUtil;
import com.hbm.ntm.bullet.SednaDamageScaling;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.bullet.SednaReceiverConfig;
import com.hbm.ntm.config.WeaponConfig;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.sound.AudioWrapper;
import com.hbm.ntm.sound.LegacySoundIds;
import com.hbm.ntm.sound.LegacySoundPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class TauCannonItem extends SednaGunItem {
    private static final int CONFIG_INDEX = 0;
    private static final Map<Integer, AudioWrapper> TAU_CHARGE_SOUNDS = new HashMap<>();

    public TauCannonItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties, gunConfig);
    }

    @Override
    public void handleKeybind(ServerPlayer player, ItemStack stack, HbmKeybind keybind, boolean pressed) {
        if (!WeaponConfig.gunsEnabled()) {
            return;
        }
        if (keybind == HbmKeybind.GUN_PRIMARY) {
            handlePrimary(player, stack, pressed);
            return;
        }
        if (keybind == HbmKeybind.GUN_SECONDARY) {
            handleSecondary(player, stack, pressed);
            return;
        }
        super.handleKeybind(player, stack, keybind, pressed);
    }

    private void handlePrimary(ServerPlayer player, ItemStack stack, boolean pressed) {
        boolean previous = stack.getOrCreateTag().getBoolean("mouse1_" + CONFIG_INDEX);
        if (previous == pressed) {
            return;
        }
        if (pressed) {
            primaryParts(stack).ifPresent(gun -> clickPrimary(player, stack, gun));
        } else if (legacyAnimation(stack, CONFIG_INDEX) == LEGACY_ANIM_CYCLE) {
            playPrimaryReleaseSound(player);
        }
        stack.getOrCreateTag().putBoolean("mouse1_" + CONFIG_INDEX, pressed);
    }

    private void handleSecondary(ServerPlayer player, ItemStack stack, boolean pressed) {
        boolean previous = stack.getOrCreateTag().getBoolean("mouse2_" + CONFIG_INDEX);
        if (previous == pressed) {
            return;
        }
        if (pressed) {
            beginSecondaryCharge(player, stack);
        } else {
            releaseSecondaryCharge(player, stack);
        }
        stack.getOrCreateTag().putBoolean("mouse2_" + CONFIG_INDEX, pressed);
    }

    private void beginSecondaryCharge(ServerPlayer player, ItemStack stack) {
        Optional<GunParts> parts = primaryParts(stack);
        if (parts.isEmpty() || findBeltAmmo(player, parts.get().magazine()).isEmpty()) {
            return;
        }
        playLegacyAnimation(stack, CONFIG_INDEX, LEGACY_ANIM_SPINUP);
    }

    private void releaseSecondaryCharge(ServerPlayer player, ItemStack stack) {
        int timer = legacyAnimationTimer(stack, CONFIG_INDEX);
        if (timer < 10 || legacyAnimation(stack, CONFIG_INDEX) != LEGACY_ANIM_SPINUP) {
            playLegacyAnimation(stack, CONFIG_INDEX, LEGACY_ANIM_CYCLE_DRY);
            return;
        }

        Optional<GunParts> parts = primaryParts(stack);
        if (parts.isEmpty()) {
            return;
        }

        GunParts gun = parts.get();
        SednaReceiverConfig receiver = gun.receiver();
        BulletConfig config = findBeltAmmo(player, LegacySednaMagazineConfigs.GUN_TAU_CHARGE)
                .map(RuntimeAmmo::config).orElse(LegacySednaRuntimeBulletConfigs.TAU_URANIUM_CHARGE);
        int unitsUsed = 1 + Math.min(12, timer / 10);
        float damage = SednaDamageScaling.tauChargeDamage(receiver.baseDamage(), unitsUsed,
                legacyStandardWearDamage(stack, gun.mode().durability(), CONFIG_INDEX));
        float spread = config.spread() * receiver.spreadAmmoMultiplier() + receiver.spreadInnate()
                + receiver.spreadHipfire()
                + legacyStandardWearSpread(stack, gun.mode().durability(), CONFIG_INDEX) * receiver.spreadDurability();
        playLegacyAnimation(stack, CONFIG_INDEX, LEGACY_ANIM_ALT_CYCLE);
        BulletLaunchUtil.LaunchPlan plan = launchPlan(player, config, receiver.projectileOffset(), spread);
        if (plan.valid()) {
            BulletProjectileEntity bullet = BulletProjectileEntity.fromLaunchPlan(player.level(), plan, player, damage)
                    .withBeamEmitter(stack.getItem(), CONFIG_INDEX);
            player.level().addFreshEntity(bullet);
        }
        addWearClamped(stack, CONFIG_INDEX, config.wear() * unitsUsed, gun.mode().durability());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide && entity instanceof Player player && player.isLocalPlayer()) {
            tickTauChargeSound(stack, level, entity, selected);
        }
    }

    @Override
    protected void playLegacyOrchestra(LivingEntity shooter, ItemStack stack, GunParts gun) {
        super.playLegacyOrchestra(shooter, stack, gun);
        int animation = legacyAnimation(stack, gun.mode().configIndex());
        int timer = legacyAnimationTimer(stack, gun.mode().configIndex());
        if (timer == 0 && (animation == LEGACY_ANIM_CYCLE || animation == LEGACY_ANIM_ALT_CYCLE)) {
            playTauFireSound(shooter.level(), shooter, animation == LEGACY_ANIM_CYCLE ? 0.9F : 0.7F);
        }
        if (animation != LEGACY_ANIM_SPINUP) {
            return;
        }
        if (timer % 10 == 0 && timer < 130 && shooter instanceof Player player) {
            Optional<RuntimeAmmo> ammo = findBeltAmmo(player, gun.magazine());
            if (ammo.isEmpty()) {
                playLegacyAnimation(stack, CONFIG_INDEX, LEGACY_ANIM_CYCLE_DRY);
                return;
            }
            consumeRound(player, stack, gun.magazine(), ammo.get().config());
        }
        if (timer > 200) {
            triggerTauOvercharge(shooter, stack, gun);
        }
    }

    private void triggerTauOvercharge(LivingEntity shooter, ItemStack stack, GunParts gun) {
        playLegacyAnimation(stack, CONFIG_INDEX, LEGACY_ANIM_CYCLE_DRY);
        shooter.hurt(ModDamageSources.source(shooter.level(), ModDamageSources.TAU_BLAST), 1_000.0F);
        addWearClamped(stack, CONFIG_INDEX, 10_000.0F, gun.mode().durability());

        Vec3 eyePosition = new Vec3(shooter.getX(), shooter.getY() + shooter.getEyeHeight(), shooter.getZ());
        LegacySoundPlayer.playSoundEffect(shooter.level(), eyePosition.x, eyePosition.y, eyePosition.z,
                "GUN_TESLA_BLAST", SoundSource.PLAYERS, 5.0F, 0.9F);
        LegacySoundPlayer.playLegacyFireworksBlast(shooter.level(), eyePosition, 5.0F, 0.5F);
        float yaw = shooter.level().random.nextFloat() * 180.0F;
        for (int i = 0; i < 3; i++) {
            ParticleUtil.spawnMovingPlasmaBlast(shooter.level(), eyePosition.x, eyePosition.y, eyePosition.z,
                    1.0F, 0.8F, 0.5F, -60.0F + 60.0F * i, yaw, 2.0F, 100.0D);
        }
    }

    private void tickTauChargeSound(ItemStack stack, Level level, Entity entity, boolean selected) {
        if (!selected) {
            return;
        }
        int entityId = entity.getId();
        AudioWrapper running = TAU_CHARGE_SOUNDS.get(entityId);
        int animation = legacyAnimation(stack, CONFIG_INDEX);
        int timer = legacyAnimationTimer(stack, CONFIG_INDEX);
        boolean charging = selected && animation == LEGACY_ANIM_SPINUP && timer < 300;
        if (!charging) {
            stopAndRemoveChargeSound(entityId);
            return;
        }
        if (running == null || !running.isPlaying()) {
            if (running != null) {
                TAU_CHARGE_SOUNDS.remove(entityId, running);
                running.stopSound();
            }
            running = AudioWrapper.getLoopedEntitySound(level, "GUN_TAU_LOOP", entity, 1.0F, 15.0F, 0.75F, 10);
            TAU_CHARGE_SOUNDS.put(entityId, running);
            running.startSound();
            running.attachTo(entity);
            running.updatePitch(0.75F);
        }
        if (running.isPlaying()) {
            running.keepAlive();
            running.attachTo(entity);
            running.updatePitch(0.75F + timer * 0.01F);
        }
    }

    /**
     * Closes client-only charge loops before an entity id can be reused by a
     * new client level. AudioWrapper owns the attached client entity, so
     * clearing the map without stopping is not sufficient.
     */
    public static void clearClientRuntimeState() {
        for (AudioWrapper sound : TAU_CHARGE_SOUNDS.values()) {
            if (sound != null) {
                sound.stopSound();
            }
        }
        TAU_CHARGE_SOUNDS.clear();
    }

    private static void stopAndRemoveChargeSound(int entityId) {
        AudioWrapper sound = TAU_CHARGE_SOUNDS.remove(entityId);
        if (sound != null) {
            sound.stopSound();
        }
    }

    private void playTauFireSound(Level level, LivingEntity player, float basePitch) {
        SoundEvent sound = LegacySoundIds.resolveEvent("GUN_TAU_FIRE");
        if (sound == null) {
            LegacySoundPlayer.playSoundEffect(level, player.getX(), player.getY(), player.getZ(),
                    "GUN_TAU_FIRE", SoundSource.PLAYERS, 0.5F, basePitch + player.getRandom().nextFloat() * 0.2F);
            return;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS,
                0.5F, basePitch + player.getRandom().nextFloat() * 0.2F);
    }

    private void playPrimaryReleaseSound(ServerPlayer player) {
        SoundEvent sound = LegacySoundIds.resolveEvent("GUN_TAU_STOPFIRE");
        if (sound == null) {
            LegacySoundPlayer.playLegacyTauRelease(player);
            return;
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS,
                1.0F, 1.0F);
    }

}
