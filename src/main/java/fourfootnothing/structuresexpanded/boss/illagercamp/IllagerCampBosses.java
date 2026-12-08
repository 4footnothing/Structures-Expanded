package fourfootnothing.structuresexpanded.boss.illagercamp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.WorldEvents;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Illager camp pair: Alexnoseder (vindicator) rides Raverphalas (ravager). Stats + bars: StructureBosses.
// When one dies the other gets 1.5x its enhanced damage and attack speed (not move speed). Alexnoseder survives his first death with a totem (25% HP).
// While either is in a fight, two ravagers with bannered pillager riders drop in beside Alexnoseder (or Raverphalas once he's dead) and slam down:
// 30s into the fight, then 30s after each wave is fully dead. The waves are kept on their leader (WAVE, saved with it, BossSaves);
// a dropped ravager still in the air carries FALLING_TAG, so it still slams after a reload.
public class IllagerCampBosses {

    public static final String ALEXNOSEDER_TAG = "alexnoseder";
    public static final String RAVERPHALAS_TAG = "raverphalas";
    private static final String MOUNTED_TAG = "camp_mounted";            // Raverphalas got his rider (only once)
    private static final String TOTEM_USED_TAG = "alexnoseder_totem_used";
    private static final double PAIR_RANGE = 48;                          // how far apart the pair can be
    private static final float TOTEM_HEALTH = 0.25F;
    private static final DustParticleEffect RAGE = CoppercaDisplays.dust(0xC80000, 1.4F);

    private static final String REINFORCEMENT_TAG = "camp_reinforcement";
    private static final int REINFORCE_SECONDS = 30;
    private static final double SIDE_DISTANCE = 3.5;  // either side of the leader
    private static final double DROP_HEIGHT = 7;      // above the ground
    private static final String BANNER = "{id:\"minecraft:red_banner\",count:1,components:{\"minecraft:banner_patterns\":[{pattern:\"minecraft:skull\",color:\"black\"}]}}";
    private static final String FALLING_TAG = "camp_falling";
    private static final Map<UUID, ServerWorld> FALLING = new HashMap<>();    // dropped ravagers still in the air

    private static final String CLEARED_TAG = "illager_camp_cleared"; // marker where the last of the pair fell
    private static final double CLEARED_RANGE = 64;
    public static final RegistryKey<Structure> CAMP = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/illager_camp"));

    private static final class Wave {
        static final Codec<Wave> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("seconds").forGetter(w -> w.seconds),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("minions").forGetter(w -> List.copyOf(w.minions))
        ).apply(instance, (seconds, minions) -> {
            Wave w = new Wave();
            w.seconds = seconds;
            w.minions.addAll(minions);
            return w;
        }));

        int seconds = REINFORCE_SECONDS;          // until the next wave, counting only once the last one is dead
        final Set<UUID> minions = new HashSet<>(); // the last wave's ravagers and riders still alive
    }

    private static final AttachmentType<Wave> WAVE = AttachmentRegistry.createPersistent(Structuresexpanded.id("camp_waves"), Wave.CODEC);

    public static void register() {
        AlexnosederArrowRain.register();
        AlexnosederBoss.register();
        RaverphalasRoar.register();
        BossSaves.save(StructureBosses.ALEXNOSEDER, entity -> entity.getCommandTags().contains(REINFORCEMENT_TAG), alex -> {
        });
        BossSaves.save(StructureBosses.RAVERPHALAS, entity -> entity.getCommandTags().contains(REINFORCEMENT_TAG), raver -> {
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getCommandTags().contains(FALLING_TAG)) {
                FALLING.put(entity.getUuid(), world); // dropped, still in the air when it was saved
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity.getWorld() instanceof ServerWorld world)) {
                return;
            }
            String partnerTag = entity.getCommandTags().contains(RAVERPHALAS_TAG) ? ALEXNOSEDER_TAG
                    : entity.getCommandTags().contains(ALEXNOSEDER_TAG) ? RAVERPHALAS_TAG : null;
            MobEntity survivor = partnerTag == null ? null : nearestPartner(world, entity, partnerTag);
            Wave wave = entity.getAttached(WAVE);
            if (survivor != null && wave != null) {
                survivor.setAttached(WAVE, wave); // the survivor carries on the waves (still waits for living minions)
            }
            if (partnerTag != null && survivor == null) { // both down: the camp plays its victory march from now on
                CoppercaDisplays.run(world, entity.getPos(), "summon minecraft:marker ~ ~ ~ {Tags:[\"" + CLEARED_TAG + "\"]}");
            }
            if (survivor != null && survivor.addCommandTag(StructureBosses.PARTNER_FALLEN_TAG)) {
                StructureBosses.applyStats(survivor, StructureBosses.spec(survivor));
                world.playSound(null, survivor.getX(), survivor.getY(), survivor.getZ(),
                        partnerTag.equals(RAVERPHALAS_TAG) ? SoundEvents.ENTITY_RAVAGER_ROAR : SoundEvents.ENTITY_VINDICATOR_CELEBRATE,
                        SoundCategory.HOSTILE, 2F, 0.8F);
                world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, survivor.getX(), survivor.getBodyY(0.8), survivor.getZ(), 12, 0.6, 0.4, 0.6, 0);
            }
        });
    }

    // The pair's health together, 0-1 (a dead or missing partner counts as 0 of its full health). Drives the fight music.
    public static float combinedHealth(MobEntity boss, ServerWorld world) {
        MobEntity partner = nearestPartner(world, boss, boss.getCommandTags().contains(ALEXNOSEDER_TAG) ? RAVERPHALAS_TAG : ALEXNOSEDER_TAG);
        float max = StructureBosses.ALEXNOSEDER.health() + StructureBosses.RAVERPHALAS.health();
        return (boss.getHealth() + (partner == null ? 0 : partner.getHealth())) / max;
    }

    // Inside a illager camp whose bosses are both dead.
    public static boolean inClearedCamp(ServerPlayerEntity player) {
        ServerWorld world = player.getWorld();
        return world.getStructureAccessor().getStructureContaining(player.getBlockPos(), entry -> entry.matchesKey(CAMP)).hasChildren()
                && !world.getEntitiesByType(EntityType.MARKER, player.getBoundingBox().expand(CLEARED_RANGE),
                        marker -> marker.getCommandTags().contains(CLEARED_TAG)).isEmpty();
    }

    // Every few ticks from StructureBosses: put Alexnoseder on Raverphalas's back (once; not again after a dismount).
    public static void mountRider(MobEntity ravager, ServerWorld world) {
        if (ravager.getCommandTags().contains(MOUNTED_TAG)) {
            return;
        }
        if (ravager.hasPassengers()) {
            ravager.addCommandTag(MOUNTED_TAG);
            return;
        }
        MobEntity rider = nearestPartner(world, ravager, ALEXNOSEDER_TAG);
        if (rider != null && !rider.hasVehicle() && rider.startRiding(ravager, true)) {
            ravager.addCommandTag(MOUNTED_TAG);
        }
    }

    // Red aura on the survivor (every few ticks while it has the partner bonus).
    public static void rageParticles(MobEntity boss, ServerWorld world) {
        CoppercaDisplays.particle(world, RAGE, boss.getX(), boss.getBodyY(0.5), boss.getZ(), 6,
                boss.getWidth() * 0.4, boss.getHeight() * 0.35, boss.getWidth() * 0.4, 0);
    }

    // Fight over: the countdown starts again next fight (living minions still hold the next wave back). Unloaded / dead (null): kept on it.
    public static void end(@Nullable MobEntity boss) {
        Wave wave = boss == null ? null : boss.getAttached(WAVE);
        if (wave != null) {
            wave.seconds = REINFORCE_SECONDS;
        }
    }

    public static void clear() {
        FALLING.clear();
    }

    // Every tick from StructureBosses (both bosses). Alexnoseder leads the waves; Raverphalas only once Alexnoseder is gone.
    // First wave 30s into the fight; each next one 30s after the whole previous wave (ravagers and riders) is dead.
    public static void tickReinforcements(MobEntity boss, ServerWorld world, boolean engaged, int ticks) {
        if (ticks % 20 != 0) {
            return;
        }
        boolean alex = boss.getCommandTags().contains(ALEXNOSEDER_TAG);
        MobEntity partner = nearestPartner(world, boss, alex ? RAVERPHALAS_TAG : ALEXNOSEDER_TAG);
        if (!alex && partner != null) {
            return;
        }
        Wave wave = boss.getAttachedOrCreate(WAVE, Wave::new);
        if (!engaged && (partner == null || !StructureBosses.isEngaged(partner))) {
            wave.seconds = REINFORCE_SECONDS;
            return;
        }
        wave.minions.removeIf(id -> !(world.getEntity(id) instanceof LivingEntity minion) || !minion.isAlive());
        if (!wave.minions.isEmpty()) {
            return;
        }
        if (--wave.seconds <= 0) {
            reinforce(boss, world, wave.minions);
            wave.seconds = REINFORCE_SECONDS;
        }
    }

    // Two ravagers, each with a bannered pillager on its back, dropped either side of the leader.
    private static void reinforce(MobEntity leader, ServerWorld world, Set<UUID> minions) {
        float yaw = leader.getBodyYaw();
        Vec3d side = Vec3d.fromPolar(0, yaw + 90).multiply(SIDE_DISTANCE);
        CoppercaDisplays.playSound(world, leader.getPos(), "minecraft:event.raid.horn", 3F, 1F);
        for (int sign = -1; sign <= 1; sign += 2) {
            double x = leader.getX() + side.x * sign, z = leader.getZ() + side.z * sign;
            Vec3d spot = new Vec3d(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)) + DROP_HEIGHT, z);
            CoppercaDisplays.run(world, spot, String.format(Locale.ROOT,
                    "summon minecraft:ravager %.2f %.2f %.2f {Tags:[\"%s\"],Rotation:[%.1ff,0f],Motion:[0d,-1d,0d],"
                            + "Passengers:[{id:\"minecraft:pillager\",Tags:[\"%s\"],equipment:{mainhand:{id:\"minecraft:crossbow\",count:1},head:%s}}]}",
                    spot.x, spot.y, spot.z, REINFORCEMENT_TAG, yaw, REINFORCEMENT_TAG, BANNER));
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, spot.x, spot.y + 1, spot.z, 20, 0.8, 0.5, 0.8, 0.02);
            world.getEntitiesByType(EntityType.RAVAGER, new Box(spot, spot).expand(1),
                            ravager -> ravager.getCommandTags().contains(REINFORCEMENT_TAG) && !FALLING.containsKey(ravager.getUuid()))
                    .forEach(ravager -> {
                        ravager.addCommandTag(FALLING_TAG);
                        FALLING.put(ravager.getUuid(), world);
                        minions.add(ravager.getUuid());
                        ravager.getPassengerList().forEach(rider -> minions.add(rider.getUuid()));
                    });
        }
    }

    // Every tick: dropped ravagers take no fall damage, then slam the ground when they land.
    public static void tickWorld(ServerWorld world) {
        Iterator<Map.Entry<UUID, ServerWorld>> it = FALLING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ServerWorld> entry = it.next();
            if (entry.getValue() != world) {
                continue;
            }
            if (!(world.getEntity(entry.getKey()) instanceof MobEntity ravager) || !ravager.isAlive()) {
                it.remove();
                continue;
            }
            if (!ravager.isOnGround() && !ravager.isTouchingWater()) {
                ravager.onLanding(); // resets fall distance each tick, so the drop never hurts
                continue;
            }
            it.remove();
            ravager.removeCommandTag(FALLING_TAG);
            slam(ravager, world);
        }
    }

    private static void slam(MobEntity ravager, ServerWorld world) {
        Vec3d feet = ravager.getPos();
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, ravager.getSteppingPos(), 750);
        CoppercaDisplays.playSound(world, feet, "minecraft:item.mace.smash_ground_heavy", 2F, 0.6F);
        CoppercaDisplays.playSound(world, feet, "minecraft:entity.ravager.roar", 1.5F, 1F);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION, feet.x, feet.y + 0.3, feet.z, 3, 1, 0.1, 1, 0);
        ServerPlayerEntity target = StructureBosses.nearestFighter(world, feet, StructureBosses.FIGHT_RANGE);
        if (target != null) {
            ravager.setTarget(target);
            if (ravager.getFirstPassenger() instanceof MobEntity rider) {
                rider.setTarget(target);
            }
        }
    }

    public static boolean usedTotem(LivingEntity alex) {
        return alex.getCommandTags().contains(TOTEM_USED_TAG);
    }

    // Called when a mob would die: Alexnoseder's one totem brings him back at 25% HP.
    public static boolean tryTotem(LivingEntity entity) {
        if (!entity.getCommandTags().contains(ALEXNOSEDER_TAG) || !entity.addCommandTag(TOTEM_USED_TAG)) {
            return false;
        }
        entity.setHealth(entity.getMaxHealth() * TOTEM_HEALTH);
        entity.getWorld().sendEntityStatus(entity, EntityStatuses.USE_TOTEM_OF_UNDYING); // totem particles + sound
        return true;
    }

    @Nullable
    private static MobEntity nearestPartner(ServerWorld world, Entity from, String tag) {
        return world.getEntitiesByClass(MobEntity.class, from.getBoundingBox().expand(PAIR_RANGE),
                        mob -> mob != from && mob.isAlive() && mob.getCommandTags().contains(tag))
                .stream().min(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(from))).orElse(null);
    }
}
