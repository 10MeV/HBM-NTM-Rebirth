package com.hbm.ntm.armor.jetpack;

import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.BulletLaunchUtil;
import com.hbm.ntm.bullet.LegacySednaMagazineConfigs;
import com.hbm.ntm.bullet.SednaDamageScaling;
import com.hbm.ntm.bullet.SednaMagazineConfig;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.item.SednaGunItem;
import com.hbm.ntm.item.StingerGunItem;
import com.hbm.ntm.registry.ModSounds;
import com.hbm.ntm.sound.LegacySoundPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The hardpoints share Sedna magazines, ammunition, launch plans and projectile effects with handheld weapons. */
public final class JetpackGuns {
    @Nullable
    public static SednaMagazineConfig magazine(ItemStack pack) {
        return magazine(JetpackPart.in(pack, JetpackPart.Slot.FLIGHT));
    }

    @Nullable
    static SednaMagazineConfig magazine(@Nullable JetpackPart wing) {
        if (wing == null) return null;
        return switch (wing) {
            case WINGS_LMG -> LegacySednaMagazineConfigs.JETPACK_LMG;
            case WINGS_HMG -> LegacySednaMagazineConfigs.JETPACK_HMG;
            case WINGS_LASER -> LegacySednaMagazineConfigs.JETPACK_LASER;
            case WINGS_ROCKET -> LegacySednaMagazineConfigs.JETPACK_ROCKET;
            case WINGS_BOMB -> LegacySednaMagazineConfigs.JETPACK_BOMB;
            default -> null;
        };
    }

    public static int bombs(ItemStack pack) {
        return pack.hasTag() ? pack.getTag().getInt(LegacySednaMagazineConfigs.JETPACK_BOMB.nbtCountKey()) : 0;
    }

    static boolean reload(ServerPlayer player, ItemStack pack) {
        SednaMagazineConfig mag = magazine(pack);
        if (mag == null || mag.kind() != SednaMagazineConfig.Kind.FULL_RELOAD
                || !player.onGround() || !SednaGunItem.tryReload(pack, player, mag)) return false;
        boolean rocket = mag == LegacySednaMagazineConfigs.JETPACK_ROCKET;
        sound(player, rocket ? ModSounds.WEAPON_RELOAD_INSERT_CANISTER.get() : ModSounds.WEAPON_RELOAD_MAG_INSERT.get(),
                1, rocket ? 1 : 0.85F);
        return true;
    }

    static boolean fire(ServerPlayer player, ItemStack pack, Vec3 motion) {
        SednaMagazineConfig mag = magazine(pack);
        if (mag == null) return false;
        SednaGunItem.LoadedRound round = SednaGunItem.loadedRound(player, pack, mag).orElse(null);
        if (round == null || round.count() <= 0) return false;
        BulletConfig config = round.config();
        int split = mag == LegacySednaMagazineConfigs.JETPACK_LASER ? 2
                : mag == LegacySednaMagazineConfigs.JETPACK_BOMB ? config.bulletsMin() : 1;
        float damage = SednaDamageScaling.projectileDamage(SednaDamageScaling.jetpackBaseDamage(mag),
                config.damageMin(), split);
        float pitch = (float) -JetpackFlight.pitch(player, 1, motion);
        float yaw = player.getYRot();
        Vec3 mount = player.position().add(0, 0.75, 0);
        int side = (round.count() & 1) == 0 ? 1 : -1;
        int rounds = 1;
        int cooldown;
        SoundEvent sound;
        if (mag == LegacySednaMagazineConfigs.JETPACK_LMG) {
            rounds = Math.min(2, round.count());
            for (int i = 0; i < rounds; i++) {
                player.level().addFreshEntity(projectile(player, config, mount, yaw, pitch, i == 0 ? -1.5 : 1.5, damage, 0.01F));
            }
            sound = ModSounds.WEAPON_FIRE_JETPACK_LMG.get();
            cooldown = 10;
        } else if (mag == LegacySednaMagazineConfigs.JETPACK_HMG) {
            int shots = pack.getOrCreateTag().getInt(ModularJetpackItem.SHOTS);
            player.level().addFreshEntity(projectile(player, config, mount, yaw, pitch, (shots & 1) == 0 ? 1.5 : -1.5, damage, 0.005F));
            pack.getOrCreateTag().putInt(ModularJetpackItem.SHOTS, shots + 1);
            sound = ModSounds.WEAPON_FIRE_JETPACK_HMG.get();
            cooldown = 5;
        } else if (mag == LegacySednaMagazineConfigs.JETPACK_LASER) {
            for (int sign = -1; sign <= 1; sign += 2) {
                float beamYaw = (float) (yaw - player.getRandom().nextGaussian() * 1.5);
                float beamPitch = (float) (pitch - player.getRandom().nextGaussian() * 1.5);
                Vec3 origin = BulletLaunchUtil.sednaMuzzlePosition(mount, yaw, pitch, sign, 0, 0);
                var plan = BulletLaunchUtil.beamLaunchPlan(config, origin, beamYaw, beamPitch, 250);
                player.level().addFreshEntity(BulletProjectileEntity.fromLaunchPlan(player.level(), plan,
                        player, damage));
            }
            sound = ModSounds.WEAPON_FIRE_LASER_PISTOL.get();
            cooldown = 3;
        } else if (mag == LegacySednaMagazineConfigs.JETPACK_ROCKET) {
            BulletProjectileEntity rocket = projectile(player, config, mount, yaw, pitch, side * 1.5, damage, 0);
            rocket.launchFromJetpack(StingerGunItem.findLockonTarget(player, 150, 30));
            player.level().addFreshEntity(rocket);
            sound = ModSounds.WEAPON_ROCKET_FLAME.get();
            cooldown = 10;
        } else {
            Vec3 drift = motion.scale(0.6);
            for (int i = 0; i < split; i++) {
                Vec3 velocity = drift.add(0, -i * 0.075, 0);
                BulletProjectileEntity bomb = projectile(player, config, mount.add(velocity.scale(3)), yaw, pitch,
                        side * 1.5, damage, 0);
                bomb.setDeltaMovement(velocity);
                player.level().addFreshEntity(bomb);
            }
            sound = ModSounds.ENTITY_BOMB_WHISTLE.get();
            cooldown = 20;
        }

        SednaGunItem.consumeRounds(player, pack, mag, config, rounds);
        sound(player, sound, mag == LegacySednaMagazineConfigs.JETPACK_BOMB ? 15 : 5, 0.9F + player.getRandom().nextFloat() * 0.2F);
        pack.getOrCreateTag().putInt(ModularJetpackItem.COOLDOWN, cooldown);
        return true;
    }

    private static BulletProjectileEntity projectile(ServerPlayer player, BulletConfig config, Vec3 mount,
            float yaw, float pitch, double side, float damage, float spread) {
        var plan = BulletLaunchUtil.sednaBulletLaunchPlan(config, mount, yaw, pitch, spread, side, 0, 0, RandomSource.create());
        // Legacy non-beam mounts use the MK4 turret constructor, which has no thrower.
        return BulletProjectileEntity.fromLaunchPlan(player.level(), plan, null, damage);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        LegacySoundPlayer.playSoundEffect(player.level(), player.position(), sound.getLocation().toString(),
                SoundSource.PLAYERS, volume, pitch);
    }

    private JetpackGuns() {}
}
