package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.block.ArenaIceBlock;
import fourfootnothing.structuresexpanded.boss.BossProjectiles;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.StrayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Small ice platforms floating over the arena, a stray on each that can't leave it and shoots at the players: phase 2 has eight in a
// ring near the rim (7 up), phase 4 four over slice lines, halfway between arms, so no hand runs into them (9 up). Killing the stray crumbles its platform; any player
// projectile hitting the platform crumbles it and kills the stray. The phase's end crumbles whatever is left, strays and all.
final class IllusionerPlatforms {

    private static final int TARGET_EVERY = 20;
    private static final double LEASH = 1.3;
    private static final BlockState PACKED = ArenaIceBlock.of(Blocks.PACKED_ICE.getDefaultState()), BLUE = ArenaIceBlock.of(Blocks.BLUE_ICE.getDefaultState()); // let light through
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    static final String TAG = "illusioner_platform";

    static final class Platform { // saved in its fight (blocks and strays are the world's)
        static final Codec<Platform> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("centre").forGetter(p -> p.centre),
                BlockPos.CODEC.listOf().fieldOf("blocks").forGetter(p -> p.blocks),
                Uuids.INT_STREAM_CODEC.optionalFieldOf("stray").forGetter(p -> Optional.ofNullable(p.stray)),
                Codec.BOOL.fieldOf("down").forGetter(p -> p.down)
        ).apply(instance, (centre, blocks, stray, down) -> {
            Platform platform = new Platform(centre);
            platform.blocks.addAll(blocks);
            platform.stray = stray.orElse(null);
            platform.down = down;
            return platform;
        }));

        final BlockPos centre; // the middle block
        final List<BlockPos> blocks = new ArrayList<>();
        UUID stray;
        boolean down;

        Platform(BlockPos centre) {
            this.centre = centre;
        }

        Vec3d top() {
            return Vec3d.ofBottomCenter(centre.up());
        }

        Box box() {
            return new Box(centre).expand(2.6, 0.6, 2.6);
        }
    }

    // Platforms at these angles round the middle (atan2 radians), 'distance' of the radius out, 'height' over the floor.
    static List<Platform> spawn(ServerWorld world, IllusionerBoss.Fight fight, double[] angles, double distance, int height) {
        PupilArena arena = fight.arena;
        List<Platform> platforms = new ArrayList<>();
        for (double angle : angles) {
            Platform platform = new Platform(BlockPos.ofFloored(arena.centre.x + Math.cos(angle) * arena.radius * distance, arena.floorY + height,
                    arena.centre.z + Math.sin(angle) * arena.radius * distance));
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz <= 5) {
                        BlockPos pos = platform.centre.add(dx, 0, dz);
                        if (PupilArena.isClear(world.getBlockState(pos))) {
                            world.setBlockState(pos, dx * dx + dz * dz >= 4 ? BLUE : PACKED, FLAGS);
                            platform.blocks.add(pos);
                        }
                    }
                }
            }
            StrayEntity stray = EntityType.STRAY.create(world, mob -> {}, platform.centre.up(), SpawnReason.MOB_SUMMONED, false, false);
            if (stray != null) {
                Vec3d top = platform.top();
                stray.refreshPositionAndAngles(top.x, top.y, top.z, 0, 0);
                stray.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                stray.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET)); // no burning in the sun
                stray.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
                stray.setEquipmentDropChance(EquipmentSlot.HEAD, 0);
                stray.setPersistent();
                stray.addCommandTag(TAG);
                stray.addCommandTag(fight.group);
                world.spawnEntity(stray);
                platform.stray = stray.getUuid();
            }
            Vec3d top = platform.top();
            CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, top.x, top.y, top.z, 40, 1.5, 0.5, 1.5, 0.1);
            CoppercaDisplays.playSound(world, top, "minecraft:block.glass.place", 3F, 0.6F);
            platforms.add(platform);
        }
        return platforms;
    }

    static void tick(ServerWorld world, IllusionerBoss.Fight fight, List<Platform> platforms) {
        for (Platform platform : platforms) {
            if (platform.down) {
                continue;
            }
            if (!(world.getEntity(platform.stray) instanceof StrayEntity stray) || !stray.isAlive()) {
                crumble(world, platform); // its stray was killed
                continue;
            }
            if (!world.getEntitiesByClass(ProjectileEntity.class, platform.box(), projectile -> projectile.getOwner() instanceof PlayerEntity).isEmpty()) {
                crumble(world, platform); // shot: down it goes, and the stray with it
                stray.kill(world);
                continue;
            }
            Vec3d top = platform.top();
            if (stray.getPos().subtract(top).horizontalLength() > LEASH || stray.getY() < top.y - 0.4) {
                stray.refreshPositionAndAngles(top.x, top.y, top.z, stray.getYaw(), stray.getPitch());
                stray.setVelocity(Vec3d.ZERO);
                stray.getNavigation().stop();
            }
            if (fight.age % TARGET_EVERY == 0) {
                ServerPlayerEntity target = IllusionerBoss.target(world, stray, fight);
                if (target != null) {
                    stray.setTarget(target);
                }
            }
        }
    }

    // The platform breaks apart and falls.
    private static void crumble(ServerWorld world, Platform platform) {
        platform.down = true;
        Random random = world.getRandom();
        for (BlockPos pos : platform.blocks) {
            BlockState state = world.getBlockState(pos);
            if (!PupilArena.isIce(state)) {
                continue;
            }
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
            Vec3d at = Vec3d.ofCenter(pos);
            UUID piece = BossProjectiles.summonBlock(world, at, state, 0.9F);
            BossProjectiles.launch(world, piece, true, 0.9F, 0.2F + random.nextFloat() * 0.3F, at,
                    new Vec3d((random.nextDouble() - 0.5) * 0.3, 0.1, (random.nextDouble() - 0.5) * 0.3), 0.06, (w, player, impact) -> {
                    }, (w, impact) -> CoppercaDisplays.particle(w, new BlockStateParticleEffect(ParticleTypes.BLOCK, PACKED), impact.x, impact.y + 0.2, impact.z, 8, 0.3, 0.1, 0.3, 0.1));
        }
        Vec3d top = platform.top();
        CoppercaDisplays.particle(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, BLUE), top.x, top.y - 0.5, top.z, 40, 1.5, 0.3, 1.5, 0.2);
        CoppercaDisplays.playSound(world, top, "minecraft:block.glass.break", 3F, 0.6F);
    }

    // Its phase is over: every platform left crumbles and its stray dies.
    static void end(ServerWorld world, List<Platform> platforms) {
        for (Platform platform : platforms) {
            if (!platform.down) {
                crumble(world, platform);
                if (world.getEntity(platform.stray) instanceof StrayEntity stray && stray.isAlive()) {
                    stray.kill(world);
                }
            }
        }
        platforms.clear();
    }

    static void clear(ServerWorld world, List<Platform> platforms) {
        for (Platform platform : platforms) {
            for (BlockPos pos : platform.blocks) {
                if (PupilArena.isIce(world.getBlockState(pos))) {
                    world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
                }
            }
            if (platform.stray != null && world.getEntity(platform.stray) != null) {
                world.getEntity(platform.stray).discard();
            }
        }
        platforms.clear();
    }
}
