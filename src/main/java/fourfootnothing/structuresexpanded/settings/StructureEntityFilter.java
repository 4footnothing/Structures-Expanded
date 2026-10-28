package fourfootnothing.structuresexpanded.settings;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.ServerWorldAccess;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Applies the world's Structures Expanded Settings to the entities saved in our structure NBT files as they generate.
public class StructureEntityFilter {

    private static final Set<String> PAINTINGS = Set.of("minecraft:painting");
    private static final Set<String> ITEM_FRAMES = Set.of("minecraft:item_frame", "minecraft:glow_item_frame");
    private static final String ARMOR_STAND = "minecraft:armor_stand";
    // Logic / invisible helpers are never reduced (markers, zones, displays).
    private static final Set<String> HELPERS = Set.of("minecraft:marker", "minecraft:area_effect_cloud", "minecraft:interaction",
            "minecraft:block_display", "minecraft:item_display", "minecraft:text_display");

    public static List<StructureTemplate.StructureEntityInfo> filter(List<StructureTemplate.StructureEntityInfo> entities, Identifier template, ServerWorldAccess world, BlockPos origin) {
        if (entities.isEmpty() || template == null || !template.getNamespace().equals("structuresexpanded")) {
            return entities; // vanilla / other mods' structures untouched
        }
        GameRules rules = world.toServerWorld().getGameRules();
        StructureSettings.EntityAmount amount = rules.get(StructureSettings.ENTITY_AMOUNT).get();
        boolean paintings = rules.getBoolean(StructureSettings.PAINTINGS);
        boolean itemFrames = rules.getBoolean(StructureSettings.ITEM_FRAMES);
        boolean armorStands = rules.getBoolean(StructureSettings.ARMOR_STANDS);
        if (amount == StructureSettings.EntityAmount.ORIGINAL && paintings && itemFrames && armorStands) {
            return entities;
        }
        List<StructureTemplate.StructureEntityInfo> kept = new ArrayList<>();
        List<StructureTemplate.StructureEntityInfo> reducible = new ArrayList<>();
        for (StructureTemplate.StructureEntityInfo info : entities) {
            NbtCompound nbt = info.nbt;
            String id = nbt.getString("id", "");
            if (nbt.contains("CustomName") || !nbt.getListOrEmpty("Tags").isEmpty() || HELPERS.contains(id)) {
                kept.add(info); // named or tagged entities (Copperca, alexnosder...) and helpers always stay
            } else if (PAINTINGS.contains(id)) {
                if (paintings) kept.add(info);
            } else if (ITEM_FRAMES.contains(id)) {
                if (itemFrames) kept.add(info);
            } else if (ARMOR_STAND.equals(id)) {
                if (armorStands) kept.add(info);
            } else {
                reducible.add(info);
            }
        }
        // Remove the chosen share; same world seed + spot always removes the same ones (each chunk of a piece agrees).
        Random random = Random.create(world.toServerWorld().getSeed() ^ origin.asLong() ^ template.hashCode());
        Util.shuffle(reducible, random);
        double exact = reducible.size() * amount.removedShare;
        int remove = (int) exact + (random.nextDouble() < exact - (int) exact ? 1 : 0);
        kept.addAll(reducible.subList(Math.min(remove, reducible.size()), reducible.size()));
        return kept;
    }
}
