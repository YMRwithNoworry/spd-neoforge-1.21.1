package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.block.GeneratorCarry;
import com.example.spd.block.entity.GeneratorBlockEntity;
import com.example.spd.network.PlaceGenerator;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class GeneratorCarryClient {
    private record Motion(boolean lowering, int start) {}
    private static final Map<Player, Motion> MOTIONS = new WeakHashMap<>();
    private static GeneratorBlockEntity model;
    private static boolean waitForRelease;

    private GeneratorCarryClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            model = null;
            MOTIONS.clear();
            waitForRelease = false;
            return;
        }
        MOTIONS.keySet().removeIf(player -> player.isRemoved() || !GeneratorCarry.carrying(player));
        if (!mc.options.keyUse.isDown()) waitForRelease = false;
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (GeneratorCarry.carrying(event.getEntity())) event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) return;
        if (event.isUseItem() && waitForRelease) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (!GeneratorCarry.carrying(player)) {
            if (event.isUseItem() && mc.hitResult instanceof BlockHitResult hit
                    && player.level().getBlockState(hit.getBlockPos()).is(Spd.GENERATOR.get())) {
                waitForRelease = true;
            }
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isUseItem()) {
            waitForRelease = true;
            PacketDistributor.sendToServer(PlaceGenerator.REQUEST);
        }
    }

    public static float lift(Player player, float partial) {
        boolean lowering = GeneratorCarry.lowering(player);
        var motion = MOTIONS.get(player);
        if (motion == null || motion.lowering != lowering) {
            motion = new Motion(lowering, player.tickCount);
            MOTIONS.put(player, motion);
        }
        float t = Mth.clamp((player.tickCount - motion.start + partial) / GeneratorCarry.ANIMATION_TICKS, 0, 1);
        float eased = t * t * (3 - 2 * t);
        return lowering ? 1 - eased : eased;
    }

    @SubscribeEvent
    public static void firstPerson(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || !GeneratorCarry.carrying(player)) return;
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float lift = lift(player, event.getPartialTick());
        pose.pushPose();
        pose.translate(0, -1.02 + 0.68 * lift, -0.96 + 0.22 * lift);
        pose.mulPose(Axis.XP.rotationDegrees(-12 + 19 * lift));
        draw(pose, buffers, light, event.getPartialTick(), .46F);
        if (mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                pose.translate(.23 * side, -.04, .06);
                pose.mulPose(Axis.YP.rotationDegrees(23 * side));
                pose.mulPose(Axis.XP.rotationDegrees(-68));
                pose.scale(.76F, 1.35F, .76F);
                pose.translate(side * 6F / 16, -11F / 16, 0);
                if (side == 1) renderer.renderRightHand(pose, buffers, light, player);
                else renderer.renderLeftHand(pose, buffers, light, player);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    @SubscribeEvent
    public static void thirdPerson(RenderPlayerEvent.Post event) {
        var player = event.getEntity();
        if (!GeneratorCarry.carrying(player) || player.isSpectator()) return;
        var pose = event.getPoseStack();
        float partial = event.getPartialTick();
        float lift = lift(player, partial);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)));
        pose.translate(0, .38 + .76 * lift, .78 - .23 * lift);
        pose.mulPose(Axis.XP.rotationDegrees(14 * (1 - lift)));
        draw(pose, event.getMultiBufferSource(), event.getPackedLight(), partial, .72F);
        pose.popPose();
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, int light, float partial, float scale) {
        var mc = Minecraft.getInstance();
        if (model == null || model.getLevel() != mc.level) {
            model = new GeneratorBlockEntity(BlockPos.ZERO, Spd.GENERATOR.get().defaultBlockState());
            model.setLevel(mc.level);
        }
        var renderer = mc.getBlockEntityRenderDispatcher().getRenderer(model);
        if (renderer == null) return;
        pose.pushPose();
        pose.scale(scale, scale, scale);
        pose.translate(-.5, -.5, -.5);
        renderer.render(model, partial, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
