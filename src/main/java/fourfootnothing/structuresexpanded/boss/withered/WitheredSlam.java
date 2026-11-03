package fourfootnothing.structuresexpanded.boss.withered;

import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BundleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

// Phase 2+: the Withered slams the ground. A black wave turns every block within 6 into blackstone for 2.5s
// (only what players see: fake block updates, the world never changes). Fighters within 6 take 8 damage through armour and Wither 10s.
class WitheredSlam {

    private static final int RADIUS = 6, DOWN = 3, UP = 3, HOLD = 50, WITHER_TICKS = 200, VIEW = 64;
    private static final float DAMAGE = 8;
    private static final BlockState BLACKSTONE = Blocks.BLACKSTONE.getDefaultState();

    private static final class Wave {
        final ServerWorld world;
        final BlockPos centre;
        final List<List<BlockPos>> rings = new ArrayList<>(); // by distance: the wave spreads one ring a tick
        int age;

        Wave(ServerWorld world, BlockPos centre) {
            this.world = world;
            this.centre = centre;
        }
    }

    private static final List<Wave> WAVES = new ArrayList<>();

    static void clear() {
        WAVES.clear();
    }

    static void slam(MobEntity boss, ServerWorld world) {
        Wave wave = new Wave(world, boss.getBlockPos());
        for (int i = 0; i <= RADIUS; i++) {
            wave.rings.add(new ArrayList<>());
        }
        for (BlockPos pos : BlockPos.iterate(wave.centre.add(-RADIUS, -DOWN, -RADIUS), wave.centre.add(RADIUS, UP, RADIUS))) {
            double distance = Math.sqrt(pos.getSquaredDistance(wave.centre.getX(), pos.getY(), wave.centre.getZ()));
            if (distance <= RADIUS && isShown(world, pos)) {
                wave.rings.get((int) distance).add(pos.toImmutable());
            }
        }
        WAVES.add(wave);
        boss.swingHand(Hand.MAIN_HAND);
        Vec3d centre = boss.getPos();
        CoppercaDisplays.playSound(world, centre, "item.mace.smash_ground_heavy", 2F, 0.6F);
        CoppercaDisplays.playSound(world, centre, "entity.wither.break_block", 1F, 0.7F);
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, centre.x, centre.y + 0.2, centre.z, 60, RADIUS / 2.0, 0.2, RADIUS / 2.0, 0.05);
        CoppercaDisplays.particle(world, WitheredSpiral.BLACK, centre.x, centre.y + 0.3, centre.z, 80, RADIUS / 2.0, 0.3, RADIUS / 2.0, 0);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, centre, RADIUS)) {
            player.damage(world, world.getDamageSources().indirectMagic(boss, boss), DAMAGE);
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, WITHER_TICKS), boss);
        }
    }

    // A full block with no block entity that touches something see-through (hidden ones would change nothing).
    private static boolean isShown(ServerWorld world, BlockPos pos) {
        if (!world.getBlockState(pos).isFullCube(world, pos) || world.getBlockEntity(pos) != null) {
            return false;
        }
        for (Direction direction : Direction.values()) {
            BlockPos next = pos.offset(direction);
            if (!world.getBlockState(next).isFullCube(world, next)) {
                return true;
            }
        }
        return false;
    }

    static void tickWorld(ServerWorld world) {
        WAVES.removeIf(wave -> {
            if (wave.world != world) {
                return false;
            }
            if (wave.age < wave.rings.size()) {
                send(wave, wave.rings.get(wave.age), false);
            }
            if (++wave.age < wave.rings.size() + HOLD) {
                return false;
            }
            wave.rings.forEach(ring -> send(wave, ring, true)); // back to what's really there
            return true;
        });
    }

    private static void send(Wave wave, List<BlockPos> blocks, boolean real) {
        if (blocks.isEmpty()) {
            return;
        }
        List<Packet<? super ClientPlayPacketListener>> packets = new ArrayList<>();
        for (BlockPos pos : blocks) {
            packets.add(real ? new BlockUpdateS2CPacket(wave.world, pos) : new BlockUpdateS2CPacket(pos, BLACKSTONE));
        }
        BundleS2CPacket bundle = new BundleS2CPacket(packets);
        for (ServerPlayerEntity player : wave.world.getPlayers(player -> player.getBlockPos().isWithinDistance(wave.centre, VIEW))) {
            player.networkHandler.sendPacket(bundle);
        }
    }
}
