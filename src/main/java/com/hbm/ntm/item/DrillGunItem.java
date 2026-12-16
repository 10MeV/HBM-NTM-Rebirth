package com.hbm.ntm.item;

import com.hbm.ntm.api.fluid.IFillableItem;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.bullet.SednaMagazineConfig;
import com.hbm.ntm.bullet.SednaReceiverConfig;
import com.hbm.ntm.bullet.SednaWeaponModEvaluator;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.energy.HbmBatteryItemCapabilityProvider;
import com.hbm.ntm.energy.IBatteryItem;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFillableItemCapabilityProvider;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.sound.BlockBreakSoundBatch;
import com.hbm.ntm.util.RayTraceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class DrillGunItem extends SednaGunItem implements IFillableItem, IBatteryItem {
    private static final int LIQUID_CONSUMPTION = 10;
    private static final int TRANSFER_SPEED = 50;
    private static final double REACH = 5.0D;
    private static final float DT_NEGATION = 2.0F;
    private static final float PIERCING = 0.15F;
    private static final int BASE_AOE = 1;
    private static final int BASE_HARVEST_LEVEL = 2;
    private static final SednaWeaponModEvaluator.DrillStats BASE_STATS =
            new SednaWeaponModEvaluator.DrillStats(REACH, DT_NEGATION, PIERCING, BASE_AOE, BASE_HARVEST_LEVEL);

    public DrillGunItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties, gunConfig);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (level.isClientSide && entity instanceof Player player && player.isLocalPlayer()) {
            int animation = legacyAnimation(stack, 0);
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.hbm.ntm.client.DrillGunItemClient.tick(stack, level, entity, selected, animation));
        }
    }

    @Override
    public @Nullable ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        ICapabilityProvider fluid = new HbmFillableItemCapabilityProvider(stack, this, current -> {
            SednaMagazineConfig engine = effectiveEngineMagazine(current);
            return engine.kind() == SednaMagazineConfig.Kind.LIQUID_ENGINE ? engine.capacity() : 0;
        });
        ICapabilityProvider energy = new HbmBatteryItemCapabilityProvider(stack, this);
        return new CombinedCapabilityProvider(fluid, energy);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        // ItemGunDrill#canHarvestBlock in 1.7.10 returns true unconditionally.
        // The drill's harvest-level mod hook was exposed separately, but it did
        // not turn this player-held tool check into a tier gate.
        return true;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        // The legacy item has no destroy-speed override. Its instant drill action
        // is handled by XFactoryDrill#breakExtraBlock instead.
        return super.getDestroySpeed(stack, state);
    }

    /**
     * Client-side selection rendering must use the same mod-evaluated reach as the authoritative drill action.
     */
    public double highlightReach(ItemStack stack) {
        return drillStats(stack).reach();
    }

    /**
     * Client-side selection rendering must use the same mod-evaluated area as the authoritative drill action.
     */
    public int highlightArea(ItemStack stack) {
        return drillStats(stack).area();
    }

    @Override
    public boolean acceptsFluid(FluidType type, ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        return type != null && engine.kind() == SednaMagazineConfig.Kind.LIQUID_ENGINE
                && engine.acceptedFluidNames().contains(type.getName());
    }

    @Override
    public int tryFill(FluidType type, int amount, ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        if (engine.kind() != SednaMagazineConfig.Kind.LIQUID_ENGINE) {
            return 0;
        }
        int fill = getFill(stack);
        int toFill = Math.min(Math.min(amount, TRANSFER_SPEED), engine.capacity() - fill);
        setMagazineCount(stack, engine, fill + toFill);
        return amount - toFill;
    }

    @Override
    public boolean providesFluid(FluidType type, ItemStack stack) {
        return false;
    }

    @Override
    public int tryEmpty(FluidType type, int amount, ItemStack stack) {
        return amount;
    }

    @Override
    public FluidType getFirstFluidType(ItemStack stack) {
        return firstAcceptedFluid(stack);
    }

    @Override
    public int getFill(ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        return engine.kind() == SednaMagazineConfig.Kind.LIQUID_ENGINE ? magazineCount(stack, engine) : 0;
    }

    @Override
    public long getMaxCharge(ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        return engine.kind() == SednaMagazineConfig.Kind.ELECTRIC_ENGINE ? engine.capacity() : 0L;
    }

    @Override
    public long getChargeRate(ItemStack stack) {
        return 50_000L;
    }

    @Override
    public long getDischargeRate(ItemStack stack) {
        return 0L;
    }

    @Override
    public long getCharge(ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        return engine.kind() == SednaMagazineConfig.Kind.ELECTRIC_ENGINE ? magazineCount(stack, engine) : 0L;
    }

    @Override
    public void setCharge(ItemStack stack, long charge) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        if (engine.kind() == SednaMagazineConfig.Kind.ELECTRIC_ENGINE) {
            stack.getOrCreateTag().putInt(engine.nbtCountKey(), (int) charge);
        }
    }

    @Override
    public long chargeBattery(ItemStack stack, long amount) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        if (engine.kind() != SednaMagazineConfig.Kind.ELECTRIC_ENGINE) {
            return 0L;
        }
        int before = magazineCount(stack, engine);
        int after = Math.min(engine.capacity(), before + (int) amount);
        stack.getOrCreateTag().putInt(engine.nbtCountKey(), after);
        return (long) after - before;
    }

    @Override
    public long dischargeBattery(ItemStack stack, long amount) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        if (engine.kind() != SednaMagazineConfig.Kind.ELECTRIC_ENGINE) {
            return 0L;
        }
        int before = magazineCount(stack, engine);
        int after = Math.max(0, before - (int) amount);
        stack.getOrCreateTag().putInt(engine.nbtCountKey(), after);
        return (long) before - after;
    }

    @Override
    protected Optional<LoadedRound> getLoadedRound(Player player, ItemStack stack, SednaMagazineConfig magazine) {
        int amount = magazineCount(stack, magazine);
        if (amount <= 0) {
            return Optional.empty();
        }
        return Optional.of(new LoadedRound(LegacySednaRuntimeBulletConfigs.STONE, amount));
    }

    @Override
    protected void fire(Level level, Player player, ItemStack stack, GunParts gun, LoadedRound round) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (int shot = 0; shot < Math.max(1, gun.receiver().roundsPerCycle()); shot++) {
            if (magazineCount(stack, gun.magazine()) <= 0) {
                break;
            }
            fireDrillOperation(serverLevel, serverPlayer, stack, gun);
        }
    }

    private void fireDrillOperation(ServerLevel serverLevel, ServerPlayer serverPlayer, ItemStack stack, GunParts gun) {
        playLegacyAnimationImmediate(serverPlayer, stack, gun.mode().configIndex(), LEGACY_ANIM_CYCLE);
        SednaWeaponModEvaluator.DrillStats stats = drillStats(stack);
        HitResult hit = RayTraceUtil.getMouseOverLegacy(serverPlayer, stats.reach());
        if (hit instanceof EntityHitResult entityHit) {
            damageEntity(serverLevel, serverPlayer, entityHit.getEntity(), gun.receiver(), stats);
        } else if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            breakDrillArea(serverLevel, serverPlayer, stack, blockHit.getBlockPos(), stats);
        }
        consumeOperation(stack);
        int configIndex = gun.mode().configIndex();
        stack.getOrCreateTag().putFloat("wear_" + configIndex,
                Math.min(wear(stack, configIndex), gun.mode().durability()));
    }

    private void damageEntity(ServerLevel level, ServerPlayer player, Entity target, SednaReceiverConfig receiver,
            SednaWeaponModEvaluator.DrillStats stats) {
        if (target == player) {
            return;
        }
        if (!(target instanceof LivingEntity)) {
            target.hurt(level.damageSources().playerAttack(player), receiver.baseDamage());
            return;
        }
        EntityDamageUtil.attackEntityFromNt(target, level.damageSources().playerAttack(player),
                receiver.baseDamage(), true, true, 0.1F, stats.dtNegation(), stats.piercing());
    }

    private void breakDrillArea(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos origin,
            SednaWeaponModEvaluator.DrillStats stats) {
        int aoe = player.isShiftKeyDown() ? 0 : stats.area();
        // Preserve every native 2001 particle event, but cap the simultaneous
        // break sounds across this one operation (up to 343 blocks) to one.
        try (BlockBreakSoundBatch ignored = BlockBreakSoundBatch.begin(level, origin, aoe)) {
            breakDrillBlocks(level, player, origin, aoe);
        }
    }

    private void breakDrillBlocks(ServerLevel level, ServerPlayer player, BlockPos origin, int aoe) {
        boolean didPlink = false;
        for (int dx = -aoe; dx <= aoe; dx++) {
            for (int dy = -aoe; dy <= aoe; dy++) {
                for (int dz = -aoe; dz <= aoe; dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    if (!breakExtraBlock(level, player, pos) && !didPlink) {
                        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_BREAK,
                                SoundSource.PLAYERS, 0.5F, 0.8F + level.random.nextFloat() * 0.6F);
                        didPlink = true;
                    }
                }
            }
        }
    }

    private boolean breakExtraBlock(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return true;
        }
        if (!state.canHarvestBlock(level, pos, player)
                || (com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, level, pos) == -1.0F && state.getDestroyProgress(player, level, pos) == 0.0F)) {
            return false;
        }
        player.gameMode.destroyBlock(pos);
        if (level.getBlockState(pos).isAir()) {
            player.connection.send(new ClientboundLevelEventPacket(2001, pos, Block.getId(state), false));
        }
        return true;
    }

    private void consumeOperation(ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        setMagazineCount(stack, engine, Math.max(0, magazineCount(stack, engine) - operationCost(stack)));
    }

    private int operationCost(ItemStack stack) {
        return effectiveEngineMagazine(stack).kind() == SednaMagazineConfig.Kind.ELECTRIC_ENGINE
                ? 1_000
                : LIQUID_CONSUMPTION;
    }

    private FluidType firstAcceptedFluid(ItemStack stack) {
        SednaMagazineConfig engine = effectiveEngineMagazine(stack);
        if (engine.acceptedFluidNames().isEmpty()) {
            return HbmFluids.NONE;
        }
        return HbmFluids.fromName(engine.acceptedFluidNames().get(0));
    }

    private SednaMagazineConfig effectiveEngineMagazine(ItemStack stack) {
        SednaMagazineConfig base = gunConfig().magazines().stream()
                .filter(config -> config.kind() == SednaMagazineConfig.Kind.LIQUID_ENGINE)
                .findFirst()
                .orElseThrow();
        return stack.isEmpty()
                ? base
                : SednaWeaponModEvaluator.effectiveMagazine(stack, gunConfig().legacyName(), 0, base);
    }

    private SednaWeaponModEvaluator.DrillStats drillStats(ItemStack stack) {
        return stack.isEmpty()
                ? BASE_STATS
                : SednaWeaponModEvaluator.effectiveDrillStats(stack, 0, BASE_STATS);
    }

    private static final class CombinedCapabilityProvider implements ICapabilityProvider {
        private final ICapabilityProvider first;
        private final ICapabilityProvider second;

        private CombinedCapabilityProvider(ICapabilityProvider first, ICapabilityProvider second) {
            this.first = first;
            this.second = second;
        }

        @Override
        public <T> LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> capability,
                @Nullable net.minecraft.core.Direction side) {
            LazyOptional<T> result = first.getCapability(capability, side);
            return result.isPresent() ? result : second.getCapability(capability, side);
        }
    }
}
