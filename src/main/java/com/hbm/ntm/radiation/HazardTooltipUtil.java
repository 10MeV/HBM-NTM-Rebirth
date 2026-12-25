package com.hbm.ntm.radiation;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class HazardTooltipUtil {
    public static void addHazardInformation(ItemStack stack, List<Component> tooltip) {
        addHazardInformation(stack, tooltip, null);
    }

    public static void addHazardInformation(ItemStack stack, List<Component> tooltip, LivingEntity holder) {
        if (stack.isEmpty()) {
            return;
        }
        // The RTG radiation modifier lazily initializes pellet depletion. Tooltips may receive
        // vanilla recipe-book templates; preserve real hazard/tick behavior on the original stack.
        if (stack.getItem() instanceof com.hbm.ntm.item.RtgPelletItem) {
            stack = stack.copy();
        }

        for (HazardEntry entry : HazardRegistry.getHazards(stack)) {
            addHazardEntryInformation(stack, tooltip, entry, holder);
        }

        double resistance = (int) (HazmatRegistry.getResistance(stack) * 1000.0D) / 1000.0D;
        if (resistance > 0.0D) {
            tooltip.add(Component.translatable("trait.radResistance", resistance).withStyle(ChatFormatting.YELLOW));
        }
    }

    public static void addHazardTypeInformation(ItemStack stack, List<Component> tooltip,
                                                HazardType type, float level) {
        if (type == HazardType.ANTIMATTER_DROP) {
            tooltip.add(Component.translatable(traitKey(type)).withStyle(ChatFormatting.RED));
            return;
        }
        if (type == HazardType.CLEANROOM_SENSITIVE) {
            tooltip.add(Component.translatable("tooltip.hbm_ntm_rebirth.cleanroom_sensitive.inventory")
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("tooltip.hbm_ntm_rebirth.cleanroom_sensitive.ground")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (type == HazardType.RADIATION) {
            addRadiationInformation(stack, tooltip, level);
            return;
        }
        if (type == HazardType.DIGAMMA) {
            addDigammaInformation(stack, tooltip, level);
            return;
        }
        if (type == HazardType.HOT && level <= 0.0F) {
            return;
        }
        tooltip.add(Component.literal("[")
                .append(Component.translatable(traitKey(type)))
                .append(Component.literal("]"))
                .withStyle(colorForHazard(type)));
    }

    private static void addHazardEntryInformation(ItemStack stack, List<Component> tooltip,
                                                  HazardEntry entry, LivingEntity holder) {
        float displayLevel = switch (entry.type()) {
            case RADIATION, DIGAMMA, HOT -> entry.modifiedLevel(stack, holder);
            default -> entry.level();
        };
        addHazardTypeInformation(stack, tooltip, entry.type(), displayLevel);
    }

    private static void addRadiationInformation(ItemStack stack, List<Component> tooltip, float radiation) {
        if (radiation < 1.0e-5F) {
            return;
        }
        tooltip.add(Component.literal("[")
                .append(Component.translatable("trait.radioactive"))
                .append(Component.literal("]"))
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal(formatLegacyRadiation(radiation) + "RAD/s")
                .withStyle(ChatFormatting.YELLOW));
        if (stack.getCount() > 1) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.0e3569e9997d", formatLegacyRadiation(radiation, stack.getCount()))
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    private static void addDigammaInformation(ItemStack stack, List<Component> tooltip, float digamma) {
        tooltip.add(Component.literal("[")
                .append(Component.translatable("trait.digamma"))
                .append(Component.literal("]"))
                .withStyle(ChatFormatting.RED));
        float single = (float) Math.floor(digamma * 10000F) / 10F;
        tooltip.add(Component.literal(single + "mDRX/s")
                .withStyle(ChatFormatting.DARK_RED));
        if (stack.getCount() > 1) {
            // Match HazardTypeDigamma's multiplication order. 0.01F * 5 * 10000F floors to 499.
            double total = Math.floor(digamma * 10000F * stack.getCount()) / 10D;
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.f6cb1aa36a93", Double.toString(total))
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }

    private static ChatFormatting colorForHazard(HazardType type) {
        return switch (type) {
            case HOT -> ChatFormatting.GOLD;
            case BLINDING -> ChatFormatting.DARK_AQUA;
            case ASBESTOS -> ChatFormatting.WHITE;
            case COAL -> ChatFormatting.DARK_GRAY;
            case HYDROACTIVE, EXPLOSIVE -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
    }

    private static String traitKey(HazardType type) {
        return switch (type) {
            case RADIATION -> "trait.radioactive";
            case DIGAMMA -> "trait.digamma";
            case HOT -> "trait.hot";
            case BLINDING -> "trait.blinding";
            case ASBESTOS -> "trait.asbestos";
            case COAL -> "trait.coal";
            case HYDROACTIVE -> "trait.hydro";
            case EXPLOSIVE -> "trait.explosive";
            case ANTIMATTER_DROP -> "item.hbm_ntm_rebirth.trait.drop";
            case CLEANROOM_SENSITIVE -> "trait.hbm_ntm_rebirth.cleanroom_sensitive";
        };
    }

    private static String formatLegacyRadiation(float value) {
        return formatLegacyRadiation(value, 1);
    }

    private static String formatLegacyRadiation(float value, int count) {
        // HazardTypeRadiation multiplies floats before Math.floor promotes to
        // double. Premature double arithmetic displays yellowcake's 1.05F as 1.049.
        return Double.toString(Math.floor(value * 1000 * count) / 1000.0D);
    }

    private HazardTooltipUtil() {
    }
}
