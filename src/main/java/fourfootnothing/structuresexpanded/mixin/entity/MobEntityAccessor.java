package fourfootnothing.structuresexpanded.mixin.entity;

import net.minecraft.entity.mob.MobEntity;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

// A mob's death loot table (saved as DeathLootTable).
@Mixin(MobEntity.class)
public interface MobEntityAccessor {

    @Accessor("lootTable")
    void structuresexpanded$setLootTable(Optional<RegistryKey<LootTable>> lootTable);
}
