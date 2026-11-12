package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.ClampedEntityAttribute;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;

// Iridium Upgrade (SmithingUpgrade.IRIDIUM): melee weapons get +1 Life Steal, a player attribute; each point heals the attacker 10% of the damage
// their melee hit dealt (not projectiles).
public class Iridium {

    public static final RegistryEntry<EntityAttribute> LIFE_STEAL = Registry.registerReference(Registries.ATTRIBUTE, Structuresexpanded.id("life_steal"),
            new ClampedEntityAttribute("attribute.name.structuresexpanded.life_steal", 0, 0, 10).setTracked(true));
    private static final float HEAL_PER_POINT = 0.1F;

    public static void register() {
        FabricDefaultAttributeRegistry.register(EntityType.PLAYER, PlayerEntity.createPlayerAttributes().add(LIFE_STEAL));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (!blocked && damageTaken > 0 && source.getAttacker() instanceof PlayerEntity player && source.getSource() == player
                    && !source.isOf(DamageTypes.THORNS)) { // a direct hit, not an arrow (thorns names its wearer as both)
                double points = player.getAttributeValue(LIFE_STEAL);
                if (points > 0) player.heal((float) (damageTaken * HEAL_PER_POINT * points));
            }
        });
    }
}
