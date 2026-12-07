package com.hbm.ntm.item;

import com.hbm.ntm.entity.projectile.DynamiteStickEntity;
import com.hbm.ntm.registry.ModEntityTypes;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.BlockSource;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;

/** DispenserBehaviorHandler's three weapon registrations, using the shared grenade runtime. */
public final class LegacyGrenadeDispenser {
    public static void register() {
        DispenserBlock.registerBehavior(ModItems.GRENADE_UNIVERSAL.get(), new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                Direction facing = source.getBlockState().getValue(DispenserBlock.FACING);
                DynamiteStickEntity grenade = new DynamiteStickEntity(ModEntityTypes.DYNAMITE_STICK.get(), source.getLevel());
                grenade.setItem(stack.copyWithCount(1));
                grenade.setPos(source.x() + facing.getStepX() * 0.75D,
                        source.y() + facing.getStepY() * 0.75D, source.z() + facing.getStepZ() * 0.75D);
                double speed = UniversalGrenadeItem.getShell(stack).yeetForce();
                grenade.setDeltaMovement(facing.getStepX() * speed, facing.getStepY() * speed, facing.getStepZ() * speed);
                source.getLevel().addFreshEntity(grenade);
                stack.shrink(1);
                return stack;
            }
        });
        AbstractProjectileDispenseBehavior sticks = new AbstractProjectileDispenseBehavior() {
            @Override
            protected Projectile getProjectile(Level level, Position position, ItemStack stack) {
                DynamiteStickEntity grenade = new DynamiteStickEntity(ModEntityTypes.DYNAMITE_STICK.get(), level);
                grenade.setItem(stack.copyWithCount(1));
                grenade.setPos(position.x(), position.y(), position.z());
                return grenade;
            }
        };
        DispenserBlock.registerBehavior(ModItems.STICK_DYNAMITE.get(), sticks);
        DispenserBlock.registerBehavior(ModItems.STICK_DYNAMITE_FISHING.get(), sticks);
    }

    private LegacyGrenadeDispenser() { }
}
