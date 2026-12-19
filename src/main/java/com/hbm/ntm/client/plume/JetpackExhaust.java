package com.hbm.ntm.client.plume;

import com.hbm.ntm.armor.jetpack.JetpackFlight;
import com.hbm.ntm.armor.jetpack.JetpackPart;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import com.hbm.ntm.client.plume.PlumeLibrary.Nozzle;
import com.hbm.ntm.client.plume.PlumeLibrary.Template;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** ModelJetpackModular nozzle centers in the worn OBJ transform. Exhaust follows the animated torso. */
public final class JetpackExhaust {
    // K05's luminous exit has radius 0.4 within the template's 0.55 outer radius.
    // Fit that exit to the OBJ lips (3 for the twins, 2 for the stabilizers), independently of length.
    private static final float K05_EXIT = 0.55F / 0.4F;
    private static final Nozzle[] TWIN = {
            new Nozzle(Template.K05, 7, 15, 5, 3 * K05_EXIT, 30, 1.12F, 1.05F, 0.9F),
            new Nozzle(Template.K05, -7, 15, 5, 3 * K05_EXIT, 30, 1.12F, 1.05F, 0.9F)
    };
    private static final Nozzle[] LARGE = {
            // RS-25-2 at the original scale and tint: 22 source units at radius 0.58.
            new Nozzle(Template.H06, 0, 23, 8, 4.8F, 22 * 4.8F / 1.16F, 1, 1, 1)
    };
    private static final Nozzle[] STABILIZER = {
            new Nozzle(Template.K05, 9, 14, 9, 2 * K05_EXIT, 14, 1.18F, 0.64F, 0.42F),
            new Nozzle(Template.K05, -9, 14, 9, 2 * K05_EXIT, 14, 1.18F, 0.64F, 0.42F)
    };

    private JetpackExhaust() {}

    public static void render(Player player, ItemStack pack, JetpackFlight.State state, PoseStack pose, float partial) {
        JetpackPart engine = JetpackPart.in(pack, JetpackPart.Slot.ENGINE);
        JetpackPart tank = JetpackPart.in(pack, JetpackPart.Slot.TANK);
        if (engine == null || tank == null) return;
        Nozzle[] main = engine == JetpackPart.THRUSTER_LARGE ? LARGE : TWIN;
        float throttle = (float) (ModularJetpackItem.throttle(pack) * tank.velocity / JetpackPart.TANK_JETFUEL.velocity);
        float age = (player.tickCount - state.ignitionTick() + partial) / 20F;
        long seed = player.getUUID().getLeastSignificantBits();
        for (Nozzle nozzle : main) nozzle.emit(pose, throttle, age, seed++);
        if (ModularJetpackItem.mode(pack).stabilized() && JetpackPart.STABILIZER.installed(pack)) {
            for (Nozzle nozzle : STABILIZER) nozzle.emit(pose, throttle, age, seed++);
        }
    }

    public static void applyGlide(Player player, PoseStack pose, float partial) {
        float yaw = player.getViewYRot(partial);
        pose.translate(0, 1, 0);
        LegacyPoseRotations.rotateYDegrees(pose, -yaw);
        LegacyPoseRotations.rotateXDegrees(pose, 90 - (float) JetpackFlight.pitch(player, partial));
        LegacyPoseRotations.rotateYDegrees(pose, yaw);
        pose.translate(0, -1, 0);
    }
}
