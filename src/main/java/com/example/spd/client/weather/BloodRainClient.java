package com.example.spd.client.weather;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector3f;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * 客户端血雨状态（client-only）。
 *
 * <p>服务端只发"在下 / 不下了"，这里保存状态并驱动血雨<b>唯一</b>剩下的客户端表现：循环雨声
 * （{@link BloodRainSound}）与偶尔一声很轻的闷雷。</p>
 *
 * <p><b>世界里的视觉已按需求整体移除</b>：雨丝与地面溅射、雾色与雾距、天空罩层、屏幕压边都不再绘制，
 * 天空与雾完全交还原版。血雨于是变成一件"<b>听得见、看得见影响</b>（感染地形疯长）<b>但看不见雨</b>"的
 * 事件；要连声音也去掉，删掉 {@link #tick} 里的 {@link #tickSound} 与 {@link #tickThunder} 两处调用即可。</p>
 *
 * <p>状态是<b>幂等</b>的：服务端会周期性重发，重复打开不会把声音叠成两份。</p>
 */
public final class BloodRainClient {

    /** 是否正在下血雨。 */
    private static boolean active;
    /** 强度倍率（0～2）。 */
    private static float intensity = 1.0F;
    /** 当前的循环雨声；没有在响时为 null。 */
    private static BloodRainSound sound;
    /** 距离下一次远处闷雷还有多少 tick。 */
    private static int nextThunderTicks = 200;
    private static int visualTick;
    private static final DustParticleOptions BLOOD_DUST = new DustParticleOptions(
            new Vector3f(0.62F, 0.015F, 0.025F), 0.55F);
    private static final DustParticleOptions MEMBRANE_DUST = new DustParticleOptions(
            new Vector3f(0.72F, 0.16F, 0.20F), 0.28F);

    private BloodRainClient() {
    }

    public static boolean isActive() {
        return active;
    }

    public static float intensity() {
        return intensity;
    }

    /** 收到服务端状态。 */
    public static void setState(boolean nowActive, float newIntensity) {
        active = nowActive;
        intensity = Math.max(0.05F, Math.min(2.0F, newIntensity));
        if (!active) {
            stopSound();
        }
    }

    /** 客户端每 tick 调用一次。 */
    public static void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null || !active) {
            stopSound();
            return;
        }
        tickSound(minecraft);
        tickThunder(minecraft);
        tickVisuals(minecraft);
    }

    /** 退出世界时清空。 */
    public static void clear() {
        active = false;
        stopSound();
    }

    private static void tickSound(Minecraft minecraft) {
        if (sound == null) {
            sound = new BloodRainSound();
            minecraft.getSoundManager().play(sound);
        }
        sound.update(intensity);
    }

    private static void stopSound() {
        if (sound != null) {
            sound.stopNow();
            sound = null;
        }
    }

    /**
     * 轻量的本地天气层：红色雨丝、落地红色水花、飘动的灰雾，以及 SPD 生物脚下的环形薄膜。
     * 这些都是原版粒子，状态仍由服务端血雨开关控制。
     */
    private static void tickVisuals(Minecraft minecraft) {
        visualTick++;
        int drops = Math.max(2, Math.round(4.0F * intensity));
        for (int i = 0; i < drops; i++) {
            double x = minecraft.player.getX() + (minecraft.level.random.nextDouble() - 0.5D) * 18.0D;
            double z = minecraft.player.getZ() + (minecraft.level.random.nextDouble() - 0.5D) * 18.0D;
            double y = minecraft.player.getY() + 7.0D + minecraft.level.random.nextDouble() * 7.0D;
            minecraft.level.addParticle(BLOOD_DUST, x, y, z, 0.0D, -0.55D, 0.0D);
        }
        if ((visualTick & 1) == 0) {
            double x = minecraft.player.getX() + (minecraft.level.random.nextDouble() - 0.5D) * 14.0D;
            double z = minecraft.player.getZ() + (minecraft.level.random.nextDouble() - 0.5D) * 14.0D;
            minecraft.level.addParticle(ParticleTypes.CLOUD, x, minecraft.player.getY() + 1.2D
                    + minecraft.level.random.nextDouble() * 2.0D, z,
                    (minecraft.level.random.nextDouble() - 0.5D) * 0.025D, 0.005D,
                    (minecraft.level.random.nextDouble() - 0.5D) * 0.025D);
        }
        if (visualTick % 3 == 0) {
            for (int i = 0; i < 3; i++) {
                double x = minecraft.player.getX() + (minecraft.level.random.nextDouble() - 0.5D) * 16.0D;
                double z = minecraft.player.getZ() + (minecraft.level.random.nextDouble() - 0.5D) * 16.0D;
                BlockPos sample = BlockPos.containing(x, minecraft.player.getY(), z);
                BlockPos ground = minecraft.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, sample);
                minecraft.level.addParticle(BLOOD_DUST, x, ground.getY() + 0.04D, z, 0.0D, 0.015D, 0.0D);
            }
        }
        if (visualTick % 4 == 0) {
            for (LivingEntity entity : minecraft.level.getEntitiesOfClass(
                    LivingEntity.class, minecraft.player.getBoundingBox().inflate(24.0D),
                    candidate -> SpdPrey.isSpdEntity(candidate))) {
                double radius = Math.max(0.45D, Math.max(entity.getBbWidth(), entity.getBbHeight() * 0.22D));
                for (int i = 0; i < 10; i++) {
                    double angle = (Math.PI * 2.0D * i) / 10.0D;
                    minecraft.level.addParticle(MEMBRANE_DUST,
                            entity.getX() + Math.cos(angle) * radius,
                            entity.getY() + 0.04D,
                            entity.getZ() + Math.sin(angle) * radius,
                            0.0D, 0.006D, 0.0D);
                }
            }
        }
    }

    private static void tickThunder(Minecraft minecraft) {
        if (--nextThunderTicks > 0) {
            return;
        }
        nextThunderTicks = 400 + minecraft.level.random.nextInt(600);
        if (minecraft.level.random.nextFloat() > 0.5F * intensity) {
            return;
        }
        minecraft.level.playLocalSound(
                minecraft.player.getX(),
                minecraft.player.getY(),
                minecraft.player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.WEATHER,
                0.22F * intensity,
                0.55F + minecraft.level.random.nextFloat() * 0.15F,
                false);
        if (Spd.LOGGER.isDebugEnabled()) {
            Spd.LOGGER.debug("[spd-weather] 血雨闷雷");
        }
    }
}
