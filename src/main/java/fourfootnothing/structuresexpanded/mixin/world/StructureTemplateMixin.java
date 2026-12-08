package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.UnopenedContainer;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaTemple;
import net.minecraft.entity.Entity;
import fourfootnothing.structuresexpanded.settings.StructureEntityFilter;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.storage.ReadView;
import fourfootnothing.structuresexpanded.settings.TemplateIdHolder;
import fourfootnothing.structuresexpanded.structure.StructureEntityFixes;
import fourfootnothing.structuresexpanded.structure.StructureResidents;
import fourfootnothing.structuresexpanded.item.UniqueWeapons;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

// Our structure templates spawn their saved entities (plus tent residents) through the world's Structures Expanded Settings,
// then made persistent with block leashes moved to the placement (NBT files unchanged).
@Mixin(StructureTemplate.class)
public class StructureTemplateMixin implements TemplateIdHolder {

    @Shadow
    @Final
    private List<StructureTemplate.StructureEntityInfo> entities;

    @Shadow
    @Final
    private List<StructureTemplate.PalettedBlockInfoList> blockInfoLists;

    @Unique
    private Identifier structuresexpanded$id;

    @Override
    public Identifier structuresexpanded$getId() {
        return structuresexpanded$id;
    }

    @Override
    public void structuresexpanded$setId(Identifier id) {
        structuresexpanded$id = id;
    }

    @Redirect(method = "spawnEntities", at = @At(value = "FIELD", target = "Lnet/minecraft/structure/StructureTemplate;entities:Ljava/util/List;", opcode = 180)) // 180 = GETFIELD
    private List<StructureTemplate.StructureEntityInfo> structuresexpanded$filterEntities(StructureTemplate template, ServerWorldAccess world, BlockPos pos,
            BlockMirror mirror, BlockRotation rotation, BlockPos pivot, BlockBox area, boolean initializeMobs, ErrorReporter reporter) {
        if (structuresexpanded$id == null || !structuresexpanded$id.getNamespace().equals(Structuresexpanded.MOD_ID)) {
            return entities;
        }
        List<StructureTemplate.StructureEntityInfo> all = StructureResidents.add(entities, structuresexpanded$id, blockInfoLists, world, pos);
        return StructureEntityFixes.fix(StructureEntityFilter.filter(all, structuresexpanded$id, world, pos), structuresexpanded$id, pos, mirror, rotation, pivot);
    }

    // Bosses are set up before they're added, so they never show up bare (Copperca: CoppercaTemple.setUp). method_17917: the spawn lambda.
    @WrapOperation(method = "method_17917", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/ServerWorldAccess;spawnEntityAndPassengers(Lnet/minecraft/entity/Entity;)V"))
    private static void structuresexpanded$setUpBosses(ServerWorldAccess world, Entity entity, Operation<Void> original) {
        CoppercaTemple.setUp(world, entity);
        original.call(world, entity);
    }

    // Chests and barrels from any template are marked, so their first opening counts as looting even with items saved in the template.
    @WrapOperation(method = "place(Lnet/minecraft/world/ServerWorldAccess;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/structure/StructurePlacementData;Lnet/minecraft/util/math/random/Random;I)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/block/entity/BlockEntity;read(Lnet/minecraft/storage/ReadView;)V"))
    private void structuresexpanded$markContainers(BlockEntity blockEntity, ReadView view, Operation<Void> original) {
        original.call(blockEntity, view);
        if (blockEntity instanceof ChestBlockEntity || blockEntity instanceof BarrelBlockEntity) {
            ((UnopenedContainer) blockEntity).structuresexpanded$markUnopened();
            UniqueWeapons.swap((LootableContainerBlockEntity) blockEntity);
        }
    }
}
