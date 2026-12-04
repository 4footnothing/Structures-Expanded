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
// middle, one ring further out per step. Each advancement starts in the middle of a slice of its parent's angle sized by how many
// end points it has (children side by side round their parent from ring 2 on); each ring is then just big enough for its icons and
// they are packed round it, moved as little as they can be, then parents turned back to the middle of their children. Ring 1 sits
// close to the root and the rings past 2 right behind it, so the tab stays small. Siblings follow ORDER (others after, by id) so
// related advancements stay together. The client draws straight lines between them (AdvancementWidgetMixin).
public class AdvancementLayout {

    public static final Identifier ROOT = Structuresexpanded.id("root");
    private static final double TAU = 2 * Math.PI;
    private static final double FIRST = 120;       // pixels out to ring 1
    private static final double STEP = 56;         // pixels from one ring to the next
    private static final double STEP_THREE = 100;  // ring 2 to 3: room for their lines to fan out
    private static final double BOX = 28;          // pixels between two icons along x or y (icons are 26)
    private static final double BRANCH_GAP = 1;    // empty slices between the root's branches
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
            "ore/ore_galore", "mining/miner", "mining/drilling_machine", "mining/excavator", "mining/tunnel_borer", "ore/stone_mason", "ore/cant_cut_anymore", "ore/cold_to_the_touch", "ore/time_for_a_cold_approach", "ore/thick_ice", "ore/light_but_strong", "ore/lesson_in_ceramics", "ore/quick_to_attack",
            "ore/glowing_green", "ore/green_galore", "ore/green_medicine",
            // next to the tool branches (hoe, axe, sword, pickaxe above)
            "armour/getting_bulky", "armour/all_gear_accounted_for", "armour/on_to_display", "armour/lets_be_fashionable", "armour/never_wear_the_same_piece_twice", "armour/tried_on_everything", "armour/matching_outfits", "armour/for_all_environments", "armour/prickly", "armour/pretty_solid", "armour/rock_solid", "armour/an_archers_nemesis",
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
            "explorer/going_in_for_a_quick_dip", "explorer/rocket_man", "explorer/portal_gun", "explorer/taking_the_long_road", "explorer/rowing_across_the_channel", "explorer/tourist", "explorer/not_a_mirage", "explorer/in_a_thicket", "explorer/hot_hot_hot_springs", "explorer/its_not_as_hot_as_you_think", "explorer/cave_diver",
            "other/robber", "other/plundered",
            "other/this_is_craftable", "other/e_gap", "other/unlock_totem_recipe", "outpost/obtain_locator_book_outpost", "other/seeking_it_all", "other/half_the_name_of_the_game",
            "other/late_nights", "other/no_sleep_till_christmas");

    public static void arrange(PlacedAdvancement root) {
        if (!root.getAdvancementEntry().id().equals(ROOT)) {
            return;
        }
        List<Spot> spots = new ArrayList<>();
        List<PlacedAdvancement> branches = children(root);
        double slice = TAU / (ends(root) + BRANCH_GAP * branches.size()), angle = START;
        for (int i = 0; i < branches.size(); i++) {
            double width = ends(branches.get(i)) * slice;
            place(branches.get(i), null, i, branches.size(), 1, angle, width, spots);
            angle += width + BRANCH_GAP * slice;
        }
        int rings = spots.stream().mapToInt(spot -> spot.ring).max().orElse(0);
        List<List<Spot>> ring = new ArrayList<>();
        for (int k = 0; k <= rings; k++) {
            int r = k;
            ring.add(spots.stream().filter(spot -> spot.ring == r).toList()); // in tree order, so in angle order
        }
        double[] radius = new double[rings + 1];
        for (int k = 1; k <= rings; k++) {
            List<Spot> on = ring.get(k);
            double[] ideal = on.stream().mapToDouble(spot -> spot.angle).toArray();
            double r = k == 1 ? FIRST : radius[k - 1] + (k == 3 ? STEP_THREE : STEP);
            for (; ; r *= 1.02) {
                for (int i = 0; i < on.size(); i++) {
                    Spot spot = on.get(i); // children start side by side round their parent's angle
                    spot.angle = spot.parent == null ? ideal[i] : spot.parent.angle + (spot.index - (spot.siblings - 1) / 2.0) * 1.1 * BOX / r;
                }
                if (pack(on, r) && pack(on, r)) { // twice: the second time with the gaps where the icons ended up
                    break;
                }
            }
            radius[k] = r;
        }
        for (int k = rings - 1; k >= 1; k--) { // then each parent turned to the middle of its children
            for (Spot spot : ring.get(k)) {
                List<Spot> kids = ring.get(k + 1).stream().filter(child -> child.parent == spot).toList();
                if (!kids.isEmpty()) {
                    spot.angle = Math.atan2(kids.stream().mapToDouble(child -> Math.sin(child.angle)).sum(), kids.stream().mapToDouble(child -> Math.cos(child.angle)).sum());
                }
            }
            pack(ring.get(k), radius[k]);
            pack(ring.get(k), radius[k]);
        }
        double minX = 0, minY = 0;
        for (Spot spot : spots) {
            minX = Math.min(minX, Math.cos(spot.angle) * radius[spot.ring] / CELL_X);
            minY = Math.min(minY, Math.sin(spot.angle) * radius[spot.ring] / CELL_Y);
        }
        // The tab only pans over positions from 0 up (AdvancementTab.move clamps to that), so the circle is shifted to start at 0, 0.
        float rootX = (float) -minX, rootY = (float) -minY;
        root.getAdvancement().display().ifPresent(display -> display.setPos(rootX, rootY));
        for (Spot spot : spots) {
            float x = (float) (Math.cos(spot.angle) * radius[spot.ring] / CELL_X - minX), y = (float) (Math.sin(spot.angle) * radius[spot.ring] / CELL_Y - minY);
            spot.node.getAdvancement().display().ifPresent(display -> display.setPos(x, y));
        }
    }

    private static final class Spot {
        final PlacedAdvancement node;
        final Spot parent;
        final int index, siblings, ring;
        double angle;

        Spot(PlacedAdvancement node, Spot parent, int index, int siblings, int ring, double angle) {
            this.node = node;
            this.parent = parent;
            this.index = index;
            this.siblings = siblings;
            this.ring = ring;
            this.angle = angle;
        }
    }

    // Its first angle: the middle of a slice of its parent's, sized by its end points.
    private static void place(PlacedAdvancement node, Spot parent, int index, int siblings, int ring, double from, double width, List<Spot> spots) {
        Spot spot = new Spot(node, parent, index, siblings, ring, from + width / 2);
        spots.add(spot);
        List<PlacedAdvancement> children = children(node);
        double share = width / ends(node);
        for (int i = 0; i < children.size(); i++) {
            double childWidth = ends(children.get(i)) * share;
            place(children.get(i), spot, i, children.size(), ring + 1, from, childWidth, spots);
            from += childWidth;
        }
    }

    // Moves a ring's icons as little as it can (least squares, order kept) so each pair's boxes are BOX apart; false if they don't fit round it.
    // Cut at the widest gap, then pool adjacent violators; if the ends would overrun each other, the angles are drawn in round their mean.
    private static boolean pack(List<Spot> on, double r) {
        int n = on.size();
        if (n < 2) {
            return true;
        }
        double[] gap = new double[n]; // before icon j (gap[0]: after the last)
        for (int j = 0; j < n; j++) {
            Spot spot = on.get(j), before = on.get((j + n - 1) % n);
            double middle = Math.atan2(Math.sin(spot.angle) + Math.sin(before.angle), Math.cos(spot.angle) + Math.cos(before.angle));
            gap[j] = 2 * Math.asin(Math.min(1, chord(middle + Math.PI / 2) / (2 * r)));
        }
        int cut = 0;
        double widest = -1;
        for (int i = 0; i < n; i++) {
            double d = ((on.get((i + 1) % n).angle - on.get(i).angle) % TAU + TAU) % TAU;
            if (d > widest) {
                widest = d;
                cut = (i + 1) % n;
            }
        }
        double[] x = new double[n], offset = new double[n];
        for (int j = 0; j < n; j++) {
            double v = on.get((cut + j) % n).angle;
            if (j > 0) {
                double d = v - x[j - 1];
                v = x[j - 1] + d - TAU * Math.floor((d + Math.PI) / TAU); // unwrapped
                offset[j] = offset[j - 1] + gap[(cut + j) % n];
            }
            x[j] = v;
        }
        double wrap = gap[cut], mean = Arrays.stream(x).average().orElse(0);
        double[] sum = new double[n], out = new double[n];
        int[] count = new int[n];
        for (double f = 1; ; f *= 0.97) {
            int blocks = 0;
            for (int j = 0; j < n; j++) {
                sum[blocks] = mean + (x[j] - mean) * f - offset[j];
                count[blocks++] = 1;
                while (blocks > 1 && sum[blocks - 2] / count[blocks - 2] > sum[blocks - 1] / count[blocks - 1]) {
                    sum[blocks - 2] += sum[blocks - 1];
                    count[blocks - 2] += count[blocks - 1];
                    blocks--;
                }
            }
            for (int b = 0, j = 0; b < blocks; b++) {
                for (int c = 0; c < count[b]; c++, j++) {
                    out[j] = sum[b] / count[b] + offset[j];
                }
            }
            double span = out[n - 1] - out[0];
            if (span <= TAU - wrap + 1e-9 || f < 1e-3) {
                if (span + wrap > TAU + 1e-9) {
                    return false;
                }
                for (int j = 0; j < n; j++) {
                    on.get((cut + j) % n).angle = out[j];
                }
                return true;
            }
        }
    }

    // How far apart two neighbours at this angle (of the line between them) must be for their square icons not to touch.
    private static double chord(double direction) {
        return BOX / Math.max(Math.abs(Math.sin(direction)), Math.abs(Math.cos(direction)));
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
