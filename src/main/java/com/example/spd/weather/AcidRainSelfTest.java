package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.effect.CorrosionEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class AcidRainSelfTest {
    private AcidRainSelfTest() {}

    @SubscribeEvent
    public static void run(ServerStartedEvent event) {
        if (!Boolean.getBoolean("spd.weather.selfTest")) return;
        var server = event.getServer();
        var level = server.overworld();
        BlockPos top = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 2);
        var commands = server.getCommands();
        var source = server.createCommandSourceStack();
        try {
            level.getChunkAt(top);
            check(level.isEmptyBlock(top) && level.isEmptyBlock(top.below()), "test area occupied");
            var mob = Spd.MOLD_ZOMBIE.get().create(level);
            var target = EntityType.COW.create(level);
            target.moveTo(top.getX(), top.getY(), top.getZ());
            target.setNoGravity(true);
            target.setNoAi(true);
            target.hurt(level.damageSources().mobAttack(mob), 1);
            check(!target.hasEffect(Spd.CORROSION), "clear weather");
            commands.performPrefixedCommand(source, "spd weather acidrain 60");
            check(SpdAcidRain.remainingTicks() == 1200, "start command");
            try {
                level.setBlockAndUpdate(top.below(), Blocks.STONE.defaultBlockState());
                for (var block : java.util.List.of(Spd.LABORATORY_BLOCK.get(), Spd.LAB_STAIRS.get(),
                        Spd.LAB_SLAB.get(), Spd.LAB_DOOR.get(), Spd.SERVER_BLOCK.get(),
                        Spd.RUSTED_WALL.get(), Spd.HAZARD_BLOCK.get(), Spd.MILITARY_WIRE.get())) {
                    level.setBlockAndUpdate(top, block.defaultBlockState());
                    for (int i = 0; i < 32; i++) {
                        check(!SpdAcidRain.strike(level, top.getX(), top.getZ()), "corroded " + block);
                    }
                    check(level.getBlockState(top).is(block), "lost " + block);
                }
                int removed = 0;
                for (int i = 0; i < 256; i++) {
                    level.setBlockAndUpdate(top, Blocks.GLASS.defaultBlockState());
                    if (SpdAcidRain.strike(level, top.getX(), top.getZ())) removed++;
                    check(level.getBlockState(top.below()).is(Blocks.STONE), "sheltered block");
                }
                check(removed > 80 && removed < 176, "unexpected corrosion rate");
                Spd.LOGGER.info("Acid rain removed {}/256 exposed blocks", removed);
            } finally {
                level.removeBlock(top, false);
                level.removeBlock(top.below(), false);
            }
            target.invulnerableTime = 0;
            target.hurt(level.damageSources().mobAttack(mob), 1);
            check(target.hasEffect(Spd.CORROSION), "SPD attack");
            var helmet = new ItemStack(Items.IRON_HELMET);
            target.setItemSlot(EquipmentSlot.HEAD, helmet);
            var boots = new ItemStack(Items.IRON_BOOTS);
            boots.setDamageValue(boots.getMaxDamage() - 2);
            target.setItemSlot(EquipmentSlot.FEET, boots);
            for (int i = 1; i <= 200; i++) {
                if (i == 50) {
                    CorrosionEffect.inflict(target);
                    commands.performPrefixedCommand(source, "spd weather clear");
                    check(!SpdAcidRain.isActive(), "stop command");
                }
                target.tick();
                check(boots.isEmpty() == (i >= 100), "armor break at tick " + i);
                check(helmet.getDamageValue() == 2 * (i / 100), "durability at tick " + i);
            }
            Spd.LOGGER.info("Acid rain self-test passed");
        } finally {
            server.halt(false);
        }
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new IllegalStateException(reason);
    }
}
