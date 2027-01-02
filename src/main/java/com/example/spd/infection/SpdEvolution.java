package com.example.spd.infection;

import com.example.spd.Spd;
import com.example.spd.entity.CloningChamber;
import com.example.spd.entity.ai.SpdPrey;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdEvolution {
    private record Stage(int threshold, String name) {}
    private static final int BONUS_PERCENT_PER_STAGE = 20;
    private static final List<Stage> STAGES = List.of(
            new Stage(0, "深土沉眠"),
            new Stage(50, "初骸低语"),
            new Stage(200, "血脉相连"),
            new Stage(500, "群巢共鸣"),
            new Stage(1000, "黑潮越境"),
            new Stage(3000, "万骸加冕"),
            new Stage(9000, "长夜永生"));
    private static final ResourceLocation BONUS = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "world_evolution");
    private static final List<Holder<Attribute>> STATS =
            List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MOVEMENT_SPEED);

    // Include entities in loaded chunks that are not yet visible to ServerLevel#getAllEntities.
    private static final Set<Mob> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private SpdEvolution() {}

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Mob mob) LOADED.remove(mob);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        LOADED.clear();
    }

    private static int stage(long points) {
        int index = 0;
        while (index + 1 < STAGES.size() && points >= STAGES.get(index + 1).threshold()) index++;
        return index;
    }

    private static Component status(long points) {
        int index = stage(points);
        String next = index + 1 == STAGES.size() ? "已达最高阶段"
                : "距「" + STAGES.get(index + 1).name() + "」还需 " + (STAGES.get(index + 1).threshold() - points) + " 点";
        return Component.literal("SPD 演化 · 第 " + index + " 阶「" + STAGES.get(index).name()
                + "」  " + points + " 点  |  生命、攻击、防御、移速 +" + index * BONUS_PERCENT_PER_STAGE + "%  |  " + next);
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spd").then(Commands.literal("evolution")
                .executes(context -> {
                    var source = context.getSource();
                    var data = WorldInfectionData.get(source.getLevel());
                    source.sendSuccess(() -> status(data.evolutionPoints()), false);
                    return 1;
                })));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.isCanceled()) return;
        Entity killer = event.getSource().getEntity();
        if (killer == null) killer = event.getSource().getDirectEntity();
        if (killer instanceof Projectile projectile) killer = projectile.getOwner();
        if (killer == null) killer = victim.getKillCredit();

        int earned = !(victim instanceof CloningChamber) && SpdPrey.isSpdEntity(victim) ? 1 : 0;
        if (killer instanceof LivingEntity && killer != victim && SpdPrey.isSpdEntity(killer)) earned += 5;
        if (earned == 0) return;

        var data = WorldInfectionData.get(level);
        int before = stage(data.evolutionPoints());
        data.addEvolutionPoints(earned);
        int current = stage(data.evolutionPoints());
        if (current == before) return;

        var server = level.getServer();
        for (var mob : LOADED) {
            if (mob.isAlive() && mob.getServer() == server) apply(mob, current);
        }
        server.getPlayerList().broadcastSystemMessage(status(data.evolutionPoints()), false);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob
                && !(mob instanceof CloningChamber) && SpdPrey.isSpdEntity(mob)) {
            LOADED.add(mob);
            apply(mob, stage(WorldInfectionData.get(level).evolutionPoints()));
        }
    }

    private static void apply(Mob mob, int stage) {
        float oldMax = mob.getMaxHealth();
        double amount = stage * BONUS_PERCENT_PER_STAGE / 100.0;
        for (var stat : STATS) {
            var instance = mob.getAttribute(stat);
            if (instance == null) continue;
            var previous = instance.getModifier(BONUS);
            if (previous != null && previous.amount() == amount) continue;
            if (previous != null) instance.removeModifier(BONUS);
            if (stage == 0) continue;
            var modifier = new AttributeModifier(BONUS, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            // Vanilla reads health before the join event and clamps it to the saved maximum.
            if (stat == Attributes.MAX_HEALTH) instance.addPermanentModifier(modifier);
            else instance.addTransientModifier(modifier);
        }
        if (oldMax > 0 && oldMax != mob.getMaxHealth()) {
            mob.setHealth(mob.getHealth() / oldMax * mob.getMaxHealth());
        }
    }

    // Fixed attacks and the arena boss's uncapped health bypass vanilla attribute calculations.
    public static double multiplier(LivingEntity mob) {
        var modifier = mob.getAttribute(Attributes.MAX_HEALTH).getModifier(BONUS);
        return modifier == null ? 1 : 1 + modifier.amount();
    }
}
