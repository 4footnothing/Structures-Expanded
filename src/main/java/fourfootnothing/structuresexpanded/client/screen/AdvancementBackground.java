package fourfootnothing.structuresexpanded.client.screen;

import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.List;
import java.util.stream.Stream;

// The Structures Expanded tab's background (AdvancementTabMixin): stone at the top, then andesite, cobblestone, mossy cobblestone, tuff and deepslate at
// the bottom, the whole gradient within the page as first opened (it scrolls with drags, not with zoom); stone carries on above it, deepslate below. Band edges wave across the columns and are speckled per tile, so they blend unevenly instead of in lines.
public final class AdvancementBackground {

    private static final List<Identifier> BANDS = Stream.of("stone", "andesite", "cobblestone", "mossy_cobblestone", "tuff", "deepslate")
            .map(block -> Identifier.ofVanilla("textures/block/" + block + ".png")).toList();
    private static final int TILE = 16;

    // col / row: the tile's place in the scrolling grid; top / bottom: where the gradient starts and ends, in the same units.
    public static Identifier tile(int col, int row, int top, int bottom) {
        double depth = (row * TILE + TILE / 2.0 - top) / Math.max(TILE, bottom - top); // 0 at the top, 1 at the bottom
        double wave = 0.06 * Math.sin(col * 0.45) + 0.04 * Math.sin(col * 1.3 + 2);
        double speckle = (noise(col, row) - 0.5) * 0.2;
        return BANDS.get(MathHelper.clamp((int) Math.floor((depth + wave + speckle) * BANDS.size()), 0, BANDS.size() - 1));
    }

    private static double noise(int x, int y) {
        long hash = x * 73856093L ^ y * 19349663L;
        hash = (hash ^ (hash >>> 13)) * 0x5BD1E995L;
        return ((hash ^ (hash >>> 15)) & 0xFFFF) / 65535.0;
    }
}
