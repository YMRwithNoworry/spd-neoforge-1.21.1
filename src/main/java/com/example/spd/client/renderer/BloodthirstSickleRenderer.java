package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.client.BloodthirstSickleFx;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.example.spd.item.BloodthirstSickleItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class BloodthirstSickleRenderer extends EntityRenderer<BloodthirstSickleEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "geo/crimson_crescent_blade.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "textures/item/crimson_crescent_blade.png");
    public static final ResourceLocation ICON_MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "item/bloodthirst_sickle_icon");
    private static GeoItemRenderer<BloodthirstSickleItem> itemRenderer;
    private final Quaternionf flightRotation = new Quaternionf();

    public BloodthirstSickleRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    public static GeoItemRenderer<BloodthirstSickleItem> itemRenderer() {
        if (itemRenderer == null) {
            itemRenderer = new SickleItemRenderer();
        }
        return itemRenderer;
    }

    @Override
    public void render(BloodthirstSickleEntity sickle, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.mulPose(BloodthirstSickleFx.flightPose(sickle, partialTick, flightRotation));
        poses.scale(0.38F, 0.38F, 0.38F);
        poses.translate(-0.5F, -2.0F / 16.0F - 0.5F, -0.5F);
        itemRenderer().renderByItem(sickle.getItem(), ItemDisplayContext.NONE, poses, buffers, light,
                OverlayTexture.NO_OVERLAY);
        poses.popPose();
        super.render(sickle, yaw, partialTick, poses, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BloodthirstSickleEntity sickle) {
        return TEXTURE;
    }

    private static final class SickleItemRenderer extends WeaponItemRenderer<BloodthirstSickleItem> {
        private SickleItemRenderer() {
            super(new GeoModel<>() {
                @Override
                public ResourceLocation getModelResource(BloodthirstSickleItem item) {
                    return MODEL;
                }

                @Override
                public ResourceLocation getTextureResource(BloodthirstSickleItem item) {
                    return TEXTURE;
                }

                @Override
                public ResourceLocation getAnimationResource(BloodthirstSickleItem item) {
                    return null;
                }
            }, ICON_MODEL);
        }
    }
}
