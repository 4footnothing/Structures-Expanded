package fourfootnothing.structuresexpanded.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.IngredientPlacement;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SmithingRecipe;
import net.minecraft.recipe.display.RecipeDisplay;
import net.minecraft.recipe.display.SlotDisplay;
import net.minecraft.recipe.display.SmithingRecipeDisplay;
import net.minecraft.recipe.input.SmithingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

// Smithing: Iceolite Upgrade + any armour piece + hardened iceolite -> the same piece, upgraded (IceoliteUpgrade). Like vanilla's trim
// recipe it keeps the item; it refuses a piece that already has it. Data: recipe/iceolite_upgrade_smithing.
public class IceoliteUpgradeRecipe implements SmithingRecipe {

    private final Ingredient template, base, addition;
    @Nullable
    private IngredientPlacement placement;

    public IceoliteUpgradeRecipe(Ingredient template, Ingredient base, Ingredient addition) {
        this.template = template;
        this.base = base;
        this.addition = addition;
    }

    @Override
    public boolean matches(SmithingRecipeInput input, World world) {
        return SmithingRecipe.super.matches(input, world) && !IceoliteUpgrade.isUpgraded(input.base());
    }

    @Override
    public ItemStack craft(SmithingRecipeInput input, RegistryWrapper.WrapperLookup registries) {
        return IceoliteUpgrade.isUpgraded(input.base()) ? ItemStack.EMPTY : IceoliteUpgrade.upgrade(input.base());
    }

    @Override
    public Optional<Ingredient> template() {
        return Optional.of(template);
    }

    @Override
    public Ingredient base() {
        return base;
    }

    @Override
    public Optional<Ingredient> addition() {
        return Optional.of(addition);
    }

    @Override
    public RecipeSerializer<IceoliteUpgradeRecipe> getSerializer() {
        return IceoliteUpgrade.SERIALIZER;
    }

    @Override
    public IngredientPlacement getIngredientPlacement() {
        if (placement == null) {
            placement = IngredientPlacement.forShapeless(List.of(template, base, addition));
        }
        return placement;
    }

    @Override
    public List<RecipeDisplay> getDisplays() {
        SlotDisplay armour = base.toDisplay();
        return List.of(new SmithingRecipeDisplay(template.toDisplay(), armour, addition.toDisplay(), armour, new SlotDisplay.ItemSlotDisplay(Items.SMITHING_TABLE)));
    }

    public static class Serializer implements RecipeSerializer<IceoliteUpgradeRecipe> {

        private static final MapCodec<IceoliteUpgradeRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC.fieldOf("template").forGetter(recipe -> recipe.template),
                Ingredient.CODEC.fieldOf("base").forGetter(recipe -> recipe.base),
                Ingredient.CODEC.fieldOf("addition").forGetter(recipe -> recipe.addition)
        ).apply(instance, IceoliteUpgradeRecipe::new));
        private static final PacketCodec<RegistryByteBuf, IceoliteUpgradeRecipe> PACKET_CODEC = PacketCodec.tuple(
                Ingredient.PACKET_CODEC, recipe -> recipe.template,
                Ingredient.PACKET_CODEC, recipe -> recipe.base,
                Ingredient.PACKET_CODEC, recipe -> recipe.addition,
                IceoliteUpgradeRecipe::new);

        @Override
        public MapCodec<IceoliteUpgradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public PacketCodec<RegistryByteBuf, IceoliteUpgradeRecipe> packetCodec() {
            return PACKET_CODEC;
        }
    }
}
