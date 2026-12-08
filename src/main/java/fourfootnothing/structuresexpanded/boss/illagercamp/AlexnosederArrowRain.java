package fourfootnothing.structuresexpanded.boss.illagercamp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// Alexnoseder's arrow rain (after his totem, every 15s): 3 volleys 1s apart. Each volley marks a 5x5 grid
// around every survival player near him in red on the ground; 2 seconds later the arrows land exactly there
// (step out of the red to dodge). Arrows vanish as soon as they land (no clutter, no pickups).
// The rain and its marked volleys are kept in his saved fight (AlexnosederBoss.Fight); falling arrows are tracked again when loaded.
public class AlexnosederArrowRain {

    public static final String TAG = "alexnoseder_arrow";
    private static final int VOLLEYS = 3;
    private static final int VOLLEY_GAP = 20;
    private static final int WARNING_TICKS = 40;    // red marks show this long before the arrows land
    private static final int HALF_GRID = 2;         // -2..2 = 5x5
    private static final double HEIGHT = 14;        // above the player's eyes (lower under a roof)
    private static final double SPEED = 1.6;
    private static final double ARROW_DAMAGE = 4; // 2x a normal arrow (2)
    private static final double JITTER = 0.3;
    private static final double RANGE = 32;
    private static final int MAX_AGE = 100;
    private static final double ARROW_GRAVITY = 0.05, ARROW_DRAG = 0.99; // vanilla arrow flight, to time the drop
    private static final DustParticleEffect RED = CoppercaDisplays.dust(0xFF1A1A, 1.4F);

    // One arrow's spot: where it starts, where it lands, and the volley tick it must be spawned on.
    private record Cell(double x, double z, double top, double ground, int spawnAt) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("x").forGetter(Cell::x),
                Codec.DOUBLE.fieldOf("z").forGetter(Cell::z),
                Codec.DOUBLE.fieldOf("top").forGetter(Cell::top),
                Codec.DOUBLE.fieldOf("ground").forGetter(Cell::ground),
                Codec.INT.fieldOf("spawn_at").forGetter(Cell::spawnAt)
        ).apply(instance, Cell::new));
    }

    static final class Volley {
        static final Codec<Volley> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Cell.CODEC.listOf().fieldOf("cells").forGetter(v -> v.cells),
                Codec.INT.fieldOf("age").forGetter(v -> v.age)
        ).apply(instance, (cells, age) -> {
            Volley v = new Volley();
            v.cells.addAll(cells);
            v.age = age;
            return v;
        }));

        final List<Cell> cells = new ArrayList<>();
        int age;
    }

    private static final class Falling {
        final ServerWorld world;
        final ArrowEntity arrow;
        Vec3d last;
        int age;

        Falling(ServerWorld world, ArrowEntity arrow) {
            this.world = world;
            this.arrow = arrow;
            this.last = arrow.getPos();
        }
    }

    private static final List<Falling> ARROWS = new ArrayList<>();

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> { // spawned, or read from a save
            if (entity instanceof ArrowEntity arrow && arrow.getCommandTags().contains(TAG)) {
                ARROWS.add(new Falling(world, arrow));
            }
        });
    }

    static void clear() {
        ARROWS.clear();
    }

    static void start(MobEntity alex, ServerWorld world, AlexnosederBoss.Fight fight) {
        fight.volleysLeft = VOLLEYS;
        fight.nextVolley = 0;
        CoppercaDisplays.playSound(world, alex.getPos(), "minecraft:entity.vindicator.celebrate", 1.5F, 0.7F);
    }

    // Every tick while he's fighting: mark the next volley.
    static void tickVolleys(MobEntity alex, ServerWorld world, AlexnosederBoss.Fight fight) {
        if (fight.volleysLeft <= 0 || --fight.nextVolley > 0) {
            return;
        }
        for (ServerPlayerEntity player : StructureBosses.fighters(world, alex.getPos(), RANGE)) {
            mark(world, player, fight);
        }
        fight.nextVolley = VOLLEY_GAP;
        fight.volleysLeft--;
    }

    private static void mark(ServerWorld world, ServerPlayerEntity player, AlexnosederBoss.Fight fight) {
        Volley volley = new Volley();
        double top = skyHeight(world, player);
        for (int dx = -HALF_GRID; dx <= HALF_GRID; dx++) {
            for (int dz = -HALF_GRID; dz <= HALF_GRID; dz++) {
                double x = player.getX() + dx + (world.getRandom().nextDouble() - 0.5) * 2 * JITTER;
                double z = player.getZ() + dz + (world.getRandom().nextDouble() - 0.5) * 2 * JITTER;
                double ground = ground(world, x, top, z, player.getY());
                volley.cells.add(new Cell(x, z, top, ground, Math.max(0, WARNING_TICKS - fallTicks(top - ground))));
            }
        }
        fight.volleys.add(volley);
        CoppercaDisplays.playSound(world, player.getPos(), "minecraft:block.note_block.bass", 0.8F, 0.6F);
    }

    // Every tick with his fight (waits while it is paused): red marks, timed arrow spawns.
    static void tickMarked(MobEntity alex, ServerWorld world, AlexnosederBoss.Fight fight) {
        Iterator<Volley> volleys = fight.volleys.iterator();
        while (volleys.hasNext()) {
            Volley volley = volleys.next();
            int age = volley.age++;
            boolean draw = age % CoppercaDisplays.STATIC_FX_INTERVAL == 0 && age < WARNING_TICKS;
            boolean fired = false;
            for (Cell cell : volley.cells) {
                if (draw) {
                    CoppercaDisplays.particle(world, RED, cell.x(), cell.ground() + 0.1, cell.z(), 2, 0.12, 0, 0.12, 0);
                }
                if (age == cell.spawnAt()) {
                    spawnArrow(world, alex, cell);
                    fired = true;
                }
            }
            if (fired && age == volley.cells.getFirst().spawnAt()) {
                Cell first = volley.cells.getFirst();
                CoppercaDisplays.playSound(world, new Vec3d(first.x(), first.top(), first.z()), "minecraft:item.crossbow.shoot", 1.0F, 0.7F);
            }
            if (age > WARNING_TICKS) {
                volleys.remove();
            }
        }
    }

    // Every tick for each world: landed arrows removed.
    public static void tickWorld(ServerWorld world) {
        Iterator<Falling> arrows = ARROWS.iterator();
        while (arrows.hasNext()) {
            Falling falling = arrows.next();
            if (falling.world != world) {
                continue;
            }
            ArrowEntity arrow = falling.arrow;
            if (arrow.isRemoved()) {
                arrows.remove();
                continue;
            }
            Vec3d pos = arrow.getPos();
            if (++falling.age > MAX_AGE || (falling.age > 1 && pos.squaredDistanceTo(falling.last) < 1.0E-4)) {
                CoppercaDisplays.particle(world, ParticleTypes.CRIT, pos.x, pos.y, pos.z, 2, 0.1, 0.1, 0.1, 0.05);
                arrow.discard();
                arrows.remove();
                continue;
            }
            falling.last = pos;
        }
    }

    private static void spawnArrow(ServerWorld world, MobEntity owner, Cell cell) {
        ArrowEntity arrow = new ArrowEntity(world, cell.x(), cell.top(), cell.z(), new ItemStack(Items.ARROW), null);
        arrow.setOwner(owner);
        arrow.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
        arrow.setVelocity(0, -SPEED, 0);
        arrow.setPitch(90);
        arrow.setDamage(ARROW_DAMAGE);
        arrow.addCommandTag(TAG);
        world.spawnEntity(arrow); // tracked by ENTITY_LOAD
    }

    // Ticks an arrow fired straight down at SPEED needs to fall this far.
    private static int fallTicks(double drop) {
        double fallen = 0, velocity = SPEED;
        int ticks = 0;
        while (fallen < drop && ticks < MAX_AGE) {
            fallen += velocity;
            velocity = velocity * ARROW_DRAG + ARROW_GRAVITY;
            ticks++;
        }
        return ticks;
    }

    // Where the arrows start: HEIGHT above the eyes, or just under a roof.
    private static double skyHeight(ServerWorld world, ServerPlayerEntity player) {
        Vec3d eyes = player.getEyePos();
        HitResult hit = world.raycast(new RaycastContext(eyes, eyes.add(0, HEIGHT, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? Math.max(eyes.y + 0.5, hit.getPos().y - 1) : eyes.y + HEIGHT;
    }

    // Top surface below this spot (the player's feet height if nothing is found).
    private static double ground(ServerWorld world, double x, double top, double z, double fallback) {
        Vec3d from = new Vec3d(x, top, z);
        HitResult hit = world.raycast(new RaycastContext(from, from.add(0, -HEIGHT - 16, 0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getPos().y : fallback;
    }
}
