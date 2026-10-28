package fourfootnothing.structuresexpanded.client.render;

import fourfootnothing.structuresexpanded.effect.DegradationEffect;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// Coloured enchantment glints on a player's armour and gear: copper orange for Copper Cure (the gear Degradation would wear down),
// emerald green for Negotiator (worn armour and held items).
public final class CopperGlint {

    // One glint colour: vanilla's armour glint layer and item glint layers (GUI / flat items, items held in hand) with its texture.
    public record Glint(String name, RenderLayer armor, RenderLayer item, RenderLayer entityItem) {

        static Glint of(String name) {
            Identifier armorTexture = Identifier.of("structuresexpanded", "textures/misc/" + name + "_glint_armor.png");
            Identifier itemTexture = Identifier.of("structuresexpanded", "textures/misc/" + name + "_glint_item.png");
            return new Glint(name,
                    RenderLayer.of("structuresexpanded_" + name + "_armor_glint", 1536, RenderPipelines.GLINT,
                            RenderLayer.MultiPhaseParameters.builder().texture(new RenderPhase.Texture(armorTexture, false))
                                    .texturing(RenderPhase.ARMOR_ENTITY_GLINT_TEXTURING).layering(RenderPhase.VIEW_OFFSET_Z_LAYERING).build(false)),
                    RenderLayer.of("structuresexpanded_" + name + "_glint", 1536, RenderPipelines.GLINT,
                            RenderLayer.MultiPhaseParameters.builder().texture(new RenderPhase.Texture(itemTexture, false)).texturing(RenderPhase.GLINT_TEXTURING).build(false)),
                    RenderLayer.of("structuresexpanded_" + name + "_entity_glint", 1536, RenderPipelines.GLINT,
                            RenderLayer.MultiPhaseParameters.builder().texture(new RenderPhase.Texture(itemTexture, false)).texturing(RenderPhase.ENTITY_GLINT_TEXTURING).build(false)));
        }
    }

    public static final Glint COPPER = Glint.of("copper");
    public static final Glint EMERALD = Glint.of("emerald");
    public static final List<RenderLayer> ITEM_LAYERS = List.of(COPPER.item(), COPPER.entityItem(), EMERALD.item(), EMERALD.entityItem()); // reserved buffers (BufferBuilderStorageMixin)

    @Nullable
    public static Glint armour; // set while drawing the armour of a player with a glint effect (render thread only)
    @Nullable
    public static Glint items;  // set while drawing an item that gets a coloured glint (render thread only)

    private CopperGlint() {
    }

    // The armour glint for a player: Copper Cure first, then Negotiator.
    @Nullable
    public static Glint forPlayer(PlayerEntity player) {
        return player.hasStatusEffect(ModEffects.COPPER_CURE) ? COPPER : player.hasStatusEffect(ModEffects.NEGOTIATOR) ? EMERALD : null;
    }

    // Copper: held gear of a Copper Cure player, and in the GUI their own inventory's gear (not e.g. a chest's).
    // Emerald: anything a Negotiator player holds. Clients only know their own effects, so this is the local player in practice.
    @Nullable
    public static Glint shouldShimmer(ItemStack stack, ItemDisplayContext context, LivingEntity entity) {
        PlayerEntity player = entity instanceof PlayerEntity holder ? holder : context == ItemDisplayContext.GUI ? MinecraftClient.getInstance().player : null;
        if (player == null || stack.isEmpty()) {
            return null;
        }
        if (player.hasStatusEffect(ModEffects.COPPER_CURE) && DegradationEffect.isAffected(stack) && (context != ItemDisplayContext.GUI || inInventory(player, stack))) {
            return COPPER;
        }
        return context != ItemDisplayContext.GUI && player.hasStatusEffect(ModEffects.NEGOTIATOR) ? EMERALD : null;
    }

    private static boolean inInventory(PlayerEntity player, ItemStack stack) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (inventory.getStack(slot) == stack) {
                return true;
            }
        }
        return false;
    }
}
