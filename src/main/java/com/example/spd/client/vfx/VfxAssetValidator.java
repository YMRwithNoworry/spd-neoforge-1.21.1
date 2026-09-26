package com.example.spd.client.vfx;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 开发期校验器：用 Photon2 真正的加载路径（{@link FXHelper#getFX}）把本模组所有 {@code .fx}
 * 资源读一遍，把成功/失败都写进日志。
 *
 * <p>存在的意义：{@code .fx} 是 Photon2 自己的 gzip NBT 格式，离线手写时任何字段名写错都只会在
 * 运行时静默失效。这个校验器让“资源到底能不能被 Photon2 解出来”变成一次启动就能看到的确定答案，
 * 而不是等玩家放技能时才发现没特效。</p>
 *
 * <p>只在设置系统属性 {@code spd.vfx.validateAssets} 时执行，普通游戏与专用服务器都不受影响。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VfxAssetValidator {

    private static final String ENABLE_PROPERTY = "spd.vfx.validateAssets";

    private VfxAssetValidator() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (System.getProperty(ENABLE_PROPERTY) == null) {
            return;
        }
        event.enqueueWork(VfxAssetValidator::validateAll);
    }

    /** 只对第一个失败项打印详细原因，避免日志被刷爆。 */
    private static boolean diagnoseNext = true;

    /**
     * 直接对 .fx 里的第一个对象调用 Photon2 的 {@code IFXObject.CODEC}，
     * 把 DataResult 的错误信息原样打出来 —— 这是定位“字段名/类型写错”的唯一有效手段。
     */
    private static void diagnose(ResourceLocation id) {
        try {
            var resource = Minecraft.getInstance().getResourceManager()
                    .getResource(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "fx/" + id.getPath() + ".fx"));
            if (resource.isEmpty()) {
                Spd.LOGGER.error("[spd-vfx] 诊断：找不到资源文件");
                return;
            }
            CompoundTag root;
            try (var in = resource.get().open()) {
                root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            }
            ListTag list = root.getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND);
            Spd.LOGGER.error("[spd-vfx] 诊断 {}：fxObjects 数量 = {}", id, list.size());
            for (int i = 0; i < Math.min(list.size(), 3); i++) {
                Tag tag = list.get(i);
                if (tag instanceof CompoundTag compound) {
                    Spd.LOGGER.error("[spd-vfx] 诊断对象 {}：type={}",
                            i, compound.getString("type"));
                }
                try {
                    var result = IFXObject.CODEC.parse(NbtOps.INSTANCE, tag);
                    Spd.LOGGER.error("[spd-vfx] 诊断结果 {}：error={} result={}",
                            i,
                            result.error().map(Object::toString).orElse("(无错误)"),
                            result.result().map(Object::toString).orElse("(无结果)"));
                } catch (Throwable inner) {
                    Spd.LOGGER.error("[spd-vfx] 诊断 CODEC.parse 抛异常", inner);
                }
            }
        } catch (Throwable t) {
            Spd.LOGGER.error("[spd-vfx] 诊断失败（外层）", t);
        }
    }

    private static void validateAll() {
        List<ResourceLocation> ids = FXHelper.listAllFX();
        int ok = 0;
        int bad = 0;
        List<String> failures = new ArrayList<>();
        for (ResourceLocation id : ids) {
            if (!Spd.MOD_ID.equals(id.getNamespace())) {
                continue;
            }
            try {
                FX fx = FXHelper.getFX(id, false);
                if (fx == null || fx.getFxData() == null) {
                    bad++;
                    failures.add(id + " -> null");
                    if (diagnoseNext) {
                        diagnoseNext = false;
                        diagnose(id);
                    }
                    continue;
                }
                int objects = fx.getFxData().objects().size();
                StringBuilder names = new StringBuilder();
                for (IFXObject object : fx.getFxData().objects()) {
                    if (names.length() > 0) {
                        names.append(", ");
                    }
                    names.append(object.getClass().getSimpleName()).append(':').append(object.getName());
                }
                if (objects == 0) {
                    bad++;
                    failures.add(id + " -> 解出 0 个对象（.fx 结构或字段名不匹配）");
                    Spd.LOGGER.error("[spd-vfx] EMPTY {}", id);
                    if (diagnoseNext) {
                        diagnoseNext = false;
                        diagnose(id);
                    }
                    continue;
                }
                ok++;
                Spd.LOGGER.info("[spd-vfx] OK   {} ({} 个对象: {})", id, objects, names);
            } catch (Throwable t) {
                bad++;
                failures.add(id + " -> " + t);
                Spd.LOGGER.error("[spd-vfx] FAIL {}", id, t);
            }
        }
        Spd.LOGGER.info("[spd-vfx] 资源校验完成：{} 个可用 / {} 个失败", ok, bad);
        for (String f : failures) {
            Spd.LOGGER.error("[spd-vfx] 失败明细：{}", f);
        }
    }
}
