package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.item.SaltNunchakuItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class SaltNunchakuRenderer extends WeaponItemRenderer<SaltNunchakuItem> {
    public static final ResourceLocation ICON_MODEL = id("item/salt_nunchaku_icon");
    public static final SaltNunchakuRenderer INSTANCE = new SaltNunchakuRenderer();

    private Player holder;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, path);
    }

    private SaltNunchakuRenderer() {
        super(new Model(), ICON_MODEL);
    }

    @SubscribeEvent
    public static void compensateUseSlowdown(MovementInputUpdateEvent event) {
        // LocalPlayer multiplies both axes by 0.2 immediately after this event.
        if (SaltNunchakuItem.spinning(event.getEntity()) && !event.getEntity().isPassenger()) {
            event.getInput().forwardImpulse *= 5;
            event.getInput().leftImpulse *= 5;
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                             MultiBufferSource buffers, int light, int overlay) {
        holder = findHolder(context, stack);
        poses.pushPose();
        try {
            boolean rotating = holder != null && holder.getUseItem() == stack && SaltNunchakuItem.spinning(holder);
            if (context.firstPerson()) {
                if (rotating) moveWrist(poses, context, holder);
                renderGrip(context, poses, buffers, light);
            } else if (rotating) {
                // Cancel the raised arm's quarter turn around the grip, keeping the wrist motion.
                poses.translate(.5F, .5F, .5F);
                poses.mulPose(Axis.XP.rotationDegrees(-90));
                poses.translate(-.5F, -.5F, -.5F);
            }
            super.renderByItem(stack, context, poses, buffers, light, overlay);
        } finally {
            poses.popPose();
            holder = null;
        }
    }

    private static Player findHolder(ItemDisplayContext context, ItemStack stack) {
        var mc = Minecraft.getInstance();
        if (context.firstPerson()) return mc.player;
        if (mc.level == null || (context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) return null;
        for (var player : mc.level.players()) {
            if (player.getMainHandItem() == stack || player.getOffhandItem() == stack) return player;
        }
        return null;
    }

    private static void moveWrist(PoseStack poses, ItemDisplayContext context, Player player) {
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float phase = SaltNunchakuItem.spinPhase(player, partial);
        float side = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ? 1 : -1;
        float x = Mth.cos(phase);
        float y = Mth.sin(phase);
        // Move the hand and grip together, with a forward thrust on the downswing.
        poses.translate(.5F + side * .105F * x, .51F + .08F * y, .43F - .07F * x);
        poses.mulPose(Axis.ZP.rotationDegrees(side * 9 * y));
        poses.mulPose(Axis.XP.rotationDegrees(-7 + 5 * x));
        poses.translate(-.5F, -.51F, -.5F);
    }

    private static void renderGrip(ItemDisplayContext context, PoseStack poses, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isInvisible()
                || !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        boolean right = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        int side = right ? 1 : -1;
        poses.pushPose();
        // Match the distal end of the skin arm to GeckoLib's grip pivot.
        poses.translate(.5F + side * .055F, .49F, .5F);
        poses.mulPose(Axis.YP.rotationDegrees(25 * side));
        poses.mulPose(Axis.XP.rotationDegrees(-65));
        // Extend the shoulder behind the near plane, keeping the hand at the same anchor.
        poses.scale(1.08F, 1.72F, 1.08F);
        poses.translate(side * 6F / 16, -11.1F / 16, 0);
        if (right) renderer.renderRightHand(poses, buffers, light, player);
        else renderer.renderLeftHand(poses, buffers, light, player);
        poses.popPose();
    }

    @Override
    public RenderType getRenderType(SaltNunchakuItem item, ResourceLocation texture, MultiBufferSource buffers,
                                    float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public long getInstanceId(SaltNunchakuItem item) {
        // Separate controllers for both hands even when the stacks are identical.
        if (holder == null) return -1;
        return 2L * holder.getId() + (holder.getOffhandItem() == currentItemStack ? 1 : 0);
    }

    private static final class Model extends GeoModel<SaltNunchakuItem> {
        private static final ResourceLocation MODEL = id("geo/pearl_nunchaku.geo.json");
        private static final ResourceLocation TEXTURE = id("textures/item/pearl_nunchaku.png");
        private static final ResourceLocation ANIMATIONS = id("animations/pearl_nunchaku.animation.json");

        @Override
        public ResourceLocation getModelResource(SaltNunchakuItem item) { return MODEL; }

        @Override
        public ResourceLocation getTextureResource(SaltNunchakuItem item) { return TEXTURE; }

        @Override
        public ResourceLocation getAnimationResource(SaltNunchakuItem item) { return ANIMATIONS; }

        @Override
        public void handleAnimations(SaltNunchakuItem item, long instance, AnimationState<SaltNunchakuItem> state,
                                     float partialTick) {
            var level = Minecraft.getInstance().level;
            if (instance >= 0 && level != null) {
                state.setData(DataTickets.ENTITY, level.getEntity((int)(instance / 2)));
            }
            super.handleAnimations(item, instance, state, partialTick);
        }
    }
}
