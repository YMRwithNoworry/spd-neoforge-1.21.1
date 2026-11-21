package com.example.spd.client.renderer;

import com.example.spd.entity.GrudgeFlameTornadoEntity;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** 实体只负责服务端判定；龙卷风的可见外观完全交由 Photon2。 */
public final class GrudgeFlameTornadoRenderer extends EntityRenderer<GrudgeFlameTornadoEntity> {
    public GrudgeFlameTornadoRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(GrudgeFlameTornadoEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return frustum.isVisible(entity.getBoundingBox().inflate(2.8D, 3.4D, 2.8D));
    }

    @Override
    public ResourceLocation getTextureLocation(GrudgeFlameTornadoEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
