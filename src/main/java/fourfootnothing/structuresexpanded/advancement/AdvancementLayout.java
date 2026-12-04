package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;

// Our advancement tab as a circle (AdvancementPositionerMixin, server side, so the positions reach every client): the root in the
// middle, each step out from it a band of rings round it. Each advancement first gets the middle of a slice of its parent's angle sized
// by how many end points it has (the root's branches with a gap between them); then each band takes only as many rings as its icons
// need (they zigzag across its rings in tree order, so neighbours are a ring apart) and its icons are pushed apart, as little as
// possible, to SPACING; last every parent is turned to the middle of its children. Siblings follow ORDER (others after, by id) so
// related advancements stay together. The client draws straight lines between them (AdvancementWidgetMixin).
public class AdvancementLayout {

    public static final Identifier ROOT = Structuresexpanded.id("root");
    private static final double FIRST = 130;        // pixels from the root to the first ring
    private static final double SPACING = 34;       // pixels at least between two icons on a ring (icons are 26)
    private static final double ROW = 34;           // pixels between rings
    private static final double BRANCH_GAP = 1;     // empty slices between the root's branches
    private static final double START = -Math.PI / 2; // first branch straight up, then clockwise
    private static final double CELL_X = 28, CELL_Y = 27; // the tab's pixels per position unit
    private static final List<String> ORDER = List.of(
            "outpost/enter_outpost",
            "outpost/enter_outpost_overworld",
            "outpost/enter_witches_tree", "outpost/obtain_potion_witches_tree",
            "outpost/enter_illager_camp",
            "outpost/enter_villager_compound", "outpost/fortress",
            "outpost/enter_mushroom_house",
            "outpost/enter_husks_hold",
            "outpost/dead_reborn", "outpost/no_room_for_the_dead", "outpost/forgotten",
            "outpost/hiding_underground", "outpost/mothers_passing",
            "outpost/enter_all_outposts_overworld",
            "outpost/enter_outpost_nether",
            "outpost/enter_nether_cage", "outpost/enter_skeleton_skull",
            "outpost/enter_all_outposts_nether",
            "outpost/enter_all_outposts",
            "tower/enter_tower",
            "tower/enter_tower_plains", "tower/enter_tower_snow", "tower/enter_tower_dock", "tower/enter_tower_nether", "tower/enter_all_towers",
            "home/home_sweet_home", "home/home_intruder",
            "monument/enter_monument",
            "faction/factions",
            "scout/scout_party",
            "scout/the_reds", "scout/slowing_alexnoseders_conquest", "scout/air_superiority", "scout/army_with_no_leader",
            "scout/the_blues", "scout/eyes_of_the_illusioner", "tower/class_dismissed",
            "faction/the_greens", "faction/youre_glowing", "faction/an_apple_a_day",
            "waterborne/out_on_the_water", "waterborne/lost_at_sea", "waterborne/merchant_vessel", "waterborne/tied_to_the_sea",
            "sky/up_in_the_clouds", "other/balloon_parade", "sky/cloud_conqueror", "sky/scout_shootdown", "sky/bad_trade", "sky/fly_high",
            "other/cave_crawler", "other/dungeon_diving", "other/pick_your_battles", "other/payback", "other/breaking_up_the_mining_union",
            "collection/gardener", "collection/faster_farming", "collection/halloween_prep", "collection/halloween", "collection/florist", "collection/flower_power", "collection/poppy_plague", "collection/home_garden", "collection/fertiliser", "outpost/natures_gift_witches_tree", "collection/the_power_of_nature",
            "collection/colours", "collection/pink", "collection/orange_you_glad", "collection/the_purple_perp", "collection/feeling_a_bit_blue", "collection/yelling_yellow", "collection/just_look_at_the_greenery", "collection/bit_of_brown", "collection/red_with_rage", "collection/in_the_blackest_nights", "collection/gloomy_grey", "collection/bright_white",
            "collection/getting_wood", "collection/logger", "collection/wood_worker", "collection/keep_on_carving", "collection/bark_off", "collection/axe_throwing", "collection/on_target",
            "combat/fighter", "combat/here_piggy_piggy_piggy", "other/bucket_of_fish", "combat/big_brutes", "combat/withered_away", "combat/slip_n_slime", "combat/prone_to_injury", "combat/safety_measures", "combat/am_i_a_pufferfish", "combat/brawler", "combat/no_more_protector", "combat/targeted_attacks", "combat/servant", "combat/squire", "combat/knight", "combat/unnoble_knight", "combat/heads_off_to_you", "combat/head_hunter", "combat/friendly_fire", "combat/look_in_the_mirror", "combat/mama_dragon",
            "ore/ore_galore", "mining/miner", "mining/drilling_machine", "mining/excavator", "mining/tunnel_borer", "ore/stone_mason", "ore/cold_to_the_touch", "ore/time_for_a_cold_approach", "ore/thick_ice", "ore/light_but_strong", "ore/lesson_in_ceramics", "ore/quick_to_attack",
            "ore/glowing_green", "ore/green_galore", "ore/green_medicine",
            // next to the tool branches (hoe, axe, sword, pickaxe above)
            "armour/getting_bulky", "armour/all_gear_accounted_for", "armour/on_to_display", "armour/for_all_environments", "armour/prickly", "armour/pretty_solid", "armour/rock_solid", "armour/an_archers_nemesis",
            "bow/bow_bonanza", "bow/the_only_mob_in_the_sky_is_me", "bow/longbowman", "bow/attack_from_above", "bow/air_battle", "bow/kaboom", "bow/keep_clear", "bow/guess_gravity_does_exist",
            "bow/is_this_a_better_bow", "bow/cluster_bomb", "bow/quick_charge", "bow/rapid_fire", "bow/devastator",
            "fishing/lets_go_fishing", "fishing/caught_them_all", "fishing/rubbfish", "fishing/plenty_of_fish_in_the_sea", "fishing/buy_a_net",
            "fishing/ocean_cleanup", "fishing/what_type_of_fish_is_this", "fishing/come_here", "fishing/flying_fish", "fishing/fishing_for_pigs", "fishing/caught_a_pig",
            "music/to_the_tune_of_music", "music/disc_diving", "music/musicophile", "music/making_a_beat", "music/sampling_all_beats", "music/spread_the_music",
            "music/parrot_party", "music/piglin_performance", "music/weary_of_the_warden", "music/cat_craving", "music/not_the_right_time_for_music",
            "trade/trader", "potion/what_a_bargain", "potion/what_a_steal", "potion/practically_free", "trade/dumb_deal", "trade/expansive_network", "trade/multi_dimensional_business",
            "trade/lancasters_trader", "trade/lancasters_partner", "trade/lancasters_friend", "trade/bulk_buy", "trade/no_deal",
            "potion/potion_work", "potion/what_we_brewing", "potion/class_in_concoctions", "potion/hot_n_sweaty", "potion/light_it_up", "potion/the_phoenix", "potion/cleansing_copper", "potion/they_wont_forget", "potion/freeze_dont_move", "potion/frostbite", "potion/equilibrium", "potion/enhanced_abilities", "potion/ultra_enhanced_abilities", "potion/frog_legs", "potion/support_role", "potion/a_hint_of_gold", "potion/water_to_ice",
            "enchanter/enchanter", "enchanter/enchanted_kit", "enchanter/sir_enchantalot", "enchanter/xp_throw_away", "enchanter/losing_lapis", "enchanter/rare_perk",
            "explorer/explorer", "explorer/olympic_swimmer", "explorer/ultra_marathon", "explorer/mile_high_club",
            "explorer/row_row_row_your_boat", "explorer/giddy_up", "explorer/teleporter", "explorer/i_could_walk_500_miles",
            "explorer/going_in_for_a_quick_dip", "explorer/rocket_man", "explorer/portal_gun", "explorer/taking_the_long_road", "explorer/rowing_across_the_channel", "explorer/tourist", "explorer/not_a_mirage", "explorer/in_a_thicket", "explorer/hot_hot_hot_springs", "explorer/cave_diver",
            "other/robber", "other/plundered", // over Enchanter and Explorer on the circle's left
            "other/this_is_craftable", "other/e_gap", "other/unlock_totem_recipe", "outpost/obtain_locator_book_outpost", "other/seeking_it_all", "other/half_the_name_of_the_game",
            "other/late_nights", "other/no_sleep_till_christmas");

    public static void arrange(PlacedAdvancement root) {
        if (!root.getAdvancementEntry().id().equals(ROOT)) {
            return;
        }
        List<Spot> spots = new ArrayList<>();
        List<PlacedAdvancement> branches = children(root);
        double slices = branches.stream().mapToInt(AdvancementLayout::ends).sum() + BRANCH_GAP * branches.size();
        double slice = 2 * Math.PI / slices, angle = START;
        for (PlacedAdvancement branch : branches) {
            double width = ends(branch) * slice;
            place(branch, 1, angle, width, spots);
            angle += width + BRANCH_GAP * slice;
        }
        int bands = spots.stream().mapToInt(spot -> spot.band).max().orElse(0);
        List<List<Spot>> band = new ArrayList<>();
        double[] radius = new double[bands + 1];
        int[] rows = new int[bands + 1];
        double next = FIRST;
        for (int b = 1; b <= bands; b++) {
            int r = b;
            band.add(spots.stream().filter(spot -> spot.band == r).toList()); // tree order, so going round
            int count = band.get(b - 1).size(), m = 1;
            while ((Math.ceil((double) count / m) + 1) * SPACING > 2 * Math.PI * next) {
                m++;
            }
            radius[b] = next;
            rows[b] = m;
            pack(band.get(b - 1), next, m);
            next += m * ROW;
        }
        for (int b = bands - 1; b >= 1; b--) {
            for (Spot spot : band.get(b - 1)) {
                if (!spot.children.isEmpty()) {
                    spot.angle = Math.atan2(spot.children.stream().mapToDouble(child -> Math.sin(child.angle)).sum(), spot.children.stream().mapToDouble(child -> Math.cos(child.angle)).sum());
                }
            }
            pack(band.get(b - 1), radius[b], rows[b]);
        }
        double minX = 0, minY = 0;
        for (Spot spot : spots) {
            minX = Math.min(minX, Math.cos(spot.angle) * spot.radius / CELL_X);
            minY = Math.min(minY, Math.sin(spot.angle) * spot.radius / CELL_Y);
        }
        // The tab only pans over positions from 0 up (AdvancementTab.move clamps to that), so the circle is shifted to start at 0, 0.
        setPos(root, (float) -minX, (float) -minY);
        for (Spot spot : spots) {
            setPos(spot.node, (float) (Math.cos(spot.angle) * spot.radius / CELL_X - minX), (float) (Math.sin(spot.angle) * spot.radius / CELL_Y - minY));
        }
    }

    private static void setPos(PlacedAdvancement node, float x, float y) {
        node.getAdvancement().display().ifPresent(display -> display.setPos(x, y));
    }

    private static final class Spot {
        final PlacedAdvancement node;
        final int band;
        final List<Spot> children = new ArrayList<>();
        double angle, radius;

        Spot(PlacedAdvancement node, int band, double angle) {
            this.node = node;
            this.band = band;
            this.angle = angle;
        }
    }

    // Gives an advancement the middle of its slice, then shares the slice out among its children.
    private static Spot place(PlacedAdvancement node, int band, double from, double width, List<Spot> spots) {
        Spot spot = new Spot(node, band, from + width / 2);
        spots.add(spot);
        double share = width / ends(node);
        for (PlacedAdvancement child : children(node)) {
            double childWidth = ends(child) * share;
            spot.children.add(place(child, band + 1, from, childWidth, spots));
            from += childWidth;
        }
        return spot;
    }

    // Moves a band's icons (in order round the circle) as little as possible (least squares) so each is SPACING after the one before on its
    // ring, and puts them on its rings in turn. The circle is cut at the widest gap, then adjacent violators pooled; if that comes out longer
    // than the circle, the wanted angles are drawn together round their mean until it fits.
    private static void pack(List<Spot> ring, double radius, int rows) {
        int n = ring.size(), cut = 0;
        double gap = SPACING / (rows * radius), wrap = SPACING / radius, widest = -1;
        for (int i = 0; i < n; i++) {
            double d = turn(ring.get((i + 1) % n).angle - ring.get(i).angle);
            if (d > widest) {
                widest = d;
                cut = (i + 1) % n;
            }
        }
        double[] x = new double[n], out = new double[n], sum = new double[n];
        int[] count = new int[n];
        for (int j = 0; j < n; j++) {
            double angle = ring.get((cut + j) % n).angle;
            x[j] = j == 0 ? angle : x[j - 1] + turn(angle - x[j - 1] + Math.PI) - Math.PI; // nearest turn to the one before
        }
        double mean = Arrays.stream(x).average().orElse(0);
        for (double pull = 1; ; pull *= 0.97) {
            int blocks = 0;
            for (int j = 0; j < n; j++) {
                sum[blocks] = mean + (x[j] - mean) * pull - j * gap; // non-decreasing here = at least gap apart
                count[blocks++] = 1;
                while (blocks > 1 && sum[blocks - 2] / count[blocks - 2] > sum[blocks - 1] / count[blocks - 1]) {
                    sum[blocks - 2] += sum[blocks - 1];
                    count[blocks - 2] += count[--blocks];
                }
            }
            for (int b = 0, j = 0; b < blocks; b++) {
                for (int c = 0; c < count[b]; c++, j++) {
                    out[j] = sum[b] / count[b] + j * gap;
                }
            }
            if (n == 0 || out[n - 1] - out[0] <= 2 * Math.PI - wrap + 1e-9 || pull < 1e-3) {
                break;
            }
        }
        for (int j = 0; j < n; j++) {
            Spot spot = ring.get((cut + j) % n);
            spot.angle = out[j];
            spot.radius = radius + j % rows * ROW;
        }
    }

    // An angle as 0 to 2pi.
    private static double turn(double angle) {
        return angle - 2 * Math.PI * Math.floor(angle / (2 * Math.PI));
    }

    // End points (advancements with no children) at or below this one.
    private static int ends(PlacedAdvancement node) {
        List<PlacedAdvancement> children = children(node);
        return children.isEmpty() ? 1 : children.stream().mapToInt(AdvancementLayout::ends).sum();
    }

    // Children shown in the tab (ones without a display are hidden triggers), in ORDER.
    private static List<PlacedAdvancement> children(PlacedAdvancement node) {
        List<PlacedAdvancement> children = new ArrayList<>(StreamSupport.stream(node.getChildren().spliterator(), false)
                .filter(child -> child.getAdvancement().display().isPresent()).toList());
        children.sort(Comparator.comparingInt((PlacedAdvancement child) -> rank(child.getAdvancementEntry().id()))
                .thenComparing(child -> child.getAdvancementEntry().id()));
        return children;
    }

    private static int rank(Identifier id) {
        int index = id.getNamespace().equals(Structuresexpanded.MOD_ID) ? ORDER.indexOf(id.getPath()) : -1;
        return index < 0 ? ORDER.size() : index;
    }
}
