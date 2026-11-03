package fourfootnothing.structuresexpanded.boss.withered;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

// His target hides in a gap too low for him (a block 2 over their feet): he swaps his sword for a netherite pickaxe
// and digs toward them, one block every 0.4s (over his own head first, then the 3 blocks in front), until he reaches them or they leave the gap.
class WitheredMining {

    private static final int DIG_INTERVAL = 8;
    private static final double REACHED = 1.5;

    static boolean inLowGap(ServerWorld world, ServerPlayerEntity target) {
        BlockPos above = target.getBlockPos().up(2);
        return !world.getBlockState(above).getCollisionShape(world, above).isEmpty();
    }

    static void start(MobEntity boss, ServerWorld world) {
        boss.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_PICKAXE));
        boss.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
        CoppercaDisplays.playSound(world, boss.getPos(), "item.armor.equip_netherite", 1.5F, 0.6F);
    }

    // Every tick while digging; false once he's done (sword back in hand).
    static boolean tick(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        if (!inLowGap(world, target) || boss.distanceTo(target) <= REACHED) {
            WitheredBoss.gear(boss, WitheredBoss.SLOTS.length - 1);
            return false;
        }
        if (boss.age % DIG_INTERVAL == 0) {
            dig(boss, world, target);
        }
        return true;
    }

    private static void dig(MobEntity boss, ServerWorld world, ServerPlayerEntity target) {
        BlockPos feet = boss.getBlockPos();
        BlockPos ahead = feet.offset(Direction.getFacing(target.getX() - boss.getX(), 0, target.getZ() - boss.getZ()));
        boss.getLookControl().lookAt(target);
        for (BlockPos pos : new BlockPos[]{feet.up(2), ahead.up(2), ahead.up(), ahead}) {
            BlockState state = world.getBlockState(pos);
            if (!state.getCollisionShape(world, pos).isEmpty() && state.getHardness(world, pos) >= 0 && !BossArenas.isProtected(world, pos)) {
                boss.swingHand(Hand.MAIN_HAND);
                world.breakBlock(pos, true, boss);
                break;
            }
        }
        boss.getNavigation().startMovingTo(target, 1);
    }
}
