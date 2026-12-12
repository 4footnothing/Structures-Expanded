package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaShakePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.ArrayList;
import java.util.List;

// Screen shake sent by the server; CameraMixin adds these offsets to the view. Only the view moves, not where the player aims.
// Shakes overlap: each keeps its own strength and end, the strongest still running wins.
public class CameraShake {

    private static final int FADE_TICKS = 10;

    private record Shake(int end, float strength) {
    }

    private static final List<Shake> SHAKES = new ArrayList<>();
    private static int age;

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CoppercaShakePayload.ID, (payload, context) -> context.client().execute(() ->
                SHAKES.add(new Shake(age + payload.ticks(), payload.strength()))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            age++;
            SHAKES.removeIf(shake -> shake.end() <= age);
        });
    }

    public static boolean active() {
        return !SHAKES.isEmpty();
    }

    public static float yaw(float tickDelta) {
        return wobble(2.3F, tickDelta);
    }

    public static float pitch(float tickDelta) {
        return wobble(3.1F, tickDelta);
    }

    private static float wobble(float speed, float tickDelta) {
        float strength = 0;
        for (Shake shake : SHAKES) {
            strength = Math.max(strength, shake.strength() * Math.min(1F, (shake.end() - age) / (float) FADE_TICKS));
        }
        return strength * (float) Math.sin((age + tickDelta) * speed);
    }
}
