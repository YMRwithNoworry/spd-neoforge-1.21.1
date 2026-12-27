package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.light.DynamicLightManager;
import com.lowdragmc.photon.client.light.FogProvider;
import com.lowdragmc.photon.client.light.FogSink;
import com.lowdragmc.photon.client.light.FogVolume;
import com.lowdragmc.photon.client.light.LightProvider;
import com.lowdragmc.photon.client.light.LightSink;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** One pair of Photon providers per nearby furnace, including during chained strikes. */
final class GazePhotonFx implements FogProvider, LightProvider {
    private static final Map<ForgingGazeEntity, GazePhotonFx> ACTIVE = new IdentityHashMap<>();
    private static final ResourceLocation SEAL = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "forge_seal");
    private static final ResourceLocation TIMER = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "forge_timer");

    private final ForgingGazeEntity boss;
    private EntityEffectExecutor seal, timer;
    private Vec3 center;
    private float fog;
    private int remaining, duration;
    private boolean seen;

    private GazePhotonFx(ForgingGazeEntity boss) {
        this.boss = boss;
        DynamicLightManager.addFogProvider(boss.level(), this);
        DynamicLightManager.addProvider(boss.level(), this);
    }

    static void update(ForgingGazeEntity boss, float strength) {
        var fx = ACTIVE.computeIfAbsent(boss, GazePhotonFx::new);
        fx.seen = true;
        fx.fog = Mth.approach(fx.fog, boss.phase() == ForgingGazeEntity.Phase.DESPAIR ? strength : 0, .025F);
        fx.warning();
    }

    static void finishTick() {
        ACTIVE.values().removeIf(fx -> {
            if (!fx.seen) {
                fx.close();
                return true;
            }
            fx.seen = false;
            return false;
        });
    }

    static void clear() {
        ACTIVE.values().forEach(GazePhotonFx::close);
        ACTIVE.clear();
    }

    private void close() {
        stopWarning();
        DynamicLightManager.removeProvider(boss.level(), this);
        DynamicLightManager.removeFogProvider(boss.level(), this);
    }

    private void warning() {
        int t = boss.elapsed();
        int hit = switch (boss.action()) {
            case HAMMER -> 32;
            case TRIPLE -> t <= 32 ? 32 : t <= 54 ? 54 : 76;
            default -> -1;
        };
        if (t < 0 || t >= hit) {
            stopWarning();
            return;
        }
        remaining = hit - t;
        duration = hit == 32 ? 32 : 22;
        Vec3 point = boss.hammerImpact();
        if (!point.equals(center) || (seal != null && !valid(seal)) || (timer != null && !valid(timer))) {
            stopWarning();
            center = point;
            seal = start(SEAL);
            timer = start(TIMER);
        }
        if (valid(timer)) {
            float scale = .085F + .915F * remaining / duration;
            timer.getRuntime().root.updateScale(new Vector3f(scale, 1, scale));
        }
    }

    private EntityEffectExecutor start(ResourceLocation id) {
        var fx = FXHelper.getFX(id);
        if (fx == null) return null;
        var executor = new EntityEffectExecutor(fx, boss.level(), boss, EntityEffectExecutor.AutoRotate.NONE);
        executor.setAllowMulti(true);
        // EntityEffectExecutor uses the eye as its origin. The boss stays anchored.
        executor.setOffset(center.subtract(boss.getEyePosition()).toVector3f());
        executor.start();
        return executor;
    }

    private static boolean valid(EntityEffectExecutor executor) {
        return executor != null && executor.getRuntime() != null && executor.getRuntime().isValid();
    }

    private void stopWarning() {
        if (valid(seal)) seal.getRuntime().destroy(true);
        if (valid(timer)) timer.getRuntime().destroy(true);
        seal = timer = null;
        center = null;
    }

    @Override
    public void submitLights(LightSink sink, float partial) {
        if (center == null) return;
        float charge = 1 - (remaining - partial) / duration;
        sink.next().point().at(center.x, center.y + 1.4, center.z)
                .color(1, .045F + charge * charge * .24F, .025F)
                .intensity(3 + 12 * charge * charge).range(12).sourceRadius(1.5F)
                .shadows(false).volumetric(.18F);
    }

    @Override
    public void submitFog(FogSink sink, float partial) {
        if (fog <= 0) return;
        float time = (boss.tickCount + partial) / 20;
        // Broad dark veil, then a denser, faster wind across the arena floor.
        sink.next().shape(FogVolume.Shape.SPHERE).at(boss.getX(), boss.getY() + 9, boss.getZ())
                .size(136, 68, 136).edgeFalloff(.32F).density(.029F * fog)
                .color(.23F, .025F, .048F).emission(.53F, .018F, .045F).absorption(1)
                .noise(.94F, 13).noiseOffset.set(.68F * time, -.12F * time, .31F * time);
        sink.next().shape(FogVolume.Shape.SPHERE).at(boss.getX(), boss.getY() - .4, boss.getZ())
                .size(122, 11, 122).edgeFalloff(.56F).density(.066F * fog)
                .color(.46F, .028F, .016F).emission(.85F, .034F, .028F).absorption(.92F)
                .noise(1, 5).noiseOffset.set(-1.32F * time, .13F * time, .58F * time);
    }
}
