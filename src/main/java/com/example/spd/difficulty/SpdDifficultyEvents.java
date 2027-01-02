package com.example.spd.difficulty;

import com.example.spd.Spd;
import com.example.spd.entity.CloningChamber;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import com.example.spd.entity.NewbornEntity;
import com.example.spd.entity.SoldierEntity;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.ForgeSpawnEntity;
import com.example.spd.entity.ai.SpdPrey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Applies the active SPD difficulty to server gameplay. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdDifficultyEvents {
    private static final int MAX_SPD_MOBS_PER_CHUNK = 4;
    private static final ResourceLocation HEALTH_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "difficulty_health");
    private static final ResourceLocation DAMAGE_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "difficulty_damage");
    private static final ResourceLocation LEGACY_EVOLUTION_HEALTH_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "evolution_health");
    private static final ResourceLocation LEGACY_EVOLUTION_DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "evolution_damage");
    private static final ResourceLocation LEGACY_EVOLUTION_FOLLOW_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "evolution_follow_range");

    private SpdDifficultyEvents() {
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        boolean legacyData = SpdDifficultyState.loadFrom(level);
        Spd.LOGGER.info("[spd] 世界 SPD 难度：{}（{}）{}",
                SpdDifficultyState.current().chineseName(), SpdDifficultyState.current().id(),
                legacyData ? "（检测到旧版难度存档）" : "");
    }

    // ---------- 怪物生命 / 攻击力 ----------

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!SpdPrey.isSpdEntity(mob)) {
            return;
        }
        applyScaling(mob, !event.loadedFromDisk());
    }

    /** Reapplies the current modifiers and preserves existing health on loaded entities. */
    public static void applyScaling(Mob mob, boolean freshSpawn) {
        if (mob instanceof ForgingGazeEntity || mob instanceof ForgeSpawnEntity) return;
        if (mob instanceof CloningChamber) return;
        if (mob instanceof SoldierEntity) return; // 士兵属性由巡逻队编制决定。
        removeLegacyEvolutionModifiers(mob);
        if (mob instanceof NewbornEntity newborn && newborn.isCompanion()) {
            newborn.enforceCompanionAttributes();
            return;
        }
        if (mob instanceof GrudgeRemainsCrawlerEntity) {
            AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth != null) {
                maxHealth.removeModifier(HEALTH_MODIFIER_ID);
                maxHealth.setBaseValue(GrudgeRemainsCrawlerEntity.BASE_HEALTH);
            }
            AttributeInstance attackDamage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attackDamage != null) {
                attackDamage.removeModifier(DAMAGE_MODIFIER_ID);
                attackDamage.setBaseValue(0.0D);
            }
            mob.setHealth(Math.min(mob.getHealth(), mob.getMaxHealth()));
            return;
        }
        SpdDifficulty difficulty = SpdDifficultyState.current();
        applyModifier(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER_ID, difficulty.mobHealthMultiplier() - 1.0D, true);
        applyModifier(mob, Attributes.ATTACK_DAMAGE, DAMAGE_MODIFIER_ID, difficulty.mobDamageMultiplier() - 1.0D, false);
        if (freshSpawn) {
            mob.setHealth(mob.getMaxHealth());
        } else {
            mob.setHealth(Math.min(mob.getHealth(), mob.getMaxHealth()));
        }
    }

    /** Rescales loaded SPD mobs after the game rule changes. */
    public static void rescaleLoadedMobs(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && SpdPrey.isSpdEntity(mob)) {
                    applyScaling(mob, false);
                }
            }
        }
    }

    public static void clearScaling(Mob mob) {
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.removeModifier(HEALTH_MODIFIER_ID);
        }
        AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.removeModifier(DAMAGE_MODIFIER_ID);
        }
    }

    private static void applyModifier(Mob mob, Holder<Attribute> attribute, ResourceLocation id, double amount,
                                      boolean save) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (amount != 0.0D) {
            var modifier = new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            if (save) {
                // Persist the difficulty health limit so vanilla can read saved health during entity loading.
                instance.addPermanentModifier(modifier);
            } else {
                instance.addTransientModifier(modifier);
            }
        }
    }

    private static void removeLegacyEvolutionModifiers(Mob mob) {
        removeModifier(mob, Attributes.MAX_HEALTH, LEGACY_EVOLUTION_HEALTH_ID);
        removeModifier(mob, Attributes.ATTACK_DAMAGE, LEGACY_EVOLUTION_DAMAGE_ID);
        removeModifier(mob, Attributes.FOLLOW_RANGE, LEGACY_EVOLUTION_FOLLOW_ID);
    }

    private static void removeModifier(Mob mob, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    // ---------- 自然生成率 ----------

    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        // Branch already rolls its own rare spawn chance. Never multiply that roll or duplicate the encounter.
        if (mob.getType() == Spd.BRANCH.get() || !SpdPrey.isSpdEntity(mob) || !isNaturalSpawn(event.getSpawnType())) {
            return;
        }
        float rate = SpdDifficultyState.current().spawnRateMultiplier();
        if (rate < 1.0F && mob.getRandom().nextFloat() >= rate) {
            if (!mob.isAddedToLevel()) {
                event.setSpawnCancelled(true);
            }
            event.setCanceled(true);
            return;
        }
        if (rate > 1.0F) {
            spawnExtras(mob, rate - 1.0F);
        }
    }

    private static void spawnExtras(Mob mob, float extra) {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        int count = (int) extra;
        if (mob.getRandom().nextFloat() < extra - count) {
            count++;
        }
        if (count <= 0) {
            return;
        }
        final int extraCount = count;
        double x = mob.getX();
        double y = mob.getY();
        double z = mob.getZ();
        float yaw = mob.getYRot();
        var type = mob.getType();
        BlockPos spawnPos = BlockPos.containing(x, y, z);
        server.execute(() -> {
            for (int i = 0; i < extraCount; i++) {
                if (isSpawnCapReached(level, spawnPos)) {
                    break;
                }
                Entity created = type.create(level);
                if (!(created instanceof Mob copy)) {
                    continue;
                }
                copy.moveTo(x, y, z, yaw, 0.0F);
                copy.setYHeadRot(yaw);
                level.addFreshEntity(copy);
            }
        });
    }

    private static boolean isSpawnCapReached(ServerLevel level, BlockPos pos) {
        int minX = (pos.getX() >> 4) << 4;
        int minZ = (pos.getZ() >> 4) << 4;
        AABB bounds = new AABB(
                minX,
                level.getMinBuildHeight(),
                minZ,
                minX + 16.0D,
                level.getMaxBuildHeight(),
                minZ + 16.0D);
        return level.getEntitiesOfClass(Mob.class, bounds, SpdPrey::isSpdEntity).size()
                >= MAX_SPD_MOBS_PER_CHUNK;
    }

    private static boolean isNaturalSpawn(MobSpawnType type) {
        return type == MobSpawnType.NATURAL
                || type == MobSpawnType.CHUNK_GENERATION
                || type == MobSpawnType.STRUCTURE;
    }
}
