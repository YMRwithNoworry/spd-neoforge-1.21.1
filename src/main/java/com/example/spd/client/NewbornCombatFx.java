package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornEntity;
import com.example.spd.entity.NewbornEntity.Action;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class NewbornCombatFx {
    private static final Map<NewbornEntity, NewbornCombatFx> ACTIVE = new IdentityHashMap<>();
    private final NewbornEntity boss;
    private final List<EntityEffectExecutor> effects = new ArrayList<>(2);
    private Action action;
    private boolean seen;

    private NewbornCombatFx(NewbornEntity boss) {
        this.boss = boss;
    }

    static void update(NewbornEntity boss) {
        Action action = boss.action();
        if (action != Action.LOCK && action != Action.DASH && action != Action.PULSE && action != Action.IMPACT) return;
        var fx = ACTIVE.computeIfAbsent(boss, NewbornCombatFx::new);
        fx.seen = true;
        if (fx.action != action) {
            fx.close();
            fx.action = action;
            switch (action) {
                case LOCK -> {
                    fx.start("lock", boss.markOffset());
                    fx.start("thread", new Vec3(0, .32, 0));
                }
                case DASH -> fx.start("dash", Vec3.ZERO);
                case PULSE, IMPACT -> {
                    fx.start("pulse", Vec3.ZERO);
                    fx.start("ripple", Vec3.ZERO);
                }
                default -> {}
            }
        }
        if (fx.effects.size() != 2) return;
        if (action == Action.PULSE || action == Action.IMPACT) {
            float progress = Math.clamp(boss.actionAge() / (float) NewbornEntity.PULSE_DELAY, 0, 1);
            float radius = action == Action.PULSE ? Math.max(.15F, NewbornEntity.PULSE_RADIUS * (1 - progress))
                    : NewbornEntity.PULSE_RADIUS;
            fx.effects.get(1).getRuntime().root.updateScale(new Vector3f(radius, 1, radius));
        } else {
            Vec3 path = boss.markOffset();
            fx.effects.getFirst().setOffset(path.add(0, -boss.getEyeHeight(), 0).toVector3f());
            var thread = fx.effects.get(1).getRuntime().root;
            if (path.lengthSqr() > .001) {
                thread.updateRotation(new Quaternionf().rotationTo(new Vector3f(1, 0, 0), path.normalize().toVector3f()));
                thread.updateScale(new Vector3f((float) path.length(), 1, 1));
            }
        }
    }

    private void start(String name, Vec3 offset) {
        var id = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_" + name);
        var fx = FXHelper.getFX(id);
        if (fx == null) {
            Spd.LOGGER.warn("Missing Photon effect {}", id);
            return;
        }
        var executor = new EntityEffectExecutor(fx, boss.level(), boss, EntityEffectExecutor.AutoRotate.NONE);
        executor.setOffset(offset.add(0, -boss.getEyeHeight(), 0).toVector3f());
        executor.setAllowMulti(true);
        executor.start();
        if (executor.getRuntime() != null) effects.add(executor);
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
        ACTIVE.values().forEach(NewbornCombatFx::close);
        ACTIVE.clear();
    }

    private void close() {
        for (var effect : effects) {
            if (effect.getRuntime().isValid()) effect.getRuntime().destroy(true);
        }
        effects.clear();
    }
}
