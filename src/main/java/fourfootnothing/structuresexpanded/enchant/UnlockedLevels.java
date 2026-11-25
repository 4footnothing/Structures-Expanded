package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Map;

// Anvil levels that need an advancement (AnvilScreenHandlerMixin): Logger, Hasty and Heavy Blow level n needs that level's advancement (else no
// result), Rocketry II needs Rocket Man, Depth Strider III + III = IV needs Olympic Swimmer; Quick Charge, Projectile Protection and Feather Falling
// IV + IV = V need nothing. Checked on the server; it corrects the client's preview.
public class UnlockedLevels {

    private static final Map<RegistryKey<Enchantment>, List<String>> LEVELS = Map.of(
            LoggerEnchant.KEY, List.of("collection/logger", "collection/logging_co", "collection/deforestation", "collection/no_more_trees"),
            Hasty.KEY, List.of("mining/miner", "mining/drilling_machine", "mining/excavator", "mining/tunnel_borer"),
            HeavyBlow.KEY, List.of("combat/servant", "combat/squire", "combat/knight", "combat/unnoble_knight"),
            Rocketry.KEY, List.of("explorer/mile_high_club", "explorer/rocket_man"));
    private static final Map<RegistryKey<Enchantment>, Integer> PAIRED = Map.of( // two of the level under make this one
            Enchantments.QUICK_CHARGE, QuickChargeBooks.MAX, Enchantments.PROJECTILE_PROTECTION, LevelFiveBooks.LEVEL, Enchantments.FEATHER_FALLING, LevelFiveBooks.LEVEL);
    private static final int DEPTH_STRIDER_MAX = 4;
    private static final String DEPTH_STRIDER_ADVANCEMENT = "explorer/olympic_swimmer";

    // False if combining left + right would make a level the player hasn't unlocked.
    public static boolean allowed(PlayerEntity player, RegistryEntry<Enchantment> enchantment, int left, int right) {
        List<String> levels = enchantment.getKey().map(LEVELS::get).orElse(null);
        int made = made(left, right);
        return levels == null || !(player instanceof ServerPlayerEntity serverPlayer) || made <= Math.max(left, right) || made > levels.size()
                || ProgressAdvancements.done(serverPlayer, levels.get(made - 1));
    }

    // The level cap for left + right: Depth Strider may reach IV once unlocked.
    public static int cap(PlayerEntity player, RegistryEntry<Enchantment> enchantment, int left, int right, int cap) {
        Integer paired = enchantment.getKey().map(PAIRED::get).orElse(null);
        if (paired != null && made(left, right) == paired) {
            return paired;
        }
        return enchantment.matchesKey(Enchantments.DEPTH_STRIDER) && made(left, right) == DEPTH_STRIDER_MAX
                && player instanceof ServerPlayerEntity serverPlayer && ProgressAdvancements.done(serverPlayer, DEPTH_STRIDER_ADVANCEMENT)
                ? DEPTH_STRIDER_MAX : cap;
    }

    private static int made(int left, int right) {
        return left == right ? left + 1 : Math.max(left, right); // vanilla's anvil rule
    }
}
