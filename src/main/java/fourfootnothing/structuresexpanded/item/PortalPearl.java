package fourfootnothing.structuresexpanded.item;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

// Portal Pearl (Portal Gun gives one): never used up; using it takes you to the next dimension, Overworld -> Nether -> End -> Overworld
// (sneaking: the other way), at the matching spot (Nether coordinates are an eighth; the End uses the Overworld's). It lands you on the
// nearest safe spot within 24 blocks (solid floor, nothing harmful, room to stand; in the Nether under the roof). None: the Overworld's
// spawn, the End's main island, or a 3x3 obsidian ledge in the Nether. 5 s cooldown.
public class PortalPearl extends Item {

    public static final RegistryKey<Item> KEY = RegistryKey.of(RegistryKeys.ITEM, Structuresexpanded.id("portal_pearl"));
    public static final Item ITEM = new PortalPearl(new Item.Settings().registryKey(KEY).maxCount(1).useCooldown(5.0F).rarity(Rarity.EPIC));
    private static final List<RegistryKey<World>> CYCLE = List.of(World.OVERWORLD, World.NETHER, World.END);
    private static final int SEARCH = 24, STEP = 3, NETHER_FLOOR = 32, NETHER_LEDGE = 70;

    private PortalPearl(Settings settings) {
        super(settings);
    }

    public static void register() {
        Registry.register(Registries.ITEM, KEY, ITEM);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.addAfter(EndermanPearl.ITEM, ITEM));
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (!(user instanceof ServerPlayerEntity player) || !(world instanceof ServerWorld from)) {
            return ActionResult.SUCCESS;
        }
        int at = CYCLE.indexOf(from.getRegistryKey());
        RegistryKey<World> next = CYCLE.get(Math.floorMod((at < 0 ? 0 : at) + (player.isSneaking() ? -1 : 1), CYCLE.size()));
        ServerWorld to = from.getServer().getWorld(next);
        if (to == null) {
            return ActionResult.FAIL;
        }
        double scale = scale(from) / scale(to);
        BlockPos spot = safeSpot(to, BlockPos.ofFloored(to.getWorldBorder().clamp(player.getX() * scale, player.getY(), player.getZ() * scale)));
        from.spawnParticles(ParticleTypes.PORTAL, player.getX(), player.getBodyY(0.5), player.getZ(), 60, 0.4, 0.8, 0.4, 0.4);
        from.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1F, 0.8F);
        player.stopRiding();
        player.teleport(to, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, Set.of(), player.getYaw(), player.getPitch(), true);
        player.onLanding();
        to.spawnParticles(ParticleTypes.REVERSE_PORTAL, spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 60, 0.4, 0.8, 0.4, 0.2);
        to.playSound(null, spot, SoundEvents.BLOCK_PORTAL_TRAVEL, SoundCategory.PLAYERS, 0.4F, 1.4F);
        player.incrementStat(Stats.USED.getOrCreateStat(this));
        return ActionResult.SUCCESS;
    }

    private static double scale(ServerWorld world) {
        return world.getRegistryKey() == World.NETHER ? 8 : 1;
    }

    // The nearest safe spot round 'target' (rings 3 blocks apart), else the dimension's fallback.
    private static BlockPos safeSpot(ServerWorld world, BlockPos target) {
        BlockPos found = around(world, target);
        if (found != null) {
            return found;
        }
        if (world.getRegistryKey() == World.END) { // the main island
            found = around(world, BlockPos.ORIGIN);
            if (found != null) {
                return found;
            }
        }
        if (world.getRegistryKey() == World.NETHER) {
            return ledge(world, target.withY(NETHER_LEDGE));
        }
        return world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, world.getSpawnPos());
    }

    @Nullable
    private static BlockPos around(ServerWorld world, BlockPos target) {
        for (int r = 0; r <= SEARCH; r += STEP) {
            for (int dx = -r; dx <= r; dx += STEP) {
                for (int dz = -r; dz <= r; dz += STEP) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue; // only this ring
                    }
                    BlockPos found = column(world, target.getX() + dx, target.getZ() + dz, target.getY());
                    if (found != null) {
                        return found;
                    }
                }
            }
        }
        return null;
    }

    // A safe spot in this column: the Nether's nearest to the height you came from, under its roof; elsewhere the surface.
    @Nullable
    private static BlockPos column(ServerWorld world, int x, int z, int fromY) {
        world.getChunk(x >> 4, z >> 4); // generated if it isn't yet
        if (world.getRegistryKey() == World.NETHER) {
            int top = world.getLogicalHeight() - 4, start = Math.clamp(fromY, NETHER_FLOOR, top);
            for (int d = 0; d <= top - NETHER_FLOOR; d++) {
                for (int y : new int[] {start - d, start + d}) {
                    if (y >= NETHER_FLOOR && y <= top && safe(world, new BlockPos(x, y, z))) {
                        return new BlockPos(x, y, z);
                    }
                }
            }
            return null;
        }
        BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        return top.getY() > world.getBottomY() && safe(world, top) ? top : null;
    }

    // Standing here: a solid, harmless floor, and two empty, dry blocks.
    private static boolean safe(ServerWorld world, BlockPos feet) {
        BlockPos floor = feet.down();
        BlockState ground = world.getBlockState(floor);
        if (!ground.isSideSolidFullSquare(world, floor, Direction.UP) || ground.isOf(Blocks.MAGMA_BLOCK) || ground.isOf(Blocks.CAMPFIRE)
                || ground.isOf(Blocks.SOUL_CAMPFIRE) || ground.isOf(Blocks.CACTUS) || !world.getFluidState(floor).isEmpty()) {
            return false;
        }
        for (BlockPos pos : new BlockPos[] {feet, feet.up()}) {
            BlockState state = world.getBlockState(pos);
            if (!state.getCollisionShape(world, pos).isEmpty() || !world.getFluidState(pos).isEmpty() || state.isIn(BlockTags.FIRE)
                    || state.isOf(Blocks.SWEET_BERRY_BUSH) || state.isOf(Blocks.POWDER_SNOW) || state.isOf(Blocks.COBWEB)) {
                return false;
            }
        }
        return true;
    }

    // Nowhere safe in the Nether: a 3x3 obsidian ledge with room above, like a portal makes.
    private static BlockPos ledge(ServerWorld world, BlockPos feet) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.setBlockState(feet.add(dx, -1, dz), Blocks.OBSIDIAN.getDefaultState());
                for (int dy = 0; dy < 3; dy++) {
                    world.setBlockState(feet.add(dx, dy, dz), Blocks.AIR.getDefaultState());
                }
            }
        }
        return feet;
    }
}
