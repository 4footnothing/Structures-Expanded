package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;

import java.util.Map;

// Copperca's gear and name visibility while a trial hides him, saved on him. Trials aren't saved, so after leaving the
// world (or unloading him) mid-trial he loads back visible and wearing his gear instead of staying invisible for good.
public class CoppercaHiddenGear {

    private record Hidden(Map<EquipmentSlot, ItemStack> gear, boolean nameVisible) {
        static final Codec<Hidden> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(EquipmentSlot.CODEC, ItemStack.CODEC).fieldOf("gear").forGetter(Hidden::gear),
                Codec.BOOL.fieldOf("name_visible").forGetter(Hidden::nameVisible)
        ).apply(instance, Hidden::new));
    }

    private static final AttachmentType<Hidden> HIDDEN = AttachmentRegistry.createPersistent(Structuresexpanded.id("copperca_hidden"), Hidden.CODEC);

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!(entity instanceof LivingEntity copperca) || !CoppercaOrbitEvents.isCopperca(copperca) || CoppercaTrials.isActive(copperca.getUuid())
                    || CoppercaSave.hidden(copperca)) { // a saved trial hid him: it goes on
                return;
            }
            if (copperca.hasAttached(HIDDEN)) {
                restore(copperca);
            } else if (copperca.hasStatusEffect(StatusEffects.INVISIBILITY)) {
                makeVisible(copperca); // hidden by a trial before this fix: his gear wasn't saved, but he can be seen again
            }
        });
    }

    // Called as a trial hides him (his gear already taken off).
    static void save(LivingEntity copperca, Map<EquipmentSlot, ItemStack> gear, boolean nameVisible) {
        copperca.setAttached(HIDDEN, new Hidden(Map.copyOf(gear), nameVisible));
    }

    // Gear back on and visible again, exactly as before the trial hid him.
    static void restore(LivingEntity copperca) {
        Hidden hidden = copperca.removeAttached(HIDDEN);
        if (hidden == null) {
            return;
        }
        boolean wasSilent = copperca.isSilent();
        copperca.setSilent(true); // no equip sounds
        hidden.gear().forEach(copperca::equipStack);
        copperca.setSilent(wasSilent);
        copperca.setCustomNameVisible(hidden.nameVisible());
        makeVisible(copperca);
    }

    private static void makeVisible(LivingEntity copperca) {
        copperca.removeStatusEffect(StatusEffects.INVISIBILITY);
        copperca.setInvisible(false);
    }
}
