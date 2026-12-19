package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.item.SaltCrystalArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

public final class SaltCrystalArmorRenderer extends GeoArmorRenderer<SaltCrystalArmorItem> {
    public SaltCrystalArmorRenderer(Piece piece) {
        super(new Model(piece));
    }

    private static final class Model extends GeoModel<SaltCrystalArmorItem> {
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/models/armor/salt_crystal_armor.png");
        private final ResourceLocation geometry;

        private Model(Piece piece) {
            this.geometry = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/" + piece.modelName);
        }

        @Override
        public ResourceLocation getModelResource(SaltCrystalArmorItem item) {
            return geometry;
        }

        @Override
        public ResourceLocation getTextureResource(SaltCrystalArmorItem item) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SaltCrystalArmorItem item) {
            return null;
        }
    }

    public enum Piece {
        HELMET("salt_crystal_helmet.geo.json"),
        CHESTPLATE("salt_crystal_chestplate.geo.json"),
        LEGGINGS("salt_crystal_leggings.geo.json"),
        BOOTS("salt_crystal_boots.geo.json");

        private final String modelName;

        Piece(String modelName) {
            this.modelName = modelName;
        }
    }
}
