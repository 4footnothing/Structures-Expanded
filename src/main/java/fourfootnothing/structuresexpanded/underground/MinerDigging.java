package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageLock;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Miner zombies dig to a player they can't walk to (hiding in a wall or a sealed hole), like The Withered: a block at a time toward
// them, a stair up or down when they are higher or lower, each block taking as long as the zombie's pickaxe would take a player
// (no Efficiency, the cracks shown; a block the pickaxe can't harvest takes the player's slow time and drops nothing). The pickaxe
// never wears. Not with mobGriefing off, not in a guarded boss structure or locked nether cage, never blocks with a block entity.
public final class MinerDigging {

    private static final double RANGE = 24;   // blocks: digs toward a target this close
    private static final int CHECK = 20, STUCK = 2; // a path check every second; this many failed in a row starts digging

    private static final class Dig {
        BlockPos pos;
        int done, needed;
        boolean harvest;
        int stuck; // failed path checks in a row
    }

    private static final Map<MinerZombieEntity, Dig> DIGS = new HashMap<>();

    private MinerDigging() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(world -> MinerZombies.MINERS.in(world).forEach(zombie -> tick(world, zombie)));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof MinerZombieEntity zombie) {
                stop(world, zombie);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DIGS.clear());
    }

    private static void tick(ServerWorld world, MinerZombieEntity zombie) {
        LivingEntity target = zombie.getTarget();
        if (!(target instanceof PlayerEntity) || !target.isAlive() || !zombie.isAlive() || zombie.isAiDisabled()
                || zombie.squaredDistanceTo(target) > RANGE * RANGE || !world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            stop(world, zombie);
            return;
        }
        Dig dig = DIGS.computeIfAbsent(zombie, z -> new Dig());
        if (dig.pos == null) {
            if (dig.stuck < STUCK) { // walking: is the player out of reach?
                if (zombie.age % CHECK == 0) {
                    Path path = zombie.getNavigation().findPathTo(target, 0);
                    dig.stuck = path != null && path.reachesTarget() ? 0 : dig.stuck + 1;
                }
                return;
            }
            if (!next(world, zombie, target, dig)) {
                dig.stuck = 0; // nothing to dig here: walk on, check again
                return;
            }
        }
        BlockState state = world.getBlockState(dig.pos);
        if (!breakable(world, dig.pos, state) || !dig.pos.isWithinDistance(zombie.getBlockPos(), 3)) {
            world.setBlockBreakingInfo(zombie.getId(), dig.pos, -1);
            dig.pos = null; // gone or moved away from it: pick again
            return;
        }
        zombie.getNavigation().stop();
        zombie.getLookControl().lookAt(Vec3d.ofCenter(dig.pos));
        if (dig.done % 5 == 0) {
            zombie.swingHand(Hand.MAIN_HAND);
            world.playSound(null, dig.pos, state.getSoundGroup().getHitSound(), SoundCategory.HOSTILE, 0.5F, 0.8F);
        }
        if (++dig.done < dig.needed) {
            world.setBlockBreakingInfo(zombie.getId(), dig.pos, dig.done * 10 / dig.needed);
            return;
        }
        world.setBlockBreakingInfo(zombie.getId(), dig.pos, -1);
        world.breakBlock(dig.pos, dig.harvest, zombie);
        dig.pos = null; // the next block straight away, while it still can't walk there (stuck stays)
        dig.stuck = STUCK - 1; // one more failed check before the next block, so it walks through when the way is open
        zombie.getNavigation().startMovingTo(target, 1);
    }

    // The block in its way to the target: clear over its head then the step when the target is higher, the step down when lower.
    private static boolean next(ServerWorld world, MinerZombieEntity zombie, LivingEntity target, Dig dig) {
        BlockPos feet = zombie.getBlockPos();
        double dx = target.getX() - zombie.getX(), dz = target.getZ() - zombie.getZ();
        int dy = target.getBlockY() - feet.getY();
        BlockPos ahead = feet.offset(Direction.getFacing(dx, 0, dz));
        List<BlockPos> order = dx * dx + dz * dz < 1 ? (dy > 0 ? List.of(feet.up(2)) : dy < 0 ? List.of(feet.down()) : List.of())
                : dy > 0 ? List.of(feet.up(2), ahead.up(2), ahead.up()) : dy < 0 ? List.of(ahead.up(), ahead, ahead.down()) : List.of(ahead.up(), ahead);
        ItemStack tool = zombie.getMainHandStack();
        for (BlockPos pos : order) {
            BlockState state = world.getBlockState(pos);
            if (breakable(world, pos, state)) {
                float hardness = state.getHardness(world, pos);
                dig.pos = pos;
                dig.done = 0;
                dig.harvest = !state.isToolRequired() || tool.isSuitableFor(state);
                dig.needed = Math.max(1, MathHelper.ceil(hardness * (dig.harvest ? 30 : 100) / tool.getMiningSpeedMultiplier(state))); // a player's time
                return true;
            }
        }
        return false;
    }

    private static boolean breakable(ServerWorld world, BlockPos pos, BlockState state) {
        return !state.getCollisionShape(world, pos).isEmpty() && state.getHardness(world, pos) >= 0 && world.getBlockEntity(pos) == null
                && !BossArenas.isProtected(world, pos) && !NetherCageLock.isProtected(world, pos, 0);
    }

    private static void stop(ServerWorld world, MinerZombieEntity zombie) {
        Dig dig = DIGS.remove(zombie);
        if (dig != null && dig.pos != null) {
            world.setBlockBreakingInfo(zombie.getId(), dig.pos, -1);
        }
    }
}
