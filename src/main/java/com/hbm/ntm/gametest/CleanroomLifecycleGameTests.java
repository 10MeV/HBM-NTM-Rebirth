package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomState;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class CleanroomLifecycleGameTests {
    private static void check(boolean v, String message) { if (!v) throw new AssertionError(message); }
    private static void near(double a, double b, String message) { check(Math.abs(a-b)<1E-8, message+": "+a+" expected "+b); }

    @GameTest(templateNamespace=HbmNtm.MOD_ID, template="empty", batch="cleanroomLifecycle")
    public static void suspendedConcentrationSettlesPriorLeakButNeverAdvancesWhileUnknown(GameTestHelper helper) {
        var state=new CleanroomState(.8,0,false); state.leak(0); state.suspend(4);
        near(state.concentration(4000),.7,"settle4 leaked ticks then freeze");
        near(state.add(1,4001),0,"suspended cannot purify"); state.resume(4001);
        near(state.concentration(4005),.6,"resume actual leakage from remaining value");
        var door = new CleanroomState(1, 0, false);
        long opened = door.activeTime(5);
        door.suspend(7);
        door.suspend(100);
        door.resume(207);
        door.confirmLeak(opened, 209);
        near(door.concentration(209), .9, "late door confirmation excludes 200 suspended ticks");
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID, template="drone_empty", batch="cleanroomLifecycle",timeoutTicks=100000)
    public static void halfUnloadedRoomFreezesAndResumesOnlyAfterAllKnownChunksReturn(GameTestHelper helper) {
        var level=helper.getLevel(); long oldTime=level.getGameTime();
        BlockPos anchor=helper.absolutePos(new BlockPos(2048,0,2048));
        BlockPos corner=new BlockPos((anchor.getX()&~15)+12,level.getMaxBuildHeight()-25,(anchor.getZ()&~15)+3);
        shell(level,corner,9,5,5);
        BlockPos a=corner.offset(1,2,2),b=corner.offset(7,2,2);
        level.setBlock(a,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);level.setBlock(b,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
        var first=(AirPurifierBlockEntity)level.getBlockEntity(a);var second=(AirPurifierBlockEntity)level.getBlockEntity(b);
        var manager=SealedRoomManager.get(level);var ra=manager.register(a,CleanroomBoundary.INSTANCE);var rb=manager.register(b,CleanroomBoundary.INSTANCE);
        try {
            CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));check(ra.volume()==61,"known full volume");
            first.setPower(first.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(first);second.setPower(second.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(second);
            for(int i=0;i<100;i++)CleanroomAsyncTestSupport.tick(level,first,second);
            double before=first.cleanlinessPercent();check(before>0&&before<100,"partial initial concentration");
            ChunkPos right=new ChunkPos(b);SealedRoomManager.chunkUnloaded(level,right);
            check(!ra.environmentVerified()&&!rb.environmentVerified(),"whole shared component unverified immediately");
            long power=first.getPower();
            for(int i=0;i<200;i++){CleanroomAsyncTestSupport.tick(level,first);manager.tick();}
            near(first.cleanlinessPercent(),before,"loaded half cannot decay or fill unknown room");check(power==first.getPower(),"unknown room does not charge");
            check(ra.status()==RoomStatus.UNLOADED&&!CleanroomEnvironment.meets(level,a,0),"paused geometry never authorizes");
            BlockPos extra=corner.offset(2,1,2);level.setBlock(extra,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
            var joined=(AirPurifierBlockEntity)level.getBlockEntity(extra);joined.setPower(joined.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(joined);
            CleanroomAsyncTestSupport.tick(level,first,joined);near(joined.cleanlinessPercent(),before,"new provider inherits paused concentration");
            check(!joined.environmentVerified()&&joined.getPower()==joined.getMaxPower(),"new provider cannot fill loaded half");
            level.removeBlock(extra,false);
            // Repeated lifecycle notifications and non-topological state updates must not move scalar.
            SealedRoomManager.chunkUnloaded(level,right);SealedRoomManager.chunkLoaded(level,new ChunkPos(a));
            near(first.cleanlinessPercent(),before,"unrelated load is not resumption");
            SealedRoomManager.chunkLoaded(level,right);CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));
            near(first.cleanlinessPercent(),before,"same verified volume restores remaining percentage exactly");
            check(!first.isEnvironmentPowered(),"fresh revision requires fresh payment");
            CleanroomAsyncTestSupport.tick(level,first,second);near(first.cleanlinessPercent(),before+10.0/61,"both real contributions resume");
            SealedRoomManager.chunkUnloaded(level,right);
            SealedRoomManager.chunkLoaded(level,right);
            level.setBlock(extra,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
            var late = (AirPurifierBlockEntity)level.getBlockEntity(extra);
            try (var rc = manager.register(extra,CleanroomBoundary.INSTANCE)) {
                CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb,rc));
                check(rc.environmentVerified() && rc.volume()==60, "joining during revalidation cannot stay unloaded");
                late.setPower(late.getMaxPower());
                double start = first.cleanlinessPercent();
                CleanroomAsyncTestSupport.tick(level,first,second,late);
                near(late.cleanlinessPercent(),start+15.0/60,"three distinct providers resume together");
                near(first.cleanlinessPercent(),late.cleanlinessPercent(),"new provider shares recovered scalar");
            } finally { level.removeBlock(extra,false); }
            CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));
            BlockPos machine=corner.offset(2,1,1);level.setBlock(machine,Blocks.FURNACE.defaultBlockState(),2);
            CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));double beforeExpansion=first.cleanlinessPercent();
            check(ra.volume()==60,"machine occupies one air cell");
            SealedRoomManager.chunkUnloaded(level,right);level.removeBlock(machine,false);
            CleanroomAsyncTestSupport.advance(level,200);near(first.cleanlinessPercent(),beforeExpansion,"unknown expansion is not applied early");
            SealedRoomManager.chunkLoaded(level,right);CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));
            near(first.cleanlinessPercent(),beforeExpansion*60.0/61,"confirmed expansion dilutes once after reload");
            near(second.cleanlinessPercent(),first.cleanlinessPercent(),"multiple roots cannot apply dilution twice");
            // Unknown interval includes a real wall break. No fake fill/authorization,
            // then confirmed exterior resumes physical leakage from frozen scalar.
            double snapshot=first.cleanlinessPercent();SealedRoomManager.chunkUnloaded(level,right);
            level.setBlock(corner.offset(0,2,2),Blocks.AIR.defaultBlockState(),2);
            CleanroomAsyncTestSupport.advance(level,100);near(first.cleanlinessPercent(),snapshot,"unknown interval remains frozen even after loaded-side mutation");
            SealedRoomManager.chunkLoaded(level,right);CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));
            check(ra.status()!=RoomStatus.SEALED,"hole cannot be hidden by unloaded half");
            CleanroomAsyncTestSupport.advance(level,4);
            near(first.cleanlinessPercent(),ra.status()==RoomStatus.UNLOADED?snapshot:Math.max(0,snapshot-10),"unknown frontier freezes; confirmed exterior leaks50pp/s");
            level.setBlock(corner.offset(0,2,2),ModBlocks.CONCRETE.get().defaultBlockState(),2);
            CleanroomAsyncTestSupport.finish(manager,List.of(ra,rb));check(ra.status()==RoomStatus.SEALED,"wall repair can retry unknown exterior frontier");
        } finally {ra.close();rb.close();level.removeBlock(a,false);level.removeBlock(b,false);SealedRoomManager.chunkLoaded(level,new ChunkPos(b));clock(level,oldTime);}
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID, template="drone_empty", batch="cleanroomLifecycle",timeoutTicks=100000)
    public static void unloadingOnlyProviderRetainsScalarWithoutKeepingAuthority(GameTestHelper helper) {
        var level=helper.getLevel();long oldTime=level.getGameTime();BlockPos corner=helper.absolutePos(new BlockPos(1,2,1));
        shell(level,corner,5,5,5);BlockPos root=corner.offset(2,2,2);level.setBlock(root,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
        var unit=(AirPurifierBlockEntity)level.getBlockEntity(root);var manager=SealedRoomManager.get(level);
        var room=manager.register(root,CleanroomBoundary.INSTANCE);
        try {
            CleanroomAsyncTestSupport.finish(manager,List.of(room));unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit);
            for(int i=0;i<52;i++)CleanroomAsyncTestSupport.tick(level,unit);
            near(unit.cleanlinessPercent(),10,"initial10%");room.close();
            unit.onChunkUnloaded();unit.setRemoved();
            CleanroomAsyncTestSupport.advance(level,400);manager.tick();
            check(!CleanroomEnvironment.isClean(level,root),"retained unloaded provider never authorizes");
            // Recreate BE from actual saved fields; the physical shared state is
            // retained by the dimension manager, not copied from display NBT.
            var tag=unit.saveWithoutMetadata();var fresh=new AirPurifierBlockEntity(root,unit.getBlockState());fresh.load(tag);
            level.getChunkAt(root).setBlockEntity(fresh);fresh.onLoad();SealedRoomManager.chunkLoaded(level,new ChunkPos(root));
            try(var checked=manager.register(root,CleanroomBoundary.INSTANCE)){
                CleanroomAsyncTestSupport.finish(manager,List.of(checked));near(fresh.cleanlinessPercent(),10,"provider reload preserves10%, not0 or100");
                check(!fresh.isEnvironmentPowered(),"reloaded provider unpaid");CleanroomAsyncTestSupport.tick(level,fresh);
                near(fresh.cleanlinessPercent(),10+5.0/26,"exactly one tick recovery after reload");
            }
        }finally{room.close();level.removeBlock(root,false);clock(level,oldTime);}
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID, template="drone_empty", batch="cleanroomOpenLifecycle",timeoutTicks=100000)
    public static void openEnvironmentTerminatesStaysIdleAndCanBeRepaired(GameTestHelper helper) {
        var level=helper.getLevel();long oldTime=level.getGameTime();BlockPos corner=helper.absolutePos(new BlockPos(1,2,1));
        shell(level,corner,5,5,5);BlockPos root=corner.offset(2,2,2),wall=corner.offset(0,2,2);
        level.setBlock(root,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);level.setBlock(wall,Blocks.AIR.defaultBlockState(),2);
        var unit=(AirPurifierBlockEntity)level.getBlockEntity(root);var manager=SealedRoomManager.get(level);
        try(var room=manager.register(root,CleanroomBoundary.INSTANCE)){
            CleanroomAsyncTestSupport.finish(manager,List.of(room));check(room.status()!=RoomStatus.SCANNING&&room.status()!=RoomStatus.SEALED,"open has a terminal result");
            long revision=room.revision();
            for(int i=0;i<100;i++){unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit);CleanroomAsyncTestSupport.tick(level,unit);manager.tick();}
            check(room.revision()==revision,"ticks do not restart failed search");near(unit.cleanlinessPercent(),0,"open cannot fill");
            check(!CleanroomEnvironment.meets(level,root,0),"failed search cannot grant0 threshold");
            level.setBlock(wall,ModBlocks.CONCRETE.get().defaultBlockState(),2);CleanroomAsyncTestSupport.finish(manager,List.of(room));
            check(room.status()==RoomStatus.SEALED,"actual wall repair restarts and seals");
        }finally{level.removeBlock(root,false);clock(level,oldTime);}
        helper.succeed();
    }

    private static void clock(ServerLevel level,long time){((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);}
    @GameTest(templateNamespace=HbmNtm.MOD_ID, template="drone_empty", batch="cleanroomActualUnload",timeoutTicks=2600)
    public static void naturalPartialChunkUnloadReloadKeepsSharedPercentageAndCannotFill(GameTestHelper helper) {
        var level=helper.getLevel();BlockPos anchor=helper.absolutePos(new BlockPos(524288,0,524288));
        // A reused GameTest world may already have tickets from another run.
        // Only touch a region whose unload tickets this fixture owns.
        for (int attempt = 0; hasExistingTicket(level, anchor); attempt++) {
            check(attempt < 64, "no free region for natural chunk lifecycle fixture");
            anchor = anchor.south(256);
        }
        BlockPos corner=new BlockPos(anchor.getX()&~15,level.getMaxBuildHeight()-28,(anchor.getZ()&~15)+4);
        var forced=new java.util.ArrayList<ChunkPos>();
        for(int x=(corner.getX()>>4)-1;x<=(corner.getX()+271)>>4;x++)for(int z=(corner.getZ()>>4)-1;z<=(corner.getZ()>>4)+1;z++){
            var cp=new ChunkPos(x,z);if(!level.getForcedChunks().contains(cp.toLong())){level.setChunkForced(x,z,true);forced.add(cp);}level.getChunk(x,z);
        }
        shell(level,corner,256,5,5);BlockPos left=corner.offset(1,2,2),right=corner.offset(254,2,2);
        level.setBlock(left,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);level.setBlock(right,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
        var first=(AirPurifierBlockEntity)level.getBlockEntity(left);var oldSecond=(AirPurifierBlockEntity)level.getBlockEntity(right);
        var manager=SealedRoomManager.get(level);var room=manager.register(left,CleanroomBoundary.INSTANCE);
        ChunkPos target=new ChunkPos(right);int[] phase={0},ticks={0};double[] saved={0};
        boolean[] flushed={false};
        var watcher=new UnloadWatcher(level,target);net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(watcher);
        Runnable cleanup=()->{net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(watcher);room.close();if(level.hasChunkAt(left))level.removeBlock(left,false);if(level.hasChunkAt(right))level.removeBlock(right,false);for(var cp:forced)level.setChunkForced(cp.x,cp.z,false);};
        helper.onEachTick(()->{
            ticks[0]++;
            try{
                if(phase[0]==0){
                    first.setPower(first.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(first);oldSecond.setPower(oldSecond.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(oldSecond);
                    // Lifecycle fixture seeds a partial shared concentration;
                    // purification speed has its own exact-rate regressions.
                    if(room.status()==RoomStatus.SEALED&&oldSecond.environmentVerified()&&first.cleanlinessPercent()<12)room.purify(.123);
                    if(first.cleanlinessPercent()>=12&&room.status()==RoomStatus.SEALED
                            &&forced.stream().allMatch(cp->level.areEntitiesLoaded(cp.toLong()))){
                        saved[0]=first.cleanlinessPercent();first.setPower(0);oldSecond.setPower(0);
                        for(var cp:forced)if(cp.x>(left.getX()>>4))level.setChunkForced(cp.x,cp.z,false);
                        phase[0]=1;
                    }
                }else if(phase[0]==1){
                    first.setPower(0);
                    // GameTest runs without ordinary50ms idle time. Explicitly
                    // grant the existing chunk cache time to drain real save/
                    // unload callbacks, rather than invoking room hooks by hand.
                    level.getChunkSource().tick(()->true,false);
                    if(!flushed[0]){level.getChunkSource().save(true);flushed[0]=true;}
                    if(ticks[0]%500==0)HbmNtm.LOGGER.info("CLEANROOM_UNLOAD_WAIT target={} forced={} hasChunk={} chunkNow={} removed={} event={} status={} debug={}",target,
                            level.getForcedChunks().contains(target.toLong()),level.getChunkSource().hasChunk(target.x,target.z),
                            level.getChunkSource().getChunkNow(target.x,target.z)!=null,oldSecond.isRemoved(),watcher.unloaded,room.status(),level.getChunkSource().getChunkDebugData(target));
                    if(level.getChunkSource().getChunkNow(target.x,target.z)==null&&watcher.unloaded){
                        check(room.status()==RoomStatus.UNLOADED&&!first.isEnvironmentPowered(),"loaded half paused and unauthorized");
                        near(first.cleanlinessPercent(),saved[0],"real unload does not vent");phase[0]=2;ticks[0]=0;
                    }
                }else if(phase[0]==2){
                    near(first.cleanlinessPercent(),saved[0],"200 natural ticks suspended cannot leak or fill");
                    check(!CleanroomEnvironment.meets(level,left,0),"half room denies threshold0");
                    if(ticks[0]>=200){for(var cp:forced){level.setChunkForced(cp.x,cp.z,true);level.getChunk(cp.x,cp.z);}phase[0]=3;}
                }else if(phase[0]==3&&room.status()==RoomStatus.SEALED&&level.areEntitiesLoaded(target.toLong())){
                    var restored=(AirPurifierBlockEntity)level.getBlockEntity(right);
                    check(restored!=null&&restored!=oldSecond&&oldSecond.isRemoved(),"actual saved provider re-created after unload/load");
                    near(first.cleanlinessPercent(),saved[0],"full geometry after reload preserves exact percentage");
                    near(restored.cleanlinessPercent(),saved[0],"re-created provider shares restored scalar");
                    check(!CleanroomEnvironment.isClean(level,left),"partial percentage cannot magically restore100%");
                    HbmNtm.LOGGER.info("CLEANROOM_ACTUAL_UNLOAD restoredPercent={} volume={} oldProviderRemoved={}",saved[0],room.volume(),oldSecond.isRemoved());
                    cleanup.run();phase[0]=4;helper.succeed();
                }
            }catch(Throwable failure){cleanup.run();helper.fail(failure.toString());}
        });
        helper.runAfterDelay(2500,()->{if(phase[0]!=4){cleanup.run();helper.fail("natural partial unload timed out in phase "+phase[0]+" unloadEvent="+watcher.unloaded+" removed="+oldSecond.isRemoved()+" noSave="+level.noSave());}});
    }
    private static boolean hasExistingTicket(ServerLevel level, BlockPos anchor) {
        int x = anchor.getX() >> 4, z = anchor.getZ() >> 4;
        for (long key : level.getForcedChunks()) {
            int dx = ChunkPos.getX(key) - x;
            if (dx >= -4 && dx <= 20 && Math.abs(ChunkPos.getZ(key) - z) <= 4) return true;
        }
        return false;
    }
    public static final class UnloadWatcher {
        final ServerLevel level;final ChunkPos target;boolean unloaded;
        UnloadWatcher(ServerLevel level,ChunkPos target){this.level=level;this.target=target;}
        @net.minecraftforge.eventbus.api.SubscribeEvent public void unload(net.minecraftforge.event.level.ChunkEvent.Unload event){
            if(event.getLevel()==level&&event.getChunk().getPos().equals(target))unloaded=true;
        }
    }
    private static void shell(ServerLevel level,BlockPos c,int sx,int sy,int sz){
        for(int x=0;x<sx;x++)for(int y=0;y<sy;y++)for(int z=0;z<sz;z++){
            boolean wall=x==0||y==0||z==0||x==sx-1||y==sy-1||z==sz-1;
            level.setBlock(c.offset(x,y,z),wall?ModBlocks.CONCRETE.get().defaultBlockState():Blocks.AIR.defaultBlockState(),2);
        }
    }
}
