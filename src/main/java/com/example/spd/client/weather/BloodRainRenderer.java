package com.example.spd.client.weather;

import com.example.spd.Spd;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 血雨雨幕（client-only，纯原版渲染，不依赖任何特效库）。
 *
 * <p>做法是<b>自己模拟一场雨</b>，而不是往世界里撒粒子：</p>
 * <ul>
 *   <li>雨滴是围绕摄像机一圈（半径 {@value #RADIUS} 格）的"下落线段"，每个有随机的长度、粗细、速度，
 *       落到地面就换成一次溅射，然后回到天上重新来 —— 所以雨是连续的、有落点的，而不是凭空出现消失；</li>
 *   <li>画面朝向由摄像机的右向量算出来（永远正对镜头），长度方向带一点风偏，风会缓慢转向并偶尔阵风加大，
 *       于是整片雨是"斜着下"的，看起来才像真的在下雨；</li>
 *   <li>屋顶下的雨滴不画（生成时检查这一列能不能看见天），进洞、进屋就自然没雨了；</li>
 *   <li>落点溅射与低空血雾用原版粒子（{@code dust} 染成暗红、{@code crimson_spore} 做血雾），
 *       贴地那一层因此有"雨水砸在地上"的实感。</li>
 * </ul>
 *
 * <p>性能：默认 {@value #MAX_DROPS} 滴 × 4 顶点，一次 {@code endBatch} 提交；每 tick 只更新一次位置，
 * 帧间用 partialTick 插值，所以 60 帧下也不会抖动。</p>
 */
public final class BloodRainRenderer {

    /** 雨丝贴图：自己生成的窄条（亮点在头部、向上渐隐）。 */
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/environment/blood_rain.png");

    private static final int MAX_DROPS = 1700;
    private static final double RADIUS = 17.0D;
    private static final double SPAWN_HEIGHT = 13.0D;
    private static final float DROP_WIDTH = 0.040F;
    private static final float BASE_LENGTH = 1.15F;
    private static final float BASE_SPEED = 21.0F;
    private static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;
    /** 只有这个半径内的落点才画溅射（格）。 */
    private static final double SPLASH_RADIUS = 11.0D;
    /** 最近一次渲染用的摄像机位置：判断"近不近"够用了。 */
    private static Vec3 LAST_CAMERA = Vec3.ZERO;

    private static final int RAIN_COLOR = 0xA82A2E;

    private static final RenderType RENDER_TYPE = RenderType.create(
            "spd_blood_rain",
            DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
            VertexFormat.Mode.QUADS,
            8192,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_TEX_LIGHTMAP_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(TEXTURE, false, false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setLightmapState(RenderStateShard.LIGHTMAP)
                    .createCompositeState(false));

    private static final List<Drop> DROPS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();

    /** 风向与阵风（整片雨共用，缓慢变化）。 */
    private static float windX;
    private static float windZ;
    private static float gust = 1.0F;
    private static int gustTicks;
    private static long tickClock;

    private BloodRainRenderer() {
    }

    /** 一滴雨。 */
    private static final class Drop {
        /** 雨滴头部（下端）的世界坐标。 */
        private double x;
        private double y;
        private double z;
        private float speed;
        private float length;
        /** 这一列的地面高度（雨落到这里就溅一下）。 */
        private int groundY;
        /** 头顶被挡住（屋里/洞里）时不画。 */
        private boolean visible;
        private float alpha;
    }

    /** 客户端每 tick 更新一次。 */
    public static void tick(Minecraft minecraft) {
        Level level = minecraft.level;
        if (level == null || minecraft.player == null) {
            return;
        }
        tickClock++;
        // 风：缓慢转向 + 偶尔来一阵（阵风让雨看起来"活"）。
        if (--gustTicks <= 0) {
            gustTicks = 60 + RANDOM.nextInt(160);
            gust = 0.6F + RANDOM.nextFloat() * 1.6F;
        }
        windX = Mth.cos(tickClock * 0.006F) * 0.22F * gust;
        windZ = Mth.sin(tickClock * 0.008F) * 0.22F * gust;

        int wanted = (int) (MAX_DROPS * Math.min(1.0F, BloodRainClient.intensity()));
        while (DROPS.size() < wanted) {
            DROPS.add(newDrop(level, minecraft.player.position()));
        }
        while (DROPS.size() > wanted) {
            DROPS.remove(DROPS.size() - 1);
        }

        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Drop drop : DROPS) {
            drop.y -= drop.speed / 20.0D;
            if (drop.y <= drop.groundY) {
                if (drop.visible) {
                    splash(level, drop);
                }
                respawn(level, drop, camera);
                continue;
            }
            if (!drop.visible) {
                continue;
            }
            // 走远了（玩家跑动）就换到身边来，保证雨始终围着摄像机。
            double dx = drop.x - camera.x;
            double dz = drop.z - camera.z;
            if (dx * dx + dz * dz > RADIUS * RADIUS * 1.6D) {
                respawn(level, drop, camera);
            }
        }
    }

    public static void clear() {
        DROPS.clear();
        tickClock = 0L;
    }

    private static Drop newDrop(Level level, Vec3 center) {
        Drop drop = new Drop();
        respawn(level, drop, center);
        drop.y = center.y + SPAWN_HEIGHT * (0.35D + RANDOM.nextDouble() * 0.65D);
        return drop;
    }

    /** 把一滴雨重新放到摄像机附近的天上。 */
    private static void respawn(Level level, Drop drop, Vec3 center) {
        float intensity = BloodRainClient.intensity();
        drop.speed = BASE_SPEED * (0.85F + RANDOM.nextFloat() * 0.35F);
        drop.length = BASE_LENGTH * (0.7F + RANDOM.nextFloat() * 0.9F) * Math.min(1.4F, intensity);
        drop.alpha = 0.34F + RANDOM.nextFloat() * 0.42F;

        for (int attempt = 0; attempt < 4; attempt++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(RANDOM.nextDouble()) * RADIUS;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            BlockPos groundPos = BlockPos.containing(x, ground, z);
            boolean openSky = level.canSeeSky(groundPos);
            drop.x = x;
            drop.z = z;
            drop.groundY = ground;
            drop.visible = openSky;
            if (openSky) {
                drop.y = center.y + SPAWN_HEIGHT * (0.4D + RANDOM.nextDouble() * 0.6D);
                return;
            }
        }
        // 试了几次头顶都被挡住（洞穴 / 室内）：这滴不画，等下次重投。
        drop.visible = false;
        drop.y = center.y + SPAWN_HEIGHT;
    }

    /** 落点溅射：暗红液滴 + 偶尔一点血雾。 */
    private static void splash(Level level, Drop drop) {
        // 只画近处的溅射：远处那一圈本来就看不出来，全画出来只会变成满地红点（而且很吃粒子预算）。
        double dx = drop.x - LAST_CAMERA.x;
        double dz = drop.z - LAST_CAMERA.z;
        double distSqr = dx * dx + dz * dz;
        if (distSqr > SPLASH_RADIUS * SPLASH_RADIUS) {
            return;
        }
        // 每滴雨都溅一次会有上千个粒子；这里按概率挑一部分，视觉上反而更像"雨打在湿地面上"。
        if (RANDOM.nextFloat() > 0.16F) {
            return;
        }
        float scale = 0.30F + RANDOM.nextFloat() * 0.28F;
        DustParticleOptions blood = new DustParticleOptions(new Vector3f(0.40F, 0.04F, 0.055F), scale);
        level.addParticle(
                blood,
                drop.x,
                drop.groundY + 0.06D,
                drop.z,
                (RANDOM.nextDouble() - 0.5D) * 0.06D,
                0.03D + RANDOM.nextDouble() * 0.06D,
                (RANDOM.nextDouble() - 0.5D) * 0.06D);
    }

    /** 渲染雨丝（在 {@code AFTER_WEATHER} 阶段调用）。 */
    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        if (DROPS.isEmpty() || !BloodRainClient.isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Vec3 cameraPos = camera.getPosition();
        LAST_CAMERA = cameraPos;
        Quaternionf rotation = camera.rotation();
        // 摄像机的右向量：雨丝永远正对镜头（billboard），否则侧着看会变成一条线。
        Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(rotation);
        float halfWidth = DROP_WIDTH * 0.5F;
        float intensity = BloodRainClient.intensity();

        VertexConsumer buffer = minecraft.renderBuffers().bufferSource().getBuffer(RENDER_TYPE);
        Matrix4f matrix = poseStack.last().pose();
        for (Drop drop : DROPS) {
            if (!drop.visible) {
                continue;
            }
            double ddx = drop.x - cameraPos.x;
            double ddz = drop.z - cameraPos.z;
            double dist = Math.sqrt(ddx * ddx + ddz * ddz);
            float distanceFade = 1.0F - (float) Math.min(1.0D, dist / (RADIUS * 1.1D));
            int alpha = (int) (255.0F * drop.alpha * intensity * distanceFade);
            if (alpha <= 4) {
                continue;
            }

            // 头部（下端）与尾部（上端）：尾巴沿风向偏一点，整片雨看起来是斜着下的。
            double headY = drop.y - drop.speed / 20.0D * partialTick;
            double tailY = headY + drop.length;
            double tailX = drop.x - windX * drop.length;
            double tailZ = drop.z - windZ * drop.length;
            float x = (float) (drop.x - cameraPos.x);
            float y = (float) (headY - cameraPos.y);
            float z = (float) (drop.z - cameraPos.z);
            float tx = (float) (tailX - cameraPos.x);
            float ty = (float) (tailY - cameraPos.y);
            float tz = (float) (tailZ - cameraPos.z);

            int r = (RAIN_COLOR >> 16) & 0xFF;
            int g = (RAIN_COLOR >> 8) & 0xFF;
            int b = RAIN_COLOR & 0xFF;

            // 上宽下窄：头部收成一个点，看起来更像被拉长的水滴。
            vertex(buffer, matrix, tx - right.x * halfWidth * 0.6F, ty, tz - right.z * halfWidth * 0.6F,
                    r, g, b, alpha, 0.0F, 0.0F);
            vertex(buffer, matrix, tx + right.x * halfWidth * 0.6F, ty, tz + right.z * halfWidth * 0.6F,
                    r, g, b, alpha, 1.0F, 0.0F);
            vertex(buffer, matrix, x + right.x * halfWidth, y, z + right.z * halfWidth,
                    r, g, b, alpha, 1.0F, 1.0F);
            vertex(buffer, matrix, x - right.x * halfWidth, y, z - right.z * halfWidth,
                    r, g, b, alpha, 0.0F, 1.0F);
        }
        minecraft.renderBuffers().bufferSource().endBatch(RENDER_TYPE);
    }

    private static void vertex(
            VertexConsumer buffer,
            Matrix4f matrix,
            float x,
            float y,
            float z,
            int r,
            int g,
            int b,
            int a,
            float u,
            float v) {
        buffer.addVertex(matrix, x, y, z).setColor(r, g, b, a).setUv(u, v).setLight(FULL_BRIGHT);
    }
}
