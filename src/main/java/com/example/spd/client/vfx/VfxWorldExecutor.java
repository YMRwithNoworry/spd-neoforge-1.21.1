package com.example.spd.client.vfx;

import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXEffectExecutor;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 把一份 Photon2 特效钉在<b>世界坐标</b>上的执行器。
 *
 * <p>Photon2 自带 {@code EntityEffectExecutor}（钉实体）与 {@code BlockEffectExecutor}（钉方块），
 * 但技能演出常常需要一个“每 tick 都能改目标的自由坐标”——例如黑潮沿着技能方向推进、冲击波从命中点扩散。
 * 这个执行器就是为这些场景准备的：位置是可变的世界坐标（{@link #setPosition}），朝向与缩放同样可变，
 * 每帧写进特效根节点。</p>
 *
 * <p>位置是<b>同步复制</b>的：调用方每 tick 更新一次，客户端帧渲染时读到的就是最新值，
 * 所以生物移动不会把特效落在原地。</p>
 */
public final class VfxWorldExecutor extends FXEffectExecutor {

    private final Vector3f position = new Vector3f();
    private boolean autoRemoveOnFinish = true;

    public VfxWorldExecutor(FX fx, Level level, Vec3 pos) {
        super(fx, level);
        setPosition(pos);
    }

    /** 目标世界坐标。 */
    public void setPosition(Vec3 pos) {
        position.set((float) pos.x, (float) pos.y, (float) pos.z);
    }

    public Vec3 getPosition() {
        return new Vec3(position.x, position.y, position.z);
    }

    /** 特效自然播完后是否自动销毁（一次性特效要，循环特效不要）。 */
    public VfxWorldExecutor setAutoRemoveOnFinish(boolean value) {
        this.autoRemoveOnFinish = value;
        return this;
    }

    /** 创建运行时并把特效根节点放到当前位置。 */
    public void start() {
        resetFinishedNotification();
        this.runtime = fx.createRuntime();
        IFXObject root = runtime.getRoot();
        root.updatePos(new Vector3f(position));
        root.updateRotation(rotation);
        root.updateScale(scale);
        runtime.emit(this, delay);
    }

    @Override
    public void updateFXObjectTick(IFXObject object) {
        if (!isRoot(object)) {
            return;
        }
        if (runtimeEnded()) {
            if (autoRemoveOnFinish) {
                var rt = getRuntime();
                if (rt != null && rt.isValid()) {
                    rt.destroy(true);
                }
            }
        }
    }

    @Override
    public void updateFXObjectFrame(IFXObject object, float partialTick) {
        if (!isRoot(object)) {
            return;
        }
        // 位置/朝向/缩放都是调用方可变的，必须每帧写回根节点。
        object.updatePos(new Vector3f(position));
        object.updateRotation(rotation);
        object.updateScale(scale);
    }

    private boolean isRoot(IFXObject object) {
        return getRuntime() != null && object == getRuntime().root;
    }

    /** 把旋转量设为「绕 Y 轴 yaw、绕 X 轴 pitch」。 */
    public void setRotationYXZ(float yawDegrees, float pitchDegrees, float rollDegrees) {
        setRotation(new Quaternionf().rotationYXZ(
                (float) Math.toRadians(yawDegrees),
                (float) Math.toRadians(pitchDegrees),
                (float) Math.toRadians(rollDegrees)));
    }
}
