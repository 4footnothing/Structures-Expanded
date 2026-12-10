package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.entity.attribute.EntityAttributes;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaGuards;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilIceHand;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.VindicatorEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

// Phase 4, every 15s: the giant ice hand that puts escapers back on the field (PupilIceHand.Rig, twice the Pupil's) does the same with five
// vindicators, exactly as with a player who fell off: it bursts out of the rim reaching outwards, palm up, shuts its fist round them out
// there, lifts them high on the stretching arm, clenches, swings over palm down and slams them onto the field (a ring marks the spot),
// shattering as it lets them out. They are of the Illusioner's group (IllusionerMinions keeps them on the circle, stills them in its changes and removes
// them with the fight). The hand brings no more while any of the last five lives. Phase 5: a floating hand slams them into the middle
// instead, on the same countdown (IllusionerFloatingHands). A hand on its way is saved in its fight (made again at its pose).
final class IllusionerVindicators {

    static final int EVERY = 300;
    private static final int COUNT = 5;
    private static final int BURST = 5, RISE = 18, HANG = 8, SLAM = 7, STEP = 2;
    private static final double APEX = 16, LAND = 0.45, RING = 4; // apex over the floor; the landing spot's share of the radius from the middle
    private static final double REACH = 5, SHUT = 1, CLENCHED = 1.12; // blocks out past the rim it scoops them from; finger curl
    private static final float SCALE = 2;
    private static final double FOLLOW = 128; // their follow range: the whole arena (radius 40) and beyond its rim
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.PACKED_ICE.getDefaultState());
    private static final DustParticleEffect WARN = CoppercaDisplays.dust(0x7FD4FF, 1.5F);

    static final class Slam {
        static final Codec<Slam> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                PupilIceHand.Rig.State.CODEC.fieldOf("rig").forGetter(s -> s.rig != null ? s.rig.state() : s.saved),
                Vec3d.CODEC.fieldOf("rim").forGetter(s -> s.rim),
                Vec3d.CODEC.fieldOf("first").forGetter(s -> s.first),
                Vec3d.CODEC.fieldOf("apex").forGetter(s -> s.apex),
                Vec3d.CODEC.fieldOf("land").forGetter(s -> s.land),
                Codec.INT.fieldOf("age").forGetter(s -> s.age)
        ).apply(instance, (rig, rim, first, apex, land, age) -> {
            Slam slam = new Slam(null, rim, first, apex, land);
            slam.saved = rig;
            slam.age = age;
            return slam;
        }));

        PupilIceHand.Rig rig; // null: read from a save (saved), made again
        PupilIceHand.Rig.State saved;
        final Vec3d rim, first, apex, land;
        int age;

        Slam(PupilIceHand.Rig rig, Vec3d rim, Vec3d first, Vec3d apex, Vec3d land) {
            this.rig = rig;
            this.rim = rim;
            this.first = first;
            this.apex = apex;
            this.land = land;
        }
    }

    // Every tick of phase 4: the next hand's countdown waits at 0 for the last five to die.
    static void tick(ServerWorld world, IllusionerBoss.Fight fight) {
        if (fight.vindicatorSlam != null) {
            if (fight.vindicatorSlam.rig == null) {
                fight.vindicatorSlam.rig = PupilIceHand.Rig.of(world, fight.vindicatorSlam.saved, IllusionerBoss.FX_TAG);
            }
            if (!step(world, fight, fight.vindicatorSlam)) {
                fight.vindicatorSlam = null;
            }
            return;
        }
        if (due(world, fight)) {
            fight.vindicatorSlam = start(world, fight.arena);
            fight.vindicatorsIn = EVERY;
        }
    }

    // Counts down; true once the 15s are over and the last five are dead (the caller starts a hand and sets vindicatorsIn again).
    static boolean due(ServerWorld world, IllusionerBoss.Fight fight) {
        fight.vindicators.removeIf(id -> !(world.getEntity(id) instanceof VindicatorEntity vindicator && vindicator.isAlive()));
        if (world.getTime() % 10 == 0) { // always after a player of the fight, wherever on the arena: vanilla drops one out of sight for 3s, and strays' stray arrows turned them on the strays
            for (UUID id : fight.vindicators) {
                if (world.getEntity(id) instanceof VindicatorEntity vindicator && !(vindicator.getTarget() instanceof ServerPlayerEntity player
                        && player.isAlive() && fight.inside.contains(player.getUuid()))) {
                    vindicator.setTarget(IllusionerBoss.target(world, vindicator, fight));
                }
            }
        }
        if (fight.vindicatorsIn > 0) {
            fight.vindicatorsIn--;
        }
        return fight.vindicatorsIn == 0 && fight.vindicators.isEmpty();
    }

    private static Slam start(ServerWorld world, PupilArena arena) {
        double angle = world.getRandom().nextDouble() * Math.PI * 2;
        Vec3d out = new Vec3d(Math.cos(angle), 0, Math.sin(angle)), middle = arena.surface(arena.centre.x, arena.centre.z);
        Vec3d rim = middle.add(out.multiply(arena.radius)).subtract(0, 0.5, 0), land = middle.add(out.multiply(arena.radius * LAND));
        Vec3d first = rim.add(out.multiply(REACH)).add(0, 1.5, 0), apex = first.lerp(land, 0.5).add(0, APEX, 0); // out where a faller would be, then over the rim
        Slam slam = new Slam(new PupilIceHand.Rig(world, rim, out, SCALE, IllusionerBoss.FX_TAG), rim, first, apex, land);
        slam.rig.aim(first);
        CoppercaDisplays.particle(world, BITS, rim.x, rim.y + 0.5, rim.z, 50, 1.4, 0.3, 1.4, 0.25);
        CoppercaDisplays.playSound(world, rim, "minecraft:block.glass.break", 4F, 0.5F);
        CoppercaDisplays.playSound(world, rim, "minecraft:entity.evoker.prepare_attack", 4F, 0.8F);
        CoppercaDisplays.playSound(world, rim, "minecraft:entity.vindicator.celebrate", 4F, 0.7F);
        CoppercaGuards.shake(world, rim, 6, 0.5F);
        return slam;
    }

    // One tick of the hand; false once it has slammed them down.
    private static boolean step(ServerWorld world, IllusionerBoss.Fight fight, Slam slam) {
        int age = slam.age++;
        PupilIceHand.Rig rig = slam.rig;
        if (age < BURST) { // out of the rim
            rig.move(world, slam.rim.lerp(slam.first, CoppercaDisplays.easeOut((age + 1) / (double) BURST)), 1);
        } else if (age == BURST) { // the fist shuts round them
            rig.curl(world, SHUT, 3);
            CoppercaDisplays.playSound(world, slam.first, "minecraft:entity.player.hurt_freeze", 3F, 0.6F);
        } else if (age < BURST + 3) {
            // snapping shut
        } else if (age < BURST + 3 + RISE) { // lifted high on the stretching arm
            if ((age - BURST - 3) % STEP == 0) {
                swing(world, rig, slam.first.lerp(slam.apex, CoppercaDisplays.easeOut((age - BURST - 3 + STEP) / (double) RISE)), SHUT, STEP);
            }
        } else if (age < BURST + 3 + RISE + HANG) { // it squeezes
            if (age == BURST + 3 + RISE) {
                rig.curl(world, CLENCHED, STEP);
                CoppercaDisplays.playSound(world, slam.apex, "minecraft:block.amethyst_block.break", 4F, 0.6F);
                CoppercaDisplays.playSound(world, slam.apex, "minecraft:entity.illusioner.cast_spell", 4F, 0.6F);
            }
        } else if (age < BURST + 3 + RISE + HANG + SLAM) { // the arm swings over, the hand turning palm down, and slams
            double t = (age - BURST - 3 - RISE - HANG + 1) / (double) SLAM;
            swing(world, rig, slam.apex.lerp(slam.land, t * t), CLENCHED, 1);
        } else {
            land(world, fight, slam);
            return false;
        }
        if (age % 4 == 0) {
            ring(world, slam.land);
        }
        return true;
    }

    // Marks where they will land.
    static void ring(ServerWorld world, Vec3d at) {
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            CoppercaDisplays.particle(world, WARN, at.x + Math.cos(angle) * RING, at.y + 0.2, at.z + Math.sin(angle) * RING);
        }
    }

    // The fist follows the arm (palm up reaching out, palm down once it's over the rim), re-posed over 'duration' ticks.
    private static void swing(ServerWorld world, PupilIceHand.Rig rig, Vec3d pos, double curl, int duration) {
        rig.aim(pos);
        rig.curl(world, curl, duration);
        rig.move(world, pos, duration);
    }

    private static void land(ServerWorld world, IllusionerBoss.Fight fight, Slam slam) {
        slam.rig.shatter(world);
        release(world, fight, slam.land);
    }

    // A hand hits the floor here and lets the five out.
    static void release(ServerWorld world, IllusionerBoss.Fight fight, Vec3d at) {
        RaverphalasRoar.popAround(world, BlockPos.ofFloored(at.x, fight.arena.floorY, at.z), 5);
        CoppercaDisplays.particle(world, BITS, at.x, at.y, at.z, 80, 2, 0.3, 2, 0.3);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 40, 2, 0.2, 2, 0.1);
        CoppercaDisplays.playSound(world, at, "minecraft:item.mace.smash_ground_heavy", 4F, 0.7F);
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.break", 4F, 0.5F);
        CoppercaGuards.shake(world, at, 10, 0.7F);
        for (int i = 0; i < COUNT; i++) {
            double angle = i * 2 * Math.PI / COUNT;
            Vec3d spot = IllusionerBoss.inside(fight.arena, at.add(Math.cos(angle) * 1.5, 0, Math.sin(angle) * 1.5), 3);
            VindicatorEntity vindicator = EntityType.VINDICATOR.create(world, mob -> {}, BlockPos.ofFloored(spot), SpawnReason.MOB_SUMMONED, true, false);
            if (vindicator == null) {
                continue;
            }
            vindicator.setPatrolLeader(false); // never a captain
            vindicator.equipStack(EquipmentSlot.HEAD, ItemStack.EMPTY);
            vindicator.addCommandTag(IllusionerMinions.TAG);
            vindicator.addCommandTag(fight.group);
            vindicator.getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(FOLLOW); // or it gives up on anyone more than 16 away
            vindicator.setTarget(IllusionerBoss.target(world, vindicator, fight));
            world.spawnEntity(vindicator);
            fight.vindicators.add(vindicator.getUuid());
        }
    }

    // A phase change or the fight's end: a hand on its way is gone (vindicators already out stay with the group).
    static void clear(ServerWorld world, IllusionerBoss.Fight fight) {
        if (fight.vindicatorSlam != null && fight.vindicatorSlam.rig != null) {
            fight.vindicatorSlam.rig.discard(world);
            fight.vindicatorSlam = null;
        }
    }
}
