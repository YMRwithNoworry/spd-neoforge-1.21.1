package com.example.spd.client.vfx;

import com.example.spd.Spd;
import com.example.spd.fx.SkillVfxDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端 VFX 装配点（client-only）。
 *
 * <p>负责三件事：</p>
 * <ol>
 *   <li>把 {@link SkillVfxDispatcher} 的处理函数接上（通用代码里不能出现 Photon2 类型）。</li>
 *   <li>每客户端 tick 推进技能演出（{@link VfxClient#tick()}）。</li>
 *   <li>退出世界时清空运行时与后处理状态，避免 {@code FXRuntime} 泄漏到下一个世界。</li>
 * </ol>
 *
 * <p>与已有的 {@code GrievewraithEyeFx} 一致：检测到与 Photon2 冲突的性能模组（particle_core）时
 * 整体禁用，而不是把客户端崩掉。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VfxClientSetup {

    private static final String PARTICLE_CORE_MOD_ID = "particle_core";
    /** 开发期自检脚本文本（空 = 关闭）。 */
    private static final String SELFTEST = System.getProperty("spd.vfx.selfTest", "");
    /**
     * 开发期压力自检：每 N tick 轮着放一个技能，把运行时并发顶满。
     *
     * <p>对应验收清单里的「技能重复触发」「多实体同时释放」「低性能环境」三条 ——
     * 如果限流或生命周期有问题，这里必然暴露（运行时数失控 / 卡帧 / 泄漏）。</p>
     */
    private static final int STRESS_INTERVAL = Integer.getInteger("spd.vfx.stress", 0);
    /** 自检/压力模式共用的「进世界之后的 tick 数」，只用来定日志节奏。 */
    private static int tickClock;
    private static int selfTestTick;
    /** 压力自检自己的 tick 计数 —— 不能复用 selfTestTick：只开压力模式时那个永远是 0。 */
    private static int stressTick;
    private static int stressPeak;
    private static int stressFired;

    private VfxClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded(PARTICLE_CORE_MOD_ID)) {
            Spd.LOGGER.warn("[spd-vfx] 检测到 {}，它与 Photon2 不兼容，技能特效已自动禁用。", PARTICLE_CORE_MOD_ID);
            return;
        }
        SkillVfxDispatcher.setHandler(VfxClientSetup::handleSkill);
        NeoForge.EVENT_BUS.addListener(VfxClientSetup::onClientTick);
        NeoForge.EVENT_BUS.addListener(VfxClientSetup::onRenderGui);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload unload) -> {
            VfxRuntime.clearAll();
            VfxClient.clear();
            VfxPostFx.clear();
        });
        Spd.LOGGER.info("[spd-vfx] 技能特效已就绪：{} 个技能编排，层开关={}",
                com.example.spd.vfx.SpdVfxSkills.all().size(), VfxLayerConfig.describe());
    }

    private static void onRenderGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        VfxPostFx.render(event.getGuiGraphics());
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        boolean selfTest = !SELFTEST.isEmpty() || STRESS_INTERVAL > 0;
        if (minecraft.isPaused() && !selfTest) {
            return;
        }
        tickClock++;
        if (selfTest) {
            // 单人游戏在窗口失去焦点时会暂停整局，粒子引擎也跟着停 —— 自动化测试时窗口从来不是前台，
            // 于是自检永远跑不起来。开发自检模式下关掉这个行为。
            minecraft.options.pauseOnLostFocus = false;
        }
        VfxClient.tick();
        VfxPostFx.tick();
        runSelfTest(minecraft);
        runStressTest(minecraft);
        // 每 20 tick 打一次「特效 id → 每个发射器实际粒子数」，排查粒子暴增 / 运行时泄漏用。
        if (selfTest && tickClock % 20 == 0) {
            VfxRuntime.debugDump("t" + tickClock);
        }
    }

    /**
     * 开发期自检：设置 {@code -Dspd.vfx.selfTest=<技能id>[,<技能id>…]} 时，
     * 进入世界后把列出的技能在玩家身上依次演一遍，便于一次启动就看清所有技能。
     */
    private static void runSelfTest(Minecraft minecraft) {
        String spec = SELFTEST;
        if (spec.isEmpty() || minecraft.player == null) {
            return;
        }
        selfTestTick++;
        if (selfTestTick < 40) {
            return;
        }
        if (selfTestTick == 40) {
            // 自检时把时间调到正午：夜里截图只能看到一片黑，判断不了特效本身的好坏。
            // 必须同时改「集成服务器」那一侧 —— 只改客户端 level 会被服务端的时间同步覆盖回去。
            if (minecraft.level != null) {
                minecraft.level.setDayTime(6000L);
            }
            var server = minecraft.getSingleplayerServer();
            if (server != null) {
                for (var level : server.getAllLevels()) {
                    level.setDayTime(6000L);
                }
            }
        }
        String[] ids = spec.split(",");
        int perSkill = 140;
        int index = (selfTestTick - 40) / perSkill;
        if (index >= ids.length) {
            return;
        }
        int into = (selfTestTick - 40) % perSkill;
        String id = ids[index].trim();
        // 截图时机按技能**自身时长**取比例，而不是写死 t26/t56。
        // 写死的话长技能（神经网络 240 tick、伪装爆裂 100 tick）的关键时刻永远截不到 ——
        // 伪装爆裂要到第 84 tick 才炸开，t56 那张图里当然什么都没有。
        VfxSkill skill = com.example.spd.vfx.SpdVfxSkills.get(id);
        int duration = skill != null ? skill.durationTicks() : 80;
        for (int phase = 0; phase < SHOT_PHASES.length; phase++) {
            if (into == Math.max(6, Math.round(duration * SHOT_PHASES[phase]))) {
                grabScreenshot("vfx-" + id + "-p" + (phase + 1));
                return;
            }
        }
        if (into != 0) {
            return;
        }
        // 上一次自检的常驻特效（领域/日蚀/凝视）在这里收掉，免得几个技能叠在一起看不清。
        for (String previous : ids) {
            handleSkill(previous.trim(), minecraft.player, Vec3.ZERO, new Vec3(0, 0, 1), Vec3.ZERO, 1.0F, 0L, true);
        }
        var player = minecraft.player;
        // 放在玩家正前方 6 格、贴地面的位置：这是技能在真实战斗里的样子。
        // 如果直接放在脚下，摄像机会落在爆发范围内，截出来的图只会是一片糊住视野的粒子。
        Vec3 forward = player.getLookAngle();
        Vec3 flat = new Vec3(forward.x, 0.0, forward.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 origin = player.position().add(flat.scale(6.0)).add(0, 1.0, 0);
        Vec3 target = origin.add(flat.scale(8.0));
        Spd.LOGGER.info("[spd-vfx] 自检播放 {} @ {}", id, origin);
        // caster 必须传 null：CASTER 锚点取的是「施法者眼睛位置」，而在自检里施法者就是玩家自己 ——
        // 特效会被生在摄像机内部，截出来的图是一整片糊在镜头上的面片。传 null 时锚点回落到原点，
        // 也就是前方 6 格那个真实技能位置。
        handleSkill(id, null, origin, flat, target, 1.0F, 12345L + index, false);
    }

    /**
     * 压力自检：每 {@link #STRESS_INTERVAL} tick 换一个技能放一次，一直循环。
     *
     * <p>它故意不做任何等待、也不停掉上一个技能，所以运行时会一路顶到
     * {@link VfxRuntime} 的并发上限。结束时把峰值打进日志，用来确认限流真的生效了。</p>
     */
    private static void runStressTest(Minecraft minecraft) {
        if (STRESS_INTERVAL <= 0 || minecraft.player == null) {
            return;
        }
        stressTick++;
        if (stressTick < 60) {
            return;
        }
        int active = VfxRuntime.activeCount();
        if (active > stressPeak) {
            stressPeak = active;
        }
        if (stressTick % STRESS_INTERVAL != 0) {
            return;
        }
        var player = minecraft.player;
        Vec3 forward = player.getLookAngle();
        Vec3 flat = new Vec3(forward.x, 0.0, forward.z);
        flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
        Vec3 origin = player.position().add(flat.scale(6.0)).add(0, 1.0, 0);
        var ids = com.example.spd.vfx.SpdVfxSkills.ids();
        String id = ids.get(stressFired % ids.size());
        stressFired++;
        handleSkill(id, null, origin, flat, origin.add(flat.scale(8.0)), 1.0F, 999L + stressFired, false);
        if (stressFired % 8 == 0) {
            Spd.LOGGER.info("[spd-vfx] 压力自检：已放 {} 次，当前运行时 {} 个，峰值 {} 个",
                    stressFired, active, stressPeak);
        }
    }

    /** 截图时机（占技能总时长的比例）：蓄力 / 爆发 / 残留 三个阶段各一张。 */
    private static final float[] SHOT_PHASES = {0.35F, 0.62F, 0.88F};

    /** 把当前画面存到游戏目录下的 {@code vfx-selftest/} 里。 */
    private static void grabScreenshot(String name) {
        try {
            net.minecraft.client.Screenshot.grab(
                    Minecraft.getInstance().gameDirectory,
                    name + ".png",
                    Minecraft.getInstance().getMainRenderTarget(),
                    message -> Spd.LOGGER.info("[spd-vfx] 自检截图已保存到 screenshots/{}.png", name));
        } catch (Throwable t) {
            Spd.LOGGER.error("[spd-vfx] 自检截图失败", t);
        }
    }

    private static void handleSkill(
            String skillId,
            @Nullable Entity caster,
            Vec3 origin,
            Vec3 direction,
            Vec3 target,
            float power,
            long seed,
            boolean stop) {
        if (stop) {
            VfxClient.stopSkill(skillId, caster);
            VfxPostFx.stopSkill(skillId);
            return;
        }
        VfxSkill skill = com.example.spd.vfx.SpdVfxSkills.get(skillId);
        if (skill == null) {
            Spd.LOGGER.warn("[spd-vfx] 未知技能 id {}，忽略", skillId);
            return;
        }
        VfxClient.play(skill, new VfxClient.Context(
                caster != null ? caster.getId() : -1,
                caster,
                origin,
                direction,
                target.equals(Vec3.ZERO) ? null : target,
                groundOf(origin),
                seed,
                Math.max(0.05F, power)));
        VfxPostFx.begin(skill, origin, target, power);
    }

    /** 原点下方的地面位置（客户端版本，用于地面型特效）。 */
    private static Vec3 groundOf(Vec3 origin) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return origin;
        }
        net.minecraft.core.BlockPos base = net.minecraft.core.BlockPos.containing(origin);
        for (int i = 0; i <= 5; i++) {
            net.minecraft.core.BlockPos pos = base.below(i);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return new Vec3(origin.x, pos.getY() + 1.0, origin.z);
            }
        }
        return origin;
    }

    /** 供命令使用：按 id 找资源是否可用。 */
    public static boolean fxAvailable(ResourceLocation id) {
        return VfxRuntime.exists(id);
    }
}
