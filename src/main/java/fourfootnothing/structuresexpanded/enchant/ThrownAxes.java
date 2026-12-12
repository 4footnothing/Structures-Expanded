package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.mixin.block.TargetBlockInvoker;
import fourfootnothing.structuresexpanded.boss.nethercage.PigticusGold;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import fourfootnothing.structuresexpanded.item.ThrownAxe;
import net.minecraft.component.type.WeaponComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Axes in the air (AxeThrow): an item display spinning end over end like the bosses' axes (BossProjectiles.axeTransform). Out: gravity,
// hits the first mob or block in its way. Back (homing, through blocks) once it hit something, its thrower is 50 blocks off, or 15 s
// passed. Unloaded, a thrower in another world or gone: it's back at once. A hit does what a full swing of that axe does (its enchantments
// too, Sharpness, Fire Aspect...) and disables a shield as long as the axe would (LivingEntityMixin -> shieldHit). Hitting a mob or block
// costs 1 durability, a miss none. The display turns to face its flight every tick, so it spins in the plane it flies in.
public final class ThrownAxes {

    private static final double SPEED = 1.6, GRAVITY = 0.03, BACK_SPEED = 1.4, REACH = 50, CATCH = 1.6, HIT_MARGIN = 0.3;
    private static final int OUT_TICKS = 300, BACK_TICKS = 200;
    private static final int FAR = 30; // blocks: a kill from this far is Stay Clear From The Throwing Range
    private static final float SIZE = 0.9F, SPIN = 0.7F;

    private static final class Flight {
        final UUID id, player, display;
        final ServerWorld world;
        final float damage, disableSeconds;
        final int cooldown;
        ItemStack axe;
        Vec3d pos, velocity;
        boolean back;
        int age;
        float angle;

        Flight(UUID id, UUID player, UUID display, ServerWorld world, ItemStack axe, float damage, int cooldown, @Nullable WeaponComponent weapon, Vec3d pos, Vec3d velocity) {
            this.id = id;
            this.player = player;
            this.display = display;
            this.world = world;
            this.axe = axe;
            this.damage = damage;
            this.cooldown = cooldown;
            this.disableSeconds = weapon == null ? 0 : weapon.disableBlockingForSeconds();
            this.pos = pos;
            this.velocity = velocity;
        }
    }

    private static final List<Flight> FLIGHTS = new ArrayList<>();
    private static float disabling; // shield disable seconds of the hit being dealt (shieldHit), 0 otherwise

    private ThrownAxes() {
    }

    static void launch(ServerPlayerEntity player, ServerWorld world, UUID id, ItemStack axe, float damage, int cooldown, @Nullable WeaponComponent weapon) {
        Vec3d look = player.getRotationVec(1.0F), from = player.getEyePos().add(look.multiply(0.5)).add(0, -0.2, 0);
        UUID display = BossProjectiles.summonAxe(world, from, axe.copyWithCount(1), SIZE);
        if (world.getEntity(display) instanceof Entity entity) {
            entity.setYaw(player.getYaw()); // its spin plane faces the way it's thrown
        }
        FLIGHTS.add(new Flight(id, player.getUuid(), display, world, axe, damage, cooldown, weapon, from, look.multiply(SPEED)));
    }

    static boolean isFlying(@Nullable UUID id) {
        return id != null && FLIGHTS.stream().anyMatch(flight -> flight.id.equals(id));
    }

    static void tick(ServerWorld world) {
        Iterator<Flight> it = FLIGHTS.iterator();
        while (it.hasNext()) {
            Flight flight = it.next();
            if (flight.world != world) {
                continue;
            }
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(flight.player);
            if (player == null || player.isRemoved() || !player.isAlive()) { // gone or dead: the stand-in is restored on login / already broke
                CoppercaDisplays.discard(world, flight.display);
                it.remove();
                continue;
            }
            Entity display = world.getEntity(flight.display);
            if (display == null || player.getWorld() != world || !world.isChunkLoaded(ChunkSectionPos.getSectionCoord(flight.pos.x), ChunkSectionPos.getSectionCoord(flight.pos.z))) {
                finish(flight, player); // unloaded or another world: back in the hand at once (still on cooldown)
                it.remove();
                continue;
            }
            flight.age++;
            if (flight.back ? flyBack(flight, player) : flyOut(flight, player)) {
                finish(flight, player);
                it.remove();
                continue;
            }
            Vec3d moved = flight.pos.subtract(display.getPos());
            if (moved.horizontalLengthSquared() > 1.0E-4) {
                display.setYaw((float) (MathHelper.atan2(-moved.x, moved.z) * MathHelper.DEGREES_PER_RADIAN));
            }
            display.setPosition(flight.pos.x, flight.pos.y, flight.pos.z);
            if (flight.age % 2 == 0) {
                flight.angle += SPIN * 2;
                CoppercaDisplays.animate(world, flight.display, BossProjectiles.axeTransform(SIZE, flight.angle), 2);
            }
        }
    }

    // One tick out; true if it's over.
    private static boolean flyOut(Flight flight, ServerPlayerEntity player) {
        ServerWorld world = flight.world;
        if (flight.age > OUT_TICKS || player.getPos().squaredDistanceTo(flight.pos) > REACH * REACH) {
            turnBack(flight);
            return false;
        }
        flight.velocity = flight.velocity.add(0, -GRAVITY, 0);
        Vec3d from = flight.pos, to = from.add(flight.velocity);
        BlockHitResult block = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        Vec3d end = block.getType() == HitResult.Type.MISS ? to : block.getPos();
        LivingEntity target = null;
        double nearest = Double.MAX_VALUE;
        for (Entity entity : world.getOtherEntities(player, new Box(from, end).expand(1), entity -> entity instanceof LivingEntity living
                && living.isAlive() && !entity.isSpectator() && entity.canHit())) {
            Box box = entity.getBoundingBox().expand(HIT_MARGIN);
            Optional<Vec3d> hit = box.contains(from) ? Optional.of(from) : box.raycast(from, end);
            if (hit.isPresent() && from.squaredDistanceTo(hit.get()) < nearest) {
                nearest = from.squaredDistanceTo(hit.get());
                target = (LivingEntity) entity;
            }
        }
        if (target != null) {
            hit(flight, player, target);
            flight.pos = from.add(end.subtract(from).normalize().multiply(Math.sqrt(nearest)));
            turnBack(flight);
        } else if (block.getType() == HitResult.Type.BLOCK) {
            flight.pos = block.getPos();
            hitBlock(flight, player, block);
            turnBack(flight);
        } else {
            flight.pos = to;
        }
        return false;
    }

    // One tick back to the thrower, through anything; true once caught.
    private static boolean flyBack(Flight flight, ServerPlayerEntity player) {
        Vec3d hand = player.getEyePos().add(0, -0.4, 0), toHand = hand.subtract(flight.pos);
        double distance = toHand.length();
        if (distance < CATCH || flight.age > BACK_TICKS) {
            return true;
        }
        flight.pos = flight.pos.add(toHand.multiply(Math.min(1, Math.max(BACK_SPEED, distance / 20) / distance))); // faster from far off
        return false;
    }

    private static void turnBack(Flight flight) {
        flight.back = true;
        flight.age = 0;
    }

    private static void hit(Flight flight, ServerPlayerEntity player, LivingEntity target) {
        ServerWorld world = flight.world;
        Entity display = world.getEntity(flight.display);
        DamageSource source = world.getDamageSources().trident(display != null ? display : player, player);
        float damage = EnchantmentHelper.getDamage(world, flight.axe, target, source, flight.damage);
        disabling = flight.disableSeconds;
        boolean hurt;
        try {
            hurt = target.damage(world, source, damage);
        } finally {
            disabling = 0;
        }
        world.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ITEM_TRIDENT_HIT, SoundCategory.PLAYERS, 1.0F, 0.9F);
        if (hurt) {
            EnchantmentHelper.onTargetDamaged(world, target, source, flight.axe);
            if (target.isDead()) {
                PigticusGold.drop(target, flight.axe);
                if (target instanceof MobEntity && player.squaredDistanceTo(target) >= FAR * FAR) {
                    ProgressAdvancements.grant(player, "collection/stay_clear_from_the_throwing_range", "kill");
                }
            }
        }
        wear(flight, player);
    }

    private static void wear(Flight flight, ServerPlayerEntity player) {
        flight.axe.damage(1, flight.world, player, item -> flight.axe = ItemStack.EMPTY);
        for (int slot = 0; slot < player.getInventory().size(); slot++) { // the stand-in keeps the worn axe: quitting mid-flight can't undo the wear
            ItemStack stack = player.getInventory().getStack(slot);
            if (flight.id.equals(ThrownAxe.id(stack))) {
                stack.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(flight.axe.copy())));
            }
        }
    }

    private static void hitBlock(Flight flight, ServerPlayerEntity player, BlockHitResult hit) {
        ServerWorld world = flight.world;
        BlockState state = world.getBlockState(hit.getBlockPos());
        world.playSound(null, hit.getPos().x, hit.getPos().y, hit.getPos().z, SoundEvents.ITEM_TRIDENT_HIT_GROUND, SoundCategory.PLAYERS, 1.0F, 1.1F);
        wear(flight, player);
        if (state.isOf(Blocks.TARGET) && world.getEntity(flight.display) instanceof Entity display
                && TargetBlockInvoker.structuresexpanded$trigger(world, state, hit, display) >= 15) {
            ProgressAdvancements.grant(player, "collection/on_target", "bullseye");
        }
    }

    // LivingEntityMixin, when a shield blocked part of a hit: a thrown axe's hit disables it as the axe in a hand would.
    public static void shieldHit(ServerWorld world, LivingEntity blocker, ItemStack shield) {
        BlocksAttacksComponent blocks = shield.get(DataComponentTypes.BLOCKS_ATTACKS);
        if (disabling > 0 && blocks != null) {
            blocks.applyShieldCooldown(world, blocker, disabling, shield);
        }
    }

    // Back in its slot (the cooldown of a full swing starts) and the display gone.
    private static void finish(Flight flight, ServerPlayerEntity player) {
        CoppercaDisplays.discard(flight.world, flight.display);
        if (!AxeThrow.giveBack(player, flight.id, flight.axe, flight.cooldown)) {
            return;
        }
        if (flight.axe.isEmpty()) {
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ITEM_BREAK.value(), SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else { // caught: a heavy clink
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_ARMOR_EQUIP_IRON.value(), SoundCategory.PLAYERS, 1.0F, 0.8F);
            player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.6F, 0.6F);
        }
    }

    // The thrower died: their axes are already broken (AxeThrow.onDeath), only the displays go.
    static void dropAll(ServerPlayerEntity player) {
        FLIGHTS.removeIf(flight -> {
            if (flight.player.equals(player.getUuid())) {
                CoppercaDisplays.discard(flight.world, flight.display);
                return true;
            }
            return false;
        });
    }

    // Server stopping: every axe back in its thrower's inventory before they're saved.
    static void returnAll(MinecraftServer server) {
        for (Flight flight : FLIGHTS) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(flight.player);
            if (player != null) {
                finish(flight, player);
            }
        }
        FLIGHTS.clear();
    }
}
