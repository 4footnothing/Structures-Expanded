package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;

import java.util.Set;

// Our structures keep clear of vanilla ones, which also keeps vanilla ones out of ours: one of ours is dropped where a vanilla
// structure set would start one of its structures within GAP chunks (its spread grid and frequency put a start there, and one of
// the set's structures allows the biome there, at our height). Vanilla's starts follow a fixed grid, so nothing has to be
// generated to know; ours give way. Surface sets count for ours near the surface, deep ones (and the Nether's, whose surface
// height is the roof) for ours underground. Strongholds (rings) and the tiny scattered ones (mineshafts, fossils) aren't counted.
// Called from StructureMixin for every structure of ours that is about to start.
public class VanillaStructureGap {

    private static final int GAP = 5, BIG_GAP = 8; // chunks between the two start chunks
    private static final int UNDERGROUND = 12;     // blocks under the surface that make one of ours a deep one
    private static final int SKY = 30;             // blocks over the surface that make one of ours a sky one (never clashes)
    private static final Set<String> SEA_FLOOR = Set.of("ocean_monuments", "shipwrecks", "ocean_ruins");
    private static final Set<String> BIG = Set.of("nether_complexes", "woodland_mansions", "ancient_cities");
    private static final Set<String> SURFACE = Set.of("villages", "desert_pyramids", "igloos", "jungle_temples", "swamp_huts",
            "pillager_outposts", "woodland_mansions", "ocean_monuments", "shipwrecks", "ocean_ruins", "ruined_portals", "trail_ruins",
            "nether_complexes", "end_cities");
    private static final Set<String> DEEP = Set.of("ancient_cities", "trial_chambers", "nether_complexes", "ruined_portals");

    public static boolean isOurs(Structure structure, Structure.Context context) {
        Identifier id = context.dynamicRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getId(structure);
        return id != null && id.getNamespace().equals(Structuresexpanded.MOD_ID);
    }

    public static boolean clashes(Structure.Context context, BlockPos at) {
        ChunkPos ours = context.chunkPos();
        int surface = context.chunkGenerator().getHeightInGround(at.getX(), at.getZ(), Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
        if (at.getY() > surface + SKY) {
            return false; // balloons and airships float far above anything vanilla builds
        }
        int floor = context.chunkGenerator().getHeightInGround(at.getX(), at.getZ(), Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig());
        boolean afloat = floor < surface - 2; // rafts and boats: the sea's own structures lie on the bottom, under them
        Registry<StructureSet> sets = context.dynamicRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET);
        for (String name : at.getY() < surface - UNDERGROUND ? DEEP : SURFACE) {
            StructureSet set = sets.get(Identifier.ofVanilla(name));
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement spread) || (afloat && SEA_FLOOR.contains(name))) {
                continue;
            }
            int gap = BIG.contains(name) ? BIG_GAP : GAP, spacing = spread.getSpacing();
            for (int regionX = Math.floorDiv(ours.x - gap, spacing); regionX <= Math.floorDiv(ours.x + gap, spacing); regionX++) {
                for (int regionZ = Math.floorDiv(ours.z - gap, spacing); regionZ <= Math.floorDiv(ours.z + gap, spacing); regionZ++) {
                    ChunkPos start = spread.getStartChunk(context.seed(), regionX * spacing, regionZ * spacing);
                    if (Math.abs(start.x - ours.x) <= gap && Math.abs(start.z - ours.z) <= gap && spread.applyFrequencyReduction(start.x, start.z, context.seed())
                            && allows(context, set, new BlockPos(start.getCenterX(), at.getY(), start.getCenterZ()))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean allows(Structure.Context context, StructureSet set, BlockPos pos) {
        RegistryEntry<Biome> biome = context.biomeSource().getBiome(BiomeCoords.fromBlock(pos.getX()), BiomeCoords.fromBlock(pos.getY()),
                BiomeCoords.fromBlock(pos.getZ()), context.noiseConfig().getMultiNoiseSampler());
        return set.structures().stream().anyMatch(entry -> entry.structure().value().getValidBiomes().contains(biome));
    }
}
