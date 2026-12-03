package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.SpectralArrowEntity;
import net.minecraft.item.BowItem;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;

// The Bow Bonanza branch's kills and hits (the advancements' criteria are "impossible", granted here):
// The Only Mob In The Sky Is Me (each flying mob killed by an arrow from a bow, our bows too), Longbowman (an arrow kill 100+ blocks from the
// shooter), Attack From Above (a bow kill while gliding), Air Battle (a flying mob's), Kaboom (a creeper killed by a Fireball arrow or its blast), Keep Clear (your own
// arrow hits you), Guess Gravity Does Exist (your own No Gravity arrow hits you after its gravity came back).
public final class BowAdvancements {

    private static final double LONG_SHOT = 100;
    private static final Map<EntityType<?>, String> FLYING = Map.ofEntries(Map.entry(EntityType.PHANTOM, "phantom"), Map.entry(EntityType.GHAST, "ghast"),
            Map.entry(EntityType.HAPPY_GHAST, "happy_ghast"), Map.entry(EntityType.BLAZE, "blaze"), Map.entry(EntityType.BAT, "bat"),
            Map.entry(EntityType.PARROT, "parrot"), Map.entry(EntityType.BEE, "bee"), Map.entry(EntityType.ALLAY, "allay"), Map.entry(EntityType.VEX, "vex"),
            Map.entry(EntityType.WITHER, "wither"), Map.entry(EntityType.ENDER_DRAGON, "ender_dragon"));

    private BowAdvancements() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(source.getSource() instanceof PersistentProjectileEntity arrow) || !(arrow.getOwner() instanceof ServerPlayerEntity player)) {
                return;
            }
            boolean bow = arrow.getWeaponStack() != null && arrow.getWeaponStack().getItem() instanceof BowItem;
            if (entity instanceof CreeperEntity && arrow.getCommandTags().contains(Fireball.TAG)) {
                ProgressAdvancements.grant(player, "bow/kaboom", "shot");
            }
            if (!(arrow instanceof ArrowEntity || arrow instanceof SpectralArrowEntity) || entity == player) {
                return;
            }
            String flying = FLYING.get(entity.getType());
            if (bow && flying != null) {
                ProgressAdvancements.grant(player, "bow/the_only_mob_in_the_sky_is_me", flying);
            }
            if (entity instanceof MobEntity && player.distanceTo(entity) >= LONG_SHOT) {
                ProgressAdvancements.grant(player, "bow/longbowman", "shot");
            }
            if (bow && entity instanceof MobEntity && player.isGliding()) {
                ProgressAdvancements.grant(player, "bow/attack_from_above", "shot");
                if (flying != null) {
                    ProgressAdvancements.grant(player, "bow/air_battle", "shot");
                }
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity instanceof ServerPlayerEntity player && source.getSource() instanceof PersistentProjectileEntity arrow && arrow.getOwner() == player) {
                ProgressAdvancements.grant(player, "bow/keep_clear", "hit");
                if (arrow.getCommandTags().contains(NoGravity.TAG) && !arrow.hasNoGravity()) {
                    ProgressAdvancements.grant(player, "bow/guess_gravity_does_exist", "hit");
                }
            }
        });
    }
}
