package com.hbm.ntm.client.model;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;

public final class CoriumFiniteModelLoader implements IGeometryLoader<CoriumFiniteModelLoader.Geometry> {
    @Override public Geometry read(JsonObject json, JsonDeserializationContext context) { return new Geometry(); }

    public record Geometry() implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides,
                ResourceLocation modelLocation) {
            return new CoriumFiniteBakedModel(sprite(sprites, "corium_still"), sprite(sprites, "corium_flowing"),
                    context.getTransforms());
        }

        private static TextureAtlasSprite sprite(Function<Material, TextureAtlasSprite> sprites, String name) {
            return sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, new ResourceLocation(HbmNtm.MOD_ID, "block/" + name)));
        }
    }
}
