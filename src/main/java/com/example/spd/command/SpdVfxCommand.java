package com.example.spd.command;

import com.example.spd.Spd;
import com.example.spd.client.vfx.VfxLayerConfig;
import com.example.spd.network.SkillVfxBroadcaster;
import com.example.spd.network.SkillVfxConfig;
import com.example.spd.network.SkillVfxPayload;
import com.example.spd.vfx.SpdVfxSkills;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 开发者测试入口：{@code /spd vfx ...}。
 *
 * <p>每个技能都应该能独立测试，这是验收要求的一部分。这个命令提供：</p>
 * <ul>
 *   <li>{@code /spd vfx list} —— 列出所有技能 id 与四段演出（预兆/蓄力/爆发/残留）是否齐全。</li>
 *   <li>{@code /spd vfx play <skill> [power]} —— 在自己身上放一次技能（走完整的服务端广播 → 客户端播放链路）。</li>
 *   <li>{@code /spd vfx playAt <skill> <x> <y> <z> [power]} —— 在指定世界坐标放一次。</li>
 *   <li>{@code /spd vfx layers [列表]} —— 查看/设置客户端特效分层（粒子 / 拖尾 / 光束 / 力场 / 后处理），
 *       用于分层排查“哪一层出了问题”。</li>
 *   <li>{@code /spd vfx intensity <0～2>} —— 全局强度倍率（低性能环境降级用）。</li>
 *   <li>{@code /spd vfx debug <on|off>} —— 客户端特效调试日志。</li>
 *   <li>{@code /spd vfx broadcast <on|off>} —— 服务端是否广播技能事件。</li>
 *   <li>{@code /spd vfx stop <skill>} —— 结束某个技能的常驻特效（恨意领域/日蚀这类）。</li>
 * </ul>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdVfxCommand {

    private SpdVfxCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd")
                .then(Commands.literal("vfx")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("list").executes(SpdVfxCommand::list))
                        .then(Commands.literal("play")
                                .then(Commands.argument("skill", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            SpdVfxSkills.ids().forEach(builder::suggest);
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> play(ctx, 1.0F))
                                        .then(Commands.argument("power", FloatArgumentType.floatArg(0.05F, 2.0F))
                                                .executes(ctx -> play(ctx, FloatArgumentType.getFloat(ctx, "power"))))))
                        .then(Commands.literal("playAt")
                                .then(Commands.argument("skill", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            SpdVfxSkills.ids().forEach(builder::suggest);
                                            return builder.buildFuture();
                                        })
                                        .then(Commands.argument("x", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("y", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                        .then(Commands.argument("z", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg())
                                                                .executes(SpdVfxCommand::playAt))))))
                        .then(Commands.literal("stop")
                                .then(Commands.argument("skill", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            SpdVfxSkills.ids().forEach(builder::suggest);
                                            return builder.buildFuture();
                                        })
                                        .executes(SpdVfxCommand::stop)))
                        .then(Commands.literal("layers")
                                .executes(SpdVfxCommand::showLayers)
                                .then(Commands.argument("value", StringArgumentType.greedyString())
                                        .executes(SpdVfxCommand::setLayers)))
                        .then(Commands.literal("intensity")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0.0F, 2.0F))
                                        .executes(SpdVfxCommand::setIntensity)))
                        .then(Commands.literal("debug")
                                .then(Commands.literal("on").executes(ctx -> setDebug(ctx, true)))
                                .then(Commands.literal("off").executes(ctx -> setDebug(ctx, false))))
                        .then(Commands.literal("broadcast")
                                .then(Commands.literal("on").executes(ctx -> setBroadcast(ctx, true)))
                                .then(Commands.literal("off").executes(ctx -> setBroadcast(ctx, false))))));
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        List<com.example.spd.client.vfx.VfxSkill> skills = SpdVfxSkills.all();
        ctx.getSource().sendSuccess(() -> Component.literal("SPD 技能特效（" + skills.size() + " 个）："), false);
        for (com.example.spd.client.vfx.VfxSkill skill : skills) {
            StringBuilder phases = new StringBuilder();
            for (com.example.spd.client.vfx.VfxSkill.Phase phase : com.example.spd.client.vfx.VfxSkill.Phase.values()) {
                phases.append(skill.hasPhase(phase) ? phase.name().charAt(0) : '-');
            }
            ctx.getSource().sendSuccess(
                    () -> Component.literal("  " + skill.id() + "  " + skill.displayName()
                            + "  " + skill.durationTicks() + "t  段[" + phases + "]  " + skill.cues().size() + " 条"),
                    false);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("段位顺序 = 预兆 O / 蓄力 C / 爆发 B / 残留 R；'-' 表示该段省略"), false);
        return skills.size();
    }

    private static int play(CommandContext<CommandSourceStack> ctx, float power) {
        String id = StringArgumentType.getString(ctx, "skill");
        if (SpdVfxSkills.get(id) == null) {
            ctx.getSource().sendFailure(Component.literal("未知技能：" + id + "（用 /spd vfx list 查看）"));
            return 0;
        }
        Entity caster = ctx.getSource().getEntity();
        Vec3 origin = caster != null ? caster.position().add(0, 1, 0) : ctx.getSource().getPosition();
        Vec3 dir = caster != null ? SkillVfxBroadcaster.facingOf(caster) : new Vec3(0, 0, 1);
        Vec3 target = origin.add(dir.scale(8.0));
        long seed = SkillVfxPayload.seedFrom(caster != null ? caster.getUUID() : java.util.UUID.randomUUID(), 1L);
        SkillVfxBroadcaster.broadcast(caster, id, origin, dir, target, power, seed, false);
        ctx.getSource().sendSuccess(
                () -> Component.literal("已释放技能特效 " + id + "（power=" + power + "）"), true);
        return 1;
    }

    private static int playAt(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "skill");
        if (SpdVfxSkills.get(id) == null) {
            ctx.getSource().sendFailure(Component.literal("未知技能：" + id));
            return 0;
        }
        double x = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "x");
        double y = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "y");
        double z = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "z");
        Vec3 origin = new Vec3(x, y, z);
        Entity caster = ctx.getSource().getEntity();
        ServerLevel level = ctx.getSource().getLevel();
        Vec3 dir = caster != null ? SkillVfxBroadcaster.facingOf(caster) : new Vec3(0, 0, 1);
        // playAt 需要一个世界上下文来发广播包，这里用玩家附近的一个“虚拟施法者”不行，
        // 所以直接对命令来源附近的玩家广播半径内的坐标。
        SkillVfxBroadcaster.broadcastAt(level, caster, id, origin, dir, origin.add(dir.scale(8.0)), 1.0F,
                SkillVfxPayload.seedFrom(caster != null ? caster.getUUID() : java.util.UUID.randomUUID(), 7L), false);
        ctx.getSource().sendSuccess(() -> Component.literal("已在 " + origin + " 释放 " + id), true);
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "skill");
        Entity caster = ctx.getSource().getEntity();
        if (caster == null) {
            ctx.getSource().sendFailure(Component.literal("需要由玩家执行"));
            return 0;
        }
        SkillVfxBroadcaster.broadcastAt(ctx.getSource().getLevel(), caster, id, caster.position(),
                SkillVfxBroadcaster.facingOf(caster), caster.position(), 1.0F, 0L, true);
        ctx.getSource().sendSuccess(() -> Component.literal("已结束 " + id + " 的常驻特效"), true);
        return 1;
    }

    private static int showLayers(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(
                () -> Component.literal("客户端特效层：" + VfxLayerConfig.describe()
                        + "（强度 " + VfxLayerConfig.intensity() + "）"), false);
        return 1;
    }

    private static int setLayers(CommandContext<CommandSourceStack> ctx) {
        String value = StringArgumentType.getString(ctx, "value");
        VfxLayerConfig.setMask(VfxLayerConfig.parse(value));
        ctx.getSource().sendSuccess(
                () -> Component.literal("客户端特效层已设为：" + VfxLayerConfig.describe()), true);
        return 1;
    }

    private static int setIntensity(CommandContext<CommandSourceStack> ctx) {
        float value = FloatArgumentType.getFloat(ctx, "value");
        VfxLayerConfig.setIntensity(value);
        ctx.getSource().sendSuccess(() -> Component.literal("特效强度已设为 " + VfxLayerConfig.intensity()), true);
        return 1;
    }

    private static int setDebug(CommandContext<CommandSourceStack> ctx, boolean value) {
        VfxLayerConfig.setDebugLog(value);
        SkillVfxConfig.setDebugLog(value);
        ctx.getSource().sendSuccess(() -> Component.literal("特效调试日志：" + (value ? "开" : "关")), true);
        return 1;
    }

    private static int setBroadcast(CommandContext<CommandSourceStack> ctx, boolean value) {
        SkillVfxConfig.setBroadcast(value);
        ctx.getSource().sendSuccess(() -> Component.literal("技能事件广播：" + (value ? "开" : "关")), true);
        return 1;
    }
}
