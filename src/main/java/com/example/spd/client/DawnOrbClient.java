package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.item.DawnOrbItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DawnOrbClient {
    private static final ResourceLocation DEPLETED_PROPERTY =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "depleted");

    private DawnOrbClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(
                Spd.DAWN_ORB.get(), DEPLETED_PROPERTY,
                (stack, level, entity, seed) -> DawnOrbItem.texturePredicate(stack)));
    }
}
