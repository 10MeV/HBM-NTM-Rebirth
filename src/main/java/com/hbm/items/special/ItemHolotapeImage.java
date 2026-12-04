package com.hbm.items.special;

import com.hbm.ntm.client.HolotapeScreenBridge;
import com.hbm.util.EnumUtil;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/**
 * Legacy 1.7.10 package bridge for the hidden holotape image metadata item.
 *
 * <p>The modern port uses split hidden items for the source-backed holotape
 * image carriers and a client-only text browser for their original GUI contract.
 */
@Deprecated(forRemoval = false)
public class ItemHolotapeImage extends ItemHoloTape {
    private final EnumHoloImage legacyType;

    public ItemHolotapeImage() {
        this(new Item.Properties(), EnumHoloImage.HOLO_DIGAMMA);
    }

    public ItemHolotapeImage(Properties properties, EnumHoloImage legacyType) {
        super(properties);
        this.legacyType = legacyType;
    }

    public EnumHoloImage legacyType() {
        return legacyType;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HolotapeScreenBridge.open(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        EnumHoloImage holo = typeFor(stack);
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.82b857b7c672")
                .append(Component.translatable(holo.colorName).withStyle(holo.colorCode)));
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.7050cc5382f7", holo.name));
    }

    public static EnumHoloImage typeFor(ItemStack stack) {
        if (stack.getItem() instanceof ItemHolotapeImage image) {
            return image.legacyType;
        }
        return EnumUtil.grabEnumSafely(EnumHoloImage.class, stack.getDamageValue());
    }

    public enum EnumHoloImage {
        HOLO_DIGAMMA(ChatFormatting.RED, "text.hbm_ntm_rebirth.133f94844291", "D#",
                "text.hbm_ntm_rebirth.106538f665ef"),
        HOLO_RESTORED(ChatFormatting.RED, "text.hbm_ntm_rebirth.133f94844291", "D0",
                "text.hbm_ntm_rebirth.c49bf4ee3ee4"),
        HOLO_FE_HALL(ChatFormatting.GREEN, "text.hbm_ntm_rebirth.c9665c96a867", "001-HALL",
                "text.hbm_ntm_rebirth.cd5f54678ee8"),
        HOLO_FE_CORRIDOR(ChatFormatting.GREEN, "text.hbm_ntm_rebirth.c9665c96a867", "002-CORRIDOR",
                "text.hbm_ntm_rebirth.89d5f098e5e3"),
        HOLO_FE_SERVER(ChatFormatting.GREEN, "text.hbm_ntm_rebirth.c9665c96a867", "003-SERVER",
                "text.hbm_ntm_rebirth.5273d8682449"),
        HOLO_FEH_DOME(ChatFormatting.RED, "text.hbm_ntm_rebirth.ba19e9c3d5f4", "011-DOME",
                "text.hbm_ntm_rebirth.e34e262abe9f"),
        HOLO_FEH_BOAT(ChatFormatting.RED, "text.hbm_ntm_rebirth.ba19e9c3d5f4", "012-BOAT",
                "text.hbm_ntm_rebirth.fccde5cd95ae"),
        HOLO_FEH_LSC(ChatFormatting.RED, "text.hbm_ntm_rebirth.ba19e9c3d5f4", "013-LAUNCH",
                "text.hbm_ntm_rebirth.f7c5f2d016a4"),
        HOLO_F3_RC(ChatFormatting.DARK_GREEN, "text.hbm_ntm_rebirth.d486dfbd5fb5", "021-RIVET",
                "text.hbm_ntm_rebirth.8ce964b7ea6a"),
        HOLO_F3_IV(ChatFormatting.DARK_GREEN, "text.hbm_ntm_rebirth.d486dfbd5fb5", "022-V87",
                "text.hbm_ntm_rebirth.297f8e065433"),
        HOLO_F3_WM(ChatFormatting.DARK_GREEN, "text.hbm_ntm_rebirth.d486dfbd5fb5", "023-MONUMENT",
                "text.hbm_ntm_rebirth.4fbf5e7844b7"),
        HOLO_NV_CRATER(ChatFormatting.GOLD, "container.hbm_ntm_rebirth.turret_sentry", "031-MOUNTAIN",
                "text.hbm_ntm_rebirth.777adbda716b"),
        HOLO_NV_DIVIDE(ChatFormatting.GOLD, "container.hbm_ntm_rebirth.turret_sentry", "032-ROAD",
                "text.hbm_ntm_rebirth.5d99b7a957ba"),
        HOLO_NV_BM(ChatFormatting.GOLD, "container.hbm_ntm_rebirth.turret_sentry", "033-BROADCAST",
                "text.hbm_ntm_rebirth.0e7120510b49"),
        HOLO_O_1(ChatFormatting.WHITE, "text.hbm_ntm_rebirth.e83fa5da7e2e", "X00-TRANSCRIPT", "text.hbm_ntm_rebirth.7744044abebd"),
        HOLO_O_2(ChatFormatting.WHITE, "text.hbm_ntm_rebirth.e83fa5da7e2e", "X01-NEWS",
                "text.hbm_ntm_rebirth.cb7d4c50f48e"),
        HOLO_O_3(ChatFormatting.WHITE, "text.hbm_ntm_rebirth.e83fa5da7e2e", "X02-FICTION",
                "text.hbm_ntm_rebirth.d24deb97f2db"),
        HOLO_CHALLENGE(ChatFormatting.GRAY, "item.missile.part.size.none", "-",
                "text.hbm_ntm_rebirth.4d70fc896739");

        public final String name;
        public final String text;
        public final String colorName;
        public final ChatFormatting colorCode;

        EnumHoloImage(ChatFormatting colorCode, String colorName, String name, String text) {
            this.name = name;
            this.text = text;
            this.colorName = colorName;
            this.colorCode = colorCode;
        }

        public String getText() {
            return Component.translatable(text).getString();
        }
    }
}
