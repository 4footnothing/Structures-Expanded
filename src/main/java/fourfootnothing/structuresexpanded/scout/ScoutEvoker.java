package fourfootnothing.structuresexpanded.scout;

import fourfootnothing.structuresexpanded.enchant.Featherweight;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.EvokerEntity;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// The Illusioner's evokers (scout party and revenge raid, tag stray_evoker): drop no totem (the scout party's drops a Featherweight book), and each vex summon becomes 2 strays (they only go after players:
// ScoutParties keeps a party from fighting itself), in helmets so the sun doesn't burn them, at most 6 of them at a time.
// Its fangs are vanilla.
public class ScoutEvoker {

    private static final int STRAYS_PER_CAST = 2;   // vanilla summons 3 vexes per cast
    private static final int MAX_STRAYS = 6;
    private static final double STRAY_RANGE = 32;
    public static final String TAG = "stray_evoker";          // scout party and revenge raid evokers
    public static final String ONE_STRAY_TAG = "one_stray";   // the Illusioner's phase 5 evokers: one stray a cast
    private static final String MINION_TAG = "scout_minion";
    private static final Map<UUID, long[]> CASTS = new HashMap<>(); // evoker -> {tick of its last summon, strays placed for it}

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof VexEntity vex && vex.getOwner() instanceof EvokerEntity evoker && evoker.getCommandTags().contains(TAG)) {
                world.getServer().execute(() -> replace(world, vex, evoker)); // not while the vex is still being added
            }
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (context.get(LootContextParameters.THIS_ENTITY) instanceof EvokerEntity evoker && evoker.getCommandTags().contains(TAG)) {
                drops.removeIf(stack -> stack.isOf(Items.TOTEM_OF_UNDYING));
                if (evoker.getCommandTags().contains(ScoutParties.TAG)) { // the scout party's evoker (raid evokers aren't in a party)
                    drops.add(LevelFiveBooks.book(context.getWorld().getRegistryManager(), Featherweight.KEY, 1));
                }
            }
        });
    }

    private static void replace(ServerWorld world, VexEntity vex, EvokerEntity evoker) {
        BlockPos pos = vex.getBlockPos();
        vex.discard();
        String group = ScoutParties.group(evoker);
        long[] cast = CASTS.computeIfAbsent(evoker.getUuid(), id -> new long[2]); // shortcut: entries stay after the evoker dies, a few bytes each; remove them on its death if a long-running server's memory climbs
        if (cast[0] != world.getTime()) {
            cast[0] = world.getTime(); // a new summon: its vexes all arrive in the same tick
            cast[1] = 0;
        }
        int perCast = evoker.getCommandTags().contains(ONE_STRAY_TAG) ? 1 : STRAYS_PER_CAST;
        if (group == null || cast[1] >= perCast || strays(world, evoker, group) >= MAX_STRAYS) {
            return;
        }
        StrayEntity stray = EntityType.STRAY.create(world, s -> {}, pos, SpawnReason.MOB_SUMMONED, false, false);
        if (stray == null) {
            return;
        }
        cast[1]++;
        stray.addCommandTag(MINION_TAG);
        stray.addCommandTag(group);
        stray.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET)); // skeletons burn in daylight without one
        stray.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
        if (evoker.getTarget() instanceof PlayerEntity player) {
            stray.setTarget(player);
        }
        world.spawnEntity(stray);
    }

    private static int strays(ServerWorld world, EvokerEntity evoker, String group) {
        return world.getEntitiesByClass(StrayEntity.class, evoker.getBoundingBox().expand(STRAY_RANGE),
                stray -> stray.isAlive() && stray.getCommandTags().contains(MINION_TAG) && stray.getCommandTags().contains(group)).size();
    }
}
