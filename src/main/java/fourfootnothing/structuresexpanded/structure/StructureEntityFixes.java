package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.boss.illagercamp.AlexnosederBlade;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaCrew;
import fourfootnothing.structuresexpanded.naturesfollowers.FollowerSect;
import fourfootnothing.structuresexpanded.shield.MobShields;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

// Our template mobs never despawn (cage prisoners etc. would vanish once the player who generated them walks off). A leash, home
// or hanging spot tied to a block (the camp's donkeys on fences, item frames, paintings) was saved as a world position from where
// the structure was built, so it pointed at nothing (the lead dropped, the frame was rejected): it's moved to that block where the
// template is placed now.
// The illager airship's pillagers and vindicators are tagged as its crew (IllagossaCrew), the illager camp's illagers as Alexnoseder's army (AlexnosederBlade); Nature's Followers get their drops table.
public class StructureEntityFixes {

    private static final String[] BLOCK_LINKS = {"leash", "home_pos", "block_pos"}; // block_pos: item frames and paintings
    private static final List<String> LEFTOVERS = List.of("minecraft:item", "minecraft:experience_orb");
    private static final String AIRSHIP_TEMPLATES = "illager_airship/";
    private static final List<String> CREW = List.of("minecraft:pillager", "minecraft:vindicator");
    private static final String CAMP = "outpost/illager_camp", CAMP_TENTS = "tent/illager_camp_tent"; // the tents' residents are his army too
    private static final List<String> ILLAGERS = List.of("minecraft:pillager", "minecraft:vindicator", "minecraft:evoker");
    private static final String NETHER_SPIRE = "tower/nether_spire";

    public static List<StructureTemplate.StructureEntityInfo> fix(List<StructureTemplate.StructureEntityInfo> entities, Identifier template, BlockPos pos,
            BlockMirror mirror, BlockRotation rotation, BlockPos pivot) {
        boolean airship = template.getPath().startsWith(AIRSHIP_TEMPLATES), spire = template.getPath().equals(NETHER_SPIRE), camp = template.getPath().equals(CAMP) || template.getPath().startsWith(CAMP_TENTS);
        int piglins = 0;
        List<StructureTemplate.StructureEntityInfo> fixed = new ArrayList<>(entities.size());
        for (StructureTemplate.StructureEntityInfo info : entities) {
            if (!info.nbt.contains("id")) {
                continue; // a leash knot, saved empty ("Skipping Entity with id [invalid]"); the moved leash makes a new one
            }
            if (LEFTOVERS.contains(info.nbt.getString("id", ""))) {
                continue; // dropped items / XP saved with the build (mushroom house, ice tent)
            }
            NbtCompound nbt = info.nbt.copy(); // the template's own copy is shared by every placement
            nbt.putBoolean("PersistenceRequired", true); // ignored by non-mobs
            FollowerSect sect = FollowerSect.of(nbt);
            if (sect != null) {
                nbt.putString("DeathLootTable", sect.lootTable());
            }
            if (airship && CREW.contains(nbt.getString("id", ""))) {
                tag(nbt, IllagossaCrew.CREW_TAG);
            }
            if (camp && ILLAGERS.contains(nbt.getString("id", ""))) {
                tag(nbt, AlexnosederBlade.ARMY_TAG);
            }
            if (spire && nbt.getString("id", "").equals("minecraft:piglin") && piglins++ % 3 == 0) { // every third: shield and sword
                tag(nbt, MobShields.TAG, MobShields.GEAR_TAG);
            }
            Vec3d at = info.pos;
            Vec3d saved = nbt.get("Pos", Vec3d.CODEC).orElse(null);
            if (saved != null) {
                BlockPos builtAt = BlockPos.ofFloored(saved.subtract(info.pos).add(0.5, 0.5, 0.5));
                for (String key : BLOCK_LINKS) {
                    nbt.get(key, BlockPos.CODEC).ifPresent(linked -> nbt.put(key, BlockPos.CODEC,
                            StructureTemplate.transformAround(linked.subtract(builtAt), mirror, rotation, pivot).add(pos)));
                }
                // vanilla re-hangs it on the block under its (moved) centre, which an even-sized painting has on a block edge: rotated, half
                // of them landed beside their wall and dropped. Its centre is set inside the block it hangs on instead.
                at = info.nbt.get("block_pos", BlockPos.CODEC).map(linked -> Vec3d.ofCenter(linked.subtract(builtAt))).orElse(at);
            }
            fixed.add(new StructureTemplate.StructureEntityInfo(at, info.blockPos, nbt));
        }
        return fixed;
    }

    private static void tag(NbtCompound nbt, String... added) {
        NbtList tags = nbt.getListOrEmpty("Tags");
        for (String tag : added) {
            tags.add(NbtString.of(tag));
        }
        nbt.put("Tags", tags);
    }
}
