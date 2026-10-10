package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultySelfTest;
import com.example.spd.difficulty.SpdDifficultySetup;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * 建世界界面里那个「SPD 难度」按钮的开发期自检。
 *
 * <p><b>传了 {@code -Dspd.difficulty.selfTest=true} 才会执行</b>，平时一行代码都不会跑。做法是：
 * 客户端停在标题界面时自动打开一次建世界界面，在页签里找那个「值类型是 {@link SpdDifficulty}」的
 * 循环按钮，然后替玩家点一下 —— 如果能找到、能翻页、且翻页后
 * {@link SpdDifficultySetup#peek()} 跟着变，就说明 mixin 注入、按钮布局、交接棒三件事全都通了，
 * 打完日志直接退出游戏。</p>
 *
 * <p>跑法：{@code ./gradlew.bat runClient -PdifficultySelfTest}。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdDifficultyClientSelfTest {

    private static boolean opened;
    private static boolean finished;

    private SpdDifficultyClientSelfTest() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!Boolean.parseBoolean(System.getProperty(SpdDifficultySelfTest.PROPERTY, "false"))) {
            return;
        }
        event.enqueueWork(() -> {
            MinecraftForge.EVENT_BUS.addListener(SpdDifficultyClientSelfTest::onClientTick);
            Spd.LOGGER.info("[难度自检] 客户端自检已开启");
        });
    }

    private static void onClientTick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (finished) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CreateWorldScreen screen) {
            inspect(minecraft, screen);
        } else if (minecraft.screen instanceof TitleScreen && !opened) {
            // 标题界面出现即说明资源已加载完，可以安全地打开建世界界面。
            opened = true;
            Spd.LOGGER.info("[难度自检] 打开建世界界面");
            CreateWorldScreen.openFresh(minecraft, null);
        }
    }

    private static void inspect(Minecraft minecraft, CreateWorldScreen screen) {
        CycleButton<?> button = null;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof CycleButton<?> candidate
                    && candidate.getValue() instanceof SpdDifficulty) {
                button = candidate;
                break;
            }
        }
        if (button == null) {
            Spd.LOGGER.error("[难度自检] FAIL：建世界界面里找不到 SPD 难度按钮（mixin 没生效？）");
            finish(minecraft);
            return;
        }
        Object before = button.getValue();
        SpdDifficulty armed = SpdDifficultySetup.peek();
        Spd.LOGGER.info("[难度自检] 找到按钮：\"{}\"，当前值 {}，交接棒 {}",
                button.getMessage().getString(), before, armed);
        if (armed != before) {
            Spd.LOGGER.error("[难度自检] FAIL：按钮刚创建时交接棒（{}）与按钮显示（{}）不一致", armed, before);
            finish(minecraft);
            return;
        }
        // 替玩家点一下：值要翻页，交接棒要跟着变。
        button.onPress();
        Object after = button.getValue();
        SpdDifficulty armedAfter = SpdDifficultySetup.peek();
        boolean ok = after != before && armedAfter == after;
        Spd.LOGGER.info("[难度自检] {} 点击后：显示 {}（文案 \"{}\"），交接棒 {}",
                ok ? "PASS" : "FAIL", after, button.getMessage().getString(), armedAfter);
        finish(minecraft);
    }

    /** 自检完就退出游戏，让 {@code runClient} 这个任务自己结束。 */
    private static void finish(Minecraft minecraft) {
        finished = true;
        Spd.LOGGER.info("[难度自检] 结束，退出客户端");
        minecraft.stop();
    }
}
