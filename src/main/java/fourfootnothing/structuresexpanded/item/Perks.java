package fourfootnothing.structuresexpanded.item;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Map;
import java.util.Set;

// Perks: the lore lines of our unique items that name what they do beyond their enchantments. Shown gold, whatever the stack says
// (LoreComponentMixin): template-placed items (Indiana's Iron, Harold's Hoe) and older stacks have them in plain lore. Flavour lore stays purple.
public final class Perks {

    private static final Set<String> LINES = Set.of(
            "Gives Degradation to whoever hits you.", // Copper Guard armour
            "Freezes whatever it hits.", // Snow Piercer
            "Draws 50% faster.", // Golden Genesis
            "Improves mined rewards.", // Indiana's Iron
            "Grants more fruitful harvests.", // Harold's Hoe
            "Roaming Red Illagers no longer fight you.", // The Blade of Alexnoseder
            "Drops various amounts of gold on kills.", // Pigticus's Axe
            "Slimes no longer fight you.", "Projectiles do no harm and heal you +1 HP.", // Slime Crown
            "Deals large amount of damage and knocks away enemies on full charge.", // The Bow Of Copperca
            "Knocks attackers away."); // Mushroom Mover
    // Old lore lines shown as the perk that replaced them (stacks made before it, the Mushroom House template).
    private static final Map<String, String> RENAMED = Map.of("Knocks away the uninvited.", "Deals large amount of damage and knocks away enemies on full charge.", "Keeps intruders away.", "Knocks attackers away.");

    private Perks() {
    }

    public static Text style(Text line) {
        String text = RENAMED.getOrDefault(line.getString(), line.getString());
        return LINES.contains(text) ? Text.literal(text).formatted(Formatting.GOLD) : line;
    }
}
