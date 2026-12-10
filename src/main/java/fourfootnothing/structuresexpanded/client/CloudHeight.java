package fourfootnothing.structuresexpanded.client;

import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.text.Text;

// Video Settings > Cloud Height: the y the clouds float at, -64 to 640, 320 by default (vanilla's overworld: 192; the height costs nothing, the same cells are drawn), in any dimension that has clouds
// (WorldRendererMixin), listed last on the video screen (VideoOptionsScreenMixin). Kept in config/structuresexpanded_client.properties
// (vanilla's options.txt visitor isn't reachable from a mod).
public final class CloudHeight {

    private static final String KEY = "cloudHeight";
    private static final int MIN = -64, MAX = 640, DEFAULT = 320;
    public static final SimpleOption<Integer> OPTION = new SimpleOption<>("options.structuresexpanded.cloud_height", SimpleOption.emptyTooltip(),
            (text, value) -> GameOptions.getGenericValueText(text, Text.literal(String.valueOf(value))),
            new SimpleOption.ValidatingIntSliderCallbacks(MIN, MAX), load(), CloudHeight::save);

    private CloudHeight() {
    }

    private static int load() {
        return ClientConfig.read(KEY, DEFAULT, MIN, MAX);
    }

    private static void save(int height) {
        ClientConfig.write(KEY, height);
    }
}
