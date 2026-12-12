package fourfootnothing.structuresexpanded.graveyard;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

// The graveyard outpost (birch forests): 18 graves, each a double chest and a 3x2 patch of dirt. While a survival player is inside,
// one undead at a time rises from a grave (GraveyardUndead), in a shuffled order fixed per graveyard, each better armed than the last.
// Killing it fills that grave's chest with its tier's loot (4 tiers: graves 1-5, 6-10, 11-14, 15-18) and marks it (GraveyardChests);
// until then the chest is empty and won't open. Graves cleared are saved per graveyard; clearing all 18 = "No Room for the Dead".
// Lone graves (grave/lone_grave, scattered through the same forests) are a yard of one: its dead rises when a player comes within
// LONE_REACH, as any of the graveyard's 18 (seeded by its spot), and its chest gets that one's tier of loot.
public class Graveyards {

    public static final RegistryKey<Structure> GRAVEYARD = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("outpost/graveyard"));
    public static final RegistryKey<Structure> LONE_GRAVE = RegistryKey.of(RegistryKeys.STRUCTURE, Structuresexpanded.id("grave/lone_grave"));
    static final int GRAVES = 18, COLUMNS = 6;
    private static final int LONE_REACH = 6;       // a lone grave's dead rises for players this close to it
    private static final double LONE_ROAM = 12;    // and may stray this far from it
    private static final int[] CHEST_Z = {2, 12, 14}, DIRT_Z = {3, 9, 15}; // per row of the template: its chests, and where its 3 rows of dirt start
    private static final int[] TIER_END = {5, 10, 14, GRAVES};             // graves (in rising order) up to each tier's last
    private static final int CHECK = 10;           // ticks between looks for players / marker updates
    private static final int FORGET = 200;         // a graveyard nobody has been near this long is dropped from memory
    private static final int FIRST_DELAY = 40, NEXT_DELAY = 60;
    private static final double NEAR = 48;         // players this close see markers and get the advancement
    private static final double EDGE = 1.5;        // the risen stay this far inside the template's sides
    private static final String ADVANCEMENT = "outpost/no_room_for_the_dead";

    // Graveyard start chunk (ChunkPos.toLong as text) -> graves cleared.
    private static final class Cleared extends PersistentState {
        static final Codec<Cleared> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(Cleared::new, cleared -> cleared.counts);
        final Map<String, Integer> counts;

        Cleared() {
            this(Map.of());
        }

        Cleared(Map<String, Integer> counts) {
            this.counts = new HashMap<>(counts);
        }
    }

    private static final PersistentStateType<Cleared> TYPE = new PersistentStateType<>("structuresexpanded_graveyards", Cleared::new, Cleared.CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    // One graveyard in use: where its template lies, and the order its graves give up their dead.
    static final class Yard {
        final ServerWorld world;
        final String key;
        final BlockPos origin;
        final BlockRotation rotation;
        final BlockBox box;
        final int[] order = new int[GRAVES];
        final boolean[] skeleton = new boolean[GRAVES]; // per grave in rising order: skeleton or zombie (the first is always a zombie)
        final boolean lone;
        final int graves, gear; // gear: which of the 18 a lone grave's dead is
        final Map<Integer, List<UUID>> markers = new HashMap<>(); // grave -> its displays (GraveyardChests)
        @Nullable MobEntity undead;
        boolean searched; // looked for an undead left from before a restart
        int delay = FIRST_DELAY;
        long seen, inside;

        Yard(ServerWorld world, StructureStart start, PoolStructurePiece piece, boolean lone) {
            this.world = world;
            this.lone = lone;
            this.graves = lone ? 1 : GRAVES;
            this.key = Long.toString(start.getPos().toLong());
            this.origin = piece.getPos();
            this.rotation = piece.getRotation();
            this.box = piece.getBoundingBox();
            List<Integer> graves = new ArrayList<>();
            for (int i = 0; i < GRAVES; i++) {
                graves.add(i);
            }
            Random random = new Random(start.getPos().toLong());
            Collections.shuffle(graves, random); // all over the place, the same every time
            for (int i = 0; i < GRAVES; i++) {
                order[i] = graves.get(i);
                skeleton[i] = i > 0 && random.nextBoolean();
            }
            this.gear = random.nextInt(GRAVES);
            if (lone) {
                order[0] = 0;
            }
        }

        // Template x of a grave's left half, z of its chest and of the first row of its dirt (a lone grave's template is just the grave).
        private int x(int grave) {
            return lone ? 0 : 2 + 3 * (grave % COLUMNS);
        }

        private int chestZ(int grave) {
            return lone ? 0 : CHEST_Z[grave / COLUMNS];
        }

        private int dirtZ(int grave) {
            return lone ? 1 : DIRT_Z[grave / COLUMNS];
        }

        BlockPos block(int x, int y, int z) {
            return StructureTemplate.transformAround(new BlockPos(x, y, z), BlockMirror.NONE, rotation, BlockPos.ORIGIN).add(origin);
        }

        // The two halves of this grave's chest.
        List<BlockPos> chest(int grave) {
            int x = x(grave), z = chestZ(grave);
            return List.of(block(x, 0, z), block(x + 1, 0, z));
        }

        // Its six dirt blocks.
        List<BlockPos> dirt(int grave) {
            int x = x(grave), z = dirtZ(grave);
            List<BlockPos> cells = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                cells.add(block(x + i % 2, 0, z + i / 2));
            }
            return cells;
        }

        // On top of the middle of its dirt.
        Vec3d spot(int grave) {
            Vec3d local = new Vec3d(x(grave) + 1, 1, dirtZ(grave) + 1.5);
            return StructureTemplate.transformAround(local, BlockMirror.NONE, rotation, BlockPos.ORIGIN).add(Vec3d.of(origin));
        }

        String tag() {
            return GraveyardUndead.YARD_TAG + key;
        }
    }

    private static final Map<String, Yard> YARDS = new HashMap<>(); // dimension + start chunk -> yard

    public static void register() {
        CoppercaDisplays.registerTag(GraveyardChests.TAG); // markers left by a crash are swept
        GraveyardChests.register();
        ServerTickEvents.END_WORLD_TICK.register(Graveyards::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            YARDS.clear();
            GraveyardUndead.clear();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof MobEntity mob && entity.getWorld() instanceof ServerWorld world && entity.getCommandTags().contains(GraveyardUndead.TAG)) {
                killed(world, mob);
            }
        });
        // A grave's chest stays shut until its dead has been put back to rest.
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(world instanceof ServerWorld server) || player.isCreative() || player.isSpectator() || !(world.getBlockState(hit.getBlockPos()).getBlock() instanceof ChestBlock)) {
                return ActionResult.PASS;
            }
            BlockPos pos = hit.getBlockPos();
            Yard yard = yardAt(server, pos);
            int wave = yard == null ? -1 : wave(yard, pos);
            if (wave < 0) {
                return ActionResult.PASS;
            }
            if (wave >= cleared(yard)) {
                player.sendMessage(Text.literal("The dead of this grave has not risen yet").formatted(Formatting.RED), true);
                world.playSound(null, pos, SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS, 1F, 0.8F);
                return ActionResult.FAIL;
            }
            // a headstone standing on the chest would keep it shut: a grave's chest opens all the same
            Inventory inventory = ChestBlock.isChestBlocked(world, pos) ? ChestBlock.getInventory((ChestBlock) world.getBlockState(pos).getBlock(), world.getBlockState(pos), world, pos, true) : null;
            if (inventory == null) {
                return ActionResult.PASS;
            }
            for (BlockPos half : yard.chest(yard.order[wave])) {
                if (world.getBlockEntity(half) instanceof LootableContainerBlockEntity chest) {
                    chest.generateLoot(player);
                }
            }
            player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, playerInventory, opener) -> inventory.size() > 27
                    ? GenericContainerScreenHandler.createGeneric9x6(syncId, playerInventory, inventory) : GenericContainerScreenHandler.createGeneric9x3(syncId, playerInventory, inventory),
                    Text.translatable(inventory.size() > 27 ? "container.chestDouble" : "container.chest")));
            return ActionResult.SUCCESS;
        });
    }

    private static int cleared(Yard yard) {
        return yard.world.getPersistentStateManager().getOrCreate(TYPE).counts.getOrDefault(yard.key, 0);
    }

    // 1-4 for the nth grave to rise (0-based).
    static int tier(int wave) {
        int tier = 0;
        while (wave >= TIER_END[tier]) {
            tier++;
        }
        return tier + 1;
    }

    // Which grave (in rising order) this chest block belongs to, or -1.
    private static int wave(Yard yard, BlockPos chest) {
        for (int wave = 0; wave < yard.graves; wave++) {
            if (yard.chest(yard.order[wave]).contains(chest)) {
                return wave;
            }
        }
        return -1;
    }

    // The graveyard (or lone grave) whose template box holds this spot.
    @Nullable
    private static Yard yardAt(ServerWorld world, BlockPos pos) {
        StructureStart start = world.getStructureAccessor().getStructureContaining(pos, entry -> entry.matchesKey(GRAVEYARD) || entry.matchesKey(LONE_GRAVE));
        return start.hasChildren() ? yard(world, start) : null;
    }

    // The lone grave this player has come up to.
    @Nullable
    private static Yard loneGraveNear(ServerWorld world, ServerPlayerEntity player) {
        Structure grave = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(LONE_GRAVE);
        for (StructureStart start : world.getStructureAccessor().getStructureStarts(player.getChunkPos(), structure -> structure == grave)) {
            Yard yard = start.hasChildren() ? yard(world, start) : null;
            if (yard != null && yard.box.expand(LONE_REACH).contains(player.getBlockPos())) {
                return yard;
            }
        }
        return null;
    }

    @Nullable
    private static Yard yard(ServerWorld world, StructureStart start) {
        if (!(start.getChildren().getFirst() instanceof PoolStructurePiece piece)) {
            return null;
        }
        Yard yard = YARDS.computeIfAbsent(world.getRegistryKey().getValue() + "/" + start.getPos().toLong(), key -> new Yard(world, start, piece,
                world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getKey(start.getStructure()).filter(LONE_GRAVE::equals).isPresent()));
        yard.seen = world.getTime();
        return yard;
    }

    private static void tick(ServerWorld world) {
        GraveyardUndead.tick(world);
        long time = world.getTime();
        boolean check = time % CHECK == 0;
        if (check) {
            for (ServerPlayerEntity player : world.getPlayers(CoppercaDisplays::isFighter)) {
                Yard yard = yardAt(world, player.getBlockPos());
                if (yard == null) {
                    yard = loneGraveNear(world, player);
                }
                if (yard != null) {
                    yard.inside = time;
                }
            }
        }
        Iterator<Yard> it = YARDS.values().iterator();
        while (it.hasNext()) {
            Yard yard = it.next();
            if (yard.world != world) {
                continue;
            }
            Vec3d middle = Vec3d.ofCenter(yard.box.getCenter());
            if (check && world.getClosestPlayer(middle.x, middle.y, middle.z, NEAR, false) != null) {
                yard.seen = time;
            }
            if (time - yard.seen > FORGET) {
                GraveyardChests.clear(yard);
                it.remove();
                continue;
            }
            int cleared = cleared(yard);
            if (check) {
                GraveyardChests.update(yard, cleared);
            }
            if (cleared >= yard.graves) {
                continue;
            }
            if (yard.undead != null) {
                if (yard.undead.isRemoved() && !yard.undead.getRemovalReason().shouldDestroy() && world.getEntity(yard.undead.getUuid()) instanceof MobEntity back) {
                    yard.undead = back; // its chunk unloaded and loaded again: a new copy (out of the ground if it was still rising)
                    GraveyardUndead.release(world, back, yard.spot(yard.order[cleared]));
                }
                keepInside(yard, yard.undead);
                if (yard.undead.isRemoved() && yard.undead.getRemovalReason().shouldDestroy()) { // gone without dying (peaceful): another rises later
                    yard.undead = null;
                    yard.delay = NEXT_DELAY;
                }
                continue;
            }
            if (time - yard.inside > CHECK || world.getDifficulty() == Difficulty.PEACEFUL) {
                continue; // nobody among the graves
            }
            int grave = yard.order[cleared];
            if (!yard.searched) { // one that rose before a restart is still about
                yard.searched = true;
                List<MobEntity> left = world.getEntitiesByClass(MobEntity.class, Box.from(yard.box).expand(NEAR), mob -> mob.isAlive() && mob.getCommandTags().contains(yard.tag()));
                if (!left.isEmpty()) {
                    yard.undead = left.getFirst();
                    GraveyardUndead.release(world, yard.undead, yard.spot(grave)); // in case it was still in the ground
                    continue;
                }
            }
            if (--yard.delay <= 0) {
                yard.undead = GraveyardUndead.raise(world, yard, grave, yard.lone ? yard.gear : cleared);
            }
        }
    }

    // The risen never leave their graveyard: one past the fence is set back at the edge and turned round.
    private static void keepInside(Yard yard, MobEntity undead) {
        if (undead.isAiDisabled() || !undead.isAlive()) {
            return; // still in the ground
        }
        double edge = yard.lone ? -LONE_ROAM : EDGE;
        double x = MathHelper.clamp(undead.getX(), yard.box.getMinX() + edge, yard.box.getMaxX() + 1 - edge);
        double z = MathHelper.clamp(undead.getZ(), yard.box.getMinZ() + edge, yard.box.getMaxZ() + 1 - edge);
        if (x == undead.getX() && z == undead.getZ()) {
            return;
        }
        Vec3d in = Vec3d.ofCenter(yard.box.getCenter()).subtract(x, undead.getY(), z).multiply(1, 0, 1).normalize();
        undead.getNavigation().stop();
        if (yard.world.isSpaceEmpty(undead, undead.getBoundingBox().offset(x - undead.getX(), 0, z - undead.getZ()))) {
            undead.setPosition(x, undead.getY(), z);
        }
        undead.setVelocity(in.x * 0.4, undead.getVelocity().y, in.z * 0.4); // never set into the graveyard's wall: pushed in instead
        undead.velocityModified = true;
    }

    // One of the risen died (however): its grave is cleared and its chest filled.
    private static void killed(ServerWorld world, MobEntity mob) {
        String tag = mob.getCommandTags().stream().filter(t -> t.startsWith(GraveyardUndead.YARD_TAG)).findFirst().orElse(null);
        if (tag == null) {
            return;
        }
        ChunkPos chunk = new ChunkPos(Long.parseLong(tag.substring(GraveyardUndead.YARD_TAG.length())));
        Yard yard = null;
        for (RegistryKey<Structure> key : List.of(GRAVEYARD, LONE_GRAVE)) { // the two never start in one chunk (the graves' set keeps off landmarks)
            Structure structure = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(key);
            StructureStart start = structure == null ? null : world.getChunk(chunk.x, chunk.z).getStructureStart(structure);
            if (yard == null && start != null && start.hasChildren()) {
                yard = yard(world, start);
            }
        }
        if (yard == null) {
            return;
        }
        Cleared state = world.getPersistentStateManager().getOrCreate(TYPE);
        int wave = state.counts.getOrDefault(yard.key, 0);
        if (wave >= yard.graves) {
            return;
        }
        state.counts.put(yard.key, wave + 1);
        state.markDirty();
        yard.undead = null;
        yard.delay = NEXT_DELAY;
        boolean filled = GraveyardChests.fill(yard, yard.order[wave], tier(yard.lone ? yard.gear : wave));
        boolean all = !yard.lone && wave + 1 == GRAVES;
        Vec3d middle = Vec3d.ofCenter(yard.box.getCenter());
        for (ServerPlayerEntity player : world.getPlayers(player -> player.squaredDistanceTo(middle) <= NEAR * NEAR)) {
            if (filled) {
                player.sendMessage(Text.literal(yard.lone ? "The grave's chest opens up" : "A grave's chest opens up (" + (wave + 1) + "/" + GRAVES + ")").formatted(Formatting.GOLD), true);
            }
            if (all) {
                ProgressAdvancements.grant(player, ADVANCEMENT, "cleared");
            }
        }
        if (all) {
            CoppercaDisplays.playSound(world, middle, "minecraft:block.bell.resonate", 2F, 0.6F);
        }
    }

    static Entity nearestFighter(ServerWorld world, Vec3d pos, double range) {
        return world.getClosestPlayer(pos.x, pos.y, pos.z, range, entity -> entity instanceof ServerPlayerEntity player && CoppercaDisplays.isFighter(player));
    }
}
