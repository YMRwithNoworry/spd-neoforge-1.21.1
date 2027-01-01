package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornSummons;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SaltNunchakuItem extends SwordItem implements GeoItem {
    private static final ResourceLocation SPIN = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "nunchaku_spin");
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, SPIN);
    private static final float TURNS_PER_SECOND = 1.5F;
    private static final double RANGE = 2.5;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.pearl_nunchaku.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.pearl_nunchaku.walk");
    private static final RawAnimation SWING = RawAnimation.begin().thenPlay("animation.pearl_nunchaku.swing");
    private static final RawAnimation ROTATE = RawAnimation.begin().thenLoop("animation.pearl_nunchaku.fp_spin");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public SaltNunchakuItem(Properties properties) {
        super(Tiers.IRON, properties.attributes(SwordItem.createAttributes(Tiers.IRON, 1, -.8F)
                .withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "nunchaku_reach"),
                        -.25, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    public static float spinPhase(Player player, float partialTick) {
        return (player.getTicksUsingItem() + partialTick) * TURNS_PER_SECOND * Mth.TWO_PI / 20;
    }

    public static boolean spinning(Player player) {
        return player.isAlive() && player.isUsingItem() && player.getUseItem().is(Spd.SALT_NUNCHAKU.get());
    }

    @SubscribeEvent
    public static void updateSpeed(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (!spinning(player)) {
            if (speed.hasModifier(SPIN)) speed.removeModifier(SPIN);
            return;
        }
        int ticks = Math.min(100, player.getTicksUsingItem());
        double bonus = .2 + .003 * ticks;
        var current = speed.getModifier(SPIN);
        if (current == null || current.amount() != bonus) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(SPIN, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static boolean inFront(Player player, LivingEntity attacker) {
        Vec3 offset = attacker.getBoundingBox().getCenter().subtract(player.getBoundingBox().getCenter());
        return player.getLookAngle().dot(offset) > 0;
    }

    @SubscribeEvent
    public static void guard(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DAMAGE)) {
            event.setInvulnerabilityTicks(event.getEntity().invulnerableTime);
        }
        if (event.getEntity() instanceof Player player && spinning(player)
                && event.getSource().getEntity() instanceof LivingEntity attacker && inFront(player, attacker)) {
            event.setAmount(event.getAmount() * .5F);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (level.isClientSide || !(user instanceof Player player) || remaining % 5 != 0) return;
        Vec3 center = player.getBoundingBox().getCenter();
        DamageSource source = new DamageSource(level.registryAccess().holderOrThrow(DAMAGE), player);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(RANGE))) {
            if (!mob.isAlive() || (!(mob instanceof Enemy) && mob.getTarget() != player)
                    || mob.isAlliedTo(player) || player.isAlliedTo(mob) || NewbornSummons.isProtectedTarget(mob, player)
                    || mob.getBoundingBox().distanceToSqr(center) > RANGE * RANGE
                    || !inFront(player, mob) || !player.hasLineOfSight(mob)) continue;
            mob.hurt(source, 4F);
            mob.knockback(.25, player.getX() - mob.getX(), player.getZ() - mob.getZ());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.spd.salt_nunchaku.desc"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 0, state -> {
            RawAnimation motion = IDLE;
            if (state.getData(DataTickets.ENTITY) instanceof Player player) {
                ItemStack held = state.getData(DataTickets.ITEMSTACK);
                if (spinning(player) && player.getUseItem() == held) motion = ROTATE;
                else if (player.swinging && player.getItemInHand(player.swingingArm) == held) motion = SWING;
                else if (player.walkAnimation.isMoving()) motion = WALK;
            }
            // Fit the supplied 25-tick swing into the vanilla six-tick hand swing.
            state.getController().setAnimationSpeed(motion == SWING ? 25D / 6 : motion == ROTATE ? TURNS_PER_SECOND : 1);
            return state.setAndContinue(motion);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
