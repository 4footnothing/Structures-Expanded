package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.List;

// One of our structures never generates within its set's spacing of the same structure (two husk holds a few chunks apart: in a desert
// nearly every spot of the dungeon set picks the husk hold). Before a spot tries one (ChunkGeneratorMixin), the set's 8 neighbouring
// spots closer than that are worked out the way vanilla picks: its weighted order, the first whose biome fits (the biome at the spot's
// surface, an estimate of the structure's own check). If one of them would get the same structure and comes first (west, then north),
// this spot skips it and goes on to its next pick. Tents may stand close together (asked Dec 8). /locate loads the chunk's starts before it reports one, so it agrees.
public final class SameTypeSpacing {

    private SameTypeSpacing() {
    }

    public static boolean tooClose(ChunkGenerator generator, StructureSet set, RegistryEntry<Structure> structure,
                                   StructurePlacementCalculator calculator, NoiseConfig noise, HeightLimitView world, ChunkPos pos) {
        if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)
                || !structure.getKey().map(key -> key.getValue().getNamespace().equals(Structuresexpanded.MOD_ID) && !key.getValue().getPath().startsWith("tent/")).orElse(false)) {
            return false;
        }
        int spacing = spread.getSpacing(), cellX = Math.floorDiv(pos.x, spacing), cellZ = Math.floorDiv(pos.z, spacing);
        long seed = calculator.getStructureSeed();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                ChunkPos other = spread.getStartChunk(seed, (cellX + dx) * spacing, (cellZ + dz) * spacing);
                int gapX = other.x - pos.x, gapZ = other.z - pos.z;
                boolean first = other.x < pos.x || other.x == pos.x && other.z < pos.z;
                if (first && gapX * gapX + gapZ * gapZ < spacing * spacing && spread.shouldGenerate(calculator, other.x, other.z)
                        && pick(generator, set, seed, noise, world, other) == structure) {
                    return true;
                }
            }
        }
        return false;
    }

    // The structure vanilla's pick at this spot would most likely land on (null: none fits).
    private static RegistryEntry<Structure> pick(ChunkGenerator generator, StructureSet set, long seed, NoiseConfig noise, HeightLimitView world, ChunkPos pos) {
        int x = pos.getStartX(), z = pos.getStartZ();
        int y = generator.getHeightInGround(x, z, Heightmap.Type.WORLD_SURFACE_WG, world, noise);
        RegistryEntry<Biome> biome = generator.getBiomeSource().getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(y), BiomeCoords.fromBlock(z),
                noise.getMultiNoiseSampler());
        List<StructureSet.WeightedEntry> left = new ArrayList<>(set.structures());
        if (left.size() == 1) {
            return fits(left.getFirst(), biome) ? left.getFirst().structure() : null;
        }
        ChunkRandom random = new ChunkRandom(new CheckedRandom(0L));
        random.setCarverSeed(seed, pos.x, pos.z);
        int total = left.stream().mapToInt(StructureSet.WeightedEntry::weight).sum();
        while (!left.isEmpty()) { // as ChunkGenerator.setStructureStarts draws them
            int roll = random.nextInt(total), index = 0;
            for (StructureSet.WeightedEntry entry : left) {
                roll -= entry.weight();
                if (roll < 0) {
                    break;
                }
                index++;
            }
            StructureSet.WeightedEntry entry = left.get(index);
            if (fits(entry, biome)) {
                return entry.structure();
            }
            left.remove(index);
            total -= entry.weight();
        }
        return null;
    }

    private static boolean fits(StructureSet.WeightedEntry entry, RegistryEntry<Biome> biome) {
        return entry.structure().value().getValidBiomes().contains(biome);
    }
}
