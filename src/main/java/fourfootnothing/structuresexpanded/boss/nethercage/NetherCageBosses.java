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

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Nether cage piglin brutes (tags porky, piggy, pigspeare, pigticus). Stats + bars: StructureBosses; lock: NetherCageLock;
// attacks: PiglinFireBlast, PiglinAxes, PorkyLasers, PorkySweep, PiggyGrab, PigspeareDash, PigspeareTrail, PigticusRipple, PigticusPiglins; blazes: NetherCageBlazes. They wait (no AI, can't be hurt) on their perches; once a survival player
// is inside the cage they drop one by one (Porky, Piggy, Pigspeare, Pigticus) by breaking the block under them, landing with a fire blast.
// Only the one fighting can be hurt and it can't leave the cage. Nobody inside for 1s: reset (survivors back on their perches, full HP).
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

    private static final class Cage {
        final ServerWorld world;
        final BlockBox box;
        final Box inside;
        final Map<UUID, Perch> members = new HashMap<>(); // living piglins
        boolean active;
        @Nullable UUID current; // the one out fighting
        boolean shooting;       // a piglin fell: the blazes shoot until the next one drops
        int startAt;            // index in ORDER the next fight starts from (bossphase command), the ones before come last
        int delay;
        int empty;

        Cage(ServerWorld world, BlockBox box) {
            this.world = world;
            this.box = box;
            this.inside = new Box(box.getMinX() + INSET, box.getMinY(), box.getMinZ() + INSET,
                    box.getMaxX() + 1 - INSET, box.getMinY() + INSIDE_HEIGHT, box.getMaxZ() + 1 - INSET);
        }
    }

    // Ticks until each attack of the piglin that's fighting.
    private static final class Fight {
        boolean falling;
        int air;
        int attack = FIRST_ATTACK;
        int slam = FIRST_SLAM;
        int lasers = FIRST_LASERS, sweep = FIRST_SWEEP, grab = FIRST_GRAB, ripple = FIRST_RIPPLE, piglins = PIGLIN_INTERVAL;
        int axes;
        int axeDelay;

        Fight(boolean falling) {
            this.falling = falling;
        }
    }

    private static final Map<Key, Cage> CAGES = new HashMap<>();
    private static final Map<UUID, Cage> CAGE_OF = new HashMap<>();
    private static final Set<UUID> NO_CAGE = new HashSet<>(); // summoned elsewhere: a normal structure boss (attacks while engaged)
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    // Debug overlay: the fighting piglin's attacks.
    public static String timers(MobEntity piglin) {
        Fight fight = FIGHTS.get(piglin.getUuid());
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

    // Attacks under way end (its fight is over or it fell).
    private static void stopAttacks(UUID id) {
        PigspeareDash.stop(id);
        PigspeareTrail.stop(id);
        PorkyLasers.stop(id);
        PorkySweep.stop(id);
        PiggyGrab.stop(id);
        PigticusRipple.stop(id);
        PigticusPiglins.stop(id);
    }

    public static void register() {
        NetherCageLock.register();
    }

    public static void clear() {
        CAGES.clear();
        CAGE_OF.clear();
        NO_CAGE.clear();
        FIGHTS.clear();
        PigspeareDash.clear();
        PigspeareTrail.clear();
        PorkyLasers.clear();
        PorkySweep.clear();
        PiggyGrab.clear();
        PigticusRipple.clear();
        PigticusPiglins.clear();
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
        return cage != null && !entity.getUuid().equals(cage.current);
    }

    // Attacks + boss bar: the cage's current fighter, or an engaged piglin outside a cage.
    public static boolean isFighting(MobEntity piglin, boolean engaged) {
        Cage cage = CAGE_OF.get(piglin.getUuid());
        return cage != null ? piglin.getUuid().equals(cage.current) : engaged;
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
            if (!cage.active || cage.world != player.getWorld()) {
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
            FIGHTS.remove(piglin.getUuid());
            stopAttacks(piglin.getUuid());
            return;
        }
        Fight fight = FIGHTS.computeIfAbsent(piglin.getUuid(), id -> new Fight(cage != null));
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
                PorkyLasers.tick(piglin, world);
                PorkySweep.tick(piglin, world);
                if (--fight.lasers <= 0) {
                    PorkyLasers.start(piglin, world);
                    fight.lasers = LASER_INTERVAL;
                }
                if (--fight.sweep <= 0) {
                    PorkySweep.start(piglin, world);
                    fight.sweep = SWEEP_INTERVAL;
                }
            }
            case PIGGY_TAG -> {
                PiggyGrab.tick(piglin, world, inside);
                if (--fight.grab <= 0) {
                    PiggyGrab.start(piglin, world);
                    fight.grab = GRAB_INTERVAL;
                }
            }
            case PIGSPEARE_TAG -> {
                PigspeareDash.tick(piglin, world);
                PigspeareTrail.tick(piglin, world);
            }
            default -> {
                PigticusRipple.tick(piglin, world);
                if (--fight.ripple <= 0) {
                    PigticusRipple.start(piglin, world);
                    fight.ripple = RIPPLE_INTERVAL;
                }
                if (--fight.piglins <= 0) {
                    PigticusPiglins.spawn(piglin, world);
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
            case PIGSPEARE_TAG -> PigspeareDash.start(piglin, world);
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
        cage = CAGES.computeIfAbsent(new Key(world, box), key -> new Cage(world, key.box()));
        cage.members.put(id, perch);
        CAGE_OF.put(id, cage);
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
            cage.members.keySet().removeIf(id -> {
                boolean gone = !(world.getEntity(id) instanceof MobEntity piglin) || !piglin.isAlive(); // dead or unloaded
                if (gone) {
                    CAGE_OF.remove(id);
                }
                return gone;
            });
            if (cage.current != null && !cage.members.containsKey(cage.current)) {
                FIGHTS.remove(cage.current);
                stopAttacks(cage.current);
                cage.current = null; // fell: the next one drops after a pause
                cage.shooting = true;
                cage.delay = NEXT_DELAY;
            }
            if (cage.members.isEmpty()) {
                if (cage.active) {
                    CoppercaDisplays.playSound(world, cage.inside.getCenter(), "minecraft:block.vault.open_shutter", 2F, 0.8F); // chests unlocked
                    killTheRest(world, cage);
                }
                it.remove();
                continue;
            }
            boolean someoneInside = !world.getPlayers(player -> CoppercaDisplays.isFighter(player) && cage.inside.contains(player.getPos())).isEmpty();
            if (!cage.active) {
                perchAll(world, cage);
                if (world.getTime() % 40 == 0) {
                    NetherCageBlazes.wake(world, cage.inside); // also after a restart mid-fight
                }
                if (someoneInside) {
                    cage.active = true;
                    cage.delay = START_DELAY;
                    cage.empty = 0;
                    world.getEntitiesByClass(MagmaCubeEntity.class, Box.from(cage.box), LivingEntity::isAlive).forEach(cube -> cube.kill(world));
                }
            } else if (!someoneInside) {
                calmArena(world, cage);
                if (++cage.empty >= LEAVE_GRACE) {
                    reset(cage);
                }
            } else {
                calmArena(world, cage);
                cage.empty = 0;
                if (cage.current == null && --cage.delay <= 0) {
                    release(world, cage);
                }
            }
        }
    }

    // During a fight: magma cubes (spawner, splits) vanish, and the blazes inside the cage are silent and only shoot between two piglins.
    private static void calmArena(ServerWorld world, Cage cage) {
        world.getEntitiesByClass(MagmaCubeEntity.class, Box.from(cage.box), LivingEntity::isAlive).forEach(MagmaCubeEntity::discard);
        NetherCageBlazes.tick(world, cage.inside, cage.shooting && cage.current == null);
    }

    // /structuresexpanded bossphase: the fight stops and the next one starts from this piglin. False if it isn't in a cage.
    public static boolean startFrom(MobEntity piglin, int index) {
        Cage cage = CAGE_OF.get(piglin.getUuid());
        if (cage == null) {
            return false;
        }
        reset(cage);
        cage.startAt = index;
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
        cage.active = false;
        cage.shooting = false;
        if (cage.current != null) {
            FIGHTS.remove(cage.current);
            stopAttacks(cage.current);
            cage.current = null;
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
        for (String tag : ORDER.subList(cage.startAt, ORDER.size())) {
            for (Map.Entry<UUID, Perch> member : cage.members.entrySet()) {
                if (world.getEntity(member.getKey()) instanceof MobEntity piglin && piglin.getCommandTags().contains(tag)) {
                    cage.current = piglin.getUuid();
                    cage.shooting = false;
                    FIGHTS.put(piglin.getUuid(), new Fight(true));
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
        if (cage.startAt > 0) { // the rest were skipped
            cage.startAt = 0;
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
