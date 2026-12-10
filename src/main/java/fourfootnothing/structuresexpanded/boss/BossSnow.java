package fourfootnothing.structuresexpanded.boss;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.GameRules;

// Snow for a while after a boss dies (The Illusioner): real weather, always over in the end. Only started when it isn't already
// raining (a weather someone set stays as it was); at its end it's stopped here too, for worlds whose weather cycle is off.
public final class BossSnow {

    private static final AttachmentType<Long> UNTIL = AttachmentRegistry.createPersistent(Structuresexpanded.id("boss_snow_until"), Codec.LONG);

    private BossSnow() {
    }

    public static void register() { // loads the attachment type at startup (an unknown one is dropped on load)
    }

    public static void start(ServerWorld world, int ticks) {
        if (world.isRaining()) {
            return;
        }
        world.setWeather(0, ticks, true, false);
        world.setAttached(UNTIL, world.getTime() + ticks);
    }

    // Every tick per world.
    public static void tick(ServerWorld world) {
        Long until = world.getAttached(UNTIL);
        if (until == null || world.getTime() < until) {
            return;
        }
        world.removeAttached(UNTIL);
        if (world.isRaining() && !world.getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE)) {
            world.setWeather(0, 0, false, false); // vanilla won't stop it with the cycle off
        }
    }
}
