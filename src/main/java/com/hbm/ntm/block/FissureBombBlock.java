package com.hbm.ntm.block;

import com.hbm.ntm.explosion.ExplosionNukeSmall;
import com.hbm.ntm.radiation.CraterBiomeUtil;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Legacy fissure bomb with the shared TNT ignition and chain-explosion contract. */
public class FissureBombBlock extends LegacyTntBaseBlock {

    public FissureBombBlock(Properties properties) {
        super(properties, Kind.TNT);
    }

    @Override
    public void explodeEntity(Level level, Vec3 position, @Nullable Entity source) {
        if (!level.isClientSide) {
            ExplosionNukeSmall.explode(level, position.x, position.y, position.z, ExplosionNukeSmall.PARAMS_MEDIUM);

            // BlockFissureBomb transforms deposits after the blast, in an inclusive
            // 11x11x11 cube. This also applies to the modern ore_bedrock world node.
            BlockPos center = BlockPos.containing(position);
            var biome = level.getBiome(center);
            boolean radioactive = biome.is(CraterBiomeUtil.CRATER)
                    || biome.is(CraterBiomeUtil.CRATER_INNER) || biome.is(CraterBiomeUtil.CRATER_OUTER);
            BlockState fissure = ModBlocks.ORE_VOLCANO.get().defaultBlockState()
                    .setValue(LegacyFissureBlock.RADIOACTIVE, radioactive);
            int bottom = Math.max(center.getY() - 5, level.getMinBuildHeight());
            int top = Math.min(center.getY() + 5, level.getMaxBuildHeight() - 1);
            if (bottom > top) {
                return;
            }
            for (BlockPos target : BlockPos.betweenClosed(center.getX() - 5, bottom, center.getZ() - 5,
                    center.getX() + 5, top, center.getZ() + 5)) {
                BlockState state = level.getBlockState(target);
                if (state.is(ModBlocks.ORE_BEDROCK.get())) {
                    level.setBlock(target, fissure, Block.UPDATE_ALL);
                } else if (state.is(ModBlocks.ORE_BEDROCK_OIL.get())) {
                    level.setBlock(target, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }
}
