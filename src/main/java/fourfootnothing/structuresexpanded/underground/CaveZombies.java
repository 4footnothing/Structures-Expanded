package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.mixin.entity.MobEntityAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LightBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Cave zombies: some naturally spawned adult zombies at y 0 and below hold a torch (left hand, gives off light) and a pickaxe
// (wooden 10%, stone 20%, iron 50%, golden 15%, diamond 5%), with 1.5x health. Neither is dropped as equipment: their loot table
// (loot_table/entities/cave_zombie_<pickaxe>) has the zombie's loot, a little that goes with the pickaxe, the pickaxe itself (2%, at
// most half its durability) and Strip Miner (1%). Killing all five kinds: Pick Your Battles (other/pick_your_battles).
// The torch light is a light block at the zombie's head, moved as it walks and taken away when it unloads.
public class CaveZombies {

    public static final String TAG = "cave_zombie";
    private static final float CHANCE = 0.3F; // of the zombies spawning down there
    private static final int MAX_Y = 0;
    private static final double HEALTH = 1.5;
    private static final BlockState LIGHT = Blocks.LIGHT.getDefaultState().with(LightBlock.LEVEL_15, 14); // a torch's light

    private record Pickaxe(String name, Item item, int weight) {}

    private static final List<Pickaxe> PICKAXES = List.of(new Pickaxe("wooden", Items.WOODEN_PICKAXE, 10), new Pickaxe("stone", Items.STONE_PICKAXE, 20),
            new Pickaxe("iron", Items.IRON_PICKAXE, 50), new Pickaxe("golden", Items.GOLDEN_PICKAXE, 15), new Pickaxe("diamond", Items.DIAMOND_PICKAXE, 5));
    private static final Map<ZombieEntity, BlockPos> LIGHTS = new HashMap<>();

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            for (ZombieEntity zombie : world.getEntitiesByType(EntityType.ZOMBIE, zombie -> zombie.getCommandTags().contains(TAG))) {
                light(world, zombie);
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ZombieEntity zombie && zombie.getCommandTags().contains(TAG)) {
                unlight(world, zombie.getBlockPos().up()); // its light, left in the chunk when it was saved
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            BlockPos light = entity instanceof ZombieEntity zombie ? LIGHTS.remove(zombie) : null;
            if (light != null && world.isChunkLoaded(light)) {
                unlight(world, light);
            }
        });
    }

    // From ZombieEntityMixin, after vanilla's spawn setup.
    public static void spawned(ZombieEntity zombie, ServerWorldAccess world, SpawnReason reason) {
        if (reason == SpawnReason.NATURAL && zombie.getType() == EntityType.ZOMBIE && !zombie.isBaby() && !zombie.hasVehicle()
                && zombie.getBlockY() <= MAX_Y && zombie.getRandom().nextFloat() < CHANCE) {
            equip(zombie, pick(zombie.getRandom().nextInt(PICKAXES.stream().mapToInt(Pickaxe::weight).sum())));
        }
    }

    private static Pickaxe pick(int roll) {
        for (Pickaxe pickaxe : PICKAXES) {
            if ((roll -= pickaxe.weight()) < 0) {
                return pickaxe;
            }
        }
        return PICKAXES.getLast();
    }

    private static void equip(ZombieEntity zombie, Pickaxe pickaxe) {
        zombie.addCommandTag(TAG);
        zombie.addCommandTag(TAG + "_" + pickaxe.name());
        zombie.equipStack(EquipmentSlot.MAINHAND, new ItemStack(pickaxe.item()));
        zombie.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
        zombie.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0F);
        zombie.setEquipmentDropChance(EquipmentSlot.OFFHAND, 0.0F);
        zombie.setCanPickUpLoot(false); // keeps its pickaxe and torch
        EntityAttributeInstance health = zombie.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        health.setBaseValue(health.getBaseValue() * HEALTH);
        zombie.setHealth(zombie.getMaxHealth());
        ((MobEntityAccessor) zombie).structuresexpanded$setLootTable(Optional.of(RegistryKey.of(RegistryKeys.LOOT_TABLE, Structuresexpanded.id("entities/cave_zombie_" + pickaxe.name()))));
    }

    // Moves the light block to the zombie's head when it reaches a new block (only into air).
    private static void light(ServerWorld world, ZombieEntity zombie) {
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
            world.setBlockState(head, LIGHT, Block.NOTIFY_LISTENERS); // no neighbour updates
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
