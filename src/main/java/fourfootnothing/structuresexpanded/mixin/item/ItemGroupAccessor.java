package fourfootnothing.structuresexpanded.mixin.item;

import net.minecraft.item.ItemGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemGroup.class)
public interface ItemGroupAccessor {

    @Mutable
    @Accessor("row")
    void structuresexpanded$setRow(ItemGroup.Row row);

    @Mutable
    @Accessor("column")
    void structuresexpanded$setColumn(int column);
}
