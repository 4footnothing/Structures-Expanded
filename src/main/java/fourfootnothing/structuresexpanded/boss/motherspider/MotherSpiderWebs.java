package fourfootnothing.structuresexpanded.boss.motherspider;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// The Mother Spider's web lines, shot the way Spider-Man shoots one: a thin white strand runs out of her at 3 blocks a tick, a cobweb
// at its tip, straight at where the player was (or the first wall in the way). A player the strand touches when it lands takes 5 damage.
// It stays stuck there a moment, then snaps back into her.
final class MotherSpiderWebs {

    static final String TAG = "mother_spider_web";
    private static final double SPEED = 3, REACH = 24, HIT_MARGIN = 0.3;
    private static final float WIDTH = 0.07F, DAMAGE = 5, TIP_SIZE = 0.7F;
    private static final int HOLD = 6, RETRACT = 4;
    private static final BlockStateParticleEffect SILK = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COBWEB.getDefaultState());

    private static final class Web {
        final ServerWorld world;
        final UUID mother, strand, tip;
        final Vec3d from, to, dir;
        final float length;
        final int travel;
        int age;

        Web(ServerWorld world, UUID mother, UUID strand, UUID tip, Vec3d from, Vec3d to) {
            this.world = world;
            this.mother = mother;
            this.strand = strand;
            this.tip = tip;
            this.from = from;
            this.to = to;
            this.dir = to.subtract(from).normalize();
            this.length = (float) from.distanceTo(to);
            this.travel = Math.max(1, MathHelper.ceil(length / SPEED));
        }
    }

    private static final List<Web> WEBS = new ArrayList<>();

    private MotherSpiderWebs() {
    }

    // One web at every fighter she can see within reach.
    static int shoot(ServerWorld world, MobEntity mother, List<ServerPlayerEntity> fighters) {
        int shot = 0;
        for (ServerPlayerEntity player : fighters) {
            if (mother.squaredDistanceTo(player) > REACH * REACH || !mother.canSee(player)) {
                continue;
            }
            Vec3d from = mother.getEyePos();
            Vec3d aim = player.getPos().add(0, player.getHeight() * 0.6, 0);
            HitResult wall = world.raycast(new RaycastContext(from, aim, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mother));
            Vec3d to = wall.getType() == HitResult.Type.MISS ? aim : wall.getPos();
            if (from.squaredDistanceTo(to) < 1) {
                continue;
            }
            Vec3d dir = to.subtract(from).normalize();
            UUID strand = CoppercaDisplays.summonBlock(world, from, Blocks.WHITE_WOOL.getDefaultState(), TAG, strand(dir, 0.01F), 1);
            UUID tip = CoppercaDisplays.summonItem(world, from, Items.COBWEB, TAG, TIP_SIZE);
            CoppercaDisplays.billboard(world, tip);
            WEBS.add(new Web(world, mother.getUuid(), strand, tip, from, to));
            shot++;
        }
        if (shot > 0) {
            CoppercaDisplays.playSound(world, mother.getPos(), "entity.fishing_bobber.throw", 1.5F, 0.6F);
            CoppercaDisplays.playSound(world, mother.getPos(), "entity.spider.ambient", 1.2F, 0.7F);
        }
        return shot;
    }

    static void tickWorld(ServerWorld world) {
        Iterator<Web> it = WEBS.iterator();
        while (it.hasNext()) {
            Web web = it.next();
            if (web.world != world) {
                continue;
            }
            web.age++;
            if (web.age == 1) { // spawned last tick: now it can glide out
                CoppercaDisplays.animate(world, web.strand, strand(web.dir, web.length), web.travel);
                teleportTip(world, web.tip, web.to, web.travel);
            } else if (web.age == web.travel + 1) {
                land(world, web);
            } else if (web.age == web.travel + 1 + HOLD) {
                CoppercaDisplays.discard(world, web.tip);
                CoppercaDisplays.animate(world, web.strand, strand(web.dir, 0.01F), RETRACT);
                CoppercaDisplays.playSound(world, web.from, "block.wool.break", 0.8F, 1.6F);
            } else if (web.age >= web.travel + 1 + HOLD + RETRACT) {
                CoppercaDisplays.discard(world, web.strand);
                it.remove();
            }
        }
    }

    private static void land(ServerWorld world, Web web) {
        CoppercaDisplays.particle(world, SILK, web.to.x, web.to.y, web.to.z, 12, 0.25, 0.25, 0.25, 0.05);
        CoppercaDisplays.playSound(world, web.to, "block.wool.place", 1.0F, 0.6F);
        Entity mother = world.getEntity(web.mother);
        for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player)
                && player.getBoundingBox().expand(HIT_MARGIN).raycast(web.from, web.to.add(web.dir.multiply(HIT_MARGIN))).isPresent())) {
            player.damage(world, mother instanceof LivingEntity living ? world.getDamageSources().mobAttackNoAggro(living) : world.getDamageSources().generic(), DAMAGE);
            CoppercaDisplays.particle(world, SILK, player.getX(), player.getBodyY(0.5), player.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
        }
    }

    private static void teleportTip(ServerWorld world, UUID tip, Vec3d to, int ticks) {
        if (world.getEntity(tip) instanceof DisplayEntity display) {
            display.setTeleportDuration(ticks);
            display.setPosition(to.x, to.y, to.z);
        }
    }

    // A thin box from the display's position along dir: rotated so its height runs along dir, its base centred on the position.
    private static AffineTransformation strand(Vec3d dir, float length) {
        Quaternionf rotation = new Quaternionf().rotationTo(0, 1, 0, (float) dir.x, (float) dir.y, (float) dir.z);
        Vector3f offset = rotation.transform(new Vector3f(-WIDTH / 2, 0, -WIDTH / 2));
        return new AffineTransformation(offset, rotation, new Vector3f(WIDTH, length, WIDTH), new Quaternionf());
    }

    // Fight over or server stopping: every web of hers (all, for null) gone at once.
    static void clear(UUID mother) {
        Iterator<Web> it = WEBS.iterator();
        while (it.hasNext()) {
            Web web = it.next();
            if (mother == null || web.mother.equals(mother)) {
                CoppercaDisplays.discard(web.world, web.strand);
                CoppercaDisplays.discard(web.world, web.tip);
                it.remove();
            }
        }
    }
}
