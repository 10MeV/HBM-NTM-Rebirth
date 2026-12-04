package com.hbm.ntm.client.obj;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyMachineDefinition;
import com.hbm.ntm.block.LegacyVisibleMachineBlock;
import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import com.hbm.ntm.block.StaticLegacyMultiblockMachineBlock;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/** Resource declarations only: no world access, model loading or GL work. */
final class LegacyModelResources {
    private LegacyModelResources() { }

    static Snapshot collect() {
        Set<ResourceLocation> models = new LinkedHashSet<>();
        Set<ResourceLocation> textures = new LinkedHashSet<>(LegacyWavefrontModel.registeredTextures());
        for (var block : ForgeRegistries.BLOCKS.getValues()) {
            LegacyMachineDefinition definition;
            if (block instanceof LegacyVisibleMultiblockMachineBlock machine) {
                definition = machine.definition();
            } else if (block instanceof LegacyVisibleMachineBlock machine) {
                definition = machine.definition();
            } else if (block instanceof StaticLegacyMultiblockMachineBlock machine) {
                definition = machine.definition();
            } else {
                continue;
            }
            models.add(definition.modelLocation());
            textures.add(definition.textureLocation());
            textures.addAll(definition.partTextures().values());
            textures.addAll(definition.itemPartTextures().values());
        }
        // Atlas identifiers and textures managed by other mods must retain their existing ownership.
        textures.removeIf(location -> !HbmNtm.MOD_ID.equals(location.getNamespace())
                || !location.getPath().startsWith("textures/") || !location.getPath().endsWith(".png"));
        return new Snapshot(Set.copyOf(models), Set.copyOf(textures));
    }

    record Snapshot(Set<ResourceLocation> models, Set<ResourceLocation> textures) { }
}
