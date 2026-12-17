package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.example.spd.item.BloodthirstSickleItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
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
        BloodthirstSickleTrailRenderer.render(sickle, poses, buffers, partialTick);
        var velocity = sickle.getDeltaMovement();
        float travelYaw = (float) Math.atan2(velocity.x, velocity.z);
        float travelPitch = (float) Math.atan2(-velocity.y, velocity.horizontalDistance());
        float spin = (sickle.tickCount + partialTick) * 0.82F;

        poses.pushPose();
        poses.mulPose(Axis.YP.rotation(travelYaw));
        poses.mulPose(Axis.XP.rotation(travelPitch));
        // Keep the broad model face visible and spin it around the flight direction like a boomerang.
        poses.mulPose(Axis.ZP.rotation(spin));
        poses.scale(0.32F, 0.32F, 0.32F);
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

    private static final class SickleItemRenderer extends GeoItemRenderer<BloodthirstSickleItem> {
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
            });
        }

        @Override
        protected void renderInGui(ItemDisplayContext perspective, PoseStack poses, MultiBufferSource buffers,
                                   int packedLight, int packedOverlay, float partialTick) {
            setupLightingForGuiRender();
            var minecraft = Minecraft.getInstance();
            var stack = getCurrentItemStack();
            var bakedIcon = minecraft.getModelManager().getModel(ModelResourceLocation.standalone(ICON_MODEL));
            RenderType renderType = RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
            MultiBufferSource.BufferSource renderBuffers = buffers instanceof MultiBufferSource.BufferSource source
                    ? source
                    : minecraft.renderBuffers().bufferSource();
            VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                    renderBuffers, renderType, true, stack.hasFoil());
            poses.pushPose();
            minecraft.getItemRenderer().renderModelLists(
                    bakedIcon, stack, packedLight, packedOverlay, poses, consumer);
            renderBuffers.endBatch();
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
            poses.popPose();
        }
    }
}
