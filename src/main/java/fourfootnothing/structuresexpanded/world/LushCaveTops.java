package fourfootnothing.structuresexpanded.world;

import com.mojang.datafixers.util.Pair;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.text.Texts;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

// /locate biome structuresexpanded:lush_tops: the nearest of the five Lush Tops copies (ModBiomes.LUSH_TOPS), searched like vanilla's
// /locate biome. structuresexpanded:lush_tops itself is a data biome that never generates, so the command can name all five at once
// (mixin/world/LocateCommandMixin sends it here); #structuresexpanded:lush_tops finds them too.
public class LushCaveTops {

    public static final RegistryKey<Biome> BIOME = RegistryKey.of(RegistryKeys.BIOME, Structuresexpanded.id("lush_tops"));
    private static final String NAME = BIOME.getValue().toString();
    private static final int RADIUS = 6400, HORIZONTAL_STEP = 32, VERTICAL_STEP = 64; // vanilla's /locate biome

    public static int locate(ServerCommandSource source) {
        BlockPos origin = BlockPos.ofFloored(source.getPosition());
        long started = System.currentTimeMillis();
        Pair<BlockPos, RegistryEntry<Biome>> found = source.getWorld().locateBiome(LushCaveTops::isLushTops, origin, RADIUS, HORIZONTAL_STEP, VERTICAL_STEP);
        long took = System.currentTimeMillis() - started;
        if (found == null) {
            source.sendError(Text.translatable("commands.locate.biome.not_found", NAME));
            return 0;
        }
        BlockPos pos = found.getFirst();
        int distance = MathHelper.floor(MathHelper.sqrt((float) origin.getSquaredDistance(pos.getX(), origin.getY(), pos.getZ())));
        Text coords = Texts.bracketed(Text.translatable("chat.coordinates", pos.getX(), pos.getY(), pos.getZ())).styled(style -> style
                .withColor(Formatting.GREEN)
                .withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ()))
                .withHoverEvent(new HoverEvent.ShowText(Text.translatable("chat.coordinates.tooltip"))));
        source.sendFeedback(() -> Text.translatable("commands.locate.biome.success", NAME, coords, distance), false);
        DebugCommand.report(source, "/locate biome " + NAME, took);
        return distance;
    }

    public static boolean isLushTops(RegistryEntry<Biome> biome) {
        return biome.getKey().filter(ModBiomes.LUSH_TOPS::containsValue).isPresent();
    }
}
