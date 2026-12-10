package fourfootnothing.structuresexpanded.boss.pupil;

import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerShift;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossScaling;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// The Illusioner's Pupil (evoker, tag illusioners_pupil, top room of the snow tower). Stats + bar: StructureBosses; loot: StructureBossDrops
// (dropped out of the death animation's ice cube, PupilDeath). A survival player entering the tower starts the fight: an ice circle
// (PupilArena) spreads around the tower at the room's floor, players are lifted to the top, the roof comes down layer by layer and an
// ice blast throws everyone to the circle's edge. Coming within its reach (a ring on the ground, PupilTriggerRing) also starts it,
// and lifts newcomers up during the fight. Anyone leaving the circle (falling, knocked or flying off) is grabbed by an ice hand,
// thrown up and slammed into the middle (PupilIceHand). The tower and circle can't be broken, built on or blown up while it lives (guards).
// Phase 1 (> 50%): stays in the middle behind its ice shield (PupilIceShield: ice ball every 10s, then 10s of double damage),
//   strays instead of vexes (PupilMinions), water spouts that freeze into ice spikes every 30s (PupilWaterPillars).
// Phase 2 (<= 50%): moves around; icicle beams every 10s and the banner laser every 15s (PupilIceBeams, they freeze for 1s), ice rain
//   every 10s (PupilIceRain), 4 bursting ice balls every 14s (PupilIceBalls), a freezing water wave every 12s (PupilWaterWave).
// It wears the Illusioner's banner (the one it drops); the banner laser flies it up off its head.
// Phases 2-3: snowballs along warning lines across the circle every 8s, 4s in phase 3 (PupilSnowballs).
// Phase 3 (<= 25%): beams and banner 20% faster, splits into 8 (PupilClones), snow falls on the circle (PupilSnowfall).
// Only melee hurts it (anything in hand), no projectiles. Nobody within 45 blocks for 5s: reset
// (circle gone, roof back, full HP). The taken-down roof is saved on the Pupil until it's back, so a crash can't lose the tower top.
// Its fight is saved on it too (FIGHT: phase, timers, shield, clones, who is in it; attacks under way in their own saved lists): loaded,
// or with its players gone from the game, it is paused (it, its fakes and strays frozen, its attacks waiting) until a player is back.
public class PupilBoss {

    public static final String TAG = "illusioners_pupil";
    public static final RegistryKey<Enchantment> FROSTSPARK = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("frostspark"));
    public static final String FX_TAG = "pupil_fx"; // every display of the fight (orphan sweep)
    private static final double FIGHT_RANGE = StructureBosses.FIGHT_RANGE;
    private static final int RESET_TICKS = 100, TRIGGER_INTERVAL = 5; // also the reach ring's refresh
    private static final int ROOF_START = 10, ROOF_LAYER_TICKS = 2, BLAST_DELAY = 15, PHASE_ONE_DELAY = 25;
    private static final int PILLARS_FIRST = 200, PILLARS = 400; // spikes every 20s (was 30s)
    private static final int BEAM = 200, BEAM_FAST = 160, BANNER = 300, BANNER_FAST = 240, RAIN = 200, MOVE = 60, BALLS = 280, WAVE = 240;
    private static final int SNOWBALLS = 160, SNOWBALLS_FAST = 80;
    private static final float BEAM_DAMAGE = 8;
    private static final float ATTACK_MULTIPLIER = 1.5F; // everything the Pupil and its clones deal (fangs included)
    private static final double EDGE = PupilArena.RADIUS - 3; // where the blast and pull-backs leave players
    private static final Identifier ROOTED_ID = Structuresexpanded.id("pupil_rooted"), RANGE_ID = Structuresexpanded.id("pupil_range");

    // Its spot and the roof blocks a running fight took down (empty when the tower is whole).
    record Home(BlockPos pos, List<PupilArena.Saved> roof) {
        static final Codec<Home> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Home::pos),
                PupilArena.Saved.CODEC.listOf().optionalFieldOf("roof", List.of()).forGetter(Home::roof)
        ).apply(instance, Home::new));
    }

    private static final AttachmentType<Home> HOME = AttachmentRegistry.createPersistent(Structuresexpanded.id("pupil_home"), Home.CODEC);

    enum Phase { INTRO, ONE, TWO, THREE }

    private static final class Fight {
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream).fieldOf("timers").forGetter(f -> new int[] {f.phase.ordinal(), f.shiftAge,
                        f.age, f.roofDown ? 1 : 0, f.blastAt, f.arena == null ? f.removed : f.arena.removed(), f.pillars, f.beam, f.banner, f.rain, f.move,
                        f.balls, f.wave, f.snowballs}),
                Vec3d.CODEC.optionalFieldOf("shift_from").forGetter(f -> Optional.ofNullable(f.shiftFrom)),
                PupilIceShield.Shield.CODEC.optionalFieldOf("shield").forGetter(f -> Optional.ofNullable(f.shield)),
                PupilClones.Clones.CODEC.optionalFieldOf("clones").forGetter(f -> Optional.ofNullable(f.clones)),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("inside").forGetter(f -> List.copyOf(f.inside))
        ).apply(instance, (timers, shiftFrom, shield, clones, inside) -> {
            Fight f = new Fight(null, null, null, null);
            if (timers.length == 14) {
                f.phase = Phase.values()[Math.clamp(timers[0], 0, Phase.values().length - 1)];
                f.shiftAge = timers[1];
                f.age = timers[2];
                f.roofDown = timers[3] == 1;
                f.blastAt = timers[4];
                f.removed = timers[5];
                f.pillars = timers[6];
                f.beam = timers[7];
                f.banner = timers[8];
                f.rain = timers[9];
                f.move = timers[10];
                f.balls = timers[11];
                f.wave = timers[12];
                f.snowballs = timers[13];
            }
            f.shiftFrom = shiftFrom.orElse(null);
            f.shield = shield.orElse(null);
            f.clones = clones.orElse(null);
            f.inside.addAll(inside);
            return f;
        }));

        ServerWorld world; // these four: set when it starts or is read back (restore)
        UUID id;
        PupilArena arena;
        Home home;
        int removed; // roof blocks the intro took down, until its arena is made again
        boolean paused;
        Phase phase = Phase.INTRO;
        int shiftAge;   // > 0: in its change between phases (IllusionerShift), the fight waits
        Vec3d shiftFrom;
        int age, empty;
        boolean roofDown;
        int blastAt = -1;
        PupilIceShield.Shield shield;
        PupilClones.Clones clones;
        final Set<UUID> inside = new HashSet<>(); // players in the fight (leaving the circle = escaping)
        int pillars = PILLARS_FIRST, beam, banner, rain, move, balls, wave, snowballs;

        Fight(ServerWorld world, UUID id, PupilArena arena, Home home) {
            this.world = world;
            this.id = id;
            this.arena = arena;
            this.home = home;
        }
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("pupil_fight"), Fight.CODEC);
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>(); // fights of loaded Pupils (the same objects as their FIGHT)

    // Debug overlay: the running phase's attacks.
    public static String timers(MobEntity pupil) {
        Fight fight = FIGHTS.get(pupil.getUuid());
        if (fight == null || fight.phase == Phase.INTRO) {
            return "";
        }
        return fight.phase == Phase.ONE ? BossTimers.of("spikes", fight.pillars) : BossTimers.of("move", fight.move, "beam", fight.beam, "ice balls", fight.balls,
                "wave", fight.wave, "banner", fight.banner, "hail", fight.rain, "snowballs", fight.snowballs);
    }
    private static final Map<UUID, PupilArena> IDLE = new HashMap<>(); // waiting Pupils' arenas (for the trigger check)

    public static void register() {
        CoppercaDisplays.registerTag(FX_TAG);
        PupilMinions.register();
        PupilPull.register();
        PupilIceRain.register();
        PupilSnowballs.register();
        PupilWaterWave.register();
        PupilIceBalls.register();
        PupilFangSnowballs.register();
        PupilIceBeams.register();
        PupilWaterPillars.register();
        PupilIceHand.register();
        PupilDeath.register();
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> player.isCreative() || !guards(world, pos));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (isPupil(entity) && entity.getWorld() instanceof ServerWorld world) {
                onDeath(world, (MobEntity) entity);
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity.getCommandTags().contains(PupilClones.TAG) && entity instanceof MobEntity clone && entity.getWorld() instanceof ServerWorld world) {
                if (source.getAttacker() instanceof PlayerEntity || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    PupilClones.pop(world, clone); // one hit and a fake is gone (never dies, so it drops nothing)
                }
                return false;
            }
            return true;
        });
    }

    // Server stopping: fights stay as they are (saved on their Pupils, attacks with the world); only what's in memory goes.
    public static void clear() {
        FIGHTS.clear();
        IDLE.clear();
        PupilArena.clearOwners();
        PupilIceHand.clearAll();
        PupilTriggerRing.clearAll();
        PupilMinions.clearAll();
    }

    public static boolean isPupil(Entity entity) {
        return entity instanceof EvokerEntity && entity.getCommandTags().contains(TAG);
    }

    // 1-3, for debug mode; 0 before the fight and in its intro.
    public static int phase(MobEntity pupil) {
        Fight fight = FIGHTS.get(pupil.getUuid());
        return fight == null ? 0 : fight.phase.ordinal();
    }

    public static boolean isFighting(MobEntity pupil) {
        return FIGHTS.containsKey(pupil.getUuid());
    }

    static boolean anyFight(ServerWorld world) {
        return FIGHTS.values().stream().anyMatch(fight -> fight.world == world);
    }

    // A block of a living Pupil's tower or circle (no breaking, building or explosions there; creative players still can).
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

    // Phase 1 turns its vex summons into strays (PupilMinions).
    static boolean summonsStrays(MobEntity pupil) {
        Fight fight = FIGHTS.get(pupil.getUuid());
        return fight != null && fight.phase == Phase.ONE;
    }

    // Its fight music for this player (CoppercaMusicPayload track), by phase.
    public static int musicFor(ServerPlayerEntity player) {
        for (Fight fight : FIGHTS.values()) {
            if (fight.world == player.getWorld() && player.getPos().distanceTo(fight.arena.centre) <= FIGHT_RANGE) {
                return switch (fight.phase) {
                    case INTRO, ONE -> CoppercaMusicPayload.PUPIL_1;
                    case TWO -> CoppercaMusicPayload.PUPIL_2;
                    case THREE -> CoppercaMusicPayload.PUPIL_3;
                };
            }
        }
        return CoppercaMusicPayload.NONE;
    }

    // True if this hit can't hurt it: no fight yet, the intro, its shield up, or not melee. (/kill still works.)
    public static boolean blocksDamage(LivingEntity entity, DamageSource source) {
        if (!isPupil(entity) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        Fight fight = FIGHTS.get(entity.getUuid());
        boolean shielded = fight != null && fight.phase == Phase.ONE && !PupilIceShield.isOpen(fight.shield);
        if (fight != null && fight.phase != Phase.INTRO && !shielded && isMelee(source)) {
            return false;
        }
        if (shielded && entity.getWorld() instanceof ServerWorld world) {
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, entity.getX(), entity.getBodyY(0.5), entity.getZ(), 8, 0.5, 0.6, 0.5, 0.05);
            CoppercaDisplays.playSound(world, entity.getPos(), "minecraft:block.glass.hit", 1.5F, 1.2F);
        }
        return true;
    }

    // Hits from the Pupil or a clone: every attack names one of them as attacker (vanilla fangs too).
    public static float attack(DamageSource source, float amount) {
        Entity attacker = source.getAttacker();
        return attacker != null && (isPupil(attacker) || attacker.getCommandTags().contains(PupilClones.TAG)) ? amount * ATTACK_MULTIPLIER : amount;
    }

    // /structuresexpanded bossphase: its health for that phase. A running fight can't go back, so that restarts it (off the circle first).
    public static void setPhase(MobEntity pupil, int phase) {
        Fight fight = FIGHTS.get(pupil.getUuid());
        if (fight != null && fight.phase.ordinal() > phase) {
            StructureBosses.fighters(fight.world, fight.arena.centre, FIGHT_RANGE).stream()
                    .filter(player -> fight.arena.onCircle(player.getPos())).forEach(player -> lift(player, fight.arena));
            reset(fight, pupil);
        }
        pupil.setHealth(phase == 1 ? pupil.getMaxHealth() : pupil.getMaxHealth() * (phase == 2 ? 0.5F : 0.25F) - 1);
    }

    // Double damage while its ice ball lies on the ground; phase 1 always stops at exactly half (a big hit can't skip phase 2).
    public static float damage(LivingEntity entity, DamageSource source, float amount) {
        Fight fight = isPupil(entity) ? FIGHTS.get(entity.getUuid()) : null;
        if (fight == null || fight.phase != Phase.ONE || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        float doubled = PupilIceShield.isDown(fight.shield) ? amount * 2 : amount;
        return Math.min(doubled, Math.max(0, entity.getHealth() - entity.getMaxHealth() * 0.5F));
    }

    // A player's own melee hit, with anything in hand. Projectiles, potions and the like come from another entity.
    private static boolean isMelee(DamageSource source) {
        return source.getAttacker() instanceof PlayerEntity && source.getSource() == source.getAttacker();
    }

    // Every tick from StructureBosses while it's loaded and alive.
    public static void tick(MobEntity pupil, ServerWorld world) {
        Home home = pupil.getAttached(HOME);
        if (home == null) {
            home = new Home(pupil.getBlockPos(), List.of());
            pupil.setAttached(HOME, home);
        }
        if (pupil.getEquippedStack(EquipmentSlot.HEAD).isEmpty() && !PupilIceBeams.bannerOut(world, pupil.getUuid())) {
            wearBanner(world, pupil);
        }
        Fight fight = FIGHTS.get(pupil.getUuid());
        if (fight == null && pupil.hasAttached(FIGHT)) {
            fight = restore(world, pupil, home);
        }
        if (fight != null) {
            fightTick(world, pupil, fight);
            return;
        }
        if (!home.roof().isEmpty()) { // a fight was cut short (crash, or it unloaded): put the tower back first
            PupilArena.of(world, home.pos(), home.roof()).restoreNow();
            home = resetPupil(pupil, home);
        }
        if (world.getTime() % TRIGGER_INTERVAL != 0) {
            return;
        }
        Home spot = home;
        PupilArena arena = IDLE.computeIfAbsent(pupil.getUuid(), id -> PupilArena.of(world, spot.pos(), List.of()));
        PupilTriggerRing.show(world, pupil.getUuid(), arena);
        List<ServerPlayerEntity> entering = world.getPlayers(player -> CoppercaDisplays.isFighter(player) && (arena.inTower(player) || arena.inReach(player)));
        if (!entering.isEmpty()) {
            start(world, pupil, arena, home, entering);
        }
    }

    // Read from a save: the fight goes back in, paused until its players are back (arena and shield made again).
    private static Fight restore(ServerWorld world, MobEntity pupil, Home home) {
        Fight fight = pupil.getAttached(FIGHT);
        fight.world = world;
        fight.id = pupil.getUuid();
        fight.home = home;
        fight.arena = PupilArena.of(world, home.pos(), home.roof());
        fight.arena.removed(fight.removed);
        FIGHTS.put(fight.id, fight);
        IDLE.remove(fight.id);
        PupilArena.register(fight.id, fight.arena);
        if (fight.shield != null) {
            PupilIceShield.restore(world, pupil, fight.shield);
        }
        pause(world, pupil, fight);
        return fight;
    }

    // Its players left the game (or it was just loaded): it, its fakes and its strays stand frozen, its attacks wait (BossSaves.hold).
    private static void pause(ServerWorld world, MobEntity pupil, Fight fight) {
        fight.paused = true;
        BossSaves.hold(fight.id, true);
        pupil.setAiDisabled(true);
        freeze(world, fight, true);
    }

    private static void resume(MobEntity pupil, Fight fight) {
        fight.paused = false;
        fight.empty = 0;
        BossSaves.hold(fight.id, false);
        pupil.setAiDisabled(fight.phase == Phase.INTRO);
        freeze(fight.world, fight, false);
    }

    private static void freeze(ServerWorld world, Fight fight, boolean frozen) {
        for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, fight.arena.box(), mob -> (frozen || mob.getCommandTags().contains(BossSaves.PAUSED_TAG))
                && (mob.getCommandTags().contains(PupilClones.TAG) || mob.getCommandTags().contains(PupilMinions.TAG)))) {
            mob.setAiDisabled(frozen);
            if (frozen) {
                mob.addCommandTag(BossSaves.PAUSED_TAG);
            } else {
                mob.removeCommandTag(BossSaves.PAUSED_TAG);
            }
        }
    }

    // Every tick per world: the effects, and fights whose Pupil unloaded (they stay saved on it, paused when it loads again).
    public static void tickWorld(ServerWorld world) {
        PupilMinions.tickWorld(world);
        PupilPull.tick(world);
        PupilIceHand.tick(world);
        PupilSnowballs.tick(world);
        PupilWaterPillars.tick(world);
        PupilIceBeams.tick(world);
        PupilIceRain.tick(world);
        PupilIceBalls.tick(world);
        PupilWaterWave.tick(world);
        PupilDeath.tick(world);
        for (Fight fight : List.copyOf(FIGHTS.values())) {
            if (fight.world == world && world.getEntity(fight.id) == null) {
                FIGHTS.remove(fight.id);
                PupilArena.register(fight.id, null);
                BossSaves.hold(fight.id, false);
            }
        }
    }

    private static void start(ServerWorld world, MobEntity pupil, PupilArena arena, Home home, List<ServerPlayerEntity> entering) {
        IDLE.remove(pupil.getUuid());
        arena.saveRoof();
        Home saved = new Home(home.pos(), List.copyOf(arena.roof));
        pupil.setAttached(HOME, saved);
        Fight fight = new Fight(world, pupil.getUuid(), arena, saved);
        FIGHTS.put(pupil.getUuid(), fight);
        pupil.setAttached(FIGHT, fight);
        PupilArena.register(pupil.getUuid(), arena);
        BossScaling.onFightStart(pupil, world.getServer());
        pupil.setAiDisabled(true);
        pupil.setVelocity(Vec3d.ZERO);
        pupil.setEquipmentDropChance(EquipmentSlot.HEAD, 0); // its banner comes out of the ice cube instead
        modifier(pupil, EntityAttributes.FOLLOW_RANGE, RANGE_ID, FIGHT_RANGE, EntityAttributeModifier.Operation.ADD_VALUE);
        modifier(pupil, EntityAttributes.MOVEMENT_SPEED, ROOTED_ID, -1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        for (ServerPlayerEntity player : entering) {
            lift(player, arena);
            fight.inside.add(player.getUuid());
        }
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.evoker.prepare_summon", 3F, 0.6F);
        CoppercaDisplays.playSound(world, arena.centre, "minecraft:entity.illusioner.prepare_blindness", 3F, 0.8F);
    }

    private static void fightTick(ServerWorld world, MobEntity pupil, Fight fight) {
        PupilArena arena = fight.arena;
        List<ServerPlayerEntity> fighters = StructureBosses.fighters(world, arena.centre, FIGHT_RANGE);
        boolean someoneLeft = fight.inside.stream().anyMatch(id -> world.getServer().getPlayerManager().getPlayer(id) == null);
        if (fight.paused) {
            if (fighters.isEmpty() && someoneLeft) {
                freeze(world, fight, true); // again: fakes and strays may load after it
                return;
            }
            if (fighters.isEmpty()) {
                reset(fight, pupil); // its players are in the game but walked away
                return;
            }
            resume(pupil, fight);
        }
        if (fighters.isEmpty()) { // before its clock moves: a tick it skips must not skip a step (a ring of the circle)
            if (someoneLeft) {
                pause(world, pupil, fight);
                return;
            }
            if (++fight.empty >= RESET_TICKS) {
                reset(fight, pupil);
            }
            return;
        }
        fight.empty = 0;
        fight.age++;
        if (fight.age % 20 == 0) {
            freeze(world, fight, false); // fakes and strays loaded after it went on
        }
        fight.inside.removeIf(id -> fighters.stream().noneMatch(player -> player.getUuid().equals(id))); // died or got away
        fighters.forEach(player -> keepIn(player, pupil, fight));
        if (fight.phase == Phase.INTRO) {
            intro(world, pupil, fight);
            return;
        }
        Phase phase = phaseFor(pupil);
        if (fight.shiftAge > 0) { // spinning up in the spiral; the new phase starts at the burst
            IllusionerShift.tick(world, pupil, arena, fight.shiftAge, fight.shiftFrom);
            if (fight.shiftAge == IllusionerShift.BURST && phase.ordinal() > fight.phase.ordinal()) {
                changePhase(world, pupil, fight, phase);
            }
            if (++fight.shiftAge > IllusionerShift.TICKS) {
                fight.shiftAge = 0;
            }
            return;
        }
        if (phase.ordinal() > fight.phase.ordinal()) {
            fight.shiftAge = 1;
            fight.shiftFrom = pupil.getPos();
            return;
        }
        if (fight.age % 10 == 0) {
            ServerPlayerEntity target = target(world, pupil, arena);
            if (target != null && pupil.getTarget() != target) {
                pupil.setTarget(target);
            }
        }
        if (fight.phase == Phase.ONE) {
            Vec3d spot = Vec3d.ofBottomCenter(fight.home.pos());
            if (pupil.squaredDistanceTo(spot) > 0.25) { // it never leaves the middle
                pupil.refreshPositionAndAngles(spot.x, spot.y, spot.z, pupil.getYaw(), pupil.getPitch());
                pupil.setVelocity(Vec3d.ZERO);
            }
            PupilIceShield.tick(world, pupil, fight.shield, arena);
            if (--fight.pillars <= 0) {
                PupilWaterPillars.start(world, pupil, arena);
                fight.pillars = PILLARS;
            }
            return;
        }
        boolean fast = fight.phase == Phase.THREE;
        keepInside(pupil, arena);
        if (--fight.move <= 0) {
            double angle = world.getRandom().nextDouble() * Math.PI * 2, distance = world.getRandom().nextDouble() * (arena.radius - 5);
            pupil.getNavigation().startMovingTo(arena.centre.x + Math.cos(angle) * distance, arena.floorY + 1, arena.centre.z + Math.sin(angle) * distance, 1.0);
            fight.move = MOVE;
        }
        if (--fight.beam <= 0) {
            ServerPlayerEntity target = target(world, pupil, arena);
            if (target != null) {
                PupilIceBeams.beam(world, pupil, target, BEAM_DAMAGE, true);
            }
            fight.beam = fast ? BEAM_FAST : BEAM;
        }
        if (--fight.balls <= 0) {
            PupilIceBalls.start(world, pupil, arena);
            fight.balls = BALLS;
        }
        if (--fight.wave <= 0) {
            ServerPlayerEntity target = target(world, pupil, arena);
            if (target != null) {
                PupilWaterWave.start(world, pupil, target, arena);
            }
            fight.wave = WAVE;
        }
        if (--fight.banner <= 0) {
            PupilIceBeams.banner(world, pupil);
            fight.banner = fast ? BANNER_FAST : BANNER;
        }
        if (--fight.rain <= 0) {
            PupilIceRain.start(world, pupil, arena);
            fight.rain = RAIN;
        }
        if (--fight.snowballs <= 0) {
            PupilSnowballs.start(world, pupil, arena, fast);
            fight.snowballs = fast ? SNOWBALLS_FAST : SNOWBALLS;
        }
        if (fast) {
            PupilSnowfall.tick(world, arena);
        }
        if (fight.clones != null) {
            PupilClones.tick(world, pupil, fight.clones, arena);
        }
    }

    // Circle spreads (a ring a tick), the roof comes down layer by layer, the ice blast throws everyone out, phase 1 starts.
    private static void intro(ServerWorld world, MobEntity pupil, Fight fight) {
        PupilArena arena = fight.arena;
        int age = fight.age;
        if (age <= arena.radius) {
            arena.placeRing(age);
            if (age % 4 == 0) {
                CoppercaDisplays.playSound(world, arena.surface(arena.centre.x, arena.centre.z), "minecraft:block.glass.place", 2F, 0.5F + age * 0.04F);
            }
        }
        if (!fight.roofDown && age >= ROOF_START && (age - ROOF_START) % ROOF_LAYER_TICKS == 0 && !arena.removeRoofLayer()) {
            fight.roofDown = true;
            fight.blastAt = Math.max(age, arena.radius) + BLAST_DELAY;
        }
        if (age == fight.blastAt) {
            blast(world, pupil, arena);
        }
        if (fight.blastAt > 0 && age == fight.blastAt + PHASE_ONE_DELAY) {
            fight.phase = Phase.ONE;
            pupil.setAiDisabled(false);
            fight.shield = PupilIceShield.create(world, pupil);
        }
    }

    // The opening ice blast: everyone on the circle slides out to its edge.
    private static void blast(ServerWorld world, MobEntity pupil, PupilArena arena) {
        Vec3d centre = pupil.getPos();
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y + 1, centre.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 60; i++) { // a ring of snow flying outwards (count 0 = velocity mode)
            double angle = i * 2 * Math.PI / 60, cos = Math.cos(angle), sin = Math.sin(angle);
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, centre.x + cos, centre.y + 0.5, centre.z + sin, 0, cos, 0.02, sin, 1.2);
        }
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.generic.explode", 3F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.player.hurt_freeze", 3F, 0.5F);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, arena.centre, arena.radius + 2)) {
            if (!PupilPull.isPulled(player)) {
                PupilPull.start(player, 1.2, arena.surface(player.getX(), player.getZ()), arena.towerSpot(player.getPos(), EDGE));
            }
        }
    }

    // Below the tower top inside it, or not in the fight yet but within its reach: lifted to the top. Left the circle (fell,
    // knocked or flown off): the ice hand slams them back into the middle.
    private static void keepIn(ServerPlayerEntity player, MobEntity pupil, Fight fight) {
        PupilArena arena = fight.arena;
        if (PupilPull.isPulled(player)) {
            return;
        }
        UUID id = player.getUuid();
        if (arena.onCircle(player.getPos())) {
            fight.inside.add(id);
        } else if ((player.getY() < arena.floorY - 1.5 && arena.inTower(player)) || (!fight.inside.contains(id) && arena.inReach(player))) {
            lift(player, arena);
            fight.inside.add(id);
        } else if (fight.inside.contains(id)) {
            PupilIceHand.grab(player, pupil, arena);
        }
    }

    private static void lift(ServerPlayerEntity player, PupilArena arena) {
        lift(player, arena, 2.5);
    }

    // Brought onto the circle, 'distance' out from the middle (also The Illusioner's fight, 3 out).
    public static void lift(ServerPlayerEntity player, PupilArena arena, double distance) {
        Vec3d spot = arena.towerSpot(player.getPos(), distance);
        player.networkHandler.requestTeleport(new PlayerPosition(spot, Vec3d.ZERO, 0, 0), PositionFlag.ROT);
        player.onLanding();
        CoppercaDisplays.particle(player.getWorld(), ParticleTypes.SNOWFLAKE, spot.x, spot.y + 1, spot.z, 20, 0.4, 0.8, 0.4, 0.05);
        CoppercaDisplays.playSound(player.getWorld(), spot, "minecraft:entity.illusioner.mirror_move", 1.5F, 1F);
    }

    private static Phase phaseFor(MobEntity pupil) {
        float health = pupil.getHealth() / pupil.getMaxHealth();
        return health > 0.5F ? Phase.ONE : health > 0.25F ? Phase.TWO : Phase.THREE;
    }

    private static void changePhase(ServerWorld world, MobEntity pupil, Fight fight, Phase phase) {
        if (fight.phase == Phase.ONE) { // shield gone for good, it starts moving
            PupilIceShield.shatter(world, fight.shield);
            removeModifier(pupil, EntityAttributes.MOVEMENT_SPEED, ROOTED_ID);
            fight.beam = 60;
            fight.banner = 160;
            fight.rain = 100;
            fight.balls = 80;
            fight.wave = 140;
            fight.snowballs = 100;
            CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:entity.evoker.prepare_wololo", 3F, 0.6F);
            CoppercaDisplays.playSound(world, pupil.getPos(), "minecraft:block.glass.break", 3F, 0.5F);
        }
        if (phase == Phase.THREE) {
            fight.clones = PupilClones.split(world, pupil, fight.arena);
            fight.beam = Math.min(fight.beam, BEAM_FAST);
            fight.banner = Math.min(fight.banner, BANNER_FAST);
            fight.snowballs = Math.min(fight.snowballs, SNOWBALLS_FAST);
        }
        fight.phase = phase;
    }

    private static void onDeath(ServerWorld world, MobEntity pupil) {
        IDLE.remove(pupil.getUuid());
        PupilArena.register(pupil.getUuid(), null);
        BossSaves.hold(pupil.getUuid(), false);
        Fight fight = FIGHTS.remove(pupil.getUuid());
        if (fight == null) { // killed outside a fight (/kill): the loot drops where it stood
            PupilDeath.drop(world, TAG, pupil.getPos());
            return;
        }
        endAttacks(world, fight);
        PupilDeath.start(world, fight.arena, TAG);
    }

    // Fight over without a winner: everything back as it was (pupil null if it unloaded).
    private static void reset(Fight fight, MobEntity pupil) {
        FIGHTS.remove(fight.id);
        PupilArena.register(fight.id, null);
        if (fight.paused) {
            freeze(fight.world, fight, false);
        }
        BossSaves.hold(fight.id, false);
        endAttacks(fight.world, fight);
        fight.arena.restoreNow();
        pupil.removeAttached(FIGHT);
        resetPupil(pupil, fight.home);
    }

    private static void endAttacks(ServerWorld world, Fight fight) {
        if (fight.shield != null) {
            PupilIceShield.shatter(world, fight.shield);
        }
        if (fight.clones != null) {
            PupilClones.clear(world, fight.clones);
        }
        PupilIceHand.clear(world, fight.id);
        PupilSnowballs.clear(world, fight.id);
        PupilIceBeams.clear(world, fight.id); // puts the banner back on its head
        PupilIceRain.clear(world, fight.id);
        PupilWaterPillars.clear(world, fight.id);
        PupilIceBalls.clear(world, fight.id);
        PupilWaterWave.clear(world, fight.id);
        PupilMinions.clear(world, fight.id, fight.arena.box());
    }

    // The Illusioner's banner on its head (the one it drops); the structure's evoker comes without one.
    private static void wearBanner(ServerWorld world, MobEntity pupil) {
        ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), JsonParser.parseString(ScoutParties.ILLUSIONER_BANNER))
                .resultOrPartial(error -> Structuresexpanded.LOGGER.error("Bad Illusioner banner: {}", error))
                .ifPresent(banner -> {
                    pupil.equipStack(EquipmentSlot.HEAD, banner);
                    pupil.setEquipmentDropChance(EquipmentSlot.HEAD, 0); // its loot has its own copy
                });
    }

    // Back in its room at full health, waiting.
    private static Home resetPupil(MobEntity pupil, Home home) {
        Vec3d spot = Vec3d.ofBottomCenter(home.pos());
        pupil.refreshPositionAndAngles(spot.x, spot.y, spot.z, pupil.getYaw(), 0);
        pupil.setVelocity(Vec3d.ZERO);
        pupil.getNavigation().stop();
        pupil.setTarget(null);
        pupil.setAiDisabled(false);
        pupil.setHealth(pupil.getMaxHealth());
        removeModifier(pupil, EntityAttributes.MOVEMENT_SPEED, ROOTED_ID);
        removeModifier(pupil, EntityAttributes.FOLLOW_RANGE, RANGE_ID);
        Home whole = new Home(home.pos(), List.of());
        pupil.setAttached(HOME, whole);
        return whole;
    }

    // The nearest survival player on (or around) the circle.
    @Nullable
    static ServerPlayerEntity target(ServerWorld world, MobEntity mob, PupilArena arena) {
        return (ServerPlayerEntity) world.getClosestPlayer(mob.getX(), mob.getY(), mob.getZ(), FIGHT_RANGE,
                entity -> entity instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)
                        && arena.horizontalDistance(player.getPos()) <= arena.radius + 6);
    }

    // A point moved onto the circle (inside its edge), at standing height.
    static Vec3d inside(PupilArena arena, Vec3d pos) {
        double distance = arena.horizontalDistance(pos), max = arena.radius - 2.5;
        Vec3d spot = distance <= max ? pos : arena.towerSpot(pos, max);
        return arena.surface(spot.x, spot.z);
    }

    // The Pupil and its clones can't leave the circle or fall off it.
    static void keepInside(MobEntity mob, PupilArena arena) {
        if (arena.horizontalDistance(mob.getPos()) <= arena.radius - 2 && mob.getY() >= arena.floorY + 0.5) {
            return;
        }
        Vec3d spot = inside(arena, mob.getPos());
        mob.refreshPositionAndAngles(spot.x, spot.y, spot.z, mob.getYaw(), mob.getPitch());
        mob.setVelocity(Vec3d.ZERO);
        mob.getNavigation().stop();
    }

    private static void modifier(MobEntity mob, RegistryEntry<EntityAttribute> attribute,
                                 Identifier id, double value, EntityAttributeModifier.Operation operation) {
        EntityAttributeInstance instance = mob.getAttributeInstance(attribute);
        if (instance != null) {
            instance.overwritePersistentModifier(new EntityAttributeModifier(id, value, operation));
        }
    }

    private static void removeModifier(MobEntity mob, RegistryEntry<EntityAttribute> attribute, Identifier id) {
        EntityAttributeInstance instance = mob.getAttributeInstance(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }
}
