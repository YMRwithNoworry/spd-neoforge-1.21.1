package com.example.spd.advancement;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;

/**
 * 用玩家 tick 兜底处理那些没有“原版触发器”可用的成就：
 *
 * <ul>
 *   <li>{@code spd:quicksilver_vent}：玩家在怨渊海群系中携带黯蚀液金粗品时发放；液金涌泉是
 *       地物而不是结构，原版 {@code minecraft:location} 无法直接判定它的位置。</li>
 *   <li>{@code spd:all_abyssal}：检查怨渊海支线是否全部完成。</li>
 * </ul>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class AdvancementEvents {

    private AdvancementEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Player player = event.player;
        if (!(player.level() instanceof ServerLevel level)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        if (player.tickCount % 20 == 0
                && level.getBiome(player.blockPosition()).is(SpdBiomes.ABYSSAL_GRUDGE_SEA)
                && hasRawLiquidGold(serverPlayer)) {
            SpdAdvancements.award(serverPlayer, SpdAdvancements.QUICKSILVER_VENT);
        }

        if (player.tickCount % 40 == 0
                && SpdAdvancements.areAllDone(serverPlayer, SpdAdvancements.ABYSSAL_ACHIEVEMENTS)) {
            SpdAdvancements.award(serverPlayer, SpdAdvancements.ALL_ABYSSAL);
        }
    }

    private static boolean hasRawLiquidGold(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())) {
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (!stack.isEmpty() && stack.is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())) {
                return true;
            }
        }
        return false;
    }
}
