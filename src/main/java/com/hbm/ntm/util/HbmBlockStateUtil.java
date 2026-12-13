package com.hbm.ntm.util;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Block;

public final class HbmBlockStateUtil {
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> LEGACY_FULL_BLOCK_DOMAIN = legacyFullBlockTag("source_domain");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> LEGACY_FULL_BLOCK = legacyFullBlockTag("full");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> LEGACY_FULL_BLOCK_SLAB = legacyFullBlockTag("slab_type");

    private static net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> legacyFullBlockTag(String name) {
        return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID, "legacy_full_block/" + name));
    }

    /** Source Block.func_149730_j cached flag; distinct from runtime opacity and collision shape. */
    public static boolean isLegacyFullBlock(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.is(LEGACY_FULL_BLOCK_DOMAIN)) {
            if (state.is(LEGACY_FULL_BLOCK_SLAB)) {
                return state.hasProperty(net.minecraft.world.level.block.SlabBlock.TYPE)
                        && state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE;
            }
            return state.is(LEGACY_FULL_BLOCK);
        }
        // Explicit modern-only/foreign carriers use their native opacity contract.
        return state.isSolidRender(level, pos);
    }

    private HbmBlockStateUtil() {
    }

    /** Current carriers of 1.7.10 log/log2, including their all-bark metadata. */
    public static boolean isLegacyVanillaLog(BlockState state) {
        return legacyLogSpecies(state) >= 0;
    }

    /** Match a legacy configuration predicate, without treating modern-only timber as old logs. */
    public static boolean matchesLegacyVanillaLog(BlockState state, boolean log2, int metadata) {
        int species = legacyLogSpecies(state);
        if (species < 0 || (species >= 4) != log2) {
            return false;
        }
        if (metadata == -1) {
            return true;
        }
        if (metadata < 0 || metadata > 15) {
            return false;
        }
        int axis;
        if (state.is(Blocks.OAK_WOOD) || state.is(Blocks.SPRUCE_WOOD) || state.is(Blocks.BIRCH_WOOD)
                || state.is(Blocks.JUNGLE_WOOD) || state.is(Blocks.ACACIA_WOOD) || state.is(Blocks.DARK_OAK_WOOD)) {
            axis = 12;
        } else {
            axis = switch (state.getValue(RotatedPillarBlock.AXIS)) {
                case Y -> 0;
                case X -> 4;
                case Z -> 8;
            };
        }
        return metadata == ((species & 3) | axis);
    }

    /** Resolve a valid old log state for a configuration output in a new world. */
    @Nullable
    public static BlockState fromLegacyVanillaLog(boolean log2, int metadata) {
        if (metadata < 0 || metadata > 15 || (log2 && (metadata & 3) > 1)) {
            return null;
        }
        int species = (metadata & 3) + (log2 ? 4 : 0);
        boolean bark = (metadata & 12) == 12;
        var block = switch (species) {
            case 0 -> bark ? Blocks.OAK_WOOD : Blocks.OAK_LOG;
            case 1 -> bark ? Blocks.SPRUCE_WOOD : Blocks.SPRUCE_LOG;
            case 2 -> bark ? Blocks.BIRCH_WOOD : Blocks.BIRCH_LOG;
            case 3 -> bark ? Blocks.JUNGLE_WOOD : Blocks.JUNGLE_LOG;
            case 4 -> bark ? Blocks.ACACIA_WOOD : Blocks.ACACIA_LOG;
            default -> bark ? Blocks.DARK_OAK_WOOD : Blocks.DARK_OAK_LOG;
        };
        if (bark) {
            return block.defaultBlockState();
        }
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, switch (metadata & 12) {
            case 4 -> net.minecraft.core.Direction.Axis.X;
            case 8 -> net.minecraft.core.Direction.Axis.Z;
            default -> net.minecraft.core.Direction.Axis.Y;
        });
    }

    private static int legacyLogSpecies(BlockState state) {
        if (state.is(Blocks.OAK_LOG) || state.is(Blocks.OAK_WOOD)) return 0;
        if (state.is(Blocks.SPRUCE_LOG) || state.is(Blocks.SPRUCE_WOOD)) return 1;
        if (state.is(Blocks.BIRCH_LOG) || state.is(Blocks.BIRCH_WOOD)) return 2;
        if (state.is(Blocks.JUNGLE_LOG) || state.is(Blocks.JUNGLE_WOOD)) return 3;
        if (state.is(Blocks.ACACIA_LOG) || state.is(Blocks.ACACIA_WOOD)) return 4;
        if (state.is(Blocks.DARK_OAK_LOG) || state.is(Blocks.DARK_OAK_WOOD)) return 5;
        return -1;
    }

    /** Without a position, use the block getter. Forge state hooks may read a block entity. */
    public static float explosionResistance(BlockState state) {
        return state.getBlock().getExplosionResistance();
    }

    /**
     * Source Block#getBlockHardness dispatch for metadata-backed material slabs.
     * Modern BlockState#getDestroySpeed reads a fixed state field, so HBM
     * consumers must resolve BlockMultiSlab's selected material explicitly.
     */
    public static float destroySpeed(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getBlock() instanceof com.hbm.ntm.block.LegacyMultiSlabBlock slab) {
            return destroySpeed(slab.materialState(state), level, pos);
        }
        return state.getDestroySpeed(level, pos);
    }

    /** Old no-coordinate getter, including the block identity hidden by modern shared proxies. */
    public static float rawExplosionResistance(BlockState state, @Nullable BlockGetter level, @Nullable BlockPos pos) {
        if (level != null && pos != null && state.getBlock() instanceof com.hbm.ntm.multiblock.DummyBlock
                && !(state.getBlock() instanceof com.hbm.ntm.multiblock.LegacyIndependentDummyBlock)
                && level.getBlockEntity(pos) instanceof com.hbm.ntm.blockentity.MultiblockDummyBlockEntity dummy) {
            Block source = dummy.resistanceSourceBlock();
            if (source != null) return source.getExplosionResistance();
        }
        return explosionResistance(state);
    }

    public static float explosionResistance(BlockState state, @Nullable BlockGetter level, @Nullable BlockPos pos) {
        return explosionResistance(state, level, pos, null);
    }

    public static float explosionResistance(BlockState state, @Nullable BlockGetter level, @Nullable BlockPos pos,
            @Nullable Explosion explosion) {
        if (level == null || pos == null) {
            return explosionResistance(state);
        }
        return state.getExplosionResistance(level, pos, explosion);
    }
}
