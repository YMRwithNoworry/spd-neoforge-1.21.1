package com.example.spd.client.renderer;

import com.example.spd.client.model.AbyssalDrownedModel;
import com.example.spd.entity.AbyssalDrownedEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class AbyssalDrownedRenderer extends DisguisableMobRenderer<AbyssalDrownedEntity> {
    public AbyssalDrownedRenderer(EntityRendererProvider.Context context) {
        super(context, new AbyssalDrownedModel(), 0.5F);
    }
}
