package com.example.spd.client.weather;

import com.example.spd.Spd;
import com.example.spd.weather.BallLightning;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BallLightningFx {
    private static final ResourceLocation ORB = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "ball_lightning");
    private static final Map<BallLightning, EntityEffectExecutor> effects = new IdentityHashMap<>();

    private BallLightningFx() {}

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() || !(event.getEntity() instanceof BallLightning orb)) return;
        var fx = FXHelper.getFX(ORB);
        if (fx == null) return;
        var executor = new EntityEffectExecutor(fx, event.getLevel(), orb, EntityEffectExecutor.AutoRotate.NONE);
        executor.setForcedDeath(true);
        executor.start();
        effects.put(orb, executor);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        effects.entrySet().removeIf(entry -> {
            var orb = entry.getKey();
            var executor = entry.getValue();
            if (orb.isRemoved() || orb.level() != mc.level) {
                var runtime = executor.getRuntime();
                if (runtime != null && runtime.isValid()) runtime.destroy(true);
                return true;
            }
            if (orb.bursting()) {
                double progress = Math.min(1, (double)orb.burstTicks() / BallLightning.BURST_DURATION);
                float size = 1 + 7 * (float)Math.sin(Math.PI * progress);
                var runtime = executor.getRuntime();
                if (runtime != null && runtime.isValid()) {
                    runtime.root.updateScale(new Vector3f(size));
                }
            }
            return false;
        });
    }
}
