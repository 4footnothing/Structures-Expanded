package fourfootnothing.structuresexpanded.boss.copperca;

import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.util.math.random.Random;

import java.util.List;
import java.util.Optional;

// Arrows of Degradation (0:10 and 0:30, dark oxidised copper tip): no recipe, no potion; only dropped by Copperca's copper skeletons
// when a player kills them. Tipped arrows give 1/8 of their effect's duration, so the stored effect lasts 8x as long.
public class DegradationArrows {

    private static final int COLOUR = 0x3E7A68; // dark oxidised copper
    private static final float SHORT_CHANCE = 0.25F, LONG_CHANCE = 0.08F;

    public static ItemStack arrow(int seconds, int count) {
        ItemStack stack = new ItemStack(Items.TIPPED_ARROW, count);
        stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(Optional.empty(), Optional.of(COLOUR),
                List.of(new StatusEffectInstance(ModEffects.DEGRADATION, seconds * 20 * 8)), Optional.of("degradation")));
        return stack;
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(arrow(10, 1));
            entries.add(arrow(30, 1));
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof SkeletonEntity skeleton && skeleton.getCommandTags().contains(CoppercaMinions.MINION_TAG)
                    && context.get(LootContextParameters.LAST_DAMAGE_PLAYER) != null) {
                Random random = context.getRandom();
                if (random.nextFloat() < SHORT_CHANCE) {
                    drops.add(arrow(10, 1 + random.nextInt(2)));
                }
                if (random.nextFloat() < LONG_CHANCE) {
                    drops.add(arrow(30, 1));
                }
            }
        });
    }
}
