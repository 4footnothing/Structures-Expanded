package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FrostedIceBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

// Ice Walker (potion: mundane + iceolite 2:00, + hardened iceolite 4:00): Frost Walker II without the enchantment. Water under and round
// you (3 blocks) freezes into frosted ice while you're on the ground; it melts again as usual. Every block counts for Water To Ice.
public class IceWalkerEffect extends StatusEffect {

    private static final int RADIUS = 3;

    public IceWalkerEffect() {
        super(StatusEffectCategory.BENEFICIAL, 0x8FD3F4); // ice blue
    }

    @Override
    public boolean canApplyUpdateEffect(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyUpdateEffect(ServerWorld world, LivingEntity entity, int amplifier) {
        if (!entity.isOnGround()) {
            return true;
        }
        BlockState ice = Blocks.FROSTED_ICE.getDefaultState();
        BlockPos feet = entity.getBlockPos();
        int frozen = 0;
        for (BlockPos pos : BlockPos.iterate(feet.add(-RADIUS, -1, -RADIUS), feet.add(RADIUS, -1, RADIUS))) {
            if (pos.isWithinDistance(entity.getPos(), RADIUS) && world.getBlockState(pos.up()).isAir() && world.getBlockState(pos) == FrostedIceBlock.getMeltedState()
                    && ice.canPlaceAt(world, pos) && world.canPlace(ice, pos, ShapeContext.absent())) {
                world.setBlockState(pos, ice);
                world.scheduleBlockTick(pos, Blocks.FROSTED_ICE, MathHelper.nextInt(entity.getRandom(), 60, 120));
                frozen++;
            }
        }
        if (frozen > 0 && entity instanceof ServerPlayerEntity player) {
            player.increaseStat(ProgressAdvancements.WATER_FROZEN, frozen);
        }
        return true;
    }
}
