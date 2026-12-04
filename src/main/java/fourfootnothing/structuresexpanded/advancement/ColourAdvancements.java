package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.passive.AxolotlEntity;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.CatVariants;
import net.minecraft.entity.passive.FoxEntity;
import net.minecraft.entity.passive.FrogEntity;
import net.minecraft.entity.passive.FrogVariants;
import net.minecraft.entity.passive.HappyGhastEntity;
import net.minecraft.entity.passive.HorseColor;
import net.minecraft.entity.passive.HorseEntity;
import net.minecraft.entity.passive.LlamaEntity;
import net.minecraft.entity.passive.MooshroomEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.PolarBearEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.entity.passive.StriderEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.item.equipment.trim.ArmorTrimMaterial;
import net.minecraft.item.equipment.trim.ArmorTrimMaterials;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.structure.StructureKeys;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

// The Colours! branch's outfits (Gloomy Grey is plain JSON), checked every quarter second. Feeling A Bit Blue is checked when a blue egg
// hits (EggEntityMixin), before vanilla drops the shoulder parrots.
public final class ColourAdvancements {

    private static final int INTERVAL = 5, LEASH_REACH = 16;
    private static final int GEODE_REACH = 6, GEODE_BLOCKS = 16; // amethyst blocks within reach that make a geode
    private static final int GREEN = 0x5E7C16, RED = 0xB02E26, WHITE = 0xF9FFFE, PINK = 0xF38BAA, ORANGE = 0xF9801D, PURPLE = 0x8932B8; // one dye on undyed leather
    private static final List<EquipmentSlot> ARMOUR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final List<Item> LEATHER = List.of(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS);

    private ColourAdvancements() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % INTERVAL == 0) {
                server.getPlayerManager().getPlayerList().forEach(ColourAdvancements::check);
            }
        });
    }

    private static void check(ServerPlayerEntity player) {
        if (pink(player)) {
            grant(player, "pink");
        }
        if (orange(player)) {
            grant(player, "orange_you_glad");
        }
        if (purple(player)) {
            grant(player, "the_purple_perp");
        }
        if (yellow(player)) {
            grant(player, "yelling_yellow");
        }
        if (green(player)) {
            grant(player, "just_look_at_the_greenery");
        }
        if (brown(player)) {
            grant(player, "bit_of_brown");
        }
        if (red(player)) {
            grant(player, "red_with_rage");
        }
        if (black(player)) {
            grant(player, "in_the_blackest_nights");
        }
        if (white(player)) {
            grant(player, "bright_white");
        }
    }

    public static void blueEgg(ServerPlayerEntity player) {
        if (wearing(player, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS) && holding(player, Items.BLUE_CANDLE)
                && in(player, BiomeKeys.FROZEN_OCEAN, BiomeKeys.DEEP_FROZEN_OCEAN) && parrot(player, ParrotEntity.Variant.BLUE)) {
            grant(player, "feeling_a_bit_blue");
        }
    }

    private static boolean pink(ServerPlayerEntity player) {
        return holding(player, Items.PINK_TULIP) && ARMOUR.stream().allMatch(slot -> leather(player, slot, PINK, null)) && in(player, BiomeKeys.CHERRY_GROVE)
                && player.getVehicle() instanceof PigEntity pig && pig.getBlockStateAtPos().isOf(Blocks.PINK_PETALS)
                && leashed(player, AxolotlEntity.class, axolotl -> axolotl.getVariant() == AxolotlEntity.Variant.LUCY);
    }

    private static boolean orange(ServerPlayerEntity player) {
        return player.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.CARVED_PUMPKIN) && holding(player, Items.RESIN_BRICK)
                && ARMOUR.stream().skip(1).allMatch(slot -> leather(player, slot, ORANGE, null))
                && player.getVehicle() instanceof AbstractBoatEntity boat && boat.getType() == EntityType.ACACIA_BOAT
                && player.getWorld().getBiome(player.getBlockPos()).isIn(BiomeTags.IS_SAVANNA)
                && leashed(player, FrogEntity.class, frog -> frog.getVariant().matchesKey(FrogVariants.TEMPERATE))
                && leashed(player, FoxEntity.class, fox -> fox.getVariant() == FoxEntity.Variant.RED && fox.getMainHandStack().isOf(Items.CARROT));
    }

    private static boolean purple(ServerPlayerEntity player) {
        return holding(player, Items.POPPED_CHORUS_FRUIT) && ARMOUR.stream().allMatch(slot -> leather(player, slot, PURPLE, ArmorTrimMaterials.AMETHYST))
                && !player.getWorld().getEntitiesByClass(ShulkerEntity.class, player.getBoundingBox().offset(0, -0.5, 0),
                        shulker -> Math.abs(shulker.getBoundingBox().maxY - player.getY()) < 0.1).isEmpty()
                && geode(player);
    }

    // Absorption I: a golden apple's (an enchanted one gives IV, a totem II).
    private static boolean yellow(ServerPlayerEntity player) {
        StatusEffectInstance absorption = player.getStatusEffect(StatusEffects.ABSORPTION);
        return wearing(player, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS) && holding(player, Items.DANDELION)
                && absorption != null && absorption.getAmplifier() == 0 && in(player, BiomeKeys.SUNFLOWER_PLAINS)
                && player.getVehicle() instanceof Entity camel && camel.getType() == EntityType.CAMEL && under(camel).isOf(Blocks.HONEY_BLOCK)
                && leashed(player, BeeEntity.class);
    }

    private static boolean green(ServerPlayerEntity player) {
        return player.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.TURTLE_HELMET) && holding(player, Items.BAMBOO)
                && ARMOUR.stream().skip(1).allMatch(slot -> leather(player, slot, GREEN, ArmorTrimMaterials.EMERALD))
                && parrot(player, ParrotEntity.Variant.GREEN) && under(player).isOf(Blocks.MELON);
    }

    private static boolean brown(ServerPlayerEntity player) {
        return wearing(player, LEATHER.get(0), LEATHER.get(1), LEATHER.get(2), LEATHER.get(3)) && holding(player, Items.COCOA_BEANS)
                && player.getVehicle() instanceof LlamaEntity llama && llama.getVariant() == LlamaEntity.Variant.BROWN
                && llama.getVehicle() instanceof AbstractBoatEntity boat && boat.getType() == EntityType.DARK_OAK_BOAT && under(boat).isOf(Blocks.COARSE_DIRT)
                && boat.getPassengerList().stream().anyMatch(rider -> rider instanceof MooshroomEntity cow && cow.getVariant() == MooshroomEntity.Variant.BROWN)
                && in(player, BiomeKeys.OLD_GROWTH_PINE_TAIGA, BiomeKeys.OLD_GROWTH_SPRUCE_TAIGA);
    }

    private static boolean red(ServerPlayerEntity player) {
        return holding(player, Items.REDSTONE) && ARMOUR.stream().allMatch(slot -> leather(player, slot, RED, ArmorTrimMaterials.REDSTONE))
                && player.getVehicle() instanceof StriderEntity strider
                && strider.getWorld().getFluidState(BlockPos.ofFloored(strider.getX(), strider.getY() - 0.2, strider.getZ())).isIn(FluidTags.LAVA)
                && leashed(player, MooshroomEntity.class);
    }

    private static boolean black(ServerPlayerEntity player) {
        return wearing(player, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS) && holding(player, Items.INK_SAC)
                && player.getVehicle() instanceof HorseEntity horse && horse.getHorseColor() == HorseColor.BLACK && under(horse).isOf(Blocks.DRAGON_EGG)
                && leashed(player, CatEntity.class, cat -> cat.getVariant().matchesKey(CatVariants.ALL_BLACK) || cat.getVariant().matchesKey(CatVariants.BLACK))
                && player.getWorld() instanceof ServerWorld world
                && world.getStructureAccessor().getStructureContaining(player.getBlockPos(), entry -> entry.matchesKey(StructureKeys.BASTION_REMNANT)).hasChildren();
    }

    private static boolean white(ServerPlayerEntity player) {
        return holding(player, Items.SNOWBALL) && ARMOUR.stream().allMatch(slot -> leather(player, slot, WHITE, null))
                && player.getVehicle() instanceof HappyGhastEntity ghast && ghast.getEquippedStack(EquipmentSlot.BODY).isOf(Items.WHITE_HARNESS)
                && in(player, BiomeKeys.SNOWY_SLOPES) && leashed(player, SnowGolemEntity.class, golem -> !golem.hasPumpkin()) && leashed(player, PolarBearEntity.class)
                && leashed(player, FoxEntity.class, fox -> fox.getVariant() == FoxEntity.Variant.SNOW);
    }

    private static boolean wearing(ServerPlayerEntity player, Item head, Item chest, Item legs, Item feet) {
        return player.getEquippedStack(EquipmentSlot.HEAD).isOf(head) && player.getEquippedStack(EquipmentSlot.CHEST).isOf(chest)
                && player.getEquippedStack(EquipmentSlot.LEGS).isOf(legs) && player.getEquippedStack(EquipmentSlot.FEET).isOf(feet);
    }

    // The slot's leather piece, dyed this colour, with this trim material (null: any or none).
    private static boolean leather(ServerPlayerEntity player, EquipmentSlot slot, int colour, @Nullable RegistryKey<ArmorTrimMaterial> material) {
        ItemStack stack = player.getEquippedStack(slot);
        DyedColorComponent dyed = stack.get(DataComponentTypes.DYED_COLOR);
        ArmorTrim trim = stack.get(DataComponentTypes.TRIM);
        return stack.isOf(LEATHER.get(ARMOUR.indexOf(slot))) && dyed != null && dyed.rgb() == colour && (material == null || trim != null && trim.material().matchesKey(material));
    }

    private static boolean holding(ServerPlayerEntity player, Item item) {
        return player.getMainHandStack().isOf(item) && player.getOffHandStack().isOf(item);
    }

    @SafeVarargs
    private static boolean in(ServerPlayerEntity player, RegistryKey<Biome>... biomes) {
        RegistryEntry<Biome> biome = player.getWorld().getBiome(player.getBlockPos());
        return Stream.of(biomes).anyMatch(biome::matchesKey);
    }

    // Enough amethyst (blocks or budding) round the player: geodes are a feature, not a structure.
    private static boolean geode(ServerPlayerEntity player) {
        int found = 0;
        for (BlockPos pos : BlockPos.iterateOutwards(player.getBlockPos(), GEODE_REACH, GEODE_REACH, GEODE_REACH)) {
            BlockState state = player.getWorld().getBlockState(pos);
            if ((state.isOf(Blocks.AMETHYST_BLOCK) || state.isOf(Blocks.BUDDING_AMETHYST)) && ++found >= GEODE_BLOCKS) {
                return true;
            }
        }
        return false;
    }

    // The block an entity stands on (a honey block's top is under a full block's).
    private static BlockState under(Entity entity) {
        return entity.getWorld().getBlockState(BlockPos.ofFloored(entity.getX(), entity.getY() - 0.2, entity.getZ()));
    }

    // A mob of this kind on the player's lead.
    private static boolean leashed(ServerPlayerEntity player, Class<? extends MobEntity> type) {
        return leashed(player, type, mob -> true);
    }

    private static <T extends MobEntity> boolean leashed(ServerPlayerEntity player, Class<T> type, Predicate<T> which) {
        return !player.getWorld().getEntitiesByClass(type, player.getBoundingBox().expand(LEASH_REACH), mob -> mob.getLeashHolder() == player && which.test(mob)).isEmpty();
    }

    private static boolean parrot(ServerPlayerEntity player, ParrotEntity.Variant variant) {
        return Stream.of(player.getShoulderEntityLeft(), player.getShoulderEntityRight())
                .anyMatch(nbt -> nbt.getString("id", "").equals("minecraft:parrot") && nbt.getInt("Variant", -1) == variant.getIndex());
    }

    private static void grant(ServerPlayerEntity player, String name) {
        ProgressAdvancements.grant(player, "collection/" + name, "done");
    }
}
