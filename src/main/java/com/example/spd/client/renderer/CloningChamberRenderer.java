package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.CloningChamber;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class CloningChamberRenderer extends GeoEntityRenderer<CloningChamber> {
    public CloningChamberRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .48F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(CloningChamber chamber, ResourceLocation texture,
            MultiBufferSource buffers, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public void renderRecursively(PoseStack pose, CloningChamber machine, GeoBone bone, RenderType type,
                                  MultiBufferSource buffers, VertexConsumer vertices, boolean rerender,
                                  float partial, int light, int overlay, int color) {
        if (bone.getName().startsWith("field")) light = LightTexture.FULL_BRIGHT;
        super.renderRecursively(pose, machine, bone, type, buffers, vertices, rerender, partial, light, overlay, color);
    }

    private static final class Model extends GeoModel<CloningChamber> {
        private static final String[] RINGS = {"field_ring_0", "field_ring_1", "field_ring_2", "field_ring_3"};
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "geo/cloning_chamber.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/entity/cloning_chamber.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "animations/cloning_chamber.animation.json");

        @Override
        public ResourceLocation getModelResource(CloningChamber chamber) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(CloningChamber chamber) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(CloningChamber chamber) {
            return ANIMATION;
        }

        @Override
        public void setCustomAnimations(CloningChamber machine, long id,
                AnimationState<CloningChamber> state) {
            float time = machine.tickCount + state.getPartialTick();
            float spread = switch (machine.phase()) {
                case IDLE -> .55F;
                case CHARGE -> -.9F;
                case RELEASE -> 1.25F;
            };
            for (int i = 0; i < RINGS.length; i++) {
                var ring = getAnimationProcessor().getBone(RINGS[i]);
                if (ring == null) continue;
                ring.setRotY(time * .027F * (i % 2 == 0 ? 1 : -1));
                ring.setPosY((i - 1.5F) * spread + (float) Math.sin(time * .095F + i * .5F));
            }
        }
    }
}
