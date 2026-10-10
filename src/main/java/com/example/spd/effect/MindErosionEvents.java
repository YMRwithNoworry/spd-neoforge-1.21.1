package com.example.spd.effect;

import com.example.spd.Spd;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** 保留心智侵蚀状态本身的操作限制，梦人不再施加此状态或领域限制。 */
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
        if (isLocked(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (isLocked(player)) {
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

}
