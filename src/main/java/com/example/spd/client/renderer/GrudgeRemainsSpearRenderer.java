package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeRemainsSpearEntity;
import com.example.spd.item.GrudgeRemainsSpearItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class GrudgeRemainsSpearRenderer extends EntityRenderer<GrudgeRemainsSpearEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID,
            "geo/grudge_remains_spear.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID,
            "textures/item/blazing_vein_piercing_spear.png");
    private static GeoItemRenderer<GrudgeRemainsSpearItem> itemRenderer;

    public GrudgeRemainsSpearRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public static GeoItemRenderer<GrudgeRemainsSpearItem> itemRenderer() {
        if (itemRenderer == null) {
            itemRenderer = new GeoItemRenderer<>(new GeoModel<GrudgeRemainsSpearItem>() {
                @Override
                public ResourceLocation getModelResource(GrudgeRemainsSpearItem spear) {
                    return MODEL;
                }

                @Override
                public ResourceLocation getTextureResource(GrudgeRemainsSpearItem spear) {
                    return TEXTURE;
                }

                @Override
                public ResourceLocation getAnimationResource(GrudgeRemainsSpearItem spear) {
                    return null;
                }
            });
        }
        return itemRenderer;
    }

    @Override
    public void render(GrudgeRemainsSpearEntity spear, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        var velocity = spear.getDeltaMovement();
        poses.pushPose();
        poses.mulPose(Axis.YP.rotation((float) Math.atan2(velocity.x, velocity.z)));
        poses.mulPose(Axis.XP.rotation((float) Math.atan2(-velocity.y, velocity.horizontalDistance())));
        poses.mulPose(Axis.XP.rotationDegrees(90));
        poses.scale(0.4F, 0.4F, 0.4F);
        // Remove the authored grip rotation about its pivot so the tip follows the flight direction.
        poses.mulPose(Axis.XP.rotationDegrees(90));
        poses.mulPose(Axis.YP.rotationDegrees(-27.5F));
        poses.mulPose(Axis.ZP.rotationDegrees(-47.5F));
        poses.translate(-0.5F, -50.0F / 16.0F - 0.51F, -0.5F);
        itemRenderer().renderByItem(spear.getItem(), ItemDisplayContext.NONE, poses, buffers, light, OverlayTexture.NO_OVERLAY);
        poses.popPose();
        super.render(spear, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(GrudgeRemainsSpearEntity spear) {
        return TEXTURE;
    }
}
