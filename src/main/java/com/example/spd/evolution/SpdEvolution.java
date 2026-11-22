package com.example.spd.evolution;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import java.util.Locale;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdEvolution {
    private static final ResourceLocation HEALTH_ID = id("evolution_health");
    private static final ResourceLocation DAMAGE_ID = id("evolution_damage");
    private static final ResourceLocation FOLLOW_ID = id("evolution_follow_range");

    private SpdEvolution() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, path);
    }

    public static double preySearchLimit(Mob mob) {
        return mob.level() instanceof ServerLevel level
                ? SpdEvolutionData.get(level.getServer()).stage().preyRange
                : SpdEvolutionStage.DORMANT.preyRange;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        // Difficulty sets the initial health before evolution adds its own modifier.
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob
                && mob.isAlive() && SpdPrey.isSpdEntity(mob)) {
            var stage = SpdEvolutionData.get(level.getServer()).stage();
            apply(mob, stage, !event.loadedFromDisk());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var data = SpdEvolutionData.get(server);
        if (!data.takeStageChange()) {
            return;
        }
        var stage = data.stage();
        // Batch the update after combat, including nested damage such as Newborn's shared damage.
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && mob.isAlive() && SpdPrey.isSpdEntity(mob)) {
                    apply(mob, stage, true);
                }
            }
        }
        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("spd.evolution.advanced", stage.displayName()), false);
    }

    private static void apply(Mob mob, SpdEvolutionStage stage, boolean preserveHealthRatio) {
        float health = mob.getHealth();
        float oldMaxHealth = mob.getMaxHealth();
        setModifier(mob, Attributes.MAX_HEALTH, HEALTH_ID, stage.healthBonus);
        setModifier(mob, Attributes.ATTACK_DAMAGE, DAMAGE_ID, stage.damageBonus);
        setModifier(mob, Attributes.FOLLOW_RANGE, FOLLOW_ID, stage.followBonus);
        float maxHealth = mob.getMaxHealth();
        if (maxHealth != oldMaxHealth) {
            mob.setHealth(preserveHealthRatio ? health / oldMaxHealth * maxHealth : Math.min(health, maxHealth));
        }

        if (stage.followBonus != 0) {
            // Vanilla caches this range when the goal is constructed, before modifiers are loaded.
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            for (var wrapped : mob.targetSelector.getAvailableGoals()) {
                if (wrapped.getGoal() instanceof NearestAttackableTargetGoal<?> goal) {
                    goal.targetConditions.range(range);
                }
            }
        }
    }

    private static void setModifier(Mob mob, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (existing != null) {
            if (existing.amount() == amount) {
                return;
            }
            instance.removeModifier(id);
        }
        if (amount != 0) {
            // Persist the health limit so vanilla can read the saved health before the join event.
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spd").then(Commands.literal("evolution").executes(ctx -> {
            var data = SpdEvolutionData.get(ctx.getSource().getServer());
            var stage = data.stage();
            var next = stage.next();
            String pain = String.format(Locale.ROOT, "%.2f", data.pain());
            ctx.getSource().sendSuccess(() -> next == null
                    ? Component.translatable("spd.evolution.status.max", pain, stage.displayName())
                    : Component.translatable("spd.evolution.status.next", pain, stage.displayName(),
                            next.displayName(), next.threshold), false);
            return 1;
        })));
    }
}
