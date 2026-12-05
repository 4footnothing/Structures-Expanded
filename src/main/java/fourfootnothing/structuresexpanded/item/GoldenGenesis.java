package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// Golden Genesis: the mineshaft skeletons' bow (MiningMobs, 1% to drop), a vanilla bow in gold that draws 1.5x as fast (BowItemMixin; the
// client's bow zoom: AbstractClientPlayerEntityMixin; its pulling textures: the item definition's use_duration scale, gen_bows_dec6.js).
// Enchants like any bow. Every arrow it shoots looks golden (the spectral arrow's texture: GoldenArrow), skeletons' too.
public final class GoldenGenesis {

    private static final String KEY = "structuresexpanded:golden_genesis"; // custom data marking the bow
    public static final float SPEED = 1.5F; // draw speed against a vanilla bow's

    private GoldenGenesis() {
    }

    public static ItemStack create() {
        ItemStack stack = new ItemStack(Items.BOW);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Golden Genesis").styled(style -> style.withItalic(false).withColor(Formatting.GOLD)));
        stack.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("Draws 50% faster.").styled(style -> style.withItalic(false).withColor(Formatting.GRAY)))));
        stack.set(DataComponentTypes.ITEM_MODEL, Structuresexpanded.id("golden_genesis"));
        NbtCompound data = new NbtCompound();
        data.putBoolean(KEY, true);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(data));
        return stack;
    }

    public static boolean is(@Nullable ItemStack stack) {
        NbtComponent data = stack == null ? null : stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(KEY);
    }

    // Ticks a bow has been drawn, as far as its pull goes.
    public static int drawn(ItemStack stack, int ticks) {
        return is(stack) ? Math.round(ticks * SPEED) : ticks;
    }
}
