package fourfootnothing.structuresexpanded.boss.pupil;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.EvokerFangsEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The Illusioner's Pupil summons strays instead of vexes in phase 1 (2 per cast, at most 6), and none after.
// Its clones cast nothing: their vexes and fangs vanish the tick they appear.
final class PupilMinions {

    static final String TAG = "pupil_minion";
    private static final int STRAYS_PER_CAST = 2, MAX_STRAYS = 6;
    private static final Map<UUID, long[]> CASTS = new HashMap<>(); // Pupil -> {tick of its last summon, strays placed for it}
    private static final int LEFTOVER_CHECK = 100;

    private record Pending(ServerWorld world, UUID id, long at) {
    }

    private static final List<Pending> PENDING = new ArrayList<>(); // loaded strays / fakes, checked a little later

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            Entity owner = entity instanceof VexEntity vex ? vex.getOwner() : entity instanceof EvokerFangsEntity fangs ? fangs.getOwner() : null;
            if (owner instanceof MobEntity caster && (PupilBoss.isPupil(caster) || caster.getCommandTags().contains(PupilClones.TAG))) {
                world.getServer().execute(() -> replace(world, entity, caster)); // not while it's still being added
            } else if (entity.getCommandTags().contains(TAG) || entity.getCommandTags().contains(PupilClones.TAG)) {
                PENDING.add(new Pending(world, entity.getUuid(), world.getTime() + LEFTOVER_CHECK));
            }
        });
    }

    // Strays / fakes with no fight in their world a while after loading: left over (their fight ended while they were unloaded).
    static void tickWorld(ServerWorld world) {
        PENDING.removeIf(pending -> {
            if (pending.world() != world || world.getTime() < pending.at()) {
                return false;
            }
            Entity entity = world.getEntity(pending.id());
            if (!PupilBoss.anyFight(world) && entity != null) {
                PupilIceBeams.clear(world, entity.getUuid()); // a fake's beam would wait for it forever
                entity.discard();
            }
            return true;
        });
    }

    private static void replace(ServerWorld world, Entity spell, MobEntity caster) {
        boolean fangs = spell instanceof EvokerFangsEntity;
        if (fangs && PupilBoss.isPupil(caster)) {
            return; // the real one keeps its fangs
        }
        BlockPos pos = spell.getBlockPos();
        spell.discard();
        if (fangs || !PupilBoss.isPupil(caster) || !PupilBoss.summonsStrays(caster)) {
            return;
        }
        long[] cast = CASTS.computeIfAbsent(caster.getUuid(), id -> new long[2]);
        if (cast[0] != world.getTime()) {
            cast[0] = world.getTime(); // a new summon: its vexes all arrive in the same tick
            cast[1] = 0;
        }
        if (cast[1] >= STRAYS_PER_CAST || strays(world, caster) >= MAX_STRAYS) {
            return;
        }
        StrayEntity stray = EntityType.STRAY.create(world, s -> {}, pos, SpawnReason.MOB_SUMMONED, false, false);
        if (stray == null) {
            return;
        }
        cast[1]++;
        stray.addCommandTag(TAG);
        stray.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET)); // skeletons burn in daylight without one
        stray.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
        stray.setTarget(caster.getTarget());
        world.spawnEntity(stray);
    }

    private static int strays(ServerWorld world, MobEntity pupil) {
        return world.getEntitiesByClass(StrayEntity.class, pupil.getBoundingBox().expand(PupilArena.RADIUS + 8),
                stray -> stray.isAlive() && stray.getCommandTags().contains(TAG)).size();
    }

    // Fight over: its strays go too.
    static void clear(ServerWorld world, UUID pupil, Box arena) {
        CASTS.remove(pupil);
        world.getEntitiesByType(TypeFilter.instanceOf(StrayEntity.class), arena, stray -> stray.getCommandTags().contains(TAG)).forEach(Entity::discard);
    }

    static void clearAll() {
        CASTS.clear();
        PENDING.clear();
    }
}
