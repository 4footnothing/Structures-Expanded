package fourfootnothing.structuresexpanded.item;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.LivingEntity;

// Mushroom Mover perk: whoever hits its holder in melee is knocked away.
public final class MushroomMover {

    private static final double STRENGTH = 1.5;

    private MushroomMover() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (source.getAttacker() instanceof LivingEntity attacker && attacker == source.getSource() && attacker != entity && attacker.isAlive()
                    && entity.getMainHandStack().isOf(UniqueWeapons.MUSHROOM_MOVER)) {
                attacker.takeKnockback(STRENGTH, entity.getX() - attacker.getX(), entity.getZ() - attacker.getZ());
                attacker.velocityModified = true; // a player attacker only moves once the server sends it
            }
        });
    }
}
