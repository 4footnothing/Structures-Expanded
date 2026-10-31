package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.Block;
import net.minecraft.structure.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(StructureTemplate.PalettedBlockInfoList.class)
public abstract class PalettedBlockInfoListMixin {

    // Fills a plain HashMap on first use, which threw when Fast Structure Search hit a new template from several threads.
    @WrapMethod(method = "getAllOf")
    private List<StructureTemplate.StructureBlockInfo> structuresexpanded$oneAtATime(Block block, Operation<List<StructureTemplate.StructureBlockInfo>> original) {
        synchronized (this) {
            return original.call(block);
        }
    }
}
