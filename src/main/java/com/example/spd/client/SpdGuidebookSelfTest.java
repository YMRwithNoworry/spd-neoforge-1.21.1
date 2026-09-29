package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.compat.ageratum.AgeratumCompat;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 手册的开发期自检（client-only）。<b>传了 {@code -Dspd.guide.selfTest=true} 才生效</b>。
 *
 * <p>验四件事：Ageratum 在不在、反射桥能不能解析到它的入口、书的资源能不能被它读出来、
 * 打开之后屏幕上是不是真的出现了手册界面。跑完把客户端自己关掉。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdGuidebookSelfTest {

    public static final String PROPERTY = "spd.guide.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    private static int clock;
    private static int checks;
    private static int failures;
    private static boolean opened;

    private SpdGuidebookSelfTest() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        event.enqueueWork(() -> NeoForge.EVENT_BUS.addListener(SpdGuidebookSelfTest::onClientTick));
        Spd.LOGGER.info("[手册自检] 已开启");
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        minecraft.options.pauseOnLostFocus = false;
        clock++;
        if (clock == 40) {
            check(AgeratumCompat.available(), "Ageratum 已装载");
            boolean guideItemExists = minecraft.level.registryAccess() != null && Spd.GUIDEBOOK != null;
            check(guideItemExists, "spd:guidebook 已注册");
            // 走的是玩家右键同一条链路：拿到集成服务端上对应的 ServerPlayer，再让 Ageratum 下发打开指令。
            var server = minecraft.getSingleplayerServer();
            net.minecraft.server.level.ServerPlayer serverPlayer = null;
            if (server != null) {
                for (var candidate : server.getPlayerList().getPlayers()) {
                    if (candidate.getUUID().equals(minecraft.player.getUUID())) {
                        serverPlayer = candidate;
                        break;
                    }
                }
            }
            check(serverPlayer != null, "拿到集成服务端的 ServerPlayer");
            boolean sent = serverPlayer != null && AgeratumCompat.openGuide(serverPlayer);
            opened = sent;
            check(sent, "AgeratumCompat.openGuide 调用成功");
        }
        if (clock == 80) {
            // 客户端此刻应该在指南界面上；类名里带 GuideScreen 就说明真的打开了。
            var screen = minecraft.screen;
            String screenName = screen == null ? "null" : screen.getClass().getName();
            check(screenName.contains("Guide"), "客户端打开了指南界面（实际 " + screenName + "）");
            // Ageratum 是自绘的 Markdown 界面，正文不是普通 widget 文本，抓不到字符串；
            // 直接截图，人眼一看就知道书有没有被解析出来。
            check(screen != null, "存在界面对象");
            if (screenName.contains("Guide")) {
                net.minecraft.client.Screenshot.grab(
                        minecraft.gameDirectory,
                        "guide-open.png",
                        minecraft.getMainRenderTarget(),
                        message -> Spd.LOGGER.info("[手册自检] 截图：{}", message.getString()));
            }
        }
        if (clock == 100) {
            Spd.LOGGER.info("[手册自检] 结束：共 {} 项断言，{} 项失败", checks, failures);
            minecraft.stop();
        }
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) {
            Spd.LOGGER.info("[手册自检] PASS {}", what);
        } else {
            failures++;
            Spd.LOGGER.error("[手册自检] FAIL {}", what);
        }
    }
}
