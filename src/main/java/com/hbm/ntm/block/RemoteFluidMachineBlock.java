package com.hbm.ntm.block;

import com.hbm.ntm.api.fluid.IFluidIdentifierItem;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.blockentity.CatalyticCrackerBlockEntity;
import com.hbm.ntm.blockentity.CatalyticReformerBlockEntity;
import com.hbm.ntm.blockentity.CokerBlockEntity;
import com.hbm.ntm.blockentity.FractionTowerBlockEntity;
import com.hbm.ntm.blockentity.HydrotreaterBlockEntity;
import com.hbm.ntm.blockentity.LegacyRemoteFluidMachineBlockEntity;
import com.hbm.ntm.blockentity.VacuumDistillBlockEntity;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class RemoteFluidMachineBlock extends LegacyVisibleMultiblockMachineBlock {
    private final Kind kind;

    public RemoteFluidMachineBlock(Properties properties, LegacyMachineDefinition definition, Kind kind) {
        super(properties, definition);
        this.kind = kind;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return usesChunkBakedStaticModel()
                ? LegacyMachineRenderShapes.chunkBakedStaticOrEntity()
                : super.getRenderShape(state);
    }

    public boolean usesChunkBakedStaticModel() {
        return kind != Kind.COKER;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (kind) {
            case CATALYTIC_CRACKER -> new CatalyticCrackerBlockEntity(pos, state);
            case CATALYTIC_REFORMER -> new CatalyticReformerBlockEntity(pos, state);
            case VACUUM_DISTILL -> new VacuumDistillBlockEntity(pos, state);
            case FRACTION_TOWER -> new FractionTowerBlockEntity(pos, state);
            case HYDROTREATER -> new HydrotreaterBlockEntity(pos, state);
            case COKER -> new CokerBlockEntity(pos, state);
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (resolveCoreBlockEntity(level, pos) instanceof LegacyRemoteFluidMachineBlockEntity machine) {
            ItemStack held = player.getItemInHand(hand);
            if (!player.isShiftKeyDown()
                    && machine.canSetInputTypeWithIdentifier()
                    && held.getItem() instanceof IFluidIdentifierItem identifier) {
                if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                    if (machine instanceof FractionTowerBlockEntity fractionTower && !fractionTower.isBottomSegment()) {
                        serverPlayer.displayClientMessage(
                                Component.translatable("text.hbm_ntm_rebirth.3af04e7c30eb")
                                        .withStyle(ChatFormatting.RED), false);
                        return InteractionResult.CONSUME;
                    }
                    FluidType type = identifier.getIdentifiedFluid(level, machine.getBlockPos(), held);
                    if (machine.setInputTypeFromIdentifier(type)) {
                        serverPlayer.displayClientMessage(Component.translatable("text.hbm_ntm_rebirth.67a32a7a4d42")
                                .withStyle(ChatFormatting.YELLOW)
                                .append(type.getDisplayName())
                                .append(Component.literal("!").withStyle(ChatFormatting.YELLOW)), true);
                        level.sendBlockUpdated(machine.getBlockPos(), machine.getBlockState(),
                                machine.getBlockState(), Block.UPDATE_CLIENTS);
                        return InteractionResult.CONSUME;
                    }
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (player.isShiftKeyDown()) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (machine.hasLegacyGui()) {
                if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                    NetworkHooks.openScreen(serverPlayer, machine, machine.getBlockPos());
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // The two no-GUI identifier machines had an intentionally asymmetric legacy interaction:
            // the client consumed an ordinary non-sneaking click while the server returned false.
            // Preserve that boundary so a held item's client use does not bleed through the machine.
            if (machine.canSetInputTypeWithIdentifier()) {
                return level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.PASS;
            }
        }
        return InteractionResult.PASS;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (kind == Kind.VACUUM_DISTILL && type == ModBlockEntities.VACUUM_DISTILL.get()) {
            return level.isClientSide
                    ? (tickLevel, tickPos, tickState, blockEntity) ->
                    VacuumDistillBlockEntity.clientTick(tickLevel, tickPos, tickState,
                            (VacuumDistillBlockEntity) blockEntity)
                    : (tickLevel, tickPos, tickState, blockEntity) ->
                    VacuumDistillBlockEntity.serverTick(tickLevel, tickPos, tickState,
                            (VacuumDistillBlockEntity) blockEntity);
        }
        if (kind == Kind.COKER && type == ModBlockEntities.COKER.get()) {
            return level.isClientSide
                    ? (tickLevel, tickPos, tickState, blockEntity) ->
                    CokerBlockEntity.clientTick(tickLevel, tickPos, tickState,
                            (CokerBlockEntity) blockEntity)
                    : (tickLevel, tickPos, tickState, blockEntity) ->
                    CokerBlockEntity.serverTick(tickLevel, tickPos, tickState,
                            (CokerBlockEntity) blockEntity);
        }
        if (level.isClientSide) {
            return null;
        }
        if (kind == Kind.CATALYTIC_CRACKER && type == ModBlockEntities.CATALYTIC_CRACKER.get()) {
            return (tickLevel, tickPos, tickState, blockEntity) ->
                    CatalyticCrackerBlockEntity.serverTick(tickLevel, tickPos, tickState,
                            (CatalyticCrackerBlockEntity) blockEntity);
        }
        if (kind == Kind.CATALYTIC_REFORMER && type == ModBlockEntities.CATALYTIC_REFORMER.get()) {
            return (tickLevel, tickPos, tickState, blockEntity) ->
                    CatalyticReformerBlockEntity.serverTick(tickLevel, tickPos, tickState,
                            (CatalyticReformerBlockEntity) blockEntity);
        }
        if (kind == Kind.FRACTION_TOWER && type == ModBlockEntities.FRACTION_TOWER.get()) {
            return (tickLevel, tickPos, tickState, blockEntity) ->
                    FractionTowerBlockEntity.serverTick(tickLevel, tickPos, tickState,
                            (FractionTowerBlockEntity) blockEntity);
        }
        if (kind == Kind.HYDROTREATER && type == ModBlockEntities.HYDROTREATER.get()) {
            return (tickLevel, tickPos, tickState, blockEntity) ->
                    HydrotreaterBlockEntity.serverTick(tickLevel, tickPos, tickState,
                            (HydrotreaterBlockEntity) blockEntity);
        }
        return null;
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof LegacyRemoteFluidMachineBlockEntity machine) {
            for (ItemStack stack : machine.getDrops()) {
                Block.popResource(level, pos, stack);
            }
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        if (kind.hasPersistentBlockDrop()
                && builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof LegacyRemoteFluidMachineBlockEntity machine) {
            return List.of(machine.createPersistentBlockDrop(asItem()));
        }
        return super.getDrops(state, builder);
    }

    @Override
    public boolean dropFromExplosion(Explosion explosion) {
        return !kind.hasPersistentBlockDrop();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<net.minecraft.network.chat.Component> tooltip,
            TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        // MachineCoker#addInformation delegates to BlockDummyable's standard info tooltip.
        if (kind == Kind.COKER) {
            LegacyStandardInfoTooltip.append(tooltip, "machine_coker");
        }
        if (!kind.hasPersistentTooltip()) {
            return;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(HbmPersistentBlockState.TAG_PERSISTENT, Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag persistent = tag.getCompound(HbmPersistentBlockState.TAG_PERSISTENT);
        for (HbmFluidTank tank : readTooltipTanks(persistent, kind.persistentTankCount())) {
            tooltip.add(HbmFluidGuiHelper.tankInfo(tank, tank.getFill(), tank.getMaxFill())
                    .copy()
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    private static List<HbmFluidTank> readTooltipTanks(CompoundTag persistent, int count) {
        List<HbmFluidTank> tanks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            HbmFluidTank tank = new HbmFluidTank(HbmFluids.NONE, 0);
            tank.readFromNbt(persistent, Integer.toString(i));
            tanks.add(tank);
        }
        return tanks;
    }

    public enum Kind {
        CATALYTIC_CRACKER,
        CATALYTIC_REFORMER,
        VACUUM_DISTILL,
        FRACTION_TOWER,
        HYDROTREATER,
        COKER;

        public boolean hasPersistentBlockDrop() {
            return false;
        }

        public boolean hasPersistentTooltip() {
            return false;
        }

        public int persistentTankCount() {
            return switch (this) {
                case CATALYTIC_REFORMER, HYDROTREATER -> 4;
                case VACUUM_DISTILL -> 5;
                default -> 0;
            };
        }
    }
}
