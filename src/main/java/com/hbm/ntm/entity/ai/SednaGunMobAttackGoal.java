package com.hbm.ntm.entity.ai;

import com.hbm.ntm.item.SednaGunItem;
import com.hbm.ntm.network.HbmKeybind;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;

/**
 * Forge 1.20.1 counterpart of 1.7.10 {@code EntityAIFireGun}.  It intentionally
 * owns only mob pursuit/burst timing; Sedna's state, reload and projectile work
 * remains in {@link SednaGunItem}.
 */
public final class SednaGunMobAttackGoal extends Goal {
    private final Mob host;
    private int attackTimer;
    private FireState state = FireState.IDLE;
    private int stateTimer;

    public double attackMoveSpeed = 1.0D;
    public double maxRange = 20.0D;
    public int burstTime = 10;
    public int minWait = 10;
    public int maxWait = 40;
    public float inaccuracy = 30.0F;
    public boolean randomBurst = true;

    public SednaGunMobAttackGoal(Mob host) {
        this.host = host;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public static void ensureAttached(Mob mob) {
        if (mob == null) {
            return;
        }
        // Source MobUtil disables held-item drops even when the task already exists.
        mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        if (mob.goalSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof SednaGunMobAttackGoal)) {
            return;
        }
        mob.goalSelector.addGoal(3, new SednaGunMobAttackGoal(mob));
    }

    @Override
    public boolean canUse() {
        return host.getTarget() != null && gun(host.getMainHandItem()) != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse() && host.getTarget().isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        host.getNavigation().stop();
        attackTimer = 0;
        state = FireState.IDLE;
        stateTimer = 0;
        ItemStack stack = host.getMainHandItem();
        SednaGunItem gun = gun(stack);
        if (gun != null) {
            gun.npcHandleInput(host, host.getTarget(), stack, null);
        }
    }

    @Override
    public void tick() {
        LivingEntity target = host.getTarget();
        ItemStack stack = host.getMainHandItem();
        SednaGunItem gun = gun(stack);
        if (target == null || gun == null) {
            return;
        }

        // Source gun.onUpdate runs before this tick's input changes. In
        // particular, an automatic refire uses the previous held state/pose.
        gun.tickNpcGunRuntime(host, target, stack);

        double distanceSquared = host.distanceToSqr(target.getX(), target.getY(), target.getZ());
        boolean canSeeTarget = host.getSensing().hasLineOfSight(target);
        attackTimer = canSeeTarget ? attackTimer + 1 : 0;

        if (distanceSquared < maxRange * maxRange && attackTimer > 20) {
            host.getNavigation().stop();
        } else {
            host.getNavigation().moveTo(target, attackMoveSpeed);
        }
        host.getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (--stateTimer < 0) {
            stateTimer = 0;
            if (state == FireState.WAIT) {
                updateState(FireState.IDLE, 0, gun, target, stack);
            } else if (state != FireState.IDLE) {
                updateState(FireState.WAIT, waitDuration(), gun, target, stack);
            }
        } else if (state == FireState.FIRING) {
            pressPrimary(gun, target, stack);
        }

        if (!canSeeTarget || distanceSquared >= maxRange * maxRange || state != FireState.IDLE) {
            return;
        }
        if (!gun.npcHasLoadedRound(stack)) {
            updateState(FireState.RELOADING, 20, gun, target, stack);
            return;
        }
        if (gun.npcIsIdle(stack)) {
            int time = randomBurst ? host.getRandom().nextInt(Math.max(1, burstTime)) : burstTime;
            updateState(FireState.FIRING, time, gun, target, stack);
        }
    }

    private void updateState(FireState next, int ticks, SednaGunItem gun, LivingEntity target, ItemStack stack) {
        state = next;
        stateTimer = ticks;
        // EntityAIFireGun#updateState falls through from FIRING
        // to RELOADING and then clearKeybinds. Preserve those input edges.
        if (next == FireState.FIRING) {
            pressPrimary(gun, target, stack);
        }
        if (next == FireState.FIRING || next == FireState.RELOADING) {
            gun.npcHandleInput(host, target, stack, HbmKeybind.RELOAD);
        }
        gun.npcHandleInput(host, target, stack, null);
    }

    private void pressPrimary(SednaGunItem gun, LivingEntity target, ItemStack stack) {
        float spread = inaccuracy * (gun.npcHipfireSpread(stack) * 20.0F);
        host.setYHeadRot(host.getYHeadRot() + (host.getRandom().nextFloat() - 0.5F) * spread);
        host.setXRot(host.getXRot() + (host.getRandom().nextFloat() - 0.5F) * spread);
        host.setYRot(host.getYHeadRot());
        gun.npcHandleInput(host, target, stack, HbmKeybind.GUN_PRIMARY);
    }

    private int waitDuration() {
        int min = Math.max(0, minWait);
        int max = Math.max(min + 1, maxWait);
        return host.getRandom().nextInt(max - min) + min;
    }

    private static SednaGunItem gun(ItemStack stack) {
        return stack.getItem() instanceof SednaGunItem gun && gun.supportsNpcGunRuntime(stack) ? gun : null;
    }

    private enum FireState {
        IDLE,
        WAIT,
        FIRING,
        RELOADING
    }
}
