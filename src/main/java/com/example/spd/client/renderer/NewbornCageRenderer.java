package com.example.spd.client.renderer;

import com.example.spd.entity.NewbornCageEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** The stationary spell entity is an anchor for the Photon2 effect. */
public final class NewbornCageRenderer extends EntityRenderer<NewbornCageEntity> {
    public NewbornCageRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(NewbornCageEntity cage) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
