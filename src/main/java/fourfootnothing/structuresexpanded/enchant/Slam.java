package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// Slam (maces, I-III; data/structuresexpanded/enchantment/slam.json, enchanting table): swinging (left click) while falling speeds the
// fall up by 15% / 30% / 60%, once per fall (landing, water, gliding or flying lets it work again). Called from ServerPlayNetworkHandlerMixin.
public final class Slam {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("slam"));
    private static final double[] BOOST = {1.15, 1.30, 1.60};
    private static final double FALLING = -0.1; // blocks a tick down: more than a jump's top or a step down
    private static final Set<UUID> USED = new HashSet<>(); // players who slammed in this fall

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> USED.removeIf(id -> {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
            return player == null || !player.isAlive() || player.isOnGround() || player.isTouchingWater() || player.isGliding() || player.getAbilities().flying;
        }));
    }

    public static void swing(ServerPlayerEntity player, Hand hand) {
        if (hand != Hand.MAIN_HAND || !player.getMainHandStack().isOf(Items.MACE) || USED.contains(player.getUuid())) {
            return;
        }
        int level = Math.min(EnchantLevels.level(player.getMainHandStack(), KEY), BOOST.length);
        Vec3d movement = player.getMovement(); // the server's view of how they're moving (player velocity is the client's)
        if (level <= 0 || movement.y > FALLING || player.isOnGround() || player.isGliding() || player.getAbilities().flying || player.isTouchingWater()
                || player.hasVehicle() || player.isClimbing()) {
            return;
        }
        USED.add(player.getUuid());
        player.setVelocity(movement.x, movement.y * BOOST[level - 1], movement.z);
        player.velocityModified = true; // sent to their client
        CoppercaDisplays.particle(player.getWorld(), ParticleTypes.GUST, player.getX(), player.getY() + 1, player.getZ(), 1, 0, 0, 0, 0);
        CoppercaDisplays.playSound(player.getWorld(), player.getPos(), "minecraft:item.mace.smash_air", 1F, 0.8F + level * 0.2F);
    }
}
