package com.example.spd.infection;

import com.example.spd.Spd;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Records the combat route that resolves the inverse catastrophe. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class InfectionFinaleEvents {
    private InfectionFinaleEvents() {}
    @SubscribeEvent
    public static void onFinaleDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof AwakenedGrievewraithEntity)
                || !(event.getEntity().level() instanceof ServerLevel level)) return;
        WorldInfectionData.get(level).recordFinaleOutcome(level, event.getEntity().blockPosition(),
                InfectionEvidence.FINAL_DEFEATED);
        level.getServer().getPlayerList().broadcastSystemMessage(
                net.minecraft.network.chat.Component.literal("逆相灾变实体已被击败；感染潮暂时失去核心"), false);
    }
}
