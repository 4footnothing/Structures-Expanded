package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.mixin.entity.MobEntityAccessor;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.ServerWorldAccess;

import java.util.Optional;

// Mining mobs: some zombies and skeletons spawning naturally inside a mineshaft wear full gold armour (zombies also get a gold sword,
// skeletons keep their bow). The gear drops like vanilla equipment (8.5% a piece, worn); their loot table
// (loot_table/entities/mining_<mob>) adds coal, torches and now and then gold nuggets. Kills count towards
// Breaking Up The Mining Union (ProgressAdvancements.MINING_MOBS).
public class MiningMobs {

    public static final String TAG = "mining_mob";
    private static final float CHANCE = 0.4F; // of the zombies and skeletons spawning in a mineshaft

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getAttacker() instanceof ServerPlayerEntity player && entity.getCommandTags().contains(TAG)) {
                ProgressAdvancements.miningMobKilled(player);
            }
        });
    }

    // From ZombieEntityMixin / AbstractSkeletonEntityMixin, after vanilla's spawn setup. True if it became a mining mob.
    public static boolean spawned(MobEntity mob, ServerWorldAccess world, SpawnReason reason) {
        boolean zombie = mob.getType() == EntityType.ZOMBIE;
        if (reason != SpawnReason.NATURAL || !(zombie || mob.getType() == EntityType.SKELETON) || mob.getRandom().nextFloat() >= CHANCE
                || !world.toServerWorld().getStructureAccessor().getStructureContaining(mob.getBlockPos(), StructureTags.MINESHAFT).hasChildren()) {
            return false;
        }
        mob.addCommandTag(TAG);
        mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        mob.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        mob.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
        mob.equipStack(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        if (zombie) {
            mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        }
        ((MobEntityAccessor) mob).structuresexpanded$setLootTable(Optional.of(RegistryKey.of(RegistryKeys.LOOT_TABLE, Structuresexpanded.id("entities/mining_" + (zombie ? "zombie" : "skeleton")))));
        return true;
    }
}
