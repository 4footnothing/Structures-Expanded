package fourfootnothing.structuresexpanded.boss.copperca;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.effect.TempleDegradation;
import fourfootnothing.structuresexpanded.mixin.entity.FireworkRocketEntityAccessor;
import fourfootnothing.structuresexpanded.mixin.entity.MobEntityAccessor;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.component.type.FireworksComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.CommandBossBar;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.loot.LootTable;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Optional;

// The Copper Temple's jobs, every tick:
// - a fresh Copperca (a skeleton tagged copperca, as the template saves him; fresh = not yet on his loot table)
//   gets its temple zone (an endless area effect cloud tagged copper_temple_zone, where he stands), its gear, 800 HP and its loot table;
// - once at 75% health a teal and copper firework bursts over it with a thunder crack;
// - players within 45 of a zone are tagged copper_fatigue (TempleDegradation), and lose it away from every zone; a zone with no
//   Copperca within 128 is removed;
// - players inside a Copper Temple with a copper_temple_cleared marker within 96 are tagged in_cleared_temple (CoppercaMusic);
// - in phase 3 his arrows call lightning onto the player they hit (bolts tagged for CoppercaFightEffects).
// Player checks only look near each player, so they cost next to nothing away from temples.
public final class CoppercaTemple {

    public static final String ZONE_TAG = "copper_temple_zone", CLEARED_TAG = "copper_temple_cleared", IN_CLEARED_TAG = "in_cleared_temple";
    static final String FIREWORK_TAG = "copperca_firework_done";
    private static final String NAME = "Copperca", OLD_NEW_TAG = "copperca_new"; // the datapack's set-up trigger, left on older templates' Coppercas
    private static final RegistryKey<LootTable> LOOT = RegistryKey.of(RegistryKeys.LOOT_TABLE, Structuresexpanded.id("copperca"));
    private static final double FATIGUE_RANGE = 45, ZONE_LIFE_RANGE = 128, CLEARED_RANGE = 96, FIREWORK_SHARE = 0.75;
    private static final float HEALTH = 800;
    private static final int TEAL = 43690, COPPER = 12088115;
    private static final String HEAD_TEXTURE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZmE5ZWZhZjdjNjQ1ZWUwMmEyOWJiNTBjOGY2OTdhYzc2OWYwNmRkOWNiMmVkYTAzYzNhMjA5ZTBlOGY1YjI4MyJ9fX0=";
    private static final Identifier OLD_FATIGUE = Structuresexpanded.id("copper_temple_fatigue"); // no-mining modifier from before Degradation

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity instanceof ServerPlayerEntity player && source.getSource() instanceof ArrowEntity && source.getAttacker() instanceof SkeletonEntity copperca
                    && copperca.getCommandTags().contains(CoppercaOrbitEvents.COPPERCA_TAG) && copperca.getCommandTags().contains(CoppercaOrbitEvents.PHASE_THREE_TAG)) {
                LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(player.getWorld(), SpawnReason.TRIGGERED);
                if (bolt != null) {
                    bolt.refreshPositionAfterTeleport(player.getPos());
                    bolt.addCommandTag(CoppercaFightEffects.LIGHTNING_TAG);
                    player.getWorld().spawnEntity(bolt);
                }
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(CoppercaTemple::dropOldData);
    }

    // A skeleton the per-tick Copperca scan should take (CoppercaOrbitEvents): tagged (a name tag alone doesn't make one).
    static boolean isCopperca(SkeletonEntity skeleton) {
        return skeleton.getCommandTags().contains(CoppercaOrbitEvents.COPPERCA_TAG);
    }

    // A Copperca about to be added (template placement: StructureTemplateMixin; summons: BossSummons) comes out already set up:
    // his zone where he stands, gear, 800 HP, loot table. Anything else (a Copperca saved before this) is set up by tick().
    public static void setUp(ServerWorldAccess world, Entity entity) {
        if (!(entity instanceof SkeletonEntity copperca) || entity.getType() != EntityType.SKELETON || !isCopperca(copperca) || !copperca.isAlive()
                || copperca.getLootTableKey().filter(LOOT::equals).isPresent()) { // equip() sets it (vanilla clears it as he drops his loot: hence isAlive)
            return;
        }
        copperca.removeCommandTag(OLD_NEW_TAG);
        AreaEffectCloudEntity zone = new AreaEffectCloudEntity(world.toServerWorld(), copperca.getX(), copperca.getY(), copperca.getZ());
        zone.setDuration(-1); // forever
        zone.setWaitTime(-1);
        zone.setRadius(0);
        zone.setRadiusOnUse(0);
        zone.setRadiusGrowth(0);
        zone.addCommandTag(ZONE_TAG);
        world.spawnEntity(zone);
        equip(world.getRegistryManager(), copperca);
    }

    // Every tick per world, with its Coppercas (CoppercaOrbitEvents.serverTick).
    static void tick(ServerWorld world, List<? extends SkeletonEntity> coppercas) {
        for (SkeletonEntity copperca : coppercas) {
            copperca.addCommandTag(CoppercaOrbitEvents.COPPERCA_TAG);
            setUp(world, copperca);
            if (copperca.getHealth() <= (int) (copperca.getMaxHealth() * FIREWORK_SHARE) && copperca.addCommandTag(FIREWORK_TAG)) {
                firework(world, copperca.getPos().add(0, 1, 0));
            }
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            fatigue(world, player);
            boolean cleared = !world.getEntitiesByType(EntityType.MARKER, player.getBoundingBox().expand(CLEARED_RANGE),
                    marker -> marker.getCommandTags().contains(CLEARED_TAG) && marker.squaredDistanceTo(player) <= CLEARED_RANGE * CLEARED_RANGE).isEmpty()
                    && world.getStructureAccessor().getStructureContaining(player.getBlockPos(), entry -> entry.matchesKey(CoppercaTempleRestore.COPPER_TEMPLE)).hasChildren();
            if (cleared) {
                player.addCommandTag(IN_CLEARED_TAG);
            } else {
                player.removeCommandTag(IN_CLEARED_TAG);
            }
        }
    }

    // Tagged near a living Copperca's zone (not spectators), untagged away from every zone; zones whose Copperca is gone go.
    private static void fatigue(ServerWorld world, ServerPlayerEntity player) {
        boolean near = false;
        for (AreaEffectCloudEntity zone : world.getEntitiesByType(EntityType.AREA_EFFECT_CLOUD, player.getBoundingBox().expand(FATIGUE_RANGE),
                cloud -> cloud.getCommandTags().contains(ZONE_TAG))) {
            if (world.getEntitiesByType(EntityType.SKELETON, zone.getBoundingBox().expand(ZONE_LIFE_RANGE),
                    skeleton -> skeleton.getCommandTags().contains(CoppercaOrbitEvents.COPPERCA_TAG) && skeleton.squaredDistanceTo(zone) <= ZONE_LIFE_RANGE * ZONE_LIFE_RANGE).isEmpty()) {
                zone.discard();
            } else if (zone.squaredDistanceTo(player) <= FATIGUE_RANGE * FATIGUE_RANGE) {
                near = true;
            }
        }
        if (near && !player.isSpectator()) {
            player.addCommandTag(TempleDegradation.TAG);
        } else if (!near && player.removeCommandTag(TempleDegradation.TAG)) {
            player.getAttributeInstance(EntityAttributes.BLOCK_BREAK_SPEED).removeModifier(OLD_FATIGUE);
        }
    }

    // The Bow Of Copperca, teal leather armour and his head; 800 HP; his own loot.
    private static void equip(DynamicRegistryManager registries, SkeletonEntity copperca) {
        Registry<Enchantment> enchantments = registries.getOrThrow(RegistryKeys.ENCHANTMENT);
        ItemStack bow = new ItemStack(Items.BOW);
        bow.set(DataComponentTypes.CUSTOM_NAME, Text.empty().append(Text.literal("The Bow Of").styled(style -> style.withItalic(false).withColor(Formatting.GOLD)))
                .append(Text.literal(" ").styled(style -> style.withItalic(false)))
                .append(Text.literal(NAME).styled(style -> style.withItalic(false).withColor(Formatting.DARK_AQUA))));
        bow.set(DataComponentTypes.LORE, new LoreComponent(List.of(Text.literal("Crafted by the coppersmiths to protect the temple.").styled(style -> style.withItalic(false)),
                Text.literal("Knocks away the uninvited.").styled(style -> style.withItalic(false)))));
        bow.set(DataComponentTypes.RARITY, Rarity.EPIC);
        bow.set(DataComponentTypes.ITEM_MODEL, Structuresexpanded.id("copperca_bow"));
        bow.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false); // shines once enchanted again (QuietGlint)
        enchant(bow, enchantments, Enchantments.INFINITY, 1, Enchantments.POWER, 10, Enchantments.PUNCH, 5, Enchantments.VANISHING_CURSE, 1);
        copperca.equipStack(EquipmentSlot.MAINHAND, bow);
        copperca.equipStack(EquipmentSlot.FEET, armour(Items.LEATHER_BOOTS, enchantments));
        copperca.equipStack(EquipmentSlot.LEGS, armour(Items.LEATHER_LEGGINGS, enchantments));
        copperca.equipStack(EquipmentSlot.CHEST, armour(Items.LEATHER_CHESTPLATE, enchantments));
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        PropertyMap properties = new PropertyMap();
        properties.put("textures", new Property("textures", HEAD_TEXTURE));
        head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.empty(), Optional.empty(), properties));
        enchant(head, enchantments, Enchantments.THORNS, 10);
        copperca.equipStack(EquipmentSlot.HEAD, head);
        ((MobEntityAccessor) copperca).structuresexpanded$setLootTable(Optional.of(LOOT));
        copperca.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(HEALTH);
        copperca.setHealth(HEALTH);
    }

    private static ItemStack armour(net.minecraft.item.Item item, Registry<Enchantment> enchantments) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(CoppercaOrbitEvents.ARMOR_BASE_COLOR));
        enchant(stack, enchantments, Enchantments.UNBREAKING, 10, Enchantments.THORNS, 5);
        return stack;
    }

    // Pairs of enchantment, level.
    private static void enchant(ItemStack stack, Registry<Enchantment> enchantments, Object... pairs) {
        for (int i = 0; i < pairs.length; i += 2) {
            @SuppressWarnings("unchecked")
            RegistryKey<Enchantment> key = (RegistryKey<Enchantment>) pairs[i];
            stack.addEnchantment(enchantments.getOrThrow(key), (Integer) pairs[i + 1]);
        }
    }

    // A large teal and copper ball bursting right here (life 0: it goes off on its first tick), and a thunder crack.
    private static void firework(ServerWorld world, Vec3d at) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponentTypes.FIREWORKS, new FireworksComponent(0, List.of(new FireworkExplosionComponent(FireworkExplosionComponent.Type.LARGE_BALL,
                IntList.of(TEAL, COPPER), IntList.of(TEAL, COPPER), true, false))));
        FireworkRocketEntity rocket = new FireworkRocketEntity(world, at.x, at.y, at.z, stack);
        ((FireworkRocketEntityAccessor) rocket).structuresexpanded$setLifeTime(0);
        world.spawnEntity(rocket);
        CoppercaDisplays.playSound(world, at, "minecraft:entity.lightning_bolt.impact", 1F, 1F);
    }

    // Data the old functions left in worlds: their scoreboards, the shared boss bar, the scheduled tick (0.10.16).
    private static void dropOldData(MinecraftServer server) {
        for (String name : List.of("copperca_hp", "copperca_half", "copperca_firework_done")) {
            ScoreboardObjective objective = server.getScoreboard().getNullableObjective(name);
            if (objective != null) {
                server.getScoreboard().removeObjective(objective);
            }
        }
        CommandBossBar bar = server.getBossBarManager().get(Structuresexpanded.id("copperca_health"));
        if (bar != null) {
            bar.clearPlayers();
            server.getBossBarManager().remove(bar);
        }
        server.getSaveProperties().getMainWorldProperties().getScheduledEvents().remove(Structuresexpanded.id("tick").toString());
    }
}
