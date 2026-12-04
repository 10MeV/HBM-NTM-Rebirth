package com.hbm.ntm.network;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.MissileAssemblyBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MissileMultipartSyncEvents {
    private MissileMultipartSyncEvents() {
    }

    @SubscribeEvent
    public static void onChunkWatch(ChunkWatchEvent.Watch event) {
        // Watch fires after the chunk packet is sent. Its full initial tag also
        // initializes the preview; forget any sends made before that receiver existed.
        for (BlockEntity blockEntity : event.getChunk().getBlockEntities().values()) {
            if (blockEntity instanceof MissileAssemblyBlockEntity assembly) {
                assembly.forgetMultipartRecipient(event.getPlayer());
            }
        }
    }
}
