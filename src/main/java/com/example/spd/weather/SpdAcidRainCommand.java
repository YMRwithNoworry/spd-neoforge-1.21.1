package com.example.spd.weather;

import com.example.spd.Spd;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 游戏内操控酸雨和雷涡：{@code /spd weather ...}。
 *
 * <ul>
 *   <li>{@code /spd weather}（= {@code status}）—— 现在下不下、还剩多久、距下次抽签多久（人人可用）；</li>
 *   <li>{@code /spd weather acidrain [秒]} —— 立刻开始，默认 300 秒，需要权限等级 2；</li>
 *   <li>{@code /spd weather storm [秒]} —— 生成移动雷涡，默认 120 秒，需要权限等级 2；</li>
 *   <li>{@code /spd weather clear} —— 立刻停，需要权限等级 2。</li>
 * </ul>
 *
 * <p>自然抽签是平均二十分钟一场（见 {@link SpdAcidRain}），但演出、截图、调试都需要"现在就来
 * 一场"，所以这条命令是必需的，而不是可有可无的调试入口。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdAcidRainCommand {

    /** 命令里默认的持续时长（秒）。 */
    private static final int DEFAULT_SECONDS = 300;

    private SpdAcidRainCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd")
                .then(Commands.literal("weather")
                        .executes(SpdAcidRainCommand::status)
                        .then(Commands.literal("status").executes(SpdAcidRainCommand::status))
                        .then(Commands.literal("acidrain")
                                .requires(source -> source.hasPermission(2))
                                .executes(ctx -> start(ctx, DEFAULT_SECONDS))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 3600))
                                        .executes(ctx -> start(ctx, IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("storm")
                                .requires(source -> source.hasPermission(2))
                                .executes(ctx -> storm(ctx, 120))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 3600))
                                        .executes(ctx -> storm(ctx, IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("clear")
                                .requires(source -> source.hasPermission(2))
                                .executes(SpdAcidRainCommand::clear))));
    }

    private static int storm(CommandContext<CommandSourceStack> ctx, int seconds) {
        var source = ctx.getSource();
        if (!StormDisaster.start(source.getLevel(), source.getPosition(), source.getRotation().y, seconds)) {
            source.sendFailure(Component.literal("请在主世界面向已加载的地形启动雷涡。"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("雷涡已开始（" + seconds + " 秒）"), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        if (StormDisaster.active()) {
            ctx.getSource().sendSuccess(() -> Component.literal("雷涡还剩 " + StormDisaster.secondsLeft() + " 秒"), false);
            return 1;
        }
        if (SpdAcidRain.isActive()) {
            int seconds = SpdAcidRain.remainingTicks() / 20;
            ctx.getSource().sendSuccess(
                    () -> Component.literal("酸雨：正在下（还剩 " + seconds / 60 + " 分 " + seconds % 60 + " 秒）"), false);
        } else {
            ctx.getSource().sendSuccess(
                    () -> Component.literal("酸雨：没在下（距下次抽签约 "
                            + SpdAcidRain.nextRollTicks() / 20 + " 秒）"), false);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("  累计 " + SpdAcidRain.totalEvents()
                        + " 场酸雨；/spd weather acidrain 或 storm [秒] 立刻来一场，/spd weather clear 停"), false);
        return 1;
    }

    private static int start(CommandContext<CommandSourceStack> ctx, int seconds) {
        MinecraftServer server = ctx.getSource().getServer();
        SpdAcidRain.forceStart(server, seconds * 20);
        ctx.getSource().sendSuccess(
                () -> Component.literal("酸雨已开始（" + seconds + " 秒）"), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (StormDisaster.active()) {
            StormDisaster.stop(server);
            ctx.getSource().sendSuccess(() -> Component.literal("雷涡已停止"), true);
            return 1;
        }
        if (!SpdAcidRain.isActive()) {
            ctx.getSource().sendSuccess(() -> Component.literal("当前没有酸雨或雷涡"), false);
            return 0;
        }
        SpdAcidRain.stop(server, "命令停止");
        ctx.getSource().sendSuccess(() -> Component.literal("酸雨已停止"), true);
        return 1;
    }
}
