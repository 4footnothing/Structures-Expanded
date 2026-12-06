package fourfootnothing.structuresexpanded.boss;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

// A summoned structure boss's structure gets its blocks back as generated (BossSummons), so the fight works after players mined it:
// every jigsaw piece is placed again from its template, but without its entities, and containers keep what they have now
// (RebuildContainersProcessor). While this runs, SinglePoolElementMixin hands each piece's placement data to adjust().
public final class StructureRebuild {

    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    private StructureRebuild() {
    }

    public static void rebuild(ServerWorld world, StructureStart start) {
        BlockBox first = start.getChildren().getFirst().getBoundingBox();
        BlockPos pivot = new BlockPos(first.getCenter().getX(), first.getMinY(), first.getCenter().getZ()); // as StructureStart.place
        Random random = Random.create(world.getSeed() ^ pivot.asLong());
        ACTIVE.set(true);
        try {
            for (StructurePiece piece : start.getChildren()) {
                if (piece instanceof PoolStructurePiece pool && pool.getPoolElement() instanceof SinglePoolElement) { // templates only: a feature piece would grow again
                    pool.generate(world, world.getStructureAccessor(), world.getChunkManager().getChunkGenerator(), random, piece.getBoundingBox(), pivot, false);
                }
            }
        } finally {
            ACTIVE.set(false);
        }
    }

    public static StructurePlacementData adjust(StructurePlacementData data) {
        return ACTIVE.get() ? data.setIgnoreEntities(true).addProcessor(RebuildContainersProcessor.INSTANCE) : data;
    }
}
