package com.example.spd.effect;

import com.example.spd.Spd;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/**
 * 怨骸末影相关的玩法限制。
 *
 * <p>两件事：</p>
 * <ol>
 *   <li>{@code spd:mind_erosion}「心智侵蚀」期间玩家<b>无法使用物品</b>（设计稿 §3.3 处决攻击的效果）；</li>
 *   <li>觉醒态的「怨恨领域」半径内<b>禁止传送类道具</b>（末影珍珠 / 紫颂果，设计稿 §6.2）。</li>
 * </ol>
 *
 * <p>与 {@code ThirstGameplayEvents} 的「干渴禁止用物品」是同一种拦截方式，但语义不同（那边是干渴，
 * 这边是心智侵蚀），所以单列一个订阅者而不是把两套条件塞进同一个判断里。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class MindErosionEvents {

    private MindErosionEvents() {
    }

    @SubscribeEvent
    public static void onUseItem(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && isLocked(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUsingItem(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof Player player && isLocked(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (isLocked(player) || isTeleportBlocked(player, event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (isLocked(player) || isTeleportBlocked(player, event.getItemStack())) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isLocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (isLocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (isLocked(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** 心智侵蚀期间不能做任何“主动操作”。 */
    private static boolean isLocked(Player player) {
        return player.hasEffect(Spd.MIND_EROSION.get());
    }

    /** 觉醒态怨恨领域内不能使用传送类道具。 */
    private static boolean isTeleportBlocked(Player player, ItemStack stack) {
        return (stack.is(Items.ENDER_PEARL) || stack.is(Items.CHORUS_FRUIT))
                && AwakenedGrievewraithEntity.isInsideAnyField(player);
    }
}
