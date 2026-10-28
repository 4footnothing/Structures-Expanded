package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Property;

import java.util.Collections;

// Replant (hoes, I-III; data/structuresexpanded/enchantment/replant.json, recipe replant_book): a crop broken with the hoe drops its
// loot as usual (Fortune included) and is planted again at age 0. I: 50% chance, II: 75%, III: always.
public class Replant {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("replant"));

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world.isClient() || !(state.isIn(BlockTags.CROPS) || state.isOf(Blocks.NETHER_WART) || state.isOf(Blocks.COCOA))) {
                return;
            }
            ItemStack hoe = player.getMainHandStack(); // empty if the hit broke it: no replant then
            int level = hoe.isIn(ItemTags.HOES) ? EnchantLevels.level(hoe, KEY) : 0;
            if (level == 0 || world.getRandom().nextFloat() >= 0.25F + 0.25F * level) {
                return;
            }
            BlockState seedling = young(state);
            if (world.isAir(pos) && seedling.canPlaceAt(world, pos)) {
                world.setBlockState(pos, seedling); // keeps cocoa's facing; a pitcher crop's top half can't stand alone, so it's skipped
            }
        });
    }

    private static BlockState young(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntProperty age && age.getName().equals("age")) {
                return state.with(age, Collections.min(age.getValues()));
            }
        }
        return state;
    }
}
