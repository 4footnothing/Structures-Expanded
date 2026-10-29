package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Nature's Wrath grabbing: while the effect hurts someone standing on nature, an upside-down glow berry vine tip (no berries) grows
// out of the ground round their feet and follows them; it goes as soon as they're off nature or the effect ends.
public class NaturesWrathVines {

    private static final String TAG = "natures_wrath_vine";
    private static final BlockState VINE = Blocks.CAVE_VINES.getDefaultState(); // the tip block, berries off
    private static final float SIZE = 1.0F, SPROUT = 0.05F;
    private static final int GROW_TICKS = 6;

    private record Vine(ServerWorld world, UUID display, long lastGrab) {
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
        if (vine != null && vine.world() == world) {
            CoppercaDisplays.move(world, vine.display(), entity.getPos());
            VINES.put(entity.getUuid(), new Vine(world, vine.display(), world.getTime()));
            return;
        }
        if (vine != null) {
            CoppercaDisplays.discard(vine.world(), vine.display());
        }
        UUID display = CoppercaDisplays.summonBlock(world, entity.getPos(), VINE, TAG, upsideDown(SPROUT), 1);
        CoppercaDisplays.animate(world, display, upsideDown(SIZE), GROW_TICKS);
        VINES.put(entity.getUuid(), new Vine(world, display, world.getTime()));
    }

    // Flipped over (tip pointing up), standing on the display's position and centred on it.
    private static AffineTransformation upsideDown(float size) {
        return new AffineTransformation(new Vector3f(-size / 2, size, size / 2), new Quaternionf().rotateX((float) Math.PI), new Vector3f(size), null);
    }
}
