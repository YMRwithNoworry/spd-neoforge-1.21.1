package com.example.spd.entity.gaze;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

final class GazeBars {
    // 怨念层数是每位观察者自己的，不能共用一个标题。
    private final Map<ServerPlayer, ServerBossEvent> bars = new HashMap<>();

    int size() { return bars.size(); }
    void close() {
        bars.values().forEach(ServerBossEvent::removeAllPlayers);
        bars.clear();
    }

    void update(ForgingGazeEntity boss, List<ServerPlayer> players) {
        bars.entrySet().removeIf(entry -> {
            if (players.contains(entry.getKey())) return false;
            entry.getValue().removeAllPlayers();
            return true;
        });
        var color = switch (boss.phase()) {
            case FORGING -> BossEvent.BossBarColor.YELLOW;
            case PRESSURE -> BossEvent.BossBarColor.PURPLE;
            case DESPAIR -> BossEvent.BossBarColor.RED;
        };
        var action = boss.action();
        String label = action.name().toLowerCase(Locale.ROOT);
        if (boss.exposed()) label = "exposed";
        else if (action == ForgingGazeEntity.Action.IDLE && boss.combat.scanning()) label = "scan";
        else if (boss.overloaded() && action == ForgingGazeEntity.Action.IDLE) label = "overload";
        int left = action.windup - boss.elapsed();
        if (action == ForgingGazeEntity.Action.TRIPLE && left < 0) left += left >= -22 ? 22 : 44;
        var hint = Component.translatable("spd.gaze." + label);
        if (left > 0 && !boss.exposed()) hint.append(" " + (left + 19) / 20);
        for (ServerPlayer player : players) {
            var title = Component.translatable("spd.gaze.bar", boss.getDisplayName(),
                    GazeResentment.stacks(player), boss.crystalCount(), hint);
            var bar = bars.computeIfAbsent(player, p -> {
                var created = new ServerBossEvent(title, color, BossEvent.BossBarOverlay.PROGRESS);
                created.addPlayer(p);
                return created;
            });
            bar.setColor(color);
            bar.setName(title);
            bar.setProgress(boss.getHealth() / boss.getMaxHealth());
        }
    }
}
