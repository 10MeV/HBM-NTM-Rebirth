package com.hbm.ntm.client.model;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.BrokenItem;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.geometry.UnbakedGeometryHelper;
import org.jetbrains.annotations.Nullable;

/** BrokenItem#getIcon: the original product sprite followed by the broken overlay. */
public final class BrokenItemBakedModel extends BakedModelWrapper<BakedModel> {
    private static final ResourceLocation LOCATION = new ResourceLocation(HbmNtm.MOD_ID, "item/broken_item");
    private static final int MAX_CACHED_SPRITES = 256;
    private final Map<TextureAtlasSprite, BakedModel> variants = new IdentityHashMap<>();
    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                @Nullable LivingEntity entity, int seed) {
            BakedModel overridden = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
            if (overridden != null && overridden != originalModel) {
                return overridden;
            }
            ItemStack source = BrokenItem.sourceStack(stack);
            if (source.isEmpty()) {
                return originalModel;
            }
            BakedModel sourceModel = Minecraft.getInstance().getItemRenderer().getModel(source, level, entity, seed);
            TextureAtlasSprite sprite = sourceModel.getParticleIcon();
            BakedModel variant = variants.get(sprite);
            if (variant == null) {
                variant = withSourceSprite(sprite);
                if (variants.size() < MAX_CACHED_SPRITES) {
                    variants.put(sprite, variant);
                }
            }
            return variant;
        }
    };

    public BrokenItemBakedModel(BakedModel original) {
        super(original);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    private BakedModel withSourceSprite(TextureAtlasSprite sprite) {
        var builder = new SimpleBakedModel.Builder(false, false, false, originalModel.getTransforms(), ItemOverrides.EMPTY)
                .particle(originalModel.getParticleIcon());
        var elements = UnbakedGeometryHelper.createUnbakedItemElements(0, sprite.contents());
        // The old item does not inherit the product's tint; both passes use the broken item's white tint.
        for (var quad : UnbakedGeometryHelper.bakeElements(elements, material -> sprite,
                BlockModelRotation.X0_Y0, LOCATION)) {
            builder.addUnculledFace(quad);
        }
        RandomSource random = RandomSource.create(0L);
        for (var quad : originalModel.getQuads(null, null, random)) {
            builder.addUnculledFace(quad);
        }
        return builder.build();
    }
}
