package fourfootnothing.structuresexpanded.boss.copperca;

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
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Phase 5: a guard (template copper_temple/copper_temple_guard, block displays) rises behind each side of the temple while screens
// shake to a tomb door's grind, then they circle it. Every 7s they lose a stage of oxidation; bare, their froglights turn ochre. After
// 3s more they fire one by one: a boom, then a giant copper block at a player per stage until they're fully oxidized, then it starts over.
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
    private static final int FIRE_AT = (LEVELS - 1) * STAGE_TICKS + FIRE_WAIT, GUARD_TICKS = BOOM_TICKS + (LEVELS - 1) * SHOT_TICKS;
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

    private static final class Guard {
        final List<Part> parts = new ArrayList<>();
        UUID root;
        double angle;
        int level;
        Vec3d at; // its feet

        Guard(double angle) {
            this.angle = angle;
        }
    }

    private static final class Group {
        final ServerWorld world;
        final Vec3d centre; // the middle of the rooftop
        final List<Guard> guards = new ArrayList<>();
        int age, timer;

        Group(ServerWorld world, Vec3d centre) {
            this.world = world;
            this.centre = centre;
        }
    }

    private static final Map<UUID, Group> groups = new HashMap<>(); // Copperca -> his guards

    static {
        CoppercaDisplays.registerTag(TAG);
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(CoppercaShakePayload.ID, CoppercaShakePayload.CODEC);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            groups.values().forEach(CoppercaGuards::remove);
            groups.clear();
        });
    }

    // Phase 5 starts. Without a rooftop (summoned outside a temple) there's no temple to circle.
    public static void start(ServerWorld world, LivingEntity copperca) {
        Vec3d top = CoppercaRooftop.top(copperca.getUuid());
        StructureTemplate template = world.getStructureTemplateManager().getTemplate(TEMPLATE).orElse(null);
        if (top == null || template == null) {
            return;
        }
        List<StructureTemplate.StructureBlockInfo> blocks = ((StructureTemplateAccessor) template).structuresexpanded$getBlockInfoLists().getFirst().getAll()
                .stream().filter(info -> !info.state().isAir() && !info.state().isOf(Blocks.STRUCTURE_VOID)).toList();
        Group group = new Group(world, top);
        for (int i = 0; i < GUARDS; i++) {
            group.guards.add(build(world, group, blocks, i));
        }
        groups.put(copperca.getUuid(), group);
        CoppercaDisplays.playSound(world, top, "minecraft:entity.warden.dig", 4F, 0.6F);
        shake(world, top, RISE_TICKS, RISE_SHAKE);
    }

    private static Guard build(ServerWorld world, Group group, List<StructureTemplate.StructureBlockInfo> blocks, int index) {
        Guard guard = new Guard(index * 2 * Math.PI / GUARDS);
        guard.at = spot(group, guard, RISE_FROM);
        Entity root = null;
        for (StructureTemplate.StructureBlockInfo info : blocks) {
            BlockPos block = info.pos().subtract(CORE);
            Vector3f offset = new Vector3f(block.getX() - 0.5F, block.getY(), block.getZ() - 0.5F);
            UUID id = CoppercaDisplays.summonBlock(world, guard.at, info.state(), TAG, facing(offset, guard.angle), 1);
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
            guard.parts.add(new Part(id, levels(info.state()), offset));
        }
        return guard;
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
        if (++group.age <= RISE_TICKS) {
            rise(world, group);
            return;
        }
        for (Guard guard : group.guards) {
            guard.angle += ORBIT_SPEED;
            moveTo(world, group, guard, HOVER);
            if (group.age % TURN_TICKS == 0) { // eased over the time it takes to get there
                double next = guard.angle + ORBIT_SPEED * TURN_TICKS;
                guard.parts.forEach(part -> CoppercaDisplays.animate(world, part.id(), facing(part.offset(), next), TURN_TICKS));
            }
        }
        int timer = ++group.timer;
        if (timer < FIRE_AT) {
            if (timer % STAGE_TICKS == 0 && timer <= (LEVELS - 1) * STAGE_TICKS) {
                group.guards.forEach(guard -> setLevel(world, guard, guard.level + 1));
                CoppercaDisplays.playSound(world, group.centre, "minecraft:item.axe.scrape", 4F, 0.6F);
                CoppercaDisplays.playSound(world, group.centre, "minecraft:item.axe.wax_off", 4F, 0.6F);
            }
            return;
        }
        int firing = timer - FIRE_AT;
        if (firing >= GUARD_TICKS * group.guards.size()) {
            group.timer = 0;
            return;
        }
        Guard guard = group.guards.get(firing / GUARD_TICKS);
        int step = firing % GUARD_TICKS;
        if (step == 0) {
            boom(world, group, guard);
        } else if (step >= BOOM_TICKS && (step - BOOM_TICKS) % SHOT_TICKS == 0) {
            shoot(world, group, guard, copperca.getUuid());
        }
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
    private static void shoot(ServerWorld world, Group group, Guard guard, UUID owner) {
        BlockState shot = SHOT_LEVELS.get(guard.level);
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
        BossProjectiles.launch(world, block, true, BLOCK_SIZE, BLOCK_SPIN, from, BossProjectiles.aim(from, to, FLIGHT, GRAVITY), GRAVITY,
                (w, player, impact) -> {
                }, (w, impact) -> smash(w, owner, impact, shot));
    }

    // Everyone close is hit (the block is 3 wide, more than the projectile's own hit check) and the ground bounces.
    private static void smash(ServerWorld world, UUID owner, Vec3d at, BlockState shot) {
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

    private static DamageSource source(ServerWorld world, UUID owner) {
        return world.getEntity(owner) instanceof LivingEntity copperca ? world.getDamageSources().mobAttack(copperca) : world.getDamageSources().magic();
    }

    private static Vec3d spot(Group group, Guard guard, double height) {
        return group.centre.add(Math.cos(guard.angle) * ORBIT_RADIUS, height, Math.sin(guard.angle) * ORBIT_RADIUS);
    }

    private static void moveTo(ServerWorld world, Group group, Guard guard, double height) {
        guard.at = spot(group, guard, height);
        CoppercaDisplays.move(world, guard.root, guard.at);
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

    private static void shake(ServerWorld world, Vec3d at, int ticks, float strength) {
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
