package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameRules;

// Raverphalas's second phase (half health, in a fight): like a vanilla ravager trampling leaves, but he smashes
// through any block he runs into. Never the ground under him, block entities (chests...), liquids or very hard
// blocks (obsidian and up). Needs mobGriefing, like vanilla.
public class RaverphalasRampage {

    private static final float MAX_HARDNESS = 50; // obsidian
    private static final double REACH = 0.2;      // same margin vanilla uses for leaves

    public static void tick(MobEntity raver, ServerWorld world, boolean engaged) {
        if (!engaged || !raver.horizontalCollision || !StructureBosses.isHalfHealth(raver) || !world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            return;
        }
        Box box = raver.getBoundingBox().expand(REACH);
        int floor = MathHelper.floor(raver.getY() + 0.5); // blocks he stands on stay
        boolean broke = false;
        for (BlockPos pos : BlockPos.iterate(MathHelper.floor(box.minX), Math.max(floor, MathHelper.floor(box.minY)), MathHelper.floor(box.minZ),
                MathHelper.floor(box.maxX), MathHelper.floor(box.maxY), MathHelper.floor(box.maxZ))) {
            BlockState state = world.getBlockState(pos);
            float hardness = state.getHardness(world, pos);
            if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty() || hardness < 0 || hardness >= MAX_HARDNESS
                    || state.getCollisionShape(world, pos).isEmpty()) {
                continue;
            }
            broke |= world.breakBlock(pos, true, raver);
        }
        if (broke) {
            CoppercaDisplays.playSound(world, raver.getPos(), "minecraft:entity.ravager.attack", 1.0F, 0.7F);
        }
    }
}
