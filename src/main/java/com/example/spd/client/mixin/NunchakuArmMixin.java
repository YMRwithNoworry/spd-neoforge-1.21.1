package com.example.spd.client.mixin;

import com.example.spd.block.GeneratorCarry;
import com.example.spd.client.GeneratorCarryClient;
import com.example.spd.item.SaltNunchakuItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class NunchakuArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void spd$spinArm(LivingEntity entity, float walk, float speed, float age,
                             float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        var model = (HumanoidModel<?>)(Object)this;
        if (GeneratorCarry.carrying(player)) {
            float lift = GeneratorCarryClient.lift(player, age - player.tickCount);
            model.rightArm.xRot = model.leftArm.xRot = -.48F - .75F * lift;
            model.rightArm.yRot = model.leftArm.yRot = 0;
            model.rightArm.zRot = -.12F;
            model.leftArm.zRot = .12F;
            return;
        }
        if (!SaltNunchakuItem.spinning(player)) return;
        var side = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        var arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float phase = SaltNunchakuItem.spinPhase(player, age - player.tickCount);
        arm.xRot = -Mth.HALF_PI + pitch * Mth.DEG_TO_RAD + .12F * Mth.cos(phase);
    }
}
