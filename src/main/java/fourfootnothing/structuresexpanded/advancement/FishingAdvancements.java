package fourfootnothing.structuresexpanded.advancement;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.FishEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Collection;
import java.util.Set;

// The Let's Go Fishing branch's code-counted parts: junk fished up (Ocean Cleanup's count, vanilla's junk table; an enchanted rod or
// boots are treasure), a mob pulled in (Come Here; a flying one: Flying Fish; not a fish: What Type Of Fish Is This?), a pig tempted by a carrot on a stick (Caught A Pig!).
// The rest are vanilla criteria and stats (fishing_rod_hooked, fish caught).
public final class FishingAdvancements {

    private static final Set<Item> JUNK = Set.of(Items.LILY_PAD, Items.LEATHER_BOOTS, Items.LEATHER, Items.BONE, Items.POTION, Items.STRING, Items.FISHING_ROD,
            Items.BOWL, Items.STICK, Items.INK_SAC, Items.TRIPWIRE_HOOK, Items.ROTTEN_FLESH, Items.BAMBOO);
    private static final Set<EntityType<?>> FLYING = Set.of(EntityType.BAT, EntityType.BEE, EntityType.PARROT, EntityType.ALLAY, EntityType.VEX, EntityType.BLAZE,
            EntityType.GHAST, EntityType.HAPPY_GHAST, EntityType.PHANTOM, EntityType.WITHER, EntityType.ENDER_DRAGON);

    private FishingAdvancements() {
    }

    // A rod reeled in (FishingRodHookedCriterionMixin): what it caught, or the mob on the hook.
    public static void reeled(ServerPlayerEntity player, Entity hooked, Collection<ItemStack> caught) {
        int junk = caught.stream().filter(stack -> JUNK.contains(stack.getItem()) && !stack.hasEnchantments() && !stack.contains(DataComponentTypes.STORED_ENCHANTMENTS))
                .mapToInt(ItemStack::getCount).sum();
        if (junk > 0) {
            player.increaseStat(ProgressAdvancements.JUNK_FISHED, junk);
        }
        if (hooked instanceof MobEntity) {
            ProgressAdvancements.grant(player, "fishing/come_here", "pulled");
        }
        if (hooked != null && FLYING.contains(hooked.getType())) {
            ProgressAdvancements.grant(player, "fishing/flying_fish", "pulled");
        }
        if (hooked instanceof MobEntity && !(hooked instanceof FishEntity)) {
            ProgressAdvancements.grant(player, "fishing/what_type_of_fish_is_this", "hooked");
        }
    }

    // A pig started following a player (TemptGoalMixin): with a carrot on a stick in hand, they lured it.
    public static void tempted(MobEntity mob, ServerPlayerEntity player) {
        if (mob instanceof PigEntity && (player.getMainHandStack().isOf(Items.CARROT_ON_A_STICK) || player.getOffHandStack().isOf(Items.CARROT_ON_A_STICK))) {
            ProgressAdvancements.grant(player, "fishing/caught_a_pig", "lured");
        }
    }
}
