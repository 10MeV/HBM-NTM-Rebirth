package com.hbm.ntm.dyson;

import com.hbm.ntm.util.HbmTextUtil;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.tile.HeatSource;
import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.blockentity.HbmEnergyNetworkBlockEntity;
import com.hbm.ntm.dyson.DysonMachineBlock.Kind;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.explosion.vnt.ExplosionVnt;
import com.hbm.ntm.explosion.vnt.standard.*;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModSounds;
import com.hbm.ntm.satellite.ISatelliteChip;
import com.hbm.ntm.satellite.SatelliteSavedData;
import com.hbm.saveddata.satellites.SatelliteDysonRelay;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public final class DysonMachineBlockEntity extends HbmEnergyNetworkBlockEntity implements HeatSource,
        com.hbm.ntm.api.tile.DysonConverter {
    public static final long LAUNCH_POWER = 20_000_000;
    public int swarmId, swarmCount, swarmConsumers, beamLength, operatingTime, payloadTicks, heatEnergy;
    public boolean operating, spinningDown, overdrive, receiving, converting;
    public float rotation, lastRotation, speed;
    private int cooldown;
    private Object audio;
    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public int getSlotLimit(int slot) { return slot == 0 ? 4 : 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return kind() == Kind.LAUNCHER && slot == 0 && stack.is(ModItems.SWARM_MEMBER.get()); }
    };
    private LazyOptional<IItemHandler> itemCapability = createItemCapability();

    private LazyOptional<IItemHandler> createItemCapability() {
        return com.hbm.ntm.util.MachineItemCapability.create(() -> new IItemHandler() {
            public int getSlots() { return 1; }
            public ItemStack getStackInSlot(int slot) { return slot == 0 && !isRemoved() ? inventory.getStackInSlot(0) : ItemStack.EMPTY; }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return slot == 0 && !isRemoved() ? inventory.insertItem(0,stack,simulate) : stack; }
            public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot == 0 && !isRemoved() ? inventory.extractItem(0,amount,simulate) : ItemStack.EMPTY; }
            public int getSlotLimit(int slot) { return slot == 0 ? 4 : 0; }
            public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && inventory.isItemValid(0,stack); }
        });
    }

    public DysonMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DYSON_MACHINE.get(), pos, state, storage(((DysonMachineBlock)state.getBlock()).kind));
    }
    private static HbmEnergyStorage storage(Kind kind) {
        if (kind == Kind.HE) return new com.hbm.ntm.energy.HbmGeneratedEnergyStorage();
        return new HbmEnergyStorage(kind == Kind.LAUNCHER ? LAUNCH_POWER : 0,
                kind == Kind.LAUNCHER ? LAUNCH_POWER : 0, kind == Kind.HE ? Long.MAX_VALUE : 0);
    }
    public Kind kind() { return ((DysonMachineBlock)getBlockState().getBlock()).kind; }
    public Direction facing() { return getBlockState().getValue(DysonMachineBlock.FACING); }
    public ItemStackHandler inventory() { return inventory; }
    @Override protected boolean shouldCreateEnergyNode() { return kind() == Kind.LAUNCHER || kind() == Kind.HE; }
    @Override protected boolean shouldUseRemotePortEnergyNode() { return true; }
    @Override protected boolean shouldSubscribeAsReceiver() { return kind() == Kind.LAUNCHER; }
    @Override protected boolean shouldSubscribeAsProvider() { return kind() == Kind.HE; }
    @Override protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return kind() == Kind.LAUNCHER ? HbmEnergySideMode.INPUT : kind() == Kind.HE ? HbmEnergySideMode.OUTPUT : HbmEnergySideMode.NONE;
    }
    @Override protected Iterable<EnergyPort> getEnergyPorts() {
        Direction dir=facing(), rot=dir.getClockWise();
        List<EnergyPort> ports=new ArrayList<>();
        if(kind()==Kind.LAUNCHER) for(int i=0;i<5;i++)
            ports.add(new EnergyPort(BlockPos.ZERO.relative(dir,-i).relative(rot,-3),rot.getOpposite()));
        if(kind()==Kind.HE) ports.add(new EnergyPort(BlockPos.ZERO.relative(dir,-5),dir.getOpposite()));
        return ports;
    }
    public void tick() {
        if(level == null) return;
        if(level.isClientSide) { clientTick(); return; }
        HbmEnergyNetworkBlockEntity.serverTick(level,worldPosition,getBlockState(),this);
        switch(kind()) {
            case LAUNCHER -> launchTick();
            case RECEIVER -> receiveTick();
            case HE -> {
                tryProvideEnergyToPorts();
                converting=getPower()>0;
                if(converting && level.getGameTime()%2==0) {
                    Direction dir=facing().getOpposite(), rot=dir.getClockWise();
                    for(int side:new int[]{-1,1}) for(int distance:new int[]{3,4}) {
                        CompoundTag particle=new CompoundTag();particle.putString("type",level.getGameTime()%10==0?"tau":"hadron");particle.putByte("count",(byte)1);
                        com.hbm.ntm.particle.ParticleUtil.spawnAux(level,worldPosition.getX()+.5+dir.getStepX()*distance+rot.getStepX()*side,
                                worldPosition.getY()+(distance==4?2.25:2.75),worldPosition.getZ()+.5+dir.getStepZ()*distance+rot.getStepZ()*side,particle,25);
                    }
                    if(++cooldown>10) {setPower(0); cooldown=0;}
                }
            }
            case TU -> { }
        }
        setChanged();
        networkPackNT(250);
    }
    private void launchTick() {
        BlockPos input=worldPosition.relative(facing(),-9);
        if(inventory.getStackInSlot(0).getCount()<4 && level.hasChunkAt(input)) {
            BlockEntity source=level.getBlockEntity(input);
            if(source!=null) source.getCapability(ForgeCapabilities.ITEM_HANDLER,facing().getOpposite()).ifPresent(handler -> {
                for(int i=0;i<handler.getSlots();i++) {
                    ItemStack available=handler.extractItem(i,1,true);
                    if(available.is(ModItems.SWARM_MEMBER.get()) && inventory.insertItem(0,available,true).isEmpty()) {
                        inventory.insertItem(0,handler.extractItem(i,1,false),false); break;
                    }
                }
            });
        }
        var data=DysonWorldData.get((ServerLevel)level);
        swarmId=ISatelliteChip.getFreqS(inventory.getStackInSlot(1));
        swarmCount=data.count(swarmId);
        int up=overdrive?38:132, down=overdrive?12:68;
        long cost=LAUNCH_POWER/up;
        operating=!spinningDown && getPower()>=cost && inventory.getStackInSlot(0).is(ModItems.SWARM_MEMBER.get()) && swarmId>0;
        if(spinningDown) { if(++operatingTime>down) {spinningDown=false; operatingTime=0;} }
        else if(operating) {
            if(operatingTime==0) level.playSound(null,worldPosition.above(8),ModSounds.DYSON_SPINCHARGE.get(),SoundSource.BLOCKS,1.5F,overdrive?1F:0.25F);
            operatingTime++; setPower(getPower()-cost);
            if(operatingTime>up) {
                int count=Math.min(4,inventory.getStackInSlot(0).getCount());
                data.launch(swarmId,count); inventory.extractItem(0,count,false);
                BlockPos shot=worldPosition.relative(facing().getClockWise(),6).above(8);
                level.playSound(null,shot,ModSounds.DYSON_SPINSHOT.get(),SoundSource.BLOCKS,4F,.9F+level.random.nextFloat()*.3F);
                level.playSound(null,shot,ModSounds.DYSON_SPINSHOT.get(),SoundSource.BLOCKS,4F,1F+level.random.nextFloat()*.3F);
                CompoundTag particles=new CompoundTag();particles.putString("type","spinlaunch");particles.putInt("count",20);
                particles.putFloat("scale",3);particles.putDouble("moX",facing().getStepX()*10);particles.putDouble("moY",10);particles.putDouble("moZ",facing().getStepZ()*10);
                particles.putInt("maxAge",20+level.random.nextInt(5));
                BlockPos particlePos=worldPosition.relative(facing().getClockWise(),9).above(12);
                com.hbm.ntm.particle.ParticleUtil.spawnAux(level,particlePos.getX(),particlePos.getY(),particlePos.getZ(),particles,150);
                operatingTime=0; spinningDown=true;
            }
        } else operatingTime=0;
    }
    private void receiveTick() {
        var world=(ServerLevel)level;
        var data=DysonWorldData.get(world);
        swarmId=ISatelliteChip.getFreqS(inventory.getStackInSlot(1));
        swarmCount=data.count(swarmId); swarmConsumers=data.consumers(swarmId);
        boolean relay=SatelliteSavedData.get(world).getSatFromFreq(swarmId) instanceof SatelliteDysonRelay;
        int sun=level.getBrightness(LightLayer.SKY,worldPosition)-level.getSkyDarken()-11;
        boolean occluded=false;
        for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) {
            BlockPos column=worldPosition.offset(x,0,z);
            // Legacy getHeightValue is the skylight-opacity heightmap. A modern
            // motion-blocking heightmap would mistake the receiver's own
            // light-transparent dish/dummies for an obstruction.
            if(!level.hasChunkAt(column) || level.getChunkAt(column).getSkyLightSources()
                    .getLowestSourceY(column.getX() & 15,column.getZ() & 15)>worldPosition.getY()+10) occluded=true;
        }
        receiving=(relay||sun>0) && swarmId>0 && !occluded && swarmCount>0 && swarmConsumers>0;
        if(!receiving) return;
        long output=DysonWorldData.energyOutput(swarmCount)/swarmConsumers;
        Direction dir=facing().getOpposite(); beamLength=24;
        for(int i=9;i<24;i++) {
            BlockPos hit=worldPosition.relative(dir,i).above();
            if(!level.hasChunkAt(hit)) {beamLength=i; break;}
            BlockState state=level.getBlockState(hit);
            BlockEntity target=i>10?MultiblockHelper.resolveCoreBlockEntity(level,hit):null;
            boolean accepted=target instanceof com.hbm.ntm.api.tile.DysonConverter converter && converter.provideEnergy(hit,output);
            if(state.isSolidRender(level,hit)||target!=null) {
                if(!accepted) {level.removeBlock(hit,false); detonate(hit.getX(),hit.getY(),hit.getZ(),output,false);}
                beamLength=i; break;
            }
        }
        BlockPos end=worldPosition.relative(dir,beamLength).above();
        AABB beam=new AABB(Math.min(worldPosition.getX(),end.getX())+.2,worldPosition.getY()+.2,Math.min(worldPosition.getZ(),end.getZ())+.2,
                Math.max(worldPosition.getX(),end.getX())+.8,end.getY()+.8,Math.max(worldPosition.getZ(),end.getZ())+.8);
        for(LivingEntity entity:level.getEntitiesOfClass(LivingEntity.class,beam))
            detonate(entity.getX()-dir.getStepX(),entity.getY()+1.5,entity.getZ()-dir.getStepZ(),output,true);
    }
    private void detonate(double x,double y,double z,long output,boolean damage) {
        var entities=new EntityProcessorStandard().allowSelfDamage();
        if(damage) entities.withDamageMod((explosion,entity,distance)->{
            if(entity instanceof LivingEntity) entity.hurt(explosion.damageSource(),(float)output/1000);
        });
        new ExplosionVnt(level,x,y,z,3,null,false,net.minecraft.world.level.Explosion.BlockInteraction.DESTROY)
                .setBlockAllocator(new BlockAllocatorStandard()).setBlockProcessor(new BlockProcessorStandard().withBlockEffect(new BlockMutatorFire()))
                .setEntityProcessor(entities).setPlayerProcessor(new PlayerProcessorStandard()).setSFX(new ExplosionEffectStandard()).explode();
    }
    public boolean provideEnergy(BlockPos hit,long amount) {
        int distance=kind()==Kind.HE?4:kind()==Kind.TU?6:-1;
        if(distance<0||!hit.equals(worldPosition.relative(facing(),distance).above())) return false;
        if(kind()==Kind.HE) {setPower(amount);cooldown=0;}
        else if(amount>Integer.MAX_VALUE) heatEnergy=Integer.MAX_VALUE;
        else heatEnergy=(int)Math.min(Integer.MAX_VALUE,(long)heatEnergy+amount);
        setChanged(); return true;
    }
    @Override public long maximumEnergy() {return kind()==Kind.TU?Integer.MAX_VALUE:Long.MAX_VALUE;}
    @Override public int getHeatStored() {return heatEnergy;}
    @Override public void useUpHeat(int heat) {heatEnergy=Math.max(0,heatEnergy-heat);setChanged();}
    public InteractionResult interact(Player player,InteractionHand hand) {
        if(kind()!=Kind.LAUNCHER && kind()!=Kind.RECEIVER) return InteractionResult.PASS;
        if(level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack held=player.getItemInHand(hand), chip=inventory.getStackInSlot(1);
        if(held.is(ModItems.SAT_CHIP.get()) && chip.isEmpty()) {
            inventory.setStackInSlot(1,held.copy()); player.setItemInHand(hand,ItemStack.EMPTY);
        } else if(held.isEmpty()&&!chip.isEmpty()) {
            if(player.getInventory().add(chip.copy())) inventory.setStackInSlot(1,ItemStack.EMPTY);
        }
        if(kind()==Kind.LAUNCHER && !overdrive && held.getItem() instanceof com.hbm.ntm.item.TrinketBlockItem trinket
                && trinket.kind()==com.hbm.ntm.block.TrinketVariant.Kind.PLUSHIE
                && com.hbm.ntm.block.TrinketVariant.name(trinket.kind(),com.hbm.ntm.item.TrinketBlockItem.getVariant(held)).equals("FATO")) {
            overdrive=true;held.shrink(1);setChanged();
        }
        return InteractionResult.CONSUME;
    }
    public void dropInventory() {
        for(int i=0;i<2;i++) {Block.popResource(level,worldPosition,inventory.getStackInSlot(i));inventory.setStackInSlot(i,ItemStack.EMPTY);}
    }
    public LegacyLookOverlay overlay() {
        List<Component> lines = new ArrayList<>();
        if (kind() == Kind.LAUNCHER || kind() == Kind.RECEIVER) {
            if (swarmId <= 0) {
                lines.add(Component.translatable("display.hbm_ntm_rebirth.dyson.no_chip"));
            } else {
                lines.add(Component.translatable("display.hbm_ntm_rebirth.dyson.id", swarmId));
                lines.add(Component.translatable("display.hbm_ntm_rebirth.dyson.swarm", swarmCount));
            }
            if (kind() == Kind.RECEIVER) {
                lines.add(Component.translatable("display.hbm_ntm_rebirth.dyson.consumers", swarmConsumers));
                lines.add(Component.translatable("display.hbm_ntm_rebirth.dyson.power", HbmTextUtil.formatEnergyPerSecond(
                        receiving && swarmConsumers > 0 ? DysonWorldData.energyOutput(swarmCount) / swarmConsumers : 0)));
            } else {
                lines.add(Component.translatable("display.hbm_ntm_rebirth.dyson.stored", getPower()));
            }
        }
        return LegacyLookOverlay.forBlock(this, lines);
    }
    private void clientTick() {
        if(kind()==Kind.LAUNCHER) {
            float acceleration=overdrive?2.5F:.75F,deceleration=overdrive?15F:3F,reset=overdrive?30F:8F;
            if(operating) speed=Math.min(90,speed+acceleration); else if(speed>.1F) speed=Math.max(reset,speed-deceleration);
            lastRotation=rotation;
            if(!operating&&speed<=reset&&rotation>360-reset*1.5) {lastRotation-=360;rotation=0;speed=0;} else rotation+=speed;
            if(rotation>=360) {rotation-=360;lastRotation-=360;}
            payloadTicks=spinningDown?payloadTicks+1:0;
        }
        // Client-only audio/particles are isolated from dedicated-server class loading.
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.hbm.ntm.dyson.client.DysonClientEffects.tick(this));
    }
    public Object audio() {return audio;}
    public void audio(Object audio) {this.audio=audio;}
    @Override public AABB getRenderBoundingBox() {
        return switch(kind()) {
            case LAUNCHER -> new AABB(worldPosition.getX()-100,worldPosition.getY(),worldPosition.getZ()-100,worldPosition.getX()+100,worldPosition.getY()+100,worldPosition.getZ()+100);
            case RECEIVER -> new AABB(worldPosition.getX()-25,worldPosition.getY(),worldPosition.getZ()-25,worldPosition.getX()+25,worldPosition.getY()+19,worldPosition.getZ()+25);
            default -> new AABB(worldPosition.getX()-6,worldPosition.getY(),worldPosition.getZ()-6,worldPosition.getX()+7,worldPosition.getY()+6,worldPosition.getZ()+7);
        };
    }
    private void writeState(CompoundTag tag) {
        tag.put("Inventory",inventory.serializeNBT());tag.putInt("swarmId",swarmId);tag.putInt("swarmCount",swarmCount);tag.putInt("consumers",swarmConsumers);
        tag.putBoolean("operating",operating);tag.putBoolean("spinDown",spinningDown);tag.putBoolean("overdrive",overdrive);tag.putInt("time",operatingTime);
        tag.putBoolean("receiving",receiving);tag.putBoolean("converting",converting);tag.putInt("beamLength",beamLength);tag.putInt("heatEnergy",heatEnergy);
    }
    private void readState(CompoundTag tag) {
        inventory.deserializeNBT(tag.getCompound("Inventory"));swarmId=tag.getInt("swarmId");swarmCount=tag.getInt("swarmCount");swarmConsumers=tag.getInt("consumers");
        operating=tag.getBoolean("operating");spinningDown=tag.getBoolean("spinDown");overdrive=tag.getBoolean("overdrive");operatingTime=tag.getInt("time");
        receiving=tag.getBoolean("receiving");converting=tag.getBoolean("converting");beamLength=tag.getInt("beamLength");heatEnergy=tag.getInt("heatEnergy");
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);writeState(tag);
        if(kind()==Kind.HE) tag.remove("Energy"); // Source HE is a transient buffer, not a battery.
    }
    @Override public void load(CompoundTag tag) {super.load(tag);readState(tag);}
    @Override public CompoundTag getClientSyncTag() {var tag=super.getClientSyncTag();writeState(tag);return tag;}
    @Override public void handleClientSyncTag(CompoundTag tag) {super.handleClientSyncTag(tag);readState(tag);}
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability,@Nullable Direction side) {
        if(capability==ForgeCapabilities.ITEM_HANDLER && kind()==Kind.LAUNCHER && !isRemoved()) return itemCapability.cast();
        return super.getCapability(capability,side);
    }
    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCapability = createItemCapability();
    }

    @Override public void invalidateCaps() {super.invalidateCaps();itemCapability.invalidate();}
}
