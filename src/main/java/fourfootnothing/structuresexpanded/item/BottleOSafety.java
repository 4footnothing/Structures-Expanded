package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ExperienceBottleItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.world.GameRules;

import java.util.function.Consumer;

// Bottle o' Safety (crafted: a glass bottle in 8 bottles o' enchanting, one per stack): dying with one in the inventory itself (not inside a
// bundle or shulker box) saves every point of experience in it and nothing drops as orbs (PlayerEntityMixin.dropInventory); it becomes a
// Bottle o' Safety (Used) holding them, its tooltip showing the levels. Thrown, that one gives them all to its thrower (ExperienceBottleEntityMixin)
// and is gone. A used one saves no more. With keepInventory experience is kept anyway: no bottle fills.
public final class BottleOSafety {

    private static final RegistryKey<Item> KEY = key("bottle_o_safety"), USED_KEY = key("bottle_o_safety_used");
    public static final Item BOTTLE = new Item(new Item.Settings().registryKey(KEY).maxCount(1).rarity(Rarity.UNCOMMON)); // yellow, like a bottle o' enchanting
    public static final Item USED = new ExperienceBottleItem(new Item.Settings().registryKey(USED_KEY).maxCount(1).rarity(Rarity.UNCOMMON)
            .component(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true)) {
        @Override
        public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent displayComponent, Consumer<Text> textConsumer, TooltipType type) {
            textConsumer.accept(Text.literal(levels(stored(stack)) + " levels").formatted(Formatting.GREEN));
        }
    };
    private static final String STORED = "structuresexpanded:stored_xp"; // custom data: experience points
    private static final int LOTS = 1000; // levels: Could've Lost A Lot

    private BottleOSafety() {
    }

    private static RegistryKey<Item> key(String name) {
        return RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id(name));
    }

    public static void register() {
        Registry.register(Registries.ITEM, KEY, BOTTLE);
        Registry.register(Registries.ITEM, USED_KEY, USED);
    }

    // Before the inventory drops: the first empty bottle takes all the experience.
    public static void onDeath(ServerPlayerEntity player) {
        if (player.getWorld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY) || player.isSpectator()) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.size() && points(player) > 0; slot++) {
            if (inventory.getStack(slot).isOf(BOTTLE)) {
                int levels = player.experienceLevel;
                ProgressAdvancements.grant(player, "other/your_xp_is_safe", "saved"); // first: their reward levels go in the bottle too
                if (levels >= LOTS) {
                    ProgressAdvancements.grant(player, "other/couldve_lost_a_lot", "saved");
                }
                NbtCompound nbt = new NbtCompound();
                nbt.putInt(STORED, (int) Math.min(points(player), Integer.MAX_VALUE));
                ItemStack used = new ItemStack(USED);
                used.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
                inventory.setStack(slot, used);
                player.setExperienceLevel(0);
                player.setExperiencePoints(0); // nothing left to drop as orbs
                return;
            }
        }
    }

    public static int stored(ItemStack stack) {
        return stack.isOf(USED) ? stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt().getInt(STORED, 0) : 0;
    }

    // The thrower gets the points on top of what they have, exactly (orbs would feed Mending first).
    public static void restore(ServerPlayerEntity player, int points) {
        long total = points(player) + points;
        int level = 0;
        for (; total >= toNext(level); level++) {
            total -= toNext(level);
        }
        player.setExperienceLevel(level);
        player.setExperiencePoints((int) total);
    }

    private static long points(PlayerEntity player) {
        long points = Math.round(player.experienceProgress * player.getNextLevelExperience());
        for (int level = 0; level < player.experienceLevel; level++) {
            points += toNext(level);
        }
        return points;
    }

    // The levels these points make from 0.
    private static int levels(long points) {
        int level = 0;
        for (; points >= toNext(level); level++) {
            points -= toNext(level);
        }
        return level;
    }

    private static int toNext(int level) { // vanilla's PlayerEntity.getNextLevelExperience
        return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }
}
