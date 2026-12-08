package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.UUID;

// Phase 5 (with the hail): one floating hand at a time conjures a giant ice block in its palm (IllusionerFloatingHands holds it and draws
// back), then hurls it at a player: a ring marks where it lands, it smashes down (10 damage close by, the floor pops) and bursts into small ice
// blocks flying out (IllusionerGiantCubes.smash).
final class IllusionerThrow {

    static final float SIZE = 4;
    private static final int GROW = 16, WARNING_POINTS = 28;
    private static final double GRAVITY = 0.06, SMASH_RADIUS = 3.5;
    private static final BlockState STATE = Blocks.BLUE_ICE.getDefaultState();
    private static final DustParticleEffect WARN = CoppercaDisplays.dust(0x7FD4FF, 1.5F);

    // The block appears in the palm, spinning up out of a flash.
    static UUID conjure(ServerWorld world, Vec3d at) {
        UUID block = BossProjectiles.summonBlock(world, at, STATE, 0.1F);
        CoppercaDisplays.animate(world, block, BossProjectiles.spinTransform(SIZE, (float) Math.PI * 2, true), GROW);
        IllusionerGiantCubes.flash(world, at);
        return block;
    }

    // The same block, full size, made again after a reload.
    static UUID block(ServerWorld world, Vec3d at) {
        return BossProjectiles.summonBlock(world, at, STATE, SIZE);
    }

    // Held in the palm as it moves.
    static void hold(ServerWorld world, UUID block, Vec3d at) {
        CoppercaDisplays.move(world, block, at);
    }

    // Hurled at a random player in the fight (gone if nobody is left).
    static void hurl(ServerWorld world, MobEntity boss, IllusionerBoss.Fight fight, UUID block, Vec3d from) {
        List<ServerPlayerEntity> players = IllusionerBoss.fighters(world, fight);
        if (players.isEmpty()) {
            CoppercaDisplays.discard(world, block);
            return;
        }
        ServerPlayerEntity player = players.get(world.getRandom().nextInt(players.size()));
        Vec3d to = fight.arena.surface(player.getX(), player.getZ());
        int ticks = BossProjectiles.flightTicks(from, to, 1.5, 16, 36);
        for (int i = 0; i < WARNING_POINTS; i++) {
            double angle = i * 2 * Math.PI / WARNING_POINTS;
            CoppercaDisplays.particle(world, WARN, to.x + Math.cos(angle) * SMASH_RADIUS, to.y + 0.2, to.z + Math.sin(angle) * SMASH_RADIUS, 3, 0.05, 0.3, 0.05, 0);
        }
        CoppercaDisplays.playSound(world, from, "minecraft:entity.firework_rocket.large_blast", 4F, 0.4F);
        CoppercaDisplays.playSound(world, from, "minecraft:entity.illusioner.cast_spell", 3F, 0.5F);
        IllusionerGiantCubes.launch(world, boss, block, SIZE, 0.15F, from, BossProjectiles.aim(from, to, ticks, GRAVITY), true);
    }
}
