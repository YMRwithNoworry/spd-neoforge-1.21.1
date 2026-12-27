package com.example.spd.client;

import com.example.spd.Spd;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.DimensionSpecialEffects.SkyType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Vector3f;

/** Client-only custom sky and dimension effects for the empty Afterlife dimension. */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AfterlifeSky {
    private static final ResourceLocation EFFECTS_ID = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "afterlife");
    private static final ResourceLocation SHADER_ID = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "afterlife_sky");
    private static final Vec3 FOG_COLOR = new Vec3(0.25D, 0.32D, 0.53D);

    private static ShaderInstance shader;

    private AfterlifeSky() {
    }

    @SubscribeEvent
    public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(EFFECTS_ID, new AfterlifeEffects());
    }

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(), SHADER_ID, DefaultVertexFormat.POSITION),
                loaded -> shader = loaded);
    }

    private static final class AfterlifeEffects extends DimensionSpecialEffects {
        private AfterlifeEffects() {
            super(Float.NaN, false, SkyType.NONE, true, true);
        }

        @Override
        public boolean renderClouds(
                ClientLevel level,
                int ticks,
                float partialTick,
                com.mojang.blaze3d.vertex.PoseStack poseStack,
                double cameraX,
                double cameraY,
                double cameraZ,
                org.joml.Matrix4f modelViewMatrix,
                org.joml.Matrix4f projectionMatrix) {
            return true;
        }

        @Override
        public boolean renderSnowAndRain(
                ClientLevel level,
                int ticks,
                float partialTick,
                net.minecraft.client.renderer.LightTexture lightTexture,
                double cameraX,
                double cameraY,
                double cameraZ) {
            return true;
        }

        @Override
        public boolean tickRain(ClientLevel level, int ticks, Camera camera) {
            return true;
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float sunHeight) {
            return FOG_COLOR;
        }

        @Override
        public boolean isFoggyAt(int x, int z) {
            return false;
        }

        @Override
        public boolean renderSky(
                ClientLevel level,
                int ticks,
                float partialTick,
                org.joml.Matrix4f modelViewMatrix,
                Camera camera,
                org.joml.Matrix4f projectionMatrix,
                boolean isFoggy,
                Runnable setupFog) {
            setupFog.run();
            ShaderInstance currentShader = shader;
            if (currentShader == null) {
                return true;
            }

            Minecraft minecraft = Minecraft.getInstance();
            float time = (float) (level.getGameTime() + partialTick);
            var timeUniform = currentShader.getUniform("Time");
            if (timeUniform != null) {
                timeUniform.set(time / 20.0F);
            }
            var swell = currentShader.getUniform("Swell");
            if (swell != null) {
                swell.set(AfterlifeTides.swell(level.getGameTime(), partialTick));
            }
            var screenUniform = currentShader.getUniform("ScreenSize");
            if (screenUniform != null) {
                screenUniform.set((float) minecraft.getWindow().getWidth(), (float) minecraft.getWindow().getHeight());
            }
            var forwardUniform = currentShader.getUniform("CameraForward");
            if (forwardUniform != null) {
                forwardUniform.set(camera.getLookVector());
            }
            var rightUniform = currentShader.getUniform("CameraRight");
            if (rightUniform != null) {
                Vector3f left = camera.getLeftVector();
                rightUniform.set(-left.x, -left.y, -left.z);
            }
            var upUniform = currentShader.getUniform("CameraUp");
            if (upUniform != null) {
                upUniform.set(camera.getUpVector());
            }
            var fovUniform = currentShader.getUniform("FovScale");
            if (fovUniform != null) {
                fovUniform.set(1.0F / projectionMatrix.m11());
            }

            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            builder.addVertex(-1.0F, -1.0F, 0.0F);
            builder.addVertex(-1.0F, 1.0F, 0.0F);
            builder.addVertex(1.0F, 1.0F, 0.0F);
            builder.addVertex(1.0F, -1.0F, 0.0F);
            MeshData mesh = builder.buildOrThrow();

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShader(() -> currentShader);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            try {
                BufferUploader.drawWithShader(mesh);
            } finally {
                RenderSystem.depthMask(true);
                RenderSystem.enableDepthTest();
                RenderSystem.enableCull();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
            return true;
        }
    }
}
