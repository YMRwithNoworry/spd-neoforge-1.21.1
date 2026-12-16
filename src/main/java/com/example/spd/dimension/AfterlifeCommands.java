package com.example.spd.dimension;

import com.example.spd.Spd;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.example.spd.item.DawnOrbItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player entry and return commands for the empty Afterlife dimension. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class AfterlifeCommands {
    public static final ResourceKey<Level> AFTERLIFE = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "afterlife"));
    private static final String RETURN_DIMENSION = "SpdAfterlifeReturnDimension";
    private static final String RETURN_X = "SpdAfterlifeReturnX";
    private static final String RETURN_Y = "SpdAfterlifeReturnY";
    private static final String RETURN_Z = "SpdAfterlifeReturnZ";
    private static final String RETURN_YAW = "SpdAfterlifeReturnYaw";
    private static final String RETURN_PITCH = "SpdAfterlifeReturnPitch";

    private AfterlifeCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("spd")
                .then(Commands.literal("afterlife").executes(AfterlifeCommands::enter))
                .then(Commands.literal("return").executes(AfterlifeCommands::returnToSavedLocation)));
    }

    private static int enter(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (player.level().dimension().equals(AFTERLIFE)) {
            player.displayClientMessage(Component.translatable("message.spd.afterlife.already_here"), false);
            return 1;
        }
        ServerLevel target = context.getSource().getServer().getLevel(AFTERLIFE);
        if (target == null) {
            context.getSource().sendFailure(Component.translatable("message.spd.afterlife.dimension_unavailable"));
            return 0;
        }

        CompoundTag data = player.getPersistentData();
        data.putString(RETURN_DIMENSION, player.level().dimension().location().toString());
        data.putDouble(RETURN_X, player.getX());
        data.putDouble(RETURN_Y, player.getY());
        data.putDouble(RETURN_Z, player.getZ());
        data.putFloat(RETURN_YAW, player.getYRot());
        data.putFloat(RETURN_PITCH, player.getXRot());
        player.teleportTo(target, 0.5D, -63.0D, 0.5D, player.getYRot(), player.getXRot());
        player.displayClientMessage(Component.translatable("message.spd.afterlife.entered"), false);
        return 1;
    }

    private static int returnToSavedLocation(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!player.level().dimension().equals(AFTERLIFE)) {
            context.getSource().sendFailure(Component.translatable("message.spd.afterlife.not_here"));
            return 0;
        }
        CompoundTag data = player.getPersistentData();
        String dimensionId = data.getString(RETURN_DIMENSION);
        boolean hasSavedLocation = !dimensionId.isEmpty();
        ResourceLocation location = ResourceLocation.tryParse(dimensionId);
        ResourceKey<Level> destinationKey = location == null
                ? Level.OVERWORLD
                : ResourceKey.create(Registries.DIMENSION, location);
        MinecraftServer server = context.getSource().getServer();
        ServerLevel destination = server.getLevel(destinationKey);
        if (destination == null) {
            destination = server.overworld();
            hasSavedLocation = false;
        }
        if (destination == null) {
            context.getSource().sendFailure(Component.translatable("message.spd.afterlife.return_world_missing"));
            return 0;
        }

        double x = hasSavedLocation ? data.getDouble(RETURN_X) : destination.getSharedSpawnPos().getX() + 0.5D;
        double y = hasSavedLocation ? data.getDouble(RETURN_Y) : destination.getSharedSpawnPos().getY();
        double z = hasSavedLocation ? data.getDouble(RETURN_Z) : destination.getSharedSpawnPos().getZ() + 0.5D;
        float yaw = hasSavedLocation ? data.getFloat(RETURN_YAW) : player.getYRot();
        float pitch = hasSavedLocation ? data.getFloat(RETURN_PITCH) : player.getXRot();
        player.teleportTo(destination, x, y, z, yaw, pitch);
        DawnOrbItem.deliverPending(player);
        data.remove(RETURN_DIMENSION);
        data.remove(RETURN_X);
        data.remove(RETURN_Y);
        data.remove(RETURN_Z);
        data.remove(RETURN_YAW);
        data.remove(RETURN_PITCH);
        player.displayClientMessage(Component.translatable("message.spd.afterlife.returned"), false);
        return 1;
    }
}
