package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.BranchEntity;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BranchClient {
    private BranchClient() {}

    @SubscribeEvent
    public static void scramble(MovementInputUpdateEvent event) {
        var player = event.getEntity();
        var effect = player.getEffect(Spd.PARALYSIS);
        if (effect == null) return;
        var input = event.getInput();
        // Change the mapping once per second, retaining diagonal motion and sneak speed.
        int turns = 1 + Math.floorMod(player.getId() + (effect.getDuration() - 1) / 20, 3);
        for (int i = 0; i < turns; i++) {
            float forward = input.forwardImpulse;
            input.forwardImpulse = -input.leftImpulse;
            input.leftImpulse = forward;
            boolean up = input.up;
            input.up = input.right;
            input.right = input.down;
            input.down = input.left;
            input.left = up;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean drew = false;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof BranchEntity branch) || branch.countdown() <= 0 || !branch.isAlive()) continue;
            drew = true;
            VertexConsumer out = buffers.getBuffer(RenderType.lightning());
            Vec3 center = branch.mark().subtract(camera);
            pose.pushPose();
            pose.translate(center.x, center.y + 0.045, center.z);
            Matrix4f matrix = pose.last().pose();
            float left = Math.max(0, branch.countdown() - partial);
            float radius = 0.18F + 2.32F * left / 60;
            int color = left > 20 ? 0xDF64CEFF : 0xFFFF415A;
            ring(out, matrix, radius, 0.055F, color);
            ring(out, matrix, radius * 0.72F, 0.023F, color);
            ring(out, matrix, 0.095F, 0.055F, 0xFFFFFFFF);
            float arm = radius + 0.23F;
            strip(out, matrix, -arm, 0, arm, 0, 0, 0.032F, color);
            strip(out, matrix, 0, -arm, 0, arm, -0.032F, 0, color);
            pose.popPose();
            if (left > 44) {
                Vec3 start = branch.getPosition(partial).add(0, 2.4, 0).subtract(camera);
                pose.pushPose();
                pose.translate(start.x, start.y, start.z);
                upwardBolt(out, pose.last().pose(), branch, left);
                pose.popPose();
            }
        }
        if (drew) buffers.endBatch(RenderType.lightning());
    }

    private static void ring(VertexConsumer out, Matrix4f matrix, float radius, float width, int color) {
        for (int i = 0; i < 64; i++) {
            float a = i * Mth.TWO_PI / 64;
            float b = (i + 1) * Mth.TWO_PI / 64;
            float inner = radius - width, outer = radius + width;
            out.addVertex(matrix, inner * Mth.cos(a), 0, inner * Mth.sin(a)).setColor(color);
            out.addVertex(matrix, inner * Mth.cos(b), 0, inner * Mth.sin(b)).setColor(color);
            out.addVertex(matrix, outer * Mth.cos(b), 0, outer * Mth.sin(b)).setColor(color);
            out.addVertex(matrix, outer * Mth.cos(a), 0, outer * Mth.sin(a)).setColor(color);
        }
    }

    private static void strip(VertexConsumer out, Matrix4f matrix, float x, float z, float u, float v,
            float dx, float dz, int color) {
        out.addVertex(matrix, x + dx, 0, z + dz).setColor(color);
        out.addVertex(matrix, u + dx, 0, v + dz).setColor(color);
        out.addVertex(matrix, u - dx, 0, v - dz).setColor(color);
        out.addVertex(matrix, x - dx, 0, z - dz).setColor(color);
    }

    private static void upwardBolt(VertexConsumer out, Matrix4f matrix, BranchEntity branch, float left) {
        RandomSource random = RandomSource.create(branch.getId() * 31L + branch.tickCount / 2);
        float x = 0, z = 0;
        for (int i = 0; i < Math.min(24, (61 - left) * 3); i++) {
            float u = random.nextFloat() * 3 - 1.5F, v = random.nextFloat() * 3 - 1.5F;
            for (int j = 0; j < 8; j++) {
                float a = j * Mth.PI / 4, b = (j + 1) * Mth.PI / 4;
                float dx = 0.13F * Mth.cos(a), dz = 0.13F * Mth.sin(a);
                float ex = 0.13F * Mth.cos(b), ez = 0.13F * Mth.sin(b);
                out.addVertex(matrix, x + dx, i * 3, z + dz).setColor(0xFFC9F4FF);
                out.addVertex(matrix, u + dx, i * 3 + 3, v + dz).setColor(0xFF80DFFF);
                out.addVertex(matrix, u + ex, i * 3 + 3, v + ez).setColor(0xFF80DFFF);
                out.addVertex(matrix, x + ex, i * 3, z + ez).setColor(0xFFC9F4FF);
            }
            x = u;
            z = v;
        }
    }
}
