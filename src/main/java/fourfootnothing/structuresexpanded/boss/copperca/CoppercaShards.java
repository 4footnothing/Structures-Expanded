package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// Small copper blocks that burst outwards and break on hitting a block, mob or player (death burst + orb attack).
public class CoppercaShards {

    private static final String SHARD_TAG = "copperca_shard";
    private static final float SHARD_SIZE = 0.3F;
    private static final double GRAVITY = 0.05;
    private static final int MAX_AGE = 100;
    private static final int SLOW_TICKS = 40; // Slowness I for 2 seconds
    private static final BlockStateParticleEffect COPPER_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COPPER_BLOCK.getDefaultState());

    private static class Shard {
        final ServerWorld world;
        final UUID displayId;
        final boolean slows;
        Vec3d pos;
        Vec3d velocity;
        int age = 0;

        Shard(ServerWorld world, UUID displayId, boolean slows, Vec3d pos, Vec3d velocity) {
            this.world = world;
            this.displayId = displayId;
            this.slows = slows;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private static final List<Shard> shards = new ArrayList<>();

    static {
        CoppercaDisplays.registerTag(SHARD_TAG);
    }

    // Fires shards out in a ring; slows = gives Slowness I (2s) to whatever they hit.
    public static void burst(ServerWorld world, Vec3d centre, int count, double minUp, double maxUp, boolean slows) {
        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            double angle = i * (2 * Math.PI / count) + (random.nextDouble() - 0.5) * 0.4;
            double speed = 0.55 + random.nextDouble() * 0.3;
            Vec3d velocity = new Vec3d(Math.cos(angle) * speed, minUp + random.nextDouble() * (maxUp - minUp), Math.sin(angle) * speed);
            UUID id = CoppercaDisplays.summonBlock(world, centre, Blocks.COPPER_BLOCK.getDefaultState(), SHARD_TAG,
                    new float[] {SHARD_SIZE, SHARD_SIZE, SHARD_SIZE}, CoppercaDisplays.centred(SHARD_SIZE, 0.0));
            shards.add(new Shard(world, id, slows, centre, velocity));
        }
        CoppercaDisplays.particle(world, COPPER_BITS, centre.x, centre.y, centre.z, 40, 0.3, 0.3, 0.3, 0.2);
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, centre.x, centre.y, centre.z, 30, 0.4, 0.4, 0.4, 0.2);
        CoppercaDisplays.playSound(world, centre, "minecraft:block.copper.break", 1.0F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:block.copper.break", 1.0F, 0.8F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.firework_rocket.blast", 1.0F, 0.8F);
    }

    public static void tick(ServerWorld world) {
        Iterator<Shard> iterator = shards.iterator();
        while (iterator.hasNext()) {
            Shard shard = iterator.next();
            if (shard.world != world) {
                continue;
            }
            Entity display = world.getEntity(shard.displayId);
            shard.age++;
            if (display == null || shard.age > MAX_AGE) {
                CoppercaDisplays.discard(world, shard.displayId);
                iterator.remove();
                continue;
            }
            shard.velocity = shard.velocity.add(0, -GRAVITY, 0);
            Vec3d next = shard.pos.add(shard.velocity);

            // Hit a mob or player?
            Vec3d impact = null;
            List<Entity> hits = world.getOtherEntities(display, new Box(shard.pos, next).expand(0.3), CoppercaShards::canHit);
            if (!hits.isEmpty()) {
                impact = next;
                if (shard.slows) {
                    for (Entity hit : hits) {
                        ((LivingEntity) hit).addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOW_TICKS, 0));
                    }
                }
            }
            // Hit a block?
            if (impact == null) {
                HitResult blockHit = world.raycast(new RaycastContext(shard.pos, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, display));
                if (blockHit.getType() == HitResult.Type.BLOCK) {
                    impact = blockHit.getPos();
                }
            }
            if (impact != null) {
                CoppercaDisplays.particle(world, COPPER_BITS, impact.x, impact.y, impact.z, 10, 0.1, 0.1, 0.1, 0.1);
                CoppercaDisplays.playSound(world, impact, "minecraft:block.copper.break", 1.0F, 1.3F);
                CoppercaDisplays.discard(world, shard.displayId);
                iterator.remove();
                continue;
            }
            shard.pos = next;
            display.setPosition(next.x, next.y, next.z);
        }
    }

    // Shards hit players and mobs, but not Copperca, his death stand-in or his orbit armor stands.
    private static boolean canHit(Entity entity) {
        return entity instanceof LivingEntity
                && !(entity instanceof ArmorStandEntity)
                && entity.isAlive()
                && !entity.isSpectator()
                && !entity.getCommandTags().contains(CoppercaOrbitEvents.COPPERCA_TAG)
                && !entity.getCommandTags().contains(CoppercaDeathAnimation.CORPSE_TAG);
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        shards.clear();
    }
}
