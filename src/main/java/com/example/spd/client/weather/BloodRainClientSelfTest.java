package com.example.spd.client.weather;

import com.example.spd.Spd;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/**
 * 血雨视觉的开发期自检（client-only）。<b>传了 {@code -Dspd.weather.rainShot=true} 才生效</b>。
 *
 * <p>调雨最难的是"看不见自己调的是什么"：这里进世界后在本地强行打开血雨（不走服务端），
 * 在第 100 / 200 / 320 tick 各截一张图落到 {@code run/screenshots/blood-rain-t*.png}，
 * 第 400 tick 收工退出客户端 —— 一次运行就能对比"刚下 / 正下 / 稳定"三个阶段。</p>
 */
public final class BloodRainClientSelfTest {

    /** 开关。 */
    public static final String PROPERTY = "spd.weather.rainShot";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    private static int clock;

    private BloodRainClientSelfTest() {
    }

    /** 由 {@link BloodRainClientSetup} 装配时调用。 */
    static void install() {
        if (ENABLED) {
            Spd.LOGGER.info("[spd-weather] 血雨截图自检已开启");
        }
    }

    static void tick(Minecraft minecraft) {
        if (!ENABLED || minecraft.player == null) {
            return;
        }
        // 自动化跑时窗口不在前台，不关掉它整局都会暂停（雨也就停了）。
        minecraft.options.pauseOnLostFocus = false;
        clock++;
        if (clock == 40) {
            if (minecraft.level != null) {
                minecraft.level.setDayTime(6000L);
            }
            var server = minecraft.getSingleplayerServer();
            if (server != null) {
                for (var level : server.getAllLevels()) {
                    level.setDayTime(6000L);
                }
            }
            Spd.LOGGER.info("[spd-weather] 自检：本地打开血雨");
            BloodRainClient.setForced(true, 1.0F);
        }
        if (clock == 100 || clock == 200 || clock == 320) {
            Screenshot.grab(
                    minecraft.gameDirectory,
                    "blood-rain-t" + clock + ".png",
                    minecraft.getMainRenderTarget(),
                    message -> Spd.LOGGER.info("[spd-weather] 自检截图：{}", message.getString()));
        }
        if (clock == 360) {
            Spd.LOGGER.info("[spd-weather] 自检：结束，关闭血雨并退出");
            BloodRainClient.setForced(false, 1.0F);
        }
        if (clock == 400) {
            minecraft.stop();
        }
    }
}
