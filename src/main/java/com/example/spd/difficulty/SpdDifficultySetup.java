package com.example.spd.difficulty;

import javax.annotation.Nullable;

/**
 * 建世界界面上选中的难度 → 新世界存档 的<b>交接棒</b>。
 *
 * <p>原版没有「给建世界界面加一个自定义选项」的 API：{@code WorldCreationUiState} 里能写进
 * {@code level.dat} 的只有固定那几个字段（名字、模式、难度、作弊、游戏规则），模组塞不进去。
 * 因此这条链路分两段，中间用这个类传值：</p>
 *
 * <ol>
 *   <li><b>客户端</b>：建世界界面的「游戏」页签里那个 {@code CycleButton}（见
 *       {@code client/SpdDifficultyWorldOption}）在创建时与每次改档时把选中的档位
 *       {@link #arm(SpdDifficulty) 交到这里}；</li>
 *   <li><b>服务端</b>：新世界第一次加载时消费掉（{@link #consume()}），写进世界的存档数据。</li>
 * </ol>
 *
 * <p><b>为什么能这么干</b>：单人 / 局域网主机里客户端与集成服务器在<b>同一个 JVM</b>，静态字段天然是
 * 共享的；这两段代码时序上也严格错开 —— 客户端只写、服务端只在建世界那一刻读一次。</p>
 *
 * <p><b>为什么不会串档</b>：消费点被两把锁卡住 —— 只有「存档里原本没有难度数据」
 * （{@link SpdDifficultyState#loadFrom} 返回 {@code true}）<b>且</b>发生了
 * {@code CreateSpawnPosition}（原版只在新世界创建时触发，读旧存档永远不触发）才会消费。
 * 于是「打开建世界界面挑了个难度、又退出去读旧存档」不会把旧世界改档；真正的专用服务器上没人
 * {@code arm}，交接棒始终是 null，服务器用存档里的值（首次为默认档），之后靠命令改。</p>
 */
public final class SpdDifficultySetup {

    /** 客户端选中的档位；未选中（专用服务器 / 还没打开过建世界界面）时为 null。 */
    @Nullable
    private static volatile SpdDifficulty pending;

    private SpdDifficultySetup() {
    }

    /**
     * 记下「建这个世界时该用什么难度」。
     *
     * <p>建世界界面的按钮在<b>刚创建</b>时就会调一次（把当前显示的档位交出去），因此哪怕玩家一次都
     * 没点它，新世界拿到的也是界面上显示的那一档，而不是「没人 arm 过」的 null。</p>
     */
    public static void arm(@Nullable SpdDifficulty difficulty) {
        pending = difficulty;
    }

    /** 取出并清空交接棒；没被 arm 过时返回 {@code null}。 */
    @Nullable
    public static SpdDifficulty consume() {
        SpdDifficulty value = pending;
        pending = null;
        return value;
    }

    /** 当前交接棒的内容（只读，用于日志与诊断）。 */
    @Nullable
    public static SpdDifficulty peek() {
        return pending;
    }
}
