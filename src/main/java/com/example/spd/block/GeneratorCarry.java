package com.example.spd.block;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class GeneratorCarry {
    public static final int ANIMATION_TICKS = 10;
    private static final ResourceLocation CARRY = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "carry_generator");
    private static final ResourceLocation LOWER = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "lower_generator");
    private static final String FINISH = "spdGeneratorFinish";
    private static final String TARGET = "spdGeneratorTarget";

    private GeneratorCarry() {}

    // Movement speed modifiers are synced to tracking clients and saved with the player.
    public static boolean carrying(Player player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && (speed.hasModifier(CARRY) || speed.hasModifier(LOWER));
    }

    public static boolean lowering(Player player) {
        return player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(LOWER);
    }

    private static void setPhase(Player player, ResourceLocation phase) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(CARRY);
        speed.removeModifier(LOWER);
        if (phase != null) {
            speed.addPermanentModifier(new AttributeModifier(phase, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    static void pickUp(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        if (!state.is(Spd.GENERATOR.get()) || !state.getValue(GeneratorBlock.ASSEMBLED)
                || carrying(player) || !player.mayBuild() || !level.mayInteract(player, pos)
                || !player.canInteractWithBlock(pos, 0) || !level.removeBlock(pos, false)) return;
        player.stopUsingItem();
        player.setShiftKeyDown(false);
        setPhase(player, CARRY);
        level.playSound(null, pos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 0.7F, 0.8F);
    }

    private static ItemStack assembledItem() {
        var stack = new ItemStack(Spd.GENERATOR_ITEM.get());
        stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(GeneratorBlock.ASSEMBLED, true));
        return stack;
    }

    private static boolean validGround(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        return player.mayBuild() && player.canInteractWithBlock(pos, 0) && level.isInWorldBounds(pos)
                && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(player, pos)
                && level.getBlockState(pos).canBeReplaced()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.isUnobstructed(Spd.GENERATOR.get().defaultBlockState(), pos,
                        CollisionContext.empty());
    }

    public static void putDown(ServerPlayer player) {
        if (!player.isAlive() || !carrying(player) || lowering(player)) return;
        var hit = player.pick(player.blockInteractionRange(), 1, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            var pos = block.getBlockPos().relative(block.getDirection());
            if (validGround(player, pos)) {
                player.getPersistentData().putLong(TARGET, pos.asLong());
                player.getPersistentData().putLong(FINISH, player.level().getGameTime() + ANIMATION_TICKS);
                setPhase(player, LOWER);
                return;
            }
        }
        player.displayClientMessage(Component.translatable("message.spd.generator_ground"), true);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || !carrying(player)) return;
        player.setShiftKeyDown(false);
        if (player.isUsingItem()) player.stopUsingItem();
        var data = player.getPersistentData();
        if (!lowering(player) || player.level().getGameTime() < data.getLong(FINISH)) return;
        var pos = BlockPos.of(data.getLong(TARGET));
        data.remove(FINISH);
        data.remove(TARGET);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, assembledItem(), hit);
        if (validGround(player, pos) && context.getClickedPos().equals(pos)
                && Spd.GENERATOR_ITEM.get().place(context).consumesAction()) {
            setPhase(player, null);
        } else {
            setPhase(player, CARRY);
            player.displayClientMessage(Component.translatable("message.spd.generator_ground"), true);
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.Clone event) {
        if (!carrying(event.getOriginal())) return;
        if (event.isWasDeath()) {
            setPhase(event.getEntity(), null);
            event.getEntity().getInventory().placeItemBackInInventory(assembledItem());
        } else {
            setPhase(event.getEntity(), CARRY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blockUse(PlayerInteractEvent.RightClickBlock event) {
        if (carrying(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blockUse(PlayerInteractEvent.RightClickItem event) {
        if (carrying(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blockUse(PlayerInteractEvent.EntityInteract event) {
        if (carrying(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blockUse(PlayerInteractEvent.EntityInteractSpecific event) {
        if (carrying(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blockUse(PlayerInteractEvent.LeftClickBlock event) {
        if (carrying(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (carrying(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void use(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && carrying(player)) event.setCanceled(true);
    }
}
