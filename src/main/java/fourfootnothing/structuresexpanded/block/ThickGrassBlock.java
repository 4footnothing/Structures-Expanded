package fourfootnothing.structuresexpanded.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldEvents;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.jetbrains.annotations.Nullable;

// Thick grass: tall grass with a third block (bottom / middle / top). Breaking any part takes the whole plant, its drop comes once (the bottom's loot).
public class ThickGrassBlock extends PlantBlock {

    public enum Part implements StringIdentifiable {
        BOTTOM, MIDDLE, TOP;

        @Override
        public String asString() {
            return name().toLowerCase();
        }
    }

    public static final MapCodec<ThickGrassBlock> CODEC = createCodec(ThickGrassBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.of("part", Part.class);
    private static final int SILENT = Block.NOTIFY_LISTENERS | Block.FORCE_STATE; // no neighbour updates: the parts never see each other half placed

    public ThickGrassBlock(Settings settings) {
        super(settings);
        setDefaultState(stateManager.getDefaultState().with(PART, Part.BOTTOM));
    }

    @Override
    public MapCodec<ThickGrassBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    // All three parts (pos = the bottom); whatever stood there is replaced without drops.
    public static void placeAt(WorldAccess world, BlockPos pos, int flags) {
        for (Part part : Part.values()) {
            world.setBlockState(pos.up(part.ordinal()), ModBlocks.THICK_GRASS.getDefaultState().with(PART, part), flags);
        }
    }

    // Bone meal on tall grass: grows over it. False if a block is in the way above.
    public static boolean growOver(World world, BlockPos tallGrassBottom) {
        if (!world.isAir(tallGrassBottom.up(2))) {
            return false;
        }
        if (!world.isClient()) {
            placeAt(world, tallGrassBottom, SILENT);
        }
        return true;
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        Part part = state.get(PART);
        if (part == Part.BOTTOM) {
            return super.canPlaceAt(state, world, pos);
        }
        BlockState below = world.getBlockState(pos.down());
        return below.isOf(this) && below.get(PART).ordinal() == part.ordinal() - 1;
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
                                                   BlockPos neighborPos, BlockState neighborState, Random random) {
        Part part = state.get(PART);
        if (direction == Direction.UP && part != Part.TOP && !(neighborState.isOf(this) && neighborState.get(PART).ordinal() == part.ordinal() + 1)) {
            return Blocks.AIR.getDefaultState(); // the part above went
        }
        return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random); // the part below / the ground
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        BlockPos pos = ctx.getBlockPos();
        World world = ctx.getWorld();
        return pos.getY() < world.getTopYInclusive() - 1 && world.getBlockState(pos.up()).canReplace(ctx) && world.getBlockState(pos.up(2)).canReplace(ctx)
                ? super.getPlacementState(ctx) : null;
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        world.setBlockState(pos.up(), state.with(PART, Part.MIDDLE), Block.NOTIFY_ALL);
        world.setBlockState(pos.up(2), state.with(PART, Part.TOP), Block.NOTIFY_ALL);
    }

    // Whichever part is broken drops what the bottom would (once), the other two go without drops.
    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient()) {
            if (!player.shouldSkipBlockDrops()) {
                dropStacks(getDefaultState(), world, pos, null, player, player.getMainHandStack());
            }
            BlockPos bottom = pos.down(state.get(PART).ordinal());
            for (int i = 0; i < 3; i++) {
                BlockPos part = bottom.up(i);
                BlockState there = world.getBlockState(part);
                if (!part.equals(pos) && there.isOf(this)) {
                    world.setBlockState(part, Blocks.AIR.getDefaultState(), SILENT | Block.SKIP_DROPS);
                    world.syncWorldEvent(player, WorldEvents.BLOCK_BROKEN, part, Block.getRawIdFromState(there));
                }
            }
        }
        return super.onBreak(world, pos, state, player);
    }

    @Override
    public void afterBreak(World world, PlayerEntity player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool) {
        super.afterBreak(world, player, pos, Blocks.AIR.getDefaultState(), blockEntity, tool); // already dropped in onBreak
    }

    // The three parts share one random offset.
    @Override
    protected long getRenderingSeed(BlockState state, BlockPos pos) {
        return MathHelper.hashCode(pos.getX(), pos.getY() - state.get(PART).ordinal(), pos.getZ());
    }
}
