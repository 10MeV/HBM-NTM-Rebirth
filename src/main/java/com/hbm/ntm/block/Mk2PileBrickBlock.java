package com.hbm.ntm.block;

import com.hbm.ntm.api.block.Toolable;
import com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity;
import com.hbm.ntm.blockentity.Mk2PileMemberBlockEntity;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 1.7.10 BlockPileBrick direct, source-built dynamic-cube formation entry. */
public final class Mk2PileBrickBlock extends Block implements Toolable {
    public static final int MIN_SIZE = 5;
    public static final int MAX_SIZE = 15;

    public Mk2PileBrickBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onToolUse(Level level, Player player, BlockPos corePos, Direction clickedSide, Vec3 hit,
            ToolType tool) {
        if (tool != ToolType.HAND_DRILL || !clickedSide.getAxis().isHorizontal()) {
            return false;
        }
        if (!level.isClientSide) {
            form(level, corePos, clickedSide.getOpposite(), player);
        }
        return true;
    }

    private static void form(Level level, BlockPos corePos, Direction facing, Player player) {
        Direction sideAxis = facing.getCounterClockWise();
        int up = scan(level, corePos, Direction.UP, MAX_SIZE - 1);
        int down = scan(level, corePos, Direction.DOWN, MAX_SIZE - up - 1);
        int left = scan(level, corePos, sideAxis, MAX_SIZE - 1);
        int right = scan(level, corePos, sideAxis.getOpposite(), MAX_SIZE - left - 1);
        int forward = scan(level, corePos, facing, MAX_SIZE);
        int height = up + down + 1;
        int width = left + right + 1;
        int depth = forward + 1;
        if (height < MIN_SIZE) {
            sendError(player, corePos.above(up), "text.hbm_ntm_rebirth.2ce2afbbc2e6");
            sendError(player, corePos.below(down), "text.hbm_ntm_rebirth.2ce2afbbc2e6");
            return;
        }
        if (width < MIN_SIZE) {
            sendError(player, corePos.relative(sideAxis, left), "text.hbm_ntm_rebirth.f71e081cf740");
            sendError(player, corePos.relative(sideAxis.getOpposite(), right), "text.hbm_ntm_rebirth.f71e081cf740");
            return;
        }
        if (depth < MIN_SIZE) {
            sendError(player, corePos.relative(facing, forward), "text.hbm_ntm_rebirth.41b16f0add55");
            return;
        }
        if (up == 0 || down == 0 || left == 0 || right == 0) {
            sendError(player, corePos, "text.hbm_ntm_rebirth.24a313ea5dc9");
            return;
        }
        for (int vertical = -down; vertical <= up; vertical++) {
            for (int lateral = -right; lateral <= left; lateral++) {
                for (int front = 0; front <= forward; front++) {
                    BlockPos target = corePos.above(vertical).relative(sideAxis, lateral).relative(facing, front);
                    if (!level.getBlockState(target).is(ModBlocks.PILE_BRICK.get())) {
                        sendError(player, target, "text.hbm_ntm_rebirth.19c9673f7c81");
                        return;
                    }
                }
            }
        }
        for (int vertical = -down; vertical <= up; vertical++) {
            for (int lateral = -right; lateral <= left; lateral++) {
                for (int front = 0; front <= forward; front++) {
                    BlockPos target = corePos.above(vertical).relative(sideAxis, lateral).relative(facing, front);
                    boolean core = target.equals(corePos);
                    int boundary = (vertical == -down || vertical == up ? 1 : 0)
                            + (lateral == -right || lateral == left ? 1 : 0)
                            + (front == 0 || front == forward ? 1 : 0);
                    Mk2PileStructureBlock.Role role = core ? Mk2PileStructureBlock.Role.CORE
                            : boundary > 1 ? Mk2PileStructureBlock.Role.EDGE : Mk2PileStructureBlock.Role.DUMMY;
                    level.setBlock(target, ModBlocks.PILE_BLOCK.get().defaultBlockState()
                            .setValue(Mk2PileStructureBlock.ROLE, role), Block.UPDATE_ALL);
                    if (core) {
                        if (level.getBlockEntity(target) instanceof Mk2PileCoreBlockEntity entity) {
                            entity.configure(height, width, depth, left, up, facing);
                        }
                    } else if (level.getBlockEntity(target) instanceof Mk2PileMemberBlockEntity entity) {
                        entity.setCorePos(corePos);
                    }
                }
            }
        }
    }

    private static int scan(Level level, BlockPos origin, Direction direction, int maximum) {
        int found = 0;
        for (int distance = 1; distance <= maximum; distance++) {
            if (!level.getBlockState(origin.relative(direction, distance)).is(ModBlocks.PILE_BRICK.get())) {
                break;
            }
            found = distance;
        }
        return found;
    }

    /** MachinePWRController#sendError, using the shared player-targeted marker packet. */
    public static void sendError(Player player, BlockPos pos, String message) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) return;
        net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        data.putString("type", com.hbm.ntm.particle.ParticleUtil.TYPE_MARKER);
        data.putInt("color", 0xff0000);
        data.putInt("expires", 5_000);
        data.putDouble("dist", 128D);
        data.putString("label", message);
        com.hbm.ntm.network.ModMessages.sendAuxParticle(serverPlayer, pos.getX(), pos.getY(), pos.getZ(), data);
    }

    @Override
    public int getFlammability(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction face) {
        return 5;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction face) {
        return 30;
    }
}
