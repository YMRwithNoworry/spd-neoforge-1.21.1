package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class BloodthirstSickleItem extends SwordItem implements GeoItem {
    private static final float THROW_SPEED = 2.6F;
    private static final ResourceLocation COMBO_SPEED = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "sickle_combo");
    private static final int COMBO_TICKS = 60;
    private static final int MAX_STACKS = 5;
    private static final Map<Player, Combo> COMBOS = new WeakHashMap<>();

    private record Combo(ItemStack weapon, int stacks, int lastHit) {
        boolean active(Player player) {
            return player.isAlive() && player.getMainHandItem() == weapon && !weapon.isEmpty()
                    && player.tickCount - lastHit < COMBO_TICKS;
        }
    }

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public BloodthirstSickleItem(Properties properties) {
        super(Tiers.DIAMOND, properties.attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4.0F, -2.4F)));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean hit = super.hurtEnemy(stack, target, attacker);
        if (hit && attacker instanceof Player player && player.level() instanceof ServerLevel
                && player.getMainHandItem() == stack) {
            Combo previous = COMBOS.get(player);
            int stacks = previous != null && previous.active(player) ? Math.min(MAX_STACKS, previous.stacks + 1) : 1;
            COMBOS.put(player, new Combo(stack, stacks, player.tickCount));
            AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
            if (speed != null) {
                speed.addOrUpdateTransientModifier(new AttributeModifier(
                        COMBO_SPEED, stacks * 0.2D, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        return hit;
    }

    @SubscribeEvent
    public static void tickCombo(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        Combo combo = COMBOS.get(player);
        if (combo != null && !combo.active(player)) clearCombo(player);
    }

    private static void clearCombo(Player player) {
        if (COMBOS.remove(player) == null) return;
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (speed != null) speed.removeModifier(COMBO_SPEED);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            BloodthirstSickleEntity sickle = new BloodthirstSickleEntity(serverLevel, player);
            sickle.setItem(stack.copy());
            int returnSlot = hand == InteractionHand.MAIN_HAND
                    ? player.getInventory().selected
                    : BloodthirstSickleEntity.RETURN_TO_OFFHAND;
            sickle.prepareReturn(returnSlot);
            sickle.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, THROW_SPEED, 0.0F);
            if (serverLevel.addFreshEntity(sickle)) {
                if (hand == InteractionHand.MAIN_HAND) clearCombo(player);
                player.setItemInHand(hand, ItemStack.EMPTY);
                player.awardStat(Stats.ITEM_USED.get(this));
                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.85F, 1.25F);
                return InteractionResultHolder.sidedSuccess(ItemStack.EMPTY, false);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.bloodthirst_sickle.desc"));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
