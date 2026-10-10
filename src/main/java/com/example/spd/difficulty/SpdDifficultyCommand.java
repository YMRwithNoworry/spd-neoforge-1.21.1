package com.example.spd.difficulty;

import com.example.spd.Spd;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.RegisterCommandsEvent;

/**
 * 游戏内改难度：{@code /spd difficulty ...}。
 *
 * <ul>
 *   <li>{@code /spd difficulty}（= {@code get}）—— 看当前档位与它的全部数值（人人可用）；</li>
 *   <li>{@code /spd difficulty list} —— 列出五档，一档一行；</li>
 *   <li>{@code /spd difficulty set <档位>} —— 改档，需要权限等级 2（= 单人开作弊 / 服务器 OP）。
 *       档位可以写 id（{@code normal}）也可以写中文名（{@code 普通}），大小写不敏感。</li>
 * </ul>
 *
 * <p>和其它 {@code /spd} 子命令一样挂在同一个 {@code spd} 字面量下 —— Brigadier 会把两次
 * {@code register} 的同一个 literal 合并成一棵命令树，所以本类和 {@code SpdVfxCommand} 各注册各的。</p>
 *
 * <p>改档只在<b>服务端</b>生效并写进存档：难度是按世界存的，客户端不需要同步（它要的信息全在
 * 服务端发回来的这几行回执里）。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdDifficultyCommand {

    private SpdDifficultyCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd")
                .then(Commands.literal("difficulty")
                        .executes(SpdDifficultyCommand::show)
                        .then(Commands.literal("get").executes(SpdDifficultyCommand::show))
                        .then(Commands.literal("list").executes(SpdDifficultyCommand::list))
                        .then(Commands.literal("set")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.argument("value", StringArgumentType.greedyString())
                                        .suggests((ctx, builder) -> {
                                            for (SpdDifficulty difficulty : SpdDifficulty.values()) {
                                                builder.suggest(difficulty.id());
                                                builder.suggest(difficulty.chineseName());
                                            }
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> set(ctx, StringArgumentType.getString(ctx, "value")))))));
    }

    /** 显示当前档位。 */
    private static int show(CommandContext<CommandSourceStack> ctx) {
        SpdDifficulty difficulty = SpdDifficultyState.current();
        ctx.getSource().sendSuccess(
                () -> Component.literal("当前 SPD 难度：" + difficulty.chineseName()
                        + "（" + difficulty.id() + "）"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  " + format(difficulty)), false);
        ctx.getSource().sendSuccess(
                () -> Component.literal("  用 /spd difficulty list 看全部档位，"
                        + "/spd difficulty set <档位> 改档"), false);
        return 1;
    }

    /** 列出全部档位，当前档位前面打勾。 */
    private static int list(CommandContext<CommandSourceStack> ctx) {
        SpdDifficulty current = SpdDifficultyState.current();
        ctx.getSource().sendSuccess(
                () -> Component.literal("SPD 难度（共 " + SpdDifficulty.values().length + " 档）："), false);
        for (SpdDifficulty difficulty : SpdDifficulty.values()) {
            String mark = difficulty == current ? "▶ " : "  ";
            ctx.getSource().sendSuccess(
                    () -> Component.literal(mark + format(difficulty)), false);
        }
        return SpdDifficulty.values().length;
    }

    /** 改档：写盘 + 换算已加载怪物的属性 + 广播。 */
    private static int set(CommandContext<CommandSourceStack> ctx, String raw) {
        SpdDifficulty difficulty = SpdDifficulty.byId(raw);
        if (difficulty == null) {
            ctx.getSource().sendFailure(
                    Component.literal("未知难度：" + raw.trim() + "（用 /spd difficulty list 查看可用档位）"));
            return 0;
        }
        MinecraftServer server = ctx.getSource().getServer();
        ServerLevel overworld = server.overworld();
        boolean changed = SpdDifficultyState.set(overworld, difficulty);
        // 已经刷出来的怪也要跟着变，否则「改完难度还得等它们重新加载区块」。
        SpdDifficultyEvents.rescaleLoadedMobs(server);

        Component message = Component.literal("SPD 难度已设为：" + difficulty.chineseName()
                + (changed ? " —— " + numbers(difficulty) : "（本来就是这一档）"));
        // 执行者拿命令回执（控制台执行时也会打进日志）；其余玩家收一份公告。
        // 刻意不用 sendSuccess(..., true) + broadcastSystemMessage 的组合，那样 OP 会收到两遍。
        ctx.getSource().sendSuccess(() -> message, false);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player != ctx.getSource().getEntity()) {
                player.sendSystemMessage(message);
            }
        }
        Spd.LOGGER.info("[spd] 难度被 {} 改为 {}({})", ctx.getSource().getTextName(), difficulty.chineseName(), difficulty.id());
        return 1;
    }

    /** 一行数值总览（带档位名），给 {@code list} 用。 */
    private static String format(SpdDifficulty difficulty) {
        return difficulty.chineseName() + "（" + difficulty.id() + "）  " + numbers(difficulty);
    }

    /** 五个消费点的数值，不带名字（带名字的版本见 {@link #format}）。 */
    private static String numbers(SpdDifficulty difficulty) {
        return "生命 ×" + trim(difficulty.mobHealthMultiplier())
                + "  攻击 ×" + trim(difficulty.mobDamageMultiplier())
                + "  生成 ×" + trim(difficulty.spawnRateMultiplier())
                + "  转化上限 " + (difficulty.conversionEnabled() ? String.valueOf(difficulty.nearbyConversionCap()) : "关")
                + "  融合 " + Math.round(difficulty.crawlerFusionChance() * 100.0F) + "% / "
                + difficulty.crawlerFusionsToEvolve() + " 次进化"
                + "  对视 " + trim(difficulty.gazeExecuteTicks() / 20.0D) + " 秒";
    }

    /**
     * 倍率去掉多余的小数尾巴：1.0 → {@code 1}，1.4 → {@code 1.4}，0.4f 转 double 出来的
     * {@code 0.4000000059604645} → {@code 0.4}。
     */
    private static String trim(double value) {
        double rounded = Math.round(value * 100.0D) / 100.0D;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }
}
