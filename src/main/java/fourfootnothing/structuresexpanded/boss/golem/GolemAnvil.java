package fourfootnothing.structuresexpanded.boss.golem;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Blocks;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Golem's anvil (above half health, every 13s): an anvil appears high over his target and follows them, stops for a moment, then
// slams straight down. It's a display, so it falls through roofs and walls: cover doesn't help, only stepping out from under it.
public class GolemAnvil {

    public static final String TAG = "golem_anvil";
    private static final int FOLLOW = 25, LOCK = 12, FALL = 4; // ticks
    private static final double HEIGHT = 7, HIT_RADIUS = 1.4;
    private static final float DAMAGE = 8;
    private static final DustParticleEffect SHADOW = CoppercaDisplays.dust(0x3A3A3A, 1.2F), LOCKED = CoppercaDisplays.dust(0xB02020, 1.2F);
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ANVIL.getDefaultState());

    private static final class Drop {
        final ServerWorld world;
        final UUID target, display;
        Vec3d spot; // under the anvil
        int age;

        Drop(ServerWorld world, UUID target, UUID display, Vec3d spot) {
            this.world = world;
            this.target = target;
            this.display = display;
            this.spot = spot;
        }
    }

    private static final Map<UUID, Drop> DROPS = new HashMap<>(); // per golem, one at a time

    static void clear() {
        DROPS.clear(); // displays are swept as orphans
    }

    static void start(IronGolemEntity golem, ServerWorld world) {
        ServerPlayerEntity target = golem.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)
                ? player : StructureBosses.nearestFighter(world, golem.getPos(), StructureBosses.FIGHT_RANGE);
        if (target == null || DROPS.containsKey(golem.getUuid())) {
            return;
        }
        Vec3d spot = target.getPos();
        UUID display = CoppercaDisplays.summonBlock(world, spot.add(0, HEIGHT, 0), Blocks.ANVIL.getDefaultState(), TAG,
                new float[] {1, 1, 1}, new float[] {-0.5F, 0, -0.5F});
        DROPS.put(golem.getUuid(), new Drop(world, target.getUuid(), display, spot));
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, spot.x, spot.y + HEIGHT + 0.5, spot.z, 12, 0.4, 0.3, 0.4, 0.02);
        CoppercaDisplays.playSound(world, spot.add(0, HEIGHT, 0), "minecraft:block.anvil.place", 1.5F, 0.6F);
    }

    static void tick(IronGolemEntity golem, ServerWorld world) {
        Drop drop = DROPS.get(golem.getUuid());
        if (drop == null) {
            return;
        }
        int age = drop.age++;
        if (age < FOLLOW) {
            if (world.getEntity(drop.target) instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)) {
                drop.spot = player.getPos();
                CoppercaDisplays.move(world, drop.display, drop.spot.add(0, HEIGHT, 0));
            }
        } else if (age == FOLLOW) {
            CoppercaDisplays.playSound(world, drop.spot.add(0, HEIGHT, 0), "minecraft:block.anvil.use", 1.5F, 0.5F);
        } else if (age >= FOLLOW + LOCK) {
            double t = (age - FOLLOW - LOCK + 1) / (double) FALL;
            CoppercaDisplays.move(world, drop.display, drop.spot.add(0, HEIGHT * (1 - t * t), 0));
            if (age >= FOLLOW + LOCK + FALL - 1) {
                slam(golem, world, drop);
                stop(golem.getUuid(), world);
                return;
            }
        }
        if (age % 2 == 0) { // its shadow: grey while it follows, red once it's locked
            DustParticleEffect dust = age < FOLLOW ? SHADOW : LOCKED;
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6;
                CoppercaDisplays.particle(world, dust, drop.spot.x + Math.cos(angle) * HIT_RADIUS, drop.spot.y + 0.1, drop.spot.z + Math.sin(angle) * HIT_RADIUS);
            }
        }
    }

    // Everyone under it gets hit, whatever is above them.
    private static void slam(IronGolemEntity golem, ServerWorld world, Drop drop) {
        Vec3d spot = drop.spot;
        for (ServerPlayerEntity player : StructureBosses.fighters(world, spot, HIT_RADIUS + 2)) {
            if (Math.hypot(player.getX() - spot.x, player.getZ() - spot.z) <= HIT_RADIUS && Math.abs(player.getY() - spot.y) < 2) {
                player.damage(world, world.getDamageSources().mobAttack(golem), DAMAGE);
            }
        }
        CoppercaDisplays.particle(world, BITS, spot.x, spot.y + 0.3, spot.z, 30, 0.6, 0.2, 0.6, 0.15);
        CoppercaDisplays.particle(world, ParticleTypes.CRIT, spot.x, spot.y + 0.5, spot.z, 15, 0.6, 0.3, 0.6, 0.3);
        CoppercaDisplays.playSound(world, spot, "minecraft:block.anvil.land", 2F, 0.7F);
    }

    // Fight over or the anvil has landed.
    static void stop(UUID golem, ServerWorld world) {
        Drop drop = DROPS.remove(golem);
        if (drop != null) {
            CoppercaDisplays.discard(drop.world, drop.display);
        }
    }
}
