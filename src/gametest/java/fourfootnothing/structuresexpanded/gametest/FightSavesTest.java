package fourfootnothing.structuresexpanded.gametest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.test.TestContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

// Saved boss fights (and the rest of our data attachments) from real worlds still load with today's codecs: each line of
// fight_samples/<attachment>.snbt was copied out of run/saves by claude-notes/gen_fight_samples_dec12.js (or written by BossFightsTest). A codec change that
// can't read an old save fails here instead of dropping fights in players' worlds. A type that was removed on purpose: delete its file.
public class FightSavesTest {

    @GameTest
    public void oldSavesStillLoad(TestContext context) throws Exception {
        DynamicOps<NbtElement> ops = context.getWorld().getRegistryManager().getOps(NbtOps.INSTANCE);
        StringNbtReader<NbtElement> reader = StringNbtReader.fromOps(NbtOps.INSTANCE);
        Path folder = FabricLoader.getInstance().getModContainer("structuresexpanded-gametest").orElseThrow().findPath("fight_samples").orElseThrow();
        List<String> failures = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString().replace(".snbt", "");
                AttachmentType<?> type = AttachmentRegistryImpl.get(Structuresexpanded.id(name));
                if (type == null || type.persistenceCodec() == null) {
                    failures.add(name + ": no saved attachment type by that id any more");
                    continue;
                }
                int line = 0;
                for (String snbt : Files.readAllLines(file)) {
                    line++;
                    if (!snbt.isBlank()) {
                        String error = roundTrip(type.persistenceCodec(), ops, reader.read(snbt));
                        if (error != null) {
                            failures.add(name + " sample " + line + ": " + error);
                        }
                        checked++;
                    }
                }
            }
        }
        if (!failures.isEmpty()) {
            context.throwGameTestException(Text.literal(failures.size() + " of " + checked + " saved samples fail to load:\n" + String.join("\n", failures)));
        }
        Structuresexpanded.LOGGER.info("FightSavesTest: {} saved samples load; no samples yet (fight one, save, rerun the generator) for: {}", checked, unsampled(folder));
        context.complete();
    }

    // Our saved attachment types with no sample file.
    @SuppressWarnings("unchecked")
    private static List<String> unsampled(Path folder) throws ReflectiveOperationException {
        Field field = AttachmentRegistryImpl.class.getDeclaredField("attachmentRegistry");
        field.setAccessible(true);
        return ((Map<Identifier, AttachmentType<?>>) field.get(null)).entrySet().stream()
                .filter(entry -> entry.getKey().getNamespace().equals(Structuresexpanded.MOD_ID) && entry.getValue().isPersistent())
                .map(entry -> entry.getKey().getPath()).filter(path -> !Files.exists(folder.resolve(path + ".snbt"))).sorted().toList();
    }

    // Null if the sample loads, and what it writes back loads to the same thing again.
    private static <A> String roundTrip(Codec<A> codec, DynamicOps<NbtElement> ops, NbtElement saved) {
        var loaded = codec.parse(ops, saved);
        if (loaded.isError()) {
            return "can't load: " + loaded.error().orElseThrow().message();
        }
        NbtElement written = codec.encodeStart(ops, loaded.getOrThrow()).getOrThrow();
        NbtElement again = codec.encodeStart(ops, codec.parse(ops, written).getOrThrow()).getOrThrow();
        return written.equals(again) ? null : "writes back differently each time";
    }
}
