package com.example.spd.entity;

import com.example.spd.infection.SpdEvolution;
import com.example.spd.Spd;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 赤臂裂口者喷出的粘液弹。
 *
 * <p>命中造成 2 点投掷伤害，并施加缓慢 II、虚弱 II、中毒 I（各 5 秒）；另有 30% 概率
 * 追加 30 秒的黑暗 I。渲染复用原版投掷物渲染器与史莱姆球物品贴图，不增加额外美术资源。</p>
 */
public final class CrimsonSpitEntity extends ThrowableItemProjectile {

    private static final float DAMAGE = 2.0F;
    private static final int DEBUFF_DURATION_TICKS = 5 * 20;
    private static final int DARKNESS_DURATION_TICKS = 30 * 20;
    private static final float DARKNESS_CHANCE = 0.30F;

    public CrimsonSpitEntity(EntityType<? extends CrimsonSpitEntity> entityType, Level level) {
        super(entityType, level);
    }

    public CrimsonSpitEntity(Level level, LivingEntity shooter) {
        super(Spd.CRIMSON_SPIT.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SLIME_BALL;
    }

    /**
     * 命中实体：伤害固定 2 点，命中后附加粘液效果。
     */
    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) {
            return;
        }

        Entity entity = result.getEntity();
        if (getOwner() instanceof CrimsonRipperEntity ripper && ripper.isAlliedTo(entity)) return;
        float damage = getOwner() instanceof LivingEntity owner
                ? DAMAGE * (float) SpdEvolution.multiplier(owner) : DAMAGE;
        entity.hurt(this.damageSources().thrown(this, this.getOwner()), damage);

        if (entity instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DEBUFF_DURATION_TICKS, 1), this.getOwner());
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DEBUFF_DURATION_TICKS, 1), this.getOwner());
            living.addEffect(new MobEffectInstance(MobEffects.POISON, DEBUFF_DURATION_TICKS, 0), this.getOwner());
            if (this.random.nextFloat() < DARKNESS_CHANCE) {
                living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_DURATION_TICKS, 0), this.getOwner());
            }
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 3);
            this.discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            for (int i = 0; i < 8; i++) {
                this.level()
                        .addParticle(
                                ParticleTypes.ITEM_SLIME,
                                this.getX(),
                                this.getY(),
                                this.getZ(),
                                (this.random.nextDouble() - 0.5D) * 0.08D,
                                (this.random.nextDouble() - 0.5D) * 0.08D,
                                (this.random.nextDouble() - 0.5D) * 0.08D);
            }
        }
    }
}
