package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.GrievewraithEntity;
import com.example.spd.fx.EyeFxDispatcher;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * 怨骸末影的「红眼」特效，用 Photon2 的 GPU 粒子实现。
 *
 * <p>做法是给每只眼睛各挂一个 {@link EntityEffectExecutor}：Photon2 的这个执行器会把特效根节点
 * 钉在 {@code entity.getEyePosition()} 上，并且支持 {@code AutoRotate.LOOK} 让它跟着视线转。
 * 两眼的左右间距由我们自己每 tick 写进 {@code offset}（offset 是世界轴对齐的，不会跟着实体转，
 * 所以必须自己按朝向算），偏移量取自模型几何（见 {@link GrievewraithEntity#EYE_HEIGHT} 等常量），
 * 并且乘上 {@code getScale()}，这样觉醒态的 1.5 倍体型也对得上。</p>
 *
 * <p>表现分两档，靠缩放区分：平时眼睛只是暗红的余烬（{@value #IDLE_SCALE}），
 * 一旦凝视锁定就烧起来（{@value #GAZE_SCALE}）——配合已有的 {@code grudge_gaze} 屏幕扭曲与
 * 凝视音效，形成“被盯上”的压迫感。</p>
 *
 * <p>特效资源是 {@code assets/spd/fx/hatefire_eyes.fx}（Photon2 自己的格式，用它的编辑器导出）。
 * 文件不存在时这里只会在日志里警告一次并安静跳过，不会崩游戏。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GrievewraithEyeFx {

    /** Photon2 的特效 id：{@code spd:hatefire_eyes} → {@code assets/spd/fx/hatefire_eyes.fx}。 */
    private static final ResourceLocation FX_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "hatefire_eyes");

    /** 点燃瞬间的一次性爆燃特效（非循环，播完由 Photon2 自己退场）。 */
    private static final ResourceLocation FLARE_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "hatefire_eyes_flare");

    /**
     * 与 Photon2 不兼容的性能模组：它的 Particle mixin 直接读 {@code Particle.level} 字段，
     * 而 Photon2 把 level 存在自己的 {@code realLevel} 里、从不写 vanilla 那个字段，于是 NPE。
     */
    private static final String PARTICLE_CORE_MOD_ID = "particle_core";

    /**
     * 平时（未锁定）的缩放。
     *
     * <p>原来取 0.55：粒子本身只有 0.07～0.11 格，缩到一半之后在正常视距下几乎看不见，
     * 也会被误认为“特效有时候不显示”。现在改成 0.85，保证未锁定状态也始终看得见，
     * 同时仍明显弱于锁定时烧起来的 {@link #GAZE_SCALE}。</p>
     */
    private static final float IDLE_SCALE = 0.85F;
    /** 凝视锁定时的缩放：恨火烧起来。 */
    private static final float GAZE_SCALE = 1.0F;

    /** 弱引用：实体随区块卸载后条目自动消失，不会跨世界累积。 */
    private static final Map<GrievewraithEntity, EyePair> ACTIVE = new WeakHashMap<>();

    private static boolean missingFxLogged;

    private GrievewraithEyeFx() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded(PARTICLE_CORE_MOD_ID)) {
            // 检测到已知不兼容：装了 particle_core 时**直接不启用特效**，让它安静地不生效，
            // 而不是每次怨骸末影锁定玩家就把客户端崩掉。玩家移除 particle_core 后特效会自动恢复。
            Spd.LOGGER.warn(
                    "检测到 {}，它与 Photon2 不兼容，怨骸末影的红眼特效已自动禁用。"
                            + "原因：Photon2 的发射器（FXObject）覆写了 setLevel/getLevel，把 level 存在自己的 "
                            + "realLevel 字段里，vanilla 的 Particle.level 因此始终是 null；而 particle_core 的 "
                            + "Particle mixin 会直接读那个字段，于是在粒子引擎 tick 时抛 NullPointerException"
                            + "（崩溃点 particle_core_getCachedState）。移除 particle_core，或等两边各自修复后即可恢复。",
                    PARTICLE_CORE_MOD_ID);
            return;
        }
        EyeFxDispatcher.setHandler(GrievewraithEyeFx::tick);
        // 退出世界时先停掉还活着的 pair，再清空记录：Photon2 会清它那边的执行器缓存，
        // 但我们的执行器也必须主动 destroy，否则旧 runtimes 会在世界切换后留下孤儿引用。
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload unloadEvent) -> {
            ACTIVE.values().forEach(EyePair::stop);
            ACTIVE.clear();
        });
    }

    /**
     * 每客户端 tick 一次（由实体经 {@link EyeFxDispatcher} 转发）。
     */
    private static void tick(GrievewraithEntity wraith) {
        if (wraith.isRemoved() || wraith.isDeadOrDying()) {
            EyePair pair = ACTIVE.remove(wraith);
            if (pair != null) {
                pair.stop();
            }
            return;
        }
        EyePair pair = ACTIVE.get(wraith);
        // pair 存在但运行时已经结束（特效自然播完、被粒子引擎丢弃、或随区块/世界重载失效）时，
        // 必须重新起一份 —— 否则那对执行器会永远停在“已结束”状态，红光就此再也不出现。
        // 这正是「有时候不显示」的来源：第一次能亮，之后某些情况下静默失效且没有恢复。
        // 重新起之前先把旧 pair 里还活着的另一只眼睛停掉，避免只失效一只时留下孤儿执行器，
        // 持续占用 Photon 的粒子/执行器缓存并和新 pair 叠在一起。
        if (pair != null && !pair.isAlive()) {
            pair.stop();
            ACTIVE.remove(wraith);
            pair = null;
        }
        if (pair == null) {
            pair = EyePair.start(wraith);
            if (pair == null) {
                return;
            }
            ACTIVE.put(wraith, pair);
        }
        boolean gazing = wraith.isGazing();
        if (gazing && !pair.wasGazing) {
            // 刚刚锁定：眼中的恨火“腾”地烧起来。
            pair.flare(wraith);
        }
        pair.wasGazing = gazing;
        pair.update(wraith, gazing ? GAZE_SCALE : IDLE_SCALE);
    }

    /** 一只怨骸末影的两只眼睛。 */
    private static final class EyePair {
        private final EntityEffectExecutor left;
        private final EntityEffectExecutor right;

        private EyePair(EntityEffectExecutor left, EntityEffectExecutor right) {
            this.left = left;
            this.right = right;
        }

        @Nullable
        static EyePair start(GrievewraithEntity wraith) {
            FX fx = FXHelper.getFX(FX_ID);
            if (fx == null) {
                if (!missingFxLogged) {
                    missingFxLogged = true;
                    Spd.LOGGER.warn(
                            "缺少红眼特效 {}（应在 assets/spd/fx/hatefire_eyes.fx），怨骸末影的眼睛不会发光",
                            FX_ID);
                }
                return null;
            }
            return new EyePair(create(fx, wraith), create(fx, wraith));
        }

        private static EntityEffectExecutor create(FX fx, GrievewraithEntity wraith) {
            var executor =
                    new EntityEffectExecutor(fx, wraith.level(), wraith, EntityEffectExecutor.AutoRotate.LOOK);
            // 两眼要同时播同一个 .fx，必须关掉“同特效去重”。
            executor.setAllowMulti(true);
            executor.start();
            return executor;
        }

        /** 上一 tick 是否处于凝视锁定，用于捕捉“点燃”的那一瞬间。 */
        private boolean wasGazing;

        void update(GrievewraithEntity wraith, float scale) {
            applyPair(wraith, left, right, scale);
        }

        /**
         * 点燃瞬间的爆燃：两只眼睛各放一次一次性特效，播完自动退场（{@code looping:0b}）。
         * 这一次“突然烧起来”是压迫感的关键，配合同时响起的凝视音效。
         */
        void flare(GrievewraithEntity wraith) {
            FX fx = FXHelper.getFX(FLARE_ID);
            if (fx == null) {
                return;
            }
            applyPair(wraith, create(fx, wraith), create(fx, wraith), GAZE_SCALE);
        }

        private static void applyPair(
                GrievewraithEntity wraith, EntityEffectExecutor l, EntityEffectExecutor r, float scale) {
            // 实体朝向：视线方向就是模型正面（模型建在 −Z 侧，渲染时的 180° 旋转已经抵消）。
            double yaw = Math.toRadians(wraith.getYRot());
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double rightX = Math.cos(yaw);
            double rightZ = Math.sin(yaw);
            // 觉醒态体型 1.5 倍，眼睛的间距、前后与高度都要跟着放大。
            float bodyScale = wraith.getScale();
            float spacing = (float) (GrievewraithEntity.EYE_HALF_SPACING * bodyScale);
            float forward = (float) (GrievewraithEntity.EYE_FORWARD * bodyScale);
            /*
             * 这里**不能**写成 (EYE_HEIGHT - getEyeHeight()) * bodyScale。
             * 锚点 entity.getEyePosition() 取的 getEyeHeight() 已经随实体缩放放大过了
             * （觉醒态是 2.4 × 1.5 = 3.6），而模型眼睛的**绝对**高度才是 3.10 × bodyScale。
             * 把“差值”再乘一次体型，普通形态凑巧是对的（(3.10 − 2.4) × 1 = 0.70），
             * 但觉醒态会算成 (3.10 − 3.6) × 1.5 = −0.75，红光被压到胸口以下 ——
             * 表现就是精英体的红眼跟普通个体在同一个位置。
             * 所以只有 3.10 这一项乘缩放，减掉的必须是锚点的**实际**高度。
             */
            float lift = (float) (GrievewraithEntity.EYE_HEIGHT * bodyScale - wraith.getEyeHeight());
            apply(l, -1, forwardX, forwardZ, rightX, rightZ, spacing, forward, lift, scale);
            apply(r, 1, forwardX, forwardZ, rightX, rightZ, spacing, forward, lift, scale);
        }

        private static void apply(
                EntityEffectExecutor executor,
                int side,
                double forwardX,
                double forwardZ,
                double rightX,
                double rightZ,
                float spacing,
                float forward,
                float lift,
                float scale) {
            executor.setOffset(new Vector3f(
                    (float) (rightX * spacing * side + forwardX * forward),
                    lift,
                    (float) (rightZ * spacing * side + forwardZ * forward)));
            // 缩放必须直接写运行时根节点：执行器的 setScale 只在 start() 时应用一次，
            // 之后再改字段不会影响已经跑起来的特效，那样“余烬 → 烧起来”的两档就不会生效。
            var runtime = executor.getRuntime();
            if (runtime != null && runtime.isValid()) {
                runtime.getRoot().updateScale(new Vector3f(scale, scale, scale));
            }
        }

        void stop() {
            destroy(left);
            destroy(right);
        }

        /** 两只眼睛的运行时都还活着才算有效；任一失效就整体重来。 */
        boolean isAlive() {
            return isRunning(left) && isRunning(right);
        }

        private static boolean isRunning(@Nullable EntityEffectExecutor executor) {
            if (executor == null) {
                return false;
            }
            var runtime = executor.getRuntime();
            return runtime != null && runtime.isValid() && !runtime.isFinished();
        }

        private static void destroy(@Nullable EntityEffectExecutor executor) {
            if (executor == null) {
                return;
            }
            var runtime = executor.getRuntime();
            if (runtime != null && runtime.isValid()) {
                runtime.destroy(true);
            }
        }
    }
}
