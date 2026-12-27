package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.CorpseFragmentEntity;
import com.example.spd.entity.ai.SpdPrey;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.event.GeoRenderEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class CorpseFragmentRenderer extends EntityRenderer<CorpseFragmentEntity> {
    private record Piece(GeoCube cube, Vector3f center, Vector3f size) {
        float volume() {
            return size.x * size.y * size.z;
        }
    }

    private record Parts(BakedGeoModel model, List<Piece> pieces) {}
    private final Map<ResourceLocation, Parts> cache = new HashMap<>();

    public CorpseFragmentRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .18F;
    }

    @SubscribeEvent
    public static void hideIntactBody(GeoRenderEvent.Entity.Pre event) {
        if (event.getEntity() instanceof Mob mob && mob.deathTime > 0 && SpdPrey.isSpdEntity(mob)) {
            event.setCanceled(true);
        }
    }

    private static String modelName(String source) {
        return switch (source) {
            case "abyssal_drowned", "grudge_guardian" -> "mold_drowned";
            case "awakened_grievewraith" -> "grievewraith";
            case "origin" -> "shadow_wing_serpent";
            case "forge_spawn" -> "grudge_remains_crawler";
            case "newborn" -> "ghost_girl";
            default -> source;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(CorpseFragmentEntity entity) {
        String source = entity.sourceModel();
        String texture = source.equals("grudge_guardian") ? source : modelName(source);
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/" + texture + ".png");
    }

    private static void collect(List<GeoBone> bones, List<Piece> pieces) {
        for (var bone : bones) {
            for (var cube : bone.getCubes()) {
                var min = new Vector3f(Float.POSITIVE_INFINITY);
                var max = new Vector3f(Float.NEGATIVE_INFINITY);
                for (var face : cube.quads()) {
                    if (face == null) continue;
                    for (var vertex : face.vertices()) {
                        min.min(vertex.position());
                        max.max(vertex.position());
                    }
                }
                var size = max.sub(min, new Vector3f());
                if (size.x > 0 && size.y > 0 && size.z > 0) {
                    pieces.add(new Piece(cube, min.add(max).mul(.5F), size));
                }
            }
            collect(bone.getChildBones(), pieces);
        }
    }

    private Piece pieceFor(CorpseFragmentEntity entity) {
        var id = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/" + modelName(entity.sourceModel()) + ".geo.json");
        var model = GeckoLibCache.getBakedModels().get(id);
        if (model == null) return null;
        var parts = cache.get(id);
        // 资源包重载会替换烘焙模型，按对象身份更新，避免沿用旧 UV。
        if (parts == null || parts.model() != model) {
            List<Piece> pieces = new ArrayList<>();
            collect(model.topLevelBones(), pieces);
            pieces.sort(Comparator.comparingDouble(Piece::volume).reversed());
            parts = new Parts(model, pieces);
            cache.put(id, parts);
        }
        var pieces = parts.pieces();
        return pieces.isEmpty() ? null : pieces.get(Math.floorMod(entity.partIndex(), pieces.size()));
    }

    @Override
    public void render(CorpseFragmentEntity entity, float yaw, float partialTick, PoseStack stack,
            MultiBufferSource buffers, int light) {
        var piece = pieceFor(entity);
        if (piece == null) return;
        var size = piece.size();
        float scale = (.54F - .025F * entity.partIndex()) / Math.max(size.x, Math.max(size.y, size.z));
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity)));
        stack.pushPose();
        // 只沿飞行方向小幅俯仰。着地时压扁、回弹一次，最后让较宽的一面贴地。
        int impact = entity.impactTick();
        float age = entity.tickCount + partialTick;
        float t = impact < 0 ? 0 : Math.max(0, age - impact);
        float settle = Math.min(1, t / 3);
        float spin = (entity.partIndex() % 2 == 0 ? 1 : -1) * (5 + entity.partIndex() % 4);
        float pitch = spin * Math.min(impact < 0 ? age : impact, 18);
        float rest = size.y <= size.z ? 0 : 90;
        rest += 180 * Math.round((pitch - rest) / 180);
        float angle = pitch + (rest - pitch) * settle;
        float compression = t < 1 ? .21F * t : .21F * Math.max(0, (3 - t) / 2);
        float lift = t > 1 && t < 4 ? .035F * (float) Math.sin((t - 1) * Math.PI / 3) : 0;
        double radians = Math.toRadians(angle);
        double height = Math.abs(Math.cos(radians)) * size.y + Math.abs(Math.sin(radians)) * size.z;
        stack.translate(0, scale * height * .5 * (1 - compression) + lift, 0);
        stack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        stack.scale(1 + compression * .5F, 1 - compression, 1 + compression * .5F);
        stack.mulPose(Axis.XP.rotationDegrees(angle));
        stack.scale(scale, scale, scale);
        var center = piece.center();
        stack.translate(-center.x, -center.y, -center.z);
        var pose = stack.last();
        for (var face : piece.cube().quads()) {
            if (face == null) continue;
            var normal = face.normal();
            for (var vertex : face.vertices()) {
                var p = vertex.position();
                buffer.addVertex(pose, p.x, p.y, p.z).setColor(-1)
                        .setUv(vertex.texU(), vertex.texV()).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
            }
        }
        stack.popPose();
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }
}
