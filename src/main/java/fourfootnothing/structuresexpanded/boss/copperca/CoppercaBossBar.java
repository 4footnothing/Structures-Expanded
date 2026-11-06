package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// One boss bar per Copperca for the players within 45 blocks, filled by his real max health (player scaling included).
// Replaces the single bossbar command bar, which two loaded temples fought over.
final class CoppercaBossBar {

    private static final double RANGE = 45;
    private record Bar(ServerWorld world, ServerBossBar bar) {
    }

    private static final Map<UUID, Bar> BARS = new HashMap<>();

    // Every tick per world with that world's Coppercas.
    static void update(ServerWorld world, List<? extends SkeletonEntity> coppercas) {
        Set<UUID> alive = new HashSet<>();
        for (SkeletonEntity copperca : coppercas) {
            alive.add(copperca.getUuid());
            ServerBossBar bar = BARS.computeIfAbsent(copperca.getUuid(), id -> new Bar(world,
                    new ServerBossBar(Text.literal("Copperca").formatted(Formatting.DARK_AQUA, Formatting.BOLD), BossBar.Color.BLUE, BossBar.Style.PROGRESS))).bar();
            bar.setPercent(Math.clamp(copperca.getHealth() / copperca.getMaxHealth(), 0F, 1F));
            for (ServerPlayerEntity player : List.copyOf(bar.getPlayers())) {
                if (player.getWorld() != world || player.isRemoved()) {
                    bar.removePlayer(player); // changed dimension, or respawned / left (first, so its remove can't undo the new player's add)
                }
            }
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (copperca.isAlive() && player.squaredDistanceTo(copperca) <= RANGE * RANGE) {
                    bar.addPlayer(player); // no-op if already shown
                } else {
                    bar.removePlayer(player);
                }
            }
        }
        BARS.entrySet().removeIf(entry -> {
            boolean gone = entry.getValue().world() == world && !alive.contains(entry.getKey()); // died or unloaded
            if (gone) {
                entry.getValue().bar().clearPlayers();
            }
            return gone;
        });
    }

    static void clear() {
        BARS.values().forEach(bar -> bar.bar().clearPlayers());
        BARS.clear();
    }
}
