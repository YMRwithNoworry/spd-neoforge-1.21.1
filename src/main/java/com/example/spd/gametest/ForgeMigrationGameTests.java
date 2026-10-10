package com.example.spd.gametest;

import com.example.spd.Spd;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** 在真实 Forge 服务端检查迁移后的存档、注册和反应釜加工。 */
@GameTestHolder(Spd.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForgeMigrationGameTests {
    @GameTest(template = "migration_empty")
    public static void reactionVesselPersistsAndProcesses(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var state = Spd.DARK_EROSION_REACTION_VESSEL.get().defaultBlockState();
        var vessel = new DarkErosionReactionVesselBlockEntity(pos, state);
        vessel.setLevel(level);
        vessel.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        vessel.setItem(1, new ItemStack(Items.COAL));
        for (int tick = 0; tick < 100; tick++) DarkErosionReactionVesselBlockEntity.serverTick(level, pos, state, vessel);
        CompoundTag saved = vessel.saveWithoutMetadata();
        var loaded = new DarkErosionReactionVesselBlockEntity(pos, state);
        loaded.setLevel(level);
        loaded.load(saved);
        helper.assertTrue(loaded.getProgress() == 100, "Processing progress must survive reload");
        helper.assertTrue(saved.getInt("fuelTime") == 1500, "Remaining fuel must survive reload");
        for (int tick = 0; tick < 100; tick++) DarkErosionReactionVesselBlockEntity.serverTick(level, pos, state, loaded);
        int ingots = 0;
        for (int slot = 2; slot < loaded.getContainerSize(); slot++) {
            if (loaded.getItem(slot).is(Items.IRON_INGOT)) ingots += loaded.getItem(slot).getCount();
        }
        helper.assertTrue(ingots >= 1, "Raw iron must produce an iron ingot");
        helper.assertTrue(loaded.getItem(0).getCount() == 1, "Exactly one raw ore must be consumed");
        helper.assertTrue(loaded.getProgress() == 0, "Completed process must reset progress");
        helper.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void fullOutputsDoNotConsumeInput(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var state = Spd.DARK_EROSION_REACTION_VESSEL.get().defaultBlockState();
        var vessel = new DarkErosionReactionVesselBlockEntity(pos, state);
        vessel.setLevel(level);
        vessel.setItem(0, new ItemStack(Items.RAW_COPPER));
        vessel.setItem(1, new ItemStack(Items.COAL));
        for (int slot = 2; slot < vessel.getContainerSize(); slot++) vessel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        for (int tick = 0; tick < 210; tick++) DarkErosionReactionVesselBlockEntity.serverTick(level, pos, state, vessel);
        helper.assertTrue(vessel.getItem(0).getCount() == 1, "Full output must retain input");
        helper.assertTrue(vessel.getItem(1).getCount() == 1, "Full output must retain fuel");
        helper.assertTrue(vessel.getProgress() == 0, "Full output must not process");
        helper.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void allEntitiesAndEffectsLoad(GameTestHelper helper) {
        for (var entry : Spd.ENTITY_TYPES.getEntries()) {
            var entity = entry.get().create(helper.getLevel());
            helper.assertTrue(entity != null, "Registered entity must instantiate: " + entry.getId());
            if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                helper.assertTrue(living.getMaxHealth() > 0, "Entity attributes must load: " + entry.getId());
                for (var effect : Spd.MOB_EFFECTS.getEntries()) {
                    living.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect.get(), 40));
                }
                living.removeAllEffects();
            }
        }
        helper.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void difficultySaveReload(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        var original = SpdDifficultyState.current();
        for (var difficulty : SpdDifficulty.values()) {
            SpdDifficultyState.set(level, difficulty);
            SpdDifficultyState.loadFrom(level);
            helper.assertTrue(SpdDifficultyState.current() == difficulty, "Difficulty must survive load: " + difficulty);
        }
        SpdDifficultyState.set(level, original);
        helper.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void oresRespectSilkTouch(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var state = Spd.HATEFUL_DIAMOND_ORE.get().defaultBlockState();
        var normalTool = new ItemStack(Items.IRON_PICKAXE);
        var silkTool = normalTool.copy();
        silkTool.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
        var normalDrops = net.minecraft.world.level.block.Block.getDrops(state, helper.getLevel(), pos, null, null, normalTool);
        var silkDrops = net.minecraft.world.level.block.Block.getDrops(state, helper.getLevel(), pos, null, null, silkTool);
        helper.assertTrue(normalDrops.stream().anyMatch(stack -> stack.is(Items.DIAMOND)), "Normal pickaxe must drop diamonds");
        helper.assertTrue(normalDrops.stream().noneMatch(stack -> stack.is(Spd.HATEFUL_DIAMOND_ORE_ITEM.get())), "Normal pickaxe must not pass silk-touch condition");
        helper.assertTrue(silkDrops.size() == 1 && silkDrops.get(0).is(Spd.HATEFUL_DIAMOND_ORE_ITEM.get()), "Silk touch must drop the ore block");
        helper.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void advancementPredicatesKeepTheirRestrictions(GameTestHelper helper) throws java.io.IOException {
        com.google.gson.JsonObject biomeJson;
        com.google.gson.JsonObject effectsJson;
        try (var stream = ForgeMigrationGameTests.class.getResourceAsStream("/data/spd/advancements/enter_grove.json")) {
            biomeJson = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        try (var stream = ForgeMigrationGameTests.class.getResourceAsStream("/data/spd/advancements/drowning_max.json")) {
            effectsJson = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        var location = biomeJson.getAsJsonObject("criteria").getAsJsonObject("biome").getAsJsonObject("conditions")
                .getAsJsonArray("player").get(0).getAsJsonObject().getAsJsonObject("predicate").get("location");
        var parsedLocation = net.minecraft.advancements.critereon.LocationPredicate.fromJson(location);
        helper.assertTrue(parsedLocation.serializeToJson().getAsJsonObject().get("biome").getAsString().equals("spd:grudge_grove"),
                "Biome advancement must not silently match every biome");
        var effects = effectsJson.getAsJsonObject("criteria").getAsJsonObject("effect").getAsJsonObject("conditions").get("effects");
        var parsedEffects = net.minecraft.advancements.critereon.MobEffectsPredicate.fromJson(effects);
        var effect = Spd.DROWNING_GRUDGE.get();
        helper.assertFalse(parsedEffects.matches(java.util.Map.of(effect, new net.minecraft.world.effect.MobEffectInstance(effect, 200, 0))),
                "Maximum drowning advancement must reject level one");
        helper.assertTrue(parsedEffects.matches(java.util.Map.of(effect, new net.minecraft.world.effect.MobEffectInstance(effect, 200, 2))),
                "Maximum drowning advancement must accept level three");
        helper.succeed();
    }
    @GameTest(template = "migration_empty")
    public static void bloodRainStateAndPacketRoundTrip(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        com.example.spd.weather.SpdBloodRain.start(server, 200, "Forge migration test");
        helper.assertTrue(com.example.spd.weather.SpdBloodRain.isActive(), "Blood rain must start");
        helper.assertTrue(com.example.spd.weather.SpdBloodRain.remainingTicks() == 200, "Blood rain duration must remain exact");
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var packet = new com.example.spd.network.BloodRainPayload(true, 1.5F);
            com.example.spd.network.BloodRainPayload.encode(packet, buffer);
            helper.assertTrue(packet.equals(com.example.spd.network.BloodRainPayload.decode(buffer)), "Weather state must survive Forge packet encoding");
        } finally {
            buffer.release();
            com.example.spd.weather.SpdBloodRain.stop(server, "Forge migration test");
        }
        helper.assertFalse(com.example.spd.weather.SpdBloodRain.isActive(), "Blood rain must stop");
        helper.assertTrue(com.example.spd.weather.SpdBloodRain.remainingTicks() == 0, "Stopped blood rain must clear its timer");
        helper.succeed();
    }
    @GameTest(template = "migration_empty", timeoutTicks = 420)
    public static void mixedMobTickBudget(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(1, 1, 1)).offset(0, 10, 0);
        var spawned = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        for (int x = -2; x < 30; x++) {
            for (int z = -2; z < 30; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Spd.HATEFUL_DIRT.get().defaultBlockState());
        }
        var types = java.util.List.of(Spd.MOLD_ZOMBIE.get(), Spd.MOLD_HUSK.get(), Spd.GRIEVEWRAITH.get(),
                Spd.GRUDGE_REMAINS_CRAWLER.get(), Spd.CRIMSON_RIPPER.get(), net.minecraft.world.entity.EntityType.COW);
        for (int index = 0; index < 64; index++) {
            var entity = types.get(index % types.size()).create(level);
            entity.setPos(base.getX() + (index % 8) * 3.0D, base.getY(), base.getZ() + (index / 8) * 3.0D);
            level.addFreshEntity(entity);
            spawned.add(entity);
        }
        // 先让实体、寻路和 JIT 热身，再取完整的 100 tick 环形采样。
        helper.runAtTickTime(320, () -> {
            var server = level.getServer();
            double averageMs = java.util.Arrays.stream(server.tickTimes).average().orElse(0.0D) / 1_000_000.0D;
            double maximumMs = java.util.Arrays.stream(server.tickTimes).max().orElse(0L) / 1_000_000.0D;
            Spd.LOGGER.info("[spd-performance] 64 mixed mobs, last 100 ticks: average={} ms, max={} ms", averageMs, maximumMs);
            for (var entity : spawned) entity.discard();
            helper.assertTrue(averageMs < 50.0D, "64 mixed mobs must stay within the 20 TPS average tick budget; measured " + averageMs + " ms");
            helper.succeed();
        });
    }
}
