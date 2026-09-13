package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.effect.MindErosionEffect;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 怨骸末影·觉醒态：设计稿 §6.2 的 Boss 形态。
 *
 * <p>与基础形态的差别：体型 1.5 倍、生命 150、攻击更高；处决斩升级为「怨恨收割」（格挡可以减免，
 * 否则 20 点无视护甲的魔法伤害）；并常驻一个半径 8 格的「怨恨领域」，领域内玩家无法使用末影珍珠
 * 与紫颂果等传送道具（由 {@code ThirstGameplayEvents} 统一拦截）。</p>
 *
 * <p><b>已知偏差</b>：设计稿要求「翅膀完全展开并持续飞行」，但用户提供的三个动画片段只有
 * {@code idle}/{@code walk}/{@code roar}，没有展翅动画，因此觉醒态只放大体型而未实现真正的飞行 AI。</p>
 */
public class AwakenedGrievewraithEntity extends GrievewraithEntity {

    public static final double AWAKENED_MAX_HEALTH = 150.0D;
    public static final double AWAKENED_ATTACK_DAMAGE = 12.0D;
    /** 怨恨领域半径。 */
    public static final double FIELD_RADIUS = 8.0D;
    /** 怨恨收割的伤害。 */
    private static final float REAP_DAMAGE = 20.0F;
    /** 成功格挡怨恨收割后的减伤伤害。 */
    private static final float REAP_BLOCKED_DAMAGE = 6.0F;
    /** 体型倍数。 */
    private static final float AWAKENED_SCALE = 1.5F;

    public AwakenedGrievewraithEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, AWAKENED_MAX_HEALTH)
                .add(Attributes.ARMOR, GrievewraithEntity.ARMOR)
                .add(Attributes.ATTACK_DAMAGE, AWAKENED_ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, GrievewraithEntity.MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, GrievewraithEntity.FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, GrievewraithEntity.KNOCKBACK_RESISTANCE)
                .add(Attributes.ENTITY_INTERACTION_RANGE, GrievewraithEntity.INTERACTION_RANGE);
    }

    /**
     * 体型 1.5 倍。
     *
     * <p>{@code LivingEntity.getDimensions(Pose)} 是 final 且内部就是
     * {@code getDefaultDimensions(pose).scale(getScale())}，而 GeckoLib 渲染时同样乘这个值，
     * 所以覆写这一处即可同时放大碰撞箱、视高与模型；渲染器里不要再叠一次缩放。</p>
     */
    @Override
    public float getScale() {
        return AWAKENED_SCALE;
    }

    /** 觉醒态用基础贴图，不参与陆地变种分配。 */
    @Override
    protected int defaultLandVariant() {
        return VARIANT_DEFAULT;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || this.tickCount % 10 != 0) {
            return;
        }
        // 怨恨领域：一圈血色粒子，提示“这里不能传送”。
        if (this.level() instanceof ServerLevel server) {
            for (int i = 0; i < 12; i++) {
                double angle = (Math.PI * 2.0D / 12.0D) * i + this.tickCount * 0.05D;
                double x = this.getX() + Math.cos(angle) * FIELD_RADIUS;
                double z = this.getZ() + Math.sin(angle) * FIELD_RADIUS;
                server.sendParticles(ParticleTypes.DUST_PLUME, x, this.getY() + 0.3D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    /** 处决斩升级为怨恨收割。 */
    @Override
    public void performExecute(LivingEntity target) {
        var behind = target.position().subtract(target.getLookAngle().scale(1.5D));
        if (this.randomTeleport(behind.x, behind.y, behind.z, true)) {
            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }
        playWraithSound(SoundEvents.ENDERMAN_SCREAM, 1.2F, 0.5F);
        // 格挡可以减免，否则吃满无视护甲的魔法伤害。
        float damage = target.isBlocking() ? REAP_BLOCKED_DAMAGE : REAP_DAMAGE;
        target.hurt(this.damageSources().indirectMagic(this, this), damage);
        target.addEffect(new MobEffectInstance(
                Spd.MIND_EROSION, MindErosionEffect.DURATION_TICKS, 1, false, true, true));
    }

    /**
     * 玩家是否处在任意一只觉醒态的怨恨领域内（供道具使用拦截调用）。
     */
    public static boolean isInsideAnyField(Player player) {
        return !player.level()
                .getEntitiesOfClass(
                        AwakenedGrievewraithEntity.class,
                        player.getBoundingBox().inflate(FIELD_RADIUS),
                        wraith -> wraith.isAlive())
                .isEmpty();
    }
}
