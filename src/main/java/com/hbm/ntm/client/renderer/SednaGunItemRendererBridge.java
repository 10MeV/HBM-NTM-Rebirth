package com.hbm.ntm.client.renderer;

import java.util.function.Consumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import com.hbm.ntm.client.LegacyEquippedItemState;
import com.hbm.ntm.item.SednaGunItem;
import com.mojang.blaze3d.vertex.PoseStack;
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
            public boolean applyForgeHandTransform(PoseStack poses, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partialTick, float equipProgress, float swingProgress) {
                if (!(stack.getItem() instanceof SednaGunItem gun)
                        || !"gun_fireext".equals(gun.gunConfig().legacyName())) return false;
                LegacyWeaponItemTransforms.applyFirstPerson(poses, arm,
                        LegacyEquippedItemState.lowering(player, arm, partialTick, equipProgress), swingProgress, false);
                return true;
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
