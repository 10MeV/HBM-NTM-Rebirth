package com.hbm.ntm.development;

import com.hbm.ntm.HbmNtm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Existing explicit audit harnesses remain available on development classpaths. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HbmDevelopmentClientEvents {
    private HbmDevelopmentClientEvents() { }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        registerAuditHarnesses(event);
    }

    private static void registerAuditHarnesses(FMLClientSetupEvent event) {
        boolean gui = !System.getProperty(
                com.hbm.ntm.client.audit.ClientGuiAuditHarness.MANIFEST_PROPERTY, "").isBlank();
        boolean multiblock = !System.getProperty(
                com.hbm.ntm.client.audit.ClientMultiblockPlacementAuditHarness.MANIFEST_PROPERTY, "").isBlank();
        boolean worldModel = !System.getProperty(
                com.hbm.ntm.client.audit.ClientWorldModelAuditHarness.MANIFEST_PROPERTY, "").isBlank();
        boolean nonBlockGui = !System.getProperty(
                com.hbm.ntm.client.audit.ClientNonBlockGuiAuditHarness.MANIFEST_PROPERTY, "").isBlank();
        boolean fusionItem = com.hbm.ntm.client.audit.ClientFusionItemAuditHarness.enabled();
        boolean fluidTankItem = com.hbm.ntm.client.audit.ClientFluidTankItemAuditHarness.enabled();
        boolean ironFurnaceItem = com.hbm.ntm.client.audit.ClientIronFurnaceItemAuditHarness.enabled();
        if ((gui ? 1 : 0) + (multiblock ? 1 : 0) + (worldModel ? 1 : 0) + (nonBlockGui ? 1 : 0)
                + (fusionItem ? 1 : 0) + (fluidTankItem ? 1 : 0) + (ironFurnaceItem ? 1 : 0) > 1) {
            throw new IllegalStateException("GUI, non-block-GUI, multiblock-placement, world-model, Fusion-item, Fluid-Tank-item and Iron-Furnace-item audit harnesses are mutually exclusive");
        }
        com.hbm.ntm.client.audit.ClientGuiAuditHarness.registerIfEnabled(event);
        com.hbm.ntm.client.audit.ClientMultiblockPlacementAuditHarness.registerIfEnabled(event);
        com.hbm.ntm.client.audit.ClientWorldModelAuditHarness.registerIfEnabled(event);
        com.hbm.ntm.client.audit.ClientNonBlockGuiAuditHarness.registerIfEnabled(event);
        com.hbm.ntm.client.audit.ClientFusionItemAuditHarness.registerIfEnabled(event);
        com.hbm.ntm.client.audit.ClientFluidTankItemAuditHarness.registerIfEnabled(event);
        com.hbm.ntm.client.audit.ClientIronFurnaceItemAuditHarness.registerIfEnabled(event);
    }

}
