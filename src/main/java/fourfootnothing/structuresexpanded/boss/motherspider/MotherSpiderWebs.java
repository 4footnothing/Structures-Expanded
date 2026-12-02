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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// The Mother Spider's webs: a cobweb flies out of her at 3 blocks a tick with a thin trail of silk behind it, straight at where the player
// was (or the first wall in the way). A player in its path when it lands takes 5 damage. It sticks there a moment, then falls apart.
final class MotherSpiderWebs {

    static final String TAG = "mother_spider_web";
    private static final double SPEED = 3, REACH = 24, HIT_MARGIN = 0.3, TRAIL_SPACING = 0.6;
    private static final float DAMAGE = 5, TIP_SIZE = 0.7F;
    private static final int HOLD = 6;
    private static final BlockStateParticleEffect SILK = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COBWEB.getDefaultState());

    private static final class Web {
        final ServerWorld world;
        final UUID mother, tip;
        final Vec3d from, to, dir;
        final int travel;
        int age;

        Web(ServerWorld world, UUID mother, UUID tip, Vec3d from, Vec3d to) {
            this.world = world;
            this.mother = mother;
            this.tip = tip;
            this.from = from;
            this.to = to;
            this.dir = to.subtract(from).normalize();
            this.travel = Math.max(1, MathHelper.ceil(from.distanceTo(to) / SPEED));
        }

        // Where the tip is after 'ticks' of its flight.
        Vec3d at(int ticks) {
            return from.lerp(to, MathHelper.clamp((double) ticks / travel, 0, 1));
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
            UUID tip = CoppercaDisplays.summonItem(world, from, Items.COBWEB, TAG, TIP_SIZE);
            CoppercaDisplays.billboard(world, tip);
            WEBS.add(new Web(world, mother.getUuid(), tip, from, to));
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
                teleportTip(world, web.tip, web.to, web.travel);
            }
            if (web.age <= web.travel + 1) {
                trail(world, web);
            }
            if (web.age == web.travel + 1) {
                land(world, web);
            } else if (web.age >= web.travel + 1 + HOLD) {
                CoppercaDisplays.particle(world, SILK, web.to.x, web.to.y, web.to.z, 8, 0.2, 0.2, 0.2, 0.03);
                CoppercaDisplays.discard(world, web.tip);
                it.remove();
            }
        }
    }

    // Silk along the stretch the tip flew this tick (none before it leaves her).
    private static void trail(ServerWorld world, Web web) {
        if (web.age > 1) {
            CoppercaDisplays.line(world, ParticleTypes.ITEM_COBWEB, web.at(web.age - 2), web.at(web.age - 1), TRAIL_SPACING);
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

    // Fight over or server stopping: every web of hers (all, for null) gone at once.
    static void clear(UUID mother) {
        Iterator<Web> it = WEBS.iterator();
        while (it.hasNext()) {
            Web web = it.next();
            if (mother == null || web.mother.equals(mother)) {
                CoppercaDisplays.discard(web.world, web.tip);
                it.remove();
            }
        }
    }
}
