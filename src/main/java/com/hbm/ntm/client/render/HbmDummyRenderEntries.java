package com.hbm.ntm.client.render;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyMachineRenderShapes;
import com.hbm.ntm.client.renderer.MultiblockDummyRenderer;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** Keep empty dummy BER entries out of section lists; their baked geometry is unchanged. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT)
public final class HbmDummyRenderEntries {
    private static Field rendererMapField;
    private static boolean accessFailed;
    private static BlockEntityRenderDispatcher owner;
    private static Map<BlockEntityType<?>, BlockEntityRenderer<?>> original;
    private static Map<BlockEntityType<?>, BlockEntityRenderer<?>> filtered;

    private HbmDummyRenderEntries() {
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || accessFailed) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        try {
            if (rendererMapField == null) {
                rendererMapField = ObfuscationReflectionHelper.findField(
                        BlockEntityRenderDispatcher.class, "f_112251_");
            }
            BlockEntityRenderDispatcher dispatcher = minecraft.getBlockEntityRenderDispatcher();
            @SuppressWarnings("unchecked")
            Map<BlockEntityType<?>, BlockEntityRenderer<?>> current =
                    (Map<BlockEntityType<?>, BlockEntityRenderer<?>>) rendererMapField.get(dispatcher);
            Map<BlockEntityType<?>, BlockEntityRenderer<?>> next = reconcile(dispatcher, current,
                    !LegacyMachineRenderShapes.renderChunkBakedStaticsInBer());
            if (next != current) {
                rendererMapField.set(dispatcher, next);
                // Section builders cache the list of BEs with registered renderers.
                // Rebuild on transitions, including reload and the diagnostic BER mode.
                if (minecraft.level != null) {
                    minecraft.levelRenderer.allChanged();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // A different dispatcher layout must retain the normal renderer path.
            try {
                if (rendererMapField != null && owner != null && filtered != null
                        && rendererMapField.get(owner) == filtered) {
                    rendererMapField.set(owner, original);
                    if (minecraft.level != null) {
                        minecraft.levelRenderer.allChanged();
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException restoreException) {
                exception.addSuppressed(restoreException);
            }
            accessFailed = true;
            owner = null;
            original = null;
            filtered = null;
            HbmNtm.LOGGER.warn("Could not update empty dummy render entries", exception);
        }
    }

    private static Map<BlockEntityType<?>, BlockEntityRenderer<?>> reconcile(
            BlockEntityRenderDispatcher dispatcher,
            Map<BlockEntityType<?>, BlockEntityRenderer<?>> current, boolean bakedStatics) {
        if (owner == dispatcher && filtered != null && current == filtered) {
            if (bakedStatics) {
                return current;
            }
            Map<BlockEntityType<?>, BlockEntityRenderer<?>> restored = original;
            original = null;
            filtered = null;
            return restored;
        }

        // Reloads and other mods may replace the map. Never reinstall an older map.
        owner = dispatcher;
        original = null;
        filtered = null;
        if (!bakedStatics || current == null) {
            return current;
        }
        Map<BlockEntityType<?>, BlockEntityRenderer<?>> replacement = null;
        for (var entry : current.entrySet()) {
            BlockEntityRenderer<?> renderer = entry.getValue();
            if (renderer != null && renderer.getClass() == MultiblockDummyRenderer.class) {
                if (replacement == null) {
                    replacement = new HashMap<>(current);
                }
                replacement.remove(entry.getKey());
            }
        }
        if (replacement == null) {
            return current;
        }
        original = current;
        filtered = Collections.unmodifiableMap(replacement);
        return filtered;
    }
}
