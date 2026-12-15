package com.example.spd.infection;

import com.example.spd.Spd;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Read-only player-facing status for the persistent infection campaign. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class InfectionCommands {
    private InfectionCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd").then(Commands.literal("infection")
                .executes(context -> show(context.getSource()))
                .then(Commands.literal("status").executes(context -> show(context.getSource())))));
    }

    private static int show(CommandSourceStack source) {
        WorldInfectionData data = WorldInfectionData.get(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal("世界感染阶段：" + data.stage().displayName().getString()), false);
        source.sendSuccess(() -> Component.literal("已调查区域：" + data.surveyedSiteCount()
                + "；活跃节点：" + data.activeNodeCount()), false);
        source.sendSuccess(() -> Component.literal("阶段证据：转化 " + yes(data, InfectionEvidence.FIRST_CONVERSION)
                + " / 冲突 " + yes(data, InfectionEvidence.CONFLICT_WITNESSED)
                + " / 回声样本 " + yes(data, InfectionEvidence.ECHO_SAMPLE)
                + " / 迁徙 " + yes(data, InfectionEvidence.MIGRATION_TRACED)), false);
        source.sendSuccess(() -> Component.literal("下一阶段条件：" + nextRequirement(data)), false);
        source.sendSuccess(() -> Component.literal("终局路线：击败 " + yes(data, InfectionEvidence.FINAL_DEFEATED)
                + " / 净化稳定 " + yes(data, InfectionEvidence.FINAL_STABILIZED)), false);
        return 1;
    }

    private static String nextRequirement(WorldInfectionData data) {
        return switch (data.stage()) {
            case SILENT_DEPOSIT -> "用共鸣探针调查两个区域，并见证一次感染转化";
            case IRON_WHISPERS -> "记录一次感染冲突，并用共鸣探针采集回声样本";
            case GRUDGE_RESONANCE -> "在相邻区域内放置至少两个共鸣节点，等待节点脉冲或用共鸣探针调查连通区域";
            case LIQUID_MIGRATION -> "调查两种感染群系，并维持三个活跃共鸣节点形成巢网";
            case BLACKTIDE_NEST -> "封控一个节点，然后手持怨火核心对节点使用共鸣探针启动终局";
            case INVERSE_CATASTROPHE -> "终局已启动";
        };
    }

    private static String yes(WorldInfectionData data, InfectionEvidence evidence) {
        return data.hasEvidence(evidence) ? "已记录" : "未记录";
    }
}
