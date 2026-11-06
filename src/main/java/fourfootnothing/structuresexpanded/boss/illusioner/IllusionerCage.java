package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phase 5: under the guard hand's palm, a ring of ice bars grows down to the floor all round the Illusioner, so it's shut in from every
// side (the fingers curl down in front, the palm is the roof). The hand's cracks spread to the bars; when the hand shatters they burst.
final class IllusionerCage {

    private static final int BARS = 12, GROW = 8;
    private static final double RADIUS = 2.3;
    private static final float THICK = 0.55F;
    private static final BlockState[] STATES = {Blocks.ICE.getDefaultState(), Blocks.PACKED_ICE.getDefaultState(), Blocks.BLUE_ICE.getDefaultState()};

    // Bars hanging from 'height' over the floor at 'stand' grow down to it.
    static List<UUID> grow(ServerWorld world, Vec3d stand, double height) {
        List<UUID> bars = new ArrayList<>();
        for (int i = 0; i < BARS; i++) {
            double angle = i * 2 * Math.PI / BARS;
            Vec3d at = stand.add(Math.cos(angle) * RADIUS, 0, Math.sin(angle) * RADIUS);
            UUID id = CoppercaDisplays.summonBlock(world, at, STATES[i % STATES.length], IllusionerBoss.FX_TAG, bar((float) height, 0.01F, angle), 0);
            CoppercaDisplays.animate(world, id, bar((float) height, (float) height, angle), GROW);
            bars.add(id);
        }
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, stand.x, stand.y + height / 2, stand.z, 40, RADIUS, height / 2, RADIUS, 0.02);
        CoppercaDisplays.playSound(world, stand, "minecraft:block.glass.place", 3F, 0.6F);
        CoppercaDisplays.playSound(world, stand, "minecraft:block.amethyst_block.resonate", 3F, 0.5F);
        return bars;
    }

    // A bar from 'top' over its spot reaching 'length' down, turned to face the middle.
    private static AffineTransformation bar(float top, float length, double angle) {
        Quaternionf turn = new Quaternionf().rotationY((float) -angle);
        Vector3f corner = turn.transform(new Vector3f(-THICK / 2, 0, -THICK / 2)).add(0, top - length, 0);
        return new AffineTransformation(corner, turn, new Vector3f(THICK, length, THICK), new Quaternionf());
    }

    // Cracks spreading from the hand: every 'every'-th bar turns into this block.
    static void crack(ServerWorld world, List<UUID> bars, BlockState state, int every, int offset) {
        for (int i = offset; i < bars.size(); i += every) {
            if (world.getEntity(bars.get(i)) instanceof DisplayEntity.BlockDisplayEntity display) {
                display.setBlockState(state);
            }
        }
    }

    // The hand shattered: the bars burst into flying shards.
    static void shatter(ServerWorld world, List<UUID> bars, Vec3d stand) {
        Random random = world.getRandom();
        for (UUID id : bars) {
            if (world.getEntity(id) instanceof DisplayEntity.BlockDisplayEntity display) {
                Vec3d at = display.getPos().add(0, 1 + random.nextDouble() * 3, 0);
                Vec3d out = at.subtract(stand).multiply(1, 0, 1).normalize();
                Vec3d velocity = out.multiply(0.3 + random.nextDouble() * 0.3).add(0, 0.3 + random.nextDouble() * 0.3, 0);
                BlockState state = display.getBlockState();
                UUID shard = BossProjectiles.summonBlock(world, at, state, 0.5F);
                BossProjectiles.launch(world, shard, true, 0.5F, 0.4F, at, velocity, 0.06, (w, player, impact) -> {
                }, (w, impact) -> CoppercaDisplays.particle(w, new BlockStateParticleEffect(ParticleTypes.BLOCK, state), impact.x, impact.y + 0.2, impact.z, 6, 0.2, 0.1, 0.2, 0.1));
            }
            CoppercaDisplays.discard(world, id);
        }
        bars.clear();
    }

    // The guard moved on or the fight ended: the bars melt away.
    static void discard(ServerWorld world, List<UUID> bars) {
        for (UUID id : bars) {
            if (world.getEntity(id) instanceof DisplayEntity display) {
                Vec3d at = display.getPos();
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 2, at.z, 6, 0.2, 1.5, 0.2, 0.02);
            }
            CoppercaDisplays.discard(world, id);
        }
        bars.clear();
    }
}
