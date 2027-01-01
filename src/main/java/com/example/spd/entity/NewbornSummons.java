package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.DreamerCombat;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Tracks one wave of temporary allies and the damage it takes for Newborn. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class NewbornSummons {
    private static final String OWNER = "SpdNewbornSummoner";
    private static final String PROTECTED_PLAYER = "SpdNewbornProtectedPlayer";
    private static final int SUMMON_INTERVAL = 30 * 20;
    private static final int WAVE_LIFETIME = 5 * 60 * 20;
    private static final int BUFF_DURATION = 30 * 60 * 20;
    private static final float SHARED_DAMAGE = 0.8F;
    private static final float HEALTH_RETURN = 0.9F;
    private static final ResourceKey<DamageType> SHARED_DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_shared_damage"));

    private final NewbornEntity owner;
    private final List<Mob> wave = new ArrayList<>(6);
    private long expiresAt;
    private int summonCharge;

    NewbornSummons(NewbornEntity owner) {
        this.owner = owner;
    }

    void tick(ServerLevel level, LivingEntity target) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            clear();
            return;
        }
        if (!wave.isEmpty()) {
            wave.removeIf(mob -> {
                if (isSurviving(mob)) {
                    return false;
                }
                removeAlly(level, mob);
                return true;
            });
            if (wave.isEmpty()) {
                owner.setShowingSouls(false);
                removeAllyTeam(level);
            } else if (level.getGameTime() >= expiresAt) {
                expire(level);
            }
            return;
        }
        if (target != null && ++summonCharge >= SUMMON_INTERVAL) {
            boolean cast = summon(level, target);
            summonCharge = cast ? 0 : SUMMON_INTERVAL - 20;
        }
    }

    private boolean summon(ServerLevel level, LivingEntity target) {
        // Use the combat mobs that work on land; exclude disabled mobs and encounter bosses.
        List<EntityType<? extends Mob>> pool = List.of(Spd.MOLD_ZOMBIE.get(), Spd.MOLD_HUSK.get(),
                Spd.ABYSSAL_DROWNED.get(), Spd.GRUDGE_GUARDIAN.get(), Spd.GRIEVEWRAITH.get(), Spd.CRIMSON_RIPPER.get());
        int count = 5 + owner.getRandom().nextInt(2);
        double angle = owner.getRandom().nextDouble() * Math.PI * 2;
        Vec3 center = owner.position();
        expiresAt = level.getGameTime() + WAVE_LIFETIME;
        for (int slot = 0; slot < count; slot++) {
            Mob mob = pool.get(owner.getRandom().nextInt(pool.size())).create(level);
            if (mob == null) {
                continue;
            }
            for (int attempt = 0; attempt < 16; attempt++) {
                double direction = angle + (double) slot / count * Math.PI * 2 + attempt * 0.4;
                double radius = 2.5 + attempt * 0.45;
                Vec3 raw = center.add(Math.cos(direction) * radius, 0, Math.sin(direction) * radius);
                Vec3 pos = DreamerCombat.findStandingPosition(mob, raw);
                if (pos == null || !level.getEntitiesOfClass(LivingEntity.class,
                        mob.getBoundingBox().move(pos.subtract(mob.position())), LivingEntity::isAlive).isEmpty()) {
                    continue;
                }
                mob.moveTo(pos.x, pos.y, pos.z, owner.getYRot(), 0);
                mob.setPersistenceRequired();
                mob.getPersistentData().putUUID(OWNER, owner.getUUID());
                if (owner.companionOwnerId() != null) {
                    mob.getPersistentData().putUUID(PROTECTED_PLAYER, owner.companionOwnerId());
                }
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, BUFF_DURATION, 1));
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BUFF_DURATION, 0));
                if (level.addFreshEntity(mob)) {
                    wave.add(mob);
                    markAlly(level, mob);
                    if (!isProtectedTarget(mob, target)) {
                        mob.setTarget(target);
                    }
                }
                break;
            }
        }
        if (wave.size() < 5) {
            clear();
            return false;
        }
        owner.setShowingSouls(true);
        for (Mob mob : wave) {
            showSoulBurst(level, mob);
        }
        return true;
    }

    private void expire(ServerLevel level) {
        // Include surviving allies in unloaded chunks. Their last health is retained in the wave;
        // the join hook drops their stale saved entity when the chunk comes back.
        float remainingHealth = 0;
        for (Mob mob : wave) {
            remainingHealth += mob.getHealth();
            if (!mob.isRemoved()) {
                showSoulBurst(level, mob);
                mob.kill();
            }
        }
        clear();
        owner.heal(remainingHealth * HEALTH_RETURN);
    }

    private static boolean isSurviving(Mob mob) {
        return mob.isAlive() || (mob.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK
                && mob.getHealth() > 0);
    }

    void clear() {
        ServerLevel level = owner.level() instanceof ServerLevel serverLevel ? serverLevel : null;
        for (Mob mob : wave) {
            if (level != null) {
                removeAlly(level, mob);
            }
            if (!mob.isRemoved()) {
                mob.discard();
            }
        }
        wave.clear();
        if (level != null) {
            removeAllyTeam(level);
        }
        owner.setShowingSouls(false);
    }

    private static void showSoulBurst(ServerLevel level, Mob mob) {
        level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY() + 0.55, mob.getZ(),
                14, 0.35, 0.45, 0.35, 0.03);
    }

    @SubscribeEvent
    public static void onSummonReload(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)
                || !mob.getPersistentData().hasUUID(OWNER)) {
            return;
        }
        Entity entity = level.getEntity(mob.getPersistentData().getUUID(OWNER));
        if (event.loadedFromDisk()) {
            if (!(entity instanceof NewbornEntity newborn) || !newborn.isAlive()
                    || !newborn.summons.restore(mob, level.getGameTime())) {
                event.setCanceled(true);
            } else {
                newborn.summons.markAlly(level, mob);
            }
        } else if (!(entity instanceof NewbornEntity newborn) || !newborn.isAlive()) {
            event.setCanceled(true);
        }
    }

    private boolean restore(Mob mob, long now) {
        if (now >= expiresAt) {
            return false;
        }
        for (int i = 0; i < wave.size(); i++) {
            if (wave.get(i).getUUID().equals(mob.getUUID()) && isSurviving(wave.get(i))) {
                wave.set(i, mob);
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void preventFriendlyTargeting(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob
                && isProtectedTarget(mob, event.getNewAboutToBeSetTarget())) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    // 在灵消耗自身挡伤、施加怨恨效果之前取消友伤。
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventFriendlyDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Mob attacker && isProtectedTarget(attacker, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNewbornDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof NewbornEntity newborn) || !(newborn.level() instanceof ServerLevel level)
                || event.getSource().is(DamageTypes.GENERIC_KILL) || event.getNewDamage() <= 0) {
            return;
        }
        NewbornSummons summons = newborn.summons;
        if (level.getGameTime() >= summons.expiresAt) {
            return;
        }
        List<Mob> allies = summons.wave.stream().filter(mob -> mob.isAlive() && mob.level() == level).toList();
        if (allies.isEmpty()) {
            return;
        }
        float share = event.getNewDamage() * SHARED_DAMAGE / allies.size();
        var source = level.damageSources().source(SHARED_DAMAGE_TYPE);
        int hit = 0;
        for (Mob mob : allies) {
            if (mob.hurt(source, share)) {
                hit++;
            }
        }
        event.setNewDamage(event.getNewDamage() - hit * share);
    }

    private void markAlly(ServerLevel level, Mob mob) {
        if (!owner.isCompanion()) {
            return;
        }
        Scoreboard scoreboard = level.getServer().getScoreboard();
        PlayerTeam team = allyTeam(scoreboard);
        scoreboard.addPlayerToTeam(mob.getScoreboardName(), team);
        mob.setGlowingTag(true);
        if (isProtectedTarget(mob, mob.getTarget())) {
            mob.setTarget(null);
        }
    }

    private void removeAlly(ServerLevel level, Mob mob) {
        if (!owner.isCompanion()) {
            return;
        }
        Scoreboard scoreboard = level.getServer().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(allyTeamName());
        if (team != null && scoreboard.getPlayersTeam(mob.getScoreboardName()) == team) {
            scoreboard.removePlayerFromTeam(mob.getScoreboardName(), team);
        }
        mob.setGlowingTag(false);
    }

    private void removeAllyTeam(ServerLevel level) {
        if (!owner.isCompanion()) {
            return;
        }
        Scoreboard scoreboard = level.getServer().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(allyTeamName());
        if (team != null) {
            scoreboard.removePlayerTeam(team);
        }
    }

    private PlayerTeam allyTeam(Scoreboard scoreboard) {
        PlayerTeam team = scoreboard.getPlayerTeam(allyTeamName());
        if (team == null) {
            team = scoreboard.addPlayerTeam(allyTeamName());
        }
        team.setColor(ChatFormatting.GREEN);
        team.setAllowFriendlyFire(false);
        return team;
    }

    private String allyTeamName() {
        return "nb" + owner.getStringUUID().replace("-", "").substring(0, 14);
    }

    @Nullable
    private static UUID protectedPlayer(Mob mob) {
        if (mob instanceof NewbornEntity newborn && newborn.isCompanion()) return newborn.companionOwnerId();
        var data = mob.getPersistentData();
        return data.hasUUID(PROTECTED_PLAYER) ? data.getUUID(PROTECTED_PLAYER) : null;
    }

    // 只继承玩家归属。OWNER 是限时召唤波次的标记，复制它会导致转化生物读档时消失。
    static void inheritAllegiance(Mob source, Mob converted) {
        UUID player = protectedPlayer(source);
        if (player != null) converted.getPersistentData().putUUID(PROTECTED_PLAYER, player);
    }

    static boolean canMerge(Mob first, Mob second) {
        UUID a = protectedPlayer(first);
        UUID b = protectedPlayer(second);
        return a == null || b == null || a.equals(b);
    }

    public static boolean isBoundAlly(Mob mob) {
        return protectedPlayer(mob) != null || mob.getPersistentData().hasUUID(OWNER);
    }

    public static boolean isProtectedTarget(Mob mob, Entity target) {
        if (target == null) return false;
        var data = mob.getPersistentData();
        if (data.hasUUID(OWNER) && target.getUUID().equals(data.getUUID(OWNER))) return true;
        UUID player = protectedPlayer(mob);
        return player != null && (player.equals(target.getUUID())
                || target instanceof Mob other && player.equals(protectedPlayer(other)));
    }
}
