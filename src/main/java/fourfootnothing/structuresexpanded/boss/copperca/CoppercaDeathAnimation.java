package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// Death: a stand-in body floats up with the helix and XP, then bursts into copper shards and his loot (the real body also drops normal skeleton loot).
public class CoppercaDeathAnimation {

    public static final String CORPSE_TAG = "copperca_corpse";

    private static final double RISE_HEIGHT = 3.0;
    private static final int RISE_TICKS = 30;
    private static final int BURST_TICK = 40;
    private static final int SHARD_COUNT = 10;
    private static final double HELIX_RADIUS = 1.1;
    private static final int HELIX_POINTS = 14;
    private static final int XP_TRICKLE_ORB = 25; // 2 orbs every 3 ticks while rising
    private static final int XP_BURST_ORBS = 20;  // then 20 orbs of 50
    private static final int XP_BURST_ORB = 50;
    private static final double XP_SPREAD = 0.18;

    private static class Death {
        final ServerWorld world;
        final SkeletonEntity body;
        final UUID boss;
        final Vec3d start;
        int age = 0;

        Death(ServerWorld world, SkeletonEntity body, UUID boss, Vec3d start) {
            this.world = world;
            this.body = body;
            this.boss = boss;
            this.start = start;
        }
    }

    private static final List<Death> deaths = new ArrayList<>();

    // Called when Copperca dies (after his loot has dropped).
    public static void start(ServerWorld world, LivingEntity copperca) {
        SkeletonEntity body = EntityType.SKELETON.create(world, SpawnReason.TRIGGERED);
        if (body == null) {
            return;
        }
        body.setSilent(true);
        body.setAiDisabled(true);
        body.setInvulnerable(true);
        body.setNoGravity(true);
        body.setPersistent();
        body.addCommandTag(CORPSE_TAG);
        body.refreshPositionAndAngles(copperca.getX(), copperca.getY(), copperca.getZ(), copperca.getYaw(), copperca.getPitch());
        body.setHeadYaw(copperca.getHeadYaw());
        body.setBodyYaw(copperca.getBodyYaw());
        // Copy his gear onto the stand-in, then hide the real body.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            body.equipStack(slot, copperca.getEquippedStack(slot).copy());
            copperca.equipStack(slot, ItemStack.EMPTY);
        }
        copperca.setInvisible(true);
        copperca.setCustomNameVisible(false);
        world.spawnEntity(body);
        deaths.add(new Death(world, body, copperca.getUuid(), body.getPos()));
    }

    public static void tick(ServerWorld world) {
        Iterator<Death> iterator = deaths.iterator();
        while (iterator.hasNext()) {
            Death death = iterator.next();
            if (death.world != world) {
                continue;
            }
            SkeletonEntity body = death.body;
            if (body.isRemoved()) {
                iterator.remove();
                continue;
            }
            death.age++;
            double rise = CoppercaDisplays.easeOut(Math.min(1.0, death.age / (double) RISE_TICKS));
            body.setPosition(death.start.x, death.start.y + RISE_HEIGHT * rise, death.start.z);
            body.setVelocity(Vec3d.ZERO);
            body.extinguish();
            drawHelix(world, body, death.age, HELIX_RADIUS, HELIX_POINTS);
            Vec3d middle = body.getPos().add(0, body.getHeight() * 0.5, 0);
            if (death.age % 3 == 0) {
                spawnXp(world, middle, 2, XP_TRICKLE_ORB);
            }
            if (death.age < BURST_TICK) {
                continue;
            }
            CoppercaShards.burst(world, middle, SHARD_COUNT, 0.25, 0.55, false, null);
            spawnXp(world, middle, XP_BURST_ORBS, XP_BURST_ORB); // big burst, like the Ender Dragon
            CoppercaLoot.drop(world, middle);
            CoppercaRooftop.defeated(death.boss);
            body.discard();
            iterator.remove();
        }
    }

    // Removes stand-in bodies left over from a restart mid-animation (called by the orphan sweep).
    public static void sweepOrphans(ServerWorld world) {
        Set<UUID> active = new HashSet<>();
        for (Death death : deaths) {
            active.add(death.body.getUuid());
        }
        world.getEntitiesByType(EntityType.SKELETON, entity -> entity.getCommandTags().contains(CORPSE_TAG) && !active.contains(entity.getUuid()))
                .forEach(corpse -> {
                    CoppercaLoot.drop(world, corpse.getPos()); // animation was cut short by a restart: still give the loot
                    corpse.discard();
                });
    }

    // Two strands of SCRAPE particles spiralling around an entity (also used by the phase 3 animation).
    public static void drawHelix(ServerWorld world, Entity entity, int age, double radius, int points) {
        Vec3d base = entity.getPos();
        double height = entity.getHeight() + 0.3;
        for (int strand = 0; strand < 2; strand++) {
            for (int k = 0; k < points; k++) {
                double u = k / (double) (points - 1);
                double angle = u * 4 * Math.PI + age * 0.35 + strand * Math.PI;
                CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, base.x + Math.cos(angle) * radius, base.y + u * height, base.z + Math.sin(angle) * radius);
            }
        }
    }

    private static void spawnXp(ServerWorld world, Vec3d pos, int orbs, int amountEach) {
        for (int i = 0; i < orbs; i++) {
            ExperienceOrbEntity orb = new ExperienceOrbEntity(world, pos.x, pos.y, pos.z, amountEach);
            orb.setVelocity(
                    (world.getRandom().nextDouble() - 0.5) * 2 * XP_SPREAD,
                    0.2 + world.getRandom().nextDouble() * 0.25,
                    (world.getRandom().nextDouble() - 0.5) * 2 * XP_SPREAD);
            world.spawnEntity(orb);
        }
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        deaths.clear();
    }
}
