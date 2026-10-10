package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.HatredProfile;
import com.example.spd.entity.ai.HatredTracker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/**
 * 感染末影人仇恨 AI 的<b>事件侧</b>：两件"死亡"引发的仇恨变化。
 *
 * <p>为什么这些必须单独放在事件监听器里，而不是写进 {@code GrievewraithEntity#tick}：</p>
 * <ol>
 *   <li><b>附近生物死亡 → 提高攻击欲望</b>（需求·特殊事件 1）："死亡"是一个瞬时事件，
 *       靠 tick 去轮询"这附近有没有谁死了"根本做不到 —— 要么每 tick 记一份实体名单做差集
 *       （贵且不可靠），要么漏掉。<b>事件驱动</b>是这里唯一正确的做法。</li>
 *   <li><b>目标杀了别的生物 → 短时间狂怒</b>（需求·特殊事件 1 的另一半）：同理，只有在
 *       {@code LivingDeathEvent} 里才能知道"杀人的是谁"，才能把怒火定向加到"抢了我猎物的那位"身上。</li>
 * </ol>
 *
 * <p>性能：只有死亡事件会触发，每次只在<b>死亡点周围</b>{@value #RADIUS} 格内查一次末影人，
 * 并且用 {@code getEntitiesOfClass(GrievewraithEntity.class, ...)} 直接按类型筛，正常玩法下
 * 命中的数量是 0～2 只。没有每 tick 扫描，也不会随世界里的生物总数增长。</p>
 *
 * <p>与 {@code GrudgeConversionEvents}（击杀转化）是两件不同的事，因此各占一个订阅者：
 * 那边关心"尸体要变成什么"，这边关心"活着的末影人因此更恨谁"，混在一起会让两个规则互相牵制。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class GrievewraithHatredEvents {

    /** 以死亡点为中心的影响半径（格）。比 FOLLOW_RANGE 略小：只有"眼前发生的事"才会刺激它。 */
    private static final double RADIUS = 16.0D;

    /** "目标杀了别的生物"点燃的狂怒时长（tick）：10 秒。 */
    private static final int RAGE_TICKS = 200;

    private GrievewraithHatredEvents() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(victim.level() instanceof ServerLevel server)) {
            return;
        }
        AABB area = victim.getBoundingBox().inflate(RADIUS);
        // 只有真的存在受影响的对象才继续，绝大多数死亡事件到这里就结束了。
        var witnesses = server.getEntitiesOfClass(GrievewraithEntity.class, area, LivingEntity::isAlive);
        if (witnesses.isEmpty()) {
            return;
        }
        var killer = event.getSource().getEntity();
        for (GrievewraithEntity wraith : witnesses) {
            if (wraith == victim || !wraith.isAlive()) {
                continue;
            }
            HatredTracker hatred = wraith.hatredTracker();
            // 附近死了东西：恨意上涨（需求·特殊事件 1）。
            hatred.onNearbyDeath();
            if (killer != null && killer != wraith && killer == wraith.getTarget()) {
                // 更刺激的一种：我盯着的目标当着我面杀了人 —— 立刻进入一段狂怒。
                hatred.enterRage(RAGE_TICKS);
                hatred.onTargetLost(HatredProfile.TARGET_DEATH_BONUS);
            } else if (killer instanceof Mob mob && mob != wraith && isHateableBy(wraith, mob)) {
                // 别的东西在眼前屠杀：把凶手也记进候选（下一轮扫描就会算它的分）。
                hatred.add(HatredProfile.NEARBY_DEATH_BONUS, 1.0D);
            }
        }
    }

    /** 与实体里的候选判定保持一致：非旁观者、活着、不是自己。 */
    private static boolean isHateableBy(GrievewraithEntity wraith, LivingEntity candidate) {
        return candidate != wraith
                && candidate.isAlive()
                && !candidate.isRemoved()
                && candidate.level() == wraith.level()
                && !(candidate instanceof net.minecraft.world.entity.player.Player player && player.isSpectator());
    }
}
