package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeFleshChunkEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/**
 * 血肉碎块渲染器：直接以平躺的“怨渍块”方块模型绘制，而不是公告板贴图。
 *
 * <p>沿用原版 {@code FallingBlockRenderer} 的做法：在实体原点处向左下半格偏移，把方块的
 * 角点坐标换算成实体中心。</p>
 */
public final class GrudgeFleshChunkRenderer extends EntityRenderer<GrudgeFleshChunkEntity> {
    /** 方块渲染调度器，构造时从渲染上下文取一次后缓存复用。 */
    private final BlockRenderDispatcher blockRenderer;

    public GrudgeFleshChunkRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.2F;
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public ResourceLocation getTextureLocation(GrudgeFleshChunkEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(
            GrudgeFleshChunkEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        poseStack.pushPose();
        // 方块模型以自身角点为原点，而实体原点位于方块中心，故偏移半格使其贴地并居中。
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        this.blockRenderer.renderSingleBlock(
                Spd.GRUDGE_STIGMA.get().defaultBlockState(),
                poseStack,
                bufferSource,
                packedLight,
                OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }
}
