package fourfootnothing.structuresexpanded.client;

import fourfootnothing.structuresexpanded.enchant.Takeoff;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;

// Takeoff: the first tick off the ground after a launch starts gliding, like pressing jump in the air.
public class TakeoffClient {

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (Takeoff.pending > 0 && player != null && Takeoff.pending-- > 0 && !player.isOnGround() && player.checkGliding()) {
            player.networkHandler.sendPacket(new ClientCommandC2SPacket(player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
            Takeoff.pending = 0;
        }
    }
}
