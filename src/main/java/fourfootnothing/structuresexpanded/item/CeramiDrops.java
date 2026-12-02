package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.enchant.LootingDrops;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

import java.util.List;

// Husks drop 0-2 cerami (+0-1 a Looting level), plain husks only in desert biomes (desert, oasis, desert caves); red husks (badlands,
// red desert caves) anywhere. Desert / mesa ruin chests have theirs in loot_table/chests/ruin/ruin_*.
public class CeramiDrops {

    private static final List<RegistryKey<Biome>> DESERTS = List.of(BiomeKeys.DESERT, ModBiomes.OASIS, ModBiomes.DESERT_CAVES);

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            Entity entity = context.get(LootContextParameters.THIS_ENTITY);
            if (!(entity instanceof HuskEntity) || entity.getType() == EntityType.HUSK && DESERTS.stream().noneMatch(entity.getWorld().getBiome(entity.getBlockPos())::matchesKey)) {
                return;
            }
            int count = context.getRandom().nextInt(3) + LootingDrops.extra(context);
            if (count > 0) {
                drops.add(new ItemStack(ModBlocks.CERAMI, count));
            }
        });
    }
}
