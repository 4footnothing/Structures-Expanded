package fourfootnothing.structuresexpanded.shield;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Mobs that block with a shield like a player (graveyard zombies, some nether spire piglins: command tag TAG). It goes up while their
// target is within REACH and in sight, down for LOWERED ticks after each swing (MobEntityMixin.tryAttack) and for as long as an axe
// disables it (LivingEntityMixin.takeShieldHit, the cooldown recorded by BlocksAttacksComponentMixin). The blocking itself is vanilla's.
// GEAR_TAG (template mobs): given a shield, and a piglin a golden sword, when it first loads.
public final class MobShields {

    public static final String TAG = "shield_user", GEAR_TAG = "shield_gear";
    private static final double REACH = 8;
    private static final int LOWERED = 12;
    private static final Set<MobEntity> USERS = new LinkedHashSet<>();
    private static final Map<UUID, Long> DOWN_UNTIL = new HashMap<>(); // world time it may go up again

    private MobShields() {
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof MobEntity mob && uses(mob)) {
                if (mob.getCommandTags().contains(GEAR_TAG)) {
                    mob.removeCommandTag(GEAR_TAG);
                    mob.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    if (mob instanceof PiglinEntity) {
                        mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD)); // not a crossbow: it fights up close
                    }
                }
                USERS.add(mob);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof MobEntity mob && USERS.remove(mob)) {
                DOWN_UNTIL.remove(mob.getUuid());
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> List.copyOf(USERS).forEach(MobShields::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            USERS.clear();
            DOWN_UNTIL.clear();
        });
    }

    public static boolean uses(MobEntity mob) {
        return mob.getCommandTags().contains(TAG);
    }

    private static void tick(MobEntity mob) {
        if (!(mob.getWorld() instanceof ServerWorld world) || !mob.isAlive()) {
            return;
        }
        LivingEntity target = mob.getTarget();
        boolean up = mob.getOffHandStack().isOf(Items.SHIELD) && !mob.isAiDisabled() && target != null && target.isAlive()
                && mob.squaredDistanceTo(target) < REACH * REACH && world.getTime() >= DOWN_UNTIL.getOrDefault(mob.getUuid(), 0L)
                && mob.getVisibilityCache().canSee(target);
        if (up && !mob.isUsingItem()) {
            mob.setCurrentHand(Hand.OFF_HAND);
        } else if (!up && mob.isUsingItem() && mob.getActiveItem().isOf(Items.SHIELD)) {
            mob.clearActiveItem();
        }
    }

    // Before each swing: down for LOWERED ticks.
    public static void swing(MobEntity mob) {
        if (uses(mob)) {
            lower(mob, LOWERED);
        }
    }

    // Blocked a melee hit: an axe (or any weapon that disables blocking) knocks the shield down, as it does a player's.
    public static void shieldHit(ServerWorld world, LivingEntity blocker, LivingEntity attacker) {
        ItemStack shield = blocker instanceof MobEntity mob && uses(mob) ? blocker.getBlockingItem() : null;
        BlocksAttacksComponent blocks = shield == null ? null : shield.get(DataComponentTypes.BLOCKS_ATTACKS);
        float seconds = attacker.getWeaponDisableBlockingForSeconds();
        if (blocks != null && seconds > 0) {
            blocks.applyShieldCooldown(world, blocker, seconds, shield); // clears it, plays the break sound, comes back to disabled()
        }
    }

    // A shield cooldown on this entity (axe hit, Heavy Blow, thrown axe): it stays down that long.
    public static void disabled(LivingEntity entity, int ticks) {
        if (entity instanceof MobEntity mob && uses(mob) && ticks > 0) {
            lower(mob, ticks);
        }
    }

    private static void lower(MobEntity mob, int ticks) {
        DOWN_UNTIL.merge(mob.getUuid(), mob.getWorld().getTime() + ticks, Math::max);
        if (mob.isUsingItem() && mob.getActiveItem().isOf(Items.SHIELD)) {
            mob.clearActiveItem();
        }
    }
}
