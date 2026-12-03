package fourfootnothing.structuresexpanded.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.List;

// /structuresexpanded bossphase <boss> <phase>: puts the nearest living boss of that kind within 45 blocks in that phase, for testing.
// Each boss goes through its own code, so it gets there as in a real fight: Copperca, a Pupil and The Illusioner going back restart their fight,
// the others just get the health that phase starts at (their attacks follow their health once a survival player fights them).
// Nether cage: the phases are its four piglins, the next fight starts from that one. Lancaster has no phases (1 heals him).
// Slime King: 1-4 are his guard's quarters, 5 kills the guard (the true king alone).
public class BossPhaseCommand {

    private interface Setter {
        boolean set(ServerWorld world, MobEntity boss, int phase);
    }

    private record Boss(String name, int phases, Setter setter, List<String> tags) {
    }

    private static final Setter HALVES = byHealth(0.5F), QUARTERS = byHealth(0.75F, 0.5F, 0.25F);

    private static final List<Boss> BOSSES = List.of(
            new Boss("copperca", 5, (world, boss, phase) -> {
                if (boss instanceof SkeletonEntity copperca) {
                    CoppercaOrbitEvents.setPhase(world, copperca, phase);
                }
                return boss instanceof SkeletonEntity;
            }, List.of(CoppercaOrbitEvents.COPPERCA_TAG)),
            new Boss("golem", 2, HALVES, List.of(GolemBoss.TAG)),
            new Boss("alexnoseder", 2, HALVES, List.of(IllagerCampBosses.ALEXNOSEDER_TAG)),
            new Boss("raverphalas", 2, HALVES, List.of(IllagerCampBosses.RAVERPHALAS_TAG)),
            new Boss("nether_cage", 4, (world, boss, phase) -> NetherCageBosses.startFrom(boss, phase - 1),
                    List.of(NetherCageBosses.PORKY_TAG, NetherCageBosses.PIGGY_TAG, NetherCageBosses.PIGSPEARE_TAG, NetherCageBosses.PIGTICUS_TAG)),
            new Boss("pupil", 3, (world, boss, phase) -> {
                PupilBoss.setPhase(boss, phase);
                return true;
            }, List.of(PupilBoss.TAG)),
            new Boss("lancaster", 1, byHealth(), List.of(LancasterBoss.TAG)),
            new Boss("illagossa", 4, QUARTERS, List.of(IllagossaBoss.TAG)),
            new Boss("illusioner", 5, (world, boss, phase) -> {
                IllusionerBoss.setPhase(boss, phase);
                return true;
            }, List.of(IllusionerBoss.TAG)),
            new Boss("withered", 3, byHealth(0.6F, 0.3F), List.of(WitheredBoss.TAG)),
            new Boss("mother_spider", 2, HALVES, List.of(MotherSpiderBoss.TAG)),
            new Boss("slime_king", 5, (world, boss, phase) -> {
                if (phase == 5) {
                    boss.kill(world);
                    return true;
                }
                return QUARTERS.set(world, boss, phase);
            }, List.of(SlimeKingBoss.GUARD_TAG)));

    // Phase 1 = full health, then each phase starts just under its fraction (the phase checks are > / <=).
    private static Setter byHealth(float... fractions) {
        return (world, boss, phase) -> {
            boss.setHealth(phase == 1 ? boss.getMaxHealth() : boss.getMaxHealth() * fractions[phase - 2] - 1);
            return true;
        };
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            LiteralArgumentBuilder<ServerCommandSource> command = CommandManager.literal("bossphase");
            for (Boss boss : BOSSES) {
                command.then(CommandManager.literal(boss.name()).then(CommandManager.argument("phase", IntegerArgumentType.integer(1, boss.phases()))
                        .executes(context -> set(context.getSource(), boss, IntegerArgumentType.getInteger(context, "phase")))));
            }
            dispatcher.register(CommandManager.literal(Structuresexpanded.MOD_ID).requires(source -> source.hasPermissionLevel(2)).then(command));
        });
    }

    private static int set(ServerCommandSource source, Boss boss, int phase) {
        Vec3d pos = source.getPosition();
        double size = StructureBosses.FIGHT_RANGE * 2; // further away his fight would reset anyway
        MobEntity nearest = source.getWorld().getEntitiesByClass(MobEntity.class, Box.of(pos, size, size, size),
                        mob -> mob.isAlive() && boss.tags().stream().anyMatch(mob.getCommandTags()::contains))
                .stream().min(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(pos))).orElse(null);
        if (nearest == null) {
            source.sendError(Text.literal("No " + boss.name() + " within " + (int) StructureBosses.FIGHT_RANGE + " blocks"));
            return 0;
        }
        if (!boss.setter().set(source.getWorld(), nearest, phase)) {
            source.sendError(Text.literal("That " + boss.name() + " can't change phase (not in its structure)"));
            return 0;
        }
        source.sendFeedback(() -> Text.literal(boss.name() + " set to phase " + phase + " of " + boss.phases()), true);
        return 1;
    }
}
