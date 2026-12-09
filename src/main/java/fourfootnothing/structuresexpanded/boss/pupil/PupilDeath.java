package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// The Illusioner's Pupil dies: everyone on the circle is pulled back onto the tower and kept there, an ice cube rises from the middle and draws
// the circle in ring by ring until it's gone, then bursts into the loot (next to the nearest player) and 50 levels of XP,
// and the tower's roof builds itself back layer by layer. Saved with the world (arena, roof and cube made again), so a quit mid-way can't
// leave the tower open.
public final class PupilDeath {

    private static final int PULL_END = 30, RISE_TICKS = 30, RING_TICKS = 2, SHAKE_TICKS = 20, REBUILD_DELAY = 20, LAYER_TICKS = 2;
    private static final float CUBE_START = 1F, CUBE_END = 3.2F;
    private static final double CUBE_HEIGHT = 3, LOOT_DISTANCE = 2.5, PULL_DISTANCE = 3;
    private static final double WATCH_RANGE = 80; // a player this near its middle: it goes on (the Illusioner's circle has a radius of 44)
    private static final int XP = 5345; // level 0 -> 50
    private static final BlockState CUBE = Blocks.ICE.getDefaultState();

    private static final class Ending {
        static final Codec<Ending> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                PupilArena.State.CODEC.fieldOf("arena").forGetter(e -> e.arena != null ? e.arena.state() : e.saved),
                Codec.STRING.fieldOf("tag").forGetter(e -> e.tag),
                BlockState.CODEC.fieldOf("block").forGetter(e -> e.block),
                Codec.INT.fieldOf("xp").forGetter(e -> e.xp),
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), java.util.Arrays::stream).fieldOf("timers").forGetter(e -> new int[] {e.age, e.ring, e.burstAt, e.layerAt})
        ).apply(instance, (arena, tag, block, xp, timers) -> {
            Ending e = new Ending(null, tag, block, xp, 0);
            e.saved = arena;
            if (timers.length == 4) {
                e.age = timers[0];
                e.ring = timers[1];
                e.burstAt = timers[2];
                e.layerAt = timers[3];
            }
            return e;
        }));

        PupilArena arena; // null: read from a save (saved), made again on its first tick
        PupilArena.State saved;
        final String tag;
        final BlockState block; // the cube
        final int xp;
        int age;
        int ring;
        UUID cube;
        int burstAt = -1, layerAt = -1;

        Ending(PupilArena arena, String tag, BlockState block, int xp, int ring) {
            this.arena = arena;
            this.tag = tag;
            this.block = block;
            this.xp = xp;
            this.ring = ring;
        }
    }

    private static final SavedList<Ending> ENDINGS = new SavedList<>("pupil_deaths", Ending.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void start(ServerWorld world, PupilArena arena, String tag) {
        start(world, arena, tag, CUBE, XP, "minecraft:entity.evoker.death");
    }

    // block: what the cube is made of; xp: points dropped with the loot.
    public static void start(ServerWorld world, PupilArena arena, String tag, BlockState block, int xp, String deathSound) {
        for (ServerPlayerEntity player : StructureBosses.fighters(world, arena.centre, arena.radius + 24)) {
            pullIn(player, arena);
        }
        CoppercaDisplays.playSound(world, arena.centre, deathSound, 3F, 0.6F);
        ENDINGS.of(world).add(new Ending(arena, tag, block, xp, arena.radius));
    }

    private static void pullIn(ServerPlayerEntity player, PupilArena arena) {
        Vec3d spot = arena.towerSpot(player.getPos(), PULL_DISTANCE);
        PupilPull.start(player, 0.9, new Vec3d(player.getX(), Math.max(player.getY(), spot.y + 1.5), player.getZ()), spot.add(0, 1, 0), spot);
    }

    // Until the circle is gone, anyone walking back out onto it is pulled in again.
    private static void keepIn(ServerWorld world, PupilArena arena) {
        for (ServerPlayerEntity player : StructureBosses.fighters(world, arena.centre, arena.radius + 24)) {
            if (!PupilPull.isPulled(player) && arena.onCircle(player.getPos()) && arena.horizontalDistance(player.getPos()) > PULL_DISTANCE + 1) {
                pullIn(player, arena);
            }
        }
    }

    static void tick(ServerWorld world) {
        Iterator<Ending> it = ENDINGS.of(world).iterator();
        while (it.hasNext()) {
            Ending ending = it.next();
            Vec3d at = ending.arena != null ? ending.arena.centre : Vec3d.ofBottomCenter(ending.saved.home());
            if (!world.isPlayerInRange(at.x, at.y, at.z, WATCH_RANGE)) {
                continue; // nobody near (a restart): it waits, rather than loading the arena's chunks for no one
            }
            if (ending.arena == null) {
                restore(world, ending);
            }
            if (!step(world, ending)) {
                it.remove();
            }
        }
    }

    // Read from a save: its arena again, and the cube if it was up.
    private static void restore(ServerWorld world, Ending ending) {
        ending.arena = PupilArena.of(world, ending.saved);
        PupilArena arena = ending.arena;
        if (ending.age >= PULL_END && (ending.burstAt < 0 || ending.age < ending.burstAt)) {
            float size = ending.ring >= arena.radius ? CUBE_START : CUBE_START + (CUBE_END - CUBE_START) * (arena.radius - ending.ring) / arena.radius;
            double height = Math.min(CUBE_HEIGHT, CUBE_HEIGHT * (ending.age - PULL_END) / RISE_TICKS);
            ending.cube = CoppercaDisplays.summonBlock(world, arena.surface(arena.centre.x, arena.centre.z), ending.block, PupilBoss.FX_TAG,
                    cubeTransform(size, height), 1);
        }
    }

    private static boolean step(ServerWorld world, Ending ending) {
        int age = ++ending.age;
        PupilArena arena = ending.arena;
        Vec3d bottom = arena.surface(arena.centre.x, arena.centre.z);
        if (ending.ring >= 1) {
            keepIn(world, arena);
        }
        if (age == PULL_END) {
            ending.cube = CoppercaDisplays.summonBlock(world, bottom, ending.block, PupilBoss.FX_TAG, cubeTransform(CUBE_START, 0), 1);
            CoppercaDisplays.animate(world, ending.cube, cubeTransform(CUBE_START, CUBE_HEIGHT), RISE_TICKS);
            CoppercaDisplays.playSound(world, bottom, "minecraft:block.beacon.activate", 2F, 0.6F);
        }
        int ringsFrom = PULL_END + RISE_TICKS;
        if (age >= ringsFrom && ending.ring >= 1 && (age - ringsFrom) % RING_TICKS == 0) {
            drawIn(world, ending, bottom.add(0, CUBE_HEIGHT, 0));
            if (ending.ring < 1) {
                ending.burstAt = age + SHAKE_TICKS;
            }
        }
        if (ending.burstAt > 0 && age < ending.burstAt && age % 2 == 0) { // shaking
            double jitter = (world.getRandom().nextDouble() - 0.5) * 0.3;
            CoppercaDisplays.animate(world, ending.cube, cubeTransform(CUBE_END, CUBE_HEIGHT + jitter), 2);
        }
        if (age == ending.burstAt) {
            burst(world, ending, bottom.add(0, CUBE_HEIGHT, 0));
            ending.layerAt = age + REBUILD_DELAY;
        }
        if (ending.layerAt > 0 && age >= ending.layerAt && (age - ending.layerAt) % LAYER_TICKS == 0) {
            return arena.buildRoofLayer();
        }
        return true;
    }

    // One ring of the circle flies into the cube (outside in); the cube grows.
    private static void drawIn(ServerWorld world, Ending ending, Vec3d cube) {
        PupilArena arena = ending.arena;
        int ring = ending.ring--;
        arena.removeRing(ring);
        for (int i = 0; i < 6; i++) {
            double angle = world.getRandom().nextDouble() * Math.PI * 2;
            Vec3d from = arena.surface(arena.centre.x + Math.cos(angle) * ring, arena.centre.z + Math.sin(angle) * ring);
            CoppercaDisplays.line(world, ParticleTypes.SNOWFLAKE, from, cube, 1.2);
        }
        float size = CUBE_START + (CUBE_END - CUBE_START) * (arena.radius - ring + 1) / arena.radius;
        CoppercaDisplays.animate(world, ending.cube, cubeTransform(size, CUBE_HEIGHT), RING_TICKS);
        if (ring % 2 == 0) {
            CoppercaDisplays.playSound(world, cube, "minecraft:block.glass.break", 1.2F, 0.6F + (arena.radius - ring) * 0.05F);
        }
    }

    // The cube bursts into the loot, next to the nearest player.
    private static void burst(ServerWorld world, Ending ending, Vec3d cube) {
        CoppercaDisplays.discard(world, ending.cube);
        ending.cube = null;
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, cube.x, cube.y, cube.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, ending.block), cube.x, cube.y, cube.z, 80, 1.2, 1.2, 1.2, 0.3);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, cube.x, cube.y, cube.z, 80, 1.5, 1.5, 1.5, 0.2);
        CoppercaDisplays.playSound(world, cube, "minecraft:entity.generic.explode", 2.5F, 0.8F);
        CoppercaDisplays.playSound(world, cube, "minecraft:block.glass.break", 2.5F, 0.5F);
        CoppercaDisplays.playSound(world, cube, "minecraft:ui.toast.challenge_complete", 1F, 1F);
        ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, cube, ending.arena.radius + 24);
        Vec3d drop = nearest == null ? cube : ending.arena.towerSpot(nearest.getPos(), Math.max(0.5, ending.arena.horizontalDistance(nearest.getPos()) - LOOT_DISTANCE))
                .add(0, 0.5, 0);
        drop(world, ending.tag, drop, ending.xp);
    }

    // The Pupil's loot + XP at a spot (doMobLoot applies, like a normal death).
    static void drop(ServerWorld world, String tag, Vec3d at) {
        drop(world, tag, at, XP);
    }

    public static void drop(ServerWorld world, String tag, Vec3d at, int xp) {
        List<ItemStack> loot = StructureBossDrops.stacks(world, tag);
        if (loot == null || !world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)) {
            return;
        }
        for (ItemStack stack : loot) {
            ItemEntity item = new ItemEntity(world, at.x, at.y, at.z, stack,
                    (world.getRandom().nextDouble() - 0.5) * 0.2, 0.25, (world.getRandom().nextDouble() - 0.5) * 0.2);
            item.setToDefaultPickupDelay();
            world.spawnEntity(item);
        }
        ExperienceOrbEntity.spawn(world, at, xp);
    }

    // A cube over the circle's middle with its centre height blocks above the floor.
    private static AffineTransformation cubeTransform(float size, double height) {
        return CoppercaDisplays.transform(new float[] {size, size, size}, new float[] {-size / 2, (float) height - size / 2, -size / 2}, 0);
    }
}
