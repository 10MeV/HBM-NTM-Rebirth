package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.explosion.ExplosionBalefire;
import com.hbm.ntm.explosion.ExplosionNukeGeneric;
import com.hbm.ntm.explosion.NukeEnvironmentalEffect;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class NuclearConversionGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNukeComplete")
    public static void nuclearRedstoneDropsRecipesAndModelDistance(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(1,4,1));
        var baseline=new java.util.HashSet<net.minecraft.world.entity.Entity>();level.getAllEntities().forEach(baseline::add);
        try {
            for(var block:new Block[]{ModBlocks.NUKE_CUSTOM.get(),ModBlocks.NUKE_N2.get()}){
                level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
                var host=level.getBlockEntity(pos);
                var items=host instanceof com.hbm.ntm.blockentity.CustomNukeBlockEntity custom?custom.getItems():((com.hbm.ntm.blockentity.NuclearDeviceBlockEntity)host).getItems();
                var cargo=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT,37);cargo.getOrCreateTag().putString("nuclearCargo","drop-preserves-NBT");
                items.setStackInSlot(0,cargo.copy());
                level.removeBlock(pos,false);
                int count=0;
                for(var entity:level.getAllEntities())if(!baseline.contains(entity)&&!entity.isRemoved()&&entity instanceof net.minecraft.world.entity.item.ItemEntity drop){
                    check(net.minecraft.world.item.ItemStack.isSameItemSameTags(cargo,drop.getItem()),"break spills only original inventory with NBT");count+=drop.getItem().getCount();drop.discard();
                }
                check(count==37,"source break returns all inventory once");
            }
            level.setBlock(pos,ModBlocks.NUKE_N2.get().defaultBlockState(),Block.UPDATE_ALL);
            var n2=(com.hbm.ntm.blockentity.NuclearDeviceBlockEntity)level.getBlockEntity(pos);
            level.setBlock(pos.west(),Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);
            check(level.getBlockEntity(pos)==n2,"redstone preserves incomplete N2");
            for(int i=0;i<12;i++)n2.getItems().setStackInSlot(i,nukeItem("n2_charge",1));
            ModBlocks.NUKE_N2.get().neighborChanged(level.getBlockState(pos),level,pos,Blocks.REDSTONE_BLOCK,pos.west(),false);
            check(level.getBlockState(pos).isAir()&&n2.getItems().getStackInSlot(0).isEmpty(),"redstone triggers full N2 and clears inventory");
            var made=nukeEntities(level);made.removeAll(baseline);check(made.size()==2,"one N2 core/cloud from redstone");made.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos.west(),false);
            level.setBlock(pos,ModBlocks.NUKE_CUSTOM.get().defaultBlockState(),Block.UPDATE_ALL);
            var custom=(com.hbm.ntm.blockentity.CustomNukeBlockEntity)level.getBlockEntity(pos);
            custom.getItems().setStackInSlot(0,nukeItem("custom_fall",1));
            level.setBlock(pos.west(),Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);
            check(level.getBlockState(pos).isAir(),"redstone triggers source fall-only custom casing");
            made=nukeEntities(level);made.removeAll(baseline);check(made.size()==1&&made.iterator().next() instanceof com.hbm.ntm.entity.projectile.FallingNukeEntity,"redstone fall path no premature explosion");
            for(String id:new String[]{"custom_tnt","custom_nuke","custom_hydro","custom_amat","custom_dirty","custom_schrab","custom_fall","n2_charge"}){
                var recipe=level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"weapon/"+id)).orElseThrow();
                check(recipe.getResultItem(level.registryAccess()).is(nukeItem(id,1).getItem()),"current datapack crafting output="+id);
                for(var ingredient:recipe.getIngredients())if(!ingredient.isEmpty())check(ingredient.getItems().length>0,"crafting ingredient resolves="+id);
            }
            for(String id:new String[]{"nuke_custom","nuke_n2"})check(level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"assembly_machine/"+id)).isPresent(),"current assembly recipe exists="+id);
            var falling=com.hbm.ntm.entity.projectile.FallingNukeEntity.create(level,0,200,0,0,0,0,0,0,0,0,(byte)5);
            check(falling.shouldRenderAtSqrDistance(511*511)&&!falling.shouldRenderAtSqrDistance(513*513),"shared512 model cutoff");
        } finally {
            var remove=new java.util.ArrayList<net.minecraft.world.entity.Entity>();for(var entity:level.getAllEntities())if(!baseline.contains(entity))remove.add(entity);remove.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos,false);level.removeBlock(pos.west(),false);
        }
        helper.succeed();
    }

    // Independent material fixture transcribed from TileEntityNukeCustom.registerBombItems (55 entries).
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNukeComplete")
    public static void allSourceMaterialsAndRandomLegalInventoriesMatch(GameTestHelper helper) {
        String[] sourceRows = {
                "minecraft:gunpowder,0,0.8,false",
                "minecraft:tnt,0,4,false",
                "hbm_ntm_rebirth:det_cord,0,1.5,false",
                "hbm_ntm_rebirth:ingot_semtex,0,8,false",
                "hbm_ntm_rebirth:det_charge,0,15,false",
                "hbm_ntm_rebirth:red_barrel,0,2.5,false",
                "hbm_ntm_rebirth:pink_barrel,0,4,false",
                "hbm_ntm_rebirth:custom_tnt,0,10,false",
                "hbm_ntm_rebirth:ingot_u233,1,15,false",
                "hbm_ntm_rebirth:ingot_u235,1,15,false",
                "hbm_ntm_rebirth:ingot_pu239,1,25,false",
                "hbm_ntm_rebirth:ingot_pu241,1,25,false",
                "hbm_ntm_rebirth:ingot_neptunium,1,30,false",
                "hbm_ntm_rebirth:nugget_u233,1,1.5,false",
                "hbm_ntm_rebirth:nugget_u235,1,1.5,false",
                "hbm_ntm_rebirth:nugget_pu239,1,2.5,false",
                "hbm_ntm_rebirth:nugget_pu241,1,2.5,false",
                "hbm_ntm_rebirth:nugget_neptunium,1,3.0,false",
                "hbm_ntm_rebirth:powder_neptunium,1,30,false",
                "hbm_ntm_rebirth:custom_nuke,1,30,false",
                "hbm_ntm_rebirth:cell_deuterium,2,20,false",
                "hbm_ntm_rebirth:cell_tritium,2,30,false",
                "hbm_ntm_rebirth:lithium,2,20,false",
                "hbm_ntm_rebirth:custom_hydro,2,30,false",
                "hbm_ntm_rebirth:cell_antimatter,3,5,false",
                "hbm_ntm_rebirth:custom_amat,3,15,false",
                "hbm_ntm_rebirth:egg_balefire_shard,3,15,false",
                "hbm_ntm_rebirth:egg_balefire,3,150,false",
                "hbm_ntm_rebirth:ingot_tungsten,4,1,false",
                "hbm_ntm_rebirth:custom_dirty,4,10,false",
                "hbm_ntm_rebirth:ingot_schrabidium,5,5,false",
                "hbm_ntm_rebirth:block_schrabidium,5,50,false",
                "hbm_ntm_rebirth:nugget_schrabidium,5,0.5,false",
                "hbm_ntm_rebirth:powder_schrabidium,5,5,false",
                "hbm_ntm_rebirth:cell_sas3,5,7.5,false",
                "hbm_ntm_rebirth:cell_anti_schrabidium,5,15,false",
                "hbm_ntm_rebirth:custom_schrab,5,15,false",
                "hbm_ntm_rebirth:nugget_euphemium,6,1,false",
                "hbm_ntm_rebirth:ingot_euphemium,6,1,false",
                "minecraft:redstone,0,1.05,true",
                "minecraft:redstone_block,0,1.5,true",
                "hbm_ntm_rebirth:ingot_uranium,1,1.05,true",
                "hbm_ntm_rebirth:ingot_plutonium,1,1.15,true",
                "hbm_ntm_rebirth:ingot_u238,1,1.1,true",
                "hbm_ntm_rebirth:ingot_pu238,1,1.15,true",
                "hbm_ntm_rebirth:nugget_uranium,1,1.005,true",
                "hbm_ntm_rebirth:nugget_plutonium,1,1.15,true",
                "hbm_ntm_rebirth:nugget_u238,1,1.01,true",
                "hbm_ntm_rebirth:nugget_pu238,1,1.015,true",
                "hbm_ntm_rebirth:powder_uranium,1,1.05,true",
                "hbm_ntm_rebirth:powder_plutonium,1,1.15,true",
                "hbm_ntm_rebirth:ingot_pu240,4,1.05,true",
                "hbm_ntm_rebirth:nuclear_waste,4,1.025,true",
                "hbm_ntm_rebirth:block_waste,4,1.25,true",
                "hbm_ntm_rebirth:yellow_barrel,4,1.2,true"
        };
        var sourceItems = new net.minecraft.world.item.Item[55];
        int[] stages = new int[55]; float[] values = new float[55]; boolean[] multipliers = new boolean[55];
        for(int i=0;i<55;i++){
            String[] parts=sourceRows[i].split(",");
            sourceItems[i]=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(parts[0]));
            check(sourceItems[i]!=null && sourceItems[i]!=net.minecraft.world.item.Items.AIR,"material has real item registry identity: "+parts[0]);
            stages[i]=Integer.parseInt(parts[1]);values[i]=Float.parseFloat(parts[2]);multipliers[i]=Boolean.parseBoolean(parts[3]);
            var stack=new net.minecraft.world.item.ItemStack(sourceItems[i]);
            var tooltip=com.hbm.ntm.blockentity.CustomNukeBlockEntity.getTooltipEntry(stack);
            check(tooltip!=null && tooltip.value()==values[i] && tooltip.multiplier()==multipliers[i],"material value/mode: "+parts[0]);
        }
        var random=new java.util.Random(0xC0570A12L);
        var host=new com.hbm.ntm.blockentity.CustomNukeBlockEntity(BlockPos.ZERO,ModBlocks.NUKE_CUSTOM.get().defaultBlockState());
        for(int sample=0;sample<2048;sample++){
            float[] base=new float[7];float[] mods={1,1,1,1,1,1,1};
            host.clearSlots();
            for(int slot=0;slot<27;slot++){
                int index=random.nextInt(55);
                int count=1+random.nextInt(sourceItems[index].getMaxStackSize());
                var stack=new net.minecraft.world.item.ItemStack(sourceItems[index],count);
                stack.getOrCreateTag().putInt("unrelatedNBT",sample);
                host.getItems().setStackInSlot(slot,stack);
                if(multipliers[index])mods[stages[index]]*=values[index]*count;else base[stages[index]]+=values[index]*count;
            }
            for(int stage=0;stage<6;stage++)base[stage]*=mods[stage];
            if(base[0]<16)base[1]=0;if(base[1]<100)base[2]=0;
            if(base[1]<50){base[3]=0;base[5]=0;}if(base[5]==0)base[6]=0;
            var actual=host.getStats();
            float[] result={actual.tnt(),actual.nuke(),actual.hydro(),actual.amat(),actual.dirty(),actual.schrab(),actual.euph()};
            for(int stage=0;stage<7;stage++)check(Float.floatToIntBits(base[stage])==Float.floatToIntBits(result[stage]),"source inventory exact float sample="+sample+" stage="+stage);
            var fresh=new com.hbm.ntm.blockentity.CustomNukeBlockEntity(BlockPos.ZERO,ModBlocks.NUKE_CUSTOM.get().defaultBlockState());
            fresh.load(host.saveWithoutMetadata());
            check(fresh.getStats().equals(actual),"new modern save/reload retains every legal inventory sample="+sample);
        }
        helper.succeed();
    }


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "coldFalloutQueue", timeoutTicks = 1800)
    public static void coldFalloutQueueResumesSavedColumn(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(1, 1, 1));
        var target = new net.minecraft.world.level.ChunkPos(origin.offset(-2048, 0, 2048));
        check(level.getChunkSource().getChunkNow(target.x, target.z) == null, "cold work area");
        var rain = com.hbm.ntm.entity.effect.FalloutRainEntity.create(level, origin.getX(), origin.getY(), origin.getZ(), 1);
        var tag = rain.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        tag.putBoolean("firstTick", false);
        tag.putInt("tickDelay", 0);
        tag.putLongArray("outerChunks", new long[] {target.toLong()});
        tag.putLong("activeChunk", target.toLong());
        tag.putBoolean("activeOuterChunk", true);
        tag.putInt("activeColumnIndex", 253);
        rain.load(tag);
        rain.tick();
        var pending = rain.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        rain.discard();
        check(pending.getInt("activeColumnIndex") == 253 && pending.getLong("activeChunk") == target.toLong()
                && pending.getLongArray("outerChunks").length == 1, "waiting must preserve the queued column");
        check(level.getChunkSource().getChunkNow(target.x, target.z) == null, "first tick must not block for terrain");
        var restored = com.hbm.ntm.entity.effect.FalloutRainEntity.create(level, 0, 0, 0, 1);
        restored.load(pending);
        helper.onEachTick(() -> {
            if (!restored.isRemoved()) restored.tick();
            if (restored.isRemoved()) {
                check(restored.getOuterChunksRemaining() == 0, "saved queue drained");
                for (int x = target.x - 1; x <= target.x + 1; x++) {
                    for (int z = target.z - 1; z <= target.z + 1; z++) {
                        check(level.getChunkSource().getChunkNow(x, z) != null, "neighbor ready on completion");
                    }
                }
                helper.succeed();
            }
        });
        helper.runAfterDelay(1790, restored::discard);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNukeLifecycle", timeoutTicks = 12000)
    public static void nuclearLoadoutsFinishRealDestructionAndFallout(GameTestHelper helper) {
        var level = helper.getLevel();
        var loadedColumn = helper.absolutePos(new BlockPos(1, 1, 1));
        var origin = new BlockPos(loadedColumn.getX(), 220, loadedColumn.getZ());
        int oldThreads = com.hbm.ntm.config.BombConfig.mk5WorkerThreads();
        com.hbm.ntm.config.BombConfig.MK5_WORKER_THREADS.set(4);
        var baseline = new java.util.HashSet<net.minecraft.world.entity.Entity>();
        level.getAllEntities().forEach(baseline::add);
        try {
            for (int stage = 0; stage < 7; stage++) {
                BlockPos pos = origin;
                // Actual destructible geometry and an immune control at a negative and positive offset.
                for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2,-2,-2),pos.offset(2,2,2)))
                    level.setBlock(p,Blocks.STONE.defaultBlockState(),Block.UPDATE_NONE);
                BlockPos immune = pos.offset(3,0,0);
                level.setBlock(immune,Blocks.BEDROCK.defaultBlockState(),Block.UPDATE_NONE);
                if (stage == 6) {
                    level.setBlock(pos,ModBlocks.NUKE_N2.get().defaultBlockState(),Block.UPDATE_ALL);
                    var bomb = (com.hbm.ntm.blockentity.NuclearDeviceBlockEntity)level.getBlockEntity(pos);
                    for(int slot=0;slot<12;slot++) bomb.getItems().setStackInSlot(slot,nukeItem("n2_charge",1));
                    check(((com.hbm.ntm.block.NuclearDeviceBlock)ModBlocks.NUKE_N2.get()).detonateArmed(level,pos),"full N2 real block entry");
                } else {
                    level.setBlock(pos,ModBlocks.NUKE_CUSTOM.get().defaultBlockState(),Block.UPDATE_ALL);
                    var bomb=(com.hbm.ntm.blockentity.CustomNukeBlockEntity)level.getBlockEntity(pos);
                    bomb.getItems().setStackInSlot(0,new net.minecraft.world.item.ItemStack(Blocks.TNT,19));
                    if(stage==1) bomb.getItems().setStackInSlot(1,nukeItem("ingot_u235",1));
                    if(stage>=2) bomb.getItems().setStackInSlot(1,nukeItem("ingot_pu239",stage==2?4:2));
                    if(stage==2) bomb.getItems().setStackInSlot(2,nukeItem("cell_deuterium",1));
                    if(stage==3) bomb.getItems().setStackInSlot(2,nukeItem("cell_antimatter",1));
                    if(stage>=4) bomb.getItems().setStackInSlot(2,nukeItem("nugget_schrabidium",1));
                    if(stage==5) bomb.getItems().setStackInSlot(3,nukeItem("nugget_euphemium",1));
                    if(stage==1||stage==2) bomb.getItems().setStackInSlot(3,nukeItem("ingot_tungsten",40));
                    check(((com.hbm.ntm.block.CustomNukeBlock)ModBlocks.NUKE_CUSTOM.get()).detonate(level,pos).wasSuccessful(),"custom real block entry stage="+stage);
                }
                var spawned=nukeEntities(level);spawned.removeAll(baseline);
                var core=spawned.stream().filter(e->e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk5Entity
                        ||e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk3Entity||e instanceof com.hbm.ntm.entity.logic.BalefireExplosionEntity).findFirst().orElseThrow();
                long start=System.nanoTime();int ticks=0;
                while(!core.isRemoved() && ticks<200000 && System.nanoTime()-start<180_000_000_000L){
                    core.tick();ticks++;
                    if(core instanceof com.hbm.ntm.entity.logic.NukeExplosionMk5Entity) {
                        // This loop manually ticks the entity inside a single server tick.
                        // Give pending region tickets the normal server chunk task pump.
                        for (int task=0; task<64 && level.getChunkSource().pollTask(); task++) {}
                        java.util.concurrent.locks.LockSupport.parkNanos(250_000L);
                    }
                }
                check(core.isRemoved(),"real procedural destruction completes stage="+stage+" ticks="+ticks);
                // MK5 uses resistance; source balefire/FLEIJA directly clear the column/sphere.
                check(level.getBlockState(immune).is(Blocks.BEDROCK)==(stage<3||stage==6),"source branch bedrock behavior stage="+stage);
                int cleared=0;
                for(BlockPos p:BlockPos.betweenClosed(pos.offset(-2,-2,-2),pos.offset(2,2,2)))if(!level.getBlockState(p).is(Blocks.STONE))cleared++;
                check(cleared>1,"real terrain destruction stage="+stage+" cleared="+cleared);
                var fallout=new java.util.ArrayList<com.hbm.ntm.entity.effect.FalloutRainEntity>();
                for(var entity:level.getAllEntities())if(!entity.isRemoved()&&!baseline.contains(entity)&&entity instanceof com.hbm.ntm.entity.effect.FalloutRainEntity rain)fallout.add(rain);
                check(fallout.size()==(stage==1||stage==2?1:0),"only fissile/fusion produce fallout stage="+stage);
                if(!fallout.isEmpty())check(fallout.get(0).getScale()==(stage==1?172:232)*com.hbm.ntm.config.BombConfig.falloutRangePercent()/100,"actual fallout extent includes source salted reduction stage="+stage);
                HbmNtm.LOGGER.info("[CUSTOM_NUKE_LIFECYCLE] stage={} ticks={} cleared={} durationMs={} fallout={}",stage,ticks,cleared,(System.nanoTime()-start)/1_000_000,fallout.size());
                var remove=new java.util.ArrayList<net.minecraft.world.entity.Entity>();
                for(var entity:level.getAllEntities())if(!baseline.contains(entity))remove.add(entity);
                remove.forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            com.hbm.ntm.config.BombConfig.MK5_WORKER_THREADS.set(oldThreads);
            var remove=new java.util.ArrayList<net.minecraft.world.entity.Entity>();
            for(var entity:level.getAllEntities())if(!baseline.contains(entity))remove.add(entity);
            remove.forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNukeComplete")
    public static void nuclearMenusClicksReloadAndFallingPose(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var oldPlayer = player.position();
        try {
            for (var block : new Block[]{ModBlocks.NUKE_CUSTOM.get(), ModBlocks.NUKE_N2.get()}) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var host = level.getBlockEntity(pos);
                var items = host instanceof com.hbm.ntm.blockentity.CustomNukeBlockEntity custom ? custom.getItems()
                        : ((com.hbm.ntm.blockentity.NuclearDeviceBlockEntity) host).getItems();
                var menu = host instanceof com.hbm.ntm.blockentity.CustomNukeBlockEntity custom
                        ? new com.hbm.ntm.menu.CustomNukeMenu(1, player.getInventory(), custom)
                        : new com.hbm.ntm.menu.NuclearDeviceMenu(1, player.getInventory(), (com.hbm.ntm.blockentity.NuclearDeviceBlockEntity) host);
                player.moveTo(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5,0,0);
                check(menu.stillValid(player), "source live tile menu valid");
                player.moveTo(pos.getX()+8.51, pos.getY()+.5, pos.getZ()+.5,0,0);
                check(!menu.stillValid(player), "source eight-block distance boundary");
                player.moveTo(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5,0,0);
                var cargo = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 37);
                cargo.getOrCreateTag().putString("audit", "normal-click-NBT");
                menu.setCarried(cargo.copy());
                menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                check(net.minecraft.world.item.ItemStack.matches(items.getStackInSlot(0),cargo), "ordinary click preserves stack count and NBT");
                menu.clicked(0,1,net.minecraft.world.inventory.ClickType.PICKUP,player);
                check(menu.getCarried().getCount()==19 && items.getStackInSlot(0).getCount()==18, "right-click splits ordinary source slot");
                menu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
                host.load(new net.minecraft.nbt.CompoundTag());
                check(items.getStackInSlot(0).isEmpty(), "source reading empty inventory clears old stacks");
                for (Direction side : Direction.values()) check(!host.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, side).isPresent(), "manual assembly has no sided automation");
                level.removeBlock(pos,false);
                check(!menu.stillValid(player), "removed host closes menu");
            }
            var falling = com.hbm.ntm.entity.projectile.FallingNukeEntity.create(level,pos.getX()+.5,200,pos.getZ()+.5,0,0,0,0,0,0,0,(byte)5);
            check(falling.getXRot()==0 && falling.xRotO==0 && falling.getYRot()==0 && falling.yRotO==0, "source block-spawn setPositionAndRotation resets constructor90");
            for (int tick=0;tick<20;tick++) falling.tick();
            check(falling.getXRot()==-40 && Math.abs(falling.getDeltaMovement().y+1)<.000001, "source falling pitch and terminal velocity");
        } finally {
            player.moveTo(oldPlayer.x,oldPlayer.y,oldPlayer.z,0,0);
            level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNuke")
    public static void customNukeLiveInventoryAndFloatSync(GameTestHelper helper) throws Exception {
        var bomb = new com.hbm.ntm.blockentity.CustomNukeBlockEntity(BlockPos.ZERO,
                ModBlocks.NUKE_CUSTOM.get().defaultBlockState());
        var items = bomb.getItems();
        items.setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TNT, 4));
        items.setStackInSlot(1, nukeItem("ingot_u235", 4));
        check(bomb.getStats().nuke() == 60, "initial fissile stage");
        items.getStackInSlot(0).shrink(1);
        check(bomb.getStats().nuke() == 0, "in-place extraction invalidates TNT16 prerequisite");
        items.getStackInSlot(0).grow(1);
        check(bomb.getStats().nuke() == 60, "in-place merge restores fissile stage");

        // Exercise the actual menu shift merge, which grows existing stacks in place.
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var menu = new com.hbm.ntm.menu.CustomNukeMenu(1, player.getInventory(), bomb);
        player.getInventory().setItem(9, nukeItem("ingot_u235", 2));
        menu.quickMoveStack(player, 27);
        check(bomb.getStats().nuke() == 90, "Shift merge updates cached yield immediately");
        player.getInventory().setItem(9, net.minecraft.world.item.ItemStack.EMPTY);

        var dataClass = Class.forName("com.hbm.ntm.menu.CustomNukeMenu$StatsData");
        var constructor = dataClass.getDeclaredConstructor(); constructor.setAccessible(true);
        Object server = constructor.newInstance(), client = constructor.newInstance();
        var setStats = dataClass.getDeclaredMethod("setStats", com.hbm.ntm.blockentity.CustomNukeBlockEntity.CustomNukeStats.class);
        var get = dataClass.getDeclaredMethod("get", int.class);
        var set = dataClass.getDeclaredMethod("set", int.class, int.class);
        var toStats = dataClass.getDeclaredMethod("toStats");
        for (var m : new java.lang.reflect.Method[]{setStats, get, set, toStats}) m.setAccessible(true);
        var expected = new com.hbm.ntm.blockentity.CustomNukeBlockEntity.CustomNukeStats(
                16.8F, 60.3F, 123.456F, 0.005F, 99.99F, Float.POSITIVE_INFINITY, 1, true);
        setStats.invoke(server, expected);
        for (int i = 0; i < 8; i++) {
            final int index = i;
            var wire = new java.util.ArrayList<net.minecraft.world.inventory.DataSlot>();
            com.hbm.ntm.util.HbmMenuDataSlots.addInt(wire::add,
                    () -> { try { return (int) get.invoke(server, index); } catch (Exception e) { throw new RuntimeException(e); } },
                    value -> { try { set.invoke(client, index, value); } catch (Exception e) { throw new RuntimeException(e); } });
            for (var slot : wire) slot.set((short) slot.get());
        }
        check(expected.equals(toStats.invoke(client)), "menu short-pair transport preserves all float bits, including overflow from legal multipliers");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNuke")
    public static void customNukeStagesMatchSourceThresholds(GameTestHelper helper) {
        for (String id : new String[]{"custom_tnt", "custom_nuke", "custom_hydro", "custom_amat", "custom_dirty", "custom_schrab", "custom_fall", "n2_charge"}) {
            check(nukeItem(id, 1).getMaxStackSize() == 1, "source special component stack limit: " + id);
        }
        var charge = nukeItem("n2_charge", 1);
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        charge.getItem().appendHoverText(charge, helper.getLevel(), tooltip, net.minecraft.world.item.TooltipFlag.NORMAL);
        check(tooltip.size() == 2 && tooltip.get(1).equals(ModBlocks.NUKE_N2.get().getName()), "source ItemN2 assembly target tooltip");
        var bomb = new com.hbm.ntm.blockentity.CustomNukeBlockEntity(BlockPos.ZERO, ModBlocks.NUKE_CUSTOM.get().defaultBlockState());
        var items = bomb.getItems();
        items.setStackInSlot(0, nukeItem("custom_tnt", 2));
        items.setStackInSlot(1, nukeItem("custom_nuke", 1));
        items.setStackInSlot(2, nukeItem("custom_hydro", 1));
        items.setStackInSlot(3, nukeItem("custom_amat", 1));
        items.setStackInSlot(4, nukeItem("custom_schrab", 1));
        items.setStackInSlot(5, nukeItem("ingot_euphemium", 1));
        var s = bomb.getStats();
        check(s.nuke() == 30 && s.hydro() == 0 && s.amat() == 0 && s.schrab() == 0 && s.euph() == 0, "30 fissile cannot trigger advanced stages");
        items.setStackInSlot(1, nukeItem("custom_nuke", 2));
        s = bomb.getStats();
        check(s.hydro() == 0 && s.amat() == 15 && s.schrab() == 15 && s.euph() == 1, "60 fissile enables antimatter and Schrab/Euph");
        items.setStackInSlot(1, nukeItem("custom_nuke", 4));
        check(bomb.getStats().hydro() == 30, "120 fissile enables fusion");
        items.setStackInSlot(6, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.REDSTONE, 2));
        items.setStackInSlot(7, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.REDSTONE, 3));
        check(bomb.getStats().tnt() == 20 * (1.05F * 2 * (1.05F * 3)), "source per-slot coefficient times count multiplication");
        bomb.clearSlots();
        items.setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TNT, 4));
        items.setStackInSlot(1, nukeItem("ingot_u235", 2));
        check(bomb.getStats().nuke() == 30, "TNT16 inclusive boundary");
        items.setStackInSlot(0, nukeItem("custom_tnt", 1));
        check(bomb.getStats().nuke() == 0, "below TNT16 disables fissile");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNuke")
    public static void n2SourceInventoryAndDetonation(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var state = ModBlocks.NUKE_N2.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var bomb = (com.hbm.ntm.blockentity.NuclearDeviceBlockEntity) level.getBlockEntity(pos);
        var block = (com.hbm.ntm.block.NuclearDeviceBlock) state.getBlock();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var menu = new com.hbm.ntm.menu.NuclearDeviceMenu(1, player.getInventory(), bomb);
        var before = nukeEntities(level);
        try {
            check(menu.getSlot(0).getMaxStackSize(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 64)) == 64,
                    "source N2 ordinary slot accepts64 stackable items");
            check(menu.getSlot(0).getMaxStackSize(nukeItem("n2_charge", 1)) == 1, "source n2_charge item itself is unstackable");
            for (int filled = 0; filled < 12; filled++) {
                check(!bomb.isReady(), "N2 cannot fire with " + filled + " valid slots");
                check(block.detonateFromRemote(level, pos) == com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.ERROR_MISSING_COMPONENT, "partial N2 remains intact");
                bomb.getItems().setStackInSlot(filled, nukeItem("n2_charge", 1));
            }
            bomb.getItems().setStackInSlot(11, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT));
            check(!menu.hasComponent(11) && !bomb.isReady(), "wrong N2 item is neither gauge progress nor armed");
            bomb.getItems().setStackInSlot(11, nukeItem("n2_charge", 1));
            check(bomb.isReady(), "all12 valid slots arm regardless of stack counts");
            check(bomb.getItems().getStackInSlot(0).getCount() == 1, "source unstackable charges survive handler storage");
            check(block.detonateFromRemote(level, pos).wasSuccessful() && level.getBlockState(pos).isAir(), "actual remote N2 consumes casing");
            var spawned = nukeEntities(level); spawned.removeAll(before);
            var core = spawned.stream().filter(e -> e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk5Entity).findFirst().orElseThrow();
            var tag = core.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            check(tag.getInt("length") == com.hbm.ntm.explosion.NuclearExplosionUtil.n2Radius() && !tag.getBoolean("fallout"), "N2 fixed configured radius and no radiation/fallout");
            check(spawned.stream().filter(e -> e instanceof com.hbm.ntm.entity.effect.NukeTorexEntity).count() == 1, "N2 standard cloud");
            check(bomb.getItems().getStackInSlot(0).isEmpty(), "detonation clears full stacks");
        } finally {
            var spawned = nukeEntities(level); spawned.removeAll(before); spawned.forEach(net.minecraft.world.entity.Entity::discard);
            bomb.clearSlots(); level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNuke")
    public static void customNukeActualBranchEffects(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        // Input values deliberately include fractional yield and salted caps.
        float[][] inputs = {{75.8F,0,0,0,1000,0,0}, {16.8F,30.3F,0,0,1000,0,0},
                {16.8F,120.3F,30.6F,0,1000,0,0}, {16.8F,60.3F,30.6F,15.7F,1000,0,0},
                {16.8F,60.3F,30.6F,15.7F,1000,15.8F,0}, {16.8F,60.3F,30.6F,15.7F,1000,15.8F,1},
                {68.04000091552734F,60,180,0,0,0,0}};
        // Legacy explode uses compound assignment: hydro += (nuke/2 + tnt/4).
        // Its rounding can differ from the GUI's left-associative adjustedHydrogen.
        float[] yields = {75.8F,30.3F+16.8F/2F,30.6F+(120.3F/2F+16.8F/4F),
                15.7F+(30.6F/2F+60.3F/4F+16.8F/8F),15.8F+(15.7F/2F+30.6F/4F+60.3F/8F+16.8F/16F),
                150,180F+(60F/2F+68.04000091552734F/4F)};
        check(Float.floatToRawIntBits(yields[6]) != Float.floatToRawIntBits(
                com.hbm.ntm.explosion.CustomNukeExplosion.adjustedHydrogen(68.04000091552734F,60,180)),
                "source explosion versus GUI rounding fixture");
        for (int branch = 0; branch < inputs.length; branch++) {
            var before = nukeEntities(level);
            try {
                var v = inputs[branch];
                com.hbm.ntm.explosion.CustomNukeExplosion.explode(level, pos.getX(), pos.getY(), pos.getZ(), v[0],v[1],v[2],v[3],v[4],v[5],v[6]);
                var spawned = nukeEntities(level); spawned.removeAll(before);
                check(spawned.size() == 2, "one core and one matching cloud branch=" + branch);
                final int stage = branch == 6 ? 2 : branch;
                var core = spawned.stream().filter(e -> stage < 3 ? e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk5Entity
                        : stage == 3 ? e instanceof com.hbm.ntm.entity.logic.BalefireExplosionEntity
                        : e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk3Entity).findFirst().orElseThrow();
                var tag = core.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                check(tag.getInt(stage < 3 ? "length" : "destructionRange") == (int) yields[branch], "source core radius branch=" + branch);
                double shift = stage == 5 ? 0 : 0.5D;
                check(core.getX() == pos.getX() + shift && core.getZ() == pos.getZ() + shift
                        && core.getY() == pos.getY() + (stage == 1 ? 5 : shift), "source core offsets branch=" + branch);
                if (stage < 3) check(tag.getBoolean("fallout") == (stage > 0)
                        && tag.getInt("falloutAdd") == (stage == 1 ? 100 : stage == 2 && branch != 6 ? 25 : 0), "salted stage and no-fallout TNT");
                if (stage < 4) {
                    var cloud = (com.hbm.ntm.entity.effect.NukeTorexEntity) spawned.stream().filter(e -> e instanceof com.hbm.ntm.entity.effect.NukeTorexEntity).findFirst().orElseThrow();
                    var expected = com.hbm.ntm.entity.effect.NukeTorexEntity.create(level, 0,0,0,yields[branch], stage == 3 ? 1 : 0);
                    check(Float.floatToRawIntBits(cloud.getCloudScale()) == Float.floatToRawIntBits(expected.getCloudScale()), "exact float Torex scale branch=" + branch);
                    check(cloud.getCloudType() == (stage == 3 ? 1 : 0) && cloud.getY() == pos.getY() + 5, "standard/balefire cloud position");
                } else check(spawned.stream().anyMatch(e -> stage == 5 ? e instanceof com.hbm.ntm.entity.effect.CloudFleijaRainbowEntity
                        : e instanceof com.hbm.ntm.entity.effect.CloudFleijaEntity), "FLEIJA versus rainbow cloud");
            } finally {
                var spawned = nukeEntities(level); spawned.removeAll(before); spawned.forEach(net.minecraft.world.entity.Entity::discard);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNuke")
    public static void customNukeEmptyAndFallingContract(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        var state = ModBlocks.NUKE_CUSTOM.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.NORTH);
        var block = (com.hbm.ntm.block.CustomNukeBlock) state.getBlock();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        check(block.detonateFromRemote(level, pos) == com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.DETONATED, "empty source casing is consumed");
        var before = nukeEntities(level);
        try {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var bomb = (com.hbm.ntm.blockentity.CustomNukeBlockEntity) level.getBlockEntity(pos);
            bomb.getItems().setStackInSlot(0, nukeItem("custom_fall", 1));
            check(block.detonateFromRemote(level, pos) == com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.TRIGGERED, "fall-only casing still falls");
            var spawned = nukeEntities(level); spawned.removeAll(before);
            var falling = (com.hbm.ntm.entity.projectile.FallingNukeEntity) spawned.stream().findFirst().orElseThrow();
            check(falling.legacyFacingMeta() == 5 && falling.getY() == pos.getY(), "source fall spawn and facing");
            var save = falling.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            check(save.getFloat("tnt") == 0 && save.getFloat("euph") == 0, "fall-only payload remains zero");
        } finally {
            var spawned = nukeEntities(level); spawned.removeAll(before); spawned.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "customNuke")
    public static void customNukeBoundariesAndFallingImpact(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var before = nukeEntities(level);
        check(com.hbm.ntm.explosion.CustomNukeExplosion.adjustedNuclear(10000,10000) == 200, "fissile cap200");
        check(com.hbm.ntm.explosion.CustomNukeExplosion.adjustedHydrogen(10000,10000,10000) == 350, "fusion cap350");
        check(com.hbm.ntm.explosion.CustomNukeExplosion.adjustedAntimatter(10000,10000,10000,10000) == 350, "balefire cap350");
        check(com.hbm.ntm.explosion.CustomNukeExplosion.adjustedSchrab(10000,10000,10000,10000,10000) == 250, "Schrab cap250");
        try {
            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            com.hbm.ntm.explosion.CustomNukeExplosion.explode(level,pos.getX(),pos.getY(),pos.getZ(),4,0,0,0,0,0,0);
            check(level.getBlockState(pos).isAir(), "small conventional TNT actually destroys terrain");
            var spawned = nukeEntities(level); spawned.removeAll(before);
            check(spawned.isEmpty(), "small TNT does not spawn nuclear core/cloud");

            var falling = com.hbm.ntm.entity.projectile.FallingNukeEntity.create(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                    16,60,0,15,40,15,1,(byte)3);
            var saved = falling.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            var restored = new com.hbm.ntm.entity.projectile.FallingNukeEntity(com.hbm.ntm.registry.ModEntityTypes.FALLING_NUKE.get(),level);
            restored.load(saved);
            check(restored.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getFloat("dirty") == 40
                    && restored.legacyFacingMeta() == 3, "falling disk preserves source payload and facing");
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.addFreshEntity(restored);
            restored.tick();
            check(restored.isRemoved(), "touchdown consumes falling bomb");
            spawned = nukeEntities(level); spawned.removeAll(before);
            check(spawned.stream().anyMatch(e -> e instanceof com.hbm.ntm.entity.effect.CloudFleijaRainbowEntity), "falling impact uses highest payload branch");
            spawned.forEach(net.minecraft.world.entity.Entity::discard);

            com.hbm.ntm.entity.logic.NukeExplosionMk3Entity.registerAntiTeleportEntry(level,pos.getX(),pos.getY(),pos.getZ(),20);
            try {
                com.hbm.ntm.explosion.CustomNukeExplosion.explode(level,pos.getX(),pos.getY(),pos.getZ(),16,60,0,0,0,15,0);
                spawned = nukeEntities(level); spawned.removeAll(before);
                check(spawned.isEmpty(), "ordinary Schrab FLEIJA respects source interference");
                com.hbm.ntm.explosion.CustomNukeExplosion.explode(level,pos.getX(),pos.getY(),pos.getZ(),16,60,0,0,0,15,1);
                spawned = nukeEntities(level); spawned.removeAll(before);
                check(spawned.size() == 2, "Euphemium direct core bypasses ordinary FLEIJA interference");
            } finally {
                com.hbm.ntm.entity.logic.NukeExplosionMk3Entity.clearAntiTeleportEntries(level);
            }
        } finally {
            var spawned = nukeEntities(level); spawned.removeAll(before); spawned.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    private static net.minecraft.world.item.ItemStack nukeItem(String name, int count) {
        return new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem(name).get(), count);
    }

    private static java.util.Set<net.minecraft.world.entity.Entity> nukeEntities(net.minecraft.server.level.ServerLevel level) {
        var result = new java.util.HashSet<net.minecraft.world.entity.Entity>();
        for (var e : level.getAllEntities()) if (!e.isRemoved() && (e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk5Entity
                || e instanceof com.hbm.ntm.entity.logic.NukeExplosionMk3Entity || e instanceof com.hbm.ntm.entity.logic.BalefireExplosionEntity
                || e instanceof com.hbm.ntm.entity.effect.NukeTorexEntity || e instanceof com.hbm.ntm.entity.effect.CloudFleijaEntity
                || e instanceof com.hbm.ntm.entity.effect.CloudFleijaRainbowEntity || e instanceof com.hbm.ntm.entity.projectile.FallingNukeEntity)) result.add(e);
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "balefireRegression")
    public static void balefireColumnsRespectModernHeightAndSourceRim(GameTestHelper helper) {
        var level = helper.getLevel();
        int bottom = level.getMinBuildHeight();
        check(bottom < 0, "exercise a modern negative world bottom");
        // Surface is the first air block. Cover a shallow rim, a negative-Y
        // surface and the recorded modern strong-core-to-bottom behavior.
        int[] surfaces = {80, -16, 80};
        int[] offsets = {15, 10, 0};
        int[] floors = {79, bottom, bottom};
        var original = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        try {
            for (int sample = 0; sample < surfaces.length; sample++) {
                int x = -12001 - sample * 32;
                int z = -12001;
                for (int y = bottom; y < level.getMaxBuildHeight(); y++) {
                    var pos = new BlockPos(x, y, z);
                    original.put(pos, level.getBlockState(pos));
                    level.setBlock(pos, (y == bottom ? Blocks.BEDROCK
                            : y < surfaces[sample] ? Blocks.COBBLESTONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_NONE);
                }
                var explosion = new ExplosionBalefire(x - offsets[sample], 64, z, level, 16);
                explosion.lastposX = offsets[sample];
                explosion.update();
                check(level.getBlockState(new BlockPos(x, floors[sample], z))
                        .is(floors[sample] == bottom ? Blocks.BEDROCK : Blocks.COBBLESTONE), "floor remains sample=" + sample);
                for (int y = floors[sample] + 1; y <= surfaces[sample]; y++) {
                    var state = level.getBlockState(new BlockPos(x, y, z));
                    check(state.isAir() || state.is(ModBlocks.BALEFIRE.get()), "column clears sample=" + sample + " y=" + y);
                }
            }
        } finally {
            original.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_NONE));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "balefireRegression")
    public static void balefireNegativeCoordinatesUseContainingBlock(GameTestHelper helper) throws Exception {
        var entity = com.hbm.ntm.entity.logic.BalefireExplosionEntity.create(helper.getLevel(), -16.5D, -12.5D, -0.5D, 16);
        var initialize = entity.getClass().getDeclaredMethod("initializeExplosion", boolean.class);
        initialize.setAccessible(true);
        initialize.invoke(entity, false);
        var field = entity.getClass().getDeclaredField("explosion");
        field.setAccessible(true);
        var explosion = (ExplosionBalefire) field.get(entity);
        check(explosion.posX == -17 && explosion.posY == -13 && explosion.posZ == -1,
                "negative coordinates must floor, rather than truncate toward zero");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void barrelExplosionConsumesShellWithoutDuplicateDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(0, 80, 0));
        var bounds = new net.minecraft.world.phys.AABB(pos).inflate(8);
        for (Block barrel : new Block[]{ModBlocks.RED_BARREL.get(), ModBlocks.PINK_BARREL.get(),
                ModBlocks.LOX_BARREL.get(), ModBlocks.TAINT_BARREL.get(), ModBlocks.YELLOW_BARREL.get(),
                ModBlocks.VITRIFIED_BARREL.get()}) {
            try {
                level.setBlock(pos, barrel.defaultBlockState(), Block.UPDATE_ALL);
                var explosion = new net.minecraft.world.level.Explosion(level, null,
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 4.0F, false,
                        net.minecraft.world.level.Explosion.BlockInteraction.DESTROY);
                explosion.explode();
                explosion.finalizeExplosion(false);
                check(level.getBlockState(pos).isAir(), "explosion consumes " + barrel);
                var shells = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds,
                        item -> item.getItem().is(barrel.asItem()));
                check(shells.isEmpty(), "exploded barrel must not also drop a reusable shell: " + barrel
                        + " drops=" + shells.stream().map(item -> item.getItem().toString()).toList());
                var primed = level.getEntitiesOfClass(com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity.class, bounds);
                check(primed.size() == (barrel == ModBlocks.VITRIFIED_BARREL.get() ? 0 : 1),
                        "only vitrified waste suppresses the chain reaction: " + barrel);
                if (!primed.isEmpty()) check(primed.get(0).fuse() >= 50 && primed.get(0).fuse() <= 149,
                        "barrel chain fuse keeps the source 50..149 range");
            } finally {
                level.getEntities(null, bounds).forEach(net.minecraft.world.entity.Entity::discard);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void loxBarrelChainFreezesLivingEntitiesWithoutTerrainBlast(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(25, 80, 0));
        var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
        check(pig != null, "pig fixture exists");
        pig.setPos(pos.getX() + 4.5D, pos.getY(), pos.getZ() + 0.5D);
        pig.setInvulnerable(true);
        level.addFreshEntity(pig);
        var stone = pos.west(2);
        var primed = com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity.createFixedFuse(level,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                ModBlocks.LOX_BARREL.get(), 0, true);
        try {
            level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            primed.tick();
            check(primed.isRemoved(), "expired chain entity detonates");
            check(pig.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                            && pig.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                            && pig.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),
                    "LOX applies all three source freezing effects");
            check(level.getBlockState(pos.east(4)).is(Blocks.ICE), "LOX creates the source ice cage");
            check(level.getBlockState(stone).is(Blocks.STONE), "LOX small blast preserves terrain");
        } finally {
            pig.discard();
            primed.discard();
            for (var cursor : BlockPos.betweenClosed(pos.offset(2, 0, -1), pos.offset(4, 2, 1)))
                level.removeBlock(cursor, false);
            level.removeBlock(stone, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void barrelFluidRecipesRequireTenBucketsAndReturnSteelTank(GameTestHelper helper) {
        var fluids = new com.hbm.ntm.fluid.FluidType[]{com.hbm.ntm.fluid.HbmFluids.DIESEL,
                com.hbm.ntm.fluid.HbmFluids.KEROSENE, com.hbm.ntm.fluid.HbmFluids.OXYGEN};
        var barrels = new Block[]{ModBlocks.RED_BARREL.get(), ModBlocks.PINK_BARREL.get(), ModBlocks.LOX_BARREL.get()};
        for (int i = 0; i < fluids.length; i++) {
            var tank = new com.hbm.ntm.fluid.HbmFluidTank(fluids[i], 10000);
            var slots = new net.minecraftforge.items.ItemStackHandler(2);
            slots.setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("tank_steel").get()));
            tank.setFill(9999);
            check(!com.hbm.ntm.fluid.HbmFluidItemTransfer.unloadTankToSlot(slots, 0, 1, tank),
                    "a partial ten-bucket fill must not consume the steel tank");
            check(tank.getFill() == 9999 && slots.getStackInSlot(0).getCount() == 1 && slots.getStackInSlot(1).isEmpty(),
                    "failed fill conserves fluid and items");
            tank.setFill(10000);
            check(com.hbm.ntm.fluid.HbmFluidItemTransfer.unloadTankToSlot(slots, 0, 1, tank), "full barrel fills");
            check(tank.getFill() == 0 && slots.getStackInSlot(0).isEmpty()
                    && slots.getStackInSlot(1).is(barrels[i].asItem()), "ten buckets produce the matching barrel");
            slots.setStackInSlot(0, slots.getStackInSlot(1));
            slots.setStackInSlot(1, net.minecraft.world.item.ItemStack.EMPTY);
            check(com.hbm.ntm.fluid.HbmFluidItemTransfer.loadTankFromSlot(slots, 0, 1, tank), "barrel drains");
            check(tank.getFill() == 10000 && slots.getStackInSlot(0).isEmpty()
                    && slots.getStackInSlot(1).is(com.hbm.ntm.registry.ModItems.legacyItem("tank_steel").get()),
                    "draining returns all ten buckets and the steel tank");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void barrelChainFuseSurvivesSaveAboveSignedByteRange(GameTestHelper helper) {
        var level = helper.getLevel();
        var original = com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity.createFixedFuse(level,
                0, 200, 0, ModBlocks.LOX_BARREL.get(), 149, true);
        var saved = new net.minecraft.nbt.CompoundTag();
        original.saveWithoutId(saved);
        var restored = new com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity(level);
        restored.load(saved);
        check(restored.fuse() == 149 && restored.getBlock() == ModBlocks.LOX_BARREL.get(),
                "save/load preserves the full chain fuse and barrel kind");
        restored.tick();
        check(!restored.isRemoved(), "a long fuse must not detonate immediately after loading");
        original.discard();
        restored.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion", timeoutTicks = 400)
    public static void yellowBarrelActualExplosionConvertsAllInputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(0, 100, 0));
        var barrel = (com.hbm.ntm.block.LegacyRadiationBarrelBlock) ModBlocks.YELLOW_BARREL.get();
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> saved = new java.util.LinkedHashMap<>();
        for (var cursor : BlockPos.betweenClosed(center.offset(-36, -36, -36), center.offset(36, 36, 36))) {
            var state = level.getBlockState(cursor);
            if (!state.isAir()) saved.put(cursor.immutable(), state);
            level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        }
        Block[] inputs = {block("ore_uranium"), block("ore_nether_uranium"), block("ore_gneiss_uranium"),
                Blocks.COAL_ORE, Blocks.SAND, Blocks.RED_SAND, Blocks.CLAY, Blocks.MOSSY_COBBLESTONE,
                Blocks.END_STONE, block("ore_nether_plutonium"), block("ore_uranium_scorched"),
                Blocks.GRASS_BLOCK, Blocks.MYCELIUM, Blocks.OAK_LOG, Blocks.OAK_PLANKS};
        try {
            for (boolean leak : new boolean[]{true, false}) {
                java.util.Map<BlockPos, Block> originals = new java.util.LinkedHashMap<>();
                int index = 0;
                for (int x = -14; x <= 14; x++) for (int y = -6; y <= 6; y++) for (int z = -14; z <= 14; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    var pos = center.offset(x, y, z);
                    Block input = inputs[index++ % inputs.length];
                    originals.put(pos, input);
                    level.setBlock(pos, input.defaultBlockState(), Block.UPDATE_NONE);
                }
                long seed = leak ? 34517L : 75163L;
                while ((RandomSource.create(seed).nextInt(3) == 0) != leak) seed++;
                // Calculate each original one-pass recipe independently of the barrel call.
                java.util.Map<BlockPos, Block> expected = new java.util.HashMap<>(originals);
                if (leak) {
                    var random = RandomSource.create(seed); random.nextInt(3);
                    for (int x = -35; x < 35; x++) for (int y = -35; y < 35; y++) for (int z = -35; z < 35; z++) {
                        int threshold = 612 + random.nextInt(122);
                        if (x * x + y * y + z * z >= threshold) continue;
                        var pos = center.offset(x, y, z);
                        Block input = originals.get(pos);
                        if (input != null) expected.put(pos, barrelRecipe(input, random));
                    }
                }
                level.random.setSeed(seed);
                barrel.explodeEntity(level, new net.minecraft.world.phys.Vec3(center.getX() + 0.5D,
                        center.getY() + 0.5D, center.getZ() + 0.5D), null);
                for (Block input : inputs) {
                    var counts = new java.util.TreeMap<String, Integer>();
                    int total = 0;
                    for (var sample : originals.entrySet()) if (sample.getValue() == input) {
                        var actual = level.getBlockState(sample.getKey());
                        if (leak) check(actual.is(expected.get(sample.getKey())), "actual barrel recipe " + input + " at " + sample.getKey());
                        counts.merge(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(actual.getBlock()).toString(), 1, Integer::sum);
                        total++;
                    }
                    HbmNtm.LOGGER.info("BARREL_CONVERSION branch={} seed={} input={} total={} outputs={}",
                            leak ? "leak" : "explosion", seed,
                            net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(input), total, counts);
                }
                // Neither branch may turn already scorched ore, end stone or nether plutonium into SA326/Tikite.
                for (var sample : originals.entrySet()) {
                    Block input = sample.getValue();
                    if (input == Blocks.END_STONE || input == block("ore_nether_plutonium") || input == block("ore_uranium_scorched")) {
                        var actual = level.getBlockState(sample.getKey());
                        check(actual.is(input) || actual.isAir() || actual.is(Blocks.FIRE) || actual.is(ModBlocks.GAS_RADON_DENSE.get()), "barrel must not borrow deprecated environment recipes");
                    }
                }
                for (var cursor : BlockPos.betweenClosed(center.offset(-36, -36, -36), center.offset(36, 36, 36)))
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(center).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            for (var cursor : BlockPos.betweenClosed(center.offset(-36, -36, -36), center.offset(36, 36, 36)))
                level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            saved.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_NONE));
        }
        helper.succeed();
    }

    private static Block barrelRecipe(Block input, RandomSource random) {
        if (input == Blocks.SAND || input == Blocks.RED_SAND)
            return random.nextInt(20) == 1 ? block(input == Blocks.SAND ? "waste_trinitite" : "waste_trinitite_red") : input;
        if (input == Blocks.COAL_ORE) {
            int draw = random.nextInt(10);
            return draw >= 1 && draw <= 3 ? Blocks.DIAMOND_ORE : draw == 9 ? Blocks.EMERALD_ORE : input;
        }
        for (String prefix : new String[]{"ore_", "ore_nether_", "ore_gneiss_"})
            if (input == block(prefix + "uranium")) return block(prefix + (random.nextInt(100) == 1 ? "schrabidium" : "uranium_scorched"));
        if (input == Blocks.CLAY) return Blocks.TERRACOTTA;
        if (input == Blocks.MOSSY_COBBLESTONE) return Blocks.COAL_ORE;
        if (input == Blocks.GRASS_BLOCK) return ModBlocks.WASTE_EARTH.get();
        if (input == Blocks.MYCELIUM) return ModBlocks.WASTE_MYCELIUM.get();
        if (input == Blocks.OAK_LOG) return ModBlocks.WASTE_LOG.get();
        if (input == Blocks.OAK_PLANKS) return ModBlocks.WASTE_PLANKS.get();
        return input;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion")
    public static void mk5DefaultOreOutcomesKeepOriginalEffectiveRates(GameTestHelper helper) throws Exception {
        var owner = com.hbm.ntm.radiation.LegacyFalloutConversions.class;
        var entries = owner.getDeclaredField("entries"); entries.setAccessible(true);
        var defaults = owner.getDeclaredField("DEFAULT_ENTRIES"); defaults.setAccessible(true);
        var previous = entries.get(null);
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var old = level.getBlockState(pos);
        entries.set(null, defaults.get(null));
        try {
            for (String input : new String[]{"ore_uranium", "ore_gneiss_uranium", "ore_nether_uranium"}) {
                int bound = input.equals("ore_nether_uranium") ? 100 : 10;
                int converted = 0;
                for (int draw = 0; draw < bound; draw++) {
                    long seed = 0;
                    while (new java.util.Random(seed).nextInt(bound) != draw) seed++;
                    level.setBlock(pos, block(input).defaultBlockState(), Block.UPDATE_NONE);
                    com.hbm.ntm.radiation.LegacyFalloutConversions.legacySelectionRandom().setSeed(seed);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 1D);
                    String output = bound == 100 ? "ore_nether_" : "ore_sellafield_";
                    boolean success = level.getBlockState(pos).is(block(output + "schrabidium"));
                    check(result.matched(), "MK5 rule matches " + input);
                    check(success || level.getBlockState(pos).is(block(output + "uranium_scorched")), "only SA326 or scorched output");
                    check(success == (draw < 2), "original first weight owns draws 0 and 1: " + input + " draw=" + draw);
                    if (success) converted++;
                }
                check(converted == 2, "2 of " + bound + " equally likely draws convert " + input);
            }
        } finally {
            entries.set(null, previous);
            level.setBlock(pos, old, Block.UPDATE_NONE);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion")
    public static void balefireClusterKeepsAxisAndFailedInputs(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var old = level.getBlockState(pos);
        var above = level.getBlockState(pos.above());
        var method = ExplosionBalefire.class.getDeclaredMethod("transmuteSchrabidiumCluster", BlockPos.class);
        method.setAccessible(true);
        var explosion = new ExplosionBalefire(pos.getX(), pos.getY(), pos.getZ(), level, 16);
        try {
            int successes = 0;
            for (Direction.Axis axis : Direction.Axis.values()) for (long seed = 0; seed < 256; seed++) {
                var input = block("block_schrabidium_cluster").defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
                level.setBlock(pos, input, Block.UPDATE_NONE);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                level.random.setSeed(seed);
                boolean success = RandomSource.create(seed).nextInt(10) == 0;
                method.invoke(explosion, pos);
                var actual = level.getBlockState(pos);
                check(actual.is(block(success ? "block_euphemium_cluster" : "block_schrabidium_cluster")), "cluster success/retention seed=" + seed);
                check(actual.getValue(RotatedPillarBlock.AXIS) == axis, "cluster axis " + axis);
                check(level.getBlockState(pos.above()).is(success ? ModBlocks.BALEFIRE.get() : Blocks.AIR), "fire follows successful conversion");
                if (success) successes++;
            }
            check(successes > 0 && successes < 768, "both outcomes exercised");
        } finally {
            level.setBlock(pos, old, Block.UPDATE_NONE);
            level.setBlock(pos.above(), above, Block.UPDATE_NONE);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion")
    public static void genericWasteAndDeprecatedEnvironmentUseDifferentFailureRules(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var old = level.getBlockState(pos);
        try {
            for (String prefix : new String[]{"ore_", "ore_nether_", "ore_gneiss_"}) {
                var input = block(prefix + "uranium").defaultBlockState();
                for (long seed = 0; seed < 512; seed++) {
                    level.setBlock(pos, input, Block.UPDATE_NONE);
                    level.random.setSeed(seed);
                    ExplosionNukeGeneric.wasteDest(level, pos);
                    boolean converted = RandomSource.create(seed).nextInt(100) == 1;
                    check(level.getBlockState(pos).is(block(prefix + (converted ? "schrabidium" : "uranium_scorched"))), "generic 1%/99% " + prefix);
                    level.setBlock(pos, input, Block.UPDATE_NONE);
                    ExplosionNukeGeneric.wasteDestNoSchrab(level, pos);
                    check(level.getBlockState(pos).equals(input), "noSchrab preserves ore");
                }
            }
            for (long seed = 0; seed < 512; seed++) {
                level.setBlock(pos, block("ore_uranium").defaultBlockState(), Block.UPDATE_NONE);
                level.random.setSeed(seed);
                NukeEnvironmentalEffect.applyStandardEffect(level, pos);
                boolean converted = RandomSource.create(seed).nextInt(1000) < 10;
                check(level.getBlockState(pos).is(block(converted ? "ore_schrabidium" : "ore_uranium")), "deprecated 1% preserves failed ore");
            }
        } finally { level.setBlock(pos, old, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static Block block(String name) { return ModBlocks.legacyBlock(name).get(); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
