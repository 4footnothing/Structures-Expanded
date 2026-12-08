package fourfootnothing.structuresexpanded.client;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.text.Text;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

// Video Settings > Cloud Height: the y the clouds float at, -64 to 640, 320 by default (vanilla's overworld: 192; the height costs nothing, the same cells are drawn), in any dimension that has clouds
// (WorldRendererMixin), listed last on the video screen (VideoOptionsScreenMixin). Kept in config/structuresexpanded_client.properties
// (vanilla's options.txt visitor isn't reachable from a mod).
public final class CloudHeight {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("structuresexpanded_client.properties");
    private static final String KEY = "cloudHeight";
    private static final int MIN = -64, MAX = 640, DEFAULT = 320;
    public static final SimpleOption<Integer> OPTION = new SimpleOption<>("options.structuresexpanded.cloud_height", SimpleOption.emptyTooltip(),
            (text, value) -> GameOptions.getGenericValueText(text, Text.literal(String.valueOf(value))),
            new SimpleOption.ValidatingIntSliderCallbacks(MIN, MAX), load(), CloudHeight::save);

    private CloudHeight() {
    }

    private static int load() {
        Properties properties = new Properties();
        if (Files.exists(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                properties.load(reader);
                return Math.clamp(Integer.parseInt(properties.getProperty(KEY, String.valueOf(DEFAULT)).trim()), MIN, MAX);
            } catch (IOException | NumberFormatException e) {
                Structuresexpanded.LOGGER.warn("Couldn't read {}: {}", FILE, e.toString());
            }
        }
        return DEFAULT;
    }

    private static void save(int height) {
        Properties properties = new Properties();
        properties.setProperty(KEY, String.valueOf(height));
        try (Writer writer = Files.newBufferedWriter(FILE)) {
            properties.store(writer, "Structures Expanded client options");
        } catch (IOException e) {
            Structuresexpanded.LOGGER.warn("Couldn't save {}: {}", FILE, e.toString());
        }
    }
}
