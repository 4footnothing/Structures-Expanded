package fourfootnothing.structuresexpanded.enchant;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Fertilizable;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.WitchEntity;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldEvents;
import net.minecraft.world.gen.structure.Structure;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Fertiliser (boots, I-IV; data/structuresexpanded/enchantment/fertiliser.json): each new block a player steps onto is bone mealed
// (the ground, or the plant on it if the ground can't be). I: 50% chance, that block; II: always; III: a + of 5; IV: 3x3.
// Witches dying inside the Witches Tree drop 1-3 level I books. Picking one up gives "Nature's Gift", which unlocks the flower
// recipe; that recipe only crafts once unlocked (CraftingScreenHandlerMixin, CrafterBlockMixin).
public class Fertiliser {

    public static final RegistryKey<Enchantment> KEY = RegistryKey.of(RegistryKeys.ENCHANTMENT, Structuresexpanded.id("fertiliser"));
    private static final RegistryKey<Structure> WITCHES_TREE = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/witches_tree"));
    private static final int[][] ONE = {{0, 0}};
    private static final int[][] PLUS = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] SQUARE = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final Map<UUID, BlockPos> LAST = new HashMap<>(); // wearer -> block they last stood on

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerManager().getPlayerList().forEach(Fertiliser::tick));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST.remove(handler.getPlayer().getUuid()));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> LAST.remove(entity.getUuid())); // mobs wearing them (NaturesFollowers)
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof WitchEntity witch && inWitchesTree(context.getWorld(), witch.getBlockPos())) {
                for (int i = 1 + context.getRandom().nextInt(3) + LootingDrops.extra(context); i > 0; i--) {
                    drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), KEY, 1));
                }
            }
        });
    }

    // Also stops them trampling farmland (FarmlandBlockMixin).
    public static boolean isWorn(Entity entity) {
        return entity instanceof LivingEntity living && EnchantLevels.level(living.getEquippedStack(EquipmentSlot.FEET), KEY) > 0;
    }

    private static boolean inWitchesTree(ServerWorld world, BlockPos pos) {
        return world.isChunkLoaded(pos) && world.getStructureAccessor().getStructureContaining(pos, entry -> entry.matchesKey(WITCHES_TREE)).hasChildren();
    }

    // A player, or a mob wearing the boots (called for them by NaturesFollowers).
    public static void tick(LivingEntity wearer) {
        int level = EnchantLevels.level(wearer.getEquippedStack(EquipmentSlot.FEET), KEY);
        if (level == 0 || wearer.isSpectator()) {
            LAST.remove(wearer.getUuid());
            return;
        }
        if (!wearer.isOnGround()) {
            return;
        }
        BlockPos ground = wearer.getSteppingPos();
        if (ground.equals(LAST.put(wearer.getUuid(), ground))) {
            return; // still on the same block
        }
        ServerWorld world = (ServerWorld) wearer.getWorld();
        if (level == 1 && world.getRandom().nextBoolean()) {
            return;
        }
        int fertilised = 0;
        for (int[] offset : level <= 2 ? ONE : level == 3 ? PLUS : SQUARE) {
            if (fertilise(world, ground.add(offset[0], 0, offset[1]))) {
                fertilised++;
            }
        }
        if (fertilised > 0 && wearer instanceof ServerPlayerEntity player) {
            ProgressAdvancements.fertilized(player, fertilised);
        }
    }

    // Like using bone meal (same growth and particles); false if nothing there takes bone meal.
    private static boolean fertilise(ServerWorld world, BlockPos ground) {
        for (BlockPos pos : new BlockPos[]{ground, ground.up()}) {
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof Fertilizable plant && plant.isFertilizable(world, pos, state)) {
                if (plant.canGrow(world, world.getRandom(), pos, state)) {
                    plant.grow(world, world.getRandom(), pos, state);
                }
                world.syncWorldEvent(WorldEvents.BONE_MEAL_USED, pos, 15);
                return true;
            }
        }
        return false;
    }
}
