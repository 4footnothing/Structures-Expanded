package fourfootnothing.structuresexpanded.boss.motherspider;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.util.Uuids;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// The Mother Spider's webs: a cobweb flies out of her at 3 blocks a tick with a thin trail of silk behind it, straight at where the player
// was (or the first wall in the way). A player in its path when it lands takes 5 damage. It sticks there a moment, then falls apart.
// Her webs are kept in her saved fight (MotherSpiderBoss.Fight): a loaded one gets a new tip where it was and flies on.
final class MotherSpiderWebs {

    static final String TAG = "mother_spider_web";
    private static final double SPEED = 3, REACH = 24, HIT_MARGIN = 0.3, TRAIL_SPACING = 0.6;
    private static final float DAMAGE = 5, TIP_SIZE = 0.7F;
    private static final int HOLD = 6;
    private static final BlockStateParticleEffect SILK = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COBWEB.getDefaultState());

    static final class Web {
        static final Codec<Web> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("from").forGetter(web -> web.from),
                Vec3d.CODEC.fieldOf("to").forGetter(web -> web.to),
                Codec.INT.fieldOf("age").forGetter(web -> web.age),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("tip").forGetter(web -> Optional.ofNullable(web.tip))
        ).apply(instance, (from, to, age, tip) -> {
            Web web = new Web(tip.orElse(null), from, to);
            web.age = age;
            web.loaded = true;
            return web;
        }));

        final Vec3d from, to, dir;
        final int travel;
        UUID tip;
        int age, glide; // glide: the age its tip set off from (a loaded web: where it was), -1 once it has landed
        boolean loaded; // read from a save: its tip is made again on its first tick

        Web(UUID tip, Vec3d from, Vec3d to) {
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

    private MotherSpiderWebs() {
    }

    // One web at every fighter she can see within reach.
    static int shoot(ServerWorld world, MobEntity mother, List<ServerPlayerEntity> fighters, List<Web> webs) {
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
            webs.add(new Web(tip, from, to));
            shot++;
        }
        if (shot > 0) {
            CoppercaDisplays.playSound(world, mother.getPos(), "entity.fishing_bobber.throw", 1.5F, 0.6F);
            CoppercaDisplays.playSound(world, mother.getPos(), "entity.spider.ambient", 1.2F, 0.7F);
        }
        return shot;
    }

    // Every tick of hers (not while her fight is paused).
    static void tick(ServerWorld world, MobEntity mother, List<Web> webs) {
        Iterator<Web> it = webs.iterator();
        while (it.hasNext()) {
            Web web = it.next();
            if (web.loaded) {
                reload(world, web);
            }
            web.age++;
            if (web.glide >= 0 && web.age == web.glide + 1) { // spawned last tick: now it can glide out
                teleportTip(world, web.tip, web.to, Math.max(1, web.travel - web.glide));
            }
            if (web.age <= web.travel + 1) {
                trail(world, web);
            }
            if (web.age == web.travel + 1) {
                land(world, mother, web);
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

    // A web read from a save: the tip it had (if still there) goes, a new one stands where the old one was this far into its flight.
    private static void reload(ServerWorld world, Web web) {
        web.loaded = false;
        CoppercaDisplays.discard(world, web.tip);
        boolean landed = web.age >= web.travel + 1;
        web.tip = CoppercaDisplays.summonItem(world, landed ? web.to : web.at(Math.max(0, web.age - 1)), Items.COBWEB, TAG, TIP_SIZE);
        CoppercaDisplays.billboard(world, web.tip);
        web.glide = landed ? -1 : web.age;
    }

    private static void land(ServerWorld world, Entity mother, Web web) {
        CoppercaDisplays.particle(world, SILK, web.to.x, web.to.y, web.to.z, 12, 0.25, 0.25, 0.25, 0.05);
        CoppercaDisplays.playSound(world, web.to, "block.wool.place", 1.0F, 0.6F);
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

    // Fight over or she died: her webs gone at once.
    static void clear(ServerWorld world, List<Web> webs) {
        webs.forEach(web -> CoppercaDisplays.discard(world, web.tip));
        webs.clear();
    }
}
