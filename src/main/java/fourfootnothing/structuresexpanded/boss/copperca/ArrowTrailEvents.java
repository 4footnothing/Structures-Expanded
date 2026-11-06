package fourfootnothing.structuresexpanded.boss.copperca;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Copperca's arrows: SCRAPE trail in phases 1-2; in phase 3 the real arrow is hidden and a flying lightning rod with an orange trail is shown.
public class ArrowTrailEvents {

    private static final String ARROW_TAG = "copperca_arrow"; // every Copperca arrow
    public static final String ROD_TAG = "copperca_rod";      // phase 3 arrows (shown as a rod)
    private static final String DISPLAY_TAG = "copperca_rod_display";
    private static final float ROD_SCALE = 1.0F;
    private static final double TRAIL_SPACING = 0.3;
    private static final double HIDE_RANGE = 128.0;

    private static class Rod {
        final ServerWorld world;
        final UUID displayId;
        Vec3d lastPos;
        Vec3d lastDir;

        Rod(ServerWorld world, UUID displayId, Vec3d lastPos, Vec3d lastDir) {
            this.world = world;
            this.displayId = displayId;
            this.lastPos = lastPos;
            this.lastDir = lastDir;
        }
    }

    private static final Map<UUID, ServerWorld> arrows = new HashMap<>(); // Copperca arrows to tick (no world scan needed)
    private static final Map<UUID, Vec3d> lastArrowPos = new HashMap<>(); // normal arrow -> position last tick
    private static final Map<UUID, Rod> rods = new HashMap<>();           // rod arrow -> its rod display

    static {
        CoppercaDisplays.registerTag(DISPLAY_TAG);
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!(entity instanceof PersistentProjectileEntity arrow)) {
                return;
            }
            boolean tagged = arrow.getCommandTags().contains(ARROW_TAG); // reloaded from disk
            if (arrow.getOwner() instanceof LivingEntity owner && CoppercaOrbitEvents.isCopperca(owner)) {
                arrow.addCommandTag(ARROW_TAG);
                // Freshly fired phase 3 arrows become rods and use up a rod from his ring.
                if (!tagged && CoppercaOrbitEvents.isPhaseThree(owner)) {
                    arrow.addCommandTag(ROD_TAG);
                    CoppercaRodRing.consumeRod(owner);
                    removePunch(arrow);
                }
            }
            if (arrow.getType() == EntityType.ARROW && arrow.getCommandTags().contains(ARROW_TAG)) {
                arrows.put(arrow.getUuid(), world);
            }
        });
    }

    // Every tick per world (called from CoppercaOrbitEvents).
    public static void tick(ServerWorld world) {
        if (arrows.isEmpty() && rods.isEmpty()) {
            return;
        }
        Set<UUID> alive = new HashSet<>();
        Iterator<Map.Entry<UUID, ServerWorld>> iterator = arrows.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, ServerWorld> entry = iterator.next();
            if (entry.getValue() != world) {
                continue;
            }
            if (!(world.getEntity(entry.getKey()) instanceof PersistentProjectileEntity arrow) || arrow.isRemoved()) {
                iterator.remove();
                lastArrowPos.remove(entry.getKey());
                continue;
            }
            if (arrow.getCommandTags().contains(ROD_TAG)) {
                if (tickRod(world, arrow)) {
                    alive.add(arrow.getUuid());
                } else {
                    iterator.remove();
                }
                continue;
            }
            // Stuck in a wall/floor: remove it (players can't pick it up anyway).
            Vec3d last = lastArrowPos.put(arrow.getUuid(), arrow.getPos());
            if (last != null && last.squaredDistanceTo(arrow.getPos()) < 1.0E-4) {
                lastArrowPos.remove(arrow.getUuid());
                iterator.remove();
                arrow.discard();
                continue;
            }
            CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, arrow.getX(), arrow.getY(), arrow.getZ(), 15, 0, 0, 0, 0.0);
        }
        removeFinishedRods(world, alive);
    }

    // Phase 3 rods don't use the bow's Punch (knockback is read from the arrow's copy of the bow).
    private static void removePunch(PersistentProjectileEntity arrow) {
        ItemStack weapon = arrow.getWeaponStack();
        if (weapon != null && !weapon.isEmpty()) {
            EnchantmentHelper.apply(weapon, builder -> builder.remove(entry -> entry.matchesKey(Enchantments.PUNCH)));
        }
    }

    // Moves the rod with its arrow. Returns false once the arrow has stuck into a block (it's removed).
    private static boolean tickRod(ServerWorld world, PersistentProjectileEntity arrow) {
        Vec3d pos = arrow.getPos();
        Vec3d velocity = arrow.getVelocity();
        Rod rod = rods.get(arrow.getUuid());
        // Hasn't moved since last tick = stuck in a block, so it disappears (entity hits already remove it).
        if (rod != null && pos.squaredDistanceTo(rod.lastPos) < 0.0001) {
            arrow.discard();
            return false;
        }
        Vec3d direction = velocity.lengthSquared() > 1.0E-6 ? velocity.normalize() : rod != null ? rod.lastDir : new Vec3d(0, 1, 0);
        if (rod == null) {
            UUID id = CoppercaDisplays.summonBlock(world, pos, Blocks.LIGHTNING_ROD.getDefaultState(), DISPLAY_TAG,
                    CoppercaDisplays.rodTransform(direction, ROD_SCALE), 1);
            if (world.getEntity(id) instanceof DisplayEntity display) {
                display.setInterpolationDuration(1);
            }
            rod = new Rod(world, id, pos, direction);
            rods.put(arrow.getUuid(), rod);
        } else {
            CoppercaDisplays.move(world, rod.displayId, pos);
            if (direction.dotProduct(rod.lastDir) < 0.9998) { // only re-aim when the direction changed
                CoppercaDisplays.animate(world, rod.displayId, CoppercaDisplays.rodTransform(direction, ROD_SCALE), 1);
            }
            CoppercaDisplays.line(world, CoppercaDisplays.COPPER_DUST, rod.lastPos, pos, TRAIL_SPACING);
        }
        // Copper clink along the flight path.
        CoppercaDisplays.playSound(world, pos, "minecraft:block.copper.place", 1.0F, 0.9F + world.getRandom().nextFloat() * 0.3F);
        rod.lastPos = pos;
        rod.lastDir = direction;
        hideArrow(world, arrow);
        return true;
    }

    // Removes the rod of any arrow that no longer exists (it hit something).
    private static void removeFinishedRods(ServerWorld world, Set<UUID> alive) {
        Iterator<Map.Entry<UUID, Rod>> iterator = rods.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Rod> entry = iterator.next();
            if (entry.getValue().world == world && !alive.contains(entry.getKey())) {
                CoppercaDisplays.discard(world, entry.getValue().displayId);
                iterator.remove();
            }
        }
    }

    // Tells nearby players to forget the real arrow so only the rod shows; it keeps working on the server.
    private static void hideArrow(ServerWorld world, Entity arrow) {
        EntitiesDestroyS2CPacket packet = new EntitiesDestroyS2CPacket(arrow.getId());
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(arrow) < HIDE_RANGE * HIDE_RANGE) {
                player.networkHandler.sendPacket(packet);
            }
        }
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        arrows.clear();
        lastArrowPos.clear();
        rods.clear();
    }
}
