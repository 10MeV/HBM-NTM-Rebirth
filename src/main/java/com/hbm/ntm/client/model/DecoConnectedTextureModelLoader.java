package com.hbm.ntm.client.model;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;

public final class DecoConnectedTextureModelLoader implements IGeometryLoader<DecoConnectedTextureModelLoader.Geometry> {
    @Override
    public Geometry read(JsonObject json, JsonDeserializationContext context) {
        return new Geometry(new ResourceLocation(GsonHelper.getAsString(json, "base")),
                new ResourceLocation(GsonHelper.getAsString(json, "ct")),
                GsonHelper.getAsString(json, "render_type", "minecraft:solid"));
    }

    public record Geometry(ResourceLocation base, ResourceLocation ct, String renderType) implements IUnbakedGeometry<Geometry> {
        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> getter, IGeometryBakingContext context) { }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides,
                ResourceLocation id) {
            TextureAtlasSprite baseSprite = sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, base));
            RenderType layer = switch (renderType) {
                case "minecraft:solid" -> RenderType.solid();
                case "minecraft:cutout" -> RenderType.cutout();
                case "minecraft:translucent" -> RenderType.translucent();
                default -> throw new JsonParseException("Unsupported decoration CT render_type: " + renderType);
            };
            return new DecoConnectedTextureBakedModel(baseSprite,
                    sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, ct)), baseSprite,
                    context.getTransforms(), id, layer);
        }
    }
}
