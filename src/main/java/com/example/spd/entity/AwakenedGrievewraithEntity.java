package com.example.spd.entity;

import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** 保留巨型个体的注册与外观，战斗行为统一为死干扰梦人的新 AI。 */
public class AwakenedGrievewraithEntity extends GrievewraithEntity {
    public AwakenedGrievewraithEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }
    public static AttributeSupplier.Builder createAttributes() {
        return GrievewraithEntity.createAttributes().add(Attributes.MAX_HEALTH, 150.0D).add(Attributes.ATTACK_DAMAGE, 12.0D);
    }
    @Override public float getScale() { return 1.5F; }
    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) { return 3.6F; }
}
