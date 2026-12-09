package fourfootnothing.structuresexpanded.boss.golem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Blocks;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Golem's iron ring (below half health, every 15s): iron blocks circle him, then beams lock onto every
// survival player within 15 blocks and drag them right up against him. The drag moves them server-side and
// teleports the client there each tick, so sneaking can't hold them on an edge and walking away doesn't work.
// Kept in his saved fight (GolemBoss.Fight): a loaded ring gets its blocks back where they were.
public class GolemIronRing {

    public static final String TAG = "golem_iron_ring";
    private static final int BLOCKS = 8;
    private static final float BLOCK_SIZE = 0.6F;
    private static final double RADIUS = 2.4;
    private static final double HEIGHT = 1.5;       // ring height above his feet
    private static final double SPIN = 0.15;        // radians per tick
    private static final int BEAM_START = 15;       // spin-up before the beams
    private static final int DURATION = 70;
    private static final double BEAM_RANGE = 15;
    private static final double PULL = 0.45;        // blocks per tick towards him
    private static final double CONTACT = 0.25;     // stop this far from his hitbox (touching him)
    private static final DustParticleEffect BEAM = CoppercaDisplays.dust(0xD8D8D8, 1.2F);
    private static final BlockStateParticleEffect IRON_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.getDefaultState());

    static final class Ring {
        static final Codec<Ring> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("age").forGetter(ring -> ring.age),
                Codec.DOUBLE.fieldOf("angle").forGetter(ring -> ring.angle),
                Uuids.INT_STREAM_CODEC.listOf().optionalFieldOf("blocks", List.of()).forGetter(ring -> ring.blocks.isEmpty() ? ring.old : ring.blocks)
        ).apply(instance, (age, angle, blocks) -> {
            Ring ring = new Ring();
            ring.age = age;
            ring.angle = angle;
            ring.old = blocks;
            return ring;
        }));

        final List<UUID> blocks = new ArrayList<>(); // empty: read from a save, made again on its first tick
        List<UUID> old = List.of(); // the ones it had when saved: go then (still there if only he unloaded)
        int age;
        double angle;
    }

    static void start(IronGolemEntity golem, ServerWorld world, GolemBoss.Fight fight) {
        if (fight.ring != null) {
            return;
        }
        fight.ring = new Ring();
        place(golem, world, fight.ring);
        CoppercaDisplays.playSound(world, golem.getPos(), "minecraft:block.anvil.place", 1.0F, 0.5F);
        CoppercaDisplays.playSound(world, golem.getPos(), "minecraft:block.beacon.activate", 1.0F, 1.4F);
    }

    private static void place(IronGolemEntity golem, ServerWorld world, Ring ring) {
        for (int i = 0; i < BLOCKS; i++) {
            ring.blocks.add(CoppercaDisplays.summonBlock(world, position(golem, i, ring.angle), Blocks.IRON_BLOCK.getDefaultState(), TAG,
                    CoppercaDisplays.transform(new float[] {BLOCK_SIZE, BLOCK_SIZE, BLOCK_SIZE}, CoppercaDisplays.centred(BLOCK_SIZE, 0), 0), 2));
        }
    }

    static void tick(IronGolemEntity golem, ServerWorld world, GolemBoss.Fight fight) {
        Ring ring = fight.ring;
        if (ring == null) {
            return;
        }
        if (ring.blocks.isEmpty()) {
            ring.old.forEach(id -> CoppercaDisplays.discard(world, id));
            ring.old = List.of();
            place(golem, world, ring);
        }
        if (++ring.age >= DURATION) {
            stop(world, fight);
            return;
        }
        ring.angle += SPIN;
        for (int i = 0; i < ring.blocks.size(); i++) {
            CoppercaDisplays.move(world, ring.blocks.get(i), position(golem, i, ring.angle));
        }
        if (ring.age < BEAM_START) {
            return;
        }
        if (ring.age == BEAM_START) {
            CoppercaDisplays.playSound(world, golem.getPos(), "minecraft:entity.guardian.attack", 1.5F, 0.6F);
        }
        Vec3d chest = golem.getPos().add(0, HEIGHT, 0);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, chest, BEAM_RANGE)) {
            Vec3d target = player.getBoundingBox().getCenter();
            if (ring.age % 2 == 0) {
                CoppercaDisplays.line(world, BEAM, chest, target, 0.4);
                CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, target.x, target.y, target.z, 3, 0.2, 0.3, 0.2, 0.05);
            }
            drag(golem, player);
        }
    }

    // One step towards his feet: collides with blocks, but SHULKER_BOX movement skips the sneak edge check.
    private static void drag(IronGolemEntity golem, ServerPlayerEntity player) {
        Vec3d toGolem = golem.getPos().subtract(player.getPos());
        double gap = toGolem.horizontalLength() - (golem.getWidth() + player.getWidth()) / 2 - CONTACT;
        if (gap <= 0 && Math.abs(toGolem.y) < 1) {
            return; // already on him
        }
        double step = Math.min(PULL, Math.max(gap, 0) + Math.abs(toGolem.y));
        player.move(MovementType.SHULKER_BOX, toGolem.normalize().multiply(step));
        player.networkHandler.requestTeleport(new PlayerPosition(player.getPos(), Vec3d.ZERO, 0, 0), PositionFlag.ROT); // keeps their view
    }

    static void stop(ServerWorld world, GolemBoss.Fight fight) {
        Ring ring = fight.ring;
        if (ring == null) {
            return;
        }
        fight.ring = null;
        ring.old.forEach(id -> CoppercaDisplays.discard(world, id));
        for (UUID block : ring.blocks) {
            if (world.getEntity(block) != null) {
                Vec3d pos = world.getEntity(block).getPos();
                CoppercaDisplays.particle(world, IRON_BITS, pos.x, pos.y, pos.z, 6, 0.15, 0.15, 0.15, 0.1);
            }
            CoppercaDisplays.discard(world, block);
        }
    }

    private static Vec3d position(IronGolemEntity golem, int index, double angle) {
        double a = angle + index * 2 * Math.PI / BLOCKS;
        return golem.getPos().add(Math.cos(a) * RADIUS, HEIGHT, Math.sin(a) * RADIUS);
    }
}
