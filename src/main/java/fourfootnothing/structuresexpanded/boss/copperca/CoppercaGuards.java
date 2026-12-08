package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.Oxidizable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Phase 5: a guard (template copper_temple/copper_temple_guard, block displays) rises behind each side of the temple while screens
// shake to a tomb door's grind, then they circle it. Every 7s they lose a stage of oxidation; bare, their froglights turn ochre. After
// 3s more they fire one by one: a boom, then a giant copper block at a player per stage until they're fully oxidized; then that guard
// flies over a player, marks the ground under it for 3s and slams down on it before flying back. After all four it starts over.
// The blocks smash into the ground and make it bounce (RaverphalasRoar.popAround). Each guard's blocks ride one of them, so moving a
// guard is one entity update, not 100; they sit on its axis, offset by their transformation, so turning them all turns the guard.
public class CoppercaGuards {

    private static final String TAG = "copperca_guard";
    private static final Identifier TEMPLATE = Structuresexpanded.id("copper_temple/copper_temple_guard");
    private static final BlockPos CORE = new BlockPos(2, 0, 2);          // the template's middle column
    private static final int GUARDS = 4;
    private static final int LEVELS = 4;                                 // oxidation: 0 = oxidized ... 3 = bare copper
    private static final double ORBIT_RADIUS = 26, ORBIT_SPEED = 2 * Math.PI / 900; // from the temple's middle; 45s a lap
    private static final double RISE_FROM = -16, HOVER = 12, MUZZLE = 12; // heights: feet from the rooftop, shots from their feet
    private static final int RISE_TICKS = 120, TURN_TICKS = 10;
    private static final int STAGE_TICKS = 140, FIRE_WAIT = 60, BOOM_TICKS = 15, SHOT_TICKS = 16;
    private static final int SHOTS_TICKS = BOOM_TICKS + (LEVELS - 1) * SHOT_TICKS;
    private static final int SLAM_FLY = 20, SLAM_HOVER = 60, SLAM_DROP = 6, SLAM_REST = 10, SLAM_BACK = 30; // over a player, marked, down, still, back
    private static final int FIRE_AT = (LEVELS - 1) * STAGE_TICKS + FIRE_WAIT, GUARD_TICKS = SHOTS_TICKS + SLAM_FLY + SLAM_HOVER + SLAM_DROP + SLAM_REST + SLAM_BACK;
    private static final double SLAM_ABOVE = 8, SLAM_RADIUS = 6, SLAM_GROUND_SEARCH = 16;
    private static final float SLAM_DAMAGE = 18F, SLAM_SHAKE = 1.5F;
    private static final int SLAM_POP_RADIUS = 9, MARK_EVERY = 4, MARK_RINGS = 3;
    private static final float BLOCK_SIZE = 3F, BLOCK_SPIN = 0.15F, SMASH_DAMAGE = 14F;
    private static final int FLIGHT = 28, POP_RADIUS = 6, WARNING_POINTS = 28;
    private static final double GRAVITY = 0.04, SMASH_RADIUS = 3.5, TARGET_RANGE = 48;
    private static final float VIEW_WIDTH = 8F, VIEW_HEIGHT = 12F;       // only drawn while this box around their feet is on screen
    private static final double SHAKE_RANGE = 64;
    private static final float RISE_SHAKE = 1.2F, BOOM_SHAKE = 0.8F;
    private static final int BOOM_SHAKE_TICKS = 12;
    private static final List<BlockState> SHOT_LEVELS = levels(Blocks.OXIDIZED_COPPER.getDefaultState());

    private record Part(UUID id, List<BlockState> levels, Vector3f offset) {
    }

    static final class Guard {
        static final Codec<Guard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("angle").forGetter(guard -> guard.angle),
                Codec.INT.fieldOf("level").forGetter(guard -> guard.level),
                Vec3d.CODEC.fieldOf("at").forGetter(guard -> guard.at),
                Vec3d.CODEC.optionalFieldOf("from").forGetter(guard -> Optional.ofNullable(guard.from)),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("target").forGetter(guard -> Optional.ofNullable(guard.target)),
                Vec3d.CODEC.optionalFieldOf("slam_at").forGetter(guard -> Optional.ofNullable(guard.slamAt))
        ).apply(instance, (angle, level, at, from, target, slamAt) -> {
            Guard guard = new Guard(angle); // its blocks are made again (CoppercaGuards.load)
            guard.level = level;
            guard.at = at;
            guard.from = from.orElse(null);
            guard.target = target.orElse(null);
            guard.slamAt = slamAt.orElse(null);
            return guard;
        }));

        final List<Part> parts = new ArrayList<>();
        UUID root;
        double angle;
        int level;
        Vec3d at;     // its feet
        Vec3d from;   // where its slam flight started
        UUID target;  // the player it slams, null when nobody was there
        Vec3d slamAt; // the ground it slams (under them, fixed once it hovers), null while nobody's there

        Guard(double angle) {
            this.angle = angle;
        }
    }

    static final class Group {
        static final Codec<Group> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("centre").forGetter(group -> group.centre),
                Guard.CODEC.listOf().fieldOf("guards").forGetter(group -> group.guards),
                Codec.INT.fieldOf("age").forGetter(group -> group.age),
                Codec.INT.fieldOf("timer").forGetter(group -> group.timer)
        ).apply(instance, (centre, guards, age, timer) -> {
            Group group = new Group(null, centre);
            group.guards.addAll(guards);
            group.age = age;
            group.timer = timer;
            return group;
        }));

        ServerWorld world;
        final Vec3d centre; // the middle of the rooftop
        final List<Guard> guards = new ArrayList<>();
        int age, timer;

        Group(ServerWorld world, Vec3d centre) {
            this.world = world;
            this.centre = centre;
        }
    }

    private static final Map<UUID, Group> groups = new HashMap<>(); // Copperca -> his guards
    // A guard's giant block (data: its weathering), saved in flight.
    private static final BossProjectiles.Kind SHOT = BossProjectiles.kind("copperca_guard_block", (world, owner, player, impact, data) -> {
    }, (world, owner, impact, data) -> smash(world, owner, impact, SHOT_LEVELS.get(data.getInt("level", 0))));

    static {
        CoppercaDisplays.registerTag(TAG);
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(CoppercaShakePayload.ID, CoppercaShakePayload.CODEC);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> groups.clear()); // after the world saved his fight (their displays aren't saved)
    }

    // Phase 5 starts. Without a rooftop (summoned outside a temple) there's no temple to circle.
    public static void start(ServerWorld world, LivingEntity copperca) {
        Vec3d top = CoppercaRooftop.top(copperca.getUuid());
        List<StructureTemplate.StructureBlockInfo> blocks = blocks(world);
        if (top == null || blocks == null) {
            return;
        }
        Group group = new Group(world, top);
        for (int i = 0; i < GUARDS; i++) {
            Guard guard = new Guard(i * 2 * Math.PI / GUARDS);
            guard.at = spot(group, guard, RISE_FROM);
            build(world, blocks, guard);
            group.guards.add(guard);
        }
        groups.put(copperca.getUuid(), group);
        CoppercaDisplays.playSound(world, top, "minecraft:entity.warden.dig", 4F, 0.6F);
        shake(world, top, RISE_TICKS, RISE_SHAKE);
    }

    // The guard template's blocks (null if it's missing).
    @Nullable
    private static List<StructureTemplate.StructureBlockInfo> blocks(ServerWorld world) {
        StructureTemplate template = world.getStructureTemplateManager().getTemplate(TEMPLATE).orElse(null);
        return template == null ? null : ((StructureTemplateAccessor) template).structuresexpanded$getBlockInfoLists().getFirst().getAll()
                .stream().filter(info -> !info.state().isAir() && !info.state().isOf(Blocks.STRUCTURE_VOID)).toList();
    }

    // Its blocks where it is, as weathered as its level.
    private static void build(ServerWorld world, List<StructureTemplate.StructureBlockInfo> blocks, Guard guard) {
        Entity root = null;
        for (StructureTemplate.StructureBlockInfo info : blocks) {
            BlockPos block = info.pos().subtract(CORE);
            Vector3f offset = new Vector3f(block.getX() - 0.5F, block.getY(), block.getZ() - 0.5F);
            List<BlockState> levels = levels(info.state());
            UUID id = CoppercaDisplays.summonBlock(world, guard.at, levels.get(guard.level), TAG, facing(offset, guard.angle), 1);
            DisplayEntity display = (DisplayEntity) world.getEntity(id);
            display.setBrightness(null); // lit by the world, not full bright
            display.setDisplayWidth(VIEW_WIDTH);
            display.setDisplayHeight(VIEW_HEIGHT);
            if (root == null) {
                root = display;
                guard.root = id;
            } else {
                display.startRiding(root, true);
            }
            guard.parts.add(new Part(id, levels, offset));
        }
    }

    static Optional<Group> save(UUID copperca) {
        return Optional.ofNullable(groups.get(copperca));
    }

    // A saved group: the guards made again where they were (each once its spot is loaded).
    static void load(ServerWorld world, UUID copperca, Group group) {
        group.world = world;
        groups.put(copperca, group);
        buildMissing(world, group);
    }

    private static void buildMissing(ServerWorld world, Group group) {
        List<StructureTemplate.StructureBlockInfo> blocks = null;
        for (Guard guard : group.guards) {
            if (guard.parts.isEmpty() && world.shouldTickEntityAt(BlockPos.ofFloored(guard.at))) {
                blocks = blocks == null ? blocks(world) : blocks;
                if (blocks == null) {
                    return;
                }
                build(world, blocks, guard);
            }
        }
    }

    // He unloaded: his guards stay saved on him.
    static void forget(UUID copperca) {
        Group group = groups.remove(copperca);
        if (group != null) {
            remove(group);
        }
    }

    // A block's place in the guard, turned so the template's south face (its face) looks at the temple's middle from this orbit angle.
    private static AffineTransformation facing(Vector3f offset, double angle) {
        Quaternionf turn = new Quaternionf().rotateY((float) Math.atan2(-Math.cos(angle), -Math.sin(angle)));
        return new AffineTransformation(turn.transform(new Vector3f(offset)), turn, new Vector3f(1F), new Quaternionf());
    }

    // This block at each level of oxidation; a froglight only turns ochre on bare copper.
    private static List<BlockState> levels(BlockState oxidized) {
        List<BlockState> levels = new ArrayList<>(List.of(oxidized));
        while (levels.size() < LEVELS) {
            BlockState last = levels.getLast();
            levels.add(Oxidizable.getDecreasedOxidationState(last).orElse(last));
        }
        if (oxidized.isOf(Blocks.VERDANT_FROGLIGHT)) {
            levels.set(LEVELS - 1, Blocks.OCHRE_FROGLIGHT.getStateWithProperties(oxidized));
        }
        return levels;
    }

    // Every tick for a Copperca in phase 5.
    public static void tick(ServerWorld world, LivingEntity copperca) {
        Group group = groups.get(copperca.getUuid());
        if (group == null) {
            return;
        }
        buildMissing(world, group);
        if (++group.age <= RISE_TICKS) {
            rise(world, group);
            return;
        }
        int timer = ++group.timer, firing = timer - FIRE_AT;
        Guard active = firing >= 0 && firing < GUARD_TICKS * group.guards.size() ? group.guards.get(firing / GUARD_TICKS) : null;
        int step = firing % GUARD_TICKS;
        for (Guard guard : group.guards) {
            guard.angle += ORBIT_SPEED;
            if (guard == active && step >= SHOTS_TICKS) {
                slam(world, group, guard, step - SHOTS_TICKS, copperca.getUuid());
            } else {
                moveTo(world, group, guard, HOVER);
            }
            if (group.age % TURN_TICKS == 0) { // eased over the time it takes to get there
                double next = guard.angle + ORBIT_SPEED * TURN_TICKS;
                guard.parts.forEach(part -> CoppercaDisplays.animate(world, part.id(), facing(part.offset(), next), TURN_TICKS));
            }
        }
        if (timer < FIRE_AT) {
            if (timer % STAGE_TICKS == 0 && timer <= (LEVELS - 1) * STAGE_TICKS) {
                group.guards.forEach(guard -> setLevel(world, guard, guard.level + 1));
                CoppercaDisplays.playSound(world, group.centre, "minecraft:item.axe.scrape", 4F, 0.6F);
                CoppercaDisplays.playSound(world, group.centre, "minecraft:item.axe.wax_off", 4F, 0.6F);
            }
            return;
        }
        if (active == null) {
            group.timer = 0;
        } else if (step == 0) {
            boom(world, group, active);
        } else if (step >= BOOM_TICKS && step < SHOTS_TICKS && (step - BOOM_TICKS) % SHOT_TICKS == 0) {
            shoot(world, group, active, copperca);
        }
    }

    // Its slam, age 0 once its last block is thrown: flies over a player (following them), hovers 3s over the spot they were on with the
    // area marked, drops, rests, then flies back to its place in the circle.
    private static void slam(ServerWorld world, Group group, Guard guard, int age, UUID owner) {
        if (age == 0) {
            List<ServerPlayerEntity> players = StructureBosses.fighters(world, group.centre, TARGET_RANGE);
            guard.target = players.isEmpty() ? null : players.get(world.getRandom().nextInt(players.size())).getUuid();
            guard.from = guard.at;
            guard.slamAt = null;
            CoppercaDisplays.playSound(world, guard.at, "minecraft:block.grindstone.use", 4F, 0.4F);
        }
        if (age < SLAM_FLY && guard.target != null && world.getEntity(guard.target) instanceof ServerPlayerEntity player && player.isAlive()) {
            guard.slamAt = ground(world, player.getPos()); // follows them until it hovers
        }
        Vec3d ground = guard.slamAt;
        if (ground == null) { // nobody to slam: it stays in the circle
            moveTo(world, group, guard, HOVER);
            return;
        }
        Vec3d over = ground.add(0, SLAM_ABOVE, 0);
        if (age < SLAM_FLY) {
            place(world, guard, guard.from.lerp(over, CoppercaDisplays.smooth((age + 1) / (double) SLAM_FLY)));
            return;
        }
        int hover = age - SLAM_FLY;
        if (hover == 0) {
            CoppercaDisplays.playSound(world, ground, "minecraft:block.beacon.power_select", 3F, 0.5F);
        }
        if (hover < SLAM_HOVER) {
            place(world, guard, over);
            if (hover % MARK_EVERY == 0) {
                mark(world, ground, hover / (double) SLAM_HOVER);
            }
            return;
        }
        int drop = hover - SLAM_HOVER;
        if (drop < SLAM_DROP) {
            double t = (drop + 1) / (double) SLAM_DROP;
            place(world, guard, over.lerp(ground, t * t)); // speeding up
            if (drop + 1 == SLAM_DROP) {
                land(world, ground, owner);
            }
            return;
        }
        int back = drop - SLAM_DROP - SLAM_REST;
        place(world, guard, back < 0 ? ground : ground.lerp(spot(group, guard, HOVER), CoppercaDisplays.smooth((back + 1) / (double) SLAM_BACK)));
    }

    // The ground under a player: their feet, or the first solid block below if they're in the air.
    private static Vec3d ground(ServerWorld world, Vec3d at) {
        BlockPos pos = BlockPos.ofFloored(at);
        for (int i = 0; i < SLAM_GROUND_SEARCH && world.getBlockState(pos.down()).getCollisionShape(world, pos.down()).isEmpty(); i++) {
            pos = pos.down();
        }
        return new Vec3d(at.x, Math.min(at.y, pos.getY()), at.z);
    }

    // The slam's area: copper rings closing in from its edge as the slam gets close.
    private static void mark(ServerWorld world, Vec3d ground, double progress) {
        int points = (int) (SLAM_RADIUS * 8);
        for (int ring = 0; ring < MARK_RINGS; ring++) {
            double radius = SLAM_RADIUS * (1 - ring / (double) MARK_RINGS * progress);
            for (int i = 0; i < points; i++) {
                double angle = i * 2 * Math.PI / points;
                CoppercaDisplays.particle(world, CoppercaDisplays.COPPER_DUST, ground.x + Math.cos(angle) * radius, ground.y + 0.2, ground.z + Math.sin(angle) * radius);
            }
        }
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, ground.x, ground.y + 0.3, ground.z, 6, SLAM_RADIUS / 2, 0.05, SLAM_RADIUS / 2, 0.0);
    }

    // Everyone in the marked area is hit and the ground bounces.
    private static void land(ServerWorld world, Vec3d at, UUID owner) {
        BlockPos ground = BlockPos.ofFloored(at);
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, ground.down(), 1500);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 5F, 0.5F);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.generic.explode", 4F, 0.6F);
        RaverphalasRoar.popAround(world, ground, SLAM_POP_RADIUS);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, SLAM_RADIUS + SLAM_ABOVE)) {
            if (Math.hypot(player.getX() - at.x, player.getZ() - at.z) <= SLAM_RADIUS && Math.abs(player.getY() - at.y) < SLAM_ABOVE) {
                player.damage(world, source(world, world.getEntity(owner)), SLAM_DAMAGE);
            }
        }
        shake(world, at, BOOM_SHAKE_TICKS * 2, SLAM_SHAKE);
    }

    private static void place(ServerWorld world, Guard guard, Vec3d at) {
        guard.at = at;
        CoppercaDisplays.move(world, guard.root, at);
    }

    // Grinding up behind the temple like a giant tomb door.
    private static void rise(ServerWorld world, Group group) {
        double height = RISE_FROM + (HOVER - RISE_FROM) * CoppercaDisplays.smooth(group.age / (double) RISE_TICKS);
        group.guards.forEach(guard -> moveTo(world, group, guard, height));
        if (group.age % 8 == 0) {
            CoppercaDisplays.playSound(world, group.centre, "minecraft:block.grindstone.use", 4F, 0.5F);
            CoppercaDisplays.playSound(world, group.centre, "minecraft:item.axe.scrape", 4F, 0.5F);
            for (Guard guard : group.guards) {
                CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, guard.at.x, group.centre.y + 4, guard.at.z, 12, 1.5, 1.0, 1.5, 0.05);
            }
        }
        if (group.age % 24 == 0) {
            CoppercaDisplays.playSound(world, group.centre, "minecraft:block.stone.break", 4F, 0.5F);
        }
    }

    private static void boom(ServerWorld world, Group group, Guard guard) {
        Vec3d muzzle = guard.at.add(0, MUZZLE, 0);
        CoppercaDisplays.particle(world, ParticleTypes.EXPLOSION_EMITTER, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        CoppercaDisplays.playSound(world, muzzle, "minecraft:entity.warden.sonic_boom", 5F, 0.5F);
        CoppercaDisplays.playSound(world, muzzle, "minecraft:entity.generic.explode", 5F, 0.5F);
        shake(world, group.centre, BOOM_SHAKE_TICKS, BOOM_SHAKE);
    }

    // A giant copper block as weathered as the guard at a random player's feet; the shot weathers the guard.
    private static void shoot(ServerWorld world, Group group, Guard guard, LivingEntity owner) {
        BlockState shot = SHOT_LEVELS.get(guard.level);
        NbtCompound data = new NbtCompound();
        data.putInt("level", guard.level);
        setLevel(world, guard, Math.max(0, guard.level - 1));
        List<ServerPlayerEntity> players = StructureBosses.fighters(world, group.centre, TARGET_RANGE);
        if (players.isEmpty()) {
            return;
        }
        Vec3d to = players.get(world.getRandom().nextInt(players.size())).getPos(), from = guard.at.add(0, MUZZLE, 0);
        for (int i = 0; i < WARNING_POINTS; i++) { // where it lands
            double angle = i * 2 * Math.PI / WARNING_POINTS;
            CoppercaDisplays.particle(world, CoppercaDisplays.COPPER_DUST, to.x + Math.cos(angle) * SMASH_RADIUS, to.y + 0.2, to.z + Math.sin(angle) * SMASH_RADIUS);
        }
        CoppercaDisplays.playSound(world, from, "minecraft:entity.firework_rocket.large_blast", 4F, 0.5F);
        UUID block = BossProjectiles.summonBlock(world, from, shot, BLOCK_SIZE);
        BossProjectiles.launch(world, SHOT, owner, data, block, BLOCK_SIZE, BLOCK_SPIN, from, BossProjectiles.aim(from, to, FLIGHT, GRAVITY), GRAVITY, false);
    }

    // Everyone close is hit (the block is 3 wide, more than the projectile's own hit check) and the ground bounces.
    private static void smash(ServerWorld world, @Nullable Entity owner, Vec3d at, BlockState shot) {
        BlockPos ground = BlockPos.ofFloored(at);
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, ground.down(), 750);
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, shot), at.x, at.y + 0.5, at.z, 40, 1.2, 0.5, 1.2, 0.2);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 3F, 0.6F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.anvil.land", 2F, 0.5F);
        RaverphalasRoar.popAround(world, ground, POP_RADIUS);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, SMASH_RADIUS)) {
            player.damage(world, source(world, owner), SMASH_DAMAGE);
        }
        shake(world, at, BOOM_SHAKE_TICKS, BOOM_SHAKE);
    }

    private static DamageSource source(ServerWorld world, @Nullable Entity owner) {
        return owner instanceof LivingEntity copperca ? world.getDamageSources().mobAttack(copperca) : world.getDamageSources().magic();
    }

    private static Vec3d spot(Group group, Guard guard, double height) {
        return group.centre.add(Math.cos(guard.angle) * ORBIT_RADIUS, height, Math.sin(guard.angle) * ORBIT_RADIUS);
    }

    private static void moveTo(ServerWorld world, Group group, Guard guard, double height) {
        place(world, guard, spot(group, guard, height));
    }

    private static void setLevel(ServerWorld world, Guard guard, int level) {
        guard.level = level;
        for (Part part : guard.parts) {
            if (world.getEntity(part.id()) instanceof DisplayEntity.BlockDisplayEntity display) {
                display.setBlockState(part.levels().get(level));
            }
        }
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, guard.at.x, guard.at.y + 5, guard.at.z, 30, 1.2, 3, 1.2, 0.1);
    }

    public static void shake(ServerWorld world, Vec3d at, int ticks, float strength) {
        for (ServerPlayerEntity player : StructureBosses.fighters(world, at, SHAKE_RANGE)) {
            if (ServerPlayNetworking.canSend(player, CoppercaShakePayload.ID)) {
                ServerPlayNetworking.send(player, new CoppercaShakePayload(ticks, strength));
            }
        }
    }

    // His fight ended: they crumble away.
    public static void clear(ServerWorld world, UUID copperca) {
        Group group = groups.remove(copperca);
        if (group != null) {
            for (Guard guard : group.guards) {
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, SHOT_LEVELS.get(guard.level)), guard.at.x, guard.at.y + 5, guard.at.z, 60, 1.5, 3, 1.5, 0.2);
            }
            CoppercaDisplays.playSound(world, group.centre, "minecraft:block.copper.break", 4F, 0.5F);
            remove(group);
        }
    }

    private static void remove(Group group) {
        group.guards.forEach(guard -> guard.parts.forEach(part -> CoppercaDisplays.discard(group.world, part.id())));
    }
}
