package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.TrinketBlockEntity;
import com.hbm.ntm.client.TrinketInfoScreenBridge;
import com.hbm.ntm.item.TrinketBlockItem;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

@SuppressWarnings("deprecation")
public class TrinketBlock extends WaterloggedDecorativeEntityBlock {
    private static final VoxelShape BOBBLEHEAD_SHAPE = box(5.5D, 0.0D, 5.5D, 10.5D, 10.0D, 10.5D);
    private static final VoxelShape SNOWGLOBE_SHAPE = box(4.0D, 0.0D, 4.0D, 12.0D, 5.0D, 12.0D);
    private static final VoxelShape PLUSHIE_SHAPE = Shapes.block();

    private final TrinketVariant.Kind kind;
    private final VoxelShape shape;

    public TrinketBlock(BlockBehaviour.Properties properties, TrinketVariant.Kind kind) {
        super(properties);
        this.kind = kind;
        this.shape = switch (kind) {
            case BOBBLEHEAD -> BOBBLEHEAD_SHAPE;
            case SNOWGLOBE -> SNOWGLOBE_SHAPE;
            case PLUSHIE -> PLUSHIE_SHAPE;
        };
    }

    public TrinketVariant.Kind kind() {
        return kind;
    }

    @Override protected boolean allowsWaterlogging() { return kind != TrinketVariant.Kind.PLUSHIE; }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrinketBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.TRINKET.get(), TrinketBlockEntity::tick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof TrinketBlockEntity blockEntity) {
            int yaw = placer == null ? 0 : (((int) Math.floor((placer.getYRot() + 180.0F) * 16.0F / 360.0F + 0.5D)) & 15);
            blockEntity.setVariant(TrinketBlockItem.getVariant(stack));
            blockEntity.setYawSteps(yaw);
        }
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative() && level.getBlockEntity(pos) instanceof TrinketBlockEntity blockEntity) {
            for (ItemStack drop : com.hbm.ntm.itempool.HbmItemPoolRegistry.rollBlockActionTable(
                    (ServerLevel) level, new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                            "blocks/actions/" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_harvest"), pos, state, player)) {
                var entity = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, drop);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                level.addFreshEntity(entity);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof TrinketBlockEntity blockEntity) {
            return TrinketBlockItem.createStack(asItem(), blockEntity.variant());
        }
        return TrinketBlockItem.createStack(asItem(), TrinketVariant.firstCreativeVariant(kind));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof TrinketBlockEntity blockEntity)) {
            return InteractionResult.PASS;
        }
        if (kind == TrinketVariant.Kind.PLUSHIE) {
            if (TrinketVariant.name(kind,blockEntity.variant()).equals("TETO") && player.getItemInHand(hand).is(com.hbm.ntm.registry.ModItems.BUTTER.get())) {
                if (!level.isClientSide) {
                    blockEntity.setVariant(6); blockEntity.startSquish(); player.getItemInHand(hand).shrink(1);
                    level.playSound(null,pos,com.hbm.ntm.registry.ModSounds.PLAYER_GROAN.get(),SoundSource.BLOCKS,1F,2F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (level.isClientSide) {
                blockEntity.startSquish();
            } else {
                level.playSound(null, pos,
                        blockEntity.variant() == 3 ? ModSounds.BLOCK_HUNDUNS_MAGNIFICENT_HOWL.get()
                                : TrinketVariant.name(kind,blockEntity.variant()).equals("TETO") || TrinketVariant.name(kind,blockEntity.variant()).equals("FATO")
                                    ? ModSounds.BLOCK_TETO.get() : ModSounds.BLOCK_SQUEAKY_TOY.get(),
                        SoundSource.BLOCKS, blockEntity.variant() == 3 ? 100.0F : 0.25F,
                        TrinketVariant.name(kind,blockEntity.variant()).equals("FATO") ? .5F : 1F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (kind == TrinketVariant.Kind.BOBBLEHEAD || kind == TrinketVariant.Kind.SNOWGLOBE) {
            if (level.isClientSide) {
                int variant = blockEntity.variant();
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> TrinketInfoScreenBridge.open(kind, variant));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.updateNeighborsAt(pos, this);
        }
    }
}

