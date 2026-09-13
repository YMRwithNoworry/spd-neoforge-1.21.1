package com.example.spd.fx;

import com.example.spd.entity.GrievewraithEntity;
import java.util.function.Consumer;

/**
 * 客户端红眼特效的间接入口。
 *
 * <p>实体是<b>通用</b>代码，专用服务器上也会加载；而特效实现只用客户端类（Photon2 的类带
 * {@code @OnlyIn(Dist.CLIENT)}）。如果在 {@code GrievewraithEntity} 里直接 import 客户端实现，
 * 专用服务器在链接该方法时就会去找 Photon2 的客户端类，直接 NoClassDefFoundError。</p>
 *
 * <p>所以这里只放一个可替换的处理器：客户端在 {@code FMLClientSetupEvent} 里把真实实现塞进来
 * （见 {@code com.example.spd.client.GrievewraithEyeFx}），服务端保持空实现，调用它是无操作。</p>
 */
public final class EyeFxDispatcher {

    /** 客户端装载真正的实现前，这里是个空操作。 */
    private static volatile Consumer<GrievewraithEntity> handler = entity -> { };

    private EyeFxDispatcher() {
    }

    /** 只应由客户端代码调用一次。 */
    public static void setHandler(Consumer<GrievewraithEntity> newHandler) {
        handler = newHandler;
    }

    /** 每客户端 tick 由实体调用一次；在服务端是空操作。 */
    public static void dispatch(GrievewraithEntity wraith) {
        handler.accept(wraith);
    }
}
