package com.example.spd.client.vfx;

import com.example.spd.fx.SkillVfxDispatcher;
import com.example.spd.network.SkillVfxPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端收到技能事件后的入口。
 *
 * <p>这个类放在 {@code client/vfx} 下、并且只在 {@code playToClient} 的处理分支里被引用：
 * 专用服务器既不会主动加载它，也不需要它。NeoForge 的 {@code playToClient} 只在包真正到达客户端时
 * 才解析处理函数，所以通用代码里出现这个类名是安全的（这也是 NeoForge 官方推荐的做法）。</p>
 */
public final class VfxClientHandler {

    private VfxClientHandler() {
    }

    public static void handle(SkillVfxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            // 没有施法者时（纯坐标型技能）UUID 是全零，findEntity 自然找不到，caster 保持 null。
            Entity caster = findEntity(Minecraft.getInstance().level, payload.casterUuid());
            SkillVfxDispatcher.play(
                    payload.skillId().toString(),
                    caster,
                    payload.origin(),
                    payload.direction(),
                    payload.target(),
                    payload.power(),
                    payload.seed(),
                    payload.stop());
        });
    }

    @Nullable
    private static Entity findEntity(@Nullable ClientLevel level, java.util.UUID uuid) {
        if (level == null) {
            return null;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity.getUUID().equals(uuid)) {
                return entity;
            }
        }
        return null;
    }
}
