package fourfootnothing.structuresexpanded.boss.pupil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Phase 3 of the Illusioner's Pupil: it splits into 8 (itself + 7 look-alikes in a ring, the real one at a random spot).
// The fakes move, fire weak ice beams and vanish from any hit; each comes back out of the real one 10s later.
// Fakes never drop anything or take part in anything else (PupilMinions / PupilBoss handle their damage and spells).
final class PupilClones {

    static final String TAG = "pupil_clone";
    private static final int COUNT = 7, RESPAWN = 200, BEAM_INTERVAL = 160;
    private static final double RING = 6;
    private static final float BEAM_DAMAGE = 3;

    static final class Clones { // kept in the Pupil's saved fight (the fakes are saved with the world)
        static final Codec<Clones> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("ids").forGetter(c -> List.copyOf(c.beamTimers.keySet())),
                Codec.INT.listOf().fieldOf("beams").forGetter(c -> List.copyOf(c.beamTimers.values())),
                Codec.INT.listOf().fieldOf("respawns").forGetter(c -> c.respawns)
        ).apply(instance, (ids, beams, respawns) -> {
            Clones c = new Clones();
            for (int i = 0; i < Math.min(ids.size(), beams.size()); i++) {
                c.beamTimers.put(ids.get(i), beams.get(i));
            }
            c.respawns.addAll(respawns);
            return c;
        }));

        final Map<UUID, Integer> beamTimers = new LinkedHashMap<>(); // living fakes -> ticks to their next beam
        final List<Integer> respawns = new ArrayList<>();      // ticks until each lost fake comes back
    }

    static Clones split(ServerWorld world, MobEntity pupil, PupilArena arena) {
        Clones clones = new Clones();
        List<Vec3d> spots = new ArrayList<>();
        Vec3d middle = pupil.getPos();
        for (int i = 0; i <= COUNT; i++) {
            double angle = i * 2 * Math.PI / (COUNT + 1);
            spots.add(PupilBoss.inside(arena, middle.add(Math.cos(angle) * RING, 0, Math.sin(angle) * RING)));
        }
        Collections.shuffle(spots, new java.util.Random(world.getRandom().nextLong()));
        poof(world, middle);
        pupil.refreshPositionAndAngles(spots.getFirst().x, spots.getFirst().y, spots.getFirst().z, pupil.getYaw(), pupil.getPitch());
        pupil.getNavigation().stop();
        for (int i = 1; i <= COUNT; i++) {
            spawn(world, pupil, clones, spots.get(i));
        }
        CoppercaDisplays.playSound(world, middle, "minecraft:entity.illusioner.mirror_move", 3F, 0.8F);
        CoppercaDisplays.playSound(world, middle, "minecraft:entity.illusioner.cast_spell", 3F, 0.6F);
        return clones;
    }

    static void tick(ServerWorld world, MobEntity pupil, Clones clones, PupilArena arena) {
        clones.beamTimers.keySet().removeIf(id -> {
            boolean gone = !(world.getEntity(id) instanceof MobEntity clone) || !clone.isAlive();
            if (gone) {
                clones.respawns.add(RESPAWN);
            }
            return gone;
        });
        for (int i = clones.respawns.size() - 1; i >= 0; i--) {
            int left = clones.respawns.get(i) - 1;
            if (left > 0) {
                clones.respawns.set(i, left);
                continue;
            }
            clones.respawns.remove(i);
            spawn(world, pupil, clones, pupil.getPos()); // comes out of the real one: a hint where it is
            CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.illusioner.mirror_move", 2F, 1.2F);
        }
        clones.beamTimers.replaceAll((id, timer) -> {
            MobEntity clone = (MobEntity) world.getEntity(id);
            PupilBoss.keepInside(clone, arena);
            if (timer > 1) {
                return timer - 1;
            }
            ServerPlayerEntity target = PupilBoss.target(world, clone, arena);
            if (target != null) {
                PupilIceBeams.beam(world, clone, target, BEAM_DAMAGE, false);
            }
            return BEAM_INTERVAL;
        });
    }

    // A fake was hit: it bursts (no death, so no drops) and comes back later.
    static void pop(ServerWorld world, MobEntity clone) {
        poof(world, clone.getPos());
        CoppercaDisplays.playSound(world, clone.getPos(), "minecraft:entity.illusioner.mirror_move", 1.5F, 1.6F);
        PupilIceBeams.clear(world, clone.getUuid());
        clone.discard();
    }

    static void clear(ServerWorld world, Clones clones) {
        for (UUID id : clones.beamTimers.keySet()) {
            if (world.getEntity(id) instanceof MobEntity clone) {
                poof(world, clone.getPos());
                PupilIceBeams.clear(world, id);
                clone.discard();
            }
        }
        clones.beamTimers.clear();
        clones.respawns.clear();
    }

    private static void spawn(ServerWorld world, MobEntity pupil, Clones clones, Vec3d at) {
        EvokerEntity clone = EntityType.EVOKER.create(world, e -> {}, BlockPos.ofFloored(at), SpawnReason.MOB_SUMMONED, false, false);
        if (clone == null) {
            return;
        }
        clone.refreshPositionAndAngles(at.x, at.y, at.z, pupil.getYaw(), 0);
        clone.addCommandTag(TAG);
        clone.setCustomName(pupil.getCustomName());
        clone.setCustomNameVisible(pupil.isCustomNameVisible());
        clone.equipStack(EquipmentSlot.HEAD, pupil.getEquippedStack(EquipmentSlot.HEAD).copy());
        clone.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
        EntityAttributeInstance health = clone.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(1);
            clone.setHealth(1);
        }
        clone.setPersistent();
        if (pupil.getTarget() != null) {
            clone.setTarget(pupil.getTarget());
        }
        world.spawnEntity(clone);
        clones.beamTimers.put(clone.getUuid(), 40 + world.getRandom().nextInt(BEAM_INTERVAL)); // staggered
        poof(world, at);
    }

    private static void poof(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ParticleTypes.CLOUD, at.x, at.y + 1, at.z, 15, 0.4, 0.8, 0.4, 0.05);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 1, at.z, 15, 0.4, 0.8, 0.4, 0.05);
    }
}
