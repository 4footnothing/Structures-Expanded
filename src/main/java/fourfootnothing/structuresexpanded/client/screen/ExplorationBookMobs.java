package fourfootnothing.structuresexpanded.client.screen;

import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaLoot;
import fourfootnothing.structuresexpanded.boss.copperca.DegradationArrows;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Chapter;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Fact;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Gap;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Icons;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Part;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Rank;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Row;
import fourfootnothing.structuresexpanded.client.screen.BookParts.Topic;
import fourfootnothing.structuresexpanded.enchant.Featherweight;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import fourfootnothing.structuresexpanded.enchant.QuickChargeBooks;
import fourfootnothing.structuresexpanded.enchant.ShieldEnchants;
import fourfootnothing.structuresexpanded.enchant.Takeoff;
import fourfootnothing.structuresexpanded.item.GoldenGenesis;
import fourfootnothing.structuresexpanded.item.SpawnEggs;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static fourfootnothing.structuresexpanded.client.screen.BookParts.fact;

// The Book of Exploration's Mobs: Bosses (where, health, phases, drops: StructureBossDrops / CoppercaLoot), Environmental Mobs (our own
// mobs and vanilla ones we gave drops: drops read from their loot tables where they have one) and Factions (the old Book of Factions).
final class ExplorationBookMobs {

    private static final String SCALING = " (+10% a player in the fight, up to +100%)";
    private static final String LOOTING = " Each Looting level adds the chance again.", LOOTING_COUNT = " Looting: +0-1 a level.";
    private static final int RED = 0xFFA01818, BLUE = 0xFF2B4C9E, GREEN = 0xFF3E7A22;
    private static final String GENERAL_BANNER = """
            {"id":"minecraft:red_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:skull","color":"black"},\
            {"pattern":"minecraft:triangles_bottom","color":"black"},{"pattern":"minecraft:triangles_top","color":"black"}]}}""";
    private static final String GREEN_BANNER = """
            {"id":"minecraft:lime_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:border","color":"green"},\
            {"pattern":"minecraft:rhombus","color":"green"},{"pattern":"minecraft:circle","color":"pink"},{"pattern":"minecraft:flower","color":"magenta"}]}}""";

    private ExplorationBookMobs() {
    }

    static Chapter chapter(RegistryWrapper.WrapperLookup registries) {
        return Chapter.of("Mobs", new ItemStack(Items.ZOMBIE_HEAD), "The bosses guarding our structures, the mobs you meet out in the world "
                + "and what they all drop, and the factions they belong to.", List.of(
                Chapter.topics("Bosses", new ItemStack(Items.WITHER_SKELETON_SKULL), null, bosses(registries)),
                Chapter.topics("Environmental Mobs", new ItemStack(Items.SPIDER_EYE), null, mobs(registries)),
                Chapter.topics("Factions", BookData.json(registries, GENERAL_BANNER), null, factions(registries))));
    }

    private static List<Topic> bosses(RegistryWrapper.WrapperLookup registries) {
        String everyKill = "Dropped on every kill.";
        return List.of(
                boss("Copperca", Items.SKELETON_SPAWN_EGG, "Copper Temple (jungle, bamboo jungle, Lush Jungle)", "800", "5 (75%: orb shield and trials, then the rooftop; 50%; 25%: copper guards)",
                        Stream.concat(BookData.bossRows(CoppercaLoot.shown()).stream(), BookData.lootRows(registries, "copperca").stream()).toList(), "On top of a skeleton's drops, every kill."),
                boss("Golem", Items.IRON_GOLEM_SPAWN_EGG, "Villager Compound (forest, windswept forest, Dense Forest)", health(StructureBosses.GOLEM), "2 (below 50%: frenzy, 2x speed, iron ring)",
                        drops(registries, GolemBoss.TAG), everyKill),
                boss("Alexnoseder The Great", Items.VINDICATOR_SPAWN_EGG, "Illager Camp (dark forest, plains, cold plains), riding Raverphalas", health(StructureBosses.ALEXNOSEDER),
                        "1 (a totem revives him at 25%; 3x damage once Raverphalas dies)", drops(registries, IllagerCampBosses.ALEXNOSEDER_TAG), everyKill),
                boss("Raverphalas", Items.RAVAGER_SPAWN_EGG, "Illager Camp (dark forest, plains, cold plains)", health(StructureBosses.RAVERPHALAS),
                        "1 (3x damage and attack speed once Alexnoseder dies)", drops(registries, IllagerCampBosses.RAVERPHALAS_TAG), everyKill),
                boss("Porky", Items.PIGLIN_BRUTE_SPAWN_EGG, "Nether Cage (nether wastes), the first of four", health(StructureBosses.PORKY), "1 (1.5x speed)", List.of(),
                        "A piglin brute's drops."),
                boss("Piggy", Items.PIGLIN_BRUTE_SPAWN_EGG, "Nether Cage (nether wastes), the second of four", health(StructureBosses.PIGGY), "1", List.of(), "A piglin brute's drops."),
                boss("Pigspeare", Items.PIGLIN_BRUTE_SPAWN_EGG, "Nether Cage (nether wastes), the third of four", health(StructureBosses.PIGSPEARE), "1 (2.1x speed)", List.of(),
                        "A piglin brute's drops."),
                boss("Pigticus", Items.PIGLIN_BRUTE_SPAWN_EGG, "Nether Cage (nether wastes), the last of four", health(StructureBosses.PIGTICUS), "1 (2x damage, 0.8x speed)",
                        drops(registries, NetherCageBosses.PIGTICUS_TAG), everyKill + " Killing all four opens the cage's chests."),
                boss("Illusioner's Pupil", Items.EVOKER_SPAWN_EGG, "Snow Tower (snowy taiga)", health(StructureBosses.PUPIL), "3", drops(registries, PupilBoss.TAG), everyKill),
                boss("Lancaster", Items.WANDERING_TRADER_SPAWN_EGG, "Trading Airship (jagged peaks, stony peaks, savanna, Savanna Grassland)", health(StructureBosses.LANCASTER),
                        "1 (an iron golem steps out per 10% of his health lost)", drops(registries, LancasterBoss.TAG), everyKill + " His killer gets Bad Dealer for an hour: nobody trades with them."),
                boss("Illagossa", Items.VINDICATOR_SPAWN_EGG, "Illager Airship (dark forest, plains)", health(StructureBosses.ILLAGOSSA), "4 (75%, 50%, 25%)",
                        drops(registries, IllagossaBoss.TAG), everyKill + " Also 50 levels of XP."),
                boss("The Withered", Items.WITHER_SKELETON_SPAWN_EGG, "Any Nether Fortress, once 50 wither skeletons are killed in it", health(StructureBosses.WITHERED), "3 (60%, 30%)",
                        drops(registries, WitheredBoss.TAG), everyKill + " Also 10-20 levels of XP."),
                boss("The Illusioner", Items.PACKED_ICE, "Ice Spire (ice spikes), the room at the top", health(StructureBosses.ILLUSIONER), "5 (200 health each)",
                        drops(registries, IllusionerBoss.TAG), everyKill + " Also 100 levels of XP."),
                boss("Mother Spider", Items.SPIDER_SPAWN_EGG, "Spiders Nest (windswept biomes), over the eggs at the bottom", health(StructureBosses.MOTHER_SPIDER),
                        "2 (50%: 40% faster, invisible 5 s of every 10)", drops(registries, MotherSpiderBoss.TAG),
                        everyKill + " She shoots webs (5 damage), dashes about, lets out 6 spiderlings every 20% of her health, and every 3rd bite poisons."),
                boss("Slime King", Items.SLIME_BLOCK, "Any swamp, once players kill 50 slimes in it (once per swamp)",
                        health(StructureBosses.SLIME_GUARD) + " (his guard), then " + health(StructureBosses.SLIME_KING),
                        "5 (his guard's 4 of 250 health each: it shrinks and splits off 4 large, 8 medium, then 12 small slimes; then the True Slime King alone)",
                        drops(registries, SlimeKingBoss.TAG),
                        everyKill + " A small crowned slime riding on the crown of his huge guard, which can't be hurt by projectiles (it swallows them, each healing it 1% of its health, never past the top of its phase) and can't hurt him until it dies;"
                                + " he hits for 16. The guard: 1.2x a slime's speed; every 5th jump goes 3x as high, falls twice as fast and slams the ground"
                                + " (11x11, smaller as it shrinks); water turns to slime blocks under it; it throws biting baby slimes, then rings of slowing slime balls"
                                + " (phase 2), bursts of bursting babies (Weakness II, phase 3), and drops 4 large slimes from the sky (phase 4, 1.5x faster)."
                                + " Every 24 s the king enrages every slime within 10 blocks (30% faster, 20% more damage)."));
    }

    private static String health(StructureBosses.Spec spec) {
        return String.valueOf((int) spec.health());
    }

    private static List<Row> drops(RegistryWrapper.WrapperLookup registries, String tag) {
        return BookData.bossRows(StructureBossDrops.shown(registries, tag));
    }

    private static Topic boss(String name, Item icon, String found, String health, String phases, List<Row> drops, String note) {
        return mob(name, icon, List.of(fact("Found", found), fact("Health", health + SCALING), fact("Phases", phases)), drops, note);
    }

    // A mob: its icon, facts, then "Drops:" and a row per drop, the note at the end (over as many pages as the drops need).
    private static Topic mob(String name, Item icon, List<Fact> facts, List<Row> drops, @Nullable String note) {
        List<Part> head = new ArrayList<>();
        head.add(new Icons(List.of(new ItemStack(icon))));
        head.addAll(facts);
        if (!drops.isEmpty()) {
            head.add(new Fact(Text.literal("Drops:").formatted(Formatting.BOLD), GuideBookScreen.INK));
        }
        List<Part> tail = note == null ? List.of() : List.of(new Gap(4), BookParts.text(note));
        return new Topic(name, new ItemStack(icon), BookParts.paged(name, head, drops, tail));
    }

    private static Topic mob(String name, Item icon, String found, String health, List<Row> drops, @Nullable String note) {
        return mob(name, icon, List.of(fact("Found", found), fact("Health", health)), drops, note);
    }

    private static List<Topic> mobs(RegistryWrapper.WrapperLookup registries) {
        List<Topic> mobs = new ArrayList<>();
        for (String pickaxe : new String[]{"Wooden", "Stone", "Iron", "Golden", "Diamond"}) {
            mobs.add(mob(pickaxe + " Miner Zombie", SpawnEggs.MINER_ZOMBIE, "Wherever zombies spawn, y 0 and below", "30",
                    BookData.lootRows(registries, "entities/cave_zombie_" + pickaxe.toLowerCase()),
                    "Mines with a " + pickaxe.toLowerCase() + " pickaxe and a glowing headlamp, and digs through to a player hiding in the walls, as fast as that pickaxe would. Pickaxe and book: killed by a player."));
        }
        ItemStack cerami = new ItemStack(ModBlocks.CERAMI);
        ItemStack noGravity = BookData.book(registries, NoGravity.KEY, 1), poison = BookData.book(registries, ShieldEnchants.POISON, 1);
        mobs.addAll(List.of(
                mob("TNT Miner Zombie", SpawnEggs.TNT_MINER_ZOMBIE, "With miner zombies, about 1 for every 7", "60", BookData.lootRows(registries, "entities/tnt_miner_zombie"),
                        "Throws TNT (it only breaks blocks with mobGriefing on). Light the TNT on its back (flint and steel from behind, a burning arrow, Fire Aspect) to blow it up."),
                mob("Mineshaft Zombie", SpawnEggs.MINESHAFT_ZOMBIE, "Mineshafts and mesa mineshafts (52% of the zombies there)", "20", BookData.lootRows(registries, "entities/mineshaft_zombie"),
                        "Gold all over, with glowing gold eyes. Gold armour and sword, dropped like vanilla gear: 8.5% a piece. Its hits give Golden Touch."),
                mob("Mineshaft Skeleton", SpawnEggs.MINESHAFT_SKELETON, "Mineshafts and mesa mineshafts (52% of the skeletons there)", "20", Stream.concat(BookData.lootRows(registries, "entities/mineshaft_skeleton").stream(),
                        Stream.of(BookData.row(GoldenGenesis.create(), "Golden Genesis: 1 (1%)"))).toList(),
                        "Gold bones, with glowing gold eyes. Gold armour, dropped like vanilla gear: 8.5% a piece. Shoots golden arrows from Golden Genesis. Its hits give Golden Touch."),
                mob("Red Husk", SpawnEggs.RED_HUSK, "Red Desert Caves, badlands", "20", Stream.concat(BookData.lootRows(registries, "entities/red_husk").stream(),
                        Stream.of(BookData.row(cerami, "Cerami: 0-2 (100%)"))).toList(), "On top of a husk's drops." + LOOTING_COUNT),
                mob("Glow Berry Follower", Items.GLOW_BERRIES, "Glow Berry House (jungle, Lush Jungle, Montane Jungle)", "40", BookData.lootRows(registries, "entities/natures_followers_glow_berry"),
                        "Zombies of Nature's Followers. They glow."),
                mob("Apple Follower", Items.APPLE, "Apple House (forest, Dense Forest)", "48", BookData.lootRows(registries, "entities/natures_followers_apple"),
                        "Zombies of Nature's Followers: slower, but hit 1.3x as hard."),
                mob("Graveyard Dead", Items.ZOMBIE_HEAD, "Graveyard and Lone Grave (birch forests)", "20, +2 per grave", List.of(),
                        "A zombie or skeleton rises from each grave, better armed each grave; zombies from graves 6, 9, 12 and 15 carry a shield (an axe knocks it down). Killing one opens its grave's chest."),
                mob("Spiders Nest Spider", Items.SPIDER_SPAWN_EGG, "Spiders Nest (windswept biomes): 4 inside, 17 spawners", "16 near the top to 40 at the bottom",
                        List.of(), "Deeper ones bite harder too (2 to 5 damage). Only spiders spawn in the tunnels. A spider's drops."),
                mob("King's Baby Slime", Items.SLIME_BALL, "Thrown by the Slime King, 1-2 every 2.5 s (at most 10)", "1", List.of(),
                        "Small slimes that bite for 2 (others that size can't). A small slime's drops."),
                mob("Spiderling", Items.SPIDER_SPAWN_EGG, "Let out by the Mother Spider, 6 at a time (at most 12)", "16", List.of(), "Spiders at 0.4 size with normal stats. A spider's drops."),
                mob("Copper Skeleton", Items.SKELETON_SPAWN_EGG, "Summoned by Copperca", "20", List.of(new Row(List.of(DegradationArrows.arrow(10, 1)), Text.literal("Degradation Arrow (0:10): 1-2 (25%)")),
                        new Row(List.of(DegradationArrows.arrow(30, 1)), Text.literal("Degradation Arrow (0:30): 1 (8%)"))), "Killed by a player."),
                mob("Lancaster's Golem", Items.IRON_GOLEM_SPAWN_EGG, "Called out of Lancaster as he is hurt", "200", List.of(), "0.7x size, 1.3x damage. An iron golem's drops."),
                mob("Alexnoseder's Scout Party", Items.PILLAGER_SPAWN_EGG, "Roaming plains, sunflower plains and dark forests", "Leader on a ravager: 3x, banner pillagers: 2x",
                        List.of(), "A leader on a ravager, 2 banner pillagers, 6 pillagers and 2 vindicators. Kill the leader and Alexnoseder sends a revenge raid to the next village."),
                mob("Illusioner's Scout Party", Items.STRAY_SPAWN_EGG, "Roaming snowy biomes", "Pillager on a ravager: 4x", List.of(BookData.row(BookData.book(registries, Featherweight.KEY, 1), "Featherweight: 1 (100%)")),
                        "A pillager on a ravager, a banner evoker (its vexes become strays), 4 pillagers and a vindicator leader with 4 wolves. The evoker drops the book; killing it brings the Illusioner's revenge."),
                mob("Parched", Items.SKELETON_SPAWN_EGG, "Deserts", "16", List.of(BookData.row(new ItemStack(Items.ARROW), "Arrow: 0-2 (100%)"), BookData.row(new ItemStack(Items.BONE), "Bone: 0-2 (100%)"),
                        BookData.row(PotionContentsComponent.createStack(Items.TIPPED_ARROW, Potions.WEAKNESS), "Arrow of Weakness: 0-1 (100%)")), "Backported from 1.21.11. Shoots Weakness arrows."),
                mob("Camel Husk", Items.CAMEL_SPAWN_EGG, "Deserts (10% of husks ride one)", "32", List.of(BookData.row(new ItemStack(Items.ROTTEN_FLESH), "Rotten Flesh: 2-3 (100%)")),
                        "Backported from 1.21.11. An undead camel, ridden by a husk with a parched behind it."),
                mob("Pillager", Items.PILLAGER_SPAWN_EGG, "Vanilla", "24", List.of(BookData.row(noGravity, "No Gravity: 1 (2%)"),
                        BookData.row(BookData.book(registries, Enchantments.QUICK_CHARGE, QuickChargeBooks.DROPPED), "Quick Charge IV: 1 (20%)")),
                        "Killed by a player. Quick Charge IV only from a pillager riding a ravager." + LOOTING),
                mob("Skeleton", Items.SKELETON_SPAWN_EGG, "Vanilla", "20", List.of(BookData.row(noGravity, "No Gravity: 1 (0.5%)")),
                        "Killed by a player. Not strays, bogged or wither skeletons." + LOOTING),
                mob("Witch", Items.WITCH_SPAWN_EGG, "Vanilla", "26", List.of(BookData.row(BookData.book(registries, Fertiliser.KEY, 1), "Fertilizer I: 1-3 (100%)"), BookData.row(poison, "Poison: 1 (2%)")),
                        "Fertilizer: witches killed inside the Witches Tree." + LOOTING_COUNT + " Poison: any witch killed by a player." + LOOTING),
                mob("Bogged", Items.BOGGED_SPAWN_EGG, "Vanilla", "16", List.of(BookData.row(poison, "Poison: 1 (1%)")), "Killed by a player." + LOOTING),
                mob("Phantom", Items.PHANTOM_SPAWN_EGG, "Vanilla", "20", List.of(BookData.row(BookData.book(registries, Takeoff.KEY, 1), "Takeoff: 1 (5%)")), "Killed by a player." + LOOTING),
                mob("Ghast", Items.GHAST_SPAWN_EGG, "Vanilla", "10", List.of(BookData.row(BookData.book(registries, Fireball.KEY, 1), "Fireball: 1 (1%)")), "Killed by a player." + LOOTING),
                mob("Husk", Items.HUSK_SPAWN_EGG, "Vanilla", "20", List.of(BookData.row(cerami, "Cerami: 0-2 (100%)")), "Only in desert biomes (desert, oasis, desert caves). Any killer." + LOOTING_COUNT)));
        return mobs;
    }

    // ---- factions: the faction's story, then its ranks (sects) 3 to a page

    private static final String RED_INFO = "Alexnoseder's Army is an army of illagers who formed under the valiant general Alexnoseder. "
            + "He and his army travel through the dark forests and plains on ravager back, looking for villagers to conquer. "
            + "The army is well organised, made up of fast, heavy-hitting illagers that overwhelm villagers and players alike.";
    private static final String BLUE_INFO = "The mad Illusioner gathered a cult following of mad illagers and mages who all share one goal: "
            + "spreading the world of snow. The Illusioner used its powers to build itself an Ice Spire to live in, a monument to its cause.";
    private static final String GREEN_INFO = "Nature's Followers are undead mobs who, inspired by the beauty of nature, help it preserve itself "
            + "and live a long, fruitful life. They have a deep connection to the land, with different sects praying to different gods of nature and the earth.";

    private static List<Topic> factions(RegistryWrapper.WrapperLookup registries) {
        ItemStack blue = BookData.json(registries, ScoutParties.ILLUSIONER_BANNER);
        return List.of(
                faction("Alexnoseder's Army", BookData.json(registries, GENERAL_BANNER), RED_INFO, "Ranks", List.of(
                        rank(new ItemStack(Items.IRON_AXE), "Soldier", "Lowest rank in Alexnoseder's forces.", RED),
                        rank(BookData.json(registries, ScoutParties.STRIPED_BANNER), "Officer", "Controls 4 illagers, has improved strength and health.", RED),
                        rank(BookData.json(registries, ScoutParties.SKULL_BANNER), "Commander", "Controls 2 officers and a ravager.", RED),
                        rank(BookData.json(registries, IllagossaBoss.AIR_RIDERS_BANNER), "Air Riders", "Soldiers of Alexnoseder's air division.", RED),
                        rank(BookData.json(registries, GENERAL_BANNER), "General", "For Alexnoseder only.", RED))),
                faction("Illusioner's Cult", blue, BLUE_INFO, "Ranks", List.of(
                        rank(PotionContentsComponent.createStack(Items.POTION, Potions.WATER), "Soldier", "Lowest rank in the Illusioner's cult.", BLUE),
                        rank(new ItemStack(Items.BONE), "Handler", "Handles 4 wolves.", BLUE),
                        rank(new ItemStack(Items.CHAINMAIL_HELMET), "Stray", "Undead archer summoned by a Conjurer.", BLUE),
                        rank(new ItemStack(Items.SADDLE), "Commander", "Commands scout parties and rides a ravager.", BLUE),
                        rank(blue.copy(), "Conjurer", "Uses ancient magic to cast attacks and summon minions.", BLUE),
                        rank(new ItemStack(Items.ICE), "Illusioner's Pupil", "A young evoker, tutored by the Illusioner.", BLUE),
                        rank(blue.copy(), "Warlock", "The Illusioner themself.", BLUE))),
                faction("Nature's Followers", BookData.json(registries, GREEN_BANNER), GREEN_INFO, "Sects", List.of(
                        rank(new ItemStack(Items.GLOW_BERRIES), "Glowers", "Harnesses the glow of the berries.", GREEN),
                        rank(new ItemStack(Items.APPLE), "Apple Arisen", "It all began when an apple fell on one's head.", GREEN))));
    }

    private static Rank rank(ItemStack icon, String name, String text, int colour) {
        return new Rank(icon, Text.literal(name), colour, Text.literal(text));
    }

    private static Topic faction(String name, ItemStack icon, String info, String label, List<Rank> ranks) {
        List<BookParts.Page> pages = new ArrayList<>(BookParts.paged(name, List.of(new Icons(List.of(icon)), new Fact(Text.literal(info), GuideBookScreen.INK))));
        pages.addAll(BookParts.paged(name + ": " + label, ranks));
        return new Topic(name, icon, pages);
    }
}
