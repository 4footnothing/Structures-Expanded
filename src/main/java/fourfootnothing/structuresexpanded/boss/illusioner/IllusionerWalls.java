package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Phase 4, every 12s: an ice wall (11 wide, 4 high) rises out of the floor a few blocks in front of each player, across their way to
// the Illusioner, so they have to run round it. It shatters 5s later. Real blocks (the arena can't be broken), only into air. Saved with the world.
final class IllusionerWalls {

    private static final int HALF = 5, HEIGHT = 4, LIFE = 100, MAX_WALLS = 2;
    private static final double AHEAD = 3.5, MIN_DISTANCE = 7;
    private static final BlockState PACKED = ArenaIceBlock.of(Blocks.PACKED_ICE.getDefaultState()), BLUE = ArenaIceBlock.of(Blocks.BLUE_ICE.getDefaultState()); // let light through
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private static final class Wall {
        static final Codec<Wall> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(w -> w.owner),
                BlockPos.CODEC.listOf().listOf().fieldOf("layers").forGetter(w -> w.layers),
                BlockPos.CODEC.listOf().fieldOf("placed").forGetter(w -> w.placed),
                Codec.INT.fieldOf("age").forGetter(w -> w.age)
        ).apply(instance, (owner, layers, placed, age) -> {
            Wall wall = new Wall(owner);
            wall.layers.addAll(layers);
            wall.placed.addAll(placed);
            wall.age = age;
            return wall;
        }));

        final UUID owner;
        final List<List<BlockPos>> layers = new ArrayList<>(); // bottom up
        final List<BlockPos> placed = new ArrayList<>();
        int age;

        Wall(UUID owner) {
            this.owner = owner;
        }
    }

    private static final SavedList<Wall> WALLS = new SavedList<>("illusioner_walls", Wall.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    static void raise(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight) {
        PupilArena arena = fight.arena;
        int walls = 0;
        for (ServerPlayerEntity player : IllusionerBoss.fighters(world, fight)) {
            Vec3d to = boss.getPos().subtract(player.getPos()).multiply(1, 0, 1);
            if (walls >= MAX_WALLS || to.length() < MIN_DISTANCE) {
                continue;
            }
            Vec3d dir = to.normalize(), side = new Vec3d(-dir.z, 0, dir.x), centre = player.getPos().add(dir.multiply(AHEAD));
            Wall wall = new Wall(fight.id);
            for (int y = 1; y <= HEIGHT; y++) {
                List<BlockPos> layer = new ArrayList<>();
                for (int i = -HALF; i <= HALF; i++) {
                    Vec3d at = centre.add(side.multiply(i));
                    BlockPos pos = BlockPos.ofFloored(at.x, arena.floorY + y, at.z);
                    if (!layer.contains(pos) && arena.horizontalDistance(Vec3d.ofCenter(pos)) < arena.radius - 1) {
                        layer.add(pos);
                    }
                }
                wall.layers.add(layer);
            }
            WALLS.of(world).add(wall);
            walls++;
            CoppercaDisplays.playSound(world, centre, "minecraft:block.glass.place", 3F, 0.5F);
            CoppercaDisplays.playSound(world, centre, "minecraft:entity.illusioner.cast_spell", 2F, 0.9F);
        }
    }

    static void tick(ServerWorld world) {
        WALLS.of(world).removeIf(wall -> {
            if (SavedList.waits(world, wall.owner)) {
                return false;
            }
            int age = ++wall.age;
            if (age <= HEIGHT) { // rises a layer a tick
                for (BlockPos pos : wall.layers.get(age - 1)) {
                    if (PupilArena.isClear(world.getBlockState(pos)) && world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class, new Box(pos), entity -> true).isEmpty()) {
                        world.setBlockState(pos, (pos.getX() + pos.getY() + pos.getZ()) % 3 == 0 ? BLUE : PACKED, FLAGS);
                        wall.placed.add(pos);
                        if (world.getRandom().nextInt(3) == 0) {
                            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.05);
                        }
                    }
                }
            }
            if (age >= LIFE) {
                shatter(world, wall);
                return true;
            }
            return false;
        });
    }

    private static void shatter(ServerWorld world, Wall wall) {
        for (BlockPos pos : wall.placed) {
            if (PupilArena.isIce(world.getBlockState(pos))) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, PACKED), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.1);
            }
        }
        if (!wall.placed.isEmpty()) {
            CoppercaDisplays.playSound(world, Vec3d.ofCenter(wall.placed.getFirst()), "minecraft:block.glass.break", 3F, 0.6F);
        }
    }

    static void clear(ServerWorld world, UUID owner) {
        WALLS.of(world).removeIf(wall -> {
            if (wall.owner.equals(owner)) {
                shatter(world, wall);
                return true;
            }
            return false;
        });
    }
}
