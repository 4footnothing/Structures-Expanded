package fourfootnothing.structuresexpanded.scout;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.world.VillagerCompoundVillage;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.PatrolEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import static fourfootnothing.structuresexpanded.scout.ScoutParties.ILLUSIONER_BANNER;
import static fourfootnothing.structuresexpanded.scout.ScoutParties.SKULL_BANNER;
import static fourfootnothing.structuresexpanded.scout.ScoutParties.STRIPED_BANNER;

// Revenge raids, started by Alexnoseder's / Illusioner's Revenge (RevengeEffect) like Bad Omen starts a raid: five stages
// that spawn ~32 blocks out and march on the village, a boss bar with the wave's health, a horn per wave, 15s between waves.
// Win: Hero of the Village + scout/defensive_win or scout/blocking_the_eyes. Lost: nobody within 96 blocks for 2 minutes, or peaceful. A raid's mobs share one scout group, so they
// (and their wolves and strays) never fight each other.
public class RevengeRaids {

    private static final int WAVE_DELAY = 300;     // ticks before each stage (vanilla's pre-raid countdown)
    private static final int GIVE_UP = 2400;       // nobody near this long: the raid is lost
    private static final int END_SHOW = 100;       // the Victory / Defeat bar stays this long
    private static final int RETARGET_INTERVAL = 100;
    private static final double RANGE = 96;        // bar range, and "somebody is here"
    private static final int SPAWN_DISTANCE = 32;
    private static final int HERO_TICKS = 48000;

    // One line of a stage: count of that mob, its banner, HP and damage multipliers, whether it rides a ravager and whether
    // it holds 4 wolves. Evokers always summon strays and drop no totem (ScoutEvoker).
    private record Unit(int count, EntityType<? extends PatrolEntity> type, @Nullable String banner, double health, double damage,
                        boolean ravager, boolean wolves) {
    }

    private static Unit plain(int count, EntityType<? extends PatrolEntity> type) {
        return new Unit(count, type, null, 1, 1, false, false);
    }

    private static Unit striped(int count, EntityType<? extends PatrolEntity> type) { // 1.5x HP, 1.5x damage
        return new Unit(count, type, STRIPED_BANNER, 1.5, 1.5, false, false);
    }

    private static Unit skull(int count, EntityType<? extends PatrolEntity> type, boolean ravager) { // 2x HP, 2x damage
        return new Unit(count, type, SKULL_BANNER, 2, 2, ravager, false);
    }

    private static Unit blue(int count, EntityType<? extends PatrolEntity> type, boolean ravager) { // 2x HP, 1.5x damage
        return new Unit(count, type, ILLUSIONER_BANNER, 2, 1.5, ravager, false);
    }

    private static Unit handlers(int count) {
        return new Unit(count, EntityType.VINDICATOR, null, 1, 1, false, true);
    }

    public enum Kind {
        ALEXNOSEDER("Alexnoseder's Revenge", BossBar.Color.RED, List.of(
                List.of(plain(8, EntityType.PILLAGER), striped(2, EntityType.VINDICATOR)),
                List.of(plain(12, EntityType.PILLAGER), striped(3, EntityType.VINDICATOR)),
                List.of(striped(2, EntityType.PILLAGER), skull(1, EntityType.PILLAGER, true), plain(8, EntityType.PILLAGER)),
                List.of(skull(1, EntityType.PILLAGER, true), striped(3, EntityType.VINDICATOR), plain(12, EntityType.PILLAGER)),
                List.of(skull(2, EntityType.PILLAGER, true), striped(2, EntityType.VINDICATOR), striped(2, EntityType.PILLAGER),
                        plain(14, EntityType.PILLAGER), plain(2, EntityType.VINDICATOR))), // only pillagers ride ravagers
                "scout/defensive_win"),
        ILLUSIONER("Illusioner's Revenge", BossBar.Color.BLUE, List.of(
                List.of(blue(1, EntityType.EVOKER, false), plain(4, EntityType.PILLAGER)),
                List.of(blue(1, EntityType.EVOKER, false), plain(8, EntityType.PILLAGER)),
                List.of(blue(1, EntityType.EVOKER, false), handlers(1), plain(8, EntityType.PILLAGER)),
                List.of(blue(1, EntityType.PILLAGER, true), blue(1, EntityType.EVOKER, false), plain(4, EntityType.PILLAGER)),
                List.of(blue(1, EntityType.PILLAGER, true), blue(2, EntityType.EVOKER, false), handlers(2), plain(4, EntityType.PILLAGER))),
                "scout/blocking_the_eyes");

        private final String title;
        private final BossBar.Color colour;
        private final List<List<Unit>> stages;
        private final String advancement; // granted for winning

        Kind(String title, BossBar.Color colour, List<List<Unit>> stages, String advancement) {
            this.title = title;
            this.colour = colour;
            this.stages = stages;
            this.advancement = advancement;
        }
    }

    // shortcut: raids live in memory only, a restart ends them (their mobs stay as ordinary illagers); persist if that matters.
    private static final class Raid {
        final ServerWorld world;
        final BlockPos centre;
        final Kind kind;
        final String group;
        final ServerBossBar bar;
        final List<UUID> wave = new ArrayList<>(); // this stage's mobs (not their wolves or strays)
        float waveHealth;
        int stage = 0;
        int countdown = WAVE_DELAY;
        int away = 0;
        int ending = -1; // ticks left showing Victory / Defeat

        Raid(ServerWorld world, BlockPos centre, Kind kind) {
            this.world = world;
            this.centre = centre;
            this.kind = kind;
            this.group = ScoutParties.newGroup(world);
            this.bar = new ServerBossBar(Text.literal(kind.title), kind.colour, BossBar.Style.NOTCHED_10);
        }
    }

    public static final String ALEXNOSEDER_FACTION = "faction_alexnoseder", ILLUSIONER_FACTION = "faction_illusioner";
    private static final List<Raid> RAIDS = new ArrayList<>();

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RevengeRaids::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            RAIDS.forEach(raid -> raid.bar.clearPlayers());
            RAIDS.clear();
        });
    }

    // From the effect: a raid here unless one is already on nearby (then the effect stays).
    public static boolean start(ServerWorld world, BlockPos pos, Kind kind) {
        for (Raid raid : RAIDS) {
            if (raid.world == world && raid.centre.isWithinDistance(pos, RANGE)) {
                return false;
            }
        }
        RAIDS.add(new Raid(world, pos, kind));
        return true;
    }

    private static void tick(MinecraftServer server) {
        int ticks = server.getTicks();
        Iterator<Raid> it = RAIDS.iterator();
        while (it.hasNext()) {
            Raid raid = it.next();
            if (raid.ending >= 0) {
                if (--raid.ending < 0) {
                    raid.bar.clearPlayers();
                    it.remove();
                }
                continue;
            }
            showBar(raid);
            raid.away = raid.bar.getPlayers().isEmpty() ? raid.away + 1 : 0;
            if (raid.away > GIVE_UP || raid.world.getDifficulty() == Difficulty.PEACEFUL) { // peaceful removes every wave at once: no free win
                end(raid, false);
                continue;
            }
            if (raid.countdown > 0) {
                raid.bar.setPercent(1 - raid.countdown / (float) WAVE_DELAY);
                if (--raid.countdown == 0) {
                    spawnStage(raid);
                }
                continue;
            }
            float health = 0;
            List<PatrolEntity> alive = new ArrayList<>();
            for (UUID id : raid.wave) {
                if (raid.world.getEntity(id) instanceof PatrolEntity mob && mob.isAlive()) {
                    alive.add(mob);
                    health += mob.getHealth();
                }
            }
            if (alive.isEmpty()) {
                if (raid.stage >= raid.kind.stages.size()) {
                    end(raid, true);
                } else {
                    raid.countdown = WAVE_DELAY;
                    raid.bar.setName(Text.literal(raid.kind.title));
                }
                continue;
            }
            raid.bar.setPercent(Math.clamp(health / raid.waveHealth, 0F, 1F));
            if (ticks % RETARGET_INTERVAL == 0) {
                for (PatrolEntity mob : alive) {
                    mob.setPatrolTarget(raid.centre); // patrol AI wanders off once at its target: keep them on the village
                }
            }
        }
    }

    private static void spawnStage(Raid raid) {
        ServerWorld world = raid.world;
        raid.wave.clear();
        raid.waveHealth = 0;
        BlockPos at = spawnSpot(world, raid.centre);
        boolean leader = true;
        for (Unit unit : raid.kind.stages.get(raid.stage)) {
            for (int i = 0; i < unit.count(); i++) {
                BlockPos pos = ScoutParties.spot(world, at);
                PatrolEntity ravager = unit.ravager() ? ScoutParties.illager(world, EntityType.RAVAGER, pos, 1, 1, null, raid.group) : null;
                PatrolEntity mob = ScoutParties.illager(world, unit.type(), pos, unit.health(), unit.damage(), unit.banner(), raid.group);
                if (mob == null) {
                    continue;
                }
                if (unit.type() == EntityType.EVOKER) {
                    mob.addCommandTag(ScoutEvoker.TAG); // strays instead of vexes, no totem
                }
                if (unit.wolves()) {
                    ScoutParties.leashWolves(world, mob, raid.group);
                }
                if (ravager != null) {
                    mob.startRiding(ravager, true);
                    join(raid, ravager);
                }
                if (leader && mob.canLead()) {
                    mob.setPatrolLeader(true);
                    leader = false;
                }
                join(raid, mob);
            }
        }
        raid.stage++;
        raid.bar.setName(Text.literal(raid.kind.title + " - Wave " + raid.stage + "/" + raid.kind.stages.size()));
        for (ServerPlayerEntity player : raid.bar.getPlayers()) {
            CoppercaDisplays.playSound(world, player.getPos(), "minecraft:event.raid.horn", 4F, 1F);
        }
    }

    private static void join(Raid raid, PatrolEntity mob) {
        mob.setPatrolTarget(raid.centre);
        mob.addCommandTag(raid.kind == Kind.ILLUSIONER ? ILLUSIONER_FACTION : ALEXNOSEDER_FACTION); // for The Blues / The Reds
        raid.wave.add(mob.getUuid());
        raid.waveHealth += mob.getMaxHealth();
    }

    // Open ground ~32 blocks from the village centre (closer if those chunks aren't loaded).
    private static BlockPos spawnSpot(ServerWorld world, BlockPos centre) {
        Random random = world.getRandom();
        for (int distance = SPAWN_DISTANCE; distance >= 8; distance -= 8) {
            for (int attempt = 0; attempt < 10; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                BlockPos spot = ScoutParties.surface(world, centre.getX() + (int) (Math.cos(angle) * distance), centre.getZ() + (int) (Math.sin(angle) * distance));
                if (spot != null) {
                    return spot;
                }
            }
        }
        return centre;
    }

    private static void showBar(Raid raid) {
        for (ServerPlayerEntity player : List.copyOf(raid.bar.getPlayers())) {
            if (player.getWorld() != raid.world || player.isRemoved()) {
                raid.bar.removePlayer(player); // changed dimension, or respawned / left (first, so its remove can't undo the new player's add)
            }
        }
        for (ServerPlayerEntity player : raid.world.getPlayers()) {
            if (!player.isSpectator() && player.getBlockPos().isWithinDistance(raid.centre, RANGE)) {
                raid.bar.addPlayer(player); // no-op if already shown
            } else {
                raid.bar.removePlayer(player);
            }
        }
    }

    private static void end(Raid raid, boolean won) {
        raid.ending = END_SHOW;
        raid.bar.setName(Text.literal(raid.kind.title + (won ? " - Victory" : " - Defeat")));
        raid.bar.setPercent(won ? 1 : 0);
        if (won) {
            for (ServerPlayerEntity player : raid.bar.getPlayers()) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.HERO_OF_THE_VILLAGE, HERO_TICKS, 0, false, false, true));
                ProgressAdvancements.grant(player, raid.kind.advancement, "defeated");
                if (VillagerCompoundVillage.contains(raid.world, raid.centre)) {
                    VillagerCompoundVillage.defended(player);
                }
            }
        }
    }
}
