package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.item.SmithingUpgrade;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingBoss;
import fourfootnothing.structuresexpanded.item.SlimeCrown;
import fourfootnothing.structuresexpanded.boss.withered.WitheredBoss;
import fourfootnothing.structuresexpanded.enchant.Deflection;
import fourfootnothing.structuresexpanded.enchant.Featherweight;
import fourfootnothing.structuresexpanded.enchant.Immunity;
import fourfootnothing.structuresexpanded.enchant.StrongLegs;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.item.SnowPiercer;
import fourfootnothing.structuresexpanded.locator.LocatorBooks;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Structure boss loot: replaces their vanilla loot table (called from MobEntityMixin.dropLoot, so doMobLoot still applies).
public class StructureBossDrops {

    private record Drop(Item item, int min, int max) {
    }

    // Enchanted books at a level (min-max of them), dropped at all only with that chance.
    private record Books(RegistryKey<Enchantment> enchantment, int level, int min, int max, float chance) {
        Books(RegistryKey<Enchantment> enchantment, int level, int min, int max) {
            this(enchantment, level, min, max, 1);
        }
    }

    // unique: one named item (item JSON, like /give's components) always dropped as well.
    private record Loot(List<Drop> items, List<Books> books, @Nullable String unique) {
    }

    private static final String BLADE_OF_ALEXNOSEDER = """
            {"id":"minecraft:iron_sword","components":{"minecraft:custom_name":[{"text":"The Blade of Alexnoseder","italic":false,"color":"red"}],\
            "minecraft:lore":[[{"text":"Used in his campaigns across the villagers great plains.","italic":false}],[{"text":"Roaming Red Illagers no longer fight you.","italic":false,"color":"gold"}]],"minecraft:rarity":"epic",\
            "minecraft:item_model":"structuresexpanded:alexnoseder_sword",\
            "minecraft:attribute_modifiers":[{"type":"minecraft:attack_damage","id":"minecraft:base_attack_damage","amount":5.0,"operation":"add_value","slot":"mainhand"},\
            {"type":"minecraft:attack_speed","id":"minecraft:base_attack_speed","amount":-2.769,"operation":"add_value","slot":"mainhand"}],\
            "minecraft:enchantment_glint_override":false,"minecraft:enchantments":{"minecraft:breach":4,"minecraft:knockback":2,"minecraft:sharpness":12,"minecraft:sweeping_edge":5,"minecraft:vanishing_curse":1}}}""";

    private static final String PIGTICUS_AXE = """
            {"id":"minecraft:golden_axe","components":{"minecraft:custom_name":[{"text":"Pigticus's Axe","italic":false,"color":"dark_red"}],\
            "minecraft:lore":[[{"text":"Whoever controls it, wields imaginable loot on kills. ","italic":false}],[{"text":"Drops various amounts of gold on kills.","italic":false,"color":"gold"}]],"minecraft:rarity":"epic",\
            "minecraft:item_model":"structuresexpanded:pigticus_axe",\
            "minecraft:enchantment_glint_override":false,"minecraft:enchantments":{"minecraft:looting":10,"minecraft:unbreaking":3,"minecraft:vanishing_curse":1,"structuresexpanded:axe_throw":1},\
            "minecraft:custom_data":{"structuresexpanded:no_mending":true}}}""";
    private static final String POISON_SPLASH = """
            {"id":"minecraft:splash_potion","components":{"minecraft:potion_contents":{"potion":"minecraft:poison"}}}""";

    private static final String NO_MENDING = "structuresexpanded:no_mending"; // custom data: the anvil won't add Mending

    public static boolean refusesMending(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        return data != null && data.contains(NO_MENDING) && stack.getEnchantments().getEnchantments().stream()
                .anyMatch(enchantment -> enchantment.matchesKey(Enchantments.MENDING));
    }

    // Porky, Piggy and Pigspeare keep their vanilla drops (no entry here).
    private static final Map<String, Loot> LOOT = Map.ofEntries(
            Map.entry(NetherCageBosses.PIGTICUS_TAG, new Loot(List.of(),
                    List.of(new Books(Enchantments.FIRE_PROTECTION, LevelFiveBooks.LEVEL, 1, 3)), PIGTICUS_AXE)),
            Map.entry(GolemBoss.TAG, new Loot(List.of(
                    new Drop(Items.IRON_INGOT, 2, 16), new Drop(Items.IRON_NUGGET, 4, 20), new Drop(Items.IRON_BLOCK, 4, 4),
                    new Drop(Items.CARVED_PUMPKIN, 1, 1), new Drop(Items.POPPY, 1, 1)),
                    List.of(new Books(Enchantments.PROTECTION, LevelFiveBooks.LEVEL, 1, 2)), null)),
            Map.entry(IllagerCampBosses.ALEXNOSEDER_TAG, new Loot(List.of(
                    new Drop(Items.TOTEM_OF_UNDYING, 1, 1), new Drop(Items.EMERALD, 6, 12), new Drop(Items.EMERALD_BLOCK, 2, 4)),
                    List.of(new Books(Deflection.KEY, 1, 1, 2)), BLADE_OF_ALEXNOSEDER)),
            Map.entry(IllagerCampBosses.RAVERPHALAS_TAG, new Loot(List.of(
                    new Drop(Items.SADDLE, 1, 1), new Drop(Items.LEATHER, 12, 24), new Drop(Items.IRON_INGOT, 5, 15)),
                    List.of(new Books(Enchantments.BLAST_PROTECTION, LevelFiveBooks.LEVEL, 1, 2)), null)),
            Map.entry(PupilBoss.TAG, new Loot(List.of(
                    new Drop(Items.ICE, 10, 32), new Drop(Items.PACKED_ICE, 10, 32), new Drop(Items.BLUE_ICE, 10, 32),
                    new Drop(Items.SNOW_BLOCK, 10, 32), new Drop(Items.DIAMOND, 5, 16), new Drop(ModBlocks.ICEOLITE, 8, 12), new Drop(SmithingUpgrade.ICEOLITE.item, 1, 1)),
                    List.of(new Books(PupilBoss.FROSTSPARK, 3, 1, 1), new Books(Featherweight.KEY, 1, 1, 1)), ScoutParties.ILLUSIONER_BANNER)),
            Map.entry(LancasterBoss.TAG, new Loot(List.of(
                    new Drop(Items.EXPERIENCE_BOTTLE, 20, 40), new Drop(Items.GOLD_INGOT, 3, 12), new Drop(Items.LAPIS_LAZULI, 8, 18)),
                    List.of(), null)),
            Map.entry(IllagossaBoss.TAG, new Loot(List.of(new Drop(Items.TOTEM_OF_UNDYING, 1, 1), new Drop(Items.TNT, 6, 12),
                    new Drop(Items.TNT_MINECART, 1, 1), new Drop(Items.TNT_MINECART, 1, 1)), // minecarts don't stack: two drops
                    List.of(new Books(Deflection.KEY, 1, 1, 1), new Books(Enchantments.FEATHER_FALLING, LevelFiveBooks.FEATHER_FALLING_SIX, 1, 1)), null)),
            Map.entry(WitheredBoss.TAG, new Loot(List.of(new Drop(Items.NETHERITE_SCRAP, 0, 3), new Drop(Items.WITHER_SKELETON_SKULL, 1, 1),
                    new Drop(Items.COAL, 5, 15), new Drop(Items.BONE, 8, 12)), List.of(new Books(Immunity.KEY, 1, 1, 1, 0.1F)), null)), // + 10-20 levels of XP (WitheredBoss)
            Map.entry(IllusionerBoss.TAG, new Loot(List.of( // + 100 levels of XP (IllusionerBoss)
                    new Drop(Items.ICE, 20, 64), new Drop(Items.PACKED_ICE, 20, 64), new Drop(Items.BLUE_ICE, 20, 64), new Drop(Items.SNOWBALL, 8, 16),
                    new Drop(Items.SNOW_BLOCK, 8, 16), new Drop(Items.LAPIS_LAZULI, 16, 32), new Drop(Items.DIAMOND, 8, 16), new Drop(ModBlocks.ICEOLITE, 12, 48),
                    new Drop(SmithingUpgrade.ICEOLITE.item, 1, 1)),
                    List.of(new Books(PupilBoss.FROSTSPARK, 3, 1, 1), new Books(Featherweight.KEY, 1, 1, 1), new Books(Enchantments.FROST_WALKER, 2, 1, 1),
                            new Books(Immunity.KEY, 1, 1, 1, 1 / 3F)),
                    SnowPiercer.STACK)),
            Map.entry(MotherSpiderBoss.TAG, new Loot(List.of(new Drop(Items.STRING, 2, 8), new Drop(Items.COBWEB, 7, 16), new Drop(Items.SPIDER_EYE, 3, 6),
                    new Drop(Items.FERMENTED_SPIDER_EYE, 0, 2)), List.of(new Books(StrongLegs.KEY, 1, 1, 1), new Books(Enchantments.BANE_OF_ARTHROPODS, 5, 1, 1)), POISON_SPLASH)),
            Map.entry(SlimeKingBoss.TAG, new Loot(List.of(new Drop(Items.SLIME_BALL, 8, 32), new Drop(Items.SLIME_BLOCK, 12, 24), new Drop(Items.GOLD_INGOT, 8, 12), new Drop(SlimeCrown.ITEM, 1, 1)), List.of(), null))
    );

    // Bosses that also drop a locator book: Illagossa the Illager Camp's, the Illusioner's Pupil the Ice Spire's (its recipe unlocks on
    // finding an ice spire).
    private static final Map<String, String> LOCATORS = Map.of(IllagossaBoss.TAG, IllagossaBoss.LOCATOR, PupilBoss.TAG, "ice_spire_locator");

    // One line of a boss's loot for the Book of Exploration's boss pages: the item and how many drop.
    public record Shown(ItemStack stack, int min, int max, float chance) {
        public Shown(ItemStack stack, int min, int max) {
            this(stack, min, max, 1);
        }
    }

    // What a boss drops (all of it, every kill); empty for a tag without loot here.
    public static List<Shown> shown(RegistryWrapper.WrapperLookup registries, String tag) {
        Loot loot = LOOT.get(tag);
        List<Shown> shown = new ArrayList<>();
        if (loot == null) {
            return shown;
        }
        for (Drop drop : loot.items()) {
            Shown last = shown.isEmpty() ? null : shown.getLast();
            if (last != null && last.stack().isOf(drop.item())) { // two drops of one unstackable item (Illagossa's minecarts) show as one line
                shown.set(shown.size() - 1, new Shown(last.stack(), last.min() + drop.min(), last.max() + drop.max()));
            } else {
                shown.add(new Shown(new ItemStack(drop.item()), drop.min(), drop.max()));
            }
        }
        loot.books().forEach(books -> shown.add(new Shown(LevelFiveBooks.book(registries, books.enchantment(), books.level()), books.min(), books.max(), books.chance())));
        if (loot.unique() != null) {
            ItemStack.CODEC.parse(registries.getOps(JsonOps.INSTANCE), JsonParser.parseString(loot.unique())).result()
                    .ifPresent(stack -> shown.add(new Shown(stack, 1, 1)));
        }
        String locator = LOCATORS.get(tag);
        if (locator != null) {
            LocatorBooks.stack(locator).ifPresent(stack -> shown.add(new Shown(stack, 1, 1)));
        }
        return shown;
    }

    // True if the mob is a structure boss (its loot was dropped here instead). The Pupil's and The Illusioner's loot comes later,
    // out of their ice cube (PupilDeath).
    public static boolean drop(ServerWorld world, MobEntity mob) {
        StructureBosses.Spec spec = StructureBosses.spec(mob);
        if (spec == StructureBosses.PUPIL || spec == StructureBosses.ILLUSIONER) {
            return true;
        }
        List<ItemStack> stacks = spec == null ? null : stacks(world, spec.tag());
        if (stacks == null) {
            return false;
        }
        stacks.forEach(stack -> mob.dropStack(world, stack));
        return true;
    }

    // A boss's rolled loot, or null if it keeps its vanilla drops.
    @Nullable
    public static List<ItemStack> stacks(ServerWorld world, String tag) {
        Loot loot = LOOT.get(tag);
        if (loot == null) {
            return null;
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (Drop drop : loot.items()) {
            stacks.add(new ItemStack(drop.item(), MathHelper.nextBetween(world.getRandom(), drop.min(), drop.max())));
        }
        for (Books books : loot.books()) {
            int count = world.getRandom().nextFloat() < books.chance() ? MathHelper.nextBetween(world.getRandom(), books.min(), books.max()) : 0;
            for (int i = 0; i < count; i++) {
                stacks.add(LevelFiveBooks.book(world.getRegistryManager(), books.enchantment(), books.level()));
            }
        }
        String locator = LOCATORS.get(tag);
        if (locator != null) { // + a locator book (Illagossa: her 50 levels of XP are in IllagossaBoss)
            LocatorBooks.stack(locator).ifPresent(stacks::add);
        }
        if (loot.unique() != null) {
            ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), JsonParser.parseString(loot.unique()))
                    .resultOrPartial(error -> Structuresexpanded.LOGGER.error("Bad unique boss drop: {}", error)) // logged, not a crash on the kill
                    .ifPresent(stacks::add);
        }
        return stacks;
    }
}
