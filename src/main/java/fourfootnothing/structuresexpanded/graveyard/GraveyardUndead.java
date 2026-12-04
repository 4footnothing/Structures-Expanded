package fourfootnothing.structuresexpanded.graveyard;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illagercamp.RaverphalasRoar;
import fourfootnothing.structuresexpanded.shield.MobShields;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// The graveyard's dead: a zombie or skeleton per grave, better armed with each one (a leather cap, then leather, gold, chainmail, iron and
// diamond armour, a piece more each time, always a helmet so daylight never burns them; the armour doesn't wear out; swords and axes up to diamond, bows up to Power III; 2 more health each). None of it drops.
// It rises out of its grave's dirt: the dirt shakes and spits for a second, its blocks jump, then it climbs out over two seconds.
class GraveyardUndead {

    static final String TAG = "graveyard_undead", YARD_TAG = "graveyard_yard_"; // + the graveyard's start chunk
    private static final int RUMBLE = 25, CLIMB = 40;
    private static final double DEPTH = 2.1; // how far under its grave it starts
    private static final double TARGET_RANGE = 32;
    private static final ParticleEffect DIRT = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.getDefaultState());
    private static final EquipmentSlot[] ARMOUR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.FEET, EquipmentSlot.LEGS}; // the order pieces are added in
    private static final Item[][] ARMOUR = {
            {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_BOOTS, Items.LEATHER_LEGGINGS},
            {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_BOOTS, Items.GOLDEN_LEGGINGS},
            {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_BOOTS, Items.CHAINMAIL_LEGGINGS},
            {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_BOOTS, Items.IRON_LEGGINGS},
            {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_BOOTS, Items.DIAMOND_LEGGINGS}};
    // Per grave in rising order (18): armour kind (-1 none), pieces of it, the zombie's weapon, the skeleton's Power level.
    private static final int[] MATERIAL = {0, 0, 0, 0, 0, 1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4, 4};
    private static final int[] PIECES = {1, 1, 2, 3, 4, 2, 3, 4, 2, 3, 4, 2, 3, 4, 1, 2, 3, 4};
    private static final Item[] WEAPON = {null, Items.WOODEN_SWORD, Items.WOODEN_SWORD, Items.WOODEN_SWORD, Items.STONE_SWORD, Items.STONE_SWORD, Items.GOLDEN_SWORD, Items.STONE_AXE, Items.GOLDEN_AXE,
            Items.IRON_SHOVEL, Items.IRON_SWORD, Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_AXE, Items.DIAMOND_SWORD, Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_AXE};
    private static final int[] POWER = {0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 3, 3, 3};

    private static final class Rise {
        final ServerWorld world;
        final MobEntity mob;
        final Vec3d spot;
        final List<BlockPos> dirt;
        int age;

        Rise(ServerWorld world, MobEntity mob, Vec3d spot, List<BlockPos> dirt) {
            this.world = world;
            this.mob = mob;
            this.spot = spot;
            this.dirt = dirt;
        }
    }

    private static final List<Rise> RISING = new ArrayList<>();

    static void clear() {
        RISING.clear();
    }

    // The wave-th (0-based) dead of this graveyard, buried under its grave and on its way up. Null if it couldn't be made.
    @Nullable
    static MobEntity raise(ServerWorld world, Graveyards.Yard yard, int grave, int wave) {
        boolean skeleton = yard.skeleton[wave];
        MobEntity mob = (skeleton ? EntityType.SKELETON : EntityType.ZOMBIE).create(world, SpawnReason.MOB_SUMMONED);
        if (mob == null) {
            return null;
        }
        Vec3d spot = yard.spot(grave);
        mob.refreshPositionAndAngles(spot.x, spot.y - DEPTH, spot.z, world.getRandom().nextFloat() * 360, 0);
        mob.addCommandTag(TAG);
        mob.addCommandTag(yard.tag());
        mob.setPersistent();
        mob.setCanPickUpLoot(false);
        mob.setAiDisabled(true);
        mob.setInvulnerable(true);
        mob.setSilent(true);
        equip(world, mob, wave, skeleton);
        mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(20 + 2 * wave);
        mob.setHealth(mob.getMaxHealth());
        world.spawnEntity(mob);
        RISING.add(new Rise(world, mob, spot, yard.dirt(grave)));
        return mob;
    }

    private static void equip(ServerWorld world, MobEntity mob, int wave, boolean skeleton) {
        for (int i = 0; i < PIECES[wave]; i++) {
            ItemStack piece = new ItemStack(ARMOUR[MATERIAL[wave]][i]);
            piece.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE); // a helmet in the sun wears out otherwise
            mob.equipStack(ARMOUR_SLOTS[i], piece);
        }
        ItemStack held = skeleton ? new ItemStack(Items.BOW) : WEAPON[wave] == null ? ItemStack.EMPTY : new ItemStack(WEAPON[wave]);
        if (skeleton && POWER[wave] > 0) {
            enchant(world, held, Enchantments.POWER, POWER[wave]);
        } else if (!skeleton && wave >= Graveyards.GRAVES - 2) {
            enchant(world, held, Enchantments.SHARPNESS, 2); // the last two
        }
        mob.equipStack(EquipmentSlot.MAINHAND, held);
        if (!skeleton && wave >= 6 && wave % 3 == 0) { // graves 6, 9, 12, 15: a shield, used like a player's (MobShields)
            mob.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            mob.addCommandTag(MobShields.TAG);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setEquipmentDropChance(slot, 0);
        }
    }

    private static void enchant(ServerWorld world, ItemStack stack, RegistryKey<Enchantment> enchantment, int level) {
        stack.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(enchantment), level);
    }

    // Out of the ground and after the nearest player (also one found still buried after a restart).
    static void release(ServerWorld world, MobEntity mob, Vec3d spot) {
        if (!mob.isAiDisabled()) {
            return;
        }
        RISING.removeIf(rise -> rise.mob == mob);
        mob.setPosition(spot);
        mob.setAiDisabled(false);
        mob.setInvulnerable(false);
        mob.setSilent(false);
        if (Graveyards.nearestFighter(world, spot, TARGET_RANGE) instanceof LivingEntity target) {
            mob.setTarget(target);
        }
    }

    // Every tick: the ones still on their way up.
    static void tick(ServerWorld world) {
        Iterator<Rise> it = RISING.iterator();
        while (it.hasNext()) {
            Rise rise = it.next();
            if (rise.world != world) {
                continue;
            }
            if (!rise.mob.isAlive()) {
                it.remove();
                continue;
            }
            int age = ++rise.age;
            Vec3d spot = rise.spot;
            Random random = world.getRandom();
            if (age <= RUMBLE) { // the dirt stirs
                BlockPos cell = rise.dirt.get(random.nextInt(rise.dirt.size()));
                CoppercaDisplays.particle(world, DIRT, cell.getX() + 0.5, cell.getY() + 1.05, cell.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.05);
                if (age % 6 == 1) {
                    CoppercaDisplays.playSound(world, spot, "minecraft:block.rooted_dirt.hit", 1.5F, 0.6F + age * 0.02F);
                }
                if (age == RUMBLE) { // the grave bursts open
                    for (int i = 0; i < rise.dirt.size(); i++) {
                        RaverphalasRoar.pop(world, rise.dirt.get(i), 1 + i);
                    }
                    CoppercaDisplays.particle(world, DIRT, spot.x, spot.y + 0.2, spot.z, 60, 0.7, 0.2, 1.0, 0.3);
                    CoppercaDisplays.particle(world, ParticleTypes.POOF, spot.x, spot.y + 0.2, spot.z, 12, 0.6, 0.1, 0.9, 0.02);
                    CoppercaDisplays.playSound(world, spot, "minecraft:block.rooted_dirt.break", 2F, 0.6F);
                    CoppercaDisplays.playSound(world, spot, "minecraft:entity.zombie.break_wooden_door", 0.6F, 0.5F);
                }
                continue;
            }
            double up = CoppercaDisplays.easeOut((age - RUMBLE) / (double) CLIMB);
            rise.mob.setPosition(spot.x, spot.y - DEPTH * (1 - up), spot.z);
            if (Graveyards.nearestFighter(world, spot, TARGET_RANGE) instanceof LivingEntity target) { // it comes up looking at them
                float yaw = (float) (MathHelper.atan2(target.getZ() - spot.z, target.getX() - spot.x) * MathHelper.DEGREES_PER_RADIAN) - 90;
                rise.mob.setYaw(yaw);
                rise.mob.setBodyYaw(yaw);
                rise.mob.setHeadYaw(yaw);
            }
            for (int i = 0; i < 3; i++) { // dirt spat up round it (count 0 = velocity mode)
                double angle = random.nextDouble() * Math.PI * 2;
                CoppercaDisplays.particle(world, DIRT, spot.x + Math.cos(angle) * 0.4, spot.y + 0.1, spot.z + Math.sin(angle) * 0.4, 0, Math.cos(angle) * 0.25, 1, Math.sin(angle) * 0.25, 0.35 + random.nextDouble() * 0.3);
            }
            if (age % 5 == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SOUL, spot.x, spot.y + 0.3, spot.z, 1, 0.3, 0.2, 0.3, 0.02);
                CoppercaDisplays.playSound(world, spot, "minecraft:block.rooted_dirt.break", 1F, 0.7F + random.nextFloat() * 0.3F);
            }
            if (age >= RUMBLE + CLIMB) {
                it.remove();
                release(world, rise.mob, spot);
                CoppercaDisplays.particle(world, DIRT, spot.x, spot.y + 0.3, spot.z, 30, 0.4, 0.3, 0.4, 0.2);
                CoppercaDisplays.playSound(world, spot, rise.mob.getType() == EntityType.SKELETON ? "minecraft:entity.skeleton.ambient" : "minecraft:entity.zombie.ambient", 1.5F, 0.6F);
            }
        }
    }
}
