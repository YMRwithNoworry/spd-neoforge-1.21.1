package com.example.spd.compat.ageratum;

import com.example.spd.Spd;
import java.lang.reflect.Method;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Ageratum（游戏内手册框架）的<b>可选</b>兼容层。
 *
 * <p>本模组把 Ageratum 声明成可选依赖：装了它，就能用 {@code spd:guidebook} 打开一本 SPD 的介绍书
 * （内容在 {@code assets/spd/ageratum/<lang>/}）；没装，模组照常运行，只是那本书打不开、物品的
 * 悬停提示里不会出现"按 W 打开手册"。</p>
 *
 * <p><b>为什么用反射而不是直接 import</b>：Ageratum 没有公开的 Maven 仓库，本项目也无法在编译期把它的
 * jar 当依赖拉进来；更重要的是，可选依赖一旦被"硬链接"进常量池，没装 Ageratum 的玩家会在链接方法时
 * 直接 {@code NoClassDefFoundError}（这正是本模组刚踩过的一类坑）。反射只在这个类第一次真正被调用时
 * 才去查类，没装时 {@link #available()} 直接返回 false，永远不会走到那一步。</p>
 */
public final class AgeratumCompat {

    /** 可选依赖的模组 id。 */
    public static final String MOD_ID = "ageratum";

    /** Ageratum 用来打开手册的入口：{@code Ageratum.openGuide(ServerPlayer, ResourceLocation)}。 */
    private static final String ENTRY_CLASS = "dev.anvilcraft.resource.ageratum.Ageratum";

    /** 手册内容的根路径：{@code assets/<namespace>/ageratum/<lang>/...}。 */
    private static final ResourceLocation SPD_GUIDE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "index");

    /** 解析出来的 openGuide 方法；解析失败（没装 Ageratum）时是 null。 */
    @Nullable
    private static Method openGuide;
    private static boolean resolved;

    private AgeratumCompat() {
    }

    /** Ageratum 是否在场。 */
    public static boolean available() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /**
     * 让服务端把"打开 SPD 手册"发给这个玩家。
     *
     * <p>必须在服务端调用（单人模式下就是集成服务端）：Ageratum 自己会把打开界面这件事同步给客户端。</p>
     *
     * @return 是否真的发出去了
     */
    public static boolean openGuide(ServerPlayer player) {
        Method entry = resolveOpenGuide();
        if (entry == null) {
            return false;
        }
        try {
            entry.invoke(null, player, SPD_GUIDE);
            return true;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            Spd.LOGGER.warn("[spd] 调用 Ageratum 打开手册失败（忽略，不影响其它功能）", exception);
            return false;
        }
    }

    /** 解析一次 Ageratum 的入口方法；没装时安静地返回 null。 */
    @Nullable
    private static Method resolveOpenGuide() {
        if (resolved) {
            return openGuide;
        }
        resolved = true;
        if (!available()) {
            return null;
        }
        try {
            Class<?> entry = Class.forName(ENTRY_CLASS);
            openGuide = entry.getMethod("openGuide", ServerPlayer.class, ResourceLocation.class);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            Spd.LOGGER.warn("[spd] Ageratum 已装载但找不到 openGuide 入口，手册功能不可用", exception);
            openGuide = null;
        }
        return openGuide;
    }
}
