package com.example.spd.client;

import com.example.spd.Spd;
import net.minecraft.client.color.item.ItemColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdItemColors {
    private static final ItemColor UNDYED = (stack, tintIndex) -> -1;

    private SpdItemColors() {
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? 0xFF181922 : 0xFFE6B253, Spd.PATROL_SPAWN_EGG.get());
        event.register(UNDYED, Spd.MOLD_ZOMBIE_SPAWN_EGG.get());
        event.register(UNDYED, Spd.ABYSSAL_ERODED_SILVERFISH_SPAWN_EGG.get());
        event.register(UNDYED, Spd.ABYSSAL_DROWNED_SPAWN_EGG.get());
        event.register(UNDYED, Spd.AWAKENED_GRIEVEWRAITH_SPAWN_EGG.get());
        event.register(UNDYED, Spd.CRIMSON_RIPPER_SPAWN_EGG.get());
        event.register(UNDYED, Spd.GRIEVEWRAITH_SPAWN_EGG.get());
        event.register(UNDYED, Spd.GRUDGE_REMAINS_CRAWLER_SPAWN_EGG.get());
        event.register(UNDYED, Spd.MOLD_HUSK_SPAWN_EGG.get());
    }
}
