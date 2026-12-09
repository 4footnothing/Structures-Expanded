package fourfootnothing.structuresexpanded.boss.golem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

import java.util.Optional;
import java.util.UUID;

// Golem's throws: ground slam -> lifts a dirt block over his head -> hurls it at his target (3.5 hearts + Slowness I 3s);
// and roses thrown at every survival player nearby (1.4 hearts each). Both were cut 30% from 5 / 2 hearts.
// The lifted block is kept in his saved fight (GolemBoss.Fight); thrown ones are saved projectiles (DIRT, ROSE).
public class GolemThrows {

    private static final BlockState DIRT = Blocks.DIRT.getDefaultState();
    private static final float DIRT_DAMAGE = 7;
    private static final int DIRT_SLOW_TICKS = 60;
    private static final float DIRT_SIZE = 0.9F;
    private static final int PICKUP_TICKS = 12;  // slam -> block rises -> throw
    private static final double DIRT_SPEED = 0.9;
    private static final double DIRT_GRAVITY = 0.05;
    private static final float ROSE_DAMAGE = 2.8F;
    private static final float ROSE_SIZE = 0.7F;
    private static final double ROSE_RANGE = 24;
    private static final double ROSE_SPEED = 1.0;
    private static final double ROSE_GRAVITY = 0.03;
    private static final BlockStateParticleEffect DIRT_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, DIRT);
    private static final ItemStackParticleEffect ROSE_BITS = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.POPPY));

    static final class Held {
        static final Codec<Held> CODEC = Codec.withAlternative(RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("age").forGetter(held -> held.age),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("display").forGetter(held -> Optional.ofNullable(held.display != null ? held.display : held.old))
        ).apply(instance, (age, display) -> {
            Held held = new Held(null);
            held.age = age;
            held.old = display.orElse(null);
            return held;
        })), Codec.INT.xmap(age -> { // saved before its display was
            Held held = new Held(null);
            held.age = age;
            return held;
        }, held -> held.age));

        UUID display; // null: read from a save, made again on its first tick
        UUID old;     // the one it had when saved: goes then (still there if only he unloaded)
        int age;

        Held(UUID display) {
            this.display = display;
        }
    }

    private static final BossProjectiles.Kind DIRT_THROW = BossProjectiles.kind("golem_dirt", (world, golem, player, impact, data) -> {
        player.damage(world, source(world, golem), DIRT_DAMAGE);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, DIRT_SLOW_TICKS, 0), golem);
    }, (world, golem, impact, data) -> breakDirt(world, impact));
    private static final BossProjectiles.Kind ROSE = BossProjectiles.kind("golem_rose",
            (world, golem, player, impact, data) -> player.damage(world, source(world, golem), ROSE_DAMAGE),
            (world, golem, impact, data) -> breakRose(world, impact));

    static void register() {
        // loads the class: its kinds are known before saved throws are read
    }

    private static DamageSource source(ServerWorld world, Entity golem) {
        return golem instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().generic();
    }

    static void cancel(ServerWorld world, GolemBoss.Fight fight) {
        if (fight.held != null) {
            CoppercaDisplays.discard(world, fight.held.display);
            CoppercaDisplays.discard(world, fight.held.old);
            fight.held = null;
        }
    }

    // Slam the ground and pick up a dirt block (thrown PICKUP_TICKS later).
    static void slam(IronGolemEntity golem, ServerWorld world, GolemBoss.Fight fight) {
        if (fight.held != null) {
            return;
        }
        Vec3d feet = golem.getPos();
        world.sendEntityStatus(golem, EntityStatuses.PLAY_ATTACK_SOUND); // arm swing
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, golem.getSteppingPos(), 750);
        CoppercaDisplays.playSound(world, feet, "minecraft:item.mace.smash_ground_heavy", 1.5F, 0.7F);
        CoppercaDisplays.playSound(world, feet, "minecraft:block.rooted_dirt.break", 1.0F, 0.6F);
        CoppercaDisplays.particle(world, DIRT_BITS, feet.x, feet.y + 0.2, feet.z, 40, 0.8, 0.2, 0.8, 0.15);
        fight.held = new Held(BossProjectiles.summonBlock(world, feet.add(0, 0.4, 0), DIRT, DIRT_SIZE));
    }

    // Every tick: the lifted block follows his hands, then flies.
    static void tickHeld(IronGolemEntity golem, ServerWorld world, GolemBoss.Fight fight) {
        Held held = fight.held;
        if (held == null) {
            return;
        }
        if (held.display == null) {
            CoppercaDisplays.discard(world, held.old);
            held.old = null;
            held.display = BossProjectiles.summonBlock(world, golem.getPos().add(0, 0.4, 0), DIRT, DIRT_SIZE);
        }
        int age = ++held.age;
        Vec3d hands = golem.getPos().add(0, golem.getHeight() + 0.6, 0);
        Vec3d pos = golem.getPos().add(0, 0.4, 0).lerp(hands, CoppercaDisplays.easeOut(Math.min(1, age / (double) (PICKUP_TICKS - 2))));
        CoppercaDisplays.move(world, held.display, pos);
        if (age < PICKUP_TICKS) {
            return;
        }
        fight.held = null;
        ServerPlayerEntity target = golem.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)
                ? player : StructureBosses.nearestFighter(world, golem.getPos(), StructureBosses.FIGHT_RANGE);
        if (target == null) {
            breakDirt(world, pos);
            CoppercaDisplays.discard(world, held.display);
            return;
        }
        Vec3d to = target.getBoundingBox().getCenter();
        int ticks = BossProjectiles.flightTicks(hands, to, DIRT_SPEED, 8, 35);
        world.sendEntityStatus(golem, EntityStatuses.PLAY_ATTACK_SOUND);
        CoppercaDisplays.playSound(world, hands, "minecraft:entity.witch.throw", 1.0F, 0.5F);
        BossProjectiles.launch(world, DIRT_THROW, golem, new NbtCompound(), held.display, DIRT_SIZE, 0.35F, hands,
                BossProjectiles.aim(hands, to, ticks, DIRT_GRAVITY), DIRT_GRAVITY, false);
    }

    private static void breakDirt(ServerWorld world, Vec3d at) {
        world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, BlockPos.ofFloored(at), Block.getRawIdFromState(DIRT)); // break particles + sound
    }

    // One rose at every survival player in range.
    static void roses(IronGolemEntity golem, ServerWorld world) {
        Vec3d hand = golem.getPos().add(0, golem.getHeight() * 0.75, 0);
        boolean thrown = false;
        for (ServerPlayerEntity player : StructureBosses.fighters(world, hand, ROSE_RANGE)) {
            Vec3d to = player.getBoundingBox().getCenter();
            int ticks = BossProjectiles.flightTicks(hand, to, ROSE_SPEED, 6, 30);
            BossProjectiles.launch(world, ROSE, golem, new NbtCompound(), BossProjectiles.summonItem(world, hand, new ItemStack(Items.POPPY), ROSE_SIZE),
                    ROSE_SIZE, 0.5F, hand, BossProjectiles.aim(hand, to, ticks, ROSE_GRAVITY), ROSE_GRAVITY, false);
            thrown = true;
        }
        if (thrown) {
            world.sendEntityStatus(golem, EntityStatuses.PLAY_ATTACK_SOUND);
            CoppercaDisplays.playSound(world, hand, "minecraft:entity.witch.throw", 0.8F, 1.3F);
        }
    }

    private static void breakRose(ServerWorld world, Vec3d at) {
        CoppercaDisplays.particle(world, ROSE_BITS, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.08);
        CoppercaDisplays.playSound(world, at, "minecraft:block.grass.break", 0.7F, 1.2F);
    }
}
