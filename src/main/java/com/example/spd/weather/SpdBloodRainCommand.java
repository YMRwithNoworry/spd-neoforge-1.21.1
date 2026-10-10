package com.example.spd.weather;

import com.example.spd.Spd;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.RegisterCommandsEvent;

/**
 * 游戏内操控血雨：{@code /spd weather ...}。
 *
 * <ul>
 *   <li>{@code /spd weather}（= {@code status}）—— 现在下不下、还剩多久、距下次抽签多久（人人可用）；</li>
 *   <li>{@code /spd weather bloodrain [秒]} —— 立刻开始，默认 300 秒，需要权限等级 2；</li>
 *   <li>{@code /spd weather clear} —— 立刻停，需要权限等级 2。</li>
 * </ul>
 *
 * <p>自然抽签是平均二十分钟一场（见 {@link SpdBloodRain}），但演出、截图、调试都需要"现在就来
 * 一场"，所以这条命令是必需的，而不是可有可无的调试入口。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdBloodRainCommand {

    /** 命令里默认的持续时长（秒）。 */
    private static final int DEFAULT_SECONDS = 300;

    private SpdBloodRainCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd")
                .then(Commands.literal("weather")
                        .executes(SpdBloodRainCommand::status)
                        .then(Commands.literal("status").executes(SpdBloodRainCommand::status))
                        .then(Commands.literal("bloodrain")
                                .requires(source -> source.hasPermission(2))
                                .executes(ctx -> start(ctx, DEFAULT_SECONDS))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 3600))
                                        .executes(ctx -> start(ctx, IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("clear")
                                .requires(source -> source.hasPermission(2))
                                .executes(SpdBloodRainCommand::clear))));
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        if (SpdBloodRain.isActive()) {
            int seconds = SpdBloodRain.remainingTicks() / 20;
            ctx.getSource().sendSuccess(
                    () -> Component.literal("血雨：正在下（还剩 " + seconds / 60 + " 分 " + seconds % 60 + " 秒）"), false);
        } else {
            ctx.getSource().sendSuccess(
                    () -> Component.literal("血雨：没在下（距下次抽签约 "
                            + SpdBloodRain.nextRollTicks() / 20 + " 秒）"), false);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("  累计 " + SpdBloodRain.totalEvents()
                        + " 场；/spd weather bloodrain [秒] 立刻来一场，/spd weather clear 停"), false);
        return 1;
    }

    private static int start(CommandContext<CommandSourceStack> ctx, int seconds) {
        MinecraftServer server = ctx.getSource().getServer();
        SpdBloodRain.forceStart(server, seconds * 20);
        ctx.getSource().sendSuccess(
                () -> Component.literal("血雨已开始（" + seconds + " 秒）"), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (!SpdBloodRain.isActive()) {
            ctx.getSource().sendSuccess(() -> Component.literal("血雨本来就没在下"), false);
            return 0;
        }
        SpdBloodRain.stop(server, "命令停止");
        ctx.getSource().sendSuccess(() -> Component.literal("血雨已停止"), true);
        return 1;
    }
}
