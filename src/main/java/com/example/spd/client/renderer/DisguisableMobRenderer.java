package com.example.spd.client.renderer;

import com.example.spd.evolution.SpdDisguise;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws the same entity with vanilla animations while its server-synced disguise is active. */
public abstract class DisguisableMobRenderer<T extends Mob & GeoEntity> extends GeoEntityRenderer<T> {
    private final VillagerDisguise<T> disguise;

    protected DisguisableMobRenderer(EntityRendererProvider.Context context, GeoModel<T> model, float shadowRadius) {
        super(context, model);
        this.shadowRadius = shadowRadius;
        this.disguise = new VillagerDisguise<>(context, shadowRadius);
    }

    @Override
    public void render(T mob, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (mob.isAlive() && SpdDisguise.isDisguised(mob)) {
            disguise.render(mob, yaw, partialTick, pose, buffers, light);
        } else {
            super.render(mob, yaw, partialTick, pose, buffers, light);
        }
    }

    private static final class VillagerDisguise<T extends Mob> extends MobRenderer<T, VillagerModel<T>> {
        private static final ResourceLocation SKIN =
                ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
        private static final ResourceLocation CLOTHES =
                ResourceLocation.withDefaultNamespace("textures/entity/villager/type/plains.png");

        private VillagerDisguise(EntityRendererProvider.Context context, float shadowRadius) {
            super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), shadowRadius);
            addLayer(new RenderLayer<T, VillagerModel<T>>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffers, int light, T mob, float limbSwing,
                                   float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
                    if (!mob.isInvisible()) {
                        renderColoredCutoutModel(getParentModel(), CLOTHES, pose, buffers, light, mob, -1);
                    }
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(T mob) {
            return SKIN;
        }

        @Override
        protected boolean shouldShowName(T mob) {
            return false;
        }

        @Override
        protected void scale(T mob, PoseStack pose, float partialTick) {
            float scale = 0.9375F * mob.getAgeScale();
            pose.scale(scale, scale, scale);
        }
    }
}
