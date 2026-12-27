package com.example.spd.entity.gaze;

import com.example.spd.Spd;
import com.example.spd.entity.ai.InfectedReinforcements;
import com.example.spd.entity.gaze.ForgingGazeEntity.Action;
import com.example.spd.entity.gaze.ForgingGazeEntity.Phase;
import com.example.spd.entity.gaze.GazePart.Kind;
import com.example.spd.entity.gaze.GazePart.Arm;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class GazeCombat {
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1, .035F, .06F), 1.6F);
    private static final DustParticleOptions HOT = new DustParticleOptions(new Vector3f(1, .48F, .12F), 1.4F);
    private static final DustParticleOptions INK = new DustParticleOptions(new Vector3f(.08F, .05F, .12F), 2);
    private final ForgingGazeEntity boss;
    private final GazeBars bars = new GazeBars();
    private final List<Pool> pools = new ArrayList<>();
    private final List<Wave> waves = new ArrayList<>();
    private final Map<UUID, Integer> residue = new HashMap<>();
    private List<UUID> locks = List.of();
    private Vec3 impact = Vec3.ZERO, facing = Vec3.ZERO;
    private int hammer = 60, hook = 140, shears = 200, press = 100, triple = 80, beam;
    private final Map<Action, Integer> readySince = new java.util.EnumMap<>(Action.class);
    private int scan = 360, drip = 600, recovery, repeats;
    private UUID combo;
    private final Map<UUID, Integer> pulls = new HashMap<>();
    private record Focus(int first, int last, int hits) {}
    private final Map<UUID, Focus> focus = new HashMap<>();

    private record Pool(Vec3 point, int end) {}
    private record Wave(Vec3 point, int start, Set<UUID> hit) {}

    GazeCombat(ForgingGazeEntity boss) { this.boss = boss; }

    void close() { bars.close(); }
    boolean scanning() { return scan <= 20; }

    void save(CompoundTag tag) {
        tag.putIntArray("ForgeTimers", new int[]{hammer, hook, shears, press, triple, beam, scan, drip});
        if (boss.action() == Action.STUN) tag.putInt("StunLeft", Math.max(0, 80 - boss.elapsed()));
    }

    void load(CompoundTag tag) {
        int[] t = tag.getIntArray("ForgeTimers");
        if (t.length == 8) {
            hammer = t[0]; hook = t[1]; shears = t[2]; press = t[3];
            triple = t[4]; beam = t[5]; scan = t[6]; drip = t[7];
        }
        // 重载后不兑现玩家没有看到前摇的攻击。
        recovery = 20;
        if (tag.getInt("StunLeft") > 0) boss.restoreStun(tag.getInt("StunLeft"));
    }

    void stun() {
        boss.begin(Action.STUN);
        pulls.clear();
        combo = null;
        locks = List.of();
    }

    void interrupt(Kind kind) {
        if (kind == Kind.SHEARS) combo = null;
        boolean cancel = switch (kind) {
            case HAMMER -> boss.action() == Action.HAMMER || boss.action() == Action.TRIPLE;
            case HOOK -> boss.action() == Action.HOOK;
            case SHEARS -> boss.action() == Action.SHEARS;
            default -> false;
        };
        if (cancel) finish(15);
    }

    void recordHit(Kind kind, UUID attacker) {
        if (kind != Kind.ORB || boss.phase() != Phase.DESPAIR) {
            focus.remove(attacker);
            return;
        }
        int now = boss.tickCount;
        Focus old = focus.get(attacker);
        focus.put(attacker, old == null || now - old.last > 80
                ? new Focus(now, now, 1) : new Focus(old.first, now, old.hits + 1));
    }

    private boolean tunneling(ServerPlayer player) {
        Focus f = focus.get(player.getUUID());
        return f != null && f.hits >= 4 && f.last - f.first >= 160 && boss.tickCount - f.last <= 80;
    }

    void tick(ServerLevel level) {
        var players = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator()
                && !p.isCreative() && p.distanceToSqr(boss) <= 48 * 48)
                .sorted(Comparator.comparingDouble(p -> p.distanceToSqr(boss))).toList();
        if (boss.tickCount % 20 == 1 || bars.size() != players.size()) boss.scaleHealth(players.size());
        if (boss.action() == Action.RISE) {
            rise(level);
            bars.update(boss, players);
            return;
        }
        hazards(level, players);
        if (boss.tickCount % 200 == 0) {
            focus.values().removeIf(f -> boss.tickCount - f.last > 80);
            residue.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);
        }
        if (players.isEmpty()) {
            bars.close();
            readySince.clear();
            combo = null;
            if (boss.action() != Action.STUN && boss.action() != Action.IDLE) finish(20);
            if (boss.action() == Action.STUN && boss.elapsed() >= 80) finish(10);
            return;
        }
        ServerPlayer target = players.getFirst();
        if (boss.action() == Action.STUN) {
            if (boss.elapsed() >= 80) finish(10);
        } else {
            if (boss.exposed == 0 && boss.action() != Action.BEAM) boss.track(target.getEyePosition());
            if (boss.exposed == 0 && scan <= 20 && scan % 2 == 0) {
                if (scan == 20) boss.playSound(SoundEvents.BEACON_ACTIVATE, 3, 1.5F);
                circle(level, boss.eye(), scan * .15, HOT);
            }
            if (hammer > 0) hammer--;
            if (hook > 0) hook--;
            if (shears > 0) shears--;
            if (beam > 0) beam--;
            if (boss.phase() != Phase.FORGING && press > 0) press--;
            if (boss.phase() == Phase.DESPAIR && triple > 0) triple--;
            if (boss.exposed == 0 && --scan <= 0) {
                scan = 360;
                boss.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 1.6F);
                for (ServerPlayer p : players) {
                    if (!visible(level, boss.eye(), p)) continue;
                    line(level, boss.eye(), p.getEyePosition(), HOT);
                    pollute(p);
                }
            }
            if (boss.phase() == Phase.FORGING && --drip <= 0) {
                drip = 600;
                summon(boss, target, 2 + boss.getRandom().nextInt(2));
            }
            if (boss.action() == Action.IDLE) {
                if (recovery > 0) recovery--;
                else select(level, players);
            }
            if (boss.action() != Action.IDLE) execute(level, players);
        }
        boss.syncFlags();
        bars.update(boss, players);
    }

    private void rise(ServerLevel level) {
        int t = boss.elapsed();
        if (t >= Action.RISE.windup) {
            finish(10);
            return;
        }
        Vec3 origin = boss.position();
        if (t == 1 || t == 31 || t == 85) {
            boss.playSound(t == 85 ? SoundEvents.WARDEN_ROAR : SoundEvents.GENERIC_EXPLODE.value(), 5, .55F);
            level.broadcastEntityEvent(boss, ForgingGazeEntity.SHOCK);
        }
        if (t == 31 || t == 37) {
            Vec3 anchor = boss.tip(t == 31 ? Arm.WEST_HOOK : Arm.REAR_HOOK).add(0, boss.riseOffset(0), 0);
            level.playSound(null, anchor.x, anchor.y, anchor.z, SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 4, .55F);
            level.sendParticles(HOT, anchor.x, anchor.y, anchor.z, 32, .8, .25, .8, .08);
        }
        if (t % 2 != 0) return;
        double r = 3 + Math.min(t, 75) * .075;
        var debris = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                level.getBlockState(boss.blockPosition().below()));
        for (int i = 0; i < 8; i++) {
            double angle = (i + boss.getRandom().nextDouble()) * Math.PI / 4;
            Vec3 p = origin.add(r * Math.sin(angle), .25, r * Math.cos(angle));
            level.sendParticles(debris, p.x, p.y, p.z, 12, .65, .32, .65, .35);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y, p.z, 1, .4, .1, .4, .04);
        }
        if (t >= 84) circle(level, origin.add(0, .2, 0), r + (t - 84) * .7, HOT);
    }

    static void summon(ForgingGazeEntity boss, ServerPlayer player, int count) {
        var level = player.serverLevel();
        var origin = boss.orb().add(0, -1.6, 1.7);
        level.sendParticles(ParticleTypes.SQUID_INK, origin.x, origin.y, origin.z, 32, 1, .4, 1, .08);
        for (int i = 0; i < count; i++) {
            var spawn = InfectedReinforcements.randomMob(level);
            if (spawn == null) continue;
            double side = i - (count - 1) * .5;
            spawn.moveTo(origin.add(side * 1.6, 0, 0));
            spawn.setDeltaMovement(side * .24, .08, .38);
            if (level.addFreshEntity(spawn)) {
                spawn.setTarget(player);
                spawn.getNavigation().moveTo(player, 1.1);
            }
        }
    }

    private void pollute(ServerPlayer player) {
        // 每枚破碎红晶降低 12.5% 的累积速度；按玩家保留不足一层的余量。
        int amount = residue.getOrDefault(player.getUUID(), 0) + 4 + boss.crystalCount();
        residue.put(player.getUUID(), amount % 8);
        if (amount >= 8) GazeResentment.add(boss, player, 1);
    }

    private boolean visible(ServerLevel level, Vec3 from, ServerPlayer player) {
        return level.clip(new ClipContext(from, player.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
    }

    // 只为当前满足距离、阶段、冷却和工具条件的招式保留队列位置。
    private void ready(Action action, boolean eligible) {
        if (eligible) readySince.putIfAbsent(action, boss.tickCount);
        else readySince.remove(action);
    }

    private void select(ServerLevel level, List<ServerPlayer> players) {
        var target = players.getFirst();
        Phase phase = boss.phase();
        var beamTarget = phase == Phase.DESPAIR && beam == 0 && boss.exposed == 0
                ? players.stream().filter(this::tunneling).findFirst().orElse(null) : null;
        boolean canCut = shears == 0 && !boss.disabled(Kind.SHEARS);
        ready(Action.SHEARS, canCut && players.stream().anyMatch(p -> horizontal(p.position(), boss.orb()) <= 12));
        ready(Action.HOOK, hook == 0 && !boss.disabled(Kind.HOOK)
                && players.stream().anyMatch(p -> p.distanceToSqr(boss) > 14 * 14));
        ready(Action.HAMMER, hammer == 0 && !boss.disabled(Kind.HAMMER));
        ready(Action.PRESS, phase != Phase.FORGING && press == 0);
        ready(Action.TRIPLE, phase == Phase.DESPAIR && triple == 0 && !boss.disabled(Kind.HAMMER));
        ready(Action.BEAM, beamTarget != null);
        if (combo != null) {
            var hooked = players.stream().filter(p -> p.getUUID().equals(combo)).findFirst().orElse(null);
            combo = null;
            if (hooked != null && canCut) {
                cut(hooked);
                return;
            }
        }
        Action next = readySince.entrySet().stream().min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(Action.IDLE);
        switch (next) {
            case BEAM -> {
                locks = List.of(beamTarget.getUUID());
                focus.remove(beamTarget.getUUID());
                beam = 240;
                start(Action.BEAM);
            }
            case PRESS -> {
                press = 480;
                repeats = 2 + boss.getRandom().nextInt(2);
                start(Action.PRESS);
            }
            case TRIPLE, HAMMER -> {
                if (next == Action.TRIPLE) triple = 360;
                else hammer = 240;
                impact = ground(level, target);
                boss.aim(impact, impact);
                start(next);
            }
            case HOOK -> {
                locks = players.reversed().stream().filter(p -> p.distanceToSqr(boss) > 14 * 14
                        && visible(level, boss.eye(), p)).limit(2).map(ServerPlayer::getUUID).toList();
                if (locks.isEmpty()) {
                    readySince.remove(Action.HOOK);
                    hook = 10;
                } else {
                    hook = 280;
                    start(Action.HOOK);
                }
            }
            case SHEARS -> cut(players.stream().min(Comparator.comparingDouble(p ->
                    horizontal(p.position(), boss.orb()))).orElseThrow());
            default -> {}
        }
    }

    private Vec3 ground(ServerLevel level, ServerPlayer target) {
        Vec3 from = target.position().add(0, .4, 0);
        var result = level.clip(new ClipContext(from, from.add(0, -12, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, boss));
        return result.getType() == HitResult.Type.MISS ? from : result.getLocation().add(0, .12, 0);
    }

    private void cut(ServerPlayer target) {
        combo = null;
        shears = 320;
        Vec3 point = target.position().add(0, 1, 0);
        boss.aim(point, point);
        facing = target.position().subtract(boss.orb()).multiply(1, 0, 1).normalize();
        if (facing.lengthSqr() < .01) facing = new Vec3(0, 0, 1);
        start(Action.SHEARS);
    }

    private void start(Action action) {
        readySince.remove(action);
        boss.begin(action);
        boss.playSound(switch (action) {
            case PRESS, BEAM -> SoundEvents.WARDEN_SONIC_CHARGE;
            case SHEARS -> SoundEvents.SHEEP_SHEAR;
            case HOOK -> SoundEvents.CHAIN_PLACE;
            default -> SoundEvents.ANVIL_PLACE;
        }, 4, .65F);
    }

    private void finish(int pause) {
        boss.begin(Action.IDLE);
        recovery = pause;
        locks = List.of();
    }

    private void execute(ServerLevel level, List<ServerPlayer> players) {
        int t = boss.elapsed();
        switch (boss.action()) {
            case HAMMER, TRIPLE -> {
                int last = boss.action() == Action.TRIPLE ? 76 : 32;
                if (last == 76 && (t == 33 || t == 55)) {
                    Vec3 previous = impact;
                    impact = ground(level, players.getFirst());
                    boss.aim(impact, previous);
                    boss.playSound(SoundEvents.ANVIL_PLACE, 4, .85F);
                }
                if (t <= last && t % 3 == 0) {
                    circle(level, impact, 10, RED);
                    circle(level, impact, Math.max(.5, (t <= 32 ? 32 - t : t <= 54 ? 54 - t : 76 - t) * .28), HOT);
                }
                if (t == 32 || last == 76 && (t == 54 || t == 76)) {
                    level.sendParticles(INK, impact.x, impact.y, impact.z, 60, 1.5, .45, 1.5, .12);
                    slam(level, players);
                }
                if (t >= last + 9) finish(8);
            }
            case HOOK -> {
                if (t <= 20) {
                    var first = level.getPlayerByUUID(locks.getFirst());
                    var last = level.getPlayerByUUID(locks.getLast());
                    Vec3 a = first != null && players.contains(first) ? first.position().add(0, 1, 0)
                            : boss.position().add(boss.aim(false));
                    boss.aim(a, last != null && players.contains(last) ? last.position().add(0, 1, 0) : a);
                }
                for (var player : players) {
                    if (!locks.contains(player.getUUID())) continue;
                    if (t <= 20 && t % 2 == 0) {
                        var arm = locks.getFirst().equals(player.getUUID()) ? Arm.WEST_HOOK : Arm.REAR_HOOK;
                        line(level, boss.tip(arm), player.getEyePosition(), RED);
                    }
                    if (t == 20 && visible(level, boss.eye(), player)) pull(player);
                }
                if (t == 20) boss.playSound(SoundEvents.CHAIN_BREAK, 4, .7F);
                if (t >= 28) finish(combo != null ? 4 : 12);
            }
            case SHEARS -> {
                Vec3 center = boss.orb().add(0, -3.7, 0);
                if (t < 24 && t % 3 == 0) {
                    for (int i : new int[]{-1, 1}) line(level, center, center.add(facing.yRot(i * 1.05F).scale(12)), RED);
                    for (int i = -12; i <= 12; i++) dot(level, center.add(facing.yRot(i * .0875F).scale(12)), HOT);
                }
                if (t == 24) {
                    boss.playSound(SoundEvents.SHEEP_SHEAR, 5, .55F);
                    for (var player : players) {
                        Vec3 delta = player.position().subtract(center);
                        if (Math.abs(delta.y) <= 4 && delta.horizontalDistanceSqr() <= 144
                                && delta.multiply(1, 0, 1).normalize().dot(facing) >= .5) sever(player);
                    }
                }
                if (t >= 32) finish(12);
            }
            case PRESS -> {
                if (t < 60 && t % 2 == 0) {
                    circle(level, boss.orb(), 5 - t / 15., HOT);
                    level.sendParticles(ParticleTypes.SQUID_INK, boss.orb().x, boss.orb().y, boss.orb().z, 8, 2, 2, 2, .1);
                }
                if (t == 60) {
                    boss.overload = 120;
                    boss.playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, .65F);
                    for (int i = 0; i < repeats; i++) waves.add(new Wave(boss.position().add(0, .25, 0),
                            boss.tickCount + i * 24, new HashSet<>()));
                    finish(35);
                }
            }
            case BEAM -> {
                for (var player : players) {
                    if (!locks.contains(player.getUUID())) continue;
                    boss.track(player.getEyePosition());
                    if (!visible(level, boss.eye(), player)) continue;
                    line(level, boss.eye(), player.getEyePosition(), t < 20 ? RED : INK);
                    if (t >= 20 && t % 20 == 0 && t < 100) {
                        boss.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3, 1.5F);
                        damage(player, 10);
                    }
                }
                if (t >= 100) finish(15);
            }
            default -> {}
        }
    }

    private void slam(ServerLevel level, List<ServerPlayer> players) {
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.ANVIL_LAND,
                SoundSource.HOSTILE, 4, .65F);
        circle(level, impact, 10, HOT);
        level.sendParticles(ParticleTypes.LAVA, impact.x, impact.y, impact.z, 48, 2, .15, 2, .12);
        pools.add(new Pool(impact, boss.tickCount + 160));
        for (var player : players) {
            if (!player.onGround() || Math.abs(player.getY() - impact.y) > 2
                    || horizontal(player.position(), impact) > 10) continue;
            shock(player);
            if (damage(player, 14 + boss.getRandom().nextInt(5))) {
                player.push(0, .85, 0);
                player.hurtMarked = true;
            }
        }
    }

    private void pull(ServerPlayer player) {
        if (player.isDamageSourceBlocked(player.damageSources().mobAttack(boss))) {
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK,
                    SoundSource.PLAYERS, 1, .75F);
            line(player.serverLevel(), player.getEyePosition(), boss.tip(Arm.WEST_HOOK), HOT);
            hook = 100;
            return;
        }
        if (damage(player, 8)) {
            pulls.put(player.getUUID(), boss.tickCount + 28);
            if (boss.phase() != Phase.FORGING && shears == 0 && !boss.disabled(Kind.SHEARS)) combo = player.getUUID();
        }
    }

    private void sever(ServerPlayer player) {
        if (player.isBlocking()) {
            player.getCooldowns().addCooldown(player.getUseItem().getItem(), 60);
            player.stopUsingItem();
            player.addEffect(new MobEffectInstance(Spd.FORGE_FRACTURE, 40));
        } else {
            var buffs = player.getActiveEffects().stream()
                    .filter(e -> e.getEffect().value().isBeneficial() && !e.isInfiniteDuration()).toList();
            if (!buffs.isEmpty()) {
                var old = buffs.get(boss.getRandom().nextInt(buffs.size()));
                player.removeEffect(old.getEffect());
                player.addEffect(new MobEffectInstance(old.getEffect(), Math.max(1, old.getDuration() / 2),
                        old.getAmplifier(), old.isAmbient(), old.isVisible(), old.showIcon()));
            }
        }
        damage(player, 12);
    }

    private void shock(ServerPlayer player) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(
                boss, ForgingGazeEntity.SHOCK));
    }

    private boolean damage(ServerPlayer player, float amount) {
        return player.hurt(boss.damageSources().mobAttack(boss),
                amount * (1 + .12F * GazeResentment.stacks(player)));
    }

    private void hazards(ServerLevel level, List<ServerPlayer> players) {
        pulls.entrySet().removeIf(entry -> {
            var player = level.getPlayerByUUID(entry.getKey());
            if (player == null || player.isSpectator() || player.isCreative() || !player.isAlive()
                    || boss.tickCount > entry.getValue() || player.distanceToSqr(boss) > 48 * 48) return true;
            Vec3 delta = boss.position().add(0, .12, 13.6).subtract(player.position());
            if (delta.length() < 1.1) {
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
                return true;
            }
            player.setDeltaMovement(delta.normalize().scale(Math.min(2.6, delta.length())));
            player.hurtMarked = true;
            player.resetFallDistance();
            return false;
        });
        pools.removeIf(pool -> pool.end <= boss.tickCount);
        for (Pool pool : pools) {
            if (boss.tickCount % 5 == 0) {
                circle(level, pool.point, 3, INK);
                level.sendParticles(ParticleTypes.LAVA, pool.point.x, pool.point.y, pool.point.z, 5, 1.4, .05, 1.4, 0);
            }
        }
        for (var player : players) {
            if (!player.onGround() || pools.stream().noneMatch(pool -> horizontal(player.position(), pool.point) <= 3
                    && Math.abs(player.getY() - pool.point.y) <= 1)) continue;
            if (boss.tickCount % 10 == 0) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1));
            if (boss.tickCount % 20 == 0) pollute(player);
        }
        waves.removeIf(wave -> boss.tickCount - wave.start > 61);
        for (Wave wave : waves) {
            int age = boss.tickCount - wave.start;
            if (age < 0) continue;
            if (age == 0) boss.playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, .65F);
            double radius = age * .8;
            if (age % 2 == 0) circle(level, wave.point, radius, RED);
            for (var player : players) {
                if (Math.abs(horizontal(player.position(), wave.point) - radius) <= 1
                        && Math.abs(player.getY() - wave.point.y) < 3 && wave.hit.add(player.getUUID())) {
                    shock(player);
                    damage(player, 18);
                    GazeResentment.add(boss, player, 1);
                }
            }
        }
    }

    private static double horizontal(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }

    private void dot(ServerLevel level, Vec3 pos, DustParticleOptions color) {
        // 原版粒子默认只发给距粒子 32 格内的玩家，场边玩家也需看到整条预警线。
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(boss) <= 64 * 64) {
                level.sendParticles(player, color, true, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
            }
        }
    }

    private void circle(ServerLevel level, Vec3 pos, double r, DustParticleOptions color) {
        int n = Mth.clamp((int) (r * 5), 16, 112);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            dot(level, pos.add(Math.cos(a) * r, 0, Math.sin(a) * r), color);
        }
    }

    private void line(ServerLevel level, Vec3 from, Vec3 to, DustParticleOptions color) {
        int n = Math.max(1, (int) (from.distanceTo(to) * 1.6));
        for (int i = 0; i <= n; i++) dot(level, from.lerp(to, (double) i / n), color);
    }
}
