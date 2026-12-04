package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.world.Creeks;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;
import net.minecraft.world.gen.noise.NoiseConfig;

// Our structures skip a spot where a piece would stand on or beside a creek (ChunkGeneratorMixin; WheatFieldFeature's homes): CreekFeature
// keeps off structures, so the creek ran into a wall of dirt and on again past it. Pieces up in the air or deep underground don't count.
public final class CreekClearance {

    private static final int STEP = 4, CLEAR = 10; // CLEAR: past the water, CreekFeature's structure gap (3), its steep banks and the grid's slack

    private CreekClearance() {
    }

    public static boolean onCreek(StructureStart start, NoiseConfig noise) {
        MultiNoiseUtil.MultiNoiseSampler sampler = noise.getMultiNoiseSampler();
        Creeks.Land land = new Creeks.Land(ModBiomes.seed(), sampler.depth(), sampler.temperature(), sampler.humidity(), sampler.continentalness(),
                sampler.erosion(), sampler.weirdness());
        LongSet seen = new LongOpenHashSet();
        for (StructurePiece piece : start.getChildren()) {
            BlockBox box = piece.getBoundingBox();
            if (box.getMinY() > Creeks.WATER_TOP + Creeks.REACH || box.getMaxY() < Creeks.WATER_TOP - 4) {
                continue;
            }
            for (int x = Math.floorDiv(box.getMinX(), STEP); x <= Math.floorDiv(box.getMaxX(), STEP); x++) {
                for (int z = Math.floorDiv(box.getMinZ(), STEP); z <= Math.floorDiv(box.getMaxZ(), STEP); z++) {
                    if (seen.add(ChunkPos.toLong(x, z))) {
                        Creeks.Hit hit = Creeks.find(land, x * STEP, z * STEP);
                        if (hit.distance() < hit.halfWidth() + CLEAR) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
