package com.example.spd.entity.ai;

import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import com.example.spd.entity.GrudgeSense;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;

/**
 * 仇恨感知：把“按怨恨值锁定玩家”接到原版的最近目标搜索上。
 *
 * <p>爬噬者不依赖视觉（{@code mustSee = false}），先由父类挑出最近的玩家，再用
 * {@link GrudgeSense#isHostileTowards(Player)} 过滤：只有累积了足够怨恨值、或身上带着感染材料的
 * 玩家才会被锁定。玩家回到平静状态后 {@code canContinueToUse}（父类会回调 {@code canUse}）失败，
 * 目标被清空，爬噬者重新变回中立。</p>
 */
public class SenseGrudgeTargetGoal extends NearestAttackableTargetGoal<Player> {

    public SenseGrudgeTargetGoal(GrudgeRemainsCrawlerEntity crawler) {
        super(crawler, Player.class, false);
    }

    @Override
    public boolean canUse() {
        if (!super.canUse()) {
            return false;
        }
        return this.target instanceof Player player && GrudgeSense.isHostileTowards(player);
    }
}
