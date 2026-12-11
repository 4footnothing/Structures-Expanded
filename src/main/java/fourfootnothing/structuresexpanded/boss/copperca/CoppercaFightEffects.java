package fourfootnothing.structuresexpanded.boss.copperca;

import fourfootnothing.structuresexpanded.LoadedEntities;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

// His lightning never leaves fire; phase 3 rod hits make a mace-style smash.
public class CoppercaFightEffects {

    public static final String LIGHTNING_TAG = "copperca_lightning"; // put on the bolts his phase 3 arrows call (CoppercaTemple)
    private static final int FIRE_CLEAR_RADIUS = 3;
    private static final int SMASH_ATTACK_EVENT = 2013; // vanilla mace smash world event
    private static final BlockStateParticleEffect COPPER_BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.COPPER_BLOCK.getDefaultState());

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (!(source.getSource() instanceof PersistentProjectileEntity arrow)
                    || !arrow.getCommandTags().contains(ArrowTrailEvents.ROD_TAG)
                    || !(entity.getWorld() instanceof ServerWorld world)) {
                return;
            }
            world.syncWorldEvent(SMASH_ATTACK_EVENT, entity.getSteppingPos(), 750);
            CoppercaDisplays.particle(world, COPPER_BITS, entity.getX(), entity.getBodyY(0.5), entity.getZ(), 30, 0.3, 0.4, 0.3, 0.15);
            // Played twice to stand out over the boss music (volume can't go above 1).
            CoppercaDisplays.playSound(world, entity.getPos(), "minecraft:item.mace.smash_ground", 1.0F, 1.0F);
            CoppercaDisplays.playSound(world, entity.getPos(), "minecraft:item.mace.smash_ground", 1.0F, 1.0F);
        });
    }

    private static final LoadedEntities<LightningEntity> BOLTS = LoadedEntities.of(LightningEntity.class); // a whole-world scan every tick otherwise

    // Removes fire around his lightning the tick it appears (only called while a Copperca is loaded).
    public static void tick(ServerWorld world) {
        BOLTS.in(world).stream().filter(bolt -> bolt.getCommandTags().contains(LIGHTNING_TAG)).forEach(bolt -> {
            BlockPos centre = bolt.getBlockPos();
            for (BlockPos pos : BlockPos.iterate(centre.add(-FIRE_CLEAR_RADIUS, -FIRE_CLEAR_RADIUS, -FIRE_CLEAR_RADIUS), centre.add(FIRE_CLEAR_RADIUS, FIRE_CLEAR_RADIUS, FIRE_CLEAR_RADIUS))) {
                if (world.getBlockState(pos).getBlock() instanceof AbstractFireBlock) {
                    world.removeBlock(pos.toImmutable(), false);
                }
            }
        });
    }
}
