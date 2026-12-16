package com.hbm.ntm.client;

import com.hbm.ntm.HbmNtm;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Random;

/** Client-only cosmetic state; no inventory ticks, stack writes or world RNG consumption. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT)
public final class UndefinedMatterClient {
    private static final Component UNDEFINED = Component.translatable("tooltip.hbm_ntm_rebirth.undefined")
            .withStyle(ChatFormatting.DARK_RED);
    private static final Random FLICKER_RANDOM = new Random();
    private static final Random CANDIDATE_RANDOM = new Random();
    private static final LegacyScramblingName NAME = new LegacyScramblingName();
    private static String lastName;
    private static Component name;
    private static long candidateInterval = Long.MIN_VALUE;
    private static int registrySize;
    private static Component candidate;
    private static boolean resolvingCandidate;

    private UndefinedMatterClient() {
    }

    public static void appendTooltip(List<Component> tooltip) {
        if (Minecraft.getInstance().player == null || FLICKER_RANDOM.nextInt(10) == 0 || resolvingCandidate) {
            tooltip.add(UNDEFINED);
            return;
        }
        long interval = System.currentTimeMillis() / 500;
        if (candidateInterval != interval || candidate == null) {
            candidateInterval = interval;
            if (registrySize == 0) {
                registrySize = BuiltInRegistries.ITEM.size();
            }
            CANDIDATE_RANDOM.setSeed(interval);
            resolvingCandidate = true;
            try {
                int id = CANDIDATE_RANDOM.nextInt(registrySize);
                Item item = BuiltInRegistries.ITEM.byId(id);
                // A defaulted modern registry returns AIR for an absent numeric ID.
                candidate = item == null || BuiltInRegistries.ITEM.getId(item) != id
                        ? Component.translatable("tooltip.hbm_ntm_rebirth.undefined.error", id).withStyle(ChatFormatting.RED)
                        : new ItemStack(item).getHoverName();
            } catch (RuntimeException exception) {
                // Third-party item names must not break the entire tooltip.
                candidate = UNDEFINED;
            } finally {
                resolvingCandidate = false;
            }
        }
        tooltip.add(candidate);
    }

    public static Component scrambledName() {
        String current = NAME.result();
        if (!current.equals(lastName)) {
            lastName = current;
            name = Component.literal(current);
        }
        return name;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && minecraft.level != null && !minecraft.isPaused()) {
            NAME.tick();
        }
    }

    @Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void reloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> {
                candidate = null;
                candidateInterval = Long.MIN_VALUE;
                registrySize = 0;
            });
        }
    }
}
