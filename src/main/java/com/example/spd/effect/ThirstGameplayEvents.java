package com.example.spd.effect;

import com.example.spd.Spd;
import com.example.spd.entity.BranchControl;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class ThirstGameplayEvents {
    private ThirstGameplayEvents() {
    }

    @SubscribeEvent
    public static void onUseItem(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player
                && isBlockedUse(player, event.getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUsingItem(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof Player player
                && isBlockedUse(player, event.getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (isBlockedUse(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack heldItem = event.getItemStack();
        Block clickedBlock = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (isThirsty(event.getEntity()) && (clickedBlock instanceof CakeBlock || clickedBlock instanceof CandleCakeBlock)) {
            event.setCanceled(true);
        } else if (blockedTool(event.getEntity(), heldItem)) {
            event.setUseItem(TriState.FALSE);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (blockedTool(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (blockedTool(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (blockedTool(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (blockedTool(event.getEntity(), event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (blockedTool(event.getEntity(), event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    private static boolean isThirsty(Player player) {
        return player.hasEffect(Spd.THIRST);
    }

    private static boolean isBlockedUse(Player player, ItemStack stack) {
        return isThirsty(player) && stack.has(DataComponents.FOOD) || blockedTool(player, stack);
    }

    private static boolean blockedTool(Player player, ItemStack stack) {
        return isThirsty(player) && isTool(stack)
                || player.hasEffect(Spd.BEWILDERMENT) && BranchControl.restricted(stack);
    }

    private static boolean isTool(ItemStack stack) {
        return stack.has(DataComponents.TOOL)
                || stack.getItem() instanceof ProjectileWeaponItem
                || stack.is(Items.FISHING_ROD)
                || stack.is(Items.FLINT_AND_STEEL)
                || stack.is(Items.BRUSH)
                || stack.is(Items.SPYGLASS)
                || stack.is(Items.SHIELD);
    }
}
