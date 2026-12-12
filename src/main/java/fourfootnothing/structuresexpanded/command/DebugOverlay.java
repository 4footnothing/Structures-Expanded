package fourfootnothing.structuresexpanded.command;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.structure.StructureStart;
import net.minecraft.world.gen.structure.Structure;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

// Debug mode's live numbers for ops: a bar on top with server tick time (last 5 s, the bar fills towards a full 50 ms tick) and the chunks
// generated since debug went on; a second bar with the op's world: entities (and how many are mobs), our effect displays in use and
// orphaned ones (a leak shows as a number that keeps climbing), loaded chunks; over the hotbar the structure of ours they're in, the
// nearest bosses' phase, HP, state (fighting, AI off, target) and the damage they took (counted with debug off too; from 0 again when a boss fight starts and in each other structure of ours); a third
// bar, only near a boss, with the seconds to each of its next attacks.
public class DebugOverlay {

    private static final int INTERVAL = 10;
    private static final double FIGHT_RANGE = 128;
    private static final double BOSS_RANGE = 64;
    private static final int BOSSES_SHOWN = 2; // the illager camp's pair
    private static final double NANOS_PER_MS = 1_000_000.0;
    private static final float MS_PER_TICK = 50;
    private static final ServerBossBar BAR = new ServerBossBar(Text.empty(), BossBar.Color.WHITE, BossBar.Style.PROGRESS);
    private static final Map<UUID, ServerBossBar> WORLD_BARS = new ConcurrentHashMap<>(); // per op: their own world's numbers
    private static final Map<UUID, ServerBossBar> TIMER_BARS = new ConcurrentHashMap<>(); // per op: the nearest bosses' attack countdowns

    // shortcut: keyed by chunk alone, so the same chunk generating in two dimensions at once adds up, split by dimension if that ever matters
    private static final Map<Long, Long> GENERATING = new ConcurrentHashMap<>();
    private static final AtomicLong CHUNKS = new AtomicLong(), TOTAL = new AtomicLong(), SLOWEST = new AtomicLong();
    private static final Map<UUID, Float> TAKEN = new ConcurrentHashMap<>(); // damage each player took since their boss fight began or they entered another of our structures (counted with debug off too)
    private static final Map<UUID, Where> LAST = new ConcurrentHashMap<>();  // the structure of ours each player was last in

    private record Where(ChunkPos start, Structure structure) {
    }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(DebugOverlay::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity instanceof ServerPlayerEntity player && damage > 0) {
                TAKEN.merge(player.getUuid(), damage, Float::sum);
            }
        });
    }

    // A boss fight starts (BossScaling): the players round it count their damage from 0, debug on or not.
    public static void fightStarted(LivingEntity boss) {
        if (boss.getWorld() instanceof ServerWorld world) {
            world.getPlayers(player -> player.squaredDistanceTo(boss) <= FIGHT_RANGE * FIGHT_RANGE).forEach(player -> TAKEN.remove(player.getUuid()));
        }
    }

    // damage: the damage counts too (the server stopping; turning debug on or off keeps them).
    static void reset(boolean damage) {
        BAR.clearPlayers();
        WORLD_BARS.values().forEach(ServerBossBar::clearPlayers);
        WORLD_BARS.clear();
        TIMER_BARS.values().forEach(ServerBossBar::clearPlayers);
        TIMER_BARS.clear();
        GENERATING.clear();
        CHUNKS.set(0);
        TOTAL.set(0);
        SLOWEST.set(0);
        if (damage) {
            TAKEN.clear();
        }
        LAST.clear();
    }

    // A generation step ended (ChunkGenerationStepMixin). A chunk's time is its steps added up, each from being started to done, so it
    // includes time queued behind other chunks.
    public static void step(ChunkPos pos, long nanos, boolean last) {
        long total = GENERATING.merge(pos.toLong(), nanos, Long::sum);
        if (last) {
            GENERATING.remove(pos.toLong());
            CHUNKS.incrementAndGet();
            TOTAL.addAndGet(total);
            SLOWEST.accumulateAndGet(total, Math::max);
        }
    }

    private static void tick(MinecraftServer server) {
        if (!DebugCommand.isOn() || server.getTicks() % INTERVAL != 0) {
            return;
        }
        BAR.setName(Text.literal(stats(server)));
        BAR.setPercent(Math.min(server.getAverageNanosPerTick() / (float) NANOS_PER_MS / MS_PER_TICK, 1F));
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (player.hasPermissionLevel(2)) {
                BAR.addPlayer(player);
                ServerBossBar world = WORLD_BARS.computeIfAbsent(player.getUuid(), id -> new ServerBossBar(Text.empty(), BossBar.Color.YELLOW, BossBar.Style.NOTCHED_10));
                world.addPlayer(player);
                world.setName(Text.literal(worldStats(player.getWorld())));
                world.setPercent(0);
                StructureStart start = structureStart(player);
                Where before = start == null ? null : LAST.put(player.getUuid(), new Where(start.getPos(), start.getStructure()));
                if (before != null && !before.equals(LAST.get(player.getUuid()))) {
                    TAKEN.remove(player.getUuid()); // a different structure (same kind or not): its damage counts from 0
                }
                List<LivingEntity> near = bosses(player);
                String timers = near.stream().map(boss -> new String[]{boss.getDisplayName().getString(), timers(boss)}).filter(pair -> !pair[1].isEmpty())
                        .map(pair -> pair[0] + ": " + pair[1]).collect(Collectors.joining(" | "));
                ServerBossBar timerBar = TIMER_BARS.computeIfAbsent(player.getUuid(), id -> new ServerBossBar(Text.empty(), BossBar.Color.RED, BossBar.Style.PROGRESS));
                timerBar.setName(Text.literal(timers));
                timerBar.setPercent(0);
                if (timers.isEmpty()) {
                    timerBar.removePlayer(player);
                } else {
                    timerBar.addPlayer(player);
                }
                String bosses = near.stream().map(DebugOverlay::describe).collect(Collectors.joining(" | ")), structure = start == null ? "" : "In " + player.getWorld().getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getId(start.getStructure()).getPath();
                float taken = TAKEN.getOrDefault(player.getUuid(), 0F);
                String damage = String.format(Locale.ROOT, "Damage taken %.1f (%.1f hearts)", taken, taken / 2);
                player.sendMessage(Text.literal(Stream.of(structure, bosses, damage).filter(part -> !part.isEmpty()).collect(Collectors.joining(" | "))).formatted(Formatting.GRAY), true);
            } else { // deopped while debug is on: the ops' bars go
                BAR.removePlayer(player);
                Stream.of(WORLD_BARS.remove(player.getUuid()), TIMER_BARS.remove(player.getUuid())).filter(Objects::nonNull).forEach(ServerBossBar::clearPlayers);
            }
        }
    }

    private static String stats(MinecraftServer server) {
        long chunks = CHUNKS.get();
        return String.format(Locale.ROOT, "tick %.1f ms, peak %.1f | %d chunks, avg %.0f ms, slowest %.0f", server.getAverageNanosPerTick() / NANOS_PER_MS,
                LongStream.of(server.getTickTimes()).max().orElse(0) / NANOS_PER_MS, chunks, chunks == 0 ? 0 : TOTAL.get() / NANOS_PER_MS / chunks, SLOWEST.get() / NANOS_PER_MS);
    }

    private static String worldStats(ServerWorld world) {
        int entities = 0, mobs = 0;
        for (Entity entity : world.iterateEntities()) {
            entities++;
            mobs += entity instanceof MobEntity ? 1 : 0;
        }
        int[] displays = CoppercaDisplays.displayCounts(world);
        return String.format(Locale.ROOT, "%s %d entities (%d mobs) | fx %d, orphans %d | %d chunks",
                world.getRegistryKey().getValue().getPath(), entities, mobs, displays[0], displays[1], world.getChunkManager().getLoadedChunkCount());
    }

    // Our structure they're standing in, null if none.
    private static StructureStart structureStart(ServerPlayerEntity player) {
        StructureStart start = player.getWorld().getStructureAccessor().getStructureContaining(player.getBlockPos(),
                entry -> entry.getKey().map(key -> key.getValue().getNamespace().equals(Structuresexpanded.MOD_ID)).orElse(false));
        return start == null || !start.hasChildren() ? null : start;
    }

    private static List<LivingEntity> bosses(ServerPlayerEntity player) {
        return player.getWorld().getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(BOSS_RANGE), DebugOverlay::isBoss).stream()
                .sorted(Comparator.comparingDouble(boss -> boss.squaredDistanceTo((Entity) player))).limit(BOSSES_SHOWN).toList();
    }

    private static boolean isBoss(LivingEntity entity) {
        return entity.isAlive() && (CoppercaOrbitEvents.isCopperca(entity) || StructureBosses.isStructureBoss(entity));
    }

    private static String describe(LivingEntity boss) {
        int phase = phase(boss);
        String state = boss instanceof MobEntity mob ? (StructureBosses.isEngaged(mob) ? " fighting" : "") + (mob.isAiDisabled() ? " AI off" : "")
                + (mob.getTarget() == null ? "" : " -> " + mob.getTarget().getName().getString()) : "";
        return String.format(Locale.ROOT, "%s%s %.1f/%.0f HP%s", boss.getDisplayName().getString(), phase < 0 ? "" : " phase " + phase, boss.getHealth(), boss.getMaxHealth(), state);
    }

    // Time to each of its next attacks.
    private static String timers(LivingEntity boss) {
        if (CoppercaOrbitEvents.isCopperca(boss)) {
            return CoppercaOrbitEvents.timers(boss);
        }
        if (!(boss instanceof MobEntity mob)) {
            return "";
        }
        StructureBosses.Spec spec = StructureBosses.spec(mob);
        if (PupilBoss.isPupil(mob)) {
            return PupilBoss.timers(mob);
        }
        if (IllusionerBoss.isIllusioner(mob)) {
            return IllusionerBoss.timers(mob);
        }
        if (IllagossaBoss.isIllagossa(mob)) {
            return IllagossaBoss.timers(mob);
        }
        if (WitheredBoss.isWithered(mob)) {
            return WitheredBoss.timers(mob);
        }
        if (MotherSpiderBoss.isMother(mob)) {
            return MotherSpiderBoss.timers(mob);
        }
        if (SlimeKingBoss.isGuard(mob) || SlimeKingBoss.isKing(mob)) {
            return SlimeKingBoss.timers(mob);
        }
        if (NetherCageBosses.isPiglin(spec)) {
            return NetherCageBosses.timers(mob);
        }
        return spec == StructureBosses.GOLEM ? GolemBoss.timers(mob) : spec == StructureBosses.ALEXNOSEDER ? AlexnosederBoss.timers(mob)
                : spec == StructureBosses.RAVERPHALAS ? RaverphalasRoar.timers(mob) : "";
    }

    // -1: no phases. 0: the Pupil / The Illusioner before its fight.
    private static int phase(LivingEntity boss) {
        if (CoppercaOrbitEvents.isCopperca(boss)) {
            return CoppercaOrbitEvents.phase(boss);
        }
        if (!(boss instanceof MobEntity mob)) {
            return -1;
        }
        if (PupilBoss.isPupil(mob)) {
            return PupilBoss.phase(mob);
        }
        if (IllusionerBoss.isIllusioner(mob)) {
            return IllusionerBoss.phase(mob);
        }
        if (IllagossaBoss.isIllagossa(mob)) {
            return IllagossaBoss.phase(mob) + 1;
        }
        if (WitheredBoss.isWithered(mob)) {
            return WitheredBoss.phase(mob);
        }
        if (SlimeKingBoss.phase(mob) > 0) {
            return SlimeKingBoss.phase(mob);
        }
        StructureBosses.Spec spec = StructureBosses.spec(mob);
        boolean halfway = spec == StructureBosses.GOLEM || spec == StructureBosses.ALEXNOSEDER || spec == StructureBosses.RAVERPHALAS || spec == StructureBosses.MOTHER_SPIDER;
        return !halfway ? -1 : StructureBosses.isHalfHealth(mob) ? 2 : 1;
    }
}
