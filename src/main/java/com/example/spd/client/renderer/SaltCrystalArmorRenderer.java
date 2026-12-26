package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.item.SaltCrystalArmorItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

public final class SaltCrystalArmorRenderer extends GeoArmorRenderer<SaltCrystalArmorItem> {
    public SaltCrystalArmorRenderer(Piece piece) {
        super(new Model(piece));
    }

    @Override
    protected void applyBoneVisibilityBySlot(EquipmentSlot slot) {
        super.applyBoneVisibilityBySlot(slot);
        // GeckoLib 默认只显示护腿的两条腿，腰甲还需要跟随躯干。
        if (slot == EquipmentSlot.LEGS && body != null) {
            setBoneVisible(body, true);
        }
    }

    private static final class Model extends GeoModel<SaltCrystalArmorItem> {
        private final ResourceLocation geometry;
        private final ResourceLocation texture;

        private Model(Piece piece) {
            this.geometry = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/" + piece.modelName + ".geo.json");
            this.texture = ResourceLocation.fromNamespaceAndPath(
                    Spd.MOD_ID, "textures/models/armor/" + piece.modelName + ".png");
        }

        @Override
        public ResourceLocation getModelResource(SaltCrystalArmorItem item) {
            return geometry;
        }

        @Override
        public ResourceLocation getTextureResource(SaltCrystalArmorItem item) {
            return texture;
        }

        @Override
        public ResourceLocation getAnimationResource(SaltCrystalArmorItem item) {
            return null;
        }
    }

    public enum Piece {
        HELMET("salt_crystal_helmet"),
        CHESTPLATE("salt_crystal_chestplate"),
        LEGGINGS("salt_crystal_leggings"),
        BOOTS("salt_crystal_boots");

        private final String modelName;

        Piece(String modelName) {
            this.modelName = modelName;
        }
    }
}
