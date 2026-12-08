package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.effect.Frozen;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Freezing swirls (like the Withered's spiral traps): blue, black and white dust winding up out of the arena floor, four every 5s
// in every phase, never closer than 8 blocks to a player when they open (so they can be walked round). Stepping in one freezes a player for 5s (Frozen; Heated Up keeps it off).
// Saved with the world.
final class IllusionerSwirls {

    private static final int EVERY = 100, OPEN_TICKS = 160, FREEZE_TICKS = 100, PER_WAVE = 4, TRIES = 40, POINTS = 14;
    private static final double RADIUS = 1.3, HEIGHT = 1.6, AWAY = 8;
    private static final DustParticleEffect[] ARMS = {CoppercaDisplays.dust(0x2F5BFF, 1.3F), CoppercaDisplays.dust(0x0C0C16, 1.3F), CoppercaDisplays.dust(0xEAF6FF, 1.1F)};

    private static final class Swirl {
        static final Codec<Swirl> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(s -> s.owner),
                Vec3d.CODEC.fieldOf("centre").forGetter(s -> s.centre),
                SavedList.UUIDS.fieldOf("caught").forGetter(s -> s.caught),
                Codec.INT.fieldOf("age").forGetter(s -> s.age)
        ).apply(instance, (owner, centre, caught, age) -> {
            Swirl swirl = new Swirl(owner, centre);
            swirl.caught.addAll(caught);
            swirl.age = age;
            return swirl;
        }));

        final UUID owner;
        final Vec3d centre;
        final Set<UUID> caught = new HashSet<>();
        int age;

        Swirl(UUID owner, Vec3d centre) {
            this.owner = owner;
            this.centre = centre;
        }
    }

    private static final SavedList<Swirl> SWIRLS = new SavedList<>("illusioner_swirls", Swirl.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    // Every tick of a fight's attacks: opens new swirls on its timer.
    // True if it opened some (the Illusioner casts with arms raised).
    static int left(IllusionerBoss.Fight fight) {
        return Math.floorMod(EVERY / 2 - fight.phaseAge % EVERY, EVERY);
    }

    static boolean schedule(ServerWorld world, IllusionerBoss.Fight fight) {
        if (fight.phaseAge % EVERY != EVERY / 2) {
            return false;
        }
        Random random = world.getRandom();
        PupilArena arena = fight.arena;
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        int opened = 0;
        for (int i = 0; i < TRIES && opened < PER_WAVE; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = 4 + random.nextDouble() * (arena.radius - 7);
            Vec3d spot = arena.surface(arena.centre.x + Math.cos(angle) * distance, arena.centre.z + Math.sin(angle) * distance);
            if (players.stream().allMatch(player -> player.getPos().subtract(spot).horizontalLength() >= AWAY)) {
                open(world, fight.id, spot);
                opened++;
            }
        }
        return opened > 0;
    }

    private static void open(ServerWorld world, UUID owner, Vec3d at) {
        SWIRLS.of(world).add(new Swirl(owner, at));
        CoppercaDisplays.playSound(world, at, "minecraft:block.powder_snow.step", 1.2F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.illusioner.cast_spell", 0.8F, 1.4F);
    }

    static void tick(ServerWorld world) {
        SWIRLS.of(world).removeIf(swirl -> {
            if (SavedList.waits(world, swirl.owner)) {
                return false;
            }
            if (swirl.age % 2 == 0) {
                draw(world, swirl);
            }
            for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && !swirl.caught.contains(player.getUuid())
                    && player.getPos().subtract(swirl.centre).horizontalLength() <= RADIUS && Math.abs(player.getY() - swirl.centre.y) < 1.5)) {
                swirl.caught.add(player.getUuid());
                if (!player.hasStatusEffect(ModEffects.FREEZE)) {
                    Frozen.freeze(player, FREEZE_TICKS);
                    CoppercaDisplays.playSound(world, player.getPos(), "minecraft:entity.player.hurt_freeze", 1.5F, 0.7F);
                }
            }
            return ++swirl.age >= OPEN_TICKS;
        });
    }

    // Three arms (blue, black, white) winding up and narrowing, turning with age, and frost on the ground.
    private static void draw(ServerWorld world, Swirl swirl) {
        Vec3d c = swirl.centre;
        double grow = Math.min(1, swirl.age / 10.0), fade = Math.min(1, (OPEN_TICKS - swirl.age) / 10.0), size = RADIUS * Math.min(grow, fade);
        for (int arm = 0; arm < ARMS.length; arm++) {
            for (int i = 0; i < POINTS; i++) {
                double t = i / (double) POINTS, angle = swirl.age * 0.35 + arm * 2 * Math.PI / 3 + t * 3 * Math.PI, r = size * (1 - 0.65 * t);
                CoppercaDisplays.particle(world, ARMS[arm], c.x + Math.cos(angle) * r, c.y + 0.05 + t * HEIGHT, c.z + Math.sin(angle) * r);
            }
        }
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, c.x, c.y + 0.1, c.z, 2, size * 0.5, 0.05, size * 0.5, 0.01);
    }

    static void clear(ServerWorld world, UUID owner) {
        SWIRLS.of(world).removeIf(swirl -> swirl.owner.equals(owner));
    }
}
