package com.example.spd.network;

import com.example.spd.Spd;
import com.example.spd.block.GeneratorCarry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record PlaceGenerator() implements CustomPacketPayload {
    private static final Type<PlaceGenerator> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "place_generator"));
    public static final PlaceGenerator REQUEST = new PlaceGenerator();

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, StreamCodec.<RegistryFriendlyByteBuf, PlaceGenerator>unit(REQUEST),
                (packet, context) -> {
                    if (context.player() instanceof ServerPlayer player) GeneratorCarry.putDown(player);
                });
    }

    @Override
    public Type<PlaceGenerator> type() {
        return TYPE;
    }
}
