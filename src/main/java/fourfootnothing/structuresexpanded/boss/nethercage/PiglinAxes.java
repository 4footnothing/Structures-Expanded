package fourfootnothing.structuresexpanded.boss.nethercage;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

// Spinning golden axes (or the axe it holds) thrown by the nether cage piglins: Piggy's (7s, Weakness for 1s) and Pigticus's three in a row (5s).
public class PiglinAxes {

    private static final float DAMAGE = 6; // 3 hearts
    private static final int WEAKNESS_TICKS = 20;
    private static final double RANGE = 24;
    private static final double SPEED = 1.1;
    private static final double GRAVITY = 0.02;
    private static final float SIZE = 0.9F;
    private static final float SPIN = 0.6F;
    private static final ItemStackParticleEffect AXE_BITS = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.GOLDEN_AXE));

    static void throwAxe(MobEntity piglin, ServerWorld world, boolean weakness) {
        ServerPlayerEntity target = piglin.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player) && player.squaredDistanceTo(piglin) <= RANGE * RANGE
                ? player : StructureBosses.nearestFighter(world, piglin.getPos(), RANGE);
        if (target == null) {
            return;
        }
        Vec3d from = piglin.getEyePos();
        Vec3d to = target.getBoundingBox().getCenter();
        int ticks = BossProjectiles.flightTicks(from, to, SPEED, 4, 30);
        piglin.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, from, "minecraft:item.trident.throw", 1.0F, 0.8F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.piglin_brute.angry", 1.0F, 1.1F);
        BossProjectiles.launch(world, BossProjectiles.summonItem(world, from, axe(piglin), SIZE), false, SIZE, SPIN,
                from, BossProjectiles.aim(from, to, ticks, GRAVITY), GRAVITY,
                (w, player, impact) -> {
                    player.damage(w, w.getDamageSources().mobAttack(piglin), DAMAGE);
                    if (weakness) {
                        player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, WEAKNESS_TICKS, 0), piglin);
                    }
                    CoppercaDisplays.playSound(w, impact, "minecraft:entity.player.attack.crit", 1.0F, 0.8F);
                },
                PiglinAxes::land);
    }

    // What it holds (Pigticus his own axe), else a golden axe.
    private static ItemStack axe(MobEntity piglin) {
        ItemStack held = piglin.getMainHandStack();
        return held.isEmpty() ? new ItemStack(Items.GOLDEN_AXE) : held.copy();
    }

    private static void land(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, AXE_BITS, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.1);
        CoppercaDisplays.playSound(world, at, "minecraft:block.chain.break", 0.6F, 1.2F);
    }
}
