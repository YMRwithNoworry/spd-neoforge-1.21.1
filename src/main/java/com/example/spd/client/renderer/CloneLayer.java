package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class CloneLayer<T extends Mob & GeoEntity> extends GeoRenderLayer<T> {
    private static ShaderInstance shader;

    private CloneLayer(GeoEntityRenderer<T> renderer) {
        super(renderer);
    }

    public static <T extends Mob & GeoEntity> EntityRendererProvider<T> wrap(
            Function<EntityRendererProvider.Context, GeoEntityRenderer<T>> factory) {
        return context -> {
            var renderer = factory.apply(context);
            return renderer.addRenderLayer(new CloneLayer<>(renderer));
        };
    }

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "clone_rim");
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.NEW_ENTITY),
                loaded -> shader = loaded);
    }

    @Override
    public void render(PoseStack pose, T mob, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
                       VertexConsumer consumer, float partialTick, int light, int overlay) {
        if (shader == null || !mob.hasData(Spd.CLONE_SOURCE) || mob.isInvisible()) return;
        renderer.reRender(model, pose, buffers, mob, Rim.TYPE, buffers.getBuffer(Rim.TYPE),
                partialTick, light, overlay, 0xFFFFFFFF);
    }

    private abstract static class Rim extends RenderType {
        // Equal depth limits the overlay to the visible, textured surfaces of the original model.
        private static final RenderType TYPE = create("spd_clone_rim", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
                        .setShaderState(new ShaderStateShard(() -> shader))
                        .setDepthTestState(EQUAL_DEPTH_TEST)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private Rim() {
            super("spd_clone_rim", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    4096, false, false, () -> {}, () -> {});
        }
    }
}
