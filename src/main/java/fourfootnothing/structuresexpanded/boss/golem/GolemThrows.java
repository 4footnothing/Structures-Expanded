package fourfootnothing.structuresexpanded.boss.golem;

import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Golem's throws: ground slam -> lifts a dirt block over his head -> hurls it at his target (3.5 hearts + Slowness I 3s);
// and roses thrown at every survival player nearby (1.4 hearts each). Both were cut 30% from 5 / 2 hearts.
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

    private record Held(ServerWorld world, UUID display, int[] age) {
    }

    private static final Map<UUID, Held> HELD = new HashMap<>();

    static void clear() {
        HELD.clear(); // displays are swept as orphans
    }

    static void cancel(UUID golem, ServerWorld world) {
        Held held = HELD.remove(golem);
        if (held != null) {
            CoppercaDisplays.discard(held.world(), held.display());
        }
    }

    // Slam the ground and pick up a dirt block (thrown PICKUP_TICKS later).
    static void slam(IronGolemEntity golem, ServerWorld world) {
        if (HELD.containsKey(golem.getUuid())) {
            return;
        }
        Vec3d feet = golem.getPos();
        world.sendEntityStatus(golem, EntityStatuses.PLAY_ATTACK_SOUND); // arm swing
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, golem.getSteppingPos(), 750);
        CoppercaDisplays.playSound(world, feet, "minecraft:item.mace.smash_ground_heavy", 1.5F, 0.7F);
        CoppercaDisplays.playSound(world, feet, "minecraft:block.rooted_dirt.break", 1.0F, 0.6F);
        CoppercaDisplays.particle(world, DIRT_BITS, feet.x, feet.y + 0.2, feet.z, 40, 0.8, 0.2, 0.8, 0.15);
        HELD.put(golem.getUuid(), new Held(world, BossProjectiles.summonBlock(world, feet.add(0, 0.4, 0), DIRT, DIRT_SIZE), new int[1]));
    }

    // Every tick: the lifted block follows his hands, then flies.
    static void tickHeld(IronGolemEntity golem, ServerWorld world) {
        Held held = HELD.get(golem.getUuid());
        if (held == null) {
            return;
        }
        int age = ++held.age()[0];
        Vec3d hands = golem.getPos().add(0, golem.getHeight() + 0.6, 0);
        Vec3d pos = golem.getPos().add(0, 0.4, 0).lerp(hands, CoppercaDisplays.easeOut(Math.min(1, age / (double) (PICKUP_TICKS - 2))));
        CoppercaDisplays.move(world, held.display(), pos);
        if (age < PICKUP_TICKS) {
            return;
        }
        HELD.remove(golem.getUuid());
        ServerPlayerEntity target = golem.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)
                ? player : StructureBosses.nearestFighter(world, golem.getPos(), StructureBosses.FIGHT_RANGE);
        if (target == null) {
            breakDirt(world, pos);
            CoppercaDisplays.discard(world, held.display());
            return;
        }
        Vec3d to = target.getBoundingBox().getCenter();
        int ticks = BossProjectiles.flightTicks(hands, to, DIRT_SPEED, 8, 35);
        world.sendEntityStatus(golem, EntityStatuses.PLAY_ATTACK_SOUND);
        CoppercaDisplays.playSound(world, hands, "minecraft:entity.witch.throw", 1.0F, 0.5F);
        BossProjectiles.launch(world, held.display(), true, DIRT_SIZE, 0.35F, hands, BossProjectiles.aim(hands, to, ticks, DIRT_GRAVITY), DIRT_GRAVITY,
                (w, player, impact) -> {
                    player.damage(w, w.getDamageSources().mobAttack(golem), DIRT_DAMAGE);
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, DIRT_SLOW_TICKS, 0), golem);
                },
                GolemThrows::breakDirt);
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
            BossProjectiles.launch(world, BossProjectiles.summonItem(world, hand, new ItemStack(Items.POPPY), ROSE_SIZE), false, ROSE_SIZE, 0.5F,
                    hand, BossProjectiles.aim(hand, to, ticks, ROSE_GRAVITY), ROSE_GRAVITY,
                    (w, hit, impact) -> hit.damage(w, w.getDamageSources().mobAttack(golem), ROSE_DAMAGE),
                    GolemThrows::breakRose);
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
