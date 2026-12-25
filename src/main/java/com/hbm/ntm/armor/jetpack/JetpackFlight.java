package com.hbm.ntm.armor.jetpack;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.util.ArmorUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Legacy JetpackFlightModel* motion. Only the owner predicts motion. Trackers animate the server's state. */
public final class JetpackFlight {
    public static final ResourceLocation EVENT = new ResourceLocation(HbmNtm.MOD_ID, "jetpack_flight");
    private static final int ENABLED = 1;
    private static final int POWERED = 2;
    private static final int GLIDING = 4;

    public static final class State {
        private int flags = -1;
        private int pendingFlags = -1;
        private float lastExtension;
        private float extension;
        private double previousSpeed;
        private Vec3 lastServerPosition;
        private int lastServerTick;
        private int ignitionTick;
        private int inputEdges;
        private int inputTick;
        private ItemStack inputChest;

        // Consume a short press once, on the very next armor tick, even if the
        // release arrived in the same packet batch. Never bank shots during cooldown.
        public void press(ServerPlayer player, HbmKeybind key) {
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            if (inputChest != chest || inputTick != player.tickCount) inputEdges = 0;
            inputChest = chest;
            inputTick = player.tickCount;
            inputEdges |= 1 << key.ordinal();
        }

        private int takePresses(Player player) {
            if (inputEdges == 0) return 0;
            int edges = inputChest == player.getItemBySlot(EquipmentSlot.CHEST)
                    && player.tickCount - inputTick <= 1 ? inputEdges : 0;
            clearPresses();
            return edges;
        }

        public void clearPresses() {
            inputEdges = 0;
            inputChest = null;
        }

        public boolean powered() {
            return flags >= 0 && (flags & POWERED) != 0;
        }

        public boolean gliding() {
            return flags >= 0 && (flags & GLIDING) != 0;
        }

        public float extension(float partial) {
            return Mth.lerp(partial, lastExtension, extension);
        }

        public int ignitionTick() {
            return ignitionTick;
        }

        private void setFlags(Player player, int next) {
            if (!powered() && (next & POWERED) != 0) ignitionTick = player.tickCount;
            flags = next;
            pendingFlags = -1;
        }

        public boolean awaitingEquipment() {
            return pendingFlags >= 0;
        }

        private Vec3 recordPosition(Player player) {
            // ServerGamePacketListenerImpl resets xo/yo/zo immediately before the living tick.
            // Keep the immutable position reference and only calculate a delta on a firing tick.
            Vec3 previous = player.tickCount == lastServerTick + 1 ? lastServerPosition : null;
            lastServerPosition = player.isPassenger() ? null : player.position();
            lastServerTick = player.tickCount;
            return previous;
        }

        private void animate(Player player, JetpackMode mode) {
            if (player.level().isClientSide && gliding()) {
                // Legacy RenderPlayerEvent.Pre zeroes limbSwingAmount. Clear both interpolation ends.
                player.walkAnimation.setSpeed(0);
                player.walkAnimation.update(0, 0);
            }
            lastExtension = extension;
            boolean deploy = flags >= 0 && (flags & ENABLED) != 0 && mode.winged();
            extension = Mth.clamp(extension + (deploy ? 0.2F : -0.2F), 0, 1);
        }

        private CompoundTag snapshot() {
            CompoundTag tag = new CompoundTag();
            tag.putByte("flags", (byte) flags);
            return tag;
        }
    }

    public static void startTracking(ServerPlayer observer, Player wearer) {
        if (!ModularJetpackItem.equipped(wearer)) return;
        State state = HbmPlayerProperties.jetpack(wearer);
        if (state.flags >= 0) ModMessages.sendClientEntityEvent(observer, wearer, EVENT, state.snapshot());
    }

    public static void receive(Player player, CompoundTag tag) {
        if (player.isLocalPlayer()) return;
        State state = HbmPlayerProperties.jetpack(player);
        int next = tag.getByte("flags") & 7;
        if (ModularJetpackItem.equipped(player)) {
            state.setFlags(player, next);
        } else {
            // LivingTick can send a state change before vanilla sends the chest equipment.
            // Keep only the newest snapshot inactive until the first equipped tick or tracking ends.
            state.flags = -1;
            state.lastExtension = state.extension = 0;
            state.pendingFlags = next;
        }
    }

    public static boolean tick(Player player, ItemStack pack, boolean server) {
        State state = HbmPlayerProperties.jetpack(player);
        JetpackMode mode = ModularJetpackItem.mode(pack);
        int edges = server ? state.takePresses(player) : 0;
        Vec3 previous = server ? state.recordPosition(player) : null;
        if (!server) {
            state.previousSpeed = motion(player).length();
            if (!player.isLocalPlayer()) {
                if (state.awaitingEquipment()) state.setFlags(player, state.pendingFlags);
                state.animate(player, mode);
                return false;
            }
        }

        int cooldown = pack.hasTag() ? pack.getTag().getInt(ModularJetpackItem.COOLDOWN) : 0;
        boolean dirty = cooldown > 1;
        if (dirty) pack.getOrCreateTag().putInt(ModularJetpackItem.COOLDOWN, cooldown - 1);
        if (server && player instanceof ServerPlayer shooter) {
            if (player.onGround() && pressed(player, edges, HbmKeybind.RELOAD)) {
                dirty |= JetpackGuns.reload(shooter, pack);
            }
            int change = (pressed(player, edges, HbmKeybind.THROTTLE_UP_JETPACK) ? 1 : 0)
                    - (pressed(player, edges, HbmKeybind.THROTTLE_DOWN_JETPACK) ? 1 : 0);
            if (change != 0) {
                double before = ModularJetpackItem.throttle(pack);
                double after = Mth.clamp(before + change / 60D, 0, 1);
                if (before != after) {
                    ModularJetpackItem.setThrottle(pack, after);
                    dirty = true;
                }
            }
        }

        boolean enabled = HbmPlayerProperties.isBackpackEnabled(player) && !player.isPassenger();
        boolean airborne = !player.onGround() && !player.getAbilities().flying;
        int flags = enabled ? ENABLED : 0;
        if (enabled) {
            ArmorUtil.resetFlightTime(player);
            if (server && player instanceof ServerPlayer shooter && cooldown <= 1 && airborne && mode.winged()
                    && pressed(player, edges, HbmKeybind.GUN_JETPACK)) {
                Vec3 velocity = previous == null ? player.getDeltaMovement() : player.position().subtract(previous);
                if (velocity.lengthSqr() >= 100) velocity = player.getDeltaMovement(); // teleport
                dirty |= JetpackGuns.fire(shooter, pack, velocity);
            }
            if (mode.supported(pack)) {
                if (mode.winged() && airborne) flags |= GLIDING;
                boolean powered = fly(player, pack, mode);
                if (powered) {
                    flags |= POWERED;
                    dirty = true;
                }
                // ServerPlayer motion is not the client's accepted displacement. Its
                // fall distance is handled at doCheckFallDamage, before accumulation.
                if (!server && safeDescent(player, mode, powered, player.getDeltaMovement().y)) {
                    player.resetFallDistance();
                }
            }
        }
        if (state.flags != flags) {
            state.setFlags(player, flags);
            if (server && player.isAddedToWorld()) ModMessages.sendClientEntityEvent(player, EVENT, state.snapshot());
        }
        state.animate(player, mode);
        return dirty;
    }

    private static boolean pressed(Player player, int edges, HbmKeybind key) {
        return (edges & (1 << key.ordinal())) != 0 || HbmPlayerProperties.getKeyPressed(player, key);
    }

    /** Called before vanilla accounts for an accepted server movement packet. */
    public static void beforeCheckFallDamage(ServerPlayer player, double movementY, boolean onGround) {
        // A clipped landing step (or a rotation-only packet) cannot prove that a
        // fast fall was braked. Clear only during actual airborne movement.
        if (onGround || !Double.isFinite(movementY) || movementY == 0
                || !HbmPlayerProperties.isBackpackEnabled(player)
                || player.isPassenger() || !ModularJetpackItem.equipped(player)) return;
        ItemStack pack = ModularJetpackItem.worn(player);
        JetpackMode mode = ModularJetpackItem.mode(pack);
        if (!mode.supported(pack)) return;
        int cost = isHover(mode) ? ModularJetpackItem.consumption(pack) : 0;
        boolean powered = cost > 0 && ModularJetpackItem.getFuel(pack) >= cost;
        if (safeDescent(player, mode, powered, movementY)) player.resetFallDistance();
    }

    private static boolean isHover(JetpackMode mode) {
        return mode == JetpackMode.TILT_HOVER || mode == JetpackMode.STABILIZER_HOVER;
    }

    private static boolean safeDescent(Player player, JetpackMode mode, boolean powered, double y) {
        if (y > -0.2) return true; // JetpackModular's original slow-descent contract.
        if (!isHover(mode) || !powered) return false;
        // hoverBrake permits -0.3 while sneaking. Client travel then applies
        // gravity and vertical drag before the next client-end armor tick.
        double gravity = player.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_GRAVITY.get());
        return y >= (-0.3 - gravity) * 0.98 - 1.0E-6;
    }

    private static boolean fly(Player player, ItemStack pack, JetpackMode mode) {
        boolean hover = isHover(mode);
        // The caller has already checked the backpack toggle. Passive glide needs no engine reads.
        boolean jump = mode != JetpackMode.GLIDE && HbmPlayerProperties.getKeyPressed(player, HbmKeybind.JETPACK);
        boolean requested = hover ? !player.onGround() : jump;
        int cost = requested ? ModularJetpackItem.consumption(pack) : 0;
        int fuel = cost > 0 ? ModularJetpackItem.getFuel(pack) : 0;
        boolean running = cost > 0 && fuel >= cost;
        Vec3 velocity = player.getDeltaMovement();
        if (running) {
            JetpackPart engine = JetpackPart.in(pack, JetpackPart.Slot.ENGINE);
            JetpackPart tank = JetpackPart.in(pack, JetpackPart.Slot.TANK);
            double power = engine.velocity * ModularJetpackItem.throttle(pack) * tank.velocity;
            if (mode.stabilized()) {
                if (jump) velocity = velocity.add(0, power, 0);
            } else if (mode == JetpackMode.POWERED_GLIDER) {
                velocity = velocity.add(player.getLookAngle().scale(power));
            } else {
                // A level view points the thrust straight up. Looking down tilts it forward.
                double pitch = Math.toRadians(hover ? Mth.clamp(player.getXRot(), -10, 10) : player.getXRot());
                double yaw = Math.toRadians(player.getYRot());
                double forward = Math.sin(pitch) * power;
                velocity = velocity.add(-Math.sin(yaw) * forward, jump ? Math.cos(pitch) * power : 0, Math.cos(yaw) * forward);
            }
            if (hover) velocity = brake(player, velocity);
            ModularJetpackItem.setFuel(pack, fuel - cost);
        }

        if (mode.winged() && !player.onGround() && !player.getAbilities().flying) {
            Vec3 heading = player.getLookAngle();
            double speed = velocity.length();
            double glide = Mth.clamp((speed - 0.2) / 2, 0, 1);
            Vec3 result = velocity.scale(1 - glide).add(heading.scale(speed * glide));
            velocity = new Vec3(result.x / 0.925, result.y / (0.95 + Math.max(heading.y, 0) * 0.15), result.z / 0.925);
        }
        if (velocity != player.getDeltaMovement()) {
            player.setDeltaMovement(velocity);
            player.hasImpulse = true;
        }
        return running;
    }

    private static Vec3 brake(Player player, Vec3 velocity) {
        double y = velocity.y;
        if (player.isShiftKeyDown() && y >= -0.3) return velocity;
        if (y < -1) y += 0.2;
        else if (y < -0.1) y += 0.1;
        else if (y < 0) y = 0;
        if (y != 0) return new Vec3(velocity.x, y, velocity.z);
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new Vec3(velocity.x + (player.xxa * cos - player.zza * sin) * 0.05, 0,
                velocity.z + (player.zza * cos + player.xxa * sin) * 0.05);
    }

    /** Client-side tracker interpolation. Server weapons use consecutive equipped ticks instead. */
    private static Vec3 motion(Player player) {
        if (!player.isLocalPlayer()) {
            double dx = player.getX() - player.xo, dy = player.getY() - player.yo, dz = player.getZ() - player.zo;
            double distanceSqr = dx * dx + dy * dy + dz * dz;
            if (distanceSqr > 1e-9 && distanceSqr < 100) return new Vec3(dx, dy, dz);
        }
        return player.getDeltaMovement();
    }

    /** JetpackGuns#getPitch, also used by the player pose and the flight reticle. */
    public static double pitch(Player player, float partial) {
        return pitch(player, partial, motion(player));
    }

    static double pitch(Player player, float partial, Vec3 velocity) {
        double speed = velocity.length();
        if (speed < 1e-7) return 90;
        Vec3 heading = player.getLookAngle();
        double angle = Math.toDegrees(Math.acos(Mth.clamp(heading.dot(velocity) / (heading.length() * speed), -1, 1)));
        // BobMathUtil.getCrossAngle wraps a directly opposed heading to zero.
        double limit = angle >= 180 ? 0 : angle * 3 / 128;
        double interpolated = partial == 1 ? speed
                : Mth.lerp(partial, HbmPlayerProperties.jetpack(player).previousSpeed, speed);
        double fraction = limit <= 0.01 ? 1 : Mth.clamp(interpolated, 0.01, limit) / limit;
        return 90 - (player.getViewXRot(partial) + 90) * fraction;
    }

    private JetpackFlight() {}
}
