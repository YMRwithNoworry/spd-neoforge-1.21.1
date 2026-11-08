package com.example.spd.fog;

import com.example.spd.Spd;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Server command for forcing the fog effect at the command player's location. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class FogCommand {
    private FogCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd")
                .then(Commands.literal("fog")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("summon").executes(FogCommand::summon))));
    }

    private static int summon(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        FogZoneEvents.summonFog(player);
        context.getSource().sendSuccess(() -> Component.literal("已在你所在区块召唤迷雾。"), false);
        return 1;
    }
}
