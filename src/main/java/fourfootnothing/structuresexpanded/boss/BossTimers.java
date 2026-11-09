package fourfootnothing.structuresexpanded.boss;

import java.util.Locale;
import java.util.StringJoiner;

// Debug overlay: each attack's time until it next comes, "name 3.2s, ..." from name / ticks pairs; negative ticks (not in this phase) are left out.
public final class BossTimers {

    public static String of(Object... pairs) {
        StringJoiner joiner = new StringJoiner(", ");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            int ticks = (Integer) pairs[i + 1];
            if (ticks >= 0) {
                joiner.add(String.format(Locale.ROOT, "%s %.1fs", pairs[i], ticks / 20.0));
            }
        }
        return joiner.toString();
    }

    // ticks if the attack runs now, else left out.
    public static int when(boolean running, int ticks) {
        return running ? Math.max(0, ticks) : -1;
    }
}
