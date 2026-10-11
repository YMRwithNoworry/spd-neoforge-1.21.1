package com.example.spd.item;

import com.example.spd.block.ResonanceNodeBlock;
import com.example.spd.infection.WorldInfectionData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Stores one bounded pressure charge so players can redirect infection between regions. */
public final class ResonanceValveItem extends Item {
    private static final String STORED = "StoredPressure";
    private static final int CAPACITY = 25;
    public ResonanceValveItem(Properties properties) { super(properties.stacksTo(1)); }
    @Override public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level) || context.getPlayer() == null) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos();
        WorldInfectionData data = WorldInfectionData.get(level);
        ItemStack stack = context.getItemInHand();
        int stored = stack.getOrCreateTag().getInt(STORED);
        if (stored == 0) {
            if (!(level.getBlockState(pos).getBlock() instanceof ResonanceNodeBlock)
                    && data.pressure(level, pos) < CAPACITY) return InteractionResult.PASS;
            int amount = Math.min(CAPACITY, data.pressure(level, pos));
            if (amount <= 0) return InteractionResult.PASS;
            data.routePressure(level, pos, -amount);
            stack.getOrCreateTag().putInt(STORED, amount);
            context.getPlayer().displayClientMessage(Component.literal("导流阀储存了 " + amount + "% 感染压力"), true);
        } else {
            data.routePressure(level, pos, stored);
            stack.getOrCreateTag().putInt(STORED, 0);
            context.getPlayer().displayClientMessage(Component.literal("导流阀释放了 " + stored + "% 感染压力"), true);
        }
        return InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack, Level context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("储存压力：" + stack.getOrCreateTag().getInt(STORED) + "/" + CAPACITY + "%").withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("item.spd.resonance_valve.desc"));
    }
}
