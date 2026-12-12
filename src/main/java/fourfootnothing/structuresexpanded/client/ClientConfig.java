package fourfootnothing.structuresexpanded.client;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

// Our client options (Cloud Height, Boss Fight Particles) in config/structuresexpanded_client.properties: each write keeps the other keys. Their sliders apply (and write) once dragging pauses, not every step.
public final class ClientConfig {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("structuresexpanded_client.properties");

    private ClientConfig() {
    }

    public static int read(String key, int fallback, int min, int max) {
        try {
            return Math.clamp(Integer.parseInt(load().getProperty(key, String.valueOf(fallback)).trim()), min, max);
        } catch (NumberFormatException e) {
            Structuresexpanded.LOGGER.warn("Bad {} in {}: {}", key, FILE, e.toString());
            return fallback;
        }
    }

    public static void write(String key, int value) {
        Properties properties = load();
        properties.setProperty(key, String.valueOf(value));
        try (Writer writer = Files.newBufferedWriter(FILE)) {
            properties.store(writer, "Structures Expanded client options");
        } catch (IOException e) {
            Structuresexpanded.LOGGER.warn("Couldn't save {}: {}", FILE, e.toString());
        }
    }

    private static Properties load() {
        Properties properties = new Properties();
        if (Files.exists(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                properties.load(reader);
            } catch (IOException e) {
                Structuresexpanded.LOGGER.warn("Couldn't read {}: {}", FILE, e.toString());
            }
        }
        return properties;
    }
}
