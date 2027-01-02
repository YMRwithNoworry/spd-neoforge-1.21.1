package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.bunker.BunkerControlEntity;
import com.example.spd.bunker.LiftGateMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class LiftGateRenderer implements BlockEntityRenderer<BunkerControlEntity> {
    private record Leaf(int side, ModelResourceLocation edge, ModelResourceLocation inner,
                        ModelResourceLocation middle, ModelResourceLocation outer) {
        Leaf(int side, String name) {
            this(side, model(name), model(name + "_inner"), model(name + "_middle"), model(name + "_outer"));
        }

        private static ModelResourceLocation model(String name) {
            return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                    Spd.MOD_ID, "block/lift_gate/door_" + name));
        }
    }

    private static final Leaf[] LEAVES = {new Leaf(-1, "left"), new Leaf(1, "right")};

    static void registerModels(ModelEvent.RegisterAdditional event) {
        for (var leaf : LEAVES) {
            event.register(leaf.edge);
            event.register(leaf.inner);
            event.register(leaf.middle);
            event.register(leaf.outer);
        }
    }

    @Override
    public AABB getRenderBoundingBox(BunkerControlEntity control) {
        if (control.gateMotion() == null) return new AABB(control.getBlockPos());
        return new AABB(control.getBlockPos().south(4)).inflate(1, 1, 0);
    }

    @Override
    public void render(BunkerControlEntity control, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        var motion = control.gateMotion();
        var world = control.getLevel();
        if (motion == null || world == null) return;
        var center = control.getBlockPos().south(4);
        if (!world.getBlockState(center).is(Spd.LIFT_GATE.get())) return;
        var frame = motion.pose(world.getGameTime(), partialTick);
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        int doorLight = LevelRenderer.getLightColor(world, center);
        for (var leaf : LEAVES) {
            float unit = leaf.side * LiftGateMotion.SCALE;
            poses.pushPose();
            poses.translate(unit * frame.slide(), 0, 4);
            draw(leaf.edge, 0, 0, 1, poses, vertices, doorLight, overlay);
            draw(leaf.inner, unit * 1.34f, 0, frame.innerScale(), poses, vertices, doorLight, overlay);
            draw(leaf.middle, unit * 3.56f, unit * frame.middleOffset(), frame.middleScale(), poses, vertices, doorLight, overlay);
            draw(leaf.outer, unit * 5.78f, unit * frame.outerOffset(), frame.outerScale(), poses, vertices, doorLight, overlay);
            poses.popPose();
        }
    }

    private static void draw(ModelResourceLocation part, float pivot, float offset, float scale,
                             PoseStack poses, VertexConsumer vertices, int light, int overlay) {
        var minecraft = Minecraft.getInstance();
        poses.pushPose();
        poses.translate(offset + (0.5f + pivot) * (1 - scale), 0, 0);
        poses.scale(scale, 1, 1);
        minecraft.getItemRenderer().renderModelLists(minecraft.getModelManager().getModel(part), ItemStack.EMPTY,
                light, overlay, poses, vertices);
        poses.popPose();
    }
}
