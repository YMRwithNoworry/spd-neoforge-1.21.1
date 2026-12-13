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
        if (!connection.isElbow() && connection.first().getAxis().isVertical()) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(yawFor(connection)));
            poseStack.mulPose(Axis.XP.rotationDegrees(rollFor(connection)));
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

    private static float yawFor(LiquidPipeBlock.Connection connection) {
        Direction horizontal = connection.first().getAxis().isHorizontal()
                ? connection.first()
                : connection.second().getAxis().isHorizontal() ? connection.second() : null;
        if (horizontal == null) {
            return connection == LiquidPipeBlock.Connection.NORTH_SOUTH ? 90.0F : 0.0F;
        }
        return switch (horizontal) {
            case EAST -> 0.0F;
            case SOUTH -> -90.0F;
            case WEST -> 180.0F;
            case NORTH -> 90.0F;
            case UP, DOWN -> 0.0F;
        };
    }

    private static float rollFor(LiquidPipeBlock.Connection connection) {
        if (!connection.isElbow()) {
            return connection == LiquidPipeBlock.Connection.DOWN_UP ? -90.0F : 0.0F;
        }
        Direction vertical = connection.first().getAxis().isVertical()
                ? connection.first()
                : connection.second().getAxis().isVertical() ? connection.second() : null;
        if (vertical != null) {
            return vertical == Direction.DOWN ? 180.0F : 0.0F;
        }

        Direction horizontal = connection.first();
        Direction other = connection.second();
        boolean positiveLocalZ = switch (horizontal) {
            case EAST -> other == Direction.SOUTH;
            case SOUTH -> other == Direction.WEST;
            case WEST -> other == Direction.NORTH;
            case NORTH -> other == Direction.EAST;
            case UP, DOWN -> false;
        };
        return positiveLocalZ ? 90.0F : -90.0F;
    }
}
