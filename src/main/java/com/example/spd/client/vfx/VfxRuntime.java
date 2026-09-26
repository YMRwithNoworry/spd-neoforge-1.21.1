package com.example.spd.client.vfx;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 客户端 Photon2 特效运行时管理器（client-only）。
 *
 * <p>它负责三件事，且只负责这三件事：</p>
 * <ol>
 *   <li><b>缓存</b>：{@code .fx} 资源只解析一次（{@link FXHelper#getFX} 自带缓存，这里再加一层
 *       “缺失即记住失败”，避免每 tick 重复尝试加载不存在的资源）。</li>
 *   <li><b>生命周期</b>：所有运行时都登记在这里，退出世界 / 收到清理请求 / 超过硬性上限时统一销毁，
 *       避免长期占用的 {@link FXRuntime} 泄漏。</li>
 *   <li><b>限流</b>：同一 {@code .fx} 的并发数量有上限，超出的请求直接丢弃而不是无限叠加——
 *       高频技能或几十只生物同时放技能时，表现会退化而不是把帧率打穿。</li>
 * </ol>
 *
 * <p>这个类只会被客户端代码加载；通用（服务端也会加载）代码里不允许引用它。</p>
 */
public final class VfxRuntime {

    /** 单个 {@code .fx} 允许同时存在的运行时上限。 */
    private static final int MAX_PER_FX = 6;
    /** 全部特效同时存在的运行时上限（硬性保护）。 */
    private static final int MAX_TOTAL = 96;

    /** 已经确认加载失败的资源，避免重复尝试。 */
    private static final Map<ResourceLocation, Boolean> MISSING = new HashMap<>();

    private static final Deque<Handle> ACTIVE = new ArrayDeque<>();

    private VfxRuntime() {
    }

    /** 一个正在播放的特效句柄。 */
    public static final class Handle {
        private final ResourceLocation fxId;
        private final VfxWorldExecutor executor;
        private final boolean autoRemove;
        private boolean dead;

        private Handle(ResourceLocation fxId, VfxWorldExecutor executor, boolean autoRemove) {
            this.fxId = fxId;
            this.executor = executor;
            this.autoRemove = autoRemove;
        }

        public ResourceLocation fxId() {
            return fxId;
        }

        public VfxWorldExecutor executor() {
            return executor;
        }

        public boolean isAlive() {
            if (dead) {
                return false;
            }
            FXRuntime runtime = executor.getRuntime();
            return runtime != null && runtime.isValid() && !runtime.isFinished();
        }

        /** 主动结束这个特效。 */
        public void stop() {
            if (dead) {
                return;
            }
            dead = true;
            FXRuntime runtime = executor.getRuntime();
            if (runtime != null && runtime.isValid()) {
                runtime.destroy(true);
            }
        }
    }

    /**
     * 在世界坐标播放一份特效。
     *
     * @param level     客户端世界
     * @param fxId      资源 id，对应 {@code assets/<ns>/fx/<path>.fx}
     * @param pos       世界坐标
     * @param scale     整体缩放
     * @param autoRemove 特效自然播完后是否自动销毁（循环特效传 false，由调用方负责 stop）
     * @return 句柄；资源缺失或超过上限时返回 null
     */
    public static Handle play(Level level, ResourceLocation fxId, Vec3 pos, float scale, boolean autoRemove) {
        if (level == null || fxId == null) {
            return null;
        }
        if (MISSING.containsKey(fxId)) {
            return null;
        }
        FX fx;
        try {
            fx = FXHelper.getFX(fxId);
        } catch (RuntimeException e) {
            MISSING.put(fxId, Boolean.TRUE);
            Spd.LOGGER.warn("[spd-vfx] 特效 {} 加载失败，本次会话内不再尝试", fxId, e);
            return null;
        }
        if (fx == null) {
            MISSING.put(fxId, Boolean.TRUE);
            Spd.LOGGER.warn("[spd-vfx] 缺少特效资源 {}（应在 assets/{}/fx/{}.fx）",
                    fxId, fxId.getNamespace(), fxId.getPath());
            return null;
        }
        sweep();
        if (ACTIVE.size() >= MAX_TOTAL) {
            if (VfxLayerConfig.debugLog()) {
                Spd.LOGGER.debug("[spd-vfx] 运行时已达上限 {}，丢弃 {}", MAX_TOTAL, fxId);
            }
            return null;
        }
        int same = 0;
        for (Handle handle : ACTIVE) {
            if (handle.fxId.equals(fxId)) {
                same++;
            }
        }
        if (same >= MAX_PER_FX) {
            if (VfxLayerConfig.debugLog()) {
                Spd.LOGGER.debug("[spd-vfx] 特效 {} 并发数已达上限 {}，丢弃", fxId, MAX_PER_FX);
            }
            return null;
        }
        VfxWorldExecutor executor = new VfxWorldExecutor(fx, level, pos);
        executor.setAllowMulti(true);
        executor.setAutoRemoveOnFinish(autoRemove);
        float s = scale * VfxLayerConfig.intensity();
        executor.setScale(new org.joml.Vector3f(s, s, s));
        executor.start();
        Handle handle = new Handle(fxId, executor, autoRemove);
        ACTIVE.add(handle);
        if (VfxLayerConfig.debugLog()) {
            Spd.LOGGER.debug("[spd-vfx] + {} @ {} (scale={}, 活动={})", fxId, pos, s, ACTIVE.size());
        }
        return handle;
    }

    /** 播放一个“从实体位置出发、朝向给定方向”的特效（位置由调用方每 tick 更新）。 */
    public static Handle playAt(Level level, ResourceLocation fxId, Vec3 pos, float yaw, float pitch, float scale) {
        Handle handle = play(level, fxId, pos, scale, true);
        if (handle != null) {
            handle.executor().setRotationYXZ(yaw, pitch, 0.0F);
        }
        return handle;
    }

    /** 清理已经结束或已经失效的句柄。 */
    private static void sweep() {
        Iterator<Handle> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Handle handle = it.next();
            if (!handle.isAlive()) {
                if (!handle.dead) {
                    handle.dead = true;
                }
                it.remove();
            }
        }
    }

    /** 退出世界 / 切换维度时调用：销毁全部运行时。 */
    public static void clearAll() {
        for (Handle handle : ACTIVE) {
            handle.stop();
        }
        ACTIVE.clear();
    }

    /** 当前活动的特效数量（调试用）。 */
    public static int activeCount() {
        sweep();
        return ACTIVE.size();
    }

    /**
     * 把当前每个运行时的「特效 id → 每个发射器实际粒子数」打进日志（开发期排查用）。
     *
     * <p>调视觉效果时最需要的就是这份数字：粒子数暴增、某个图层尺寸失控、运行时没被回收，
     * 看一眼就知道是哪一个资源、哪一个图层。</p>
     */
    public static void debugDump(String tag) {
        sweep();
        for (Handle handle : ACTIVE) {
            FXRuntime runtime = handle.executor.getRuntime();
            if (runtime == null || !runtime.isValid()) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            for (IFXObject object : runtime.objects.values()) {
                if (object instanceof com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter emitter) {
                    if (sb.length() > 0) {
                        sb.append(", ");
                    }
                    sb.append(emitter.getName()).append('=').append(emitter.getParticleAmount());
                }
            }
            Spd.LOGGER.info("[spd-vfx] {} {} 粒子：{}", tag, handle.fxId, sb);
        }
    }

    /** 已登记的失败资源（调试用）。 */
    public static List<ResourceLocation> missingIds() {
        return new ArrayList<>(MISSING.keySet());
    }

    /** 运行时缓存是否已经加载过某个资源（判断资源是否存在的无副作用方式）。 */
    public static boolean exists(ResourceLocation fxId) {
        if (MISSING.containsKey(fxId)) {
            return false;
        }
        try {
            return FXHelper.getFX(fxId) != null;
        } catch (RuntimeException e) {
            MISSING.put(fxId, Boolean.TRUE);
            return false;
        }
    }
}
