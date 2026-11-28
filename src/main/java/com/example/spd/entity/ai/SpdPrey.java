package com.example.spd.entity.ai;

import com.example.spd.Spd;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Shared predicates for SPD prey selection and crawler threat avoidance. */
public final class SpdPrey {

    private SpdPrey() {
    }

    /** Returns whether an entity belongs to the SPD namespace. */
    public static boolean isSpdEntity(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id != null && Spd.MOD_ID.equals(id.getNamespace());
    }

    /** Returns whether a living mob is a valid non-SPD prey. */
    public static boolean isValidPrey(Entity candidate) {
        return candidate instanceof Mob mob
                && !(candidate instanceof Player)
                && mob.isAlive()
                && !isSpdEntity(mob);
    }

    /** Returns whether an entity is alive, non-spectating, and outside the SPD namespace. */
    public static boolean isForeignLivingEntity(Entity candidate) {
        return candidate instanceof LivingEntity living
                && living.isAlive()
                && !living.isSpectator()
                && !isSpdEntity(living);
    }

    /**
     * Returns whether a living entity threatens a crawler. Players and hostile mob types count as threats.
     * Neutral mobs count once they target or injure the crawler.
     */
    public static boolean isHostileToCrawler(Entity candidate, LivingEntity crawler) {
        if (!(candidate instanceof LivingEntity living)
                || living == crawler
                || !living.isAlive()
                || living.isSpectator()
                || living.isAlliedTo(crawler)
                || crawler.isAlliedTo(living)) {
            return false;
        }
        if (living instanceof Player || living instanceof Enemy) {
            return true;
        }
        if (living instanceof Mob mob && mob.getTarget() == crawler) {
            return true;
        }
        return living.getLastHurtByMob() == crawler || crawler.getLastHurtByMob() == living;
    }
}
