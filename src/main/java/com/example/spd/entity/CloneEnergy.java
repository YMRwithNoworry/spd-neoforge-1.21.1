package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class CloneEnergy extends Entity {
    private UUID destination;
    private int age;

    public CloneEnergy(EntityType<? extends CloneEnergy> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static boolean friendly(Entity attacker, Entity target) {
        return attacker != null && target != null && attacker.hasData(Spd.CLONE_SOURCE)
                && (target.hasData(Spd.CLONE_SOURCE) || target instanceof CloningChamber);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void preventTarget(LivingChangeTargetEvent event) {
        if (friendly(event.getEntity(), event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventDamage(LivingIncomingDamageEvent event) {
        if (friendly(event.getSource().getEntity(), event.getEntity())) event.setCanceled(true);
    }

    static void release(ServerLevel level, Mob clone) {
        var orb = new CloneEnergy(Spd.CLONE_ENERGY.get(), level);
        orb.destination = clone.getData(Spd.CLONE_SOURCE);
        orb.setPos(clone.getBoundingBox().getCenter());
        level.addFreshEntity(orb);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (++age > 200 || destination == null) {
            discard();
            return;
        }
        if (!(level.getEntity(destination) instanceof CloningChamber chamber) || !chamber.isAlive()) return;
        var delta = chamber.position().add(0, 1.85, 0).subtract(position());
        if (age <= 5) {
            setPos(position().add(0, .09, 0));
        } else if (delta.lengthSqr() < .36) {
            chamber.recoverEnergy();
            discard();
        } else {
            double speed = Math.min(delta.length(), Math.min(2, .12 * (age - 5)));
            setPos(position().add(delta.normalize().scale(speed)));
        }
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (destination != null) tag.putUUID("Destination", destination);
        tag.putInt("Age", age);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Destination")) destination = tag.getUUID("Destination");
        age = tag.getInt("Age");
    }
}
