package fourfootnothing.structuresexpanded.advancement;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.stat.Stats;
import net.minecraft.util.ActionResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

// Getting Bulky: any piece of armour crafted (vanilla's crafted counts: crafting and smithing tables), checked every second.
// On To Display: the tick after a player uses an armour stand, it wears a helmet, chestplate, leggings and boots.
// The rest of the branch is plain JSON (inventory_changed, tick with equipment).
public final class ArmourAdvancements {

    private static final int INTERVAL = 20;
    private static final Map<EquipmentSlot, TagKey<Item>> PIECES = Map.of(EquipmentSlot.HEAD, ItemTags.HEAD_ARMOR, EquipmentSlot.CHEST, ItemTags.CHEST_ARMOR,
            EquipmentSlot.LEGS, ItemTags.LEG_ARMOR, EquipmentSlot.FEET, ItemTags.FOOT_ARMOR);

    private record Dressing(ServerPlayerEntity player, ArmorStandEntity stand) {
    }

    private static final List<Dressing> DRESSED = new ArrayList<>();

    private ArmourAdvancements() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity server && entity instanceof ArmorStandEntity stand) {
                DRESSED.add(new Dressing(server, stand)); // the stand takes the piece after this event
            }
            return ActionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Dressing dressing : DRESSED) {
                if (PIECES.entrySet().stream().allMatch(piece -> dressing.stand().getEquippedStack(piece.getKey()).isIn(piece.getValue()))) {
                    ProgressAdvancements.grant(dressing.player(), "armour/on_to_display", "displayed");
                }
            }
            DRESSED.clear();
            if (server.getTicks() % INTERVAL == INTERVAL / 4) {
                server.getPlayerManager().getPlayerList().forEach(ArmourAdvancements::checkCrafted);
            }
        });
    }

    private static void checkCrafted(ServerPlayerEntity player) {
        if (!ProgressAdvancements.done(player, "armour/getting_bulky") && PIECES.values().stream().anyMatch(tag ->
                StreamSupport.stream(Registries.ITEM.iterateEntries(tag).spliterator(), false).map(RegistryEntry::value)
                        .anyMatch(item -> player.getStatHandler().getStat(Stats.CRAFTED.getOrCreateStat(item)) > 0))) {
            ProgressAdvancements.grant(player, "armour/getting_bulky", "crafted");
        }
    }
}
