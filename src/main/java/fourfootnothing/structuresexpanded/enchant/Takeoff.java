package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.PhantomEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

// Takeoff (elytra, I; data/structuresexpanded/enchantment/takeoff.json): a firework rocket used standing on the ground launches the wearer
// the way they look; once airborne the client starts gliding (client/TakeoffClient) and the rocket, already attached, boosts as usual.
// Hooked in mixin/item/FireworkRocketItemMixin. Book: phantoms killed by a player, 5%.
public class Takeoff {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("takeoff"));
    private static final float PHANTOM_CHANCE = 0.05F;
    private static final double LAUNCH = 1.0, LIFT = 0.5, MIN_LOOK_Y = 0.3;
    private static final int GLIDE_WINDOW = 10;
    public static int pending; // client only: ticks left to start gliding after a launch

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof PhantomEntity && context.get(LootContextParameters.ATTACKING_ENTITY) instanceof PlayerEntity
                    && context.getRandom().nextFloat() < PHANTOM_CHANCE) {
                drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), KEY, 1));
            }
        });
    }

    public static boolean canTakeOff(PlayerEntity player) {
        ItemStack chest = player.getEquippedStack(EquipmentSlot.CHEST);
        return !player.isGliding() && player.isOnGround() && !player.hasVehicle() && !player.isTouchingWater()
                && LivingEntity.canGlideWith(chest, EquipmentSlot.CHEST) && EnchantLevels.level(chest, KEY) > 0;
    }

    // Server: the rocket, as vanilla fires it for a glider. Client: the jump; the glide follows once off the ground.
    public static void launch(World world, PlayerEntity player, ItemStack rocket) {
        if (world instanceof ServerWorld serverWorld) {
            ProjectileEntity.spawn(new FireworkRocketEntity(world, rocket, player), serverWorld, rocket);
            rocket.decrementUnlessCreative(1, player);
            player.incrementStat(Stats.USED.getOrCreateStat(Items.FIREWORK_ROCKET));
        } else {
            Vec3d look = player.getRotationVector();
            player.setVelocity(new Vec3d(look.x, Math.max(look.y, MIN_LOOK_Y), look.z).normalize().multiply(LAUNCH).add(0, LIFT, 0));
            pending = GLIDE_WINDOW;
        }
    }
}
