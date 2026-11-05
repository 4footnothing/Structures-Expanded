package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

// The fight starts: the spire's tip above the Illusioner's room blows apart like a shot-down scout airship (IllagossaScouts).
// Every block above the room's floor goes at once (saved on the Illusioner, PupilArena.removeRoof); a share of them fly off as
// tumbling block displays (BossProjectiles), outwards and up from the spire's axis.
final class IllusionerSpireTop {

    private static final int FLYING = 260;          // displays thrown (of about 4000 blocks)
    private static final double GRAVITY = 0.05;

    static void blowUp(ServerWorld world, PupilArena arena) {
        List<PupilArena.Saved> taken = new ArrayList<>(arena.removeRoof());
        if (taken.isEmpty()) {
            return;
        }
        Random random = world.getRandom();
        Vec3d axis = arena.centre;
        int top = taken.stream().mapToInt(saved -> saved.pos().getY()).max().orElse(arena.floorY);
        for (int y = arena.floorY + 4; y <= top; y += 8) { // booms up the tip
            CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, axis.x, y, axis.z, 2, 2, 2, 2, 0);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, axis.x, y, axis.z, 60, 3, 3, 3, 0.3);
        }
        Collections.shuffle(taken, new java.util.Random(random.nextLong()));
        for (PupilArena.Saved saved : taken.subList(0, Math.min(FLYING, taken.size()))) {
            Vec3d pos = Vec3d.ofCenter(saved.pos());
            Vec3d out = new Vec3d(pos.x - axis.x, 0, pos.z - axis.z);
            out = out.lengthSquared() < 0.01 ? new Vec3d(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5).normalize() : out.normalize();
            Vec3d velocity = out.multiply(0.35 + random.nextDouble() * 0.6)
                    .add((random.nextDouble() - 0.5) * 0.3, 0.25 + random.nextDouble() * 0.55, (random.nextDouble() - 0.5) * 0.3);
            UUID id = BossProjectiles.summonBlock(world, pos, saved.state(), 1F);
            BossProjectiles.launch(world, id, true, 1F, 0.1F + random.nextFloat() * 0.35F, pos, velocity, GRAVITY, (w, hit, impact) -> {
            }, (w, impact) -> CoppercaDisplays.particle(w, new BlockStateParticleEffect(ParticleTypes.BLOCK, saved.state()), impact.x, impact.y, impact.z, 6, 0.3, 0.3, 0.3, 0.1));
        }
        CoppercaDisplays.playSound(world, axis.add(0, 8, 0), "minecraft:entity.generic.explode", 6F, 0.5F);
        CoppercaDisplays.playSound(world, axis.add(0, 8, 0), "minecraft:entity.firework_rocket.large_blast", 5F, 0.6F);
        CoppercaDisplays.playSound(world, axis.add(0, 8, 0), "minecraft:block.glass.break", 5F, 0.4F);
        CoppercaGuards.shake(world, axis, 16, 0.8F);
    }
}
