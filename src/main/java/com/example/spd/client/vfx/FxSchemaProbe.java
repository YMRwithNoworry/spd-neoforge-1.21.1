package com.example.spd.client.vfx;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.FXData;
import com.lowdragmc.photon.client.gameobject.FXObjectType;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.PhotonRegistries;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 开发期工具：把 Photon2 各种 FX 对象的“默认实例”序列化出来的 NBT 结构导出成文本，
 * 供离线资源生成器对照（{@code tools/fxgen}）。只有设置系统属性 {@code spd.fxgen.dumpSchema}
 * 时才运行，正常游戏与专用服务器都不受影响。
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FxSchemaProbe {

    private static final String ENABLE_PROPERTY = "spd.fxgen.dumpSchema";

    private FxSchemaProbe() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        String target = System.getProperty(ENABLE_PROPERTY);
        if (target == null || target.isBlank()) {
            return;
        }
        event.enqueueWork(() -> dump(Path.of(target)));
    }

    private static void dump(Path out) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Photon2 FX schema dump\n");
        List<String> keys = new ArrayList<>(List.of("photon:particle", "photon:trail", "photon:beam", "photon:force_field"));
        if (PhotonRegistries.FX_OBJECTS != null) {
            for (String k : PhotonRegistries.FX_OBJECTS.keys()) {
                if (!keys.contains(k)) {
                    keys.add(k);
                }
            }
        }
        for (String key : keys) {
            FXObjectType type = PhotonRegistries.FX_OBJECTS.get(key);
            if (type == null) {
                sb.append("## ").append(key).append(" -> NOT REGISTERED\n");
                continue;
            }
            IFXObject obj;
            try {
                obj = type.create();
            } catch (Throwable t) {
                sb.append("## ").append(key).append(" -> create() failed: ").append(t).append('\n');
                continue;
            }
            obj.setName("probe");
            CompoundTag wrapper;
            try {
                wrapper = obj.serializeWrapper();
            } catch (Throwable t) {
                sb.append("## ").append(key).append(" -> serializeWrapper() failed: ").append(t).append('\n');
                continue;
            }
            sb.append("\n## ").append(key).append(" (").append(obj.getClass().getName()).append(")\n");
            writeTag(sb, wrapper, 0);
        }
        try {
            FXData data = new FXData();
            sb.append("\n## FXData(empty)\n");
            writeTag(sb, data.serializeNBT(com.lowdragmc.lowdraglib2.Platform.getFrozenRegistry()), 0);
        } catch (Throwable t) {
            sb.append("\n## FXData -> failed: ").append(t).append('\n');
        }
        try {
            if (out.getParent() != null) {
                Files.createDirectories(out.getParent());
            }
            Files.writeString(out, sb.toString(), StandardCharsets.UTF_8);
            Spd.LOGGER.info("[spd-vfx] Photon2 FX schema 已导出到 {}", out.toAbsolutePath());
        } catch (IOException e) {
            Spd.LOGGER.error("[spd-vfx] 导出 Photon2 FX schema 失败", e);
        }
    }

    private static void writeTag(StringBuilder sb, Tag tag, int depth) {
        if (tag instanceof CompoundTag compound) {
            sb.append("{}\n");
            List<String> keys = new ArrayList<>(compound.getAllKeys());
            keys.sort(String::compareTo);
            for (String k : keys) {
                sb.append("  ".repeat(depth + 1)).append(k).append(" = ");
                Tag child = compound.get(k);
                if (child == null) {
                    sb.append("null\n");
                } else if (child instanceof CompoundTag || child instanceof ListTag) {
                    sb.append('\n');
                    writeTag(sb, child, depth + 2);
                } else {
                    sb.append(child.getAsString()).append("  [").append(child.getType().getName()).append("]\n");
                }
            }
        } else if (tag instanceof ListTag list) {
            sb.append("[size=").append(list.size()).append("]\n");
            for (Tag child : list) {
                writeTag(sb, child, depth + 1);
            }
        } else {
            sb.append(tag.getAsString()).append("  [").append(tag.getType().getName()).append("]\n");
        }
    }
}
