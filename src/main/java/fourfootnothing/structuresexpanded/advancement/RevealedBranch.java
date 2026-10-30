package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.util.Identifier;

import java.util.function.Predicate;

// Army With No Leader done: the whole red branch shows in the tab, so players see what they skipped. Vanilla already shows a hidden
// advancement's parents; this adds the side paths. Only display is affected (AdvancementDisplaysMixin), they stay not done until earned.
public class RevealedBranch {

    private static final Identifier TOP = Structuresexpanded.id("scout/the_reds"), LAST = Structuresexpanded.id("scout/army_with_no_leader");

    public static boolean shows(PlacedAdvancement advancement, Predicate<PlacedAdvancement> done) {
        for (PlacedAdvancement node = advancement; node != null; node = node.getParent()) {
            if (node.getAdvancementEntry().id().equals(TOP)) {
                return lastDone(node, done);
            }
        }
        return false;
    }

    private static boolean lastDone(PlacedAdvancement node, Predicate<PlacedAdvancement> done) {
        if (node.getAdvancementEntry().id().equals(LAST)) {
            return done.test(node);
        }
        for (PlacedAdvancement child : node.getChildren()) {
            if (lastDone(child, done)) {
                return true;
            }
        }
        return false;
    }
}
