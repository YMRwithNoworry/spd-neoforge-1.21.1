package com.example.spd.worldgen;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;

/** 以山间平地中心为原点，逐列生成。无需加载邻区块或依赖区块生成顺序。 */
final class RuinedArena {
    private static final Block JADE = Spd.JADE_FRACTURE.get();
    private static final Block MOSS = Spd.MOSS_ORE.get();
    private static final Block OLIVE = Spd.OLIVE_FRACTURE.get();
    private static final Block FRACTURED = Spd.VERDANT_FRACTURE.get();
    static final int FOUNDATION = -3;
    static final int HEIGHT = 52;
    static final int RADIUS = 59;

    private final Block[] column = new Block[HEIGHT - FOUNDATION];
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private final BlockPos center;
    private final WorldGenLevel level;

    RuinedArena(WorldGenLevel level, BlockPos center) {
        this.level = level;
        this.center = center;
    }

    void build(int worldX, int worldZ) {
        int x = worldX - center.getX();
        int z = worldZ - center.getZ();
        int ax = Math.abs(x);
        double radius = Math.hypot(x, z);
        boolean stand = ax <= 32 && z <= -31 && z >= -59;
        boolean gate = ax <= 15 && z >= 46 && z <= 59;
        if (radius > RADIUS && !stand && !gate) return;

        java.util.Arrays.fill(column, null);
        double angle = Math.atan2(z, x);
        int wear = Math.floorMod(Mth.getSeed(worldX, center.getY(), worldZ), 11);
        fill(FOUNDATION, -1, OLIVE);
        fill(0, 0, paving(x, z, radius, angle));
        if (stand) {
            grandstand(x, -z, wear);
        } else if (gate) {
            gatehouse(ax, z, wear);
        } else if (radius >= 41) {
            terraces(x, z, radius, angle, wear);
        } else if (x >= 16 && radius >= 31) {
            river(x, z, radius, angle);
        }

        for (int i = 0; i < column.length; i++) {
            Block block = column[i];
            if (block == null) continue;
            int y = center.getY() + 1 + i + FOUNDATION;
            cursor.set(worldX, y, worldZ);
            var old = level.getBlockState(cursor);
            if (!old.isAir() && !old.is(Spd.CYST.get()) && !old.is(Blocks.STONE)) continue;
            // 成片侵蚀和少量缺角分开处理，战斗区的纹章保持完整。
            if (block == JADE && radius > 31 && wear < 4) {
                block = Math.sin(x * .39 + y * .22) + Math.cos(z * .47 - y * .32) > .6 ? MOSS : FRACTURED;
            }
            var state = block.defaultBlockState();
            if (block instanceof StairBlock) {
                // 看台朝北逐级升高，南门倒置楼梯的全高边朝向两侧立柱。
                state = gate
                        ? state.setValue(StairBlock.HALF, Half.TOP)
                                .setValue(StairBlock.FACING, x < 0 ? Direction.WEST : Direction.EAST)
                        : state.setValue(StairBlock.FACING, Direction.NORTH);
            }
            level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
        }
    }

    private void fill(int low, int high, Block block) {
        for (int y = low; y <= high; y++) column[y - FOUNDATION] = block;
    }

    // 同高铺地。双环、八枚向心矛尖与外侧放射状石缝均不占用战斗净空。
    private static Block paving(int x, int z, double r, double angle) {
        double spoke = Math.abs(Math.sin(angle * 4)) * r / 4;
        double diamond = Math.abs(x) + Math.abs(z);
        if (r < 3 || diamond == 8 || Math.abs(r - 12) < .85 || Math.abs(r - 28) < 1
                || Math.abs(r - 31) < .6 || (r > 14 && r < 26 && spoke < (r - 13) * .31)) return MOSS;
        if (r > 12 && r < 28 && (spoke < .65 || Math.abs(r - 25) < .55)) return OLIVE;
        if (r > 32 && Math.abs(Math.sin(angle * 16)) < .18) return FRACTURED;
        return JADE;
    }

    // 东侧曲河。水面低于场地一格，河床和桥下均封底，两端收在石岸之内。
    private void river(int x, int z, double r, double angle) {
        double offset = Math.abs(r - 36 - 1.3 * Math.sin(5 * angle) - .5 * Math.sin(12 * angle));
        if (offset > 4.8) return;
        fill(0, 0, OLIVE);
        if (x < 18 || Math.abs(z) >= 30) return;
        double lane = Math.min(Math.abs(z), Math.abs(Math.abs(z) - .68 * x) / 1.21);
        if (offset <= 3.4) {
            fill(-2, -1, Blocks.WATER);
            fill(0, 0, Blocks.AIR);
        }
        if (lane <= 2.5) {
            fill(1, 1, offset > 3.4 ? Spd.MOSS_ORE_SLAB.get() : MOSS);
        } else if (offset > 3.4 && lane < 3.6) {
            fill(1, 1, FRACTURED);
            fill(2, 2, Spd.VERDANT_FRACTURE_SLAB.get());
        }
    }

    private void terraces(int x, int z, double r, double angle, int wear) {
        // 32 跨拱廊，通道每隔四跨贯通，东西两侧保留地面出口。
        double sector = angle * 16 / Math.PI;
        int bay = (int) Math.floor(sector);
        double offset = Math.abs(sector - bay - .5) * 11;
        boolean exit = Math.abs(z) <= 3 || (z > 0 && Math.abs(x) <= 5);
        boolean stairs = Math.abs(Math.IEEEremainder(sector - .5, 4)) < .18;
        int tier = Math.min(12, (int) ((r - 41) * .86) + 1);
        double breach = Math.min(Math.hypot(x + 46, z - 25), Math.hypot(x - 44, z + 30));
        int broken = breach < 14 ? 1 + (int) ((14 - breach) * 1.4) + wear / 4 : 0;
        if (exit) return;
        // 残墙下保留坍落的柱段，避开出入口与平地。
        if (breach < 10 && r < 53) {
            int rubble = (int) Math.max(0, 5 - Math.abs(r - 47) - breach * .3 + wear / 4);
            fill(1, rubble, FRACTURED);
            return;
        }
        int seat = Math.max(0, tier - broken);
        if (r < 54 || broken > 0) {
            if (r > 56) seat = Math.max(0, seat - 5);
            fill(1, seat, OLIVE);
            if (seat > 0) fill(seat, seat, stairs ? MOSS : seat % 3 == 0 ? FRACTURED : JADE);
            return;
        }
        if (r > 57 && offset < 3.7) return;
        int crown = 24 + (bay % 3 == 0 ? 2 : 0);
        boolean ruin = bay == -15 || bay == 2 || bay == 10 || bay == 14 || bay == -4;
        if (breach < 24) ruin = true;
        if (ruin) crown = 13 + (int) (offset * 1.45) + wear / 3;
        fill(1, 12, OLIVE);
        fill(11, 12, MOSS);
        if (offset >= 3.3) {
            fill(13, crown, JADE);
            fill(13, 14, FRACTURED);
            if (crown >= 22) fill(19, 20, MOSS);
            if (offset >= 4.5 && !ruin) fill(crown + 1, crown + 3, FRACTURED);
        } else if (!ruin && r <= 56) {
            fill(22 - (int) (offset * offset * .40), crown, FRACTURED);
            fill(23, 23, MOSS);
            fill(crown + 1, crown + 1, Spd.OLIVE_FRACTURE_SLAB.get());
        }
    }

    private void gatehouse(int x, int z, int wear) {
        if (z < 50 || z > 57) return;
        int edge = Math.abs(x - 10);
        if (x <= 5) {
            if (z >= 52 && z <= 55) {
                fill(14 - x, 17 - x / 2, JADE);
                if (x > 0) fill(13 - x, 13 - x, Spd.VERDANT_FRACTURE_STAIRS.get());
                fill(18 - x / 2, 18 - x / 2, Spd.JADE_FRACTURE_SLAB.get());
            }
        } else if (edge <= 4) {
            int height = 25 - edge * 2 - Math.abs(z - 54) - wear / 3;
            fill(1, height, OLIVE);
            fill(1, 3, JADE);
            if (edge == 3 || z == 51) fill(4, height, FRACTURED);
            fill(13, 14, MOSS);
        }
    }

    // 北看台：两格深的座席、三条登台通道、背廊与残缺的双尖冠门。
    private void grandstand(int x, int depth, int wear) {
        int ax = Math.abs(x);
        int row = depth - 31;
        int height = Math.min(12, 1 + row / 2);
        boolean aisle = ax <= 3 || Math.abs(ax - 21) <= 1;
        if (!aisle && x < -23 && row > 6) height = Math.max(2, height - (ax - 23) - wear / 4);
        fill(1, height, OLIVE);
        fill(height, height, aisle ? MOSS : row % 2 == 0 ? JADE : FRACTURED);
        if (row < 24 && row % 2 == 0 && height == 1 + row / 2) {
            Block step = ax <= 3 ? Spd.MOSS_ORE_STAIRS.get()
                    : aisle ? Spd.OLIVE_FRACTURE_STAIRS.get() : Spd.JADE_FRACTURE_STAIRS.get();
            fill(height, height, step);
        }
        // 两侧的阶梯式扶壁像向内折断的獠牙，前端留出完整横向通道。
        int tooth = Math.abs(ax - 15);
        if (tooth <= 4 && depth >= 34 && depth <= 50) {
            int foot = Math.min(4 - tooth, Math.min(depth - 34, 50 - depth));
            int shaft = Math.max(0, 31 - tooth * 5 - Math.abs(depth - 43) * 4);
            if (x > 0) shaft = Math.min(shaft, 15 + wear / 2);
            int cap = Math.max(height + 1 + foot, shaft);
            fill(height, height, OLIVE);
            fill(height + 1, cap, tooth == 0 ? MOSS : OLIVE);
            if (tooth <= 3 && depth >= 37 && depth <= 46) {
                fill(height + 1, Math.min(cap, 11), JADE);
                if (cap >= 15) fill(13, 14, FRACTURED);
            }
            return;
        }
        if (depth < 53 || (x < -23 && depth < 56)) return;
        if (depth == 53 && ax >= 7 && ax < 12) fill(height, height, JADE);
        if (ax >= 12) {
            int distance = (ax - 12) % 9;
            int pier = Math.min(distance, 9 - distance);
            if (depth < 56 && pier > 1) return;
            int cap = x < -23 ? 16 + wear / 2 : 28 + (pier <= 1 ? 2 : 0);
            if (pier <= 1) {
                fill(height, height, OLIVE);
                fill(height + 1, cap, JADE);
                fill(14, 15, MOSS);
                if (cap > 24) fill(23, 24, FRACTURED);
            } else if (cap > 24) {
                fill(22 + pier, cap, OLIVE);
                fill(27, 27, MOSS);
            }
            return;
        }
        if (ax <= 6) {
            if (depth >= 55 && depth <= 58) {
                // 冠门正中悬垂的菱形石徽，与地面纹章对齐。
                if (ax <= 3) {
                    fill(20 + ax, 26 - ax, MOSS);
                    if (ax == 0) fill(26, 33, FRACTURED);
                }
                fill(33 - ax, 38 - ax, JADE);
                fill(34 - ax, 34 - ax, MOSS);
                if (ax <= 2) fill(38 - ax, 43 - ax * 2, FRACTURED);
            }
            return;
        }
        int edge = Math.abs(ax - 9);
        int top = 49 - edge * 5 - Math.abs(depth - 56) * 3;
        if (x < 0) top = Math.min(top, 36 + wear / 2 - edge);
        fill(13, top, edge == 0 ? OLIVE : JADE);
        fill(13, 16, FRACTURED);
        fill(26, 27, MOSS);
        if (depth == 53 && edge == 0) fill(17, 25, MOSS);
    }
}
