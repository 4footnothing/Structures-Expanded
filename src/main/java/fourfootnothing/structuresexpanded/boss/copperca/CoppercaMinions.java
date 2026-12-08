package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Phase 1 (once engaged): 5 copper skeletons, phases 4-5: 6, one lot at a time: the next comes once the interval (15s / 10s) is over
// and the last lot is dead. Evoker sounds on cast and summon.
public class CoppercaMinions {

    public static final String MINION_TAG = "copperca_minion";

    private static final int CAST_TICKS = 30; // cast sound -> skeletons appear
    private static final int SUMMON_INTERVAL = 300;
    private static final int MINIONS_PER_SUMMON = 5;
    private static final int SUMMON_INTERVAL_PHASE_FOUR = 200;
    private static final int MINIONS_PER_SUMMON_PHASE_FOUR = 6;
    private static final int LAST_LOT_CHECK = 20;
    private static final double SUMMON_RADIUS = 3.0;
    private static final double MINION_RANGE = 48.0, MINION_HEIGHT = 8.0; // ones left below the rooftop can't reach anyone, so they don't hold up the next lot
    private static final int LEATHER_COLOR = 2651988;
    private static final int[] FLOOR_SEARCH = {0, 1, -1, 2, -2, 3, -3};
    private static final BlockStateParticleEffect COPPER_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COPPER_BLOCK.getDefaultState());
    private static final String HEAD_PROFILE =
            "{id:[I;-2032011838,1624660845,-1176659554,1834772988],"
                    + "properties:[{name:\"textures\",value:\"eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzczYmEwMDYwZTM3MzE3NzA1ODM5MzcyN2M4YjM2MGU2OTE2MTAzOWM4ZmFjMTZjOTM3MGI3NWQ0MWVlZDczMiJ9fX0=\"}]}";
    private static final String LEATHER = "count:1,components:{dyed_color:" + LEATHER_COLOR + "}";

    static class Summoner {
        static final Codec<Summoner> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("timer").forGetter(summoner -> summoner.timer),
                Codec.INT.fieldOf("cast").forGetter(summoner -> summoner.castAge),
                Vec3d.CODEC.listOf().fieldOf("spots").forGetter(summoner -> summoner.spots == null ? List.of() : List.of(summoner.spots))
        ).apply(instance, (timer, cast, spots) -> {
            Summoner summoner = new Summoner();
            summoner.timer = timer;
            summoner.castAge = cast;
            summoner.spots = spots.isEmpty() ? null : spots.toArray(Vec3d[]::new);
            return summoner;
        }));

        int timer = 0;
        int castAge = -1;
        Vec3d[] spots;
    }

    private static final Map<UUID, Summoner> summoners = new HashMap<>();

    // Every tick for a living Copperca.
    static int left(LivingEntity copperca) { // waiting to summon (phase 1 and 4)
        Summoner summoner = summoners.get(copperca.getUuid());
        boolean phaseFour = CoppercaOrbitEvents.isPhaseFour(copperca);
        return summoner == null || summoner.castAge >= 0 || !(CoppercaOrbitEvents.isPhaseOne(copperca) || phaseFour) ? -1
                : (phaseFour ? SUMMON_INTERVAL_PHASE_FOUR : SUMMON_INTERVAL) - summoner.timer;
    }

    public static void tick(ServerWorld world, LivingEntity copperca) {
        Summoner summoner = summoners.computeIfAbsent(copperca.getUuid(), id -> new Summoner());
        boolean phaseFour = CoppercaOrbitEvents.isPhaseFour(copperca);
        if (!(CoppercaOrbitEvents.isPhaseOne(copperca) || phaseFour) || !CoppercaMusic.isEngaged(copperca.getUuid())) {
            summoner.castAge = -1;
            return;
        }

        // Waiting for the next summon.
        if (summoner.castAge < 0) {
            if (++summoner.timer < (phaseFour ? SUMMON_INTERVAL_PHASE_FOUR : SUMMON_INTERVAL)) {
                return;
            }
            if (minionsLeft(world, copperca)) {
                summoner.timer -= LAST_LOT_CHECK;
                return;
            }
            summoner.timer = 0;
            summoner.spots = findSpots(world, copperca.getPos(), phaseFour ? MINIONS_PER_SUMMON_PHASE_FOUR : MINIONS_PER_SUMMON, SUMMON_RADIUS);
            summoner.castAge = 0;
            CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:entity.evoker.prepare_attack", 1.0F, 0.9F);
            return;
        }

        // Casting: copper swirls where the skeletons will appear.
        summoner.castAge++;
        castParticles(world, summoner.spots, summoner.castAge);
        if (summoner.castAge < CAST_TICKS) {
            return;
        }
        summoner.castAge = -1;
        for (Vec3d spot : summoner.spots) {
            spawnMinion(world, copperca.getPos(), spot);
        }
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:entity.evoker.prepare_summon", 1.0F, 1.0F);
    }

    static Optional<Summoner> save(UUID id) {
        return Optional.ofNullable(summoners.get(id));
    }

    static void load(UUID id, Summoner summoner) {
        summoners.put(id, summoner);
    }

    public static void clear(UUID coppercaId) {
        summoners.remove(coppercaId);
    }

    static void clearAll() {
        summoners.clear();
    }

    // Copper swirling up at each spot while a summon is cast (also used by the trials).
    public static void castParticles(ServerWorld world, Vec3d[] spots, int castAge) {
        for (Vec3d spot : spots) {
            CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, spot.x, spot.y + 0.2 + (castAge / (double) CAST_TICKS) * 1.8, spot.z, 3, 0.25, 0.1, 0.25, 0.02);
        }
    }

    // One copper skeleton at spot, facing away from centre.
    public static void spawnMinion(ServerWorld world, Vec3d centre, Vec3d spot) {
        float yaw = (float) Math.toDegrees(Math.atan2(centre.z - spot.z, centre.x - spot.x)) - 90.0F;
        CoppercaDisplays.run(world, spot, "summon minecraft:skeleton " + fmt(spot.x) + " " + fmt(spot.y) + " " + fmt(spot.z)
                + " {Tags:[\"" + MINION_TAG + "\"]"
                + ",Rotation:[" + fmt(yaw + 180.0F) + "f,0f]"
                + ",equipment:{"
                + "mainhand:{id:\"minecraft:stone_sword\",count:1,components:{enchantments:{sharpness:3}}},"
                + "head:{id:\"minecraft:player_head\",count:1,components:{\"minecraft:profile\":" + HEAD_PROFILE + "}},"
                + "chest:{id:\"minecraft:leather_chestplate\"," + LEATHER + "},"
                + "legs:{id:\"minecraft:leather_leggings\"," + LEATHER + "},"
                + "feet:{id:\"minecraft:leather_boots\"," + LEATHER + "}}"
                + ",drop_chances:{mainhand:0.0f,head:0.0f,chest:0.0f,legs:0.0f,feet:0.0f}}");
        CoppercaDisplays.particle(world, COPPER_BITS, spot.x, spot.y + 1.0, spot.z, 20, 0.3, 0.6, 0.3, 0.1);
        CoppercaDisplays.particle(world, ParticleTypes.POOF, spot.x, spot.y + 1.0, spot.z, 10, 0.3, 0.5, 0.3, 0.02);
    }

    // Spots in a circle around centre, each on the nearest floor with room for a skeleton.
    public static Vec3d[] findSpots(ServerWorld world, Vec3d centre, int count, double radius) {
        Vec3d[] spots = new Vec3d[count];
        for (int i = 0; i < count; i++) {
            double angle = i * (2 * Math.PI / count);
            spots[i] = findFloor(world, centre.x + Math.cos(angle) * radius, centre.y, centre.z + Math.sin(angle) * radius);
        }
        return spots;
    }

    private static Vec3d findFloor(ServerWorld world, double x, double y, double z) {
        int baseY = (int) Math.floor(y);
        for (int dy : FLOOR_SEARCH) {
            BlockPos feet = BlockPos.ofFloored(x, baseY + dy, z);
            boolean floor = !world.getBlockState(feet.down()).getCollisionShape(world, feet.down()).isEmpty();
            boolean room = world.getBlockState(feet).getCollisionShape(world, feet).isEmpty()
                    && world.getBlockState(feet.up()).getCollisionShape(world, feet.up()).isEmpty();
            if (floor && room) {
                return new Vec3d(x, feet.getY(), z);
            }
        }
        return new Vec3d(x, y, z);
    }

    private static boolean minionsLeft(ServerWorld world, LivingEntity copperca) {
        return !world.getEntitiesByType(EntityType.SKELETON, new Box(copperca.getBlockPos()).expand(MINION_RANGE, MINION_HEIGHT, MINION_RANGE),
                skeleton -> skeleton.isAlive() && skeleton.getCommandTags().contains(MINION_TAG)).isEmpty();
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
