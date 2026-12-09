package fourfootnothing.structuresexpanded.boss.slimeking;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.golem.GolemBlast;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SlimeEntity;
import fourfootnothing.structuresexpanded.item.SlimeCrown;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Uuids;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

// The Slime King's Guard (slime, tag slime_king_guard, no name, its bar reads "Slime King"): rises in a swamp once players kill 50 slimes in it
// (SlimeKingSummoning), the true Slime King (a small slime, tag slime_king, 10 HP, 16 damage, immortal while he rides it) on top. Its death
// leaves him alone with a full "True Slime King" bar; his death drops the loot. Neither bounces on slime blocks (EntityMixin); projectiles
// sink into the guard and heal him (SlimeKingBelly); every 24 s he enrages the slimes near him (SlimeKingEnrage).
// The guard: 1000 HP, a large slime at 2x size (StructureBosses.SLIME_GUARD), 1.2x a slime's speed, 3x a large slime's damage (12). Four phases of 250 HP (a quarter each with player scaling); each new one shrinks him
// (by 25%, then 50%, then 50%) and splits slimes off him (4 large, 8 medium, 12 small). All phases: every 5th jump goes 3x as high and falls
// twice as fast, and its landing shakes the ground (Raverphalas's slam, 11x11 at his full size, smaller as he shrinks); water under him
// turns to slime blocks (SlimeKingWater); every 2.5 s he throws baby slimes that bite (2 damage). Phase 2 on: every 13 s a ring of slime balls
// (Slowness for 1 s). Phase 3 on: every 8 s he squishes and fires a burst of baby slimes that burst on impact (Weakness II, 2 s).
// Phase 4: 1.5x faster; every 17 s four large slimes drop from the sky round him and burst on the ground (no splitting).
// The guard's fight (timers, jumps, bombs and falling slimes in the air) is kept on it (FIGHT), so it is saved with it (BossSaves).
public class SlimeKingBoss {

    public static final String TAG = "slime_king", GUARD_TAG = "slime_king_guard";
    static final String BABY_TAG = "slime_king_baby", BOMB_TAG = "slime_king_bomb", METEOR_TAG = "slime_king_meteor", SPLIT_TAG = "slime_king_split";
    static final double DAMAGE = 12, KING_DAMAGE = 16, BABY_DAMAGE = 2; // a large slime hits for 4
    private static final Text GUARD_BAR = Text.literal("Slime King").formatted(Formatting.GREEN, Formatting.BOLD),
            KING_BAR = Text.literal("True Slime King").formatted(Formatting.GREEN, Formatting.BOLD);
    private static final int BABY_INTERVAL = 50, RING_INTERVAL = 260, BURST_INTERVAL = 160, METEOR_INTERVAL = 340;
    private static final int MAX_BABIES = 10, RING_BALLS = 16, BURST_BOMBS = 8, BURST_GAP = 3, SQUISH_TICKS = 10, METEORS = 4, METEOR_HEIGHT = 22;
    private static final int[] SPLITS = {0, 4, 8, 12}, SPLIT_SIZES = {0, 4, 2, 1};
    private static final double[] SHRINK = {1, 0.75, 0.375, 0.1875}; // of his 2x: 25%, then 50%, then 50% off
    private static final int SLAM_REACH = 5, BIG_JUMP_EVERY = 5; // 11x11 at his full 2x size
    private static final double BIG_JUMP = 0.61, FALL_GRAVITY = 0.08; // ~2.4 blocks, 3x his 0.8 hops (0.73 measured 3.4); falls with twice a mob's gravity
    private static final float FEED_HEAL = 0.01F; // of his max health, per swallowed projectile
    private static final float SLAM_DAMAGE = 4, RING_DAMAGE = 2, METEOR_DAMAGE = 6;
    private static final double SLAM_PUSH = 0.9, SLAM_LIFT = 0.45, RING_SPEED = 0.5, BOMB_SPEED = 0.9, METEOR_RADIUS = 3.5;
    private static final Identifier SHRINK_ID = Structuresexpanded.id("slime_king_shrink"), SQUISH_ID = Structuresexpanded.id("slime_king_squish"),
            RAGE_ID = Structuresexpanded.id("slime_king_rage");
    private static final ItemStackParticleEffect GOO = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.SLIME_BALL));

    private static final class Fight {
        private static final Codec<int[]> INTS = Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream);
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                INTS.fieldOf("timers").forGetter(f -> new int[] {f.phase, f.baby, f.ring, f.burst, f.meteor, f.bombsLeft, f.nextBomb, f.squish, f.jumps}),
                Codec.BOOL.fieldOf("airborne").forGetter(f -> f.airborne),
                Codec.BOOL.fieldOf("big").forGetter(f -> f.big),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("bombs").forGetter(f -> f.bombs),
                Uuids.INT_STREAM_CODEC.listOf().fieldOf("meteors").forGetter(f -> f.meteors)
        ).apply(instance, (timers, airborne, big, bombs, meteors) -> {
            Fight f = new Fight();
            if (timers.length == 9) {
                f.phase = timers[0];
                f.baby = timers[1];
                f.ring = timers[2];
                f.burst = timers[3];
                f.meteor = timers[4];
                f.bombsLeft = timers[5];
                f.nextBomb = timers[6];
                f.squish = timers[7];
                f.jumps = timers[8];
            }
            f.airborne = airborne;
            f.big = big;
            f.bombs.addAll(bombs);
            f.meteors.addAll(meteors);
            return f;
        }));

        int phase = -1; // -1: not seen yet (a /summon'ed guard starts in the phase his health is in, nothing split off)
        int baby = BABY_INTERVAL, ring = RING_INTERVAL / 2, burst = BURST_INTERVAL / 2, meteor = METEOR_INTERVAL / 2;
        int bombsLeft, nextBomb, squish;
        boolean airborne, big;
        int jumps;
        final List<UUID> bombs = new ArrayList<>(), meteors = new ArrayList<>();
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("slime_king_fight"), Fight.CODEC);
    private static final List<UUID> CROWNS = new ArrayList<>();

    private static final BossProjectiles.Kind RING_BALL = BossProjectiles.kind("slime_king_ring", (world, guard, player, impact, data) -> {
        player.damage(world, guard instanceof LivingEntity living ? world.getDamageSources().mobAttack(living) : world.getDamageSources().generic(), RING_DAMAGE);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20, 1), guard);
    }, (world, guard, impact, data) -> CoppercaDisplays.particle(world, GOO, impact.x, impact.y, impact.z, 6, 0.2, 0.2, 0.2, 0.05));

    // The true Slime King (the small slime).
    public static boolean isKing(Entity entity) {
        return entity.getCommandTags().contains(TAG);
    }

    public static boolean isGuard(Entity entity) {
        return entity.getCommandTags().contains(GUARD_TAG);
    }

    // Still riding his guard: immortal, no bar of his own.
    public static boolean onGuard(Entity king) {
        return king.getVehicle() != null && isGuard(king.getVehicle()) && king.getVehicle().isAlive();
    }

    // Slime blocks don't bounce or slow them (EntityMixin), they don't split on death (SlimeEntityMixin).
    public static boolean isGuardOrKing(Entity entity) {
        return isGuard(entity) || isKing(entity);
    }

    // StructureBosses: the guard's bar is the Slime King's, then his own.
    public static Text barName(MobEntity boss) {
        return isGuard(boss) ? GUARD_BAR : isKing(boss) ? KING_BAR : boss.getDisplayName();
    }

    // Slimes of his fight (never counted for summoning).
    public static boolean isHisSlime(Entity entity) {
        var tags = entity.getCommandTags();
        return tags.contains(TAG) || tags.contains(GUARD_TAG) || tags.contains(BABY_TAG) || tags.contains(BOMB_TAG) || tags.contains(METEOR_TAG) || tags.contains(SPLIT_TAG);
    }

    // His baby slimes and the small true king bite (SlimeEntityMixin), though small slimes otherwise can't.
    public static boolean isBiter(SlimeEntity slime) {
        return slime.getCommandTags().contains(BABY_TAG) || isKing(slime);
    }

    // Debug overlay: the guard's phase (1-4), 5 once only the true king is left; 0 if neither.
    public static int phase(MobEntity boss) {
        return isGuard(boss) ? healthPhase((SlimeEntity) boss) : isKing(boss) && !onGuard(boss) ? 5 : 0;
    }

    // Debug overlay.
    public static String timers(MobEntity boss) {
        if (isKing(boss)) {
            return SlimeKingEnrage.timers(boss);
        }
        Fight fight = boss.getAttached(FIGHT);
        return fight == null ? "" : BossTimers.of("phase", fight.phase, "baby", fight.baby, "ring", BossTimers.when(fight.phase >= 2, fight.ring),
                "burst", BossTimers.when(fight.phase >= 3, fight.burst), "meteor", BossTimers.when(fight.phase >= 4, fight.meteor));
    }

    public static void register() {
        SlimeKingSummoning.register();
        SlimeKingBelly.register();
        SlimeKingWater.register();
        SlimeKingEnrage.register();
        BossSaves.save(StructureBosses.SLIME_GUARD, entity -> isHisSlime(entity) && !isGuard(entity), guard -> {
        });
        BossSaves.save(StructureBosses.SLIME_KING, entity -> isHisSlime(entity) && !isGuard(entity), king -> {
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (isGuard(entity) && entity instanceof MobEntity guard && entity.getWorld() instanceof ServerWorld world) {
                end(guard.getUuid(), guard, world); // its bombs and falling slimes go with it
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(isKing(entity) && onGuard(entity) && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY))); // immortal on his guard (not /kill)
    }

    public static void tickWorld(ServerWorld world) {
        CROWNS.removeIf(id -> {
            if (world.getEntity(id) instanceof SlimeEntity guard) {
                SlimeKingSummoning.crown(guard, world);
                return true;
            }
            return false;
        });
        SlimeKingSummoning.tickWorld(world);
        SlimeKingWater.tickWorld(world);
        SlimeKingEnrage.tickWorld(world);
    }

    // SlimeEntityMixin, whenever setSize resets their base stats (spawn, every load): the guard's and the king's own instead.
    public static void baseStats(SlimeEntity slime) {
        boolean guard = isGuard(slime), king = isKing(slime), baby = slime.getCommandTags().contains(BABY_TAG);
        if (guard || king) {
            set(slime, EntityAttributes.MAX_HEALTH, (guard ? StructureBosses.SLIME_GUARD : StructureBosses.SLIME_KING).health());
        }
        if (guard || king || baby) {
            set(slime, EntityAttributes.ATTACK_DAMAGE, guard ? DAMAGE : king ? KING_DAMAGE : BABY_DAMAGE);
        }
    }

    private static void set(SlimeEntity slime, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attribute, double value) {
        EntityAttributeInstance instance = slime.getAttributeInstance(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    // Fight over or the guard died: its bombs and falling slimes go too. Unloaded (boss null): its fight stays saved on it.
    public static void end(UUID id, @Nullable MobEntity boss, ServerWorld world) {
        Fight fight = boss == null ? null : boss.getAttached(FIGHT);
        if (fight != null) {
            fight.bombs.forEach(bomb -> discard(world, bomb));
            fight.meteors.forEach(meteor -> discard(world, meteor));
            fight.bombs.clear();
            fight.meteors.clear();
            fight.bombsLeft = 0;
        }
        if (boss != null && isKing(boss)) {
            SlimeKingEnrage.end(boss);
        }
    }

    public static void clear() {
        CROWNS.clear();
        SlimeKingEnrage.clear();
        SlimeKingSummoning.clear();
        SlimeKingWater.clear();
    }

    // The true king, every tick from StructureBosses: a small slime; enrages the slimes near him while he or his guard fights.
    public static void tickKing(MobEntity mob, ServerWorld world, boolean engaged) {
        if (!(mob instanceof SlimeEntity king)) {
            return;
        }
        SlimeCrown.wear(king);
        if (king.getSize() != 1) { // /summon
            king.setSize(1, false);
            king.setHealth(king.getMaxHealth());
        }
        if (!onGuard(king)) {
            SlimeKingWater.tick(king, world); // on his own he walks on water and lava too
        }
        SlimeKingEnrage.tick(king, world, engaged || (onGuard(king) && StructureBosses.isEngaged(king.getVehicle())
                && !BossSaves.isPaused(king.getVehicle().getUuid()))); // the guard's fight paused: his timer waits too
    }

    // The guard, every tick from StructureBosses.
    public static void tick(MobEntity mob, ServerWorld world, boolean engaged) {
        if (!(mob instanceof SlimeEntity boss)) {
            return;
        }
        SlimeCrown.wear(boss);
        if (boss.getSize() != 4) { // /summon: made the large slime it is, at full health
            boss.setSize(4, false);
            boss.setHealth(boss.getMaxHealth());
        }
        Fight fight = boss.getAttachedOrCreate(FIGHT, Fight::new);
        int phase = healthPhase(boss);
        if (fight.phase < 0) {
            fight.phase = phase;
            fight.big = !boss.isOnGround(); // falling in from the sky: his landing slams
            shape(boss, phase);
            if (!boss.hasPassengers()) {
                CROWNS.add(boss.getUuid()); // /summon'ed: the king climbs on (next tickWorld: spawning him here would add a boss mid-loop)
            }
        } else if (phase < fight.phase) { // healed (/structuresexpanded bossphase): back to that phase's size
            fight.phase = phase;
            shape(boss, phase);
        }
        SlimeKingWater.tick(boss, world);
        tickThrown(boss, world, fight);
        jumps(boss, world, fight);
        if (fight.squish > 0 && --fight.squish == 0) {
            modifier(boss, EntityAttributes.SCALE, SQUISH_ID, 0);
        }
        List<ServerPlayerEntity> fighters = engaged ? StructureBosses.fighters(world, boss.getPos(), StructureBosses.FIGHT_RANGE) : List.of();
        ServerPlayerEntity target = fighters.isEmpty() ? null : target(boss, world);
        if (target == null) {
            return;
        }
        while (fight.phase < phase) { // a hit can take more than one phase at once
            fight.phase++;
            split(boss, world, fight.phase, target);
            shape(boss, fight.phase);
        }
        if (--fight.baby <= 0) {
            fight.baby = BABY_INTERVAL;
            babies(boss, world, target);
        }
        if (fight.phase >= 2 && --fight.ring <= 0) {
            fight.ring = RING_INTERVAL;
            ring(boss, world);
        }
        if (fight.phase >= 3 && --fight.burst <= 0) {
            fight.burst = BURST_INTERVAL;
            fight.bombsLeft = BURST_BOMBS;
            fight.nextBomb = SQUISH_TICKS;
            fight.squish = SQUISH_TICKS;
            modifier(boss, EntityAttributes.SCALE, SQUISH_ID, -0.2); // squashed down before the burst
            CoppercaDisplays.playSound(world, boss.getPos(), "entity.slime.squish", 2F, 0.5F);
        }
        if (fight.bombsLeft > 0 && --fight.nextBomb <= 0) {
            fight.bombsLeft--;
            fight.nextBomb = BURST_GAP;
            bomb(boss, world, fight, target);
        }
        if (fight.phase >= 4 && --fight.meteor <= 0) {
            fight.meteor = METEOR_INTERVAL;
            meteors(boss, world, fight);
        }
    }

    // Every 5th jump goes 3x as high; it comes down at double speed and its landing slams (fighting or not: with nobody near it does no harm).
    private static void jumps(SlimeEntity boss, ServerWorld world, Fight fight) {
        boolean onGround = boss.isOnGround();
        Vec3d velocity = boss.getVelocity();
        boolean landed = fight.airborne && onGround, jumped = !fight.airborne && !onGround && velocity.y > 0.1;
        fight.airborne = !onGround;
        if (jumped && ++fight.jumps % BIG_JUMP_EVERY == 0) {
            fight.big = true;
            boss.setVelocity(velocity.x, BIG_JUMP, velocity.z);
            boss.velocityModified = true;
            CoppercaDisplays.playSound(world, boss.getPos(), "entity.slime.jump", 2F, 0.5F);
        } else if (fight.big && !onGround && velocity.y < 0) {
            boss.setVelocity(velocity.x, velocity.y - FALL_GRAVITY, velocity.z);
            boss.velocityModified = true;
        } else if (landed && fight.big) {
            fight.big = false;
            slam(boss, world);
        }
    }

    // A swallowed projectile (SlimeKingBelly): 1% of his max health back, never past the top of the phase he is in. True if he healed.
    static boolean feed(SlimeEntity boss) {
        Fight fight = boss.getAttached(FIGHT);
        int phase = Math.max(healthPhase(boss), fight == null ? 0 : fight.phase); // his phase only moves on while he fights: the deeper of the two
        float cap = boss.getMaxHealth() * (5 - phase) / 4F - (phase > 1 ? 0.01F : 0); // just under the line, or healthPhase reads the phase before
        if (boss.getHealth() >= cap) {
            return false;
        }
        boss.setHealth(Math.min(cap, boss.getHealth() + boss.getMaxHealth() * FEED_HEAL));
        return true;
    }

    private static int healthPhase(SlimeEntity boss) {
        return MathHelper.clamp(1 + (int) ((1 - boss.getHealth() / boss.getMaxHealth()) * 4), 1, 4); // quarters: 250 HP each, more with player scaling
    }

    // His size and speed for a phase (persistent modifiers: kept through a reload).
    private static void shape(SlimeEntity boss, int phase) {
        modifier(boss, EntityAttributes.SCALE, SHRINK_ID, SHRINK[phase - 1] - 1);
        modifier(boss, EntityAttributes.MOVEMENT_SPEED, RAGE_ID, phase >= 4 ? 0.5 : 0);
    }

    private static void modifier(SlimeEntity boss, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attribute, Identifier id, double amount) {
        EntityAttributeInstance instance = boss.getAttributeInstance(attribute);
        if (instance == null) {
            return;
        }
        if (amount == 0) {
            instance.removeModifier(id);
        } else {
            instance.overwritePersistentModifier(new EntityAttributeModifier(id, amount, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Nullable
    private static ServerPlayerEntity target(SlimeEntity boss, ServerWorld world) {
        if (boss.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)) {
            return player;
        }
        ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, boss.getPos(), StructureBosses.FIGHT_RANGE);
        if (nearest != null) {
            boss.setTarget(nearest);
        }
        return nearest;
    }

    // A big jump's landing: the ground in a square jumps (as round Raverphalas; 11x11 at his full size, shrinking with him), players on it are hurt and thrown.
    static void slam(SlimeEntity boss, ServerWorld world) {
        BlockPos base = boss.getBlockPos();
        int reach = Math.max(1, (int) Math.round(SLAM_REACH * boss.getAttributeValue(EntityAttributes.SCALE) / StructureBosses.SLIME_GUARD.scale()));
        world.syncWorldEvent(WorldEvents.SMASH_ATTACK, boss.getSteppingPos(), 750);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (world.getRandom().nextFloat() < 0.45F) {
                    RaverphalasRoar.pop(world, base.add(dx, 0, dz), 1 + Math.max(Math.abs(dx), Math.abs(dz)));
                }
            }
        }
        CoppercaDisplays.playSound(world, boss.getPos(), "entity.slime.squish", 2F, 0.4F);
        for (ServerPlayerEntity player : StructureBosses.fighters(world, boss.getPos(), reach * 1.5)) {
            if (Math.abs(player.getX() - boss.getX()) <= reach + 0.5 && Math.abs(player.getZ() - boss.getZ()) <= reach + 0.5
                    && Math.abs(player.getY() - boss.getY()) < 2.5 && player.isOnGround()) {
                player.damage(world, world.getDamageSources().mobAttack(boss), SLAM_DAMAGE);
            }
        }
        GolemBlast.push(world, boss.getPos(), reach + 0.5, SLAM_PUSH, SLAM_LIFT);
    }

    // Baby slimes thrown at the target: they hop after players and bite for a little.
    private static void babies(SlimeEntity boss, ServerWorld world, ServerPlayerEntity target) {
        int alive = world.getEntitiesByClass(SlimeEntity.class, boss.getBoundingBox().expand(StructureBosses.FIGHT_RANGE), slime -> slime.getCommandTags().contains(BABY_TAG)).size();
        for (int i = 0, count = Math.min(1 + world.getRandom().nextInt(2), MAX_BABIES - alive); i < count; i++) {
            SlimeEntity baby = slime(world, boss, 1, BABY_TAG);
            if (baby == null) {
                continue;
            }
            Vec3d toward = target.getPos().subtract(boss.getPos()).multiply(1, 0, 1).normalize().rotateY((world.getRandom().nextFloat() - 0.5F) * 0.8F);
            baby.setVelocity(toward.x * 0.7, 0.55, toward.z * 0.7);
            baby.setTarget(target);
            world.spawnEntity(baby);
        }
        CoppercaDisplays.playSound(world, boss.getPos(), "entity.slime.jump", 1.5F, 1.4F);
    }

    // A ring of slime balls rolling outwards along the ground: Slowness for 1 s.
    private static void ring(SlimeEntity boss, ServerWorld world) {
        Vec3d from = boss.getPos().add(0, 0.6, 0);
        double start = world.getRandom().nextDouble() * MathHelper.TAU;
        for (int i = 0; i < RING_BALLS; i++) {
            double angle = start + MathHelper.TAU * i / RING_BALLS;
            BossProjectiles.launch(world, RING_BALL, boss, new NbtCompound(), BossProjectiles.summonItem(world, from, new ItemStack(Items.SLIME_BALL), 0.6F),
                    0.6F, 0.4F, from, new Vec3d(Math.cos(angle) * RING_SPEED, 0.04, Math.sin(angle) * RING_SPEED), 0.004, false);
        }
        CoppercaDisplays.particle(world, GOO, from.x, from.y, from.z, 30, 1, 0.3, 1, 0.1);
        CoppercaDisplays.playSound(world, from, "entity.slime.attack", 2F, 0.6F);
    }

    // One baby slime of the burst, fired at the target (a little spread); it bursts when it lands or touches a player.
    private static void bomb(SlimeEntity boss, ServerWorld world, Fight fight, ServerPlayerEntity target) {
        SlimeEntity bomb = slime(world, boss, 1, BOMB_TAG);
        if (bomb == null) {
            return;
        }
        Vec3d from = bomb.getPos(), to = target.getPos().add((world.getRandom().nextDouble() - 0.5) * 2.5, 0.5, (world.getRandom().nextDouble() - 0.5) * 2.5);
        int ticks = BossProjectiles.flightTicks(from, to, BOMB_SPEED, 6, 30);
        Vec3d velocity = BossProjectiles.aim(from, to, ticks, 0.08);
        bomb.setVelocity(velocity);
        bomb.setYaw((float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z))); // its air control pushes along the throw, not off it
        world.spawnEntity(bomb);
        fight.bombs.add(bomb.getUuid());
        CoppercaDisplays.playSound(world, from, "entity.slime.jump", 1.2F, 1.8F);
    }

    // Four large slimes high over the ground round him; they fall and burst where they land.
    private static void meteors(SlimeEntity boss, ServerWorld world, Fight fight) {
        double start = world.getRandom().nextDouble() * MathHelper.TAU;
        for (int i = 0; i < METEORS; i++) {
            double angle = start + MathHelper.TAU * i / METEORS, distance = 4 + world.getRandom().nextDouble() * 3;
            SlimeEntity meteor = slime(world, boss, 4, METEOR_TAG);
            if (meteor == null) {
                continue;
            }
            meteor.refreshPositionAndAngles(boss.getX() + Math.cos(angle) * distance, boss.getY() + METEOR_HEIGHT, boss.getZ() + Math.sin(angle) * distance, 0, 0);
            world.spawnEntity(meteor);
            fight.meteors.add(meteor.getUuid());
        }
        CoppercaDisplays.playSound(world, boss.getPos().add(0, METEOR_HEIGHT, 0), "entity.slime.squish", 3F, 0.3F);
    }

    // Bombs and falling slimes: burst on landing (or on a player, for bombs).
    private static void tickThrown(SlimeEntity boss, ServerWorld world, Fight fight) {
        fight.bombs.removeIf(id -> {
            if (!(world.getEntity(id) instanceof SlimeEntity bomb) || !bomb.isAlive()) {
                return true;
            }
            boolean onPlayer = !world.getEntitiesByClass(ServerPlayerEntity.class, bomb.getBoundingBox().expand(0.3), CoppercaDisplays::isFighter).isEmpty();
            if (!onPlayer && !(bomb.age > 2 && (bomb.isOnGround() || bomb.horizontalCollision)) && bomb.age < 100) {
                return false;
            }
            Vec3d at = bomb.getPos();
            CoppercaDisplays.particle(world, GOO, at.x, at.y + 0.3, at.z, 15, 0.4, 0.3, 0.4, 0.1);
            CoppercaDisplays.particle(world, ParticleTypes.ITEM_SLIME, at.x, at.y + 0.3, at.z, 10, 0.5, 0.3, 0.5, 0.1);
            CoppercaDisplays.playSound(world, at, "entity.slime.death_small", 1.5F, 0.7F);
            for (ServerPlayerEntity player : StructureBosses.fighters(world, at, 1.8)) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 1), boss);
            }
            bomb.discard();
            return true;
        });
        fight.meteors.removeIf(id -> {
            if (!(world.getEntity(id) instanceof SlimeEntity meteor) || !meteor.isAlive()) {
                return true;
            }
            if (!meteor.isOnGround() && meteor.age < 120) {
                return false;
            }
            Vec3d at = meteor.getPos();
            world.syncWorldEvent(WorldEvents.SMASH_ATTACK, meteor.getSteppingPos(), 750);
            RaverphalasRoar.popAround(world, meteor.getBlockPos(), 3);
            CoppercaDisplays.particle(world, GOO, at.x, at.y + 0.5, at.z, 40, 1.2, 0.5, 1.2, 0.15);
            CoppercaDisplays.playSound(world, at, "entity.slime.death", 2F, 0.5F);
            for (ServerPlayerEntity player : StructureBosses.fighters(world, at, METEOR_RADIUS)) {
                player.damage(world, world.getDamageSources().mobAttack(boss), METEOR_DAMAGE);
            }
            GolemBlast.push(world, at, METEOR_RADIUS, 0.7, 0.35);
            meteor.discard(); // not a death: no smaller slimes
            return true;
        });
    }

    // New phase: slimes of this size burst out of him in a ring, each going for the nearest fighter.
    private static void split(SlimeEntity boss, ServerWorld world, int phase, ServerPlayerEntity target) {
        int count = SPLITS[phase - 1];
        Vec3d at = boss.getPos().add(0, boss.getHeight() * 0.5, 0);
        CoppercaDisplays.particle(world, GOO, at.x, at.y, at.z, 60, 1.2, 0.8, 1.2, 0.2);
        CoppercaDisplays.particle(world, ParticleTypes.ITEM_SLIME, at.x, at.y, at.z, 40, 1, 0.6, 1, 0.1);
        CoppercaDisplays.playSound(world, at, "entity.slime.death", 3F, 0.4F);
        double start = world.getRandom().nextDouble() * MathHelper.TAU;
        for (int i = 0; i < count; i++) {
            SlimeEntity slime = slime(world, boss, SPLIT_SIZES[phase - 1], SPLIT_TAG);
            if (slime == null) {
                continue;
            }
            double angle = start + MathHelper.TAU * i / count;
            slime.setVelocity(Math.cos(angle) * 0.6, 0.5, Math.sin(angle) * 0.6);
            ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, slime.getPos(), StructureBosses.FIGHT_RANGE);
            slime.setTarget(nearest != null ? nearest : target);
            world.spawnEntity(slime);
        }
    }

    // A slime of this size at his middle, tagged (not yet spawned); not initialize(): no random size.
    @Nullable
    private static SlimeEntity slime(ServerWorld world, SlimeEntity boss, int size, String tag) {
        SlimeEntity slime = EntityType.SLIME.create(world, SpawnReason.MOB_SUMMONED);
        if (slime == null) {
            return null;
        }
        slime.addCommandTag(tag);
        slime.setSize(size, true);
        slime.refreshPositionAndAngles(boss.getX(), boss.getY() + boss.getHeight() * 0.5, boss.getZ(), world.getRandom().nextFloat() * 360, 0);
        return slime;
    }

    private static void discard(ServerWorld world, UUID id) {
        if (world.getEntity(id) instanceof Entity entity) {
            entity.discard();
        }
    }
}
