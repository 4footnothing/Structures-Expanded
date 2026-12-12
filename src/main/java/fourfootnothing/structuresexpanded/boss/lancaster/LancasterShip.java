package fourfootnothing.structuresexpanded.boss.lancaster;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.BossSummons;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.effect.NegotiatorEffect;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Lancaster's ship: its chests and barrels stay shut until enough trades are made with him (anyone's count). Every 3 trades open the
// next container, poorest loot first (value from VALUES, ±25% random so similar ones come in any order); the newly opened one gets a
// spinning emerald and a glowing outline until someone looks inside. While he lives, survival players can't break locked ones,
// hoppers can't pull from them (HopperBlockEntityMixin) and explosions break them without spilling anything (ExplosionImplMixin);
// a creative player breaking one gets nothing out of it either (its loot only comes through trading). When he dies, whatever is still
// locked is emptied. Unlocking the last one gives the trading player Lancaster's Friend.
// Empty containers are never locked. The order and the count live on Lancaster (attachment), worked out the first time he loads.
public class LancasterShip {

    public static final int TRADES_PER_CONTAINER = 3;
    public static final RegistryKey<Structure> AIRSHIP = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("trading_airship"));
    private static final String MARKER_TAG = "lancaster_marker";
    private static String sessionTag = newSession(); // a new one per server run: markers of an earlier run are dropped on load
    private static final int SPIN_TICKS = 10; // per quarter turn of the emerald
    private static final float EMERALD_SIZE = 0.6F;
    private static final double LOOT_TABLE_VALUE = 20; // a container whose loot isn't rolled yet

    // Per item; anything else by its rarity (common, uncommon, rare, epic), enchanted items + ENCHANTED_BONUS.
    private static final Map<Item, Double> VALUES = Map.ofEntries(
            Map.entry(Items.ENCHANTED_GOLDEN_APPLE, 60.0), Map.entry(Items.GOLDEN_APPLE, 6.0), Map.entry(Items.GOLDEN_CARROT, 1.0),
            Map.entry(Items.DIAMOND, 9.0), Map.entry(Items.DIAMOND_BLOCK, 81.0), Map.entry(Items.DIAMOND_HORSE_ARMOR, 15.0), Map.entry(Items.DIAMOND_SWORD, 12.0),
            Map.entry(Items.NETHERITE_SCRAP, 30.0), Map.entry(Items.ANCIENT_DEBRIS, 25.0),
            Map.entry(Items.EMERALD, 1.0), Map.entry(Items.EMERALD_BLOCK, 9.0),
            Map.entry(Items.GOLD_INGOT, 1.0), Map.entry(Items.GOLD_BLOCK, 9.0), Map.entry(Items.GOLD_NUGGET, 0.1),
            Map.entry(Items.RAW_GOLD, 0.8), Map.entry(Items.RAW_GOLD_BLOCK, 7.0), Map.entry(Items.GOLD_ORE, 0.8),
            Map.entry(Items.IRON_INGOT, 0.5), Map.entry(Items.IRON_BLOCK, 4.5), Map.entry(Items.IRON_NUGGET, 0.05),
            Map.entry(Items.RAW_IRON, 0.4), Map.entry(Items.RAW_IRON_BLOCK, 3.6), Map.entry(Items.IRON_ORE, 0.4),
            Map.entry(Items.RAW_COPPER, 0.1), Map.entry(Items.RAW_COPPER_BLOCK, 0.9), Map.entry(Items.COPPER_ORE, 0.1),
            Map.entry(Items.ENCHANTED_BOOK, 8.0), Map.entry(Items.EXPERIENCE_BOTTLE, 1.0), Map.entry(Items.ENDER_PEARL, 1.0), Map.entry(Items.ENDER_EYE, 2.0),
            Map.entry(Items.ENDER_CHEST, 10.0), Map.entry(Items.ENCHANTING_TABLE, 10.0), Map.entry(Items.GOAT_HORN, 4.0),
            Map.entry(Items.SPYGLASS, 2.0), Map.entry(Items.CLOCK, 2.0), Map.entry(Items.AMETHYST_SHARD, 0.3), Map.entry(Items.AMETHYST_BLOCK, 1.2),
            Map.entry(Items.BOW, 3.0), Map.entry(Items.CROSSBOW, 3.0), Map.entry(Items.WOLF_ARMOR, 3.0), Map.entry(Items.SKELETON_SKULL, 5.0),
            Map.entry(Items.HOPPER, 2.0), Map.entry(Items.HOPPER_MINECART, 2.5), Map.entry(Items.SLIME_BLOCK, 1.0),
            Map.entry(Items.LAVA_BUCKET, 1.0), Map.entry(Items.COAL_BLOCK, 0.5), Map.entry(Items.FIREWORK_ROCKET, 1.0)); // rockets: elytra fuel
    private static final double[] RARITY_VALUES = {0.03, 1, 4, 10};
    private static final double ENCHANTED_BONUS = 4;

    // containers: every lockable container (both halves of a double chest) in unlock order; opened: the ones someone has looked into.
    private record Lock(BlockBox box, List<List<BlockPos>> containers, int trades, List<Integer> opened) {
        static final Codec<Lock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockBox.CODEC.fieldOf("box").forGetter(Lock::box),
                BlockPos.CODEC.listOf().listOf().fieldOf("containers").forGetter(Lock::containers),
                Codec.INT.fieldOf("trades").forGetter(Lock::trades),
                Codec.INT.listOf().fieldOf("opened").forGetter(Lock::opened)
        ).apply(instance, Lock::new));

        int unlocked() {
            return Math.min(trades / TRADES_PER_CONTAINER, containers.size());
        }

        int indexOf(BlockPos pos) {
            for (int i = 0; i < containers.size(); i++) {
                if (containers.get(i).contains(pos)) {
                    return i;
                }
            }
            return -1;
        }
    }

    private record Container(List<BlockPos> halves, double value) {
    }

    private record Found(WanderingTraderEntity lancaster, Lock lock, int index) {
        boolean locked() {
            return index >= lock.unlocked();
        }
    }

    private static final AttachmentType<Lock> LOCK = AttachmentRegistry.createPersistent(Structuresexpanded.id("lancaster_ship_lock"), Lock.CODEC);
    private static final Map<UUID, ServerWorld> SHIPS = new HashMap<>(); // loaded Lancasters that have a ship
    private static final Map<UUID, Map<Integer, List<UUID>>> MARKERS = new HashMap<>(); // per Lancaster: container -> its displays (emerald first)
    private static final List<Entity> STALE = new ArrayList<>(); // markers from an earlier run, removed next tick

    static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            Found found = player.isCreative() || player.isSpectator() ? null : find(world, hit.getBlockPos());
            if (found == null) {
                return ActionResult.PASS;
            }
            if (found.locked()) {
                int more = (found.index() + 1) * TRADES_PER_CONTAINER - found.lock().trades();
                player.sendMessage(Text.literal("Trade with Lancaster to open this (" + more + " more trade" + (more == 1 ? "" : "s") + ")").formatted(Formatting.RED), true);
                world.playSound(null, hit.getBlockPos(), SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS, 1F, 1F);
                return ActionResult.FAIL;
            }
            open(found);
            return ActionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!isLocked(world, pos)) {
                return true;
            }
            if (player.isCreative() && blockEntity instanceof LootableContainerBlockEntity container) {
                container.setLootTable(null); // emptied first, so breaking it spills nothing
                container.clear();
            }
            return player.isCreative();
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getCommandTags().contains(MARKER_TAG) && !entity.getCommandTags().contains(sessionTag)) {
                STALE.add(entity);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            STALE.forEach(Entity::discard);
            STALE.clear();
        });
    }

    // A locked container of a living Lancaster's ship (hoppers, explosions, breaking).
    public static boolean isLocked(World world, BlockPos pos) {
        Found found = find(world, pos);
        return found != null && found.locked();
    }

    @Nullable
    private static Found find(World world, BlockPos pos) {
        if (!(world instanceof ServerWorld server) || SHIPS.isEmpty()) {
            return null;
        }
        Iterator<Map.Entry<UUID, ServerWorld>> it = SHIPS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ServerWorld> entry = it.next();
            if (entry.getValue() != server) {
                continue;
            }
            if (!(server.getEntity(entry.getKey()) instanceof WanderingTraderEntity lancaster) || !lancaster.isAlive()) {
                it.remove(); // dead or unloaded: no lock
                continue;
            }
            Lock lock = lancaster.getAttached(LOCK);
            if (lock != null && lock.box().contains(pos)) {
                int index = lock.indexOf(pos);
                return index < 0 ? null : new Found(lancaster, lock, index);
            }
        }
        return null;
    }

    // Every tick while Lancaster is loaded (LancasterBoss).
    static void tick(WanderingTraderEntity lancaster, ServerWorld world) {
        Lock lock = lancaster.getAttached(LOCK);
        if (lock == null) {
            lock = scan(lancaster, world);
            lancaster.setAttached(LOCK, lock);
        }
        if (lock.containers().isEmpty()) {
            return; // not on his ship
        }
        SHIPS.put(lancaster.getUuid(), world);
        if (world.getTime() % SPIN_TICKS == 0) {
            updateMarkers(lancaster, world, lock);
        }
    }

    // A trade with Lancaster: every 3rd opens the next container.
    static void onTrade(WanderingTraderEntity lancaster, ServerWorld world) {
        Lock lock = lancaster.getAttached(LOCK);
        if (lock == null || lock.containers().isEmpty()) {
            return;
        }
        Lock now = new Lock(lock.box(), lock.containers(), lock.trades() + 1, lock.opened());
        lancaster.setAttached(LOCK, now);
        if (now.unlocked() > lock.unlocked()) {
            BlockPos opened = now.containers().get(now.unlocked() - 1).getFirst();
            world.playSound(null, opened, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 1F, 1.4F);
            if (lancaster.getCustomer() instanceof PlayerEntity player) {
                player.sendMessage(Text.literal("A chest on Lancaster's ship opens up: look for the emerald").formatted(Formatting.GREEN), true);
            }
            updateMarkers(lancaster, world, now);
            if (now.unlocked() == now.containers().size() && lancaster.getCustomer() instanceof ServerPlayerEntity player) {
                ProgressAdvancements.grant(player, "trade/lancasters_friend", "unlocked");
            }
        }
    }

    // Lancaster died: what's still locked loses its loot (no free ship by killing him), then the lock goes with him.
    static void onDeath(WanderingTraderEntity lancaster, ServerWorld world) {
        Lock lock = lancaster.getAttached(LOCK);
        if (lock != null) {
            for (int i = lock.unlocked(); i < lock.containers().size(); i++) {
                lock.containers().get(i).forEach(pos -> empty(world, pos));
            }
        }
        SHIPS.remove(lancaster.getUuid());
        Map<Integer, List<UUID>> shown = MARKERS.remove(lancaster.getUuid());
        if (shown != null) {
            shown.values().forEach(ids -> ids.forEach(id -> discard(world, id)));
        }
    }

    // An explosion reaching a locked container breaks it with nothing inside (ExplosionImplMixin).
    public static void emptyIfLocked(World world, BlockPos pos) {
        if (isLocked(world, pos)) {
            empty(world, pos);
        }
    }

    private static void empty(World world, BlockPos pos) {
        if (world.isChunkLoaded(pos) && world.getBlockEntity(pos) instanceof LootableContainerBlockEntity container) {
            container.setLootTable(null);
            container.clear();
        }
    }

    private static void open(Found found) {
        if (!found.lock().opened().contains(found.index())) {
            List<Integer> opened = new ArrayList<>(found.lock().opened());
            opened.add(found.index());
            Lock lock = found.lock();
            found.lancaster().setAttached(LOCK, new Lock(lock.box(), lock.containers(), lock.trades(), opened));
        }
    }

    // The ship's containers with something in them, poorest first.
    private static Lock scan(WanderingTraderEntity lancaster, ServerWorld world) {
        StructureStart start = BossSummons.standalone(lancaster) ? StructureStart.DEFAULT // summoned: no ship of his own, even aboard one
                : world.getStructureAccessor().getStructureContaining(lancaster.getBlockPos(), entry -> entry.matchesKey(AIRSHIP));
        if (!start.hasChildren()) {
            return new Lock(new BlockBox(lancaster.getBlockPos()), List.of(), 0, List.of());
        }
        // the pieces' own box: start.getBoundingBox() is padded 12 blocks for terrain adaptation
        BlockBox box = BlockBox.encompass(start.getChildren().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow();
        Random random = Random.create(lancaster.getUuid().getLeastSignificantBits());
        List<Container> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (int cx = box.getMinX() >> 4; cx <= box.getMaxX() >> 4; cx++) {
            for (int cz = box.getMinZ() >> 4; cz <= box.getMaxZ() >> 4; cz++) {
                for (BlockEntity entity : List.copyOf(world.getChunk(cx, cz).getBlockEntities().values())) {
                    BlockPos pos = entity.getPos();
                    if (!(entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity) || !box.contains(pos) || !seen.add(pos)) {
                        continue;
                    }
                    List<BlockPos> halves = new ArrayList<>(List.of(pos.toImmutable()));
                    BlockState state = entity.getCachedState();
                    if (state.getBlock() instanceof ChestBlock && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
                        BlockPos other = pos.offset(ChestBlock.getFacing(state)).toImmutable();
                        if (seen.add(other)) {
                            halves.add(other);
                        }
                    }
                    double value = halves.stream().mapToDouble(half -> value(world.getBlockEntity(half))).sum();
                    if (value > 0) {
                        found.add(new Container(halves, value * (0.75 + random.nextDouble() * 0.5)));
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(Container::value));
        return new Lock(box, found.stream().map(Container::halves).toList(), 0, List.of());
    }

    private static double value(@Nullable BlockEntity entity) {
        if (!(entity instanceof LootableContainerBlockEntity container)) {
            return 0;
        }
        if (container.getLootTable() != null) {
            return LOOT_TABLE_VALUE; // reading its slots would roll the loot
        }
        double value = 0;
        for (int slot = 0; slot < container.size(); slot++) {
            ItemStack stack = container.getStack(slot);
            if (!stack.isEmpty()) {
                value += stack.getCount() * VALUES.getOrDefault(stack.getItem(), RARITY_VALUES[stack.getRarity().ordinal()])
                        + (stack.hasEnchantments() || stack.contains(DataComponentTypes.STORED_ENCHANTMENTS) ? ENCHANTED_BONUS : 0);
            }
        }
        return value;
    }

    // Opened-up containers nobody has looked into yet: a spinning emerald on top and a glowing outline (seen through walls).
    private static void updateMarkers(WanderingTraderEntity lancaster, ServerWorld world, Lock lock) {
        Map<Integer, List<UUID>> shown = MARKERS.computeIfAbsent(lancaster.getUuid(), id -> new HashMap<>());
        for (int i = 0; i < lock.unlocked(); i++) {
            if (!lock.opened().contains(i) && !shown.containsKey(i) && world.getBlockEntity(lock.containers().get(i).getFirst()) instanceof LootableContainerBlockEntity) {
                shown.put(i, summonMarker(world, lock.containers().get(i)));
            }
        }
        double yaw = world.getTime() / SPIN_TICKS * Math.PI / 2;
        shown.entrySet().removeIf(entry -> {
            List<BlockPos> halves = lock.containers().get(entry.getKey());
            if (lock.opened().contains(entry.getKey()) || !(world.getBlockEntity(halves.getFirst()) instanceof LootableContainerBlockEntity)) {
                entry.getValue().forEach(id -> discard(world, id)); // looked into, or broken
                return true;
            }
            CoppercaDisplays.animateItem(world, entry.getValue().getFirst(), EMERALD_SIZE, yaw, SPIN_TICKS);
            return false;
        });
    }

    private static List<UUID> summonMarker(ServerWorld world, List<BlockPos> halves) {
        List<UUID> ids = new ArrayList<>();
        Vec3d top = halves.stream().map(Vec3d::ofCenter).reduce(Vec3d.ZERO, Vec3d::add).multiply(1.0 / halves.size()).add(0, 0.95, 0);
        DisplayEntity.ItemDisplayEntity emerald = new DisplayEntity.ItemDisplayEntity(EntityType.ITEM_DISPLAY, world);
        emerald.setItemStack(new ItemStack(Items.EMERALD));
        ids.add(spawn(world, emerald, top, CoppercaDisplays.transform(new float[] {EMERALD_SIZE, EMERALD_SIZE, EMERALD_SIZE}, new float[] {0, 0, 0}, 0)));
        for (BlockPos half : halves) {
            DisplayEntity.BlockDisplayEntity outline = new DisplayEntity.BlockDisplayEntity(EntityType.BLOCK_DISPLAY, world);
            outline.setBlockState(world.getBlockState(half));
            ids.add(spawn(world, outline, Vec3d.of(half), CoppercaDisplays.transform(new float[] {1.002F, 1.002F, 1.002F}, new float[] {-0.001F, -0.001F, -0.001F}, 0)));
        }
        return ids;
    }

    private static UUID spawn(ServerWorld world, DisplayEntity display, Vec3d pos, AffineTransformation transform) {
        display.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        display.addCommandTag(MARKER_TAG);
        display.addCommandTag(sessionTag);
        display.setTransformation(transform);
        display.setBrightness(new Brightness(15, 15));
        display.setGlowing(true);
        display.setGlowColorOverride(NegotiatorEffect.COLOUR); // emerald green
        world.spawnEntity(display);
        return display.getUuid();
    }

    private static void discard(ServerWorld world, UUID id) {
        Entity entity = world.getEntity(id);
        if (entity != null) {
            entity.discard();
        }
    }

    // Server stopping: nothing kept for the next world (entries hold the old world, which would stay in memory).
    public static void clearAll() {
        SHIPS.clear();
        MARKERS.clear();
        STALE.clear();
        sessionTag = newSession(); // the same world reopened without a game restart: its saved markers are stale too
    }

    private static String newSession() {
        return "lancaster_marker_" + Long.toHexString(System.nanoTime());
    }
}
