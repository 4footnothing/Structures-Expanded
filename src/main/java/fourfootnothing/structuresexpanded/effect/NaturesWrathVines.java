package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Nature's Wrath grabbing: while the effect hurts someone standing on nature, an upside-down glow berry vine tip (no berries) grows
// out of the ground round their feet; it goes as soon as they're off nature or the effect ends. The display rides them, so every
// client moves it with them (teleporting it from the server always lagged behind); it's shifted down from their head to their feet.
public class NaturesWrathVines {

    public static final String TAG = "natures_wrath_vine";
    private static final BlockState VINE = Blocks.CAVE_VINES.getDefaultState(); // the tip block, berries off
    private static final float SIZE = 1.0F, SPROUT = 0.05F, VIEW_SIZE = 3.0F;
    private static final int GROW_TICKS = 6;

    private record Vine(ServerWorld world, UUID display, long lastGrab, float rideHeight) {
    }

    private static final Map<UUID, Vine> VINES = new HashMap<>(); // grabbed entity -> its vine

    public static void register() {
        CoppercaDisplays.registerTag(TAG); // a restart's leftovers are swept
        ServerTickEvents.END_SERVER_TICK.register(server -> VINES.values().removeIf(vine -> {
            boolean gone = vine.world().getTime() - vine.lastGrab() > 1;
            if (gone) {
                CoppercaDisplays.discard(vine.world(), vine.display());
            }
            return gone;
        }));
    }

    // Called every tick the effect holds them on nature.
    public static void grab(ServerWorld world, LivingEntity entity) {
        Vine vine = VINES.get(entity.getUuid());
        Entity display = vine == null ? null : world.getEntity(vine.display());
        if (display != null && display.getVehicle() == entity) {
            float height = rideHeight(entity, display);
            if (Math.abs(height - vine.rideHeight()) > 0.01F) { // sneaking or swimming changes where riders sit
                CoppercaDisplays.animate(world, vine.display(), upsideDown(SIZE, height), 1);
            }
            VINES.put(entity.getUuid(), new Vine(world, vine.display(), world.getTime(), height));
            return;
        }
        if (vine != null) {
            CoppercaDisplays.discard(vine.world(), vine.display());
        }
        UUID id = CoppercaDisplays.summonBlock(world, entity.getPos(), VINE, TAG, upsideDown(SPROUT, 0), 1);
        DisplayEntity vineDisplay = (DisplayEntity) world.getEntity(id);
        vineDisplay.setDisplayWidth(VIEW_SIZE); // only drawn while this box is on screen; it sits on their head, the vine is at their feet
        vineDisplay.setDisplayHeight(-VIEW_SIZE);
        vineDisplay.startRiding(entity, true);
        float height = rideHeight(entity, vineDisplay);
        CoppercaDisplays.animate(world, id, upsideDown(SIZE, height), GROW_TICKS);
        VINES.put(entity.getUuid(), new Vine(world, id, world.getTime(), height));
    }

    // How far above their feet a rider sits.
    private static float rideHeight(LivingEntity entity, Entity display) {
        entity.updatePassengerPosition(display);
        return (float) (display.getY() - entity.getY());
    }

    // Flipped over (tip pointing up), standing on their feet and centred on them.
    private static AffineTransformation upsideDown(float size, float rideHeight) {
        return new AffineTransformation(new Vector3f(-size / 2, size - rideHeight, size / 2), new Quaternionf().rotateX((float) Math.PI), new Vector3f(size), null);
    }
}
