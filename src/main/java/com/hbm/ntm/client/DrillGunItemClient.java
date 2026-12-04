package com.hbm.ntm.client;

import com.hbm.ntm.bullet.SednaWeaponModEvaluator;
import com.hbm.ntm.client.anim.LegacyHbmAnimations;
import com.hbm.ntm.item.DrillGunItem;
import com.hbm.ntm.sound.AudioWrapper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Client carrier for the exact 1.7.10 {@code XFactoryDrill.LAMBDA_DRILL_ANIMS}
 * and {@code Orchestras.ORCHESTRA_DRILL} contracts.  Animation state itself
 * remains owned by the shared {@link LegacyHbmAnimations} hotbar bus.
 */
public final class DrillGunItemClient {
    private static final int CYCLE = 3;
    private static final int CYCLE_DRY = 5;
    private static final Map<Integer, AudioWrapper> LOOPED_SOUNDS = new HashMap<>();

    public static void handleAnimation(ItemStack stack, int selectedSlot, short animationType, int receiverIndex,
            int itemIndex) {
        SednaGunAnimationClient.handle(stack, selectedSlot, animationType, receiverIndex, itemIndex);
    }

    public static void tick(ItemStack stack, Level level, Entity entity, boolean selected, int animationType) {
        if (entity == null) {
            return;
        }

        int entityId = entity.getId();
        if (!selected) {
            // Another carried drill must not stop the selected drill's loop.
            if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)
                    || !(living.getMainHandItem().getItem() instanceof DrillGunItem)) {
                stopAndRemove(entityId);
            }
            return;
        }

        AudioWrapper running = LOOPED_SOUNDS.get(entityId);
        if (running != null && !running.isPlaying()) {
            LOOPED_SOUNDS.remove(entityId, running);
            running.stopSound();
            running = null;
        }
        if (animationType != CYCLE && animationType != CYCLE_DRY) {
            stopAndRemove(entityId);
            return;
        }

        double speed = LegacyHbmAnimations.getRelevantTransformation("SPEED")[0];
        if (speed <= 0.0D) {
            // The legacy orchestra intentionally leaves this to the keep-alive timeout.
            return;
        }

        if (running == null || !running.isPlaying()) {
            boolean electric = SednaWeaponModEvaluator.hasUpgrade(stack, 0,
                    SednaWeaponModEvaluator.ID_ENGINE_ELECTRIC);
            AudioWrapper audio = AudioWrapper.getLoopedSound(level,
                    electric ? "TURBINE_LARGE_LOOP" : "ENGINE_LOOP",
                    entity.getX(), entity.getY(), entity.getZ(), (float) speed, 15.0F, (float) speed, 25);
            LOOPED_SOUNDS.put(entityId, audio);
            audio.startSound();
            audio.attachTo(entity);
            return;
        }

        running.keepAlive();
        running.updateVolume((float) speed);
        running.updatePitch((float) speed);
    }

    /**
     * Entity ids are only unique within a client level. Every stop path must
     * discard its map entry as well as stopping the facade, otherwise a later
     * level can retain or reuse the old client entity through the wrapper.
     */
    public static void clearRuntimeState() {
        for (AudioWrapper sound : LOOPED_SOUNDS.values()) {
            if (sound != null) {
                sound.stopSound();
            }
        }
        LOOPED_SOUNDS.clear();
    }

    private static void stopAndRemove(int entityId) {
        AudioWrapper sound = LOOPED_SOUNDS.remove(entityId);
        if (sound != null) {
            sound.stopSound();
        }
    }

    private DrillGunItemClient() {
    }
}
