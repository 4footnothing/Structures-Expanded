package fourfootnothing.structuresexpanded.boss.illagercamp;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.golem.GolemBlast;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Raverphalas's roar (every 12s in a fight): throws players away, mace-smash shockwaves shake the ground,
// and the ground blocks around him jump up and drop back in a wave (display copies only, the world isn't changed).
public class RaverphalasRoar {

    public static final String TAG = "raverphalas_pop";
    private static final int INTERVAL = 240, FIRST = 100;
    private static final double RADIUS = 10;
    private static final double PUSH = 1.8;
    private static final double LIFT = 0.6;
    private static final int[] SHAKE_RINGS = {3, 6};
    private static final int POP_RADIUS = 5;
    private static final float POP_CHANCE = 0.75F;
    private static final float POP_HEIGHT = 1.2F;
    private static final double POP_DELAY_PER_BLOCK = 1.5; // wave travels outwards

    private static final class Pop {
        final ServerWorld world;
        final BlockPos pos;
        final BlockState state;
        final int delay;
        int age;
        UUID display;

        Pop(ServerWorld world, BlockPos pos, BlockState state, int delay) {
            this.world = world;
            this.pos = pos;
            this.state = state;
            this.delay = delay;
        }
    }

    private static final AttachmentType<Integer> TIMER = AttachmentRegistry.createPersistent(Structuresexpanded.id("raverphalas_roar"), Codec.INT); // saved with him
    private static final List<Pop> POPS = new ArrayList<>();

    static void register() {
        // loads the class: its attachment is known before saves are read
    }

    // Debug overlay.
    public static String timers(MobEntity raver) {
        Integer left = raver.getAttached(TIMER);
        return left == null ? "" : BossTimers.of("roar", left);
    }

    public static void clear() {
        POPS.clear(); // displays are swept as orphans
    }

    // Walked away: the next fight starts its count again (unloaded / dead: null, kept on him).
    public static void end(@Nullable MobEntity raver) {
        if (raver != null) {
            raver.removeAttached(TIMER);
        }
    }

    // Every tick from StructureBosses.
    public static void tick(MobEntity raver, ServerWorld world, boolean engaged) {
        if (!engaged) {
            return;
        }
        int left = raver.getAttachedOrElse(TIMER, FIRST) - 1;
        if (left <= 0) {
            roar(raver, world);
            left = INTERVAL;
        }
        raver.setAttached(TIMER, left);
    }

    private static void roar(MobEntity raver, ServerWorld world) {
        Vec3d centre = raver.getPos();
        world.sendEntityStatus(raver, EntityStatuses.RAVAGER_ROAR); // vanilla roar particles
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.ravager.roar", 3.0F, 0.7F);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.ravager.roar", 3.0F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "minecraft:item.mace.smash_ground_heavy", 2.0F, 0.6F);
        GolemBlast.push(raver, world, RADIUS, PUSH, LIFT);

        BlockPos base = raver.getBlockPos();
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, raver.getSteppingPos(), 750);
        for (int radius : SHAKE_RINGS) {
            int points = radius * 2;
            for (int i = 0; i < points; i++) {
                double angle = i * 2 * Math.PI / points;
                BlockPos ground = surface(world, base.add((int) Math.round(Math.cos(angle) * radius), 0, (int) Math.round(Math.sin(angle) * radius)));
                if (ground != null) {
                    world.syncWorldEvent(WorldEvents.SMASH_ATTACK, ground, 750);
                }
            }
        }
        popAround(world, base, POP_RADIUS);
    }

    // The ground blocks around centre jump up and drop back in a wave (also the Illusioner's Pupil's ice ball).
    public static void popAround(ServerWorld world, BlockPos centre, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > radius || world.getRandom().nextFloat() > POP_CHANCE) {
                    continue;
                }
                BlockPos ground = surface(world, centre.add(dx, 0, dz));
                if (ground != null) {
                    POPS.add(new Pop(world, ground, world.getBlockState(ground), 1 + (int) (distance * POP_DELAY_PER_BLOCK)));
                }
            }
        }
    }

    // One column's ground block jumps after delay ticks (1 or more); where that block is, or null without ground (Pigticus's ripple).
    @Nullable
    public static BlockPos pop(ServerWorld world, BlockPos column, int delay) {
        BlockPos ground = surface(world, column);
        if (ground != null) {
            POPS.add(new Pop(world, ground, world.getBlockState(ground), delay));
        }
        return ground;
    }

    // Top full block of this column near his feet (with open space above), or null.
    @Nullable
    private static BlockPos surface(ServerWorld world, BlockPos column) {
        for (int dy = 1; dy >= -4; dy--) {
            BlockPos pos = column.up(dy);
            BlockState state = world.getBlockState(pos);
            if (state.isFullCube(world, pos) && !state.hasBlockEntity() && !world.getBlockState(pos.up()).isFullCube(world, pos.up())) {
                return pos;
            }
        }
        return null;
    }

    // Every tick: spawn -> jump up -> fall back -> remove.
    public static void tickPops(ServerWorld world) {
        Iterator<Pop> it = POPS.iterator();
        while (it.hasNext()) {
            Pop pop = it.next();
            if (pop.world != world) {
                continue;
            }
            int age = ++pop.age;
            if (age == pop.delay) {
                // Slightly oversized so it covers the real block instead of flickering against it.
                pop.display = CoppercaDisplays.summonBlock(world, Vec3d.of(pop.pos), pop.state, TAG,
                        new float[] {1.01F, 1.01F, 1.01F}, new float[] {-0.005F, -0.005F, -0.005F});
                if (world.getEntity(pop.display) instanceof DisplayEntity display) { // lit like the block's top face, not full bright
                    BlockPos above = pop.pos.up();
                    display.setBrightness(new Brightness(world.getLightLevel(LightType.BLOCK, above), world.getLightLevel(LightType.SKY, above)));
                }
            } else if (age == pop.delay + 1) {
                CoppercaDisplays.animate(world, pop.display, new float[] {1.01F, 1.01F, 1.01F}, new float[] {-0.005F, POP_HEIGHT, -0.005F}, 0, 4);
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, pop.state),
                        pop.pos.getX() + 0.5, pop.pos.getY() + 1.05, pop.pos.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0.1);
            } else if (age == pop.delay + 5) {
                CoppercaDisplays.animate(world, pop.display, new float[] {1.01F, 1.01F, 1.01F}, new float[] {-0.005F, -0.005F, -0.005F}, 0, 5);
            } else if (age >= pop.delay + 11) {
                CoppercaDisplays.discard(world, pop.display);
                it.remove();
            }
        }
    }
}
