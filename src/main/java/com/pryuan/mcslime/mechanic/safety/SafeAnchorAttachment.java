package com.pryuan.mcslime.mechanic.safety;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

/**
 * Player attachment caching last verified safe standing positions for Overworld shores
 * and Grey Labyrinth stone ledges.
 */
public class SafeAnchorAttachment {
    public static final MapCodec<SafeAnchorAttachment> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.DOUBLE.optionalFieldOf("ow_x", 0.5D).forGetter(a -> a.overworldPos.x),
            Codec.DOUBLE.optionalFieldOf("ow_y", 73.0D).forGetter(a -> a.overworldPos.y),
            Codec.DOUBLE.optionalFieldOf("ow_z", 18.5D).forGetter(a -> a.overworldPos.z),
            Codec.BOOL.optionalFieldOf("ow_valid", false).forGetter(SafeAnchorAttachment::hasOverworldAnchor),
            Codec.DOUBLE.optionalFieldOf("lab_x", 8.5D).forGetter(a -> a.labyrinthPos.x),
            Codec.DOUBLE.optionalFieldOf("lab_y", 97.0D).forGetter(a -> a.labyrinthPos.y),
            Codec.DOUBLE.optionalFieldOf("lab_z", 8.5D).forGetter(a -> a.labyrinthPos.z),
            Codec.BOOL.optionalFieldOf("lab_valid", false).forGetter(SafeAnchorAttachment::hasLabyrinthAnchor)
    ).apply(inst, (ox, oy, oz, ov, lx, ly, lz, lv) -> {
        SafeAnchorAttachment a = new SafeAnchorAttachment();
        a.overworldPos = new Vec3(ox, oy, oz);
        a.hasOverworld = ov;
        a.labyrinthPos = new Vec3(lx, ly, lz);
        a.hasLabyrinth = lv;
        return a;
    }));

    private Vec3 overworldPos = new Vec3(0.5D, 73.0D, 18.5D);
    private boolean hasOverworld = false;

    private Vec3 labyrinthPos = new Vec3(8.5D, 97.0D, 8.5D);
    private boolean hasLabyrinth = false;

    public Vec3 getOverworldAnchor() {
        return overworldPos;
    }

    public boolean hasOverworldAnchor() {
        return hasOverworld;
    }

    public void setOverworldAnchor(Vec3 pos) {
        if (pos != null) {
            this.overworldPos = pos;
            this.hasOverworld = true;
        }
    }

    public Vec3 getLabyrinthAnchor() {
        return labyrinthPos;
    }

    public boolean hasLabyrinthAnchor() {
        return hasLabyrinth;
    }

    public void setLabyrinthAnchor(Vec3 pos) {
        if (pos != null) {
            this.labyrinthPos = pos;
            this.hasLabyrinth = true;
        }
    }
}
