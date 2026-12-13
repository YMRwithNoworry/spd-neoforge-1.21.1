package com.example.spd.client.renderer;

import com.example.spd.client.model.LiquidStorageTankModel;
import com.example.spd.block.entity.LiquidStorageTankBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class LiquidStorageTankRenderer extends GeoBlockRenderer<LiquidStorageTankBlockEntity> {
    public LiquidStorageTankRenderer(BlockEntityRendererProvider.Context context) {
        super(new LiquidStorageTankModel());
    }
}
