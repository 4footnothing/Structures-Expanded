package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossScaling;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilDeath;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceBeams;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceRain;
import fourfootnothing.structuresexpanded.boss.pupil.PupilPull;
import fourfootnothing.structuresexpanded.boss.pupil.PupilSnowballs;
import fourfootnothing.structuresexpanded.boss.pupil.PupilSnowfall;
import fourfootnothing.structuresexpanded.boss.pupil.PupilTriggerRing;
import fourfootnothing.structuresexpanded.boss.pupil.PupilWaterPillars;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.IllusionerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// The Illusioner (illusioner, tag the_illusioner, the dark oak room at the top of the ice spire). Stats + bar: StructureBosses (1000 HP);
// loot: StructureBossDrops, dropped out of a blue ice cube (PupilDeath). It waits without moving until a survival player walks into
// its room. Then the spire's tip blows apart (IllusionerSpireTop), an ice circle twice the Pupil's spreads from the room's floor in a
// snowflake pattern, and an ice blast throws everyone out. Leaving the circle: a giant ice hand slams them back in (PupilIceHand);
// players coming close to the spire mid-fight are brought in, and hear the Pupil's warning chime before that (PupilTriggerRing).
// Only melee hurts it (Fire Aspect 1.3x); projectiles are caught in ice and smashed (IllusionerWard). Each phase is a fifth of its health.
// 1: vanilla tricks, icicles instead of arrows (IllusionerEntityMixin), 10 ice spikes every 15s (PupilWaterPillars), freezing swirls.
// 2: + 2 scout evokers (IllusionerMinions), 10 giant ice cubes join an orbit round the arena one by one, then slam in (IllusionerGiantCubes).
// 3: no more spikes; the cubes shatter into small ones, 4 evokers, ice cubes circle it and fire one by one (IllusionerOrbit), fang rings
//    that shoot snowballs (IllusionerFangRings).
// 4: the cubes break, come back still on the rim and giant arms burst out of them (IllusionerArms): hand slams, hail called down, snowfall.
// 5: it splits into 10 under the arms (IllusionerClones); its own arm's hand shields it: 3 hits shatter the hand, then one hit on it
//    takes its health over the hands left (10 hits in all). It moves to another arm after each such hit or 15s. 4 evokers, hail, snowballs.
// Everyone dead or gone: the arena goes, the tip comes back, it heals. Dead: arena drawn into the cube, loot, snow, the tip rebuilds.
public class IllusionerBoss {

    public static final String TAG = "the_illusioner";
    public static final RegistryKey<Structure> SPIRE = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("ice_spire"));
    static final String FX_TAG = "illusioner_fx";
    public static final double FIGHT_RANGE = 75;        // from the arena's middle: music, bar, kill credit
    static final int RADIUS = 40;
    private static final int REACH = 30, REACH_BELOW = 175; // close to the spire from the ground up: brought in (and warned before)
    private static final double ROOM = 5, ROOM_HEIGHT = 8;  // its room around its spot: walking in starts the fight
    private static final int RESET_TICKS = 60, TRIGGER_INTERVAL = 5;
    private static final int BLAST_DELAY = 15, PHASE_ONE_DELAY = 25, FOUR_IN_TICKS = 90, FIVE_IN_TICKS = 50;
    private static final float[] PHASE_ENDS = {0.8F, 0.6F, 0.4F, 0.2F}; // health share phases 1-4 stop at
    private static final float FIRE_ASPECT = 1.3F;
    private static final int XP = 30970; // level 0 -> 100
    private static final int SPIKES_FIRST = 100, SPIKES = 300, SPIKE_COUNT = 10;
    private static final int FANGS = 70, SNOWBALLS = 120, SNOWFALL_FROM = 4;
    private static final float HAND_SCALE = 2, ICICLE_DAMAGE = 6;
    private static final double EDGE = 14;               // the opening blast slides everyone out this far
    private static final Identifier RANGE_ID = Structuresexpanded.id("illusioner_range");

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

    enum Phase {
        INTRO(0), ONE(1), TWO(2), THREE(3), FOUR_IN(4), FOUR(4), FIVE_IN(5), FIVE(5);

        final int number;

        Phase(int number) {
            this.number = number;
        }

        boolean shielded() {
            return this == INTRO || this == FOUR_IN || this == FIVE_IN;
        }
    }

    static final class Fight {
        final ServerWorld world;
        final UUID id;
        final PupilArena arena;
        final Home home;
        final String group; // its evokers and their strays
        final Set<UUID> inside = new HashSet<>(); // players in the fight (leaving the circle = escaping)
        Phase phase = Phase.INTRO;
        int age, empty, phaseAge, blastAt = -1;
        int spikes = SPIKES_FIRST, fangs = FANGS, snowballs = SNOWBALLS;
        IllusionerGiantCubes.Ring cubes;
        IllusionerOrbit.Orbit orbit;
        IllusionerArms.Arms arms;

        Fight(ServerWorld world, UUID id, PupilArena arena, Home home) {
            this.world = world;
            this.id = id;
            this.arena = arena;
            this.home = home;
            this.group = IllusionerMinions.newGroup(world);
        }

    }

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    private static final Map<UUID, PupilArena> IDLE = new HashMap<>(); // waiting Illusioners' arenas (guards)

    public static void register() {
        CoppercaDisplays.registerTag(FX_TAG);
        IllusionerClones.register();
        IllusionerArms.register();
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
        });
    }

    // Server stopping: every fight ends now with the spire whole again.
    public static void clear() {
        for (Fight fight : List.copyOf(FIGHTS.values())) {
            reset(fight, fight.world.getEntity(fight.id) instanceof MobEntity boss ? boss : null);
        }
        FIGHTS.clear();
        IDLE.clear();
        IllusionerSwirls.clearAll();
        IllusionerWard.clearAll();
        IllusionerFangRings.clearAll();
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

    static java.util.Collection<Fight> fights() {
        return FIGHTS.values();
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

    // Its fight music for this player (CoppercaMusicPayload track), by phase.
    public static int musicFor(ServerPlayerEntity player) {
        for (Fight fight : FIGHTS.values()) {
            if (fight.world == player.getWorld() && player.getPos().distanceTo(fight.arena.centre) <= FIGHT_RANGE) {
                return CoppercaMusicPayload.ILLUSIONER_1 + Math.max(0, fight.phase.number - 1);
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
        boolean open = fight != null && !fight.phase.shielded() && isMelee(source)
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
        if (fight.phase == Phase.FIVE) {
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

    // Its bow: an icicle at the target instead of an arrow (IllusionerEntityMixin). True if handled.
    public static boolean shoot(MobEntity boss, LivingEntity target) {
        if (!isIllusioner(boss) || !(boss.getWorld() instanceof ServerWorld world)) {
            return false;
        }
        if (target instanceof ServerPlayerEntity player) {
            PupilIceBeams.beam(world, boss, player, ICICLE_DAMAGE, false);
        }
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
        if (fight != null) {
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
        List<ServerPlayerEntity> entering = world.getPlayers(player -> CoppercaDisplays.isFighter(player) && inRoom(player, spot.pos()));
        if (!entering.isEmpty()) {
            start(world, boss, arena, home, entering);
        }
    }

    // Every tick per world: fights whose Illusioner unloaded are reset; the shared effects.
    public static void tickWorld(ServerWorld world) {
        IllusionerSwirls.tick(world);
        IllusionerWard.tick(world);
        for (Fight fight : List.copyOf(FIGHTS.values())) {
            if (fight.world == world && world.getEntity(fight.id) == null) {
                reset(fight, null); // the tip stays saved on it and is put back again when it loads (harmless)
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
        BossScaling.onFightStart(boss, world.getServer());
        boss.setAiDisabled(true);
        boss.setVelocity(Vec3d.ZERO);
        EntityAttributeInstance range = boss.getAttributeInstance(EntityAttributes.FOLLOW_RANGE);
        if (range != null) {
            range.overwritePersistentModifier(new EntityAttributeModifier(RANGE_ID, FIGHT_RANGE, EntityAttributeModifier.Operation.ADD_VALUE));
        }
        entering.forEach(player -> fight.inside.add(player.getUuid()));
        IllusionerSpireTop.blowUp(world, arena);
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.illusioner.prepare_mirror", 4F, 0.6F);
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.illusioner.prepare_blindness", 4F, 0.5F);
    }

    private static void fightTick(ServerWorld world, MobEntity boss, Fight fight) {
        fight.age++;
        fight.phaseAge++;
        PupilArena arena = fight.arena;
        List<ServerPlayerEntity> players = players(world, boss, fight);
        if (players.isEmpty()) {
            if (++fight.empty >= RESET_TICKS) {
                reset(fight, boss);
            }
            return;
        }
        fight.empty = 0;
        if (fight.age % TRIGGER_INTERVAL == 0) {
            PupilTriggerRing.show(world, fight.id, arena, player -> !fight.inside.contains(player.getUuid()));
        }
        IllusionerWard.guard(world, fight, boss);
        IllusionerMinions.tick(world, fight);
        switch (fight.phase) {
            case INTRO -> intro(world, boss, fight);
            case FOUR_IN -> {
                IllusionerArms.rise(world, boss, fight, fight.phaseAge);
                if (fight.phaseAge >= FOUR_IN_TICKS) {
                    enter(world, boss, fight, Phase.FOUR);
                }
            }
            case FIVE_IN -> {
                if (fight.phaseAge >= FIVE_IN_TICKS) {
                    enter(world, boss, fight, Phase.FIVE);
                }
            }
            default -> attack(world, boss, fight);
        }
        if (fight.phase.number >= SNOWFALL_FROM) {
            PupilSnowfall.tick(world, arena);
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
        fight.inside.removeIf(id -> players.stream().noneMatch(player -> player.getUuid().equals(id))); // died, left or logged off
        return players;
    }

    // Tip gone (IllusionerSpireTop, at the start), circle spreads a ring a tick, the ice blast throws everyone out, phase 1.
    private static void intro(ServerWorld world, MobEntity boss, Fight fight) {
        PupilArena arena = fight.arena;
        int age = fight.age;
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

    private static void enter(ServerWorld world, MobEntity boss, Fight fight, Phase phase) {
        fight.phase = phase;
        fight.phaseAge = 0;
        switch (phase) {
            case ONE -> boss.setAiDisabled(false);
            case TWO -> {
                fight.cubes = IllusionerGiantCubes.create();
                IllusionerMinions.spawn(world, fight, 2);
                roar(world, boss);
            }
            case THREE -> {
                fight.orbit = IllusionerOrbit.create();
                IllusionerMinions.spawn(world, fight, 4);
                roar(world, boss);
            }
            case FOUR_IN -> {
                boss.setAiDisabled(true);
                boss.getNavigation().stop();
                if (fight.cubes != null) {
                    IllusionerGiantCubes.breakAll(world, fight.cubes);
                    fight.cubes = null;
                }
                fight.arms = IllusionerArms.create();
                roar(world, boss);
            }
            case FOUR -> boss.setAiDisabled(false);
            case FIVE_IN -> {
                boss.setAiDisabled(true);
                boss.getNavigation().stop();
                if (fight.orbit != null) {
                    IllusionerOrbit.clear(world, fight.orbit);
                    fight.orbit = null;
                }
                IllusionerFangRings.clear(fight.id);
                IllusionerArms.split(world, boss, fight);
                IllusionerMinions.spawn(world, fight, 4);
                roar(world, boss);
            }
            default -> {
            }
        }
    }

    private static void roar(ServerWorld world, MobEntity boss) {
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.illusioner.prepare_mirror", 4F, 0.5F);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:block.glass.break", 4F, 0.5F);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, boss.getX(), boss.getY() + 1, boss.getZ(), 80, 1.5, 1.5, 1.5, 0.2);
        CoppercaGuards.shake(world, boss.getPos(), 10, 0.5F);
    }

    // The running phase's attacks; moving on once its health share is gone.
    private static void attack(ServerWorld world, MobEntity boss, Fight fight) {
        Phase next = phaseFor(boss);
        if (next.number > fight.phase.number) {
            enter(world, boss, fight, next == Phase.FOUR ? Phase.FOUR_IN : next == Phase.FIVE ? Phase.FIVE_IN : next);
            return;
        }
        PupilArena arena = fight.arena;
        Phase phase = fight.phase;
        if (phase != Phase.FIVE) {
            keepInside(boss, arena);
            if (fight.age % 10 == 0) {
                ServerPlayerEntity target = target(world, boss, fight);
                if (target != null && boss.getTarget() != target) {
                    boss.setTarget(target);
                }
            }
        }
        IllusionerSwirls.schedule(world, fight);
        if (phase.number <= 2 && --fight.spikes <= 0) {
            PupilWaterPillars.start(world, boss, arena, SPIKE_COUNT);
            fight.spikes = SPIKES;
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
        if (phase == Phase.FOUR) {
            IllusionerArms.tickFour(world, boss, fight);
        }
        if (phase == Phase.FIVE) {
            IllusionerArms.tickFive(world, boss, fight);
            if (--fight.snowballs <= 0) {
                PupilSnowballs.start(world, boss, arena, true);
                fight.snowballs = SNOWBALLS;
            }
        }
    }

    private static Phase phaseFor(MobEntity boss) {
        float health = boss.getHealth() / boss.getMaxHealth();
        return health > PHASE_ENDS[0] ? Phase.ONE : health > PHASE_ENDS[1] ? Phase.TWO : health > PHASE_ENDS[2] ? Phase.THREE
                : health > PHASE_ENDS[3] ? Phase.FOUR : Phase.FIVE;
    }

    // Brought onto the circle next to the middle.
    static void lift(ServerPlayerEntity player, PupilArena arena) {
        Vec3d spot = arena.towerSpot(player.getPos(), 3);
        player.networkHandler.requestTeleport(new PlayerPosition(spot, Vec3d.ZERO, 0, 0), PositionFlag.ROT);
        player.onLanding();
        CoppercaDisplays.particle((ServerWorld) player.getWorld(), ParticleTypes.SNOWFLAKE, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0.05);
        CoppercaDisplays.playSound((ServerWorld) player.getWorld(), spot, "minecraft:entity.illusioner.mirror_move", 1.5F, 1F);
    }

    private static void onDeath(ServerWorld world, MobEntity boss) {
        IDLE.remove(boss.getUuid());
        Fight fight = FIGHTS.remove(boss.getUuid());
        if (fight == null) { // killed outside a fight (/kill): the loot drops where it stood
            PupilDeath.drop(world, TAG, boss.getPos(), XP);
            return;
        }
        endAttacks(world, fight);
        PupilDeath.start(world, fight.arena, TAG, BLUE, XP, "minecraft:entity.illusioner.death");
        world.setWeather(0, 12000, true, false); // it snows over the ice spikes for a while
    }

    // Fight over without a winner: everything back as it was (boss null if it unloaded).
    private static void reset(Fight fight, @Nullable MobEntity boss) {
        FIGHTS.remove(fight.id);
        endAttacks(fight.world, fight);
        fight.arena.restoreNow();
        if (boss != null) {
            resetBoss(boss, fight.home);
        }
    }

    private static void endAttacks(ServerWorld world, Fight fight) {
        if (fight.cubes != null) {
            IllusionerGiantCubes.clear(world, fight.cubes);
        }
        if (fight.orbit != null) {
            IllusionerOrbit.clear(world, fight.orbit);
        }
        if (fight.arms != null) {
            IllusionerArms.clear(world, fight.arms);
        }
        IllusionerSwirls.clear(fight.id);
        IllusionerFangRings.clear(fight.id);
        IllusionerWard.clear(world, fight.id);
        IllusionerMinions.clear(world, fight);
        PupilIceHand.clear(world, fight.id);
        PupilWaterPillars.clear(world, fight.id);
        PupilIceBeams.clear(world, fight.id);
        PupilIceRain.clear(world, fight.id);
        PupilSnowballs.clear(world, fight.id);
    }

    // Back in its room at full health, waiting.
    private static Home resetBoss(MobEntity boss, Home home) {
        Vec3d spot = Vec3d.ofBottomCenter(home.pos());
        boss.refreshPositionAndAngles(spot.x, spot.y, spot.z, boss.getYaw(), 0);
        boss.setVelocity(Vec3d.ZERO);
        boss.getNavigation().stop();
        boss.setTarget(null);
        boss.setAiDisabled(true);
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
            if (world.getPlayerByUuid(id) instanceof ServerPlayerEntity player && player.isAlive() && mob.squaredDistanceTo(player) < best) {
                best = mob.squaredDistanceTo(player);
                nearest = player;
            }
        }
        return nearest;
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

    // The arena floor: packed ice with a blue ice snowflake (six branched arms), two blue rings and a blue rim, flecks of clear ice.
    private static BlockState floor(int dx, int dz, int ring, int radius) {
        if (ring >= radius - 1 || ring == 13 || ring == 27) {
            return BLUE;
        }
        double distance = Math.hypot(dx, dz), sector = Math.PI / 3;
        double local = ((Math.atan2(dz, dx) % sector) + sector) % sector;
        local = Math.min(local, sector - local); // angle to the nearest arm
        double along = distance * Math.cos(local), off = distance * Math.sin(local);
        if (off < 0.9 && distance > 2) {
            return BLUE;
        }
        for (double branch : new double[] {8, 18, 31}) { // side branches leaning out at 60 degrees
            double t = along - branch;
            if (t > 0 && t < 4 && Math.abs(off - t * Math.sqrt(3)) < 0.9) {
                return BLUE;
            }
        }
        if (Math.abs(distance - 6) < 0.6 || Math.floorMod(dx * 7 + dz * 13, 29) == 0) {
            return ICE;
        }
        return PACKED;
    }
}
