package com.example.spd.client.renderer;

import com.example.spd.block.LiquidPipeBlock;
import com.example.spd.block.entity.LiquidPipeBlockEntity;
import com.example.spd.client.model.LiquidPipeModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class LiquidPipeRenderer extends GeoBlockRenderer<LiquidPipeBlockEntity> {
    public LiquidPipeRenderer(BlockEntityRendererProvider.Context context) {
        super(new LiquidPipeModel());
    }

    @Override
    public void render(LiquidPipeBlockEntity animatable, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LiquidPipeBlock.Connection connection = animatable.getBlockState().getValue(LiquidPipeBlock.CONNECTIONS);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        if (connection.isElbow()) {
            poseStack.mulPose(rotationFor(connection));
        } else if (connection.first().getAxis().isVertical()) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
        } else if (connection == LiquidPipeBlock.Connection.NORTH_SOUTH) {
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        }
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        try {
            super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            poseStack.popPose();
        }
    }

    @Override
    protected void rotateBlock(Direction direction, PoseStack poseStack) {
        // Connection-based rotation is already applied in render().
    }

    @Override
    public RenderType getRenderType(LiquidPipeBlockEntity animatable, ResourceLocation texture,
            MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    private static Quaternionf rotationFor(LiquidPipeBlock.Connection connection) {
        Direction localX = connection.first();
        Direction localY = connection.second();
        if (localX.getAxis().isVertical()) {
            localX = connection.second();
            localY = connection.first();
        }
        // GeckoLib mirrors Bedrock model X coordinates when baking the geometry.
        Vector3f xAxis = directionVector(localX).negate();
        Vector3f yAxis = directionVector(localY);
        Vector3f zAxis = new Vector3f(xAxis).cross(yAxis);
        Matrix3f rotation = new Matrix3f()
                .setColumn(0, xAxis)
                .setColumn(1, yAxis)
                .setColumn(2, zAxis);
        return new Quaternionf().setFromUnnormalized(rotation);
    }

    private static Vector3f directionVector(Direction direction) {
        return new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }
}
