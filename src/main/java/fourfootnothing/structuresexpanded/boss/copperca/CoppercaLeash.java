package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Keeps Copperca in his temple: if he leaves, he flies back to his spawn (orb trail, can't be hurt during the flight).
public class CoppercaLeash {

    private static final int LEASH_INSET = 11;     // blocks inside the temple edge before he's pulled back
    private static final int VERTICAL_MARGIN = 2;
    private static final double RETURN_SPEED = 1.0; // blocks per tick
    private static final int MIN_RETURN_TICKS = 12;
    private static final double ARC_HEIGHT = 3.0;
    private static final double TRAIL_SPACING = 0.25;

    private static class Flight {
        static final Codec<Flight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("from").forGetter(flight -> flight.from),
                Vec3d.CODEC.fieldOf("to").forGetter(flight -> flight.to),
                Vec3d.CODEC.fieldOf("last").forGetter(flight -> flight.last),
                Codec.INT.fieldOf("duration").forGetter(flight -> flight.duration),
                Codec.INT.fieldOf("age").forGetter(flight -> flight.age)
        ).apply(instance, (from, to, last, duration, age) -> {
            Flight flight = new Flight(from, to, duration);
            flight.last = last;
            flight.age = age;
            return flight;
        }));

        final Vec3d from;
        final Vec3d to;
        final int duration;
        int age = 0;
        Vec3d last;

        Flight(Vec3d from, Vec3d to, int duration) {
            this.from = from;
            this.to = to;
            this.duration = duration;
            this.last = from;
        }
    }

    // His saved fight (CoppercaSave): his spawn and a flight home under way.
    record Saved(Optional<Vec3d> spawn, Optional<Flight> flight) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.optionalFieldOf("spawn").forGetter(Saved::spawn),
                Flight.CODEC.optionalFieldOf("flight").forGetter(Saved::flight)
        ).apply(instance, Saved::new));
    }

    private static final Map<UUID, Vec3d> spawnPoints = new HashMap<>(); // Copperca -> where he first spawned
    private static final Map<UUID, Flight> flights = new HashMap<>();    // Coppercas flying back

    public static boolean isReturning(LivingEntity entity) {
        return flights.containsKey(entity.getUuid());
    }

    // Every tick for a living Copperca (not during the phase 3 animation).
    public static void tick(ServerWorld world, LivingEntity copperca) {
        Vec3d spawn = getSpawn(world, copperca);
        Flight flight = flights.get(copperca.getUuid());
        if (flight != null) {
            tickFlight(world, copperca, flight);
            return;
        }
        BlockBox area = leashArea(CoppercaTempleRestore.getTempleArea(world, copperca), spawn);
        if (!CoppercaTrials.isActive(copperca.getUuid()) && !area.contains(copperca.getBlockPos()) && copperca.getPos().distanceTo(spawn) >= 3.0) {
            startFlight(world, copperca, spawn);
        }
    }

    // His spawn point (the middle of the temple).
    public static Vec3d getSpawn(ServerWorld world, LivingEntity copperca) {
        return spawnPoints.computeIfAbsent(copperca.getUuid(), id -> findSpawn(world, copperca));
    }

    // Where he flies back to from now on (the rooftop in phase 3).
    public static void moveSpawn(LivingEntity copperca, Vec3d spawn) {
        spawnPoints.put(copperca.getUuid(), spawn);
    }

    // Flies him back to his spawn now, wherever he is (orb trials).
    public static void recall(ServerWorld world, LivingEntity copperca) {
        Vec3d spawn = getSpawn(world, copperca);
        if (!flights.containsKey(copperca.getUuid()) && copperca.getPos().distanceTo(spawn) >= 0.5) {
            startFlight(world, copperca, spawn);
        }
    }

    // Lands him at his spawn straight away (phase 3 animation starting mid-flight).
    public static void cancel(ServerWorld world, LivingEntity copperca) {
        Flight flight = flights.remove(copperca.getUuid());
        if (flight != null) {
            land(copperca, flight);
        }
    }

    static Saved save(UUID id) {
        return new Saved(Optional.ofNullable(spawnPoints.get(id)), Optional.ofNullable(flights.get(id)));
    }

    static void load(UUID id, Saved saved) {
        saved.spawn().ifPresent(spawn -> spawnPoints.put(id, spawn));
        saved.flight().ifPresent(flight -> flights.put(id, flight));
    }

    public static void clear(UUID coppercaId) {
        spawnPoints.remove(coppercaId);
        flights.remove(coppercaId);
    }

    static void clearAll() {
        spawnPoints.clear();
        flights.clear();
    }

    private static void startFlight(ServerWorld world, LivingEntity copperca, Vec3d spawn) {
        Vec3d from = copperca.getPos();
        int duration = Math.max(MIN_RETURN_TICKS, (int) Math.ceil(from.distanceTo(spawn) / RETURN_SPEED));
        flights.put(copperca.getUuid(), new Flight(from, spawn, duration));
        copperca.setNoGravity(true);
        copperca.setVelocity(Vec3d.ZERO);
        copperca.clearActiveItem();
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(true);
        }
        CoppercaDisplays.playSound(world, from, "minecraft:item.trident.return", 2.0F, 0.7F);
    }

    private static void tickFlight(ServerWorld world, LivingEntity copperca, Flight flight) {
        flight.age++;
        double t = Math.min(1.0, flight.age / (double) flight.duration);
        // Smooth start and stop, arcing up in the middle.
        Vec3d pos = flight.from.lerp(flight.to, CoppercaDisplays.smooth(t)).add(0, Math.sin(Math.PI * t) * ARC_HEIGHT, 0);
        copperca.setPosition(pos.x, pos.y, pos.z);
        copperca.setVelocity(Vec3d.ZERO);
        double mid = copperca.getHeight() * 0.5;
        CoppercaDisplays.line(world, ParticleTypes.SCRAPE, flight.last.add(0, mid, 0), pos.add(0, mid, 0), TRAIL_SPACING);
        flight.last = pos;
        if (t < 1.0) {
            return;
        }
        flights.remove(copperca.getUuid());
        land(copperca, flight);
        CoppercaDisplays.playSound(world, flight.to, "minecraft:entity.enderman.teleport", 1.5F, 0.8F);
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, flight.to.x, flight.to.y + 1.0, flight.to.z, 30, 0.5, 1.0, 0.5, 0.1);
    }

    // Temple area pulled in by LEASH_INSET; falls back to the full area if that would leave his spawn outside.
    private static BlockBox leashArea(BlockBox temple, Vec3d spawn) {
        BlockBox shrunk = new BlockBox(
                temple.getMinX() + LEASH_INSET, temple.getMinY() - VERTICAL_MARGIN, temple.getMinZ() + LEASH_INSET,
                temple.getMaxX() - LEASH_INSET, temple.getMaxY() + VERTICAL_MARGIN, temple.getMaxZ() - LEASH_INSET);
        boolean valid = shrunk.getMinX() <= shrunk.getMaxX() && shrunk.getMinZ() <= shrunk.getMaxZ() && shrunk.contains(BlockPos.ofFloored(spawn));
        return valid ? shrunk : temple.expand(VERTICAL_MARGIN);
    }

    private static void land(LivingEntity copperca, Flight flight) {
        copperca.setPosition(flight.to.x, flight.to.y, flight.to.z);
        copperca.setVelocity(Vec3d.ZERO);
        copperca.setNoGravity(false);
        copperca.onLanding();
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(false);
        }
    }

    // His spawn is his temple zone cloud (CoppercaTemple), or where he is now.
    private static Vec3d findSpawn(ServerWorld world, LivingEntity copperca) {
        return world.getEntitiesByType(EntityType.AREA_EFFECT_CLOUD, copperca.getBoundingBox().expand(128), cloud -> cloud.getCommandTags().contains("copper_temple_zone"))
                .stream()
                .min(Comparator.comparingDouble(cloud -> cloud.squaredDistanceTo(copperca)))
                .map(cloud -> cloud.getPos())
                .orElse(copperca.getPos());
    }
}
