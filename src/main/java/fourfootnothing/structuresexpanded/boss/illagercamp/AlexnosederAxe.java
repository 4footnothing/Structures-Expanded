package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

// Alexnoseder throws a spinning iron axe at his target (every 25s): a hit gives Weakness II + Slowness I for 5s. A saved projectile (AXE).
public class AlexnosederAxe {

    private static final float DAMAGE = 6;          // 3 hearts
    private static final int EFFECT_TICKS = 100;
    private static final double RANGE = 24;
    private static final double SPEED = 1.1;
    private static final double GRAVITY = 0.02;
    private static final float SIZE = 0.9F;
    private static final float SPIN = 0.6F;
    private static final ItemStackParticleEffect AXE_BITS = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.IRON_AXE));

    static void register() { // loads the class at startup: its saved throws' kind must be known before one lands
    }

    private static final BossProjectiles.Kind AXE = BossProjectiles.kind("alexnoseder_axe", (world, alex, player, impact, data) -> {
        player.damage(world, alex instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().generic(), DAMAGE);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, EFFECT_TICKS, 1), alex);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, EFFECT_TICKS, 0), alex);
        CoppercaDisplays.playSound(world, impact, "minecraft:entity.player.attack.crit", 1.0F, 0.8F);
    }, (world, alex, impact, data) -> land(world, impact));

    static void throwAxe(MobEntity alex, ServerWorld world) {
        ServerPlayerEntity target = alex.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player) && player.squaredDistanceTo(alex) <= RANGE * RANGE
                ? player : StructureBosses.nearestFighter(world, alex.getPos(), RANGE);
        if (target == null) {
            return;
        }
        Vec3d from = alex.getEyePos();
        Vec3d to = target.getBoundingBox().getCenter();
        int ticks = BossProjectiles.flightTicks(from, to, SPEED, 4, 30);
        alex.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, from, "minecraft:item.trident.throw", 1.0F, 0.7F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.vindicator.ambient", 1.0F, 0.9F);
        BossProjectiles.launch(world, AXE, alex, new NbtCompound(), BossProjectiles.summonAxe(world, from, new ItemStack(Items.IRON_AXE), SIZE), SIZE, SPIN,
                from, BossProjectiles.aim(from, to, ticks, GRAVITY), GRAVITY, true);
    }

    public static void land(ServerWorld world, Vec3d at) { // also Illagossa's axes
        CoppercaDisplays.particle(world, AXE_BITS, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.1);
        CoppercaDisplays.playSound(world, at, "minecraft:block.anvil.land", 0.4F, 1.6F);
    }
}
