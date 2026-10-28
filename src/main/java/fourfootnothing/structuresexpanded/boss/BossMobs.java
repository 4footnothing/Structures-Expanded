package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

// Any mob with the "boss" tag (e.g. /summon iron_golem ~ ~ ~ {CustomName:{text:"Golem",color:"gold"},Tags:["boss"]}):
// a boss bar named after it in its name's colour (players within 45 blocks), never despawns,
// and gets Copperca's immunities (LivingEntityMixin). Copperca keeps his own bar.
public class BossMobs {

    public static final String TAG = "boss";
    private static final double BAR_RANGE = 45;   // same as Copperca's boss bar
    private static final int RESCAN_INTERVAL = 40; // also catch bosses tagged after they loaded (/tag add)

    // Boss bar colours, matched to the nearest of these name colours (the 16 text colours).
    private static final int[] NAME_COLOURS = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static final BossBar.Color[] BAR_COLOURS = {BossBar.Color.WHITE, BossBar.Color.BLUE, BossBar.Color.GREEN, BossBar.Color.BLUE,
            BossBar.Color.RED, BossBar.Color.PURPLE, BossBar.Color.YELLOW, BossBar.Color.WHITE,
            BossBar.Color.WHITE, BossBar.Color.BLUE, BossBar.Color.GREEN, BossBar.Color.BLUE,
            BossBar.Color.RED, BossBar.Color.PINK, BossBar.Color.YELLOW, BossBar.Color.WHITE};

    private record Tracked(ServerWorld world, ServerBossBar bar) {
    }

    private static final Map<UUID, Tracked> BOSSES = new HashMap<>();

    // A boss (not Copperca or a structure boss, who have their own bars).
    public static boolean isBoss(Entity entity) {
        return entity.getCommandTags().contains(TAG) && !(entity instanceof LivingEntity living && CoppercaOrbitEvents.isCopperca(living))
                && !StructureBosses.isStructureBoss(entity);
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> track(entity, world));
        ServerTickEvents.END_SERVER_TICK.register(BossMobs::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            BOSSES.values().forEach(tracked -> tracked.bar().clearPlayers());
            BOSSES.clear();
        });
    }

    private static void track(Entity entity, ServerWorld world) {
        if (entity instanceof LivingEntity && isBoss(entity) && !BOSSES.containsKey(entity.getUuid())) {
            BOSSES.put(entity.getUuid(), new Tracked(world, new ServerBossBar(entity.getDisplayName(), BossBar.Color.WHITE, BossBar.Style.PROGRESS)));
        }
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % RESCAN_INTERVAL == 0) {
            for (ServerWorld world : server.getWorlds()) {
                world.iterateEntities().forEach(entity -> track(entity, world));
            }
        }
        Iterator<Map.Entry<UUID, Tracked>> it = BOSSES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Tracked> entry = it.next();
            ServerBossBar bar = entry.getValue().bar();
            Entity entity = entry.getValue().world().getEntity(entry.getKey());
            if (!(entity instanceof LivingEntity boss) || !boss.isAlive() || !isBoss(boss)) { // died, unloaded or untagged
                bar.clearPlayers();
                it.remove();
                continue;
            }
            update(boss, bar, entry.getValue().world());
        }
    }

    private static void update(LivingEntity boss, ServerBossBar bar, ServerWorld world) {
        if (boss instanceof MobEntity mob && !mob.isPersistent()) {
            mob.setPersistent(); // bosses don't despawn
        }
        if (boss.isOnFire()) {
            boss.extinguish(); // fire can't hurt it, so don't show it burning
        }
        Text name = boss.getDisplayName();
        if (!name.equals(bar.getName())) {
            bar.setName(name);
            bar.setColor(barColour(name));
        }
        bar.setPercent(Math.clamp(boss.getHealth() / boss.getMaxHealth(), 0F, 1F));
        for (ServerPlayerEntity player : world.getPlayers()) {
            boolean near = !player.isSpectator() && player.squaredDistanceTo(boss) <= BAR_RANGE * BAR_RANGE;
            if (near) {
                bar.addPlayer(player); // no-op if already shown
            } else {
                bar.removePlayer(player);
            }
        }
        for (ServerPlayerEntity player : java.util.List.copyOf(bar.getPlayers())) {
            if (player.getWorld() != world) {
                bar.removePlayer(player); // changed dimension
            }
        }
    }

    // Nearest boss bar colour to the name's colour (white if the name has none).
    private static BossBar.Color barColour(Text name) {
        TextColor colour = name.getStyle().getColor();
        if (colour == null && !name.getSiblings().isEmpty()) {
            colour = name.getSiblings().getFirst().getStyle().getColor();
        }
        if (colour == null) {
            return BossBar.Color.WHITE;
        }
        int rgb = colour.getRgb(), best = 0;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < NAME_COLOURS.length; i++) {
            int dr = (rgb >> 16 & 255) - (NAME_COLOURS[i] >> 16 & 255), dg = (rgb >> 8 & 255) - (NAME_COLOURS[i] >> 8 & 255), db = (rgb & 255) - (NAME_COLOURS[i] & 255);
            long distance = (long) dr * dr + (long) dg * dg + (long) db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return BAR_COLOURS[best];
    }
}
