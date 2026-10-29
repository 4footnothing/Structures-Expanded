package fourfootnothing.structuresexpanded.boss.copperca;

import fourfootnothing.structuresexpanded.boss.StructureBossDrops;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.Arrays;
import java.util.List;

// Extra loot Copperca bursts into at the end of his death animation (on top of his normal skeleton drops).
public class CoppercaLoot {

    private record Drop(Item item, int min, int max) {
    }

    private static final Drop[] DROPS = {
            new Drop(Items.RAW_COPPER, 12, 32),
            new Drop(Items.COPPER_INGOT, 12, 32),
            new Drop(Items.COPPER_BLOCK, 2, 7),
            new Drop(Items.ARROW, 5, 30),
            new Drop(Items.BONE, 4, 16)
    };
    private static final int PER_ENTITY = 8;   // split into small stacks so it sprays out
    private static final double SPREAD = 0.25;

    // For the Book of Crafting and Brewery's Drops pages.
    public static List<StructureBossDrops.Shown> shown() {
        return Arrays.stream(DROPS).map(drop -> new StructureBossDrops.Shown(new ItemStack(drop.item()), drop.min(), drop.max())).toList();
    }

    public static void drop(ServerWorld world, Vec3d pos) {
        Random random = world.getRandom();
        for (Drop drop : DROPS) {
            int left = MathHelper.nextBetween(random, drop.min(), drop.max());
            while (left > 0) {
                int count = Math.min(left, PER_ENTITY);
                left -= count;
                ItemEntity item = new ItemEntity(world, pos.x, pos.y, pos.z, new ItemStack(drop.item(), count),
                        (random.nextDouble() - 0.5) * 2 * SPREAD, 0.25 + random.nextDouble() * 0.3, (random.nextDouble() - 0.5) * 2 * SPREAD);
                item.setToDefaultPickupDelay();
                world.spawnEntity(item);
            }
        }
    }
}
