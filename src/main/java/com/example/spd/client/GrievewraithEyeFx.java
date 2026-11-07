package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.GrievewraithEntity;
import com.example.spd.fx.EyeFxDispatcher;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Keeps Photon2's looping ember effect aligned with both model eye positions. */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GrievewraithEyeFx {
    private static final ResourceLocation FX_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "hatefire_eyes");
    private static final Map<GrievewraithEntity, EyePair> ACTIVE = new WeakHashMap<>();
    private static boolean missingFxLogged;

    private GrievewraithEyeFx() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        EyeFxDispatcher.setHandler(GrievewraithEyeFx::tick);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload unloadEvent) -> ACTIVE.clear());
    }

    private static void tick(GrievewraithEntity wraith) {
        if (wraith.isRemoved() || wraith.isDeadOrDying()) {
            EyePair pair = ACTIVE.remove(wraith);
            if (pair != null) pair.stop();
            return;
        }
        EyePair pair = ACTIVE.get(wraith);
        if (pair == null || !pair.isValid()) {
            if (pair != null) pair.stop();
            pair = EyePair.start(wraith);
            if (pair == null) {
                ACTIVE.remove(wraith);
                return;
            }
            ACTIVE.put(wraith, pair);
        }
        pair.update(wraith);
    }

    private static final class EyePair {
        private final EntityEffectExecutor left;
        private final EntityEffectExecutor right;

        private EyePair(EntityEffectExecutor left, EntityEffectExecutor right) {
            this.left = left;
            this.right = right;
        }

        boolean isValid() {
            return isValid(left) && isValid(right);
        }

        private static boolean isValid(EntityEffectExecutor executor) {
            var runtime = executor.getRuntime();
            return runtime != null && runtime.isValid();
        }

        @Nullable
        static EyePair start(GrievewraithEntity wraith) {
            FX fx = FXHelper.getFX(FX_ID);
            if (fx == null) {
                if (!missingFxLogged) {
                    missingFxLogged = true;
                    Spd.LOGGER.warn("Missing Photon2 eye effect {} (assets/spd/fx/hatefire_eyes.fx)", FX_ID);
                }
                return null;
            }
            return new EyePair(create(fx, wraith), create(fx, wraith));
        }

        private static EntityEffectExecutor create(FX fx, GrievewraithEntity wraith) {
            EntityEffectExecutor executor =
                    new EntityEffectExecutor(fx, wraith.level(), wraith, EntityEffectExecutor.AutoRotate.LOOK);
            executor.setAllowMulti(true);
            executor.start();
            return executor;
        }

        void update(GrievewraithEntity wraith) {
            double yaw = Math.toRadians(wraith.getYRot());
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double rightX = Math.cos(yaw);
            double rightZ = Math.sin(yaw);
            float bodyScale = wraith.getScale();
            float spacing = (float) (GrievewraithEntity.EYE_HALF_SPACING * bodyScale);
            float forward = (float) (GrievewraithEntity.EYE_FORWARD * bodyScale);
            float lift = (float) ((GrievewraithEntity.EYE_HEIGHT - wraith.getEyeHeight()) * bodyScale);
            apply(left, -1, forwardX, forwardZ, rightX, rightZ, spacing, forward, lift);
            apply(right, 1, forwardX, forwardZ, rightX, rightZ, spacing, forward, lift);
        }

        private static void apply(
                EntityEffectExecutor executor,
                int side,
                double forwardX,
                double forwardZ,
                double rightX,
                double rightZ,
                float spacing,
                float forward,
                float lift) {
            executor.setOffset(new Vector3f(
                    (float) (rightX * spacing * side + forwardX * forward),
                    lift,
                    (float) (rightZ * spacing * side + forwardZ * forward)));
        }

        void stop() {
            destroy(left);
            destroy(right);
        }

        private static void destroy(@Nullable EntityEffectExecutor executor) {
            if (executor == null) return;
            var runtime = executor.getRuntime();
            if (runtime != null && runtime.isValid()) runtime.destroy(true);
        }
    }
}
