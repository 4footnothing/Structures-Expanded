package fourfootnothing.structuresexpanded.boss.illagossa;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameRules;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Illagossa (vindicator, tag illagossa) captains the illager airship. Stats + bar + totem shield: StructureBosses; loot: StructureBossDrops.
// Four phases by health (75 / 50 / 25%), each with its own attack timers: thrown TNT and TNT rain (IllagossaTnt), axes (IllagossaAxes),
// flying-in vindicators and vexes (IllagossaCrew), cannon broadsides (IllagossaCannons), healing scout airships (IllagossaScouts). The cannons also shoot anyone climbing up
// the ship's sides while she lives. On death the ship blows up (effects only), and she drops 50 levels of XP.
// Her fight (phase, timers, marked TNT drops, a broadside under way, her scouts) is kept on her (FIGHT), so it is saved with her (BossSaves).
public class IllagossaBoss {

    public static final String TAG = "illagossa";
    public static final String AIR_RIDERS_BANNER = """
            {"id":"minecraft:red_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:globe","color":"black"},\
            {"pattern":"minecraft:triangles_bottom","color":"black"},{"pattern":"minecraft:triangles_top","color":"black"}]}}""";
    public static final String LOCATOR = "illager_camp_locator";
    public static final RegistryKey<Structure> SHIP = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("illager_airship"));
    private static final String BANNERED_TAG = "illagossa_bannered";
    private static final int XP_50_LEVELS = 5345; // points from level 0 to 50
    private static final double TARGET_RANGE = 32;

    // Per phase (above 75%, 50%, 25%, below): ticks between attacks (0 = not in that phase) and how many.
    private static final int[] TNT = {160, 200, 0, 160}, TNT_COUNT = {1, 2, 0, 1};
    private static final int[] RAIN = {0, 0, 240, 240};
    private static final int[] AXES = {0, 160, 280, 0}, AXE_COUNT = {0, 1, 3, 0};
    private static final int[] SWEEP = {0, 0, 0, 100};
    private static final int[] HORN = {220, 340, 340, 300}, VINDICATORS = {2, 3, 4, 5};
    private static final int[] VEXES = {0, 0, 0, 200};
    private static final int VEX_COUNT = 2;
    private static final int[] CANNONS = {300, 260, 200, 140};

    record Ship(BlockBox box, List<IllagossaCannons.Cannon> cannons) {
    }

    private static final class Fight {
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT_STREAM.xmap(stream -> stream.toArray(), Arrays::stream).fieldOf("timers")
                        .forGetter(f -> new int[] {f.phase, f.tnt, f.rain, f.axes, f.sweep, f.lunge, f.horn, f.vexes, f.cannons, f.salvo}),
                IllagossaTnt.Drop.CODEC.listOf().fieldOf("drops").forGetter(f -> f.drops),
                IllagossaScouts.Scouting.CODEC.fieldOf("scouting").forGetter(f -> f.scouting)
        ).apply(instance, (timers, drops, scouting) -> {
            Fight f = new Fight(scouting);
            if (timers.length == 10) {
                f.phase = timers[0];
                f.tnt = timers[1];
                f.rain = timers[2];
                f.axes = timers[3];
                f.sweep = timers[4];
                f.lunge = timers[5];
                f.horn = timers[6];
                f.vexes = timers[7];
                f.cannons = timers[8];
                f.salvo = timers[9];
            }
            f.drops.addAll(drops);
            return f;
        }));

        int phase = -1;
        int tnt, rain, axes, sweep, lunge, horn, vexes, cannons;
        int salvo = -1; // a broadside under way: ticks since it began
        final List<IllagossaTnt.Drop> drops = new ArrayList<>();
        final IllagossaScouts.Scouting scouting;

        Fight(IllagossaScouts.Scouting scouting) {
            this.scouting = scouting;
        }

        Fight() {
            this(new IllagossaScouts.Scouting());
        }

        void start(int phase) { // each attack first comes halfway through its interval
            this.phase = phase;
            tnt = TNT[phase] / 2;
            rain = RAIN[phase] / 2;
            axes = AXES[phase] / 2;
            sweep = SWEEP[phase] / 2;
            horn = HORN[phase] / 2;
            vexes = VEXES[phase] / 2;
            cannons = CANNONS[phase] / 2;
        }
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("illagossa_fight"), Fight.CODEC);

    // Debug overlay: the running phase's attacks.
    public static String timers(MobEntity boss) {
        Fight fight = boss.getAttached(FIGHT);
        if (fight == null || fight.phase < 0) {
            return "";
        }
        int p = fight.phase;
        return BossTimers.of("tnt", BossTimers.when(TNT[p] > 0, fight.tnt), "tnt rain", BossTimers.when(RAIN[p] > 0, fight.rain), "axes", BossTimers.when(AXES[p] > 0, fight.axes),
                "sweep", BossTimers.when(SWEEP[p] > 0, fight.sweep), "horn", fight.horn, "vexes", BossTimers.when(VEXES[p] > 0, fight.vexes), "cannons", fight.cannons);
    }
    private static final Map<UUID, Ship> SHIPS = new HashMap<>(); // per Illagossa, found the first time she ticks

    public static boolean isIllagossa(MobEntity mob) {
        return mob.getCommandTags().contains(TAG);
    }

    public static void register() {
        IllagossaCrew.register();
        IllagossaScouts.register();
        IllagossaAxes.register();
        IllagossaCannons.register();
        IllagossaTnt.register();
        BossSaves.save(StructureBosses.ILLAGOSSA, IllagossaCrew::isMinion, boss -> {
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof MobEntity boss && isIllagossa(boss) && entity.getWorld() instanceof ServerWorld world) {
                onDeath(boss, world);
            }
        });
    }

    public static void clear() {
        SHIPS.clear();
        IllagossaCannons.clear();
        IllagossaCrew.clear();
        IllagossaScouts.clear();
    }

    // Walked away: her scouts go, the next fight starts over. Unloaded / dead (null): her fight stays saved on her.
    public static void end(UUID id, @Nullable MobEntity boss) {
        Fight fight = boss == null ? null : boss.getAttached(FIGHT);
        IllagossaScouts.end(id, boss, fight == null ? null : fight.scouting);
        if (fight != null) {
            boss.removeAttached(FIGHT);
        }
        if (boss == null) {
            SHIPS.remove(id);
        }
    }

    public static void tickWorld(ServerWorld world) {
        IllagossaCannons.tickWorld(world);
        IllagossaCrew.tickWorld(world);
        IllagossaScouts.tickWorld(world);
    }

    // Her ship (outline + cannons), worked out once.
    static Ship ship(MobEntity boss, ServerWorld world) {
        return SHIPS.computeIfAbsent(boss.getUuid(), id -> {
            BlockBox box = shipBox(world, boss.getBlockPos());
            return new Ship(box, IllagossaCannons.find(world, box));
        });
    }

    // The airship's outline around pos; a /place'd ship isn't saved as a structure, so then a box the ship's size around pos.
    static BlockBox shipBox(ServerWorld world, BlockPos pos) {
        BlockBox box = BossArenas.structureBox(world, pos, SHIP);
        return box != null ? box : new BlockBox(pos.getX() - 72, pos.getY() - 12, pos.getZ() - 72, pos.getX() + 72, pos.getY() + 20, pos.getZ() + 72);
    }

    // Middle of the top deck: template (30, 11, 18) of the back (start) piece = its centre + 7 toward the front piece. Null for a /place'd ship.
    static @Nullable BlockPos deckMiddle(ServerWorld world, BlockPos pos) {
        StructureStart start = world.getStructureAccessor().getStructureContaining(pos, entry -> entry.matchesKey(SHIP));
        if (!start.hasChildren()) {
            return null;
        }
        BlockBox back = start.getChildren().getFirst().getBoundingBox();
        BlockPos centre = back.getCenter(), ship = shipBox(world, pos).getCenter();
        Direction forward = Direction.getFacing(ship.getX() - centre.getX(), 0, ship.getZ() - centre.getZ());
        return centre.offset(forward, 7).withY(back.getMinY() + 11);
    }

    // 1-4: the music for her current phase.
    public static int music(MobEntity boss) {
        return CoppercaMusicPayload.ILLAGOSSA_1 + phase(boss);
    }

    public static int phase(MobEntity boss) {
        float health = boss.getHealth() / boss.getMaxHealth();
        return health > 0.75F ? 0 : health > 0.5F ? 1 : health > 0.25F ? 2 : 3;
    }

    // Every tick from StructureBosses while she's loaded, paused fight too: her airship's lock.
    public static void guard(MobEntity boss, ServerWorld world) {
        BossArenas.guard(boss, world, ship(boss, world)::box, true); // players may build up to the ship until she fights them
    }

    // Every tick from StructureBosses while she's loaded.
    public static void tick(MobEntity boss, ServerWorld world, boolean engaged) {
        if (boss.addCommandTag(BANNERED_TAG)) {
            wearBanner(boss, world);
        }
        Ship ship = ship(boss, world);
        IllagossaCannons.defend(boss, world, ship);
        Fight fight = boss.getAttached(FIGHT);
        if (fight != null) {
            IllagossaTnt.tickDrops(boss, world, fight.drops);
            fight.salvo = IllagossaCannons.tickSalvo(world, ship.cannons(), fight.salvo);
        }
        if (!engaged) {
            return;
        }
        if (fight == null) {
            fight = new Fight();
            boss.setAttached(FIGHT, fight);
        }
        int phase = phase(boss);
        if (phase != fight.phase) {
            if (fight.phase >= 0) {
                rally(boss, world);
            }
            fight.start(phase);
        }
        ServerPlayerEntity target = target(boss, world);
        if (TNT[phase] > 0 && --fight.tnt <= 0 && target != null) {
            IllagossaTnt.throwTnt(boss, world, target, TNT_COUNT[phase]);
            fight.tnt = TNT[phase];
        }
        if (RAIN[phase] > 0 && --fight.rain <= 0) {
            IllagossaTnt.rain(boss, world, phase == 3, fight.drops);
            fight.rain = RAIN[phase];
        }
        if (AXES[phase] > 0 && --fight.axes <= 0 && target != null) {
            IllagossaAxes.throwAxes(boss, world, target, AXE_COUNT[phase]);
            fight.axes = AXES[phase];
        }
        if (SWEEP[phase] > 0 && --fight.sweep <= 0 && target != null) {
            fight.lunge = IllagossaAxes.sweep(boss, world, target) ? 0 : IllagossaAxes.LUNGE_TICKS;
            fight.sweep = SWEEP[phase];
        }
        if (fight.lunge > 0 && --fight.lunge == 0) {
            IllagossaAxes.spin(boss, world); // landed from her lunge
        }
        if (--fight.horn <= 0) {
            // no new ones until the last call's are all dead: look again in half an interval
            fight.horn = IllagossaCrew.callVindicators(boss, world, ship, VINDICATORS[phase]) ? HORN[phase] : HORN[phase] / 2;
        }
        if (VEXES[phase] > 0 && --fight.vexes <= 0) {
            IllagossaCrew.summonVexes(boss, world, VEX_COUNT);
            fight.vexes = VEXES[phase];
        }
        if (--fight.cannons <= 0) {
            fight.salvo = 0;
            fight.cannons = CANNONS[phase];
        }
        IllagossaScouts.tick(boss, world, ship, phase, fight.scouting);
    }

    @Nullable
    private static ServerPlayerEntity target(MobEntity boss, ServerWorld world) {
        return boss.getTarget() instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player) && player.squaredDistanceTo(boss) <= TARGET_RANGE * TARGET_RANGE
                ? player : StructureBosses.nearestFighter(world, boss.getPos(), TARGET_RANGE);
    }

    // A new phase: raid horn and a battle cry.
    private static void rally(MobEntity boss, ServerWorld world) {
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:event.raid.horn", 4F, 1F);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.vindicator.celebrate", 2F, 0.8F);
        CoppercaDisplays.particle(world, ParticleTypes.ANGRY_VILLAGER, boss.getX(), boss.getBodyY(1.1), boss.getZ(), 8, 0.5, 0.3, 0.5, 0);
    }

    // The Air Riders banner on her head (never dropped).
    static void wearBanner(MobEntity mob, ServerWorld world) {
        ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), JsonParser.parseString(AIR_RIDERS_BANNER))
                .resultOrPartial(error -> Structuresexpanded.LOGGER.error("Bad Air Riders banner: {}", error))
                .ifPresent(banner -> {
                    mob.equipStack(EquipmentSlot.HEAD, banner);
                    mob.setEquipmentDropChance(EquipmentSlot.HEAD, 0F);
                });
    }

    // The ship blows up around her (effects only) and 50 levels of XP spill out.
    private static void onDeath(MobEntity boss, ServerWorld world) {
        Ship ship = SHIPS.remove(boss.getUuid());
        if (ship == null) {
            BlockBox box = shipBox(world, boss.getBlockPos());
            ship = new Ship(box, IllagossaCannons.find(world, box));
        }
        IllagossaCannons.explodeShip(world, ship);
        Fight fight = boss.getAttached(FIGHT);
        IllagossaScouts.onDeath(boss, fight == null ? null : fight.scouting);
        if (world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)) {
            ExperienceOrbEntity.spawn(world, boss.getPos(), XP_50_LEVELS);
        }
    }
}
