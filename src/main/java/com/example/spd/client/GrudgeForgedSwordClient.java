package com.example.spd.client;

import com.example.spd.Spd;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Registers the charge predicate used by the grudge sword's blood-red outline. */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GrudgeForgedSwordClient {
    private static final ResourceLocation CHARGED_PROPERTY =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "charged");
    private static final int REQUIRED_CHARGE_TICKS = 30;

    private GrudgeForgedSwordClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(
                Spd.GRUDGE_FORGED_SWORD.get(),
                CHARGED_PROPERTY,
                (stack, level, entity, seed) -> entity != null
                        && entity.isUsingItem()
                        && entity.getUseItem() == stack
                        && entity.getTicksUsingItem() >= REQUIRED_CHARGE_TICKS
                        ? 1.0F
                        : 0.0F));
    }
}
