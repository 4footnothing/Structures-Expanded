package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilPull;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

// Freeze (the Illusioner's Pupil's water wave and ice beams): the player is held where they were, inside a 1x2 block of ice,
// until it runs out. Another player hitting them (melee or a projectile) breaks the ice and ends it, without hurting them.
public class Frozen {

    public static final String TAG = "freeze_ice";
    private static final BlockStateParticleEffect ICE_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState());

    private record Hold(ServerWorld world, Vec3d pos, UUID ice) {
    }

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();

    public static void freeze(ServerPlayerEntity player, int ticks) {
        player.addStatusEffect(new StatusEffectInstance(ModEffects.FREEZE, ticks, 0, false, false, true));
    }

    public static void register() {
        CoppercaDisplays.registerTag(TAG); // leftover ice after a restart is swept
        ServerTickEvents.END_WORLD_TICK.register(Frozen::tick);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
                entity instanceof ServerPlayerEntity target && target != player && thaw(target) ? ActionResult.SUCCESS : ActionResult.PASS);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayerEntity target && source.getAttacker() instanceof PlayerEntity other && other != target && thaw(target)));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> HOLDS.clear());
    }

    // Breaks them out; true if they were frozen.
    private static boolean thaw(ServerPlayerEntity player) {
        if (!player.hasStatusEffect(ModEffects.FREEZE)) {
            return false;
        }
        player.removeStatusEffect(ModEffects.FREEZE);
        release(player.getUuid());
        return true;
    }

    private static void tick(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            Hold hold = HOLDS.get(player.getUuid());
            if (!player.isAlive() || !player.hasStatusEffect(ModEffects.FREEZE)) {
                if (hold != null) {
                    release(player.getUuid());
                }
                continue;
            }
            if (hold == null || hold.world() != world) {
                if (hold != null) {
                    release(player.getUuid());
                }
                hold = new Hold(world, player.getPos(), CoppercaDisplays.summonBlock(world, player.getPos(), Blocks.ICE.getDefaultState(), TAG,
                        new float[] {1F, 2F, 1F}, new float[] {-0.5F, 0, -0.5F}));
                HOLDS.put(player.getUuid(), hold);
                CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, player.getX(), player.getBodyY(0.5), player.getZ(), 20, 0.4, 0.8, 0.4, 0.03);
                CoppercaDisplays.playSound(world, player.getPos(), "minecraft:block.glass.place", 1.5F, 0.7F);
                CoppercaDisplays.playSound(world, player.getPos(), "minecraft:entity.player.hurt_freeze", 1.5F, 1F);
            }
            if (PupilPull.isPulled(player)) { // a boss pull wins: the ice goes along
                hold = new Hold(world, player.getPos(), hold.ice());
                HOLDS.put(player.getUuid(), hold);
                CoppercaDisplays.move(world, hold.ice(), hold.pos());
            } else if (player.getPos().squaredDistanceTo(hold.pos()) > 1e-4) {
                player.networkHandler.requestTeleport(new PlayerPosition(hold.pos(), Vec3d.ZERO, 0, 0), PositionFlag.ROT); // keeps their view
            }
            player.onLanding(); // held in the air: no fall damage built up
        }
        Iterator<Map.Entry<UUID, Hold>> it = HOLDS.entrySet().iterator();
        while (it.hasNext()) { // left the world (logged out, changed dimension)
            Map.Entry<UUID, Hold> entry = it.next();
            if (entry.getValue().world() == world && !(world.getEntity(entry.getKey()) instanceof ServerPlayerEntity)) {
                CoppercaDisplays.discard(world, entry.getValue().ice());
                it.remove();
            }
        }
    }

    private static void release(UUID id) {
        Hold hold = HOLDS.remove(id);
        if (hold == null) {
            return;
        }
        Vec3d middle = hold.pos().add(0, 1, 0);
        CoppercaDisplays.discard(hold.world(), hold.ice());
        CoppercaDisplays.particle(hold.world(), ICE_BITS, middle.x, middle.y, middle.z, 30, 0.35, 0.7, 0.35, 0.15);
        CoppercaDisplays.playSound(hold.world(), middle, "minecraft:block.glass.break", 1.2F, 1F);
    }
}
