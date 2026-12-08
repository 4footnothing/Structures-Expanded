package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

// Our advancement tab as a circle (AdvancementPositionerMixin, server side, so the positions reach every client): the root in the
// middle, each branch going straight out from it like a spoke, one ring further out per step. Every advancement gets a slice of
// its parent's angle sized by how many end points it has, and the root's branches have a gap between them. Each ring is only as
// far out as it must be for its icons not to touch (so the tab stays small enough to move around easily). Siblings follow
// ORDER (others after, by id) so related advancements stay together. The client draws straight lines between them (AdvancementWidgetMixin).
// An advancement past the first ring with CLUSTER or more children, none with children of its own (Colours!, Spread The Music), has them
// on a small circle round it instead of the next ring, a gap left where its own line comes in; its slice is widened to fit the circle.
public class AdvancementLayout {

    public static final Identifier ROOT = Structuresexpanded.id("root");
    private static final double MIN_STEP = 36;     // pixels at least between rings
    private static final double SPACING = 30;      // pixels at least between two icons on a ring (icons are 26)
    private static final double BRANCH_GAP = 1;     // empty slices between the root's branches
    private static final double START = -Math.PI / 2; // first branch straight up, then clockwise
    private static final double CELL_X = 28, CELL_Y = 27; // the tab's pixels per position unit
    private static final int CLUSTER = 4;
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
            "home/home_sweet_home", "home/might_just_settle_in", "home/home_intruder",
            "monument/enter_monument",
            "faction/factions",
            "scout/scout_party",
            "scout/the_reds", "scout/slowing_alexnoseders_conquest", "scout/air_superiority", "scout/army_with_no_leader",
            "scout/the_blues", "scout/eyes_of_the_illusioner", "tower/class_dismissed",
            "faction/the_greens", "faction/youre_glowing", "faction/an_apple_a_day",
            "waterborne/out_on_the_water", "waterborne/lost_at_sea", "waterborne/merchant_vessel", "waterborne/tied_to_the_sea",
            "sky/up_in_the_clouds", "other/balloon_parade", "sky/cloud_conqueror", "sky/scout_shootdown", "sky/bad_trade", "sky/fly_high",
            "other/cave_crawler", "other/dungeon_diving", "other/pick_your_battles", "other/payback", "other/breaking_up_the_mining_union",
            "collection/gardener", "collection/faster_farming", "collection/halloween_prep", "collection/halloween", "collection/florist", "collection/poppy_plague", "collection/food_for_thought", "collection/wrong_environment", "collection/not_the_wrong_environment", "collection/home_garden", "collection/time_for_harvest", "collection/fertiliser", "outpost/natures_gift_witches_tree", "collection/the_power_of_nature",
            "collection/colours", "collection/red_with_rage", "collection/orange_you_glad", "collection/yelling_yellow", "collection/just_look_at_the_greenery", "collection/feeling_a_bit_blue", "collection/the_purple_perp", "collection/pink", "collection/bit_of_brown", "collection/in_the_blackest_nights", "collection/gloomy_grey", "collection/bright_white",
            "collection/getting_wood", "collection/logger", "collection/wood_worker", "collection/keep_on_carving", "collection/bark_off", "collection/axe_throwing", "collection/on_target", "collection/stay_clear_from_the_throwing_range",
            "combat/fighter", "combat/here_piggy_piggy_piggy", "other/bucket_of_fish", "combat/big_brutes", "combat/withered_away", "combat/slip_n_slime", "combat/prone_to_injury", "combat/safety_measures", "combat/am_i_a_pufferfish", "combat/brawler", "combat/no_more_protector", "combat/targeted_attacks", "combat/servant", "combat/squire", "combat/knight", "combat/unnoble_knight", "combat/heads_off_to_you", "combat/head_hunter", "combat/friendly_fire", "combat/look_in_the_mirror", "combat/mama_dragon",
            "ore/ore_galore", "mining/miner", "mining/drilling_machine", "mining/excavator", "mining/tunnel_borer", "ore/stone_mason", "ore/cant_cut_anymore", "ore/cold_to_the_touch", "ore/time_for_a_cold_approach", "ore/thick_ice", "ore/light_but_strong", "ore/lesson_in_ceramics", "ore/quick_to_attack",
            "ore/glowing_green", "ore/green_galore", "ore/green_medicine",
            // next to the tool branches (hoe, axe, sword, pickaxe above)
            "armour/getting_bulky", "armour/all_gear_accounted_for", "armour/on_to_display", "armour/lets_be_fashionable", "armour/tried_on_everything", "armour/matching_outfits", "armour/for_all_environments", "armour/prickly", "armour/pretty_solid", "armour/rock_solid", "armour/an_archers_nemesis",
            "bow/bow_bonanza", "bow/the_only_mob_in_the_sky_is_me", "bow/longbowman", "bow/attack_from_above", "bow/air_battle", "bow/kaboom", "bow/keep_clear", "bow/guess_gravity_does_exist",
            "bow/is_this_a_better_bow", "bow/cluster_bomb", "bow/quick_charge", "bow/rapid_fire", "bow/devastator", "bow/golden_glory",
            "fishing/lets_go_fishing", "fishing/caught_them_all", "fishing/rubbfish", "fishing/plenty_of_fish_in_the_sea", "fishing/buy_a_net",
            "fishing/ocean_cleanup", "fishing/what_type_of_fish_is_this", "fishing/flying_fish", "fishing/fishing_for_pigs", "fishing/caught_a_pig",
            "music/to_the_tune_of_music", "music/musicophile", "music/making_a_beat", "music/sampling_all_beats", "music/spread_the_music",
            "music/parrot_party", "music/piglin_performance", "music/weary_of_the_warden", "music/cat_craving", "music/not_the_right_time_for_music",
            "trade/trader", "potion/what_a_bargain", "potion/what_a_steal", "potion/practically_free", "trade/delicious_deal", "trade/dumb_deal", "trade/expansive_network", "trade/multi_dimensional_business",
            "trade/lancasters_trader", "trade/lancasters_partner", "trade/lancasters_friend", "trade/bulk_buy", "trade/no_deal",
            "potion/potion_work", "potion/what_we_brewing", "potion/class_in_concoctions", "potion/hot_n_sweaty", "potion/light_it_up", "potion/the_phoenix", "potion/cleansing_copper", "potion/they_wont_forget", "potion/freeze_dont_move", "potion/frostbite", "potion/equilibrium", "potion/enhanced_abilities", "potion/ultra_enhanced_abilities", "potion/frog_legs", "potion/support_role", "potion/a_hint_of_gold", "potion/water_to_ice",
            "enchanter/enchanter", "enchanter/enchanted_kit", "enchanter/sir_enchantalot", "enchanter/xp_throw_away", "enchanter/losing_lapis", "enchanter/rare_perk",
            "tinkerer/tinkerer", "tinkerer/used_up", "tinkerer/denied", "tinkerer/bypassed", "tinkerer/expensive_work", "tinkerer/keep_on_banging_away", "tinkerer/prized_possession",
            "collector/collector", "collector/tools", "collector/first_part_of_the_game", "collector/timber", "combat/a_symbol_of_war",
            "collector/flora_and_fauna", "collection/flower_power", "collection/botanist", "collector/gotta_catch_them_all", "collector/ride_till_i_cant_no_more", "collector/in_the_bucket_you_go",
            "collector/for_a_museum", "collector/art_collection", "collector/clay_making", "collector/express_yourself", "collector/flying_the_flag",
            "armour/never_wear_the_same_piece_twice", "music/disc_diving", "collector/lets_get_colourful", "collector/buffs_and_debuffs", "collector/bottle_top_bill",
            "collector/encased_in_glass", "collector/tip_top", "collector/done_a_lot_of_reading",
            "explorer/explorer", "explorer/olympic_swimmer", "explorer/ultra_marathon", "explorer/mile_high_club",
            "explorer/row_row_row_your_boat", "explorer/giddy_up", "explorer/teleporter", "explorer/i_could_walk_500_miles",
            "explorer/going_in_for_a_quick_dip", "explorer/rocket_man", "explorer/portal_gun", "explorer/taking_the_long_road", "explorer/rowing_across_the_channel", "explorer/tourist", "explorer/game_explored", "explorer/no_more_to_explore", "explorer/not_a_mirage", "explorer/in_a_thicket", "explorer/hot_hot_hot_springs", "explorer/its_not_as_hot_as_you_think", "explorer/cave_diver",
            "other/robber", "other/plundered",
            "other/this_is_craftable", "other/safety_measures", "other/your_xp_is_safe", "other/couldve_lost_a_lot", "other/e_gap", "other/unlock_totem_recipe", "outpost/obtain_locator_book_outpost", "other/seeking_it_all", "other/half_the_name_of_the_game",
            "other/late_nights", "other/no_sleep_till_christmas");

    public static void arrange(PlacedAdvancement root) {
        if (!root.getAdvancementEntry().id().equals(ROOT)) {
            return;
        }
        List<Spot> spots = new ArrayList<>();
        spots.add(new Spot(root, 0, 0));
        List<PlacedAdvancement> branches = children(root);
        double slices = branches.stream().mapToInt(branch -> ends(branch, 1)).sum() + BRANCH_GAP * branches.size();
        double slice = 2 * Math.PI / slices, angle = START;
        for (PlacedAdvancement branch : branches) {
            double width = ends(branch, 1) * slice;
            place(branch, 1, angle, width, spots);
            angle += width + BRANCH_GAP * slice;
        }
        double[] radius = radii(spots);
        Map<PlacedAdvancement, double[]> pixels = new LinkedHashMap<>(); // x, y from the root
        for (Spot spot : spots) {
            double x = Math.cos(spot.angle()) * radius[spot.ring()], y = Math.sin(spot.angle()) * radius[spot.ring()];
            pixels.put(spot.node(), new double[] {x, y});
            if (isCluster(spot.node(), spot.ring())) {
                List<PlacedAdvancement> children = children(spot.node());
                double orbit = orbit(children.size()), step = 2 * Math.PI / (children.size() + 1), inward = spot.angle() + Math.PI;
                for (int i = 0; i < children.size(); i++) {
                    double a = inward + (i + 1) * step; // the slot facing inward stays empty
                    pixels.put(children.get(i), new double[] {x + Math.cos(a) * orbit, y + Math.sin(a) * orbit});
                }
            }
        }
        double minX = pixels.values().stream().mapToDouble(p -> p[0] / CELL_X).min().orElse(0), minY = pixels.values().stream().mapToDouble(p -> p[1] / CELL_Y).min().orElse(0);
        // The tab only pans over positions from 0 up (AdvancementTab.move clamps to that), so the circle is shifted to start at 0, 0.
        pixels.forEach((node, p) -> node.getAdvancement().display().ifPresent(display -> display.setPos((float) (p[0] / CELL_X - minX), (float) (p[1] / CELL_Y - minY))));
    }

    private record Spot(PlacedAdvancement node, int ring, double angle) {
    }

    // Past the first ring, CLUSTER or more children and none of them with children.
    private static boolean isCluster(PlacedAdvancement node, int ring) {
        List<PlacedAdvancement> children = children(node);
        return ring >= 2 && children.size() >= CLUSTER && children.stream().allMatch(child -> children(child).isEmpty());
    }

    // The circle a cluster's children sit on: SPACING between neighbours (one slot more than children: the gap).
    private static double orbit(int children) {
        return Math.max(MIN_STEP, SPACING / (2 * Math.sin(Math.PI / (children + 1))));
    }

    // Gives an advancement the middle of its slice on its ring, then shares the slice out among its children.
    private static void place(PlacedAdvancement node, int ring, double from, double width, List<Spot> spots) {
        spots.add(new Spot(node, ring, from + width / 2));
        if (isCluster(node, ring)) {
            return; // its children go round it (arrange)
        }
        double share = width / ends(node, ring);
        for (PlacedAdvancement child : children(node)) {
            double childWidth = ends(child, ring + 1) * share;
            place(child, ring + 1, from, childWidth, spots);
            from += childWidth;
        }
    }

    // Each ring's radius: MIN_STEP past the ring inside it, further if two of its icons would be closer than SPACING.
    private static double[] radii(List<Spot> spots) {
        int rings = spots.stream().mapToInt(Spot::ring).max().orElse(0);
        double[] radius = new double[rings + 1];
        for (int ring = 1; ring <= rings; ring++) {
            int r = ring;
            double[] angles = spots.stream().filter(spot -> spot.ring() == r).mapToDouble(Spot::angle).sorted().toArray();
            double gap = 2 * Math.PI;
            for (int i = 0; i < angles.length; i++) {
                gap = Math.min(gap, i + 1 < angles.length ? angles[i + 1] - angles[i] : angles[0] + 2 * Math.PI - angles[i]);
            }
            double needed = angles.length < 2 ? 0 : SPACING / (2 * Math.sin(Math.min(gap, Math.PI) / 2)); // chord between the closest two
            radius[ring] = Math.max(radius[ring - 1] + MIN_STEP, needed);
        }
        return radius;
    }

    // End points (advancements with no children) at or below this one; a cluster counts as many as icons fit across its circle.
    private static int ends(PlacedAdvancement node, int ring) {
        List<PlacedAdvancement> children = children(node);
        if (isCluster(node, ring)) {
            return (int) Math.ceil(2 * orbit(children.size()) / SPACING) + 1;
        }
        return children.isEmpty() ? 1 : children.stream().mapToInt(child -> ends(child, ring + 1)).sum();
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
