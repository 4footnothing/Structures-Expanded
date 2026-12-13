package fourfootnothing.structuresexpanded.gametest;

import fourfootnothing.structuresexpanded.effect.ModEffects;
import fourfootnothing.structuresexpanded.enchant.Hasty;
import fourfootnothing.structuresexpanded.enchant.Immunity;
import fourfootnothing.structuresexpanded.underground.TntMinerZombieEntity;
import fourfootnothing.structuresexpanded.underground.TntMiners;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.TallPlantBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.TestContext;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.List;

// TESTING.txt lines that a player trick would break (sections 5, 6, 9, 11), checked with players joined in the right game mode.
public class PlayerTricksTest {

    // 6: a spectator holding flint and steel can't light a TNT miner's back (a survival player behind it can).
    @GameTest
    public void spectatorCantLightTntMiner(TestContext context) {
        ServerWorld world = context.getWorld();
        floor(context, Blocks.STONE);
        TntMinerZombieEntity zombie = context.spawnEntity(TntMiners.TYPE, 3, 1, 4);
        zombie.setAiDisabled(true);
        zombie.setBodyYaw(0); // faces +z: behind it is -z
        Vec3d behind = context.getAbsolute(new Vec3d(3.5, 1, 2.5));
        ServerPlayerEntity spectator = TestPlayers.join(world, "spectator", GameMode.SPECTATOR, behind);
        ServerPlayerEntity survival = TestPlayers.join(world, "survivor", GameMode.SURVIVAL, behind);
        try {
            spectator.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            survival.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            ActionResult spectated = UseEntityCallback.EVENT.invoker().interact(spectator, world, Hand.MAIN_HAND, zombie, null);
            context.assertTrue(spectated == ActionResult.PASS && !zombie.isLit(), Text.literal("a spectator lit the TNT miner"));
            UseEntityCallback.EVENT.invoker().interact(survival, world, Hand.MAIN_HAND, zombie, null);
            context.assertTrue(zombie.isLit(), Text.literal("a survival player behind it couldn't light it (test setup wrong)"));
        } finally {
            zombie.discard();
            TestPlayers.quit(spectator);
            TestPlayers.quit(survival);
        }
        context.complete();
    }

    // 11: adventure mode bone meal does nothing to tall grass, tall dry grass or a lily pad; survival still grows them.
    @GameTest
    public void adventureBoneMealDoesNothing(TestContext context) {
        ServerWorld world = context.getWorld();
        ServerPlayerEntity adventurer = TestPlayers.join(world, "adventurer", GameMode.ADVENTURE, context.getAbsolute(new Vec3d(0.5, 1, 0.5)));
        ServerPlayerEntity survivor = TestPlayers.join(world, "grower", GameMode.SURVIVAL, context.getAbsolute(new Vec3d(0.5, 1, 0.5)));
        try {
            for (int x = 1; x <= 6; x += 5) { // x 1: adventure, x 6: survival
                ServerPlayerEntity player = x == 1 ? adventurer : survivor;
                BlockPos grass = new BlockPos(x, 1, 1), dry = new BlockPos(x, 1, 3), lily = new BlockPos(x, 1, 5);
                context.setBlockState(grass.down(), Blocks.GRASS_BLOCK);
                TallPlantBlock.placeAt(world, Blocks.TALL_GRASS.getDefaultState(), context.getAbsolutePos(grass), Block.NOTIFY_ALL);
                context.setBlockState(dry.down(), Blocks.SAND);
                context.setBlockState(dry, Blocks.TALL_DRY_GRASS);
                context.setBlockState(lily.down(), Blocks.WATER);
                context.setBlockState(lily, Blocks.LILY_PAD);
                boolean adventure = player == adventurer;
                for (BlockPos pos : new BlockPos[]{grass, dry, lily}) {
                    Block before = context.getBlockState(pos).getBlock();
                    boneMeal(context, player, pos);
                    boolean same = context.getBlockState(pos).isOf(before);
                    context.assertTrue(same == adventure, Text.literal((adventure ? "adventure bone meal changed " : "survival bone meal didn't grow ") + before.getName().getString()));
                }
            }
        } finally {
            TestPlayers.quit(adventurer);
            TestPlayers.quit(survivor);
        }
        context.complete();
    }

    private static void boneMeal(TestContext context, ServerPlayerEntity player, BlockPos relative) {
        BlockPos pos = context.getAbsolutePos(relative);
        ItemStack stack = new ItemStack(Items.BONE_MEAL, 8);
        player.setStackInHand(Hand.MAIN_HAND, stack);
        player.interactionManager.interactBlock(player, context.getWorld(), stack, Hand.MAIN_HAND, new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));
    }

    // 5: with a full set of Immunity armour, milk keeps Bad Dealer and the Revenges at their time left (it used to shorten it on every milk).
    @GameTest
    public void milkKeepsCursesUnderImmunity(TestContext context) {
        ServerWorld world = context.getWorld();
        ServerPlayerEntity player = TestPlayers.join(world, "milker", GameMode.SURVIVAL, context.getAbsolute(new Vec3d(2.5, 1, 2.5)));
        try {
            RegistryEntry<Enchantment> immunity = enchantment(world, Immunity.KEY);
            Item[] armour = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack piece = new ItemStack(armour[i]);
                piece.addEnchantment(immunity, 1);
                player.equipStack(slots[i], piece);
            }
            List<RegistryEntry<StatusEffect>> curses = List.of(ModEffects.BAD_DEALER, ModEffects.ALEXNOSEDERS_REVENGE, ModEffects.ILLUSIONERS_REVENGE);
            for (RegistryEntry<StatusEffect> curse : curses) {
                player.addStatusEffect(new StatusEffectInstance(curse, 2000));
                int duration = player.getStatusEffect(curse).getDuration();
                context.assertTrue(duration == 1000, Text.literal("a full Immunity set should halve " + curse.getIdAsString() + " to 1000 ticks, got " + duration));
            }
            for (int i = 0; i < 3; i++) {
                new ItemStack(Items.MILK_BUCKET).finishUsing(world, player);
            }
            for (RegistryEntry<StatusEffect> curse : curses) {
                StatusEffectInstance after = player.getStatusEffect(curse);
                context.assertTrue(after != null && after.getDuration() == 1000, Text.literal("milk changed " + curse.getIdAsString() + ": 1000 -> " + (after == null ? "gone" : after.getDuration())));
            }
        } finally {
            TestPlayers.quit(player);
        }
        context.complete();
    }

    // 9: Hasty counts stone, not torches or flowers (instant breaks).
    @GameTest
    public void hastySkipsInstantBreaks(TestContext context) {
        ServerWorld world = context.getWorld();
        ServerPlayerEntity player = TestPlayers.join(world, "miner", GameMode.SURVIVAL, context.getAbsolute(new Vec3d(0.5, 1, 0.5)));
        try {
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            pickaxe.addEnchantment(enchantment(world, Hasty.KEY), 1);
            player.setStackInHand(Hand.MAIN_HAND, pickaxe);
            floor(context, Blocks.STONE);
            context.setBlockState(2, 1, 2, Blocks.TORCH);
            context.setBlockState(3, 1, 2, Blocks.POPPY);
            context.setBlockState(4, 1, 2, Blocks.DANDELION);
            breakBlock(context, player, 2, 1, 2);
            breakBlock(context, player, 3, 1, 2);
            breakBlock(context, player, 4, 1, 2);
            context.assertTrue(mined(player) == 0, Text.literal("Hasty counted a torch / flower: " + mined(player)));
            breakBlock(context, player, 5, 0, 2);
            context.assertTrue(mined(player) == 1, Text.literal("Hasty didn't count stone: " + mined(player)));
        } finally {
            TestPlayers.quit(player);
        }
        context.complete();
    }

    private static void breakBlock(TestContext context, ServerPlayerEntity player, int x, int y, int z) {
        BlockPos pos = context.getAbsolutePos(new BlockPos(x, y, z));
        context.assertTrue(player.interactionManager.tryBreakBlock(pos), Text.literal("couldn't break " + context.getWorld().getBlockState(pos)));
    }

    private static int mined(ServerPlayerEntity player) {
        return player.getMainHandStack().getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt().getInt("structuresexpanded_hasty_mined", 0);
    }

    static RegistryEntry<Enchantment> enchantment(ServerWorld world, RegistryKey<Enchantment> key) {
        return world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(key);
    }

    static void floor(TestContext context, Block block) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlockState(x, 0, z, block);
            }
        }
    }
}
