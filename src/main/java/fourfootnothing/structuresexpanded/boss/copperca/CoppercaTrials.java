package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Phase 2 orb trials: when an orb enters his armour, he and every player are dragged to the middle inside a 5-block copper wall.
// Trial 1: he hovers; 5 volleys of rods along warning lines (4,4,4,6,6; last one 1s warning).
// Trial 2: he hovers and summons 6, 8, then 10 skeletons, 10s apart.
// Trial 3: he fights on the ground (still immune) through 4 waves of lines + skeletons. Rods: damage + Poison II 2s.
public class CoppercaTrials {

    private static final double WALL_RADIUS = 5.0;
    private static final double WALL_BOTTOM = -1.0; // relative to the arena floor
    private static final double WALL_TOP = 7.0;
    private static final int WALL_COLUMNS = 36;
    private static final int WALL_ROWS = 8;
    private static final int WALL_BLUE = 0x00AAAA;
    private static final int WALL_ORANGE = 0xD37659;
    private static final double INSIDE_LIMIT = WALL_RADIUS - 0.5;  // furthest a trapped player can stand from the centre
    private static final double OUTSIDE_LIMIT = WALL_RADIUS + 0.5; // closest an outsider can get
    private static final double FAR_AWAY = 48.0;                   // trapped players further than this are let go (respawned)
    private static final Set<PositionFlag> WALL_FLAGS = PositionFlag.combine(PositionFlag.ROT, EnumSet.of(PositionFlag.DELTA_Y));
    private static final int DRAG_TICKS = 20;
    private static final double DRAG_ARC = 1.5;
    private static final double PLAYER_RING = 3.0; // players are dropped this far from the centre
    private static final double RISE_HEIGHT = 5.0;
    private static final int RISE_TICKS = 30;
    private static final int SLAM_TICKS = 4;
    private static final int LINE_WARN = 40;
    private static final int LINE_WARN_FAST = 20;
    private static final int VOLLEY_GAP = 40;
    private static final double LINE_ROTATION = Math.toRadians(20);
    private static final double ROD_HEIGHT = 1.0;
    private static final double ROD_SPEED = 1.2;
    private static final double ROD_HIT_RADIUS = 0.8;
    private static final float ROD_DAMAGE = 12.0F;
    private static final int POISON_TICKS = 40;
    private static final int POISON_LEVEL = 1;
    private static final int WAVE_GAP = 200;  // 10 seconds between summons / waves
    private static final int CAST_TICKS = 30;
    private static final double SUMMON_RADIUS = 3.0;
    private static final String ROD_TAG = "copperca_trial_rod";
    private static final int[] TRIAL1_LINES = {4, 4, 4, 6, 6};
    private static final int[] TRIAL1_WARN = {LINE_WARN, LINE_WARN, LINE_WARN, LINE_WARN, LINE_WARN_FAST};
    private static final int[] TRIAL2_SKELETONS = {6, 8, 10};
    private static final int[] TRIAL3_LINES = {4, 4, 6, 6};
    private static final int[] TRIAL3_SKELETONS = {4, 6, 8, 10};
    private static final double ROW_HEIGHT = (WALL_TOP - WALL_BOTTOM) / WALL_ROWS;

    private enum Stage { DRAG, RISE, RUN, SLAM }

    private static class Volley {
        static final Codec<Volley> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.listOf().fieldOf("ends").forGetter(volley -> volley.lines.stream().flatMap(Arrays::stream).toList()),
                Codec.INT.fieldOf("warn").forGetter(volley -> volley.warn),
                Codec.INT.fieldOf("age").forGetter(volley -> volley.age)
        ).apply(instance, (ends, warn, age) -> {
            Volley volley = new Volley(warn);
            for (int i = 0; i + 1 < ends.size(); i += 2) {
                volley.lines.add(new Vec3d[] {ends.get(i), ends.get(i + 1)});
            }
            volley.age = age;
            return volley;
        }));

        final List<Vec3d[]> lines = new ArrayList<>();
        final int warn;
        int age = 0;

        Volley(int warn) {
            this.warn = warn;
        }
    }

    private static class Shot {
        static final Codec<Shot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("pos").forGetter(shot -> shot.pos),
                Vec3d.CODEC.fieldOf("dir").forGetter(shot -> shot.dir),
                Codec.DOUBLE.fieldOf("length").forGetter(shot -> shot.length),
                Codec.DOUBLE.fieldOf("travelled").forGetter(shot -> shot.travelled),
                SavedList.UUIDS.fieldOf("hit").forGetter(shot -> shot.hit)
        ).apply(instance, (pos, dir, length, travelled, hit) -> {
            Shot shot = new Shot(null, pos, dir, length); // its rod is made again (CoppercaTrials.load)
            shot.travelled = travelled;
            shot.hit.addAll(hit);
            return shot;
        }));

        UUID displayId;
        final Vec3d dir;
        final double length;
        final Set<UUID> hit = new HashSet<>();
        Vec3d pos;
        double travelled = 0.0;

        Shot(UUID displayId, Vec3d pos, Vec3d dir, double length) {
            this.displayId = displayId;
            this.pos = pos;
            this.dir = dir;
            this.length = length;
        }
    }

    private record Drag(UUID playerId, Vec3d from, Vec3d to) {
        static final Codec<Drag> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("player").forGetter(Drag::playerId),
                Vec3d.CODEC.fieldOf("from").forGetter(Drag::from),
                Vec3d.CODEC.fieldOf("to").forGetter(Drag::to)
        ).apply(instance, Drag::new));
    }

    private static class Summon {
        static final Codec<Summon> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.listOf().fieldOf("spots").forGetter(summon -> List.of(summon.spots)),
                Codec.INT.fieldOf("age").forGetter(summon -> summon.age)
        ).apply(instance, (spots, age) -> {
            Summon summon = new Summon(spots.toArray(Vec3d[]::new));
            summon.age = age;
            return summon;
        }));

        final Vec3d[] spots;
        int age = 0;

        Summon(Vec3d[] spots) {
            this.spots = spots;
        }
    }

    static class Trial {
        static final Codec<Trial> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("ints").forGetter(trial -> List.of(trial.number, trial.stage.ordinal(), trial.stageAge, trial.age, trial.step, trial.gap,
                        trial.endWait, trial.hidden ? 1 : 0)),
                Vec3d.CODEC.fieldOf("centre").forGetter(trial -> trial.centre),
                Codec.DOUBLE.listOf().fieldOf("doubles").forGetter(trial -> List.of(trial.rotation, trial.topY)),
                SavedList.UUIDS.fieldOf("participants").forGetter(trial -> trial.participants),
                Drag.CODEC.listOf().fieldOf("drags").forGetter(trial -> trial.drags),
                Shot.CODEC.listOf().fieldOf("shots").forGetter(trial -> trial.shots),
                Volley.CODEC.optionalFieldOf("volley").forGetter(trial -> Optional.ofNullable(trial.volley)),
                Summon.CODEC.optionalFieldOf("summon").forGetter(trial -> Optional.ofNullable(trial.summon))
        ).apply(instance, (ints, centre, doubles, participants, drags, shots, volley, summon) -> {
            Trial trial = new Trial(ints.get(0), centre);
            trial.stage = Stage.values()[ints.get(1)];
            trial.stageAge = ints.get(2);
            trial.age = ints.get(3);
            trial.step = ints.get(4);
            trial.gap = ints.get(5);
            trial.endWait = ints.get(6);
            trial.hidden = ints.get(7) == 1;
            trial.rotation = doubles.get(0);
            trial.topY = doubles.get(1);
            trial.participants.addAll(participants);
            trial.drags.addAll(drags);
            trial.shots.addAll(shots);
            trial.volley = volley.orElse(null);
            trial.summon = summon.orElse(null);
            return trial;
        }));

        final int number;
        final Vec3d centre;
        final Set<UUID> participants = new HashSet<>();
        final List<Drag> drags = new ArrayList<>();
        final List<Shot> shots = new ArrayList<>();
        final Map<UUID, Long> lastPushSound = new HashMap<>();
        Stage stage = Stage.DRAG;
        int stageAge = 0;
        int age = 0;
        Volley volley;
        Summon summon;
        int step = 0;
        int gap = 10;
        int endWait = 0;
        double rotation = 0.0;
        double topY;
        boolean hidden = false; // hidden while hovering (trials 1 and 2); his gear is kept by CoppercaHiddenGear

        Trial(int number, Vec3d centre) {
            this.number = number;
            this.centre = centre;
        }
    }

    private static final Map<UUID, Trial> trials = new HashMap<>(); // Copperca -> his running trial

    static {
        CoppercaDisplays.registerTag(ROD_TAG);
    }

    public static boolean isActive(UUID coppercaId) {
        return trials.containsKey(coppercaId);
    }

    // Starts trial 1, 2 or 3 (an orb landed in his armour).
    public static void start(ServerWorld world, LivingEntity copperca, int number) {
        if (number < 1 || number > 3 || trials.containsKey(copperca.getUuid())) {
            return;
        }
        Vec3d centre = CoppercaLeash.getSpawn(world, copperca);
        Trial trial = new Trial(number, centre);
        trials.put(copperca.getUuid(), trial);

        // Drag Copperca and every player in the temple to the middle.
        CoppercaLeash.recall(world, copperca);
        BlockBox area = CoppercaTempleRestore.getTempleArea(world, copperca).expand(2);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!CoppercaDisplays.isFighter(player) || !area.contains(player.getBlockPos())) {
                continue;
            }
            double angle = Math.atan2(player.getZ() - centre.z, player.getX() - centre.x);
            Vec3d to = new Vec3d(centre.x + Math.cos(angle) * PLAYER_RING, centre.y, centre.z + Math.sin(angle) * PLAYER_RING);
            trial.participants.add(player.getUuid());
            trial.drags.add(new Drag(player.getUuid(), player.getPos(), to));
        }
        CoppercaDisplays.playSound(world, centre, "minecraft:block.beacon.power_select", 1.0F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:item.trident.return", 1.0F, 0.6F);
    }

    // Every tick while his trial is running.
    public static void tick(ServerWorld world, LivingEntity copperca) {
        Trial trial = trials.get(copperca.getUuid());
        if (trial == null) {
            return;
        }
        trial.age++;
        trial.stageAge++;
        switch (trial.stage) {
            case DRAG -> tickDrag(world, copperca, trial);
            case RISE -> tickRise(world, copperca, trial);
            case RUN -> tickRun(world, copperca, trial);
            case SLAM -> tickSlam(world, copperca, trial);
        }
        if (trial.stage != Stage.DRAG && trial.stage != Stage.SLAM) {
            drawWall(world, trial);
            enforceWall(world, trial);
        }
        tickShots(world, copperca, trial);
    }

    static Optional<Trial> save(UUID id) {
        return Optional.ofNullable(trials.get(id));
    }

    // A saved trial: its rods in flight made again.
    static void load(ServerWorld world, UUID id, Trial trial) {
        trial.shots.forEach(shot -> shot.displayId = CoppercaDisplays.summonRod(world, shot.pos, shot.dir, ROD_TAG));
        trials.put(id, trial);
    }

    // He unloaded: his trial stays saved on him (hidden, if it hid him), its rods go.
    static void forget(ServerWorld world, UUID id) {
        Trial trial = trials.remove(id);
        if (trial != null) {
            discardShots(world, trial);
        }
    }

    // Server stopping: a hidden Copperca shows again as he loads (CoppercaHiddenGear).
    static void clearAll() {
        trials.clear();
    }

    public static void clear(ServerWorld world, UUID coppercaId) {
        Trial trial = trials.remove(coppercaId);
        if (trial == null) {
            return;
        }
        if (world.getEntity(coppercaId) instanceof LivingEntity copperca) {
            show(copperca, trial);
        }
        discardShots(world, trial);
    }

    // ---------- stages ----------

    private static void tickDrag(ServerWorld world, LivingEntity copperca, Trial trial) {
        double t = Math.min(1.0, trial.stageAge / (double) DRAG_TICKS);
        for (Drag drag : trial.drags) {
            if (!(world.getEntity(drag.playerId()) instanceof ServerPlayerEntity player) || !player.isAlive()) {
                continue;
            }
            Vec3d pos = drag.from().lerp(drag.to(), CoppercaDisplays.smooth(t)).add(0, Math.sin(Math.PI * t) * DRAG_ARC, 0);
            player.requestTeleport(pos.x, pos.y, pos.z);
            player.setVelocity(Vec3d.ZERO);
            player.onLanding();
            CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, pos.x, pos.y + 1.0, pos.z, 2, 0.1, 0.2, 0.1, 0.0);
        }
        if (trial.stageAge < DRAG_TICKS || CoppercaLeash.isReturning(copperca)) {
            return;
        }
        // Everyone is in: wall up.
        CoppercaDisplays.playSound(world, trial.centre, "minecraft:block.beacon.activate", 1.0F, 0.7F);
        CoppercaDisplays.playSound(world, trial.centre, "minecraft:block.copper_grate.place", 1.0F, 0.6F);
        if (trial.number == 3) {
            setStage(trial, Stage.RUN);
        } else {
            freeze(copperca, true);
            setStage(trial, Stage.RISE);
        }
    }

    private static void tickRise(ServerWorld world, LivingEntity copperca, Trial trial) {
        double r = Math.min(1.0, trial.stageAge / (double) RISE_TICKS);
        copperca.setPosition(trial.centre.x, trial.centre.y + RISE_HEIGHT * CoppercaDisplays.easeOut(r), trial.centre.z);
        copperca.setVelocity(Vec3d.ZERO);
        if (r >= 1.0) {
            hide(world, copperca, trial); // so he doesn't clip through low roofs while hovering
            setStage(trial, Stage.RUN);
        }
    }

    private static void tickRun(ServerWorld world, LivingEntity copperca, Trial trial) {
        if (trial.number == 3) {
            keepInside(copperca, trial); // fights on the ground but can't leave the wall
        } else {
            copperca.setPosition(trial.centre.x, trial.centre.y + RISE_HEIGHT, trial.centre.z);
            copperca.setVelocity(Vec3d.ZERO);
        }
        tickVolley(world, trial);
        tickSummon(world, copperca, trial);
        switch (trial.number) {
            case 1 -> runTrialOne(world, copperca, trial);
            case 2 -> runTrialTwo(world, copperca, trial);
            default -> runTrialThree(world, copperca, trial);
        }
    }

    private static void tickSlam(ServerWorld world, LivingEntity copperca, Trial trial) {
        double t = Math.min(1.0, trial.stageAge / (double) SLAM_TICKS);
        copperca.setPosition(trial.centre.x, trial.topY - (trial.topY - trial.centre.y) * t * t, trial.centre.z);
        copperca.setVelocity(Vec3d.ZERO);
        if (t < 1.0) {
            return;
        }
        freeze(copperca, false);
        copperca.onLanding();
        world.syncWorldEvent(2013, BlockPos.ofFloored(trial.centre).down(), 750);
        CoppercaDisplays.playSound(world, trial.centre, "minecraft:item.mace.smash_ground_heavy", 1.0F, 0.8F);
        CoppercaDisplays.playSound(world, trial.centre, "minecraft:item.mace.smash_ground_heavy", 1.0F, 0.9F);
        finish(world, copperca, trial);
    }

    // ---------- trial scripts ----------

    private static void runTrialOne(ServerWorld world, LivingEntity copperca, Trial trial) {
        if (trial.volley != null || !trial.shots.isEmpty()) {
            return;
        }
        if (trial.step >= TRIAL1_LINES.length) {
            if (++trial.endWait >= 20) {
                beginSlam(copperca, trial);
            }
            return;
        }
        if (--trial.gap > 0) {
            return;
        }
        startVolley(world, trial, TRIAL1_LINES[trial.step], TRIAL1_WARN[trial.step]);
        trial.step++;
        trial.gap = VOLLEY_GAP;
    }

    private static void runTrialTwo(ServerWorld world, LivingEntity copperca, Trial trial) {
        if (trial.step >= TRIAL2_SKELETONS.length) {
            if (trial.summon == null && ++trial.endWait >= 40) {
                beginSlam(copperca, trial);
            }
            return;
        }
        if (trial.stageAge >= 1 + trial.step * WAVE_GAP) {
            startSummon(world, copperca, trial, TRIAL2_SKELETONS[trial.step]);
            trial.step++;
        }
    }

    private static void runTrialThree(ServerWorld world, LivingEntity copperca, Trial trial) {
        if (trial.step >= TRIAL3_LINES.length) {
            if (trial.volley == null && trial.shots.isEmpty() && trial.summon == null && ++trial.endWait >= 40) {
                finish(world, copperca, trial);
            }
            return;
        }
        if (trial.stageAge >= 1 + trial.step * WAVE_GAP) {
            startVolley(world, trial, TRIAL3_LINES[trial.step], LINE_WARN);
            startSummon(world, copperca, trial, TRIAL3_SKELETONS[trial.step]);
            trial.step++;
        }
    }

    // ---------- lines + rods ----------

    private static void startVolley(ServerWorld world, Trial trial, int lineCount, int warn) {
        if (trial.volley != null) {
            fireVolley(world, trial);
        }
        Volley volley = new Volley(warn);
        for (int i = 0; i < lineCount; i++) {
            double angle = trial.rotation + i * (Math.PI / lineCount);
            Vec3d offset = new Vec3d(Math.cos(angle) * WALL_RADIUS, 0, Math.sin(angle) * WALL_RADIUS);
            volley.lines.add(new Vec3d[] {trial.centre.add(offset), trial.centre.subtract(offset)});
        }
        trial.volley = volley;
        trial.rotation += LINE_ROTATION;
        CoppercaDisplays.playSound(world, trial.centre, "minecraft:block.trial_spawner.about_to_spawn_item", 1.0F, 1.0F);
    }

    // White warning lines on the floor, then the rods fire.
    private static void tickVolley(ServerWorld world, Trial trial) {
        Volley volley = trial.volley;
        if (volley == null) {
            return;
        }
        volley.age++;
        if (volley.age % CoppercaDisplays.STATIC_FX_INTERVAL == 0) {
            for (Vec3d[] line : volley.lines) {
                CoppercaDisplays.line(world, CoppercaDisplays.WHITE_DUST, line[0].add(0, 0.15, 0), line[1].add(0, 0.15, 0), 0.5);
            }
        }
        if (volley.age >= volley.warn) {
            fireVolley(world, trial);
        }
    }

    private static void fireVolley(ServerWorld world, Trial trial) {
        Volley volley = trial.volley;
        trial.volley = null;
        if (volley == null) {
            return;
        }
        for (int i = 0; i < volley.lines.size(); i++) {
            Vec3d[] line = volley.lines.get(i);
            // Alternate directions so rods come from both sides.
            Vec3d from = line[i % 2].add(0, ROD_HEIGHT, 0);
            Vec3d to = line[1 - i % 2].add(0, ROD_HEIGHT, 0);
            Vec3d delta = to.subtract(from);
            trial.shots.add(new Shot(CoppercaDisplays.summonRod(world, from, delta, ROD_TAG), from, delta.normalize(), delta.length()));
            CoppercaDisplays.playSound(world, from, "minecraft:block.copper.place", 1.0F, 1.0F);
        }
    }

    private static void tickShots(ServerWorld world, LivingEntity copperca, Trial trial) {
        Iterator<Shot> iterator = trial.shots.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            double step = Math.min(ROD_SPEED, shot.length - shot.travelled);
            Vec3d next = shot.pos.add(shot.dir.multiply(step));
            CoppercaDisplays.line(world, CoppercaDisplays.COPPER_DUST, shot.pos, next, 0.3);
            // Hit players along the way.
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (!CoppercaDisplays.isFighter(player) || shot.hit.contains(player.getUuid()) || player.squaredDistanceTo(trial.centre) > 144
                        || distanceToSegment(player.getPos().add(0, 0.9, 0), shot.pos, next) > ROD_HIT_RADIUS) {
                    continue;
                }
                shot.hit.add(player.getUuid());
                player.damage(world, world.getDamageSources().mobAttack(copperca), ROD_DAMAGE);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, POISON_TICKS, POISON_LEVEL));
            }
            shot.pos = next;
            shot.travelled += step;
            CoppercaDisplays.move(world, shot.displayId, next);
            if (((int) (shot.travelled / ROD_SPEED)) % 3 == 0) {
                CoppercaDisplays.playSound(world, next, "minecraft:block.copper.place", 0.6F, 1.1F);
            }
            if (shot.travelled >= shot.length - 1.0E-3) {
                CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, next.x, next.y, next.z, 6, 0.1, 0.1, 0.1, 0.05);
                CoppercaDisplays.discard(world, shot.displayId);
                iterator.remove();
            }
        }
    }

    // ---------- skeleton summons ----------

    private static void startSummon(ServerWorld world, LivingEntity copperca, Trial trial, int count) {
        trial.summon = new Summon(CoppercaMinions.findSpots(world, trial.centre, count, SUMMON_RADIUS));
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:entity.evoker.prepare_attack", 1.0F, 0.9F);
    }

    private static void tickSummon(ServerWorld world, LivingEntity copperca, Trial trial) {
        Summon summon = trial.summon;
        if (summon == null) {
            return;
        }
        summon.age++;
        CoppercaMinions.castParticles(world, summon.spots, summon.age);
        if (summon.age < CAST_TICKS) {
            return;
        }
        trial.summon = null;
        for (Vec3d spot : summon.spots) {
            CoppercaMinions.spawnMinion(world, trial.centre, spot);
        }
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:entity.evoker.prepare_summon", 1.0F, 1.0F);
    }

    // ---------- wall ----------

    private static void drawWall(ServerWorld world, Trial trial) {
        if (trial.age % CoppercaDisplays.STATIC_FX_INTERVAL != 0) {
            return;
        }
        double fade = (Math.sin(trial.age * 0.05) + 1.0) / 2.0;
        DustParticleEffect colour = CoppercaDisplays.dust(CoppercaDisplays.lerpColor(WALL_BLUE, WALL_ORANGE, fade), 1.2F);
        double drift = (trial.age % 20) / 20.0 * ROW_HEIGHT; // rows drift up so the wall shimmers
        for (int c = 0; c < WALL_COLUMNS; c++) {
            double angle = c * (2 * Math.PI / WALL_COLUMNS);
            double x = trial.centre.x + Math.cos(angle) * WALL_RADIUS;
            double z = trial.centre.z + Math.sin(angle) * WALL_RADIUS;
            for (int r = 0; r < WALL_ROWS; r++) {
                CoppercaDisplays.particle(world, colour, x, trial.centre.y + WALL_BOTTOM + r * ROW_HEIGHT + drift, z);
            }
        }
    }

    // Solid wall, no knockback: players in the trial are held inside (at any height), others are held outside.
    private static void enforceWall(ServerWorld world, Trial trial) {
        long now = world.getServer().getTicks();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!CoppercaDisplays.isFighter(player)) {
                continue;
            }
            double dx = player.getX() - trial.centre.x;
            double dz = player.getZ() - trial.centre.z;
            double dist = Math.max(1.0E-3, Math.sqrt(dx * dx + dz * dz));
            double nx = dx / dist;
            double nz = dz / dist;
            if (trial.participants.contains(player.getUuid())) {
                if (dist > FAR_AWAY) {
                    trial.participants.remove(player.getUuid()); // died and respawned elsewhere: let them go
                } else if (dist > WALL_RADIUS + 1.5) { // got out somehow (ender pearl, chorus fruit): put back in
                    player.requestTeleport(trial.centre.x + nx * (WALL_RADIUS - 1.0), trial.centre.y, trial.centre.z + nz * (WALL_RADIUS - 1.0));
                } else if (dist > INSIDE_LIMIT + 0.05) {
                    block(world, trial, player, trial.centre.x + nx * INSIDE_LIMIT, trial.centre.z + nz * INSIDE_LIMIT, now);
                }
            } else {
                double dy = player.getY() - trial.centre.y;
                if (dy >= WALL_BOTTOM - 2 && dy <= WALL_TOP + 2 && dist < OUTSIDE_LIMIT - 0.05) {
                    block(world, trial, player, trial.centre.x + nx * OUTSIDE_LIMIT, trial.centre.z + nz * OUTSIDE_LIMIT, now);
                }
            }
        }
    }

    // Stops the player at the wall: sideways speed cut to zero, falling/jumping and camera untouched.
    private static void block(ServerWorld world, Trial trial, ServerPlayerEntity player, double x, double z, long now) {
        player.networkHandler.requestTeleport(new PlayerPosition(new Vec3d(x, player.getY(), z), Vec3d.ZERO, 0.0F, 0.0F), WALL_FLAGS);
        Long last = trial.lastPushSound.get(player.getUuid());
        if (last != null && now - last < 10) {
            return;
        }
        trial.lastPushSound.put(player.getUuid(), now);
        CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, x, player.getY() + 1.0, z, 10, 0.2, 0.4, 0.2, 0.1);
        CoppercaDisplays.playSound(world, player.getPos(), "minecraft:block.copper_bulb.turn_on", 1.0F, 1.6F);
    }

    // ---------- helpers ----------

    private static void setStage(Trial trial, Stage stage) {
        trial.stage = stage;
        trial.stageAge = 0;
    }

    private static void beginSlam(LivingEntity copperca, Trial trial) {
        show(copperca, trial);
        trial.topY = copperca.getY();
        setStage(trial, Stage.SLAM);
    }

    private static void finish(ServerWorld world, LivingEntity copperca, Trial trial) {
        discardShots(world, trial);
        trials.remove(copperca.getUuid());
        CoppercaDisplays.playSound(world, trial.centre, "minecraft:block.beacon.deactivate", 1.0F, 0.8F);
    }

    private static void discardShots(ServerWorld world, Trial trial) {
        for (Shot shot : trial.shots) {
            CoppercaDisplays.discard(world, shot.displayId);
        }
    }

    // Makes him, his gear and his name invisible.
    private static void hide(ServerWorld world, LivingEntity copperca, Trial trial) {
        if (trial.hidden) {
            return;
        }
        trial.hidden = true;
        Map<EquipmentSlot, ItemStack> gear = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = copperca.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                gear.put(slot, stack.copy());
                copperca.equipStack(slot, ItemStack.EMPTY);
            }
        }
        CoppercaHiddenGear.save(copperca, gear, copperca.isCustomNameVisible()); // saved on him: survives leaving mid-trial
        // The effect keeps him hidden; the invisible flag alone is reset whenever his effects change.
        copperca.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 1000000, 0, false, false));
        copperca.setInvisible(true);
        copperca.setCustomNameVisible(false);
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, copperca.getX(), copperca.getY() + 1.0, copperca.getZ(), 30, 0.4, 0.8, 0.4, 0.1);
    }

    // Brings him back exactly as he was.
    private static void show(LivingEntity copperca, Trial trial) {
        if (!trial.hidden) {
            return;
        }
        trial.hidden = false;
        CoppercaHiddenGear.restore(copperca);
    }

    private static void freeze(LivingEntity copperca, boolean frozen) {
        copperca.setNoGravity(frozen);
        copperca.setVelocity(Vec3d.ZERO);
        if (frozen) {
            copperca.clearActiveItem();
        }
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(frozen);
        }
    }

    private static void keepInside(LivingEntity copperca, Trial trial) {
        double dx = copperca.getX() - trial.centre.x;
        double dz = copperca.getZ() - trial.centre.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        double max = WALL_RADIUS - 1.0;
        if (dist > max) {
            copperca.setPosition(trial.centre.x + dx / dist * max, copperca.getY(), trial.centre.z + dz / dist * max);
        }
    }

    private static double distanceToSegment(Vec3d point, Vec3d a, Vec3d b) {
        Vec3d ab = b.subtract(a);
        double lengthSq = ab.lengthSquared();
        if (lengthSq < 1.0E-6) {
            return point.distanceTo(a);
        }
        double t = Math.max(0.0, Math.min(1.0, point.subtract(a).dotProduct(ab) / lengthSq));
        return point.distanceTo(a.add(ab.multiply(t)));
    }
}
