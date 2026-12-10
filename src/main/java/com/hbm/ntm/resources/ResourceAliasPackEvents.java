package com.hbm.ntm.resources;

import com.hbm.ntm.HbmNtm;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.NavigableMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Uses the standard low-priority built-in pack path; user packs keep priority over each alias. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ResourceAliasPackEvents {
    private static Map<String, NavigableMap<String, Path>> index;
    private static ObjModelViews modelViews;

    private ResourceAliasPackEvents() { }

    @SubscribeEvent
    public static void addPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        var modFile = ModList.get().getModFileById(HbmNtm.MOD_ID).getFile();
        Path manifest = modFile.findResource(ResourceAliasPack.MANIFEST);
        // Development/resource generation retains the physical aliases and has no runtime manifest.
        if (!Files.isRegularFile(manifest)) {
            return;
        }
        if (index == null) {
            try {
                index = ResourceAliasPack.readIndex(manifest, name -> modFile.findResource(name));
                Path models = modFile.findResource(ObjModelViews.MANIFEST);
                modelViews = Files.isRegularFile(models)
                        ? ObjModelViews.read(models, name -> modFile.findResource(name)) : ObjModelViews.empty();
            } catch (IOException | RuntimeException exception) {
                throw new IllegalStateException("Cannot load HBM resource aliases", exception);
            }
        }
        event.addRepositorySource(consumer -> consumer.accept(Pack.create(
                HbmNtm.MOD_ID + ":resource_aliases", Component.translatable("pack.hbm_ntm_rebirth.resource_aliases"), true,
                id -> new ResourceAliasPack(id, index, modelViews),
                new Pack.Info(Component.translatable("pack.hbm_ntm_rebirth.resource_aliases"), 15, 15, FeatureFlagSet.of(), true),
                PackType.CLIENT_RESOURCES, Pack.Position.BOTTOM, true, PackSource.BUILT_IN)));
    }
}
