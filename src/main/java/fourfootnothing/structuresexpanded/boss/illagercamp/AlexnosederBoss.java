package fourfootnothing.structuresexpanded.boss.illagercamp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossTimers;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// Alexnoseder's attacks while he's in a fight (engaged, see StructureBosses):
// axe throw every 25s; below half health a war horn every 20s; after his totem an arrow rain every 15s.
// His fight (timers, a rain under way, marked volleys) is kept on him (FIGHT), so it is saved with him (BossSaves).
public class AlexnosederBoss {

    private static final int AXE_INTERVAL = 500, AXE_FIRST = 200;
    private static final int HORN_INTERVAL = 400;   // the first horn sounds as soon as he drops to half
    private static final int RAIN_INTERVAL = 300, RAIN_FIRST = 60;

    static final class Fight {
        static final Codec<Fight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("axe").forGetter(f -> f.axe),
                Codec.INT.fieldOf("horn").forGetter(f -> f.horn),
                Codec.INT.fieldOf("rain").forGetter(f -> f.rain),
                Codec.INT.fieldOf("volleys_left").forGetter(f -> f.volleysLeft),
                Codec.INT.fieldOf("next_volley").forGetter(f -> f.nextVolley),
                AlexnosederArrowRain.Volley.CODEC.listOf().fieldOf("volleys").forGetter(f -> f.volleys)
        ).apply(instance, (axe, horn, rain, volleysLeft, nextVolley, volleys) -> {
            Fight f = new Fight();
            f.axe = axe;
            f.horn = horn;
            f.rain = rain;
            f.volleysLeft = volleysLeft;
            f.nextVolley = nextVolley;
            f.volleys.addAll(volleys);
            return f;
        }));

        int axe = AXE_FIRST;
        int horn = 0;
        int rain = RAIN_FIRST;
        int volleysLeft, nextVolley; // an arrow rain under way
        final List<AlexnosederArrowRain.Volley> volleys = new ArrayList<>(); // marked, arrows still to come
    }

    private static final AttachmentType<Fight> FIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("alexnoseder_fight"), Fight.CODEC);

    static void register() {
        AlexnosederAxe.register();
        // loads the class: its attachment is known before saves are read
    }

    // Debug overlay: his attacks (horn from half health, arrow rain once his totem is used).
    public static String timers(MobEntity alex) {
        Fight fight = alex.getAttached(FIGHT);
        return fight == null ? "" : BossTimers.of("axe", fight.axe, "horn", BossTimers.when(StructureBosses.isHalfHealth(alex), fight.horn),
                "arrow rain", BossTimers.when(IllagerCampBosses.usedTotem(alex), fight.rain));
    }

    public static void clear() {
        AlexnosederArrowRain.clear();
    }

    // Walked away: timers start over next fight, no new volleys (marked ones still land). Unloaded / dead (null): kept on him.
    public static void end(@Nullable MobEntity alex) {
        Fight fight = alex == null ? null : alex.getAttached(FIGHT);
        if (fight != null) {
            Fight fresh = new Fight();
            fresh.volleys.addAll(fight.volleys);
            alex.setAttached(FIGHT, fresh);
        }
    }

    // Every tick from StructureBosses.
    public static void tick(MobEntity alex, ServerWorld world, boolean engaged) {
        Fight fight = alex.getAttached(FIGHT);
        if (fight != null) {
            AlexnosederArrowRain.tickMarked(alex, world, fight);
        }
        if (!engaged) {
            return;
        }
        if (fight == null) {
            fight = new Fight();
            alex.setAttached(FIGHT, fight);
        }
        AlexnosederArrowRain.tickVolleys(alex, world, fight);
        if (--fight.axe <= 0) {
            AlexnosederAxe.throwAxe(alex, world);
            fight.axe = AXE_INTERVAL;
        }
        if (StructureBosses.isHalfHealth(alex) && --fight.horn <= 0) {
            AlexnosederHorn.call(alex, world);
            fight.horn = HORN_INTERVAL;
        }
        if (IllagerCampBosses.usedTotem(alex) && --fight.rain <= 0) {
            AlexnosederArrowRain.start(alex, world, fight);
            fight.rain = RAIN_INTERVAL;
        }
    }
}
