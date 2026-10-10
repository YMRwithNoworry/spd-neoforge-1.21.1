package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.block.ResonanceNodeBlock;
import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.InfectionStage;
import com.example.spd.infection.WorldInfectionData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** Surveys infected terrain and nodes, records samples, and tunes the late-game core. */
public final class ResonanceProbeItem extends Item {
    private static final TagKey<net.minecraft.world.level.block.Block> INFECTED_TERRAIN = TagKey.create(
            BuiltInRegistries.BLOCK.key(), ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infected_terrain"));

    public ResonanceProbeItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (context.getPlayer() == null) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        String biome = level.getBiome(pos).unwrapKey().map(key -> key.location().toString()).orElse("");
        boolean infectedBiome = biome.equals("spd:grudge_grove") || biome.equals("spd:abyssal_grudge_sea");
        boolean node = state.getBlock() instanceof ResonanceNodeBlock;
        if (!node && !state.is(INFECTED_TERRAIN) && !infectedBiome
                && !state.is(Spd.DARK_ERODED_LIQUID_GOLD_BLOCK.get())) return InteractionResult.PASS;

        WorldInfectionData data = WorldInfectionData.get(level);
        boolean firstSurvey = data.survey(level, pos, biome);
        data.record(level, pos, InfectionEvidence.ECHO_SAMPLE);
        int nearbyNodes = data.nearbyNodeCount(level, pos, 2);
        if (nearbyNodes >= 2) {
            data.record(level, pos, InfectionEvidence.NODE_LINKED);
        }
        if (nearbyNodes >= 2 && data.pressure(level, pos) >= 70) {
            data.record(level, pos, InfectionEvidence.MIGRATION_TRACED);
        }
        if (data.activeNodeCount() >= 3) data.record(level, pos, InfectionEvidence.THREE_ANCHORS);
        if (data.pressure(level, pos) >= 70) data.record(level, pos, InfectionEvidence.MIGRATION_TRACED);
        if (firstSurvey) context.getPlayer().addItem(new ItemStack(Spd.LINGERING_TRACE.get()));

        boolean tuningWithCore = node && context.getPlayer().getOffhandItem().is(Spd.HATEFIRE_CORE.get());
        if (tuningWithCore && data.stage() == InfectionStage.BLACKTIDE_NEST
                && data.hasEvidence(InfectionEvidence.THREE_ANCHORS)
                && data.hasEvidence(InfectionEvidence.NODE_SUPPRESSED)) {
            data.recordFinalePreparation();
            if (data.startFinale(level)) {
                if (!context.getPlayer().getAbilities().instabuild) context.getPlayer().getOffhandItem().shrink(1);
                spawnFinaleEntity(level, pos, context.getPlayer());
                context.getPlayer().displayClientMessage(Component.literal("逆相心核启动：世界进入逆相灾变"), true);
            }
        }

        context.getPlayer().displayClientMessage(Component.literal(
                "记录区域回声。世界阶段：" + data.stage().displayName().getString()
                        + "；区域压力 " + data.pressure(level, pos) + "%"), true);
        return InteractionResult.SUCCESS;
    }

    private static void spawnFinaleEntity(ServerLevel level, BlockPos node, net.minecraft.world.entity.player.Player target) {
        net.minecraft.world.entity.Mob mob = Spd.AWAKENED_GRIEVEWRAITH.get().create(level);
        for (Direction direction : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP)) {
            BlockPos spawn = node.relative(direction).above();
            if (!level.getBlockState(spawn).isAir() || !level.getBlockState(spawn.above()).isAir()) continue;
            mob.moveTo(spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D, target.getYRot(), 0.0F);
            if (!level.noCollision(mob, mob.getBoundingBox())) continue;
            mob.setPersistenceRequired();
            mob.setCustomName(Component.literal("逆相灾变"));
            mob.setCustomNameVisible(true);
            mob.setTarget(target);
            level.addFreshEntity(mob);
            return;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Level context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.resonance_probe.desc"));
    }
}
