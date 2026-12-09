package fourfootnothing.structuresexpanded.boss;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaProtection;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaScouts;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

// Boss structures stay as built while their boss lives: Copper Temple (Copperca), snow tower + ice circle (the Pupil), ice spire + arena (The Illusioner),
// illager camp (Alexnoseder or Raverphalas), illager airship (Illagossa). Survival players can't break blocks or open containers there;
// explosions (ExplosionImplMixin), endermen and other mobs (WorldMixin) can't take blocks either. Building (BlockItemMixin) is blocked too,
// except at the temple and the airship (no other way up / in): there only while their boss is fighting.
public class BossArenas {

    // box null: the boss isn't in its structure. buildable: building is only blocked while the boss is in a fight.
    private record Area(ServerWorld world, MobEntity boss, @Nullable BlockBox box, boolean buildable) {
    }

    private static final Map<UUID, Area> AREAS = new HashMap<>(); // loaded camp / airship bosses -> their structure
    private static final int MARGIN = 2; // the ground just under / around it too (like the Copper Temple), so nothing is undermined

    static void register() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (player.isCreative() || !isProtected(world, pos)) {
                return true;
            }
            player.sendMessage(Text.literal("You can't break this while its boss lives").formatted(Formatting.RED), true);
            return false;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (world.isClient() || player.isCreative() || player.isSpectator()
                    || !(world.getBlockEntity(pos) instanceof LootableContainerBlockEntity) || !isProtected(world, pos)) {
                return ActionResult.PASS;
            }
            player.sendMessage(Text.literal("Defeat the boss to open this").formatted(Formatting.RED), true);
            world.playSound(null, pos, SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS, 1F, 1F);
            return ActionResult.FAIL;
        });
    }

    // Once per loaded boss (StructureBosses): the structure it guards.
    public static void guard(MobEntity boss, ServerWorld world, Supplier<BlockBox> box, boolean buildable) {
        if (!AREAS.containsKey(boss.getUuid())) {
            BlockBox found = box.get();
            AREAS.put(boss.getUuid(), new Area(world, boss, found == null ? null : found.expand(MARGIN), buildable));
        }
    }

    // Survival players can't place blocks here (BlockItemMixin).
    public static boolean blocksBuilding(World world, BlockPos pos) {
        if (CoppercaProtection.isFightingAt(world, pos) || PupilBoss.guards(world, pos) || IllusionerBoss.guards(world, pos) || IllagossaScouts.guards(world, pos)) {
            return true;
        }
        for (Area area : AREAS.values()) {
            if (area.world() == world && area.box() != null && area.box().contains(pos) && (!area.buildable() || StructureBosses.isEngaged(area.boss()) && !BossSaves.isPaused(area.boss()))) { // a paused fight doesn't hold it
                return true;
            }
        }
        return false;
    }

    // The boss died or unloaded.
    static void release(UUID boss) {
        AREAS.remove(boss);
    }

    static void clear() {
        AREAS.clear();
    }

    public static boolean isProtected(World world, BlockPos pos) {
        return isNearProtected(world, pos, 0);
    }

    // Also counts blocks up to 'extra' outside (endermen reach in).
    public static boolean isNearProtected(World world, BlockPos pos, int extra) {
        if (CoppercaProtection.isNearProtected(world, pos, extra) || PupilBoss.guards(world, pos) || IllusionerBoss.guards(world, pos)) {
            return true;
        }
        for (Area area : AREAS.values()) {
            if (area.world() == world && area.box() != null && area.box().expand(extra).contains(pos)) {
                return true;
            }
        }
        return false;
    }

    // The structure's own outline here (its pieces; getBoundingBox() is padded for terrain adaptation), or null if pos isn't in one.
    @Nullable
    public static BlockBox structureBox(ServerWorld world, BlockPos pos, RegistryKey<Structure> key) {
        StructureStart start = world.getStructureAccessor().getStructureContaining(pos, entry -> entry.matchesKey(key));
        return start.hasChildren() ? BlockBox.encompass(start.getChildren().stream().map(StructurePiece::getBoundingBox).toList()).orElse(null) : null;
    }
}
