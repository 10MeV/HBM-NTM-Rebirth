package com.hbm.ntm.item;

import com.hbm.ntm.bullet.BulletBehaviorTag;
import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.util.ArmorUtil;
import com.hbm.ntm.util.Vec3NT;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class ChargeThrowerItem extends SednaGunItem {
    public static final String KEY_LAST_HOOK = "lasthook";

    public ChargeThrowerItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties, gunConfig);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (gunState(stack, 0) == SednaGunConfig.GunState.RELOADING && getLastHook(stack) != -1) {
            setLastHook(stack, -1);
        }
        if (!selected || !(entity instanceof Player player)) {
            if (getLastHook(stack) != -1) {
                setLastHook(stack, -1);
            }
            return;
        }
        applyHookMotion(stack, player);
    }

    private void applyHookMotion(ItemStack stack, Player player) {
        Entity entity = player.level().getEntity(getLastHook(stack));
        if (!(entity instanceof BulletProjectileEntity bullet) || !bullet.isAlive()
                || bullet.config() == null
                || !bullet.config().hasBehavior(BulletBehaviorTag.CHARGE_HOOK_STICK)
                || !(bullet.legacyMovementSpeed() < 0.01D)) {
            return;
        }

        Vec3NT delta = new Vec3NT(bullet.getX() - player.getX(),
                bullet.getY() - player.getY() - player.getEyeHeight(), bullet.getZ() - player.getZ());
        double line = delta.lengthVector();
        if (HbmPlayerProperties.getKeyPressed(player, HbmKeybind.GUN_PRIMARY)) {
            delta.normalizeSelf().multiply(0.1D);
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(new Vec3(motion.x + delta.xCoord, motion.y + (delta.yCoord + 0.04D),
                    motion.z + delta.zCoord));
            player.hurtMarked = true;
            if (!player.level().isClientSide() && line < 2.0D) {
                bullet.applyLegacyExplosionDeath();
            }
        } else if (!HbmPlayerProperties.getKeyPressed(player, HbmKeybind.GUN_SECONDARY)) {
            constrainToHookLength(player, bullet, line);
        } else {
            player.setDeltaMovement(player.getDeltaMovement().scale(0.5D));
            player.hurtMarked = true;
        }

        if (player.getDeltaMovement().y > -0.1D) {
            player.fallDistance = 0.0F;
        }
        ArmorUtil.resetFlightTime(player);
    }

    private void constrainToHookLength(Player player, BulletProjectileEntity bullet, double line) {
        Vec3 motion = player.getDeltaMovement();
        Vec3NT next = new Vec3NT(player.getX() + motion.x, player.getY() + player.getEyeHeight() + motion.y,
                player.getZ() + motion.z);
        Vec3NT delta = new Vec3NT(bullet.getX() - next.xCoord, bullet.getY() - next.yCoord,
                bullet.getZ() - next.zCoord);
        if (delta.lengthVector() > line) {
            delta.normalizeSelf().multiply(line);
            Vec3NT newNext = new Vec3NT(bullet.getX() - delta.xCoord, bullet.getY() - delta.yCoord,
                    bullet.getZ() - delta.zCoord);
            Vec3NT velocity = new Vec3NT(newNext.xCoord - player.getX(),
                    newNext.yCoord - player.getY() - player.getEyeHeight(), newNext.zCoord - player.getZ());
            if (velocity.lengthVector() < 3.0D) {
                player.setDeltaMovement(velocity.immutable());
                player.hurtMarked = true;
            }
        }
    }

    public static int getLastHook(ItemStack stack) {
        return stack.getTag() == null || !stack.getTag().contains(KEY_LAST_HOOK)
                ? 0
                : stack.getTag().getInt(KEY_LAST_HOOK);
    }

    public static void setLastHook(ItemStack stack, int value) {
        stack.getOrCreateTag().putInt(KEY_LAST_HOOK, value);
    }
}
