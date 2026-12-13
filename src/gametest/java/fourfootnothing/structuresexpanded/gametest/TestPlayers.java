package fourfootnothing.structuresexpanded.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.NetworkSide;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.Set;
import java.util.UUID;

// Players that join the test server as a real client would (player list, saved player data), in any game mode;
// TestContext's own mock player is always creative.
final class TestPlayers {

    private TestPlayers() {
    }

    static ServerPlayerEntity join(ServerWorld world, String name, GameMode mode, Vec3d pos) {
        return join(world, new GameProfile(UUID.randomUUID(), name), mode, pos);
    }

    // The same profile again = the same player logging back in (their saved data loads).
    static ServerPlayerEntity join(ServerWorld world, GameProfile profile, GameMode mode, Vec3d pos) {
        MinecraftServer server = world.getServer();
        ConnectedClientData data = ConnectedClientData.createDefault(profile, false);
        ServerPlayerEntity player = new ServerPlayerEntity(server, world, profile, data.syncedOptions());
        ClientConnection connection = new ClientConnection(NetworkSide.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerManager().onPlayerConnect(connection, player, data);
        player.changeGameMode(mode);
        moveTo(player, world, pos);
        return player;
    }

    static void moveTo(ServerPlayerEntity player, ServerWorld world, Vec3d pos) {
        player.teleport(world, pos.x, pos.y, pos.z, Set.of(), 0, 0, true);
    }

    static void quit(ServerPlayerEntity player) {
        player.getServer().getPlayerManager().remove(player);
    }
}
