package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.block.entity.RubyClusterBlockEntity;
import com.lowdragmc.photon.client.light.DynamicLight;
import com.lowdragmc.photon.client.light.PhotonLights;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class RubyClusterRenderer extends GeoBlockRenderer<RubyClusterBlockEntity> {
    private static final Map<RubyClusterBlockEntity, DynamicLight> LIGHTS = new IdentityHashMap<>();

    private final GeoBlockRenderer<RubyClusterBlockEntity> pureRenderer = new GeoBlockRenderer<>(new Model(true));

    public RubyClusterRenderer(BlockEntityRendererProvider.Context context) {
        super(new Model(false));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(RubyClusterBlockEntity cluster, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        if (cluster.getBlockState().is(Spd.PURE_CLUSTER_BLOCK.get())) {
            pureRenderer.render(cluster, partialTick, pose, buffers, light, overlay);
            return;
        }
        var pos = cluster.getBlockPos();
        if (LIGHTS.size() < 16 && PhotonLights.isEnabled() && cluster.getLevel() != null
                && pos.closerToCenterThan(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), 20)) {
            LIGHTS.computeIfAbsent(cluster, key -> {
                DynamicLight glow = new DynamicLight().point().color(0.85F, 0.012F, 0.035F)
                        .range(5.0F).intensity(1.5F).sourceRadius(0.4F);
                glow.position.set(pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5);
                return PhotonLights.add(glow);
            });
        }
        pose.pushPose();
        try {
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(90 * (cluster.getBlockState().getSeed(pos) & 3)));
            pose.translate(-0.5, 0, -0.5);
            super.render(cluster, partialTick, pose, buffers, light, overlay);
        } finally {
            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (LIGHTS.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        LIGHTS.entrySet().removeIf(entry -> {
            var cluster = entry.getKey();
            if (!cluster.isRemoved() && cluster.getLevel() == mc.level
                    && cluster.getBlockPos().closerToCenterThan(camera, 22)) return false;
            PhotonLights.remove(entry.getValue());
            return true;
        });
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        LIGHTS.values().forEach(PhotonLights::remove);
        LIGHTS.clear();
    }

    private static final class Model extends GeoModel<RubyClusterBlockEntity> {
        private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/ruby_cluster.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/block/ruby_cluster.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/ruby_cluster.animation.json");

        private final boolean pure;

        private Model(boolean pure) {
            this.pure = pure;
        }

        @Override
        public ResourceLocation getModelResource(RubyClusterBlockEntity cluster) {
            return GEO;
        }

        @Override
        public ResourceLocation getTextureResource(RubyClusterBlockEntity cluster) {
            return pure ? PureClusterRenderer.TEXTURE : TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(RubyClusterBlockEntity cluster) {
            return ANIMATION;
        }
    }
}
