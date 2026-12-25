package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.dyson.DysonMachineBlock;
import com.hbm.ntm.dyson.DysonMachineBlockEntity;
import com.hbm.ntm.dyson.DysonWorldData;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.satellite.ISatelliteChip;
import com.hbm.ntm.satellite.Satellite;
import com.hbm.ntm.satellite.SatelliteSavedData;
import com.hbm.saveddata.satellites.SatelliteDysonRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

@PrefixGameTestTemplate(false)
public final class DysonGameTests {
    private static void check(boolean condition,String message) {if(!condition) throw new AssertionError(message);}
    private static DysonMachineBlockEntity place(GameTestHelper helper,BlockPos relative,DysonMachineBlock block,Direction facing) {
        var pos=helper.absolutePos(relative);helper.getLevel().setBlockAndUpdate(pos,block.defaultBlockState().setValue(DysonMachineBlock.FACING,facing));
        return (DysonMachineBlockEntity)helper.getLevel().getBlockEntity(pos);
    }
    private static ItemStack chip(int frequency) {ItemStack chip=new ItemStack(ModItems.SAT_CHIP.get());ISatelliteChip.setFreqS(chip,frequency);return chip;}

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="dyson")
    public static void dysonSwarmPersistenceConsumersAndDecay(GameTestHelper helper) {
        var data=new DysonWorldData();data.launch(101,1024);data.launch(102,1024);
        check(data.count(101)==1024&&data.size()==2048,"frequency isolation and total");
        check(data.consumers(101)==0&&data.consumers(101)==0,"initial consumer window");
        data.attenuate(()->1D);check(data.consumers(101)==2,"two receivers divide the next tick");
        data.attenuate(()->0D);check(data.count(101)==1023&&data.count(102)==1023,"each nonempty swarm decays once");
        var loaded=DysonWorldData.load(data.save(new CompoundTag()));
        check(loaded.count(101)==1023&&loaded.size()==2046&&loaded.consumers(101)==0,"members persist, consumer windows are transient");
        check(DysonWorldData.energyOutput(1024)==7_522_635_302_327L,"source Gompertz integer order");
        check(DysonWorldData.energyOutput(4096)>DysonWorldData.energyOutput(1024),"larger swarm generates more");
        check(DysonWorldData.get(helper.getLevel())==DysonWorldData.get(helper.getLevel().getServer().overworld()),"one overworld owner");
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="energy_workspace",batch="dyson",timeoutTicks=300)
    public static void dysonLauncherInventoryEnergyAndSave(GameTestHelper helper) {
        var machine=place(helper,new BlockPos(3,3,3),ModBlocks.DYSON_LAUNCHER.get(),Direction.NORTH);
        int frequency=97832;var data=DysonWorldData.get(helper.getLevel());int initial=data.count(frequency);
        machine.inventory().setStackInSlot(1,chip(frequency));machine.inventory().setStackInSlot(0,new ItemStack(ModItems.SWARM_MEMBER.get(),4));
        for(int i=0;i<133;i++) {machine.setPower(DysonMachineBlockEntity.LAUNCH_POWER);machine.tick();}
        check(data.count(frequency)==initial+4,"133 powered ticks launch four actual members");
        check(machine.spinningDown&&machine.inventory().getStackInSlot(0).isEmpty(),"launch consumes inventory and begins spindown");
        var saved=machine.saveWithoutMetadata();var copy=new DysonMachineBlockEntity(machine.getBlockPos(),machine.getBlockState());copy.load(saved);
        check(copy.spinningDown&&ISatelliteChip.getFreqS(copy.inventory().getStackInSlot(1))==frequency,"chip and spindown survive disk");
        for(int i=0;i<69;i++) machine.tick();check(!machine.spinningDown,"69 ticks finish source spindown");
        var handler=machine.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(AssertionError::new);
        check(handler.getSlots()==1,"automation cannot touch the chip");
        machine.setRemoved();check(!machine.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).isPresent(),"removed capability expires");
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="energy_workspace",batch="dyson")
    public static void dysonConvertersFourFacingsHeatAndEnergy(GameTestHelper helper) {
        int index=0;
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            var he=place(helper,new BlockPos(3+index*4,3,3),ModBlocks.DYSON_CONVERTER_HE.get(),facing);
            var tu=place(helper,new BlockPos(3+index*4,3,10),ModBlocks.DYSON_CONVERTER_TU.get(),facing);
            check(!he.provideEnergy(he.getBlockPos().above(),1234),"wrong HE intake rejected");
            check(he.provideEnergy(he.getBlockPos().relative(facing,4).above(),1234)&&he.getPower()==1234&&he.getMaxPower()==1234,"source HE intake and transient capacity");
            var heCopy=new DysonMachineBlockEntity(he.getBlockPos(),he.getBlockState());heCopy.load(he.saveWithoutMetadata());check(heCopy.getPower()==0,"HE is not a persistent battery");
            check(tu.provideEnergy(tu.getBlockPos().relative(facing,6).above(),Long.MAX_VALUE),"TU intake accepts long energy");
            check(tu.getHeatStored()==Integer.MAX_VALUE,"TU saturates");
            tu.provideEnergy(tu.getBlockPos().relative(facing,6).above(),Long.MAX_VALUE);
            check(tu.getHeatStored()==Integer.MAX_VALUE,"repeat long beam cannot overflow stored heat");tu.useUpHeat(1000);check(tu.getHeatStored()==Integer.MAX_VALUE-1000,"existing heat API extracts");
            var tuCopy=new DysonMachineBlockEntity(tu.getBlockPos(),tu.getBlockState());tuCopy.load(tu.saveWithoutMetadata());check(tuCopy.getHeatStored()==tu.getHeatStored(),"TU heat persists");
            var block=(DysonMachineBlock)tu.getBlockState().getBlock();var layout=block.getMultiblockLayout(tu.getBlockState(),helper.getLevel(),tu.getBlockPos());
            check(layout.proxyMode(new BlockPos(0,1,0)).heat(),"source upper TU proxy exposes heat");
            index++;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="energy_workspace",batch="dyson")
    public static void dysonReceiverRelayNightBeamAndOcclusion(GameTestHelper helper) {
        var world=helper.getLevel();var receiver=place(helper,new BlockPos(8,160,8),ModBlocks.DYSON_RECEIVER.get(),Direction.NORTH);
        ModBlocks.DYSON_RECEIVER.get().completeDirectMultiblockPlacement(world,receiver.getBlockPos(),receiver.getBlockState(),null,ItemStack.EMPTY);
        int frequency=97833;SatelliteSavedData.get(world).sats.remove(frequency);SatelliteSavedData.get(world).markDirty();receiver.inventory().setStackInSlot(1,chip(frequency));
        var data=DysonWorldData.get(world);data.launch(frequency,1024);data.consumers(frequency);data.attenuate(()->1D);
        var converter=place(helper,new BlockPos(8,160,27),ModBlocks.DYSON_CONVERTER_HE.get(),Direction.NORTH);
        var block=ModBlocks.DYSON_CONVERTER_HE.get();
        block.completeDirectMultiblockPlacement(world,converter.getBlockPos(),converter.getBlockState(),null,ItemStack.EMPTY);
        // Receiver outputs south. Converter's north-facing input is 4 blocks north.
        long previousTime=world.getDayTime();world.setDayTime(18000);world.updateSkyBrightness();
        receiver.tick();check(!receiver.receiving,"night without relay stops reception");
        check(Satellite.orbit(world,ModItems.SAT_DYSON_RELAY.get(),frequency,0,100,0),"existing orbit accepts relay item");
        check(SatelliteSavedData.get(world).getSatFromFreq(frequency) instanceof SatelliteDysonRelay,"actual relay saved at frequency");
        receiver.tick();
        int highest=Integer.MIN_VALUE;for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) {var c=receiver.getBlockPos().offset(x,0,z);highest=Math.max(highest,world.getChunkAt(c).getSkyLightSources().getLowestSourceY(c.getX()&15,c.getZ()&15));}
        check(receiver.receiving,"relay permits night reception: id="+receiver.swarmId+" members="+receiver.swarmCount+" consumers="+receiver.swarmConsumers+" skyHeight="+highest+" core="+receiver.getBlockPos());
        check(converter.getPower()>0&&receiver.beamLength==15,"beam resolves input dummy to converter core");
        BlockPos roof=receiver.getBlockPos().above(12);world.setBlockAndUpdate(roof,Blocks.STONE.defaultBlockState());
        receiver.tick();check(!receiver.receiving,"relay cannot bypass opaque roof");
        world.removeBlock(roof,false);world.setDayTime(previousTime);world.updateSkyBrightness();
        helper.succeed();
    }
    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="energy_workspace",batch="dyson")
    public static void dysonTungstenCrateUsesExistingSmelting(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(3,4,3));
        helper.getLevel().setBlockAndUpdate(pos,ModBlocks.CRATE_TUNGSTEN.get().defaultBlockState());
        var crate=(com.hbm.ntm.blockentity.TungstenCrateBlockEntity)helper.getLevel().getBlockEntity(pos);
        crate.getItems().setStackInSlot(0,new ItemStack(net.minecraft.world.item.Items.IRON_ORE,3));
        check(crate.provideEnergy(pos,500_000),"source tungsten accepts the beam");
        check(crate.getItems().getStackInSlot(0).is(net.minecraft.world.item.Items.IRON_INGOT)
                && crate.getItems().getStackInSlot(0).getCount()==3,"beam delegates existing smelting and preserves whole stack");
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="energy_workspace",batch="dyson")
    public static void dysonOverdriveAndDirectEnergyPort(GameTestHelper helper) {
        var world=helper.getLevel();
        var launcher=place(helper,new BlockPos(3,3,3),ModBlocks.DYSON_LAUNCHER.get(),Direction.NORTH);
        var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(world);
        ItemStack plushie=com.hbm.ntm.item.TrinketBlockItem.createStack(ModBlocks.legacyBlock("plushie").get().asItem(),6);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,plushie);
        launcher.interact(player,net.minecraft.world.InteractionHand.MAIN_HAND);
        check(launcher.overdrive&&plushie.isEmpty(),"source FATO interaction enables overdrive and consumes one");
        launcher.inventory().setStackInSlot(1,chip(97834));launcher.inventory().setStackInSlot(0,new ItemStack(ModItems.SWARM_MEMBER.get(),4));
        for(int i=0;i<38;i++) {launcher.setPower(DysonMachineBlockEntity.LAUNCH_POWER);launcher.tick();}
        check(!launcher.spinningDown,"38 ticks are not yet a launch");
        launcher.setPower(DysonMachineBlockEntity.LAUNCH_POWER);launcher.tick();check(launcher.spinningDown,"39th tick launches in overdrive");
        var he=place(helper,new BlockPos(30,3,3),ModBlocks.DYSON_CONVERTER_HE.get(),Direction.NORTH);
        // Ordinary batteries deliberately reject direct provision. Use a real source receiver with a five-HE cap.
        var receiverPos=he.getBlockPos().south(5);world.setBlockAndUpdate(receiverPos,ModBlocks.MACHINE_DETECTOR.get().defaultBlockState());
        var receiver=(com.hbm.ntm.blockentity.PowerDetectorBlockEntity)world.getBlockEntity(receiverPos);
        he.provideEnergy(he.getBlockPos().north(4).above(),10000);he.tick();
        check(receiver.getPower()==5&&he.getPower()==9995,"source rear direct output credits exact five HE and debits converter once");
        helper.succeed();
    }

}
