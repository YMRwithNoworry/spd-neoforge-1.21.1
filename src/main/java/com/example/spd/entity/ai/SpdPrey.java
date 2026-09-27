package com.example.spd.entity.ai;

import com.example.spd.Spd;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

/**
 * 「本模组生物」与「猎物」的唯一判定入口。
 *
 * <p>玩法规则：本模组除怨骸爬噬者（清道夫）以外的所有生物，默认敌视<b>一切不属于 {@code spd}
 * 命名空间的 {@link Mob}</b>——既包括原版的敌对生物，也包括牛、羊、村民这类被动生物，以及其它
 * 模组的生物。玩家不是 {@link Mob}，永远不会被这套判定当成猎物。</p>
 *
 * <p>判定只看实体类型的注册命名空间，与实体当前状态无关：因此同一命名空间下的生物互为同类，
 * （包括被击杀后新生成的怨骸爬噬者）不会互相攻击。</p>
 *
 * <p>怨骸爬噬者的方向正好相反：它不主动攻击任何东西，遇到非模组活体就逃，用的就是本类的
 * {@link #isForeignLivingEntity(Entity)} —— 同一套命名空间规则，只是拿来做“躲什么”而不是“打什么”。</p>
 *
 * <p>注意与 {@link com.example.spd.entity.GrudgeSense#isInfectedMob(Entity)} 的区别：那个方法只认
 * 本模组命名空间下的 {@code Monster}（用于“攻击感染生物累积怨恨值”），而这里的猎物判定必须覆盖
 * 全部 {@code Mob}，两者语义不同，因此各留一份而不合并。</p>
 */
public final class SpdPrey {

    private SpdPrey() {
    }

    /**
     * 该实体是否属于本模组命名空间（{@code spd}）。
     */
    public static boolean isSpdEntity(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id != null && Spd.MOD_ID.equals(id.getNamespace());
    }

    /**
     * 是否是本模组生物可以主动锁定的猎物：活着、且不属于 {@code spd} 命名空间的 {@link Mob}。
     *
     * <p>玩家不是 {@link Mob}，这里再显式排除一次，保证玩家在任何情况下都不会被这套目标选择当成
     * 猎物（玩家仍由各生物原有的目标 AI 负责）。</p>
     */
    public static boolean isValidPrey(Entity candidate) {
        return candidate instanceof Mob mob
                && !(candidate instanceof Player)
                && mob.isAlive()
                && !isSpdEntity(mob);
    }

    /**
     * 是否是「模组外的活体」：活着、不是旁观者、且不属于 {@code spd} 命名空间。
     *
     * <p>这是怨骸爬噬者逃跑行为（{@link FleeForeignCreaturesGoal}）的判定入口，与
     * {@link #isValidPrey} 共用同一套命名空间规则，但有两处刻意不同：</p>
     * <ul>
     *   <li><b>包含玩家</b>——爬噬者躲的是「一切不是本模组的活体」，玩家也在这条里；</li>
     *   <li>覆盖全部 {@link LivingEntity} 而不只是 {@link Mob}，非怪物的活体（例如其它模组
     *       自行实现的生物）同样算数。</li>
     * </ul>
     */
    public static boolean isForeignLivingEntity(Entity candidate) {
        return candidate instanceof LivingEntity living
                && living.isAlive()
                && !living.isSpectator()
                && !isSpdEntity(living);
    }
}
