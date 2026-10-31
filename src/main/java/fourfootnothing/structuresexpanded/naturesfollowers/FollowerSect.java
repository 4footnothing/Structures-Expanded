package fourfootnothing.structuresexpanded.naturesfollowers;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.entry.RegistryEntry;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

// What sets Nature's Followers' sects apart. Tags: what marks a sect's zombies in its template. glows: a lit crown, and their hits make players
// glow. Speed and damage: x a zombie's normal speed, x what their hits would do. Helmet: the custom data on a player's drop and what it gives.
public enum FollowerSect {

    GLOW_BERRY(Set.of("natures_followers_glow-berry", "natures_followers_glow_berry"), "structuresexpanded:entities/natures_followers_glow_berry", "faction/youre_glowing",
            0xF9A03F, Items.GLOW_BERRIES, true, 40, 1, 1, "structuresexpanded:glow_berry_helmet", List.of(StatusEffects.HEALTH_BOOST, StatusEffects.REGENERATION)),
    APPLE(Set.of("natures_followers_apple"), "structuresexpanded:entities/natures_followers_apple", "faction/an_apple_a_day",
            0xC8282A, Items.APPLE, false, 48, 0.8, 1.3F, "structuresexpanded:apple_helmet", List.of(StatusEffects.STRENGTH));

    final Set<String> tags;
    final String lootTable;
    final String advancement;
    final int helmetColour;
    final Item crown;
    final boolean glows;
    final double health;
    final double speed;
    final float damage;
    final String helmet;
    final List<RegistryEntry<StatusEffect>> helmetEffects;

    FollowerSect(Set<String> tags, String lootTable, String advancement, int helmetColour, Item crown, boolean glows, double health, double speed, float damage,
                 String helmet, List<RegistryEntry<StatusEffect>> helmetEffects) {
        this.tags = tags;
        this.lootTable = lootTable;
        this.advancement = advancement;
        this.helmetColour = helmetColour;
        this.crown = crown;
        this.glows = glows;
        this.health = health;
        this.speed = speed;
        this.damage = damage;
        this.helmet = helmet;
        this.helmetEffects = helmetEffects;
    }

    public String advancement() {
        return advancement;
    }

    String crownTag() {
        return "natures_followers_crown_" + name().toLowerCase();
    }

    @Nullable
    public static FollowerSect of(Entity entity) {
        for (FollowerSect sect : values()) {
            if (entity.getCommandTags().stream().anyMatch(sect.tags::contains)) {
                return sect;
            }
        }
        return null;
    }

    // A template's saved entity (StructureEntityFixes).
    @Nullable
    public static FollowerSect of(NbtCompound nbt) {
        if (nbt.getString("id", "").equals("minecraft:zombie")) {
            for (FollowerSect sect : values()) {
                if (nbt.getListOrEmpty("Tags").stream().anyMatch(tag -> tag.asString().filter(sect.tags::contains).isPresent())) {
                    return sect;
                }
            }
        }
        return null;
    }

    // Whose helmet this wearer has on.
    @Nullable
    public static FollowerSect worn(LivingEntity wearer) {
        NbtComponent data = wearer.getEquippedStack(EquipmentSlot.HEAD).get(DataComponentTypes.CUSTOM_DATA);
        if (data != null) {
            for (FollowerSect sect : values()) {
                if (data.contains(sect.helmet)) {
                    return sect;
                }
            }
        }
        return null;
    }

    public String lootTable() {
        return lootTable;
    }
}
