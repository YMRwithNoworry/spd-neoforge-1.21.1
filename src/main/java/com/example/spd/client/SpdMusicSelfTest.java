package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * 怨林环境音乐的开发期自检（client-only）。
 * <b>传了系统属性 {@code spd.music.selfTest=true} 才会执行</b>，平时一行代码都不会跑。
 *
 * <p>验三件事，都是"看起来没事、其实会出事"的那一类：</p>
 * <ol>
 *   <li><b>群系数据接对了没有</b>：从注册表取 {@code spd:grudge_grove} 的 {@code effects.music}，
 *       确认指向本模组的音乐事件（1.21 里声音事件是注册表项，只写 sounds.json 是不够的 —— 漏注册
 *       会让群系整个解析失败，世界都进不去）。</li>
 *   <li><b>这个 .ogg 游戏能不能解</b>：用游戏自己的解码器 {@code JOrbisAudioStream} 把整段读一遍。
 *       JOrbis 只认 Ogg Vorbis，MP3 改扩展名是解不出来的（项目里踩过）。</li>
 *   <li><b>声音引擎真的会播它</b>：播一次再回看是否 still active。注意开发机的 options.txt 里
 *       主音量常常是 0，声音引擎会静默跳过 —— 自检期间临时把主音量拉起来，结束再还原。</li>
 * </ol>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdMusicSelfTest {

    /** 开关：只有显式传 {@code -Dspd.music.selfTest=true} 才跑。 */
    public static final String PROPERTY = "spd.music.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    private static final ResourceLocation MUSIC_ID =
            new ResourceLocation(Spd.MOD_ID, "music.grudge_grove");
    private static final ResourceLocation MUSIC_FILE =
            new ResourceLocation(Spd.MOD_ID, "sounds/music/grudge_grove.ogg");

    private static final int PLAY_AT = 40;
    private static final int CHECK_AT = 120;
    private static final int QUIT_AT = 160;

    private static int clock;
    private static int checks;
    private static int failures;
    private static float masterVolume = 1.0F;
    private static SoundInstance playing;

    private SpdMusicSelfTest() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        event.enqueueWork(() -> MinecraftForge.EVENT_BUS.addListener(SpdMusicSelfTest::onClientTick));
        Spd.LOGGER.info("[音乐自检] 已开启");
    }

    private static void onClientTick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        // 自动化跑的时候窗口不在前台，不关掉它整局都会暂停。
        minecraft.options.pauseOnLostFocus = false;
        clock++;
        if (clock == PLAY_AT) {
            checkBiomeMusic(minecraft);
            checkDecodable(minecraft);
            masterVolume = minecraft.options.getSoundSourceVolume(SoundSource.MASTER);
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(1.0D);
            SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(MUSIC_ID);
            check(sound != null, "声音事件 " + MUSIC_ID + " 已登记");
            if (sound != null) {
                playing = SimpleSoundInstance.forMusic(sound);
                minecraft.getSoundManager().play(playing);
                Spd.LOGGER.info(
                        "[音乐自检] 已请求播放：解析到的文件 = {}，音源 = {}，音乐音量 = {}，主音量 = {}",
                        playing.getSound().getLocation(),
                        playing.getSource(),
                        minecraft.options.getSoundSourceVolume(SoundSource.MUSIC),
                        minecraft.options.getSoundSourceVolume(SoundSource.MASTER));
            }
        }
        if (clock == CHECK_AT) {
            boolean active = playing != null && minecraft.getSoundManager().isActive(playing);
            Spd.LOGGER.info("[音乐自检] 声音引擎当前在放的：{}",
                    minecraft.getSoundManager().getDebugString().replace((char) 10, (char) 32));
            check(active, "音乐正在播放（解码成功且未被音量静默跳过）");
            if (active) {
                minecraft.getSoundManager().stop(playing);
            }
        }
        if (clock == QUIT_AT) {
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set((double) masterVolume);
            Spd.LOGGER.info("[音乐自检] 结束：共 {} 项断言，{} 项失败（主音量已还原为 {}）",
                    checks, failures, masterVolume);
            minecraft.stop();
        }
    }

    /** 群系数据：怨林的环境音乐必须指向本模组的曲目且延迟为 0（= 无缝循环）。 */
    private static void checkBiomeMusic(Minecraft minecraft) {
        Biome grove = minecraft.level
                .registryAccess()
                .registryOrThrow(Registries.BIOME)
                .get(SpdBiomes.GRUDGE_GROVE);
        check(grove != null, "注册表里能取到怨林群系 spd:grudge_grove");
        if (grove == null) {
            return;
        }
        Music music = grove.getBackgroundMusic().orElse(null);
        check(music != null, "怨林群系配了环境音乐");
        if (music == null) {
            return;
        }
        check(music.getEvent().value().getLocation().equals(MUSIC_ID),
                "环境音乐指向 " + music.getEvent().value().getLocation());
        check(music.getMinDelay() == 0 && music.getMaxDelay() == 0,
                "延迟为 0/0（上一首播完当 tick 续播 = 循环播放），实际 "
                        + music.getMinDelay() + "/" + music.getMaxDelay());
    }

    /**
     * 直接用游戏自己的解码器把整个 .ogg 读一遍。
     *
     * <p>这是唯一能确定"这个文件游戏真的能解"的办法：sounds.json 只负责把事件映射到文件名，
     * 映射对了但文件解不开时，声音引擎是<b>静默</b>什么都不做的，光看"播了没有"分不清是资源坏了
     * 还是音量被调成 0。</p>
     */
    private static void checkDecodable(Minecraft minecraft) {
        long[] samples = new long[1];
        String format;
        try (var in = minecraft.getResourceManager().open(MUSIC_FILE);
                var decoder = new com.mojang.blaze3d.audio.OggAudioStream(in)) {
            samples[0] = decoder.readAll().remaining() / 2L;
            format = decoder.getFormat().getSampleRate() + "Hz/" + decoder.getFormat().getChannels() + "ch";
        } catch (Throwable throwable) {
            check(false, "JOrbis 解码失败：" + throwable);
            return;
        }
        check(samples[0] > 0, "JOrbis 能解出 PCM：" + samples[0] + " 个采样点，" + format
                + "（约 " + (samples[0] / 88200L) + " 秒）");
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) {
            Spd.LOGGER.info("[音乐自检] PASS {}", what);
        } else {
            failures++;
            Spd.LOGGER.error("[音乐自检] FAIL {}", what);
        }
    }
}
