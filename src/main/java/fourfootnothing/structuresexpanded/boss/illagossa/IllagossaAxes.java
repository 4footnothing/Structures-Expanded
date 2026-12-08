package fourfootnothing.structuresexpanded.boss.illagossa;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederAxe;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

// Illagossa's axes: spinning iron axes thrown at her target (phase 2 one, phase 3 a fan of three; Weakness I + Slowness I),
// and in phase 4 a sweep: she lunges at her target if they're out of reach, then spins her axe round, hitting and throwing back everyone close.
public class IllagossaAxes {

    private static final float DAMAGE = 6, SIZE = 0.9F, SPIN = 0.6F;
    private static final int EFFECT_TICKS = 100;
    private static final double SPEED = 1.1, GRAVITY = 0.02, FAN = 2.5; // blocks between the axes of a fan, at the target
    private static final float SWEEP_DAMAGE = 8;
    private static final double SWEEP_RADIUS = 4.5, SWEEP_PUSH = 1.0, SWEEP_LIFT = 0.35, LUNGE = 1.2;
    static final int LUNGE_TICKS = 8; // from the lunge to the sweep

    static void register() { // loads the class at startup: its saved throws' kind must be known before one lands
    }

    private static final BossProjectiles.Kind AXE = BossProjectiles.kind("illagossa_axe", (world, boss, player, impact, data) -> {
        player.damage(world, boss instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().generic(), DAMAGE);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, EFFECT_TICKS, 0), boss);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, EFFECT_TICKS, 0), boss);
        CoppercaDisplays.playSound(world, impact, "minecraft:entity.player.attack.crit", 1.0F, 0.8F);
    }, (world, boss, impact, data) -> AlexnosederAxe.land(world, impact));

    static void throwAxes(MobEntity boss, ServerWorld world, ServerPlayerEntity target, int count) {
        Vec3d from = boss.getEyePos();
        Vec3d to = target.getBoundingBox().getCenter();
        Vec3d side = to.subtract(from).crossProduct(new Vec3d(0, 1, 0)).multiply(1, 0, 1);
        side = side.lengthSquared() < 1.0E-4 ? Vec3d.ZERO : side.normalize().multiply(FAN);
        boss.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, from, "minecraft:item.trident.throw", 1.0F, 0.7F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.vindicator.ambient", 1.0F, 0.9F);
        for (int i = 0; i < count; i++) {
            Vec3d aim = to.add(side.multiply(i - (count - 1) / 2.0)); // the middle one straight at them
            int ticks = BossProjectiles.flightTicks(from, aim, SPEED, 4, 30);
            BossProjectiles.launch(world, AXE, boss, new NbtCompound(), BossProjectiles.summonAxe(world, from, new ItemStack(Items.IRON_AXE), SIZE), SIZE, SPIN,
                    from, BossProjectiles.aim(from, aim, ticks, GRAVITY), GRAVITY, true);
        }
    }

    // Sweeps now if her target is in reach (true), else lunges at them: IllagossaBoss sweeps LUNGE_TICKS later.
    static boolean sweep(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        if (boss.squaredDistanceTo(target) <= SWEEP_RADIUS * SWEEP_RADIUS) {
            spin(boss, world);
            return true;
        }
        Vec3d toward = target.getPos().subtract(boss.getPos()).multiply(1, 0, 1).normalize().multiply(LUNGE);
        boss.setVelocity(toward.x, 0.35, toward.z);
        boss.velocityModified = true;
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.vindicator.celebrate", 1.5F, 1.2F);
        return false;
    }

    // A full circle of sweeps around her.
    static void spin(MobEntity boss, ServerWorld world) {
        Vec3d centre = boss.getPos();
        boss.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, centre, "minecraft:entity.player.attack.sweep", 1.5F, 0.7F);
        CoppercaDisplays.playSound(world, centre, "minecraft:item.trident.riptide_1", 1.0F, 1.2F);
        for (double radius = 1.5; radius <= SWEEP_RADIUS; radius += 1.5) {
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6;
                CoppercaDisplays.particle(world, ParticleTypes.SWEEP_ATTACK, centre.x + Math.cos(angle) * radius, centre.y + 1, centre.z + Math.sin(angle) * radius);
            }
        }
        for (ServerPlayerEntity player : StructureBosses.fighters(world, centre, SWEEP_RADIUS)) {
            if (Math.abs(player.getY() - centre.y) > 2.5) {
                continue;
            }
            player.damage(world, world.getDamageSources().mobAttack(boss), SWEEP_DAMAGE);
            Vec3d away = player.getPos().subtract(centre).multiply(1, 0, 1);
            Vec3d direction = away.lengthSquared() < 1.0E-4 ? new Vec3d(1, 0, 0) : away.normalize();
            player.setVelocity(direction.x * SWEEP_PUSH, SWEEP_LIFT, direction.z * SWEEP_PUSH);
            player.velocityModified = true;
        }
    }
}
