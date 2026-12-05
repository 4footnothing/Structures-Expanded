package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.item.GoldenGenesis;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;

// Mining mobs (entities structuresexpanded:mineshaft_zombie / mineshaft_skeleton: a plain zombie / skeleton under their own type, in gold
// with glowing gold eyes: client/render/Mineshaft*Renderer): 52% of the zombies and skeletons the spawner picks in a mineshaft's area (mesa mineshafts too) become one (mixin/world/SpawnHelperMixin). They wear
// full gold armour (zombies also get a gold sword, skeletons Golden Genesis, 1% to drop); the gear drops like vanilla equipment (8.5% a piece, worn),
// their loot table (loot_table/entities/mineshaft_<mob>, the types' own) adds coal, torches and gold. Kills count towards Breaking Up The
// Mining Union (ProgressAdvancements.MINING_MOBS). Their hits give Golden Touch for 5 s (effect/GoldenTouch). Both go by the TAG.
public class MiningMobs {

    public static final String TAG = "mining_mob";
    private static final float BOW_DROP = 0.01F; // Golden Genesis
    private static final float CHANCE = 0.52F; // of the zombies and skeletons spawning in a mineshaft (mesa ones too: the tag has both)
    public static final EntityType<ZombieEntity> ZOMBIE = register("mineshaft_zombie",
            EntityType.Builder.<ZombieEntity>create(ZombieEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.95F).eyeHeight(1.74F)
                    .passengerAttachments(2.0125F).vehicleAttachment(-0.7F).maxTrackingRange(8)); // a zombie's
    public static final EntityType<SkeletonEntity> SKELETON = register("mineshaft_skeleton",
            EntityType.Builder.<SkeletonEntity>create(SkeletonEntity::new, SpawnGroup.MONSTER).dimensions(0.6F, 1.99F).eyeHeight(1.74F)
                    .vehicleAttachment(-0.7F).maxTrackingRange(8)); // a skeleton's

    private static <T extends MobEntity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Structuresexpanded.id(name));
        return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(ZOMBIE, ZombieEntity.createZombieAttributes());
        FabricDefaultAttributeRegistry.register(SKELETON, AbstractSkeletonEntity.createAbstractSkeletonAttributes());
        SpawnRestriction.register(ZOMBIE, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
        SpawnRestriction.register(SKELETON, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (source.getAttacker() instanceof ServerPlayerEntity player && entity.getCommandTags().contains(TAG)) {
                ProgressAdvancements.miningMobKilled(player);
            }
        });
    }

    // From SpawnHelperMixin: the type the spawner makes at pos (it already passed the zombie's / skeleton's spawn checks).
    public static EntityType<?> spawning(ServerWorld world, EntityType<?> type, BlockPos pos) {
        boolean zombie = type == EntityType.ZOMBIE;
        if (!(zombie || type == EntityType.SKELETON) || world.random.nextFloat() >= CHANCE || !inMineshaft(world, pos)) {
            return type;
        }
        return zombie ? ZOMBIE : SKELETON;
    }

    // From ZombieEntityMixin / AbstractSkeletonEntityMixin, after vanilla's spawn setup (any spawn: natural, summoned, spawner).
    public static void spawned(MobEntity mob) {
        boolean zombie = mob.getType() == ZOMBIE;
        if (!zombie && mob.getType() != SKELETON) {
            return;
        }
        mob.addCommandTag(TAG);
        mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        mob.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        mob.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
        mob.equipStack(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        if (zombie) {
            mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
        } else {
            mob.equipStack(EquipmentSlot.MAINHAND, GoldenGenesis.create());
            mob.setEquipmentDropChance(EquipmentSlot.MAINHAND, BOW_DROP);
        }
    }

    // Anywhere in a mineshaft's area, caves it runs through included: mobs never spawn on its rails, so hardly any spawn in the corridors.
    private static boolean inMineshaft(ServerWorld world, BlockPos pos) {
        for (RegistryEntry<Structure> mineshaft : world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).iterateEntries(StructureTags.MINESHAFT)) {
            if (world.getStructureAccessor().getStructureAt(pos, mineshaft.value()).hasChildren()) {
                return true;
            }
        }
        return false;
    }
}
