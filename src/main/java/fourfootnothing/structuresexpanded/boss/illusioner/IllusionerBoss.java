package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.SavedList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossScaling;
import fourfootnothing.structuresexpanded.boss.BossSnow;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilDeath;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceBeams;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceRain;
import fourfootnothing.structuresexpanded.boss.pupil.PupilPull;
import fourfootnothing.structuresexpanded.boss.pupil.PupilSnowballs;
import fourfootnothing.structuresexpanded.boss.pupil.PupilSnowfall;
import fourfootnothing.structuresexpanded.boss.pupil.PupilTriggerRing;
import fourfootnothing.structuresexpanded.boss.pupil.PupilWaterPillars;
import fourfootnothing.structuresexpanded.mixin.entity.SpellcastingIllagerAccessor;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.IllusionerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SpellcastingIllagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// The Illusioner (illusioner, tag the_illusioner, the dark oak room at the top of the ice spire). Stats + bar: StructureBosses (1000 HP);
// loot: StructureBossDrops, dropped out of a blue ice cube (PupilDeath). It waits without moving until a survival player walks into
// its room; the spire gives Mining Fatigue while it lives. Then the spire's tip blows apart (IllusionerSpireTop), an ice circle (radius
// 44) spreads over the room's floor and round it, cut into ten slices by blue lines, and an ice blast throws everyone out. Leaving the
// circle: a giant ice hand slams them back in (PupilIceHand); players coming close to the spire mid-fight are brought in, and hear the
// Pupil's warning chime before that (PupilTriggerRing). Only melee hurts it (Fire Aspect 1.3x); projectiles are caught in ice and
// smashed (IllusionerWard). Each phase is a fifth of its health; between phases the fight stops while it changes (IllusionerShift).
// 1: vanilla tricks, tiny ice spikes for arrows (IllusionerIcicles), 10 ice spikes every 15s (PupilWaterPillars), freezing swirls.
// 2: + 2 scout evokers (IllusionerMinions), 10 giant ice cubes join an orbit round the arena one by one, then slam in (IllusionerGiantCubes),
//    a line of ice blocks spinning round the arena every 30s (IllusionerBlade), 8 strays on ice platforms near the rim (IllusionerPlatforms).
// 3: no more spikes; the cubes shatter into small ones, 4 evokers, ice cubes circle it and fire one by one (IllusionerOrbit), fang
//    patterns that show first and shoot snowballs (IllusionerFangRings), copies of it spinning round a player (IllusionerDecoys).
// 4: cubes slam onto the rim one by one, giant arms burst out (IllusionerArms): slice slams warned by snow, hail called from the sky,
//    snowfall; ice walls (IllusionerWalls), 4 strays on floating ice platforms (IllusionerPlatforms). A phase's platforms crumble when it ends.
//    Every 15s the ice hand slams 5 vindicators onto the field, once the last five are dead (IllusionerVindicators).
// 5: it splits into 10 under the arms (IllusionerClones); its own arm's hand cups it, ice bars inside: 3 hits shatter the hand,
//    then one hit on it takes its health over the hands left (10 hits in all). It moves to another arm after each such hit or 15s. Each
//    broken hand lets out a stray-summoning evoker, sends the ice line round and shoots up to float round the arena outside its rim, hurling
//    giant ice blocks and slamming 5 vindicators into the middle every 15s (IllusionerFloatingHands, IllusionerThrow); hail, snowballs.
//    Its music gains a layer and gets louder with every hand broken.
// It always has a player of its fight as its target (phase 5: it turns to face them).
// Everyone dead or gone: the arena goes, the tip comes back, it heals. Dead: arena drawn into the cube, loot, snow, the tip rebuilds.
// Its fight is saved on it (FIGHT: phase, timers, platforms, cubes, orbit, arms, pillar, hands...; attacks in the air in world lists), its
// displays and copies made again on load; loaded, or with its players gone from the game, it is paused (it and its group frozen) until one is back.
public class IllusionerBoss {

    public static final String TAG = "the_illusioner";
    public static final RegistryKey<Structure> SPIRE = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("ice_spire"));
    static final String FX_TAG = "illusioner_fx";
    public static final double FIGHT_RANGE = 80;        // from the arena's middle: music, bar, kill credit
    public static final int RADIUS = 44;
    private static final int REACH = 30, REACH_BELOW = 175; // close to the spire from the ground up: brought in (and warned before)
    private static final double ROOM = 5, ROOM_HEIGHT = 8;  // its room around its spot: walking in starts the fight
    private static final int RESET_TICKS = 60, TRIGGER_INTERVAL = 5, FATIGUE_EVERY = 20;
    private static final int BLAST_DELAY = 15, PHASE_ONE_DELAY = 25, FIVE_SPLIT = IllusionerShift.TICKS, FIVE_IN_TICKS = IllusionerShift.TICKS + 30;
    private static final float[] PHASE_ENDS = {0.8F, 0.6F, 0.4F, 0.2F}; // health share phases 1-4 stop at
    private static final float FIRE_ASPECT = 1.3F;
    private static final int XP = 30970; // level 0 -> 100
    private static final int SNOW_TICKS = 12000; // 10 minutes of snow after its death
    private static final int SPIKES_FIRST = 100, SPIKES = 300, SPIKE_COUNT = 10;
    private static final int FANGS = 120, SNOWBALLS = 120, SNOWFALL_FROM = 4, BLADE_FIRST = 200, BLADE = 600, DECOYS_FIRST = 200, DECOYS = 500,
            WALLS_FIRST = 120, WALLS = 240;
    private static final float HAND_SCALE = 2;
    private static final int CAST_TICKS = 30;
    private static final double SPIKE_KEEP_OUT = 7; // spike centres from the arena's middle and from it: none can trap it
    private static final double EDGE = 15;               // the opening blast slides everyone out this far
    private static final Identifier RANGE_ID = Structuresexpanded.id("illusioner_range");

    private static final double[] LINE_PLATFORMS = {0, 3 * 2 * Math.PI / IllusionerArms.COUNT, 5 * 2 * Math.PI / IllusionerArms.COUNT, 8 * 2 * Math.PI / IllusionerArms.COUNT}; // on slice lines
    static final PupilArena.Kind ARENA = new PupilArena.Kind(SPIRE, RADIUS, REACH, REACH_BELOW, true, IllusionerBoss::floor);
    private static final BlockState PACKED = Blocks.PACKED_ICE.getDefaultState(), BLUE = Blocks.BLUE_ICE.getDefaultState(), ICE = Blocks.ICE.getDefaultState();

    // Its spot and the tip a running fight took down (empty when the spire is whole).
    record Home(BlockPos pos, List<PupilArena.Saved> roof) {
        static final Codec<Home> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Home::pos),
                PupilArena.Saved.CODEC.listOf().optionalFieldOf("roof", List.of()).forGetter(Home::roof)
        ).apply(instance, Home::new));
    }

    private static final AttachmentType<Home> HOME = AttachmentRegistry.createPersistent(Structuresexpanded.id("illusioner_home"), Home.CODEC);

    // _IN: the change into that phase (the fight stops, it can't be hurt).
    enum Phase {
        INTRO(0, true), ONE(1, false), TWO_IN(2, true), TWO(2, false), THREE_IN(3, true), THREE(3, false),
        FOUR_IN(4, true), FOUR(4, false), FIVE_IN(5, true), FIVE(5, false);

        final int number;
        final boolean shielded;

        Phase(int number, boolean shielded) {
            this.number = number;
            this.shielded = shielded;
        }
    }

    static final class Fight {
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("group").forGetter(f -> f.group),
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream).fieldOf("timers").forGetter(f -> new int[] {f.phase.ordinal(), f.age, f.phaseAge,
                        f.blastAt, f.castEnd, f.spikes, f.fangs, f.snowballs, f.blade, f.decoys, f.walls, f.dashIn, f.pillarIn, f.vindicatorsIn}),
                SavedList.UUIDS.fieldOf("inside").forGetter(f -> f.inside),
                IllusionerPlatforms.Platform.CODEC.listOf().fieldOf("platforms").forGetter(f -> f.platforms),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("vindicators").forGetter(f -> f.vindicators),
                Vec3d.CODEC.optionalFieldOf("shift_from").forGetter(f -> Optional.ofNullable(f.shiftFrom)),
                IllusionerGiantCubes.Ring.CODEC.optionalFieldOf("cubes").forGetter(f -> Optional.ofNullable(f.cubes)),
                IllusionerOrbit.Orbit.CODEC.optionalFieldOf("orbit").forGetter(f -> Optional.ofNullable(f.orbit)),
                IllusionerArms.Arms.CODEC.optionalFieldOf("arms").forGetter(f -> Optional.ofNullable(f.arms)),
                IllusionerDash.Dash.CODEC.optionalFieldOf("dash").forGetter(f -> Optional.ofNullable(f.dash)),
                IllusionerPillar.Pillar.CODEC.optionalFieldOf("pillar").forGetter(f -> Optional.ofNullable(f.pillar)),
                IllusionerVindicators.Slam.CODEC.optionalFieldOf("vindicator_slam").forGetter(f -> Optional.ofNullable(f.vindicatorSlam))
        ).apply(instance, (group, timers, inside, platforms, vindicators, shiftFrom, cubes, orbit, arms, dash, pillar, slam) -> {
            Fight f = new Fight(group);
            if (timers.length == 14) {
                f.phase = Phase.values()[Math.clamp(timers[0], 0, Phase.values().length - 1)];
                f.age = timers[1];
                f.phaseAge = timers[2];
                f.blastAt = timers[3];
                f.castEnd = timers[4];
                f.spikes = timers[5];
                f.fangs = timers[6];
                f.snowballs = timers[7];
                f.blade = timers[8];
                f.decoys = timers[9];
                f.walls = timers[10];
                f.dashIn = timers[11];
                f.pillarIn = timers[12];
                f.vindicatorsIn = timers[13];
            }
            f.inside.addAll(inside);
            f.platforms.addAll(platforms);
            f.vindicators.addAll(vindicators);
            f.shiftFrom = shiftFrom.orElse(null);
            f.cubes = cubes.orElse(null);
            f.orbit = orbit.orElse(null);
            f.arms = arms.orElse(null);
            f.dash = dash.orElse(null);
            f.pillar = pillar.orElse(null);
            f.vindicatorSlam = slam.orElse(null);
            return f;
        }));

        ServerWorld world; // these four: set when it starts or is read back (restore)
        UUID id;
        PupilArena arena;
        Home home;
        final String group; // its evokers and strays
        boolean paused;
        final Set<UUID> inside = new HashSet<>(); // players in the fight (leaving the circle = escaping)
        final List<IllusionerPlatforms.Platform> platforms = new ArrayList<>();
        Phase phase = Phase.INTRO;
        int age, empty, phaseAge, blastAt = -1;
        int castEnd = -1;
        int spikes = SPIKES_FIRST, fangs = FANGS, snowballs = SNOWBALLS, blade = BLADE_FIRST, decoys = DECOYS_FIRST, walls = WALLS_FIRST;
        Vec3d shiftFrom;
        IllusionerGiantCubes.Ring cubes;
        IllusionerOrbit.Orbit orbit;
        IllusionerArms.Arms arms;
        IllusionerDash.Dash dash;
        int dashIn = IllusionerDash.firstDelay();
        IllusionerPillar.Pillar pillar;
        int pillarIn = IllusionerPillar.FIRST;
        IllusionerVindicators.Slam vindicatorSlam;       // phase 4: the hand bringing five vindicators
        final List<UUID> vindicators = new ArrayList<>(); // the last five, while they live
        int vindicatorsIn = IllusionerVindicators.EVERY;

        Fight(ServerWorld world, UUID id, PupilArena arena, Home home) {
            this(IllusionerMinions.newGroup(world));
            this.world = world;
            this.id = id;
            this.arena = arena;
            this.home = home;
        }

        Fight(String group) {
            this.group = group;
        }
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("illusioner_fight"), Fight.CODEC);
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>(); // fights of loaded Illusioners (the same objects as their FIGHT)
    private static final Map<UUID, PupilArena> IDLE = new HashMap<>(); // waiting Illusioners' arenas (guards, fatigue)

    // Debug overlay: the running phase's attacks.
    public static String timers(MobEntity boss) {
        Fight fight = FIGHTS.get(boss.getUuid());
        if (fight == null || fight.phase.shielded) {
            return "";
        }
        int p = fight.phase.number;
        return BossTimers.of("swirls", IllusionerSwirls.left(fight), "dash", BossTimers.when(p < 5 && fight.dash == null && fight.pillar == null, fight.dashIn),
                "spikes", BossTimers.when(p <= 2 && fight.pillar == null, fight.spikes), "ice line", BossTimers.when(p == 2, fight.blade),
                "pillar", BossTimers.when(p == 2 && fight.pillar == null, fight.pillarIn), "fangs", BossTimers.when(p == 3 || p == 4, fight.fangs),
                "decoys", BossTimers.when(p == 3, fight.decoys), "walls", BossTimers.when(p == 4, fight.walls),
                "vindicators", BossTimers.when((p == 4 || p == 5) && fight.vindicatorSlam == null && fight.vindicators.isEmpty(), fight.vindicatorsIn),
                "snowballs", BossTimers.when(p == 5, fight.snowballs), "next hand", p == 5 ? IllusionerArms.moveLeft(fight) : -1,
                "throw", p == 5 ? IllusionerFloatingHands.throwLeft(fight.arms.floating) : -1);
    }

    public static void register() {
        CoppercaDisplays.registerTag(FX_TAG);
        IllusionerClones.register();
        IllusionerMinions.register();
        IllusionerArms.register();
        IllusionerSwirls.register();
        IllusionerWard.register();
        IllusionerFangRings.register();
        IllusionerIcicles.register();
        IllusionerBlade.register();
        IllusionerDecoys.register();
        IllusionerWalls.register();
        IllusionerGiantCubes.register();
        IllusionerOrbit.register();
        BossSnow.register();
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> player.isCreative() || !guards(world, pos));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (isIllusioner(entity) && entity.getWorld() instanceof ServerWorld world) {
                onDeath(world, (MobEntity) entity);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            Fight fight = isIllusioner(entity) ? FIGHTS.get(entity.getUuid()) : null;
            if (fight != null && fight.phase == Phase.FIVE && fight.arms != null && damage > 0 && entity.isAlive()) {
                IllusionerArms.struck(fight.world, fight, (MobEntity) entity); // it moves on to another arm
            }
            if (fight != null && fight.pillar != null && damage > 0 && entity.isAlive()) {
                IllusionerPillar.struck(fight.world, fight); // reached on top: down it comes
            }
        });
    }

    // Server stopping: fights stay as they are (saved on their Illusioners, attacks with the world); only what's in memory goes.
    public static void clear() {
        FIGHTS.clear();
        IDLE.clear();
        IllusionerFangRings.clearAll();
        IllusionerDash.clearAll();
        IllusionerMinions.clearAll();
    }

    // Its copies, decoys and afterimages: never saved (EntityMixin), a saved fight makes them again.
    public static boolean isCopy(Entity entity) {
        return IllusionerClones.isCopy(entity);
    }

    // Inside an ice spire's pieces, boss alive or not (its ice never turns to water, Heated Up leaves its snow alone).
    public static boolean inSpire(World world, BlockPos pos) {
        BlockBox box = world instanceof ServerWorld server ? BossArenas.structureBox(server, pos, SPIRE) : null;
        return box != null && box.contains(pos);
    }

    public static boolean isIllusioner(Entity entity) {
        return entity instanceof IllusionerEntity && entity.getCommandTags().contains(TAG);
    }

    // 1-5, for debug mode; 0 before the fight and in its intro.
    public static int phase(MobEntity boss) {
        Fight fight = FIGHTS.get(boss.getUuid());
        return fight == null ? 0 : fight.phase.number;
    }

    public static boolean isFighting(MobEntity boss) {
        return FIGHTS.containsKey(boss.getUuid());
    }

    static Collection<Fight> fights() {
        return FIGHTS.values();
    }

    // Its fight's evoker group (saved on it, put back yet or not); null out of a fight.
    @Nullable
    static String group(MobEntity boss) {
        Fight fight = boss.getAttached(FIGHT);
        return fight == null ? null : fight.group;
    }

    // A block of a living Illusioner's spire or its arena's space (no breaking, building or explosions; creative players still can).
    public static boolean guards(World world, BlockPos pos) {
        for (Fight fight : FIGHTS.values()) {
            if (fight.world == world && fight.arena.guards(pos)) {
                return true;
            }
        }
        for (PupilArena arena : IDLE.values()) {
            if (arena.world == world && arena.guards(pos)) {
                return true;
            }
        }
        return false;
    }

    // Its fight music for this player (CoppercaMusicPayload track), by phase (a change already plays the next phase's); phase 5's track
    // number goes up one with every hand broken (the client adds a layer each, StructureBossTunes).
    public static int musicFor(ServerPlayerEntity player) {
        for (Fight fight : FIGHTS.values()) {
            if (fight.world == player.getWorld() && player.getPos().distanceTo(fight.arena.centre) <= FIGHT_RANGE) {
                return CoppercaMusicPayload.ILLUSIONER_1 + Math.max(0, fight.phase.number - 1) + (fight.phase == Phase.FIVE ? IllusionerArms.broken(fight.arms) : 0);
            }
        }
        return CoppercaMusicPayload.NONE;
    }

    // True if this hit can't hurt it: no fight, a phase change, not melee, or (phase 5) its hand isn't broken. /kill still works.
    public static boolean blocksDamage(LivingEntity entity, DamageSource source) {
        if (!isIllusioner(entity) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        Fight fight = FIGHTS.get(entity.getUuid());
        boolean open = fight != null && !fight.paused && !fight.phase.shielded && isMelee(source)
                && (fight.phase != Phase.FIVE || IllusionerArms.exposed(fight.arms));
        if (open) {
            return false;
        }
        if (entity.getWorld() instanceof ServerWorld world && isMelee(source)) {
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, entity.getX(), entity.getBodyY(0.5), entity.getZ(), 8, 0.5, 0.6, 0.5, 0.05);
            CoppercaDisplays.playSound(world, entity.getPos(), "minecraft:block.glass.hit", 1.5F, 1.2F);
        }
        return true;
    }

    // Fire Aspect hits 1.3x harder; each of phases 1-4 stops exactly at its end (a big hit can't skip one); phase 5: see IllusionerArms.
    public static float damage(LivingEntity entity, DamageSource source, float amount) {
        Fight fight = isIllusioner(entity) ? FIGHTS.get(entity.getUuid()) : null;
        if (fight == null || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        if (held(fight)) {
            return entity.getHealth() * IllusionerArms.hitShare(fight.arms);
        }
        if (source.getAttacker() instanceof LivingEntity attacker && attacker.getMainHandStack().getEnchantments().getEnchantments().stream()
                .anyMatch(enchantment -> enchantment.matchesKey(Enchantments.FIRE_ASPECT))) {
            amount *= FIRE_ASPECT;
        }
        int number = fight.phase.number;
        return number >= 1 && number <= 4 ? Math.min(amount, Math.max(0, entity.getHealth() - entity.getMaxHealth() * PHASE_ENDS[number - 1])) : amount;
    }

    // A player's own melee hit, with anything in hand. Projectiles, potions and the like come from another entity.
    private static boolean isMelee(DamageSource source) {
        return source.getAttacker() instanceof PlayerEntity && source.getSource() == source.getAttacker();
    }

    // Its bow: a tiny ice spike instead of an arrow (IllusionerEntityMixin). True if handled.
    public static boolean shoot(MobEntity boss, LivingEntity target) {
        if (!isIllusioner(boss) || !(boss.getWorld() instanceof ServerWorld world)) {
            return false;
        }
        IllusionerIcicles.shoot(world, boss, target);
        return true;
    }

    // /structuresexpanded bossphase: its health for that phase. A running fight can't go back, so that restarts it.
    public static void setPhase(MobEntity boss, int phase) {
        Fight fight = FIGHTS.get(boss.getUuid());
        if (fight != null && fight.phase.number > phase) {
            fight.inside.forEach(id -> {
                if (fight.world.getPlayerByUuid(id) instanceof ServerPlayerEntity player) {
                    lift(player, fight.arena);
                }
            });
            reset(fight, boss);
        }
        boss.setHealth(phase == 1 ? boss.getMaxHealth() : boss.getMaxHealth() * PHASE_ENDS[phase - 2] - 1);
    }

    // Every tick from StructureBosses while it's loaded and alive.
    public static void tick(MobEntity boss, ServerWorld world) {
        Home home = boss.getAttached(HOME);
        if (home == null) {
            home = new Home(boss.getBlockPos(), List.of());
            boss.setAttached(HOME, home);
        }
        Fight fight = FIGHTS.get(boss.getUuid());
        if (fight == null && boss.hasAttached(FIGHT)) {
            fight = restore(world, boss, home);
        }
        if (fight != null) {
            if (world.getTime() % FATIGUE_EVERY == 0) {
                fatigue(world, fight.arena);
            }
            fightTick(world, boss, fight);
            return;
        }
        if (!home.roof().isEmpty()) { // a fight was cut short (crash, or it unloaded): put the spire back first
            PupilArena.of(world, ARENA, home.pos(), home.roof()).restoreNow();
            home = resetBoss(boss, home);
        }
        boss.setAiDisabled(true); // it waits in its room without moving
        if (world.getTime() % TRIGGER_INTERVAL != 0) {
            return;
        }
        Home spot = home;
        PupilArena arena = IDLE.computeIfAbsent(boss.getUuid(), id -> PupilArena.of(world, ARENA, spot.pos(), List.of()));
        if (world.getTime() % FATIGUE_EVERY == 0) {
            fatigue(world, arena);
        }
        List<ServerPlayerEntity> entering = world.getPlayers(player -> CoppercaDisplays.isFighter(player) && inRoom(player, spot.pos()));
        if (!entering.isEmpty()) {
            start(world, boss, arena, home, entering);
        }
    }

    // Like the Copper Temple: no mining in the spire (or its arena) while it lives.
    private static void fatigue(ServerWorld world, PupilArena arena) {
        BlockBox spire = arena.tower() == null ? null : arena.tower().expand(2);
        for (ServerPlayerEntity player : world.getPlayers(CoppercaDisplays::isFighter)) {
            BlockPos pos = player.getBlockPos();
            if ((spire != null && spire.contains(pos)) || arena.guards(pos)) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, FATIGUE_EVERY * 3, 2, true, false, true));
            }
        }
    }

    // Read from a save: the fight goes back in, its displays and copies made again, paused until its players are back.
    private static Fight restore(ServerWorld world, MobEntity boss, Home home) {
        Fight fight = boss.getAttached(FIGHT);
        fight.world = world;
        fight.id = boss.getUuid();
        fight.home = home;
        fight.arena = PupilArena.of(world, ARENA, home.pos(), home.roof());
        FIGHTS.put(fight.id, fight);
        IDLE.remove(fight.id);
        PupilArena.register(fight.id, fight.arena);
        world.getEntitiesByClass(MobEntity.class, fight.arena.box().expand(0, 200, 0), IllusionerClones::isCopy).forEach(Entity::discard); // kept by an unload
        if (fight.arms != null) {
            IllusionerArms.restore(world, boss, fight);
        }
        pause(world, boss, fight);
        return fight;
    }

    // Its players left the game (or it was just loaded): it and its group stand frozen, its attacks wait (BossSaves.hold).
    private static void pause(ServerWorld world, MobEntity boss, Fight fight) {
        fight.paused = true;
        BossSaves.hold(fight.id, true);
        boss.setAiDisabled(true);
        freeze(world, fight, true);
    }

    private static void resume(MobEntity boss, Fight fight) {
        fight.paused = false;
        fight.empty = 0;
        BossSaves.hold(fight.id, false);
        boss.setAiDisabled(fight.phase == Phase.INTRO || fight.phase.shielded || held(fight) || fight.pillar != null);
        freeze(fight.world, fight, false);
    }

    private static void freeze(ServerWorld world, Fight fight, boolean frozen) {
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, fight.arena.box().expand(0, 200, 0), mob -> mob.getCommandTags().contains(fight.group)
                && (frozen || mob.getCommandTags().contains(BossSaves.PAUSED_TAG)))) {
            mob.setAiDisabled(frozen || fight.phase.shielded); // a phase change keeps them still anyway
            if (frozen) {
                mob.addCommandTag(BossSaves.PAUSED_TAG);
            } else {
                mob.removeCommandTag(BossSaves.PAUSED_TAG);
            }
        }
    }

    // Every tick per world: fights whose Illusioner unloaded (they stay saved on it, paused when it loads again); the shared effects.
    public static void tickWorld(ServerWorld world) {
        IllusionerSwirls.tick(world);
        IllusionerWard.tick(world);
        IllusionerFangRings.tick(world);
        IllusionerIcicles.tick(world);
        IllusionerBlade.tick(world);
        IllusionerDecoys.tick(world);
        IllusionerWalls.tick(world);
        IllusionerDash.tickWorld(world);
        IllusionerMinions.tickWorld(world);
        BossSnow.tick(world);
        for (Fight fight : List.copyOf(FIGHTS.values())) {
            if (fight.world == world && world.getEntity(fight.id) == null) {
                FIGHTS.remove(fight.id);
                PupilArena.register(fight.id, null);
                BossSaves.hold(fight.id, false);
            }
        }
    }

    private static boolean inRoom(ServerPlayerEntity player, BlockPos home) {
        double dy = player.getY() - home.getY();
        return Math.abs(player.getX() - (home.getX() + 0.5)) <= ROOM && Math.abs(player.getZ() - (home.getZ() + 0.5)) <= ROOM && dy >= -1 && dy <= ROOM_HEIGHT;
    }

    private static void start(ServerWorld world, MobEntity boss, PupilArena arena, Home home, List<ServerPlayerEntity> entering) {
        IDLE.remove(boss.getUuid());
        arena.saveRoof();
        Home saved = new Home(home.pos(), List.copyOf(arena.roof()));
        boss.setAttached(HOME, saved);
        Fight fight = new Fight(world, boss.getUuid(), arena, saved);
        FIGHTS.put(boss.getUuid(), fight);
        boss.setAttached(FIGHT, fight);
        PupilArena.register(boss.getUuid(), fight.arena); // the ice hand's saved grabs find it
        BossScaling.onFightStart(boss, world.getServer());
        boss.setAiDisabled(true);
        boss.setVelocity(Vec3d.ZERO);
        EntityAttributeInstance range = boss.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (range != null) {
            range.overwritePersistentModifier(new EntityAttributeModifier(RANGE_ID, FIGHT_RANGE, EntityAttributeModifier.Operation.ADD_VALUE));
        }
        entering.forEach(player -> fight.inside.add(player.getUuid()));
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.illusioner.prepare_mirror", 4F, 0.6F);
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.illusioner.prepare_blindness", 4F, 0.5F);
    }

    private static void fightTick(ServerWorld world, MobEntity boss, Fight fight) {
        PupilArena arena = fight.arena;
        List<ServerPlayerEntity> players = players(world, boss, fight);
        boolean someoneLeft = fight.inside.stream().anyMatch(id -> world.getServer().getPlayerManager().getPlayer(id) == null);
        if (fight.paused) {
            if (players.isEmpty() && someoneLeft) {
                freeze(world, fight, true); // again: its group may load after it
                return;
            }
            if (players.isEmpty()) {
                reset(fight, boss); // its players are in the game but walked away
                return;
            }
            resume(boss, fight);
        }
        if (players.isEmpty()) { // before its clock moves: a tick it skips must not skip a step (a ring of the circle, a quarter of the tip)
            if (someoneLeft) {
                pause(world, boss, fight);
                return;
            }
            if (++fight.empty >= RESET_TICKS) {
                reset(fight, boss);
            }
            return;
        }
        fight.empty = 0;
        fight.age++;
        fight.phaseAge++;
        if (fight.age == fight.castEnd) {
            boss.getDataTracker().set(SpellcastingIllagerAccessor.structuresexpanded$spell(), (byte) 0);
        }
        if (fight.age % 10 == 0) {
            IllusionerMinions.clearStrayArrows(world, arena);
        }
        if (fight.age % 20 == 0) {
            freeze(world, fight, false); // its group loaded after it went on
        }
        if (fight.age % TRIGGER_INTERVAL == 0) {
            PupilTriggerRing.show(world, fight.id, arena, player -> !fight.inside.contains(player.getUuid()));
        }
        IllusionerWard.guard(world, fight, boss);
        IllusionerDash.tick(world, boss, fight);
        if (!fight.phase.shielded) {
            IllusionerMinions.tick(world, fight);
        }
        if (fight.phase == Phase.INTRO) {
            intro(world, boss, fight);
        } else if (fight.phase.shielded) {
            change(world, boss, fight);
        } else {
            attack(world, boss, fight);
        }
        if (fight.phase.number >= SNOWFALL_FROM) {
            PupilSnowfall.tick(world, arena);
        }
        if (!fight.platforms.isEmpty() && !fight.phase.shielded) {
            IllusionerPlatforms.tick(world, fight, fight.platforms);
        }
    }

    // Players in this fight (escapers get the hand); players in reach of the spire who weren't are brought in.
    private static List<ServerPlayerEntity> players(ServerWorld world, MobEntity boss, Fight fight) {
        PupilArena arena = fight.arena;
        List<ServerPlayerEntity> players = new ArrayList<>();
        for (ServerPlayerEntity player : world.getPlayers(CoppercaDisplays::isFighter)) {
            UUID id = player.getUuid();
            boolean in = fight.inside.contains(id);
            if (!in && (arena.inReach(player) || arena.onCircle(player.getPos()))) {
                if (!arena.onCircle(player.getPos())) {
                    lift(player, arena);
                }
                fight.inside.add(id);
                in = true;
            }
            if (!in) {
                continue;
            }
            if (player.getPos().distanceTo(arena.centre) > FIGHT_RANGE * 3) { // teleported far away
                fight.inside.remove(id);
                continue;
            }
            players.add(player);
            if (!PupilPull.isPulled(player) && !arena.onCircle(player.getPos())) {
                PupilIceHand.grab(player, boss, arena, HAND_SCALE);
            }
        }
        fight.inside.removeIf(id -> (!players.isEmpty() || world.getServer().getPlayerManager().getPlayer(id) != null)
                && players.stream().noneMatch(player -> player.getUuid().equals(id))); // died or left (logged off with nobody else fighting: kept, the fight waits for them)
        return players;
    }

    // Tip gone (IllusionerSpireTop, at the start), circle spreads a ring a tick, the ice blast throws everyone out, phase 1.
    private static void intro(ServerWorld world, MobEntity boss, Fight fight) {
        PupilArena arena = fight.arena;
        int age = fight.age;
        if (age <= IllusionerSpireTop.PARTS) {
            IllusionerSpireTop.blowUp(world, arena, age - 1); // the tip, a quarter a tick
        }
        if (age <= arena.radius) {
            arena.placeRing(age);
            if (age % 4 == 0) {
                CoppercaDisplays.playSound(world, arena.centre, "minecraft:block.glass.place", 3F, 0.5F + age * 0.025F);
            }
        }
        if (age == arena.radius + BLAST_DELAY) {
            fight.blastAt = age;
            blast(world, boss, arena);
        }
        if (fight.blastAt > 0 && age == fight.blastAt + PHASE_ONE_DELAY) {
            enter(world, boss, fight, Phase.ONE);
        }
    }

    // The opening ice blast: everyone slides out from the middle.
    private static void blast(ServerWorld world, MobEntity boss, PupilArena arena) {
        Vec3d centre = boss.getPos();
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y + 1, centre.z, 2, 1, 0.5, 1, 0);
        for (int i = 0; i < 90; i++) { // a ring of snow flying outwards (count 0 = velocity mode)
            double angle = i * 2 * Math.PI / 90, cos = Math.cos(angle), sin = Math.sin(angle);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, centre.x + cos, centre.y + 0.5, centre.z + sin, 0, cos, 0.02, sin, 1.6);
        }
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.generic.explode", 4F, 0.5F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.player.hurt_freeze", 4F, 0.5F);
        CoppercaGuards.shake(world, centre, 12, 0.6F);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, arena.centre, EDGE)) {
            if (!PupilPull.isPulled(player) && arena.onCircle(player.getPos())) {
                PupilPull.start(player, 1.3, arena.surface(player.getX(), player.getZ()), arena.towerSpot(player.getPos(), EDGE));
            }
        }
    }

    // A phase change in progress: the shift animation, and phase 4's cubes and arms or phase 5's split.
    private static void change(ServerWorld world, MobEntity boss, Fight fight) {
        int age = fight.phaseAge;
        if (fight.phase != Phase.FOUR_IN) {
            IllusionerShift.tick(world, boss, fight.arena, age, fight.shiftFrom);
        }
        switch (fight.phase) {
            case FOUR_IN -> { // it dashes to the middle and floats there, arms raised, until the arms are out
                int shiftAge = age - IllusionerDash.TICKS;
                if (shiftAge > 0) {
                    IllusionerShift.tick(world, boss, fight.arena, shiftAge, fight.shiftFrom, IllusionerArms.ARMS_AT - IllusionerDash.TICKS + 8);
                }
                if (shiftAge == IllusionerShift.BURST + 6) {
                    cast(boss, fight, IllusionerArms.ARMS_AT + 8 - age);
                }
                IllusionerArms.rise(world, boss, fight, age);
                if (age >= IllusionerArms.RISE_TICKS) {
                    enter(world, boss, fight, Phase.FOUR);
                }
            }
            case FIVE_IN -> {
                if (age == FIVE_SPLIT) {
                    IllusionerArms.split(world, boss, fight);
                }
                if (age >= FIVE_IN_TICKS) {
                    enter(world, boss, fight, Phase.FIVE);
                }
            }
            default -> {
                if (age >= IllusionerShift.TICKS) {
                    enter(world, boss, fight, fight.phase == Phase.TWO_IN ? Phase.TWO : Phase.THREE);
                }
            }
        }
    }

    private static void enter(ServerWorld world, MobEntity boss, Fight fight, Phase phase) {
        fight.phase = phase;
        fight.phaseAge = 0;
        if (phase.shielded) { // the fight stops: it changes in front of everyone
            stopAttacks(world, fight); // first: the pillar gives its AI back as it goes
            boss.setAiDisabled(true);
            boss.getNavigation().stop();
            boss.setTarget(null);
            fight.shiftFrom = boss.getPos();
            IllusionerMinions.pause(world, fight, true);
            IllusionerPlatforms.end(world, fight.platforms); // the last phase's platform strays go with it
            if (phase == Phase.FOUR_IN) {
                fight.arms = IllusionerArms.create();
                fight.shiftFrom = IllusionerDash.middle(fight.arena);
                IllusionerDash.start(world, boss, fight, fight.shiftFrom);
            }
            return;
        }
        IllusionerMinions.pause(world, fight, false);
        boss.setAiDisabled(phase == Phase.FIVE); // phase 5: it holds its spot under an arm
        switch (phase) {
            case TWO -> {
                fight.cubes = IllusionerGiantCubes.create();
                fight.blade = BLADE_FIRST;
                fight.pillarIn = IllusionerPillar.FIRST;
                IllusionerMinions.spawn(world, fight, 2);
                fight.platforms.addAll(IllusionerPlatforms.spawn(world, fight, angles(8, Math.PI / 8), 0.8, 7));
            }
            case THREE -> {
                fight.cubes = IllusionerGiantCubes.create();
                fight.orbit = IllusionerOrbit.create();
                fight.fangs = 60;
                fight.decoys = DECOYS_FIRST;
                IllusionerMinions.spawn(world, fight, 4);
            }
            case FOUR -> {
                fight.orbit = IllusionerOrbit.create();
                fight.fangs = 60;
                fight.walls = WALLS_FIRST;
                fight.vindicatorsIn = IllusionerVindicators.EVERY;
                fight.platforms.addAll(IllusionerPlatforms.spawn(world, fight, LINE_PLATFORMS, 0.6, 9));
            }
            default -> {
            }
        }
    }

    // count angles evenly round, from 'first'.
    private static double[] angles(int count, double first) {
        double[] angles = new double[count];
        for (int i = 0; i < count; i++) {
            angles[i] = first + i * 2 * Math.PI / count;
        }
        return angles;
    }

    // A change stops every attack in the air (the arena's spikes stay until they're torn out).
    private static void stopAttacks(ServerWorld world, Fight fight) {
        fight.dash = null;
        IllusionerPillar.clear(world, fight);
        IllusionerVindicators.clear(world, fight);
        if (fight.cubes != null) {
            IllusionerGiantCubes.breakAll(world, fight.cubes);
            fight.cubes = null;
        }
        if (fight.orbit != null) {
            IllusionerOrbit.clear(world, fight.orbit);
            fight.orbit = null;
        }
        IllusionerSwirls.clear(world, fight.id);
        IllusionerFangRings.clear(world, fight.id);
        IllusionerIcicles.clear(world, fight.id);
        IllusionerBlade.clear(world, fight.id);
        IllusionerDecoys.clear(world, fight.id);
        IllusionerWalls.clear(world, fight.id);
        PupilIceBeams.clear(world, fight.id);
        PupilIceRain.clear(world, fight.id);
        PupilSnowballs.clear(world, fight.id);
    }

    // The running phase's attacks; a change starts once its health share is gone.
    private static void attack(ServerWorld world, MobEntity boss, Fight fight) {
        Phase next = phaseFor(boss);
        if (next.number > fight.phase.number) { // bossphase can skip phases (a hit can't): only the last change plays
            enter(world, boss, fight, switch (next.number) {
                case 2 -> Phase.TWO_IN;
                case 3 -> Phase.THREE_IN;
                case 4 -> Phase.FOUR_IN;
                default -> Phase.FIVE_IN;
            });
            if (fight.arms == null && fight.phase == Phase.FIVE_IN) { // phase 4 skipped: its arms are there at once for phase 5's split
                fight.arms = IllusionerArms.create();
                IllusionerArms.instant(world, fight);
            }
            return;
        }
        PupilArena arena = fight.arena;
        Phase phase = fight.phase;
        boolean held = held(fight);
        if (!held) {
            keepInside(boss, arena);
        }
        ServerPlayerEntity target = boss.getTarget() instanceof ServerPlayerEntity current && fight.age % 10 != 0 && isTarget(current, fight)
                ? current : target(world, boss, fight); // always one of its fight's players, the nearest every half second
        if (target != null && boss.getTarget() != target) {
            boss.setTarget(target);
        }
        if (held && target != null) { // its AI is off under the arm: it still turns to them
            float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() - boss.getZ(), target.getX() - boss.getX())) - 90;
            boss.setYaw(yaw);
            boss.setHeadYaw(yaw);
            boss.setBodyYaw(yaw);
            boss.setPitch((float) -Math.toDegrees(Math.atan2(target.getEyeY() - boss.getEyeY(), Math.hypot(target.getX() - boss.getX(), target.getZ() - boss.getZ()))));
        }
        if (!held && fight.dash == null && fight.pillar == null) {
            IllusionerDash.maybe(world, boss, fight, target);
        }
        if (phase == Phase.TWO) {
            if (fight.pillar != null) {
                IllusionerPillar.tick(world, boss, fight);
            } else if (--fight.pillarIn <= 0 && fight.dash == null) {
                IllusionerPillar.start(world, boss, fight);
                fight.pillarIn = IllusionerPillar.EVERY;
            }
        }
        if (IllusionerSwirls.schedule(world, fight)) {
            cast(boss, fight, CAST_TICKS);
        }
        if (phase.number <= 2 && fight.pillar == null && --fight.spikes <= 0) { // none while its pillar's platforms are up
            PupilWaterPillars.start(world, boss, arena, SPIKE_COUNT, List.of(arena.centre, boss.getPos()), SPIKE_KEEP_OUT);
            cast(boss, fight, CAST_TICKS);
            fight.spikes = SPIKES;
        }
        if (!held && boss.isInsideWall()) { // walked into a spike or wall after all: out to the nearest free spot
            Vec3d free = arena.towerSpot(boss.getPos(), Math.max(3, arena.horizontalDistance(boss.getPos())));
            boss.refreshPositionAndAngles(free.x, free.y, free.z, boss.getYaw(), boss.getPitch());
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, free.x, free.y + 1, free.z, 12, 0.3, 0.6, 0.3, 0.03);
        }
        if (phase == Phase.TWO && --fight.blade <= 0) {
            IllusionerBlade.start(world, boss, arena);
            fight.blade = BLADE;
        }
        if (fight.cubes != null) {
            IllusionerGiantCubes.tick(world, boss, fight, phase == Phase.THREE);
        }
        if (fight.orbit != null) {
            IllusionerOrbit.tick(world, boss, fight);
        }
        if ((phase == Phase.THREE || phase == Phase.FOUR) && --fight.fangs <= 0) {
            IllusionerFangRings.cast(world, boss, fight);
            fight.fangs = FANGS;
        }
        if (phase == Phase.THREE && --fight.decoys <= 0) {
            IllusionerDecoys.start(world, boss, fight);
            fight.decoys = DECOYS;
        }
        if (phase == Phase.FOUR) {
            IllusionerArms.tickFour(world, boss, fight);
            IllusionerVindicators.tick(world, fight);
            if (--fight.walls <= 0) {
                IllusionerWalls.raise(world, boss, fight);
                fight.walls = WALLS;
            }
        }
        if (phase == Phase.FIVE) {
            IllusionerArms.tickFive(world, boss, fight);
            if (--fight.snowballs <= 0) {
                PupilSnowballs.start(world, boss, arena, true);
                fight.snowballs = SNOWBALLS;
            }
        }
    }

    // Phase 5 until its last hand breaks: it stands under a hand, AI off, each hit taking a share of its health (IllusionerArms).
    private static boolean held(Fight fight) {
        return fight.phase == Phase.FIVE && !IllusionerArms.loose(fight.arms);
    }

    // Arms raised, casting, for a while (clients show it while a spell is set).
    static void cast(MobEntity boss, Fight fight, int ticks) {
        if (boss instanceof SpellcastingIllagerEntity) {
            boss.getDataTracker().set(SpellcastingIllagerAccessor.structuresexpanded$spell(), (byte) 1); // 1: the summoning spell's grey-blue
            fight.castEnd = fight.age + ticks;
        }
    }

    // An ice hand's or the ice blade's damage: exact, through armour, enchantments and shields (data damage_type + minecraft tags).
    static DamageSource frost(ServerWorld world, String type) {
        return new DamageSource(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Structuresexpanded.id(type))));
    }

    private static Phase phaseFor(MobEntity boss) {
        float health = boss.getHealth() / boss.getMaxHealth();
        return health > PHASE_ENDS[0] ? Phase.ONE : health > PHASE_ENDS[1] ? Phase.TWO : health > PHASE_ENDS[2] ? Phase.THREE
                : health > PHASE_ENDS[3] ? Phase.FOUR : Phase.FIVE;
    }

    // Brought onto the circle next to the middle.
    static void lift(ServerPlayerEntity player, PupilArena arena) {
        PupilBoss.lift(player, arena, 3);
    }

    private static void onDeath(ServerWorld world, MobEntity boss) {
        IDLE.remove(boss.getUuid());
        Fight fight = FIGHTS.remove(boss.getUuid());
        PupilArena.register(boss.getUuid(), null);
        BossSaves.hold(boss.getUuid(), false);
        if (fight == null) { // killed outside a fight (/kill): the loot drops where it stood
            PupilDeath.drop(world, TAG, boss.getPos(), XP);
            return;
        }
        endAttacks(world, fight);
        PupilDeath.start(world, fight.arena, TAG, BLUE, XP, "minecraft:entity.illusioner.death");
        BossSnow.start(world, SNOW_TICKS); // it snows over the ice spikes for a while
    }

    // Fight over without a winner: everything back as it was (boss null if it unloaded).
    private static void reset(Fight fight, @Nullable MobEntity boss) {
        FIGHTS.remove(fight.id);
        PupilArena.register(fight.id, null);
        if (fight.paused) {
            freeze(fight.world, fight, false);
        }
        BossSaves.hold(fight.id, false);
        endAttacks(fight.world, fight);
        fight.arena.restoreNow();
        if (boss != null) {
            boss.removeAttached(FIGHT);
            resetBoss(boss, fight.home);
        }
    }

    private static void endAttacks(ServerWorld world, Fight fight) {
        stopAttacks(world, fight);
        if (fight.arms != null) {
            IllusionerArms.clear(world, fight.arms);
        }
        IllusionerPlatforms.clear(world, fight.platforms);
        IllusionerWard.clear(world, fight.id);
        IllusionerMinions.clear(world, fight);
        PupilIceHand.clear(world, fight.id);
        PupilWaterPillars.clear(world, fight.id);
    }

    // Back in its room at full health, waiting.
    private static Home resetBoss(MobEntity boss, Home home) {
        Vec3d spot = Vec3d.ofBottomCenter(home.pos());
        boss.refreshPositionAndAngles(spot.x, spot.y, spot.z, boss.getYaw(), 0);
        boss.setVelocity(Vec3d.ZERO);
        boss.getNavigation().stop();
        boss.setTarget(null);
        boss.setAiDisabled(true);
        if (boss.isInvisible()) { // reset while it was moving between hands
            boss.setInvisible(false);
            boss.setCustomNameVisible(true);
        }
        if (boss.getMainHandStack().isEmpty()) {
            boss.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        }
        if (boss instanceof SpellcastingIllagerEntity) { // a reset mid-cast would leave its arms raised
            boss.getDataTracker().set(SpellcastingIllagerAccessor.structuresexpanded$spell(), (byte) 0);
        }
        boss.setHealth(boss.getMaxHealth());
        EntityAttributeInstance range = boss.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (range != null) {
            range.removeModifier(RANGE_ID);
        }
        Home whole = new Home(home.pos(), List.of());
        boss.setAttached(HOME, whole);
        return whole;
    }

    // The nearest player in its fight.
    @Nullable
    static ServerPlayerEntity target(ServerWorld world, MobEntity mob, Fight fight) {
        ServerPlayerEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (UUID id : fight.inside) {
            if (world.getPlayerByUuid(id) instanceof ServerPlayerEntity player && isTarget(player, fight) && mob.squaredDistanceTo(player) < best) {
                best = mob.squaredDistanceTo(player);
                nearest = player;
            }
        }
        return nearest;
    }

    private static boolean isTarget(ServerPlayerEntity player, Fight fight) {
        return CoppercaDisplays.isFighter(player) && fight.inside.contains(player.getUuid());
    }

    // Players in the fight, alive.
    static List<ServerPlayerEntity> fighters(ServerWorld world, Fight fight) {
        List<ServerPlayerEntity> players = new ArrayList<>();
        for (UUID id : fight.inside) {
            if (world.getPlayerByUuid(id) instanceof ServerPlayerEntity player && player.isAlive()) {
                players.add(player);
            }
        }
        return players;
    }

    // A point moved onto the circle (inside its edge), at standing height.
    static Vec3d inside(PupilArena arena, Vec3d pos, double margin) {
        double distance = arena.horizontalDistance(pos), max = arena.radius - margin;
        Vec3d spot = distance <= max ? pos : arena.towerSpot(pos, max);
        return arena.surface(spot.x, spot.z);
    }

    // It (and its minions) can't leave the circle or fall off it.
    static void keepInside(MobEntity mob, PupilArena arena) {
        if (arena.horizontalDistance(mob.getPos()) <= arena.radius - 2 && mob.getY() >= arena.floorY + 0.5) {
            return;
        }
        Vec3d spot = inside(arena, mob.getPos(), 3);
        mob.refreshPositionAndAngles(spot.x, spot.y, spot.z, mob.getYaw(), mob.getPitch());
        mob.setVelocity(Vec3d.ZERO);
        mob.getNavigation().stop();
    }

    // The arena floor (also over the spire's own floor): packed ice cut into ten slices by blue ice lines (one per arm, IllusionerArms,
    // so a slice can be warned), a blue rim and two blue rings, a blue snowflake in the middle, flecks of clear ice.
    private static BlockState floor(int dx, int dz, int ring, int radius) {
        double distance = Math.hypot(dx, dz);
        if (ring >= radius - 1 || ring == 11 || ring == 28) {
            return BLUE;
        }
        double angle = Math.atan2(dz, dx);
        if (distance > 11) {
            double slice = 2 * Math.PI / IllusionerArms.COUNT, fromLine = ((angle % slice) + slice) % slice;
            fromLine = Math.min(fromLine, slice - fromLine) * distance; // blocks to the nearest slice line
            return fromLine < 0.75 ? BLUE : Math.floorMod(dx * 7 + dz * 13, 29) == 0 ? ICE : PACKED;
        }
        double sector = Math.PI / 3, local = ((angle % sector) + sector) % sector;
        local = Math.min(local, sector - local); // the middle: a six-armed snowflake
        double along = distance * Math.cos(local), off = distance * Math.sin(local);
        if ((off < 0.8 && distance > 1.5) || (along > 5 && along < 8 && Math.abs(off - (along - 5) * Math.sqrt(3)) < 0.8)) {
            return BLUE;
        }
        return Math.abs(distance - 4) < 0.6 ? ICE : PACKED;
    }
}
