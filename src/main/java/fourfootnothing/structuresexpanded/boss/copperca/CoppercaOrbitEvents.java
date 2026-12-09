package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.LoadedEntities;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.block.Oxidizable;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

// Copperca fight controller. Phase 1: above 75%. Phase 2: three orbs + trials (immune). Phase 3: rod ring + lightning, on the rooftop. Phase 4: from 50%. Phase 5: from 25%, phase 4 + the guards.
public class CoppercaOrbitEvents {

    public static final String COPPERCA_TAG = "copperca";
    public static final String PHASE_THREE_TAG = "copperca_phase3"; // his arrows call lightning in phase 3 (CoppercaTemple)

    private static final String ORBIT_TAG = "copperca_orbit_block";
    private static final String FLYING_TAG = "copperca_orb_flying";
    private static final String INTRO_TAG = "copperca_orb_intro";
    private static final String INTRO_DISPLAY_TAG = "copperca_intro_display";
    private static final String ATTACK_TAG = "copperca_orb_attack";

    // Orb 0 = chestplate, 1 = leggings, 2 = boots (helmet never changes).
    private static final EquipmentSlot[] ORB_ARMOR_SLOTS = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final double[] ORB_TARGET_HEIGHT = {0.62, 0.36, 0.08}; // where each orb lands, as a fraction of his height
    private static final Item[] WEATHER_STAGES = {Items.COPPER_BLOCK, Items.EXPOSED_COPPER, Items.WEATHERED_COPPER, Items.OXIDIZED_COPPER};
    static final int ARMOR_BASE_COLOR = 0x287754;   // no orb hits (dyed_color=2651988)
    private static final int ARMOR_COPPER_COLOR = 0xD37659; // orb destroyed

    // Orbit + orb hitbox (the armor stand's own hitbox is not used).
    private static final double ORBIT_RADIUS = 3.0;
    private static final double ORBIT_SPEED = 0.05;
    private static final double BLOCK_HALF_SIZE = 0.36;
    private static final double BLOCK_Y_OFFSET = 1.65; // head item sits this far above the stand
    private static final double PLAYER_ATTACK_RANGE = 6.0;
    private static final int ORB_HIT_COOLDOWN = 4;
    private static final int TRAIL_PARTICLE_COUNT = 3;
    private static final int ORB_FLY_TICKS = 12;
    private static final double ARROW_SEARCH = ORBIT_RADIUS + 12.0; // arrows checked within this of an orbiting Copperca

    // Energy beams (orb -> Copperca).
    private static final double BEAM_SPACING = 0.4;
    private static final int BEAM_FLOW_TICKS = 4;
    private static final float BEAM_PARTICLE_SIZE = 0.7F;

    // Shield-break / phase 4 shockwave.
    private static final int SHOCKWAVE_DURATION = 12;
    private static final double SHOCKWAVE_MAX_RADIUS = 18.0;
    private static final DustParticleEffect SHOCKWAVE_DUST = CoppercaDisplays.dust(CoppercaDisplays.COPPER, 1.6F);
    private static final double[] SHOCKWAVE_HEIGHTS = {0.2, 1.0};

    // Phase 1 -> 2 animation: beam, flash, spinning cube, split into orbs.
    private static final int OXIDIZED_COLOR = 0x52A384;
    private static final DustParticleEffect OXIDIZED_DRIFT = CoppercaDisplays.dust(OXIDIZED_COLOR, 1.2F);
    private static final DustParticleEffect OXIDIZED_FLASH = CoppercaDisplays.dust(OXIDIZED_COLOR, 1.5F);
    private static final BlockStateParticleEffect OXIDIZED_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.OXIDIZED_COPPER.getDefaultState());
    private static final float BEAM_HEIGHT = 50.0F;
    private static final float BEAM_OUTER_WIDTH = 0.7F;
    private static final float BEAM_INNER_WIDTH = 0.35F;
    private static final int INTRO_FLASH_TICK = 30;
    private static final float INTRO_CUBE_SIZE = 0.6F;
    private static final int INTRO_SPLIT_TICK = 55;
    private static final int INTRO_SETTLE_TICKS = 20;
    private static final double INTRO_BLOCK_HEIGHT = 1.5;

    // Spinning orb attack (phase 2: 1 burst, phase 3/4: 2 bursts).
    private static final int ATTACK_INTERVAL = 200;
    private static final int ATTACK_DURATION = 100;
    private static final int ATTACK_RISE_TICKS = 15;
    private static final float ATTACK_ORB_SIZE = 0.6F;
    private static final double ATTACK_SPIN_START = 0.05;
    private static final double ATTACK_SPIN_END = 1.4;
    private static final int ATTACK_SHARDS = 10;
    private static final int SECOND_BURST_DELAY = 20;
    public static final float SHIELD_HEALTH = 0.75F;
    private static final float PHASE_FOUR_HEALTH = 0.5F, PHASE_FIVE_HEALTH = 0.25F;

    // Phase 2 -> 3 animation: rise with helix, 10 rods appear, slam.
    private static final double RISE_HEIGHT = 3.0;
    private static final int RISE_TICKS = 30;
    private static final int ROD_SPAWN_DELAY = 10;
    private static final int ROD_SPAWN_INTERVAL = 5;
    private static final int SLAM_DELAY = 15;
    private static final int SLAM_TICKS = 4;
    private static final double HELIX_RADIUS = 1.1;
    private static final int HELIX_POINTS = 14;


    static class OrbitData {
        // ints: each orb's hits (-1 = gone), each orb's flight, absorbed, intro, attack timer / age / bursts left; its displays and orbs made again (load)
        static final Codec<OrbitData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("ints").forGetter(data -> {
                    List<Integer> ints = new ArrayList<>();
                    for (ArmorStandEntity stand : data.blocks) {
                        ints.add(stand == null || stand.isRemoved() ? -1 : hitCounts.getOrDefault(stand.getUuid(), 0));
                    }
                    for (int age : data.flyAge) {
                        ints.add(age);
                    }
                    ints.addAll(List.of(data.absorbed, data.introAge, data.attackTimer, data.attackAge, data.attackBurstsLeft));
                    return ints;
                }),
                Codec.DOUBLE.listOf().fieldOf("doubles").forGetter(data -> List.of(data.angle, data.cubeYaw, data.attackYaw)),
                Vec3d.CODEC.listOf().fieldOf("starts").forGetter(data -> {
                    List<Vec3d> starts = new ArrayList<>();
                    for (int i = 0; i < 3; i++) {
                        starts.add(data.flyStart[i] == null ? Vec3d.ZERO : data.flyStart[i]);
                        starts.add(data.settleStart[i] == null ? Vec3d.ZERO : data.settleStart[i]);
                    }
                    return starts;
                })
        ).apply(instance, (ints, doubles, starts) -> {
            OrbitData data = new OrbitData();
            for (int i = 0; i < 3; i++) {
                data.hits[i] = ints.get(i);
                data.flyAge[i] = ints.get(3 + i);
                data.flyStart[i] = starts.get(2 * i).equals(Vec3d.ZERO) ? null : starts.get(2 * i);
                data.settleStart[i] = starts.get(2 * i + 1).equals(Vec3d.ZERO) ? null : starts.get(2 * i + 1);
            }
            data.absorbed = ints.get(6);
            data.introAge = ints.get(7);
            data.attackTimer = ints.get(8);
            data.attackAge = ints.get(9);
            data.attackBurstsLeft = ints.get(10);
            data.angle = doubles.get(0);
            data.cubeYaw = doubles.get(1);
            data.attackYaw = doubles.get(2);
            return data;
        }));

        final int[] hits = {-1, -1, -1}; // read from a save: the orbs to make again
        final ArmorStandEntity[] blocks = new ArmorStandEntity[3];
        final int[] flyAge = {-1, -1, -1}; // -1 = still orbiting
        final Vec3d[] flyStart = new Vec3d[3];
        final Vec3d[] settleStart = new Vec3d[3];
        double angle = 0.0;
        int absorbed = 0;   // orbs that have flown into his armour
        int introAge = -1;  // -1 = intro finished
        UUID beamOuter;
        UUID beamInner;
        UUID introBlock;
        double cubeYaw = 0.0;
        int attackTimer = 0;
        int attackAge = -1; // -1 = no attack running
        UUID attackOrb;
        int attackBurstsLeft = 1;
        double attackYaw = 0.0;
    }

    static class Transition {
        static final Codec<Transition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("start").forGetter(tr -> tr.start),
                Codec.INT.listOf().fieldOf("ints").forGetter(tr -> List.of(tr.age, tr.rodsSpawned, tr.lastRodAge, tr.slamming ? 1 : 0, tr.slamAge)),
                Codec.DOUBLE.fieldOf("top").forGetter(tr -> tr.topY)
        ).apply(instance, (start, ints, top) -> {
            Transition tr = new Transition(start);
            tr.age = ints.get(0);
            tr.rodsSpawned = ints.get(1);
            tr.lastRodAge = ints.get(2);
            tr.slamming = ints.get(3) == 1;
            tr.slamAge = ints.get(4);
            tr.topY = top;
            return tr;
        }));

        final Vec3d start;
        int age = 0;
        int rodsSpawned = 0;
        int lastRodAge = 0;
        boolean slamming = false;
        int slamAge = 0;
        double topY;

        Transition(Vec3d start) {
            this.start = start;
        }
    }

    private static class Shockwave {
        final ServerWorld world;
        final Vec3d center;
        int age = 0;

        Shockwave(ServerWorld world, Vec3d center) {
            this.world = world;
            this.center = center;
        }
    }

    private static final Map<UUID, OrbitData> activeOrbits = new HashMap<>();      // Copperca -> his shield (phase 2)
    private static final Map<UUID, OrbitData> phaseThreeAttacks = new HashMap<>(); // Copperca -> phase 3/4 orb attack state
    private static final Map<UUID, Transition> transitions = new HashMap<>();      // Coppercas playing the phase 3 animation
    private static final Set<UUID> shieldBroken = new HashSet<>();
    private static final Set<UUID> phaseFour = new HashSet<>();
    private static final Set<UUID> phaseFive = new HashSet<>();
    private static final Map<UUID, Integer> hitCounts = new HashMap<>();       // orb -> hits taken
    private static final Map<UUID, UUID> orbOwner = new HashMap<>();           // orb -> Copperca
    private static final Map<UUID, EquipmentSlot> orbSlot = new HashMap<>();   // orb -> armour slot it controls
    private static final Map<UUID, Long> lastOrbHit = new HashMap<>();         // player -> tick of last orb hit
    private static final Map<UUID, Vec3d> arrowLastPos = new HashMap<>();      // player arrow -> position last tick
    private static final List<Shockwave> shockwaves = new ArrayList<>();

    // His saved fight (CoppercaSave): phase flags (shield broken, phase 4, phase 5), shield, phase 3+ orb attack, phase 3 animation.
    record Saved(List<Integer> flags, Optional<OrbitData> shield, Optional<OrbitData> late, Optional<Transition> transition) {
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.listOf().fieldOf("flags").forGetter(Saved::flags),
                OrbitData.CODEC.optionalFieldOf("shield").forGetter(Saved::shield),
                OrbitData.CODEC.optionalFieldOf("late").forGetter(Saved::late),
                Transition.CODEC.optionalFieldOf("transition").forGetter(Saved::transition)
        ).apply(instance, Saved::new));
    }

    static {
        CoppercaDisplays.registerTag(INTRO_DISPLAY_TAG);
        CoppercaDisplays.registerTag(ATTACK_TAG);
    }

    // ---------- registration + main tick ----------

    public static void register() {
        // Orb clicks are checked on the client (CoppercaOrbClient).
        PayloadTypeRegistry.playC2S().register(CoppercaOrbHitPayload.ID, CoppercaOrbHitPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CoppercaOrbHitPayload.ID,
                (payload, context) -> context.server().execute(() -> handleClientOrbHit(context.player(), payload.entityId())));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (isCopperca(entity) && entity.getWorld() instanceof ServerWorld world) {
                cleanup(world, entity);
                CoppercaDeathAnimation.start(world, entity);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(CoppercaOrbitEvents::serverTick);
        CoppercaDisplays.register();
        CoppercaFightEffects.register();
        CoppercaHiddenGear.register();
        CoppercaRooftop.register();
        CoppercaGuards.register();
        CoppercaMusic.register();
        CoppercaSave.register();
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            CoppercaRipple.revertAll(); // never leave ripple copper behind
            CoppercaBossBar.clear();
            ArrowTrailEvents.clearAll();
            CoppercaDeathAnimation.clearAll();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> { // after the world saved his fight (CoppercaSave reads it off these)
            CoppercaRodRing.clearAll();
            CoppercaMusic.clearAll();
            CoppercaSave.clearAll();
            clearAll();
        });
    }

    // Server stopped: nothing kept for the next world (his fight is saved on him and put back as he loads).
    private static void clearAll() {
        activeOrbits.clear();
        phaseThreeAttacks.clear();
        transitions.clear();
        shieldBroken.clear();
        phaseFour.clear();
        phaseFive.clear();
        hitCounts.clear();
        orbOwner.clear();
        orbSlot.clear();
        lastOrbHit.clear();
        arrowLastPos.clear();
        shockwaves.clear();
        CoppercaLeash.clearAll();
        CoppercaMinions.clearAll();
        CoppercaTrials.clearAll();
        CoppercaSkyDrops.clearAll();
        CoppercaCrush.clearAll();
        CoppercaTempleRestore.clearAll();
        CoppercaDisplays.clearAll();
    }

    private static final LoadedEntities<SkeletonEntity> SKELETONS = LoadedEntities.of(SkeletonEntity.class);

    private static void serverTick(MinecraftServer server) {
        boolean sweep = server.getTicks() % 40 == 0;
        for (ServerWorld world : server.getWorlds()) {
            ArrowTrailEvents.tick(world);
            List<SkeletonEntity> coppercas = SKELETONS.in(world).stream().filter(skeleton -> skeleton.getType() == EntityType.SKELETON && CoppercaTemple.isCopperca(skeleton)).toList();
            CoppercaTemple.tick(world, coppercas);
            CoppercaProtection.update(world, coppercas);
            for (SkeletonEntity copperca : coppercas) {
                tickOrbit(world, copperca);
            }
            CoppercaBossBar.update(world, coppercas);
            if (activeOrbits.isEmpty()) {
                arrowLastPos.clear();
            } else if (!coppercas.isEmpty()) { // a world without Coppercas would wipe the other worlds' arrow positions
                extinguishOrbs();
                checkArrowCollisions(world, coppercas);
            }
            tickShockwaves(world);
            CoppercaRodRing.tick(world);
            if (!coppercas.isEmpty()) {
                CoppercaFightEffects.tick(world);
            }
            CoppercaDeathAnimation.tick(world);
            CoppercaShards.tick(world);
            CoppercaSkyDrops.worldTick(world);
            CoppercaCrush.worldTick(world);
            CoppercaRipple.tick(world);
            CoppercaRooftop.worldTick(world);
            CoppercaSave.tickWorld(world);
            if (sweep) {
                sweepOrphans(world);
            }
            CoppercaDisplays.flush(world);
        }
        CoppercaMusic.tick(server);
    }

    // Clears every bit of fight state for a Copperca that died or vanished.
    private static void cleanup(ServerWorld world, LivingEntity copperca) {
        UUID uuid = copperca.getUuid();
        OrbitData shield = activeOrbits.remove(uuid);
        if (shield != null) {
            removeOrbitBlocks(world, shield);
        }
        OrbitData attack = phaseThreeAttacks.remove(uuid);
        if (attack != null) {
            CoppercaDisplays.discard(world, attack.attackOrb);
        }
        transitions.remove(uuid);
        phaseFour.remove(uuid);
        phaseFive.remove(uuid);
        CoppercaGuards.clear(world, uuid);
        CoppercaTempleRestore.clear(uuid);
        CoppercaLeash.clear(uuid);
        CoppercaMinions.clear(uuid);
        CoppercaTrials.clear(world, uuid);
        CoppercaSkyDrops.clear(world, uuid);
        CoppercaCrush.clear(world, uuid);
        CoppercaShards.clear(world, uuid);
        CoppercaMusic.onBossDeath(uuid);
        CoppercaRodRing.remove(world, uuid);
        CoppercaSave.ended(world, copperca);
        copperca.setInvulnerable(false);
    }

    // He unloaded: his fight stays saved on him (CoppercaSave), nothing of it kept here; its displays and orbs go.
    static void forget(ServerWorld world, UUID uuid) {
        OrbitData shield = activeOrbits.remove(uuid);
        if (shield != null) {
            removeOrbitBlocks(world, shield);
        }
        OrbitData attack = phaseThreeAttacks.remove(uuid);
        if (attack != null) {
            CoppercaDisplays.discard(world, attack.attackOrb);
        }
        transitions.remove(uuid);
        shieldBroken.remove(uuid);
        phaseFour.remove(uuid);
        phaseFive.remove(uuid);
        CoppercaGuards.forget(uuid);
        CoppercaTempleRestore.clear(uuid);
        CoppercaLeash.clear(uuid);
        CoppercaMinions.clear(uuid);
        CoppercaTrials.forget(world, uuid);
        CoppercaSkyDrops.forget(uuid);
        CoppercaCrush.forget(uuid);
        CoppercaMusic.onBossDeath(uuid);
        CoppercaRodRing.remove(world, uuid);
        CoppercaRooftop.forget(uuid);
    }

    static Saved save(UUID uuid) {
        return new Saved(List.of(shieldBroken.contains(uuid) ? 1 : 0, phaseFour.contains(uuid) ? 1 : 0, phaseFive.contains(uuid) ? 1 : 0),
                Optional.ofNullable(activeOrbits.get(uuid)), Optional.ofNullable(phaseThreeAttacks.get(uuid)), Optional.ofNullable(transitions.get(uuid)));
    }

    // A saved fight: its phase back, the shield's orbs and the displays of what was under way made again.
    static void load(ServerWorld world, LivingEntity copperca, Saved saved) {
        UUID uuid = copperca.getUuid();
        if (saved.flags().get(0) == 1) {
            shieldBroken.add(uuid);
        }
        if (saved.flags().get(1) == 1) {
            phaseFour.add(uuid);
        }
        if (saved.flags().get(2) == 1) {
            phaseFive.add(uuid);
        }
        saved.shield().ifPresent(data -> {
            rebuild(world, copperca, data, true);
            activeOrbits.put(uuid, data);
        });
        saved.late().ifPresent(data -> {
            rebuild(world, copperca, data, false);
            phaseThreeAttacks.put(uuid, data);
        });
        saved.transition().ifPresent(tr -> transitions.put(uuid, tr));
    }

    private static void rebuild(ServerWorld world, LivingEntity copperca, OrbitData data, boolean shield) {
        Vec3d feet = copperca.getPos();
        if (shield && data.introAge >= 0 && data.introAge < INTRO_FLASH_TICK) { // the beam, already shot up after its first tick
            float height = data.introAge >= 1 ? BEAM_HEIGHT : 0.01F;
            data.beamOuter = CoppercaDisplays.summonBlock(world, feet, Blocks.CYAN_STAINED_GLASS.getDefaultState(), INTRO_DISPLAY_TAG,
                    new float[] {BEAM_OUTER_WIDTH, height, BEAM_OUTER_WIDTH}, new float[] {-BEAM_OUTER_WIDTH / 2, 0.0F, -BEAM_OUTER_WIDTH / 2});
            data.beamInner = CoppercaDisplays.summonBlock(world, feet, Blocks.OXIDIZED_COPPER.getDefaultState(), INTRO_DISPLAY_TAG,
                    new float[] {BEAM_INNER_WIDTH, height, BEAM_INNER_WIDTH}, new float[] {-BEAM_INNER_WIDTH / 2, 0.0F, -BEAM_INNER_WIDTH / 2});
        }
        if (shield && data.introAge >= INTRO_FLASH_TICK && data.introAge < INTRO_SPLIT_TICK) { // the spinning cube
            data.introBlock = CoppercaDisplays.summonItem(world, feet.add(0, copperca.getHeight() + INTRO_BLOCK_HEIGHT, 0), Items.OXIDIZED_COPPER, INTRO_DISPLAY_TAG, INTRO_CUBE_SIZE);
            CoppercaDisplays.animateItem(world, data.introBlock, INTRO_CUBE_SIZE, data.cubeYaw, 0);
        }
        if (data.attackAge >= 0) {
            data.attackOrb = CoppercaDisplays.summonItem(world, feet.add(0, copperca.getHeight() + 1.2, 0), Items.COPPER_BLOCK, ATTACK_TAG, ATTACK_ORB_SIZE);
            CoppercaDisplays.animateItem(world, data.attackOrb, ATTACK_ORB_SIZE, data.attackYaw, 0);
        }
        for (int i = 0; i < 3; i++) {
            if (data.hits[i] < 0) {
                continue;
            }
            ArmorStandEntity stand = orb(world, copperca, i, data.hits[i]);
            if (data.introAge >= 0) {
                stand.addCommandTag(INTRO_TAG);
            }
            if (data.flyAge[i] >= 0) {
                stand.addCommandTag(FLYING_TAG);
            }
            data.blocks[i] = stand;
        }
    }

    // His orbit armour stands: never saved with their chunk (EntityMixin), his saved fight makes them again.
    public static boolean isOrb(Entity entity) {
        return entity instanceof ArmorStandEntity && entity.getCommandTags().contains(ORBIT_TAG);
    }

    // Leftover displays, orbs and death stand-ins (e.g. after a restart mid-fight).
    private static void sweepOrphans(ServerWorld world) {
        CoppercaDisplays.sweepOrphans(world);
        CoppercaDeathAnimation.sweepOrphans(world);
        world.getEntitiesByType(EntityType.ARMOR_STAND, stand -> stand.getCommandTags().contains(ORBIT_TAG) && !orbOwner.containsKey(stand.getUuid()))
                .forEach(stand -> stand.kill(world));
    }

    // ---------- phase API ----------

    public static boolean isCopperca(LivingEntity entity) {
        return entity.getCommandTags().contains(COPPERCA_TAG);
    }

    // Phase 2: the orb shield is up.
    public static boolean isShieldActive(LivingEntity entity) {
        return isCopperca(entity) && activeOrbits.containsKey(entity.getUuid());
    }

    public static boolean isShieldBroken(LivingEntity entity) {
        return shieldBroken.contains(entity.getUuid());
    }

    // Phase 1: above 75% health, no shield yet.
    public static boolean isPhaseOne(LivingEntity entity) {
        UUID uuid = entity.getUuid();
        return isCopperca(entity) && !activeOrbits.containsKey(uuid) && !shieldBroken.contains(uuid) && !transitions.containsKey(uuid) && !CoppercaLeash.isReturning(entity);
    }

    // Phase 3: shield destroyed (phase 4 included).
    public static boolean isPhaseThree(LivingEntity entity) {
        return isCopperca(entity) && isShieldBroken(entity) && !isTransitioning(entity);
    }

    // Phase 4: phase 3 from 50% health.
    public static boolean isPhaseFour(LivingEntity entity) {
        return isPhaseThree(entity) && phaseFour.contains(entity.getUuid());
    }

    // 1-5, for debug mode: 3 from the shield breaking.
    public static int phase(LivingEntity entity) {
        UUID uuid = entity.getUuid();
        return phaseFive.contains(uuid) ? 5 : phaseFour.contains(uuid) ? 4 : shieldBroken.contains(uuid) ? 3 : activeOrbits.containsKey(uuid) ? 2 : 1;
    }

    // Debug overlay: his attacks in this phase.
    public static String timers(LivingEntity copperca) {
        UUID uuid = copperca.getUuid();
        boolean late = shieldBroken.contains(uuid);
        OrbitData orb = late ? phaseThreeAttacks.get(uuid) : CoppercaTrials.isActive(uuid) ? null : activeOrbits.get(uuid);
        return BossTimers.of("orb", orb == null || orb.attackAge >= 0 ? -1 : ATTACK_INTERVAL - orb.attackTimer, "minions", CoppercaMinions.left(copperca),
                "sky drops", late ? CoppercaSkyDrops.left(copperca) : -1, "crush", phaseFour.contains(uuid) ? CoppercaCrush.left(copperca) : -1);
    }

    public static boolean isTransitioning(LivingEntity entity) {
        return transitions.containsKey(entity.getUuid());
    }

    // No damage at all: shield up, phase 3 animation or flying home.
    public static boolean isInvulnerablePhase(LivingEntity entity) {
        return isShieldActive(entity) || isTransitioning(entity) || CoppercaLeash.isReturning(entity) || isCopperca(entity) && BossSaves.isPaused(entity.getUuid());
    }

    // Starts the shield now (also called by the damage mixin when a hit would cross 50%).
    public static boolean activateShield(ServerWorld world, LivingEntity copperca) {
        UUID uuid = copperca.getUuid();
        if (transitions.containsKey(uuid)) {
            return true;
        }
        if (activeOrbits.containsKey(uuid)) {
            copperca.setInvulnerable(true);
            return true;
        }
        if (shieldBroken.contains(uuid)) { // never comes back once destroyed
            return false;
        }
        OrbitData data = new OrbitData();
        startShieldIntro(world, copperca, data);
        activeOrbits.put(uuid, data);
        copperca.setInvulnerable(true);
        return true;
    }

    // /structuresexpanded bossphase: his fight restarts and goes to this phase the way a real one does (phases 3-5 through the slam).
    public static void setPhase(ServerWorld world, SkeletonEntity copperca, int phase) {
        resetFight(world, copperca);
        if (phase == 1) {
            return;
        }
        copperca.setHealth(copperca.getMaxHealth() * (phase <= 3 ? SHIELD_HEALTH : phase == 4 ? PHASE_FOUR_HEALTH : PHASE_FIVE_HEALTH));
        if (phase == 2) {
            activateShield(world, copperca);
            return;
        }
        for (EquipmentSlot slot : ORB_ARMOR_SLOTS) {
            ItemStack stack = copperca.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(ARMOR_COPPER_COLOR));
            }
        }
        // the temple cleans up as the orbs go; the slam does the last stage
        CoppercaTempleRestore.restoreStage(world, copperca, Oxidizable.OxidationLevel.OXIDIZED);
        CoppercaTempleRestore.restoreStage(world, copperca, Oxidizable.OxidationLevel.WEATHERED);
        shieldBroken.add(copperca.getUuid());
        startTransition(world, copperca);
    }

    // ---------- orb hits ----------

    // From PlayerEntityMixin: only reacts to our orbit armor stands, using a precise ray against the copper block.
    public static boolean handlePlayerAttack(PlayerEntity player, Entity target, ServerWorld world) {
        if (!(target instanceof ArmorStandEntity stand) || !stand.getCommandTags().contains(ORBIT_TAG)) {
            return false;
        }
        if (stand.getCommandTags().contains(FLYING_TAG) || stand.getCommandTags().contains(INTRO_TAG)) {
            return true;
        }
        // Players with the mod hit orbs through the client check instead (avoids double hits).
        if (player instanceof ServerPlayerEntity serverPlayer && ServerPlayNetworking.canSend(serverPlayer, CoppercaMusicPayload.ID)) {
            return true;
        }
        Vec3d start = player.getEyePos();
        Vec3d end = start.add(player.getRotationVec(1.0F).multiply(PLAYER_ATTACK_RANGE));
        if (getBlockBox(stand).raycast(start, end).isPresent()) {
            handleOrbitBlockHit(stand, world);
        }
        return true;
    }

    // A player with the mod clicked an orb on screen; re-checked here so a hacked client can't hit from far away.
    private static void handleClientOrbHit(ServerPlayerEntity player, int entityId) {
        if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!(world.getEntityById(entityId) instanceof ArmorStandEntity stand) || stand.isRemoved() || !stand.getCommandTags().contains(ORBIT_TAG)) {
            return;
        }
        if (player.getEyePos().distanceTo(getBlockCenter(stand)) > PLAYER_ATTACK_RANGE) {
            return;
        }
        long now = world.getServer().getTicks();
        Long last = lastOrbHit.get(player.getUuid());
        if (last != null && now - last < ORB_HIT_COOLDOWN) {
            return;
        }
        lastOrbHit.put(player.getUuid(), now);
        handleOrbitBlockHit(stand, world);
    }

    // Player arrows vs orbs, swept along the arrow's path (arrows move ~3 blocks a tick).
    private static void checkArrowCollisions(ServerWorld world, List<? extends SkeletonEntity> coppercas) {
        Set<UUID> seen = new HashSet<>();
        for (SkeletonEntity copperca : coppercas) {
            OrbitData data = activeOrbits.get(copperca.getUuid());
            if (data == null) {
                continue;
            }
            List<ArmorStandEntity> orbs = new ArrayList<>();
            for (ArmorStandEntity stand : data.blocks) {
                if (stand != null && !stand.isRemoved() && !stand.getCommandTags().contains(FLYING_TAG) && !stand.getCommandTags().contains(INTRO_TAG)) {
                    orbs.add(stand);
                }
            }
            if (orbs.isEmpty()) {
                continue;
            }
            for (PersistentProjectileEntity arrow : world.getEntitiesByClass(PersistentProjectileEntity.class, copperca.getBoundingBox().expand(ARROW_SEARCH),
                    arrow -> !(arrow instanceof TridentEntity) && arrow.getOwner() instanceof PlayerEntity && arrow.getVelocity().lengthSquared() > 0.01)) {
                if (!seen.add(arrow.getUuid())) {
                    continue;
                }
                Vec3d now = arrow.getPos();
                Vec3d before = arrowLastPos.getOrDefault(arrow.getUuid(), now.subtract(arrow.getVelocity()));
                arrowLastPos.put(arrow.getUuid(), now);
                for (ArmorStandEntity stand : orbs) {
                    Box hitBox = getBlockBox(stand).expand(0.3); // arrow size + a little for the moving orb
                    if (hitBox.contains(now) || hitBox.raycast(before, now).isPresent()) {
                        handleOrbitBlockHit(stand, world);
                        arrow.discard();
                        arrowLastPos.remove(arrow.getUuid());
                        break;
                    }
                }
            }
        }
        arrowLastPos.keySet().retainAll(seen);
    }

    private static Box getBlockBox(ArmorStandEntity stand) {
        Vec3d center = getBlockCenter(stand);
        return new Box(center, center).expand(BLOCK_HALF_SIZE);
    }

    private static Vec3d getBlockCenter(ArmorStandEntity stand) {
        return stand.getPos().add(0, BLOCK_Y_OFFSET, 0);
    }

    // Copper -> exposed -> weathered -> oxidized -> flies into its armour piece.
    private static void handleOrbitBlockHit(ArmorStandEntity stand, ServerWorld world) {
        if (stand.isRemoved() || stand.getCommandTags().contains(FLYING_TAG) || stand.getCommandTags().contains(INTRO_TAG)) {
            return;
        }
        UUID ownerId = orbOwner.get(stand.getUuid());
        if (ownerId != null && CoppercaTrials.isActive(ownerId)) {
            return;
        }
        int hits = hitCounts.getOrDefault(stand.getUuid(), 0) + 1;
        hitCounts.put(stand.getUuid(), hits);
        world.playSound(null, stand.getX(), stand.getY(), stand.getZ(), SoundEvents.ENTITY_ARROW_HIT_PLAYER, SoundCategory.HOSTILE, 1.0F, 1.0F);
        if (hits >= WEATHER_STAGES.length) {
            startOrbFly(world, stand);
        } else {
            updateArmorForOrb(world, stand, hits); // one step towards copper; final colour when it lands
            stand.equipStack(EquipmentSlot.HEAD, new ItemStack(WEATHER_STAGES[hits]));
        }
    }

    // ---------- Copperca tick ----------

    private static void tickOrbit(ServerWorld world, SkeletonEntity copperca) {
        UUID uuid = copperca.getUuid();
        if (copperca.isRemoved() || !copperca.isAlive()) {
            cleanup(world, copperca);
            return;
        }
        if (CoppercaSave.tick(world, copperca)) { // paused, or reset: nobody near
            return;
        }
        CoppercaRooftop.tick(world, copperca);
        // Fire resistance, only re-applied when missing (refreshing it every tick also reset his invisibility).
        if (!copperca.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
            copperca.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, StatusEffectInstance.INFINITE, 0, false, false));
        }
        // He only targets players.
        if (copperca.getTarget() != null && !(copperca.getTarget() instanceof PlayerEntity)) {
            copperca.setTarget(null);
            copperca.setAttacker(null);
        }
        if (isPhaseThree(copperca)) {
            copperca.addCommandTag(PHASE_THREE_TAG);
        } else {
            copperca.removeCommandTag(PHASE_THREE_TAG);
        }
        Transition transition = transitions.get(uuid);
        if (transition != null) {
            tickTransition(world, copperca, transition);
            return;
        }
        CoppercaLeash.tick(world, copperca);
        CoppercaMusic.trackBoss(world, copperca);
        CoppercaMinions.tick(world, copperca);
        // Phase 3 without a ring (e.g. his chunk was unloaded): give him a full one.
        if (shieldBroken.contains(uuid) && !CoppercaRodRing.has(uuid)) {
            CoppercaRodRing.createFull(world, copperca);
        }
        if (isPhaseThree(copperca)) {
            if (!phaseFour.contains(uuid) && copperca.getHealth() <= copperca.getMaxHealth() * PHASE_FOUR_HEALTH) {
                phaseFour.add(uuid);
                enterPhaseFour(world, copperca);
            }
            if (!phaseFive.contains(uuid) && copperca.getHealth() <= copperca.getMaxHealth() * PHASE_FIVE_HEALTH) {
                phaseFive.add(uuid);
                enterPhaseFour(world, copperca);
                CoppercaGuards.start(world, copperca);
            }
            if (phaseFour.contains(uuid)) {
                CoppercaCrush.tick(world, copperca);
            }
            if (phaseFive.contains(uuid)) {
                CoppercaGuards.tick(world, copperca);
            }
            tickOrbAttack(world, copperca, phaseThreeAttacks.computeIfAbsent(uuid, id -> new OrbitData()), 2);
            CoppercaSkyDrops.tick(world, copperca);
        }

        // Shield starts at 75% (the damage mixin handles the exact crossing).
        OrbitData data = activeOrbits.get(uuid);
        if (data == null && copperca.getHealth() / copperca.getMaxHealth() <= SHIELD_HEALTH && !shieldBroken.contains(uuid)) {
            activateShield(world, copperca);
            data = activeOrbits.get(uuid);
        }
        if (data == null) {
            return;
        }
        copperca.setInvulnerable(true);
        if (data.introAge >= 0) {
            tickShieldIntro(world, copperca, data);
            return;
        }
        if (CoppercaTrials.isActive(uuid)) {
            CoppercaTrials.tick(world, copperca);
        } else {
            tickOrbAttack(world, copperca, data, 1);
        }

        // Orbit the orbs, 120 degrees apart, each with a beam to him and a trail.
        data.angle += ORBIT_SPEED;
        boolean anyRemaining = false;
        for (int i = 0; i < 3; i++) {
            ArmorStandEntity stand = data.blocks[i];
            if (stand == null || stand.isRemoved()) {
                continue;
            }
            anyRemaining = true;
            if (data.flyAge[i] >= 0) {
                tickOrbFly(world, copperca, data, i, stand);
                continue;
            }
            double angle = data.angle + i * (2 * Math.PI / 3);
            stand.setPosition(copperca.getX() + ORBIT_RADIUS * Math.cos(angle), copperca.getY(), copperca.getZ() + ORBIT_RADIUS * Math.sin(angle));
            Vec3d trail = getBlockCenter(stand);
            drawBeam(world, trail, copperca, armorColor(hitCounts.getOrDefault(stand.getUuid(), 0)));
            CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, trail.x, trail.y, trail.z, TRAIL_PARTICLE_COUNT, 0, 0, 0, 0.0);
        }

        // All three orbs gone (and trial 3 finished): phase 3 animation, still immune until the slam.
        if (!anyRemaining && !CoppercaTrials.isActive(uuid)) {
            CoppercaDisplays.discard(world, data.attackOrb);
            data.attackOrb = null;
            shieldBroken.add(uuid);
            activeOrbits.remove(uuid);
            startTransition(world, copperca);
        }
    }

    static boolean hasFightProgress(SkeletonEntity copperca) {
        UUID uuid = copperca.getUuid();
        return copperca.getHealth() < copperca.getMaxHealth() || activeOrbits.containsKey(uuid) || shieldBroken.contains(uuid)
                || transitions.containsKey(uuid) || CoppercaTrials.isActive(uuid)
                || (copperca.hasNoGravity() || copperca.isAiDisabled()) && !CoppercaLeash.isReturning(copperca); // frozen by a flight home a restart cut short
    }

    static void resetFight(ServerWorld world, SkeletonEntity copperca) {
        UUID uuid = copperca.getUuid();
        cleanup(world, copperca); // orbs, trials (shows him again), ring, attacks, flight home, boss music
        CoppercaRooftop.reset(world, copperca);
        shieldBroken.remove(uuid);
        copperca.removeCommandTag(PHASE_THREE_TAG);
        copperca.setNoGravity(false);
        copperca.setAiDisabled(false);
        copperca.setTarget(null);
        copperca.setHealth(copperca.getMaxHealth());
        for (EquipmentSlot slot : ORB_ARMOR_SLOTS) { // armour back to its starting colour
            ItemStack stack = copperca.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(ARMOR_BASE_COLOR));
            }
        }
        copperca.removeCommandTag(CoppercaTemple.FIREWORK_TAG); // 75% firework can play again
        CoppercaHiddenGear.restore(copperca); // a saved trial that hid him
    }

    private static void extinguishOrbs() {
        for (OrbitData data : activeOrbits.values()) {
            for (ArmorStandEntity stand : data.blocks) {
                if (stand != null && !stand.isRemoved() && stand.isOnFire()) {
                    stand.extinguish();
                }
            }
        }
    }

    // ---------- shield orbs ----------

    private static OrbitData startOrbit(ServerWorld world, LivingEntity copperca) {
        OrbitData data = new OrbitData();
        for (int i = 0; i < 3; i++) {
            data.blocks[i] = orb(world, copperca, i, 0);
        }
        return data;
    }

    // Orb for this armour slot, as weathered as its hits.
    private static ArmorStandEntity orb(ServerWorld world, LivingEntity copperca, int slot, int hits) {
        ArmorStandEntity stand = new ArmorStandEntity(EntityType.ARMOR_STAND, world);
        stand.setPosition(copperca.getX(), copperca.getY(), copperca.getZ());
        stand.setInvisible(true);
        stand.setNoGravity(true);
        stand.equipStack(EquipmentSlot.HEAD, new ItemStack(WEATHER_STAGES[Math.min(hits, WEATHER_STAGES.length - 1)]));
        stand.addCommandTag(ORBIT_TAG);
        stand.extinguish();
        world.spawnEntity(stand);
        // Marker = no invisible body: arrows don't bounce off the space under the block.
        CoppercaDisplays.run(world, stand.getPos(), "data merge entity " + stand.getUuid() + " {Marker:1b}");
        hitCounts.put(stand.getUuid(), hits);
        orbOwner.put(stand.getUuid(), copperca.getUuid());
        orbSlot.put(stand.getUuid(), ORB_ARMOR_SLOTS[slot]);
        return stand;
    }

    private static void removeOrbitBlocks(ServerWorld world, OrbitData data) {
        CoppercaDisplays.discard(world, data.beamOuter);
        CoppercaDisplays.discard(world, data.beamInner);
        CoppercaDisplays.discard(world, data.introBlock);
        CoppercaDisplays.discard(world, data.attackOrb);
        for (ArmorStandEntity stand : data.blocks) {
            if (stand != null) {
                forgetOrb(stand);
                if (!stand.isRemoved()) {
                    stand.kill(world);
                }
            }
        }
    }

    private static void forgetOrb(ArmorStandEntity stand) {
        hitCounts.remove(stand.getUuid());
        orbOwner.remove(stand.getUuid());
        orbSlot.remove(stand.getUuid());
    }

    // Re-dyes the orb's armour piece in place (equipStack would play the equip sound every time).
    private static void updateArmorForOrb(ServerWorld world, ArmorStandEntity stand, int hits) {
        UUID ownerId = orbOwner.get(stand.getUuid());
        EquipmentSlot slot = orbSlot.get(stand.getUuid());
        if (ownerId == null || slot == null || !(world.getEntity(ownerId) instanceof LivingEntity copperca)) {
            return;
        }
        ItemStack current = copperca.getEquippedStack(slot);
        if (!current.isEmpty()) {
            current.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(armorColor(hits)));
        }
    }

    // Armour (and beam) colour after this many hits: base -> copper.
    private static int armorColor(int hits) {
        return CoppercaDisplays.lerpColor(ARMOR_BASE_COLOR, ARMOR_COPPER_COLOR, Math.min(1.0F, hits / (float) WEATHER_STAGES.length));
    }

    // Beam particles sliding from the orb into Copperca, like energy flowing into him.
    private static void drawBeam(ServerWorld world, Vec3d from, LivingEntity copperca, int color) {
        Vec3d delta = copperca.getPos().add(0, copperca.getHeight() * 0.65, 0).subtract(from);
        double length = delta.length();
        if (length < 0.5) {
            return;
        }
        Vec3d direction = delta.multiply(1.0 / length);
        DustParticleEffect effect = CoppercaDisplays.dust(color, BEAM_PARTICLE_SIZE);
        double phase = (world.getTime() % BEAM_FLOW_TICKS) / (double) BEAM_FLOW_TICKS * BEAM_SPACING;
        for (double d = phase; d < length; d += BEAM_SPACING) {
            Vec3d p = from.add(direction.multiply(d));
            CoppercaDisplays.particle(world, effect, p.x, p.y, p.z);
        }
    }

    private static void startOrbFly(ServerWorld world, ArmorStandEntity stand) {
        UUID ownerId = orbOwner.get(stand.getUuid());
        OrbitData data = ownerId == null ? null : activeOrbits.get(ownerId);
        if (data != null) {
            for (int i = 0; i < 3; i++) {
                if (data.blocks[i] == stand) {
                    data.flyAge[i] = 0;
                    data.flyStart[i] = getBlockCenter(stand);
                    stand.addCommandTag(FLYING_TAG);
                    CoppercaDisplays.playSound(world, data.flyStart[i], "minecraft:item.trident.return", 1.0F, 1.4F);
                    return;
                }
            }
        }
        stand.kill(world); // no owner found: just remove it
    }

    // Final hit: the orb eases into its armour piece, then the matching trial starts.
    private static void tickOrbFly(ServerWorld world, LivingEntity copperca, OrbitData data, int i, ArmorStandEntity stand) {
        data.flyAge[i]++;
        double t = Math.min(1.0, data.flyAge[i] / (double) ORB_FLY_TICKS);
        Vec3d target = copperca.getPos().add(0, copperca.getHeight() * ORB_TARGET_HEIGHT[i], 0);
        Vec3d centre = data.flyStart[i].lerp(target, t * t);
        stand.setPosition(centre.x, centre.y - BLOCK_Y_OFFSET, centre.z);
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, centre.x, centre.y, centre.z, TRAIL_PARTICLE_COUNT, 0, 0, 0, 0.0);
        if (t < 1.0) {
            return;
        }
        CoppercaDisplays.playSound(world, target, "minecraft:block.anvil.place", 1.0F, 1.0F);
        CoppercaDisplays.particle(world, ParticleTypes.WAX_OFF, target.x, target.y, target.z, 12, 0.3, 0.3, 0.3, 0.05);
        updateArmorForOrb(world, stand, WEATHER_STAGES.length);
        // Temple copper restores one stage per absorbed orb.
        data.absorbed++;
        if (data.absorbed == 1) {
            CoppercaTempleRestore.restoreStage(world, copperca, Oxidizable.OxidationLevel.OXIDIZED);
        } else if (data.absorbed == 2) {
            CoppercaTempleRestore.restoreStage(world, copperca, Oxidizable.OxidationLevel.WEATHERED);
        }
        CoppercaDisplays.discard(world, data.attackOrb);
        data.attackOrb = null;
        data.attackAge = -1;
        data.attackTimer = 0;
        CoppercaTrials.start(world, copperca, data.absorbed);
        forgetOrb(stand);
        stand.kill(world);
    }

    // ---------- shockwave + temple cleared ----------

    // Copper firework + thud + expanding shockwave (shield break and phases 4 and 5).
    private static void triggerShieldBreakBurst(ServerWorld world, Vec3d pos) {
        CoppercaDisplays.run(world, pos, "summon minecraft:firework_rocket " + pos.x + " " + (pos.y + 1) + " " + pos.z
                + " {LifeTime:0,FireworksItem:{id:firework_rocket,count:1,components:{fireworks:{explosions:["
                + "{shape:\"large_ball\",has_twinkle:0,has_trail:1,colors:[I;12088115],fade_colors:[I;12088115]}]}}}}");
        CoppercaDisplays.playSound(world, pos, "minecraft:entity.lightning_bolt.impact", 1.0F, 1.0F);
        CoppercaDisplays.playSound(world, pos, "minecraft:entity.generic.explode", 2.0F, 0.5F);
        shockwaves.add(new Shockwave(world, pos));
    }

    // Rings of copper dust rushing outward, slowing near the edge.
    private static void tickShockwaves(ServerWorld world) {
        Iterator<Shockwave> iterator = shockwaves.iterator();
        while (iterator.hasNext()) {
            Shockwave wave = iterator.next();
            if (wave.world != world) {
                continue;
            }
            if (wave.age > SHOCKWAVE_DURATION) {
                iterator.remove();
                continue;
            }
            double radius = Math.max(0.5, SHOCKWAVE_MAX_RADIUS * CoppercaDisplays.easeOut(wave.age / (double) SHOCKWAVE_DURATION));
            int points = Math.max(16, (int) (radius * 7));
            for (double height : SHOCKWAVE_HEIGHTS) {
                for (int i = 0; i < points; i++) {
                    double angle = i * (2 * Math.PI / points);
                    CoppercaDisplays.particle(world, SHOCKWAVE_DUST, wave.center.x + Math.cos(angle) * radius, wave.center.y + height, wave.center.z + Math.sin(angle) * radius);
                }
            }
            wave.age++;
        }
    }

    // ---------- phase 2 -> 3 animation ----------

    private static void startTransition(ServerWorld world, LivingEntity copperca) {
        CoppercaLeash.cancel(world, copperca); // land him first if he was flying home
        transitions.put(copperca.getUuid(), new Transition(copperca.getPos()));
        copperca.setInvulnerable(true);
        copperca.setNoGravity(true);
        copperca.setVelocity(Vec3d.ZERO);
        copperca.clearActiveItem();
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(true);
        }
        CoppercaRodRing.begin(world, copperca);
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:block.beacon.activate", 2.0F, 0.8F);
    }

    private static void tickTransition(ServerWorld world, LivingEntity copperca, Transition tr) {
        tr.age++;
        copperca.setVelocity(Vec3d.ZERO);
        if (!tr.slamming) {
            // Rise and hover, rods appear one by one, then slam once all 10 are out.
            double rise = CoppercaDisplays.easeOut(Math.min(1.0, tr.age / (double) RISE_TICKS));
            copperca.setPosition(tr.start.x, tr.start.y + RISE_HEIGHT * rise, tr.start.z);
            CoppercaDeathAnimation.drawHelix(world, copperca, tr.age, HELIX_RADIUS, HELIX_POINTS);
            int firstRodAge = RISE_TICKS + ROD_SPAWN_DELAY;
            if (tr.rodsSpawned < CoppercaRodRing.MAX_RODS && tr.age >= firstRodAge && (tr.age - firstRodAge) % ROD_SPAWN_INTERVAL == 0) {
                CoppercaRodRing.spawnRod(world, copperca, "minecraft:block.copper.place", 1.0F);
                if (++tr.rodsSpawned == CoppercaRodRing.MAX_RODS) {
                    tr.lastRodAge = tr.age;
                }
            }
            if (tr.rodsSpawned >= CoppercaRodRing.MAX_RODS && tr.age >= tr.lastRodAge + SLAM_DELAY) {
                tr.slamming = true;
                tr.topY = copperca.getY();
            }
            return;
        }
        tr.slamAge++;
        double t = Math.min(1.0, tr.slamAge / (double) SLAM_TICKS);
        copperca.setPosition(tr.start.x, tr.topY - (tr.topY - tr.start.y) * t * t, tr.start.z);
        if (t >= 1.0) {
            finishTransition(world, copperca, tr);
        }
    }

    private static void finishTransition(ServerWorld world, LivingEntity copperca, Transition tr) {
        transitions.remove(copperca.getUuid());
        copperca.setPosition(tr.start.x, tr.start.y, tr.start.z);
        copperca.setVelocity(Vec3d.ZERO);
        copperca.setNoGravity(false);
        copperca.onLanding();
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(false);
        }
        copperca.setInvulnerable(false); // phase 3: he can be hurt again
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:item.mace.smash_ground_heavy", 2.0F, 0.8F);
        triggerShieldBreakBurst(world, copperca.getPos());
        CoppercaTempleRestore.restoreStage(world, copperca, Oxidizable.OxidationLevel.EXPOSED); // exposed -> waxed copper
        CoppercaRipple.start(world, copperca.getPos());
        CoppercaRooftop.start(world, copperca);
    }

    // ---------- phase 1 -> 2 animation ----------

    private static void startShieldIntro(ServerWorld world, LivingEntity copperca, OrbitData data) {
        data.introAge = 0;
        copperca.setVelocity(Vec3d.ZERO);
        copperca.clearActiveItem();
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(true);
        }
        Vec3d feet = copperca.getPos();
        // Beam starts flat and shoots up next tick.
        data.beamOuter = CoppercaDisplays.summonBlock(world, feet, Blocks.CYAN_STAINED_GLASS.getDefaultState(), INTRO_DISPLAY_TAG,
                new float[] {BEAM_OUTER_WIDTH, 0.01F, BEAM_OUTER_WIDTH}, new float[] {-BEAM_OUTER_WIDTH / 2, 0.0F, -BEAM_OUTER_WIDTH / 2});
        data.beamInner = CoppercaDisplays.summonBlock(world, feet, Blocks.OXIDIZED_COPPER.getDefaultState(), INTRO_DISPLAY_TAG,
                new float[] {BEAM_INNER_WIDTH, 0.01F, BEAM_INNER_WIDTH}, new float[] {-BEAM_INNER_WIDTH / 2, 0.0F, -BEAM_INNER_WIDTH / 2});
        CoppercaDisplays.playSound(world, feet, "minecraft:block.beacon.activate", 1.0F, 0.9F);
        CoppercaDisplays.playSound(world, feet, "minecraft:block.beacon.power_select", 1.0F, 0.7F);
    }

    private static void tickShieldIntro(ServerWorld world, LivingEntity copperca, OrbitData data) {
        int age = ++data.introAge;
        copperca.setVelocity(Vec3d.ZERO);
        Vec3d feet = copperca.getPos();
        Vec3d blockPos = feet.add(0, copperca.getHeight() + INTRO_BLOCK_HEIGHT, 0);

        if (age == 1) { // beam grows upwards
            CoppercaDisplays.animate(world, data.beamOuter, new float[] {BEAM_OUTER_WIDTH, BEAM_HEIGHT, BEAM_OUTER_WIDTH}, new float[] {-BEAM_OUTER_WIDTH / 2, 0.0F, -BEAM_OUTER_WIDTH / 2}, 0.0, 10);
            CoppercaDisplays.animate(world, data.beamInner, new float[] {BEAM_INNER_WIDTH, BEAM_HEIGHT, BEAM_INNER_WIDTH}, new float[] {-BEAM_INNER_WIDTH / 2, 0.0F, -BEAM_INNER_WIDTH / 2}, 0.0, 10);
        }
        if (data.beamOuter != null) { // oxidized particles drifting up the beam
            CoppercaDisplays.particle(world, OXIDIZED_DRIFT, feet.x, feet.y + 1.0 + world.getRandom().nextDouble() * 8.0, feet.z, 4, 0.25, 1.5, 0.25, 0.0);
        }
        if (age == INTRO_FLASH_TICK) { // flash: beam vanishes, the cube appears
            CoppercaDisplays.discard(world, data.beamOuter);
            CoppercaDisplays.discard(world, data.beamInner);
            data.beamOuter = null;
            data.beamInner = null;
            CoppercaDisplays.forcedParticle(world, ParticleTypes.FLASH, blockPos.x, blockPos.y, blockPos.z, 1, 0, 0, 0, 0.0);
            CoppercaDisplays.particle(world, ParticleTypes.END_ROD, blockPos.x, blockPos.y, blockPos.z, 30, 0.2, 0.2, 0.2, 0.25);
            CoppercaDisplays.particle(world, OXIDIZED_FLASH, feet.x, feet.y + 4.0, feet.z, 60, 0.3, 4.0, 0.3, 0.0);
            data.introBlock = CoppercaDisplays.summonItem(world, blockPos, Items.OXIDIZED_COPPER, INTRO_DISPLAY_TAG, 0.01F);
            CoppercaDisplays.playSound(world, blockPos, "minecraft:entity.firework_rocket.twinkle", 1.0F, 1.0F);
            CoppercaDisplays.playSound(world, blockPos, "minecraft:block.beacon.deactivate", 1.0F, 1.2F);
            CoppercaDisplays.playSound(world, blockPos, "minecraft:block.copper.place", 1.0F, 0.8F);
        }
        if (age == INTRO_FLASH_TICK + 1) { // cube pops to full size...
            CoppercaDisplays.animateItem(world, data.introBlock, INTRO_CUBE_SIZE, 0.0, 3);
        }
        if (age > INTRO_FLASH_TICK + 4 && age < INTRO_SPLIT_TICK && age % 2 == 0) { // ...then spins until it splits
            data.cubeYaw += 0.35;
            CoppercaDisplays.animateItem(world, data.introBlock, INTRO_CUBE_SIZE, data.cubeYaw, 2);
        }
        if (age == INTRO_SPLIT_TICK) { // split into the 3 orbs
            CoppercaDisplays.discard(world, data.introBlock);
            data.introBlock = null;
            OrbitData spawned = startOrbit(world, copperca);
            for (int i = 0; i < 3; i++) {
                ArmorStandEntity stand = spawned.blocks[i];
                data.blocks[i] = stand;
                stand.addCommandTag(INTRO_TAG);
                stand.setPosition(blockPos.x, blockPos.y - BLOCK_Y_OFFSET, blockPos.z);
                data.settleStart[i] = stand.getPos();
            }
            CoppercaDisplays.particle(world, OXIDIZED_BITS, blockPos.x, blockPos.y, blockPos.z, 40, 0.3, 0.3, 0.3, 0.15);
            CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, blockPos.x, blockPos.y, blockPos.z, 30, 0.4, 0.4, 0.4, 0.15);
            CoppercaDisplays.playSound(world, blockPos, "minecraft:block.copper.break", 1.0F, 0.6F);
            CoppercaDisplays.playSound(world, blockPos, "minecraft:block.copper.break", 1.0F, 0.8F);
        }
        if (age > INTRO_SPLIT_TICK) { // orbs drop into their orbit
            data.angle += ORBIT_SPEED;
            double t = Math.min(1.0, (age - INTRO_SPLIT_TICK) / (double) INTRO_SETTLE_TICKS);
            for (int i = 0; i < 3; i++) {
                ArmorStandEntity stand = data.blocks[i];
                if (stand == null || stand.isRemoved() || data.settleStart[i] == null) {
                    continue;
                }
                double angle = data.angle + i * (2 * Math.PI / 3);
                Vec3d target = new Vec3d(feet.x + ORBIT_RADIUS * Math.cos(angle), feet.y, feet.z + ORBIT_RADIUS * Math.sin(angle));
                Vec3d pos = data.settleStart[i].lerp(target, CoppercaDisplays.easeOut(t));
                stand.setPosition(pos.x, pos.y, pos.z);
                Vec3d trail = getBlockCenter(stand);
                CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, trail.x, trail.y, trail.z, TRAIL_PARTICLE_COUNT, 0, 0, 0, 0.0);
            }
            if (t >= 1.0) {
                finishShieldIntro(world, copperca, data);
            }
        }
    }

    private static void finishShieldIntro(ServerWorld world, LivingEntity copperca, OrbitData data) {
        data.introAge = -1;
        for (ArmorStandEntity stand : data.blocks) {
            if (stand != null) {
                stand.removeCommandTag(INTRO_TAG);
            }
        }
        CoppercaDisplays.discard(world, data.beamOuter);
        CoppercaDisplays.discard(world, data.beamInner);
        data.beamOuter = null;
        data.beamInner = null;
        if (copperca instanceof MobEntity mob) {
            mob.setAiDisabled(false);
        }
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:block.beacon.deactivate", 1.0F, 0.9F);
    }

    // ---------- spinning orb attack ----------

    // Every 10s a copper orb rises over his head, spins faster for 5s and bursts into 10 shards (Slowness I 2s). Phase 3/4 bursts twice.
    private static void tickOrbAttack(ServerWorld world, LivingEntity copperca, OrbitData data, int bursts) {
        Vec3d chest = copperca.getPos().add(0, copperca.getHeight() * 0.6, 0);
        if (data.attackAge < 0) {
            if (++data.attackTimer < ATTACK_INTERVAL) {
                return;
            }
            data.attackTimer = 0;
            data.attackAge = 0;
            data.attackYaw = 0.0;
            data.attackBurstsLeft = bursts;
            data.attackOrb = CoppercaDisplays.summonItem(world, chest, Items.COPPER_BLOCK, ATTACK_TAG, ATTACK_ORB_SIZE);
            CoppercaDisplays.playSound(world, chest, "minecraft:block.copper.place", 1.0F, 0.8F);
            return;
        }
        data.attackAge++;
        double t = data.attackAge / (double) ATTACK_DURATION;
        // Rise above his head, then follow him.
        Vec3d overHead = copperca.getPos().add(0, copperca.getHeight() + 1.2, 0);
        Vec3d pos = chest.lerp(overHead, CoppercaDisplays.easeOut(Math.min(1.0, data.attackAge / (double) ATTACK_RISE_TICKS)));
        CoppercaDisplays.move(world, data.attackOrb, pos);
        if (data.attackAge % 2 == 0) { // spin faster and faster
            data.attackYaw += (ATTACK_SPIN_START + (ATTACK_SPIN_END - ATTACK_SPIN_START) * t * t) * 2;
            CoppercaDisplays.animateItem(world, data.attackOrb, ATTACK_ORB_SIZE, data.attackYaw, 2);
        }
        CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, pos.x, pos.y, pos.z, 1 + (int) (t * 4), 0.25, 0.25, 0.25, 0.05);
        if (data.attackAge % 10 == 0) {
            CoppercaDisplays.playSound(world, pos, "minecraft:block.copper_bulb.turn_on", 1.0F, (float) (0.6 + 1.4 * t));
        }
        if (data.attackAge < ATTACK_DURATION) {
            return;
        }
        CoppercaShards.burst(world, pos, ATTACK_SHARDS, 0.0, 0.2, true, copperca.getUuid());
        if (data.attackBurstsLeft > 1) { // another burst to come: keep spinning for a second
            data.attackBurstsLeft--;
            data.attackAge = ATTACK_DURATION - SECOND_BURST_DELAY;
            return;
        }
        CoppercaDisplays.discard(world, data.attackOrb);
        data.attackOrb = null;
        data.attackAge = -1;
    }

    // ---------- phase 4 ----------

    private static void enterPhaseFour(ServerWorld world, LivingEntity copperca) {
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:block.beacon.power_select", 2.0F, 0.5F);
        CoppercaDisplays.playSound(world, copperca.getPos(), "minecraft:item.mace.smash_ground_heavy", 2.0F, 0.6F);
        triggerShieldBreakBurst(world, copperca.getPos());
    }
}
