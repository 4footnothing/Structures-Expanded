package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.world.ModBiomes;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.ServerWorldAccess;

// Red husks (entity structuresexpanded:red_husk): a husk under its own type with a red desert look (client/render/RedHuskRenderer). They
// take the husks' and zombies' place in the red desert caves' spawns (that biome's JSON); loot_table/entities/red_husk = the husk's
// plus redstone now and then (6%, +2% a Looting level, 1-3). Husks themselves may spawn out of the sky's sight in the desert caves
// (HuskEntityMixin), red husks wherever it's dark.
public class RedHusks {

    private static final RegistryKey<EntityType<?>> KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Structuresexpanded.id("red_husk"));
    public static final EntityType<HuskEntity> TYPE = Registry.register(Registries.ENTITY_TYPE, KEY,
            EntityType.Builder.<HuskEntity>create(HuskEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.95F).eyeHeight(1.74F)
                    .passengerAttachments(2.075F).vehicleAttachment(-0.7F).maxTrackingRange(8).build(KEY)); // a husk's

    public static void register() {
        FabricDefaultAttributeRegistry.register(TYPE, ZombieEntity.createZombieAttributes());
        SpawnRestriction.register(TYPE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
    }

    // From HuskEntityMixin: a husk that couldn't see the sky may still spawn in the desert caves.
    public static boolean huskMaySpawn(ServerWorldAccess world, SpawnReason reason, BlockPos pos) {
        return world.getBiome(pos).matchesKey(ModBiomes.DESERT_CAVES) && HostileEntity.canSpawnInDark(EntityType.HUSK, world, reason, pos, world.getRandom());
    }
}
