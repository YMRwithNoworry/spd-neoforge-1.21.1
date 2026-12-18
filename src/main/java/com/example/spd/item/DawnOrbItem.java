package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.dimension.AfterlifeCommands;
import com.example.spd.entity.NewbornEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** A single-use companion orb that can recover after its Newborn is sacrificed. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class DawnOrbItem extends Item {
    private static final String COMPANION_UUID = "CompanionUuid";
    private static final String OWNER_UUID = "OwnerUuid";
    private static final String COOLDOWN = "Cooldown";
    private static final String PENDING_REWARD = "SpdPendingDawnOrb";
    private static final int COOLDOWN_TICKS = 30 * 20;
    private static final double SPAWN_RADIUS = 2.5D;

    public DawnOrbItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.fail(stack);
        }
        int cooldown = cooldown(stack);
        UUID companionId = companionId(stack);
        if (companionId != null) {
            NewbornEntity companion = findCompanion(serverPlayer, companionId);
            if (companion != null && recallCompanion(serverLevel, companion, serverPlayer)) {
                serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.END_PORTAL_SPAWN,
                        SoundSource.PLAYERS, 0.65F, 1.35F);
                return InteractionResultHolder.success(stack);
            }
            if (companion == null) {
                player.displayClientMessage(Component.translatable("message.spd.dawn_orb.already_summoned"), true);
                return InteractionResultHolder.fail(stack);
            }
            player.displayClientMessage(Component.translatable("message.spd.dawn_orb.no_space"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (cooldown > 0) {
            player.displayClientMessage(Component.translatable("message.spd.dawn_orb.cooldown",
                    Math.max(1, (cooldown + 19) / 20)), true);
            return InteractionResultHolder.fail(stack);
        }

        NewbornEntity companion = Spd.NEWBORN.get().create(serverLevel);
        if (companion == null || !placeNear(serverLevel, companion, serverPlayer)) {
            player.displayClientMessage(Component.translatable("message.spd.dawn_orb.no_space"), true);
            return InteractionResultHolder.fail(stack);
        }
        companion.configureCompanion(serverPlayer);
        if (!serverLevel.addFreshEntity(companion)) {
            return InteractionResultHolder.fail(stack);
        }
        setCompanion(stack, companion.getUUID(), serverPlayer.getUUID());
        serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.END_PORTAL_SPAWN,
                SoundSource.PLAYERS, 0.8F, 1.15F);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity entity, int slot,
            boolean selected) {
        if (!level.isClientSide() && cooldown(stack) > 0) {
            setCooldown(stack, cooldown(stack) - 1);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.dawn_orb.desc"));
    }

    public static void rewardPlayer(ServerPlayer player) {
        ItemStack orb = new ItemStack(Spd.DAWN_ORB.get());
        if (!player.addItem(orb)) {
            CompoundTag data = player.getPersistentData();
            data.putInt(PENDING_REWARD, data.getInt(PENDING_REWARD) + 1);
        }
    }

    public static void deliverPending(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        int pending = data.getInt(PENDING_REWARD);
        if (pending <= 0) {
            return;
        }
        Vec3 dropPosition = player.position().add(0.8D, 0.15D, 0.0D);
        for (int i = 0; i < pending; i++) {
            ItemStack orb = new ItemStack(Spd.DAWN_ORB.get(), 1);
            if (player.addItem(orb)) {
                continue;
            }
            ItemEntity item = new ItemEntity(player.level(), dropPosition.x, dropPosition.y, dropPosition.z, orb);
            item.setPickUpDelay(10);
            player.level().addFreshEntity(item);
        }
        data.remove(PENDING_REWARD);
    }

    public static void onCompanionDeath(ServerLevel level, UUID ownerId, UUID companionId) {
        if (ownerId == null) {
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null) {
            return;
        }
        for (ItemStack stack : allInventoryStacks(owner)) {
            if (!stack.is(Spd.DAWN_ORB.get()) || !companionId.equals(companionId(stack))) {
                continue;
            }
            clearCompanion(stack);
            setCooldown(stack, COOLDOWN_TICKS);
            return;
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && !player.level().dimension().equals(AfterlifeCommands.AFTERLIFE)) {
            deliverPending(player);
        }
    }

    public static boolean isDepleted(ItemStack stack) {
        return cooldown(stack) > 0;
    }

    public static boolean placeNear(ServerLevel level, NewbornEntity entity, ServerPlayer player) {
        Vec3 position = findNearbyPosition(level, entity, player);
        if (position == null) {
            return false;
        }
        entity.moveTo(position.x, position.y, position.z, player.getYRot(), 0.0F);
        return true;
    }

    private static boolean recallCompanion(ServerLevel targetLevel, NewbornEntity companion, ServerPlayer owner) {
        Vec3 position = findNearbyPosition(targetLevel, companion, owner);
        if (position == null) {
            return false;
        }
        companion.prepareForRecall();
        if (companion.level() == targetLevel) {
            companion.moveTo(position.x, position.y, position.z, owner.getYRot(), 0.0F);
            companion.setDeltaMovement(Vec3.ZERO);
            return true;
        }
        Entity transferred = companion.changeDimension(new DimensionTransition(targetLevel, position, Vec3.ZERO,
                owner.getYRot(), 0.0F, DimensionTransition.DO_NOTHING));
        return transferred instanceof NewbornEntity newborn && newborn.isAlive();
    }

    private static NewbornEntity findCompanion(ServerPlayer owner, UUID companionId) {
        for (ServerLevel level : owner.server.getAllLevels()) {
            Entity entity = level.getEntity(companionId);
            if (entity instanceof NewbornEntity newborn && newborn.isAlive() && newborn.isCompanion()
                    && newborn.isOwnedBy(owner.getUUID())) {
                return newborn;
            }
        }
        return null;
    }

    private static Vec3 findNearbyPosition(ServerLevel level, NewbornEntity entity, ServerPlayer player) {
        for (int step = 0; step < 8; step++) {
            double angle = step * Math.PI / 4.0D;
            Vec3 position = player.position().add(Math.cos(angle) * SPAWN_RADIUS, 0.0D,
                    Math.sin(angle) * SPAWN_RADIUS);
            BlockPos block = BlockPos.containing(position);
            if (!level.hasChunkAt(block) || !level.getWorldBorder().isWithinBounds(block)) {
                continue;
            }
            AABB bounds = entity.getBoundingBox().move(position.subtract(entity.position()));
            if (level.noCollision(entity, bounds) && !level.containsAnyLiquid(bounds)) {
                return position;
            }
        }
        return null;
    }

    private static List<ItemStack> allInventoryStacks(ServerPlayer player) {
        List<ItemStack> stacks = new java.util.ArrayList<>(player.getInventory().items);
        stacks.addAll(player.getInventory().offhand);
        return stacks;
    }

    private static CompoundTag copyData(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static UUID companionId(ItemStack stack) {
        CompoundTag data = copyData(stack);
        return data.hasUUID(COMPANION_UUID) ? data.getUUID(COMPANION_UUID) : null;
    }

    private static int cooldown(ItemStack stack) {
        return Math.max(0, copyData(stack).getInt(COOLDOWN));
    }

    public static float texturePredicate(ItemStack stack) {
        return isDepleted(stack) ? 1.0F : 0.0F;
    }

    private static void setCompanion(ItemStack stack, UUID companion, UUID owner) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            data.putUUID(COMPANION_UUID, companion);
            data.putUUID(OWNER_UUID, owner);
            data.remove(COOLDOWN);
        });
    }

    private static void clearCompanion(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            data.remove(COMPANION_UUID);
            data.remove(OWNER_UUID);
        });
    }

    private static void setCooldown(ItemStack stack, int ticks) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            if (ticks <= 0) {
                data.remove(COOLDOWN);
            } else {
                data.putInt(COOLDOWN, ticks);
            }
        });
    }
}
