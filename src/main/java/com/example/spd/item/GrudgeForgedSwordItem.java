package com.example.spd.item;

import com.example.spd.entity.GrievewraithEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A grudge-forged sword gives players a short, readable counter window against wraith teleports.
 */
public class GrudgeForgedSwordItem extends SwordItem {
    private static final int DISRUPTION_COOLDOWN_TICKS = 20;

    public GrudgeForgedSwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean hurt = super.hurtEnemy(stack, target, attacker);
        if (hurt && target instanceof GrievewraithEntity wraith && attacker instanceof Player player) {
            wraith.disruptByGrudgeForgedWeapon(player);
            player.getCooldowns().addCooldown(this, DISRUPTION_COOLDOWN_TICKS);
        }
        return hurt;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.grudge_forged_sword.desc"));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
