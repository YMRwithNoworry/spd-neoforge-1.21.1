package com.example.spd.client;

import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultySetup;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * 建世界界面里的「SPD 难度」选项。
 *
 * <p><b>为什么需要它</b>：原版建世界界面的「游戏」页签里那个难度按钮是 MC 自己的
 * 和平 / 简单 / 普通 / 困难，和本模组的难度完全是两回事。这里在同一页签里补一行同宽（210）的按钮，
 * 五项：超简单 / 有点简单 / 普通 / 有点难 / 这他妈是给人玩的吗。</p>
 *
 * <p><b>怎么接进去</b>：原版没有给模组留扩展点，{@code GameTab} 的网格布局是包内私有的，
 * 因此由 {@code client.mixin.CreateWorldScreenGameTabMixin} 在它构造完成时调
 * {@link #createButton()} 并把返回的按钮加进最后一行。详见 {@link SpdDifficultySetup} 里
 * 「选中的档位怎么交给服务端」的说明。</p>
 */
public final class SpdDifficultyWorldOption {

    /** 按钮宽度：与页签里其它控件一致（原版那几行都是 210）。 */
    private static final int WIDTH = 210;

    /** 按钮高度：页签里的标准行高。 */
    private static final int HEIGHT = 20;

    private SpdDifficultyWorldOption() {
    }

    /**
     * 造一个难度按钮，并把「当前显示的档位」立刻交给 {@link SpdDifficultySetup}。
     *
     * <p>创建时就 arm 一次是必须的：玩家可能根本不动这个按钮，而新世界仍然要拿到界面上显示的那一档
     * （否则会退回默认档，出现「界面写着有点难、进游戏却是普通」）。同时用上一次的选择当初始值，
     * 连着开几个世界不用每次重选。</p>
     */
    public static CycleButton<SpdDifficulty> createButton() {
        SpdDifficulty initial = SpdDifficultySetup.peek();
        CycleButton<SpdDifficulty> button = CycleButton.<SpdDifficulty>builder(SpdDifficulty::displayName)
                .withValues(SpdDifficulty.values())
                .withInitialValue(initial != null ? initial : SpdDifficulty.defaultDifficulty())
                .withTooltip(difficulty -> Tooltip.create(
                        difficulty.displayName().copy()
                                .append(Component.literal("\n"))
                                .append(difficulty.info())))
                .create(0, 0, WIDTH, HEIGHT,
                        Component.translatable("spd.difficulty.option"),
                        (cycleButton, value) -> SpdDifficultySetup.arm(value));
        SpdDifficultySetup.arm(button.getValue());
        return button;
    }
}
