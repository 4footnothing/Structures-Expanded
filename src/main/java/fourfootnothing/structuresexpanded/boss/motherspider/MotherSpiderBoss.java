package fourfootnothing.structuresexpanded.boss.motherspider;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The Mother Spider (spider, tag mother_spider): over the eggs at the bottom of the spider tunnels. 300 HP, 1.8x damage, 1.5x size
// (StructureBosses.MOTHER_SPIDER), the structure bosses' immunities. Every 3 s she shoots a web line at each player she can see
// (MotherSpiderWebs, every 2 s in phase 2), and every 4 s (2.5 s) she dashes off to one side of her target. Every 20% of her health lost: a burst of 6 spiderlings (spiders at 0.4 size, normal stats,
// at most 12 about). Every 3rd bite on a player: Poison III for 1 s. Phase 2 (50%): angry, 40% faster, invisible for 5 s of every 10.
public class MotherSpiderBoss {

    public static final String TAG = "mother_spider", SPIDERLING_TAG = "mother_spiderling";
    private static final int WEB_INTERVAL = 60, RAGE_WEB_INTERVAL = 40, DASH_INTERVAL = 80, RAGE_DASH_INTERVAL = 50, HIDE_CYCLE = 200, HIDE_TICKS = 100;
    private static final int SPIDERLINGS = 6, MAX_SPIDERLINGS = 12, BLASTS = 4, POISON_EVERY = 3, POISON_TICKS = 20, POISON_AMPLIFIER = 2;
    private static final float BLAST_STEP = 0.2F, PHASE_TWO = 0.5F;
    private static final double SPIDERLING_SCALE = 0.4, RAGE_SPEED = 0.4, BURST_SPEED = 0.45, DASH_SPEED = 1.3, DASH_LIFT = 0.3;
    private static final Identifier RAGE_ID = Structuresexpanded.id("mother_spider_rage");
    private static final BlockStateParticleEffect SILK = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COBWEB.getDefaultState());

    private static final class Fight {
        int web = WEB_INTERVAL / 2, dash = DASH_INTERVAL, hide, blasts = -1; // blasts -1: not seen yet (a loaded fight starts where her health is)
        boolean rage;
        final Map<UUID, Integer> bites = new HashMap<>();
    }

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    public static boolean isMother(Entity entity) {
        return entity.getCommandTags().contains(TAG);
    }

    // Debug overlay: time to the next web, and (phase 2) to her next vanish / return.
    public static String timers(MobEntity boss) {
        Fight fight = FIGHTS.get(boss.getUuid());
        if (fight == null) {
            return "";
        }
        int hide = fight.hide < HIDE_CYCLE - HIDE_TICKS ? HIDE_CYCLE - HIDE_TICKS - fight.hide : HIDE_CYCLE - fight.hide;
        return BossTimers.of("web", fight.web, "dash", fight.dash, boss.isInvisible() ? "show" : "hide", BossTimers.when(fight.rage, hide));
    }

    public static void register() {
        CoppercaDisplays.registerTag(MotherSpiderWebs.TAG);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (!blocked && entity instanceof ServerPlayerEntity player && source.isOf(DamageTypes.MOB_ATTACK) && source.getAttacker() instanceof MobEntity mother
                    && isMother(mother) && FIGHTS.computeIfAbsent(mother.getUuid(), id -> new Fight()).bites.merge(player.getUuid(), 1, Integer::sum) % POISON_EVERY == 0) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, POISON_TICKS, POISON_AMPLIFIER), mother);
            }
        });
    }

    public static void tickWorld(ServerWorld world) {
        MotherSpiderWebs.tickWorld(world);
    }

    // Fight over (everyone left) or she's gone: webs pulled in, seen again.
    public static void end(UUID id, @Nullable MobEntity boss) {
        MotherSpiderWebs.clear(id);
        if (boss == null) {
            FIGHTS.remove(id);
            return;
        }
        Fight fight = FIGHTS.get(id);
        if (fight != null) {
            fight.hide = 0;
            fight.bites.clear();
        }
        show(boss, true);
    }

    public static void clear() {
        MotherSpiderWebs.clear(null);
        FIGHTS.clear();
    }

    // Every tick from StructureBosses.
    public static void tick(MobEntity boss, ServerWorld world, boolean engaged) {
        Fight fight = FIGHTS.computeIfAbsent(boss.getUuid(), id -> new Fight());
        float health = boss.getHealth() / boss.getMaxHealth();
        int due = Math.min(BLASTS, (int) ((1 - health) / BLAST_STEP + 1.0E-4F));
        boolean rage = health <= PHASE_TWO;
        if (fight.blasts < 0) {
            fight.blasts = due;
            fight.rage = rage;
            enrage(boss, rage);
        }
        if (rage && !fight.rage) {
            fight.rage = true;
            enrage(boss, true);
            CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, boss.getX(), boss.getBodyY(0.8), boss.getZ(), 8, 0.8, 0.4, 0.8, 0);
            CoppercaDisplays.playSound(world, boss.getPos(), "entity.spider.death", 2F, 0.5F);
        }
        List<ServerPlayerEntity> fighters = engaged ? StructureBosses.fighters(world, boss.getPos(), StructureBosses.FIGHT_RANGE) : List.of();
        ServerPlayerEntity target = fighters.isEmpty() ? null : target(boss, world);
        if (target == null) {
            show(boss, true);
            return;
        }
        if (fight.blasts < due) {
            fight.blasts++;
            spiderlings(boss, world, target);
        }
        if (fight.rage) {
            fight.hide = (fight.hide + 1) % HIDE_CYCLE;
            show(boss, fight.hide < HIDE_CYCLE - HIDE_TICKS);
        }
        if (--fight.web <= 0) {
            fight.web = MotherSpiderWebs.shoot(world, boss, fighters) > 0 ? fight.rage ? RAGE_WEB_INTERVAL : WEB_INTERVAL : 10; // nobody in sight: look again soon
        }
        if (--fight.dash <= 0 && boss.isOnGround()) {
            fight.dash = fight.rage ? RAGE_DASH_INTERVAL : DASH_INTERVAL;
            dash(boss, world, target);
        }
    }

    @Nullable
    private static ServerPlayerEntity target(MobEntity boss, ServerWorld world) {
        if (boss.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)) {
            return player;
        }
        ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, boss.getPos(), StructureBosses.FIGHT_RANGE);
        if (nearest != null) {
            boss.setTarget(nearest);
        }
        return nearest;
    }

    // A leap 35-70 degrees off the line to her target, left or right at random: hard to keep in front of you.
    private static void dash(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        Vec3d toward = target.getPos().subtract(boss.getPos()).multiply(1, 0, 1);
        Vec3d dir = (toward.lengthSquared() < 1.0E-4 ? boss.getRotationVector().multiply(1, 0, 1) : toward).normalize()
                .rotateY((world.getRandom().nextBoolean() ? 1 : -1) * MathHelper.RADIANS_PER_DEGREE * (35 + world.getRandom().nextInt(36)));
        boss.setVelocity(dir.x * DASH_SPEED, DASH_LIFT, dir.z * DASH_SPEED);
        boss.velocityModified = true;
        CoppercaDisplays.particle(world, ParticleTypes.POOF, boss.getX(), boss.getY() + 0.2, boss.getZ(), 8, 0.6, 0.1, 0.6, 0.02);
        CoppercaDisplays.playSound(world, boss.getPos(), "entity.spider.step", 1.5F, 1.4F);
    }

    // Phase 2: 40% faster (on top of her spec's speed).
    private static void enrage(MobEntity boss, boolean rage) {
        EntityAttributeInstance speed = boss.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        if (rage) {
            speed.overwritePersistentModifier(new EntityAttributeModifier(RAGE_ID, RAGE_SPEED, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else {
            speed.removeModifier(RAGE_ID);
        }
    }

    // Seen or hidden (name tag too); a puff of silk when it changes.
    private static void show(MobEntity boss, boolean visible) {
        if (boss.isInvisible() != visible) {
            return;
        }
        boss.setInvisible(!visible);
        boss.setCustomNameVisible(visible);
        if (boss.getWorld() instanceof ServerWorld world) {
            CoppercaDisplays.particle(world, SILK, boss.getX(), boss.getBodyY(0.5), boss.getZ(), 25, 0.7, 0.4, 0.7, 0.05);
            CoppercaDisplays.playSound(world, boss.getPos(), visible ? "entity.spider.ambient" : "entity.spider.step", 1.2F, 0.6F);
        }
    }

    // A burst of spiderlings out of her, thrown outwards in a ring, each going for the nearest fighter.
    private static void spiderlings(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        Vec3d at = boss.getPos().add(0, boss.getHeight() * 0.5, 0);
        CoppercaDisplays.particle(world, SILK, at.x, at.y, at.z, 40, 0.8, 0.5, 0.8, 0.1);
        CoppercaDisplays.particle(world, ParticleTypes.POOF, at.x, at.y, at.z, 15, 0.6, 0.3, 0.6, 0.05);
        CoppercaDisplays.playSound(world, at, "entity.turtle.egg_hatch", 2F, 0.6F);
        CoppercaDisplays.playSound(world, at, "entity.spider.ambient", 2F, 1.6F);
        int alive = world.getEntitiesByClass(SpiderEntity.class, boss.getBoundingBox().expand(StructureBosses.FIGHT_RANGE),
                spider -> spider.getCommandTags().contains(SPIDERLING_TAG)).size();
        int count = Math.min(SPIDERLINGS, MAX_SPIDERLINGS - alive);
        double start = world.getRandom().nextDouble() * MathHelper.TAU;
        for (int i = 0; i < count; i++) {
            SpiderEntity spider = EntityType.SPIDER.create(world, SpawnReason.MOB_SUMMONED); // not initialize(): no skeleton jockeys, no hard-mode effects
            if (spider == null) {
                continue;
            }
            double angle = start + MathHelper.TAU * i / count;
            spider.refreshPositionAndAngles(boss.getX(), boss.getY() + 0.3, boss.getZ(), (float) Math.toDegrees(angle) - 90, 0);
            EntityAttributeInstance scale = spider.getAttributeInstance(EntityAttributes.SCALE);
            if (scale != null) {
                scale.setBaseValue(SPIDERLING_SCALE);
            }
            spider.addCommandTag(SPIDERLING_TAG);
            spider.setVelocity(Math.cos(angle) * BURST_SPEED, 0.35, Math.sin(angle) * BURST_SPEED);
            ServerPlayerEntity nearest = StructureBosses.nearestFighter(world, spider.getPos(), StructureBosses.FIGHT_RANGE);
            spider.setTarget(nearest != null ? nearest : target);
            world.spawnEntity(spider);
        }
    }
}
