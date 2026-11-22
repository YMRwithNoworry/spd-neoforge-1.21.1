package com.example.spd.item;

import net.minecraft.util.StringRepresentable;

public enum SocketCrystal implements StringRepresentable {
    ADAPTATION_BREAKER("adaptation_breaker"),
    BLOODLEECH("bloodleech"),
    FROSTBIND("frostbind"),
    CINDER("cinder"),
    VENOM("venom"),
    EXECUTION("execution"),
    AMBUSH("ambush"),
    IRONWARD("ironward"),
    GALE("gale"),
    WITHERING("withering"),
    AFTERLIFE("afterlife");

    public static final StringRepresentable.EnumCodec<SocketCrystal> CODEC =
            StringRepresentable.fromEnum(SocketCrystal::values);

    private final String id;

    SocketCrystal(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    String itemId() {
        return id + "_crystal";
    }
}
