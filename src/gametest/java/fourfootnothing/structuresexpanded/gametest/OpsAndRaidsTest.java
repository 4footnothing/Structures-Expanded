package fourfootnothing.structuresexpanded.gametest;

import fourfootnothing.structuresexpanded.command.DebugCommand;
import fourfootnothing.structuresexpanded.command.DebugOverlay;
import fourfootnothing.structuresexpanded.scout.RevengeRaids;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.OperatorEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.TestContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;

import java.lang.reflect.Field;
import java.util.List;

// 14: a player deopped while debug is on loses the debug bars. 6: a revenge raid switched to peaceful ends in Defeat, no reward.
// Both change server-wide state (debug, difficulty), so they run in their own batch (test_environment/alone.json).
public class OpsAndRaidsTest {

    @GameTest(environment = "structuresexpanded-gametest:alone", maxTicks = 100)
    public void deoppedLosesDebugBars(TestContext context) throws ReflectiveOperationException {
        ServerWorld world = context.getWorld();
        MinecraftServer server = world.getServer();
        ServerPlayerEntity player = TestPlayers.join(world, "op", GameMode.SURVIVAL, context.getAbsolute(new Vec3d(1.5, 1, 1.5)));
        server.getPlayerManager().getOpList().add(new OperatorEntry(player.getGameProfile(), 4, false));
        server.getCommandManager().executeWithPrefix(server.getCommandSource().withSilent(), "structuresexpanded debug on");
        context.assertTrue(DebugCommand.isOn(), Text.literal("debug didn't turn on"));
        ServerBossBar bar = staticField(DebugOverlay.class, "BAR");
        context.waitAndRun(25, () -> {
            context.assertTrue(bar.getPlayers().contains(player), Text.literal("an op didn't get the debug bar (test setup wrong)"));
            server.getPlayerManager().removeFromOperators(player.getGameProfile());
        });
        context.waitAndRun(40, () -> { // the overlay updates every 10 ticks: half a second
            try {
                context.assertTrue(!bar.getPlayers().contains(player), Text.literal("a deopped player still has the debug bar"));
            } finally {
                server.getCommandManager().executeWithPrefix(server.getCommandSource().withSilent(), "structuresexpanded debug off");
                TestPlayers.quit(player);
            }
            context.complete();
        });
    }

    @GameTest(environment = "structuresexpanded-gametest:alone", maxTicks = 100)
    public void peacefulRaidIsDefeat(TestContext context) throws ReflectiveOperationException {
        ServerWorld world = context.getWorld();
        MinecraftServer server = world.getServer();
        Difficulty difficulty = world.getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);
        ServerPlayerEntity player = TestPlayers.join(world, "defender", GameMode.SURVIVAL, context.getAbsolute(new Vec3d(1.5, 1, 1.5)));
        context.assertTrue(RevengeRaids.start(world, context.getAbsolutePos(new net.minecraft.util.math.BlockPos(4, 1, 4)), RevengeRaids.Kind.ALEXNOSEDER),
                Text.literal("the raid didn't start"));
        List<?> raids = staticField(RevengeRaids.class, "RAIDS");
        Object raid = raids.getLast();
        Field barField = raid.getClass().getDeclaredField("bar");
        barField.setAccessible(true);
        ServerBossBar bar = (ServerBossBar) barField.get(raid);
        context.waitAndRun(5, () -> {
            context.assertTrue(bar.getPlayers().contains(player) && !bar.getName().getString().contains("Defeat"), Text.literal("the raid didn't show its bar (test setup wrong)"));
            server.setDifficulty(Difficulty.PEACEFUL, true);
        });
        context.waitAndRun(10, () -> {
            try {
                context.assertTrue(bar.getName().getString().endsWith(" - Defeat"), Text.literal("peaceful raid bar says '" + bar.getName().getString() + "'"));
                context.assertTrue(!player.hasStatusEffect(StatusEffects.HERO_OF_THE_VILLAGE), Text.literal("peaceful raid gave Hero of the Village"));
                var advancement = server.getAdvancementLoader().get(Identifier.of("structuresexpanded", "scout/defensive_win"));
                context.assertTrue(advancement != null && !player.getAdvancementTracker().getProgress(advancement).isDone(), Text.literal("peaceful raid granted Defensive Win"));
            } finally {
                server.setDifficulty(difficulty, true);
                TestPlayers.quit(player);
            }
            context.complete();
        });
    }

    @SuppressWarnings("unchecked")
    static <T> T staticField(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(null);
    }
}
