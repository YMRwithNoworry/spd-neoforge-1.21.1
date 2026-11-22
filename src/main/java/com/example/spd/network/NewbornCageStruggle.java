package com.example.spd.network;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornCageEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public record NewbornCageStruggle(int cageId) implements CustomPacketPayload {
    public static final Type<NewbornCageStruggle> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_cage_struggle"));
    public static final StreamCodec<ByteBuf, NewbornCageStruggle> CODEC =
            ByteBufCodecs.VAR_INT.map(NewbornCageStruggle::new, NewbornCageStruggle::cageId);

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(payload.cageId()) instanceof NewbornCageEntity cage) {
                cage.struggle(player);
            }
        });
    }

    @Override
    public Type<NewbornCageStruggle> type() {
        return TYPE;
    }
}
