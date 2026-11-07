package fourfootnothing.structuresexpanded.boss.copperca;

import fourfootnothing.structuresexpanded.boss.BossScaling;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerTears;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Decides which music each player hears and tells their client (CoppercaMusicClient plays and fades it).
// Boss music: once he locks onto a player, until he dies (silent beyond BOSS_RANGE). Temple music: inside a cleared temple.
public class CoppercaMusic {

    private static final double BOSS_RANGE = 45.0;
    private static final double TEMPLE_KEEP_RANGE = 128.0; // temple music keeps playing silently within this range
    private static final int CHECK_INTERVAL = 5;

    private static class Boss {
        RegistryKey<World> world;
        Vec3d pos;

        Boss(RegistryKey<World> world, Vec3d pos) {
            this.world = world;
            this.pos = pos;
        }
    }

    private static final Map<UUID, Boss> engaged = new HashMap<>();     // Coppercas that locked onto a player
    private static final Map<UUID, Integer> lastSent = new HashMap<>(); // player -> last music state sent

    public static void register() {
        PayloadTypeRegistry.playS2C().register(CoppercaMusicPayload.ID, CoppercaMusicPayload.CODEC);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> lastSent.remove(handler.getPlayer().getUuid()));
    }

    // Every tick for each living Copperca.
    public static void trackBoss(ServerWorld world, LivingEntity copperca) {
        Boss boss = engaged.get(copperca.getUuid());
        if (boss != null) {
            boss.world = world.getRegistryKey();
            boss.pos = copperca.getPos();
        } else if (copperca instanceof MobEntity mob && mob.getTarget() instanceof PlayerEntity) {
            engaged.put(copperca.getUuid(), new Boss(world.getRegistryKey(), copperca.getPos()));
            BossScaling.onFightStart(copperca, world.getServer());
        }
    }

    public static boolean isEngaged(UUID coppercaId) {
        return engaged.containsKey(coppercaId);
    }

    public static void onBossDeath(UUID coppercaId) {
        engaged.remove(coppercaId);
    }

    public static void tick(MinecraftServer server) {
        if (server.getTicks() % CHECK_INTERVAL != 0) {
            return;
        }
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            int boss = bossStateFor(player);
            int temple = templeStateFor(player);
            int structure = StructureBosses.musicFor(player);
            int pig = NetherCageBosses.musicFor(player);
            int tears = IllusionerTears.musicFor(player);
            int state = tears * 100000 + pig * 10000 + structure * 100 + boss * 10 + temple; // structure tracks go past 9
            Integer previous = lastSent.get(player.getUuid());
            if ((previous == null || previous != state) && ServerPlayNetworking.canSend(player, CoppercaMusicPayload.ID)) {
                ServerPlayNetworking.send(player, new CoppercaMusicPayload(boss, temple, structure, pig, tears));
                lastSent.put(player.getUuid(), state);
            }
        }
    }

    private static int templeStateFor(ServerPlayerEntity player) {
        if (player.getCommandTags().contains("in_cleared_temple")) {
            return CoppercaMusicPayload.ON;
        }
        boolean nearCleared = !player.getWorld().getEntitiesByType(EntityType.MARKER, player.getBoundingBox().expand(TEMPLE_KEEP_RANGE),
                marker -> marker.getCommandTags().contains("copper_temple_cleared")).isEmpty();
        return nearCleared ? CoppercaMusicPayload.SILENT : CoppercaMusicPayload.OFF;
    }

    private static int bossStateFor(ServerPlayerEntity player) {
        if (engaged.isEmpty()) {
            return CoppercaMusicPayload.OFF;
        }
        RegistryKey<World> world = player.getWorld().getRegistryKey();
        for (Boss boss : engaged.values()) {
            if (boss.world == world && player.getPos().distanceTo(boss.pos) <= BOSS_RANGE) {
                return CoppercaMusicPayload.ON;
            }
        }
        return CoppercaMusicPayload.SILENT;
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        engaged.clear();
        lastSent.clear();
    }
}
