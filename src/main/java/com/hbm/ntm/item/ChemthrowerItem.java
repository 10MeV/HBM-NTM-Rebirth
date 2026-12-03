package com.hbm.ntm.item;

import com.hbm.ntm.api.fluid.IFillableItem;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.bullet.SednaMagazineConfig;
import com.hbm.ntm.bullet.SednaReceiverConfig;
import com.hbm.entity.projectile.EntityChemical;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFillableItemCapabilityProvider;
import com.hbm.ntm.fluid.HbmFluids;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class ChemthrowerItem extends SednaGunItem implements IFillableItem {
    public static final int CONSUMPTION = 3;
    public static final int TRANSFER_SPEED = 50;

    public ChemthrowerItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties, gunConfig);
    }

    @Override
    public @Nullable ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new HbmFillableItemCapabilityProvider(stack, this, magazine().capacity());
    }

    @Override
    public boolean acceptsFluid(FluidType type, ItemStack stack) {
        return type != null && (getFluidType(stack) == type || getFill(stack) == 0);
    }

    @Override
    public int tryFill(FluidType type, int amount, ItemStack stack) {
        if (!acceptsFluid(type, stack)) {
            return amount;
        }
        if (getFill(stack) == 0) {
            setFluidType(stack, type);
        }
        int fill = getFill(stack);
        int requested = magazine().capacity() - fill;
        int toFill = Math.min(Math.min(amount, requested), TRANSFER_SPEED);
        setFill(stack, fill + toFill);
        return amount - toFill;
    }

    @Override
    public boolean providesFluid(FluidType type, ItemStack stack) {
        return type != null && getFluidType(stack) == type;
    }

    @Override
    public int tryEmpty(FluidType type, int amount, ItemStack stack) {
        int toUnload = Math.min(Math.min(getFill(stack), amount), TRANSFER_SPEED);
        setFill(stack, getFill(stack) - toUnload);
        return toUnload;
    }

    @Override
    public FluidType getFirstFluidType(ItemStack stack) {
        return getFluidType(stack);
    }

    @Override
    public int getFill(ItemStack stack) {
        return magazineCount(stack, magazine());
    }

    @Override
    protected Optional<LoadedRound> getLoadedRound(Player player, ItemStack stack, SednaMagazineConfig magazine) {
        if (magazine.kind() != SednaMagazineConfig.Kind.FLUID || getFill(stack) < CONSUMPTION) {
            return Optional.empty();
        }
        return Optional.of(new LoadedRound(LegacySednaRuntimeBulletConfigs.FLAME_DIESEL, getFill(stack)));
    }

    @Override
    protected void fire(Level level, Player player, ItemStack stack, GunParts gun, LoadedRound round) {
        fireChemicalCycle(player, stack, gun);
    }

    protected boolean fireChemicalCycle(LivingEntity shooter, ItemStack stack, GunParts gun) {
        boolean fired = false;
        for (int shot = 0; shot < Math.max(1, gun.receiver().roundsPerCycle()); shot++) {
            if (!fireChemical(shooter, stack, gun)) {
                break;
            }
            fired = true;
        }
        return fired;
    }

    /** Source ItemGunChemthrower.LAMBDA_FIRE for both players and NPCs. */
    protected boolean fireChemical(LivingEntity shooter, ItemStack stack, GunParts gun) {
        FluidType type = getFluidType(stack);
        if (getFill(stack) < CONSUMPTION) {
            return false;
        }
        playLegacyAnimation(stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE);
        SednaReceiverConfig.Offset offset = gun.receiver().projectileOffset();
        EntityChemical chemical = new EntityChemical(shooter.level(), shooter, offset.side(), offset.up(), offset.forward());
        chemical.setFluid(type);
        shooter.level().addFreshEntity(chemical);
        setFill(stack, Math.max(0, getFill(stack) - CONSUMPTION));
        addWearClamped(stack, gun.mode().configIndex(), 1, gun.mode().durability());
        return true;
    }

    private FluidType getFluidType(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? HbmFluids.NONE : HbmFluids.fromId(tag.getInt(magazine().nbtTypeKey()));
    }

    private void setFluidType(ItemStack stack, FluidType type) {
        stack.getOrCreateTag().putInt(magazine().nbtTypeKey(), type == null ? HbmFluids.NONE.getId() : type.getId());
    }

    private void setFill(ItemStack stack, int amount) {
        setMagazineCount(stack, magazine(), amount);
    }

    private SednaMagazineConfig magazine() {
        return gunConfig().magazines().stream()
                .filter(config -> config.kind() == SednaMagazineConfig.Kind.FLUID)
                .findFirst()
                .orElseThrow();
    }
}
