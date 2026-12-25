package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.Mk2PileStructureBlock;
import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.bullet.BulletLaunchUtil;
import com.hbm.ntm.bullet.LegacyBulletConfigs;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.explosion.vnt.WeaponExplosionUtil;
import com.hbm.ntm.item.Mk2PileRodItem;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Saved geometric contract of one source-built 1.7.10 MK2 Pile cube. */
public final class Mk2PileCoreBlockEntity extends BlockEntity implements LegacyLookOverlayProvider,
        com.hbm.ntm.network.HbmLegacyLoadedTile {
    private final com.hbm.ntm.network.HbmLegacyLoadedTileState legacyLoadedTile =
            new com.hbm.ntm.network.HbmLegacyLoadedTileState();

    @Override
    public com.hbm.ntm.network.HbmLegacyLoadedTileState getLegacyLoadedTileState() { return legacyLoadedTile; }

    private int height;
    private int width;
    private int depth;
    private int left;
    private int up;
    private Direction facing = Direction.NORTH;
    private boolean restoring;
    private boolean meltingDown;
    private static boolean meltdownInProgress;
    private final List<Channel> fuelChannels = new ArrayList<>();
    private final List<Channel> ventilationChannels = new ArrayList<>();
    private final List<Channel> controlChannels = new ArrayList<>();
    private double highestHeat;

    public Mk2PileCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MK2_PILE_CORE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) Mk2PileStructureBlock.refreshConnectedTextureNeighborhood(level, worldPosition);
    }

    @Override
    public void setRemoved() {
        if (level != null) Mk2PileStructureBlock.refreshConnectedTextureNeighborhood(level, worldPosition);
        super.setRemoved();
    }

    public void configure(int height, int width, int depth, int left, int up, Direction facing) {
        this.height = height;
        this.width = width;
        this.depth = depth;
        this.left = left;
        this.up = up;
        this.facing = facing == null || !facing.getAxis().isHorizontal() ? Direction.NORTH : facing;
        setChanged();
    }

    public boolean isRestoring() {
        return restoring || meltingDown;
    }

    public static boolean isMeltdownInProgress() {
        return meltdownInProgress;
    }

    /** Removal of the block releases inventory; chunk retirement must only persist it. */
    public void ejectFuel() {
        for (Channel channel : fuelChannels) channel.ejectAll();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, Mk2PileCoreBlockEntity core) {
        core.runSimulation();
        core.handleVentilation();
        core.highestHeat = core.fuelChannels.stream().mapToDouble(channel -> channel.heat).max().orElse(0.0D);
        if (core.handleMeltdown()) return;
        core.setChanged();
        core.networkPackNT(25);
    }

    /** Source: TileEntityPileCore#handleMeltdown (strictly greater than 800). */
    private boolean handleMeltdown() {
        if (level == null || level.isClientSide || meltingDown || highestHeat <= 800.0D || fuelChannels.isEmpty()) {
            return false;
        }

        double averageX = 0.0D;
        double averageZ = 0.0D;
        for (Channel channel : fuelChannels) {
            averageX += channel.entry.getX() + 0.5D + channel.direction.getStepX() * (channel.length - 1) / 2.0D;
            averageZ += channel.entry.getZ() + 0.5D + channel.direction.getStepZ() * (channel.length - 1) / 2.0D;
        }
        averageX /= fuelChannels.size();
        averageZ /= fuelChannels.size();

        meltingDown = true;
        boolean previousMeltdown = meltdownInProgress;
        meltdownInProgress = true;
        try {
            // Legacy destroy() replaces only the core.  The following explosion removes the remaining structure.
            level.setBlock(worldPosition, ModBlocks.PILE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
            WeaponExplosionUtil.explodeStandard(level, averageX, worldPosition.getY() + up, averageZ, 15.0F,
                    null, true, true);

            for (int index = 0; index < 15; index++) {
                double verticalHeading = level.random.nextDouble() * 0.5D + 1.0D;
                BulletLaunchUtil.LaunchPlan launch = BulletLaunchUtil.directedMk4LaunchPlan(LegacyBulletConfigs.PILE_DEBRIS,
                        new Vec3(averageX, worldPosition.getY() + up + 1.0D, averageZ),
                        new Vec3(0.0D, verticalHeading, 0.0D), 1.0F, 0.35F, level.random);
                if (launch.valid()) {
                    BulletProjectileEntity fragment = BulletProjectileEntity.fromLaunchPlan(level, launch, null);
                    fragment.overrideDamage = 100.0F;
                    level.addFreshEntity(fragment);
                }
            }
        } finally {
            meltingDown = false;
            meltdownInProgress = previousMeltdown;
        }
        return true;
    }

    public boolean drillChannel(BlockPos entry, Direction direction) {
        return drillChannel(entry, direction, null);
    }

    public boolean drillChannel(BlockPos entry, Direction direction, net.minecraft.world.entity.player.Player player) {
        if (level == null || !direction.getAxis().isHorizontal() && direction.getAxis() != Direction.Axis.Y) return false;
        Channel.Type type = Channel.Type.of(direction, facing);
        int length = type == Channel.Type.CONTROL ? height : type == Channel.Type.FUEL ? depth : width;
        List<Channel> channels = channels(type);
        Channel existing = channels.stream().filter(channel -> channel.entry.equals(entry) && channel.direction == direction)
                .findFirst().orElse(null);
        if (existing != null) {
            channels.remove(existing);
            if (existing.type == Channel.Type.FUEL) existing.ejectAll();
            for (int step = 0; step < length; step++) setRole(entry.relative(direction, step), Mk2PileStructureBlock.Role.DUMMY);
            playDrillSound(entry, 0.75F);
            setChanged();
            return true;
        }
        boolean error = false;
        for (int step = 0; step < length; step++) {
            BlockPos pos = entry.relative(direction, step);
            BlockState state = level.getBlockState(pos);
            String message = !state.is(ModBlocks.PILE_BLOCK.get()) ? "text.hbm_ntm_rebirth.5bfca9df4a33" : switch (state.getValue(Mk2PileStructureBlock.ROLE)) {
                case DUMMY -> null;
                case EDGE -> "text.hbm_ntm_rebirth.81a71cfa2012";
                case CORE -> "text.hbm_ntm_rebirth.9fac0cbcefb9";
                case CHANNEL -> "text.hbm_ntm_rebirth.86b9b242d4f2";
                default -> "text.hbm_ntm_rebirth.6e4416185d93";
            };
            if (message != null) {
                com.hbm.ntm.block.Mk2PileBrickBlock.sendError(player, pos, message);
                error = true;
            }
        }
        if (error) return false;
        for (int step = 0; step < length; step++) {
            Mk2PileStructureBlock.Role role = step == 0 ? type.inRole : step == length - 1 ? type.outRole : Mk2PileStructureBlock.Role.CHANNEL;
            setRole(entry.relative(direction, step), role);
        }
        channels.add(new Channel(entry, direction, type, length));
        playDrillSound(entry, 1.25F);
        setChanged();
        return true;
    }

    /** Device-facing equivalent of the old getFuelChannel(x,y,z). */
    public int deviceChannelIndex(BlockPos entry, com.hbm.ntm.block.Mk2PileDeviceBlock.Kind kind) {
        List<Channel> channels = switch (kind) {
            case LOADER -> fuelChannels; case VENT -> ventilationChannels; case CONTROL -> controlChannels;
        };
        for (int i = 0; i < channels.size(); i++) if (channels.get(i).entry.equals(entry)) return i;
        return -1;
    }

    public boolean loadFuelRod(BlockPos entry, ItemStack stack) {
        Channel channel = findChannel(fuelChannels, entry);
        if (channel == null || stack.isEmpty() || !(stack.getItem() instanceof Mk2PileRodItem)) return false;
        channel.load(stack.copyWithCount(1));
        setChanged();
        return true;
    }

    public ItemStack lastFuelRod(BlockPos entry) {
        Channel channel = findChannel(fuelChannels, entry);
        return channel == null || channel.rods.length == 0 ? ItemStack.EMPTY : channel.rods[channel.rods.length - 1].copy();
    }

    public double fuelHeat(BlockPos entry) {
        Channel channel = findChannel(fuelChannels, entry);
        return channel == null ? 0.0D : channel.heat;
    }

    public double highestHeat() {
        return highestHeat;
    }

    /** Old BlockPile#printHook: only the core itself shows the pile-wide maximum temperature. */
    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        if (!worldPosition.equals(viewedPos)) {
            return null;
        }
        return LegacyLookOverlay.forBlock(this, List.of(Component.translatable("text.hbm_ntm_rebirth.74f8fb4ecce9", Math.round(highestHeat))));
    }

    public int fillVentilation(BlockPos entry, int amount) {
        Channel channel = findChannel(ventilationChannels, entry);
        if (channel == null || amount <= 0) return 0;
        int accepted = Math.min(amount, Channel.MAX_AIR - channel.air);
        channel.air += accepted;
        if (accepted > 0) setChanged();
        return accepted;
    }

    public boolean setControlLevel(BlockPos entry, double level) {
        Channel channel = findChannel(controlChannels, entry);
        if (channel == null) return false;
        channel.control = Math.max(0.0D, Math.min(1.0D, level));
        setChanged();
        return true;
    }

    private Channel findChannel(List<Channel> channels, BlockPos entry) {
        return channels.stream().filter(channel -> channel.entry.equals(entry)).findFirst().orElse(null);
    }

    private void setRole(BlockPos pos, Mk2PileStructureBlock.Role role) {
        BlockState current = level.getBlockState(pos);
        level.setBlock(pos, current.setValue(Mk2PileStructureBlock.ROLE, role), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof Mk2PileMemberBlockEntity member) member.setCorePos(worldPosition);
    }

    private void playDrillSound(BlockPos pos, float pitch) {
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_BREAK,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, pitch);
    }

    private List<Channel> channels(Channel.Type type) {
        return switch (type) { case FUEL -> fuelChannels; case VENTILATION -> ventilationChannels; case CONTROL -> controlChannels; };
    }

    private void runSimulation() {
        for (Channel channel : fuelChannels) {
            double output = 0.0D;
            for (int slot = 0; slot < channel.rods.length; slot++) {
                ItemStack stack = channel.rods[slot];
                if (!stack.isEmpty() && stack.getItem() instanceof Mk2PileRodItem) {
                    double neutrons = Mk2PileRodItem.reactivity(stack, channel.incoming / channel.length);
                    output += neutrons;
                    channel.heat += neutrons * Mk2PileRodItem.heatPerNeutron(stack);
                    channel.rods[slot] = Mk2PileRodItem.react(stack, neutrons);
                }
            }
            channel.outgoing = output;
            channel.incoming = 0.0D;
        }
        List<Segment> segments = segments();
        for (Segment segment : segments) {
            if (!segment.fuel.isEmpty()) {
                double outgoing = segment.fuel.stream().mapToDouble(channel -> channel.outgoing).sum();
                for (Channel channel : segment.fuel) channel.incoming += outgoing;
            }
        }
        for (int source = 1; source < width - 1; source++) {
            Segment origin = segments.get(source);
            if (origin.fuel.isEmpty()) continue;
            double outgoing = origin.fuel.stream().mapToDouble(channel -> channel.outgoing).sum();
            double multiplier = 1.0D;
            for (int target = source - 1; target >= 1; target--) {
                Segment segment = segments.get(target);
                multiplier *= segment.neutronMultiplier(depth);
                for (Channel channel : segment.fuel) channel.incoming += outgoing * multiplier;
            }
            multiplier = 1.0D;
            for (int target = source + 1; target < width - 1; target++) {
                Segment segment = segments.get(target);
                multiplier *= segment.neutronMultiplier(depth);
                for (Channel channel : segment.fuel) channel.incoming += outgoing * multiplier;
            }
        }
    }

    private List<Segment> segments() {
        List<Segment> segments = new ArrayList<>();
        for (int index = 0; index < width; index++) segments.add(new Segment());
        for (Channel channel : fuelChannels) {
            int index = segmentIndex(channel);
            if (index >= 0 && index < segments.size()) segments.get(index).fuel.add(channel);
        }
        for (Channel channel : controlChannels) {
            int index = segmentIndex(channel);
            // Source recalculateSegments installs fuel first; that segment cannot become a control segment.
            if (index >= 0 && index < segments.size() && segments.get(index).fuel.isEmpty()) {
                segments.get(index).control.add(channel);
            }
        }
        return segments;
    }

    private int segmentIndex(Channel channel) {
        // Legacy vertical control direction has zero X/Z offsets and belongs to the core slice.
        if (channel.direction.getAxis().isVertical()) return left;
        Direction side = channel.direction.getClockWise();
        return (channel.entry.getX() - worldPosition.getX()) * side.getStepX()
                + (channel.entry.getZ() - worldPosition.getZ()) * side.getStepZ() + left;
    }

    private void handleVentilation() {
        for (Channel vent : ventilationChannels) {
            if (vent.air <= 0) continue;
            double air = (double) vent.air / Channel.MAX_AIR;
            for (Channel fuel : fuelChannels) if (Math.abs(fuel.entry.getY() - vent.entry.getY()) <= 1) fuel.heat *= 1.0D - air * 0.05D;
            vent.air -= (int) Math.ceil(air * 5.0D);
            if (level.getGameTime() % 3 == 0) {
                com.hbm.ntm.particle.ParticleUtil.spawnCoolingTower(level,
                        vent.entry.getX() + 0.5D + vent.direction.getStepX() * (width - 0.375D),
                        vent.entry.getY() + 0.5D,
                        vent.entry.getZ() + 0.5D + vent.direction.getStepZ() * (width - 0.375D),
                        1.0F, (0.125F + level.random.nextFloat() * 0.125F) * (float) air,
                        (float) air, 20 + level.random.nextInt(30), true, 0.0025F, 0.25F, 0xa0a0a0);
            }
        }
        for (Channel fuel : fuelChannels) fuel.heat = Math.max(20.0D, fuel.heat * 0.999D);
    }

    /** Exact old break contract: every still-present pile member becomes graphite brick. */
    public void restoreBricks() {
        if (level == null || level.isClientSide || restoring || width < 1 || height < 1 || depth < 1) {
            return;
        }
        restoring = true;
        // Member replacement suppresses recursive core invalidation; release each rod first.
        ejectFuel();
        Direction leftDirection = facing.getCounterClockWise();
        try {
            int down = height - up - 1;
            for (int vertical = -down; vertical <= up; vertical++) {
                for (int lateral = -(width - left - 1); lateral <= left; lateral++) {
                    for (int forward = 0; forward < depth; forward++) {
                        BlockPos target = worldPosition.relative(leftDirection, lateral).relative(facing, forward)
                                .above(vertical);
                        // Neighbor shapes read one block away; Forge BE removal also probes comparators
                        // through a conductor two blocks away. Let normal member ticks handle dormant edges.
                        if (!level.hasChunksAt(target.offset(-2, 0, -2), target.offset(2, 0, 2))) continue;
                        BlockState state = level.getBlockState(target);
                        if (state.is(ModBlocks.PILE_BLOCK.get())) {
                            level.setBlock(target, ModBlocks.PILE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }
        } finally {
            restoring = false;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        tag.putInt("height", height);
        tag.putInt("width", width);
        tag.putInt("depth", depth);
        tag.putInt("left", left);
        tag.putInt("up", up);
        tag.putInt("orientation", facing.get3DDataValue());
        tag.put("fuel", writeChannels(fuelChannels));
        tag.put("vent", writeChannels(ventilationChannels));
        tag.put("control", writeChannels(controlChannels));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        height = tag.getInt("height");
        width = tag.getInt("width");
        depth = tag.getInt("depth");
        left = tag.getInt("left");
        up = tag.getInt("up");
        Direction loaded = Direction.from3DDataValue(tag.getInt("orientation"));
        facing = loaded.getAxis().isHorizontal() ? loaded : Direction.NORTH;
        readChannels(tag.getList("fuel", CompoundTag.TAG_COMPOUND), fuelChannels, Channel.Type.FUEL);
        readChannels(tag.getList("vent", CompoundTag.TAG_COMPOUND), ventilationChannels, Channel.Type.VENTILATION);
        readChannels(tag.getList("control", CompoundTag.TAG_COMPOUND), controlChannels, Channel.Type.CONTROL);
    }

    public static void restoreFrom(Level level, BlockPos corePos) {
        if (level.hasChunkAt(corePos) && level.getBlockEntity(corePos) instanceof Mk2PileCoreBlockEntity core
                && !core.isRestoring()) {
            core.restoreBricks();
        }
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = legacyLoadedTileClientTag();
        tag.putDouble("highestHeat", highestHeat);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        highestHeat = tag.getDouble("highestHeat");
    }

    @Override
    public void serializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        data.writeDouble(highestHeat);
    }

    @Override
    public void deserializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        highestHeat = data.readDouble();
    }

    @Override
    public CompoundTag getUpdateTag() { return getClientSyncTag(); }

    @Override
    public void handleUpdateTag(CompoundTag tag) { handleClientSyncTag(tag); }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet) {
        handleClientSyncTag(packet.getTag());
    }

    private static ListTag writeChannels(List<Channel> channels) {
        ListTag result = new ListTag();
        for (Channel channel : channels) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("entry", channel.entry.asLong()); tag.putByte("direction", (byte) channel.direction.get3DDataValue());
            tag.putDouble("heat", channel.heat); tag.putDouble("incoming", channel.incoming); tag.putDouble("control", channel.control); tag.putInt("air", channel.air);
            ListTag rods = new ListTag();
            for (int slot = 0; slot < channel.rods.length; slot++) if (!channel.rods[slot].isEmpty()) {
                CompoundTag rod = new CompoundTag(); rod.putByte("slot", (byte) slot); channel.rods[slot].save(rod); rods.add(rod);
            }
            tag.put("items", rods); result.add(tag);
        }
        return result;
    }

    private void readChannels(ListTag tags, List<Channel> destination, Channel.Type type) {
        destination.clear();
        for (int index = 0; index < tags.size(); index++) {
            CompoundTag tag = tags.getCompound(index); Direction direction = Direction.from3DDataValue(tag.getByte("direction"));
            Channel channel = new Channel(BlockPos.of(tag.getLong("entry")), direction, type,
                    type == Channel.Type.CONTROL ? height : type == Channel.Type.FUEL ? depth : width);
            channel.heat = tag.getDouble("heat"); channel.incoming = tag.getDouble("incoming"); channel.control = tag.getDouble("control"); channel.air = tag.getInt("air");
            ListTag rods = tag.getList("items", CompoundTag.TAG_COMPOUND);
            for (int rodIndex = 0; rodIndex < rods.size(); rodIndex++) { CompoundTag rod = rods.getCompound(rodIndex); int slot = rod.getByte("slot"); if (slot >= 0 && slot < channel.rods.length) channel.rods[slot] = ItemStack.of(rod); }
            destination.add(channel);
        }
    }

    private final class Channel {
        static final int MAX_AIR = 1_000;
        final BlockPos entry; final Direction direction; final Type type; final int length; final ItemStack[] rods;
        double heat, outgoing, incoming, control = 1.0D; int air;
        Channel(BlockPos entry, Direction direction, Type type, int length) {
            this.entry = entry.immutable(); this.direction = direction; this.type = type; this.length = length; this.rods = new ItemStack[length];
            java.util.Arrays.fill(rods, ItemStack.EMPTY);
        }
        void load(ItemStack stack) {
            if (rods.length == 0) { drop(stack, -1); return; }
            for (int index = 0; index < rods.length; index++) {
                if (rods[index].isEmpty()) { rods[index] = stack; return; }
                ItemStack previous = rods[index]; rods[index] = stack; stack = previous;
            }
            drop(stack, length);
        }
        void ejectAll() {
            for (int index = 0; index < rods.length; index++) {
                drop(rods[index], length);
                rods[index] = ItemStack.EMPTY;
            }
        }
        void drop(ItemStack stack, int distance) {
            if (stack == null || stack.isEmpty() || Mk2PileCoreBlockEntity.this.level == null) return;
            ItemStack output = stack.copy();
            if (output.hasTag()) {
                output.getTag().remove(Mk2PileRodItem.DEPLETION_KEY);
                if (output.getTag().isEmpty()) output.setTag(null);
            }
            BlockPos outputPos = entry.relative(direction, distance);
            Mk2PileCoreBlockEntity.this.level.addFreshEntity(new ItemEntity(Mk2PileCoreBlockEntity.this.level,
                    outputPos.getX() + 0.5D, outputPos.getY() + 0.5D, outputPos.getZ() + 0.5D, output));
        }
        enum Type {
            FUEL(Mk2PileStructureBlock.Role.FUEL_IN, Mk2PileStructureBlock.Role.FUEL_OUT),
            VENTILATION(Mk2PileStructureBlock.Role.AIR_IN, Mk2PileStructureBlock.Role.AIR_OUT),
            CONTROL(Mk2PileStructureBlock.Role.CONTROL, Mk2PileStructureBlock.Role.CONTROL);
            final Mk2PileStructureBlock.Role inRole, outRole;
            Type(Mk2PileStructureBlock.Role inRole, Mk2PileStructureBlock.Role outRole) { this.inRole=inRole; this.outRole=outRole; }
            static Type of(Direction direction, Direction facing) {
                if (direction.getAxis().isVertical()) return CONTROL;
                return direction.getAxis() == facing.getAxis() ? FUEL : VENTILATION;
            }
        }
    }

    private static final class Segment {
        final List<Channel> fuel = new ArrayList<>();
        final List<Channel> control = new ArrayList<>();
        double neutronMultiplier(int depth) {
            if (control.isEmpty() || depth < 4) return control.isEmpty() ? 1.0D : 0.0D;
            double total = control.stream().mapToDouble(channel -> channel.control).sum();
            return Math.max(0.0D, Math.min(0.5D, total / (depth - 1.0D)));
        }
    }
}
