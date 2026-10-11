package com.example.spd.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** 逆相灾变的巨型梦人；战斗行为与普通死干扰梦人一致，只提高生命、伤害和体型。 */
public class AwakenedGrievewraithEntity extends GrievewraithEntity {
    public AwakenedGrievewraithEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder createAttributes() {
        return GrievewraithEntity.createAttributes()
                .add(Attributes.MAX_HEALTH, 150.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D);
    }

    @Override public float getScale() { return 1.5F; }
}
