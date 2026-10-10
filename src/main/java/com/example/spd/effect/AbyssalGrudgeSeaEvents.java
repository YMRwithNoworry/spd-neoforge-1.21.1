package com.example.spd.effect;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.living.LivingBreatheEvent;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;

/**
 * 怨渊海的生态与玩法逻辑。
 *
 * <ul>
 *   <li>在水下不再因氧气耗尽而窒息，改为积累“溺怨”；</li>
 *   <li>溺怨满级后施加挖掘与攻击减速、播放不存在的溺尸低语、在客户端触发幻觉后处理；</li>
 *   <li>穿过怨绞藻会被减速并沾染怨恨；</li>
 *   <li>靠近液金涌泉会受到高温伤害；</li>
 *   <li>在水下持续飘散黑色金属颗粒与偶发的暗红色金属冷光。</li>
 * </ul>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class AbyssalGrudgeSeaEvents {

    private static final java.util.UUID MINING_PENALTY = java.util.UUID.nameUUIDFromBytes("spd:drowning_grudge_mining".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final java.util.UUID ATTACK_SPEED_PENALTY = java.util.UUID.nameUUIDFromBytes("spd:drowning_grudge_attack_speed".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final double MINING_PENALTY_AMOUNT = -0.45D;
    private static final double ATTACK_SPEED_PENALTY_AMOUNT = -0.30D;

    private static final int KELP_CHECK_INTERVAL = 10;
    private static final int VENT_CHECK_INTERVAL = 20;
    private static final int VENT_RADIUS = 2;
    private static final float VENT_DAMAGE = 2.0F;
    private static final int WHISPER_INTERVAL = 120;

    private AbyssalGrudgeSeaEvents() {
    }

    @SubscribeEvent
    public static void onBreathe(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof Player player) || event.canBreathe()) {
            return;
        }
        if (player.level() instanceof ServerLevel level && isInAbyssalSea(level, player)) {
            // 怨渊海的海水被液金污染：不会单纯窒息，而是积累溺怨。
            event.setCanBreathe(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Player player = event.player;
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        boolean inSea = isInAbyssalSea(level, player);
        boolean submerged = player.isEyeInFluid(FluidTags.WATER);

        if (inSea && submerged && !player.hasEffect(Spd.PURIFIED.get())) {
            accumulate(player);
        }
        if (inSea) {
            if (player.tickCount % 4 == 0) {
                spawnAbyssalParticles(level, player);
            }
            if (player.tickCount % KELP_CHECK_INTERVAL == 0) {
                applyKelpContact(player);
            }
            if (player.tickCount % VENT_CHECK_INTERVAL == 0) {
                applyVentHeat(level, player);
            }
        }

        updateMaxPenalty(player);
    }

    /** 每 {@link DrowningGrudgeEffect#TICKS_PER_STAGE} tick 提升一级溺怨，直到最高级。 */
    private static void accumulate(Player player) {
        MobEffectInstance current = player.getEffect(Spd.DROWNING_GRUDGE.get());
        if (current == null) {
            addStage(player, 0);
            return;
        }
        if (current.getDuration() > 1) {
            return;
        }
        addStage(player, Math.min(current.getAmplifier() + 1, DrowningGrudgeEffect.MAX_AMPLIFIER));
    }

    private static void addStage(Player player, int amplifier) {
        player.addEffect(new MobEffectInstance(
                Spd.DROWNING_GRUDGE.get(),
                DrowningGrudgeEffect.TICKS_PER_STAGE,
                amplifier,
                false,
                true,
                true));
    }

    /** 满级溺怨：挖掘与攻击减速 + 偶尔的溺尸低语。 */
    @SubscribeEvent
    public static void onBreakSpeed(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed event) {
        MobEffectInstance effect = event.getEntity().getEffect(Spd.DROWNING_GRUDGE.get());
        if (effect != null && effect.getAmplifier() >= DrowningGrudgeEffect.MAX_AMPLIFIER) {
            event.setNewSpeed(event.getNewSpeed() * (float) (1.0D + MINING_PENALTY_AMOUNT));
        }
    }
    private static void updateMaxPenalty(Player player) {
        MobEffectInstance effect = player.getEffect(Spd.DROWNING_GRUDGE.get());
        boolean atMax = effect != null && effect.getAmplifier() >= DrowningGrudgeEffect.MAX_AMPLIFIER;
        AttributeInstance attackSpeed = player.getAttribute(Attributes.ATTACK_SPEED);

        if (!atMax) {
            if (attackSpeed != null) {
                attackSpeed.removeModifier(ATTACK_SPEED_PENALTY);
            }
            return;
        }

        if (attackSpeed != null && attackSpeed.getModifier(ATTACK_SPEED_PENALTY) == null) {
            attackSpeed.addTransientModifier(new AttributeModifier(ATTACK_SPEED_PENALTY, "spd penalty", ATTACK_SPEED_PENALTY_AMOUNT, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        if (player.level() instanceof ServerLevel level
                && player.tickCount % WHISPER_INTERVAL == 0
                && player.isEyeInFluid(FluidTags.WATER)) {
            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.DROWNED_AMBIENT_WATER,
                    SoundSource.AMBIENT,
                    0.7F,
                    0.55F + player.getRandom().nextFloat() * 0.2F);
        }
    }

    private static void applyKelpContact(Player player) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        if (isGrievetangleKelp(level.getBlockState(pos))
                || isGrievetangleKelp(level.getBlockState(pos.above()))) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, false, false, false));
            player.addEffect(new MobEffectInstance(
                    Spd.GRUDGE.get(), GrudgeEffect.DURATION_TICKS, 0, false, true, true));
        }
    }

    private static boolean isGrievetangleKelp(BlockState state) {
        return state.is(Spd.GRIEVETANGLE_KELP.get()) || state.is(Spd.GRIEVETANGLE_KELP_PLANT.get());
    }

    private static void applyVentHeat(ServerLevel level, Player player) {
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-VENT_RADIUS, -1, -VENT_RADIUS),
                center.offset(VENT_RADIUS, 1, VENT_RADIUS))) {
            if (level.getBlockState(pos).is(Spd.DARK_ERODED_LIQUID_GOLD_BLOCK.get())) {
                player.hurt(level.damageSources().hotFloor(), VENT_DAMAGE);
                return;
            }
        }
    }

    /** 水中的黑色金属颗粒，以及偶尔闪过的暗红色金属冷光。 */
    private static void spawnAbyssalParticles(ServerLevel level, Player player) {
        RandomSource random = level.getRandom();
        double x = player.getX() + (random.nextDouble() - 0.5D) * 8.0D;
        double y = player.getY() + (random.nextDouble() - 0.5D) * 4.0D;
        double z = player.getZ() + (random.nextDouble() - 0.5D) * 8.0D;
        level.sendParticles(ParticleTypes.ASH, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        if (random.nextFloat() < 0.06F) {
            level.sendParticles(ParticleTypes.LAVA, x, y + 1.0D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    public static boolean isInAbyssalSea(ServerLevel level, Player player) {
        return level.getBiome(player.blockPosition()).is(SpdBiomes.ABYSSAL_GRUDGE_SEA);
    }
}
