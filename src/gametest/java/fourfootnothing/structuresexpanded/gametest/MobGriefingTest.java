package fourfootnothing.structuresexpanded.gametest;

import fourfootnothing.structuresexpanded.underground.TntMinerZombieEntity;
import fourfootnothing.structuresexpanded.underground.TntMiners;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.block.Blocks;
import net.minecraft.entity.TntEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.TestContext;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

// 6: with mobGriefing off a TNT miner's lit back TNT and its thrown TNT break no blocks; a plain TNT in the same world still does
// (so the floor can break). Runs in its own batch with the rule off (test_environment/no_mob_griefing.json).
public class MobGriefingTest {

    @GameTest(environment = "structuresexpanded-gametest:no_mob_griefing", maxTicks = 200)
    public void tntMinerKeepsBlocks(TestContext context) {
        ServerWorld world = context.getWorld();
        PlayerTricksTest.floor(context, Blocks.STONE);
        TntMinerZombieEntity zombie = context.spawnEntity(TntMiners.TYPE, 2, 1, 4);
        zombie.setAiDisabled(true);
        zombie.setBodyYaw(0);
        ServerPlayerEntity player = TestPlayers.join(world, "lighter", GameMode.SURVIVAL, context.getAbsolute(new Vec3d(2.5, 1, 1.5)));
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        player.getAbilities().invulnerable = true;
        UseEntityCallback.EVENT.invoker().interact(player, world, Hand.MAIN_HAND, zombie, null);
        context.assertTrue(zombie.isLit(), Text.literal("couldn't light the TNT miner"));
        Vec3d thrown = context.getAbsolute(new Vec3d(5.5, 1, 4.5));
        TntEntity minerTnt = new TntEntity(world, thrown.x, thrown.y, thrown.z, zombie); // its owner makes it the miner's thrown TNT (TntEntityMixin)
        minerTnt.setFuse(5);
        world.spawnEntity(minerTnt);
        context.waitAndRun(60, () -> {
            try {
                context.assertTrue(!zombie.isAlive(), Text.literal("the TNT miner's back TNT never went off"));
                context.assertTrue(stoneLeft(context, 0, 7) == 64, Text.literal("a TNT miner's blast broke blocks with mobGriefing off (" + (64 - stoneLeft(context, 0, 7)) + " gone)"));
                Vec3d plain = context.getAbsolute(new Vec3d(4.5, 1, 4.5));
                TntEntity tnt = new TntEntity(world, plain.x, plain.y, plain.z, null);
                tnt.setFuse(1);
                world.spawnEntity(tnt);
            } finally {
                TestPlayers.quit(player);
            }
        });
        context.waitAndRun(80, () -> {
            context.assertTrue(stoneLeft(context, 0, 7) < 64, Text.literal("a plain TNT broke nothing either: the test can't tell"));
            context.complete();
        });
    }

    private static int stoneLeft(TestContext context, int from, int to) {
        int stone = 0;
        for (int x = from; x <= to; x++) {
            for (int z = from; z <= to; z++) {
                stone += context.getBlockState(new BlockPos(x, 0, z)).isOf(Blocks.STONE) ? 1 : 0;
            }
        }
        return stone;
    }
}
