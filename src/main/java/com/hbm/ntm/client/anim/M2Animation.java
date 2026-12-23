package com.hbm.ntm.client.anim;

import com.hbm.ntm.bullet.LegacySednaGunConfigs;
import com.hbm.ntm.client.ClientMuzzleFlashEffects;
import com.hbm.ntm.client.LegacySednaAimProgress;
import com.hbm.ntm.client.obj.ObjAnimatedScene;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Clocks for the rigid parts of M2_Equip_200. Source frames are one-based at 60 fps. */
public record M2Animation(int body, int belt, int sight, int view, int tail, float sightMix, float returnMix)
        implements ToIntFunction<String> {
    private static final int RELOAD = 0, CYCLE = 3, EQUIP = 9, INSPECT = 10;
    private static final String ACTION = "M2_ACTION";
    private static final int FEED = time(55);
    private static final int LAST = time(145);
    private static final int EMPTY = time(199);
    private static final int SHOT_MS = 100;
    private static final M2Animation READY = new M2Animation(0, 0, 0, 0);
    private static final M2Animation STOWED = new M2Animation(0, EMPTY, 0, 0);

    // Temporary local channels for camera blending on the render thread.
    private static final double[] CAMERA = new double[LegacyBusAnimationTransforms.SIZE];
    private static final double[] SIGHTS = new double[LegacyBusAnimationTransforms.SIZE];
    private static final double[] HIP = new double[LegacyBusAnimationTransforms.SIZE];

    private M2Animation(int body, int belt, int sight, int view) {
        this(body, belt, sight, view, LegacySednaGunConfigs.M2_FINAL_FEED_START, 0, 0);
    }

    private static int time(double frame) {
        return (int) Math.round((frame - 1) * 1000 / 60);
    }

    private static int duration(int action, int before) {
        return switch (action) {
            case CYCLE -> SHOT_MS;
            case EQUIP -> 50 * LegacySednaGunConfigs.M2_EQUIP_TICKS;
            case INSPECT -> 50 * LegacySednaGunConfigs.M2_INSPECT_TICKS;
            case RELOAD -> 50 * (LegacySednaGunConfigs.m2BeltClearOfBox(before)
                    ? LegacySednaGunConfigs.M2_EMPTY_RELOAD_TICKS : LegacySednaGunConfigs.M2_RELOAD_TICKS);
            default -> 0;
        };
    }

    /** The immediate cycle packet precedes magazine consumption and its inventory update. */
    public static LegacyBusAnimation start(ItemStack stack, int action) {
        int before = stack.hasTag() ? stack.getTag().getInt("magcount0") : 0;
        int duration = duration(action, before);
        if (duration == 0) return null;
        return new LegacyBusAnimation().addBus(ACTION, new LegacyBusAnimationSequence()
                .setPos(0, action + 1, before).addPos(1, action + 1, before, duration));
    }

    public static M2Animation pose(ItemStack stack, LivingEntity holder) {
        CompoundTag tag = stack.getTag();
        int rounds = tag == null ? 0 : tag.getInt("magcount0");
        if (holder == null) {
            // Untagged catalogue items show the assembled model. A real empty magazine stays empty.
            return idle(tag == null ? LegacySednaGunConfigs.M2_FINAL_FEED_START : rounds, 0);
        }
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getFrameTime();
        if (holder == mc.player) {
            int sight = sightTime(LegacySednaAimProgress.interpolated(partial),
                    LegacySednaAimProgress.fromRaisedSights());
            var active = LegacyHbmAnimations.getRelevantAnim();
            if (active == null || active.animation().getBus(ACTION) == null) return idle(rounds, sight);
            double[] clock = LegacyHbmAnimations.getRelevantTransformation(ACTION);
            int action = (int) clock[1] - 1;
            int before = (int) clock[2];
            if (tag != null && tag.getInt("lastanim_0") == action) {
                // Several immediate cycles may arrive before the next inventory snapshot.
                // Only accept a newer, confirmed feed, never the preceding shot's tag.
                if (action == CYCLE && rounds < before && tag.getInt("m2FeedStart") == rounds + 1)
                    before = rounds + 1;
                if (action == RELOAD && tag.contains("magprev0")) before = tag.getInt("magprev0");
                if (action == INSPECT && tag.getInt("animtimer_0") >= LegacySednaGunConfigs.M2_INSPECT_TICKS)
                    return inspectReturn(tag, rounds, sight, partial);
            }
            return sample(action, clock[0], before, rounds, sight);
        }
        if (tag == null || !tag.getBoolean("eqipped")) return idle(rounds, 0);
        int action = tag.getInt("lastanim_0");
        int before = action == RELOAD ? tag.getInt("magprev0") : tag.getInt("m2FeedStart");
        int length = duration(action, before);
        boolean aiming = tag.getBoolean("aiming");
        float aim = tag.getFloat("m2Sight");
        // The source rails only coincide at their endpoints. Reversals retrace the same rail.
        boolean lowering = aim >= 1 || tag.getBoolean("m2SightLowering");
        int sight = sightTime(Mth.lerp(partial, aim, LegacySednaGunConfigs.m2AdvanceAim(aim, aiming)), lowering);
        if (length == 0) return idle(rounds, sight);
        if (action == INSPECT && tag.getInt("animtimer_0") >= LegacySednaGunConfigs.M2_INSPECT_TICKS)
            return inspectReturn(tag, rounds, sight, partial);
        double elapsed = (Math.max(0, tag.getInt("animtimer_0") - 1) + partial) * 50;
        if (action == CYCLE) {
            long flash = ClientMuzzleFlashEffects.lastFlashMillis(holder);
            long sinceFlash = System.currentTimeMillis() - flash;
            if (sinceFlash >= 0 && sinceFlash < SHOT_MS + 50) elapsed = sinceFlash;
        }
        return sample(action, elapsed / length, before, rounds, sight);
    }

    private static int sightTime(float aim, boolean lowering) {
        if (aim <= 0) return 0;
        if (aim >= 1) return time(46);
        return time(lowering ? 132 - 34 * aim : 4 + 42 * aim);
    }

    private static M2Animation idle(int rounds, int sight) {
        int belt = stoppedBelt(rounds);
        if (sight == 0 && belt == 0) return READY;
        if (sight == 0 && belt == EMPTY) return STOWED;
        return new M2Animation(0, belt, sight, sight);
    }

    private static int stoppedBelt(int rounds) {
        if (rounds <= 0) return EMPTY;
        if (rounds >= LegacySednaGunConfigs.M2_FINAL_FEED_START) return 0;
        return LAST + SHOT_MS * (LegacySednaGunConfigs.M2_FINAL_FEED_START - rounds);
    }

    static M2Animation sample(int action, double phase, int before, int rounds, int sight) {
        if (phase >= 1) return idle(rounds, sight);
        phase = Mth.clamp(phase, 0, 1);
        if (action == CYCLE) {
            int elapsed = (int) (phase * SHOT_MS);
            // Each confirmed round owns exactly one feed, including the nine slices of BELT 02.
            int feed = before > LegacySednaGunConfigs.M2_FINAL_FEED_START ? FEED
                    : LAST + (LegacySednaGunConfigs.M2_FINAL_FEED_START - Math.max(1, before)) * SHOT_MS;
            return new M2Animation(FEED + elapsed, feed + elapsed, sight, sight);
        }
        if (action == RELOAD) {
            boolean clear = LegacySednaGunConfigs.m2BeltClearOfBox(before);
            int service = time(clear ? 215 + 263 * phase : 667 + 290 * phase);
            // BELT 08 starts with ten visible nodes. At the two connected partial stops
            // its last one or two have already left the box. Keep them stowed until
            // the entire old belt is inside. The new belt uses the same unbroken clock.
            int tail = !clear && service < time(731) ? before : LegacySednaGunConfigs.M2_FINAL_FEED_START;
            return new M2Animation(service, service, sight, service, tail, cameraMix(action, before, phase, sight), 0);
        }
        if (action == INSPECT || action == EQUIP) {
            int frame = time(action == EQUIP ? 1001 + 72 * phase : 495 + 156 * phase);
            return new M2Animation(frame, stoppedBelt(rounds), sight, frame, LegacySednaGunConfigs.M2_FINAL_FEED_START,
                    cameraMix(action, before, phase, sight), 0);
        }
        return idle(rounds, sight);
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** Ease back from the interrupted inspection, without racing through the rest of the clip. */
    private static M2Animation inspectReturn(CompoundTag tag, int rounds, int sight, float partial) {
        if (!tag.contains("m2InspectStop")) return idle(rounds, sight);
        int stop = tag.getInt("m2InspectStop");
        float elapsed = Math.max(0, tag.getInt("animtimer_0") - LegacySednaGunConfigs.M2_INSPECT_TICKS - 1) + partial;
        float length = Math.min(LegacySednaGunConfigs.M2_INSPECT_RETURN_TICKS,
                LegacySednaGunConfigs.M2_INSPECT_TICKS - stop);
        if (stop < 0 || elapsed >= length) return idle(rounds, sight);
        double phase = stop / (double) LegacySednaGunConfigs.M2_INSPECT_TICKS;
        float mix = smooth(elapsed / length);
        int frame = time(495 + 156 * phase);
        // Return only the mechanism in motion to its nearest authored rest. The cover
        // and latch are active at 533–560, the handle at 597–613.
        int rest = frame < time(547) ? time(533) : frame < time(560) ? time(560)
                : frame < time(605) ? time(597) : time(613);
        int body = Math.round(Mth.lerp(mix, frame, rest));
        return new M2Animation(body, stoppedBelt(rounds), sight, frame, LegacySednaGunConfigs.M2_FINAL_FEED_START,
                cameraMix(INSPECT, rounds, phase, sight), mix);
    }

    private static float cameraMix(int action, int before, double phase, int sight) {
        if (sight == 0 || action == EQUIP) return 0;
        // An R press at any point on either sight track must begin at the current
        // camera. Fade the remaining sight offset as the timed service clip takes over.
        float t = (float) Math.min(1, phase * duration(action, before) / (50 * LegacySednaGunConfigs.M2_AIM_OUT_TICKS));
        return 1 - smooth(t);
    }

    /** Root tracks are authored relative to the same hip pose, with unwrapped XYZ angles. */
    private void blendCamera(ObjAnimatedScene scene, String bus) {
        scene.sampleInto(bus, view, CAMERA);
        scene.sampleInto(bus, sight, SIGHTS);
        scene.sampleInto(bus, 0, HIP);
    }

    public float lens(ObjAnimatedScene scene, int channel) {
        if (sightMix == 0 && returnMix == 0) return (float) scene.channel("Lens", view, channel);
        blendCamera(scene, "Lens");
        // Y is the hip-framing weight. Keep it in [0,1] as both tracks leave hip framing.
        double value = channel == 1 ? CAMERA[1] * Mth.lerp(sightMix, 1.0, SIGHTS[1])
                : CAMERA[channel] + sightMix * (SIGHTS[channel] - HIP[channel]);
        return (float) Mth.lerp(returnMix, value, SIGHTS[channel]);
    }

    public void applyView(ObjAnimatedScene scene, PoseStack poses) {
        if (sightMix == 0 && returnMix == 0) {
            scene.applyTransform("View", this, poses);
            return;
        }
        blendCamera(scene, "View");
        for (int i = 0; i < 6; i++)
            CAMERA[i] = Mth.lerp(returnMix, CAMERA[i] + sightMix * (SIGHTS[i] - HIP[i]), SIGHTS[i]);
        LegacyBusAnimationTransforms.apply(poses, CAMERA);
        applyInspectReturn(scene, poses);
    }

    /** Pose is the common root, so one transform carries the hand, belt and attachments together. */
    public void applyInspectReturn(ObjAnimatedScene scene, PoseStack poses) {
        if (returnMix == 0) return;
        scene.sampleInto("Pose", view, CAMERA);
        for (int i = 0; i < 6; i++) CAMERA[i] *= 1 - returnMix;
        LegacyBusAnimationTransforms.apply(poses, CAMERA);
    }

    @Override
    public int applyAsInt(String joint) {
        return switch (joint) {
            case "Pose" -> returnMix == 0 ? body : 0;
            case "Front", "Sight", "SightSlide" -> sight;
            case "View", "Lens" -> view;
            case "Round_08", "Link_08" -> tail < 8 ? EMPTY : belt;
            case "Round_09", "Link_09" -> tail < 9 ? EMPTY : belt;
            default -> joint.startsWith("Round_") || joint.startsWith("Link_") ? belt : body;
        };
    }
}
