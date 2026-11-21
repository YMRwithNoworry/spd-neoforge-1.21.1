package com.example.spd.client.renderer;

import com.example.spd.entity.GrudgeFlameTornadoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Invisible anchor renderer; Photon2 draws the tornado's fire particles. */
public final class GrudgeFlameTornadoRenderer extends EntityRenderer<GrudgeFlameTornadoEntity> {
    public GrudgeFlameTornadoRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(GrudgeFlameTornadoEntity entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int packedLight) {
        // The visible effect is rendered by the entity-bound Photon2 executor.
    }

    @Override
    public ResourceLocation getTextureLocation(GrudgeFlameTornadoEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
