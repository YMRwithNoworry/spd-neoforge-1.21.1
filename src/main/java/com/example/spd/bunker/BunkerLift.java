package com.example.spd.bunker;

import com.example.spd.Spd;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

public final class BunkerLift {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bunker"));
    private static final ResourceLocation B1 = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bunker/b1");
    private static final int B1_HEIGHT = 192;
    private final BunkerControlEntity control;
    private final BlockPos panel;
    private final AABB cabin;
    private final Set<UUID> prompted = new HashSet<>();
    private UUID passenger;
    private int travel;
    private int arrival;
    int surfaceY;

    BunkerLift(BunkerControlEntity control) {
        this.control = control;
        panel = control.getBlockPos();
        cabin = new AABB(panel.offset(-1, -1, 1)).expandTowards(2, 2, 2);
    }

    boolean available(Player player) {
        return travel == 0 && arrival == 0 && cabin.contains(player.position());
    }

    void depart(ServerPlayer player) {
        player.closeContainer();
        passenger = player.getUUID();
        travel = 60;
    }

    void tick(ServerLevel world) {
        if (travel > 0) {
            var rider = world.getPlayerByUUID(passenger);
            if (!(rider instanceof ServerPlayer player) || !player.isAlive() || !cabin.contains(player.position())) {
                travel = 0;
                prompted.clear();
                return;
            }
            if (travel == 60 && !gate(world, false)) {
                travel = 0;
                player.displayClientMessage(Component.translatable("gui.spd.unavailable"), true);
                return;
            }
            if (travel % 12 == 0) sound(world, SoundEvents.PISTON_CONTRACT, 0.55f);
            if (--travel == 0 && !transfer(world, player)) {
                player.displayClientMessage(Component.translatable("gui.spd.unavailable"), true);
                gate(world, true);
            }
            return;
        }
        if (arrival > 0) {
            if (--arrival == 0) gate(world, true);
            return;
        }
        if (world.getGameTime() % 4 != 0) return;
        var nearby = world.getEntitiesOfClass(ServerPlayer.class, cabin.expandTowards(0, 0, 4).inflate(0.5, 0, 0),
                player -> player.isAlive() && !player.isSpectator());
        gate(world, !nearby.isEmpty());
        prompted.removeIf(id -> nearby.stream().noneMatch(player -> player.getUUID().equals(id) && available(player)));
        for (var player : nearby) {
            if (available(player) && player.containerMenu == player.inventoryMenu && prompted.add(player.getUUID())) {
                BlockUIMenuType.openUI(player, panel);
            }
        }
    }

    private boolean transfer(ServerLevel world, ServerPlayer player) {
        boolean down = world.dimension() == Level.OVERWORLD;
        var target = world.getServer().getLevel(down ? DIMENSION : Level.OVERWORLD);
        if (target == null || (!down && world.dimension() != DIMENSION)) return false;
        BlockPos dest = panel.atY(down ? B1_HEIGHT : surfaceY);
        if (down && target.isEmptyBlock(dest) && target.isEmptyBlock(dest.below(2))) {
            var template = target.getStructureManager().get(B1);
            BlockPos origin = dest.offset(-6, -2, -1);
            if (template.isEmpty() || !template.get().placeInWorld(target, origin, origin,
                    new StructurePlaceSettings().setKnownShape(true), target.random, Block.UPDATE_CLIENTS)) return false;
        }
        if (!(target.getBlockEntity(dest) instanceof BunkerControlEntity other) || other.lift == null) return false;
        BunkerLift to = other.lift;
        if (to.travel > 0 || to.arrival > 0 || !target.getEntitiesOfClass(Player.class, to.cabin).isEmpty()
                || !target.noCollision(player, player.getBoundingBox().move(
                        dest.getX() + 0.5 - player.getX(), dest.getY() - 1 - player.getY(), dest.getZ() + 2.5 - player.getZ()))
                || !to.gate(target, false)) return false;
        if (down) {
            to.surfaceY = panel.getY();
            other.setChanged();
        }
        to.prompted.add(player.getUUID());
        to.arrival = 40;
        player.teleportTo(target, dest.getX() + 0.5, dest.getY() - 1, dest.getZ() + 2.5, 0, 0);
        sound(target, SoundEvents.PISTON_EXTEND, 0.55f);
        return true;
    }

    private boolean gate(ServerLevel world, boolean open) {
        var bottom = panel.offset(-1, -1, 4);
        var top = bottom.offset(2, 2, 0);
        if (!open) {
            if (world.getBlockState(bottom).is(Spd.LIFT_GATE.get())) return true;
            if (!world.getEntitiesOfClass(Player.class, new AABB(bottom).expandTowards(2, 2, 0)).isEmpty()) return false;
        } else {
            // Raise one row per proximity check, starting at the threshold.
            while (bottom.getY() <= top.getY() && !world.getBlockState(bottom).is(Spd.LIFT_GATE.get())) {
                bottom = bottom.above();
            }
            if (bottom.getY() > top.getY()) return true;
            top = top.atY(bottom.getY());
        }
        boolean changed = false;
        for (var pos : BlockPos.betweenClosed(bottom, top)) {
            var state = world.getBlockState(pos);
            if (open && state.is(Spd.LIFT_GATE.get())) {
                world.removeBlock(pos, false);
                changed = true;
            } else if (!open && state.isAir()) {
                world.setBlockAndUpdate(pos, Spd.LIFT_GATE.get().defaultBlockState());
                changed = true;
            }
        }
        if (changed && bottom.getY() == panel.getY() - 1) {
            sound(world, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, 0.65f);
        }
        return true;
    }

    private void sound(ServerLevel world, SoundEvent sound, float pitch) {
        world.playSound(null, panel.south(3), sound, SoundSource.BLOCKS, 0.9f, pitch);
    }
}
