package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.BossSummons;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossScaling;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.util.Uuids;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.mob.MagmaCubeEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Nether cage piglin brutes (tags porky, piggy, pigspeare, pigticus). Stats + bars: StructureBosses; lock: NetherCageLock;
// attacks: PiglinFireBlast, PiglinAxes, PorkyLasers, PorkySweep, PiggyGrab, PigspeareDash, PigspeareTrail, PigticusRipple, PigticusPiglins; blazes: NetherCageBlazes. They wait (no AI, can't be hurt) on their perches; once a survival player
// is inside the cage they drop one by one (Porky, Piggy, Pigspeare, Pigticus) by breaking the block under them, landing with a fire blast.
// Only the one fighting can be hurt and it can't leave the cage. Nobody inside for 1s: reset (survivors back on their perches, full HP).
// Saved: the cage's fight (CAGE_FIGHT, on every piglin of it) and the fighting piglin's (FIGHT: timers, attacks under way, Pigticus's piglins).
// Its players left the game (or it was just loaded): paused, the piglin out and Pigticus's piglins frozen, until a player is inside again.
public class NetherCageBosses {

    public static final String PORKY_TAG = "porky", PIGGY_TAG = "piggy", PIGSPEARE_TAG = "pigspeare", PIGTICUS_TAG = "pigticus";
    private static final List<String> ORDER = List.of(PORKY_TAG, PIGGY_TAG, PIGSPEARE_TAG, PIGTICUS_TAG); // fight order
    public static final RegistryKey<Structure> CAGE = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/nether_cage"));
    private static final int INSET = 3;          // the cage's inside starts this far in from the structure's edge
    private static final int INSIDE_HEIGHT = 12; // above the floor (the open dome top is outside)
    private static final int START_DELAY = 20, NEXT_DELAY = 60; // before the first drop / between a death and the next drop
    private static final int LEAVE_GRACE = 20;   // nobody inside this long = reset
    private static final double MUSIC_RANGE = 45, MUSIC_KEEP_RANGE = 128; // Pigstep on / playing silently
    private static final double FIELD_PUSH = 0.6;
    private static final Identifier PIGTICUS_AXE = Structuresexpanded.id("pigticus_axe"); // item model he holds while fighting

    private static final int FIRST_ATTACK = 60, ATTACK_INTERVAL = 100, PIGGY_INTERVAL = 140; // 5s (Piggy 7s)
    private static final int FIRST_SLAM = 140, SLAM_INTERVAL = 200, VOLLEY = 3, AXE_GAP = 8;  // Pigticus
    private static final int SLAM_WARNING = 50; // the fire ring closes round Pigticus this long before his flame explosion
    private static final int FIRST_LASERS = 100, LASER_INTERVAL = 160, FIRST_SWEEP = 80, SWEEP_INTERVAL = 120; // Porky: 8s / 6s
    private static final int FIRST_GRAB = 160, GRAB_INTERVAL = 240;     // Piggy: 12s
    private static final int FIRST_RIPPLE = 100, RIPPLE_INTERVAL = 160; // Pigticus: 8s
    private static final int PIGLIN_INTERVAL = 200;                     // Pigticus: two piglins every 10s

    // Where it waits and the block it stands on (put back when it returns). Saved on the piglin.
    private record Perch(BlockPos pos, BlockState floor) {
        static final Codec<Perch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Perch::pos),
                BlockState.CODEC.fieldOf("floor").forGetter(Perch::floor)
        ).apply(instance, Perch::new));
    }

    private static final AttachmentType<Perch> PERCH = AttachmentRegistry.createPersistent(Structuresexpanded.id("nether_cage_perch"), Perch.CODEC);

    private record Key(ServerWorld world, BlockBox box) {
    }

    // A cage's fight: one object attached to all its piglins, so whichever loads first brings it back; a piglin loading with a newer copy
    // (it was saved later: its neighbours unloaded earlier) replaces it while the fight can't have moved on (paused or off).
    private static final class CageFight {
        static final Codec<CageFight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("active").forGetter(c -> c.active),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("current").forGetter(c -> Optional.ofNullable(c.current)),
                Codec.BOOL.fieldOf("shooting").forGetter(c -> c.shooting),
                Codec.INT.fieldOf("start_at").forGetter(c -> c.startAt),
                Codec.INT.fieldOf("delay").forGetter(c -> c.delay),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("fighters").forGetter(c -> c.fighters),
                Codec.LONG.optionalFieldOf("stamp", 0L).forGetter(c -> c.stamp)
        ).apply(instance, (active, current, shooting, startAt, delay, fighters, stamp) -> {
            CageFight c = new CageFight();
            c.active = active;
            c.current = current.orElse(null);
            c.shooting = shooting;
            c.startAt = startAt;
            c.delay = delay;
            c.fighters = fighters;
            c.stamp = stamp;
            return c;
        }));

        boolean active;
        @Nullable UUID current; // the one out fighting
        boolean shooting;       // a piglin fell: the blazes shoot until the next one drops
        int startAt;            // index in ORDER the next fight starts from (bossphase command), the ones before come last
        int delay;
        List<UUID> fighters = List.of(); // the players inside, last time someone was
        long stamp;             // world time it last moved on (fight ticking, started, reset): the newest copy wins

        void copy(CageFight other) {
            active = other.active;
            current = other.current;
            shooting = other.shooting;
            startAt = other.startAt;
            delay = other.delay;
            fighters = other.fighters;
            stamp = other.stamp;
        }
    }

    private static final AttachmentType<CageFight> CAGE_FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("nether_cage_fight"), CageFight.CODEC);

    private static final class Cage {
        final ServerWorld world;
        final BlockBox box;
        final Box inside;
        final Map<UUID, Perch> members = new HashMap<>(); // living, loaded piglins
        final CageFight state;
        boolean paused; // its players left the game, or it was just loaded
        int empty;

        Cage(ServerWorld world, BlockBox box, @Nullable CageFight saved) {
            this.world = world;
            this.box = box;
            this.inside = new Box(box.getMinX() + INSET, box.getMinY(), box.getMinZ() + INSET,
                    box.getMaxX() + 1 - INSET, box.getMinY() + INSIDE_HEIGHT, box.getMaxZ() + 1 - INSET);
            this.state = saved != null ? saved : new CageFight();
            this.paused = state.active;
        }
    }

    // Ticks until each attack of the piglin that's fighting, and its attacks under way. Kept on the piglin (FIGHT), so it is saved with it.
    static final class Fight {
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream).fieldOf("timers").forGetter(f -> new int[] {f.falling ? 1 : 0, f.air, f.attack,
                        f.slam, f.lasers, f.sweep, f.grab, f.ripple, f.piglins, f.axes, f.axeDelay, f.windup}),
                PiggyGrab.Grab.CODEC.optionalFieldOf("grabbing").forGetter(f -> Optional.ofNullable(f.grabbing)),
                PigspeareDash.Dash.CODEC.optionalFieldOf("dashing").forGetter(f -> Optional.ofNullable(f.dashing)),
                PorkyLasers.Lasers.CODEC.optionalFieldOf("beams").forGetter(f -> Optional.ofNullable(f.beams)),
                PigticusRipple.Ripple.CODEC.optionalFieldOf("wave").forGetter(f -> Optional.ofNullable(f.wave)),
                PigspeareTrail.Ember.CODEC.listOf().fieldOf("embers").forGetter(f -> List.copyOf(f.embers)),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("summoned").forGetter(f -> f.summoned)
        ).apply(instance, (timers, grabbing, dashing, beams, wave, embers, summoned) -> {
            Fight f = new Fight(false);
            if (timers.length == 12) {
                f.falling = timers[0] == 1;
                f.air = timers[1];
                f.attack = timers[2];
                f.slam = timers[3];
                f.lasers = timers[4];
                f.sweep = timers[5];
                f.grab = timers[6];
                f.ripple = timers[7];
                f.piglins = timers[8];
                f.axes = timers[9];
                f.axeDelay = timers[10];
                f.windup = timers[11];
            }
            f.grabbing = grabbing.orElse(null);
            f.dashing = dashing.orElse(null);
            f.beams = beams.orElse(null);
            f.wave = wave.orElse(null);
            f.embers.addAll(embers);
            f.summoned.addAll(summoned);
            return f;
        }));

        boolean falling;
        int air;
        int attack = FIRST_ATTACK;
        int slam = FIRST_SLAM;
        int lasers = FIRST_LASERS, sweep = FIRST_SWEEP, grab = FIRST_GRAB, ripple = FIRST_RIPPLE, piglins = PIGLIN_INTERVAL;
        int axes;
        int axeDelay;
        int windup; // PorkySweep
        @Nullable PiggyGrab.Grab grabbing;
        @Nullable PigspeareDash.Dash dashing;
        @Nullable PorkyLasers.Lasers beams;
        @Nullable PigticusRipple.Ripple wave;
        final ArrayDeque<PigspeareTrail.Ember> embers = new ArrayDeque<>();
        final List<UUID> summoned = new ArrayList<>(); // PigticusPiglins

        Fight(boolean falling) {
            this.falling = falling;
        }
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("nether_cage_piglin_fight"), Fight.CODEC);

    private static final Map<Key, Cage> CAGES = new HashMap<>();
    private static final Map<UUID, Cage> CAGE_OF = new HashMap<>();
    private static final Set<UUID> NO_CAGE = new HashSet<>(); // summoned elsewhere: a normal structure boss (attacks while engaged)

    // Debug overlay: the fighting piglin's attacks.
    public static String timers(MobEntity piglin) {
        Fight fight = piglin.getAttached(FIGHT);
        if (fight == null || fight.falling) {
            return "";
        }
        boolean porky = piglin.getCommandTags().contains(PORKY_TAG), pigticus = piglin.getCommandTags().contains(PIGTICUS_TAG);
        return BossTimers.of("attack", fight.attack, "lasers", BossTimers.when(porky, fight.lasers), "sweep", BossTimers.when(porky, fight.sweep),
                "grab", BossTimers.when(piglin.getCommandTags().contains(PIGGY_TAG), fight.grab),
                "slam", BossTimers.when(pigticus, fight.slam), "ripple", BossTimers.when(pigticus, fight.ripple), "piglins", BossTimers.when(pigticus, fight.piglins));
    }

    // Its target if that is a player in the fight within range, else the nearest such player.
    @Nullable
    static ServerPlayerEntity target(MobEntity piglin, ServerWorld world, double range) {
        return piglin.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player) && player.squaredDistanceTo(piglin) <= range * range
                ? player : StructureBosses.nearestFighter(world, piglin.getPos(), range);
    }

    // Its fight is over or it fell: its attacks under way end, Pigticus's piglins vanish.
    private static void end(ServerWorld world, MobEntity piglin) {
        Fight fight = piglin.removeAttached(FIGHT);
        if (fight != null) {
            PigticusPiglins.stop(world, fight);
        }
    }

    public static void register() {
        NetherCageLock.register();
        PiglinAxes.register();
        for (StructureBosses.Spec spec : List.of(StructureBosses.PORKY, StructureBosses.PIGGY, StructureBosses.PIGSPEARE, StructureBosses.PIGTICUS)) {
            BossSaves.save(spec, entity -> entity.getCommandTags().contains(PigticusPiglins.TAG), piglin -> {
            }); // summoned outside a cage: a normal saved boss fight
        }
    }

    public static void clear() {
        CAGES.clear();
        CAGE_OF.clear();
        NO_CAGE.clear();
    }

    public static boolean isPiglin(StructureBosses.Spec spec) {
        return ORDER.contains(spec.tag());
    }

    // Belongs to a cage: StructureBosses leaves its fight (engagement) to the cage.
    public static boolean inCage(MobEntity piglin) {
        return CAGE_OF.containsKey(piglin.getUuid()) || piglin.hasAttached(PERCH);
    }

    // On its perch waiting for its turn: can't be hurt at all (LivingEntityMixin).
    public static boolean isWaiting(LivingEntity entity) {
        Cage cage = CAGE_OF.get(entity.getUuid());
        return cage != null && !entity.getUuid().equals(cage.state.current);
    }

    // Attacks + boss bar: the cage's current fighter, or an engaged piglin outside a cage.
    public static boolean isFighting(MobEntity piglin, boolean engaged) {
        Cage cage = CAGE_OF.get(piglin.getUuid());
        return cage != null ? piglin.getUuid().equals(cage.state.current) : engaged;
    }

    // In (or within margin of) a cage whose piglins aren't all dead.
    public static boolean isLocked(World world, BlockPos pos, int margin) {
        for (Cage cage : CAGES.values()) {
            if (cage.world == world && cage.box.expand(margin).contains(pos)) {
                return true;
            }
        }
        return false;
    }

    // The block a living cage piglin stands on (or stood on) at its perch.
    static boolean isPerchFloor(World world, BlockPos pos) {
        for (Cage cage : CAGES.values()) {
            if (cage.world == world && cage.box.contains(pos) && cage.members.values().stream().anyMatch(perch -> perch.pos().down().equals(pos))) {
                return true;
            }
        }
        return false;
    }

    // Pigstep for this player (CoppercaMusicPayload state): ON near a cage fight, SILENT a bit further out.
    public static int musicFor(ServerPlayerEntity player) {
        int state = CoppercaMusicPayload.OFF;
        for (Cage cage : CAGES.values()) {
            if (!cage.state.active || cage.paused || cage.world != player.getWorld()) {
                continue;
            }
            double distance = player.getPos().distanceTo(cage.inside.getCenter());
            if (distance <= MUSIC_RANGE) {
                return CoppercaMusicPayload.ON;
            }
            if (distance <= MUSIC_KEEP_RANGE) {
                state = CoppercaMusicPayload.SILENT;
            }
        }
        return state;
    }

    // Every tick from StructureBosses for each living piglin.
    public static void tick(MobEntity piglin, ServerWorld world, boolean engaged, String who) {
        Cage cage = cageOf(piglin, world);
        if (!isFighting(piglin, engaged)) {
            end(world, piglin);
            return;
        }
        if (cage != null && cage.paused) {
            return; // frozen until a player is inside again
        }
        Fight fight = piglin.getAttached(FIGHT);
        if (fight == null) {
            fight = new Fight(cage != null);
            piglin.setAttached(FIGHT, fight);
        }
        if (who.equals(PIGTICUS_TAG) && !PIGTICUS_AXE.equals(piglin.getMainHandStack().get(DataComponentTypes.ITEM_MODEL))) {
            ItemStack axe = new ItemStack(Items.GOLDEN_AXE);
            axe.set(DataComponentTypes.ITEM_MODEL, PIGTICUS_AXE);
            piglin.equipStack(EquipmentSlot.MAINHAND, axe);
            piglin.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0); // his real axe comes from StructureBossDrops
        }
        if (cage != null) {
            forceField(piglin, world, cage);
        }
        if (fight.falling) {
            if (++fight.air > 3 && piglin.isOnGround() || fight.air > 60) { // landed (or stuck)
                fight.falling = false;
                PiglinFireBlast.landing(piglin, world);
            }
            return;
        }
        attack(piglin, world, fight, who, cage == null ? null : cage.inside);
    }

    private static void attack(MobEntity piglin, ServerWorld world, Fight fight, String who, @Nullable Box inside) {
        switch (who) {
            case PORKY_TAG -> {
                PorkyLasers.tick(piglin, world, fight);
                PorkySweep.tick(piglin, world, fight);
                if (--fight.lasers <= 0) {
                    PorkyLasers.start(piglin, world, fight);
                    fight.lasers = LASER_INTERVAL;
                }
                if (--fight.sweep <= 0) {
                    PorkySweep.start(piglin, world, fight);
                    fight.sweep = SWEEP_INTERVAL;
                }
            }
            case PIGGY_TAG -> {
                PiggyGrab.tick(piglin, world, inside, fight);
                if (--fight.grab <= 0) {
                    PiggyGrab.start(piglin, world, fight);
                    fight.grab = GRAB_INTERVAL;
                }
            }
            case PIGSPEARE_TAG -> {
                PigspeareDash.tick(piglin, world, fight);
                PigspeareTrail.tick(piglin, world, fight);
            }
            default -> {
                PigticusRipple.tick(piglin, world, fight);
                if (--fight.ripple <= 0) {
                    PigticusRipple.start(piglin, world, fight);
                    fight.ripple = RIPPLE_INTERVAL;
                }
                if (--fight.piglins <= 0) {
                    PigticusPiglins.spawn(piglin, world, fight);
                    fight.piglins = PIGLIN_INTERVAL;
                }
                if (fight.slam <= SLAM_WARNING) {
                    PiglinFireBlast.warning(piglin, world, 1 - fight.slam / (double) SLAM_WARNING);
                }
            }
        }
        if (fight.axes > 0 && --fight.axeDelay <= 0) {
            PiglinAxes.throwAxe(piglin, world, false);
            fight.axes--;
            fight.axeDelay = AXE_GAP;
        }
        if (who.equals(PIGTICUS_TAG) && --fight.slam <= 0) {
            PiglinFireBlast.flameExplosion(piglin, world);
            fight.slam = SLAM_INTERVAL;
        }
        if (--fight.attack > 0) {
            return;
        }
        switch (who) {
            case PORKY_TAG -> PiglinFireBlast.flameBlast(piglin, world);
            case PIGGY_TAG -> PiglinAxes.throwAxe(piglin, world, true);
            case PIGSPEARE_TAG -> PigspeareDash.start(piglin, world, fight);
            default -> fight.axes = VOLLEY;
        }
        fight.attack = who.equals(PIGGY_TAG) ? PIGGY_INTERVAL : ATTACK_INTERVAL;
    }

    // Finds (once) the cage this piglin belongs to and saves its perch the first time.
    @Nullable
    private static Cage cageOf(MobEntity piglin, ServerWorld world) {
        UUID id = piglin.getUuid();
        Cage cage = CAGE_OF.get(id);
        if (cage != null || NO_CAGE.contains(id)) {
            return cage;
        }
        Perch perch = piglin.getAttached(PERCH);
        BlockPos at = perch != null ? perch.pos() : piglin.getBlockPos();
        StructureStart start = BossSummons.standalone(piglin) ? StructureStart.DEFAULT // summoned: no cage, even inside one
                : world.getStructureAccessor().getStructureContaining(at, entry -> entry.matchesKey(CAGE));
        if (!start.hasChildren()) {
            NO_CAGE.add(id);
            return null;
        }
        if (perch == null) {
            perch = new Perch(at, world.getBlockState(at.down()));
            piglin.setAttached(PERCH, perch);
        }
        // the pieces' own box: start.getBoundingBox() is padded 12 blocks for terrain adaptation (beard_box)
        BlockBox box = BlockBox.encompass(start.getChildren().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow();
        CageFight saved = piglin.getAttached(CAGE_FIGHT);
        cage = CAGES.computeIfAbsent(new Key(world, box), key -> new Cage(world, key.box(), saved));
        if (saved != null && saved != cage.state && saved.stamp > cage.state.stamp && (cage.paused || !cage.state.active)) {
            if (cage.state.current != null) {
                BossSaves.hold(cage.state.current, false);
            }
            cage.state.copy(saved);
            cage.paused = cage.state.active;
            if (cage.paused) {
                freeze(world, cage, true);
            }
        }
        piglin.setAttached(CAGE_FIGHT, cage.state);
        cage.members.put(id, perch);
        CAGE_OF.put(id, cage);
        if (id.equals(cage.state.current)) { // saved frozen: it moves again if the cage went on before it loaded
            piglin.setAiDisabled(cage.paused);
            BossSaves.hold(id, cage.paused); // its throws wait
        }
        return cage;
    }

    // Every tick per world: start, next piglin, reset and end of each cage fight.
    public static void tickWorld(ServerWorld world) {
        Iterator<Cage> it = CAGES.values().iterator();
        while (it.hasNext()) {
            Cage cage = it.next();
            if (cage.world != world) {
                continue;
            }
            CageFight state = cage.state;
            List<ServerPlayerEntity> inside = world.getPlayers(player -> CoppercaDisplays.isFighter(player) && cage.inside.contains(player.getPos()));
            Set<UUID> died = new HashSet<>();
            cage.members.keySet().removeIf(id -> {
                Entity piglin = world.getEntity(id);
                boolean dead = piglin == null ? !inside.isEmpty() : !piglin.isAlive(); // gone with players inside: discarded; else unloaded with its chunk
                if (dead) {
                    died.add(id);
                }
                if (dead || piglin == null) {
                    CAGE_OF.remove(id);
                }
                return dead || piglin == null;
            });
            if (state.current != null && died.contains(state.current)) {
                BossSaves.hold(state.current, false);
                if (world.getEntity(state.current) instanceof MobEntity piglin) {
                    end(world, piglin);
                }
                state.current = null; // fell: the next one drops after a pause
                state.shooting = true;
                state.delay = NEXT_DELAY;
            }
            if (cage.members.isEmpty()) {
                if (state.active && !died.isEmpty()) { // the last one died (not unloaded)
                    CoppercaDisplays.playSound(world, cage.inside.getCenter(), "minecraft:block.vault.open_shutter", 2F, 0.8F); // chests unlocked
                    killTheRest(world, cage);
                }
                if (state.current != null) {
                    BossSaves.hold(state.current, false); // unloaded: held again if it loads paused
                }
                it.remove();
                continue;
            }
            if (!state.active) {
                perchAll(world, cage);
                if (world.getTime() % 40 == 0) {
                    NetherCageBlazes.wake(world, cage.inside); // also after a fight was reset
                }
                if (!inside.isEmpty()) {
                    state.active = true;
                    state.stamp = world.getTime();
                    state.delay = START_DELAY;
                    state.fighters = inside.stream().map(Entity::getUuid).toList();
                    cage.empty = 0;
                    world.getEntitiesByClass(MagmaCubeEntity.class, Box.from(cage.box), LivingEntity::isAlive).forEach(cube -> cube.kill(world));
                }
            } else if (cage.paused) {
                cage.paused = inside.isEmpty();
                freeze(world, cage, cage.paused); // again while paused: Pigticus's piglins may load after the cage
                cage.empty = 0;
            } else if (inside.isEmpty()) {
                if (state.fighters.stream().anyMatch(id -> world.getServer().getPlayerManager().getPlayer(id) == null)) {
                    cage.paused = true; // a player in it left the game: the fight waits
                    freeze(world, cage, true);
                } else {
                    calmArena(world, cage);
                    if (++cage.empty >= LEAVE_GRACE) {
                        reset(cage);
                    }
                }
            } else {
                state.fighters = inside.stream().map(Entity::getUuid).toList();
                state.stamp = world.getTime();
                calmArena(world, cage);
                cage.empty = 0;
                if (world.getTime() % 20 == 0) { // Pigticus's piglins loaded (frozen) after it went on
                    world.getEntitiesByClass(PiglinEntity.class, Box.from(cage.box), helper -> helper.isAiDisabled() && helper.getCommandTags().contains(PigticusPiglins.TAG))
                            .forEach(helper -> {
                                helper.setAiDisabled(false);
                                helper.removeCommandTag(BossSaves.PAUSED_TAG);
                            });
                }
                if (state.current == null && --state.delay <= 0) {
                    release(world, cage);
                }
            }
        }
    }

    // A paused fight's piglin out and Pigticus's piglins stand still (no AI) until it goes on; its throws wait (BossSaves.hold), and
    // helpers still frozen when they load after the fight is over are let go (BossSaves, PAUSED_TAG).
    private static void freeze(ServerWorld world, Cage cage, boolean frozen) {
        if (cage.state.current != null) {
            BossSaves.hold(cage.state.current, frozen);
            if (world.getEntity(cage.state.current) instanceof MobEntity piglin) {
                piglin.setAiDisabled(frozen);
            }
        }
        world.getEntitiesByClass(PiglinEntity.class, Box.from(cage.box), helper -> helper.getCommandTags().contains(PigticusPiglins.TAG))
                .forEach(helper -> {
                    helper.setAiDisabled(frozen);
                    if (frozen) {
                        helper.addCommandTag(BossSaves.PAUSED_TAG);
                    } else {
                        helper.removeCommandTag(BossSaves.PAUSED_TAG);
                    }
                });
    }

    // During a fight: magma cubes (spawner, splits) vanish, and the blazes inside the cage are silent and only shoot between two piglins.
    private static void calmArena(ServerWorld world, Cage cage) {
        world.getEntitiesByClass(MagmaCubeEntity.class, Box.from(cage.box), LivingEntity::isAlive).forEach(MagmaCubeEntity::discard);
        NetherCageBlazes.tick(world, cage.inside, cage.state.shooting && cage.state.current == null);
    }

    // /structuresexpanded bossphase: the fight stops and the next one starts from this piglin. False if it isn't in a cage.
    public static boolean startFrom(MobEntity piglin, int index) {
        Cage cage = CAGE_OF.get(piglin.getUuid());
        if (cage == null) {
            return false;
        }
        reset(cage);
        cage.state.startAt = index;
        return true;
    }

    // Victory: every other mob in the outpost dies too (players' tamed pets are spared).
    private static void killTheRest(ServerWorld world, Cage cage) {
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, Box.from(cage.box), mob -> mob.isAlive() && !BossSummons.standalone(mob)
                && !(mob instanceof Tameable pet && pet.getOwnerReference() != null))) {
            CoppercaDisplays.particle(world, ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getBodyY(0.5), mob.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
            mob.kill(world);
        }
    }

    // Everyone left: the fight is off and every survivor heals (the one out goes back to its perch next tick).
    private static void reset(Cage cage) {
        if (cage.paused) {
            freeze(cage.world, cage, false);
        }
        cage.paused = false;
        cage.state.active = false;
        cage.state.shooting = false;
        cage.state.stamp = cage.world.getTime();
        if (cage.state.current != null) {
            if (cage.world.getEntity(cage.state.current) instanceof MobEntity piglin) {
                end(cage.world, piglin);
            }
            cage.state.current = null;
        }
        for (UUID id : cage.members.keySet()) {
            if (cage.world.getEntity(id) instanceof MobEntity piglin) {
                piglin.setHealth(piglin.getMaxHealth());
            }
        }
    }

    // Out of a fight every piglin waits on its perch (also after a restart mid-fight).
    private static void perchAll(ServerWorld world, Cage cage) {
        cage.members.forEach((id, perch) -> {
            if (world.getEntity(id) instanceof MobEntity piglin
                    && (!piglin.isAiDisabled() || piglin.squaredDistanceTo(Vec3d.ofBottomCenter(perch.pos())) > 0.5)) {
                returnToPerch(world, piglin, perch);
            }
        });
    }

    private static void returnToPerch(ServerWorld world, MobEntity piglin, Perch perch) {
        BlockPos floor = perch.pos().down();
        if (world.getBlockState(floor).isAir()) {
            world.setBlockState(floor, perch.floor());
        }
        CoppercaDisplays.particle(world, ParticleTypes.POOF, piglin.getX(), piglin.getBodyY(0.5), piglin.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        piglin.setAiDisabled(true);
        piglin.setTarget(null);
        piglin.getBrain().forget(MemoryModuleType.ATTACK_TARGET);
        piglin.getBrain().forget(MemoryModuleType.ANGRY_AT);
        piglin.setVelocity(Vec3d.ZERO);
        Vec3d spot = Vec3d.ofBottomCenter(perch.pos());
        piglin.refreshPositionAndAngles(spot.x, spot.y, spot.z, piglin.getYaw(), 0);
        piglin.setHealth(piglin.getMaxHealth());
    }

    // The next piglin in order breaks the block under it and drops into the cage.
    private static void release(ServerWorld world, Cage cage) {
        for (String tag : ORDER.subList(cage.state.startAt, ORDER.size())) {
            for (Map.Entry<UUID, Perch> member : cage.members.entrySet()) {
                if (world.getEntity(member.getKey()) instanceof MobEntity piglin && piglin.getCommandTags().contains(tag)) {
                    cage.state.current = piglin.getUuid();
                    cage.state.shooting = false;
                    piglin.setAttached(FIGHT, new Fight(true));
                    BossScaling.onFightStart(piglin, world.getServer());
                    piglin.setAiDisabled(false);
                    BlockPos floor = member.getValue().pos().down();
                    if (!world.getBlockState(floor).isAir()) {
                        world.breakBlock(floor, false);
                    }
                    CoppercaDisplays.playSound(world, piglin.getPos(), "minecraft:entity.piglin_brute.angry", 2F, 0.8F);
                    ServerPlayerEntity target = StructureBosses.nearestFighter(world, piglin.getPos(), StructureBosses.FIGHT_RANGE);
                    if (target != null) {
                        piglin.getBrain().remember(MemoryModuleType.ATTACK_TARGET, target);
                    }
                    return;
                }
            }
        }
        if (cage.state.startAt > 0) { // the rest were skipped
            cage.state.startAt = 0;
            release(world, cage);
        }
    }

    // The fighting piglin can't leave the cage: an invisible wall pushes it back in.
    private static void forceField(MobEntity piglin, ServerWorld world, Cage cage) {
        Box inside = cage.inside;
        Vec3d pos = piglin.getPos();
        if (inside.contains(pos)) {
            return;
        }
        double x = MathHelper.clamp(pos.x, inside.minX + 0.5, inside.maxX - 0.5);
        double y = MathHelper.clamp(pos.y, inside.minY, inside.maxY - 2);
        double z = MathHelper.clamp(pos.z, inside.minZ + 0.5, inside.maxZ - 0.5);
        Vec3d centre = inside.getCenter();
        Vec3d in = new Vec3d(centre.x - x, 0, centre.z - z).normalize();
        piglin.setPosition(x, y, z);
        piglin.setVelocity(in.x * FIELD_PUSH, 0.25, in.z * FIELD_PUSH);
        piglin.velocityModified = true;
        CoppercaDisplays.particle(world, ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 1, pos.z, 12, 0.4, 0.8, 0.4, 0.05);
        if (world.getTime() % 10 == 0) {
            CoppercaDisplays.playSound(world, pos, "minecraft:block.respawn_anchor.deplete", 1F, 1.4F);
        }
    }
}
