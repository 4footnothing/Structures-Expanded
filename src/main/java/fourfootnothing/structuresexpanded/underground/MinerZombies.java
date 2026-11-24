package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.LoadedEntities;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.mixin.entity.MobEntityAccessor;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LightBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Miner zombies (MinerZombieEntity, entity structuresexpanded:miner_zombie): spawn like zombies wherever zombies do, but only at y 0 and
// below. 1.5x a zombie's health, a glowing headlamp (light 7, half a torch's) and a pickaxe (wooden 10%, stone 20%, iron 50%, golden 15%,
// diamond 5%), not dropped as equipment: their loot table (loot_table/entities/cave_zombie_<pickaxe>) has the zombie's loot, a
// little that goes with the pickaxe, the pickaxe itself (2%, at most half its durability) and Strip Miner (1%). Killing all five kinds:
// Pick Your Battles (other/pick_your_battles, by the cave_zombie_<pickaxe> tag). Look: client/render/MinerZombieRenderer.
// The headlamp light is a light block at the zombie's head, moved as it walks and taken away when it unloads (TNT miners' too, at 4).
public class MinerZombies {

    private static final RegistryKey<EntityType<?>> KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Structuresexpanded.id("miner_zombie"));
    public static final EntityType<MinerZombieEntity> TYPE = Registry.register(Registries.ENTITY_TYPE, KEY,
            EntityType.Builder.<MinerZombieEntity>create(MinerZombieEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.95F).eyeHeight(1.74F)
                    .passengerAttachments(2.0125F).vehicleAttachment(-0.7F).maxTrackingRange(8).build(KEY)); // a zombie's
    static final int WEIGHT = 40; // zombies are 95: about 3 in 10 zombies down there
    private static final int MAX_Y = 0;
    private static final double HEALTH = 30.0; // 1.5x a zombie's
    private static final BlockState LIGHT = Blocks.LIGHT.getDefaultState().with(LightBlock.LEVEL_15, 7); // half a torch's light
    private static final BlockState RED_LIGHT = Blocks.LIGHT.getDefaultState().with(LightBlock.LEVEL_15, 4); // about half a redstone torch's

    private record Pickaxe(String name, Item item, int weight) {}

    private static final List<Pickaxe> PICKAXES = List.of(new Pickaxe("wooden", Items.WOODEN_PICKAXE, 10), new Pickaxe("stone", Items.STONE_PICKAXE, 20),
            new Pickaxe("iron", Items.IRON_PICKAXE, 50), new Pickaxe("golden", Items.GOLDEN_PICKAXE, 15), new Pickaxe("diamond", Items.DIAMOND_PICKAXE, 5));
    private static final Map<ZombieEntity, BlockPos> LIGHTS = new HashMap<>();
    private static final LoadedEntities<MinerZombieEntity> MINERS = LoadedEntities.of(MinerZombieEntity.class);
    private static final LoadedEntities<TntMinerZombieEntity> TNT_MINERS = LoadedEntities.of(TntMinerZombieEntity.class);

    public static void register() {
        FabricDefaultAttributeRegistry.register(TYPE, ZombieEntity.createZombieAttributes().add(EntityAttributes.MAX_HEALTH, HEALTH));
        spawnDeepDown(TYPE, WEIGHT);
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            MINERS.in(world).forEach(zombie -> light(world, zombie, LIGHT));
            TNT_MINERS.in(world).forEach(zombie -> light(world, zombie, RED_LIGHT));
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getType() == TYPE || entity.getType() == TntMiners.TYPE) {
                unlight(world, entity.getBlockPos().up()); // its light, left in the chunk when it was saved
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            BlockPos light = entity instanceof ZombieEntity zombie ? LIGHTS.remove(zombie) : null;
            if (light != null && world.isChunkLoaded(light)) {
                unlight(world, light);
            }
        });
    }

    // Spawns where zombies do, at y 0 and below only.
    static <T extends HostileEntity> void spawnDeepDown(EntityType<T> type, int weight) {
        SpawnRestriction.register(type, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                (entityType, world, reason, pos, random) -> pos.getY() <= MAX_Y && HostileEntity.canSpawnInDark(entityType, world, reason, pos, random));
        BiomeModifications.addSpawn(BiomeSelectors.spawnsOneOf(EntityType.ZOMBIE), SpawnGroup.MONSTER, type, weight, 1, 2);
    }

    // From MinerZombieEntity.initialize, after vanilla's zombie setup.
    static void equip(MinerZombieEntity zombie) {
        Pickaxe pickaxe = pick(zombie.getRandom().nextInt(PICKAXES.stream().mapToInt(Pickaxe::weight).sum()));
        zombie.addCommandTag("cave_zombie_" + pickaxe.name());
        zombie.equipStack(EquipmentSlot.MAINHAND, new ItemStack(pickaxe.item()));
        zombie.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0F);
        zombie.setCanPickUpLoot(false); // keeps its pickaxe
        ((MobEntityAccessor) zombie).structuresexpanded$setLootTable(Optional.of(RegistryKey.of(RegistryKeys.LOOT_TABLE, Structuresexpanded.id("entities/cave_zombie_" + pickaxe.name()))));
    }

    private static Pickaxe pick(int roll) {
        for (Pickaxe pickaxe : PICKAXES) {
            if ((roll -= pickaxe.weight()) < 0) {
                return pickaxe;
            }
        }
        return PICKAXES.getLast();
    }

    // Moves the light block to the zombie's head when it reaches a new block (only into air).
    private static void light(ServerWorld world, ZombieEntity zombie, BlockState light) {
        BlockPos head = zombie.isAlive() ? zombie.getBlockPos().up() : null;
        BlockPos old = LIGHTS.get(zombie);
        if (head != null && head.equals(old)) {
            return;
        }
        if (old != null) {
            unlight(world, old);
            LIGHTS.remove(zombie);
        }
        if (head != null && world.getBlockState(head).isAir()) {
            world.setBlockState(head, light, Block.NOTIFY_LISTENERS); // no neighbour updates
            LIGHTS.put(zombie, head);
        }
    }

    private static void unlight(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isOf(Blocks.LIGHT)) {
            world.setBlockState(pos, state.getFluidState().getBlockState(), Block.NOTIFY_LISTENERS); // water if it got waterlogged, else air
        }
    }
}
