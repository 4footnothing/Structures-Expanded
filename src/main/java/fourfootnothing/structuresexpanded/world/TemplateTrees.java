package fourfootnothing.structuresexpanded.world;

import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.TestableWorld;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

// The trees in structure/tree/<kind>, for TemplateTrunkPlacer + TemplateFoliagePlacer (a vanilla minecraft:tree feature).
// The template, rotation and mirror come from the trunk's position, so both placers build the same one.
// A template's trunk base is its log at y 0.
public class TemplateTrees {

    // shortcut: a folder's template list is read once per game, new .nbt files need a restart; clear it on /reload if tree templates get edited during play
    private static final Map<Identifier, List<Identifier>> FOLDERS = new ConcurrentHashMap<>();

    // Calls 'block' with each template block's world position and its turned / mirrored state. Nothing if no template is found.
    static void forEachBlock(TestableWorld world, Identifier folder, BlockPos trunkBase, BiConsumer<BlockPos, BlockState> block) {
        if (!(world instanceof StructureWorldAccess access)) {
            return;
        }
        StructureTemplateManager manager = access.toServerWorld().getServer().getStructureTemplateManager();
        List<Identifier> ids = FOLDERS.computeIfAbsent(folder, key -> manager.streamTemplates()
                .filter(id -> id.getNamespace().equals(key.getNamespace()) && id.getPath().startsWith(key.getPath() + "/")).sorted().toList());
        if (ids.isEmpty()) {
            return;
        }
        Random pick = Random.create(trunkBase.asLong() ^ folder.hashCode());
        List<StructureTemplate.PalettedBlockInfoList> palettes = manager.getTemplate(ids.get(pick.nextInt(ids.size())))
                .map(template -> ((StructureTemplateAccessor) template).structuresexpanded$getBlockInfoLists()).orElse(List.of());
        if (palettes.isEmpty()) {
            return;
        }
        List<StructureTemplate.StructureBlockInfo> blocks = palettes.getFirst().getAll();
        BlockPos trunk = blocks.stream().filter(info -> info.pos().getY() == 0 && info.state().isIn(BlockTags.LOGS))
                .map(StructureTemplate.StructureBlockInfo::pos).findFirst().orElse(null);
        if (trunk == null) {
            return;
        }
        BlockMirror mirror = pick.nextBoolean() ? BlockMirror.NONE : BlockMirror.FRONT_BACK;
        BlockRotation rotation = BlockRotation.random(pick);
        BlockPos turnedTrunk = StructureTemplate.transformAround(trunk, mirror, rotation, trunk); // mirroring flips around x 0, not the pivot
        for (StructureTemplate.StructureBlockInfo info : blocks) {
            BlockPos pos = trunkBase.add(StructureTemplate.transformAround(info.pos(), mirror, rotation, trunk).subtract(turnedTrunk));
            block.accept(pos, info.state().mirror(mirror).rotate(rotation));
        }
    }
}
