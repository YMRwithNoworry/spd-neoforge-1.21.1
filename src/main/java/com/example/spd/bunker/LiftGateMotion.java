package com.example.spd.bunker;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** Blockbench's mirrored telescoping panels share the right leaf's linear tracks, in game ticks. */
public final class LiftGateMotion {
    public static final float SCALE = 3f / 37.5f;
    private record Clips(Tracks open, Tracks close) {}
    private record Tracks(float[][] slide, float[][] inner_scale, float[][] middle_position,
                          float[][] middle_scale, float[][] outer_position, float[][] outer_scale) {}

    private static final Clips CLIPS = loadClips();
    private boolean opening;
    private long start = -36;

    private static Clips loadClips() {
        var stream = LiftGateMotion.class.getResourceAsStream("lift_gate.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Clips.class);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static float sample(float[][] keys, float tick) {
        if (tick <= 0) return keys[0][1];
        if (tick >= keys[keys.length - 1][0]) return keys[keys.length - 1][1];
        int i = 1;
        while (tick > keys[i][0]) i++;
        float[] a = keys[i - 1];
        float[] b = keys[i];
        return Mth.lerp((tick - a[0]) / (b[0] - a[0]), a[1], b[1]);
    }

    private Tracks tracks() {
        return opening ? CLIPS.open : CLIPS.close;
    }

    boolean opening() {
        return opening;
    }

    void move(boolean open, long now) {
        float offset = slide(now, 0);
        opening = open;
        // When proximity changes mid-cycle, resume at the same gap on the opposite track.
        float[][] keys = tracks().slide;
        int i = 1;
        while (i < keys.length - 1 && (open ? keys[i][1] < offset : keys[i][1] > offset)) i++;
        float[] a = keys[i - 1];
        float[] b = keys[i];
        start = now - Math.round(Mth.lerp((offset - a[1]) / (b[1] - a[1]), a[0], b[0]));
    }

    public float slide(long now, float partialTick) {
        return sample(tracks().slide, now - start + partialTick);
    }

    public record Pose(float slide, float innerScale, float middleOffset, float middleScale,
                       float outerOffset, float outerScale) {}

    public Pose pose(long now, float partialTick) {
        Tracks keys = tracks();
        float t = now - start + partialTick;
        return new Pose(sample(keys.slide, t), sample(keys.inner_scale, t), sample(keys.middle_position, t),
                sample(keys.middle_scale, t), sample(keys.outer_position, t), sample(keys.outer_scale, t));
    }

    void write(CompoundTag tag) {
        tag.putBoolean("Opening", opening);
        tag.putLong("GateStart", start);
    }

    void read(CompoundTag tag) {
        opening = tag.getBoolean("Opening");
        start = tag.getLong("GateStart");
    }
}
