package com.example.spd.sound;

import com.example.spd.Spd;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 模组的自定义音效。
 *
 * <p>这是本模组第一批自定义音频：在这之前所有声音都直接复用原版 {@code SoundEvents}。
 * 音频文件必须是 <b>Ogg Vorbis</b>（Minecraft 用 JOrbis 解码，不认 MP3），放在
 * {@code assets/spd/sounds/entity/grievewraith/<name>.ogg}，再由 {@code assets/spd/sounds.json}
 * 把声音事件名映射到文件。</p>
 *
 * <p>注册名与 sounds.json 的键一一对应（都是 {@code entity.grievewraith.<action>}）。</p>
 */
public final class SpdSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Spd.MOD_ID);

    /** 待机：骨骼摩擦 + 液金滴落的低频声。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIEVEWRAITH_IDLE =
            register("entity.grievewraith.idle");

    /** 凝视锁定：逐渐增强的心跳与金属嗡鸣，提示玩家已被锁定（传播距离更远）。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIEVEWRAITH_GAZE =
            register("entity.grievewraith.gaze");

    /** 怨恨闪现：金属撕裂声伴随一声压抑的叹息。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIEVEWRAITH_BLINK =
            register("entity.grievewraith.blink");

    /** 死亡：骨架崩解的碎裂声与一声哀怨的释然叹息。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIEVEWRAITH_DEATH =
            register("entity.grievewraith.death");

    /** 怨骸僵尸与怨渊溺尸共用的嘶吼声。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> INFECTED_MOB_VOICE =
            register("entity.infected_mob.voice");

    /** 怨蚀反应釜加工物品时循环播放的熔炼声。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> REACTION_VESSEL_PROCESSING =
            register("block.dark_erosion_reaction_vessel.processing");

    /**
     * 怨林群系的环境音乐（循环播放）。
     *
     * <p>1.21 里声音事件是<b>注册表</b>（{@code minecraft:sound_event}），不是只写 sounds.json 就有的：
     * 群系 JSON 的 {@code effects.music.sound} 指向的是一个注册表 id，服务端加载群系时也要解析得到它
     * ——只加 sounds.json 的话注册表里没有这一项，群系直接解析失败，世界都进不去（实测踩过）。
     * sounds.json 那份只负责把事件映射到 .ogg 文件。</p>
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_GRUDGE_GROVE =
            register("music.grudge_grove");

    /** A soft water step and ripple heard while crossing the Afterlife floor. */
    public static final DeferredHolder<SoundEvent, SoundEvent> AFTERLIFE_WATER_STEP =
            register("block.afterlife.water_step");

    private SpdSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(
                name,
                () -> SoundEvent.createVariableRangeEvent(
                        ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, name)));
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
