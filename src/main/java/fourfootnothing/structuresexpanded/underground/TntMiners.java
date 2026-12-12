package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// TNT miner zombies (TntMinerZombieEntity, entity structuresexpanded:tnt_miner_zombie): where miner zombies spawn, about 1 for every 7 of them.
// 2x a miner zombie's health, a redstone headlamp (light 4, MinerZombies), throws TNT (half power, breaks blocks) and isn't hurt by any TNT
// miner's explosions. Its back TNT lights from flint and steel used on it from behind, a burning arrow or a Fire Aspect hit; it then
// blows up (half power) and kills it, the kill going to whoever lit it: Payback (other/payback, by LIT_TAG). Look: client/render/TntMinerZombieRenderer.
public class TntMiners {

    private static final RegistryKey<EntityType<?>> KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Structuresexpanded.id("tnt_miner_zombie"));
    public static final EntityType<TntMinerZombieEntity> TYPE = Registry.register(Registries.ENTITY_TYPE, KEY,
            EntityType.Builder.<TntMinerZombieEntity>create(TntMinerZombieEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.95F).eyeHeight(1.74F)
                    .passengerAttachments(2.0125F).vehicleAttachment(-0.7F).maxTrackingRange(8).build(KEY)); // a zombie's
    public static final String LIT_TAG = "tnt_miner_lit";
    private static final int WEIGHT = 6; // 1 for every ~7 miner zombies
    private static final double HEALTH = 60.0; // 2x a miner zombie's

    public static void register() {
        FabricDefaultAttributeRegistry.register(TYPE, ZombieEntity.createZombieAttributes().add(EntityAttributes.MAX_HEALTH, HEALTH));
        MinerZombies.spawnDeepDown(TYPE, WEIGHT);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity.getType() == TYPE && source.isIn(DamageTypeTags.IS_EXPLOSION)
                && source.getAttacker() != null && source.getAttacker().getType() == TYPE));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity instanceof TntMinerZombieEntity zombie && zombie.isAlive() && lights(zombie, source.getSource(), source.getAttacker())) {
                zombie.ignite(source.getAttacker() instanceof LivingEntity attacker ? attacker : null);
            }
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!(entity instanceof TntMinerZombieEntity zombie) || !stack.isOf(Items.FLINT_AND_STEEL) || player.isSpectator() || zombie.isLit() || !behind(zombie, player.getPos())) {
                return ActionResult.PASS;
            }
            if (!world.isClient()) {
                world.playSound(null, zombie.getX(), zombie.getY(), zombie.getZ(), SoundEvents.ITEM_FLINTANDSTEEL_USE, SoundCategory.PLAYERS, 1.0F, 1.0F);
                stack.damage(1, player, LivingEntity.getSlotForHand(hand));
                zombie.ignite(player);
            }
            return ActionResult.SUCCESS;
        });
    }

    // A burning arrow, or a melee hit with a Fire Aspect weapon.
    private static boolean lights(TntMinerZombieEntity zombie, @Nullable net.minecraft.entity.Entity source, @Nullable net.minecraft.entity.Entity attacker) {
        if (source instanceof PersistentProjectileEntity arrow) {
            return arrow.isOnFire();
        }
        return source != null && source == attacker && attacker instanceof LivingEntity living && EnchantmentHelper.getLevel(zombie.getWorld().getRegistryManager()
                .getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.FIRE_ASPECT), living.getMainHandStack()) > 0;
    }

    private static boolean behind(LivingEntity zombie, Vec3d pos) {
        Vec3d facing = Vec3d.fromPolar(0, zombie.getBodyYaw());
        return facing.x * (pos.x - zombie.getX()) + facing.z * (pos.z - zombie.getZ()) < 0;
    }

    // Its back TNT goes off: dead at once, then the blast where the TNT sits.
    static void blowUp(ServerWorld world, TntMinerZombieEntity zombie, @Nullable LivingEntity igniter) {
        Vec3d back = zombie.getPos().add(Vec3d.fromPolar(0, zombie.getBodyYaw()).multiply(-0.4)).add(0, 1.2, 0);
        zombie.damage(world, world.getDamageSources().explosion(zombie, igniter), Float.MAX_VALUE);
        world.createExplosion(zombie, world.getDamageSources().explosion(zombie, igniter), null, back.x, back.y, back.z, TntMinerZombieEntity.POWER, false,
                blast(world, World.ExplosionSourceType.TNT));
    }

    // A TNT miner's blasts (its back TNT, its thrown TNT: TntEntityMixin) keep blocks with mobGriefing off, as a creeper's do.
    public static World.ExplosionSourceType blast(ServerWorld world, World.ExplosionSourceType type) {
        return world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING) ? type : World.ExplosionSourceType.MOB;
    }
}
