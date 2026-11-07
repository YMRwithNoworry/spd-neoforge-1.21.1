package com.example.spd.fx;

import com.example.spd.entity.GrievewraithEntity;
import java.util.function.Consumer;

/** Client-installed handler bridge for the Photon2 eye effect. */
public final class EyeFxDispatcher {
    private static volatile Consumer<GrievewraithEntity> handler = entity -> {};

    private EyeFxDispatcher() {}

    public static void setHandler(Consumer<GrievewraithEntity> newHandler) {
        handler = newHandler;
    }

    public static void dispatch(GrievewraithEntity entity) {
        handler.accept(entity);
    }
}
