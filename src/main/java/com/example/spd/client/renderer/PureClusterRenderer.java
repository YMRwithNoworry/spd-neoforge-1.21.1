package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.item.PureClusterItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class PureClusterRenderer extends GeoItemRenderer<PureClusterItem> {
    public static final PureClusterRenderer INSTANCE = new PureClusterRenderer();

    private PureClusterRenderer() {
        super(new Model());
    }

    private static final class Model extends GeoModel<PureClusterItem> {
        private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/ruby_cluster.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/item/pure_cluster.png");

        @Override
        public ResourceLocation getModelResource(PureClusterItem item) {
            return GEO;
        }

        @Override
        public ResourceLocation getTextureResource(PureClusterItem item) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(PureClusterItem item) {
            return null;
        }
    }
}
