package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaShakePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

// Screen shake sent by the server; CameraMixin adds these offsets to the view. Only the view moves, not where the player aims.
public class CameraShake {

    private static final int FADE_TICKS = 10;

    private static int left, age;
    private static float strength;

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CoppercaShakePayload.ID, (payload, context) -> context.client().execute(() -> {
            left = Math.max(left, payload.ticks());
            strength = payload.strength();
        }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            age++;
            left = Math.max(0, left - 1);
        });
    }

    public static boolean active() {
        return left > 0;
    }

    public static float yaw(float tickDelta) {
        return wobble(2.3F, tickDelta);
    }

    public static float pitch(float tickDelta) {
        return wobble(3.1F, tickDelta);
    }

    private static float wobble(float speed, float tickDelta) {
        return strength * Math.min(1F, left / (float) FADE_TICKS) * (float) Math.sin((age + tickDelta) * speed);
    }
}
