package com.example.spd.fx;

import com.example.spd.entity.GrudgeFlameTornadoEntity;
import java.util.function.Consumer;

/** 把通用实体 tick 转交给客户端 Photon2 渲染层，避免服务端链接客户端类。 */
public final class GrudgeTornadoFxDispatcher {
    private static volatile Consumer<GrudgeFlameTornadoEntity> handler = entity -> {};

    private GrudgeTornadoFxDispatcher() {
    }

    public static void setHandler(Consumer<GrudgeFlameTornadoEntity> newHandler) {
        handler = newHandler;
    }

    public static void dispatch(GrudgeFlameTornadoEntity entity) {
        handler.accept(entity);
    }
}
