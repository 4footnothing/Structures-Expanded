package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.equipment.trim.ArmorTrim;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Optional;

// Tried On Everything: one criterion per trim pattern and material, "coast_iron", granted while a worn piece has that trim.
// Matching Outfits: riding a horse whose armour is the same kind (equipment asset) as all four of the rider's pieces. Checked every second.
public final class OutfitAdvancements {

    private static final String TRIED = "armour/tried_on_everything", MATCHING = "armour/matching_outfits";
    private static final List<EquipmentSlot> PIECES = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private OutfitAdvancements() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(OutfitAdvancements::checkCriteria);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 == 15) {
                server.getPlayerManager().getPlayerList().forEach(OutfitAdvancements::check);
            }
        });
    }

    private static void check(ServerPlayerEntity player) {
        for (EquipmentSlot slot : PIECES) {
            ArmorTrim trim = player.getEquippedStack(slot).get(DataComponentTypes.TRIM);
            if (trim != null) {
                ProgressAdvancements.grant(player, TRIED, name(trim.pattern().getKey().orElseThrow().getValue().getPath(), trim.material().getKey().orElseThrow().getValue().getPath()));
            }
        }
        if (player.getVehicle() instanceof AbstractHorseEntity horse && asset(horse.getBodyArmor()).isPresent()
                && PIECES.stream().allMatch(slot -> asset(player.getEquippedStack(slot)).equals(asset(horse.getBodyArmor())))) {
            ProgressAdvancements.grant(player, MATCHING, "matched");
        }
    }

    private static Optional<?> asset(ItemStack stack) {
        EquippableComponent equippable = stack.get(DataComponentTypes.EQUIPPABLE);
        return equippable == null ? Optional.empty() : equippable.assetId();
    }

    private static String name(String pattern, String material) {
        return pattern + "_" + material;
    }

    // Every pattern with every material the server has, against the JSON's list.
    private static void checkCriteria(MinecraftServer server) {
        var registries = server.getRegistryManager();
        List<String> all = registries.getOrThrow(RegistryKeys.TRIM_PATTERN).getIds().stream().flatMap(pattern -> registries.getOrThrow(RegistryKeys.TRIM_MATERIAL).getIds().stream()
                .map(material -> name(pattern.getPath(), material.getPath()))).toList();
        ProgressAdvancements.checkCriteria(server, TRIED, all);
    }
}
