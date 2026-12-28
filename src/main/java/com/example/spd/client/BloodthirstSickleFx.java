package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.example.spd.item.BloodthirstSickleItem;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.light.DynamicLight;
import com.lowdragmc.photon.client.light.PhotonLights;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;

/** The Photon emitter plane and the rendered boomerang share the same pose. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BloodthirstSickleFx {
    private static final ResourceLocation FX_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodthirst_sickle_trail");
    private static final ResourceLocation SLASH_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodthirst_sickle_slash");
    private static final Map<Entity, BladeEffect> ACTIVE_EFFECTS = new IdentityHashMap<>();

    private BloodthirstSickleFx() {
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof BloodthirstSickleEntity sickle) {
            start(sickle, FX_ID);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof BloodthirstSickleEntity sickle) {
            BladeEffect effect = ACTIVE_EFFECTS.remove(sickle);
            if (effect != null) {
                effect.close();
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }

        Iterator<BladeEffect> iterator = ACTIVE_EFFECTS.values().iterator();
        while (iterator.hasNext()) {
            BladeEffect effect = iterator.next();
            if (!effect.entity.isAlive() || effect.level != level || !effect.getRuntime().isValid()
                    || effect.entity instanceof Player player && (effect.age() >= 8
                    || !(player.getMainHandItem().getItem() instanceof BloodthirstSickleItem))) {
                effect.close();
                iterator.remove();
            }
        }
        for (Player player : level.players()) {
            if (player.swinging && player.swingTime == 1 && player.swingingArm == InteractionHand.MAIN_HAND
                    && player.getMainHandItem().getItem() instanceof BloodthirstSickleItem) {
                start(player, SLASH_ID);
            }
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    public static Quaternionf flightPose(BloodthirstSickleEntity sickle, float partialTick, Quaternionf pose) {
        Vec3 velocity = sickle.getDeltaMovement();
        return pose.rotationY((float) Math.atan2(velocity.x, velocity.z))
                .rotateX(1.29F - (float) Math.atan2(velocity.y, velocity.horizontalDistance()))
                .rotateZ((sickle.tickCount + partialTick) * 0.82F);
    }

    private static void start(Entity entity, ResourceLocation id) {
        FX fx = FXHelper.getFX(id);
        if (fx == null) {
            Spd.LOGGER.warn("Missing Photon2 sickle effect {}", id);
            return;
        }
        BladeEffect previous = ACTIVE_EFFECTS.remove(entity);
        if (previous != null) {
            previous.close();
        }
        BladeEffect effect = new BladeEffect(fx, entity);
        effect.start();
        if (effect.getRuntime() != null && effect.getRuntime().isValid()) {
            ACTIVE_EFFECTS.put(entity, effect);
        } else {
            effect.close();
        }
    }

    private static void clear() {
        ACTIVE_EFFECTS.values().forEach(BladeEffect::close);
        ACTIVE_EFFECTS.clear();
    }

    private static final class BladeEffect extends EntityEffectExecutor {
        private final int startTick;
        private final float yaw;
        private final float hand;
        private final PhotonLights.Handle light;

        BladeEffect(FX fx, Entity entity) {
            super(fx, entity.level(), entity, AutoRotate.NONE);
            startTick = entity.tickCount;
            yaw = (float) Math.toRadians(-entity.getYRot());
            hand = entity instanceof Player player && player.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
            boolean melee = entity instanceof Player;
            float height = melee ? entity.getBbHeight() * 0.57F : 0;
            offset.set(0, height - entity.getEyeHeight(), 0);
            orient(0);
            setAllowMulti(true);
            // Photon may observe removal before the leave event. Don't drain the long-lived orbit.
            setForcedDeath(!melee);
            DynamicLight glow = new DynamicLight().point().color(1, 0.025F, 0.12F)
                    .intensity(melee ? 1.6F : 2.4F).range(melee ? 3.5F : 4.5F)
                    .sourceRadius(0.24F).shadows(false).volumetric(0.08F);
            light = PhotonLights.attach(entity, glow, new Vec3(0, height, 0));
        }

        int age() {
            return entity.tickCount - startTick;
        }

        private void orient(float partialTick) {
            if (entity instanceof BloodthirstSickleEntity sickle) {
                flightPose(sickle, partialTick, rotation);
            } else {
                float t = Math.min(1, (age() + partialTick) / 6);
                rotation.rotationY(yaw).rotateZ(hand * -0.19F).rotateX(1.36F)
                        .rotateZ(2.0F + hand * (2.45F - 3.85F * t * (2 - t)));
            }
        }

        @Override
        public void updateFXObjectFrame(IFXObject object, float partialTick) {
            super.updateFXObjectFrame(object, partialTick);
            if (runtime != null && object == runtime.root && entity.isAlive()) {
                orient(partialTick);
                object.updateRotation(rotation);
            }
        }

        void close() {
            light.close();
            if (runtime != null && runtime.isValid()) {
                runtime.destroy(true);
            }
            retire(CACHE, entity);
        }
    }
}
