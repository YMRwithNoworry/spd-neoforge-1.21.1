package com.example.spd.client.renderer;

import com.example.spd.client.model.AbyssalDrownedModel;
import com.example.spd.entity.AbyssalDrownedEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class AbyssalDrownedRenderer extends GeoEntityRenderer<AbyssalDrownedEntity> {
    public AbyssalDrownedRenderer(EntityRendererProvider.Context context) {
        super(context, new AbyssalDrownedModel());
        this.shadowRadius = 0.5F;
    }
}
