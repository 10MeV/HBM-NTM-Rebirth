package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.PoweredRedCableBlock;
import com.hbm.ntm.blockentity.*;
import com.hbm.ntm.energy.HbmEnergyHandler;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ParticleAcceleratorRecipeRegistry;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmMachinePerformanceCounters;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source-backed production inventory and resource lifetime checks. */
@PrefixGameTestTemplate(false)
public final class ProductionProcessingIoGameTests {
    private ProductionProcessingIoGameTests() {}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedTrinketState")
    public static void classifiedTrinketsKeepSourceVariantsShapesTransientSquishAndActualActions(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.moveTo(pos.getX()+20,pos.getY(),pos.getZ(),0,0);var gameMode=player.gameMode.getGameModeForPlayer();var bounds=new net.minecraft.world.phys.AABB(pos).inflate(3);var manager=level.getServer().getLootData();var field=java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields()).filter(f->java.util.Map.class.isAssignableFrom(f.getType())&&f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();field.setAccessible(true);var previous=field.get(manager);
        try {for(String id:List.of("bobblehead","snowglobe","plushie")){var block=(com.hbm.ntm.block.TrinketBlock)ModBlocks.legacyBlock(id).get();level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(TrinketBlockEntity)level.getBlockEntity(pos);for(int variant=0;variant<com.hbm.ntm.block.TrinketVariant.variantCount(block.kind());variant++){var stack=com.hbm.ntm.item.TrinketBlockItem.createStack(block.asItem(),variant);player.setYRot(37);block.setPlacedBy(level,pos,host.getBlockState(),player,stack);equal(variant,host.variant(),"each source trinket variant actual placement");equal(10,host.yawSteps(),"source sixteen-step yaw from actual placer");var fresh=new TrinketBlockEntity(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());equal(variant,fresh.variant(),"each variant survives exact fresh disk");var mirror=new TrinketBlockEntity(pos,host.getBlockState());mirror.handleUpdateTag(host.getUpdateTag());equal(variant,mirror.variant(),"each variant initial snapshot");equal(variant,com.hbm.ntm.item.TrinketBlockItem.getVariant(block.getCloneItemStack(level,pos,host.getBlockState())),"source pick retains actual variant");}
            double height=id.equals("bobblehead")?.625:id.equals("snowglobe")?.3125:1;check(host.getBlockState().getCollisionShape(level,pos).bounds().getYsize()==height,"source precise collision height "+id);check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER).isPresent(),"trinkets have no invented resource slots");host.startSquish();check(!host.saveWithoutMetadata().contains("SquishTimer")&&!host.getUpdateTag().contains("SquishTimer"),"source local squish has no disk or wire field");var fresh=new TrinketBlockEntity(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());equal(0,fresh.squishTimer(),"source disk does not resume local squish");host.handleUpdateTag(host.getUpdateTag());equal(11,host.squishTimer(),"source incoming variant state does not cancel local squish");TrinketBlockEntity.tick(level,pos,host.getBlockState(),host);equal(10,host.squishTimer(),"source squish ticker decrements once");host.setVariant(2);player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);block.playerWillDestroy(level,pos,host.getBlockState(),player);var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().filter(drop->!drop.isRemoved()).toList();check(drops.size()==1&&drops.get(0).getItem().is(block.asItem())&&com.hbm.ntm.item.TrinketBlockItem.getVariant(drops.get(0).getItem())==2,"source actual survival harvest live table copies exact variant");check(drops.get(0).getDeltaMovement().equals(net.minecraft.world.phys.Vec3.ZERO),"source trinket harvest zero motion");for(var drop:drops)drop.discard();player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);block.playerWillDestroy(level,pos,host.getBlockState(),player);check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().filter(drop->!drop.isRemoved()).toList().isEmpty(),"source creative harvest no drop");var action=new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"blocks/actions/"+block.kind().name().toLowerCase(java.util.Locale.ROOT)+"_harvest");@SuppressWarnings("unchecked")var changed=new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>,Object>)previous);changed.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,action),net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND))).build());field.set(manager,java.util.Map.copyOf(changed));player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);block.playerWillDestroy(level,pos,host.getBlockState(),player);drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().filter(drop->!drop.isRemoved()).toList();check(drops.size()==1&&drops.get(0).getItem().is(Items.DIAMOND),"actual trinket harvest honors current datapack override "+id);for(var drop:drops)drop.discard();field.set(manager,previous);var hand=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false);check(block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hand).consumesAction(),"source actual trinket use action accepted "+id);level.removeBlock(pos,false);}
        }finally{field.set(manager,previous);player.setGameMode(gameMode);for(var drop:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,bounds).stream().filter(drop->!drop.isRemoved()).toList())drop.discard();level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedEmitterState")
    public static void classifiedEmitterKeepsSourceBeamCadenceDiskRuntimeToolsAndPistonPlacement(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var block=(com.hbm.ntm.block.LegacyEmitterBlock)ModBlocks.legacyBlock("deco_emitter").get();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);long time=level.getGameTime();boolean creative=player.getAbilities().instabuild;
        try {for(var direction:Direction.values()){for(int i=1;i<=100;i++)level.setBlock(pos.relative(direction,i),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);var state=block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyEmitterBlock.FACING,direction);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(LegacyEmitterBlockEntity)level.getBlockEntity(pos);level.setBlock(pos.relative(direction,3),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_CLIENTS);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(20);LegacyEmitterBlockEntity.tick(level,pos,state,host);equal(3,host.getBeam(),"source six-direction beam includes first obstruction");level.removeBlock(pos.relative(direction,3),false);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(21);LegacyEmitterBlockEntity.tick(level,pos,state,host);equal(3,host.getBeam(),"source beam scan only twenty-tick cadence");((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(40);LegacyEmitterBlockEntity.tick(level,pos,state,host);equal(100,host.getBeam(),"source unobstructed finite beam maximum100");host.setMuffled(true);host.setTilted(true);host.setColor(0x123456);host.adjustGirth(.125F);host.cycleEffect();var disk=host.saveWithoutMetadata();check(disk.getBoolean("muffled")&&disk.getBoolean("tilted")&&!disk.contains("beam"),"source inherited flags persisted and derived beam transient");var fresh=new LegacyEmitterBlockEntity(pos,state);fresh.load(disk);check(fresh.isMuffled()&&fresh.isTilted()&&fresh.getColor()==0x123456&&fresh.getGirth()==.625F&&fresh.getEffect()==1&&fresh.getBeam()==0,"exact source emitter fresh disk");var client=new LegacyEmitterBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check(client.getBeam()==100&&client.getColor()==host.getColor()&&client.getEffect()==1&&client.isMuffled(),"emitter complete valid modern initial snapshot");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(wire);equal(100,wire.readInt(),"source emitter no LoadedBase prefix in overridden binary");equal(0x123456,wire.readInt(),"source emitter binary color");check(wire.readFloat()==.625F&&wire.readInt()==1&&!wire.isReadable(),"source emitter binary girth/effect exact");}finally{wire.release();}level.removeBlock(pos,false);}
            level.setBlock(pos,block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyEmitterBlock.FACING,Direction.EAST),Block.UPDATE_ALL);var host=(LegacyEmitterBlockEntity)level.getBlockEntity(pos);level.setBlock(pos.east(2),net.minecraft.world.level.block.Blocks.OAK_SLAB.defaultBlockState(),Block.UPDATE_CLIENTS);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(60);LegacyEmitterBlockEntity.tick(level,pos,host.getBlockState(),host);equal(2,host.getBeam(),"source isBlockSolid material gate stops at bottomslab lacking full east support face");level.removeBlock(pos.east(2),false);for(int i=0;i<10;i++)block.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER);check(host.getGirth()==.125F,"source defuser minimum girth1/8");block.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER);check(host.getGirth()==.25F,"source screwdriver exact increment1/8");for(int i=1;i<=5;i++){block.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL);equal(i%5,host.getEffect(),"source drill cycles five effects");}player.getAbilities().instabuild=true;player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.RED_DYE,2));block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));check(player.getMainHandItem().getCount()==1&&host.getColor()==0xB3312C,"source dye exact old palette and creative still consumes1");
            var support=pos.below();level.setBlock(support,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.removeBlock(pos,false);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(block));player.setYRot(90);player.setXRot(-80);player.moveTo(pos.getX()+5,pos.getY(),pos.getZ()+5,90,-80);var context=new net.minecraft.world.item.context.BlockPlaceContext(new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(support),Direction.UP,support,false)));check(block.getStateForPlacement(context).getValue(com.hbm.ntm.block.LegacyEmitterBlock.FACING)==Direction.EAST,"source distant piston placement yaw ignores lookpitch");player.moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,90,80);check(block.getStateForPlacement(context).getValue(com.hbm.ntm.block.LegacyEmitterBlock.FACING)==Direction.UP,"source near high piston placement UP despite lookpitch");player.moveTo(pos.getX()+.5,pos.getY()-3,pos.getZ()+.5,90,-80);check(block.getStateForPlacement(context).getValue(com.hbm.ntm.block.LegacyEmitterBlock.FACING)==Direction.DOWN,"source near low piston placement DOWN despite lookpitch");
        }finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);player.getAbilities().instabuild=creative;level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedParticleAndDeco")
    public static void classifiedParticleEffectsKeepExactExistingPacketsAndDecorativeState(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var player=new net.minecraftforge.common.util.FakePlayer(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"classified_particles"));var packets=new ArrayList<net.minecraft.nbt.CompoundTag>();int[] auxId={-1};var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND){@Override public void send(net.minecraft.network.protocol.Packet<?> packet,net.minecraft.network.PacketSendListener listener){send(packet);}@Override public void send(net.minecraft.network.protocol.Packet<?> packet){if(packet instanceof net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket payload){var buffer=new net.minecraft.network.FriendlyByteBuf(payload.getData().copy());try{int discriminator=buffer.readVarInt();if(auxId[0]<0)auxId[0]=discriminator;if(discriminator==auxId[0]){var tag=buffer.readNbt();if(tag!=null&&tag.contains("type"))packets.add(tag);}}finally{buffer.release();}}}};player.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),connection,player);var playerListField=net.minecraft.server.players.PlayerList.class.getDeclaredField("players");playerListField.setAccessible(true);@SuppressWarnings("unchecked")var players=(java.util.List<net.minecraft.server.level.ServerPlayer>)playerListField.get(level.getServer().getPlayerList());players.add(player);player.moveTo(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,0,0);
        try{for(var direction:Direction.values()){packets.clear();com.hbm.ntm.particle.ParticleUtil.spawnEmitterPlasmaBlast(level,net.minecraft.world.phys.Vec3.atCenterOf(pos),0x804020,direction,.5F);equal(1,packets.size(),"source emitter existing packet sent once each six orientations");var data=packets.get(0);float pitch=direction==Direction.NORTH||direction==Direction.WEST?90:direction==Direction.SOUTH||direction==Direction.EAST?-90:0;check(data.getFloat("pitch")==pitch&&data.getFloat("yaw")== (direction.getAxis()==Direction.Axis.X?90:0)&&data.getFloat("scale")==2.5F&&data.getFloat("r")==.5F&&data.getFloat("g")==.25F&&data.getFloat("b")==.125F,"source six-direction emitter packet exact scale/color/angles");}packets.clear();player.moveTo(pos.getX()+110,pos.getY(),pos.getZ(),0,0);com.hbm.ntm.particle.ParticleUtil.spawnEmitterPlasmaBlast(level,net.minecraft.world.phys.Vec3.atCenterOf(pos),0x804020,Direction.UP,.5F);check(packets.isEmpty(),"source emitter particle range100 excludes110");player.moveTo(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,0,0);var emitterBlock=ModBlocks.legacyBlock("deco_emitter").get();var emitter=new LegacyEmitterBlockEntity(pos,emitterBlock.defaultBlockState().setValue(com.hbm.ntm.block.LegacyEmitterBlock.FACING,Direction.EAST));emitter.setLevel(level);var emitterData=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{emitterData.writeInt(7);emitterData.writeInt(0);emitterData.writeFloat(.625F);emitterData.writeInt(4);emitter.deserializeLegacyBufPacket(emitterData);}finally{emitterData.release();}long originalTime=level.getGameTime();try{packets.clear();((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(65);LegacyEmitterBlockEntity.tick(level,pos,emitter.getBlockState(),emitter);equal(1,packets.size(),"source actual effect4 emits one five-tick auxiliary packet alongside existing beam sync");var blast=packets.get(0);check(blast.getDouble("posX")==pos.getX()+6.5&&blast.getDouble("posY")==pos.getY()+.5&&blast.getDouble("posZ")==pos.getZ()+.5&&blast.getFloat("scale")==3.125F&&emitter.getColor()==0,"source effect4 directional step modulo beam and transient rainbow leaves stored color unchanged");}finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(originalTime);}var block=(com.hbm.ntm.block.PartEmitterBlock)ModBlocks.legacyBlock("part_emitter").get();level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var part=(PartEmitterBlockEntity)level.getBlockEntity(pos);check(part.getBlockState().getRenderShape()==net.minecraft.world.level.block.RenderShape.MODEL,"source particle emitter retains visible ordinary block model");for(int effect=0;effect<4;effect++){packets.clear();PartEmitterBlockEntity.serverTick(level,pos,part.getBlockState(),part);equal(effect==0?0:1,packets.size(),"source four actual particle-effect tick branches");if(effect>0){var data=packets.get(0);check(data.getString("type").equals(effect==1?com.hbm.ntm.particle.ParticleUtil.TYPE_GAS_FLAME:com.hbm.ntm.particle.ParticleUtil.TYPE_COOLING_TOWER),"source exact effect packet type");if(effect==2)check(data.getFloat("lift")==5&&data.getFloat("base")==.25F&&data.getFloat("max")==5&&data.getInt("life")>=560&&data.getInt("life")<580&&data.getInt("color")==0x404040,"source gray tower exact finite parameters");if(effect==3)check(data.getFloat("lift")==.5F&&data.getFloat("base")==1&&data.getFloat("max")==10&&data.getInt("life")>=750&&data.getInt("life")<1000&&!data.contains("color"),"source white tower exact finite parameters");}var fresh=new PartEmitterBlockEntity(pos,part.getBlockState());fresh.load(part.saveWithoutMetadata());var client=new PartEmitterBlockEntity(pos,part.getBlockState());client.handleUpdateTag(part.getUpdateTag());equal(effect,fresh.effect(),"source particle effect disk");equal(effect,client.effect(),"source particle effect snapshot");check(block.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL),"source actual handdrill advances effect");}equal(0,part.effect(),"source particle cycle wraps4");level.removeBlock(pos,false);
            for(var deco:List.of(ModBlocks.DECO_CRT.get(),ModBlocks.DECO_COMPUTER.get()))for(var direction:Direction.Plane.HORIZONTAL){var state=deco.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,direction);level.setBlock(pos,state,Block.UPDATE_ALL);var host=level.getBlockEntity(pos);check(host!=null&&!host.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER).isPresent()&&!host.saveWithoutMetadata().contains("Items"),"source deco carrier has no invented machine IO or state");var shape=state.getCollisionShape(level,pos).bounds();check(shape.getYsize()==(deco==ModBlocks.DECO_CRT.get()?1:.875),"source CRT full cube and computer14/16 height");if(deco==ModBlocks.DECO_COMPUTER.get())check(shape.getXsize()==(direction.getAxis()==Direction.Axis.X?.625:.75)&&shape.getZsize()==(direction.getAxis()==Direction.Axis.X?.75:.625),"source computer rotated .75x.625 footprint");check(state.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90).getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)==direction.getClockWise(),"existing source rotation bridge");level.removeBlock(pos,false);}
        }finally{players.remove(player);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreFiniteInheritedAndLink")
    public static void noncoreInheritedLoadedDiskAndActualTeleLinkBranchesRemainFinite(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));for(var block:List.of(ModBlocks.BROADCASTER_PC.get(),ModBlocks.NUKE_FSTBMB.get())){var host=((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,block.defaultBlockState());var loaded=(com.hbm.ntm.network.HbmLegacyLoadedTile)host;loaded.setMuffled(true);loaded.setTilted(true);var disk=host.saveWithoutMetadata();check(disk.getBoolean("muffled")&&disk.getBoolean("tilted"),"actual source LoadedBase writes both inherited flags "+block);var fresh=((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,block.defaultBlockState());fresh.load(disk);check(((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).isMuffled()&&((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).isTilted(),"actual source LoadedBase reads both inherited flags "+block);}
        var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.moveTo(pos.getX()+20,pos.getY(),pos.getZ(),0,0);var linker=new ItemStack(ModItems.LINKER.get());player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,linker);player.setShiftKeyDown(false);level.setBlock(pos,ModBlocks.MACHINE_TELEPORTER.get().defaultBlockState(),Block.UPDATE_ALL);var host=(TeleporterBlockEntity)level.getBlockEntity(pos);var bind=new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));check(linker.getItem().useOn(bind)==net.minecraft.world.InteractionResult.FAIL&&!host.hasTarget(),"source empty actual TeleLink refuses without consuming");var exit=pos.offset(3,2,1);level.setBlock(exit,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);var capture=new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(exit),Direction.UP,exit,false));player.setShiftKeyDown(true);check(linker.getItem().useOn(capture)==net.minecraft.world.InteractionResult.PASS&&!linker.hasTag(),"source sneak actual TeleLink leaves target untouched");player.setShiftKeyDown(false);check(linker.getItem().useOn(capture)==net.minecraft.world.InteractionResult.SUCCESS&&linker.getCount()==1,"source actual TeleLink records destination without consumption");check(linker.getItem().useOn(bind)==net.minecraft.world.InteractionResult.SUCCESS&&host.getTargetX()==exit.getX()&&host.getTargetY()==exit.getY()&&host.getTargetZ()==exit.getZ(),"source actual TeleLink binds all target coordinates");level.removeBlock(pos,false);level.removeBlock(exit,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreCustomMenuAndSeal")
    public static void noncoreCustomActualStatsWordsAndChlorineSealKeepSourceControls(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var host=new CustomNukeBlockEntity(pos,ModBlocks.NUKE_CUSTOM.get().defaultBlockState());host.setLevel(level);host.getItems().setStackInSlot(0,new ItemStack(net.minecraft.world.level.block.Blocks.TNT,4));host.getItems().setStackInSlot(1,new ItemStack(ModItems.legacyItem("custom_nuke").get(),4));host.getItems().setStackInSlot(2,new ItemStack(Items.REDSTONE,2));host.getItems().setStackInSlot(3,new ItemStack(ModItems.legacyItem("custom_fall").get()));var client=new CustomNukeBlockEntity(pos,host.getBlockState());var serverMenu=new com.hbm.ntm.menu.CustomNukeMenu(0,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.CustomNukeMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);check(Math.abs(clientMenu.stats().tnt()-33.6F)<.01F&&Math.abs(clientMenu.stats().nuke()-120F)<.01F&&clientMenu.stats().falling(),"actual custom menu split signed-short DataSlots retain decimal stats and falling flag");check(clientMenu.hasMainStage(0)&&clientMenu.hasMainStage(1)&&!clientMenu.hasMainStage(2),"custom menu derives source stage overlays from transported stats");
        var block=ModBlocks.VENT_CHLORINE_SEAL.get();level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);for(var direction:Direction.values())level.setBlock(pos.relative(direction),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.removeBlock(pos.east(),false);var seal=(LegacyChlorineSealBlockEntity)level.getBlockEntity(pos);LegacyChlorineSealBlockEntity.serverTick(level,pos,seal.getBlockState(),seal);check(level.getBlockState(pos.east()).isAir(),"source unpowered seal does not spread chlorine");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);for(int i=0;i<200&&!level.getBlockState(pos.east()).is(ModBlocks.CHLORINE_GAS.get());i++)LegacyChlorineSealBlockEntity.serverTick(level,pos,seal.getBlockState(),seal);check(level.getBlockState(pos.east()).is(ModBlocks.CHLORINE_GAS.get())&&level.getBlockState(pos).is(block),"source powered seal spreads replaceable neighbor gas and retains host");check(!seal.saveWithoutMetadata().contains("Items")&&!seal.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent(),"source seal has no hidden inventory or saved processing state");for(var direction:Direction.values())level.removeBlock(pos.relative(direction),false);level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreBombTriggerOwnership")
    public static void noncoreBombTriggersClearOwnedComponentsAndPassExactParametersToExistingEffects(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var bounds=new net.minecraft.world.phys.AABB(pos).inflate(10);var block=(com.hbm.ntm.block.BalefireBombBlock)ModBlocks.NUKE_FSTBMB.get();level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var bale=(BalefireBombBlockEntity)level.getBlockEntity(pos);check(block.detonateFromRemote(level,pos)==com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.ERROR_MISSING_COMPONENT&&level.getBlockState(pos).is(block),"source empty balefire remote refused without removing host");bale.getItems().setStackInSlot(0,new ItemStack(ModItems.legacyItem("egg_balefire").get()));bale.getItems().setStackInSlot(1,new ItemStack(ModItems.legacyItem("battery_spark").get()));check(block.detonateFromRemote(level,pos)==com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.DETONATED,"source loaded balefire remote triggers");check(level.getBlockState(pos).isAir()&&bale.getItems().getStackInSlot(0).isEmpty()&&bale.getItems().getStackInSlot(1).isEmpty(),"source all balefire components consumed before host removal");var explosions=level.getEntitiesOfClass(com.hbm.ntm.entity.logic.BalefireExplosionEntity.class,bounds);equal(1,explosions.size(),"balefire device spawns existing logic once");equal(250,explosions.get(0).saveWithoutId(new net.minecraft.nbt.CompoundTag()).getInt("destructionRange"),"source balefire device exact250range");for(var entity:level.getEntities(null,bounds))if(entity instanceof com.hbm.ntm.entity.logic.BalefireExplosionEntity||entity instanceof com.hbm.ntm.entity.effect.NukeTorexEntity)entity.discard();
        var custom=(com.hbm.ntm.block.CustomNukeBlock)ModBlocks.NUKE_CUSTOM.get();level.setBlock(pos,custom.defaultBlockState(),Block.UPDATE_ALL);var host=(CustomNukeBlockEntity)level.getBlockEntity(pos);check(custom.detonateFromRemote(level,pos)==com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.DETONATED,"source empty custom consumes casing without explosion");level.setBlock(pos,custom.defaultBlockState(),Block.UPDATE_ALL);host=(CustomNukeBlockEntity)level.getBlockEntity(pos);host.getItems().setStackInSlot(0,new ItemStack(net.minecraft.world.level.block.Blocks.TNT,4));host.getItems().setStackInSlot(1,new ItemStack(ModItems.legacyItem("custom_fall").get()));var stats=host.getStats();check(custom.detonateFromRemote(level,pos)==com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.TRIGGERED,"source custom_fall remote selects falling effect");check(level.getBlockState(pos).isAir()&&host.getItems().getStackInSlot(0).isEmpty(),"source custom falling consumes original owned inventory");var falling=level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.FallingNukeEntity.class,bounds);equal(1,falling.size(),"source custom one falling carrier");var saved=falling.get(0).saveWithoutId(new net.minecraft.nbt.CompoundTag());check(saved.getFloat("tnt")==16F,"falling carrier preserves source TNT16 stage parameter");for(var entity:falling)entity.discard();helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreFieldCrossingAndDud")
    public static void noncoreShieldCrossingAndFourCrashedBombTypesKeepFiniteDamageCadenceAndCooldown(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var pig=new net.minecraft.world.entity.animal.Pig(net.minecraft.world.entity.EntityType.PIG,level);pig.moveTo(pos.getX()+.5,pos.getY()+18.5,pos.getZ()+.5,0,0);level.addFreshEntity(pig);var host=new ForceFieldBlockEntity(pos,ModBlocks.MACHINE_FORCEFIELD.get().defaultBlockState());host.setLevel(level);var state=host.saveWithoutMetadata();state.putInt("health",1);state.putBoolean("isOn",true);host.load(state);host.setPower(100000);
        try{ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);pig.moveTo(pos.getX()+.5,pos.getY()+15.5,pos.getZ()+.5,0,0);pig.setDeltaMovement(0,-1,0);ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(pig.getY()>=pos.getY()+16.5,"source outside-to-inside crossing reflected outside sphere; y="+pig.getY()+" health="+host.getHealth()+" cooldown="+host.getCooldown());check(host.getHealth()==0&&host.getCooldown()==116,"source mass/speed impact breaks shield and sets100+radius cooldown");ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(115,host.getCooldown(),"source broken shield cooldown progresses");}
        finally{pig.discard();}long time=level.getGameTime();try{for(var type:com.hbm.ntm.block.CrashedBombType.values()){var blockState=ModBlocks.CRASHED_BOMB.get().defaultBlockState().setValue(com.hbm.ntm.block.CrashedBombBlock.TYPE,type);var bomb=new CrashedBombBlockEntity(pos,blockState);bomb.setLevel(level);var target=new net.minecraft.world.entity.animal.Pig(net.minecraft.world.entity.EntityType.PIG,level);target.moveTo(pos.getX()+.5,pos.getY()+.5-target.getBbHeight()*.5,pos.getZ()+.5,0,0);level.addFreshEntity(target);try{float before=com.hbm.ntm.radiation.RadiationUtil.getRads(target);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(11);CrashedBombBlockEntity.serverTick(level,pos,blockState,bomb);check(com.hbm.ntm.radiation.RadiationUtil.getRads(target)==before,"source dud odd tick has no ambient radiation");((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(12);CrashedBombBlockEntity.serverTick(level,pos,blockState,bomb);float expected=switch(type){case BALEFIRE->1F;case NUKE->.25F;case SALTED->.5F;case CONVENTIONAL->0F;};check(Math.abs(com.hbm.ntm.radiation.RadiationUtil.getRads(target)-before-expected)<.001,"source exact center radiation per dud type: "+type);}finally{target.discard();}}}finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreVentMineCharge")
    public static void noncoreVentsMinesAndChargeControlsKeepSourceRedstoneArmDiskAndToolBranches(GameTestHelper helper) {
        var level=helper.getLevel();var base=helper.absolutePos(new BlockPos(5,6,5));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.moveTo(base.getX()+100,base.getY(),base.getZ(),0,0);int index=0;
        for(var block:List.of(ModBlocks.VENT_CHLORINE.get(),ModBlocks.VENT_CLOUD.get(),ModBlocks.VENT_PINK_CLOUD.get())){var pos=new BlockPos((base.getX()>>4)*16+8,base.getY(),(base.getZ()>>4)*16+8);for(int x=-6;x<=6;x++)for(int y=-6;y<=6;y++)for(int z=-6;z<=6;z++)level.setBlock(pos.offset(x,y,z),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var vent=(LegacyVentBlockEntity)level.getBlockEntity(pos);int before=level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(pos).inflate(12)).size();LegacyVentBlockEntity.serverTick(level,pos,vent.getBlockState(),vent);equal(before,level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(pos).inflate(12)).size(),"source unpowered vents create no cloud");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);check(level.hasNeighborSignal(pos),"vent fixture powered "+index);for(int tick=0;tick<80;tick++)LegacyVentBlockEntity.serverTick(level,pos,vent.getBlockState(),vent);Class<? extends net.minecraft.world.entity.Entity> effect=index==0?com.hbm.entity.particle.EntityChlorineFX.class:index==1?com.hbm.entity.particle.EntityCloudFX.class:com.hbm.entity.particle.EntityPinkCloudFX.class;var clouds=level.getEntitiesOfClass(effect,new net.minecraft.world.phys.AABB(pos).inflate(12));check(!clouds.isEmpty(),"source each powered variant creates its exact cloud kind "+index+" at "+pos+" all="+level.getEntities(null,new net.minecraft.world.phys.AABB(pos).inflate(12)).size());for(var cloud:clouds)cloud.discard();if(index==0){for(int x=-6;x<=6;x++)for(int y=-6;y<=6;y++)for(int z=-6;z<=6;z++)if(x!=0||y!=0||z!=0)level.setBlock(pos.offset(x,y,z),net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(),Block.UPDATE_CLIENTS);level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);for(int tick=0;tick<80;tick++)LegacyVentBlockEntity.serverTick(level,pos,vent.getBlockState(),vent);var glassClouds=level.getEntitiesOfClass(effect,new net.minecraft.world.phys.AABB(pos).inflate(12));check(!glassClouds.isEmpty(),"source normal-cube gate accepts transparent full-collision glass");for(var cloud:glassClouds)cloud.discard();}level.removeBlock(pos,false);level.removeBlock(pos.below(),false);index++;}
        for(var block:List.of(ModBlocks.MINE_AP.get(),ModBlocks.MINE_HE.get(),ModBlocks.MINE_SHRAP.get(),ModBlocks.MINE_FAT.get(),ModBlocks.MINE_NAVAL.get())){var pos=base;level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos.above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);if(host instanceof LandmineBlockEntity land)LandmineBlockEntity.serverTick(level,pos,host.getBlockState(),land);else NavalMineBlockEntity.serverTick(level,pos,host.getBlockState(),(NavalMineBlockEntity)host);check(!host.saveWithoutMetadata().getBoolean("primed"),"source covered mine does not arm");level.removeBlock(pos.above(),false);if(host instanceof LandmineBlockEntity land)LandmineBlockEntity.serverTick(level,pos,host.getBlockState(),land);else NavalMineBlockEntity.serverTick(level,pos,host.getBlockState(),(NavalMineBlockEntity)host);check(host.saveWithoutMetadata().getBoolean("primed"),"source mine arms only after area clear");var disk=host.saveWithoutMetadata();disk.putBoolean("waiting",true);var fresh=((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,host.getBlockState());fresh.load(disk);check(fresh.saveWithoutMetadata().getBoolean("primed")&&fresh.saveWithoutMetadata().getBoolean("waiting"),"source both mine saved flags exact for every variant");check(((com.hbm.ntm.api.block.Toolable)block).onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER)&&level.getBlockState(pos).isAir(),"source defuser removes all five mine variants without triggering");level.removeBlock(pos.below(),false);}
        for(var block:List.of(ModBlocks.CHARGE_DYNAMITE.get(),ModBlocks.CHARGE_MINER.get(),ModBlocks.CHARGE_C4.get(),ModBlocks.CHARGE_SEMTEX.get())){var pos=base;level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(LegacyChargeBlockEntity)level.getBlockEntity(pos);int[] times={100,200,300,600,1200,3600,6000,0};for(int expected:times){player.setShiftKeyDown(false);block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));equal(expected,host.getTimer(),"source manual charge exact timer sequence");}host.setTimer(217);player.setShiftKeyDown(true);block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));check(host.isStarted(),"source sneak starts configured charge");((com.hbm.ntm.api.block.Toolable)block).onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER);check(!host.isStarted()&&level.getBlockState(pos).is(block),"source first defuser stops active charge without removing");((com.hbm.ntm.api.block.Toolable)block).onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER);check(level.getBlockState(pos).isAir(),"source second defuser safely dismantles stopped charge");level.removeBlock(pos.below(),false);}player.setShiftKeyDown(false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreVendingLiveLoot")
    public static void noncoreVendingBothVariantsUseLiveLootAndConsumeCreativeSneakingTokens(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var manager=level.getServer().getLootData();var field=java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields()).filter(f->java.util.Map.class.isAssignableFrom(f.getType())&&f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();field.setAccessible(true);var previous=field.get(manager);@SuppressWarnings("unchecked")var changed=new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>,Object>)previous);var pos=helper.absolutePos(new BlockPos(5,6,5));var block=ModBlocks.VENDING_MACHINE.get();boolean creative=player.getAbilities().instabuild;
        try{for(int variant=0;variant<2;variant++){var product=variant==0?Items.DIAMOND:Items.EMERALD;var pool=variant==0?com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SODA:com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SNACKS;changed.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,com.hbm.ntm.itempool.HbmItemPoolRegistry.lootTableId(pool)),net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(product))).build());field.set(manager,java.util.Map.copyOf(changed));var state=block.defaultBlockState().setValue(com.hbm.ntm.block.VendingMachineBlock.VARIANT,variant);level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));player.getAbilities().instabuild=true;player.setShiftKeyDown(true);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(ModItems.COIN_TOKEN.get(),3));var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.NORTH,pos,false);check(block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit).consumesAction(),"source vending accepts sneaking creative token");equal(2,player.getMainHandItem().getCount(),"source creative token consumed exactly once");var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(3));equal(1,drops.stream().filter(e->e.getItem().is(product)).mapToInt(e->e.getItem().getCount()).sum(),"source vending live datapack table for each variant");for(var drop:drops)drop.discard();player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.DIRT,3));check(block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit)==net.minecraft.world.InteractionResult.PASS&&player.getMainHandItem().getCount()==3,"source non-token has no transaction");level.removeBlock(pos,false);}}
        finally{field.set(manager,previous);player.getAbilities().instabuild=creative;player.setShiftKeyDown(false);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreSupportEffects")
    public static void noncoreBroadcasterCrashedBombAndBoxcarKeepFiniteSourceEffectsAndPlainState(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var broadcaster=new PinkCloudBroadcasterBlockEntity(pos,ModBlocks.BROADCASTER_PC.get().defaultBlockState());broadcaster.setLevel(level);var pig=new net.minecraft.world.entity.animal.Pig(net.minecraft.world.entity.EntityType.PIG,level);pig.moveTo(pos.getX()+.5+7.5,pos.getY()+.5,pos.getZ()+.5,0,0);level.addFreshEntity(pig);try{float before=pig.getHealth();PinkCloudBroadcasterBlockEntity.tick(level,pos,broadcaster.getBlockState(),broadcaster);check(Math.abs(before-pig.getHealth()-5)<.001,"source broadcaster damage at7.5blocks is5");check(pig.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration()==300,"source broadcaster confusion300");pig.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);pig.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION,150));PinkCloudBroadcasterBlockEntity.tick(level,pos,broadcaster.getBlockState(),broadcaster);equal(150,pig.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION).getDuration(),"source broadcaster does not refresh duration>=100");pig.moveTo(pos.getX()+.5+26,pos.getY()+.5,pos.getZ()+.5,0,0);pig.removeEffect(net.minecraft.world.effect.MobEffects.CONFUSION);PinkCloudBroadcasterBlockEntity.tick(level,pos,broadcaster.getBlockState(),broadcaster);check(!pig.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION),"source broadcaster range25");}
        finally{pig.discard();broadcaster.onChunkUnloaded();broadcaster.setRemoved();}for(var facing:Direction.Plane.HORIZONTAL){var state=ModBlocks.BOXCAR.get().defaultBlockState().setValue(com.hbm.ntm.block.BoxcarBlock.FACING,facing);var host=new BoxcarBlockEntity(pos,state);check(state.getCollisionShape(level,pos).bounds().equals(new net.minecraft.world.phys.AABB(0,0,0,1,1,1)),"source Boxcar plain full cube collision");for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"Boxcar source renderer carrier has no hidden rail inventory");check(!host.saveWithoutMetadata().contains("Items"),"source boxcar has no custom disk resources");}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreNuclearReadiness")
    public static void noncoreNineNuclearDevicesKeepSourceComponentReadinessNamesAndDiskResources(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,7,5));var blocks=List.of(ModBlocks.NUKE_GADGET.get(),ModBlocks.NUKE_BOY.get(),ModBlocks.NUKE_MAN.get(),ModBlocks.NUKE_TSAR.get(),ModBlocks.NUKE_MIKE.get(),ModBlocks.NUKE_PROTOTYPE.get(),ModBlocks.NUKE_FLEIJA.get(),ModBlocks.NUKE_SOLINIUM.get(),ModBlocks.NUKE_N2.get());String[][] components={{"gadget_wireing","early_explosive_lenses","early_explosive_lenses","early_explosive_lenses","early_explosive_lenses","gadget_core"},{"boy_shielding","boy_target","boy_bullet","boy_propellant","boy_igniter"},{"man_igniter","early_explosive_lenses","early_explosive_lenses","early_explosive_lenses","early_explosive_lenses","man_core"},{"explosive_lenses","explosive_lenses","explosive_lenses","explosive_lenses","man_core","tsar_core"},{"explosive_lenses","explosive_lenses","explosive_lenses","explosive_lenses","man_core","mike_core","mike_deut","mike_cooling_unit"},{"cell_sas3","cell_sas3","#14","#14","#13","#13","#7","#7","#13","#13","#14","#14","cell_sas3","cell_sas3"},{"fleija_igniter","fleija_igniter","fleija_propellant","fleija_propellant","fleija_propellant","fleija_core","fleija_core","fleija_core","fleija_core","fleija_core","fleija_core"},{"solinium_igniter","solinium_propellant","solinium_propellant","solinium_igniter","solinium_core","solinium_igniter","solinium_propellant","solinium_propellant","solinium_igniter"},{"n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge","n2_charge"}};
        for(int variant=0;variant<blocks.size();variant++){var block=blocks.get(variant);var host=new NuclearDeviceBlockEntity(pos,block.defaultBlockState());host.setLevel(level);check(!host.isReady(),"empty registered nuclear device cannot trigger");for(int slot=0;slot<components[variant].length;slot++){String id=components[variant][slot];var item=id.startsWith("#")?com.hbm.ntm.recipe.LegacyMetaItemMappings.item(com.hbm.ntm.recipe.LegacyMetaItemMappings.ROD_QUAD,Integer.parseInt(id.substring(1))).orElseThrow().get():ModItems.legacyItem(id).get();var stack=new ItemStack(item);stack.getOrCreateTag().putString("source","named-component");host.getItems().setStackInSlot(slot,stack);}check(host.isReady()&&host.isFilled(),"source full component map ready/filled: "+block);var inventory=host.getItems().serializeNBT().copy();host.setCustomName("noncore-device");var fresh=new NuclearDeviceBlockEntity(pos,block.defaultBlockState());fresh.load(host.saveWithoutMetadata());check(inventory.equals(fresh.getItems().serializeNBT())&&fresh.isReady()&&fresh.hasCustomName(),"source exact components/NBT/name fresh-disk for every variant");if(variant==3){host.getItems().setStackInSlot(5,ItemStack.EMPTY);check(host.isReady()&&!host.isFilled()&&host.detonationKind()==com.hbm.ntm.block.NuclearDeviceBlock.Kind.MAN,"source incomplete Tsar selects Man fallback");}else if(variant==4){host.getItems().setStackInSlot(5,ItemStack.EMPTY);check(host.isReady()&&!host.isFilled()&&host.detonationKind()==com.hbm.ntm.block.NuclearDeviceBlock.Kind.MIKE,"source Mike ignite routine keepsMike radius despite requested fallback source bug");}host.getItems().setStackInSlot(0,ItemStack.EMPTY);check(!host.isReady(),"source required missing component blocks each variant");for(var face:Direction.values()){check(!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"manual nuclear devices have no resource networks");}}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreBombModifiers")
    public static void noncoreCustomAndMultiBombKeepSourceModifiersThresholdsCacheAndDisk(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(5,7,5));var custom=new CustomNukeBlockEntity(pos,ModBlocks.NUKE_CUSTOM.get().defaultBlockState());custom.setLevel(helper.getLevel());custom.getItems().setStackInSlot(0,new ItemStack(net.minecraft.world.level.block.Blocks.TNT,4));custom.getItems().setStackInSlot(1,new ItemStack(ModItems.legacyItem("custom_nuke").get(),4));custom.getItems().setStackInSlot(2,new ItemStack(ModItems.legacyItem("custom_hydro").get(),2));custom.getItems().setStackInSlot(3,new ItemStack(ModItems.legacyItem("custom_amat").get(),2));custom.getItems().setStackInSlot(4,new ItemStack(ModItems.legacyItem("custom_schrab").get(),2));custom.getItems().setStackInSlot(5,new ItemStack(ModItems.legacyItem("ingot_euphemium").get(),3));var stats=custom.getStats();check(stats.tnt()==16&&stats.nuke()==120&&stats.hydro()==60&&stats.amat()==30&&stats.schrab()==30&&stats.euph()==3,"source custom additive counts and stage gates");custom.getItems().setStackInSlot(0,new ItemStack(net.minecraft.world.level.block.Blocks.TNT,3));stats=custom.getStats();check(stats.tnt()==12&&stats.nuke()==0&&stats.hydro()==0&&stats.amat()==0&&stats.schrab()==0&&stats.euph()==0,"custom setter invalidates cached dependent stage thresholds");custom.getItems().setStackInSlot(0,new ItemStack(net.minecraft.world.level.block.Blocks.TNT,4));custom.getItems().setStackInSlot(6,new ItemStack(Items.REDSTONE,2));check(Math.abs(custom.getStats().tnt()-33.6F)<.001,"source multiplier multiplies byvalue*stackCount");custom.getItems().setStackInSlot(7,new ItemStack(ModItems.legacyItem("custom_fall").get()));check(custom.getStats().falling(),"source registered falling toggle ingredient");custom.setCustomName("custom-disk");var fresh=new CustomNukeBlockEntity(pos,custom.getBlockState());fresh.load(custom.saveWithoutMetadata());check(fresh.getStats().equals(custom.getStats())&&fresh.getItems().serializeNBT().equals(custom.getItems().serializeNBT())&&fresh.hasCustomName(),"source custom inventory/name disk recomputes exact stats");
        var multi=new BombMultiBlockEntity(pos,ModBlocks.BOMB_MULTI.get().defaultBlockState());multi.setLevel(helper.getLevel());for(int slot:new int[]{0,1,3,4})multi.getItems().setStackInSlot(slot,new ItemStack(net.minecraft.world.level.block.Blocks.TNT));check(multi.isLoaded(),"source multi exact four TNT cells");String[] modifiers={"pellet_cluster","powder_fire","powder_poison","pellet_gas"};for(int type=1;type<=6;type++){var item=type==1?Items.GUNPOWDER:type==2?net.minecraft.world.level.block.Blocks.TNT.asItem():ModItems.legacyItem(modifiers[type-3]).get();multi.getItems().setStackInSlot(2,new ItemStack(item));multi.getItems().setStackInSlot(5,new ItemStack(item));var m=multi.getStats();equal(type,multi.modifierType(2),"source multi modifier identity");check(m.explosionValue()==(type==1?10:type==2?16:8)&&m.clusterCount()==(type==3?100:0)&&m.fireRadius()==(type==4?20:0)&&m.poisonRadius()==(type==5?30:0)&&m.gasCloud()==(type==6?100:0),"source two modifier cells exact additive effects");}multi.setCustomName("multi-disk");var multiFresh=new BombMultiBlockEntity(pos,multi.getBlockState());multiFresh.load(multi.saveWithoutMetadata());check(multiFresh.isLoaded()&&multiFresh.getStats().equals(multi.getStats())&&multiFresh.hasCustomName(),"multi source fresh disk stats andname");multi.getItems().setStackInSlot(0,ItemStack.EMPTY);check(!multi.isLoaded(),"multi missing TNT blocks detonation");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreForcefield")
    public static void noncoreForcefieldKeepsSourceUpgradesCooldownPowerDiskAndActualMenu(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(5,6,5));var host=new ForceFieldBlockEntity(pos,ModBlocks.MACHINE_FORCEFIELD.get().defaultBlockState());host.setLevel(level);var seed=host.saveWithoutMetadata();seed.putInt("health",50);seed.putInt("cooldown",2);host.load(seed);host.getItems().setStackInSlot(1,new ItemStack(ModItems.UPGRADE_RADIUS.get(),2));host.getItems().setStackInSlot(2,new ItemStack(ModItems.UPGRADE_HEALTH.get(),3));host.setPower(10000);host.handleLegacyButton(null,0,0);ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(1,host.getCooldown(),"source cooldown decrements before active shield");equal(50,host.getHealth(),"source cooldown prevents regeneration");equal(10000,host.getPower(),"cooldown shield has no active cost");equal(250,host.getMaxHealth(),"source stacked health upgrades3");equal(48,(long)host.getRadius(),"source stacked radius upgrades2");ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getCooldown(),"source cooldown reaches0");equal(7250,host.getPower(),"source exact base1000+2*500+3*250 shield debit");ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(52,host.getHealth(),"source integer maxHealth/100 regen");host.setPower(2749);ForceFieldBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getPower(),"source sub-cost remaining power discarded even blocked");host.handleLegacyButton(null,0,0);host.setPower(12345);var disk=host.saveWithoutMetadata();var fresh=new ForceFieldBlockEntity(pos,host.getBlockState());fresh.load(disk);equal(12345,fresh.getPower(),"source disk exact HE");equal(host.getHealth(),fresh.getHealth(),"source disk health");check(ItemStack.matches(host.getItems().getStackInSlot(1),fresh.getItems().getStackInSlot(1)),"source disk exact upgrade inventory");var client=new ForceFieldBlockEntity(pos,host.getBlockState());client.getItems().setStackInSlot(0,new ItemStack(Items.DIRT));client.handleUpdateTag(host.getUpdateTag());check(client.getItems().getStackInSlot(0).is(Items.DIRT),"shield snapshot never replaces physical inventory");var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var serverMenu=new com.hbm.ntm.menu.ForceFieldMenu(0,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.ForceFieldMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);equal(12345,clientMenu.getPower(),"shield actual DataSlot HE");equal(48,clientMenu.getRadius(),"shield actual DataSlot radius");equal(250,clientMenu.getMaxHealth(),"shield actual DataSlot health capacity");check(!clientMenu.isOn(),"shield actual DataSlot off control");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreTeleporter")
    public static void noncoreTeleporterKeepsTargetSentinelCostEntityTransferAndFreshRuntimeState(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(7,6,7));var target=pos.offset(3,1,3);var host=new TeleporterBlockEntity(pos,ModBlocks.MACHINE_TELEPORTER.get().defaultBlockState());host.setLevel(level);var entity=new net.minecraft.world.entity.item.ItemEntity(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,new ItemStack(Items.DIAMOND,3));entity.setYRot(37);entity.setXRot(13);host.setPower(TeleporterBlockEntity.MAX_POWER);check(!host.teleport(entity)&&host.getPower()==TeleporterBlockEntity.MAX_POWER,"source unset target sentinel blocks transfer");host.setTarget(target.getX(),target.getY(),target.getZ(),0);host.setPower(TeleporterBlockEntity.CONSUMPTION-1);check(!host.teleport(entity),"source underfunded transfer blocked");host.setPower(TeleporterBlockEntity.MAX_POWER);check(host.teleport(entity),"source same-dimension item transfer succeeds");equal(500000,host.getPower(),"source one-million HE exactly once");check(entity.getX()==target.getX()+.5&&entity.getY()==target.getY()+1.5&&entity.getZ()==target.getZ()+.5,"source precise target half-block destination");check(entity.getItem().getCount()==3&&entity.getYRot()==37&&entity.getXRot()==13,"source transfer retains cargo and orientation");var disk=host.saveWithoutMetadata();var fresh=new TeleporterBlockEntity(pos,host.getBlockState());fresh.load(disk);equal(500000,fresh.getPower(),"teleporter exact saved HE");check(fresh.hasTarget()&&fresh.getTargetX()==target.getX()&&fresh.getTargetY()==target.getY()&&fresh.getTargetZ()==target.getZ()&&fresh.getTargetDim()==0,"source all four target fields survive fresh disk");var client=new TeleporterBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());check(client.getPower()==500000&&client.getTargetY()==target.getY(),"teleporter runtime snapshot target and HE");var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(buffer);client.deserializeLegacyBufPacket(buffer);check(!buffer.isReadable()&&client.getTargetZ()==target.getZ(),"teleporter native runtime complete without base prefix");}finally{buffer.release();}check(!host.teleport(entity),"second entity cannot consume unavailable second million");entity.discard();helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreBombRuntime")
    public static void noncoreChargeAndBalefireKeepSourceDiskAndCompleteRuntimeCountdown(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(3,6,3));var player=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"noncore_bomb_sync"));player.moveTo(pos.getX(),pos.getY(),pos.getZ(),0,0);level.addNewPlayer(player);var failures=new ArrayList<String>();
        try {for(var block:List.of(ModBlocks.CHARGE_DYNAMITE.get(),ModBlocks.CHARGE_MINER.get(),ModBlocks.CHARGE_C4.get(),ModBlocks.CHARGE_SEMTEX.get())){var host=new LegacyChargeBlockEntity(pos,block.defaultBlockState());host.setLevel(level);host.setTimer(217);host.setStarted(true);var disk=host.saveWithoutMetadata();if(disk.contains("timer")||disk.contains("started"))failures.add(block+" source transient charge timer/start saved");var fresh=new LegacyChargeBlockEntity(pos,block.defaultBlockState());fresh.load(disk);if(fresh.getTimer()!=0||fresh.isStarted())failures.add(block+" charge disk reactivates source transient state");var client=new LegacyChargeBlockEntity(pos,block.defaultBlockState());client.handleUpdateTag(host.getUpdateTag());if(client.getTimer()!=217||!client.isStarted())failures.add(block+" initial snapshot drops charge countdown");var sync=host.getLegacyNetworkPackNtSyncState(host);sync.reset();LegacyChargeBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(216,host.getTimer(),"source started charge ticks exactly once");if(!sync.hasPayload())failures.add(block+" source ticker missing countdown send");}
            var host=new BalefireBombBlockEntity(pos,ModBlocks.NUKE_FSTBMB.get().defaultBlockState());host.setLevel(level);host.getItems().setStackInSlot(0,new ItemStack(ModItems.legacyItem("egg_balefire").get()));host.getItems().setStackInSlot(1,new ItemStack(ModItems.legacyItem("battery_spark").get()));host.handleLegacyButton(null,11,BalefireBombBlockEntity.CONTROL_TIMER_SECONDS);host.handleLegacyButton(null,0,BalefireBombBlockEntity.CONTROL_START);BalefireBombBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(219,host.getTimer(),"source balefire one loaded tick");var disk=host.saveWithoutMetadata();var fresh=new BalefireBombBlockEntity(pos,host.getBlockState());fresh.load(disk);check(fresh.isStarted()&&fresh.getTimer()==219&&fresh.isLoaded(),"source balefire saved inventory/timer/start exact");var client=new BalefireBombBlockEntity(pos,host.getBlockState());client.getItems().setStackInSlot(0,new ItemStack(Items.DIRT));client.handleUpdateTag(host.getUpdateTag());if(client.getTimer()!=219||!client.isStarted()||!client.isLoadedSynced())failures.add("balefire initial countdown/loaded snapshot missing");check(client.getItems().getStackInSlot(0).is(Items.DIRT),"balefire state snapshot cannot overwrite menu inventory");var serverMenu=new com.hbm.ntm.menu.BalefireBombMenu(0,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.BalefireBombMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);equal(219,clientMenu.getTimer(),"balefire actual menu timer words");host.getItems().setStackInSlot(1,ItemStack.EMPTY);BalefireBombBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(!host.isStarted()&&host.getTimer()==219,"source missing battery disarms without advancing timer");
        }finally{level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}check(failures.isEmpty(),"source noncore countdown: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicDroneStationaryAndActive")
    public static void dronePatrolStationaryThresholdAndFourRequestHostsKeepRedstoneCadenceAndLeaseRetirement(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(8,5,8));long time=level.getGameTime();level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,ModBlocks.DRONE_WAYPOINT.get().defaultBlockState(),Block.UPDATE_ALL);var waypoint=(DroneWaypointBlockEntity)level.getBlockEntity(pos);var target=pos.offset(3,4,5);waypoint.setNextDroneTarget(target);var drone=new com.hbm.ntm.entity.item.DeliveryDroneEntity(com.hbm.ntm.registry.ModEntityTypes.DELIVERY_DRONE.get(),level);var point=waypoint.dronePoint();drone.moveTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);level.addFreshEntity(drone);
        try{drone.setTarget(50,50,50);drone.setDeltaMovement(.05,0,0);DroneWaypointBlockEntity.tick(level,pos,waypoint.getBlockState(),waypoint);equal(50,(long)drone.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getDouble("tX"),"source patrol speed exactly.05 is not docked");drone.setDeltaMovement(.049,0,0);DroneWaypointBlockEntity.tick(level,pos,waypoint.getBlockState(),waypoint);var state=drone.saveWithoutId(new net.minecraft.nbt.CompoundTag());check(state.getDouble("tX")==target.getX()+.5&&state.getDouble("tY")==target.getY()&&state.getDouble("tZ")==target.getZ()+.5,"source stationary patrol redirects to exact linked target");}finally{drone.discard();level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}
        var network=com.hbm.ntm.drone.DroneLogisticsNetwork.forLevel(level);int index=0;try{for(var block:List.of(ModBlocks.DRONE_DOCK.get(),ModBlocks.DRONE_CRATE_PROVIDER.get(),ModBlocks.DRONE_CRATE_REQUESTER.get(),ModBlocks.DRONE_WAYPOINT_REQUEST.get())){var hostPos=helper.absolutePos(new BlockPos(137700+index++*16,200,123000));level.getChunkAt(hostPos);level.setBlock(hostPos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(hostPos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(hostPos);var nodePos=host instanceof DroneRequestWaypointBlockEntity?hostPos.above(5):hostPos.above();((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(20);if(host instanceof DroneLogisticsBlockEntity logistics)DroneLogisticsBlockEntity.tick(level,logistics);else DroneRequestWaypointBlockEntity.tick(level,hostPos,host.getBlockState(),(DroneRequestWaypointBlockEntity)host);check(network.node(nodePos)!=null&&network.node(nodePos).active(),"source request host20tick publishes active node "+block);level.setBlock(hostPos.east(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(40);if(host instanceof DroneLogisticsBlockEntity logistics)DroneLogisticsBlockEntity.tick(level,logistics);else DroneRequestWaypointBlockEntity.tick(level,hostPos,host.getBlockState(),(DroneRequestWaypointBlockEntity)host);check(!network.node(nodePos).active(),"source redstone disables request announcement without inventing inventory lock");level.removeBlock(hostPos,false);level.removeBlock(hostPos.east(),false);level.removeBlock(hostPos.below(),false);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(81);com.hbm.ntm.drone.DroneLogisticsNetwork.tickLeaseExpiry(level);check(network.node(nodePos)==null,"source absent request host lease retires after two game seconds");}}finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicChargerAndCrystalSupport")
    public static void chargerKeepsSourceFiftyBlockBinaryRangeTransientDiskAndCrystallizerFauxLadder(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(2,5,2));var player=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"charger_range_io"));player.moveTo(pos.getX()+30,pos.getY(),pos.getZ(),0,0);level.addNewPlayer(player);
        try{var host=new ChargerBlockEntity(pos,ModBlocks.CHARGER.get().defaultBlockState());host.setLevel(level);var runtime=host.getClientSyncTag();runtime.putInt("usingTicks",17);runtime.putInt("lastUsingTicks",16);runtime.putInt("delay",7);host.handleClientSyncTag(runtime);var disk=host.saveWithoutMetadata();for(var key:List.of("Energy","usingTicks","lastUsingTicks","delay"))check(!disk.contains(key),"source charger has no saved charge or animation "+key);var fresh=new ChargerBlockEntity(pos,host.getBlockState());fresh.load(disk);equal(0,fresh.getUsingTicks(),"source charger disk restarts deployment");var client=new ChargerBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());equal(17,client.getUsingTicks(),"charger runtime deployment snapshot retained");var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{buffer.writeLong(712345);buffer.writeBoolean(true);client.deserializeLegacyBufPacket(buffer);client.serializeLegacyBufPacket(buffer);equal(712345,buffer.readLong(),"source charger binary exact nearby-demand long");check(buffer.readBoolean()&&!buffer.isReadable(),"source charger binary particles without invented loaded prefix");}finally{buffer.release();}var sync=host.getLegacyNetworkPackNtSyncState(host);sync.reset();ChargerBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(sync.hasPayload(),"source charger real ticker sends to player30blocks away within50");
            var cent=new ProcessingMachineBlockEntity(pos,ModBlocks.MACHINE_CENTRIFUGE.get().defaultBlockState(),ProcessingMachineBlockEntity.Kind.CENTRIFUGE);cent.setLevel(level);var centSync=cent.getLegacyNetworkPackNtSyncState(cent);centSync.reset();ProcessingMachineBlockEntity.serverTick(level,pos,cent.getBlockState(),cent);check(centSync.hasPayload(),"source centrifuge50block runtime reaches30block player");var mixer=new MixerBlockEntity(pos,ModBlocks.MACHINE_MIXER.get().defaultBlockState());mixer.setLevel(level);var mixerSync=mixer.getLegacyNetworkPackNtSyncState(mixer);mixerSync.reset();MixerBlockEntity.serverTick(level,pos,mixer.getBlockState(),mixer);check(mixerSync.hasPayload(),"source mixer50block runtime reaches30block player");
            var state=ModBlocks.MACHINE_CRYSTALLIZER.get().defaultBlockState();var crystal=new ProcessingMachineBlockEntity(pos,state,ProcessingMachineBlockEntity.Kind.CRYSTALLIZER);crystal.setLevel(level);var side=state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING).getClockWise();player.moveTo(pos.getX()+.5+side.getStepX()*1.5,pos.getY()+2,pos.getZ()+.5+side.getStepZ()*1.5,0,0);com.hbm.ntm.player.HbmPlayerProperties.setOnLadder(player,false);ProcessingMachineBlockEntity.serverTick(level,pos,state,crystal);check(com.hbm.ntm.player.HbmPlayerProperties.isOnLadder(player),"source crystallizer exact side column marks faux ladder even idle");
        }finally{level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicTwoChemicalSavedMenus")
    public static void radiolysisAndElectrolyserKeepSavedSourceFieldsExactMenuWordsAndProtectedPageReset(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(137600,200,123000));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var radio=new RadiolysisBlockEntity(pos,ModBlocks.MACHINE_RADIOLYSIS.get().defaultBlockState());radio.setLevel(level);var radioSeed=radio.saveWithoutMetadata();radioSeed.putLong("power",712345);radioSeed.putInt("heat",71234);radio.load(radioSeed);radio.getInputTank().setTankType(HbmFluids.WATER);radio.getInputTank().setFill(371);radio.getOutputTank1().setTankType(HbmFluids.HYDROGEN);radio.getOutputTank1().setFill(51);radio.getOutputTank2().setTankType(HbmFluids.OXYGEN);radio.getOutputTank2().setFill(71);var marker=new ItemStack(Items.DIAMOND,3);marker.getOrCreateTag().putString("source","chemical-disk");radio.getItems().setStackInSlot(12,marker.copy());var radioFresh=new RadiolysisBlockEntity(pos,radio.getBlockState());radioFresh.load(radio.saveWithoutMetadata());equal(712345,radioFresh.getPower(),"source radiolysis disk HE");equal(71234,radioFresh.getHeat(),"source radiolysis disk heat");equal(371,radioFresh.getInputTank().getFill(),"source radiolysis disk input");check(ItemStack.matches(marker,radioFresh.getItems().getStackInSlot(12)),"source radiolysis disk exact item");var radioClient=new RadiolysisBlockEntity(pos,radio.getBlockState());radioClient.handleUpdateTag(radio.getUpdateTag());var radioServerMenu=new com.hbm.ntm.menu.RadiolysisMenu(0,player.getInventory(),radio);var radioClientMenu=new com.hbm.ntm.menu.RadiolysisMenu(1,player.getInventory(),radioClient);mirrorActualMenuData(radioServerMenu,radioClientMenu);equal(712345,radioClientMenu.getPower(),"radiolysis actual DataSlot HE");equal(71234,radioClientMenu.getHeat(),"radiolysis actual DataSlot heat above16bit");equal(371,radioClientMenu.getInputTank().fill(),"radiolysis actual DataSlot input");equal(51,radioClientMenu.getOutputTank1().fill(),"radiolysis actual DataSlot output1");equal(71,radioClientMenu.getOutputTank2().fill(),"radiolysis actual DataSlot output2");
        var electro=new ElectrolyserBlockEntity(pos,ModBlocks.MACHINE_ELECTROLYSER.get().defaultBlockState());electro.setLevel(level);var seed=electro.saveWithoutMetadata();seed.putLong("power",712345);seed.putInt("progressFluid",17);seed.putInt("progressOre",19);seed.putInt("processFluidTime",70001);seed.putInt("processOreTime",80003);seed.putInt("leftType",com.hbm.inventory.material.Mats.MAT_IRON.id);seed.putInt("leftAmount",171);seed.putInt("rightType",com.hbm.inventory.material.Mats.MAT_COPPER.id);seed.putInt("rightAmount",231);electro.load(seed);for(var tank:electro.getAllTanks())tank.setFill(71);electro.getItems().setStackInSlot(14,marker.copy());var fresh=new ElectrolyserBlockEntity(pos,electro.getBlockState());fresh.load(electro.saveWithoutMetadata());equal(712345,fresh.getPower(),"electrolyser source disk HE");equal(171,fresh.getLeftAmount(),"electrolyser source disk left material");equal(231,fresh.getRightAmount(),"electrolyser source disk right material");check(ItemStack.matches(marker,fresh.getItems().getStackInSlot(14)),"electrolyser source disk exact item");var client=new ElectrolyserBlockEntity(pos,electro.getBlockState());client.handleUpdateTag(electro.getUpdateTag());var serverMenu=new com.hbm.ntm.menu.ElectrolyserMenu(0,player.getInventory(),electro);var clientMenu=new com.hbm.ntm.menu.ElectrolyserMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);equal(712345,clientMenu.getPower(),"electrolyser actual DataSlot HE");equal(17,clientMenu.getFluidProgressHeight(70001),"electrolyser actual DataSlot fluid progress/duration");equal(19,clientMenu.getOreProgressHeight(80003),"electrolyser actual DataSlot ore progress/duration");equal(171,clientMenu.getLeftAmount(),"electrolyser actual DataSlot left material");equal(231,clientMenu.getRightAmount(),"electrolyser actual DataSlot right material");electro.handleLegacyButton(null,0,ElectrolyserBlockEntity.CONTROL_METAL_MODE);equal(1,electro.getLastSelectedGui(),"protected modern metal page selection");for(int i=0;i<3;i++)check(electro.getAllTanks().get(i).getFill()==0&&electro.getAllTanks().get(i).getTankType()==HbmFluids.NONE,"user-required modern page switch clears three fluid buffers");equal(71,electro.getNitricTank().getFill(),"protected page reset retains nitric reagent");equal(171,electro.getLeftAmount(),"protected page reset retains molten material");electro.handleLegacyButton(null,0,ElectrolyserBlockEntity.CONTROL_FLUID_MODE);equal(0,electro.getLastSelectedGui(),"protected fluid page selection");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicProductionRealMenuFields")
    public static void sevenProductionMenuFamiliesKeepSourceFieldsControlsAndActualShortDataSlotMirrors(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(137500,200,123000));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
        for(var block:List.of(ModBlocks.MACHINE_CENTRIFUGE.get(),ModBlocks.MACHINE_CRYSTALLIZER.get())){var host=(ProcessingMachineBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,block.defaultBlockState());host.setLevel(level);var state=host.getClientSyncTag();state.putLong("power",71234);state.putInt("progress",17);state.putInt("duration",101);state.putBoolean("isOn",true);host.handleClientSyncTag(state);var client=(ProcessingMachineBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var serverMenu=new com.hbm.ntm.menu.ProcessingMachineMenu(0,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.ProcessingMachineMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);equal(71234,clientMenu.getPower(),"both processing families actual DataSlot HE");equal(17,clientMenu.getProgressWidth(host.getDuration()),"both processing families actual DataSlot progress/duration");check(clientMenu.isOn()&&client.getProgress()==17,"both processing initial snapshot active/progress");}
        var shred=new ShredderBlockEntity(pos,ModBlocks.MACHINE_SHREDDER.get().defaultBlockState());shred.setLevel(level);shred.setPower(7123);var shredClient=new ShredderBlockEntity(pos,shred.getBlockState());shredClient.handleUpdateTag(shred.getUpdateTag());var shredServerMenu=new com.hbm.ntm.menu.ShredderMenu(0,player.getInventory(),shred);var shredClientMenu=new com.hbm.ntm.menu.ShredderMenu(1,player.getInventory(),shredClient);mirrorActualMenuData(shredServerMenu,shredClientMenu);equal(7123,shredClientMenu.getPower(),"shred source snapshot and actual DataSlot HE");
        var microwave=new MicrowaveBlockEntity(pos,ModBlocks.MACHINE_MICROWAVE.get().defaultBlockState());microwave.setLevel(level);for(int i=0;i<8;i++)microwave.handleLegacyButton(null,0,MicrowaveBlockEntity.CONTROL_SPEED_UP);equal(5,microwave.getSpeed(),"source microwave clamps maximum speed5");for(int i=0;i<8;i++)microwave.handleLegacyButton(null,0,MicrowaveBlockEntity.CONTROL_SPEED_DOWN);equal(0,microwave.getSpeed(),"source microwave clamps minimum speed0");var microState=microwave.getClientSyncTag();microState.putLong("power",41234);microState.putInt("cookTime",217);microState.putInt("speed",3);microwave.handleClientSyncTag(microState);var microClient=new MicrowaveBlockEntity(pos,microwave.getBlockState());microClient.handleUpdateTag(microwave.getUpdateTag());var microServerMenu=new com.hbm.ntm.menu.MicrowaveMenu(0,player.getInventory(),microwave);var microClientMenu=new com.hbm.ntm.menu.MicrowaveMenu(1,player.getInventory(),microClient);mirrorActualMenuData(microServerMenu,microClientMenu);equal(41234,microClientMenu.getPower(),"microwave actual DataSlot HE");equal(217,microClientMenu.getProgressWidth(300),"microwave actual DataSlot cook time");equal(3,microClientMenu.getSpeed(),"microwave actual DataSlot speed");
        var chamber=new ExposureChamberBlockEntity(pos,ModBlocks.MACHINE_EXPOSURE_CHAMBER.get().defaultBlockState());chamber.setLevel(level);chamber.getItems().setStackInSlot(6,new ItemStack(ModItems.UPGRADE_SPEED_3.get()));chamber.getItems().setStackInSlot(7,new ItemStack(ModItems.UPGRADE_POWER_3.get()));ExposureChamberBlockEntity.serverTick(level,pos,chamber.getBlockState(),chamber);equal(100,chamber.getProcessTime(),"source exposure integer speed/power duration");equal(5000,chamber.getConsumption(),"source exposure integer speed/power cost");chamber.getItems().setStackInSlot(7,new ItemStack(ModItems.UPGRADE_OVERDRIVE_3.get()));ExposureChamberBlockEntity.serverTick(level,pos,chamber.getBlockState(),chamber);equal(12,chamber.getProcessTime(),"source exposure live overdrive integer duration");equal(140000,chamber.getConsumption(),"source exposure live overdrive cost");var chamberState=chamber.getClientSyncTag();chamberState.putInt("progress",7);chamberState.putInt("savedParticles",7);chamber.handleClientSyncTag(chamberState);chamber.setPower(712345);var chamberClient=new ExposureChamberBlockEntity(pos,chamber.getBlockState());chamberClient.handleUpdateTag(chamber.getUpdateTag());var chamberServerMenu=new com.hbm.ntm.menu.ExposureChamberMenu(0,player.getInventory(),chamber);var chamberClientMenu=new com.hbm.ntm.menu.ExposureChamberMenu(1,player.getInventory(),chamberClient);mirrorActualMenuData(chamberServerMenu,chamberClientMenu);equal(712345,chamberClientMenu.getPower(),"exposure actual DataSlot HE");equal(140000,chamberClientMenu.getConsumption(),"exposure actual DataSlot consumption above16bit");equal(7,chamberClientMenu.getSavedParticles(),"exposure actual DataSlot source particle cache");equal(7,chamberClientMenu.getProgressWidth(13),"exposure actual DataSlot progress/duration");
        var ammo=new AmmoPressBlockEntity(pos,ModBlocks.MACHINE_AMMO_PRESS.get().defaultBlockState());ammo.setLevel(level);var ammoState=ammo.getClientSyncTag();ammoState.putInt("recipe",2);ammoState.putInt("playAnimation",7);ammo.handleClientSyncTag(ammoState);var ammoClient=new AmmoPressBlockEntity(pos,ammo.getBlockState());ammoClient.handleUpdateTag(ammo.getUpdateTag());var ammoServerMenu=new com.hbm.ntm.menu.AmmoPressMenu(0,player.getInventory(),ammo);var ammoMenu=new com.hbm.ntm.menu.AmmoPressMenu(1,player.getInventory(),ammoClient);mirrorActualMenuData(ammoServerMenu,ammoMenu);equal(2,ammoMenu.getSelectedRecipeIndex(),"ammo snapshot reaches actual selected-recipe getter");equal(7,ammoClient.getClientSyncTag().getInt("playAnimation"),"ammo snapshot retains animation countdown");
        var fel=new FelBlockEntity(pos,ModBlocks.MACHINE_FEL.get().defaultBlockState());fel.setLevel(level);fel.handleLegacyButton(null,0,FelBlockEntity.CONTROL_POWER);check(fel.getClientSyncTag().getBoolean("isOn"),"FEL source real power toggle on");fel.handleLegacyButton(null,0,FelBlockEntity.CONTROL_POWER);check(!fel.getClientSyncTag().getBoolean("isOn"),"FEL source real power toggle off");var felState=fel.getClientSyncTag();felState.putLong("power",712345);felState.putString("mode","VISIBLE");felState.putBoolean("isOn",true);felState.putBoolean("valid",true);felState.putInt("distance",17);fel.handleClientSyncTag(felState);var felFresh=new FelBlockEntity(pos,fel.getBlockState());felFresh.load(fel.saveWithoutMetadata());var felClient=new FelBlockEntity(pos,fel.getBlockState());felClient.handleUpdateTag(fel.getUpdateTag());var felServerMenu=new com.hbm.ntm.menu.FelMenu(0,player.getInventory(),fel);var felClientMenu=new com.hbm.ntm.menu.FelMenu(1,player.getInventory(),felClient);mirrorActualMenuData(felServerMenu,felClientMenu);equal(712345,felClientMenu.getPower(),"FEL actual DataSlot HE");check(felClientMenu.isOn()&&felClientMenu.isMissingValidSilex()&&felClientMenu.getModeOrdinal()==com.hbm.ntm.item.LaserWavelength.VISIBLE.ordinal(),"FEL snapshot and DataSlots source controls/mode/valid");equal(17,felFresh.getClientSyncTag().getInt("distance"),"source FEL disk last distance");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicGasCentFinite")
    public static void gasCentrifugeKeepsSourceUnderfundedCycleHighSpeedAndCascadeRemainderBranches(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(137400,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var failures=new ArrayList<String>();long time=level.getGameTime();((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(11);
        try{for(int scenario=0;scenario<6;scenario++){var host=new GasCentBlockEntity(pos,ModBlocks.MACHINE_GASCENT.get().defaultBlockState());host.setLevel(level);var type=scenario>=4?GasCentBlockEntity.PseudoFluidType.HEUF6:GasCentBlockEntity.PseudoFluidType.NUF6;host.getInputPseudoTank().setTankType(type);host.getInputPseudoTank().setFill(type.getFluidConsumed());host.getOutputPseudoTank().setTankType(type.getOutputType());if(scenario==2)host.getOutputPseudoTank().setFill(host.getOutputPseudoTank().getMaxFill());if(scenario==3)for(int i=0;i<4;i++)host.getItems().setStackInSlot(i,new ItemStack(Items.BARRIER,64));if(scenario==5)host.getItems().setStackInSlot(6,new ItemStack(ModItems.UPGRADE_GC_SPEED.get()));var runtime=host.getClientSyncTag();runtime.putInt("progress",host.getProcessingSpeed()-1);host.handleClientSyncTag(runtime);host.setPower(scenario==0?199:scenario==5?300:200);GasCentBlockEntity.serverTick(level,pos,host.getBlockState(),host);boolean success=scenario==1||scenario==5;if(success){equal(0,host.getInputPseudoTank().getFill(),"source gas exact pseudo input debit");equal(type.getFluidProduced(),host.getOutputPseudoTank().getFill(),"source gas exact pseudo output");equal(0,host.getPower(),"source gas exact200/300HE final tick");equal(type.createOutputs().get(0).getCount(),host.getItems().getStackInSlot(0).getCount(),"source gas exact first product");}else{if(host.getInputPseudoTank().getFill()!=type.getFluidConsumed()||host.getProgress()!=0)failures.add("source gas underfunded/full/highspeed branch consumes or completes scenario"+scenario);equal(scenario==0?0:200,host.getPower(),"source gas underfunded clamps0 but blocked gates retain HE");}}
            level.setBlock(pos,ModBlocks.MACHINE_GASCENT.get().defaultBlockState(),Block.UPDATE_ALL);var first=(GasCentBlockEntity)level.getBlockEntity(pos);var behind=pos.relative(first.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING).getOpposite());level.setBlock(behind,ModBlocks.MACHINE_GASCENT.get().defaultBlockState(),Block.UPDATE_ALL);var second=(GasCentBlockEntity)level.getBlockEntity(behind);first.getOutputPseudoTank().setFill(51);second.getInputPseudoTank().setFill(150);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(10);GasCentBlockEntity.serverTick(level,pos,first.getBlockState(),first);check(second.getInputPseudoTank().getTankType()==GasCentBlockEntity.PseudoFluidType.LEUF6&&second.getOutputPseudoTank().getTankType()==GasCentBlockEntity.PseudoFluidType.MEUF6,"source downstream stage type derived from actual predecessor");equal(51,second.getInputPseudoTank().getFill(),"source changing pseudo stage resets old incompatible fill before transfer");equal(0,first.getOutputPseudoTank().getFill(),"source cascade transfer debits once");level.removeBlock(behind,false);first.getInputPseudoTank().setTankType(GasCentBlockEntity.PseudoFluidType.LEUF6);first.getOutputPseudoTank().setTankType(GasCentBlockEntity.PseudoFluidType.MEUF6);first.getOutputPseudoTank().setFill(600);GasCentBlockEntity.serverTick(level,pos,first.getBlockState(),first);equal(0,first.getOutputPseudoTank().getFill(),"source terminal LEUF6 stage converts600 remainder");equal(6,first.getItems().getStackInSlot(0).getCount(),"source terminal stage six fuel nuggets");equal(1,first.getItems().getStackInSlot(1).getCount(),"source terminal stage one fluorite");level.removeBlock(pos,false);
        }finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);}check(failures.isEmpty(),"source gas finite cycles: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicAmmoMixerCycles")
    public static void ammoPressAndMixerKeepFiniteSelectionFullRecoveryExactResourcesAndLiveUpgrades(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var inputs=new com.hbm.ntm.recipe.HbmIngredient[9];inputs[0]=com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1);var product=new ItemStack(Items.DIAMOND,2);product.setDamageValue(5);var ammoRecipe=new com.hbm.ntm.recipe.AmmoPressRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_ammo"),inputs,product,-100);var mixRecipe=new com.hbm.ntm.recipe.MixerRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_mix"),new HbmFluidStack(HbmFluids.STEAM,13),java.util.Optional.of(new HbmFluidStack(HbmFluids.WATER,7)),java.util.Optional.of(new HbmFluidStack(HbmFluids.OIL,11)),java.util.Optional.of(com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1)),2,-100);manager.replaceRecipes(List.of(ammoRecipe,mixRecipe));var pos=helper.absolutePos(new BlockPos(137300,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
        try {var ammo=new AmmoPressBlockEntity(pos,ModBlocks.MACHINE_AMMO_PRESS.get().defaultBlockState());ammo.setLevel(level);ammo.handleClientControl(null,AmmoPressBlockEntity.selectionControlTag(0));equal(0,ammo.getSelectedRecipeIndex(),"source selected recipe input");ammo.handleClientControl(null,AmmoPressBlockEntity.selectionControlTag(0));equal(-1,ammo.getSelectedRecipeIndex(),"source same recipe control deselects");ammo.handleClientControl(null,AmmoPressBlockEntity.selectionControlTag(0));ammo.getItems().setStackInSlot(0,new ItemStack(Items.BARRIER,5));var existing=product.copyWithCount(63);existing.getOrCreateTag().putString("ordinary","keep");ammo.getItems().setStackInSlot(9,existing);AmmoPressBlockEntity.serverTick(level,pos,ammo.getBlockState(),ammo);equal(5,ammo.getItems().getStackInSlot(0).getCount(),"ammo output lacking whole batch blocks feed");existing.setCount(62);AmmoPressBlockEntity.serverTick(level,pos,ammo.getBlockState(),ammo);equal(4,ammo.getItems().getStackInSlot(0).getCount(),"source instant press stops exactly at output64");equal(64,ammo.getItems().getStackInSlot(9).getCount(),"source instant press adds whole batch2");check("keep".equals(ammo.getItems().getStackInSlot(9).getTag().getString("ordinary")),"ammo source metadata merge retains ordinary NBT");ammo.getItems().setStackInSlot(9,ItemStack.EMPTY);AmmoPressBlockEntity.serverTick(level,pos,ammo.getBlockState(),ammo);equal(8,ammo.getItems().getStackInSlot(9).getCount(),"source press loops all four remaining batches same tick");check(ammo.getItems().getStackInSlot(0).isEmpty(),"source press exact complete feed ownership");
            var mix=new MixerBlockEntity(pos,ModBlocks.MACHINE_MIXER.get().defaultBlockState());mix.setLevel(level);mix.getOutputTank().setTankType(HbmFluids.STEAM);mix.getOutputTank().setFill(mix.getOutputTank().getMaxFill());mix.getInputTank1().setTankType(HbmFluids.WATER);mix.getInputTank1().setFill(28);mix.getInputTank2().setTankType(HbmFluids.OIL);mix.getInputTank2().setFill(44);mix.getItems().setStackInSlot(1,new ItemStack(Items.BARRIER,4));mix.setPower(10000);MixerBlockEntity.serverTick(level,pos,mix.getBlockState(),mix);equal(10000,mix.getPower(),"source full mixer product no HE");equal(28,mix.getInputTank1().getFill(),"source full mixer product no input debit");mix.getOutputTank().setFill(0);for(int i=0;i<2;i++)MixerBlockEntity.serverTick(level,pos,mix.getBlockState(),mix);equal(9900,mix.getPower(),"source mixer2ticks times50HE");equal(21,mix.getInputTank1().getFill(),"source mixer7water");equal(33,mix.getInputTank2().getFill(),"source mixer11oil");equal(13,mix.getOutputTank().getFill(),"source mixer13steam");equal(3,mix.getItems().getStackInSlot(1).getCount(),"source mixer one solid");mix.getItems().setStackInSlot(3,new ItemStack(ModItems.UPGRADE_SPEED_3.get()));mix.getItems().setStackInSlot(4,new ItemStack(ModItems.UPGRADE_POWER_3.get()));MixerBlockEntity.serverTick(level,pos,mix.getBlockState(),mix);equal(125,mix.getConsumption(),"source mixer speed+power consumption formula");equal(1,mix.getProcessTime(),"source mixer speed integer duration");mix.getItems().setStackInSlot(4,new ItemStack(ModItems.UPGRADE_OVERDRIVE_1.get()));MixerBlockEntity.serverTick(level,pos,mix.getBlockState(),mix);equal(2000,mix.getConsumption(),"source mixer live overdrive multiplier");var switchState=mix.getClientSyncTag();switchState.putInt("progress",17);switchState.putInt("processTime",100);mix.handleClientSyncTag(switchState);mix.handleLegacyButton(null,0,MixerBlockEntity.CONTROL_NEXT_RECIPE);equal(17,mix.getProgress(),"source mixer recipe control preserves accumulated progress");check(mix.getSelectedRecipe(level)==mixRecipe,"source mixer one recipe index wraps back to compatible output");
        }finally{manager.replaceRecipes(original);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicChemicalSnapshots")
    public static void gasCentSilexAndCyclotronSeparateSourceDiskFromCompleteInitialAndBinaryState(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(137200,200,123000));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var failures=new ArrayList<String>();
        var gas=new GasCentBlockEntity(pos,ModBlocks.MACHINE_GASCENT.get().defaultBlockState());gas.setLevel(level);var gasRuntime=gas.getClientSyncTag();gasRuntime.putBoolean("isProgressing",true);gasRuntime.putInt("progress",17);gas.handleClientSyncTag(gasRuntime);gas.setPower(712345);gas.getInputPseudoTank().setFill(371);gas.getOutputPseudoTank().setFill(51);var gasDisk=gas.saveWithoutMetadata();if(gasDisk.contains("isProgressing"))failures.add("gas centrifuge persists source transient active flag");var gasFresh=new GasCentBlockEntity(pos,gas.getBlockState());gasFresh.load(gasDisk);if(gasFresh.isProgressing())failures.add("gas centrifuge fresh disk resurrects active flag");equal(17,gasFresh.getProgress(),"gas source short progress persists");equal(371,gasFresh.getInputPseudoTank().getFill(),"gas source pseudo input persists");equal(51,gasFresh.getOutputPseudoTank().getFill(),"gas source pseudo output persists");var gasClient=new GasCentBlockEntity(pos,gas.getBlockState());gasClient.handleUpdateTag(gas.getUpdateTag());check(gasClient.isProgressing()&&gasClient.getProgress()==17,"gas runtime active/progress retained");
        var silex=new SilexBlockEntity(pos,ModBlocks.MACHINE_SILEX.get().defaultBlockState());silex.setLevel(level);var source=new ItemStack(Items.DIAMOND);source.setDamageValue(7);var silexSeed=silex.saveWithoutMetadata();silexSeed.putInt("fill",777);silexSeed.putInt("recipeIndex",2);silexSeed.putString("mode","VISIBLE");silexSeed.put("currentStack",source.save(new net.minecraft.nbt.CompoundTag()));silex.load(silexSeed);silex.getTank().setFill(371);var silexFresh=new SilexBlockEntity(pos,silex.getBlockState());silexFresh.load(silex.saveWithoutMetadata());check(silexFresh.getCurrentFill()==777&&ItemStack.matches(source,silexFresh.getCurrentStack()),"source SILEX current material/damage persists");var silexClient=new SilexBlockEntity(pos,silex.getBlockState());silexClient.getItems().setStackInSlot(0,new ItemStack(Items.DIRT));silexClient.handleUpdateTag(silex.getUpdateTag());if(silexClient.getCurrentFill()!=777||silexClient.getMode()!=com.hbm.ntm.item.LaserWavelength.VISIBLE||!ItemStack.matches(source,silexClient.getCurrentStack()))failures.add("SILEX initial runtime snapshot omits current material/fill/wavelength");check(silexClient.getItems().getStackInSlot(0).is(Items.DIRT),"SILEX snapshot must not replace menu inventory");var silexServerMenu=new com.hbm.ntm.menu.SilexMenu(0,player.getInventory(),silex);var silexClientMenu=new com.hbm.ntm.menu.SilexMenu(1,player.getInventory(),silexClient);mirrorActualMenuData(silexServerMenu,silexClientMenu);equal(777,silexClientMenu.getCurrentFill(),"SILEX actual DataSlot current fill");equal(371,silexClientMenu.getTank().fill(),"SILEX actual DataSlot tank");if(silexClientMenu.getModeOrdinal()!=com.hbm.ntm.item.LaserWavelength.VISIBLE.ordinal())failures.add("SILEX packet wavelength does not reach actual menu getter");
        var cyclotron=new CyclotronBlockEntity(pos,ModBlocks.MACHINE_CYCLOTRON.get().defaultBlockState());cyclotron.setLevel(level);var cycloSeed=cyclotron.saveWithoutMetadata();cycloSeed.putLong("power",712345);cycloSeed.putInt("progress",17);cycloSeed.putByte("plugs",(byte)3);cyclotron.load(cycloSeed);cyclotron.water().setFill(371);var cycloFresh=new CyclotronBlockEntity(pos,cyclotron.getBlockState());cycloFresh.load(cyclotron.saveWithoutMetadata());equal(712345,cycloFresh.getPower(),"cyclotron source disk HE");equal(17,cycloFresh.getProgress(),"cyclotron source disk progress");equal(3,cycloFresh.getPlugs(),"cyclotron source disk plugs");var cycloClient=new CyclotronBlockEntity(pos,cyclotron.getBlockState());cycloClient.handleUpdateTag(cyclotron.getUpdateTag());if(cycloClient.getPower()!=712345||cycloClient.getProgress()!=17||cycloClient.getPlugs()!=3)failures.add("cyclotron initial runtime snapshot omits power/progress/plugs");
        for(var pair:List.of(new BlockEntity[]{gas,gasClient},new BlockEntity[]{silex,silexClient},new BlockEntity[]{cyclotron,cycloClient})){var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{try{pair[0].getClass().getMethod("serializeLegacyBufPacket",net.minecraft.network.FriendlyByteBuf.class).invoke(pair[0],data);pair[1].getClass().getMethod("deserializeLegacyBufPacket",net.minecraft.network.FriendlyByteBuf.class).invoke(pair[1],data);}catch(ReflectiveOperationException e){throw new AssertionError(e);}check(!data.isReadable(),"chemical binary consumes exact source fields");}finally{data.release();}}check(gasClient.isProgressing()&&silexClient.getCurrentFill()==777&&cycloClient.getPower()==712345&&cycloClient.getPlugs()==3,"three source complete binary paths retain independent state");
        gas.setPower(71234);var gasServerMenu=new com.hbm.ntm.menu.GasCentMenu(0,player.getInventory(),gas);var gasClientMenu=new com.hbm.ntm.menu.GasCentMenu(1,player.getInventory(),gasClient);mirrorActualMenuData(gasServerMenu,gasClientMenu);equal(71234,gasClientMenu.getPower(),"gas actual DataSlot HE");equal(17,gasClientMenu.getProgressWidth(150),"gas actual DataSlot progress");check(gasClientMenu.isProgressing(),"gas actual DataSlot active");equal(371,gasClientMenu.getInputTank().fill(),"gas actual DataSlot pseudo input");equal(51,gasClientMenu.getOutputTank().fill(),"gas actual DataSlot pseudo output");check(gasClientMenu.getInputTank().type()==GasCentBlockEntity.PseudoFluidType.NUF6&&gasClientMenu.getOutputTank().type()==GasCentBlockEntity.PseudoFluidType.LEUF6,"gas actual DataSlot pseudo types");cyclotron.setPlug(-1);cyclotron.setPlug(4);equal(3,cyclotron.getPlugs(),"source plug indices outside0..3 ignored");cyclotron.setPlug(2);cyclotron.setPlug(3);cyclotron.setPlug(3);equal(15,cyclotron.getPlugs(),"source plug bitmask sets once and keeps prior bits");var cycloServerMenu=new com.hbm.ntm.menu.CyclotronMenu(0,player.getInventory(),cyclotron);var cycloClientMenu=new com.hbm.ntm.menu.CyclotronMenu(1,player.getInventory(),cycloClient);mirrorActualMenuData(cycloServerMenu,cycloClientMenu);equal(712345,cycloClientMenu.getPower(),"cyclotron actual DataSlot HE");equal(17,cycloClientMenu.getProgressWidth(CyclotronBlockEntity.DURATION),"cyclotron actual DataSlot progress");check(cycloClientMenu.hasAllPlugs(),"cyclotron actual DataSlot all plugs");equal(371,cycloClientMenu.getWaterTank().fill(),"cyclotron actual DataSlot water");
        check(failures.isEmpty(),"source chemical disk/initial runtime: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicCyclotronAccounting")
    public static void cyclotronCyclesKeepSourceMetadataThreeLaneAccountingAndUpgradeGates(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var output=new ItemStack(Items.DIAMOND,3);output.setDamageValue(5);var recipe=new com.hbm.ntm.recipe.CyclotronRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_cyclotron_meta"),com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),output,7,-100);manager.replaceRecipes(List.of(recipe));var pos=helper.absolutePos(new BlockPos(137000,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var failures=new ArrayList<String>();
        try {for(int scenario=0;scenario<6;scenario++){var host=new CyclotronBlockEntity(pos,ModBlocks.MACHINE_CYCLOTRON.get().defaultBlockState());host.setLevel(level);var disk=host.saveWithoutMetadata();disk.putInt("progress",CyclotronBlockEntity.DURATION-1);disk.putLong("power",scenario==2?CyclotronBlockEntity.BASE_CONSUMPTION-1:CyclotronBlockEntity.BASE_CONSUMPTION);host.load(disk);host.water().setFill(scenario==3?499:500);host.spentSteam().setFill(scenario==4?host.spentSteam().getMaxFill():0);host.getItems().setStackInSlot(0,new ItemStack(Items.BARRIER,2));host.getItems().setStackInSlot(3,new ItemStack(Items.DIRT,2));var existing=output.copyWithCount(scenario==5?64:1);existing.setDamageValue(scenario==0?6:5);existing.getOrCreateTag().putString("ordinary","keep");host.getItems().setStackInSlot(6,existing.copy());CyclotronBlockEntity.serverTick(level,pos,host.getBlockState(),host);boolean blocked=scenario!=1;if(blocked){if(host.getItems().getStackInSlot(0).getCount()!=2||host.getPower()!=(scenario==2?CyclotronBlockEntity.BASE_CONSUMPTION-1:CyclotronBlockEntity.BASE_CONSUMPTION))failures.add("source cyclotron blocks before resources scenario"+scenario);}else{equal(1,host.getItems().getStackInSlot(0).getCount(),"cyclotron one particle debit");equal(1,host.getItems().getStackInSlot(3).getCount(),"cyclotron one target debit");equal(2,host.getItems().getStackInSlot(6).getCount(),"source occupied branch grows1 even recipe output3");check("keep".equals(host.getItems().getStackInSlot(6).getTag().getString("ordinary")),"source cyclotron merge retains ordinary NBT");equal(0,host.getPower(),"source cyclotron1m HE");equal(0,host.water().getFill(),"source cyclotron500water");equal(500,host.spentSteam().getFill(),"source cyclotron500spentsteam");equal(7,host.amat().getFill(),"source cyclotron7amat");}}
            var host=new CyclotronBlockEntity(pos,ModBlocks.MACHINE_CYCLOTRON.get().defaultBlockState());host.setLevel(level);host.getItems().setStackInSlot(10,new ItemStack(ModItems.UPGRADE_SPEED_3.get()));host.getItems().setStackInSlot(11,new ItemStack(ModItems.UPGRADE_EFFECT_3.get()));equal(4,host.getSpeed(),"source cyclotron speed upgrade");equal(500,host.getCoolantConsumption(),"source cyclotron coolant integer order then speed");host.getItems().setStackInSlot(10,new ItemStack(ModItems.UPGRADE_POWER_3.get()));equal(700000,host.getConsumption(),"source cyclotron power upgrade");equal(125,host.getCoolantConsumption(),"source cyclotron effect without speed");
        }finally{manager.replaceRecipes(original);}check(failures.isEmpty(),"source cyclotron finite metadata/accounting: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "processingFixedBatchSlots")
    public static void processingBatchesKeepInputCountsFixedOutputSlotsAndCrystalPressure(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var centrifuge = com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CENTRIFUGE;
        var crystal = com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CRYSTALLIZER;
        var batch = centrifuge.serializer().fromJson(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "io_fixed_batch"),
                com.google.gson.JsonParser.parseString("""
                        {"input":{"ingredient":{"item":"minecraft:iron_ingot"},"count":2},
                         "outputs":[{"item":"minecraft:dirt","chance":0},
                                    {"item":"minecraft:gold_ingot","count":2},
                                    {"type":"one_of","entries":[{"item":"minecraft:stone","weight":0},
                                                                   {"item":"minecraft:emerald","weight":1,"count":2}]},
                                    {"item":"minecraft:diamond"}]}
                        """).getAsJsonObject());
        var acid = crystal.serializer().fromJson(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "io_crystal_pressure"),
                com.google.gson.JsonParser.parseString("""
                        {"input":{"ingredient":{"item":"minecraft:iron_ingot"},"count":2},
                         "fluid":{"fluid":"WATER","amount":7,"pressure":1},"duration":1,
                         "output":{"type":"one_of","entries":[{"item":"minecraft:emerald"},
                                                               {"item":"minecraft:diamond"}]}}
                        """).getAsJsonObject());
        var oversized = crystal.serializer().fromJson(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "io_crystal_oversized"),
                com.google.gson.JsonParser.parseString("""
                        {"input":{"ingredient":{"item":"minecraft:copper_ingot"}},
                         "fluid":{"fluid":"WATER","amount":7,"pressure":1},"duration":1,
                         "output":{"type":"one_of","entries":[{"item":"minecraft:stone","weight":1},
                                                               {"item":"minecraft:ender_pearl","count":17,"weight":1}]}}
                        """).getAsJsonObject());
        var pos = helper.absolutePos(new BlockPos(137150, 200, 123000));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
        try {
            manager.replaceRecipes(List.of(batch, acid, oversized));
            for (var block : List.of(ModBlocks.MACHINE_CENTRIFUGE.get(), ModBlocks.MACHINE_CRYSTALLIZER.get())) {
                var state = block.defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var host = (ProcessingMachineBlockEntity) level.getBlockEntity(pos);
                var items = host.getItems();
                var external = host.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.EAST).orElseThrow(AssertionError::new);
                Runnable tick = () -> ProcessingMachineBlockEntity.serverTick(level, pos, state, host);
                try {
                    var tank = host.getCrystallizerTank();
                    tank.setTankType(HbmFluids.WATER);
                    tank.withPressure(1).setFill(18);
                    host.setPower(100_000);
                    check(external.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "first single item accepted");
                    tick.run();
                    equal(0, host.getProgress(), "partial batch cannot start");
                    equal(1, items.getStackInSlot(0).getCount(), "partial input is retained");
                    equal(100_000, host.getPower(), "partial batch spends no power");
                    check(external.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "second single item accepted");
                    if (block == ModBlocks.MACHINE_CENTRIFUGE.get()) {
                        items.setStackInSlot(4, new ItemStack(Items.STONE));
                        tick.run();
                        equal(0, host.getProgress(), "a zero-weight representative cannot authorize a different product");
                        items.setStackInSlot(4, new ItemStack(Items.EMERALD, 63));
                        tick.run();
                        equal(0, host.getProgress(), "candidate quantity must fit its assigned slot");
                        equal(2, items.getStackInSlot(0).getCount(), "blocked batch spends no material");
                        var named = new ItemStack(Items.EMERALD, 62);
                        named.getOrCreateTag().putString("io_batch", "keep");
                        items.setStackInSlot(4, named.copy());
                        for (int i = 0; i < 200; i++) tick.run();
                        check(items.getStackInSlot(0).isEmpty(), "centrifuge spends both input items exactly once");
                        check(items.getStackInSlot(2).isEmpty() || items.getStackInSlot(2).is(Items.DIRT),
                                "a missed first product cannot shift later outputs");
                        check(ItemStack.matches(new ItemStack(Items.GOLD_INGOT, 2), items.getStackInSlot(3)),
                                "second result stays at slot 3");
                        check(ItemStack.matches(named.copyWithCount(64), items.getStackInSlot(4)),
                                "weighted choice merges into its own slot preserving existing metadata");
                        check(items.getStackInSlot(5).is(Items.DIAMOND), "fourth result stays at slot 5");
                        equal(100_000 - 199 * 200, host.getPower(), "one complete centrifuge power debit");
                    } else {
                        tank.withPressure(0).setFill(18);
                        tick.run();
                        equal(0, host.getProgress(), "mismatched pressure blocks crystallization");
                        equal(18, tank.getFill(), "pressure mismatch preserves fluid");
                        tank.withPressure(1).setFill(18);
                        var mirror = new ProcessingMachineBlockEntity(pos, state);
                        mirror.handleUpdateTag(host.getUpdateTag());
                        check(tank.snapshot().equals(mirror.getCrystallizerTank().snapshot()), "initial state keeps fluid, fill and pressure");
                        items.setStackInSlot(2, new ItemStack(Items.EMERALD));
                        tick.run();
                        equal(0, host.getProgress(), "all-zero weights permit either result and require room for either");
                        equal(100_000, host.getPower(), "blocked crystallizer spends no power");
                        items.setStackInSlot(2, ItemStack.EMPTY);
                        tick.run();
                        tick.run();
                        check(items.getStackInSlot(2).is(Items.EMERALD) || items.getStackInSlot(2).is(Items.DIAMOND),
                                "uniform choice deposits a single result");
                        equal(11, tank.getFill(), "one crystal batch consumes exactly seven mB");
                        equal(98_000, host.getPower(), "one crystal batch uses two paid ticks");
                        check(items.getStackInSlot(0).isEmpty(), "crystallizer spends both inputs");
                        items.setStackInSlot(2, ItemStack.EMPTY);
                        items.setStackInSlot(0, new ItemStack(Items.COPPER_INGOT));
                        tick.run();
                        equal(98_000, host.getPower(), "oversized weighted candidate blocks even in an empty slot");
                        equal(11, tank.getFill(), "oversized candidate keeps the tank intact");
                        check(items.getStackInSlot(0).is(Items.COPPER_INGOT), "oversized candidate keeps the input intact");
                    }
                } finally {
                    for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
                    level.removeBlock(pos, false);
                }
            }
        } finally {
            manager.replaceRecipes(original);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicProcessingTwoAlgorithms")
    public static void centrifugeAndCrystallizerKeepIndependentTickDebitsCapacityRecoveryAndUpgradeFormulas(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>();for(var machine:List.of(com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CENTRIFUGE,com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CRYSTALLIZER))recipes.add(new com.hbm.ntm.recipe.ItemProcessingRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_"+machine.name().toLowerCase()),machine,com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),List.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.DIAMOND,2))),machine==com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CRYSTALLIZER?java.util.Optional.of(new HbmFluidStack(HbmFluids.WATER,7)):java.util.Optional.empty(),2,0F,-100));manager.replaceRecipes(recipes);var pos=helper.absolutePos(new BlockPos(137100,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
        try{for(var block:List.of(ModBlocks.MACHINE_CENTRIFUGE.get(),ModBlocks.MACHINE_CRYSTALLIZER.get())){var host=(ProcessingMachineBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,block.defaultBlockState());host.setLevel(level);boolean centrifuge=host.kind()==ProcessingMachineBlockEntity.Kind.CENTRIFUGE;host.getItems().setStackInSlot(0,new ItemStack(Items.BARRIER,3));host.getEnergyStorage().setPower(100000);host.getCrystallizerTank().setTankType(HbmFluids.WATER);host.getCrystallizerTank().setFill(21);host.getItems().setStackInSlot(2,new ItemStack(Items.DIAMOND,64));ProcessingMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(100000,host.getEnergyStorage().getPower(),"blocked fresh cycle consumes no HE");equal(3,host.getItems().getStackInSlot(0).getCount(),"full output keeps feed");host.getItems().setStackInSlot(2,ItemStack.EMPTY);for(int tick=0;tick<(centrifuge?200:3);tick++)ProcessingMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(2,host.getItems().getStackInSlot(0).getCount(),"source cycle exact one feed");equal(2,host.getItems().getStackInSlot(2).getCount(),"source fixed output quantity");equal(100000-(centrifuge?199*200:3*1000),host.getEnergyStorage().getPower(),"source first centrifuge tick free and crystallizer duration strictly greater");equal(centrifuge?21:14,host.getCrystallizerTank().getFill(),"source crystallizer fluid consumed only at commit");host.getItems().setStackInSlot(centrifuge?6:5,new ItemStack(ModItems.UPGRADE_SPEED_3.get()));host.getItems().setStackInSlot(centrifuge?7:6,new ItemStack(ModItems.UPGRADE_OVERDRIVE_1.get()));long before=host.getEnergyStorage().getPower();ProcessingMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(centrifuge?10800:4000,host.getConsumption(),"source independent upgraded consumption formulas");if(centrifuge){equal(24,host.getProgress(),"centrifuge speed4 times overdrive6");equal(before,host.getEnergyStorage().getPower(),"centrifuge upgrade first tick remains free");}else{equal(before-12000,host.getEnergyStorage().getPower(),"crystallizer overdrive1 performs three independently charged cycles");equal(1,host.getDuration(),"crystallizer speed duration quarter ceiling");}}}finally{manager.replaceRecipes(original);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicTubeFiniteControls")
    public static void pneumaticTwoTubesAndExporterKeepRealControlWrapsToolsAndMenuData(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.PNEUMATIC_TUBE.get(),ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get())) {var pos=helper.absolutePos(new BlockPos(136900+index++*16,200,123000));level.getChunkAt(pos);for(var face:Direction.values())level.setBlock(pos.relative(face),net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(PneumaticTubeBlockEntity)level.getBlockEntity(pos);int initialPressure=host.compair().getPressure();
            try {for(int i=0;i<6;i++){var control=new net.minecraft.nbt.CompoundTag();control.putBoolean("send",true);host.receiveControl(null,control);equal((i+1)%3,host.getSendOrder(),"source tube send control wraps3");control=new net.minecraft.nbt.CompoundTag();control.putBoolean("receive",true);host.receiveControl(null,control);equal((i+1)%2,host.getReceiveOrder(),"source tube receiver wraps2");}for(int i=0;i<5;i++){var control=new net.minecraft.nbt.CompoundTag();control.putBoolean("pressure",true);host.receiveControl(null,control);}equal(initialPressure,host.compair().getPressure(),"source five pressure bands wrap");var control=new net.minecraft.nbt.CompoundTag();control.putBoolean("redstone",true);control.putBoolean("whitelist",true);host.receiveControl(null,control);check(host.isRedstoneEnabled()&&host.isWhitelist(),"source control keys toggle redstone and whitelist");var tool=(com.hbm.ntm.api.block.Toolable)block;player.setShiftKeyDown(false);check(tool.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER)&&host.isCompressor(),"source screwdriver cycles live input neighbor");var input=host.getInsertionDirection();player.setShiftKeyDown(true);check(tool.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER)&&host.isEndpoint()&&host.getEjectionDirection()!=input,"source sneaking screwdriver selects distinct output");host.compair().setFill(171);host.setSendOrder((byte)2);host.setReceiveOrder((byte)1);var client=(PneumaticTubeBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var serverMenu=new com.hbm.ntm.menu.PneumaticTubeMenu(0,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.PneumaticTubeMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);check(clientMenu.isWhitelist()&&clientMenu.isRedstoneEnabled()&&clientMenu.getSendOrder()==2&&clientMenu.getReceiveOrder()==1,"tube actual DataSlot control getters");equal(171,clientMenu.getTankData().fill(),"tube actual DataSlot air getter");}finally{player.setShiftKeyDown(false);level.removeBlock(pos,false);for(var face:Direction.values())level.removeBlock(pos.relative(face),false);}}
        var pos=helper.absolutePos(new BlockPos(136950,200,123000));var exporter=new PneumaticStorageExporterBlockEntity(pos,ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState());exporter.setLevel(level);exporter.handleClientControl(null,PneumaticStorageExporterBlockEntity.controlTag(PneumaticStorageExporterBlockEntity.CONTROL_CONTINUOUS));exporter.handleClientControl(null,PneumaticStorageExporterBlockEntity.controlTag(PneumaticStorageExporterBlockEntity.CONTROL_ROR_FILTERS));for(int i=0;i<2;i++)exporter.handleClientControl(null,PneumaticStorageExporterBlockEntity.controlTag(PneumaticStorageExporterBlockEntity.CONTROL_REQUEST_MODE));var client=new PneumaticStorageExporterBlockEntity(pos,exporter.getBlockState());var serverMenu=new com.hbm.ntm.menu.PneumaticStorageExporterMenu(0,player.getInventory(),exporter);var clientMenu=new com.hbm.ntm.menu.PneumaticStorageExporterMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);check(clientMenu.isContinuous()&&clientMenu.isRorConfigured()&&clientMenu.getRequestMode()==2,"exporter actual server DataSlots reach three client control getters");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicWaypointMountDisk")
    public static void droneTwoWaypointsKeepSixMountedFacesHeightLinksDiskAndSupportRemoval(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        try {for(var block:List.of(ModBlocks.DRONE_WAYPOINT.get(),ModBlocks.DRONE_WAYPOINT_REQUEST.get()))for(var face:Direction.values()) {
            var support=helper.absolutePos(new BlockPos(136700+index++*8,200,123000));var pos=support.relative(face);level.getChunkAt(pos);level.setBlock(support,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.removeBlock(pos,false);player.moveTo(pos.getX()+.5,pos.getY()+2,pos.getZ()+.5,0,0);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(block));player.setShiftKeyDown(false);var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(support).add(face.getStepX()*.5,face.getStepY()*.5,face.getStepZ()*.5),face,support,false);check(player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,hit)).consumesAction(),"source waypoint real item placement");var state=level.getBlockState(pos);check(state.is(block)&&state.getValue(com.hbm.ntm.block.DroneWaypointBlock.FACING)==face&&state.canSurvive(level,pos),"source mounted waypoint exact six-face identity");var host=level.getBlockEntity(pos);
            if(host instanceof DroneWaypointBlockEntity waypoint){var target=pos.offset(3,4,5);waypoint.setNextDroneTarget(target);for(int i=0;i<20;i++)block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),face,pos,false));equal(15,waypoint.height(),"source patrol height clamps15");player.setShiftKeyDown(true);for(int i=0;i<20;i++)block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),face,pos,false));equal(1,waypoint.height(),"source patrol height clamps1");check(waypoint.dronePoint().equals(pos.relative(face)),"source routing point follows mount and height");var fresh=new DroneWaypointBlockEntity(pos,state);fresh.load(waypoint.saveWithoutMetadata());check(fresh.height()==1&&target.equals(fresh.nextTarget()),"source patrol disk preserves exact height/link");var client=new DroneWaypointBlockEntity(pos,state);client.handleUpdateTag(waypoint.getUpdateTag());check(client.height()==1&&target.equals(client.nextTarget()),"source patrol runtime snapshot reaches overlay getters");}
            else {var request=(DroneRequestWaypointBlockEntity)host;var result=block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),face,pos,false));check(result==net.minecraft.world.InteractionResult.PASS,"request waypoint has no source height click");var disk=request.saveWithoutMetadata();equal(5,disk.getInt("height"),"request source saved default5");var fresh=new DroneRequestWaypointBlockEntity(pos,state);fresh.load(disk);var client=new DroneRequestWaypointBlockEntity(pos,state);client.handleUpdateTag(request.getUpdateTag());equal(5,fresh.getUpdateTag().getInt("height"),"request disk height");equal(5,client.getUpdateTag().getInt("height"),"request snapshot height");}
            player.setShiftKeyDown(false);level.removeBlock(support,false);check(level.getBlockState(pos).isAir(),"source removing mounted support destroys both waypoint types");
        }}finally{player.setShiftKeyDown(false);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicDroneSavedAndCrateActions")
    public static void droneLogisticsSavedFiltersAndCrateFourActionsKeepSourceOwnershipAndMenus(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var pos=helper.absolutePos(new BlockPos(2,6,2));level.getChunkAt(pos);var marker=new ItemStack(Items.DIAMOND,3);marker.getOrCreateTag().putString("source","drone-disk");
        for(var block:List.of(ModBlocks.DRONE_DOCK.get(),ModBlocks.DRONE_CRATE_PROVIDER.get(),ModBlocks.DRONE_CRATE_REQUESTER.get())) {var host=new DroneLogisticsBlockEntity(pos,block.defaultBlockState());host.setLevel(level);int slot=host.kind()==DroneLogisticsBlockEntity.Kind.REQUESTER?9:0;host.items().setStackInSlot(slot,marker.copy());if(host.kind()==DroneLogisticsBlockEntity.Kind.REQUESTER){host.setFilter(0,marker);host.cycleFilter(0);}var fresh=new DroneLogisticsBlockEntity(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());check(ItemStack.matches(marker,fresh.items().getStackInSlot(slot)),"all three logistics variants persist exact physical stock");var client=new DroneLogisticsBlockEntity(pos,host.getBlockState());client.items().setStackInSlot(slot,new ItemStack(Items.DIRT));client.handleUpdateTag(host.getUpdateTag());check(client.items().getStackInSlot(slot).is(Items.DIRT),"logistics snapshot never replaces physical menu stock");if(host.kind()==DroneLogisticsBlockEntity.Kind.REQUESTER){check(fresh.filter(0).save().equals(host.filter(0).save())&&client.filter(0).save().equals(host.filter(0).save()),"requester mode/pattern survives both source disk and real snapshot");var clientMenu=new com.hbm.ntm.menu.DroneLogisticsMenu(1,player.getInventory(),client);check(ItemStack.matches(client.filter(0).pattern(),clientMenu.getSlot(0).getItem()),"source snapshot filter reaches actual ghost Slot getter");}}
        level.setBlock(pos,ModBlocks.DRONE_CRATE.get().defaultBlockState(),Block.UPDATE_ALL);var crate=(DroneCrateBlockEntity)level.getBlockEntity(pos);var target=pos.offset(3,4,5);crate.setNextDroneTarget(target);crate.tank().setTankType(HbmFluids.WATER);crate.tank().setFill(371);crate.items().setStackInSlot(0,marker.copy());crate.handleLegacyButton(null,0,DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);check(crate.sendingMode()&&crate.itemType(),"crate real mode input selects item sender");var fresh=new DroneCrateBlockEntity(pos,crate.getBlockState());fresh.load(crate.saveWithoutMetadata());check(fresh.sendingMode()&&fresh.itemType()&&target.equals(fresh.nextTarget())&&ItemStack.matches(marker,fresh.items().getStackInSlot(0)),"source crate disk exact controls target cargo");equal(371,fresh.tank().getFill(),"source crate disk tank");var client=new DroneCrateBlockEntity(pos,crate.getBlockState());client.items().setStackInSlot(0,new ItemStack(Items.DIRT));client.handleUpdateTag(crate.getUpdateTag());check(client.sendingMode()&&client.itemType()&&target.equals(client.nextTarget())&&client.items().getStackInSlot(0).is(Items.DIRT),"crate runtime controls/link separate from inventory");var serverMenu=new com.hbm.ntm.menu.DroneCrateMenu(0,player.getInventory(),crate);var clientMenu=new com.hbm.ntm.menu.DroneCrateMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);equal(371,clientMenu.getTankData().fill(),"crate actual DataSlot tank getter");
        level.setChunkForced(pos.getX()>>4,pos.getZ()>>4,true);helper.runAfterDelay(3,()->{try{var drone=new com.hbm.ntm.entity.item.DeliveryDroneEntity(com.hbm.ntm.registry.ModEntityTypes.DELIVERY_DRONE.get(),level);drone.moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,0,0);level.addFreshEntity(drone);
        try {DroneCrateBlockEntity.tick(level,crate);check(crate.items().getStackInSlot(0).isEmpty()&&ItemStack.matches(marker,drone.getCargo(0))&&drone.appearance()==1,"source crate transfers exact item ownership into empty drone: host="+crate.items().getStackInSlot(0)+",cargo="+drone.getCargo(0)+",appearance="+drone.appearance()+",entities="+level.getEntitiesOfClass(com.hbm.ntm.entity.item.DeliveryDroneEntity.class,new net.minecraft.world.phys.AABB(pos.above())).size()+",target="+crate.nextTarget());crate.handleLegacyButton(null,0,DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);crate.items().setStackInSlot(0,new ItemStack(Items.DIRT));DroneCrateBlockEntity.tick(level,crate);check(ItemStack.matches(marker,drone.getCargo(0))&&drone.appearance()==1,"source fixed-index occupied cargo leaves drone loaded");crate.items().setStackInSlot(0,ItemStack.EMPTY);DroneCrateBlockEntity.tick(level,crate);check(drone.getCargo(0).isEmpty()&&ItemStack.matches(marker,crate.items().getStackInSlot(0))&&drone.appearance()==0,"source freed fixed-index cargo accepts whole item once");crate.handleLegacyButton(null,0,DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);crate.handleLegacyButton(null,0,DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);DroneCrateBlockEntity.tick(level,crate);equal(371,drone.fluid().getAmount(),"source fluid sender transfers complete tank into drone");equal(0,crate.tank().getFill(),"source fluid sender empties tank");crate.handleLegacyButton(null,0,DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);crate.tank().setFill(crate.tank().getMaxFill()-100);DroneCrateBlockEntity.tick(level,crate);equal(271,drone.fluid().getAmount(),"source full receiver retains exact overshoot in drone");equal(crate.tank().getMaxFill(),crate.tank().getFill(),"source fluid receiver fills exact space");crate.tank().setFill(0);DroneCrateBlockEntity.tick(level,crate);check(drone.fluid().isEmpty()&&drone.appearance()==0,"source emptied barrel restores empty appearance");equal(271,crate.tank().getFill(),"source remaining barrel credited once");}finally{drone.discard();for(int i=0;i<crate.items().getSlots();i++)crate.items().setStackInSlot(i,ItemStack.EMPTY);level.removeBlock(pos,false);level.setChunkForced(pos.getX()>>4,pos.getZ()>>4,false);}helper.succeed();}catch(AssertionError failure){helper.fail(failure.getMessage());}});
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicSolderMixerDiskSnapshot")
    public static void solderingAndMixerSeparateSourceDiskFromRuntimeAndPreserveDynamicMenuState(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(136600,200,123000));var failures=new ArrayList<String>();
        var station=new SolderingStationBlockEntity(pos,ModBlocks.MACHINE_SOLDERING_STATION.get().defaultBlockState());station.setLevel(level);station.handleLegacyButton(null,0,SolderingStationBlockEntity.CONTROL_COLLISION_PREVENTION);check(station.isCollisionPrevention(),"source collision prevention control on");station.handleLegacyButton(null,0,SolderingStationBlockEntity.CONTROL_COLLISION_PREVENTION);check(!station.isCollisionPrevention(),"source collision prevention control off");var runtime=station.getClientSyncTag();runtime.remove("Energy");runtime.putLong("maxPower",9_000_000_007L);station.handleClientSyncTag(runtime);runtime.putLong("power",7_123_456_789L);runtime.putLong("consumption",77777);runtime.putInt("progress",70001);runtime.putInt("processTime",80003);runtime.putBoolean("collisionPrevention",true);runtime.putBoolean("isOn",true);runtime.put("display",new ItemStack(Items.DIAMOND).save(new net.minecraft.nbt.CompoundTag()));station.handleClientSyncTag(runtime);station.getTank().setFill(371);station.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));var disk=station.saveWithoutMetadata();for(var key:List.of("consumption","isOn","display"))if(disk.contains(key))failures.add("solder source disk has transient "+key);
        var fresh=new SolderingStationBlockEntity(pos,station.getBlockState());fresh.setLevel(level);fresh.load(disk);equal(3,fresh.getItems().getStackInSlot(0).getCount(),"source solder inventory persists");equal(371,fresh.getTank().getFill(),"source solder tank persists");equal(70001,fresh.getProgress(),"source solder progress persists");if(fresh.isOn()||!fresh.getDisplayStack().isEmpty()||fresh.getConsumption()!=100)failures.add("source solder disk must reset derived recipe/active state");if(fresh.getPower()!=7_123_456_789L)failures.add("solder fresh disk power truncated before capacity");var client=new SolderingStationBlockEntity(pos,station.getBlockState());client.handleUpdateTag(station.getUpdateTag());if(client.getPower()!=7_123_456_789L)failures.add("solder initial runtime power truncated before dynamic capacity");equal(9_000_000_007L,client.getMaxPower(),"solder dynamic runtime capacity");var binaryClient=new SolderingStationBlockEntity(pos,station.getBlockState());var binary=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{station.serializeLegacyBufPacket(binary);binaryClient.deserializeLegacyBufPacket(binary);}finally{binary.release();}if(binaryClient.getPower()!=7_123_456_789L)failures.add("solder source binary power truncated before dynamic capacity");equal(77777,client.getConsumption(),"solder runtime consumption retained");check(client.isOn()&&client.getDisplayStack().is(Items.DIAMOND),"solder runtime active/display retained");
        var mixer=new MixerBlockEntity(pos,ModBlocks.MACHINE_MIXER.get().defaultBlockState());mixer.setLevel(level);var mixRuntime=mixer.getClientSyncTag();mixRuntime.putLong("power",7123);mixRuntime.putInt("progress",70001);mixRuntime.putInt("processTime",80003);mixRuntime.putInt("recipe",7);mixRuntime.putBoolean("wasOn",true);mixer.handleClientSyncTag(mixRuntime);mixer.setPower(7123);mixer.getInputTank1().setFill(371);mixer.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));var mixDisk=mixer.saveWithoutMetadata();for(var key:List.of("wasOn","rotation"))if(mixDisk.contains(key))failures.add("mixer source disk has transient "+key);var mixFresh=new MixerBlockEntity(pos,mixer.getBlockState());mixFresh.setLevel(level);mixFresh.load(mixDisk);if(mixFresh.wasOn()||mixFresh.getRotation(1)!=0)failures.add("mixer fresh disk derived state must restart");equal(7123,mixFresh.getPower(),"mixer saved power");equal(371,mixFresh.getInputTank1().getFill(),"mixer saved tank");equal(70001,mixFresh.getProgress(),"mixer saved progress");equal(7,mixFresh.getRecipeIndex(),"mixer saved selected recipe");var mixClient=new MixerBlockEntity(pos,mixer.getBlockState());mixClient.handleUpdateTag(mixer.getUpdateTag());check(mixClient.wasOn(),"mixer runtime active retained");
        var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var serverMenu=new com.hbm.ntm.menu.SolderingStationMenu(0,player.getInventory(),station);var clientMenu=new com.hbm.ntm.menu.SolderingStationMenu(1,player.getInventory(),client);mirrorActualMenuData(serverMenu,clientMenu);equal(7_123_456_789L,clientMenu.getPower(),"solder actual DataSlot long HE");equal(9_000_000_007L,clientMenu.getMaxPower(),"solder actual DataSlot dynamic capacity");equal(77777,clientMenu.getConsumption(),"solder actual DataSlot consumption");equal(87,clientMenu.getProgressWidth(100),"solder actual DataSlot progress");var mixServerMenu=new com.hbm.ntm.menu.MixerMenu(0,player.getInventory(),mixer);var mixClientMenu=new com.hbm.ntm.menu.MixerMenu(1,player.getInventory(),mixClient);mirrorActualMenuData(mixServerMenu,mixClientMenu);equal(7123,mixClientMenu.getPower(),"mixer actual DataSlot HE");equal(7,mixClientMenu.getRecipeIndex(),"mixer actual DataSlot selection");equal(87,mixClientMenu.getProgressWidth(100),"mixer actual DataSlot int progress");check(mixClientMenu.wasOn(),"mixer actual DataSlot active");
        var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());try{manager.replaceRecipes(List.of());SolderingStationBlockEntity.serverTick(level,pos,station.getBlockState(),station);if(station.getPower()!=7_123_456_789L||station.getMaxPower()!=7_123_456_789L)failures.add("source no-recipe solder capacity must keep all stored HE");if(station.getProcessTime()!=80003)failures.add("source no-recipe solder keeps last processTime");}finally{manager.replaceRecipes(original);}
        verifyMixerDiskTanks(mixFresh);
        check(failures.isEmpty(),"source solder/mixer disk and snapshot: "+failures);helper.succeed();
    }

    private static void verifyMixerDiskTanks(MixerBlockEntity source) {
        source.getInputTank1().setTankType(HbmFluids.WATER);
        source.getInputTank1().withPressure(2).setFill(371);
        source.getInputTank2().setTankType(HbmFluids.OIL);
        source.getInputTank2().withPressure(1);
        source.getOutputTank().setTankType(HbmFluids.STEAM);
        source.getOutputTank().withPressure(3).setFill(9100);
        var indexed = source.saveWithoutMetadata();
        for (String key : List.of("0", "1", "2")) {
            for (String suffix : List.of("", "_max", "_type", "_type_id", "_p")) indexed.remove(key + suffix);
        }
        var restored = new MixerBlockEntity(source.getBlockPos(), source.getBlockState());
        restored.load(indexed);
        for (int i = 0; i < 3; i++) {
            check(source.getAllTanks().get(i).snapshot().equals(restored.getAllTanks().get(i).snapshot()),
                    "indexed mixer tank survives without a flat key " + i);
        }
        indexed.putInt("0", 0);
        indexed.putString("0_type", "WATER");
        indexed.putShort("0_p", (short) 4);
        indexed.putInt("2_type", HbmFluids.OIL.getId());
        restored.load(indexed);
        check(restored.getInputTank1().getFill() == 0 && restored.getInputTank1().getPressure() == 4,
                "explicit flat zero overrides an older indexed amount");
        check(restored.getOutputTank().snapshot().equals(source.getOutputTank().snapshot()),
                "a partial flat type cannot erase the indexed product");
        var flat = restored.saveWithoutMetadata();
        flat.remove("hbm_fluids");
        flat.remove("1");
        flat.remove("2_max");
        var fresh = new MixerBlockEntity(source.getBlockPos(), source.getBlockState());
        fresh.load(flat);
        for (int i = 0; i < 3; i++) {
            check(restored.getAllTanks().get(i).snapshot().equals(fresh.getAllTanks().get(i).snapshot()),
                    "flat mixer tank restores the saved type, pressure and amount " + i);
        }
    }

    private static void mirrorActualMenuData(net.minecraft.world.inventory.AbstractContainerMenu server,net.minecraft.world.inventory.AbstractContainerMenu client) {
        server.addSlotListener(new net.minecraft.world.inventory.ContainerListener(){@Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack){}@Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int id,int value){client.setData(id,(short)value);}});server.broadcastChanges();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaThermalAndBeamline")
    public static void paCommonCoolingAndBeamlinePassKeepSourceThresholdResourcesAndOneShotFlash(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(136500,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
        for(int scenario=0;scenario<4;scenario++){var rfc=new PARfcBlockEntity(pos,ModBlocks.PA_RFC.get().defaultBlockState());rfc.setLevel(level);var seed=rfc.saveWithoutMetadata();seed.putFloat("temperature",scenario==3?120:200);rfc.load(seed);rfc.getColdCoolant().setFill(scenario==1?3:100);rfc.getHotCoolant().setFill(scenario==2?rfc.getHotCoolant().getMaxFill():0);rfc.setPower(217);rfc.serverTick();int used=scenario==1?3:scenario==2||scenario==3?0:15;equal((scenario==1?3:100)-used,rfc.getColdCoolant().getFill(),"source cooled-base cold debit bounded by min(temp15,cold,hotspace)");equal((scenario==2?rfc.getHotCoolant().getMaxFill():0)+used,rfc.getHotCoolant().getFill(),"source cooled-base exact hot credit");check(Float.compare((scenario==3?120:200)+2.5F-used*.5F,rfc.getTemperature())==0,"source passive2.5K before0.5K/mB cooling");equal(217,rfc.getPower(),"cooling does not consume HE");check(rfc.isCool()==(scenario==3),"source123K threshold");}
        var state=ModBlocks.PA_BEAMLINE.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var beam=(PABeamlineBlockEntity)level.getBlockEntity(pos);var source=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.BARRIER));var facing=state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING);var direction=facing.getCounterClockWise();check(beam.canParticleEnter(particle,direction,pos.relative(direction.getOpposite()))&&!beam.canParticleEnter(particle,direction.getOpposite(),pos.relative(direction.getOpposite())),"source beamline exact entry position and direction");beam.onParticleEnter(particle,direction);equal(3,particle.distanceTraveled(),"source beamline adds3 path");check(beam.getParticleExitPos(particle).equals(pos.relative(direction,2)),"source beamline exit2");var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);check(((com.hbm.ntm.api.block.Toolable)ModBlocks.PA_BEAMLINE.get()).onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER)&&beam.hasWindow(),"source screwdriver toggles window");var disk=beam.saveWithoutMetadata();check(disk.getBoolean("window")&&!disk.contains("didPass"),"source beamline persists window only");var fresh=new PABeamlineBlockEntity(pos,state);fresh.load(disk);check(fresh.hasWindow(),"beamline disk window recovered");var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{beam.serializeLegacyBufPacket(data);fresh.deserializeLegacyBufPacket(data);}finally{data.release();}check(fresh.getFlash(1)==2F,"source received one-shot didPass produces2 flash");check(!beam.getClientSyncTag().getBoolean("didPass"),"source one-shot pass cleared by binary serialization");level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaSourceBatteryOrder")
    public static void paSourceBatteryCanFundStartupBeforeTheSameTicksThermalPass(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(136400,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var host=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());host.setLevel(level);var seed=host.saveWithoutMetadata();seed.putFloat("temperature",123);host.load(seed);host.setPower(0);host.getItems().setStackInSlot(1,new ItemStack(Items.DIRT));host.getItems().setStackInSlot(2,new ItemStack(Items.BARRIER));var battery=new ItemStack(ModItems.BATTERY_QUANTUM.get());var chargeable=(com.hbm.ntm.energy.HbmChargeableItem)battery.getItem();chargeable.setCharge(battery,5_000_000);long initial=chargeable.getCharge(battery),transfer=Math.min(initial,chargeable.getDischargeRate(battery));check(transfer>=PASourceBlockEntity.USAGE,"battery source startup fixture rate");host.getItems().setStackInSlot(0,battery);host.serverTick();check(host.getItems().getStackInSlot(1).isEmpty()&&host.getItems().getStackInSlot(2).isEmpty()&&host.saveWithoutMetadata().contains("particle"),"source battery funds particle startup in same tick before super thermal pass");equal(transfer-PASourceBlockEntity.USAGE,host.getPower(),"source battery charge exactly once then startup HE debit");equal(initial-transfer,chargeable.getCharge(battery),"source battery discharge occurs only once per tick");var cancel=new net.minecraft.nbt.CompoundTag();cancel.putBoolean("cancel",true);host.handleClientControl(null,cancel);check(!host.saveWithoutMetadata().contains("particle")&&host.getState()==PASourceBlockEntity.PAState.IDLE,"source cancel clears only owned in-flight particle and setsIDLE");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaBinaryTickPath")
    public static void paSixVariantsSendTheirCompleteSourceBinaryStateFromTheRealServerTicker(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(136300,200,123000));level.getChunkAt(pos);var player=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"pa_binary_io"));player.moveTo(pos.getX(),pos.getY(),pos.getZ(),0,0);level.addNewPlayer(player);var failures=new ArrayList<String>();
        try {for(var block:List.of(ModBlocks.PA_SOURCE.get(),ModBlocks.PA_RFC.get(),ModBlocks.PA_QUADRUPOLE.get(),ModBlocks.PA_DIPOLE.get(),ModBlocks.PA_DETECTOR.get(),ModBlocks.PA_BEAMLINE.get())) {
            var state=block.defaultBlockState();var host=(PABlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);host.setLevel(level);var seed=host.saveWithoutMetadata();seed.putFloat("temperature",150.25F);host.load(seed);host.setPower(712345);host.getColdCoolant().setFill(371);host.getHotCoolant().setFill(51);if(host instanceof PASourceBlockEntity source){var runtime=new net.minecraft.nbt.CompoundTag();runtime.putInt("state",PASourceBlockEntity.PAState.CRASH_OVERSPEED.ordinal());runtime.putInt("lastSpeed",77777);runtime.putInt("debugSpeed",88888);source.handleClientSyncTag(runtime);}if(host instanceof PADipoleBlockEntity dipole){var runtime=new net.minecraft.nbt.CompoundTag();runtime.putInt("dirLower",3);runtime.putInt("dirUpper",2);runtime.putInt("dirRedstone",1);runtime.putInt("threshold",999999999);dipole.handleClientSyncTag(runtime);}if(host instanceof PABeamlineBlockEntity beam){beam.toggleWindow();var source=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.DIRT));beam.onParticleEnter(particle,Direction.EAST);}
            var client=(PABlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);check(!data.isReadable(),"PA source binary reader consumes exact field sequence");}finally{data.release();}
            if(host instanceof PABeamlineBlockEntity beam){if(!((PABeamlineBlockEntity)client).hasWindow()||!client.getClientSyncTag().getBoolean("didPass"))failures.add("Beamline source binary window/didPass missing");}
            else {if(client.getPower()!=712345||client.getColdCoolant().getFill()!=371||client.getHotCoolant().getFill()!=51||Float.compare(150.25F,client.getTemperature())!=0)failures.add(block+" cooled source binary missing");if(host instanceof PASourceBlockEntity&&(((PASourceBlockEntity)client).getLastSpeed()!=77777||((PASourceBlockEntity)client).getDebugSpeed()!=88888))failures.add("source binary speeds/state missing");if(host instanceof PADipoleBlockEntity&&((PADipoleBlockEntity)client).getThreshold()!=999999999)failures.add("dipole binary routes/threshold missing");}
            var sync=host.getLegacyNetworkPackNtSyncState(host);sync.reset();host.serverTick();if(!sync.hasPayload())failures.add(block+" real server ticker never invokes source networkPackNT");
            if (host instanceof PABeamlineBlockEntity beam) {
                var source = new PASourceBlockEntity(pos, ModBlocks.PA_SOURCE.get().defaultBlockState());
                var direction = state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING).getCounterClockWise();
                var particle = new PASourceBlockEntity.Particle(source, pos.relative(direction.getOpposite()), direction,
                        ItemStack.EMPTY, ItemStack.EMPTY);
                long before = com.hbm.ntm.network.ThreadedPacketDispatcher.snapshot().totalQueued();
                for (int pass = 0; pass < 2; pass++) {
                    beam.onParticleEnter(particle, direction);
                    beam.serverTick();
                    check(!beam.getClientSyncTag().getBoolean("didPass"), "pass consumed by server tick");
                }
                equal(2, com.hbm.ntm.network.ThreadedPacketDispatcher.snapshot().totalQueued() - before,
                        "two consecutive beamline passes each send a flash");
            }
        }}finally{level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}check(failures.isEmpty(),"source PA binary/ticker path: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaSavedAndMenuState")
    public static void paUserBalanceKeepsTenfoldBuffersCostsPenaltiesAndLeafBoundary(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var blocks = List.of(ModBlocks.PA_SOURCE.get(), ModBlocks.PA_RFC.get(), ModBlocks.PA_QUADRUPOLE.get(),
                ModBlocks.PA_DIPOLE.get(), ModBlocks.PA_DETECTOR.get(), ModBlocks.PA_BEAMLINE.get());
        long[] capacities = {100_000_000, 10_000_000, 25_000_000, 25_000_000, 10_000_000, 0};
        long[] costs = {1_000_000, 2_500_000, 1_000_000, 1_000_000, 1_000_000, 0};
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            var host = (PABlockEntity) ((net.minecraft.world.level.block.EntityBlock) block)
                    .newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            host.setLevel(helper.getLevel());
            equal(capacities[i], host.getMaxPower(), "user PA buffer x10");
            equal(costs[i], host.getUsage(), "user PA per-event energy x10");
            host.setPower(capacities[i] + 1);
            equal(capacities[i], host.getPower(), "real storage clamps at new capacity");
            var client = (PABlockEntity) ((net.minecraft.world.level.block.EntityBlock) block)
                    .newBlockEntity(BlockPos.ZERO, host.getBlockState());
            if (host instanceof PABeamlineBlockEntity) continue;
            client.load(host.saveWithoutMetadata());
            equal(capacities[i], client.getPower(), "new full buffer survives disk");
            var serverMenu = new com.hbm.ntm.menu.ParticleAcceleratorMenu(0, player.getInventory(), host);
            var clientMenu = new com.hbm.ntm.menu.ParticleAcceleratorMenu(1, player.getInventory(), client);
            mirrorActualMenuData(serverMenu, clientMenu);
            equal(capacities[i], clientMenu.getMaxPower(), "new capacity survives signed-short GUI sync");
            equal(costs[i], clientMenu.getUsageLow(), "new event cost survives signed-short GUI sync");
        }
        var source = new PASourceBlockEntity(BlockPos.ZERO, ModBlocks.PA_SOURCE.get().defaultBlockState());
        for (var coil : List.of(ModItems.PA_COIL_GOLD.get(), ModItems.PA_COIL_NIOBIUM.get(),
                ModItems.PA_COIL_BSCCO.get(), ModItems.PA_COIL_CHLOROPHYTE.get())) {
            var type = ((com.hbm.ntm.item.PACoilItem) coil).type();
            var dipole = new PADipoleBlockEntity(BlockPos.ZERO, ModBlocks.PA_DIPOLE.get().defaultBlockState());
            dipole.setLevel(helper.getLevel());
            var seed = dipole.saveWithoutMetadata(); seed.putFloat("temperature", 123); dipole.load(seed);
            dipole.getItems().setStackInSlot(1, new ItemStack(coil));
            for (int scenario = 0; scenario < (type.diMin() == 0 ? 2 : 4); scenario++) {
                // Direction EAST entering and default NORTH leaving always exercises a bend.
                int momentum = scenario >= 2 ? type.diMin() - 1 : type.diMin();
                int distance = scenario == 1 || scenario == 3 ? type.diDistMin() - 1 : type.diDistMin();
                long cost = scenario == 0 ? 1_000_000L : scenario == 3 ? 100_000_000L : 10_000_000L;
                for (boolean exact : new boolean[] {false, true}) {
                    long available = Math.min(cost - (exact ? 0 : 1), 25_000_000L);
                    dipole.setPower(available);
                    var particle = new PASourceBlockEntity.Particle(source, BlockPos.ZERO, Direction.EAST,
                            new ItemStack(Items.DIRT), new ItemStack(Items.DIRT));
                    particle.addMomentum(momentum); particle.addDistance(distance);
                    dipole.onParticleEnter(particle, Direction.EAST);
                    boolean accepted = exact && scenario != 3;
                    check(particle.invalid() != accepted, "each coil retains x10 single / x100 double penalty");
                    equal(accepted ? 0 : available, dipole.getPower(), "actual penalty debit or no debit on failure");
                }
            }
        }
        var leaf = com.hbm.ntm.item.PACoilItem.Type.CHLOROPHYTE;
        equal(500_000, leaf.quadMax(), "leaf quad upper momentum");
        equal(500_000, leaf.diMax(), "leaf dipole upper momentum");
        equal(14_500, leaf.diMin(), "leaf minimum remains");
        equal(51, leaf.diDistMin(), "leaf bend distance remains");
        for (boolean quadrupole : new boolean[] {false, true}) {
            for (int momentum : new int[] {75_001, 500_000, 500_001}) {
                PABlockEntity magnet = quadrupole
                        ? new PAQuadrupoleBlockEntity(BlockPos.ZERO, ModBlocks.PA_QUADRUPOLE.get().defaultBlockState())
                        : new PADipoleBlockEntity(BlockPos.ZERO, ModBlocks.PA_DIPOLE.get().defaultBlockState());
                magnet.setLevel(helper.getLevel());
                var seed = magnet.saveWithoutMetadata(); seed.putFloat("temperature", 123); magnet.load(seed);
                magnet.getItems().setStackInSlot(1, new ItemStack(ModItems.PA_COIL_CHLOROPHYTE.get()));
                magnet.setPower(1_000_000);
                var particle = new PASourceBlockEntity.Particle(source, BlockPos.ZERO, Direction.EAST,
                        new ItemStack(Items.DIRT), new ItemStack(Items.DIRT));
                particle.addMomentum(momentum); particle.addDistance(51);
                ((PAParticleUser) magnet).onParticleEnter(particle, Direction.EAST);
                check(particle.invalid() == (momentum > 500_000), "actual leaf magnet upper bound is inclusive");
                equal(momentum > 500_000 ? 1_000_000 : 0, magnet.getPower(), "leaf accepted traversal pays new base");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaSavedAndMenuState")
    public static void paControlPermissionMatchesOpenMenuDistanceAndRejectsRetiredCore(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 6, 8));
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var oldPosition = player.position();
        try {
            for (var block : List.of(ModBlocks.PA_SOURCE.get(), ModBlocks.PA_RFC.get(),
                    ModBlocks.PA_QUADRUPOLE.get(), ModBlocks.PA_DIPOLE.get(), ModBlocks.PA_DETECTOR.get())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var host = (PABlockEntity) level.getBlockEntity(pos);
                var control = new net.minecraft.nbt.CompoundTag(); control.putBoolean("lower", true);
                var menu = new com.hbm.ntm.menu.ParticleAcceleratorMenu(0, player.getInventory(), host);
                for (double distance : new double[] {7.9, 8.1, 9, 11, 11.4}) {
                    player.moveTo(pos.getX() + .5 + distance, pos.getY() + .5, pos.getZ() + .5, 0, 0);
                    boolean expected = distance * distance <= 128;
                    check(menu.stillValid(player) == expected, "actual PA menu legacy use radius");
                    check(host.canReceiveClientControl(player, control) == expected,
                            "PA control must work everywhere its menu stays valid");
                }
                level.removeBlock(pos, false);
                player.moveTo(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 0, 0);
                check(!host.canReceiveClientControl(player, control), "removed PA cannot receive stale control");
            }
        } finally {
            level.removeBlock(pos, false);
            player.moveTo(oldPosition.x, oldPosition.y, oldPosition.z, 0, 0);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaSavedAndMenuState")
    public static void paDipoleControlsSyncAllThreeDirectionsAndWaitForCompleteThreshold(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var dipole = new PADipoleBlockEntity(BlockPos.ZERO, ModBlocks.PA_DIPOLE.get().defaultBlockState());
        var serverMenu = new com.hbm.ntm.menu.ParticleAcceleratorMenu(0, player.getInventory(), dipole);
        var client = new PADipoleBlockEntity(BlockPos.ZERO, dipole.getBlockState());
        var clientMenu = new com.hbm.ntm.menu.ParticleAcceleratorMenu(1, player.getInventory(), client);
        check(!clientMenu.hasSyncedThreshold(), "default zero is not a received threshold");
        clientMenu.setData(23, (short) (999_999_999 >>> 16));
        check(!clientMenu.hasSyncedThreshold(), "one word must not initialize the threshold field");
        clientMenu.setData(22, (short) 999_999_999);
        check(clientMenu.hasSyncedThreshold(), "both words complete even when received high first");
        equal(999_999_999, clientMenu.getThreshold(), "complete threshold preserves all nine digits");
        serverMenu.setSynchronizer(new net.minecraft.world.inventory.ContainerSynchronizer() {
            @Override public void sendInitialData(net.minecraft.world.inventory.AbstractContainerMenu menu,
                    net.minecraft.core.NonNullList<ItemStack> items, ItemStack carried, int[] data) {
                for (int slot = 0; slot < data.length; slot++) clientMenu.setData(slot, (short) data[slot]);
            }
            @Override public void sendSlotChange(net.minecraft.world.inventory.AbstractContainerMenu menu,
                    int slot, ItemStack stack) {}
            @Override public void sendCarriedChange(net.minecraft.world.inventory.AbstractContainerMenu menu,
                    ItemStack stack) {}
            @Override public void sendDataChange(net.minecraft.world.inventory.AbstractContainerMenu menu,
                    int slot, int value) {
                clientMenu.setData(slot, (short) value);
            }
        });
        serverMenu.broadcastFullState();
        equal(0, clientMenu.getThreshold(), "a real synced zero replaces a previous nonzero value");
        for (String key : List.of("lower", "upper", "redstone")) {
            var control = new net.minecraft.nbt.CompoundTag();
            control.putBoolean(key, true);
            for (int step = 1; step <= 4; step++) {
                dipole.handleClientControl(player, control);
                serverMenu.broadcastChanges();
                int expected = step & 3;
                equal(key.equals("lower") ? expected : 0, clientMenu.getDirLower(), "lower button sync");
                equal(key.equals("upper") ? expected : 0, clientMenu.getDirUpper(), "upper button sync");
                equal(key.equals("redstone") ? expected : 0, clientMenu.getDirRedstone(), "redstone button sync");
            }
        }
        for (int value : new int[] {65_536, 999_999_999, 0}) {
            var control = new net.minecraft.nbt.CompoundTag();
            control.putInt("threshold", value);
            dipole.handleClientControl(player, control);
            serverMenu.broadcastChanges();
            equal(value, clientMenu.getThreshold(), "edited threshold reaches menu through signed shorts");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaSavedAndMenuState")
    public static void paFiveCooledVariantsKeepSavedThermalResourcesAndActualMenuDataSlotMirrors(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var pos=helper.absolutePos(new BlockPos(136200,200,123000));
        for(var block:List.of(ModBlocks.PA_SOURCE.get(),ModBlocks.PA_RFC.get(),ModBlocks.PA_QUADRUPOLE.get(),ModBlocks.PA_DIPOLE.get(),ModBlocks.PA_DETECTOR.get())) {
            var state=block.defaultBlockState();var host=(PABlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);host.setLevel(level);var seed=host.saveWithoutMetadata();seed.putFloat("temperature",150.25F);host.load(seed);host.setPower(712_345);host.getColdCoolant().setFill(371);host.getHotCoolant().setFill(51);var marker=new ItemStack(Items.DIAMOND);marker.getOrCreateTag().putString("source","saved-pa-slot");host.getItems().setStackInSlot(0,marker);if(host instanceof PASourceBlockEntity source){var runtime=new net.minecraft.nbt.CompoundTag();runtime.putInt("state",PASourceBlockEntity.PAState.CRASH_OVERSPEED.ordinal());runtime.putInt("lastSpeed",77777);source.handleClientSyncTag(runtime);}if(host instanceof PADipoleBlockEntity dipole){var runtime=new net.minecraft.nbt.CompoundTag();runtime.putInt("dirLower",3);runtime.putInt("dirUpper",2);runtime.putInt("dirRedstone",1);runtime.putInt("threshold",999_999_999);dipole.handleClientSyncTag(runtime);}
            var fresh=(PABlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);fresh.setLevel(level);fresh.load(host.saveWithoutMetadata());equal(712_345,fresh.getPower(),"PA disk exact HE");equal(371,fresh.getColdCoolant().getFill(),"PA disk exact cold resource");equal(51,fresh.getHotCoolant().getFill(),"PA disk exact hot resource");check(Float.compare(150.25F,fresh.getTemperature())==0&&ItemStack.matches(marker,fresh.getItems().getStackInSlot(0)),"PA disk exact temperature and inventory");var client=(PABlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);client.getItems().setStackInSlot(0,new ItemStack(Items.DIRT));client.handleUpdateTag(host.getUpdateTag());equal(712_345,client.getPower(),"PA runtime snapshot HE getter");equal(371,client.getColdCoolant().getFill(),"PA runtime snapshot cold getter");check(client.getItems().getStackInSlot(0).is(Items.DIRT),"PA state snapshot never replaces menu inventory");
            var serverMenu=new com.hbm.ntm.menu.ParticleAcceleratorMenu(0,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.ParticleAcceleratorMenu(1,player.getInventory(),client);serverMenu.addSlotListener(new net.minecraft.world.inventory.ContainerListener(){@Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack){}@Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,int value){clientMenu.setData(slot,(short)value);}});serverMenu.broadcastFullState();equal(host.getPower(),clientMenu.getPower(),"actual signed-short DataSlot mirror preserves PA HE");equal(host.getMaxPower(),clientMenu.getMaxPower(),"actual PA menu capacity mirrors");equal(151,clientMenu.getTemperatureKelvin(),"source menu rounded Kelvin field");equal(371,clientMenu.getColdCoolant().fill(),"actual PA menu cold tank field");equal(51,clientMenu.getHotCoolant().fill(),"actual PA menu hot tank field");if(host instanceof PASourceBlockEntity source){equal(source.getState().ordinal(),clientMenu.getStateOrdinal(),"source failure state reaches menu");equal(77777,clientMenu.getLastSpeed(),"source speed survives short packet halves");}if(host instanceof PADipoleBlockEntity){equal(999_999_999,clientMenu.getThreshold(),"source threshold survives signed-short packet halves");equal(3,clientMenu.getDirLower(),"source route direction reaches menu");}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidMachineRecovery")
    public static void fluidMachineRecoveryPreservesContentsAndRetypesOnlyEmptyProducts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var host = new ElectrolyserBlockEntity(pos, ModBlocks.MACHINE_ELECTROLYSER.get().defaultBlockState());
        var crystal = new ProcessingMachineBlockEntity(pos, ModBlocks.MACHINE_CRYSTALLIZER.get().defaultBlockState());
        var storage = new com.hbm.ntm.blockentity.FluidTankBlockEntity(pos, ModBlocks.MACHINE_FLUIDTANK.get().defaultBlockState());
        storage.setIdentifiedType(HbmFluids.WATER);
        storage.getTank().setFill(1234);
        crystal.getCrystallizerTank().setFill(567);
        host.getInputTank().setFill(100);
        for (var machine : List.<net.minecraft.world.level.block.entity.BlockEntity>of(host, crystal, storage)) {
            machine.setLevel(level);
            var itemCap = net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER;
            var old = machine.getCapability(itemCap, net.minecraft.core.Direction.DOWN);
            check(old.isPresent(), "initial item capability");
            machine.invalidateCaps();
            machine.reviveCaps();
            check(!old.isPresent() && machine.getCapability(itemCap, net.minecraft.core.Direction.DOWN).isPresent(),
                    "revived machine exposes a fresh item capability");
            check(machine.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER).isPresent(),
                    "fluid capability available after revival");
            if (machine != storage) {
                check(machine.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY).isPresent(),
                        "energy capability available after revival");
            }
        }
        equal(1234, storage.getTank().getFill(), "storage survives revival");
        equal(567, crystal.getCrystallizerTank().getFill(), "acid survives revival");
        host.handleLegacyButton(null, 0, ElectrolyserBlockEntity.CONTROL_FLUID_MODE);
        equal(100, host.getInputTank().getFill(), "same page does not reset input");
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var recipe = new com.hbm.ntm.recipe.ElectrolyserFluidRecipe(
                new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "fluid_recovery"),
                new HbmFluidStack(HbmFluids.WATER, 100), new HbmFluidStack(HbmFluids.OXYGEN, 40),
                new HbmFluidStack(HbmFluids.HYDROGEN, 60), List.of(), 1);
        try {
            manager.replaceRecipes(List.of(recipe));
            host.setPower(10000);
            host.getOutputTank2().setFill(1);
            ElectrolyserBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(10000, host.getPower(), "incompatible residue blocks energy debit");
            equal(1, host.getOutputTank2().getFill(), "residue preserved");
            host.getOutputTank2().drain(1, false);
            ElectrolyserBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(0, host.getInputTank().getFill(), "input consumed once");
            check(host.getOutputTank1().getTankType() == HbmFluids.OXYGEN && host.getOutputTank1().getFill() == 40
                    && host.getOutputTank2().getTankType() == HbmFluids.HYDROGEN && host.getOutputTank2().getFill() == 60,
                    "empty tanks adopt both new recipe products");
        } finally {
            manager.replaceRecipes(original);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicElectrolyserIndependentCycles")
    public static void electrolyserIndependentFluidAndMetalCyclesKeepSourceOrderMaterialLimitsAndNitricDebits(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var fixtures=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original.stream().filter(r->!(r instanceof com.hbm.ntm.recipe.ElectrolyserFluidRecipe)&&!(r instanceof com.hbm.ntm.recipe.ElectrolyserMetalRecipe)).toList());fixtures.add(new com.hbm.ntm.recipe.ElectrolyserFluidRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_dual_fluid"),new HbmFluidStack(HbmFluids.WATER,100),null,null,List.of(new ItemStack(Items.DIAMOND,2)),1));fixtures.add(new com.hbm.ntm.recipe.ElectrolyserMetalRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_dual_metal"),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),new com.hbm.inventory.material.Mats.MaterialStack(com.hbm.inventory.material.Mats.MAT_IRON,5),new com.hbm.inventory.material.Mats.MaterialStack(com.hbm.inventory.material.Mats.MAT_COPPER,7),List.of(new ItemStack(Items.EMERALD,2),new ItemStack(Items.REDSTONE,3)),1));manager.replaceRecipes(fixtures);var pos=helper.absolutePos(new BlockPos(136100,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
        try{for(int scenario=0;scenario<6;scenario++) {
            var host=new ElectrolyserBlockEntity(pos,ModBlocks.MACHINE_ELECTROLYSER.get().defaultBlockState());host.setLevel(level);if(scenario==3||scenario==4){var seed=host.saveWithoutMetadata();seed.putInt("leftType",scenario==3?com.hbm.inventory.material.Mats.MAT_IRON.id:com.hbm.inventory.material.Mats.MAT_TITANIUM.id);seed.putInt("leftAmount",scenario==3?host.getMaxMaterial():1);host.load(seed);}host.getInputTank().setTankType(HbmFluids.WATER);host.getInputTank().setFill(100);host.getNitricTank().setTankType(HbmFluids.NITRIC_ACID);host.getNitricTank().setFill(scenario==5?99:100);host.getItems().setStackInSlot(14,new ItemStack(Items.DIRT));if(scenario==2)host.getItems().setStackInSlot(15,new ItemStack(Items.STONE));host.setPower(scenario==0?10_000:20_000);int oldLeft=host.getLeftAmount();ElectrolyserBlockEntity.serverTick(level,pos,host.getBlockState(),host);boolean metal=scenario==1;equal(0,host.getInputTank().getFill(),"independent fluid cycle always precedes metal cycle");equal(2,host.getItems().getStackInSlot(11).getCount(),"source fluid byproduct11");equal(metal?0:scenario==0?0:10_000,host.getPower(),"source shared HE only pays valid fluid then valid metal");equal(metal?0:1,host.getItems().getStackInSlot(14).getCount(),"source metal feed consumed only when complete transaction fits");equal(metal?0:scenario==5?99:100,host.getNitricTank().getFill(),"source exactly100nitric only on metal completion");equal(oldLeft+(metal?5:0),host.getLeftAmount(),"source left material capacity/type gate");equal(metal?7:0,host.getRightAmount(),"source right material exact product");if(metal){check(host.getItems().getStackInSlot(15).is(Items.EMERALD)&&host.getItems().getStackInSlot(16).is(Items.REDSTONE),"source metal byproducts stay at15+i");var fresh=new ElectrolyserBlockEntity(pos,host.getBlockState());fresh.setLevel(level);fresh.load(host.saveWithoutMetadata());equal(5,fresh.getLeftAmount(),"source left MaterialStack persists");equal(7,fresh.getRightAmount(),"source right MaterialStack persists");fresh.handleClientSyncTag(host.getClientSyncTag());equal(com.hbm.inventory.material.Mats.MAT_IRON.id,fresh.getLeftMaterialId(),"source material type runtime snapshot reaches GUI getter");}
        }}finally{manager.replaceRecipes(original);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicRadiolysisCadence")
    public static void radiolysisSourceHeatCadenceAndTwoOutputCapacityNeverSpendBlockedFluid(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var fixtures=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original.stream().filter(r->!(r instanceof com.hbm.ntm.recipe.RadiolysisRecipe)).toList());fixtures.add(new com.hbm.ntm.recipe.RadiolysisRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_radiolysis"),new HbmFluidStack(HbmFluids.WATER,100),new HbmFluidStack(HbmFluids.HYDROGEN,3),new HbmFluidStack(HbmFluids.OXYGEN,7),0));manager.replaceRecipes(fixtures);long oldTime=level.getGameTime();var pos=helper.absolutePos(new BlockPos(136150,200,123000));
        try{for(int scenario=0;scenario<5;scenario++) {
            var host=new RadiolysisBlockEntity(pos,ModBlocks.MACHINE_RADIOLYSIS.get().defaultBlockState());host.setLevel(level);host.getInputTank().setTankType(HbmFluids.WATER);host.getInputTank().setFill(100);if(scenario>0)for(int slot=0;slot<10;slot++)host.getItems().setStackInSlot(slot,new ItemStack(ModItems.legacyItem("pellet_rtg_gold").get()));host.getOutputTank1().setTankType(HbmFluids.HYDROGEN);host.getOutputTank2().setTankType(HbmFluids.OXYGEN);int before1=scenario==2?host.getOutputTank1().getMaxFill()-2:0;int before2=scenario==3?host.getOutputTank2().getMaxFill()-6:0;host.getOutputTank1().setFill(before1);host.getOutputTank2().setFill(before2);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(scenario==4?12001:12000);RadiolysisBlockEntity.serverTick(level,pos,host.getBlockState(),host);boolean process=scenario==1;equal(process?0:100,host.getInputTank().getFill(),"source heat/cadence/two output capacity gate before100mB debit");equal(before1+(process?3:0),host.getOutputTank1().getFill(),"source radiolysis left exact product");equal(before2+(process?7:0),host.getOutputTank2().getFill(),"source radiolysis right exact product");equal(host.getHeat()*10L,host.getPower(),"source generated HE from actual pellet heat once");
        }}finally{manager.replaceRecipes(original);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaPhysicalBreak", timeoutTicks = 300)
    public static void paFiveCooledVariantsDropStoredInventoryOnceAndRebuildAfterRealDummyBreak(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.PA_SOURCE.get(),ModBlocks.PA_RFC.get(),ModBlocks.PA_QUADRUPOLE.get(),ModBlocks.PA_DIPOLE.get(),ModBlocks.PA_DETECTOR.get())) {
            var pos=helper.absolutePos(new BlockPos(135700+index++*64,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var state=block.defaultBlockState();var owner=(com.hbm.ntm.multiblock.MultiblockCoreBlock)block;var layout=owner.getMultiblockLayout(state,level,pos);level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"real complete PA source layout before break");var host=(PABlockEntity)level.getBlockEntity(pos);int slots=host.getItems().getSlots();for(int slot=0;slot<slots;slot++){var stack=new ItemStack(Items.DIAMOND);stack.getOrCreateTag().putString("source-drop","pa-stored");host.getItems().setStackInSlot(slot,stack);}host.setPower(217);var views=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();host.getCapability(ForgeCapabilities.ENERGY,Direction.UP).ifPresent(views::add);var broken=layout.offsets().stream().filter(offset->!offset.equals(BlockPos.ZERO)).findFirst().orElseThrow();
            for(var offset:layout.offsets())if(!offset.equals(BlockPos.ZERO)){var dummy=level.getBlockEntity(pos.offset(offset));if(dummy!=null)dummy.getCapability(ForgeCapabilities.ENERGY,Direction.UP).ifPresent(views::add);}
            try{level.destroyBlock(pos.offset(broken),false);check(level.getBlockEntity(pos)==null&&host.isRemoved(),"actual PA dummy break removes core host");var area=new net.minecraft.world.phys.AABB(pos).inflate(14);var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area);int count=drops.stream().filter(e->e.getItem().is(Items.DIAMOND)&&e.getItem().hasTag()&&"pa-stored".equals(e.getItem().getTag().getString("source-drop"))).mapToInt(e->e.getItem().getCount()).sum();if(count!=slots)failures.add(block+" stored inventory drop expected"+slots+" got"+count);for(var drop:drops)drop.discard();for(var view:views){equal(0,view.receiveEnergy(7,true),"old PA core/proxy FE simulate closed after actual break");equal(0,view.receiveEnergy(7,false),"old PA core/proxy FE actual closed after break");}
                level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var fresh=(PABlockEntity)level.getBlockEntity(pos);check(fresh!=null&&fresh!=host&&!fresh.isRemoved()&&com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"PA actual re-placement creates complete fresh host");equal(7,fresh.getCapability(ForgeCapabilities.ENERGY,Direction.UP).orElseThrow(AssertionError::new).receiveEnergy(7,false),"fresh source PA HE input resumes");for(var view:views)equal(0,view.receiveEnergy(7,false),"old source proxy view never rebinds to fresh core");equal(7,fresh.getPower(),"rebuild retains only fresh resource owner");
            }finally{if(level.getBlockEntity(pos) instanceof PABlockEntity fresh)for(int slot=0;slot<fresh.getItems().getSlots();slot++)fresh.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        check(failures.isEmpty(),"source PA inventory removal: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPneumaticDiskSnapshot")
    public static void pneumaticTubeBothVariantsKeepSourceDiskControlsAndTransientSoundCooldown(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(135600,200,123000));var field=PneumaticTubeBlockEntity.class.getDeclaredField("soundDelay");field.setAccessible(true);
        for(var block:List.of(ModBlocks.PNEUMATIC_TUBE.get(),ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get())) {
            var state=block.defaultBlockState();var host=(PneumaticTubeBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);host.setLevel(level);var seed=host.saveWithoutMetadata();seed.putByte("insertionDir",(byte)Direction.NORTH.ordinal());seed.putByte("ejectionDir",(byte)Direction.SOUTH.ordinal());seed.putInt("soundDelay",17);host.load(seed);host.compair().setFill(171);host.setRedstone(true);host.setWhitelist(true);host.setSendOrder((byte)2);host.setReceiveOrder((byte)1);var filter=new ItemStack(Items.IRON_PICKAXE);filter.setDamageValue(7);filter.getOrCreateTag().putString("ordinary","source-filter");host.setFilterStack(0,filter);if(host instanceof PaintableDuctBlockEntity paint)paint.setPaintedState(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);var disk=host.saveWithoutMetadata();check(!disk.contains("soundDelay"),"source pneumatic sound cooldown is transient for both variants");var fresh=(PneumaticTubeBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);fresh.setLevel(level);fresh.load(disk);equal(0,field.getInt(fresh),"source fresh pneumatic sound cooldown starts0");equal(171,fresh.compair().getFill(),"tube disk air exact");check(ItemStack.matches(filter,fresh.getFilterStack(0)),"tube disk ghost identity retains source metadata");check(fresh.getInsertionDirection()==Direction.NORTH&&fresh.getEjectionDirection()==Direction.SOUTH&&fresh.isRedstoneEnabled()&&fresh.getSendOrder()==2&&fresh.getReceiveOrder()==1,"tube disk directions/modes exact");var client=(PneumaticTubeBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);client.handleClientSyncTag(host.getClientSyncTag());equal(171,client.compair().getFill(),"tube runtime air reaches GUI getter");check(client.getInsertionDirection()==Direction.NORTH&&client.getEjectionDirection()==Direction.SOUTH&&client.isRedstoneEnabled()&&client.getSendOrder()==2&&client.getReceiveOrder()==1,"tube runtime directions/modes reach GUI/model getters");if(fresh instanceof PaintableDuctBlockEntity paint)check(paint.getPaintedState()!=null&&paint.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE)&&paint.getPaintedMeta()==3,"paintable tube disk paint state retains source values");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicFusionProductMetadata")
    public static void fusionTorusOutputChecksSourceMetadataBeforeConsumingRecipeResources(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var fixtures=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);var output=new ItemStack(Items.IRON_INGOT);output.setDamageValue(5);var extra=new com.hbm.ntm.recipe.GenericMachineRecipeExtraData(java.util.Optional.empty(),java.util.Optional.of(new com.hbm.ntm.recipe.GenericMachineRecipeExtraData.Fusion(0,0,0,0,0,0)));var recipe=new com.hbm.ntm.recipe.GenericMachineRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_fusion_metadata"),com.hbm.ntm.recipe.GenericMachineRecipe.Machine.FUSION_REACTOR,"logic_fusion_metadata",1,10,List.of(),List.of(),List.of(com.hbm.ntm.recipe.HbmItemOutput.of(output)),List.of(),List.of(),ItemStack.EMPTY,false,extra,null,null,-100);fixtures.add(recipe);manager.replaceRecipes(fixtures);var pos=helper.absolutePos(new BlockPos(135500,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var state=ModBlocks.FUSION_TORUS.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(FusionTorusBlockEntity)level.getBlockEntity(pos);
        try {for(int scenario=0;scenario<2;scenario++){var seed=host.saveWithoutMetadata();seed.putFloat("temperature",120);seed.putDouble("progress0",0);seed.putDouble("bonus0",0);host.load(seed);host.setPower(host.getMaxPower());check(host.selectRecipe(recipe.getInternalName()),"source fusion fixture recipe selected");var current=output.copy();current.setDamageValue(scenario==0?6:5);current.getOrCreateTag().putString("ordinary","source-existing");host.getItems().setStackInSlot(FusionTorusBlockEntity.SLOT_OUTPUT,current);long before=host.getPower();FusionTorusBlockEntity.serverTick(level,pos,state,host);equal(scenario==0?1:2,host.getItems().getStackInSlot(FusionTorusBlockEntity.SLOT_OUTPUT).getCount(),"source fusion true metadata mismatch blocks before output merge");equal(scenario==0?before:before-10,host.getPower(),"source fusion output gate precedes recipe HE debit");check(host.getItems().getStackInSlot(FusionTorusBlockEntity.SLOT_OUTPUT).getTag().getString("ordinary").equals("source-existing"),"source valid merge retains ordinary output NBT");}}
        finally{for(int slot=0;slot<host.getItems().getSlots();slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);manager.replaceRecipes(original);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicElectricalFiniteControls")
    public static void electricalFiniteControlsKeepGaugeWindowOrderSneakSwitchAndPaintCopyRoles(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(135400,200,123000));level.getChunkAt(pos);long oldTime=level.getGameTime();var state=ModBlocks.RED_CABLE_GAUGE.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var gauge=(RedCableGaugeBlockEntity)level.getBlockEntity(pos);HbmEnergyNodeBlockEntity.serverTick(level,pos,state,gauge);com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);var node=gauge.getEnergyNode();check(node!=null&&node.getPowerNet()!=null,"real gauge network fixture");var powerNet=node.getPowerNet();var provider=new com.hbm.ntm.energy.HbmEnergyStorage(1000);var receiver=new com.hbm.ntm.energy.HbmEnergyStorage(1000);powerNet.addProvider(provider);powerNet.addReceiver(receiver);
        try {long[] ticks={19,20,21,40};long[] moved={100,70,30,0};long[] displayed={0,100,100,100};for(int i=0;i<ticks.length;i++){((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(ticks[i]);provider.setPower(moved[i]);receiver.setPower(0);powerNet.resetTrackers();equal(moved[i],powerNet.update(),"actual native transfer supplies unique window sample");RedCableGaugeBlockEntity.serverTick(level,pos,state,gauge);equal(moved[i],gauge.getDeltaTick(),"gauge samples actual transfer");equal(displayed[i],gauge.getDeltaLastSecond(),"source closes prior window before including boundary tick");}node.setNet(null);RedCableGaugeBlockEntity.serverTick(level,pos,state,gauge);equal(100,gauge.getDeltaLastSecond(),"disconnected source gauge preserves previous rate");node.setNet(powerNet);
        }finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime);node.setNet(powerNet);level.removeBlock(pos,false);}
        var switchPos=pos.east(4);var block=ModBlocks.CABLE_SWITCH.get();level.setBlock(switchPos,block.defaultBlockState(),Block.UPDATE_ALL);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(switchPos),Direction.UP,switchPos,false);
        try{player.setShiftKeyDown(false);block.use(level.getBlockState(switchPos),level,switchPos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);var active=level.getBlockState(switchPos);check(active.getValue(com.hbm.ntm.block.PoweredRedCableBlock.ACTIVE),"normal source click enables switch");player.setShiftKeyDown(true);check(block.use(active,level,switchPos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit)==net.minecraft.world.InteractionResult.PASS,"source server sneak click passes");check(level.getBlockState(switchPos).equals(active),"sneak click does not toggle switch");}finally{player.setShiftKeyDown(false);level.removeBlock(switchPos,false);}
        var paintPos=pos.east(8);level.setBlock(paintPos,ModBlocks.RED_CABLE_PAINTABLE.get().defaultBlockState(),Block.UPDATE_ALL);var paint=(RedCablePaintableBlockEntity)level.getBlockEntity(paintPos);
        try{HbmEnergyNodeBlockEntity.serverTick(level,paintPos,paint.getBlockState(),paint);var original=paint.getEnergyNode();var source=new RedCablePaintableBlockEntity(paintPos,paint.getBlockState());source.setPaintedState(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),7);paint.pasteSettings(source.getSettings(level,paintPos),0,level,player,paintPos);check(paint.getPaintedState()!=null&&paint.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE)&&paint.getPaintedMeta()==7,"paint settings carry source block and metadata");HbmEnergyNodeBlockEntity.serverTick(level,paintPos,paint.getBlockState(),paint);check(paint.getEnergyNode()==original&&original.getConnectionPoints().size()==6,"paint copy preserves same six-way conductor graph");}finally{level.removeBlock(paintPos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicSourceMetadataProducts")
    public static void paRadiolysisAndElectrolyserProductsKeepSourceMetadataAndFixedByproductPositions(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(135300,200,123000));var failures=new ArrayList<String>();var recipes=level.getRecipeManager();var original=List.copyOf(recipes.getRecipes());var fixtures=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original.stream().filter(recipe->!(recipe instanceof com.hbm.ntm.recipe.ElectrolyserFluidRecipe)).toList());var output=new ItemStack(ModItems.PARTICLE_HIGGS.get());
        fixtures.add(new com.hbm.ntm.recipe.ParticleAcceleratorRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_pa_named_products"),com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),100,output,ItemStack.EMPTY,-100));
        fixtures.add(new com.hbm.ntm.recipe.ElectrolyserFluidRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_electrolyser_positions"),new HbmFluidStack(HbmFluids.WATER,100),null,null,List.of(new ItemStack(Items.DIAMOND,2),new ItemStack(Items.EMERALD)),1));recipes.replaceRecipes(fixtures);long oldTime=level.getGameTime();
        try {
            var source=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());source.setLevel(level);var detector=new PADetectorBlockEntity(pos,ModBlocks.PA_DETECTOR.get().defaultBlockState());detector.setLevel(level);var tag=detector.saveWithoutMetadata();tag.putFloat("temperature",123);detector.load(tag);detector.setPower(1_000_000);var named=output.copy();named.getOrCreateTag().putString("ordinary","source-product");var container=output.getCraftingRemainingItem();check(!container.isEmpty(),"real particle product needs container");container.getOrCreateTag().putString("ordinary","source-container");detector.getItems().setStackInSlot(1,container.copyWithCount(2));detector.getItems().setStackInSlot(3,named.copy());var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.BARRIER),new ItemStack(Items.DIRT));particle.addMomentum(100);detector.onParticleEnter(particle,Direction.EAST);if(detector.getItems().getStackInSlot(3).getCount()!=2||detector.getItems().getStackInSlot(1).getCount()!=1)failures.add("PA detector ordinary NBT wrongly blocks product/container");
            var radiolysis=new RadiolysisBlockEntity(pos,ModBlocks.MACHINE_RADIOLYSIS.get().defaultBlockState());radiolysis.setLevel(level);for(int slot=0;slot<10;slot++)radiolysis.getItems().setStackInSlot(slot,new ItemStack(ModItems.legacyItem("pellet_rtg_gold").get()));var contaminated=new ItemStack(Items.DIRT,2);contaminated.getOrCreateTag().putBoolean("ntmContagion",true);radiolysis.getItems().setStackInSlot(12,contaminated);var clean=new ItemStack(Items.DIRT,3);clean.getOrCreateTag().putString("ordinary","existing-clean");radiolysis.getItems().setStackInSlot(13,clean);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(12000);RadiolysisBlockEntity.serverTick(level,pos,radiolysis.getBlockState(),radiolysis);if(radiolysis.getItems().getStackInSlot(12).getCount()!=1||radiolysis.getItems().getStackInSlot(13).getCount()!=4)failures.add("Radiolysis sterilization wrongly compares ordinary NBT");
            var electro=new ElectrolyserBlockEntity(pos,ModBlocks.MACHINE_ELECTROLYSER.get().defaultBlockState());electro.setLevel(level);electro.getInputTank().setTankType(HbmFluids.WATER);electro.getInputTank().setFill(100);electro.setPower(100_000);electro.getItems().setStackInSlot(11,new ItemStack(Items.STONE));ElectrolyserBlockEntity.serverTick(level,pos,electro.getBlockState(),electro);if(electro.getInputTank().getFill()!=100||electro.getPower()!=100_000||!electro.getItems().getStackInSlot(12).isEmpty())failures.add("Electrolyser bypasses blocked source fixed byproduct11 via later free slots");
            electro.getItems().setStackInSlot(11,new ItemStack(Items.DIAMOND,3));electro.getItems().getStackInSlot(11).getOrCreateTag().putString("ordinary","existing-diamond");for(int slot=12;slot<=13;slot++)electro.getItems().setStackInSlot(slot,ItemStack.EMPTY);electro.getInputTank().setFill(100);electro.setPower(100_000);ElectrolyserBlockEntity.serverTick(level,pos,electro.getBlockState(),electro);if(electro.getInputTank().getFill()!=0||electro.getItems().getStackInSlot(11).getCount()!=5||!electro.getItems().getStackInSlot(12).is(Items.EMERALD))failures.add("Electrolyser named byproduct must merge at11 and second product stays12");
        }finally{recipes.replaceRecipes(original);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime);}
        check(failures.isEmpty(),"source product identity/positions: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaDipoleRouting")
    public static void paDipoleKeepsSourceMomentumDirectionsInlineExceptionAndBendingCosts(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(135200,200,123000));level.getChunkAt(pos);var source=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());source.setLevel(level);var dipole=new PADipoleBlockEntity(pos,ModBlocks.PA_DIPOLE.get().defaultBlockState());dipole.setLevel(level);var seed=dipole.saveWithoutMetadata();seed.putFloat("temperature",123);seed.putInt("dirLower",0);seed.putInt("dirUpper",1);seed.putInt("dirRedstone",2);seed.putInt("threshold",500);dipole.load(seed);dipole.getItems().setStackInSlot(1,new ItemStack(ModItems.PA_COIL_NIOBIUM.get()));
        var low=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.DIRT));low.addMomentum(100);low.addDistance(1);check(dipole.getExitDir(low)==Direction.NORTH,"below-threshold selects lower direction");dipole.setPower(25_000_000);dipole.onParticleEnter(low,Direction.EAST);check(low.invalid()&&source.getState()==PASourceBlockEntity.PAState.CRASH_NOPOWER,"short low-momentum bend requires100xHE and fails before mutation");equal(25_000_000,dipole.getPower(),"rejected bend does not spend HE");equal(1,low.distanceTraveled(),"rejected bend does not reset path");
        var high=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.DIRT));high.addMomentum(9000);high.addDistance(1);check(dipole.getExitDir(high)==Direction.EAST,"at-or-above threshold selects upper direction without power signal");level.setBlock(pos.east().above(3),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);check(dipole.getExitDir(high)==Direction.SOUTH,"actual source remote-port redstone overrides high-momentum upper direction");level.removeBlock(pos.east().above(3),false);dipole.setPower(1_000_000);dipole.onParticleEnter(high,Direction.EAST);check(!high.invalid(),"inline route bypasses coil max momentum and bending penalties");equal(0,dipole.getPower(),"inline exact1000000HE");equal(4,high.distanceTraveled(),"inline adds3 path distance");
        var turn=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.DIRT));turn.addMomentum(2000);turn.addDistance(21);var change=new net.minecraft.nbt.CompoundTag();change.putInt("dirUpper",0);dipole.handleClientSyncTag(change);dipole.setPower(1_000_000);dipole.onParticleEnter(turn,Direction.EAST);check(!turn.invalid(),"fully supported bend survives");equal(0,turn.distanceTraveled(),"source bend resets travelled distance");check(dipole.getParticleExitPos(turn).equals(pos.north(2))&&turn.dir()==Direction.NORTH,"source exit writes particle direction and coordinates");
        var control=new net.minecraft.nbt.CompoundTag();control.putInt("threshold",Integer.MAX_VALUE);control.putBoolean("lower",true);for(int i=0;i<4;i++)dipole.handleClientControl(null,control);equal(999_999_999,dipole.getThreshold(),"threshold control clamps to source maximum");equal(0,dipole.getDirLower(),"four direction control clicks wrap source4 states");var fresh=new PADipoleBlockEntity(pos,dipole.getBlockState());fresh.setLevel(level);fresh.load(dipole.saveWithoutMetadata());equal(dipole.getThreshold(),fresh.getThreshold(),"dipole threshold disk persistence");fresh.handleClientSyncTag(dipole.getClientSyncTag());equal(dipole.getDirUpper(),fresh.getDirUpper(),"dipole direction runtime getter");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicDeuteriumSnapshot")
    public static void deuteriumBothVariantsRestoreExactDiskResourcesAndRuntimeClientGetters(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(135100,200,123000));
        for(var block:List.of(ModBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get(),ModBlocks.MACHINE_DEUTERIUM_TOWER.get())) {
            var state=block.defaultBlockState();var host=(HbmEnergyAndFluidBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);host.setLevel(level);host.setPower(8123);var tanks=((HbmFluidUser)host).getAllTanks();tanks.get(0).setFill(731);tanks.get(1).setFill(19);var disk=host.saveWithoutMetadata();var fresh=(HbmEnergyAndFluidBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);fresh.setLevel(level);fresh.load(disk);equal(8123,fresh.getPower(),"source deuterium disk HE");equal(731,((HbmFluidUser)fresh).getAllTanks().get(0).getFill(),"source deuterium disk water");equal(19,((HbmFluidUser)fresh).getAllTanks().get(1).getFill(),"source deuterium disk heavywater");var client=(HbmEnergyAndFluidBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);client.handleClientSyncTag(host.getClientSyncTag());equal(8123,client.getPower(),"deuterium snapshot HE reaches overlay getter");equal(731,((HbmFluidUser)client).getAllTanks().get(0).getFill(),"deuterium snapshot water reaches overlay getter");equal(19,((HbmFluidUser)client).getAllTanks().get(1).getFill(),"deuterium snapshot product reaches overlay getter");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicMicrowaveCycle")
    public static void microwaveCycleKeepsSourceMetadataOutputIdentityAccountingAndFullRecovery(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);recipes.add(new net.minecraft.world.item.crafting.SmeltingRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_microwave_cycle"),"",net.minecraft.world.item.crafting.CookingBookCategory.FOOD,net.minecraft.world.item.crafting.Ingredient.of(Items.PORKCHOP),new ItemStack(Items.COOKED_PORKCHOP),0,10));manager.replaceRecipes(recipes);var pos=helper.absolutePos(new BlockPos(135000,200,123000));level.getChunkAt(pos);var state=ModBlocks.MACHINE_MICROWAVE.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(MicrowaveBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        try {items.setStackInSlot(0,new ItemStack(Items.PORKCHOP,2));var output=new ItemStack(Items.COOKED_PORKCHOP,63);output.getOrCreateTag().putString("ordinary","keep-existing");items.setStackInSlot(1,output);host.setPower(20_000);host.handleLegacyButton(null,0,MicrowaveBlockEntity.CONTROL_SPEED_UP);for(int tick=0;tick<150;tick++)MicrowaveBlockEntity.serverTick(level,pos,state,host);equal(300,host.getTime(),"source accepts item+metadata matching output despite ordinary NBT");equal(12_500,host.getPower(),"150 ticks exact7500HE debit");MicrowaveBlockEntity.serverTick(level,pos,state,host);equal(64,items.getStackInSlot(1).getCount(),"source output commit adds one");equal(1,items.getStackInSlot(0).getCount(),"source commit consumes exactly one input");equal(0,host.getTime(),"output saturation resets completed cycle progress");equal(12_500,host.getPower(),"completion tick with full output spends no next-cycle HE");check(items.getStackInSlot(1).getTag().getString("ordinary").equals("keep-existing"),"source merge retains existing output metadata");MicrowaveBlockEntity.serverTick(level,pos,state,host);equal(12_500,host.getPower(),"full output blocks and does not spend HE");items.extractItem(1,1,false);MicrowaveBlockEntity.serverTick(level,pos,state,host);equal(2,host.getTime(),"freed output resumes next source cycle");equal(12_450,host.getPower(),"resumed cycle spends one source50HE tick");var disk=host.saveWithoutMetadata();check(!disk.contains("cookTime"),"microwave cook progress is source transient");var fresh=new MicrowaveBlockEntity(pos,state);fresh.setLevel(level);fresh.load(disk);equal(0,fresh.getTime(),"fresh microwave disk progress restarts");equal(host.getPower(),fresh.getPower(),"fresh microwave disk energy exact");fresh.handleClientSyncTag(host.getClientSyncTag());equal(2,fresh.getTime(),"runtime microwave snapshot restores time");equal(1,fresh.getSpeed(),"runtime microwave snapshot restores speed");}
        finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);manager.replaceRecipes(original);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "paPortRefresh")
    public static void paRotatedPortsKeepLiveSubscriptionsAndSkipDuplicateUpdates(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(168808, 200, 168808);
        var chunk = level.getChunkAt(pos);
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pa_ports"));
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        level.addNewPlayer(player);
        boolean enabled = HbmMachinePerformanceCounters.isEnabled();
        try {
            HbmMachinePerformanceCounters.setEnabled(true);
            var facing = com.hbm.ntm.block.HorizontalMachineBlock.FACING;
            for (var block : List.of(ModBlocks.PA_SOURCE.get(), ModBlocks.PA_RFC.get(), ModBlocks.PA_QUADRUPOLE.get(),
                    ModBlocks.PA_DIPOLE.get(), ModBlocks.PA_DETECTOR.get(), ModBlocks.PA_BEAMLINE.get())) {
                var state = block.defaultBlockState().setValue(facing, Direction.NORTH);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var host = (PABlockEntity) level.getBlockEntity(pos);
                if (!(host instanceof PABeamlineBlockEntity)) host.getHotCoolant().setFill(80);
                for (int turn = 0; turn < 4; turn++) {
                    var previous = host.fluidPorts();
                    state = state.setValue(facing, state.getValue(facing).getClockWise());
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    check(host == level.getBlockEntity(pos), "rotation preserves the PA host");
                    var fluids = host.fluidPorts();
                    var energy = host.energyPorts();
                    equal(previous.size(), fluids.size(), "rotation preserves port count");
                    equal(fluids.size(), energy.size(), "same number of coolant and HE ports");
                    for (int i = 0; i < fluids.size(); i++) {
                        var old = previous.get(i);
                        var side = old.direction();
                        check(fluids.contains(new HbmFluidUtil.FluidPort(
                                old.offset().rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90),
                                side.getAxis().isVertical() ? side : side.getClockWise())), "rotated coolant port");
                        check(fluids.get(i).offset().equals(energy.get(i).offset())
                                && fluids.get(i).direction() == energy.get(i).direction(), "HE and coolant alignment");
                    }
                    var sync = host.getLegacyNetworkPackNtSyncState(host);
                    sync.reset();
                    host.serverTick();
                    var before = HbmMachinePerformanceCounters.snapshot();
                    chunk.setUnsaved(false);
                    host.serverTick();
                    var after = HbmMachinePerformanceCounters.snapshot();
                    check(energy == host.energyPorts() && fluids == host.fluidPorts(),
                            "unchanged orientation reuses both port lists");
                    equal(energy.size(), after.energyPortChecks() - before.energyPortChecks(), "all HE ports checked");
                    equal(2L * fluids.size(), after.fluidPortChecks() - before.fluidPortChecks(),
                            "all cold and hot ports checked again");
                    equal(1, sync.totalSent(), "one initial snapshot in range");
                    equal(1, sync.skippedDuplicates(), "unchanged snapshot suppressed");
                    check(!chunk.isUnsaved(), "unchanged running state does not dirty the chunk");
                }
            }
        } finally {
            HbmMachinePerformanceCounters.setEnabled(enabled);
            level.removeBlock(pos, false);
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "paSustainedRing", timeoutTicks = 1200)
    public static void paSustainedRingKeepsTenStepsPerTickAndExactNetworkDebits(GameTestHelper helper) {
        var level = helper.getLevel();
        var corner = new BlockPos(168014, 200, 168005);
        var hosts = new ArrayList<PABlockEntity>();
        level.getChunkAt(corner);
        level.getChunkAt(corner.east(6));
        try {
            // Four short sides span two chunks. A 15,000-momentum particle takes ten steps each tick.
            var pos = corner;
            var direction = Direction.EAST;
            for (int i = 0; i < 9; i++) {
                var block = i == 8 ? ModBlocks.PA_SOURCE.get()
                        : i % 2 == 0 ? ModBlocks.PA_DIPOLE.get() : ModBlocks.PA_BEAMLINE.get();
                if (i == 8) pos = corner.west(6);
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING,
                        direction.getClockWise());
                level.setBlock(pos, state, Block.UPDATE_ALL);
                ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block)
                        .completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
                var host = (PABlockEntity) level.getBlockEntity(pos);
                hosts.add(host);
                if (host instanceof PADipoleBlockEntity) {
                    var settings = host.saveWithoutMetadata();
                    settings.putFloat("temperature", 123);
                    settings.putInt("threshold", i == 0 ? 0 : 16000);
                    settings.putInt("dirLower", (i / 2 + 1) % 4);
                    settings.putInt("dirUpper", 1);
                    host.load(settings);
                    host.getItems().setStackInSlot(1, new ItemStack(ModItems.PA_COIL_CHLOROPHYTE.get()));
                    host.setPower(host.getMaxPower());
                }
                pos = pos.relative(direction, 3);
                if (i % 2 == 1) direction = direction.getClockWise();
            }
            var source = (PASourceBlockEntity) hosts.get(8);
            var hydrogen = new ItemStack(ModItems.PARTICLE_HYDROGEN.get());
            var copper = new ItemStack(ModItems.PARTICLE_COPPER.get());
            var particle = new PASourceBlockEntity.Particle(source, corner.south(), Direction.NORTH, hydrogen, copper);
            particle.addMomentum(15000);
            particle.addDistance(3); // Arriving from the northbound beamline.
            var disk = source.saveWithoutMetadata();
            measurePaCost("idle_source", source::serverTick);
            var unloaded = corner.east(12000);
            particle.move(unloaded);
            disk.put("particle", particle.write());
            source.load(disk);
            measurePaCost("paused_source", source::serverTick);
            check(source.getState() == PASourceBlockEntity.PAState.PAUSE_UNLOADED && !level.hasChunkAt(unloaded),
                    "ten-step source waits without a chunk ticket");
            particle.move(corner.south());
            disk.put("particle", particle.write());
            source.load(disk);
            measurePaCost("running_ring", () -> {
                for (int i = 0; i < 8; i += 2) {
                    var magnet = hosts.get(i);
                    magnet.transferFluid(HbmFluids.PERFLUOROMETHYL_COLD, 0, 5);
                    magnet.serverTick();
                    magnet.useUpFluid(HbmFluids.PERFLUOROMETHYL, 0, 5);
                    hosts.get(i + 1).serverTick();
                }
                source.serverTick();
                long spent = 0;
                for (int i = 0; i < 8; i += 2) {
                    var magnet = hosts.get(i);
                    spent += magnet.getMaxPower() - magnet.transferPower(magnet.getMaxPower());
                }
                equal(50_000_000L, spent, "five bends at tenfold short-side cost each tick");
            });
            check(source.getState() == PASourceBlockEntity.PAState.RUNNING, "ring keeps running");
            check(particle.write().equals(source.saveWithoutMetadata().getCompound("particle")),
                    "whole laps retain both inputs and return to the initial trajectory");
            for (int i = 0; i < 8; i += 2) {
                var magnet = hosts.get(i);
                check(magnet.isCool() && magnet.getHotCoolant().getFill() == 0 && magnet.getColdCoolant().getFill() == 0,
                        "sustained cooling remains balanced");
            }
            measurePaCost("recipe_hit_miss", () -> {
                equal(300, ParticleAcceleratorRecipeRegistry.getOutput(level, copper, hydrogen).momentum(), "PA hit");
                check(ParticleAcceleratorRecipeRegistry.getOutput(level, copper, copper) == null, "PA miss");
            });
            // Recheck the same idle source after all the shared tick paths have warmed up.
            disk.remove("particle");
            source.load(disk);
            measurePaCost("warmed_idle_source", source::serverTick);
            check(disk.equals(source.saveWithoutMetadata()), "steady idle leaves saved state unchanged");
        } finally {
            for (var host : hosts) level.removeBlock(host.getBlockPos(), false);
        }
        helper.succeed();
    }

    private static void measurePaCost(String phase, Runnable work) {
        // Reserve the long sampling loop for a dedicated run of this test.
        String selected = System.getProperty("hbm_ntm.gametest.names", "");
        if (selected.isBlank() || selected.contains(",")) {
            for (int i = 0; i < 64; i++) work.run();
            return;
        }
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        var meter = bean instanceof com.sun.management.ThreadMXBean m && m.isThreadAllocatedMemoryEnabled() ? m : null;
        int count = 512;
        long[] times = new long[15];
        long[] allocations = new long[times.length];
        for (int batch = -12; batch < times.length; batch++) {
            long bytes = meter == null ? 0 : meter.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            for (int i = 0; i < count; i++) work.run();
            long elapsed = System.nanoTime() - start;
            if (batch >= 0) {
                times[batch] = elapsed;
                allocations[batch] = meter == null ? -1 : (meter.getCurrentThreadAllocatedBytes() - bytes) / count;
            }
        }
        java.util.Arrays.sort(times);
        java.util.Arrays.sort(allocations);
        HbmNtm.LOGGER.info("PA_COST phase={} median_ns={} median_bytes={} batches={} calls_per_batch={}",
                phase, times[times.length / 2] / count, allocations[allocations.length / 2], times.length, count);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "paRecipeReload")
    public static void paBothRecipeLookupsFollowDatapackRemovalAndRestore(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var copper = new ItemStack(ModItems.PARTICLE_COPPER.get());
        var hydrogen = new ItemStack(ModItems.PARTICLE_HYDROGEN.get());
        var recipe = ParticleAcceleratorRecipeRegistry.getOutput(level, copper, hydrogen);
        check(recipe != null && recipe.output1Stack().is(ModItems.PARTICLE_AMAT.get()), "published PA recipe");
        try {
            var replacements = new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
            for (String suffix : List.of("z", "a")) {
                replacements.add(new com.hbm.ntm.recipe.ParticleAcceleratorRecipe(
                        new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "pa_priority_" + suffix),
                        recipe.input1(), recipe.input2(), suffix.equals("a") ? 111 : 222,
                        new ItemStack(Items.DIAMOND), ItemStack.EMPTY, -1));
            }
            manager.replaceRecipes(replacements);
            equal(111, ParticleAcceleratorRecipeRegistry.getOutput(level, copper, hydrogen).momentum(),
                    "first match by source order then id, independent of insertion and input order");
            var marked = copper.copy();
            marked.getOrCreateTag().putString("sample", "marked");
            var tagged = new com.hbm.ntm.recipe.ParticleAcceleratorRecipe(
                    new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "pa_tag_and_nbt"),
                    com.hbm.ntm.recipe.HbmIngredient.exact(marked),
                    com.hbm.ntm.recipe.HbmIngredient.of(net.minecraft.tags.ItemTags.PLANKS, 1),
                    125, new ItemStack(Items.DIAMOND), ItemStack.EMPTY, 0);
            var planks = new ItemStack(Items.OAK_PLANKS);
            check(tagged.matches(marked, planks) && tagged.matches(planks, marked)
                    && !tagged.matches(copper, planks) && !tagged.matches(marked, hydrogen),
                    "fixed-item prefilter preserves exact NBT and tag matching in either order");
            manager.replaceRecipes(original.stream().filter(row -> !row.getId().equals(recipe.id())).toList());
            check(ParticleAcceleratorRecipeRegistry.getOutput(level, copper, hydrogen) == null
                    && ParticleAcceleratorRecipeRegistry.getOutput(hydrogen, copper) == null
                    && ParticleAcceleratorRecipeRegistry.recipes().stream().noneMatch(row -> row.id().equals(recipe.id())),
                    "no hard-coded fallback after removing the recipe");
        } finally {
            manager.replaceRecipes(original);
        }
        equal(300, ParticleAcceleratorRecipeRegistry.getOutput(hydrogen, copper).momentum(), "recipe restored");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "idleProductionPower")
    public static void productionReceiversSaveCommittedHeAndFeAndRejectRetiredReferences(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(163208, 200, 162408);
        var chunk = level.getChunkAt(pos);
        for (var block : List.of(ModBlocks.MACHINE_ARC_WELDER.get(), ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(),
                ModBlocks.MACHINE_CHEMICAL_PLANT.get(), ModBlocks.MACHINE_ASSEMBLY_FACTORY.get(),
                ModBlocks.MACHINE_CHEMICAL_FACTORY.get(), ModBlocks.MACHINE_PRECASS.get(), ModBlocks.MACHINE_PUREX.get(),
                ModBlocks.MACHINE_CYCLOTRON.get(), ModBlocks.MACHINE_MIXER.get(), ModBlocks.MACHINE_SOLDERING_STATION.get(),
                ModBlocks.MACHINE_ARC_FURNACE.get(), ModBlocks.MACHINE_ELECTROLYSER.get(),
                ModBlocks.MACHINE_CENTRIFUGE.get(), ModBlocks.MACHINE_CRYSTALLIZER.get(),
                ModBlocks.MACHINE_INTAKE.get(), ModBlocks.MACHINE_MINING_LASER.get())) {
            var state = block.defaultBlockState();
            level.setBlock(pos, state, Block.UPDATE_ALL);
            try {
                var host = level.getBlockEntity(pos);
                var receiver = (HbmEnergyReceiver) host;
                var side = host instanceof IntakeBlockEntity ? Direction.NORTH : Direction.UP;
                var fe = host.getCapability(ForgeCapabilities.ENERGY, side).orElseThrow(AssertionError::new);
                receiver.setPower(0);
                chunk.setUnsaved(false);
                equal(80, fe.receiveEnergy(80, true), "FE preview " + block);
                equal(0, receiver.transferPower(0), "zero HE " + block);
                check(!chunk.isUnsaved() && receiver.getPower() == 0, "preview and zero leave idle core clean " + block);
                equal(80, fe.receiveEnergy(80, false), "FE accepted " + block);
                check(chunk.isUnsaved() && receiver.getPower() == 80, "idle FE receipt is saved " + block);
                chunk.setUnsaved(false);
                equal(0, receiver.transferPower(25), "HE accepted " + block);
                check(chunk.isUnsaved() && receiver.getPower() == 105, "idle HE receipt is saved " + block);
                var saved = host.saveWithoutMetadata();
                receiver.setPower(receiver.getMaxPower() - 3);
                chunk.setUnsaved(false);
                equal(4, receiver.transferPower(7), "native remainder " + block);
                check(chunk.isUnsaved() && receiver.getPower() == receiver.getMaxPower(), "partial credit " + block);
                chunk.setUnsaved(false);
                equal(7, receiver.transferPower(7), "full native receiver " + block);
                equal(0, fe.receiveEnergy(7, false), "full FE receiver " + block);
                check(!chunk.isUnsaved(), "rejected offers stay clean " + block);

                receiver.setPower(11);
                var fresh = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, state);
                boolean dynamicCapacity = host instanceof ArcWelderBlockEntity || host instanceof AssemblyMachineBlockEntity;
                if (dynamicCapacity) {
                    saved.putLong("maxPower", receiver.getMaxPower() * 2);
                }
                fresh.load(saved);
                var restored = (HbmEnergyReceiver) fresh;
                equal(105, restored.getPower(), "stored HE and FE survive reload " + block);
                if (dynamicCapacity) {
                    equal(saved.getLong("maxPower"), restored.getMaxPower(), "saved capacity restored " + block);
                }
                equal(restored.getMaxPower(), restored.getReceiverSpeed(), "receive rate restored before first tick " + block);
                level.removeBlockEntity(pos);
                level.setBlockEntity(fresh);
                check(host.isRemoved() && level.getBlockEntity(pos) == fresh, "same-position replacement " + block);
                chunk.setUnsaved(false);
                equal(7, receiver.transferPower(7), "removed receiver " + block);
                equal(0, fe.receiveEnergy(7, false), "removed FE " + block);
                host.clearRemoved();
                check(!((HbmLegacyLoadedTile) host).isLoaded() && ((HbmLegacyLoadedTile) fresh).isLoaded(),
                        "only the installed machine serves sided automation " + block);
                equal(7, receiver.transferPower(7), "superseded receiver " + block);
                equal(0, fe.receiveEnergy(7, true), "superseded FE preview " + block);
                equal(0, fe.receiveEnergy(7, false), "superseded FE commit " + block);
                check(!chunk.isUnsaved() && receiver.getPower() == 11 && restored.getPower() == 105,
                        "retired receiver cannot change either store " + block);
                host.setRemoved();
                equal(0, restored.transferPower(7), "live replacement accepts HE " + block);
                check(chunk.isUnsaved() && restored.getPower() == 112, "replacement saves only new credit " + block);
            } finally {
                chunk.setUnsaved(true);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "idleProductionPower")
    public static void outputOnlyMachinesPersistDrainsAndRejectReplacedPorts(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = new BlockPos(163272, 200, 162408);
        var chunk = level.getChunkAt(pos);
        for (var block : List.of(ModBlocks.FURNACE_COMBINATION.get(), ModBlocks.MACHINE_INTAKE.get(),
                ModBlocks.MACHINE_MINING_LASER.get(), ModBlocks.MACHINE_STORAGE_DRUM.get())) {
            var state = block.defaultBlockState();
            level.setBlock(pos, state, Block.UPDATE_ALL);
            try {
                var old = level.getBlockEntity(pos);
                var sender = (HbmStandardFluidSender) old;
                check(!(old instanceof HbmFluidReceiver), "sender has no native input " + block);
                var fluid = old.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
                var items = old.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElse(null);
                int productSlot = 0;
                MachinePollutionBuffers smoke = null;
                if (old instanceof CombinationOvenBlockEntity oven) {
                    oven.getTank().setTankType(HbmFluids.WATER);
                    oven.getItems().setStackInSlot(CombinationOvenBlockEntity.SLOT_OUTPUT, new ItemStack(Items.COAL, 2));
                    productSlot = 1;
                    // The separate smoke subscriber must notify the same owner as the public machine facade.
                    var field = CombinationOvenBlockEntity.class.getDeclaredField("pollution");
                    field.setAccessible(true);
                    smoke = (MachinePollutionBuffers) field.get(oven);
                } else if (old instanceof MiningLaserBlockEntity laser) {
                    laser.getItems().setStackInSlot(MiningLaserBlockEntity.SLOT_OUTPUT_START, new ItemStack(Items.DIAMOND, 2));
                } else if (old instanceof StorageDrumBlockEntity drum) {
                    drum.getItems().setStackInSlot(0, new ItemStack(ModItems.legacyItem("ingot_mercury").get()));
                } else {
                    check(items == null && !old.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).isPresent()
                            && !old.getCapability(ForgeCapabilities.ENERGY, Direction.UP).isPresent(),
                            "intake exposes only horizontal resource ports and no inventory");
                }
                if (!(old instanceof IntakeBlockEntity)) {
                    check(items != null && items.extractItem(productSlot, 1, true).getCount() == 1, "live output " + block);
                }
                var tanks = sender.getSendingTanks();
                for (int i = 0; i < tanks.size(); i++) {
                    var tank = tanks.get(i);
                    var type = tank.getTankType();
                    int pressure = tank.getPressure();
                    HbmStandardFluidSender port = smoke != null && i > 0 ? smoke : sender;
                    var id = block + " tank " + i;
                    // The smoke buffers expose a legacy FluidTank through the modern tank API.
                    var preview = tank.fillReport(type, 50, pressure, true);
                    check(preview.movedMb() == 50 && !preview.changed() && preview.before().equals(preview.after())
                            && tank.getFill() == 0, "fill preview " + id);
                    var filled = tank.fillReport(type, 50, pressure, false);
                    check(filled.changed() && filled.movedMb() == 50 && filled.before().fillMb() == 0
                            && filled.after().equals(tank.snapshot()) && tank.getFill() == 50, "fill snapshot " + id);
                    var drainPreview = tank.drainReport(10, true);
                    check(drainPreview.movedMb() == 10 && !drainPreview.changed()
                            && drainPreview.before().equals(drainPreview.after()) && tank.getFill() == 50, "drain preview " + id);
                    var drained = tank.drainReport(10, false);
                    check(drained.changed() && drained.movedMb() == 10 && drained.before().equals(filled.after())
                            && drained.after().equals(tank.snapshot()) && tank.getFill() == 40, "drain snapshot " + id);
                    chunk.setUnsaved(false);
                    equal(0, fluid.fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER, 3), FluidAction.EXECUTE),
                            "no Forge input " + block);
                    equal(40, port.getFluidAvailable(type, pressure), "correct output identity " + block);
                    equal(7, port.previewUseUpFluid(type, pressure, 7).movedMb(), "native drain preview " + block);
                    port.useUpFluid(type, pressure == 0 ? 1 : 0, 7);
                    check(!chunk.isUnsaved() && tank.getFill() == 40, "wrong pressure and preview stay clean " + block);
                    equal(7, port.useUpFluidReport(type, pressure, 7).movedMb(), "reported drain " + block);
                    equal(33, tank.getFill(), "reported drain debits the physical tank " + id);
                    check(chunk.isUnsaved(), "reported drain persisted " + id);
                    chunk.setUnsaved(false);
                    port.useUpFluid(type, pressure, 3);
                    equal(30, tank.getFill(), "direct drain debits the physical tank " + id);
                    check(chunk.isUnsaved(), "direct drain persisted " + id);
                }
                var fresh = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, state);
                var saved = old.saveWithoutMetadata();
                if (smoke != null) {
                    for (int i = 0; i < 3; i++) {
                        equal(30, saved.getInt("smoke" + i), "legacy smoke NBT " + i);
                    }
                }
                fresh.load(saved);
                level.removeBlockEntity(pos);
                level.setBlockEntity(fresh);
                old.clearRemoved();
                chunk.setUnsaved(false);
                if (items != null) check(items.extractItem(productSlot, 1, false).isEmpty(), "retired output " + block);
                check(fluid.drain(7, FluidAction.SIMULATE).isEmpty() && fluid.drain(7, FluidAction.EXECUTE).isEmpty(),
                        "retired Forge tank " + block);
                var live = ((HbmStandardFluidSender) fresh).getSendingTanks();
                equal(tanks.size(), live.size(), "preserved output count " + block);
                for (int i = 0; i < tanks.size(); i++) {
                    var tank = tanks.get(i);
                    var type = tank.getTankType();
                    int pressure = tank.getPressure();
                    HbmStandardFluidSender port = smoke != null && i > 0 ? smoke : sender;
                    equal(0, port.getFluidAvailable(type, pressure), "retired output unavailable " + block);
                    equal(0, port.useUpFluidReport(type, pressure, 7).movedMb(), "retired report " + block);
                    port.useUpFluid(type, pressure, 3);
                    check(tank.getFill() == 30 && live.get(i).getFill() == 30 && live.get(i).getTankType() == type
                            && live.get(i).getPressure() == pressure, "replacement preserves type, pressure and amount " + block);
                }
                check(!chunk.isUnsaved(), "retired references leave the replacement clean " + block);
                old.setRemoved();
                var first = live.get(0);
                if (HbmForgeFluidInterop.canExposeToForge(first)) {
                    var forge = fresh.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
                    equal(3, forge.drain(HbmFluidForgeMappings.toForge(first.getTankType(), 3), FluidAction.EXECUTE).getAmount(),
                            "replacement sends through Forge " + block);
                } else {
                    ((HbmStandardFluidSender) fresh).useUpFluid(first.getTankType(), first.getPressure(), 3);
                }
                check(chunk.isUnsaved() && first.getFill() == 27, "live replacement pays exactly once " + block);
            } finally {
                chunk.setUnsaved(true);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "idleProductionPower")
    public static void liquefactorKeepsBatteryAndOutputDebitsAndLocksRetiredHandles(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(163240, 200, 162408);
        var chunk = level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_LIQUEFACTOR.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        try {
            var old = (LiquefactorBlockEntity) level.getBlockEntity(pos);
            var battery = new ItemStack(ModItems.BATTERY_REDSTONE.get());
            var chargeable = (com.hbm.ntm.energy.HbmChargeableItem) battery.getItem();
            chargeable.setCharge(battery, 100);
            old.getItems().setStackInSlot(LiquefactorBlockEntity.SLOT_BATTERY, battery);
            chunk.setUnsaved(false);
            LiquefactorBlockEntity.serverTick(level, pos, state, old);
            check(chunk.isUnsaved() && old.getPower() == 100 && chargeable.getCharge(battery) == 0,
                    "idle machine saves the battery debit");
            var fe = old.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(AssertionError::new);
            var item = old.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
            var fluid = old.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
            var offer = new ItemStack(Items.ENDER_PEARL);
            check(item.insertItem(0, offer.copy(), true).isEmpty(), "live input accepts a liquefaction ingredient");
            chunk.setUnsaved(false);
            equal(7, fe.receiveEnergy(7, true), "FE preview");
            check(!chunk.isUnsaved() && old.getPower() == 100, "preview does not credit or dirty");
            equal(7, fe.receiveEnergy(7, false), "FE commit");
            check(chunk.isUnsaved() && old.getPower() == 107, "received FE");
            chunk.setUnsaved(false);
            equal(0, old.transferPower(9), "HE commit");
            check(chunk.isUnsaved() && old.getPower() == 116, "received HE");
            old.getTank().setTankType(HbmFluids.WATER);
            old.getTank().setFill(40);
            var water = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 7);
            chunk.setUnsaved(false);
            equal(0, fluid.fill(water, FluidAction.EXECUTE), "output remains drain-only");
            equal(7, fluid.drain(water, FluidAction.SIMULATE).getAmount(), "Forge drain preview");
            equal(7, old.previewUseUpFluid(HbmFluids.WATER, 0, 7).movedMb(), "native drain preview");
            old.useUpFluid(HbmFluids.NONE, 0, 7);
            check(!chunk.isUnsaved() && old.getTank().getFill() == 40, "preview and incompatible drain stay clean");
            equal(7, old.useUpFluidReport(HbmFluids.WATER, 0, 7).movedMb(), "reported drain");
            check(chunk.isUnsaved() && old.getTank().getFill() == 33, "reported drain persists");
            chunk.setUnsaved(false);
            old.useUpFluid(HbmFluids.WATER, 0, 3);
            check(chunk.isUnsaved() && old.getTank().getFill() == 30, "native drain persists");
            var disk = old.saveWithoutMetadata();
            var fresh = new LiquefactorBlockEntity(pos, state);
            fresh.load(disk);
            check(!disk.contains("Energy") && fresh.getPower() == 0, "source liquefactor charge is transient");
            var restored = fresh.getItems().getStackInSlot(LiquefactorBlockEntity.SLOT_BATTERY);
            check(restored.is(battery.getItem()) && chargeable.getCharge(restored) == 0
                    && fresh.getTank().getFill() == 30, "battery and output debits survive reload");
            level.removeBlockEntity(pos);
            level.setBlockEntity(fresh);
            chunk.setUnsaved(false);
            for (boolean revive : List.of(false, true)) {
                if (revive) old.clearRemoved();
                equal(7, old.transferPower(7), "retired HE remainder");
                equal(0, fe.receiveEnergy(7, true), "retired FE preview");
                equal(0, fe.receiveEnergy(7, false), "retired FE commit");
                check(!item.isItemValid(0, offer) && ItemStack.matches(offer, item.insertItem(0, offer.copy(), false)),
                        "retired item handler returns the whole stack");
                equal(0, old.getFluidAvailable(HbmFluids.WATER, 0), "retired availability");
                equal(0, old.previewUseUpFluid(HbmFluids.WATER, 0, 7).movedMb(), "retired preview");
                equal(0, old.useUpFluidReport(HbmFluids.WATER, 0, 7).movedMb(), "retired reported drain");
                old.useUpFluid(HbmFluids.WATER, 0, 3);
                check(fluid.drain(7, FluidAction.SIMULATE).isEmpty()
                        && fluid.drain(water, FluidAction.EXECUTE).isEmpty(), "retired Forge drain");
            }
            check(!chunk.isUnsaved() && old.getPower() == 116 && fresh.getPower() == 0
                    && old.getTank().getFill() == 30 && fresh.getTank().getFill() == 30,
                    "retired operations cannot spend either machine's resources");
            old.setRemoved();
            equal(7, fresh.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).orElseThrow(AssertionError::new)
                    .drain(water, FluidAction.EXECUTE).getAmount(), "replacement drains through Forge");
            check(chunk.isUnsaved() && fresh.getTank().getFill() == 23, "only the live machine pays the drain");
        } finally {
            chunk.setUnsaved(true);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "idleProductionPower")
    public static void welderSidedHandlersRejectRevivedCoreAfterReplacement(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 5, 1));
        var state = ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        try {
            var old = (ArcWelderBlockEntity) level.getBlockEntity(pos);
            old.getItems().setStackInSlot(ArcWelderBlockEntity.SLOT_OUTPUT, new ItemStack(Items.GOLD_INGOT, 3));
            old.getInputTank().setTankType(HbmFluids.WATER);
            old.getInputTank().setFill(11);
            old.setPower(17);
            var item = old.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            var fluid = old.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            var fe = old.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(AssertionError::new);
            var input = new ItemStack(Items.IRON_INGOT, 2);
            var water = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 5);
            check(item.isItemValid(0, input) && item.insertItem(0, input.copy(), true).isEmpty()
                    && item.extractItem(1, 1, true).is(Items.GOLD_INGOT), "live welder accepts input and exposes output");
            equal(5, fluid.fill(water, FluidAction.SIMULATE), "live fluid simulation");
            equal(7, fe.receiveEnergy(7, true), "live FE simulation");
            var saved = old.saveWithoutMetadata();
            var fresh = new ArcWelderBlockEntity(pos, state);
            fresh.load(saved);
            level.removeBlockEntity(pos);
            level.setBlockEntity(fresh);
            old.clearRemoved();
            try {
                check(!item.isItemValid(0, input) && !fluid.isFluidValid(0, water), "retired handlers reject offers");
                for (boolean simulate : List.of(true, false)) {
                    check(ItemStack.matches(input, item.insertItem(0, input.copy(), simulate))
                            && item.extractItem(1, 1, simulate).isEmpty(), "retired inventory cannot take or deliver items");
                    equal(0, fluid.fill(water, simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE), "retired fluid input");
                    equal(0, fe.receiveEnergy(7, simulate), "retired FE input");
                }
                equal(7, old.transferPower(7), "retired HE remainder");
                equal(5, old.transferFluid(HbmFluids.WATER, 0, 5), "retired fluid remainder");
                check(saved.equals(old.saveWithoutMetadata()) && saved.equals(fresh.saveWithoutMetadata()),
                        "cached handles leave both inventories, tanks and energy intact");
            } finally {
                old.setRemoved();
            }
            var live = fresh.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            check(live.insertItem(0, input.copy(), false).isEmpty()
                    && ItemStack.matches(input, fresh.getItems().getStackInSlot(ArcWelderBlockEntity.SLOT_INPUT_1))
                    && live.extractItem(1, 1, false).is(Items.GOLD_INGOT), "replacement still uses yellow input and common output");
            equal(5, fresh.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new)
                    .fill(water, FluidAction.EXECUTE), "replacement accepts fluid");
            equal(7, fresh.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(AssertionError::new)
                    .receiveEnergy(7, false), "replacement accepts FE");
            equal(0, fresh.transferPower(7), "replacement accepts HE");
            equal(31, fresh.getPower(), "HE and FE credit the replacement once each");
            equal(16, fresh.getInputTank().getFill(), "fluid credited once");
            check(saved.equals(old.saveWithoutMetadata()), "replacement does not share mutable inventory with old core");
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "paResourceChanges")
    public static void paIdleCoreSavesExternalChangesOnlyOnCommit(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(162408, 200, 162408);
        var chunk = level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.PA_RFC.get().defaultBlockState(), Block.UPDATE_ALL);
        try {
            var host = (PARfcBlockEntity) level.getBlockEntity(pos);
            var fe = host.getCapability(ForgeCapabilities.ENERGY, Direction.UP)
                    .orElseThrow(() -> new AssertionError("RFC energy capability"));
            host.getHotCoolant().setFill(100);
            chunk.setUnsaved(false);
            equal(80, fe.receiveEnergy(80, true), "FE preview");
            host.previewTransferFluid(HbmFluids.PERFLUOROMETHYL_COLD, 0, 16);
            host.previewUseUpFluid(HbmFluids.PERFLUOROMETHYL, 0, 17);
            host.useUpFluid(HbmFluids.PERFLUOROMETHYL_COLD, 0, 5);
            check(!chunk.isUnsaved(), "previews and rejected transfers leave the chunk clean");
            equal(80, fe.receiveEnergy(80, false), "FE accepted");
            check(chunk.isUnsaved(), "FE persisted");
            chunk.setUnsaved(false);
            equal(0, host.transferPower(25), "HE accepted");
            check(chunk.isUnsaved(), "HE persisted");
            chunk.setUnsaved(false);
            equal(0, host.transferFluid(HbmFluids.PERFLUOROMETHYL_COLD, 0, 16), "cold accepted");
            check(chunk.isUnsaved(), "cold persisted");
            chunk.setUnsaved(false);
            host.useUpFluid(HbmFluids.PERFLUOROMETHYL, 0, 17);
            check(chunk.isUnsaved(), "hot persisted");
            var fresh = new PARfcBlockEntity(pos, host.getBlockState());
            fresh.load(host.saveWithoutMetadata());
            equal(105, fresh.getPower(), "saved HE");
            equal(16, fresh.getColdCoolant().getFill(), "saved cold");
            equal(83, fresh.getHotCoolant().getFill(), "saved hot");
            chunk.setUnsaved(false);
            equal(8, host.transferFluidReport(HbmFluids.PERFLUOROMETHYL_COLD, 0, 8).movedMb(), "cold report");
            check(chunk.isUnsaved(), "reported cold transfer persisted");
            chunk.setUnsaved(false);
            equal(9, host.useUpFluidReport(HbmFluids.PERFLUOROMETHYL, 0, 9).movedMb(), "hot report");
            check(chunk.isUnsaved(), "reported hot transfer persisted");
            host.setRemoved();
            equal(7, host.transferPower(7), "removed receiver rejects HE");
            equal(7, host.transferFluid(HbmFluids.PERFLUOROMETHYL_COLD, 0, 7), "removed receiver rejects coolant");
            host.useUpFluid(HbmFluids.PERFLUOROMETHYL, 0, 7);
            equal(74, host.getHotCoolant().getFill(), "removed provider retains coolant");
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "paSplitChunk")
    public static void paLoadedEntranceWaitsForUnavailableCore(GameTestHelper helper) {
        var level = helper.getLevel();
        // Leave two blocks for neighbor updates so setup never reads the next chunk.
        var entry = new BlockPos(160013, 200, 160008);
        var core = entry.east(4);
        level.getChunkAt(entry);
        level.setBlock(entry, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        try {
            ((MultiblockDummyBlockEntity) level.getBlockEntity(entry)).setCorePos(core);
            check(!level.hasChunkAt(core), "adjacent core chunk starts unloaded");
            var source = new PASourceBlockEntity(entry.west(5), ModBlocks.PA_SOURCE.get().defaultBlockState());
            source.setLevel(level);
            var seed = source.saveWithoutMetadata();
            var particle = new PASourceBlockEntity.Particle(source, entry, Direction.EAST,
                    new ItemStack(Items.CHICKEN), new ItemStack(Items.CHICKEN));
            particle.addMomentum(3200);
            seed.put("particle", particle.write());
            source.load(seed);
            var chunk = level.getChunkAt(entry);
            chunk.setUnsaved(false);
            source.serverTick();
            check(!chunk.isUnsaved(), "stationary paused particle does not dirty its chunk");
            check(source.getState() == PASourceBlockEntity.PAState.PAUSE_UNLOADED
                    && particle.write().equals(source.saveWithoutMetadata().getCompound("particle"))
                    && !level.hasChunkAt(core), "split entrance pauses without loading the core or losing the particle");
            level.getChunkAt(core);
            source.serverTick();
            check(source.getState() == PASourceBlockEntity.PAState.CRASH_DERAIL
                    && !source.saveWithoutMetadata().contains("particle"), "loaded missing core still derails");
            var rfcState = ModBlocks.PA_RFC.get().defaultBlockState()
                    .setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.SOUTH);
            level.setBlock(core, rfcState, Block.UPDATE_ALL);
            var rfc = (PARfcBlockEntity) level.getBlockEntity(core);
            var cold = rfc.saveWithoutMetadata();
            cold.putFloat("temperature", 123);
            rfc.load(cold);
            rfc.setPower(PARfcBlockEntity.USAGE);
            source.load(seed);
            source.stepParticle();
            var resumed = source.saveWithoutMetadata().getCompound("particle");
            equal(3300, resumed.getInt("momentum"), "saved paused particle resumes when the core is available");
            equal(core.getX() + 5, resumed.getInt("x"), "resumed exit");
            equal(0, rfc.getPower(), "resumed RFC paid once");
        } finally {
            if (level.hasChunkAt(core)) level.removeBlock(core, false);
            level.removeBlock(entry, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "paLiveLine")
    public static void paRealLineSavesEveryPassAndConsumesCapsulesOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        var start = new BlockPos(161610, 200, 161608);
        var blocks = List.of(ModBlocks.PA_SOURCE.get(), ModBlocks.PA_RFC.get(), ModBlocks.PA_QUADRUPOLE.get(),
                ModBlocks.PA_RFC.get(), ModBlocks.PA_QUADRUPOLE.get(), ModBlocks.PA_RFC.get(),
                ModBlocks.PA_QUADRUPOLE.get(), ModBlocks.PA_BEAMLINE.get(), ModBlocks.PA_DIPOLE.get(),
                ModBlocks.PA_DETECTOR.get());
        int[] centers = {0, 9, 15, 21, 27, 33, 39, 42, 45, 51};
        var hosts = new ArrayList<PABlockEntity>();
        for (int i = -1; i <= 5; i++) level.getChunkAt(start.east(i * 16));
        try {
            for (int i = 0; i < blocks.size(); i++) {
                var pos = start.east(centers[i]);
                var block = blocks.get(i);
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, Direction.SOUTH);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block)
                        .completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
                var host = (PABlockEntity) level.getBlockEntity(pos);
                hosts.add(host);
                var seed = host.saveWithoutMetadata();
                seed.putFloat("temperature", 123);
                if (host instanceof PADipoleBlockEntity) seed.putInt("dirUpper", 1);
                host.load(seed);
                host.setPower(host.getUsage());
                if (host instanceof PAQuadrupoleBlockEntity || host instanceof PADipoleBlockEntity) {
                    host.getItems().setStackInSlot(1, new ItemStack(ModItems.PA_COIL_GOLD.get()));
                }
            }
            var source = (PASourceBlockEntity) hosts.get(0);
            var detector = (PADetectorBlockEntity) hosts.get(9);
            var beamline = (PABeamlineBlockEntity) hosts.get(7);
            var beamPos = beamline.getBlockPos();
            var player = new net.minecraftforge.common.util.FakePlayer(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pa_window"));
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, new ItemStack(ModItems.SCREWDRIVER.get()));
            var entrance = new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(beamPos.west()), Direction.UP, beamPos.west(), false);
            check(ModItems.SCREWDRIVER.get().useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, entrance))
                    .consumesAction() && beamline.hasWindow() && level.getBlockEntity(beamPos) == beamline
                    && level.getBlockState(beamPos).getValue(com.hbm.ntm.block.ParticleAcceleratorBlock.WINDOW),
                    "screwdriver opens the window from the entrance without replacing the beamline");
            var mirror = new PABeamlineBlockEntity(beamPos, beamline.getBlockState());
            mirror.handleUpdateTag(beamline.getUpdateTag());
            check(mirror.hasWindow() && mirror.getFlash(1) == 0, "open window starts dark");
            source.getItems().setStackInSlot(1, new ItemStack(ModItems.PARTICLE_COPPER.get()));
            source.getItems().setStackInSlot(2, new ItemStack(ModItems.PARTICLE_HYDROGEN.get()));
            detector.getItems().setStackInSlot(1, new ItemStack(ModItems.PARTICLE_EMPTY.get(), 2));
            source.serverTick();
            check(source.getItems().getStackInSlot(3).is(ModItems.PARTICLE_EMPTY.get())
                    && source.getItems().getStackInSlot(4).is(ModItems.PARTICLE_EMPTY.get()), "two source remainders");
            var chunk = level.getChunkAt(start);
            // No ongoing cooling/heating to mask missing dirty notifications for the trajectory.
            var launched = source.saveWithoutMetadata();
            launched.putFloat("temperature", 293);
            source.load(launched);
            for (int i = 1; i < hosts.size(); i++) {
                var host = hosts.get(i);
                var target = level.getChunkAt(host.getBlockPos());
                chunk.setUnsaved(false);
                target.setUnsaved(false);
                source.serverTick();
                check(chunk.isUnsaved(), "source saves particle movement or removal at " + i);
                check(host.getUsage() == 0 || target.isUnsaved(), "remote component saves debit at " + i);
                equal(0, host.getPower(), "exact debit at " + i);
                if (i == 3) source.load(source.saveWithoutMetadata());
            }
            check(source.getState() == PASourceBlockEntity.PAState.SUCCESS
                    && !source.saveWithoutMetadata().contains("particle"), "one completed particle");
            equal(300, source.getLastSpeed(), "three RFC passes");
            var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                beamline.serializeLegacyBufPacket(packet);
                mirror.deserializeLegacyBufPacket(packet);
            } finally {
                packet.release();
            }
            check(mirror.hasWindow() && mirror.getFlash(1) == 2, "real pass lights the open window");
            for (int i = 0; i < 8; i++) {
                mirror.clientTick();
                check(mirror.getFlash(0.5F) == 2.0F - (i + 0.5F) * 0.25F, "window flash interpolation");
            }
            check(mirror.getFlash(1) == 0 && mirror.hasWindow(), "window stays open after the flash");
            var exit = new net.minecraft.world.phys.BlockHitResult(
                    net.minecraft.world.phys.Vec3.atCenterOf(beamPos.east()), Direction.UP, beamPos.east(), false);
            check(ModItems.SCREWDRIVER.get().useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, exit))
                    .consumesAction() && !beamline.hasWindow()
                    && !level.getBlockState(beamPos).getValue(com.hbm.ntm.block.ParticleAcceleratorBlock.WINDOW),
                    "screwdriver closes the window from the exit");
            mirror.handleUpdateTag(beamline.getUpdateTag());
            check(!mirror.hasWindow(), "closed window syncs");
            equal(1, detector.getItems().getStackInSlot(1).getCount(), "one empty capsule consumed");
            check(detector.getItems().getStackInSlot(3).is(ModItems.PARTICLE_AMAT.get()), "published unordered recipe");
            source.serverTick();
            equal(1, detector.getItems().getStackInSlot(3).getCount(), "no repeated product");
        } finally {
            for (var host : hosts) level.removeBlock(host.getBlockPos(), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaSourceRemainder")
    public static void paSourceRequiresEmptyRemainderSlotsAndKeepsSourcePauseCrashOwnership(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(134900,200,123000));var state=ModBlocks.PA_SOURCE.get().defaultBlockState();var source=new PASourceBlockEntity(pos,state);source.setLevel(level);var seed=source.saveWithoutMetadata();seed.putFloat("temperature",123);source.load(seed);source.setPower(2_000_000);source.getItems().setStackInSlot(1,new ItemStack(Items.MILK_BUCKET));source.getItems().setStackInSlot(2,new ItemStack(Items.DIRT));source.getItems().setStackInSlot(3,new ItemStack(Items.BUCKET));var before=source.getItems().serializeNBT().copy();source.tryRun();check(before.equals(source.getItems().serializeNBT()),"source nonempty remainder slot blocks startup even with matching bucket");equal(2_000_000,source.getPower(),"blocked source pays no HE");check(!source.saveWithoutMetadata().contains("particle"),"blocked source creates no owned particle");
        source.getItems().setStackInSlot(3,ItemStack.EMPTY);source.tryRun();check(source.getItems().getStackInSlot(1).isEmpty()&&source.getItems().getStackInSlot(2).isEmpty(),"successful source transfers both inputs into owned particle");check(source.getItems().getStackInSlot(3).is(Items.BUCKET)&&source.getItems().getStackInSlot(3).getCount()==1,"source exactly one container remainder");equal(1_000_000,source.getPower(),"source exact startup HE debit");var disk=source.saveWithoutMetadata();check(disk.getCompound("particle").getCompound("input1").getString("id").equals("minecraft:milk_bucket"),"source particle retains original feed identity");
        var unloaded=pos.offset(10000,0,10000);check(!level.hasChunkAt(unloaded),"explicit unloaded particle target fixture");disk.put("particle",new PASourceBlockEntity.Particle(source,unloaded,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.BARRIER)).write());source.load(disk);var owned=source.saveWithoutMetadata().getCompound("particle").copy();source.stepParticle();check(source.getState()==PASourceBlockEntity.PAState.PAUSE_UNLOADED,"source pauses at unloaded path chunk");check(owned.equals(source.saveWithoutMetadata().getCompound("particle")),"unloaded pause retains exact particle resources/path");level.getChunkAt(unloaded);source.stepParticle();check(source.getState()==PASourceBlockEntity.PAState.CRASH_DERAIL,"loaded empty path resumes into source derail branch");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicProductionDiskTransient")
    public static void fiveProductionAlgorithmsKeepSourceDiskFieldsSeparateFromRuntimeSnapshots(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(134800,200,123000));var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.MACHINE_CENTRIFUGE.get(),ModBlocks.MACHINE_CRYSTALLIZER.get())) {
            var host=new ProcessingMachineBlockEntity(pos,block.defaultBlockState());host.setLevel(level);var runtime=new net.minecraft.nbt.CompoundTag();runtime.putLong("power",217);runtime.putInt("progress",17);runtime.putInt("duration",600);runtime.putBoolean("isOn",true);host.handleClientSyncTag(runtime);host.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));var disk=host.saveWithoutMetadata();boolean centrifuge=block==ModBlocks.MACHINE_CENTRIFUGE.get();
            if(disk.contains("progress")!=centrifuge||disk.contains("duration")||disk.contains("consumption")||disk.contains("isOn")||disk.contains("angle"))failures.add(centrifuge?"CENTRIFUGE only progress persists,derived runtime fields do not":"CRYSTALLIZER progress and derived runtime fields are transient");
            var fresh=new ProcessingMachineBlockEntity(pos,block.defaultBlockState());fresh.setLevel(level);fresh.load(disk);equal(217,fresh.getPower(),"processing disk HE exact");equal(3,fresh.getItems().getStackInSlot(0).getCount(),"processing disk inventory exact");if(fresh.getProgress()!=(centrifuge?17:0))failures.add("processing source per-variant reload progress");fresh.handleClientSyncTag(host.getClientSyncTag());equal(17,fresh.getProgress(),"both processing runtime snapshots retain progress");
        }
        var shredder=new ShredderBlockEntity(pos,ModBlocks.MACHINE_SHREDDER.get().defaultBlockState());shredder.setLevel(level);var shredSeed=new net.minecraft.nbt.CompoundTag();shredSeed.putInt("progress",17);shredSeed.putLong("powerTime",217);shredder.load(shredSeed);shredder.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));var shredDisk=shredder.saveWithoutMetadata();if(shredDisk.contains("progress"))failures.add("SHREDDER progress is source transient");var freshShred=new ShredderBlockEntity(pos,shredder.getBlockState());freshShred.setLevel(level);freshShred.load(shredDisk);equal(217,freshShred.getPower(),"shredder disk HE exact");equal(3,freshShred.getItems().getStackInSlot(0).getCount(),"shredder disk inventory exact");if(freshShred.getProgress()!=0)failures.add("SHREDDER disk reload progress must restart0");
        var pa=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());pa.setLevel(level);var paSeed=new net.minecraft.nbt.CompoundTag();paSeed.put("particle",new PASourceBlockEntity.Particle(pa,pos.east(8),Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.BARRIER)).write());pa.load(paSeed);paSeed.putInt("debugSpeed",700);paSeed.putInt("lastSpeed",600);paSeed.putInt("state",PASourceBlockEntity.PAState.SUCCESS.ordinal());pa.handleClientSyncTag(paSeed);pa.setPower(217);var paDisk=pa.saveWithoutMetadata();if(paDisk.contains("debugSpeed")||paDisk.contains("lastSpeed")||paDisk.contains("state"))failures.add("PA_SOURCE status/speed displays are source transient");var freshPa=new PASourceBlockEntity(pos,pa.getBlockState());freshPa.setLevel(level);freshPa.load(paDisk);check(paDisk.getCompound("particle").equals(freshPa.saveWithoutMetadata().getCompound("particle")),"PA source live particle ownership/path survives disk");equal(217,freshPa.getPower(),"PA disk HE exact");if(freshPa.getState()!=PASourceBlockEntity.PAState.IDLE||freshPa.getDebugSpeed()!=0||freshPa.getLastSpeed()!=0)failures.add("PA_SOURCE fresh disk display defaults");freshPa.handleClientSyncTag(pa.getClientSyncTag());equal(700,freshPa.getDebugSpeed(),"PA runtime speed snapshot retained");check(freshPa.getState()==PASourceBlockEntity.PAState.SUCCESS,"PA runtime status snapshot retained");
        var ammo=new AmmoPressBlockEntity(pos,ModBlocks.MACHINE_AMMO_PRESS.get().defaultBlockState());ammo.setLevel(level);var ammoSeed=new net.minecraft.nbt.CompoundTag();ammoSeed.putInt("playAnimation",7);ammoSeed.putInt("recipe",2);ammo.handleClientSyncTag(ammoSeed);ammo.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));var ammoDisk=ammo.saveWithoutMetadata();for(var key:List.of("playAnimation","animState","lift","press"))if(ammoDisk.contains(key))failures.add("AMMO_PRESS source transient "+key);var freshAmmo=new AmmoPressBlockEntity(pos,ammo.getBlockState());freshAmmo.setLevel(level);freshAmmo.load(ammoDisk);equal(3,freshAmmo.getItems().getStackInSlot(0).getCount(),"ammo source inventory survives disk");if(freshAmmo.getClientSyncTag().getInt("playAnimation")!=0)failures.add("AMMO_PRESS disk animation restarts0");freshAmmo.handleClientSyncTag(ammo.getClientSyncTag());equal(7,freshAmmo.getClientSyncTag().getInt("playAnimation"),"ammo runtime animation snapshot retained");equal(2,freshAmmo.getClientSyncTag().getInt("recipe"),"ammo selected recipe persists");
        var refueler=new RefuelerBlockEntity(pos,ModBlocks.REFUELER.get().defaultBlockState());refueler.setLevel(level);var refSeed=new net.minecraft.nbt.CompoundTag();refSeed.putBoolean("isOperating",true);refSeed.putInt("operatingTime",7);refSeed.putDouble("fillLevel",0.7);refSeed.putDouble("prevFillLevel",0.6);refueler.handleClientSyncTag(refSeed);refueler.getAllTanks().get(0).setFill(37);var refDisk=refueler.saveWithoutMetadata();for(var key:List.of("isOperating","operatingTime","fillLevel","prevFillLevel"))if(refDisk.contains(key))failures.add("REFUELER source transient "+key);var freshRef=new RefuelerBlockEntity(pos,refueler.getBlockState());freshRef.setLevel(level);freshRef.load(refDisk);equal(37,freshRef.getAllTanks().get(0).getFill(),"refueler source fuel survives disk");if(freshRef.getClientSyncTag().getBoolean("isOperating")||freshRef.getClientSyncTag().getInt("operatingTime")!=0)failures.add("REFUELER fresh disk operation defaults");freshRef.handleClientSyncTag(refueler.getClientSyncTag());check(freshRef.getClientSyncTag().getBoolean("isOperating"),"refueler runtime operating snapshot retained");
        check(failures.isEmpty(),"source disk/runtime differences: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaFailureOrdering")
    public static void paRfcAndQuadrupoleKeepSourceFailurePrecedenceAndExactValidDebits(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(134700,200,123000));var source=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());source.setLevel(level);
        var rfc=new PARfcBlockEntity(pos.east(16),ModBlocks.PA_RFC.get().defaultBlockState());rfc.setLevel(level);
        for(int scenario=0;scenario<3;scenario++) {
            var state=rfc.saveWithoutMetadata();state.putFloat("temperature",scenario==0?293:123);rfc.load(state);rfc.setPower(scenario==0?0:scenario==1?PARfcBlockEntity.USAGE-1:PARfcBlockEntity.USAGE);source.updateState(PASourceBlockEntity.PAState.RUNNING);var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.DIRT));particle.addMomentum(100);particle.addDistance(7);rfc.onParticleEnter(particle,Direction.EAST);
            if(scenario<2){check(particle.invalid()&&source.getState()==PASourceBlockEntity.PAState.CRASH_NOPOWER,"RFC later no-power overwrites cooling failure");equal(100,particle.momentum(),"failed RFC leaves momentum");equal(7,particle.distanceTraveled(),"failed RFC leaves path distance");equal(scenario==0?0:PARfcBlockEntity.USAGE-1,rfc.getPower(),"failed RFC pays no HE");}
            else{check(!particle.invalid(),"valid RFC particle survives");equal(200,particle.momentum(),"source RFC momentum gain100");equal(100,particle.defocus(),"source RFC defocus100");equal(16,particle.distanceTraveled(),"source RFC distance+9");equal(0,rfc.getPower(),"source RFC exact2500000HE debit");}
        }
        var quad=new PAQuadrupoleBlockEntity(pos.east(32),ModBlocks.PA_QUADRUPOLE.get().defaultBlockState());quad.setLevel(level);
        for(int scenario=0;scenario<4;scenario++){
            var state=quad.saveWithoutMetadata();state.putFloat("temperature",scenario==0?293:123);quad.load(state);quad.getItems().setStackInSlot(PAQuadrupoleBlockEntity.SLOT_COIL,scenario==0?ItemStack.EMPTY:new ItemStack(ModItems.PA_COIL_NIOBIUM.get()));quad.setPower(scenario<=1?0:10_000_000);source.updateState(PASourceBlockEntity.PAState.RUNNING);var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.DIRT),new ItemStack(Items.DIRT));particle.addMomentum(scenario==1?9000:100);particle.defocus(200);particle.addDistance(7);quad.onParticleEnter(particle,Direction.EAST);
            if(scenario==0)check(particle.invalid()&&source.getState()==PASourceBlockEntity.PAState.CRASH_NOCOIL,"quad final missing-coil overwrites cooling/power failures");
            else if(scenario==1)check(particle.invalid()&&source.getState()==PASourceBlockEntity.PAState.CRASH_OVERSPEED,"quad final overspeed overwrites power failure");
            else{check(!particle.invalid(),"below-min quad accepts particle with tenfold charge");equal(0,quad.getPower(),"source below-min quad exact10000000HE debit");equal(100,particle.defocus(),"source quad focus100");equal(10,particle.distanceTraveled(),"source quad distance+3");}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicPaDetectorBlocked")
    public static void paDetectorBlockedOutputKeepsSourceConsumedParticleAndSuccessWithoutProducts(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new com.hbm.ntm.recipe.ParticleAcceleratorRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_pa_blocked"),com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),100,new ItemStack(Items.DIAMOND),ItemStack.EMPTY,-100));manager.replaceRecipes(recipes);
        var pos=helper.absolutePos(new BlockPos(134600,200,123000));var source=new PASourceBlockEntity(pos,ModBlocks.PA_SOURCE.get().defaultBlockState());source.setLevel(level);var detector=new PADetectorBlockEntity(pos.east(16),ModBlocks.PA_DETECTOR.get().defaultBlockState());detector.setLevel(level);var cold=detector.saveWithoutMetadata();cold.putFloat("temperature",123);detector.load(cold);
        try {for(int blocked=0;blocked<2;blocked++) {
            var observer=new com.hbm.saveddata.satellites.SatelliteDetector();observer.onCommand(level,"survey");observer.onCommand(level,"count");int burstCount=Integer.parseInt(observer.tx);source.updateState(PASourceBlockEntity.PAState.RUNNING);detector.setPower(2_000_000);detector.getItems().setStackInSlot(PADetectorBlockEntity.SLOT_OUTPUT_1,blocked==0?new ItemStack(Items.DIAMOND,64):ItemStack.EMPTY);var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(Items.BARRIER),new ItemStack(Items.DIRT));particle.addMomentum(100);detector.onParticleEnter(particle,Direction.EAST);check(particle.invalid(),"detector always consumes source particle");equal(1_000_000,detector.getPower(),"matching detector pays source HE even if output full");equal(blocked==0?64:1,detector.getItems().getStackInSlot(PADetectorBlockEntity.SLOT_OUTPUT_1).getCount(),"blocked detector never overwrites products; freed output accepts next particle");check(source.getState()==PASourceBlockEntity.PAState.SUCCESS,"source matching recipe reports SUCCESS even when output cannot accept");observer.onCommand(level,"survey");observer.onCommand(level,"count");equal(burstCount+1,Integer.parseInt(observer.tx),"blocked and successful matching particles both report source satellite event");
        }
            var expected=List.of(PASourceBlockEntity.PAState.CRASH_DEFOCUS,PASourceBlockEntity.PAState.CRASH_NOPOWER,PASourceBlockEntity.PAState.CRASH_NOCOOL,PASourceBlockEntity.PAState.CRASH_NORECIPE,PASourceBlockEntity.PAState.CRASH_UNDERSPEED);
            for(int scenario=0;scenario<5;scenario++) {
                var stateTag=detector.saveWithoutMetadata();stateTag.putFloat("temperature",scenario==2?293:123);detector.load(stateTag);detector.setPower(scenario==1?999_999:2_000_000);detector.getItems().setStackInSlot(PADetectorBlockEntity.SLOT_OUTPUT_1,ItemStack.EMPTY);source.updateState(PASourceBlockEntity.PAState.RUNNING);var particle=new PASourceBlockEntity.Particle(source,pos,Direction.EAST,new ItemStack(scenario==3?Items.STONE:Items.BARRIER),new ItemStack(Items.DIRT));particle.addMomentum(scenario==4?99:100);if(scenario==0)particle.defocus(1);detector.onParticleEnter(particle,Direction.EAST);check(particle.invalid()&&source.getState()==expected.get(scenario),"source detector ordered finite validation branch: "+scenario);equal(scenario==1?999_999:scenario>=3?1_000_000:2_000_000,detector.getPower(),"source detector HE debit location relative to validation");check(detector.getItems().getStackInSlot(PADetectorBlockEntity.SLOT_OUTPUT_1).isEmpty(),"failed source detector never creates product");
            }
        }finally{manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicFelVisibleHazard")
    public static void felVisibleHazardUsesExactSourceBlindnessDurationAndFireFallthrough(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(134300,200,123000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var state=ModBlocks.MACHINE_FEL.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING,Direction.EAST);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(FelBlockEntity)level.getBlockEntity(pos);var pig=net.minecraft.world.entity.EntityType.PIG.create(level);check(pig!=null,"living target fixture");
        try {
            host.getItems().setStackInSlot(FelBlockEntity.SLOT_CRYSTAL,new ItemStack(ModItems.LASER_CRYSTAL_BISMUTH.get()));host.setPower(1_000_000);host.handleLegacyButton(null,0,FelBlockEntity.CONTROL_POWER);level.setBlock(pos.east(7).above(),net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(),Block.UPDATE_ALL);FelBlockEntity.serverTick(level,pos,state,host);
            pig.moveTo(pos.getX()+5.5,pos.getY()+0.2,pos.getZ()+0.5,0,0);pig.setNoAi(true);level.addFreshEntity(pig);FelBlockEntity.serverTick(level,pos,state,host);var effect=pig.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);check(effect!=null,"source VISIBLE applies blindness");equal(60*60*65536,effect.getDuration(),"source VISIBLE blindness is exact 60*60*65536 ticks");equal(200,pig.getRemainingFireTicks(),"VISIBLE falls through source ten-second fire branch");
        } finally {pig.discard();host.getItems().setStackInSlot(FelBlockEntity.SLOT_CRYSTAL,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(pos.east(7).above(),false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicFelSilexLoot", timeoutTicks = 300)
    public static void felMalformedSilexReturnsInventoryAndUsesCurrentDatapackReplacementLoot(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var manager=level.getServer().getLootData();var field=java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields()).filter(f->java.util.Map.class.isAssignableFrom(f.getType())&&f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();field.setAccessible(true);var previous=field.get(manager);
        @SuppressWarnings("unchecked") var changed=new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>,Object>)previous);
        try {for(int mode=0;mode<2;mode++) {
            var pos=helper.absolutePos(new BlockPos(134400+mode*64,200,123000));var core=pos.east(6);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
            var felState=ModBlocks.MACHINE_FEL.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING,Direction.EAST);var silexState=ModBlocks.MACHINE_SILEX.get().defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING,Direction.NORTH);
            level.setBlock(pos,felState,Block.UPDATE_ALL);level.setBlock(core,silexState,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)ModBlocks.MACHINE_SILEX.get()).completeDirectMultiblockPlacement(level,core,silexState,null,new ItemStack(ModBlocks.MACHINE_SILEX.get()));var host=(FelBlockEntity)level.getBlockEntity(pos);var silex=(SilexBlockEntity)level.getBlockEntity(core);silex.getItems().setStackInSlot(SilexBlockEntity.SLOT_INPUT,new ItemStack(Items.GRAVEL));
            if(mode==1){changed.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,ModBlocks.MACHINE_SILEX.get().getLootTable()),net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND))).build());field.set(manager,java.util.Map.copyOf(changed));}
            try {host.getItems().setStackInSlot(FelBlockEntity.SLOT_CRYSTAL,new ItemStack(ModItems.LASER_CRYSTAL_CO2.get()));host.setPower(1_000_000);host.handleLegacyButton(null,0,FelBlockEntity.CONTROL_POWER);FelBlockEntity.serverTick(level,pos,felState,host);check(!(level.getBlockEntity(core) instanceof SilexBlockEntity),"malformed perpendicular SILEX is dismantled");var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos.offset(-2,-1,-2),core.offset(3,4,3)));equal(1,drops.stream().filter(e->e.getItem().is(Items.GRAVEL)).mapToInt(e->e.getItem().getCount()).sum(),"source inventory drops exactly once");var expected=mode==0?ModBlocks.MACHINE_SILEX.get().asItem():Items.DIAMOND;equal(1,drops.stream().filter(e->e.getItem().is(expected)).mapToInt(e->e.getItem().getCount()).sum(),"malformed SILEX replacement follows current server block loot table");for(var drop:drops)drop.discard();}
            finally {host.getItems().setStackInSlot(FelBlockEntity.SLOT_CRYSTAL,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(core,false);}
        }}finally{field.set(manager,previous);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicElectricalRecovery", timeoutTicks = 300)
    public static void electricalSupportFreshDiskRestoresOnlySourceStateAndRebuildsLiveNodes(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.RED_CABLE.get(),ModBlocks.RED_CABLE_CLASSIC.get(),ModBlocks.RED_WIRE_COATED.get(),ModBlocks.RED_CABLE_BOX.get(),ModBlocks.RED_CABLE_PAINTABLE.get(),ModBlocks.RED_CABLE_GAUGE.get(),ModBlocks.CABLE_SWITCH.get(),ModBlocks.CABLE_DETECTOR.get())) {
            var pos=helper.absolutePos(new BlockPos(133800+index++*16,200,123000));level.getChunkAt(pos);var state=block.defaultBlockState();
            if(block instanceof com.hbm.ntm.block.PoweredRedCableBlock)state=state.setValue(com.hbm.ntm.block.PoweredRedCableBlock.ACTIVE,true);
            level.setBlock(pos,state,Block.UPDATE_ALL);var host=(HbmEnergyNodeBlockEntity)level.getBlockEntity(pos);
            try {
                if(host instanceof RedCablePaintableBlockEntity paint){
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.level.block.Blocks.STONE));
                    block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));
                    check(paint.getPaintedState()!=null&&paint.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE),"source held normal cube paints cable");equal(1,player.getMainHandItem().getCount(),"paint operation preserves held item");
                    var tool=(com.hbm.ntm.api.block.Toolable)block;boolean overlay=host.getBlockState().getValue(com.hbm.ntm.block.RedCablePaintableBlock.OVERLAY);tool.onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER);check(overlay!=host.getBlockState().getValue(com.hbm.ntm.block.RedCablePaintableBlock.OVERLAY),"defuser changes overlay only");
                }
                HbmEnergyNodeBlockEntity.serverTick(level,pos,host.getBlockState(),host);var previous=host.getEnergyNode();check(previous!=null&&!previous.isExpired(),"live source conductor node before disk recovery");var disk=host.saveWithoutMetadata();state=host.getBlockState();
                host.setRemoved();check(previous.isExpired(),"retired conductor invalidates old runtime node");var fresh=(HbmEnergyNodeBlockEntity)((net.minecraft.world.level.block.EntityBlock)block).newBlockEntity(pos,state);fresh.setLevel(level);fresh.load(disk);level.setBlockEntity(fresh);fresh.onLoad();HbmEnergyNodeBlockEntity.serverTick(level,pos,state,fresh);check(fresh.getEnergyNode()!=null&&fresh.getEnergyNode()!=previous&&!fresh.getEnergyNode().isExpired(),"fresh disk host reconstructs source node instead of restoring old graph reference");
                if(fresh instanceof RedCablePaintableBlockEntity paint){check(paint.getPaintedState()!=null&&paint.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE),"paint survives fresh disk recovery");var client=new RedCablePaintableBlockEntity(pos,state);client.handleUpdateTag(paint.getUpdateTag());check(client.getPaintedState()!=null&&client.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE),"paint snapshot reaches model getter");((com.hbm.ntm.api.block.Toolable)block).onToolUse(level,player,pos,Direction.UP,net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER);check(paint.getPaintedState()==null,"source screwdriver removes recovered paint");}
            } finally {player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        for(var block:List.of(ModBlocks.CAPACITOR_COPPER.get(),ModBlocks.CAPACITOR_GOLD.get(),ModBlocks.CAPACITOR_NIOBIUM.get(),ModBlocks.CAPACITOR_TANTALIUM.get(),ModBlocks.CAPACITOR_SCHRABIDATE.get())) {
            var pos=helper.absolutePos(new BlockPos(134000+index++*16,200,123000));var state=block.defaultBlockState();var host=new CapacitorBlockEntity(pos,state);host.setLevel(level);host.setPower(217);var disk=host.saveWithoutMetadata();var fresh=new CapacitorBlockEntity(pos,state);fresh.setLevel(level);fresh.load(disk);equal(217,fresh.getPower(),"each capacitor disk restores stored HE");equal(host.getMaxPower(),fresh.getMaxPower(),"each capacitor disk restores material capacity");equal(host.getMaxPower()/100,fresh.getReceiverSpeed(),"source receiver rate rebuilt from restored capacity");equal(host.getMaxPower()/300,fresh.getProviderSpeed(),"source provider rate rebuilt from restored capacity");var portable=new net.minecraft.nbt.CompoundTag();host.writePersistentState(portable);fresh.setPower(0);fresh.readPersistentState(portable);equal(217,fresh.getPower(),"source portable state restores HE");host.transferPower(17);host.usePower(7);fresh.handleClientSyncTag(host.getClientSyncTag());equal(host.getPower(),fresh.getPower(),"capacitor snapshot reaches HE getter");equal(host.getPowerReceived(),fresh.getPowerReceived(),"capacitor snapshot reaches received-rate getter");equal(host.getPowerSent(),fresh.getPowerSent(),"capacitor snapshot reaches sent-rate getter");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicMicrowaveAccident")
    public static void microwaveAccidentKeepsSourceGatesAndEntityOnlyExplosion(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());
        var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new net.minecraft.world.item.crafting.SmeltingRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_microwave_food"),"",net.minecraft.world.item.crafting.CookingBookCategory.FOOD,net.minecraft.world.item.crafting.Ingredient.of(Items.PORKCHOP),new ItemStack(Items.COOKED_PORKCHOP),0,10));
        manager.replaceRecipes(recipes);var pos=helper.absolutePos(new BlockPos(133600,200,123000));level.getChunkAt(pos);
        var state=ModBlocks.MACHINE_MICROWAVE.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(MicrowaveBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        try {
            for(var side:Direction.values())level.setBlock(pos.relative(side),net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(),Block.UPDATE_ALL);
            items.setStackInSlot(0,new ItemStack(Items.PORKCHOP));items.setStackInSlot(1,new ItemStack(Items.COOKED_PORKCHOP,64));host.setPower(50);
            for(int i=0;i<5;i++)host.handleLegacyButton(null,0,MicrowaveBlockEntity.CONTROL_SPEED_UP);
            MicrowaveBlockEntity.serverTick(level,pos,state,host);check(level.getBlockEntity(pos)==host,"full output suppresses source accident");equal(50,host.getPower(),"blocked accident spends no HE");
            items.setStackInSlot(1,ItemStack.EMPTY);host.setPower(49);MicrowaveBlockEntity.serverTick(level,pos,state,host);check(level.getBlockEntity(pos)==host,"49 HE suppresses source accident");equal(49,host.getPower(),"underpowered accident spends no HE");
            items.setStackInSlot(0,new ItemStack(Items.DIRT));host.setPower(50);MicrowaveBlockEntity.serverTick(level,pos,state,host);check(level.getBlockEntity(pos)==host,"invalid feed suppresses source accident");
            items.setStackInSlot(0,new ItemStack(Items.PORKCHOP));MicrowaveBlockEntity.serverTick(level,pos,state,host);check(level.getBlockState(pos).isAir(),"valid speed5 removes microwave before explosion");equal(50,host.getPower(),"accident returns before normal processing debit");
            for(var side:Direction.values())check(level.getBlockState(pos.relative(side)).is(net.minecraft.world.level.block.Blocks.GLASS),"source entity-only VNT never destroys adjacent blocks: "+side);
        } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);for(var side:Direction.values())level.removeBlock(pos.relative(side),false);manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicCableGaugePersistence")
    public static void cableGaugeDiskReloadClearsSourceTransientRatesWhileBothPacketsRetainThem(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(133500,200,123000));var state=ModBlocks.RED_CABLE_GAUGE.get().defaultBlockState();
        var host=new RedCableGaugeBlockEntity(pos,state);host.setLevel(helper.getLevel());
        var payload=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {payload.writeLong(17);payload.writeLong(340);host.deserialize(payload);}finally{payload.release();}
        equal(17,host.getDeltaTick(),"source runtime packet has current rate");equal(340,host.getDeltaLastSecond(),"source runtime packet has previous second rate");
        var snapshot=host.getUpdateTag();var disk=host.saveWithoutMetadata();
        check(!disk.contains("deltaTick")&&!disk.contains("deltaSecond")&&!disk.contains("deltaLastSecond"),"source rate windows are transient and never written into world NBT");
        var fresh=new RedCableGaugeBlockEntity(pos,state);fresh.setLevel(helper.getLevel());fresh.load(disk);equal(0,fresh.getDeltaTick(),"fresh disk host starts current rate0");equal(0,fresh.getDeltaLastSecond(),"fresh disk host starts previous rate0");
        fresh.handleUpdateTag(snapshot);equal(17,fresh.getDeltaTick(),"modern runtime snapshot still updates current rate");equal(340,fresh.getDeltaLastSecond(),"modern runtime snapshot still updates previous rate");
        var oldModern=disk.copy();oldModern.putLong("deltaTick",999);oldModern.putLong("deltaSecond",888);oldModern.putLong("deltaLastSecond",777);fresh.load(oldModern);equal(0,fresh.getDeltaTick(),"world load ignores previously over-persisted current rate");equal(0,fresh.getDeltaLastSecond(),"world load ignores previously over-persisted window");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionOtherIo")
    public static void forceFieldRadioboxTeleporterKeepSourceInventoriesAndRetiredWorldResources(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_FORCEFIELD.get(),ModBlocks.RADIOBOX.get(),ModBlocks.MACHINE_TELEPORTER.get())) {
            var pos=helper.absolutePos(new BlockPos(133000+index++*32,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmEnergyBlockEntity)level.getBlockEntity(pos);var items=host instanceof ForceFieldBlockEntity force?force.getItems():null;var views=new ArrayList<IItemHandler>();var fes=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
            try{
                for(var face:Direction.values()) {
                    check(!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source functional host has no ordinary fluid path");host.getCapability(ForgeCapabilities.ENERGY,face).ifPresent(fes::add);
                    if(items!=null){var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);equal(1,view.getSlots(),"force field six physical sides expose only battery0");items.setStackInSlot(0,ItemStack.EMPTY);check(view.insertItem(0,new ItemStack(ModItems.BATTERY_REDSTONE.get()),false).isEmpty(),"force field physical battery accepted");check(view.extractItem(0,1,false).isEmpty()&&!view.isItemValid(0,new ItemStack(Items.DIRT)),"force field never extracts battery and rejects nonbattery external input");}
                    else check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"source radiobox/teleporter own no inventory slots");
                }
                if(items!=null){var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var menu=new com.hbm.ntm.menu.ForceFieldMenu(0,player.getInventory(),(ForceFieldBlockEntity)host);for(int slot=0;slot<3;slot++)check(menu.getSlot(slot).mayPlace(new ItemStack(Items.DIRT)),"source force field three ordinary GUI slots retain manual permissions");}
                host.setPower(217);var saved=items==null?null:items.serializeNBT().copy();host.setRemoved();for(var fe:fes){equal(0,fe.receiveEnergy(7,true),"retired functional FE simulation closed");equal(0,fe.receiveEnergy(7,false),"retired functional FE actual closed");}for(var view:views){var offer=new ItemStack(ModItems.BATTERY_REDSTONE.get());check(!view.isItemValid(0,offer)&&ItemStack.matches(offer,view.insertItem(0,offer,false))&&view.extractItem(0,1,false).isEmpty(),"retired force field battery interface cannot consume or expose stored item");}equal(217,host.getPower(),"retired functional HE authority");if(items!=null)check(saved.equals(items.serializeNBT()),"retired force field inventory exact authority");
            }finally{if(items!=null)for(int slot=0;slot<3;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        var counter=new RadioTorchCounterBlockEntity(helper.absolutePos(new BlockPos(133200,200,123000)),ModBlocks.RADIO_TORCH_COUNTER.get().defaultBlockState());counter.setLevel(level);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var menu=new com.hbm.ntm.menu.RadioTorchMenu(0,player.getInventory(),counter);
        for(var click:net.minecraft.world.inventory.ClickType.values()){var cursor=new ItemStack(Items.IRON_PICKAXE,3);cursor.setDamageValue(7);menu.setCarried(cursor.copy());menu.clicked(0,0,click,player);check(ItemStack.matches(cursor,menu.getCarried()),"RTTY counter three filter slots are cursor-preserving ghost input");equal(1,counter.getFilterItems().getStackInSlot(0).getCount(),"RTTY counter ghost hard limit1");check(menu.quickMoveStack(player,0).isEmpty(),"RTTY counter filter cannot be Shift withdrawn");}for(var face:Direction.values())check(!counter.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"RTTY counter ghost does not create physical resource inventory");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionCableRoles", timeoutTicks = 300)
    public static void eightCableVariantsKeepSixRealEndpointsAndSourceSwitchDetectorNetworkGates(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        var cables = List.of(ModBlocks.RED_CABLE.get(), ModBlocks.RED_CABLE_CLASSIC.get(),
                ModBlocks.RED_WIRE_COATED.get(), ModBlocks.RED_CABLE_BOX.get(),
                ModBlocks.RED_CABLE_PAINTABLE.get(), ModBlocks.RED_CABLE_GAUGE.get());
        for(var block:List.of(ModBlocks.RED_CABLE.get(),ModBlocks.RED_CABLE_CLASSIC.get(),ModBlocks.RED_WIRE_COATED.get(),ModBlocks.RED_CABLE_BOX.get(),ModBlocks.RED_CABLE_PAINTABLE.get(),ModBlocks.RED_CABLE_GAUGE.get(),ModBlocks.CABLE_SWITCH.get(),ModBlocks.CABLE_DETECTOR.get())) {
            var pos=helper.absolutePos(new BlockPos(132000+index++*32,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmEnergyNodeBlockEntity)level.getBlockEntity(pos);
            try {
                boolean powered = block instanceof PoweredRedCableBlock;
                for (var face : Direction.values()) {
                    Block peer = powered ? cables.get(face.ordinal()) : ModBlocks.RED_CABLE.get();
                    level.setBlock(pos.relative(face), peer.defaultBlockState(), Block.UPDATE_ALL);
                    check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER, face).isPresent()
                            && !host.getCapability(ForgeCapabilities.FLUID_HANDLER, face).isPresent(),
                            "source conductor has no cargo or fluid inventory");
                    host.getCapability(ForgeCapabilities.ENERGY, face).ifPresent(fe -> {
                        equal(0, fe.getEnergyStored(), "modern cable FE bridge never owns a buffer");
                        equal(0, fe.extractEnergy(7, false), "modern cable input cannot extract virtual inventory");
                    });
                }
                if (powered) {
                    checkOpenCircuit(level, pos, host);
                    var stale = level.getBlockState(pos.west()).setValue(PipeBlock.EAST, false);
                    level.setBlock(pos.west(), stale, Block.UPDATE_CLIENTS);
                    host.onLoad();
                    check(level.getBlockState(pos.west()).getValue(PipeBlock.EAST), "load repairs saved cable arm");
                    if(block==ModBlocks.CABLE_SWITCH.get()){var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.setShiftKeyDown(false);block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));}
                    else {level.setBlock(pos.above(2),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos.above(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);}
                }
                HbmEnergyNodeBlockEntity.serverTick(level,pos,host.getBlockState(),host);com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);var node=host.getEnergyNode();check(node!=null&&!node.isExpired()&&node.getPowerNet()!=null,"source active real conductor owns a valid graph node");equal(6,node.getConnectionPoints().size(),"source explicit six node endpoints independent of appearance");
                for(var face:Direction.values()){if(block==ModBlocks.CABLE_DETECTOR.get()&&face==Direction.UP)continue;var peer=com.hbm.ntm.energy.HbmEnergyNodespace.getNode(level,pos.relative(face));check(peer!=null&&peer.getPowerNet()==node.getPowerNet(),"every real cable face joins reciprocal graph");}
                var source=new com.hbm.ntm.energy.HbmEnergyStorage(100);source.setPower(100);var sink=new com.hbm.ntm.energy.HbmEnergyStorage(100);node.getPowerNet().addProvider(source);node.getPowerNet().addReceiver(sink);equal(100,node.getPowerNet().update(),"real cable graph executes one exact source resource transfer");equal(0,source.getPower(),"real cable graph provider debit");equal(100,sink.getPower(),"real cable graph receiver credit");
                if(host instanceof RedCableGaugeBlockEntity gauge){RedCableGaugeBlockEntity.serverTick(level,pos,host.getBlockState(),gauge);equal(100,gauge.getDeltaTick(),"gauge samples the real native transfer tracker");}
                var cableNet=node.getPowerNet();cableNet.removeProvider(source);
                for(var face:Direction.values()) {
                    var fe=host.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(AssertionError::new);
                    sink.setPower(93);cableNet.update();
                    equal(7,fe.receiveEnergy(17,true),"modern six-face cable bridge simulates only real load demand");
                    equal(93,sink.getPower(),"cable FE simulation does not credit native sink");
                    equal(7,fe.receiveEnergy(17,false),"modern cable bridge credits only seven missing HE");
                    equal(100,sink.getPower(),"cable FE exact native sink authority");
                    equal(0,fe.getEnergyStored(),"cable keeps no FE after actual delivery");
                    equal(0,fe.receiveEnergy(17,false),"full native sink refuses further external debit");
                    equal(0,fe.extractEnergy(17,true),"cable bridge cannot extract a virtual stock");
                }
                cableNet.removeReceiver(sink);
                for(var face:Direction.values())equal(0,host.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(AssertionError::new).receiveEnergy(7,false),"no native load means no accepted FE");
                if(powered){
                    if(block==ModBlocks.CABLE_SWITCH.get()){var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);block.use(host.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));}
                    else {
                        level.removeBlock(pos.above(2), false);
                        level.setBlock(pos.above(), cables.get(Direction.UP.ordinal()).defaultBlockState(), Block.UPDATE_ALL);
                    }
                    checkOpenCircuit(level, pos, host);
                }
            }finally{for(var face:Direction.values())level.removeBlock(pos.relative(face),false);level.removeBlock(pos.above(2),false);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    private static void checkOpenCircuit(ServerLevel level, BlockPos pos, HbmEnergyNodeBlockEntity host) {
        HbmEnergyNodeBlockEntity.serverTick(level, pos, host.getBlockState(), host);
        HbmEnergyNodespace.tick(level);
        check(host.getEnergyNode() == null && HbmEnergyNodespace.getNode(level, pos) == null,
                "inactive switch has no conductor node");
        var block = (PoweredRedCableBlock) host.getBlockState().getBlock();
        for (var face : Direction.values()) {
            var peer = level.getBlockState(pos.relative(face));
            check(block.canConnectEnergy(level, pos, face) && host.canConnectEnergy(face)
                            && peer.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face.getOpposite())),
                    "inactive switch retains cable connection " + face + " " + peer);
        }
        var west = HbmEnergyNodespace.getNode(level, pos.west()).getPowerNet();
        var east = HbmEnergyNodespace.getNode(level, pos.east()).getPowerNet();
        check(west != null && east != null && west != east, "inactive switch isolates neighboring networks");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionCapacitorBus", timeoutTicks = 300)
    public static void fiveCapacitorsKeepStraightBusMutationBoundariesAndRetiredForgeAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.CAPACITOR_COPPER.get(),ModBlocks.CAPACITOR_GOLD.get(),ModBlocks.CAPACITOR_NIOBIUM.get(),ModBlocks.CAPACITOR_TANTALIUM.get(),ModBlocks.CAPACITOR_SCHRABIDATE.get())) {
            var pos=helper.absolutePos(new BlockPos(132500+index++*32,200,123000));level.getChunkAt(pos);var state=block.defaultBlockState().setValue(com.hbm.ntm.block.CapacitorBlock.FACING,Direction.WEST);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(CapacitorBlockEntity)level.getBlockEntity(pos);var bus=ModBlocks.CAPACITOR_BUS.get().defaultBlockState().setValue(com.hbm.ntm.block.CapacitorBusBlock.FACING,Direction.EAST);level.setBlock(pos.east(),bus,Block.UPDATE_ALL);level.setBlock(pos.east(2),bus,Block.UPDATE_ALL);level.setBlock(pos.east(3),ModBlocks.RED_CABLE.get().defaultBlockState(),Block.UPDATE_ALL);
            try {
                com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);var sink=new com.hbm.ntm.energy.HbmEnergyStorage(1_000_000);
                for(int scenario=0;scenario<4;scenario++){
                    host.setPower(0);sink.setPower(0);
                    level.setBlock(pos.east(2),scenario==1?bus.setValue(com.hbm.ntm.block.CapacitorBusBlock.FACING,Direction.NORTH):scenario==2?net.minecraft.world.level.block.Blocks.AIR.defaultBlockState():bus,Block.UPDATE_ALL);
                    com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);host.setPower(100_000);sink.setPower(0);var net=com.hbm.ntm.energy.HbmEnergyUtil.getPowerNet(level,pos.east(3));check(net!=null&&net.isValid(),"real capacitor output cable remains live");net.addReceiver(sink);CapacitorBlockEntity.serverTick(level,pos,state,host);long moved=net.update();long expected=scenario==0||scenario==3?Math.min(100_000,host.getProviderSpeed()):0;
                    equal(expected,moved,"source bus accepts only a nonempty same-direction chain and recovers after replacement");equal(expected,sink.getPower(),"source actual bus receiver credit");equal(100_000-expected,host.getPower(),"source actual bus exact capacitor debit");
                }
                var view=host.getCapability(ForgeCapabilities.ENERGY,Direction.WEST).orElseThrow(AssertionError::new);host.setPower(217);host.setRemoved();equal(0,view.receiveEnergy(7,true),"retired capacitor FE simulation closed");equal(0,view.receiveEnergy(7,false),"retired capacitor FE cannot credit stored resource");equal(0,view.extractEnergy(7,false),"retired capacitor FE cannot spend stored resource");equal(217,host.getPower(),"retired capacitor exact authority");
                for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source capacitors have no item/fluid inventory or slots");
            }finally{host.setPower(0);for(int offset=1;offset<=3;offset++)level.removeBlock(pos.east(offset),false);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionLogisticsMenus")
    public static void pneumaticAndDroneMenusKeepGhostClicksAndExactSourceShiftDestinations(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.PNEUMATIC_TUBE.get(),ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get(),ModBlocks.DRONE_CRATE_REQUESTER.get())) {
            var pos=helper.absolutePos(new BlockPos(131000+index++*32,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);player.getInventory().clearContent();
            try {
                net.minecraft.world.inventory.AbstractContainerMenu menu=host instanceof PneumaticTubeBlockEntity tube?new com.hbm.ntm.menu.PneumaticTubeMenu(0,player.getInventory(),tube):new com.hbm.ntm.menu.DroneLogisticsMenu(0,player.getInventory(),(DroneLogisticsBlockEntity)host);
                for(var click:net.minecraft.world.inventory.ClickType.values()) {
                    var cursor=new ItemStack(Items.IRON_PICKAXE,3);cursor.setDamageValue(7);cursor.getOrCreateTag().putString("ghost","source-cursor");menu.setCarried(cursor.copy());menu.clicked(0,0,click,player);
                    check(ItemStack.matches(cursor,menu.getCarried()),"source ghost click never consumes or exchanges cursor in every click mode");var pattern=host instanceof PneumaticTubeBlockEntity tube?tube.getFilterStack(0):((DroneLogisticsBlockEntity)host).filter(0).pattern();
                    check(ItemStack.isSameItemSameTags(cursor,pattern),"source ghost preserves item and ordinary Damage/NBT");equal(1,pattern.getCount(),"source ghost stores exactly one pattern");check(menu.quickMoveStack(player,0).isEmpty(),"source ghost is never Shift-withdrawn");
                }
                if(host instanceof PneumaticTubeBlockEntity tube){for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"pneumatic tube filter is not physical cargo");player.getInventory().setItem(9,new ItemStack(Items.DIRT,7));check(menu.quickMoveStack(player,15).isEmpty(),"source tube disables all Shift");equal(7,player.getInventory().getItem(9).getCount(),"source tube Shift leaves player stack exact");}
                else {player.getInventory().setItem(9,new ItemStack(Items.DIRT,7));equal(7,menu.quickMoveStack(player,18).getCount(),"requester source Shift reports original player stock");equal(7,((DroneLogisticsBlockEntity)host).items().getStackInSlot(9).getCount(),"requester Shift skips nine ghost filters and enters stock9");}
            }finally{if(host instanceof DroneLogisticsBlockEntity machine)for(int slot=0;slot<machine.items().getSlots();slot++)machine.items().setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }
        for(var block:List.of(ModBlocks.DRONE_CRATE.get(),ModBlocks.DRONE_DOCK.get(),ModBlocks.DRONE_CRATE_PROVIDER.get())) {
            var pos=helper.absolutePos(new BlockPos(131200+index++*32,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);var items=host instanceof DroneCrateBlockEntity crate?crate.items():((DroneLogisticsBlockEntity)host).items();player.getInventory().clearContent();
            try{net.minecraft.world.inventory.AbstractContainerMenu menu=host instanceof DroneCrateBlockEntity crate?new com.hbm.ntm.menu.DroneCrateMenu(0,player.getInventory(),crate):new com.hbm.ntm.menu.DroneLogisticsMenu(0,player.getInventory(),(DroneLogisticsBlockEntity)host);int count=items.getSlots();player.getInventory().setItem(9,new ItemStack(Items.DIRT,7));equal(7,menu.quickMoveStack(player,count).getCount(),"ordinary drone cargo Shift reports source original count");equal(7,items.getStackInSlot(0).getCount(),"ordinary drone cargo Shift exact slot0 destination");
                if(host instanceof DroneCrateBlockEntity){check(menu.getSlot(18).mayPlace(new ItemStack(Items.DIRT)),"crate identifier position remains a source ordinary manual slot");var identifier=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());player.getInventory().setItem(9,identifier.copy());check(!menu.quickMoveStack(player,count).isEmpty(),"crate identifier Shift succeeds");check(items.getStackInSlot(18).is(identifier.getItem()),"crate identifier Shift prioritizes slot18 over ordinary cargo");equal(7,items.getStackInSlot(0).getCount(),"identifier Shift cannot alter cargo count");}
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionDroneExternal", timeoutTicks = 200)
    public static void droneFourInventoriesKeepSixFaceSourceRolesAndRetiredCargoAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.DRONE_CRATE.get(),ModBlocks.DRONE_DOCK.get(),ModBlocks.DRONE_CRATE_PROVIDER.get(),ModBlocks.DRONE_CRATE_REQUESTER.get())) {
            var pos=helper.absolutePos(new BlockPos(130000+index++*32,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);var items=host instanceof DroneCrateBlockEntity crate?crate.items():((DroneLogisticsBlockEntity)host).items();var views=new ArrayList<IItemHandler>();
            try {
                for(var face:Direction.values()) {
                    var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);boolean dock=block==ModBlocks.DRONE_DOCK.get(),provider=block==ModBlocks.DRONE_CRATE_PROVIDER.get(),requester=block==ModBlocks.DRONE_CRATE_REQUESTER.get();equal(dock?0:host instanceof DroneCrateBlockEntity?18:9,view.getSlots(),"source exact cargo-visible slots");
                    for(int slot=0;slot<view.getSlots();slot++) {
                        for(int actual=0;actual<items.getSlots();actual++)items.setStackInSlot(actual,ItemStack.EMPTY);int mapped=requester?slot+9:slot;
                        if(requester){check(!view.isItemValid(slot,new ItemStack(Items.DIRT))&&!view.insertItem(slot,new ItemStack(Items.DIRT),false).isEmpty(),"requester physical stock is extract-only and cannot expose filters");items.setStackInSlot(mapped,new ItemStack(Items.DIAMOND,17));}
                        else {check(view.isItemValid(slot,new ItemStack(Items.DIRT)),"source crate/provider input accepts all items");equal(0,view.insertItem(slot,new ItemStack(Items.DIRT,17),false).getCount(),"source cargo offer fully accepted");equal(17,items.getStackInSlot(mapped).getCount(),"source exact physical cargo authority");}
                        equal(provider?0:1,view.extractItem(slot,1,false).getCount(),"provider insert-only and crate/requester real cargo extraction");equal(provider?17:16,items.getStackInSlot(mapped).getCount(),"source actual cargo extraction debit");
                    }
                }
                for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,new ItemStack(Items.DIAMOND,17));var saved=items.serializeNBT().copy();
                host.invalidateCaps();host.reviveCaps();
                for(var view:views)for(int slot=0;slot<view.getSlots();slot++){var offer=new ItemStack(Items.DIAMOND);check(!view.isItemValid(slot,offer)&&ItemStack.matches(offer,view.insertItem(slot,offer,true))&&ItemStack.matches(offer,view.insertItem(slot,offer,false))&&view.extractItem(slot,1,true).isEmpty()&&view.extractItem(slot,1,false).isEmpty(),"revived drone host cannot reopen retired cargo authority");}
                for(var face:Direction.values()){
                    var fresh=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);
                    equal(block==ModBlocks.DRONE_DOCK.get()?0:host instanceof DroneCrateBlockEntity?18:9,fresh.getSlots(),"revived drone recreates exact cargo role");
                    for(int slot=0;slot<fresh.getSlots();slot++)equal(block==ModBlocks.DRONE_CRATE_PROVIDER.get()?0:1,fresh.extractItem(slot,1,true).getCount(),"fresh drone extraction role remains live after revival");
                }
                check(saved.equals(items.serializeNBT()),"drone revival and simulated fresh IO preserve cargo");host.setRemoved();
                for(var view:views)for(int slot=0;slot<view.getSlots();slot++){var offer=new ItemStack(Items.DIRT);check(!view.isItemValid(slot,offer)&&ItemStack.matches(offer,view.insertItem(slot,offer,true))&&ItemStack.matches(offer,view.insertItem(slot,offer,false))&&view.extractItem(slot,1,true).isEmpty()&&view.extractItem(slot,1,false).isEmpty(),"retired drone external capability cannot mutate cargo");}
                check(saved.equals(items.serializeNBT()),"retired drone exact cargo authority snapshot");
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        for(var block:List.of(ModBlocks.DRONE_WAYPOINT.get(),ModBlocks.DRONE_WAYPOINT_REQUEST.get())) {var pos=helper.absolutePos(new BlockPos(130200+index++*16,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source waypoint path marker has no ordinary world resource IO");level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionChargerLifetime")
    public static void chargerRetainedForgeAndNativeCallsCannotChargeEquipmentAfterRemoval(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(130400,200,123000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.CHARGER.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ChargerBlockEntity)level.getBlockEntity(pos);
        var player=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"charger_retired_io"));player.getInventory().clearContent();player.setPos(pos.getX()+0.5D,pos.getY(),pos.getZ()+0.5D);level.addNewPlayer(player);
        var battery=new ItemStack(ModItems.BATTERY_REDSTONE.get());var chargeable=(com.hbm.ntm.energy.HbmChargeableItem)battery.getItem();chargeable.setCharge(battery,0);player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,battery);
        helper.runAfterDelay(1L,()->{try{
            var face=host.getBlockState().getValue(com.hbm.ntm.block.ChargerBlock.FACING).getOpposite();var view=host.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(AssertionError::new);
            for(int tick=0;tick<20;tick++)ChargerBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            check(view.receiveEnergy(100,false)>0,"normal deployed charger really credits equipment");long charge=chargeable.getCharge(battery);check(charge>0,"normal source equipment credit exists");
            host.invalidateCaps();host.reviveCaps();equal(0,view.receiveEnergy(100,true),"old charger generation simulation stays closed after revival");equal(0,view.receiveEnergy(100,false),"old charger generation cannot charge revived host");equal(charge,chargeable.getCharge(battery),"charger revival keeps equipment unchanged until fresh supply");
            var fresh=host.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(AssertionError::new);check(fresh.receiveEnergy(100,false)>0,"fresh revived charger FE credits equipment");charge=chargeable.getCharge(battery);host.setRemoved();
            equal(0,view.receiveEnergy(100,true),"retired cached charger simulation rejects supply");equal(0,view.receiveEnergy(100,false),"retired cached charger cannot keep charging wearer");equal(100,host.transferPower(100),"retired native charger returns complete offer");equal(charge,chargeable.getCharge(battery),"retired equipment exact charge unchanged");equal(0,host.getPower(),"charger never banks incoming power");helper.succeed();
        }finally{player.getInventory().clearContent();level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);level.removeBlock(pos,false);}});
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionFusionSlots", timeoutTicks = 300)
    public static void fusionFourMenusAndThreePhysicalInventoriesKeepSourceFiltersLimitsAndExactDebits(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());var fixtures=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        fixtures.add(new com.hbm.ntm.recipe.OutgasserRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"io_fusion_breeder"),com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),java.util.Optional.of(new ItemStack(Items.DIAMOND)),java.util.Optional.empty(),true,-100));
        fixtures.add(new com.hbm.ntm.recipe.GenericMachineRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"io_fusion_forge"),com.hbm.ntm.recipe.GenericMachineRecipe.Machine.PLASMA_FORGE,"io_fusion_forge",20,10,List.of(com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),com.hbm.ntm.recipe.HbmIngredient.of(Items.COBBLESTONE,1)),List.of(),List.of(),List.of(),List.of(),ItemStack.EMPTY,false,com.hbm.ntm.recipe.GenericMachineRecipeExtraData.EMPTY,null,null,-100));
        manager.replaceRecipes(fixtures);int index=0;
        try{for(var block:List.of(ModBlocks.FUSION_TORUS.get(),ModBlocks.FUSION_KLYSTRON.get(),ModBlocks.FUSION_BREEDER.get(),ModBlocks.FUSION_PLASMA_FORGE.get())) {
            var pos=helper.absolutePos(new BlockPos(129000+index++*64,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);var items=fusionItems(host);player.getInventory().clearContent();
            try {
                net.minecraft.world.inventory.AbstractContainerMenu menu=host instanceof FusionTorusBlockEntity machine?new com.hbm.ntm.menu.FusionTorusMenu(0,player.getInventory(),machine):host instanceof FusionKlystronBlockEntity machine?new com.hbm.ntm.menu.FusionKlystronMenu(0,player.getInventory(),machine):host instanceof FusionBreederBlockEntity machine?new com.hbm.ntm.menu.FusionBreederMenu(0,player.getInventory(),machine):new com.hbm.ntm.menu.FusionPlasmaForgeMenu(0,player.getInventory(),(FusionPlasmaForgeBlockEntity)host);
                for(int slot=0;slot<items.getSlots();slot++)check(menu.getSlot(slot).mayPlace(new ItemStack(Items.DIRT))==(slot==0&&!(host instanceof FusionBreederBlockEntity)),"fusion original SlotNonRetarded filters keep dirt only in ordinary battery slot");
                if(host instanceof FusionPlasmaForgeBlockEntity forge)forge.selectRecipe("io_fusion_forge");
                for(var face:Direction.values()) {
                    for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
                    if(host instanceof FusionKlystronBlockEntity){check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"source Klystron battery has no physical inventory");continue;}
                    var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);
                    if(host instanceof FusionTorusBlockEntity){equal(1,view.getSlots(),"source Torus product2 only");check(!view.insertItem(0,new ItemStack(Items.DIRT),false).isEmpty(),"Torus product refuses input");items.setStackInSlot(2,new ItemStack(Items.DIAMOND,17));equal(1,view.extractItem(0,1,false).getCount(),"Torus exact product debit");equal(16,items.getStackInSlot(2).getCount(),"Torus correct authority");}
                    else if(host instanceof FusionBreederBlockEntity breeder){equal(2,view.getSlots(),"source breeder input1/output2 only");check(view.insertItem(0,new ItemStack(Items.BARRIER,7),false).isEmpty(),"breeder accepts current source outgasser feed");check(!view.insertItem(0,new ItemStack(Items.DIRT),false).isEmpty()&&view.extractItem(0,1,false).isEmpty(),"breeder rejects unrelated feed and input extraction");items.setStackInSlot(2,new ItemStack(Items.DIAMOND,17));equal(1,view.extractItem(1,1,false).getCount(),"breeder exact product debit");check(!view.insertItem(1,new ItemStack(Items.DIAMOND),false).isEmpty(),"breeder output refuses insertion");}
                    else {equal(14,view.getSlots(),"plasma forge source booster/12inputs/product excludes battery and blueprint");check(view.insertItem(1,new ItemStack(Items.BARRIER,7),false).isEmpty()&&view.insertItem(2,new ItemStack(Items.COBBLESTONE,7),false).isEmpty(),"forge selected positional recipe inputs accepted");check(!view.insertItem(1,new ItemStack(Items.COBBLESTONE),false).isEmpty()&&!view.insertItem(3,new ItemStack(Items.BARRIER),false).isEmpty(),"forge exact selected position filters");check(view.extractItem(1,1,false).isEmpty()&&!view.insertItem(0,new ItemStack(Items.DIRT),false).isEmpty(),"forge input-only policy and real booster filter");items.setStackInSlot(15,new ItemStack(Items.DIAMOND,17));equal(1,view.extractItem(13,1,false).getCount(),"forge product15 exact debit");}
                }
                if(host instanceof FusionBreederBlockEntity breeder){for(int slot=0;slot<3;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);items.setStackInSlot(1,new ItemStack(Items.BARRIER,2));breeder.receiveFusionPower(0,10001D,0,0,0);FusionBreederBlockEntity.serverTick(level,pos,host.getBlockState(),breeder);equal(1,items.getStackInSlot(1).getCount(),"breeder actual neutron processing debits one source feed");equal(1,items.getStackInSlot(2).getCount(),"breeder actual neutron processing credits one product");items.setStackInSlot(2,new ItemStack(Items.DIAMOND,64));breeder.receiveFusionPower(0,10001D,0,0,0);FusionBreederBlockEntity.serverTick(level,pos,host.getBlockState(),breeder);equal(1,items.getStackInSlot(1).getCount(),"breeder full output stops source debit");}
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }}finally{manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionFusionLifetime", timeoutTicks = 300)
    public static void fusionNineHostsKeepCachedExternalResourcesBoundToLiveAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.FUSION_TORUS.get(),ModBlocks.FUSION_KLYSTRON.get(),ModBlocks.FUSION_KLYSTRON_CREATIVE.get(),ModBlocks.FUSION_BREEDER.get(),ModBlocks.FUSION_COLLECTOR.get(),ModBlocks.FUSION_BOILER.get(),ModBlocks.FUSION_COUPLER.get(),ModBlocks.FUSION_MHDT.get(),ModBlocks.FUSION_PLASMA_FORGE.get())) {
            var pos=helper.absolutePos(new BlockPos(128000+index++*64,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);var items=fusionItems(host);
            try {
                if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,new ItemStack(Items.DIAMOND,17));var saved=items==null?null:items.serializeNBT().copy();
                if(host instanceof HbmEnergyHandler power)power.setPower(217);long power=host instanceof HbmEnergyHandler energy?energy.getPower():0;
                var tanks=host instanceof HbmFluidUser user?user.getAllTanks():List.<HbmFluidTank>of();for(var tank:tanks)tank.setFill(31);var fills=tanks.stream().map(HbmFluidTank::getFill).toList();
                var views=new ArrayList<IItemHandler>();var fes=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();var fluids=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
                for(var face:Direction.values()){host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).ifPresent(views::add);host.getCapability(ForgeCapabilities.ENERGY,face).ifPresent(fes::add);host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).ifPresent(fluids::add);}
                if(!(host instanceof FusionTorusBlockEntity||host instanceof FusionBreederBlockEntity||host instanceof FusionPlasmaForgeBlockEntity))check(views.isEmpty(),"fusion source host has no externally automated inventory");
                host.setRemoved();boolean bad=false;
                for(var view:views)for(int slot=0;slot<view.getSlots();slot++){var offer=new ItemStack(Items.DIRT);bad|=view.isItemValid(slot,offer);bad|=!ItemStack.matches(offer,view.insertItem(slot,offer,true));bad|=!ItemStack.matches(offer,view.insertItem(slot,offer,false));bad|=!view.extractItem(slot,1,true).isEmpty();bad|=!view.extractItem(slot,1,false).isEmpty();}
                for(var fe:fes){bad|=fe.receiveEnergy(7,true)!=0;bad|=fe.receiveEnergy(7,false)!=0;bad|=fe.extractEnergy(7,false)!=0;}
                for(var fluid:fluids){bad|=!fluid.drain(7,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty();for(var tank:tanks){var offer=HbmFluidForgeMappings.toForge(tank.getTankType(),7);if(!offer.isEmpty()){bad|=fluid.fill(offer,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)!=0;bad|=fluid.fill(offer,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)!=0;}}}
                if(bad||items!=null&&!saved.equals(items.serializeNBT())||!fills.equals(tanks.stream().map(HbmFluidTank::getFill).toList())||host instanceof HbmEnergyHandler energy&&energy.getPower()!=power)failures.add(block.toString());
            }finally{if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);if(host instanceof HbmFluidUser user)for(var tank:user.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);}
        }
        check(failures.isEmpty(),"fusion retired resource authority is conserved: "+failures);helper.succeed();
    }

    private static ItemStackHandler fusionItems(BlockEntity host) {
        if(host instanceof FusionTorusBlockEntity machine)return machine.getItems();
        if(host instanceof FusionBreederBlockEntity machine)return machine.getItems();
        if(host instanceof FusionKlystronBlockEntity machine)return machine.getItems();
        return host instanceof FusionPlasmaForgeBlockEntity machine?machine.getItems():null;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionPaMenus")
    public static void paFiveMenusKeepOrdinaryClicksExactShiftResultsAndDetectorPhysicalRoles(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.PA_SOURCE.get(),ModBlocks.PA_RFC.get(),ModBlocks.PA_QUADRUPOLE.get(),ModBlocks.PA_DIPOLE.get(),ModBlocks.PA_DETECTOR.get())) {
            var pos=helper.absolutePos(new BlockPos(127000+index++*32,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(PABlockEntity)level.getBlockEntity(pos);var items=host.getItems();
            try {
                player.getInventory().clearContent();var menu=new com.hbm.ntm.menu.ParticleAcceleratorMenu(0,player.getInventory(),host);int count=items.getSlots();
                for(int slot=0;slot<count;slot++)check(menu.getSlot(slot).mayPlace(new ItemStack(Items.DIRT))==(slot<3||count<3),"PA source ordinary input versus take-only/crafting output GUI");
                player.getInventory().setItem(9,new ItemStack(ModItems.BATTERY_REDSTONE.get()));var result=menu.quickMoveStack(player,count);equal(1,result.getCount(),"PA Shift return keeps original pre-move battery count");check(items.getStackInSlot(0).is(ModItems.BATTERY_REDSTONE.get())&&player.getInventory().getItem(9).isEmpty(),"PA Shift battery exact destination and debit");items.setStackInSlot(0,ItemStack.EMPTY);
                if(host instanceof PASourceBlockEntity||host instanceof PADetectorBlockEntity){player.getInventory().setItem(9,new ItemStack(Items.DIRT));result=menu.quickMoveStack(player,count);equal(1,result.getCount(),"PA Shift return keeps original pre-move ordinary input count");equal(1,items.getStackInSlot(1).getCount(),"PA Shift chooses first ordinary input");}
                if(host instanceof PADetectorBlockEntity)for(var face:Direction.values()) {
                    for(int slot=0;slot<count;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);equal(4,view.getSlots(),"detector only two container inputs and two products");
                    for(int slot=0;slot<4;slot++){if(slot<2){check(view.insertItem(slot,new ItemStack(Items.DIRT),false).isEmpty(),"detector ordinary container input accepts source item");check(view.extractItem(slot,1,false).isEmpty(),"detector container inputs cannot be automated out");}else{check(!view.insertItem(slot,new ItemStack(Items.DIRT),false).isEmpty(),"detector products reject external insertion");items.setStackInSlot(slot+1,new ItemStack(Items.DIAMOND));equal(1,view.extractItem(slot,1,false).getCount(),"detector actual product debit");}}
                }
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }
        helper.succeed();
    }


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionPaContracts", timeoutTicks = 300)
    public static void paSixVariantsKeepEveryRealSourceLaneAndRetireTheirCachedResources(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.PA_SOURCE.get(),ModBlocks.PA_BEAMLINE.get(),ModBlocks.PA_RFC.get(),ModBlocks.PA_QUADRUPOLE.get(),ModBlocks.PA_DIPOLE.get(),ModBlocks.PA_DETECTOR.get()))for(var facing:Direction.Plane.HORIZONTAL) {
            var pos=helper.absolutePos(new BlockPos(125000+index++*64,200,123000));
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
            var state=block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING,facing);level.setBlock(pos,state,Block.UPDATE_ALL);
            ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var layout=((com.hbm.ntm.multiblock.MultiblockCoreBlock)block).getMultiblockLayout(state,level,pos);check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"complete actual PA layout");
            var host=(PABlockEntity)level.getBlockEntity(pos);var items=host.getItems();var itemViews=new ArrayList<IItemHandler>();var feViews=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();var fluidViews=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            try {
                if(host instanceof PABeamlineBlockEntity){
                    for(var face:Direction.values()) {check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"beamline source has no item/energy/fluid capability");check(!host.canConnectEnergy(face)&&!((HbmFluidConnector)host).canConnectFluid(HbmFluids.PERFLUOROMETHYL_COLD,face),"beamline cannot claim native network connector");}
                    check(host.getAllTanks().isEmpty()&&host.getReceivingTanks().isEmpty()&&host.getSendingTanks().isEmpty(),"beamline source has no native coolant roles");equal(7,host.transferFluid(HbmFluids.PERFLUOROMETHYL_COLD,0,7),"beamline rejects native coolant offer");continue;
                }
                for(var offset:layout.checkOffsets()) {
                    var target=level.getBlockEntity(pos.offset(offset));if(target==null)continue;
                    for(var face:Direction.values()) {
                        target.getCapability(ForgeCapabilities.ITEM_HANDLER,face).ifPresent(itemViews::add);
                        target.getCapability(ForgeCapabilities.ENERGY,face).ifPresent(feViews::add);target.getCapability(ForgeCapabilities.FLUID_HANDLER,face).ifPresent(fluidViews::add);
                    }
                }
                if(host instanceof PASourceBlockEntity){
                    for(int forward:new int[]{-1,1})for(int lateral:new int[]{-2,2}) {
                        var target=level.getBlockEntity(pos.relative(facing,forward).relative(facing.getClockWise(),lateral));check(target!=null,"four exact source colored proxy positions");int actual=forward*lateral>0?1:2;
                        for(var face:Direction.values()) {for(int slot=0;slot<5;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);var view=target.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);equal(3,view.getSlots(),"colored source view one feed and two remainders");equal(6,view.insertItem(0,new ItemStack(Items.DIRT,7),false).getCount(),"source input hard limit1");equal(1,items.getStackInSlot(actual).getCount(),"source colored proxy exact input authority");check(view.extractItem(0,1,false).isEmpty(),"source feed not extractable");for(int product=3;product<5;product++){items.setStackInSlot(product,new ItemStack(Items.DIAMOND));check(!view.extractItem(product-2,1,false).isEmpty(),"source remainder extractable");}}
                    }
                }
                for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,new ItemStack(Items.DIAMOND,1));host.setPower(217);host.getColdCoolant().setFill(31);host.getHotCoolant().setFill(47);var saved=items.serializeNBT().copy();
                host.setRemoved();for(var view:itemViews)for(int slot=0;slot<view.getSlots();slot++){var offer=new ItemStack(Items.DIRT);check(!view.isItemValid(slot,offer)&&ItemStack.matches(offer,view.insertItem(slot,offer,false))&&view.extractItem(slot,1,false).isEmpty(),"retired PA item view cannot change authority");}
                for(var view:feViews)equal(0,view.receiveEnergy(7,false),"retired PA cached FE rejects offer");for(var view:fluidViews){equal(0,view.fill(HbmFluidForgeMappings.toForge(HbmFluids.PERFLUOROMETHYL_COLD,7),net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE),"retired PA cached fluid rejects fill");check(view.drain(7,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(),"retired PA cached fluid rejects drain");}
                check(saved.equals(items.serializeNBT()),"retired PA exact inventory authority");equal(217,host.getPower(),"retired PA HE authority");equal(31,host.getColdCoolant().getFill(),"retired PA cold authority");equal(47,host.getHotCoolant().getFill(),"retired PA hot authority");
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);host.getColdCoolant().setFill(0);host.getHotCoolant().setFill(0);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionSilexSourceState")
    public static void silexCurrentOrdinaryMetadataRoundTripsAndVoidOnlyClearsTheActiveSource(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(123500,200,123000));
        level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_SILEX.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(SilexBlockEntity)level.getBlockEntity(pos);var source=new ItemStack(Items.IRON_PICKAXE);source.setDamageValue(7);source.getOrCreateTag().putString("silex_source","preserve-modern");
        var tag=host.saveWithoutMetadata();tag.putInt("fill",1000);tag.put("currentStack",source.save(new net.minecraft.nbt.CompoundTag()));
        host.load(tag);
        try {
            // Use the current modern source tag path, then verify the source numeric pair edge independently.
            check(ItemStack.isSameItemSameTags(source,host.getCurrentStack()),"modern currentStack preserves full source tag");
            var saved=host.saveWithoutMetadata();equal(7,saved.getInt("meta"),"source legacy ordinary metadata field is no longer hardcoded zero");
            var copy=new SilexBlockEntity(pos,host.getBlockState());copy.setLevel(level);copy.load(saved);
            check(ItemStack.isSameItemSameTags(source,copy.getCurrentStack()),"modern disk source retains exact full stack identity");
            var packet=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {host.serializeLegacyBufPacket(packet);copy.deserializeLegacyBufPacket(packet);check(copy.getCurrentStack().is(source.getItem()),"legacy numeric source item roundtrip");equal(7,copy.getCurrentStack().getDamageValue(),"legacy ordinary Damage metadata roundtrip");equal(1000,copy.getCurrentFill(),"legacy current fill roundtrip");}
            finally {packet.release();}
            host.getTank().setFill(1234);host.getItems().setStackInSlot(5,new ItemStack(Items.DIAMOND,17));
            host.handleLegacyButton(net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level),0,SilexBlockEntity.CONTROL_VOID);
            equal(0,host.getCurrentFill(),"source void explicitly discards active feed");check(host.getCurrentStack().isEmpty()&&host.getCurrentFluid()==HbmFluids.NONE,"source void clears current identity");
            equal(1234,host.getTank().getFill(),"void does not discard separate reagent tank");equal(17,host.getItems().getStackInSlot(5).getCount(),"void does not discard queued products");
        }finally{for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);host.getTank().setFill(0);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionDeuteriumBoundaries")
    public static void deuteriumBothVariantsKeepSourceFiftyToOneFeedAndFullOutputLimits(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get(),ModBlocks.MACHINE_DEUTERIUM_TOWER.get())) {
            var pos=helper.absolutePos(new BlockPos(122700+index++*48,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);var energy=(HbmEnergyHandler)host;var tanks=((HbmFluidUser)host).getAllTanks();var water=tanks.get(0);var heavy=tanks.get(1);
            long cost=energy.getMaxPower()/20;
            try {
                for(int scenario=0;scenario<5;scenario++) {
                    int feed=scenario==0?99:scenario==1?100:500;int output=scenario==2?heavy.getMaxFill():scenario==3?heavy.getMaxFill()-1:0;
                    long power=scenario==4?cost-1:cost;water.setFill(feed);heavy.setFill(output);energy.setPower(power);
                    int converted=feed<100||power<cost||output>=heavy.getMaxFill()?0:Math.min(Math.min(heavy.getMaxFill(),feed)/50,heavy.getMaxFill()-output);
                    if(host instanceof DeuteriumTowerBlockEntity tower)DeuteriumTowerBlockEntity.serverTick(level,pos,host.getBlockState(),tower);
                    else DeuteriumExtractorBlockEntity.serverTick(level,pos,host.getBlockState(),(DeuteriumExtractorBlockEntity)host);
                    equal(feed-converted*50,water.getFill(),"source exact50:1 feed debit and100 minimum");equal(output+converted,heavy.getFill(),"source output credit limited to single tank capacity");
                    equal(power-(converted>0?cost:0),energy.getPower(),"source exactly one fixed HE charge per converting tick");
                    for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"source zero inventory has no synthetic item slots");
                }
            } finally {for(var tank:tanks)tank.setFill(0);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionCyclotronLanes", timeoutTicks = 300)
    public static void cyclotronEveryRealLaneKeepsParticleTargetOutputPositionsAndCachedAuthority(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());
        var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new com.hbm.ntm.recipe.CyclotronRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"io_cyclotron_lanes"),
                com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),new ItemStack(Items.DIAMOND),1,-100));
        manager.replaceRecipes(recipes);int index=0;
        try {for(var facing:Direction.Plane.HORIZONTAL) {
            var pos=helper.absolutePos(new BlockPos(123000+index++*64,200,123000));var block=ModBlocks.MACHINE_CYCLOTRON.get();
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
            var state=block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING,facing);level.setBlock(pos,state,Block.UPDATE_ALL);
            ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var layout=((com.hbm.ntm.multiblock.MultiblockCoreBlock)block).getMultiblockLayout(state,level,pos);check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"source complete cyclotron layout");
            var host=(CyclotronBlockEntity)level.getBlockEntity(pos);var items=host.getItems();var views=new ArrayList<IItemHandler>();
            var feViews=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();var fluidViews=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            try {for(var direction:Direction.Plane.HORIZONTAL)for(int offset=-1;offset<=1;offset++) {
                var rot=com.hbm.ntm.multiblock.LegacyMultiblockOffsets.legacyUpSide(direction);var proxyPos=pos.relative(direction,2).relative(rot,offset);var target=level.getBlockEntity(proxyPos);
                check(target!=null,"source all12 real cyclotron lane proxy positions exist");int lane=1-offset;
                for(var side:Direction.values()) {
                    for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
                    var view=target.getCapability(ForgeCapabilities.ITEM_HANDLER,side).orElseThrow(AssertionError::new);views.add(view);equal(5,view.getSlots(),"source lane2inputs+all3outputs");
                    check(view.insertItem(0,new ItemStack(Items.BARRIER,7),false).isEmpty(),"actual lane particle insertion");check(view.insertItem(1,new ItemStack(Items.DIRT,7),false).isEmpty(),"actual lane target insertion");
                    for(int actual=0;actual<6;actual++)equal(actual==lane||actual==lane+3?7:0,items.getStackInSlot(actual).getCount(),"source exact lane input authority");
                    check(ItemStack.matches(new ItemStack(Items.DIRT),view.insertItem(0,new ItemStack(Items.DIRT),false)),"target cannot enter particle input");
                    for(int product=0;product<3;product++){items.setStackInSlot(6+product,new ItemStack(Items.DIAMOND,17));equal(1,view.extractItem(2+product,1,false).getCount(),"each lane accesses all3outputs");}
                    var fe=target.getCapability(ForgeCapabilities.ENERGY,side).orElseThrow(AssertionError::new);feViews.add(fe);host.setPower(0);equal(17,fe.receiveEnergy(17,false),"source proxy HE credit");
                    var fluid=target.getCapability(ForgeCapabilities.FLUID_HANDLER,side).orElseThrow(AssertionError::new);fluidViews.add(fluid);host.water().setFill(0);equal(17,fluid.fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER,17),net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE),"source proxy water credit");
                }
            }
            var inventory=items.serializeNBT().copy();host.setRemoved();
            for(var view:views){check(view.insertItem(0,new ItemStack(Items.BARRIER),false).is(Items.BARRIER),"retired lane cannot swallow particle");check(view.extractItem(2,1,false).isEmpty(),"retired lane cannot spend product");}
            for(var view:feViews)equal(0,view.receiveEnergy(7,false),"retired lane FE rejects offer");
            for(var view:fluidViews)equal(0,view.fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER,7),net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE),"retired lane fluid rejects offer");
            check(inventory.equals(items.serializeNBT()),"retired lane inventory snapshot preserved");equal(17,host.getPower(),"retired lane HE authority preserved");equal(17,host.water().getFill(),"retired lane tank authority preserved");
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);host.water().setFill(0);level.removeBlock(pos,false);}
        }} finally {manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionChemicalLifetime", timeoutTicks = 300)
    public static void chemicalAndLaserTwelveHostsKeepCachedWorldResourcesBoundToTheirHost(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        var blocks=List.of(ModBlocks.MACHINE_ANNIHILATOR.get(),ModBlocks.MACHINE_DEUTERIUM_TOWER.get(),ModBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get(),
                ModBlocks.MACHINE_GASCENT.get(),ModBlocks.MACHINE_MIXER.get(),ModBlocks.MACHINE_ELECTROLYSER.get(),ModBlocks.MACHINE_RADIOLYSIS.get(),
                ModBlocks.MACHINE_SILEX.get(),ModBlocks.MACHINE_CYCLOTRON.get(),ModBlocks.MACHINE_FEL.get(),ModBlocks.MACHINE_PRECASS.get(),ModBlocks.MACHINE_PUREX.get());
        for(var block:blocks) {
            var pos=helper.absolutePos(new BlockPos(122000+index++*48,200,123000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);var items=chemicalItems(host);
            if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,new ItemStack(Items.IRON_INGOT,17));
            var inventory=items==null?null:items.serializeNBT().copy();
            if(host instanceof HbmEnergyHandler energy)energy.setPower(217);
            long power=host instanceof HbmEnergyHandler energy?energy.getPower():0;
            var tanks=host instanceof HbmFluidUser user?user.getAllTanks():List.<HbmFluidTank>of();
            for(var tank:tanks){tank.setTankType(HbmFluids.WATER);tank.withPressure(0);tank.setFill(31);}
            var fills=tanks.stream().map(HbmFluidTank::getFill).toList();
            var itemViews=new ArrayList<IItemHandler>();var energyViews=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
            var fluidViews=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            for(var side:Direction.values()) {
                host.getCapability(ForgeCapabilities.ITEM_HANDLER,side).ifPresent(itemViews::add);
                host.getCapability(ForgeCapabilities.ENERGY,side).ifPresent(energyViews::add);
                host.getCapability(ForgeCapabilities.FLUID_HANDLER,side).ifPresent(fluidViews::add);
            }
            if(host instanceof DeuteriumTowerBlockEntity||host instanceof DeuteriumExtractorBlockEntity||host instanceof FelBlockEntity)
                check(itemViews.isEmpty(),"source inventory-free production host exposes no external item interface");
            host.setRemoved();boolean bad=false;var water=HbmFluidForgeMappings.toForge(HbmFluids.WATER,7);
            var execute=net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;var simulate=net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
            for(var view:itemViews)for(int slot=0;slot<view.getSlots();slot++) {
                var offer=new ItemStack(Items.DIRT,7);bad|=view.isItemValid(slot,offer);
                bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),true));bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),false));
                bad|=!view.extractItem(slot,1,true).isEmpty();bad|=!view.extractItem(slot,1,false).isEmpty();
            }
            for(var view:energyViews){bad|=view.receiveEnergy(7,true)!=0;bad|=view.receiveEnergy(7,false)!=0;bad|=view.extractEnergy(7,true)!=0;bad|=view.extractEnergy(7,false)!=0;}
            for(var view:fluidViews){bad|=view.fill(water,simulate)!=0;bad|=view.fill(water,execute)!=0;bad|=!view.drain(7,simulate).isEmpty();bad|=!view.drain(7,execute).isEmpty();for(int tank=0;tank<view.getTanks();tank++)bad|=view.isFluidValid(tank,water);}
            if(bad||items!=null&&!inventory.equals(items.serializeNBT())||!fills.equals(tanks.stream().map(HbmFluidTank::getFill).toList())
                    ||host instanceof HbmEnergyHandler energy&&energy.getPower()!=power)failures.add(block.toString());
            if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
            for(var tank:tanks)tank.setFill(0);level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"retired chemical/laser host resources remain intact: "+failures);helper.succeed();
    }

    private static ItemStackHandler chemicalItems(BlockEntity host) {
        if(host instanceof AnnihilatorBlockEntity machine)return machine.getItems();
        if(host instanceof GasCentBlockEntity machine)return machine.getItems();
        if(host instanceof MixerBlockEntity machine)return machine.getItems();
        if(host instanceof ElectrolyserBlockEntity machine)return machine.getItems();
        if(host instanceof RadiolysisBlockEntity machine)return machine.getItems();
        if(host instanceof SilexBlockEntity machine)return machine.getItems();
        if(host instanceof CyclotronBlockEntity machine)return machine.getItems();
        if(host instanceof FelBlockEntity machine)return machine.getItems();
        if(host instanceof LegacyGenericSelectorMachineBlockEntity machine)return machine.getItems();
        return null;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderSlots")
    public static void shredderSlotLimitsSelectAchievableBatchesAndPreserveOversizedInputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var alternatives = net.minecraft.world.item.crafting.Ingredient.of(Items.ENDER_PEARL, Items.IRON_INGOT);
        var large = shredderRecipe("large", HbmIngredient.of(alternatives, 17), new ItemStack(Items.GOLD_INGOT), 0);
        var small = shredderRecipe("small", HbmIngredient.of(Items.ENDER_PEARL, 2), new ItemStack(Items.GOLD_NUGGET), 1);
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        try {
            manager.replaceRecipes(List.of(large));
            var pipe = host.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            items.setStackInSlot(27, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(28, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            host.setPower(296);
            for (int slot = 0; slot < 9; slot++) {
                var pearl = new ItemStack(Items.ENDER_PEARL);
                check(!items.isItemValid(slot, pearl) && !pipe.isItemValid(slot, pearl)
                        && ItemStack.matches(pearl, pipe.insertItem(slot, pearl.copy(), true))
                        && ItemStack.matches(pearl, pipe.insertItem(slot, pearl.copy(), false))
                        && items.getStackInSlot(slot).isEmpty(), "a 16-stack cannot start a 17-item batch in slot " + slot);
            }
            for (int n = 0; n < 16; n++) {
                check(pipe.insertItem(7, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                        "the alternative with a larger stack limit can arrive singly");
            }
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(296, host.getPower(), "sixteen ingots leave the incomplete batch idle");
            check(pipe.insertItem(7, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "complete the large batch");
            manager.replaceRecipes(List.of(large, small));
            for (int slot = 0; slot < 7; slot++) {
                var pearl = new ItemStack(Items.ENDER_PEARL);
                check(pipe.isItemValid(slot, pearl) && pipe.insertItem(slot, pearl.copy(), true).isEmpty()
                        && items.getStackInSlot(slot).isEmpty(), "reachable second recipe allows a partial delivery");
                check(pipe.insertItem(slot, pearl.copy(), false).isEmpty()
                        && pipe.insertItem(slot, pearl.copy(), false).isEmpty(), "complete the reachable pair");
                check(ItemStack.matches(pearl, pipe.insertItem(slot, pearl.copy(), false))
                        && items.getStackInSlot(slot).getCount() == 2,
                        "a complete pair yields to empty slots despite the overlapping 17-item recipe");
            }
            var old = new ItemStack(Items.ENDER_PEARL, 19);
            old.getOrCreateTag().putString("source_batch", "keep");
            items.setStackInSlot(8, old.copy());
            host.load(host.saveWithoutMetadata());
            check(ItemStack.matches(old, items.getStackInSlot(8)), "the old oversized stack survives disk loading");
            for (int tick = 1; tick < ShredderBlockEntity.PROCESSING_SPEED; tick++) {
                ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            }
            equal(1, host.getPower(), "source starts the final tick with one HE");
            equal(59, host.getProgress(), "nine inputs share one cycle");
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(0, host.getPower(), "one positive HE completes the last tick");
            for (int slot = 0; slot < 8; slot++) check(items.getStackInSlot(slot).isEmpty(), "paid input " + slot);
            check(ItemStack.matches(old.copyWithCount(2), items.getStackInSlot(8)),
                    "the saved stack pays all seventeen and retains the tagged remainder");
            check(ItemStack.matches(new ItemStack(Items.GOLD_NUGGET, 7), pipe.extractItem(9, 64, false))
                    && ItemStack.matches(new ItemStack(Items.GOLD_INGOT, 2), pipe.extractItem(10, 64, false)),
                    "all nine independent batches settle once in source order");
            for (int slot : new int[] {27, 28}) {
                equal(1, items.getStackInSlot(slot).getDamageValue(), "one blade wear per shared cycle");
            }
        } finally {
            manager.replaceRecipes(saved);
            for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderOutputLimit")
    public static void shredderRefusesOversizedWholeProductsBeforeUsingPowerOrBlades(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        try {
            manager.replaceRecipes(List.of(
                    shredderRecipe("over_item", HbmIngredient.of(Items.DIAMOND, 1), new ItemStack(Items.ENDER_PEARL, 17), 0),
                    shredderRecipe("over_slot", HbmIngredient.of(Items.COPPER_INGOT, 1), new ItemStack(Items.IRON_INGOT, 65), 1),
                    shredderRecipe("exact", HbmIngredient.of(Items.EMERALD, 1), new ItemStack(Items.ENDER_PEARL, 16), 2)));
            items.setStackInSlot(27, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(28, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(0, new ItemStack(Items.DIAMOND));
            items.setStackInSlot(1, new ItemStack(Items.COPPER_INGOT));
            host.setPower(600);
            for (int tick = 0; tick < ShredderBlockEntity.PROCESSING_SPEED; tick++) {
                ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            }
            equal(600, host.getPower(), "oversized products cannot use an empty output slot");
            equal(0, host.getProgress(), "blocked batches never begin");
            for (int slot : new int[] {27, 28}) {
                equal(0, items.getStackInSlot(slot).getDamageValue(), "blocked batches preserve blades");
            }
            items.setStackInSlot(8, new ItemStack(Items.EMERALD));
            for (int tick = 0; tick < ShredderBlockEntity.PROCESSING_SPEED; tick++) {
                ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            }
            equal(300, host.getPower(), "only the valid batch enables a cycle");
            check(items.getStackInSlot(0).is(Items.DIAMOND) && items.getStackInSlot(1).is(Items.COPPER_INGOT)
                    && items.getStackInSlot(8).isEmpty(), "an active neighboring slot cannot spend blocked inputs");
            check(ItemStack.matches(new ItemStack(Items.ENDER_PEARL, 16), items.getStackInSlot(9)),
                    "exactly one legal whole output reaches the first free slot");
            for (int slot = 10; slot <= 26; slot++) check(items.getStackInSlot(slot).isEmpty(), "no split overflow");
        } finally {
            manager.replaceRecipes(saved);
            for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderRolls")
    public static void shredderReservesEveryPossibleProductAndRollsOnceOnCompletion(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        try {
            var product = HbmItemOutput.oneOf(List.of(
                    new HbmItemOutput.Entry(new ItemStack(Items.IRON_INGOT), 1, 1),
                    new HbmItemOutput.Entry(new ItemStack(Items.COPPER_INGOT, 2), 1, 1),
                    new HbmItemOutput.Entry(new ItemStack(Items.DIAMOND, 65), 1, 0)));
            int[] rolls = {0};
            var recipe = new ItemProcessingRecipe(new ResourceLocation("test", "shredder_weighted"),
                    ItemProcessingRecipe.Machine.SHREDDER, HbmIngredient.of(Items.CLAY_BALL, 2),
                    List.of(product), java.util.Optional.empty(), 60, 0) {
                @Override
                public List<ItemStack> rollOutputStacks(net.minecraft.util.RandomSource random) {
                    rolls[0]++;
                    return super.rollOutputStacks(random);
                }
            };
            manager.replaceRecipes(List.of(recipe));
            items.setStackInSlot(27, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(28, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(0, new ItemStack(Items.CLAY_BALL, 3));
            for (int slot = 9; slot <= 26; slot++) items.setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, 63));
            items.setStackInSlot(26, new ItemStack(Items.COPPER_INGOT, 63));
            host.setPower(300);
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            check(rolls[0] == 0 && host.getPower() == 300 && host.getProgress() == 0,
                    "one insufficient copper slot blocks both outcomes without rolling");
            items.setStackInSlot(26, new ItemStack(Items.COPPER_INGOT, 62));
            for (int tick = 1; tick <= ShredderBlockEntity.PROCESSING_SPEED; tick++) {
                ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                equal(tick == ShredderBlockEntity.PROCESSING_SPEED ? 1 : 0, rolls[0], "only roll at settlement");
            }
            int iron = items.getStackInSlot(9).getCount();
            int copper = items.getStackInSlot(26).getCount();
            check(host.getPower() == 0 && items.getStackInSlot(0).getCount() == 1
                    && (iron == 64 && copper == 62 || iron == 63 && copper == 64),
                    "exactly one legal product and one paid batch");
        } finally {
            manager.replaceRecipes(saved);
            for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static ItemProcessingRecipe shredderRecipe(String name, HbmIngredient input, ItemStack output, int order) {
        return new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_shredder_" + name),
                ItemProcessingRecipe.Machine.SHREDDER, input, List.of(HbmItemOutput.of(output)),
                java.util.Optional.empty(), ShredderBlockEntity.PROCESSING_SPEED, 0F, order);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderAutoBalanceUi")
    public static void shredderBalancesManualClicksShiftAndPipesWithoutIdleRescans(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        int[] matches = {0};
        var recipe = new ItemProcessingRecipe(new ResourceLocation("test", "shredder_balance_ui"),
                ItemProcessingRecipe.Machine.SHREDDER, HbmIngredient.of(Items.BARRIER, 1),
                List.of(HbmItemOutput.of(new ItemStack(Items.IRON_INGOT))), java.util.Optional.empty(), 60, 0) {
            @Override
            public boolean matches(ItemStack stack) {
                matches[0]++;
                return super.matches(stack);
            }
        };
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var menu = new com.hbm.ntm.menu.ShredderMenu(1, player.getInventory(), host);
        var previous = player.getInventory().getItem(9).copy();
        try {
            manager.replaceRecipes(List.of(recipe));
            menu.setCarried(new ItemStack(Items.BARRIER, 64));
            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty(), "manual cursor deposits all inputs");
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            for (int slot = 0; slot < 9; slot++) equal(slot == 0 ? 8 : 7, items.getStackInSlot(slot).getCount(), "manual placement balances");

            menu.setCarried(new ItemStack(Items.BARRIER, 64));
            menu.clicked(1, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
            equal(7, menu.getCarried().getCount(), "manual merge leaves only cursor overflow");
            for (int tick = 0; tick < ShredderBlockEntity.INPUT_BALANCE_INTERVAL; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            for (int slot = 0; slot < 9; slot++) equal(slot < 4 ? 14 : 13, items.getStackInSlot(slot).getCount(), "in-place UI merge also triggers balance");

            for (int slot = 0; slot < 9; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            menu.setCarried(ItemStack.EMPTY);
            player.getInventory().setItem(9, new ItemStack(Items.BARRIER, 64));
            check(menu.quickMoveStack(player, 30).getCount() == 64, "Shift moves the full player stack");
            for (int tick = 0; tick < ShredderBlockEntity.INPUT_BALANCE_INTERVAL; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            for (int slot = 0; slot < 9; slot++) equal(slot == 0 ? 8 : 7, items.getStackInSlot(slot).getCount(), "Shift balances");

            for (int slot = 0; slot < 9; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            for (int tick = 0; tick < ShredderBlockEntity.INPUT_BALANCE_INTERVAL; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            var pipe = host.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            check(pipe.insertItem(0, new ItemStack(Items.BARRIER, 64), true).isEmpty(), "pipe simulation accepts");
            int before = matches[0];
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(before, matches[0], "simulation does not schedule balancing");
            check(items.getStackInSlot(0).isEmpty(), "simulation leaves inventory empty");
            check(pipe.insertItem(0, new ItemStack(Items.BARRIER, 64), false).isEmpty(), "pipe commits");
            for (int tick = 0; tick < ShredderBlockEntity.INPUT_BALANCE_INTERVAL; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            for (int slot = 0; slot < 9; slot++) equal(slot == 0 ? 8 : 7, items.getStackInSlot(slot).getCount(), "pipe balances");
            before = matches[0];
            var stable = items.getStackInSlot(0);
            items.setStackInSlot(9, new ItemStack(Items.IRON_INGOT));
            for (int tick = 0; tick < 100; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(before, matches[0], "idle and output changes never repeat balancing recipe lookups");
            check(stable == items.getStackInSlot(0), "stable stacks are not rewritten");

            // A real input write every tick must still produce at most one balancing scan per second.
            items.setStackInSlot(0, items.getStackInSlot(0).copyWithCount(9));
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            before = matches[0];
            for (int tick = 1; tick <= 60; tick++) {
                items.setStackInSlot(0, items.getStackInSlot(0).copyWithCount(items.getStackInSlot(0).getCount() + 1));
                ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                equal(before + tick / ShredderBlockEntity.INPUT_BALANCE_INTERVAL, matches[0], "continuous deliveries coalesce without starving the pending balance");
            }
            int total = 0;
            for (int slot = 0; slot < 9; slot++) total += items.getStackInSlot(slot).getCount();
            equal(125, total, "all sixty deferred deliveries survive throttling");

            // Disable power while inspecting the completion tick: recipe lookups now isolate balancing.
            for (int slot = 0; slot < 9; slot++) items.setStackInSlot(slot, new ItemStack(Items.BARRIER, 8));
            items.setStackInSlot(27, new ItemStack(ModItems.SHREDDER_BLADES_DESH.get()));
            items.setStackInSlot(28, new ItemStack(ModItems.SHREDDER_BLADES_DESH.get()));
            host.setPower(100);
            for (int tick = 0; tick < 20; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(0, host.getPower(), "fast processing cycle completed");
            before = matches[0];
            for (int tick = 0; tick < 40; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(before, matches[0], "processing debit never schedules another balancing scan");
        } finally {
            player.getInventory().setItem(9, previous);
            menu.setCarried(ItemStack.EMPTY);
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            manager.replaceRecipes(saved);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderAutoBalanceBatches")
    public static void shredderBalancesWholeBatchesPreservingTagsLimitsAndParallelOutput(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        try {
            manager.replaceRecipes(List.of(shredderRecipe("balance_pairs", HbmIngredient.of(Items.BARRIER, 2), new ItemStack(Items.IRON_INGOT, 3), 0)));
            items.setStackInSlot(0, new ItemStack(Items.BARRIER, 19));
            items.setStackInSlot(27, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(28, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            host.setPower(300);
            for (int tick = 0; tick < 60; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(1, items.getStackInSlot(0).getCount(), "odd input remains after nine whole pairs");
            for (int slot = 1; slot < 9; slot++) check(items.getStackInSlot(slot).isEmpty(), "all nine pairs were ready");
            equal(27, items.getStackInSlot(9).getCount(), "nine parallel outputs for one cycle");
            equal(0, host.getPower(), "one shared cycle energy cost");
            equal(1, items.getStackInSlot(27).getDamageValue(), "one shared cycle blade wear");

            for (int slot = 0; slot < 9; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            var named = new ItemStack(Items.BARRIER, 5);
            named.getOrCreateTag().putString("identity", "keep");
            items.setStackInSlot(0, named.copy());
            items.setStackInSlot(1, new ItemStack(Items.BARRIER));
            items.setStackInSlot(2, new ItemStack(Items.STRUCTURE_VOID));
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            int tagged = 0, plain = 0;
            for (int slot = 0; slot < 9; slot++) {
                var stack = items.getStackInSlot(slot);
                if (!stack.is(Items.BARRIER)) continue;
                if (stack.hasTag()) {
                    check(java.util.Objects.equals(named.getTag(), stack.getTag()), "full NBT survives distribution");
                    tagged += stack.getCount();
                } else plain += stack.getCount();
            }
            equal(5, tagged, "tagged count conserved");
            equal(1, plain, "distinct NBT fragments never combine");
            check(items.getStackInSlot(2).is(Items.STRUCTURE_VOID), "unrelated input stays in its slot");

            manager.replaceRecipes(List.of(shredderRecipe("balance_capacity", HbmIngredient.of(Items.BARRIER, 3), new ItemStack(Items.IRON_INGOT), 0)));
            for (int slot = 0; slot < 9; slot++) items.setStackInSlot(slot, new ItemStack(Items.BARRIER, 64));
            for (int tick = 0; tick < ShredderBlockEntity.INPUT_BALANCE_INTERVAL; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            for (int slot = 0; slot < 9; slot++) equal(64, items.getStackInSlot(slot).getCount(), "non-divisible stack capacities conserve full inventory");
            for (int slot = 0; slot < 9; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            items.setStackInSlot(0, new ItemStack(Items.BARRIER, 65));
            for (int tick = 0; tick < ShredderBlockEntity.INPUT_BALANCE_INTERVAL; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(65, items.getStackInSlot(0).getCount(), "stored oversized input preserved");
            for (int slot = 1; slot < 9; slot++) check(items.getStackInSlot(slot).isEmpty(), "oversized input not redistributed");
        } finally {
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            manager.replaceRecipes(saved);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderBladeSpeed")
    public static void shredderBladeQualityUsesIntegerCyclesCappedAtTripleSpeed(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        var blades = List.of(ModItems.SHREDDER_BLADES_STEEL.get(), ModItems.SHREDDER_BLADES_TITANIUM.get(), ModItems.SHREDDER_BLADES_DESH.get());
        try {
            manager.replaceRecipes(List.of(shredderRecipe("blade_speed", HbmIngredient.of(Items.BARRIER, 1), new ItemStack(Items.IRON_INGOT), 0)));
            for (int left = 0; left < blades.size(); left++) {
                for (int right = 0; right < blades.size(); right++) {
                    for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
                    items.setStackInSlot(27, new ItemStack(blades.get(left)));
                    items.setStackInSlot(28, new ItemStack(blades.get(right)));
                    items.setStackInSlot(0, new ItemStack(Items.BARRIER));
                    host.setPower(10000);
                    int duration = 60 / (Math.min(left, right) + 1);
                    for (int tick = 1; tick < duration; tick++) {
                        ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                        equal(duration, host.getProcessingTime(), "integer duration uses slower blade");
                        equal(tick, host.getProgress(), "one tick of progress, no fractional accumulation");
                        check(items.getStackInSlot(9).isEmpty(), "no early output");
                    }
                    ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                    equal(0, host.getProgress(), "cycle ends exactly on integer duration");
                    equal(10000 - 5 * duration, host.getPower(), "same per-tick consumption");
                    equal(1, items.getStackInSlot(9).getCount(), "exactly one batch produced");
                    equal(left == 2 ? 0 : 1, items.getStackInSlot(27).getDamageValue(), "left blade wears once");
                    equal(right == 2 ? 0 : 1, items.getStackInSlot(28).getDamageValue(), "right blade wears once");
                }
            }
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            items.setStackInSlot(0, new ItemStack(Items.BARRIER));
            items.setStackInSlot(27, new ItemStack(blades.get(0)));
            items.setStackInSlot(28, new ItemStack(blades.get(0)));
            host.setPower(10000);
            for (int tick = 0; tick < 29; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            items.setStackInSlot(27, new ItemStack(blades.get(2)));
            items.setStackInSlot(28, new ItemStack(blades.get(2)));
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(10, host.getProgress(), "29/60 completed scales down to nine whole fast ticks before advancing");
            var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
            var serverMenu = new com.hbm.ntm.menu.ShredderMenu(1, player.getInventory(), host);
            var mirror = new ShredderBlockEntity(pos, host.getBlockState());
            var clientMenu = new com.hbm.ntm.menu.ShredderMenu(2, player.getInventory(), mirror);
            mirrorActualMenuData(serverMenu, clientMenu);
            equal(50, clientMenu.getProgressWidth(100), "menu synchronizes actual twenty-tick cycle denominator");
            for (int tick = 0; tick < 9; tick++) ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            check(items.getStackInSlot(9).isEmpty(), "rounded progress cannot settle early");
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(1, items.getStackInSlot(9).getCount(), "swapped blades settle at the integer boundary");
            equal(3, ((com.hbm.ntm.item.ShredderBladeItem) blades.get(2)).speedMultiplier(), "best registered blade is capped at 300 percent");
        } finally {
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            manager.replaceRecipes(saved);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderRaw")
    public static void shredderProcessesCompleteRawMetalPairsPerSlot(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlock(pos, ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (ShredderBlockEntity) level.getBlockEntity(pos);
        var items = host.getItems();
        var input = host.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
        items.setStackInSlot(27, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
        items.setStackInSlot(28, new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
        host.setPower(10000);
        check(input.insertItem(0, new ItemStack(Items.RAW_IRON), false).isEmpty(), "accept single raw iron");
        ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
        equal(10000, host.getPower(), "incomplete batch waits without spending power");
        check(input.insertItem(0, new ItemStack(Items.RAW_IRON), false).isEmpty(), "automation completes a pair");
        items.setStackInSlot(1, new ItemStack(Items.RAW_GOLD, 3));
        items.setStackInSlot(2, new ItemStack(Items.RAW_COPPER, 4));
        items.setStackInSlot(3, new ItemStack(Items.RAW_IRON));
        for (int tick = 0; tick < ShredderBlockEntity.PROCESSING_SPEED; tick++) {
            ShredderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
        }
        var powders = List.of(ModItems.IRON_POWDER.get(), ModItems.legacyItem("powder_gold").get(), ModItems.COPPER_POWDER.get());
        equal(1, items.getStackInSlot(0).getCount(), "iron odd remainder stays with its batch");
        equal(1, items.getStackInSlot(1).getCount(), "gold odd remainder stays with its batch");
        for (int slot = 2; slot <= 8; slot++) check(items.getStackInSlot(slot).isEmpty(), "all copper pairs paid");
        for (int slot = 0; slot < powders.size(); slot++) {
            check(ItemStack.matches(new ItemStack(powders.get(slot), slot == 2 ? 6 : 3), items.getStackInSlot(9 + slot)),
                    "complete raw metal pairs process in parallel, including auto-distributed copper");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderOutput")
    public static void shredderDepositsWholeNamedSourceOutputsWithoutSplittingOrLosingFeed(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(120650,200,121000));var manager=level.getRecipeManager();
        var original=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new com.hbm.ntm.recipe.ItemProcessingRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"io_shredder_barrier"),
                com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.SHREDDER,com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),
                List.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.IRON_INGOT,2))),java.util.Optional.empty(),60,0F,-100));
        manager.replaceRecipes(recipes);level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(ShredderBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        try {
            items.setStackInSlot(27,new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));items.setStackInSlot(28,new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get()));
            items.setStackInSlot(0,new ItemStack(Items.BARRIER,3));
            // Keep this single-slot output-capacity test independent of input auto-balancing.
            for(int slot=1;slot<=8;slot++)items.setStackInSlot(slot,new ItemStack(Items.STRUCTURE_VOID));
            for(int slot=9;slot<=26;slot++)items.setStackInSlot(slot,new ItemStack(Items.STONE,64));
            var named=new ItemStack(Items.IRON_INGOT,62);named.getOrCreateTag().putString("source_product","preserve");items.setStackInSlot(9,named.copy());host.setPower(10000);
            for(int tick=0;tick<60;tick++)ShredderBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(64,items.getStackInSlot(9).getCount(),"source item/meta merge ignores ordinary NBT");check(java.util.Objects.equals(named.getTag(),items.getStackInSlot(9).getTag()),"source merge preserves named output NBT");
            equal(2,items.getStackInSlot(0).getCount(),"successful output consumes exactly one feed");
            items.setStackInSlot(9,new ItemStack(Items.IRON_INGOT,63));items.setStackInSlot(10,new ItemStack(Items.IRON_INGOT,63));host.setPower(10000);int damage=items.getStackInSlot(27).getDamageValue();
            for(int tick=0;tick<60;tick++)ShredderBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(2,items.getStackInSlot(0).getCount(),"source whole output cannot split2 across two single spaces");equal(damage,items.getStackInSlot(27).getDamageValue(),"source no single output fit does not use blade");equal(10000,host.getPower(),"source no output fit does not spend HE");
            items.setStackInSlot(10,ItemStack.EMPTY);for(int tick=0;tick<60;tick++)ShredderBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(63,items.getStackInSlot(9).getCount(),"source avoids splitting first result across partial slot");equal(2,items.getStackInSlot(10).getCount(),"source empty slot receives complete output batch");equal(1,items.getStackInSlot(0).getCount(),"freed whole output capacity resumes exactly once");
        } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionAutocrafterSource")
    public static void autocrafterKeepsFourItemFilteredInputStrictOutputAndExactCraftDebit(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(120600,200,121000));var manager=level.getRecipeManager();
        var original=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new net.minecraft.world.item.crafting.ShapelessRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"io_autocrafter_barrier"),"",
                net.minecraft.world.item.crafting.CraftingBookCategory.MISC,new ItemStack(Items.DIAMOND),
                net.minecraft.core.NonNullList.of(net.minecraft.world.item.crafting.Ingredient.EMPTY,net.minecraft.world.item.crafting.Ingredient.of(Items.BARRIER))));
        manager.replaceRecipes(recipes);level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_AUTOCRAFTER.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(AutocrafterBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        try {
            items.setStackInSlot(0,new ItemStack(Items.BARRIER));host.updatePatternSlot(0,items.getStackInSlot(0));
            equal(1,host.getRecipeCount(),"actual source template resolves fixture recipe");
            var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);
            equal(10,view.getSlots(),"external view hides templates and battery");
            check(view.insertItem(0,new ItemStack(Items.BARRIER,5),false).getCount()==5,"source input hard limit four per offer");
            check(view.insertItem(0,new ItemStack(Items.BARRIER,4),false).isEmpty(),"source accepts exactly four filtered items");
            equal(4,items.getStackInSlot(10).getCount(),"external filter maps real ingredient slot10");
            check(view.extractItem(0,1,false).isEmpty(),"matching filtered input cannot be removed");
            var named=new ItemStack(Items.DIAMOND,63);named.getOrCreateTag().putString("source_strict_output","keep");items.setStackInSlot(19,named.copy());host.setPower(500);
            AutocrafterBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(4,items.getStackInSlot(10).getCount(),"source strict output NBT mismatch blocks without losing feed");equal(500,host.getPower(),"blocked strict output spends no HE");
            items.setStackInSlot(19,new ItemStack(Items.DIAMOND,63));AutocrafterBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(3,items.getStackInSlot(10).getCount(),"actual source crafting consumes one ingredient");equal(64,items.getStackInSlot(19).getCount(),"actual crafting credits one product");equal(400,host.getPower(),"actual source craft spends100HE exactly");
            AutocrafterBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(3,items.getStackInSlot(10).getCount(),"full product blocks feed consumption");equal(400,host.getPower(),"full output blocks energy debit");
            equal(1,view.extractItem(9,1,false).getCount(),"source actual product external extraction");AutocrafterBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(2,items.getStackInSlot(10).getCount(),"actual extraction frees capacity and resumes feed");equal(300,host.getPower(),"resumed craft spends once");
            items.setStackInSlot(10,new ItemStack(Items.DIRT,3));equal(3,view.extractItem(0,3,false).getCount(),"source mismatching input is recoverable through filtered port");
        } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionShredderSource")
    public static void shredderExternalBatteryBladeAndBalancedNamedInputsKeepSourcePermissions(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(120500,200,121000));
        var manager=level.getRecipeManager();var original=List.copyOf(manager.getRecipes());
        var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new com.hbm.ntm.recipe.ItemProcessingRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"io_shredder_balancing"),
                com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.SHREDDER,com.hbm.ntm.recipe.HbmIngredient.of(Items.BARRIER,1),
                List.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.IRON_INGOT))),java.util.Optional.empty(),60,0F,-100));
        manager.replaceRecipes(recipes);
        level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_SHREDDER.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(ShredderBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        try {
        var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);
        var battery=new ItemStack(ModItems.BATTERY_LEAD.get());
        check(items.isItemValid(29,battery),"source internal battery slot remains valid");
        check(ItemStack.matches(battery,view.insertItem(29,battery.copy(),false)),"source physical battery insertion forbidden despite visible slot29");
        var blade=new ItemStack(ModItems.SHREDDER_BLADES_STEEL.get());
        for(int damage:new int[]{0,blade.getMaxDamage()-1,blade.getMaxDamage(),blade.getMaxDamage()+1}) {
            blade.setDamageValue(damage);items.setStackInSlot(27,blade.copy());
            equal(damage==blade.getMaxDamage()?1:0,view.extractItem(27,1,true).getCount(),"source blade extraction only at exact maxDamage");
        }
        var input=new ItemStack(Items.BARRIER);check(items.isItemValid(0,input),"current recipe manager exposes deterministic source balancing fixture");
        for(int slot=0;slot<9;slot++)items.setStackInSlot(slot,input.copyWithCount(8));
        var lesser=input.copyWithCount(2);lesser.getOrCreateTag().putString("source_named","lesser");items.setStackInSlot(1,lesser);
        check(ItemStack.matches(input,view.insertItem(0,input.copy(),true)),"source same item/meta lesser slot blocks larger target regardless ordinary NBT");
        check(view.insertItem(1,lesser.copyWithCount(1),false).isEmpty(),"source least-filled matching slot accepts input");
        equal(3,items.getStackInSlot(1).getCount(),"source balanced target credits once");
        } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);manager.replaceRecipes(original);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "productionProcessingLifetime", timeoutTicks = 300)
    public static void productionEightExternalViewsKeepLiveProductsAndRejectRetiredInventoriesAndResources(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0; var failures = new ArrayList<String>();
        var blocks = List.of(ModBlocks.MACHINE_CENTRIFUGE.get(), ModBlocks.MACHINE_CRYSTALLIZER.get(),
                ModBlocks.MACHINE_SHREDDER.get(), ModBlocks.MACHINE_MICROWAVE.get(), ModBlocks.MACHINE_AMMO_PRESS.get(),
                ModBlocks.MACHINE_AUTOCRAFTER.get(), ModBlocks.MACHINE_SOLDERING_STATION.get(), ModBlocks.MACHINE_EXPOSURE_CHAMBER.get());
        int[] products = {2,2,9,1,9,19,6,4};
        for (var block : blocks) {
            var pos = helper.absolutePos(new BlockPos(120000 + index * 48,200,121000));
            level.getChunkAt(pos); level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos); var items = items(host);
            var product = new ItemStack(Items.IRON_INGOT,17); product.getOrCreateTag().putString("io_lifetime","preserve");
            items.setStackInSlot(products[index++],product.copy());
            var views = new ArrayList<IItemHandler>();
            var options = new ArrayList<net.minecraftforge.common.util.LazyOptional<IItemHandler>>();
            boolean liveOutput = false;
            for (var face : Direction.values()) {
                var option = host.getCapability(ForgeCapabilities.ITEM_HANDLER,face); var view = option.orElseThrow(AssertionError::new);
                options.add(option); views.add(view);
                for (int slot=0;slot<view.getSlots();slot++) {
                    var extract = view.extractItem(slot,1,true);
                    if (!extract.isEmpty()) {
                        check(ItemStack.matches(product.copyWithCount(1),extract),"live product simulation retains exact NBT/count"); liveOutput=true;
                    }
                }
            }
            check(liveOutput,"actual source product externally accessible " + block);
            var inventory = items.serializeNBT().copy();
            var feOption=host.getCapability(ForgeCapabilities.ENERGY,Direction.NORTH);
            var fe=feOption.orElse(null); long stored=0;
            if (host instanceof HbmEnergyHandler power) {
                check(fe!=null,"source powered production host has real FE input"); power.setPower(200);
                equal(17,fe.receiveEnergy(17,true),"live FE simulation accepts exact offer"); equal(200,power.getPower(),"live FE simulation does not credit");
                equal(17,fe.receiveEnergy(17,false),"live FE execution accepts exact offer"); equal(217,power.getPower(),"FE shares native authority"); stored=217;
            } else check(fe==null,"source ammo press has no invented power input");
            var fluidOption=host.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.NORTH); var fluid=fluidOption.orElse(null);
            var tanks=host instanceof HbmFluidUser user ? user.getAllTanks() : List.<HbmFluidTank>of();
            var water=HbmFluidForgeMappings.toForge(HbmFluids.WATER,17);
            if (fluid!=null) {
                for(var tank:tanks) {tank.setFill(0);tank.setTankType(HbmFluids.WATER);tank.withPressure(0);}
                equal(17,fluid.fill(water,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE),"source receiving fluid role credits exact offer");
                check(fluid.drain(1,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(),"source input tank cannot be drained as product");
            }
            var fills=tanks.stream().map(HbmFluidTank::getFill).toList(); host.setRemoved(); boolean bad=false;
            for(int face=0;face<views.size();face++) {
                bad |= options.get(face).isPresent(); var view=views.get(face);
                for(int slot=0;slot<view.getSlots();slot++) {
                    for(var offer:List.of(new ItemStack(Items.RAW_IRON,7),new ItemStack(Items.DIRT,7))) {
                        bad |= view.isItemValid(slot,offer);
                        bad |= !ItemStack.matches(offer,view.insertItem(slot,offer.copy(),true));
                        bad |= !ItemStack.matches(offer,view.insertItem(slot,offer.copy(),false));
                    }
                    bad |= !view.extractItem(slot,1,true).isEmpty(); bad |= !view.extractItem(slot,1,false).isEmpty();
                }
            }
            if(fe!=null) {bad |= feOption.isPresent();bad |= fe.receiveEnergy(17,true)!=0;bad |= fe.receiveEnergy(17,false)!=0;}
            if(fluid!=null) {
                bad |= fluidOption.isPresent();
                bad |= fluid.fill(water,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)!=0;
                bad |= fluid.fill(water,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)!=0;
                for(int tank=0;tank<fluid.getTanks();tank++)bad |= fluid.isFluidValid(tank,water);
            }
            if(bad || !inventory.equals(items.serializeNBT()) || !fills.equals(tanks.stream().map(HbmFluidTank::getFill).toList())
                    || host instanceof HbmEnergyHandler power && power.getPower()!=stored) failures.add(block.toString());
            for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
            for(var tank:tanks)tank.setFill(0);level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"retired production authorities remain intact: " + failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingPurifierIo")
    public static void purifierSixFacesKeepInputRolesAndRetireResolvedCapabilities(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(386000, 200, 130000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (AirPurifierBlockEntity) level.getBlockEntity(pos);
        var oldEnergy = new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
        var oldFluids = new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
        var air = HbmFluidForgeMappings.toForge(HbmFluids.AIR, 53);
        var water = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 53);
        var simulate = net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var execute = net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        try {
            for (var side : Direction.values()) {
                host.setPower(0);
                host.getCompressedAirTank().setFill(0);
                check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent(), "purifier has no invented item inventory");
                var energy = host.getCapability(ForgeCapabilities.ENERGY, side).orElseThrow(AssertionError::new);
                var fluid = host.getCapability(ForgeCapabilities.FLUID_HANDLER, side).orElseThrow(AssertionError::new);
                oldEnergy.add(energy);
                oldFluids.add(fluid);
                equal(53, energy.receiveEnergy(53, true), "six-face purifier FE simulation");
                equal(0, host.getPower(), "simulated FE does not charge");
                equal(53, energy.receiveEnergy(53, false), "six-face purifier FE commits exactly");
                equal(0, energy.extractEnergy(53, false), "purifier energy is input-only");
                equal(53, fluid.fill(air, simulate), "six-face purifier AIR simulation");
                equal(0, host.getCompressedAirTank().getFill(), "simulated AIR does not fill");
                equal(53, fluid.fill(air, execute), "six-face purifier AIR commits exactly");
                equal(0, fluid.fill(water, execute), "purifier refuses other types");
                check(fluid.drain(53, execute).isEmpty(), "purifier input AIR cannot be drained");
                equal(53, host.transferFluid(HbmFluids.AIR, 1, 53), "purifier refuses nonzero pressure");
                host.getCompressedAirTank().setFill(AirPurifierBlockEntity.AIR_CAPACITY - 7);
                equal(7, fluid.fill(air, execute), "full purifier accepts only remaining AIR space");
                host.setPower(AirPurifierBlockEntity.ENERGY_CAPACITY - 7);
                equal(7, energy.receiveEnergy(53, false), "full purifier accepts only remaining HE space");
            }
            host.invalidateCaps();
            host.setPower(100);
            host.getCompressedAirTank().setFill(100);
            for (var energy : oldEnergy) equal(0, energy.receiveEnergy(7, false), "invalidated purifier FE view closed");
            for (var fluid : oldFluids) equal(0, fluid.fill(air, execute), "invalidated purifier AIR view closed");
            host.reviveCaps();
            var currentEnergy = host.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(AssertionError::new);
            var currentFluid = host.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            equal(7, currentEnergy.receiveEnergy(7, false), "new purifier FE generation is live");
            equal(53, currentFluid.fill(air, execute), "new purifier AIR generation is live");
            for (var energy : oldEnergy) {
                equal(0, energy.receiveEnergy(7, true), "retired purifier FE generation stays closed after revival");
                equal(0, energy.receiveEnergy(7, false), "retired purifier FE generation cannot mutate revived host");
            }
            for (var fluid : oldFluids) equal(0, fluid.fill(air, execute), "retired purifier AIR generation stays closed after revival");
            equal(107, host.getPower(), "only current purifier FE generation changes stored HE");
            equal(153, host.getCompressedAirTank().getFill(), "only current AIR generation changes stored fluid");
        } finally {
            host.setPower(0);
            host.getCompressedAirTank().setFill(0);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingProcessingRevival", timeoutTicks = 300)
    public static void processingResolvedCapabilitiesRemainRetiredAfterHostRevival(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var failures = new ArrayList<String>();
        int index = 0;
        for (var block : List.of(ModBlocks.MACHINE_CENTRIFUGE.get(), ModBlocks.MACHINE_CRYSTALLIZER.get(),
                ModBlocks.MACHINE_SHREDDER.get(), ModBlocks.MACHINE_MICROWAVE.get(), ModBlocks.MACHINE_AMMO_PRESS.get(),
                ModBlocks.MACHINE_EXPOSURE_CHAMBER.get(), ModBlocks.MACHINE_SOLDERING_STATION.get(), ModBlocks.MACHINE_GASCENT.get(),
                ModBlocks.MACHINE_MIXER.get(), ModBlocks.MACHINE_ELECTROLYSER.get(), ModBlocks.MACHINE_RADIOLYSIS.get(),
                ModBlocks.MACHINE_SILEX.get(), ModBlocks.MACHINE_CYCLOTRON.get(), ModBlocks.PA_SOURCE.get(), ModBlocks.PA_RFC.get(),
                ModBlocks.PA_QUADRUPOLE.get(), ModBlocks.PA_DIPOLE.get(), ModBlocks.PA_DETECTOR.get())) {
            var pos = helper.absolutePos(new BlockPos(387000 + index++ * 32, 200, 130000));
            level.getChunkAt(pos);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            var inventory = (ItemStackHandler) host.getClass().getMethod("getItems").invoke(host);
            var oldItems = new java.util.EnumMap<Direction, IItemHandler>(Direction.class);
            var oldEnergy = new java.util.EnumMap<Direction, net.minecraftforge.energy.IEnergyStorage>(Direction.class);
            for (var side : Direction.values()) {
                host.getCapability(ForgeCapabilities.ITEM_HANDLER, side).ifPresent(view -> oldItems.put(side, view));
                host.getCapability(ForgeCapabilities.ENERGY, side).ifPresent(view -> oldEnergy.put(side, view));
            }
            try {
                for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, new ItemStack(Items.DIAMOND, 17));
                host.invalidateCaps();
                host.reviveCaps();
                for (var side : oldItems.keySet()) {
                    if (!host.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent())
                        failures.add(block + " new item capability missing " + side);
                }
                for (var side : oldEnergy.keySet()) {
                    if (!host.getCapability(ForgeCapabilities.ENERGY, side).isPresent())
                        failures.add(block + " new FE capability missing " + side);
                }
                var before = inventory.serializeNBT().copy();
                for (var view : oldItems.values()) for (int slot = 0; slot < view.getSlots(); slot++) {
                    if (!view.extractItem(slot, 1, true).isEmpty() || !view.extractItem(slot, 1, false).isEmpty()) {
                        failures.add(block + " retired item view active again");
                        break;
                    }
                }
                if (!before.equals(inventory.serializeNBT())) failures.add(block + " retired item view changed inventory");
                if (host instanceof HbmEnergyHandler energy) {
                    energy.setPower(17);
                    for (var view : oldEnergy.values()) {
                        if (view.receiveEnergy(7, true) != 0 || view.receiveEnergy(7, false) != 0
                                || view.extractEnergy(7, true) != 0 || view.extractEnergy(7, false) != 0) {
                            failures.add(block + " retired FE view active again");
                            break;
                        }
                    }
                    if (energy.getPower() != 17) failures.add(block + " retired FE view changed power");
                }
            } finally {
                for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
                if (host instanceof HbmEnergyHandler energy) energy.setPower(0);
                level.removeBlock(pos, false);
            }
        }
        check(failures.isEmpty(), "Resolved capability generations: " + failures);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingModernPortRevival", timeoutTicks = 300)
    public static void modernProductionPortViewsRemainRetiredAfterRevival(GameTestHelper helper) {
        var level = helper.getLevel();
        int index = 0;
        var failures = new ArrayList<String>();
        for (var block : List.of(ModBlocks.EUV_LITHOGRAPHY.get(), ModBlocks.SILICON_CRYSTAL_GROWER.get(),
                ModBlocks.ULTRAPURE_WATER_MACHINE.get(), ModBlocks.WAFER_DICER.get(), ModBlocks.WAFER_SAW.get(),
                ModBlocks.BLACK_HOLE_COMPRESSOR.get())) for (Direction facing : Direction.Plane.HORIZONTAL) {
            var pos = helper.absolutePos(new BlockPos(388000 + index++ * 48, 200, 130000));
            for (int x = -16; x <= 16; x += 16) for (int z = -16; z <= 16; z += 16) level.getChunkAt(pos.offset(x, 0, z));
            var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
            var host = level.getBlockEntity(pos);
            var layout = ((com.hbm.ntm.multiblock.MultiblockCoreBlock) block).getMultiblockLayout(state, level, pos);
            ItemStackHandler inventory = host instanceof EuvLithographyBlockEntity euv ? euv.inventory()
                    : host instanceof SemiconductorMachineBlockEntity semi ? semi.inventory() : ((BlackHoleCompressorBlockEntity) host).inventory();
            var views = new ArrayList<IItemHandler>();
            var energies = new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
            var fluids = new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            var positions = new ArrayList<BlockPos>(); positions.add(pos);
            for (var offset : layout.offsets()) positions.add(pos.offset(offset));
            for (var targetPos : positions) {
                var target = level.getBlockEntity(targetPos); if (target == null) continue;
                for (var side : Direction.values()) {
                    target.getCapability(ForgeCapabilities.ITEM_HANDLER, side).ifPresent(views::add);
                    target.getCapability(ForgeCapabilities.ENERGY, side).ifPresent(energies::add);
                    target.getCapability(ForgeCapabilities.FLUID_HANDLER, side).ifPresent(fluids::add);
                }
            }
            check(!views.isEmpty() && !energies.isEmpty(), "actual modern structure exposes its intended resource ports");
            try {
                for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, new ItemStack(Items.DIAMOND, 17));
                var before = inventory.serializeNBT().copy();
                host.invalidateCaps(); host.reviveCaps();
                ((HbmEnergyHandler) host).setPower(17);
                for (var view : views) for (int slot = 0; slot < view.getSlots(); slot++) {
                    if (!view.extractItem(slot, 1, true).isEmpty() || !view.extractItem(slot, 1, false).isEmpty()) {
                        failures.add(block + " " + facing + " stale item port active after revival"); break;
                    }
                }
                for (var energy : energies) if (energy.receiveEnergy(7, true) != 0 || energy.receiveEnergy(7, false) != 0) {
                    failures.add(block + " " + facing + " stale FE port active after revival"); break;
                }
                for (var fluid : fluids) if (fluid.fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER, 7), FluidAction.EXECUTE) != 0) {
                    failures.add(block + " " + facing + " stale fluid port active after revival"); break;
                }
                if (!before.equals(inventory.serializeNBT()) || ((HbmEnergyHandler) host).getPower() != 17)
                    failures.add(block + " " + facing + " stale port changed stored resources");
                boolean freshEnergy = false, freshItems = false;
                for (var targetPos : positions) {
                    var target = level.getBlockEntity(targetPos); if (target == null) continue;
                    for (var side : Direction.values()) {
                        freshItems |= target.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent();
                        freshEnergy |= target.getCapability(ForgeCapabilities.ENERGY, side).isPresent();
                    }
                }
                if (!freshEnergy || !freshItems) failures.add(block + " " + facing + " fresh ports missing after revival");
            } finally {
                for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
                ((HbmEnergyHandler) host).setPower(0);
                level.removeBlock(pos, false);
                for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
            }
        }
        check(failures.isEmpty(), "Modern port capability generations: " + failures);
        helper.succeed();
    }

    private static ItemStackHandler items(BlockEntity host) {
        if(host instanceof ProcessingMachineBlockEntity machine)return machine.getItems();
        if(host instanceof ShredderBlockEntity machine)return machine.getItems();
        if(host instanceof MicrowaveBlockEntity machine)return machine.getItems();
        if(host instanceof AmmoPressBlockEntity machine)return machine.getItems();
        if(host instanceof AutocrafterBlockEntity machine)return machine.getItems();
        if(host instanceof SolderingStationBlockEntity machine)return machine.getItems();
        return ((ExposureChamberBlockEntity)host).getItems();
    }

    private static void equal(long expected,long actual,String message){if(expected!=actual)throw new AssertionError(message+": expected "+expected+", got "+actual);}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
