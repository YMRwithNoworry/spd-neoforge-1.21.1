package com.example.spd.client;

import com.example.spd.entity.gaze.ForgingGazeEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;

final class ArenaCamera {
    private static Marker camera;
    private static CameraType perspective;
    private static boolean hidden;

    static void update(Minecraft mc, ForgingGazeEntity boss) {
        if (boss == null || boss.elapsed() > ForgingGazeEntity.Action.RISE.windup + 10) {
            restore(mc);
            return;
        }
        boolean first = camera == null;
        if (first) {
            camera = new Marker(EntityType.MARKER, mc.level);
            perspective = mc.options.getCameraType();
            hidden = mc.options.hideGui;
            mc.setCameraEntity(camera);
        }
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.hideGui = true;
        // Sweep past the hooks, then crane up to frame the eye as the body settles.
        double t = Mth.clamp(boss.elapsed() / 100.0, 0, 1);
        double lift = (1 - Math.cos(Math.PI * t)) / 2;
        double angle = -1.04 + 1.62 * t;
        double radius = 16 + 12 * lift;
        double height = 3 + 10 * lift;
        double focus = Math.max(1, 16 + boss.riseOffset(0));
        camera.setOldPosAndRot();
        camera.setPos(boss.getX() + radius * Math.sin(angle), boss.getY() + height,
                boss.getZ() + radius * Math.cos(angle));
        camera.setYRot(180 - (float) Math.toDegrees(angle));
        camera.setXRot((float) Math.toDegrees(Math.atan2(height - focus, radius)));
        if (first) camera.setOldPosAndRot();
    }

    static void restore(Minecraft mc) {
        if (camera == null) return;
        if (mc.getCameraEntity() == camera) mc.setCameraEntity(mc.player);
        mc.options.setCameraType(perspective);
        mc.options.hideGui = hidden;
        camera = null;
    }
}
