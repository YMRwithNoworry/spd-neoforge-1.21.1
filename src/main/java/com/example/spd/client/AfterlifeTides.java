package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.dimension.AfterlifeCommands;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3f;

/** Camera-centred Photon sheets, one below the horizon and one folded overhead. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class AfterlifeTides {
    private static final ResourceLocation TIDE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "afterlife_tide");
    private static EntityEffectExecutor active;

    private AfterlifeTides() {}

    // Three unevenly spaced tides per minute. Both the sky and the Photon sheets
    // sample the same clock, so a reload or dimension change cannot reset the wave.
    static float swell(long ticks, float partialTick) {
        double cycle = (ticks % 1200 + partialTick) * Math.TAU / 1200;
        double phase = 3 * cycle + .58 * Math.sin(cycle) - .26 * Math.sin(2 * cycle);
        double wave = .5 - .5 * Math.cos(phase);
        return (float) (wave * wave);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        Entity camera = mc.getCameraEntity();
        if (mc.level == null || !AfterlifeCommands.AFTERLIFE.equals(mc.level.dimension())
                || camera == null || !camera.isAlive() || camera.level() != mc.level) {
            stop();
            return;
        }
        if (active != null && active.entity == camera && active.getRuntime() != null
                && active.getRuntime().isValid()) return;
        stop();
        var effect = FXHelper.getFX(TIDE);
        if (effect == null) return;
        active = new EntityEffectExecutor(effect, mc.level, camera, EntityEffectExecutor.AutoRotate.NONE) {
            @Override
            public void updateFXObjectFrame(IFXObject object, float partialTick) {
                if (getRuntime() == null || object != getRuntime().root) return;
                var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                object.setWorldPosition(eye.x, eye.y, eye.z);
                // Hold the crest near infinity, then sweep inward and recede.
                float scale = (float) Math.exp(-2.48 * swell(level.getGameTime(), partialTick));
                object.updateScale(new Vector3f(scale, 1, scale));
            }
        };
        active.setAllowMulti(true);
        active.start();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (active != null && event.getLevel() == active.level) stop();
    }

    private static void stop() {
        if (active != null && active.getRuntime() != null && active.getRuntime().isValid()) {
            active.getRuntime().destroy(true);
        }
        active = null;
    }
}
