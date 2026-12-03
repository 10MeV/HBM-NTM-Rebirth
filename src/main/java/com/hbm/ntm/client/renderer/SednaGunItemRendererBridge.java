package com.hbm.ntm.client.renderer;

import java.util.function.Consumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class SednaGunItemRendererBridge {
    public static net.minecraft.world.entity.player.Player tooltipPlayer() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }

    public static void accept(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return LegacyItemRendererBridge.withDisplayContext(SednaGunItemRenderer.INSTANCE);
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                    InteractionHand hand, ItemStack stack) {
                // ModEventHandlerRenderer.onRenderHeldGun sets aimedBow for every Sedna gun.
                return HumanoidModel.ArmPose.BOW_AND_ARROW;
            }
        });
    }

    private SednaGunItemRendererBridge() {
    }
}
