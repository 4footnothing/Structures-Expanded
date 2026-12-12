package fourfootnothing.structuresexpanded.boss.illagossa;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Illagossa's scout airships (template illager_airship/illager_airship_scout, built from block displays: nothing on it can be broken,
// built on or blown up). In her fight one flies in alongside her ship and parks GAP blocks out, its ochre froglight level with a
// top-row cannon, then beams heals at her (never past her phase's top). That cannon glows: using it (its tripwire hook) fires a TNT
// shot that blows the scout apart and kills its pillagers. The next one comes SPAWN_DELAY after the last one is gone; phase 4 has two.
// Kept in her saved fight (IllagossaBoss.Fight): its cannon, spot, turn, flight and crew; its blocks are made again from the template on load.
public class IllagossaScouts {

    static final String CREW_TAG = "illagossa_scout";
    private static final String GLOW_TAG = "illagossa_scout_glow";
    private static final Identifier TEMPLATE = Structuresexpanded.id("illager_airship/illager_airship_scout");
    private static final String ADVANCEMENT = "sky/scout_shootdown";
    private static final int SHOOTDOWNS = 10; // advancement criteria "1".."10"

    private static final int[] SPAWN_DELAY = {600, 600, 360, 360}; // per phase, counted from the fight start / the last scout's end
    private static final int[] SCOUTS = {1, 1, 1, 2}; // at once; phase 4's two park on opposite sides
    private static final int MAX_SCOUTS = 2;
    private static final float[] HEAL_PER_SECOND = {0.00375F, 0.0075F, 0.00375F, 0.00375F}; // of her max health, per scout; stronger in her 2nd phase
    private static final float[] HEAL_CAP = {1F, 0.75F, 0.5F, 0.25F}; // she never heals past her phase's top
    private static final int GAP = 15; // open air between the cannon tip and the scout
    private static final double FLY_DISTANCE = 48, FLY_RISE = 8;
    private static final int FLY_TICKS = 100, BEAM_INTERVAL = 4, HEAL_INTERVAL = 10;
    private static final double SHOT_SPEED = 1.2, SHOT_GRAVITY = 0.02;
    private static final int OCHRE = 0xF2B33D;
    private static final DustParticleEffect BEAM = CoppercaDisplays.dust(OCHRE, 1.3F);
    private static final int BARREL = 4; // cannon blocks behind the tip

    private record Part(UUID id, Vec3d offset) { // offset from the froglight's centre
        static final Codec<Part> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("id").forGetter(Part::id),
                Vec3d.CODEC.fieldOf("offset").forGetter(Part::offset)
        ).apply(instance, Part::new));
    }

    private static final class Scout {
        static final Codec<Scout> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("cannon").forGetter(scout -> scout.cannon.tip()),
                Direction.CODEC.fieldOf("facing").forGetter(scout -> scout.cannon.facing()),
                Vec3d.CODEC.fieldOf("park").forGetter(scout -> scout.park),
                Vec3d.CODEC.fieldOf("fly_from").forGetter(scout -> scout.flyFrom),
                BlockRotation.CODEC.fieldOf("rotation").forGetter(scout -> scout.rotation),
                Codec.INT.fieldOf("age").forGetter(scout -> scout.age),
                Codec.INT.fieldOf("fuse").forGetter(scout -> scout.fuse),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("shooter").forGetter(scout -> Optional.ofNullable(scout.shooter)),
                Part.CODEC.listOf().fieldOf("crew").forGetter(scout -> scout.crew),
                Uuids.INT_STREAM_CODEC.listOf().optionalFieldOf("displays", List.of()).forGetter(Scout::displays)
        ).apply(instance, (tip, facing, park, flyFrom, rotation, age, fuse, shooter, crew, displays) -> {
            Scout scout = new Scout(null, new IllagossaCannons.Cannon(tip, facing), park, flyFrom, rotation);
            scout.age = age;
            scout.fuse = fuse;
            scout.shooter = shooter.orElse(null);
            scout.crew.addAll(crew);
            scout.old = displays;
            crew.forEach(part -> CREW.add(part.id())); // its pillagers aren't leftovers
            scout.at = age < FLY_TICKS ? flying(park, flyFrom, age) : park;
            scout.loaded = true;
            return scout;
        }));

        ServerWorld world; // null: read from a save, set on its first tick
        final IllagossaCannons.Cannon cannon;
        final Vec3d park, flyFrom; // froglight centre when parked; where it starts, relative to park
        final BlockRotation rotation; // of the template
        final List<Part> blocks = new ArrayList<>(), crew = new ArrayList<>();
        final Set<BlockPos> trigger = new HashSet<>(); // the cannon's blocks + its tripwire hook
        final List<UUID> glow = new ArrayList<>();
        @Nullable BlockBox box; // once parked: no building in it
        Vec3d at;
        int age, fuse = -1; // fuse: ticks until the TNT shot lands
        @Nullable UUID shell, shooter;
        boolean loaded; // read from a save: its blocks (displays aren't saved) are made again
        List<UUID> old = List.of(); // its displays when saved: they go then (still there if only she unloaded)

        Scout(ServerWorld world, IllagossaCannons.Cannon cannon, Vec3d park, Vec3d flyFrom, BlockRotation rotation) {
            this.world = world;
            this.cannon = cannon;
            this.park = park;
            this.flyFrom = flyFrom;
            this.rotation = rotation;
            this.at = park.add(flyFrom);
        }

        boolean parked() {
            return age >= FLY_TICKS && fuse < 0;
        }

        List<UUID> displays() {
            if (loaded) {
                return old;
            }
            List<UUID> ids = new ArrayList<>(glow);
            blocks.forEach(part -> ids.add(part.id()));
            return ids;
        }

        // The displays it had when saved go (made again by restore).
        void dropOld() {
            old.forEach(id -> CoppercaDisplays.discard(world, id));
            old = List.of();
        }
    }

    static final class Scouting { // one slot per scout at once, each with its own wait
        static final Codec<Scouting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("wait").forGetter(scouting -> Arrays.stream(scouting.wait).boxed().toList()),
                Scout.CODEC.optionalFieldOf("scout_0").forGetter(scouting -> Optional.ofNullable(scouting.scouts[0])),
                Scout.CODEC.optionalFieldOf("scout_1").forGetter(scouting -> Optional.ofNullable(scouting.scouts[1]))
        ).apply(instance, (wait, first, second) -> {
            Scouting scouting = new Scouting();
            for (int i = 0; i < Math.min(MAX_SCOUTS, wait.size()); i++) {
                scouting.wait[i] = wait.get(i);
            }
            scouting.scouts[0] = first.orElse(null);
            scouting.scouts[1] = second.orElse(null);
            return scouting;
        }));

        final int[] wait = new int[MAX_SCOUTS];
        final Scout[] scouts = new Scout[MAX_SCOUTS];
    }

    private record Pending(ServerWorld world, UUID id, long at) {
    }

    private static final Map<UUID, Scouting> ACTIVE = new HashMap<>(); // ticking Illagossas -> their scouts (cannon triggers, no building)
    private static final Set<UUID> CREW = new HashSet<>(); // scout pillagers of known scouts; any other with CREW_TAG is a leftover
    private static final List<Pending> PENDING = new ArrayList<>(); // loaded scout pillagers, checked a little later (their Illagossa may load after them)
    private static final int LEFTOVER_CHECK = 100;
    private static final double LEFTOVER_RANGE = 96; // an Illagossa this near has loaded her scouts' crews

    static void register() {
        CoppercaDisplays.registerTag(GLOW_TAG);
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getCommandTags().contains(CREW_TAG)) {
                PENDING.add(new Pending(world, entity.getUuid(), world.getTime() + LEFTOVER_CHECK));
            }
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient() || player.isSpectator() || !(player instanceof ServerPlayerEntity shooter)) {
                return ActionResult.PASS;
            }
            for (Map.Entry<UUID, Scouting> entry : ACTIVE.entrySet()) {
                for (Scout scout : entry.getValue().scouts) {
                    if (scout != null && scout.world == world && scout.parked() && scout.trigger.contains(hit.getBlockPos())) {
                        fire(scout, shooter, scout.world.getEntity(entry.getKey()));
                        return ActionResult.SUCCESS;
                    }
                }
            }
            return ActionResult.PASS;
        });
    }

    static void clear() {
        ACTIVE.clear();
        CREW.clear();
        PENDING.clear();
    }

    // Scout pillagers that no saved scout claims, a while after loading, with an Illagossa loaded near (she claims hers as she loads): left
    // over. With none near they're checked again later.
    static void tickWorld(ServerWorld world) {
        List<Pending> again = new ArrayList<>();
        PENDING.removeIf(pending -> {
            if (pending.world() != world || world.getTime() < pending.at()) {
                return false;
            }
            Entity pillager = world.getEntity(pending.id());
            if (pillager != null && !CREW.contains(pending.id())) {
                if (world.getEntitiesByClass(MobEntity.class, pillager.getBoundingBox().expand(LEFTOVER_RANGE), IllagossaBoss::isIllagossa).isEmpty()) {
                    again.add(new Pending(world, pending.id(), world.getTime() + LEFTOVER_CHECK));
                } else {
                    pillager.discard();
                }
            }
            return true;
        });
        PENDING.addAll(again);
    }

    // Fight over (walked away: the scouts just go) or she unloaded (null: they stay in her saved fight).
    static void end(UUID id, @Nullable MobEntity boss, @Nullable Scouting scouting) {
        ACTIVE.remove(id);
        if (scouting != null && boss != null && boss.getWorld() instanceof ServerWorld world) {
            for (int i = 0; i < MAX_SCOUTS; i++) {
                if (scouting.scouts[i] != null) {
                    if (scouting.scouts[i].world == null) { // read from a save, not ticked yet (her fight was paused)
                        scouting.scouts[i].world = world;
                    }
                    remove(scouting.scouts[i]);
                }
                scouting.scouts[i] = null;
            }
        }
    }

    // She died: her scouts blow up with her (nobody's shootdown); ones read from a save that never ticked (paused) are made first.
    static void onDeath(MobEntity boss, @Nullable Scouting scouting) {
        ACTIVE.remove(boss.getUuid());
        if (scouting != null && boss.getWorld() instanceof ServerWorld world) {
            for (Scout scout : scouting.scouts) {
                if (scout != null) {
                    if (scout.loaded) {
                        restore(world, scout);
                    }
                    blowUp(scout);
                }
            }
        }
    }

    // Survival players can't build inside a parked scout (BossArenas.blocksBuilding), unless her fight is paused.
    public static boolean guards(World world, BlockPos pos) {
        for (Map.Entry<UUID, Scouting> entry : ACTIVE.entrySet()) {
            if (BossSaves.isPaused(entry.getKey())) {
                continue;
            }
            for (Scout scout : entry.getValue().scouts) {
                if (scout != null && scout.world == world && scout.box != null && scout.box.contains(pos)) {
                    return true;
                }
            }
        }
        return false;
    }

    // Every tick of her fight (IllagossaBoss).
    static void tick(MobEntity boss, ServerWorld world, IllagossaBoss.Ship ship, int phase, Scouting scouting) {
        ACTIVE.put(boss.getUuid(), scouting);
        for (Scout scout : scouting.scouts) {
            if (scout != null && scout.loaded) {
                restore(world, scout);
            }
        }
        for (int i = 0; i < SCOUTS[phase]; i++) {
            Scout scout = scouting.scouts[i];
            if (scout == null) {
                if (++scouting.wait[i] >= SPAWN_DELAY[phase]) {
                    scouting.wait[i] = 0;
                    scouting.scouts[i] = spawn(world, ship, scouting.scouts[MAX_SCOUTS - 1 - i]);
                }
            } else if (tickScout(boss, world, scout, phase)) {
                scouting.scouts[i] = null;
            }
        }
    }

    // True once it's blown up.
    private static boolean tickScout(MobEntity boss, ServerWorld world, Scout scout, int phase) {
        if (scout.fuse >= 0) {
            if (--scout.fuse > 0) {
                return false;
            }
            CoppercaDisplays.discard(world, scout.shell);
            blowUp(scout);
            credit(world, scout.shooter);
            return true;
        }
        if (scout.age < FLY_TICKS) {
            scout.age++;
            moveTo(scout, flying(scout.park, scout.flyFrom, scout.age));
            if (scout.age == FLY_TICKS) {
                arrive(scout);
            }
            return false;
        }
        Vec3d target = boss.getPos().add(0, boss.getHeight() * 0.6, 0);
        if (world.getTime() % BEAM_INTERVAL == 0) {
            CoppercaDisplays.line(world, BEAM, scout.at, target, 0.6);
        }
        float cap = HEAL_CAP[phase] * boss.getMaxHealth();
        if (world.getTime() % HEAL_INTERVAL == 0 && boss.getHealth() < cap) {
            boss.setHealth(Math.min(cap, boss.getHealth() + HEAL_PER_SECOND[phase] * boss.getMaxHealth() * HEAL_INTERVAL / 20F));
            CoppercaDisplays.particle(world, ParticleTypes.HAPPY_VILLAGER, target.x, target.y, target.z, 3, 0.4, 0.5, 0.4, 0);
        }
        return false;
    }

    // The froglight's spot this far into its flight in.
    private static Vec3d flying(Vec3d park, Vec3d flyFrom, int age) {
        return park.add(flyFrom.multiply(1 - CoppercaDisplays.easeOut(age / (double) FLY_TICKS)));
    }

    // Read from a save: its blocks again where it is, its cannon glowing again if it was parked (its pillagers were saved with the world).
    private static void restore(ServerWorld world, Scout scout) {
        scout.loaded = false;
        scout.world = world;
        scout.dropOld();
        build(world, scout);
        if (scout.parked()) {
            fixtures(scout);
        }
    }

    // Its template's blocks as displays round the froglight, turned like the scout.
    private static void build(ServerWorld world, Scout scout) {
        Optional<StructureTemplate> template = world.getStructureTemplateManager().getTemplate(TEMPLATE);
        if (template.isEmpty()) {
            return;
        }
        List<StructureTemplate.StructureBlockInfo> infos = ((StructureTemplateAccessor) template.get()).structuresexpanded$getBlockInfoLists().getFirst().getAll();
        BlockPos light = light(template.get(), infos);
        for (StructureTemplate.StructureBlockInfo info : infos) {
            if (info.state().isAir() || info.state().isOf(Blocks.STRUCTURE_VOID)) {
                continue;
            }
            Vec3d offset = rotate(Vec3d.of(info.pos().subtract(light)), scout.rotation);
            UUID id = BossProjectiles.summonBlock(world, scout.at.add(offset), info.state().rotate(scout.rotation), 1F);
            if (world.getEntity(id) instanceof DisplayEntity display) {
                display.setBrightness(null); // lit by the world, not full bright
            }
            scout.blocks.add(new Part(id, offset));
        }
    }

    private static BlockPos light(StructureTemplate template, List<StructureTemplate.StructureBlockInfo> infos) {
        Vec3i size = template.getSize();
        return infos.stream().filter(info -> info.state().isOf(Blocks.OCHRE_FROGLIGHT)).map(StructureTemplate.StructureBlockInfo::pos).findFirst()
                .orElse(new BlockPos(size.getX() / 2, size.getY() / 2, size.getZ() / 2));
    }

    // A scout off to one side of a random top-row cannon, not the other scout's side (null: no cannons or no template).
    @Nullable
    private static Scout spawn(ServerWorld world, IllagossaBoss.Ship ship, @Nullable Scout other) {
        int top = ship.cannons().stream().mapToInt(cannon -> cannon.tip().getY()).max().orElse(0);
        List<IllagossaCannons.Cannon> row = ship.cannons().stream()
                .filter(cannon -> cannon.tip().getY() == top && (other == null || cannon.facing() != other.cannon.facing())).toList();
        Optional<StructureTemplate> template = world.getStructureTemplateManager().getTemplate(TEMPLATE);
        if (row.isEmpty() || template.isEmpty()) {
            return null;
        }
        Random random = world.getRandom();
        IllagossaCannons.Cannon cannon = row.get(random.nextInt(row.size()));
        Direction out = cannon.facing(), ahead = random.nextBoolean() ? out.rotateYClockwise() : out.rotateYCounterclockwise();
        BlockRotation rotation = Arrays.stream(BlockRotation.values()).filter(r -> r.rotate(Direction.WEST) == ahead).findFirst().orElseThrow(); // its bow is the -x end
        StructureTemplateAccessor parts = (StructureTemplateAccessor) template.get();
        List<StructureTemplate.StructureBlockInfo> infos = parts.structuresexpanded$getBlockInfoLists().getFirst().getAll();
        BlockPos light = light(template.get(), infos);

        List<StructureTemplate.StructureBlockInfo> solid = infos.stream().filter(info -> !info.state().isAir() && !info.state().isOf(Blocks.STRUCTURE_VOID)).toList();
        Vec3d inward = Vec3d.of(out.getOpposite().getVector());
        double reach = solid.stream().mapToDouble(info -> rotate(Vec3d.of(info.pos().subtract(light)), rotation).dotProduct(inward)).max().orElse(0);
        Vec3d park = Vec3d.ofCenter(cannon.tip().offset(out, GAP + 1 + (int) reach));
        Scout scout = new Scout(world, cannon, park, Vec3d.of(ahead.getVector()).multiply(-FLY_DISTANCE).add(0, -FLY_RISE, 0), rotation);
        build(world, scout);
        float yaw = out.getOpposite().getPositiveHorizontalDegrees(); // looking at her ship
        for (StructureTemplate.StructureEntityInfo info : parts.structuresexpanded$getEntities()) { // shortcut: every template entity becomes a pillager, read each one's id if the scout template gets other mobs
            Vec3d offset = rotate(info.pos.subtract(Vec3d.ofCenter(light)), rotation);
            PillagerEntity pillager = EntityType.PILLAGER.create(world, SpawnReason.EVENT);
            if (pillager == null) {
                continue;
            }
            Vec3d pos = scout.at.add(offset);
            pillager.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0);
            pillager.setHeadYaw(yaw);
            pillager.initialize(world, world.getLocalDifficulty(BlockPos.ofFloored(pos)), SpawnReason.EVENT, null);
            pillager.setPersistent();
            pillager.setAiDisabled(true); // until it's parked
            pillager.setNoGravity(true); // display blocks hold nobody up
            pillager.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).setBaseValue(0);
            pillager.getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            pillager.addCommandTag(CREW_TAG);
            CREW.add(pillager.getUuid()); // before spawning: ENTITY_LOAD discards unknown ones
            world.spawnEntity(pillager);
            scout.crew.add(new Part(pillager.getUuid(), offset));
        }
        CoppercaDisplays.playSound(world, scout.at, "minecraft:event.raid.horn", 3F, 1.4F);
        return scout;
    }

    // Blocks and crew follow the froglight.
    private static void moveTo(Scout scout, Vec3d at) {
        scout.at = at;
        for (Part part : scout.blocks) {
            CoppercaDisplays.move(scout.world, part.id(), at.add(part.offset()));
        }
        for (Part part : scout.crew) {
            if (scout.world.getEntity(part.id()) instanceof MobEntity mob) {
                Vec3d pos = at.add(part.offset());
                mob.setPosition(pos.x, pos.y, pos.z);
            }
        }
    }

    // Parked: crew wakes up, its cannon glows, nobody can build inside it.
    private static void arrive(Scout scout) {
        for (Part part : scout.crew) {
            if (scout.world.getEntity(part.id()) instanceof MobEntity mob) {
                mob.setAiDisabled(false);
            }
        }
        fixtures(scout);
    }

    // A parked scout's no-building box and its glowing cannon.
    private static void fixtures(Scout scout) {
        ServerWorld world = scout.world;
        scout.box = BlockBox.encompassPositions(scout.blocks.stream().map(part -> BlockPos.ofFloored(scout.at.add(part.offset()))).toList()).orElse(null);
        Direction out = scout.cannon.facing();
        for (int i = 0; i <= BARREL; i++) {
            BlockPos pos = scout.cannon.tip().offset(out, -i);
            if (!world.getBlockState(pos).isAir()) {
                scout.trigger.add(pos);
            }
        }
        BlockPos breech = scout.cannon.tip().offset(out, -BARREL);
        BlockPos.stream(breech.add(-2, -1, -2), breech.add(2, 1, 2)).filter(pos -> world.getBlockState(pos).isOf(Blocks.TRIPWIRE_HOOK))
                .map(BlockPos::toImmutable) // the stream reuses one mutable pos
                .min((a, b) -> Double.compare(a.getSquaredDistance(breech), b.getSquaredDistance(breech)))
                .ifPresent(scout.trigger::add);
        for (BlockPos pos : scout.trigger) {
            UUID id = CoppercaDisplays.summonBlock(world, Vec3d.of(pos), world.getBlockState(pos), GLOW_TAG, new float[] {1.004F, 1.004F, 1.004F}, new float[] {-0.002F, -0.002F, -0.002F});
            if (world.getEntity(id) instanceof DisplayEntity display) {
                display.setGlowing(true);
                display.setGlowColorOverride(OCHRE);
            }
            scout.glow.add(id);
        }
    }

    private static final BossProjectiles.Kind SHELL = BossProjectiles.kind("illagossa_scout_shell", (world, owner, player, impact, data) -> {
    }, (world, owner, impact, data) -> {
    }); // the scout's own fuse blows it up

    // Its cannon fires a TNT shot straight at the froglight.
    private static void fire(Scout scout, ServerPlayerEntity shooter, @Nullable Entity boss) {
        ServerWorld world = scout.world;
        IllagossaCannons.fire(world, scout.cannon, false);
        scout.glow.forEach(id -> CoppercaDisplays.discard(world, id));
        scout.glow.clear();
        Vec3d from = scout.cannon.muzzle();
        int ticks = BossProjectiles.flightTicks(from, scout.at, SHOT_SPEED, 4, 40);
        scout.shell = BossProjectiles.summonBlock(world, from, Blocks.TNT.getDefaultState(), 0.6F);
        // hers: it waits while her fight is paused, like its fuse
        BossProjectiles.launch(world, SHELL, boss, new NbtCompound(), scout.shell, 0.6F, 0.4F, from, BossProjectiles.aim(from, scout.at, ticks, SHOT_GRAVITY),
                SHOT_GRAVITY, false);
        scout.fuse = ticks;
        scout.shooter = shooter.getUuid();
    }

    // Boom: its blocks fly everywhere, its pillagers die.
    private static void blowUp(Scout scout) {
        ServerWorld world = scout.world;
        Vec3d at = scout.at;
        Random random = world.getRandom();
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 2, 1.5, 1, 1.5, 0);
        CoppercaDisplays.particle(world, ParticleTypes.FLAME, at.x, at.y, at.z, 40, 2, 1.5, 2, 0.15);
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 30, 2.5, 2, 2.5, 0.08);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 5F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.firework_rocket.large_blast", 4F, 0.6F);
        for (Part part : scout.blocks) {
            Vec3d pos = at.add(part.offset());
            Vec3d velocity = part.offset().normalize().multiply(0.3 + random.nextDouble() * 0.5)
                    .add((random.nextDouble() - 0.5) * 0.3, 0.2 + random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.3);
            BossProjectiles.launch(world, part.id(), true, 1F, 0.15F + random.nextFloat() * 0.35F, pos, velocity, 0.05, (w, hit, impact) -> {
            }, (w, impact) -> {
            });
        }
        for (Part part : scout.crew) {
            CREW.remove(part.id());
            if (world.getEntity(part.id()) instanceof MobEntity mob && mob.isAlive()) {
                mob.kill(world);
            }
        }
        scout.glow.forEach(id -> CoppercaDisplays.discard(world, id));
    }

    // Gone without a trace.
    private static void remove(Scout scout) {
        ServerWorld world = scout.world;
        scout.dropOld();
        scout.blocks.forEach(part -> CoppercaDisplays.discard(world, part.id()));
        scout.glow.forEach(id -> CoppercaDisplays.discard(world, id));
        CoppercaDisplays.discard(world, scout.shell);
        for (Part part : scout.crew) {
            CREW.remove(part.id());
            if (world.getEntity(part.id()) instanceof MobEntity mob) {
                mob.discard();
            }
        }
    }

    // One more of the 10 shootdowns for whoever fired the cannon.
    private static void credit(ServerWorld world, @Nullable UUID shooter) {
        ServerPlayerEntity player = shooter == null ? null : world.getServer().getPlayerManager().getPlayer(shooter);
        AdvancementEntry advancement = world.getServer().getAdvancementLoader().get(Structuresexpanded.id(ADVANCEMENT));
        if (player == null || advancement == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancementTracker().getProgress(advancement);
        for (int i = 1; i <= SHOOTDOWNS; i++) {
            if (!progress.getCriterionProgress(String.valueOf(i)).isObtained()) {
                player.getAdvancementTracker().grantCriterion(advancement, String.valueOf(i));
                return;
            }
        }
    }

    // A template offset turned like the scout (same as BlockPos.rotate).
    private static Vec3d rotate(Vec3d v, BlockRotation rotation) {
        return switch (rotation) {
            case NONE -> v;
            case CLOCKWISE_90 -> new Vec3d(-v.z, v.y, v.x);
            case CLOCKWISE_180 -> new Vec3d(-v.x, v.y, -v.z);
            case COUNTERCLOCKWISE_90 -> new Vec3d(v.z, v.y, -v.x);
        };
    }
}
