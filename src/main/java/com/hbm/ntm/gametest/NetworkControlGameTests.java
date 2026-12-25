package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.*;
import com.hbm.ntm.block.*;
import com.hbm.ntm.blockentity.*;
import com.hbm.ntm.energy.*;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.menu.*;
import com.hbm.ntm.multiblock.*;
import com.hbm.ntm.registry.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Real structures, separate native networks, capabilities, and the existing graphical radio pipeline. */
@PrefixGameTestTemplate(false)
public final class NetworkControlGameTests {
    private static void check(boolean condition, String message) { if (!condition) throw new GameTestAssertException(message); }
    private static void equal(long expected, long actual, String message) {
        check(expected == actual, message + ": expected " + expected + ", got " + actual);
    }
    private static BlockPos place(GameTestHelper helper, Block block, Direction facing, int index) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(800 + index * 20, 140, 24800));
        for (int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) level.getChunkAt(pos.offset(x*16,0,z*16));
        for(var at:BlockPos.betweenClosed(pos.offset(-5,-2,-5),pos.offset(5,3,5))) level.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());
        var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
        level.setBlockAndUpdate(pos,state);
        block.setPlacedBy(level,pos,state,null,new ItemStack(block));
        check(MultiblockHelper.isOperationalCoreLayoutComplete(level,pos),"complete placed " + block + " " + facing);
        return pos;
    }
    private static void separatorTick(NetworkSeparatorBlockEntity host) {
        NetworkSeparatorBlockEntity.serverTick(host.getLevel(), host.getBlockPos(), host.getBlockState(), host);
    }
    private static void pumpTick(FlowControlPumpBlockEntity host) {
        FlowControlPumpBlockEntity.serverTick(host.getLevel(), host.getBlockPos(), host.getBlockState(), host);
    }
    private static void configure(NetworkSeparatorBlockEntity host, long limit) {
        CompoundTag tag=new CompoundTag();tag.putLong("limit",limit);host.receiveControl(tag);
    }
    private static void cable(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos,ModBlocks.RED_CABLE.get().defaultBlockState());
        ((HbmEnergyNodeHost)level.getBlockEntity(pos)).refreshEnergyNode();
    }
    private static void pipe(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos,ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        var pipe=(FluidPipeBlockEntity)level.getBlockEntity(pos);
        pipe.setFluidType(HbmFluids.WATER);pipe.refreshFluidNode();
    }
    private static final class FluidStore implements HbmStandardFluidTransceiver {
        final HbmFluidTank tank=new HbmFluidTank(HbmFluids.WATER,10000);
        @Override public List<HbmFluidTank> getAllTanks(){return List.of(tank);}
        @Override public List<HbmFluidTank> getReceivingTanks(){return getAllTanks();}
        @Override public List<HbmFluidTank> getSendingTanks(){return getAllTanks();}
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="networkControl",timeoutTicks=300)
    public static void networkControlFourFacingsKeepLocalDummyCollisionAndSingleDrop(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.NETWORK_SEPARATOR.get(),ModBlocks.FLOW_CONTROL_PUMP.get())) {
            for(var facing:Direction.Plane.HORIZONTAL) {
                var pos=place(helper,block,facing,index++);
                var layout=((MultiblockCoreBlock)block).getMultiblockLayout(level.getBlockState(pos),level,pos);
                equal(block==ModBlocks.NETWORK_SEPARATOR.get()?6:3,layout.offsets().size(),"source footprint");
                for(var offset:layout.offsets()) {
                    var at=pos.offset(offset);var state=level.getBlockState(at);
                    check(state.getCollisionShape(level,at).bounds().equals(new net.minecraft.world.phys.AABB(0,0,0,1,1,1)),"local collision "+offset);
                    check(MultiblockHelper.resolveOperationalCoreBlockEntity(level,at)==level.getBlockEntity(pos),"dummy core lookup");
                }
                var drops=Block.getDrops(level.getBlockState(pos),level,pos,level.getBlockEntity(pos));
                equal(1,drops.stream().filter(s->s.is(block.asItem())).mapToInt(ItemStack::getCount).sum(),"one core datapack drop");
                var dummy=pos.relative(LegacyMultiblockOffsets.legacyDownSide(facing));
                level.destroyBlock(dummy,false);
                check(level.isEmptyBlock(pos),"breaking dummy removes core");
                for(var offset:layout.offsets())check(level.isEmptyBlock(pos.offset(offset)),"whole layout removed");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="networkControl",timeoutTicks=300)
    public static void separatorNativePortsLimitSurveyShrinkRedstoneAndRetirement(GameTestHelper helper) {
        var level=helper.getLevel();int index=20;
        for(var facing:Direction.Plane.HORIZONTAL) {
            var pos=place(helper,ModBlocks.NETWORK_SEPARATOR.get(),facing,index++);
            var host=(NetworkSeparatorBlockEntity)level.getBlockEntity(pos);var dir=host.outputDirection();
            cable(level,pos.relative(dir,2));cable(level,pos.relative(dir.getOpposite(),2));
            separatorTick(host);HbmEnergyNodespace.tick(level);separatorTick(host);
            var in=host.inputNetwork();var out=host.outputNetwork();
            check(in!=null&&out!=null&&in!=out,"separate native networks");
            var source=new HbmEnergyStorage(100000);source.setPower(100000);
            var sink=new HbmEnergyStorage(50000,37);
            in.addProvider(source);out.addReceiver(sink);
            configure(host,123);separatorTick(host);
            equal(37,host.getActualLimit(),"survey caps at demand speed");
            equal(37,in.update(),"inlet accepts demand");equal(37,out.update(),"outlet exact transfer");
            equal(37,sink.getPower(),"sink receives");equal(99963,source.getPower(),"source debit");
            separatorTick(host);equal(37,host.getDeltaTick(),"per tick measurement");
            configure(host,1000);host.setPower(200);configure(host,10);separatorTick(host);
            equal(200,host.getActualLimit(),"shrink preserves inventory");equal(0,host.getReceiverSpeed(),"shrink blocks input");
            equal(37,out.update(),"excess can drain");equal(163,host.getPower(),"excess conserved");
            for(var target:List.of(pos,pos.relative(dir),pos.relative(dir.getOpposite()))) {
                level.setBlockAndUpdate(target.below(),Blocks.REDSTONE_BLOCK.defaultBlockState());separatorTick(host);
                equal(0,host.getReceiverSpeed(),"redstone blocks receive at "+target);equal(0,host.getProviderSpeed(),"redstone blocks send");
                level.removeBlock(target.below(),false);separatorTick(host);
            }
            var inView=level.getBlockEntity(pos.relative(dir.getOpposite())).getCapability(ForgeCapabilities.ENERGY,dir.getOpposite()).orElseThrow(AssertionError::new);
            var outView=level.getBlockEntity(pos.relative(dir)).getCapability(ForgeCapabilities.ENERGY,dir).orElseThrow(AssertionError::new);
            check(!inView.canExtract()&&!outView.canReceive(),"directional Forge views");
            host.onChunkUnloaded();equal(0,inView.receiveEnergy(50,false),"retired input");equal(0,outView.extractEnergy(50,false),"retired output");
            check(!in.getReceiverSnapshot().contains(host)&&out.getProviderCount()==0,"subscriptions retired");
            host.onLoad();separatorTick(host);HbmEnergyNodespace.tick(level);separatorTick(host);
            check(host.inputNetwork()!=null&&host.outputNetwork()!=null,"reloaded separate ports");
            equal(0,inView.receiveEnergy(50,false),"retired view cannot revive after reload");
            equal(0,outView.extractEnergy(50,false),"retired output cannot revive after reload");
            level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="networkControl",timeoutTicks=300)
    public static void separatorsChainWithoutMergingAndMenusRetainLongLimits(GameTestHelper helper) {
        var level=helper.getLevel();
        var pos=place(helper,ModBlocks.NETWORK_SEPARATOR.get(),Direction.SOUTH,60);
        var first=(NetworkSeparatorBlockEntity)level.getBlockEntity(pos);var dir=first.outputDirection();
        var secondPos=pos.relative(dir,4);
        var state=ModBlocks.NETWORK_SEPARATOR.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,Direction.SOUTH);
        level.setBlockAndUpdate(secondPos,state);state.getBlock().setPlacedBy(level,secondPos,state,null,new ItemStack(state.getBlock()));
        var second=(NetworkSeparatorBlockEntity)level.getBlockEntity(secondPos);
        cable(level,pos.relative(dir.getOpposite(),2));cable(level,pos.relative(dir,2));cable(level,secondPos.relative(dir,2));
        separatorTick(first);separatorTick(second);HbmEnergyNodespace.tick(level);separatorTick(first);separatorTick(second);
        check(first.outputNetwork()==second.inputNetwork(),"chain shares only intermediate network");
        check(first.inputNetwork()!=second.outputNetwork(),"chain remains isolated end to end");
        var source=new HbmEnergyStorage(100000);source.setPower(100000);var sink=new HbmEnergyStorage(100000,17);
        first.inputNetwork().addProvider(source);second.outputNetwork().addReceiver(sink);
        configure(first,100);configure(second,100);separatorTick(second);separatorTick(first);
        equal(17,second.getActualLimit(),"last demand");equal(17,first.getActualLimit(),"upstream survey of next separator");
        equal(17,first.inputNetwork().update(),"first stage");
        equal(17,first.outputNetwork().update(),"middle stage");
        equal(17,second.outputNetwork().update(),"final stage");
        equal(17,sink.getPower(),"one conserved delivery");
        var player=FakePlayerFactory.getMinecraft(level);player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var menu=new NetworkSeparatorMenu(0,player.getInventory(),first);player.containerMenu=menu;
        equal(100,menu.getThroughputLimit(),"menu initial limit is the actual setting before data slots arrive");
        equal(first.getPriority().ordinal(),menu.getPriorityOrdinal(),"menu initial priority");
        check(first.hasPermission(player),"matching menu permits control");
        var tag=new CompoundTag();tag.putLong("limit",NetworkSeparatorBlockEntity.MAX_LIMIT+1);tag.putInt("priority",4);first.receiveControl(tag);
        equal(NetworkSeparatorBlockEntity.MAX_LIMIT,first.getConfiguredLimit(),"GUI limit clamped without int truncation");
        var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        first.serializeLegacyBufPacket(data);
        var client=new NetworkSeparatorBlockEntity(pos,state);client.deserializeLegacyBufPacket(data);data.release();
        equal(NetworkSeparatorBlockEntity.MAX_LIMIT,client.getConfiguredLimit(),"binary long settings");
        check(client.getPriority()==HbmEnergyReceiver.ConnectionPriority.HIGHEST,"binary priority");
        cable(level,pos.relative(dir.getOpposite(),2));HbmEnergyNodespace.tick(level);separatorTick(first);
        check(first.inputNetwork().getReceiverSnapshot().contains(first),"replacement cable reattaches receiver");
        level.removeBlock(pos,false);level.removeBlock(secondPos,false);helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="networkControl",timeoutTicks=300)
    public static void flowControlPumpNativePortsShrinkZeroPressureAndRedstoneBothWays(GameTestHelper helper) {
        var level=helper.getLevel();int index=30;
        for(var facing:Direction.Plane.HORIZONTAL) {
            var pos=place(helper,ModBlocks.FLOW_CONTROL_PUMP.get(),facing,index++);
            var host=(FlowControlPumpBlockEntity)level.getBlockEntity(pos);var dir=host.outputDirection();
            host.setIdentifiedType(HbmFluids.WATER);
            pipe(level,pos.relative(dir,2));pipe(level,pos.relative(dir.getOpposite(),2));
            pumpTick(host);HbmFluidNodespace.rebuildChanged(level);pumpTick(host);
            var in=host.inputNetwork();var out=host.outputNetwork();
            check(in!=null&&out!=null&&in!=out,"typed input and output do not merge");
            var source=new FluidStore();source.tank.setFill(10000);var sink=new FluidStore();
            in.addProvider(source);out.addReceiver(sink);
            equal(100,in.update(),"buffer-size input");equal(100,out.update(),"buffer-size output");
            equal(9900,source.tank.getFill(),"native source debit");equal(100,sink.tank.getFill(),"native sink credit");
            equal(100,in.update(),"refill");host.setBufferSize(10);
            equal(100,host.getTank().getFill(),"shrink keeps all fluid");equal(0,in.update(),"shrink refuses replenishment");
            equal(100,out.update(),"drains excess");equal(10,host.getTank().getMaxFill(),"capacity returns to configured");
            host.setBufferSize(100);equal(100,in.update(),"refill before zero");host.setBufferSize(0);
            equal(100,out.update(),"zero buffer drains existing");equal(0,in.update(),"zero rejects new");
            host.setBufferSize(100);
            for(var target:List.of(pos,pos.relative(dir),pos.relative(dir.getOpposite()))) {
                level.setBlockAndUpdate(target.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());pumpTick(host);
                equal(0,in.update(),"redstone stops filling");equal(0,out.update(),"redstone stops sending");
                equal(10,host.transferFluid(HbmFluids.WATER,0,10),"direct entry also blocked");
                level.removeBlock(target.above(),false);pumpTick(host);
            }
            equal(100,in.update(),"unpowered inlet recovers");equal(100,out.update(),"unpowered outlet recovers");
            equal(9,host.transferFluid(HbmFluids.GAS,0,9),"wrong type");equal(9,host.transferFluid(HbmFluids.WATER,1,9),"wrong pressure");
            host.setPressure(5);equal(0,host.transferFluid(HbmFluids.WATER,5,17),"matching pressure accepted");
            var tag=host.saveWithFullMetadata();var copy=new FlowControlPumpBlockEntity(pos,host.getBlockState());copy.load(tag);
            equal(17,copy.getTank().getFill(),"saved fluid");equal(5,copy.getPressure(),"saved pressure");equal(100,copy.getBufferSize(),"saved buffer");
            host.onChunkUnloaded();check(in.getReceiverCount()==0&&out.getProviderCount()==0,"fluid leases retire");
            level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="networkControl",timeoutTicks=300)
    public static void separatorGraphLibraryReadsAndControlsRealMultiblock(GameTestHelper helper) {
        var level=helper.getLevel();var pos=place(helper,ModBlocks.NETWORK_SEPARATOR.get(),Direction.SOUTH,45);
        var host=(NetworkSeparatorBlockEntity)level.getBlockEntity(pos);
        var readerPos=pos.north();var controlPos=pos.south();
        level.setBlockAndUpdate(readerPos,ModBlocks.RADIO_TORCH_READER.get().defaultBlockState().setValue(RadioTorchBlock.FACING,Direction.NORTH));
        level.setBlockAndUpdate(controlPos,ModBlocks.RADIO_TORCH_CONTROLLER.get().defaultBlockState().setValue(RadioTorchBlock.FACING,Direction.SOUTH));
        var reader=(RadioTorchReaderBlockEntity)level.getBlockEntity(readerPos);
        var controller=(RadioTorchControllerBlockEntity)level.getBlockEntity(controlPos);
        // Remote fixtures have no player ticking ticket; run the real load hooks explicitly.
        reader.onLoad(); controller.onLoad();
        reader.readerState().setSlot(0,"sep_read","deltatick");controller.controllerState().setChannel("sep_cmd");
        check(RORRemoteBridge.runCommand(host,"setlimit!10000000000")==null,"valid max command");
        equal(10000000000L,host.getConfiguredLimit(),"long command");
        boolean rejected=false;try{RORRemoteBridge.runCommand(host,"setlimit!10000000001");}catch(RuntimeException ex){rejected=true;}
        check(rejected,"out of range command rejected");
        host.setPower(41);host.usePower(41);separatorTick(host);
        RadioTorchReaderBlockEntity.serverTick(level,readerPos,reader.getBlockState(),reader);
        RTTYSystem.updateBroadcastQueue(level.getServer());
        equal(41,Long.parseLong(RTTYSystem.listen(level,"sep_read").signalString()),"actual reader throughput");
        var autoPos=pos.north(3);level.setBlockAndUpdate(autoPos,ModBlocks.RADIO_AUTOCAL.get().defaultBlockState());
        var auto=(RadioAutocalBlockEntity)level.getBlockEntity(autoPos);
        var graph=new AutocalGraph(List.of(AutocalGraph.Kind.READ.create(0,0).parameters(0,"sep_read","").edge(false,1),
                AutocalGraph.Kind.TEST.create(90,0).parameters(0,"30","").edge(false,2).edge(true,3),
                AutocalGraph.Kind.OUTPUT.create(180,0).parameters(0,"sep_cmd","setlimit!123"),
                AutocalGraph.Kind.OUTPUT.create(180,50).parameters(0,"sep_cmd","setlimit!0")));
        var program=new CompoundTag();program.put(AutocalGraph.KEY,graph.save());
        check(auto.autocalState().applyControl(program),"graph accepted");auto.autocalState().setOn(true);
        RadioAutocalBlockEntity.serverTick(level,autoPos,auto.getBlockState(),auto);
        RTTYSystem.updateBroadcastQueue(level.getServer());
        RadioTorchControllerBlockEntity.serverTick(level,controlPos,controller.getBlockState(),controller);
        equal(123,host.getConfiguredLimit(),"graph command reached real host");
        RORRemoteBridge.runCommand(host,"setpriority!0");check(host.getPriority()==HbmEnergyReceiver.ConnectionPriority.LOW,"low mapping");
        RORRemoteBridge.runCommand(host,"setpriority!2");check(host.getPriority()==HbmEnergyReceiver.ConnectionPriority.HIGH,"high mapping");
        var disk=host.saveWithFullMetadata();var restored=new NetworkSeparatorBlockEntity(pos,host.getBlockState());restored.load(disk);
        equal(123,restored.getConfiguredLimit(),"disk limit");check(restored.getPriority()==host.getPriority(),"disk priority");
        {
            reader.onLoad(); controller.onLoad();
            var tag=new CompoundTag();tag.put(RadioChannelDirectory.KEY,RadioChannelDirectory.snapshot(level));
            var ports=RadioChannelDirectory.read(tag);
            check(ports.stream().anyMatch(p->p.channel().equals("sep_read")&&!p.output()),"reading in library");
            check(ports.stream().anyMatch(p->p.channel().equals("sep_cmd")&&p.field().startsWith("setlimit!")),"limit in library");
            check(ports.stream().anyMatch(p->p.channel().equals("sep_cmd")&&p.field().startsWith("setpriority!")),"priority in library");
            level.removeBlock(pos,false);level.removeBlock(autoPos,false);helper.succeed();
        }
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="networkControl",timeoutTicks=300)
    public static void flowControlPumpGraphReceiverStopsBothDirectionsAndForgeFaces(GameTestHelper helper) {
        var level=helper.getLevel();var pos=place(helper,ModBlocks.FLOW_CONTROL_PUMP.get(),Direction.SOUTH,50);
        var host=(FlowControlPumpBlockEntity)level.getBlockEntity(pos);host.setIdentifiedType(HbmFluids.WATER);pumpTick(host);
        var dir=host.outputDirection();
        var inlet=level.getBlockEntity(pos.relative(dir.getOpposite())).getCapability(ForgeCapabilities.FLUID_HANDLER,dir.getOpposite()).orElseThrow(AssertionError::new);
        var outlet=level.getBlockEntity(pos.relative(dir)).getCapability(ForgeCapabilities.FLUID_HANDLER,dir).orElseThrow(AssertionError::new);
        equal(100,inlet.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,100),FluidAction.EXECUTE),"input dummy fills");
        equal(0,inlet.drain(10,FluidAction.EXECUTE).getAmount(),"inlet cannot drain");equal(0,outlet.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,10),FluidAction.EXECUTE),"outlet cannot fill");
        var receiverPos=pos.north();level.setBlockAndUpdate(receiverPos.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(receiverPos,ModBlocks.RADIO_TORCH_RECEIVER.get().defaultBlockState().setValue(RadioTorchBlock.FACING,Direction.UP));
        var receiver=(RadioTorchReceiverBlockEntity)level.getBlockEntity(receiverPos);receiver.radioState().setChannel("pump_control");receiver.radioState().setPolling(true);
        var autoPos=pos.north(3);level.setBlockAndUpdate(autoPos,ModBlocks.RADIO_AUTOCAL.get().defaultBlockState());
        var auto=(RadioAutocalBlockEntity)level.getBlockEntity(autoPos);
        for(int signal:new int[]{15,0,15,0}) {
            var graph=new AutocalGraph(List.of(AutocalGraph.Kind.OUTPUT.create(0,0).parameters(0,"pump_control",Integer.toString(signal))));
            var tag=new CompoundTag();tag.put(AutocalGraph.KEY,graph.save());check(auto.autocalState().applyControl(tag),"pump program");
            auto.autocalState().setOn(true);RadioAutocalBlockEntity.serverTick(level,autoPos,auto.getBlockState(),auto);
            RTTYSystem.updateBroadcastQueue(level.getServer());
            RadioTorchReceiverBlockEntity.serverTick(level,receiverPos,receiver.getBlockState(),receiver);pumpTick(host);
            check(host.isRedstoneBlocked()==(signal>0),"receiver controls new pump");
            var freshIn=level.getBlockEntity(pos.relative(dir.getOpposite())).getCapability(ForgeCapabilities.FLUID_HANDLER,dir.getOpposite()).orElse(null);
            var freshOut=level.getBlockEntity(pos.relative(dir)).getCapability(ForgeCapabilities.FLUID_HANDLER,dir).orElse(null);
            if(signal>0) {
                check(freshIn==null&&freshOut==null,"powered capability closed");
                equal(0,inlet.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,5),FluidAction.EXECUTE),"old inlet view closed");
                equal(0,outlet.drain(5,FluidAction.EXECUTE).getAmount(),"old output view closed");
            } else {
                check(freshIn!=null&&freshOut!=null,"unpowered capabilities return");
                equal(13,freshOut.drain(13,FluidAction.EXECUTE).getAmount(),"resumed output exact");
            }
        }
        equal(74,host.getTank().getFill(),"both output debits conserve fluid");
        var player=FakePlayerFactory.getMinecraft(level);player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        player.containerMenu=new FluidPumpMenu(0,player.getInventory(),host);
        equal(100,((FluidPumpMenu)player.containerMenu).getBufferSize(),"pump initial menu capacity");
        check(((FluidPumpMenu)player.containerMenu).getPriority()==host.getPriority(),"pump initial menu priority");
        check(host.hasPermission(player),"real menu control allowed");
        var tag=new CompoundTag();tag.putInt("capacity",20000);tag.putByte("pressure",(byte)9);host.receiveControl(tag);
        equal(10000,host.getBufferSize(),"buffer clamp");equal(5,host.getPressure(),"pressure clamp");
        host.onChunkUnloaded();equal(0,outlet.drain(5,FluidAction.EXECUTE).getAmount(),"unloaded stale view");
        level.removeBlock(pos,false);level.removeBlock(autoPos,false);level.removeBlock(receiverPos,false);helper.succeed();
    }
}
