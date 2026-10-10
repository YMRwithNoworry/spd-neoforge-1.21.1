package com.example.spd.client;

import com.example.spd.Spd;
import net.minecraft.client.color.item.ItemColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdItemColors {
    private static final ItemColor UNDYED = (stack, tintIndex) -> -1;

    private SpdItemColors() {
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(UNDYED, Spd.MOLD_ZOMBIE_SPAWN_EGG.get());
        event.register(UNDYED, Spd.ABYSSAL_ERODED_SILVERFISH_SPAWN_EGG.get());
    }
}
