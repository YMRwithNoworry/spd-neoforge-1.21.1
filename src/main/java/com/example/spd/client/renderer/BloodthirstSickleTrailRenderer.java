package com.example.spd.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Draws the orbiting, layered crimson light and pixel fragments around the thrown sickle. */
final class BloodthirstSickleTrailRenderer {
    private static final int HISTORY_TICKS = 5;
    private static final int TRAIL_SUBDIVISIONS = 3;
    private static final int ARC_SEGMENTS = 40;
    private static final double ARC_SWEEP = Math.PI * 1.68D;
    private static final Map<Entity, TrailHistory> HISTORIES = new WeakHashMap<>();

    private BloodthirstSickleTrailRenderer() {
    }

    static void render(Entity sickle, PoseStack poses, MultiBufferSource buffers, float partialTick) {
        TrailHistory history = HISTORIES.computeIfAbsent(sickle, ignored -> new TrailHistory());
        if (history.lastSampledTick != sickle.tickCount) {
            Vec3 direction = sickle.getDeltaMovement();
            if (direction.lengthSqr() < 1.0E-5D) {
                direction = new Vec3(0.0D, 0.0D, 1.0D);
            } else {
                direction = direction.normalize();
            }
            history.frames.addFirst(new TrailFrame(sickle.position(), direction, sickle.tickCount));
            history.lastSampledTick = sickle.tickCount;
            while (history.frames.size() > HISTORY_TICKS) {
                history.frames.removeLast();
            }
        }
        if (history.frames.isEmpty()) {
            return;
        }

        Vec3 currentPosition = sickle.position();
        PoseStack.Pose pose = poses.last();
        VertexConsumer vertices = buffers.getBuffer(RenderType.lightning());
        TrailFrame newer = null;
        int age = 0;
        for (TrailFrame older : history.frames) {
            if (newer != null) {
                for (int step = 0; step < TRAIL_SUBDIVISIONS; step++) {
                    float fraction = step / (float) TRAIL_SUBDIVISIONS;
                    TrailFrame sample = interpolate(newer, older, fraction);
                    float fade = 1.0F - (age + fraction) / HISTORY_TICKS;
                    Vec3 frameOffset = sample.position.subtract(currentPosition);
                    renderArc(vertices, pose, sample, frameOffset, partialTick, fade, 0.90D, 0.0D,
                            0.16D, 0.62F, 0.012F, 0.035F, 0.10F);
                    renderArc(vertices, pose, sample, frameOffset, partialTick, fade, 1.16D, 0.24D,
                            -0.13D, 0.36F, 0.08F, 0.18F, 0.0F);
                }
                age++;
            }
            newer = older;
        }
        renderPixelDebris(vertices, pose, history.frames.peekFirst(), partialTick);
    }

    private static void renderArc(VertexConsumer vertices, PoseStack.Pose pose, TrailFrame frame,
                                  Vec3 centerOffset, float partialTick, float ageFade,
                                  double radius, double forwardOffset, double tilt,
                                  float alpha, float innerBand, float coreBand, float coreAlpha) {
        Basis basis = basis(frame.direction);
        double phase = (frame.tick + partialTick) * 0.28D + (radius > 1.0D ? 1.4D : 0.0D);
        double start = phase;
        double end = phase + ARC_SWEEP;
        for (int segment = 0; segment < ARC_SEGMENTS; segment++) {
            double a0 = start + (end - start) * segment / ARC_SEGMENTS;
            double a1 = start + (end - start) * (segment + 1) / ARC_SEGMENTS;
            double mid = (a0 + a1) * 0.5D;
            double wave = 1.0D + Math.sin(mid * 5.0D + frame.tick * 0.19D) * 0.08D;
            double r0 = radius * wave;
            double r1 = radius * (1.0D + Math.sin(a1 * 5.0D + frame.tick * 0.19D) * 0.08D);
            float pulse = (float) (0.78D + 0.22D * Math.sin(mid * 2.2D - frame.tick * 0.32D));
            float edgeFade = Math.min(1.0F, Math.min(segment + 1, ARC_SEGMENTS - segment) / 5.0F);
            Vec3 c0 = center(frame, centerOffset, basis, forwardOffset, tilt, a0, r0);
            Vec3 c1 = center(frame, centerOffset, basis, forwardOffset, tilt, a1, r1);
            double band = (0.055D + innerBand) * (0.72D + pulse * 0.28D);
            drawRibbon(vertices, pose, c0, c1, basis, a0, a1, radius,
                    band * 2.2D, 0.32F, 0.006F, 0.035F, ageFade * edgeFade * (float) alpha * 0.20F);
            drawRibbon(vertices, pose, c0, c1, basis, a0, a1, radius,
                    band, 1.0F, 0.015F, 0.09F, ageFade * edgeFade * pulse * (float) alpha);
            if (coreAlpha > 0.0F && (segment % 5 != 0)) {
                drawRibbon(vertices, pose, c0, c1, basis, a0, a1, radius,
                        coreBand, 1.0F, 0.50F, 0.12F, ageFade * edgeFade * pulse * coreAlpha);
            }
        }
    }

    private static Vec3 center(TrailFrame frame, Vec3 offset, Basis basis, double forwardOffset,
                               double tilt, double angle, double radius) {
        Vec3 ring = basis.right.scale(Math.cos(angle) * radius)
                .add(basis.up.scale(Math.sin(angle) * radius))
                .add(frame.direction.scale(forwardOffset + Math.sin(angle * 2.0D) * tilt));
        return offset.add(ring);
    }

    private static TrailFrame interpolate(TrailFrame newer, TrailFrame older, float fraction) {
        return new TrailFrame(newer.position.lerp(older.position, fraction),
                newer.direction.lerp(older.direction, fraction).normalize(),
                newer.tick + (older.tick - newer.tick) * fraction);
    }

    private static void drawRibbon(VertexConsumer vertices, PoseStack.Pose pose, Vec3 start, Vec3 end,
                                   Basis basis, double angle0, double angle1, double radius,
                                   double width, float red, float green, float blue, float alpha) {
        double radial0 = (Math.cos(angle0) * basis.right.x + Math.sin(angle0) * basis.up.x);
        double vertical0 = (Math.cos(angle0) * basis.right.y + Math.sin(angle0) * basis.up.y);
        double depth0 = (Math.cos(angle0) * basis.right.z + Math.sin(angle0) * basis.up.z);
        double radial1 = (Math.cos(angle1) * basis.right.x + Math.sin(angle1) * basis.up.x);
        double vertical1 = (Math.cos(angle1) * basis.right.y + Math.sin(angle1) * basis.up.y);
        double depth1 = (Math.cos(angle1) * basis.right.z + Math.sin(angle1) * basis.up.z);
        double scale = width / (radius * 2.0D);
        Vec3 outer0 = new Vec3(radial0 * scale, vertical0 * scale, depth0 * scale);
        Vec3 outer1 = new Vec3(radial1 * scale, vertical1 * scale, depth1 * scale);
        Vec3 p0 = start.subtract(outer0);
        Vec3 p1 = end.subtract(outer1);
        Vec3 p2 = end.add(outer1);
        Vec3 p3 = start.add(outer0);
        vertex(vertices, pose, p0, red, green, blue, alpha);
        vertex(vertices, pose, p1, red, green, blue, alpha);
        vertex(vertices, pose, p2, red, green, blue, alpha);
        vertex(vertices, pose, p3, red, green, blue, alpha);
    }

    private static void renderPixelDebris(VertexConsumer vertices, PoseStack.Pose pose,
                                          TrailFrame frame, float partialTick) {
        Basis basis = basis(frame.direction);
        double phase = (frame.tick + partialTick) * 0.28D;
        for (int index = 0; index < 12; index++) {
            double angle = phase + Math.PI * 2.0D * index / 12.0D;
            double radius = index % 2 == 0 ? 0.90D : 1.16D;
            double offset = index % 2 == 0 ? 0.0D : 0.24D;
            double wobble = Math.sin(frame.tick * 0.13D + index * 7.1D);
            Vec3 center = center(frame, Vec3.ZERO, basis, offset,
                    wobble * 0.12D, angle, radius).add(
                    basis.right.scale(Math.sin(index * 3.7D + frame.tick) * 0.07D))
                    .add(basis.up.scale(Math.cos(index * 5.3D + frame.tick) * 0.07D));
            double size = 0.018D + ((index * 17) % 5) * 0.009D;
            float alpha = index % 3 == 0 ? 0.92F : 0.58F;
            float red = index % 4 == 0 ? 1.0F : 0.88F;
            float green = index % 3 == 0 ? 0.12F : 0.018F;
            float blue = index % 4 == 0 ? 0.48F : 0.07F;
            drawPixel(vertices, pose, center, basis, size, red, green, blue, alpha);
        }
    }

    private static void drawPixel(VertexConsumer vertices, PoseStack.Pose pose, Vec3 center,
                                  Basis basis, double size, float red, float green, float blue, float alpha) {
        Vec3 x = basis.right.scale(size);
        Vec3 y = basis.up.scale(size);
        Vec3 z = basis.direction.scale(size * 0.72D);
        Vec3[] corners = new Vec3[8];
        for (int index = 0; index < 8; index++) {
            corners[index] = center
                    .add(x.scale((index & 1) == 0 ? -1.0D : 1.0D))
                    .add(y.scale((index & 2) == 0 ? -1.0D : 1.0D))
                    .add(z.scale((index & 4) == 0 ? -1.0D : 1.0D));
        }
        int[][] faces = {
                {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4},
                {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}
        };
        for (int[] face : faces) {
            for (int corner : face) {
                vertex(vertices, pose, corners[corner], red, green, blue, alpha);
            }
        }
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, Vec3 position,
                               float red, float green, float blue, float alpha) {
        vertices.addVertex(pose, (float) position.x, (float) position.y, (float) position.z)
                .setColor(red, green, blue, alpha);
    }

    private static Basis basis(Vec3 direction) {
        Vector3f forward = new Vector3f((float) direction.x, (float) direction.y, (float) direction.z).normalize();
        Vector3f reference = Math.abs(forward.y) > 0.92F
                ? new Vector3f(1.0F, 0.0F, 0.0F)
                : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f right = new Vector3f(forward).cross(reference).normalize();
        Vector3f up = new Vector3f(right).cross(forward).normalize();
        return new Basis(new Vec3(right.x, right.y, right.z),
                new Vec3(up.x, up.y, up.z), new Vec3(forward.x, forward.y, forward.z));
    }

    private static final class TrailHistory {
        private final Deque<TrailFrame> frames = new ArrayDeque<>();
        private int lastSampledTick = Integer.MIN_VALUE;
    }

    private record TrailFrame(Vec3 position, Vec3 direction, float tick) {
    }

    private record Basis(Vec3 right, Vec3 up, Vec3 direction) {
    }
}
