package com.hbm.ntm.block;

import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.radiation.HazardType;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.radiation.RadiationUtil;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

@SuppressWarnings("deprecation")
public class LegacyCoriumFiniteBlock extends Block implements LiquidBlockContainer {
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 5);
    public static final int LEGACY_PLACED_META = 4;
    public static final int LEGACY_RBMK_META = 5;
    public static final int QUANTA_PER_BLOCK = 5;
    private static final Direction[] VECTOR_ORDER = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};
    private static final Direction[] FLOW_ORDER = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final int TICK_RATE = 30;

    public LegacyCoriumFiniteBlock(Properties properties) {
        super(properties.randomTicks());
        // World#setBlock(block) uses meta0; GenericFiniteFluid#onBlockPlaced
        // supplies meta4 only for ordinary item placement.
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0));
    }

    public BlockState legacyState(int meta) {
        return defaultBlockState().setValue(LEVEL, Math.max(0, Math.min(5, meta)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && state.getBlock() != oldState.getBlock()) {
            level.scheduleTick(pos, this, TICK_RATE);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return legacyState(LEGACY_PLACED_META);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
            BlockPos neighborPos, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, TICK_RATE);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        tick(state, level, pos, random);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos).is(this)) return;
        spreadFiniteCorium(level, pos, random);
        // CoriumFinite checks the original position AFTER the parent finite-fluid tick,
        // even if that tick moved the liquid or exchanged it with another fluid.
        if (random.nextInt(10) == 0 && !level.getBlockState(pos.below()).is(this)) {
            Block solid = ModBlocks.legacyBlock(random.nextInt(3) == 0
                    ? "block_corium" : "block_corium_cobble").get();
            level.setBlock(pos, solid.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void spreadFiniteCorium(ServerLevel level, BlockPos pos, RandomSource random) {
        int previous = getQuantaValue(level, pos);
        int remaining = tryToFlowVerticallyInto(level, pos, previous);
        if (remaining < 1) return;
        boolean changed = remaining != previous;
        if (remaining == 1) {
            if (changed) setCorium(level, pos, remaining, Block.UPDATE_CLIENTS);
            return;
        }

        // Forge 1.7.10 clears all four displaceable neighbors before reading any
        // neighbor quantities. The reads themselves must never erode blocks.
        for (Direction direction : FLOW_ORDER) {
            BlockPos target = pos.relative(direction);
            if (displaceIfPossible(level, target, level.getBlockState(target))) {
                level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        int[] neighbors = new int[4];
        int total = remaining;
        int count = 1;
        for (int i = 0; i < FLOW_ORDER.length; i++) {
            neighbors[i] = getQuantaValueBelow(level, pos.relative(FLOW_ORDER[i]), remaining - 1);
            if (neighbors[i] >= 0) {
                total += neighbors[i];
                count++;
            }
        }
        if (count == 1) {
            if (changed) setCorium(level, pos, remaining, Block.UPDATE_CLIENTS);
            return;
        }
        int each = total / count;
        int remainder = total % count;
        for (int i = 0; i < FLOW_ORDER.length; i++) {
            if (neighbors[i] < 0) continue;
            int amount = each;
            // Preserve the original N/S/W/E random calls and remainder ownership.
            if (remainder == count || remainder > 1 && random.nextInt(count - remainder) != 0) {
                amount++;
                remainder--;
            }
            if (amount != neighbors[i]) {
                BlockPos target = pos.relative(FLOW_ORDER[i]);
                setCorium(level, target, amount, amount == 0 ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
                level.scheduleTick(target, this, TICK_RATE);
            }
            count--;
        }
        setCorium(level, pos, each + (remainder > 0 ? 1 : 0), Block.UPDATE_CLIENTS);
    }

    private int tryToFlowVerticallyInto(ServerLevel level, BlockPos pos, int amount) {
        BlockPos below = pos.below();
        if (level.isOutsideBuildHeight(below)) {
            level.removeBlock(pos, false);
            return 0;
        }
        int other = getQuantaValueBelow(level, below, QUANTA_PER_BLOCK);
        if (other >= 0) {
            int total = other + amount;
            setCorium(level, below, Math.min(total, QUANTA_PER_BLOCK), Block.UPDATE_ALL);
            level.scheduleTick(below, this, TICK_RATE);
            if (total > QUANTA_PER_BLOCK) return total - QUANTA_PER_BLOCK;
            level.removeBlock(pos, false);
            return 0;
        }
        BlockState belowState = level.getBlockState(below);
        // Old getDensity recognizes Forge fluid blocks, never vanilla water/lava
        // or the fluid stored inside a waterlogged solid.
        if (belowState.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock
                && belowState.getFluidState().getType() instanceof net.minecraftforge.fluids.ForgeFlowingFluid) {
            if (belowState.getFluidState().getFluidType().getDensity() < 600_000) {
                setCorium(level, below, amount, Block.UPDATE_ALL);
                level.setBlock(pos, belowState, Block.UPDATE_ALL);
                level.scheduleTick(below, this, TICK_RATE);
                level.scheduleTick(pos, belowState.getFluidState().getType(),
                        belowState.getFluidState().getType().getTickDelay(level));
                return 0;
            }
        } else if (displaceIfPossible(level, below, belowState)) {
            setCorium(level, below, amount, Block.UPDATE_ALL);
            level.scheduleTick(below, this, TICK_RATE);
            level.removeBlock(pos, false);
            return 0;
        }
        return amount;
    }

    public int getQuantaValue(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() ? 0 : state.is(this) ? state.getValue(LEVEL) + 1 : -1;
    }

    private int getQuantaValueBelow(BlockGetter level, BlockPos pos, int lowerThan) {
        int value = getQuantaValue(level, pos);
        return value >= lowerThan ? -1 : value;
    }

    private void setCorium(ServerLevel level, BlockPos pos, int amount, int flags) {
        level.setBlock(pos, amount == 0 ? Blocks.AIR.defaultBlockState() : legacyState(amount - 1), flags);
    }

    /** BlockFluidBase flow vector, also used by the chunk model's flowing UVs. */
    public Vec3 getFlowVector(BlockGetter level, BlockPos pos) {
        int decay = QUANTA_PER_BLOCK - getQuantaValue(level, pos);
        Vec3 flow = Vec3.ZERO;
        for (Direction direction : VECTOR_ORDER) {
            BlockPos neighbor = pos.relative(direction);
            int otherDecay = QUANTA_PER_BLOCK - getQuantaValue(level, neighbor);
            if (otherDecay >= QUANTA_PER_BLOCK) {
                if (!level.getBlockState(neighbor).blocksMotion()) {
                    otherDecay = QUANTA_PER_BLOCK - getQuantaValue(level, neighbor.below());
                    if (otherDecay >= 0) {
                        int power = otherDecay - (decay - QUANTA_PER_BLOCK);
                        flow = flow.add(direction.getStepX() * power, 0, direction.getStepZ() * power);
                    }
                }
            } else if (otherDecay >= 0) {
                int power = otherDecay - decay;
                flow = flow.add(direction.getStepX() * power, 0, direction.getStepZ() * power);
            }
        }
        if (level.getBlockState(pos.above()).is(this)) {
            for (Direction direction : FLOW_ORDER) {
                if (level.getBlockState(pos.relative(direction)).isSolid()
                        || level.getBlockState(pos.above().relative(direction)).isSolid()) {
                    flow = flow.normalize().add(0, -6, 0);
                    break;
                }
            }
        }
        return flow.normalize();
    }

    /** Forge RenderBlockFluid's sample, not vanilla liquid decay/height. */
    public float getRenderHeight(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockState above = level.getBlockState(pos.above());
        if (state.is(this)) {
            if (isLegacyLiquid(above)) return 1.0F;
            if (state.getValue(LEVEL) == QUANTA_PER_BLOCK - 1) return 0.875F;
        }
        return !state.isSolid() && above.is(this) ? 1.0F
                : getQuantaValue(level, pos) / (float) QUANTA_PER_BLOCK * 0.875F;
    }

    public static float averageRenderHeight(float... samples) {
        float total = 0, end = 0;
        int count = 0;
        for (float sample : samples) {
            if (sample >= 0.875F && end != 1.0F) end = sample;
            if (sample >= 0) { total += sample; count++; }
        }
        return end == 0 ? total / count : end;
    }

    public boolean canDisplace(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        }
        if (isLegacyLiquid(state)) {
            return true;
        }
        float resistance = (float) (Math.sqrt(Math.max(0.0F, com.hbm.ntm.util.HbmBlockStateUtil.rawExplosionResistance(state, level, pos))) * 3.0D);
        return resistance < 1.0F || RandomSource.create().nextInt((int) resistance) == 0;
    }

    public boolean displaceIfPossible(BlockGetter level, BlockPos pos, BlockState state) {
        return !isLegacyLiquid(state) && canDisplace(level, pos, state);
    }

    private static boolean isLegacyLiquid(BlockState state) {
        return com.hbm.ntm.explosion.LegacyExplosionFluidCleanup.isLegacyLiquidBlock(state)
                || state.getBlock() instanceof LegacyMudBlock;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        entity.makeStuckInBlock(state, new Vec3(0.25D, 0.05D, 0.25D));
        entity.setSecondsOnFire(3);
        EntityDamageUtil.attackEntityFromNt(entity, ModDamageSources.radiation(level), 2.0F);
        if (entity instanceof LivingEntity living) {
            RadiationUtil.contaminate(living, HazardType.RADIATION, RadiationUtil.ContaminationType.CREATIVE, 1.0F);
        }
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return false;
    }

    // ModBlocks.fluidcorium blocked incoming flow but retained MaterialLiquid.isSolid() == false.
    // Reject flow at the container check without turning a finite pool into solid ground.
    @Override
    public boolean canPlaceLiquid(BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        return false;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // BlockFluidFinite.canCollideCheck(meta, false) is false: ordinary
        // outline/mining rays pass through the liquid, irrespective of volume.
        return Shapes.empty();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return true;
    }
}
