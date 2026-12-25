package com.hbm.ntm.client.renderer;

import java.util.function.Consumer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class ClientItemRendererBridges {
    private ClientItemRendererBridges() {
    }

    public static void acceptBlackHoleCompressor(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> BlackHoleCompressorItemRenderer.INSTANCE);
    }

    public static void acceptEuvLithography(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> EuvLithographyItemRenderer.INSTANCE);
    }

    public static void acceptSemiconductorMachine(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> SemiconductorMachineItemRenderer.INSTANCE);
    }

    public static void acceptBalefireBomb(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> BalefireBombItemRenderer.INSTANCE);
    }

    public static void acceptAnvil(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> NTMAnvilItemRenderer.INSTANCE);
    }

    public static void acceptBigSword(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyBigSwordItemRenderer.INSTANCE);
    }

    public static void acceptBombMulti(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> BombMultiItemRenderer.INSTANCE);
    }

    public static void acceptBoxcar(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> BoxcarItemRenderer.INSTANCE);
    }

    public static void acceptCrashedBomb(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> CrashedBombItemRenderer.INSTANCE);
    }

    public static void acceptDecoCrt(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> DecoCrtItemRenderer.INSTANCE);
    }

    public static void acceptDecoComputer(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> DecoComputerItemRenderer.INSTANCE);
    }

    public static void acceptPoleSatelliteReceiver(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> PoleSatelliteReceiverItemRenderer.INSTANCE);
    }

    public static void acceptCranePartitioner(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> CranePartitionerItemRenderer.INSTANCE);
    }

    public static void acceptCableDiode(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> CableDiodeItemRenderer.INSTANCE);
    }

    public static void acceptFluidDuct(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> FluidDuctItemRenderer.INSTANCE);
    }

    public static void acceptGeiger(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> GeigerItemRenderer.INSTANCE);
    }

    public static void acceptHexafluorideTank(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> HexafluorideTankItemRenderer.INSTANCE);
    }

    public static void acceptLegacyDemonLamp(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyDemonLampItemRenderer.INSTANCE);
    }

    public static void acceptLegacyFileCabinet(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyFileCabinetItemRenderer.INSTANCE);
    }

    public static void acceptLegacyFloodlight(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyFloodlightItemRenderer.INSTANCE);
    }

    public static void acceptLegacyLantern(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyLanternItemRenderer.INSTANCE);
    }

    public static void acceptLandmine(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LandmineItemRenderer.INSTANCE);
    }

    public static void acceptLegacyDetCord(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyDetCordItemRenderer.INSTANCE);
    }

    public static void acceptRbmkPanel(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> RBMKPanelItemRenderer.INSTANCE);
    }

    public static void acceptShimmerWeapon(Consumer<IClientItemExtensions> consumer) {
        LegacyWeaponItemTransforms.accept(consumer, () -> LegacyShimmerWeaponItemRenderer.INSTANCE);
    }

    public static void acceptDiamondGavel(Consumer<IClientItemExtensions> consumer) {
        LegacyWeaponItemTransforms.accept(consumer, () -> DiamondGavelItemRenderer.INSTANCE);
    }

    public static void acceptSignWeapon(Consumer<IClientItemExtensions> consumer) {
        LegacyWeaponItemTransforms.accept(consumer, () -> LegacySignWeaponItemRenderer.INSTANCE);
    }

    public static void acceptNuclearDevice(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> NuclearDeviceItemRenderer.INSTANCE);
    }

    public static void acceptRedCable(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> RedCableItemRenderer.INSTANCE);
    }

    public static void acceptRedCableBox(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> RedCableBoxItemRenderer.INSTANCE);
    }

    public static void acceptRebar(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> RebarItemRenderer.INSTANCE);
    }

    public static void acceptRedstoneSword(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyRedstoneSwordItemRenderer.INSTANCE);
    }

    public static void acceptTrinket(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> TrinketItemRenderer.INSTANCE);
    }

    public static void acceptTurret(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> TurretItemRenderer.INSTANCE);
    }

    public static void acceptHimarsAmmo(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> HimarsAmmoItemRenderer.INSTANCE);
    }

    public static void acceptVisibleMachine(Consumer<IClientItemExtensions> consumer) {
        LegacyItemRendererBridge.accept(consumer, () -> LegacyVisibleMachineItemRenderer.INSTANCE);
    }

    public static void acceptFan(Consumer<IClientItemExtensions> consumer) {
    }
}
