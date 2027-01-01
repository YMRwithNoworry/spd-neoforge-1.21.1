package com.example.spd.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

abstract class WeaponItemRenderer<T extends Item & GeoItem> extends GeoItemRenderer<T> {
    private final ResourceLocation icon;

    protected WeaponItemRenderer(GeoModel<T> model, ResourceLocation icon) {
        super(model);
        this.icon = icon;
    }

    @Override
    protected void renderInGui(ItemDisplayContext perspective, PoseStack poses, MultiBufferSource buffers,
                               int packedLight, int packedOverlay, float partialTick) {
        setupLightingForGuiRender();
        var minecraft = Minecraft.getInstance();
        var stack = getCurrentItemStack();
        var bakedIcon = minecraft.getModelManager().getModel(ModelResourceLocation.standalone(icon));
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
