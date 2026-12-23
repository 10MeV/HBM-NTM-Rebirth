package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidJsonUtil;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.DrillbitItem;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class BedrockOreDepositBlockEntity extends BlockEntity implements com.hbm.ntm.api.block.LegacyLookOverlayProvider {
    private static final String TAG_RESOURCE = "resource";
    private static final String TAG_REQUIRED_FLUID = "required_fluid";
    private static final String TAG_REQUIRED_FLUID_AMOUNT = "required_fluid_amount";
    private static final String TAG_TIER = "tier";
    private static final String TAG_COLOR = "color";
    private static final String TAG_SHAPE = "shape";

    private ItemStack resource;
    private FluidType requiredFluid = HbmFluids.NONE;
    private int requiredFluidAmount;
    private int tier = 1;
    private int color;
    private int shape;

    public BedrockOreDepositBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BEDROCK_ORE_DEPOSIT.get(), pos, state);
        resource = defaultResource();
        color = defaultColor();
    }

    private ItemStack defaultResource() {
        return new ItemStack(getBlockState().is(ModBlocks.ORE_BEDROCK_COLTAN.get())
                ? ModItems.legacyItem("fragment_coltan").get() : ModItems.BEDROCK_ORE_BASE.get());
    }

    private int defaultColor() {
        return getBlockState().is(ModBlocks.ORE_BEDROCK_COLTAN.get()) ? 0xA0A000 : 0xD78A16;
    }

    public void configure(ItemStack resource, @Nullable FluidType requiredFluid, int requiredFluidAmount, int tier,
            int color, int shape) {
        this.resource = resource.copy();
        this.requiredFluid = requiredFluid == null ? HbmFluids.NONE : requiredFluid;
        this.requiredFluidAmount = Math.max(0, requiredFluidAmount);
        this.tier = Math.max(1, tier);
        this.color = color;
        this.shape = Math.floorMod(shape, 10);
        markConfigured();
    }

    public void configureCreative(ItemStack held, net.minecraft.util.RandomSource random) {
        if (held.getItem() instanceof com.hbm.ntm.item.DrillbitItem drill) {
            tier = drill.type().tier();
        } else {
            FluidType fluid = com.hbm.ntm.fluid.HbmFluidContainerRegistry.getFluidType(held);
            if (fluid != HbmFluids.NONE) {
                requiredFluid = fluid;
                requiredFluidAmount = com.hbm.ntm.fluid.HbmFluidContainerRegistry.getFluidContent(held, fluid);
            } else if (held.getItem() instanceof com.hbm.ntm.api.fluid.IFillableItem container) {
                FluidType contained = container.getFirstFluidType(held);
                if (contained != null) { requiredFluid = contained; requiredFluidAmount = container.getFill(held); }
            } else {
                resource = held.copy();
                shape = random.nextInt(10);
            }
        }
        markConfigured();
    }

    private void markConfigured() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    public ItemStack getResource() {
        return resource.copy();
    }

    public FluidType getRequiredFluid() {
        return requiredFluid;
    }

    public int getRequiredFluidAmount() {
        return requiredFluidAmount;
    }

    public int getTier() {
        return tier;
    }

    public int getColor() {
        return color;
    }

    public int getShape() {
        return shape;
    }

    @Nullable
    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        List<Component> lines = new ArrayList<>();
        if (!resource.isEmpty()) {
            lines.add(resource.getHoverName());
        }
        lines.add(Component.translatable("text.hbm_ntm_rebirth.a74972bd2d4d", tier));
        DrillbitItem.Type minimumDrill = DrillbitItem.Type.minimumForTier(tier);
        if (minimumDrill != null) {
            lines.add(Component.translatable("text.hbm_ntm_rebirth.bedrock_minimum_drillbit",
                    Component.translatable(minimumDrill.translationKey())));
        }
        if (requiredFluid != HbmFluids.NONE && requiredFluidAmount > 0) {
            MutableComponent requirement = Component.translatable("text.hbm_ntm_rebirth.192b73a38001", requiredFluidAmount);
            requirement.append(requiredFluid.getDisplayName());
            lines.add(requirement);
        }
        return LegacyLookOverlay.forBlock(this, lines);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!resource.isEmpty()) {
            tag.put(TAG_RESOURCE, resource.save(new CompoundTag()));
        }
        if (requiredFluid != HbmFluids.NONE && requiredFluidAmount > 0) {
            tag.putString(TAG_REQUIRED_FLUID, requiredFluid.getName());
            tag.putInt(TAG_REQUIRED_FLUID_AMOUNT, requiredFluidAmount);
        }
        tag.putInt(TAG_TIER, tier);
        tag.putInt(TAG_COLOR, color);
        tag.putInt(TAG_SHAPE, shape);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        resource = tag.contains(TAG_RESOURCE, Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound(TAG_RESOURCE)) : ItemStack.EMPTY;
        if (resource.isEmpty()) {
            resource = defaultResource();
        }
        requiredFluid = tag.contains(TAG_REQUIRED_FLUID, Tag.TAG_STRING)
                ? HbmFluidJsonUtil.readFluidReference(tag.getString(TAG_REQUIRED_FLUID))
                : HbmFluids.NONE;
        requiredFluidAmount = tag.getInt(TAG_REQUIRED_FLUID_AMOUNT);
        tier = Math.max(1, tag.getInt(TAG_TIER));
        color = tag.contains(TAG_COLOR) ? tag.getInt(TAG_COLOR) : defaultColor();
        shape = Math.floorMod(tag.getInt(TAG_SHAPE), 10);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) load(packet.getTag());
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
