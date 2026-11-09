package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Alexnoseder's attacks while he's in a fight (engaged, see StructureBosses):
// axe throw every 25s; below half health a war horn every 20s; after his totem an arrow rain every 15s.
public class AlexnosederBoss {

    private static final int AXE_INTERVAL = 500, AXE_FIRST = 200;
    private static final int HORN_INTERVAL = 400;   // the first horn sounds as soon as he drops to half
    private static final int RAIN_INTERVAL = 300, RAIN_FIRST = 60;

    private static final class Fight {
        int axe = AXE_FIRST;
        int horn = 0;
        int rain = RAIN_FIRST;
    }

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();

    // Debug overlay: his attacks (horn from half health, arrow rain once his totem is used).
    public static String timers(MobEntity alex) {
        Fight fight = FIGHTS.get(alex.getUuid());
        return fight == null ? "" : BossTimers.of("axe", fight.axe, "horn", BossTimers.when(StructureBosses.isHalfHealth(alex), fight.horn),
                "arrow rain", BossTimers.when(IllagerCampBosses.usedTotem(alex), fight.rain));
    }

    public static void clear() {
        FIGHTS.clear();
        AlexnosederArrowRain.clear();
    }

    public static void end(UUID id) {
        FIGHTS.remove(id);
        AlexnosederArrowRain.stop(id);
    }

    // Every tick from StructureBosses.
    public static void tick(MobEntity alex, ServerWorld world, boolean engaged) {
        if (!engaged) {
            return;
        }
        AlexnosederArrowRain.tickVolleys(alex, world);
        Fight fight = FIGHTS.computeIfAbsent(alex.getUuid(), id -> new Fight());
        if (--fight.axe <= 0) {
            AlexnosederAxe.throwAxe(alex, world);
            fight.axe = AXE_INTERVAL;
        }
        if (StructureBosses.isHalfHealth(alex) && --fight.horn <= 0) {
            AlexnosederHorn.call(alex, world);
            fight.horn = HORN_INTERVAL;
        }
        if (IllagerCampBosses.usedTotem(alex) && --fight.rain <= 0) {
            AlexnosederArrowRain.start(alex, world);
            fight.rain = RAIN_INTERVAL;
        }
    }
}
