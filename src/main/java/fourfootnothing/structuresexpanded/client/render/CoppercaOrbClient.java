package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbHitPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;
import java.util.Set;

// Detects a left-click on one of Copperca's orbs where it's drawn on this player's screen and tells the server.
public class CoppercaOrbClient {

    private static final double BLOCK_Y_OFFSET = 1.65; // must match the server
    private static final double BLOCK_HALF_SIZE = 0.36;
    private static final double REACH = 4.5;
    private static final Set<Item> ORB_BLOCKS = Set.of(Items.COPPER_BLOCK, Items.EXPOSED_COPPER, Items.WEATHERED_COPPER, Items.OXIDIZED_COPPER);

    private static boolean wasPressed = false;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(CoppercaOrbClient::tick);
    }

    private static void tick(MinecraftClient client) {
        boolean pressed = client.options.attackKey.isPressed();
        boolean clicked = pressed && !wasPressed;
        wasPressed = pressed;
        ClientPlayerEntity player = client.player;
        if (!clicked || player == null || client.world == null || client.currentScreen != null || player.isSpectator()) {
            return;
        }
        Vec3d eye = player.getCameraPosVec(1.0F);
        Vec3d end = eye.add(player.getRotationVec(1.0F).multiply(REACH));
        ArmorStandEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ArmorStandEntity stand : client.world.getEntitiesByClass(ArmorStandEntity.class, player.getBoundingBox().expand(REACH + 3.0), CoppercaOrbClient::isOrb)) {
            Vec3d centre = stand.getPos().add(0, BLOCK_Y_OFFSET, 0);
            Optional<Vec3d> hit = new Box(centre, centre).expand(BLOCK_HALF_SIZE).raycast(eye, end);
            if (hit.isPresent() && eye.distanceTo(hit.get()) < bestDistance) {
                bestDistance = eye.distanceTo(hit.get());
                best = stand;
            }
        }
        if (best == null) {
            return;
        }
        // A wall in front of the orb blocks the hit.
        HitResult target = client.crosshairTarget;
        if (target != null && target.getType() == HitResult.Type.BLOCK && eye.distanceTo(target.getPos()) < bestDistance) {
            return;
        }
        ClientPlayNetworking.send(new CoppercaOrbHitPayload(best.getId()));
    }

    // Orbs are invisible marker armor stands wearing a copper block.
    private static boolean isOrb(ArmorStandEntity stand) {
        return stand.isInvisible() && stand.isMarker() && ORB_BLOCKS.contains(stand.getEquippedStack(EquipmentSlot.HEAD).getItem());
    }
}
