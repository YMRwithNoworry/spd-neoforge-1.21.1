package com.example.spd.difficulty;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 「这个世界现在是什么难度」的唯一读写入口。
 *
 * <p>数据落在<b>主世界</b>的存档数据里（{@code data/spd_difficulty.dat}），所以难度是<b>按世界</b>记的：
 * 换存档就换难度，服务器重启后仍然记得。存档里读不到时（旧存档、第一次装本模组）用
 * {@link SpdDifficulty#defaultDifficulty()}，绝不因为「数据缺失」把旧世界判成别的档位。</p>
 *
 * <p>读路径上有意加了一层静态缓存 {@link #current}：怪物属性缩放、对视计时这些消费点每 tick 都可能
 * 问一次难度，而 {@code DimensionDataStorage#computeIfAbsent} 每次都要查表；缓存只在世界加载
 * （{@link #loadFrom}）与命令改档（{@link #set}）时更新，读侧就是一个 volatile 字段。</p>
 *
 * <p><b>为什么不做客户端同步</b>：全部消费点都在服务端（生成、属性、AI 计时），客户端不需要知道难度。
 * 玩家看到的难度信息由服务端发消息（进服提示 / 改档广播）与命令回执带过去。</p>
 */
public final class SpdDifficultyState {

    /** 存档文件名（主世界 {@code data/} 目录下）。 */
    private static final String DATA_NAME = "spd_difficulty";

    /** NBT 里的字段名。 */
    private static final String TAG_DIFFICULTY = "Difficulty";

    /**
     * 当前世界的难度缓存。
     *
     * <p>初始值是默认档，因此「还没加载任何世界」时（例如数据生成、独立工具的类初始化）读到的是
     * 普通档而不是 null，所有消费点都不用做空判断。</p>
     */
    private static volatile SpdDifficulty current = SpdDifficulty.defaultDifficulty();

    /** 上一次 {@link #loadFrom} 时存档里是不是本来就有难度数据（自检与日志用来区分「新世界」和「读档」）。 */
    private static volatile boolean lastLoadHadData;

    private SpdDifficultyState() {
    }

    /** 当前世界的难度；永远非 null。 */
    public static SpdDifficulty current() {
        return current;
    }

    /** 上一次加载世界时，存档里是否本来就有难度数据。 */
    public static boolean hadDataOnLoad() {
        return lastLoadHadData;
    }

    /**
     * 从世界存档里读出难度并刷新缓存。<b>世界加载时调用一次</b>。
     *
     * @return {@code true} 表示这个存档里<b>原本没有</b>本模组的难度数据（新世界，或装有本模组之前的
     *         旧世界），调用方据此决定要不要把建世界界面里选的档位填进去（见
     *         {@link SpdDifficultyEvents}）。注意：为 {@code true} 时缓存已经被写成默认档，
     *         因为「先有世界、后有难度」的旧存档必须有一个确定的档位可用。
     */
    public static boolean loadFrom(ServerLevel level) {
        SpdDifficultyData data = level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SpdDifficultyData::new, SpdDifficultyData::load), DATA_NAME);
        current = data.difficulty();
        lastLoadHadData = data.persisted();
        return !data.persisted();
    }

    /**
     * 改档并立刻写盘。<b>只应该在服务端、持有主世界时调用</b>。
     *
     * @return 是否真的发生了变化（命令据此决定要不要广播）。
     */
    public static boolean set(ServerLevel level, SpdDifficulty difficulty) {
        SpdDifficultyData data = level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SpdDifficultyData::new, SpdDifficultyData::load), DATA_NAME);
        boolean changed = data.difficulty() != difficulty;
        data.setDifficulty(difficulty);
        current = difficulty;
        return changed;
    }

    /**
     * 取「某个世界所属服务器」的主世界，用来读写存档数据。
     *
     * <p>难度是整个世界共用的，所以不管从哪个维度问，答案都从主世界取。</p>
     */
    public static ServerLevel overworldOf(Level level) {
        if (level.getServer() == null) {
            return null;
        }
        return level.getServer().overworld();
    }

    /**
     * 存档数据本体：一个字段 + 一个「这份数据是从盘里读出来的吗」的标记。
     */
    private static final class SpdDifficultyData extends SavedData {

        private SpdDifficulty difficulty = SpdDifficulty.defaultDifficulty();

        /**
         * {@code true} 表示这份数据是从磁盘反序列化出来的（存档里本来就有难度）。
         *
         * <p>新世界与旧存档都走 {@code new SpdDifficultyData()}，于是这个标记能精确回答
         * 「这个世界有没有被记过难度」，而不用另外查文件是否存在。</p>
         */
        private boolean persisted;

        private SpdDifficultyData() {
            this.persisted = false;
        }

        private static SpdDifficultyData load(CompoundTag tag, HolderLookup.Provider registries) {
            SpdDifficultyData data = new SpdDifficultyData();
            // 认不出来的字符串（手工改过存档 / 以后删过档位）一律退回默认档，而不是抛异常把世界卡住。
            SpdDifficulty parsed = SpdDifficulty.byId(tag.getString(TAG_DIFFICULTY));
            data.difficulty = parsed != null ? parsed : SpdDifficulty.defaultDifficulty();
            data.persisted = true;
            return data;
        }

        private SpdDifficulty difficulty() {
            return this.difficulty;
        }

        private boolean persisted() {
            return this.persisted;
        }

        private void setDifficulty(SpdDifficulty difficulty) {
            this.difficulty = difficulty;
            this.persisted = true;
            this.setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putString(TAG_DIFFICULTY, this.difficulty.id());
            return tag;
        }
    }
}
