package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.golem.GolemAnvil;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.golem.GolemIronRing;
import fourfootnothing.structuresexpanded.boss.golem.GolemVictoryMusic;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederArrowRain;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederTotemShield;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRampage;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterShip;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Structure bosses with their own tag: Golem (villager compound), Alexnoseder + Raverphalas (illager camp), the four nether cage piglins (NetherCageBosses),
// the Illusioner's Pupil (snow tower, PupilBoss), Lancaster (large airship wandering trader, LancasterBoss), Illagossa (illager airship, IllagossaBoss),
// The Withered (nether fortress after 50 wither skeleton kills, WitheredBoss), The Illusioner (ice spire, IllusionerBoss),
// the Mother Spider (spiders nest, MotherSpiderBoss), the Slime King and his guard (a swamp after 50 slime kills, SlimeKingBoss).
// Sets their HP and stat multipliers, shows their boss bar (45 blocks), never despawns or burns, and tracks
// whether each is in a fight (engaged) so their attacks only run then.
// Immunities: LivingEntityMixin; reach + loot: MobEntityMixin; attack speed: MeleeAttackGoalMixin.
public class StructureBosses {

    public static final String PARTNER_FALLEN_TAG = "partner_fallen"; // the other camp boss died: enhanced stats x1.5
    public static final double FIGHT_RANGE = 45; // boss bar range; no survival player this close = fight over
    private static final double PARTNER_BONUS = 1.5;
    private static final double ALEX_RAGE_DAMAGE = 0.85; // enraged Alexnoseder hits 15% softer than the full bonus
    private static final int RESCAN_INTERVAL = 40;  // also catch bosses tagged after they loaded (/tag add)
    static final int CHECK_INTERVAL = 10;   // engagement + Raverphalas's rider
    private static final Identifier SPEED_ID = Structuresexpanded.id("boss_speed");
    private static final Identifier DAMAGE_ID = Structuresexpanded.id("boss_damage");
    private static final Identifier SCALE_ID = Structuresexpanded.id("boss_scale");

    // tag, max health, bar colour, then multipliers for move speed / damage / attack speed / size (1 = normal).
    public record Spec(String tag, float health, BossBar.Color colour, double speed, double damage, double attackSpeed, double scale) {
    }

    public static final Spec GOLEM = new Spec(GolemBoss.TAG, 1000, BossBar.Color.YELLOW, 1.2, 1.4, 1, 1.3); // damage 2x -> 1.4x (-30%)
    public static final Spec ALEXNOSEDER = new Spec(IllagerCampBosses.ALEXNOSEDER_TAG, 400, BossBar.Color.RED, 1.3, 2, 1.5, 1);
    public static final Spec RAVERPHALAS = new Spec(IllagerCampBosses.RAVERPHALAS_TAG, 600, BossBar.Color.WHITE, 1, 2, 2, 1.3); // no grey bar exists
    // Nether cage piglin brutes (vanilla 50 HP): HP / speed / damage as multiples of a normal brute.
    public static final Spec PORKY = new Spec(NetherCageBosses.PORKY_TAG, 100, BossBar.Color.YELLOW, 1.5, 1, 1, 1);
    public static final Spec PIGGY = new Spec(NetherCageBosses.PIGGY_TAG, 200, BossBar.Color.YELLOW, 1, 1, 1, 1); // gold name
    public static final Spec PIGSPEARE = new Spec(NetherCageBosses.PIGSPEARE_TAG, 100, BossBar.Color.RED, 2.1, 1, 1, 1); // 3x was too fast
    public static final Spec PIGTICUS = new Spec(NetherCageBosses.PIGTICUS_TAG, 350, BossBar.Color.RED, 0.8, 2, 1, 1); // dark red name
    public static final Spec PUPIL = new Spec(PupilBoss.TAG, 600, BossBar.Color.BLUE, 1, 1, 1, 1); // snow tower evoker (PupilBoss)
    public static final Spec LANCASTER = new Spec(LancasterBoss.TAG, 200, BossBar.Color.BLUE, 1, 1, 1, 1); // airship wandering trader (LancasterBoss)
    public static final Spec ILLAGOSSA = new Spec(IllagossaBoss.TAG, 400, BossBar.Color.RED, 1.1, 1.3, 1, 1); // illager airship vindicator (IllagossaBoss)
    public static final Spec WITHERED = new Spec(WitheredBoss.TAG, 200, BossBar.Color.WHITE, 1, 1, 1, 1); // no black or grey bar exists
    public static final Spec ILLUSIONER = new Spec(IllusionerBoss.TAG, 1000, BossBar.Color.BLUE, 1, 1, 1, 1); // ice spire illusioner (IllusionerBoss)
    public static final Spec MOTHER_SPIDER = new Spec(MotherSpiderBoss.TAG, 300, BossBar.Color.PURPLE, 1, 1.8, 1, 1.5); // spiders nest spider (MotherSpiderBoss)
    public static final Spec SLIME_GUARD = new Spec(SlimeKingBoss.GUARD_TAG, 1000, BossBar.Color.GREEN, 1.2, 1, 1, 2); // swamp slime, 2x a large slime, 20% faster (SlimeKingBoss)
    public static final Spec SLIME_KING = new Spec(SlimeKingBoss.TAG, 10, BossBar.Color.GREEN, 1, 1, 1, 1); // the small slime riding the guard
    private static final List<Spec> SPECS = List.of(GOLEM, ALEXNOSEDER, RAVERPHALAS, PORKY, PIGGY, PIGSPEARE, PIGTICUS, PUPIL, LANCASTER, ILLAGOSSA, WITHERED, ILLUSIONER, MOTHER_SPIDER,
            SLIME_GUARD, SLIME_KING);

    private record Tracked(ServerWorld world, Spec spec, ServerBossBar bar) {
    }

    private static final Map<UUID, Tracked> BOSSES = new HashMap<>();
    private static final Set<UUID> ENGAGED = new HashSet<>();

    @Nullable
    public static Spec spec(Entity entity) {
        Set<String> tags = entity.getCommandTags();
        for (Spec spec : SPECS) {
            if (tags.contains(spec.tag())) {
                return spec;
            }
        }
        return null;
    }

    public static boolean isStructureBoss(Entity entity) {
        return entity instanceof MobEntity && spec(entity) != null;
    }

    // Structure bosses and Copperca: no boats, minecarts, leads or portals (EntityMixin, MobEntityMixin, LivingEntityMixin), which would take them out of their fight.
    public static boolean isAnyBoss(Entity entity) {
        return isStructureBoss(entity) || entity instanceof LivingEntity living && CoppercaOrbitEvents.isCopperca(living);
    }

    // Copperca's immunities.
    public static boolean hasBossImmunities(Entity entity) {
        return isStructureBoss(entity);
    }

    public static boolean isEngaged(Entity boss) {
        return ENGAGED.contains(boss.getUuid());
    }

    // Structure boss music for this player (a CoppercaMusicPayload track): the nearest fight within range, by health
    // (camp: the pair's combined health 50% / 25%; golem: half), else the victory march inside a cleared illager camp.
    public static int musicFor(ServerPlayerEntity player) {
        int track = PupilBoss.musicFor(player);
        if (track == CoppercaMusicPayload.NONE) {
            track = IllusionerBoss.musicFor(player);
        }
        if (track != CoppercaMusicPayload.NONE) {
            return track;
        }
        double nearest = FIGHT_RANGE * FIGHT_RANGE;
        for (UUID id : ENGAGED) {
            Tracked tracked = BOSSES.get(id);
            if (tracked == null || NetherCageBosses.isPiglin(tracked.spec()) // Pigstep instead (CoppercaMusic)
                    || tracked.spec() == LANCASTER || tracked.spec() == WITHERED || tracked.spec() == MOTHER_SPIDER || tracked.spec() == SLIME_GUARD || tracked.spec() == SLIME_KING // no fight music
                    || tracked.world() != player.getWorld() || !(tracked.world().getEntity(id) instanceof MobEntity boss)
                    || player.squaredDistanceTo(boss) > nearest) {
                continue;
            }
            nearest = player.squaredDistanceTo(boss);
            if (tracked.spec() == GOLEM) {
                track = isHalfHealth(boss) ? CoppercaMusicPayload.GOLEM_2 : CoppercaMusicPayload.GOLEM_1;
            } else if (tracked.spec() == ILLAGOSSA) {
                track = IllagossaBoss.music(boss);
            } else {
                float health = IllagerCampBosses.combinedHealth(boss, tracked.world());
                track = health > 0.5F ? CoppercaMusicPayload.CAMP_1 : health > 0.25F ? CoppercaMusicPayload.CAMP_2 : CoppercaMusicPayload.CAMP_3;
            }
        }
        if (track == CoppercaMusicPayload.NONE && IllagerCampBosses.inClearedCamp(player)) {
            track = CoppercaMusicPayload.CAMP_VICTORY;
        }
        if (track == CoppercaMusicPayload.NONE && GolemVictoryMusic.playing(player)) {
            track = CoppercaMusicPayload.GOLEM_VICTORY;
        }
        return track;
    }

    public static boolean isHalfHealth(MobEntity boss) {
        return boss.getHealth() <= boss.getMaxHealth() * 0.5F;
    }

    // Projectiles bounce off: Golem and The Withered always, Alexnoseder, Lancaster and Illagossa always (their totem blocks them), Raverphalas from half health.
    public static boolean deflectsProjectiles(Entity entity) {
        if (!(entity instanceof MobEntity mob)) {
            return false;
        }
        Set<String> tags = mob.getCommandTags();
        return GolemBoss.isGolem(mob) || hasTotemShield(mob) || WitheredBoss.isWithered(mob)
                || (tags.contains(IllagerCampBosses.RAVERPHALAS_TAG) && isHalfHealth(mob));
    }

    // Projectiles stop at a totem in front of them (AlexnosederTotemShield).
    public static boolean hasTotemShield(Entity entity) {
        return entity.getCommandTags().contains(IllagerCampBosses.ALEXNOSEDER_TAG) || entity.getCommandTags().contains(IllagossaBoss.TAG) || LancasterBoss.isLancaster(entity);
    }

    public static double attackSpeed(Entity entity) {
        Spec spec = spec(entity);
        return spec == null ? 1 : boosted(entity, spec.attackSpeed());
    }

    // Only enhanced damage / attack speed (multiplier != 1) get the partner bonus; move speed never does.
    private static double boosted(Entity entity, double multiplier) {
        return multiplier != 1 && entity.getCommandTags().contains(PARTNER_FALLEN_TAG) ? multiplier * PARTNER_BONUS : multiplier;
    }

    @Nullable
    public static ServerPlayerEntity nearestFighter(ServerWorld world, Vec3d pos, double range) {
        return (ServerPlayerEntity) world.getClosestPlayer(pos.x, pos.y, pos.z, range,
                entity -> entity instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player));
    }

    public static List<ServerPlayerEntity> fighters(ServerWorld world, Vec3d pos, double range) {
        return world.getPlayers(player -> CoppercaDisplays.isFighter(player) && player.squaredDistanceTo(pos) <= range * range);
    }

    public static void register() {
        BossProjectiles.register(); // display tags for the orphan sweep
        CoppercaDisplays.registerTag(GolemIronRing.TAG);
        CoppercaDisplays.registerTag(GolemAnvil.TAG);
        CoppercaDisplays.registerTag(RaverphalasRoar.TAG);
        CoppercaDisplays.registerTag(AlexnosederTotemShield.TAG);
        NetherCageBosses.register();
        PupilBoss.register();
        IllusionerBoss.register();
        GolemVictoryMusic.register();
        LancasterBoss.register();
        IllagossaBoss.register();
        WitheredBoss.register();
        MotherSpiderBoss.register();
        GolemBoss.register();
        BossSaves.register();
        SlimeKingBoss.register();
        BossArenas.register();
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> track(entity, world));
        ServerTickEvents.END_SERVER_TICK.register(StructureBosses::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity instanceof MobEntity boss && isStructureBoss(boss) && boss.isAlive()
                    && source.getAttacker() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)) {
                engage(boss, player); // hitting a boss starts the fight
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            IllusionerBoss.clear(); // only memory: fights stay saved on the bosses, death animations in the world (PupilDeath)
            PupilBoss.clear();
            GolemVictoryMusic.clear();
            BOSSES.values().forEach(tracked -> tracked.bar().clearPlayers());
            BOSSES.clear();
            ENGAGED.clear();
            AlexnosederBoss.clear();
            RaverphalasRoar.clear();
            AlexnosederTotemShield.clear();
            IllagerCampBosses.clear();
            NetherCageBosses.clear();
            IllagossaBoss.clear();
            WitheredBoss.clear();
            BossSaves.clear();
            SlimeKingBoss.clear();
            BossArenas.clear();
            BossProjectiles.clearAll();
            LancasterShip.clearAll();
        });
    }

    // Max health (full HP the first time), speed and damage modifiers. Safe to call again (partner bonus).
    public static void applyStats(MobEntity mob, Spec spec) {
        EntityAttributeInstance health = mob.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != spec.health()) {
            health.setBaseValue(spec.health());
            mob.setHealth(spec.health());
        }
        multiplier(mob, EntityAttributes.MOVEMENT_SPEED, SPEED_ID, spec.speed());
        double damage = boosted(mob, spec.damage());
        if (spec == ALEXNOSEDER && mob.getCommandTags().contains(PARTNER_FALLEN_TAG)) {
            damage *= ALEX_RAGE_DAMAGE;
        }
        multiplier(mob, EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID, damage);
        multiplier(mob, EntityAttributes.SCALE, SCALE_ID, spec.scale());
        mob.setPersistent();
    }

    private static void multiplier(MobEntity mob, RegistryEntry<EntityAttribute> attribute, Identifier id, double multiplier) {
        EntityAttributeInstance instance = mob.getAttributeInstance(attribute);
        if (instance == null) {
            return;
        }
        if (multiplier == 1) {
            instance.removeModifier(id);
        } else {
            instance.overwritePersistentModifier(new EntityAttributeModifier(id, multiplier - 1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void track(Entity entity, ServerWorld world) {
        Spec spec = spec(entity);
        if (spec != null && entity instanceof MobEntity mob && mob.isAlive() && !BOSSES.containsKey(entity.getUuid())) {
            applyStats(mob, spec);
            BOSSES.put(entity.getUuid(), new Tracked(world, spec, new ServerBossBar(entity.getDisplayName(), spec.colour(), BossBar.Style.PROGRESS)));
            if (BossSaves.saves(spec) && BossSaves.loaded(mob)) {
                ENGAGED.add(entity.getUuid()); // a saved fight, waiting for its players
            }
        }
    }

    private static void engage(MobEntity boss, ServerPlayerEntity player) {
        if (NetherCageBosses.inCage(boss) || PupilBoss.isPupil(boss) || IllusionerBoss.isIllusioner(boss)) {
            return; // the cage / the snow tower / the ice spire runs its own fight
        }
        if (!ENGAGED.add(boss.getUuid())) {
            return;
        }
        if (BossSaves.saves(spec(boss))) {
            BossSaves.started(boss, player);
        }
        BossScaling.onFightStart(boss, player.getServer());
        if (boss instanceof IronGolemEntity golem) {
            GolemBoss.onEngage(golem, player);
        }
    }

    // Fight over (everyone left) or the boss is gone: stop its attacks and clean up.
    private static void disengage(UUID id, ServerWorld world, @Nullable MobEntity boss) {
        ENGAGED.remove(id);
        GolemBoss.end(world, boss instanceof IronGolemEntity golem ? golem : null);
        AlexnosederBoss.end(boss);
        IllagerCampBosses.end(boss);
        RaverphalasRoar.end(boss);
        IllagossaBoss.end(id, boss);
        WitheredBoss.end(world, boss);
        if (boss != null) {
            MotherSpiderBoss.end(boss);
            BossSaves.ended(boss, world);
        } else {
            BossSaves.forget(id);
        }
        SlimeKingBoss.end(id, boss, world);
    }

    private static void tick(MinecraftServer server) {
        int ticks = server.getTicks();
        for (ServerWorld world : server.getWorlds()) {
            if (ticks % RESCAN_INTERVAL == 0) {
                world.iterateEntities().forEach(entity -> track(entity, world));
            }
            BossProjectiles.tick(world);
            BossSaves.tickWorld(world);
            AlexnosederArrowRain.tickWorld(world);
            RaverphalasRoar.tickPops(world);
            AlexnosederTotemShield.tick(world);
            IllagerCampBosses.tickWorld(world);
            NetherCageBosses.tickWorld(world);
            PupilBoss.tickWorld(world);
            IllusionerBoss.tickWorld(world);
            IllagossaBoss.tickWorld(world);
            WitheredBoss.tickWorld(world);
            SlimeKingBoss.tickWorld(world);
        }
        Iterator<Map.Entry<UUID, Tracked>> it = BOSSES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Tracked> entry = it.next();
            Tracked tracked = entry.getValue();
            Entity entity = tracked.world().getEntity(entry.getKey());
            if (!(entity instanceof MobEntity boss) || !boss.isAlive() || spec(boss) != tracked.spec()) { // died, unloaded or untagged
                tracked.bar().clearPlayers();
                // untagged mid-fight: it ends like a walk-away (a paused one moves again); died or unloaded: kept saved on it
                disengage(entry.getKey(), tracked.world(), entity instanceof MobEntity mob && mob.isAlive() && ENGAGED.contains(entry.getKey()) ? mob : null);
                BossArenas.release(entry.getKey());
                it.remove();
                continue;
            }
            update(boss, tracked, ticks);
        }
    }

    private static void update(MobEntity boss, Tracked tracked, int ticks) {
        ServerWorld world = tracked.world();
        if (boss.isOnFire()) {
            boss.extinguish(); // fire can't hurt it, so don't show it burning
        }
        if (ticks % CHECK_INTERVAL == 0) {
            ServerPlayerEntity nearest = nearestFighter(world, boss.getPos(), FIGHT_RANGE);
            if (!isEngaged(boss)) {
                if (nearest != null && boss.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player)) {
                    engage(boss, player); // started fighting without being hit (it spotted a player)
                }
            } else if (nearest == null) {
                if (!BossSaves.saves(tracked.spec()) || !BossSaves.pauseIfLeft(boss, world, world.getServer())) {
                    disengage(boss.getUuid(), world, boss);
                }
            } else if (BossSaves.saves(tracked.spec())) {
                BossSaves.inRange(boss, world, fighters(world, boss.getPos(), FIGHT_RANGE));
            }
            if (tracked.spec() == RAVERPHALAS) {
                IllagerCampBosses.mountRider(boss, world);
            }
        }
        if (tracked.spec() == ALEXNOSEDER || tracked.spec() == RAVERPHALAS) { // before the pause: a camp loaded with a paused fight stays locked
            BossArenas.guard(boss, world, () -> BossArenas.structureBox(world, boss.getBlockPos(), IllagerCampBosses.CAMP), false);
        } else if (tracked.spec() == ILLAGOSSA) {
            IllagossaBoss.guard(boss, world);
        }
        if (BossSaves.isPaused(boss)) {
            updateBar(boss, tracked, true); // frozen until a fighter is back
            return;
        }
        if (ticks % CoppercaDisplays.STATIC_FX_INTERVAL == 0 && boss.getCommandTags().contains(PARTNER_FALLEN_TAG)) {
            IllagerCampBosses.rageParticles(boss, world); // the survivor glows red with rage
        }
        boolean engaged = isEngaged(boss);
        if (tracked.spec() == GOLEM && boss instanceof IronGolemEntity golem) {
            GolemBoss.tick(golem, world, engaged, ticks);
        } else if (tracked.spec() == ALEXNOSEDER) {
            AlexnosederBoss.tick(boss, world, engaged);
            IllagerCampBosses.tickReinforcements(boss, world, engaged, ticks);
        } else if (tracked.spec() == RAVERPHALAS) {
            RaverphalasRoar.tick(boss, world, engaged);
            RaverphalasRampage.tick(boss, world, engaged);
            IllagerCampBosses.tickReinforcements(boss, world, engaged, ticks);
        } else if (NetherCageBosses.isPiglin(tracked.spec())) {
            NetherCageBosses.tick(boss, world, engaged, tracked.spec().tag());
            updateBar(boss, tracked, NetherCageBosses.isFighting(boss, engaged)); // one piglin's bar at a time
            return;
        } else if (tracked.spec() == ILLAGOSSA) {
            IllagossaBoss.tick(boss, world, engaged);
        } else if (tracked.spec() == WITHERED) {
            WitheredBoss.tick(boss, world, engaged);
        } else if (tracked.spec() == MOTHER_SPIDER) {
            MotherSpiderBoss.tick(boss, world, engaged);
        } else if (tracked.spec() == SLIME_GUARD) {
            SlimeKingBoss.tick(boss, world, engaged);
        } else if (tracked.spec() == SLIME_KING) {
            SlimeKingBoss.tickKing(boss, world, engaged);
            updateBar(boss, tracked, !SlimeKingBoss.onGuard(boss)); // the guard's bar until it dies, then his own, full
            return;
        } else if (tracked.spec() == LANCASTER) {
            LancasterBoss.tick(boss, world);
            updateBar(boss, tracked, engaged); // a trader until someone attacks him
            return;
        } else if (tracked.spec() == PUPIL) {
            PupilBoss.tick(boss, world);
            if (boss.isAlive()) {
                updateBar(boss, tracked, PupilBoss.isFighting(boss));
            }
            return;
        } else if (tracked.spec() == ILLUSIONER) {
            IllusionerBoss.tick(boss, world);
            if (boss.isAlive()) {
                updateBar(boss, tracked, IllusionerBoss.isFighting(boss), IllusionerBoss.FIGHT_RANGE); // its arena is 80 across
            }
            return;
        }
        updateBar(boss, tracked, tracked.spec() != GOLEM || engaged); // Golem's bar only while he's enraged
    }

    private static void updateBar(MobEntity boss, Tracked tracked, boolean shown) {
        updateBar(boss, tracked, shown, FIGHT_RANGE);
    }

    private static void updateBar(MobEntity boss, Tracked tracked, boolean shown, double range) {
        ServerWorld world = tracked.world();
        ServerBossBar bar = tracked.bar();
        Text name = SlimeKingBoss.barName(boss);
        if (!name.equals(bar.getName())) {
            bar.setName(name);
        }
        bar.setPercent(Math.clamp(boss.getHealth() / boss.getMaxHealth(), 0F, 1F));
        for (ServerPlayerEntity player : List.copyOf(bar.getPlayers())) {
            if (player.getWorld() != world || player.isRemoved()) {
                bar.removePlayer(player); // changed dimension, or respawned / left (first, so its remove can't undo the new player's add)
            }
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (shown && !player.isSpectator() && player.squaredDistanceTo(boss) <= range * range) {
                bar.addPlayer(player); // no-op if already shown
            } else {
                bar.removePlayer(player);
            }
        }
    }
}
