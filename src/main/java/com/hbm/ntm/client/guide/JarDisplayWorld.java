package com.hbm.ntm.client.guide;

import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HbmEnergyNodeBlock;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.block.FoundryChannelBlock;
import com.hbm.ntm.block.FoundryOutletBlock;
import com.hbm.ntm.block.FoundryTankBlock;
import com.hbm.ntm.block.PowerDetectorBlock;
import com.hbm.ntm.block.RedCableBlock;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.fluid.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;

/** Read-only, bounded IBlockAccess successor. No Level, chunk, network or server ticker is created. */
public final class JarDisplayWorld implements BlockAndTintGetter {
    private final JarTimeline timeline;
    private final Map<JarTimeline.DisplayBlock, BlockState> rawStates = new HashMap<>();
    private final Map<BlockPos, BlockEntity> displayEntities = new HashMap<>();
    public JarDisplayWorld(JarTimeline timeline) { this.timeline = timeline; }
    public JsonObject tile(BlockPos pos) { return timeline.tiles.get(pos); }

    private BlockState raw(BlockPos pos) {
        var entry = timeline.blocks.get(pos);
        if (entry == null) return Blocks.AIR.defaultBlockState();
        return rawStates.computeIfAbsent(entry, JarDisplayWorld::resolve);
    }

    private static BlockState resolve(JarTimeline.DisplayBlock entry) {
        String id = entry.id(); int meta = entry.meta();
        if (id.equals("minecraft:brick_block")) return Blocks.BRICKS.defaultBlockState();
        if (id.equals("minecraft:grass")) return Blocks.GRASS_BLOCK.defaultBlockState();
        if (id.equals("minecraft:lever")) {
            // The lower three bits are BlockLever's attachment, not a Direction ordinal.
            int attachment = meta & 7;
            return Blocks.LEVER.defaultBlockState()
                    .setValue(LeverBlock.FACE, attachment == 0 || attachment == 7 ? AttachFace.CEILING
                            : attachment >= 5 ? AttachFace.FLOOR : AttachFace.WALL)
                    .setValue(LeverBlock.FACING, switch (attachment) {
                        case 1, 6, 0 -> Direction.EAST;
                        case 2 -> Direction.WEST;
                        case 3 -> Direction.SOUTH;
                        default -> Direction.NORTH;
                    })
                    .setValue(LeverBlock.POWERED, (meta & 8) != 0);
        }
        if (id.equals("hbm:plant_flower") || id.equals("hbm:plant_tall")) {
            JsonObject stack = new JsonObject(); stack.addProperty("id", id); stack.addProperty("meta", meta & 7);
            BlockState state = ((BlockItem) GuideStackResolver.resolve(stack).getItem()).getBlock().defaultBlockState();
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) state = state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                    (meta & 8) == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            return state;
        }
        ResourceLocation key = GuideStackResolver.legacyId(id);
        if (key.getNamespace().equals("hbm")) key = new ResourceLocation(HbmNtm.MOD_ID, key.getPath());
        Block block = ForgeRegistries.BLOCKS.getValue(key);
        if (block == null || block == Blocks.AIR && !id.equals("minecraft:air")) throw new IllegalArgumentException("Missing tutorial block: " + entry);
        BlockState state = block.defaultBlockState();
        if (block instanceof PowerDetectorBlock) state = state.setValue(PowerDetectorBlock.ACTIVE, meta == 1);
        if (block instanceof FoundryOutletBlock) {
            // Legacy outlet metadata is the outward ForgeDirection; its shell hugs the opposite face.
            state = state.setValue(FoundryOutletBlock.FACING, switch (meta) {
                case 2 -> Direction.NORTH;
                case 4 -> Direction.WEST;
                case 5 -> Direction.EAST;
                default -> Direction.SOUTH;
            });
        }
        return state;
    }

    @Override public BlockState getBlockState(BlockPos pos) {
        BlockState state = raw(pos);
        boolean energy = state.getBlock() instanceof HbmEnergyNodeBlock;
        boolean fluid = state.getBlock() instanceof HbmFluidNodeBlock;
        boolean channel = state.getBlock() instanceof FoundryChannelBlock;
        boolean tank = state.getBlock() instanceof FoundryTankBlock;
        if (energy || fluid || channel || tank) {
            for (Direction side : Direction.values()) {
                var property = state.getBlock().getStateDefinition().getProperty(side.getName());
                if (!(property instanceof BooleanProperty connection)) continue;
                BlockPos neighbor = pos.relative(side);
                BlockState adjacent = raw(neighbor);
                JsonObject other = tile(neighbor);
                boolean connected;
                if (channel) connected = adjacent.getBlock() instanceof FoundryChannelBlock
                        || adjacent.is(com.hbm.ntm.registry.ModBlocks.FOUNDRY_MOLD.get())
                        || adjacent.getBlock() instanceof FoundryOutletBlock && adjacent.getValue(FoundryOutletBlock.FACING) == side;
                else if (tank) connected = adjacent.getBlock() instanceof FoundryTankBlock;
                else if (fluid) connected = other != null && (other.get("kind").getAsString().equals("connector")
                        || other.get("kind").getAsString().equals("pipe") && sameFluid(tile(pos), other));
                else connected = other != null && other.get("kind").getAsString().equals("connector")
                            || adjacent.getBlock() instanceof HbmEnergyNodeBlock
                            || adjacent.getBlock() instanceof PowerDetectorBlock;
                state = state.setValue(connection, connected);
                if (tank && side.getAxis().isHorizontal()) {
                    BooleanProperty outlet = switch (side) {
                        case NORTH -> FoundryTankBlock.OUTLET_NORTH;
                        case SOUTH -> FoundryTankBlock.OUTLET_SOUTH;
                        case EAST -> FoundryTankBlock.OUTLET_EAST;
                        default -> FoundryTankBlock.OUTLET_WEST;
                    };
                    state = state.setValue(outlet, adjacent.getBlock() instanceof FoundryOutletBlock
                            && adjacent.getValue(FoundryOutletBlock.FACING) == side);
                }
            }
        }
        if (state.getBlock() instanceof RedCableBlock) {
            boolean n = state.getValue(HbmEnergyNodeBlock.NORTH), s = state.getValue(HbmEnergyNodeBlock.SOUTH);
            boolean e = state.getValue(HbmEnergyNodeBlock.EAST), w = state.getValue(HbmEnergyNodeBlock.WEST);
            boolean u = state.getValue(HbmEnergyNodeBlock.UP), d = state.getValue(HbmEnergyNodeBlock.DOWN);
            state = state.setValue(RedCableBlock.CENTER, RedCableBlock.computeCenterVisual(n, s, e, w, u, d));
        }
        return state;
    }
    private static boolean sameFluid(JsonObject a, JsonObject b) {
        return a != null && a.get("type").equals(b.get("type"));
    }
    @Override public BlockEntity getBlockEntity(BlockPos pos) {
        JsonObject tile = tile(pos);
        if (tile != null && tile.get("kind").getAsString().equals("pipe")) {
            var pipe = (FluidPipeBlockEntity) displayEntities.computeIfAbsent(pos.immutable(), p -> new FluidPipeBlockEntity(p, getBlockState(p)));
            pipe.setFluidType(HbmFluids.fromName(tile.get("type").getAsString()));
            return pipe;
        }
        return null;
    }
    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
    @Override public float getShade(Direction face, boolean shade) { return !shade ? 1 : switch (face) { case DOWN -> .5F; case UP -> 1F; case NORTH, SOUTH -> .8F; default -> .6F; }; }
    @Override public LevelLightEngine getLightEngine() { return null; }
    @Override public int getBrightness(LightLayer layer, BlockPos pos) { return 15; }
    @Override public int getRawBrightness(BlockPos pos, int skyDarken) { return 15; }
    @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        var plains = net.minecraft.client.Minecraft.getInstance().level.registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
        return resolver.getColor(plains, pos.getX(), pos.getZ());
    }
    @Override public int getHeight() { return timeline.sizeY; }
    @Override public int getMinBuildHeight() { return 0; }
}
