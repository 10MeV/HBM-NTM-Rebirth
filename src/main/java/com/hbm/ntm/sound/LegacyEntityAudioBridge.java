package com.hbm.ntm.sound;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.function.Predicate;

public final class LegacyEntityAudioBridge {
    /** EntityC130/EntityBomber used AudioDynamic's custom range, not vanilla attenuation. */
    public static AudioWrapper updateDynamicLoop(AudioWrapper current, Entity entity, String sound,
            boolean active, float volume, float range, float pitch, int keepAlive) {
        if (!active || entity.isRemoved()) {
            if (current != null) current.stopSound();
            return null;
        }
        if (current == null || !current.matchesSound(LegacySoundIds.resolveLocation(sound)) || !current.isPlaying()) {
            if (current != null) current.stopSound();
            current = AudioWrapper.getLoopedSound(entity.level(), sound, entity.getX(), entity.getY(), entity.getZ(),
                    volume, range, pitch, keepAlive);
            current.startSound();
        }
        current.keepAlive();
        current.updatePosition(entity.getX(), entity.getY(), entity.getZ());
        return current;
    }

    public static Object startLoop(Entity entity, String sound, String loopKey, float volume, float pitch) {
        return startLoop(entity, sound, loopKey, SoundSource.HOSTILE, volume, pitch);
    }

    public static Object startLoop(Entity entity, String sound, String loopKey, SoundSource source,
            float volume, float pitch) {
        return startLoop(entity, LegacySoundIds.resolveLocation(sound), loopKey, source, volume, pitch);
    }

    public static Object startLoop(Entity entity, ResourceLocation sound, String loopKey, float volume, float pitch) {
        return startLoop(entity, sound, loopKey, SoundSource.HOSTILE, volume, pitch);
    }

    public static Object startLoop(Entity entity, ResourceLocation sound, String loopKey, SoundSource source,
            float volume, float pitch) {
        return startLoop(entity, sound, loopKey, source, volume, pitch, Entity::isAlive);
    }

    public static Object startLoop(Entity entity, String sound, String loopKey, SoundSource source,
            float volume, float pitch, Predicate<Entity> keepPlaying) {
        return startLoop(entity, LegacySoundIds.resolveLocation(sound), loopKey, source, volume, pitch, keepPlaying);
    }

    public static Object startLoop(Entity entity, ResourceLocation sound, String loopKey, SoundSource source,
            float volume, float pitch, Predicate<Entity> keepPlaying) {
        if (entity == null || sound == null) {
            return null;
        }
        return DistExecutor.unsafeCallWhenOn(Dist.CLIENT,
                () -> () -> com.hbm.ntm.client.sound.LegacyMovingEntitySound.startForEntity(
                        sound, entity, loopKey, source, volume, pitch, keepPlaying));
    }

    public static void stopLoop(Entity entity, String loopKey) {
        if (entity == null) {
            return;
        }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.hbm.ntm.client.sound.LegacyMovingEntitySound.stop(entity, loopKey));
    }

    public static void clearClientLoops() {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.hbm.ntm.client.sound.LegacyMovingEntitySound.clearAll());
    }

    private LegacyEntityAudioBridge() {
    }
}
