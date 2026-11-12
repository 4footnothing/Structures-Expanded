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

// Smithing: an upgrade template + an item it applies to + its material -> the same item, upgraded (SmithingUpgrade). Like vanilla's trim
// recipe it keeps the item; it refuses one that already has it, and a II one without its I. Data: recipe/iceolite_upgrade_smithing, recipe/cerami_upgrade_smithing.
public class SmithingUpgradeRecipe implements SmithingRecipe {

    private final SmithingUpgrade upgrade;
    private final Ingredient template, base, addition;
    @Nullable
    private IngredientPlacement placement;

    public SmithingUpgradeRecipe(SmithingUpgrade upgrade, Ingredient template, Ingredient base, Ingredient addition) {
        this.upgrade = upgrade;
        this.template = template;
        this.base = base;
        this.addition = addition;
    }

    @Override
    public boolean matches(SmithingRecipeInput input, World world) {
        return SmithingRecipe.super.matches(input, world) && upgrade.canApply(input.base());
    }

    @Override
    public ItemStack craft(SmithingRecipeInput input, RegistryWrapper.WrapperLookup registries) {
        return upgrade.canApply(input.base()) ? upgrade.upgrade(input.base()) : ItemStack.EMPTY;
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
    public RecipeSerializer<SmithingUpgradeRecipe> getSerializer() {
        return upgrade.serializer;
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
        SlotDisplay item = base.toDisplay();
        return List.of(new SmithingRecipeDisplay(template.toDisplay(), item, addition.toDisplay(), item, new SlotDisplay.ItemSlotDisplay(Items.SMITHING_TABLE)));
    }

    public static class Serializer implements RecipeSerializer<SmithingUpgradeRecipe> {

        private final MapCodec<SmithingUpgradeRecipe> codec;
        private final PacketCodec<RegistryByteBuf, SmithingUpgradeRecipe> packetCodec;

        Serializer(SmithingUpgrade upgrade) {
            codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Ingredient.CODEC.fieldOf("template").forGetter(recipe -> recipe.template),
                    Ingredient.CODEC.fieldOf("base").forGetter(recipe -> recipe.base),
                    Ingredient.CODEC.fieldOf("addition").forGetter(recipe -> recipe.addition)
            ).apply(instance, (template, base, addition) -> new SmithingUpgradeRecipe(upgrade, template, base, addition)));
            packetCodec = PacketCodec.tuple(
                    Ingredient.PACKET_CODEC, recipe -> recipe.template,
                    Ingredient.PACKET_CODEC, recipe -> recipe.base,
                    Ingredient.PACKET_CODEC, recipe -> recipe.addition,
                    (template, base, addition) -> new SmithingUpgradeRecipe(upgrade, template, base, addition));
        }

        @Override
        public MapCodec<SmithingUpgradeRecipe> codec() {
            return codec;
        }

        @Override
        public PacketCodec<RegistryByteBuf, SmithingUpgradeRecipe> packetCodec() {
            return packetCodec;
        }
    }
}
