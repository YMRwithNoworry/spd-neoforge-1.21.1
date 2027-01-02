package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class CorpseFragmentEntity extends Entity {
    private static final int DECAY_TICKS = 60 * 20;
    private static final float DROP_CHANCE = .80F;
    private static final EntityDataAccessor<String> SOURCE =
            SynchedEntityData.defineId(CorpseFragmentEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PART =
            SynchedEntityData.defineId(CorpseFragmentEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LANDED =
            SynchedEntityData.defineId(CorpseFragmentEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double GRAVITY = .085;
    private static final double AIR_DRAG = .99;
    private static final double GROUND_DRAG = .38;
    private int impactTick = -1;
    private int groundedTicks;
    private ItemStack reward = ItemStack.EMPTY;

    public CorpseFragmentEntity(EntityType<? extends CorpseFragmentEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SOURCE, "mold_zombie");
        builder.define(PART, 0);
        builder.define(LANDED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (LANDED.equals(key)) impactTick = entityData.get(LANDED) ? tickCount : -1;
    }

    public int impactTick() {
        return impactTick;
    }

    public String sourceModel() {
        return entityData.get(SOURCE);
    }

    public int partIndex() {
        return entityData.get(PART);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void scatter(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)
                || !SpdPrey.isSpdEntity(mob)) return;

        if (mob instanceof CloningChamber) return;
        if (mob.hasData(Spd.CLONE_SOURCE)) {
            CloneEnergy.release(level, mob);
            return;
        }

        // 只抽取一次候选池，不扣除正常掉落，也不复制装备栏里的物品。
        List<ItemStack> drops = List.of();
        if (level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, mob)
                    .withParameter(LootContextParams.ORIGIN, mob.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, event.getSource())
                    .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, event.getSource().getEntity())
                    .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, event.getSource().getDirectEntity());
            if (mob.getKillCredit() instanceof Player killer) {
                params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer).withLuck(killer.getLuck());
            }
            drops = level.getServer().reloadableRegistries().getLootTable(mob.getLootTable())
                    .getRandomItems(params.create(LootContextParamSets.ENTITY));
        }

        String model = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
        int count = Math.clamp(Math.round(mob.getBbHeight() * 3), 4, 8);
        double start = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            var part = new CorpseFragmentEntity(Spd.CORPSE_FRAGMENT.get(), level);
            part.entityData.set(SOURCE, model);
            part.entityData.set(PART, i);
            if (!drops.isEmpty()) {
                part.reward = drops.get(level.random.nextInt(drops.size())).copyWithCount(1);
            }
            double angle = start + i * Math.PI * 2 / count + level.random.nextDouble() * .25;
            double speed = .19 + level.random.nextDouble() * .18;
            part.setYRot((float) Math.toDegrees(Math.atan2(-Math.cos(angle), Math.sin(angle))));
            part.setPos(mob.getX(), mob.getY(.2 + .6 * level.random.nextDouble()), mob.getZ());
            part.setDeltaMovement(Math.cos(angle) * speed, .21 + level.random.nextDouble() * .16,
                    Math.sin(angle) * speed);
            level.addFreshEntity(part);
        }
        level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1, .65F);
        burst(level, mob.getBoundingBox().getCenter(), 22);
    }

    private static void burst(ServerLevel level, Vec3 pos, int size) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Spd.GRUDGE_STIGMA.get().defaultBlockState()),
                pos.x, pos.y, pos.z, size, .14, .12, .14, .12);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        // 先累积重力，再由 move 消去碰墙方向的速度。
        Vec3 velocity = getDeltaMovement().add(0, -GRAVITY, 0);
        setDeltaMovement(velocity);
        move(MoverType.SELF, velocity);
        if (!onGround()) {
            entityData.set(LANDED, false);
            groundedTicks = 0;
            setDeltaMovement(getDeltaMovement().scale(AIR_DRAG));
            return;
        }

        if (groundedTicks == 0 && velocity.y < -.25) {
            level.playSound(null, blockPosition(), SoundEvents.SLIME_BLOCK_FALL, SoundSource.HOSTILE,
                    .38F, .65F + random.nextFloat() * .2F);
            burst(level, position(), 4);
        }
        entityData.set(LANDED, true);
        // 湿软的尸块撞地后耗散大部分动能，剩下的水平速度在几刻内衰减掉。
        Vec3 slide = getDeltaMovement().multiply(GROUND_DRAG, 0, GROUND_DRAG);
        setDeltaMovement(slide.horizontalDistanceSqr() < .0001 ? Vec3.ZERO : slide);
        if (++groundedTicks < DECAY_TICKS) return;
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) infect(level);
        burst(level, position(), 9);
        discard();
    }

    private void infect(ServerLevel level) {
        BlockPos center = getOnPos();
        int changed = 0;
        // 先取脚下 3×3。边缘悬空或与其他尸块重叠时，再从邻近地面补足。
        for (int radius = 0; radius <= 2; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    BlockPos pos = center.offset(x, 0, z);
                    if (!level.hasChunkAt(pos)) continue;
                    var state = level.getBlockState(pos);
                    if (state.isAir() || state.is(Spd.CYST.get()) || state.hasBlockEntity()
                            || state.liquid() || state.getDestroySpeed(level, pos) < 0) continue;
                    if (level.setBlockAndUpdate(pos, Spd.CYST.get().defaultBlockState()) && ++changed == 9) return;
                }
            }
        }
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSpectator() || isRemoved()) return InteractionResult.PASS;
        if (level() instanceof ServerLevel level) {
            if (!reward.isEmpty() && random.nextFloat() < DROP_CHANCE) spawnAtLocation(reward);
            burst(level, position(), 6);
            playSound(SoundEvents.SLIME_BLOCK_BREAK, .55F, 1.3F);
            discard();
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Source", sourceModel());
        tag.putInt("Part", partIndex());
        tag.putInt("Grounded", groundedTicks);
        if (!reward.isEmpty()) tag.put("Reward", reward.save(registryAccess()));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(SOURCE, tag.getString("Source"));
        entityData.set(PART, tag.getInt("Part"));
        groundedTicks = tag.getInt("Grounded");
        entityData.set(LANDED, groundedTicks > 0);
        reward = ItemStack.parseOptional(registryAccess(), tag.getCompound("Reward"));
    }
}
