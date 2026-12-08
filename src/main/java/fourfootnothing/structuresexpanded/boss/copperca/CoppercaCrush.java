package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Phase 4: every 12s copper outlines follow each player on both sides for 2s, then two blocks hover 1s and slam together (Slowness II 3s).
public class CoppercaCrush {

    private static final int CRUSH_INTERVAL = 240;
    private static final int OUTLINE_TICKS = 40;
    private static final int HOVER_TICKS = 20;
    private static final int SLAM_TICKS = 4;
    private static final double SIDE_DISTANCE = 2.0;
    private static final float BLOCK_SIZE = 1.0F;
    private static final double CATCH_RADIUS = 1.0;
    private static final int SLOW_TICKS = 60;
    private static final int SLOW_LEVEL = 1;
    private static final String DISPLAY_TAG = "copperca_crush_block";
    private static final DustParticleEffect OUTLINE = CoppercaDisplays.dust(CoppercaDisplays.COPPER, 0.8F);
    private static final BlockStateParticleEffect COPPER_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COPPER_BLOCK.getDefaultState());
    // Cube outline points: 8 corners + 3 inner points on each of the 12 edges (no duplicated corners).
    private static final List<Vec3d> OUTLINE_POINTS = outlinePoints(BLOCK_SIZE / 2.0);

    private static class Crush {
        static final Codec<Crush> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.optionalFieldOf("owner").forGetter(crush -> Optional.ofNullable(crush.owner)),
                Uuids.INT_STREAM_CODEC.fieldOf("player").forGetter(crush -> crush.playerId),
                Codec.INT.fieldOf("age").forGetter(crush -> crush.age),
                Vec3d.CODEC.optionalFieldOf("centre").forGetter(crush -> Optional.ofNullable(crush.centre)),
                Vec3d.CODEC.optionalFieldOf("side").forGetter(crush -> Optional.ofNullable(crush.side))
        ).apply(instance, (owner, player, age, centre, side) -> {
            Crush crush = new Crush(owner.orElse(null), player); // its blocks are made again as it goes on
            crush.age = age;
            crush.centre = centre.orElse(null);
            crush.side = side.orElse(null);
            return crush;
        }));

        UUID owner; // his Copperca, null once that fight ended
        final UUID playerId;
        int age = 0;
        Vec3d centre; // fixed once the blocks appear
        Vec3d side;
        UUID leftBlock;
        UUID rightBlock;

        Crush(UUID owner, UUID playerId) {
            this.owner = owner;
            this.playerId = playerId;
        }
    }

    private static final Map<UUID, Integer> timers = new HashMap<>(); // Copperca -> ticks since last crush
    private static final SavedList<Crush> CRUSHES = new SavedList<>("copperca_crushes", Crush.CODEC);

    static {
        CoppercaDisplays.registerTag(DISPLAY_TAG);
    }

    // Every tick for a Copperca in phase 4.
    static int left(LivingEntity copperca) {
        return CRUSH_INTERVAL - timers.getOrDefault(copperca.getUuid(), 0);
    }

    public static void tick(ServerWorld world, LivingEntity copperca) {
        int timer = timers.getOrDefault(copperca.getUuid(), 0) + 1;
        if (timer < CRUSH_INTERVAL) {
            timers.put(copperca.getUuid(), timer);
            return;
        }
        timers.put(copperca.getUuid(), 0);
        BlockBox area = CoppercaTempleRestore.getTempleArea(world, copperca).expand(2);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (CoppercaDisplays.isFighter(player) && area.contains(player.getBlockPos())) {
                CRUSHES.of(world).add(new Crush(copperca.getUuid(), player.getUuid()));
            }
        }
    }

    // Every tick per world.
    public static void worldTick(ServerWorld world) {
        Iterator<Crush> iterator = CRUSHES.of(world).iterator();
        while (iterator.hasNext()) {
            Crush crush = iterator.next();
            if (crush.owner != null && SavedList.waits(world, crush.owner)) {
                continue;
            }
            crush.age++;
            if (crush.age > OUTLINE_TICKS && crush.leftBlock == null) { // read from a save
                crush.leftBlock = CoppercaDisplays.summonItem(world, crush.centre.add(crush.side.multiply(SIDE_DISTANCE)), Items.COPPER_BLOCK, DISPLAY_TAG, BLOCK_SIZE);
                crush.rightBlock = CoppercaDisplays.summonItem(world, crush.centre.subtract(crush.side.multiply(SIDE_DISTANCE)), Items.COPPER_BLOCK, DISPLAY_TAG, BLOCK_SIZE);
            }

            // 1. Outlines follow the player, 2. blocks appear where the outlines are.
            if (crush.age <= OUTLINE_TICKS) {
                if (!(world.getEntity(crush.playerId) instanceof ServerPlayerEntity player) || !player.isAlive()) {
                    iterator.remove();
                    continue;
                }
                Vec3d centre = player.getPos().add(0, player.getHeight() * 0.5, 0);
                Vec3d side = sideOf(player);
                if (crush.age % CoppercaDisplays.STATIC_FX_INTERVAL == 0) {
                    drawOutline(world, centre.add(side.multiply(SIDE_DISTANCE)));
                    drawOutline(world, centre.subtract(side.multiply(SIDE_DISTANCE)));
                }
                if (crush.age == OUTLINE_TICKS) {
                    crush.centre = centre;
                    crush.side = side;
                    crush.leftBlock = CoppercaDisplays.summonItem(world, centre.add(side.multiply(SIDE_DISTANCE)), Items.COPPER_BLOCK, DISPLAY_TAG, BLOCK_SIZE);
                    crush.rightBlock = CoppercaDisplays.summonItem(world, centre.subtract(side.multiply(SIDE_DISTANCE)), Items.COPPER_BLOCK, DISPLAY_TAG, BLOCK_SIZE);
                    CoppercaDisplays.playSound(world, centre, "minecraft:block.copper.place", 1.0F, 0.7F);
                    CoppercaDisplays.playSound(world, centre, "minecraft:block.copper.place", 1.0F, 0.9F);
                }
                continue;
            }

            // 3. Hover.
            int slamAge = crush.age - OUTLINE_TICKS - HOVER_TICKS;
            if (slamAge <= 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, crush.centre.x, crush.centre.y, crush.centre.z, 1, SIDE_DISTANCE * 0.6, 0.3, SIDE_DISTANCE * 0.6, 0.0);
                continue;
            }

            // 4. Slam together.
            double t = Math.min(1.0, slamAge / (double) SLAM_TICKS);
            double offset = SIDE_DISTANCE - (SIDE_DISTANCE - BLOCK_SIZE / 2.0) * t * t;
            CoppercaDisplays.move(world, crush.leftBlock, crush.centre.add(crush.side.multiply(offset)));
            CoppercaDisplays.move(world, crush.rightBlock, crush.centre.subtract(crush.side.multiply(offset)));
            if (t < 1.0) {
                continue;
            }
            impact(world, crush);
            CoppercaDisplays.discard(world, crush.leftBlock);
            CoppercaDisplays.discard(world, crush.rightBlock);
            iterator.remove();
        }
    }

    // His fight ended: crushes under way finish on their own.
    public static void clear(ServerWorld world, UUID coppercaId) {
        timers.remove(coppercaId);
        CRUSHES.of(world).stream().filter(crush -> coppercaId.equals(crush.owner)).forEach(crush -> crush.owner = null);
    }

    // He unloaded: his crushes wait for him (saved).
    static void forget(UUID coppercaId) {
        timers.remove(coppercaId);
    }

    static int timer(UUID coppercaId) {
        return timers.getOrDefault(coppercaId, 0);
    }

    static void load(UUID coppercaId, int timer) {
        timers.put(coppercaId, timer);
    }

    static void register() {
        // loads the class at startup: saved crushes are read with the world
    }

    static void clearAll() {
        timers.clear();
    }

    private static void impact(ServerWorld world, Crush crush) {
        CoppercaDisplays.particle(world, COPPER_BITS, crush.centre.x, crush.centre.y, crush.centre.z, 40, 0.5, 0.5, 0.5, 0.2);
        CoppercaDisplays.playSound(world, crush.centre, "minecraft:block.anvil.land", 1.0F, 1.2F);
        CoppercaDisplays.playSound(world, crush.centre, "minecraft:block.copper.break", 1.0F, 0.7F);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!CoppercaDisplays.isFighter(player)) {
                continue;
            }
            double dx = player.getX() - crush.centre.x;
            double dz = player.getZ() - crush.centre.z;
            double dy = crush.centre.y - (player.getY() + player.getHeight() * 0.5);
            if (dx * dx + dz * dz <= CATCH_RADIUS * CATCH_RADIUS && Math.abs(dy) <= 1.5) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOW_TICKS, SLOW_LEVEL));
            }
        }
    }

    // Unit vector pointing to the player's left.
    private static Vec3d sideOf(ServerPlayerEntity player) {
        double yaw = Math.toRadians(player.getYaw());
        return new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
    }

    private static void drawOutline(ServerWorld world, Vec3d pos) {
        for (Vec3d p : OUTLINE_POINTS) {
            CoppercaDisplays.particle(world, OUTLINE, pos.x + p.x, pos.y + p.y, pos.z + p.z);
        }
    }

    private static List<Vec3d> outlinePoints(double h) {
        List<Vec3d> points = new ArrayList<>();
        double[] corners = {-h, h};
        for (double a : corners) {
            for (double b : corners) {
                for (double s = -h; s <= h + 1.0E-6; s += 0.25) {
                    boolean corner = Math.abs(Math.abs(s) - h) < 1.0E-6;
                    points.add(new Vec3d(s, a, b));
                    if (!corner) { // corners are already added by the x-edges
                        points.add(new Vec3d(a, s, b));
                        points.add(new Vec3d(a, b, s));
                    }
                }
            }
        }
        return points;
    }
}
