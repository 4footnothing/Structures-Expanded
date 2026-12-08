package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederTotemShield;
import fourfootnothing.structuresexpanded.enchant.Deflection;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;

// The Illusioner's bow shoots tiny ice spikes instead of arrows (IllusionerEntityMixin): a thin pointed ice display flying like an
// arrow, nose first. 4 damage, no freezing; shatters on what it hits. A Deflection chestplate bounces them off behind a totem.
// Saved with the world (the display made again).
final class IllusionerIcicles {

    private static final double SPEED = 1.6, GRAVITY = 0.012, HIT_MARGIN = 0.25;
    private static final float DAMAGE = 4;
    private static final int MAX_AGE = 60;
    private static final BlockState ICE = Blocks.ICE.getDefaultState();
    // A sliver of ice along +z (the display's facing), centred on its position.
    private static final AffineTransformation SHAPE = new AffineTransformation(new Vector3f(-0.07F, -0.07F, -0.5F), new Quaternionf(),
            new Vector3f(0.14F, 0.14F, 1F), new Quaternionf());

    private static final class Icicle {
        static final Codec<Icicle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(i -> i.owner),
                Vec3d.CODEC.fieldOf("pos").forGetter(i -> i.pos),
                Vec3d.CODEC.fieldOf("velocity").forGetter(i -> i.velocity),
                Codec.INT.fieldOf("age").forGetter(i -> i.age),
                Codec.BOOL.fieldOf("bounced").forGetter(i -> i.bounced)
        ).apply(instance, (owner, pos, velocity, age, bounced) -> {
            Icicle icicle = new Icicle(owner, null, pos, velocity);
            icicle.age = age;
            icicle.bounced = bounced;
            return icicle;
        }));

        final UUID owner;
        UUID display; // null: read from a save, made again
        Vec3d pos, velocity;
        int age;
        boolean bounced; // off a Deflection chestplate: hits no one any more

        Icicle(UUID owner, UUID display, Vec3d pos, Vec3d velocity) {
            this.owner = owner;
            this.display = display;
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private static final SavedList<Icicle> ICICLES = new SavedList<>("illusioner_icicles", Icicle.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    // Its bow.
    static void shoot(ServerWorld world, MobEntity boss, LivingEntity target) {
        Vec3d from = boss.getEyePos(), to = target.getPos().add(0, target.getHeight() * 0.6, 0);
        Vec3d velocity = BossProjectiles.aim(from, to, Math.max(2, (int) Math.round(from.distanceTo(to) / SPEED)), GRAVITY);
        UUID id = CoppercaDisplays.summonBlock(world, from, ICE, IllusionerBoss.FX_TAG, SHAPE, 1);
        orient(world, id, velocity);
        ICICLES.of(world).add(new Icicle(boss.getUuid(), id, from, velocity));
        CoppercaDisplays.playSound(world, from, "minecraft:entity.arrow.shoot", 1.5F, 1.4F);
        CoppercaDisplays.playSound(world, from, "minecraft:block.glass.hit", 1F, 1.8F);
    }

    // Nose along its flight: display entities turn with their yaw and pitch.
    private static void orient(ServerWorld world, UUID id, Vec3d v) {
        Entity display = world.getEntity(id);
        if (display != null) {
            display.setYaw((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
            display.setPitch((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalLength())));
        }
    }

    static void tick(ServerWorld world) {
        Iterator<Icicle> it = ICICLES.of(world).iterator();
        while (it.hasNext()) {
            Icicle icicle = it.next();
            if (SavedList.waits(world, icicle.owner)) {
                continue;
            }
            if (icicle.display == null) {
                icicle.display = CoppercaDisplays.summonBlock(world, icicle.pos, ICE, IllusionerBoss.FX_TAG, SHAPE, 1);
                orient(world, icicle.display, icicle.velocity);
            }
            Entity display = world.getEntity(icicle.display);
            if (display == null || ++icicle.age > MAX_AGE) {
                CoppercaDisplays.discard(world, icicle.display);
                it.remove();
                continue;
            }
            icicle.velocity = icicle.velocity.add(0, -GRAVITY, 0);
            Vec3d from = icicle.pos, next = from.add(icicle.velocity);
            ServerPlayerEntity hit = icicle.bounced ? null : world.getEntitiesByClass(ServerPlayerEntity.class, new Box(from, next).expand(1), player -> CoppercaDisplays.isFighter(player)
                    && (player.getBoundingBox().expand(HIT_MARGIN).contains(from) || player.getBoundingBox().expand(HIT_MARGIN).raycast(from, next).isPresent())).stream().findFirst().orElse(null);
            Vec3d end = null;
            if (hit != null && Deflection.isWorn(hit)) { // bounces off a Deflection chestplate behind a totem, back the way it came
                AlexnosederTotemShield.block(world, hit, from, icicle.velocity);
                icicle.bounced = true;
                icicle.velocity = icicle.velocity.multiply(-0.6, 0.6, -0.6);
                icicle.age = Math.max(icicle.age, MAX_AGE - 15); // shatters soon after
                icicle.pos = from.add(icicle.velocity);
                display.setPosition(icicle.pos.x, icicle.pos.y, icicle.pos.z);
                orient(world, icicle.display, icicle.velocity);
                continue;
            } else if (hit != null) {
                end = hit.getBoundingBox().getCenter();
                if (world.getEntity(icicle.owner) instanceof LivingEntity boss) {
                    hit.damage(world, world.getDamageSources().mobAttack(boss), DAMAGE);
                }
            } else if (icicle.age > 1) {
                HitResult block = world.raycast(new RaycastContext(from, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, display));
                if (block.getType() == HitResult.Type.BLOCK) {
                    end = block.getPos();
                }
            }
            if (end != null) {
                CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, ICE), end.x, end.y, end.z, 10, 0.15, 0.15, 0.15, 0.1);
                CoppercaDisplays.playSound(world, end, "minecraft:block.glass.break", 0.8F, 1.6F);
                CoppercaDisplays.discard(world, icicle.display);
                it.remove();
                continue;
            }
            icicle.pos = next;
            display.setPosition(next.x, next.y, next.z);
            orient(world, icicle.display, icicle.velocity);
            if (icicle.age % 2 == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, from.x, from.y, from.z, 1, 0.02, 0.02, 0.02, 0);
            }
        }
    }

    static void clear(ServerWorld world, UUID owner) {
        ICICLES.of(world).removeIf(icicle -> {
            if (icicle.owner.equals(owner)) {
                CoppercaDisplays.discard(world, icicle.display);
                return true;
            }
            return false;
        });
    }
}
