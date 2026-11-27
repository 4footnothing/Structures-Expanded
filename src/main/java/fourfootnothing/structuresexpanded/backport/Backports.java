package fourfootnothing.structuresexpanded.backport;

import fourfootnothing.structuresexpanded.mixin.entity.ParrotEntityAccessor;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.CamelEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.EntityPropertiesLootCondition;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.EnchantedCountIncreaseLootFunction;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.predicate.entity.EntityPredicate;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.biome.BiomeKeys;

// Mobs from later Minecraft versions (1.21.11), as vanilla has them: minecraft: ids (/summon minecraft:parched, minecraft:parched_spawn_egg)
// and all their files in the minecraft namespace (textures, sounds, lang, loot, tags, Monster Hunter / Monsters Hunted). When the mod
// moves to a version that has them, delete this package and those files (claude-notes/copperca-project-notes.md, "Backported mobs").
// Parched: a desert skeleton shooting Weakness arrows. Camel husk: an undead camel, ridden by a husk with a parched behind it
// (CamelHuskJockey); a husk riding one drops 0-1 rabbit feet.
public final class Backports {

    public static final EntityType<ParchedEntity> PARCHED = type("parched", EntityType.Builder.create(ParchedEntity::new, SpawnGroup.MONSTER)
            .dimensions(0.6F, 1.99F).eyeHeight(1.74F).vehicleAttachment(-0.7F).maxTrackingRange(8));
    public static final EntityType<CamelHuskEntity> CAMEL_HUSK = type("camel_husk", EntityType.Builder.create(CamelHuskEntity::new, SpawnGroup.MONSTER)
            .dimensions(1.7F, 2.375F).eyeHeight(2.275F).maxTrackingRange(10));
    public static final Item PARCHED_SPAWN_EGG = egg("parched", PARCHED);
    public static final Item CAMEL_HUSK_SPAWN_EGG = egg("camel_husk", CAMEL_HUSK);
    public static final TagKey<Item> CAMEL_HUSK_FOOD = TagKey.of(RegistryKeys.ITEM, Identifier.ofVanilla("camel_husk_food"));

    private Backports() {
    }

    private static <T extends MobEntity> EntityType<T> type(String name, EntityType.Builder<T> builder) {
        RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.ofVanilla(name));
        return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
    }

    private static Item egg(String mob, EntityType<? extends MobEntity> type) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.ofVanilla(mob + "_spawn_egg"));
        return Registry.register(Registries.ITEM, key, new SpawnEggItem(type, new Item.Settings().registryKey(key)));
    }

    public static void register() {
        BackportSounds.register();
        FabricDefaultAttributeRegistry.register(PARCHED, ParchedEntity.createParchedAttributes());
        FabricDefaultAttributeRegistry.register(CAMEL_HUSK, CamelEntity.createCamelAttributes());
        SpawnRestriction.register(PARCHED, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, Backports::canSpawnOnSurface);
        SpawnRestriction.register(CAMEL_HUSK, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, Backports::canSpawnOnSurface);
        BiomeModifications.addSpawn(BiomeSelectors.includeByKey(BiomeKeys.DESERT), SpawnGroup.MONSTER, PARCHED, 50, 4, 4);
        ParrotEntityAccessor.structuresexpanded$getMobSounds().put(PARCHED, BackportSounds.PARROT_IMITATE_PARCHED);
        ParrotEntityAccessor.structuresexpanded$getMobSounds().put(CAMEL_HUSK, BackportSounds.PARROT_IMITATE_CAMEL_HUSK);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> {
            entries.addAfter(Items.CAMEL_SPAWN_EGG, CAMEL_HUSK_SPAWN_EGG);
            entries.addAfter(Items.PANDA_SPAWN_EGG, PARCHED_SPAWN_EGG);
        });
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (source.isBuiltin() && EntityType.HUSK.getLootTableKey().filter(key::equals).isPresent()) { // a husk on a camel husk: 0-1 rabbit feet
                table.pool(LootPool.builder().with(ItemEntry.builder(Items.RABBIT_FOOT)
                        .conditionally(EntityPropertiesLootCondition.builder(LootContext.EntityTarget.THIS, EntityPredicate.Builder.create()
                                .vehicle(EntityPredicate.Builder.create().type(registries.getOrThrow(RegistryKeys.ENTITY_TYPE), CAMEL_HUSK))))
                        .apply(SetCountLootFunction.builder(UniformLootNumberProvider.create(0, 1)))
                        .apply(EnchantedCountIncreaseLootFunction.builder(registries, UniformLootNumberProvider.create(0, 1)))));
            }
        });
    }

    // Vanilla 1.21.11's surface monster rule: a dark spot that sees the sky (spawners: anywhere dark).
    private static <T extends MobEntity> boolean canSpawnOnSurface(EntityType<T> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
        return world.getDifficulty() != Difficulty.PEACEFUL && (SpawnReason.isTrialSpawner(reason) || HostileEntity.isSpawnDark(world, pos, random))
                && MobEntity.canMobSpawn(type, world, reason, pos, random) && (SpawnReason.isAnySpawner(reason) || world.isSkyVisible(pos));
    }
}
