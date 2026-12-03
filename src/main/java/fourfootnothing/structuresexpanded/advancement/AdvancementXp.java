package fourfootnothing.structuresexpanded.advancement;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.advancement.AdvancementDisplay;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.server.network.ServerPlayerEntity;

// Levels for finishing one of ours (PlayerAdvancementTrackerMixin, where vanilla hands out rewards): 2^(ring - 1) for its ring round the
// root (AdvancementLayout: 1, 2, 4, 8, 16), times 1 / 2 / 4 for a task / goal / challenge, then 25% off (rounded, at least 1).
// The root and hidden triggers give none.
public final class AdvancementXp {

    private static final float REWARD = 0.75F; // Dec 3 2026: 25% less than before

    private AdvancementXp() {
    }

    public static void reward(ServerPlayerEntity player, AdvancementEntry entry) {
        AdvancementDisplay display = entry.value().display().orElse(null);
        if (display == null || !entry.id().getNamespace().equals(Structuresexpanded.MOD_ID)) {
            return;
        }
        int ring = 0;
        for (PlacedAdvancement node = player.getServer().getAdvancementLoader().getManager().get(entry); node != null && node.getParent() != null; node = node.getParent()) {
            ring++;
        }
        if (ring > 0) {
            player.addExperienceLevels(levels(ring, display));
        }
    }

    public static int levels(int ring, AdvancementDisplay display) {
        int frame = switch (display.getFrame()) {
            case TASK -> 1;
            case GOAL -> 2;
            case CHALLENGE -> 4;
        };
        return Math.max(1, Math.round((1 << Math.min(ring - 1, 20)) * frame * REWARD));
    }
}
