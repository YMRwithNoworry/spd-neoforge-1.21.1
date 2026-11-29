package com.example.spd.entity;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/** Registers the Crimson Core idle and movement animations and exposes its one-shot pounce. */
public final class CrimsonCoreMotion {
    public static final String CONTROLLER = "crimson_core_motion";
    public static final String POUNCE_TRIGGER = "pounce";

    private static final RawAnimation IDLE =
            RawAnimation.begin().thenLoop("animation.crimson_core.idle");
    private static final RawAnimation WRIGGLE =
            RawAnimation.begin().thenLoop("animation.crimson_core.wriggle");
    private static final RawAnimation POUNCE =
            RawAnimation.begin().thenPlay("animation.crimson_core.pounce");

    private CrimsonCoreMotion() {
    }

    public static void register(
            GrudgeRemainsCrawlerEntity entity,
            AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<GrudgeRemainsCrawlerEntity>(
                entity,
                CONTROLLER,
                2,
                state -> state.setAndContinue(entity.isFusing() || state.isMoving() ? WRIGGLE : IDLE))
                .triggerableAnim(POUNCE_TRIGGER, POUNCE));
    }

    /** Starts the synced one-shot leap animation on every tracking client. */
    public static void triggerPounce(GeoEntity entity) {
        entity.triggerAnim(CONTROLLER, POUNCE_TRIGGER);
    }
}
