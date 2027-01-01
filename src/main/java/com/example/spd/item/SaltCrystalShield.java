package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornSummons;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SaltCrystalShield {
    public static final ResourceKey<DamageType> CONTACT = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "salt_shield"));
    private static final double RADIUS = 1.5;

    private SaltCrystalShield() {}

    private static ItemStack fuel(Player player) {
        if (!player.isAlive() || player.isSpectator()
                || !player.getItemBySlot(EquipmentSlot.CHEST).is(Spd.SALT_CRYSTAL_CHESTPLATE.get())
                || !player.getItemBySlot(EquipmentSlot.HEAD).is(Spd.SALT_CRYSTAL_HELMET.get())
                || !player.getItemBySlot(EquipmentSlot.LEGS).is(Spd.SALT_CRYSTAL_LEGGINGS.get())
                || !player.getItemBySlot(EquipmentSlot.FEET).is(Spd.SALT_CRYSTAL_BOOTS.get())) return ItemStack.EMPTY;
        for (var stack : player.getInventory().items) {
            if (stack.is(Spd.SALT_CRYSTAL.get())) return stack;
        }
        var offhand = player.getOffhandItem();
        return offhand.is(Spd.SALT_CRYSTAL.get()) ? offhand : ItemStack.EMPTY;
    }

    private static void sync(Player player, boolean active) {
        if (active != (player.hasData(Spd.SALT_SHIELD) && player.getData(Spd.SALT_SHIELD))) {
            player.setData(Spd.SALT_SHIELD, active);
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean active = !fuel(player).isEmpty();
        sync(player, active);
        if (!active) return;

        Vec3 center = player.getBoundingBox().getCenter();
        var level = player.serverLevel();
        var area = AABB.ofSize(center, RADIUS * 2, RADIUS * 2, RADIUS * 2);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area)) {
            if (!mob.isAlive() || (!(mob instanceof Enemy) && mob.getTarget() != player)
                    || player.isAlliedTo(mob) || mob.isAlliedTo(player) || NewbornSummons.isProtectedTarget(mob, player)
                    || mob.getBoundingBox().distanceToSqr(center) > RADIUS * RADIUS) continue;

            mob.hurt(new DamageSource(level.registryAccess().holderOrThrow(CONTACT), player), 1F);
            Vec3 outward = mob.getBoundingBox().getCenter().subtract(center);
            if (outward.horizontalDistanceSqr() < .0001) outward = Vec3.directionFromRotation(0, player.getYRot());
            Vec3 push = outward.multiply(1, 0, 1).normalize().scale(.065);
            mob.push(push.x, 0, push.z);
        }
    }

    public static boolean intercept(Player player, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean ranged = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
        if (!ranged && (!(source.getEntity() instanceof LivingEntity attacker) || attacker == player)) return false;
        ItemStack crystal = fuel(player);
        if (crystal.isEmpty() || (!ranged && player.getRandom().nextFloat() >= .8F)) return false;

        crystal.shrink(1);
        player.getInventory().setChanged();
        if (crystal.isEmpty()) sync(player, !fuel(player).isEmpty());
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, .8F, 1.15F);
        return true;
    }
}
