package fourfootnothing.structuresexpanded.mixin.world;

import net.minecraft.block.Blocks;
import net.minecraft.structure.IglooGenerator;
import net.minecraft.structure.SimpleStructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Vanilla sets an igloo's height from its entrance column alone, so on a slope it floats over the low side.
// All three pieces take the average ground over the dome's footprint (raw terrain: the same in every chunk), the dome's floor gets dirt under it.
@Mixin(IglooGenerator.Piece.class)
abstract class IglooPieceMixin extends SimpleStructurePiece {

    @Unique private static final int[] DX = {0, 3, 6}, DZ = {0, 4, 7}; // top template is 7 x 8, its entrance column at (3, 0)
    @Unique private int structuresexpanded$floor;

    IglooPieceMixin(StructurePieceType type, int length, StructureTemplateManager manager, Identifier id, String template, StructurePlacementData data, BlockPos pos) {
        super(type, length, manager, id, template, data, pos);
    }

    @Redirect(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/StructureWorldAccess;getTopY(Lnet/minecraft/world/Heightmap$Type;II)I"))
    private int structuresexpanded$averageGround(StructureWorldAccess world, Heightmap.Type type, int x, int z,
                                                 StructureWorldAccess w, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        NoiseConfig noise = world.toServerWorld().getChunkManager().getNoiseConfig();
        int sum = 0;
        for (int dx : DX) for (int dz : DZ) {
            BlockPos o = new BlockPos(dx - 3, 0, dz).rotate(placementData.getRotation());
            sum += generator.getHeight(x + o.getX(), z + o.getZ(), type, world, noise);
        }
        int top = Math.round(sum / 9f);
        structuresexpanded$floor = top - 1; // vanilla's floor: one under the top it measured
        return top;
    }

    @Inject(method = "generate", at = @At("TAIL"))
    private void structuresexpanded$fillUnder(StructureWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot, CallbackInfo ci) {
        if (!templateIdString.equals("minecraft:igloo/top")) return;
        int floor = structuresexpanded$floor;
        for (int dx = 0; dx < 7; dx++) for (int dz = 0; dz < 8; dz++) {
            BlockPos cell = StructureTemplate.transform(placementData, new BlockPos(dx, 0, dz)).add(pos.getX(), floor, pos.getZ());
            if (!chunkBox.contains(cell) || world.getBlockState(cell).isAir()) continue; // only under the dome's own floor
            BlockPos.Mutable p = cell.mutableCopy().move(0, -1, 0);
            for (int depth = 0; depth < 12 && world.getBlockState(p).isReplaceable(); depth++, p.move(0, -1, 0)) {
                world.setBlockState(p, Blocks.DIRT.getDefaultState(), 2);
            }
        }
    }
}
