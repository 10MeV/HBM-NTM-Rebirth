package com.hbm.ntm.item;

import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.Vec3NT;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class StingerGunItem extends SednaGunItem {
    private static final int CONFIG_INDEX = 0;
    private static final String KEY_PRIMARY = "mouse1_";
    private static final String KEY_SECONDARY = "mouse2_";
    private static final String KEY_LOCKING_ON = "lockingon";
    private static final String KEY_LOCKON_PROGRESS = "lockonprogress";
    private static final String KEY_LOCKON_TARGET = "lockontarget";
    private static final String KEY_LOCKED_ON = "lockedon";
    private static final double LOCKON_DISTANCE = 150.0D;
    private static final double LOCKON_ANGLE_DEGREES = 10.0D;
    private static final int LOCKON_TICKS = 60;

    public StingerGunItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties, gunConfig);
    }

    public boolean shouldRenderLegacyStingerCrosshair(ItemStack stack) {
        return isAiming(stack);
    }

    /** Source NBT counter consumed by the client-only ItemGunStinger lock-on carrier. */
    public int legacyLockonProgress(ItemStack stack) {
        return lockonProgress(stack);
    }

    /** Source {@code Orchestras.ORCHESTRA_STINGER} loop-sound predicate. */
    boolean isLegacyStingerLockAcquiring(ItemStack stack) {
        return lockonProgress(stack) > 0 && !isLockedOn(stack);
    }

    @Override
    public void handleKeybind(ServerPlayer player, ItemStack stack, HbmKeybind keybind, boolean pressed) {
        if (keybind == HbmKeybind.GUN_PRIMARY) {
            handlePrimary(player, stack, pressed);
            return;
        }
        if (keybind == HbmKeybind.GUN_SECONDARY) {
            handleSecondary(stack, pressed);
            return;
        }
        super.handleKeybind(player, stack, keybind, pressed);
    }

    private void handlePrimary(ServerPlayer player, ItemStack stack, boolean pressed) {
        if (!handleEdgeKey(stack, KEY_PRIMARY, CONFIG_INDEX, pressed) || !pressed) {
            return;
        }
        primaryParts(stack).ifPresent(gun -> clickPrimary(player, stack, gun));
    }

    private void handleSecondary(ItemStack stack, boolean pressed) {
        if (handleEdgeKey(stack, KEY_SECONDARY, CONFIG_INDEX, pressed)) {
            setLockingOn(stack, pressed);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        if (!selected) {
            if (isLockingOn(stack)) {
                setLockingOn(stack, false);
            }
            resetLockon(stack);
            return;
        }

        Optional<GunParts> parts = primaryParts(stack);
        if (parts.isEmpty() || !isLockingOn(stack) || !isAiming(stack)
                || getLoadedRound(player, stack, parts.get().magazine()).isEmpty()) {
            resetLockon(stack);
            return;
        }

        Entity target = findLockonTarget(player, LOCKON_DISTANCE, LOCKON_ANGLE_DEGREES);
        if (target == null) {
            if (!isLockedOn(stack)) {
                resetLockon(stack);
            }
            return;
        }

        if (!isLockedOn(stack) && target.getId() != lockonTargetId(stack)) {
            resetLockon(stack);
            setLockonTargetId(stack, target.getId());
        }
        progressLockon(player, stack);
    }

    @Override
    protected boolean canFireRound(Player player, ItemStack stack, GunParts gun) {
        return isLockedOn(stack);
    }



    @Nullable
    public static Entity findLockonTarget(ServerPlayer player, double distance, double angleThresholdDegrees) {
        if (player == null) return null;
        double x = player.getX();
        double y = player.getY() + player.getEyeHeight();
        double z = player.getZ();
        Vec3NT delta = new Vec3NT(player.getViewVector(1.0F)).multiply(distance);
        Vec3NT end = new Vec3NT(delta.immutable()).add(x, y, z);
        // ItemGunStinger#getLockonTarget rotates the already world-space end point around
        // the world origin before deriving its candidate AABB. Retain that observable
        // legacy quirk rather than broadening the scan cone with a modern approximation.
        Vec3NT left = new Vec3NT(delta.immutable()).add(x, y, z)
                .rotateAroundYDeg(-angleThresholdDegrees).add(0.0D, 10.0D, 0.0D);
        Vec3NT right = new Vec3NT(delta.immutable()).add(x, y, z)
                .rotateAroundYDeg(angleThresholdDegrees).add(0.0D, -10.0D, 0.0D);
        Vec3NT origin = new Vec3NT(x, y, z);
        AABB search = new AABB(
                Vec3NT.getMinX(end, left, right, origin), Vec3NT.getMinY(end, left, right, origin),
                Vec3NT.getMinZ(end, left, right, origin), Vec3NT.getMaxX(end, left, right, origin),
                Vec3NT.getMaxY(end, left, right, origin), Vec3NT.getMaxZ(end, left, right, origin));
        Entity closest = null;
        double closestAngle = 360.0D;
        Vec3NT toEntity = new Vec3NT();
        for (Entity entity : player.level().getEntities(player, search, candidate -> true)) {
            if (entity.getBbHeight() < 0.5F || !entity.isPickable()) continue;
            toEntity.setComponents(entity.getX() - x, entity.getY() + entity.getBbHeight() / 2.0D - y,
                    entity.getZ() - z);
            double product = toEntity.xCoord * delta.xCoord + toEntity.yCoord * delta.yCoord
                    + toEntity.zCoord * delta.zCoord;
            double bottom = toEntity.lengthVector() * delta.lengthVector();
            double angle = Math.abs(Math.acos(product / bottom) * 180.0D / Math.PI);
            if (angle < closestAngle && angle < angleThresholdDegrees) {
                closestAngle = angle;
                closest = entity;
            }
        }
        return closest;
    }

    private void progressLockon(ServerPlayer player, ItemStack stack) {
        int progress = lockonProgress(stack) + 1;
        setLockonProgress(stack, progress);
        if (progress >= LOCKON_TICKS && !isLockedOn(stack)) {
            LegacySoundPlayer.playLegacyTechBleep(player, 1.0F, 1.0F);
            setLockedOn(stack, true);
        }
    }

    private void resetLockon(ItemStack stack) {
        setLockonProgress(stack, 0);
        setLockedOn(stack, false);
    }

    private boolean isLockingOn(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(KEY_LOCKING_ON);
    }

    private void setLockingOn(ItemStack stack, boolean locking) {
        stack.getOrCreateTag().putBoolean(KEY_LOCKING_ON, locking);
    }

    private int lockonProgress(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(KEY_LOCKON_PROGRESS);
    }

    private void setLockonProgress(ItemStack stack, int progress) {
        stack.getOrCreateTag().putInt(KEY_LOCKON_PROGRESS, progress);
    }

    private int lockonTargetId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(KEY_LOCKON_TARGET);
    }

    private void setLockonTargetId(ItemStack stack, int targetId) {
        stack.getOrCreateTag().putInt(KEY_LOCKON_TARGET, targetId);
    }

    private boolean isLockedOn(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(KEY_LOCKED_ON);
    }

    private void setLockedOn(ItemStack stack, boolean locked) {
        stack.getOrCreateTag().putBoolean(KEY_LOCKED_ON, locked);
    }
}
