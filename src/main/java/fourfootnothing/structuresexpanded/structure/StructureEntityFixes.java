package fourfootnothing.structuresexpanded.structure;

import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaCrew;
import fourfootnothing.structuresexpanded.naturesfollowers.FollowerSect;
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
// The illager airship's pillagers and vindicators are tagged as its crew (IllagossaCrew); Nature's Followers get their drops table.
public class StructureEntityFixes {

    private static final String[] BLOCK_LINKS = {"leash", "home_pos", "block_pos"}; // block_pos: item frames and paintings
    private static final String AIRSHIP_TEMPLATES = "illager_airship/";
    private static final List<String> CREW = List.of("minecraft:pillager", "minecraft:vindicator");

    public static List<StructureTemplate.StructureEntityInfo> fix(List<StructureTemplate.StructureEntityInfo> entities, Identifier template, BlockPos pos,
            BlockMirror mirror, BlockRotation rotation, BlockPos pivot) {
        boolean airship = template.getPath().startsWith(AIRSHIP_TEMPLATES);
        List<StructureTemplate.StructureEntityInfo> fixed = new ArrayList<>(entities.size());
        for (StructureTemplate.StructureEntityInfo info : entities) {
            if (!info.nbt.contains("id")) {
                continue; // a leash knot, saved empty ("Skipping Entity with id [invalid]"); the moved leash makes a new one
            }
            NbtCompound nbt = info.nbt.copy(); // the template's own copy is shared by every placement
            nbt.putBoolean("PersistenceRequired", true); // ignored by non-mobs
            FollowerSect sect = FollowerSect.of(nbt);
            if (sect != null) {
                nbt.putString("DeathLootTable", sect.lootTable());
            }
            if (airship && CREW.contains(nbt.getString("id", ""))) {
                NbtList tags = nbt.getListOrEmpty("Tags");
                tags.add(NbtString.of(IllagossaCrew.CREW_TAG));
                nbt.put("Tags", tags);
            }
            nbt.get("Pos", Vec3d.CODEC).ifPresent(saved -> {
                BlockPos builtAt = BlockPos.ofFloored(saved.subtract(info.pos).add(0.5, 0.5, 0.5));
                for (String key : BLOCK_LINKS) {
                    nbt.get(key, BlockPos.CODEC).ifPresent(linked -> nbt.put(key, BlockPos.CODEC,
                            StructureTemplate.transformAround(linked.subtract(builtAt), mirror, rotation, pivot).add(pos)));
                }
            });
            fixed.add(new StructureTemplate.StructureEntityInfo(info.pos, info.blockPos, nbt));
        }
        return fixed;
    }
}
