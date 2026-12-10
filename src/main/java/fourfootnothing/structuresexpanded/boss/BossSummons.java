package fourfootnothing.structuresexpanded.boss;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaTemple;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaTempleRestore;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.mixin.world.SinglePoolElementAccessor;
import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.PoolStructurePiece;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.structure.pool.SinglePoolElement;
import net.minecraft.text.Text;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// Summoned bosses (/summon: mixin/world/SummonCommandMixin; /structuresexpanded summon boss: command/ModSummonCommand), before they're added.
// Copperca, the Pupil, Illagossa and The Illusioner fight with their structure: only inside it once it's cleared (none of its bosses alive),
// and their structure's blocks are put back first (StructureRebuild). Lancaster and the nether cage piglins go anywhere, standalone (SUMMONED_TAG:
// no ship containers, no cage fight); Alexnoseder, Raverphalas, Golem, The Withered, the Mother Spider and the Slime King go anywhere too.
public class BossSummons {

    public static final String SUMMONED_TAG = "summoned_boss";

    private record Home(String tag, RegistryKey<Structure> structure, String name) {
    }

    private static final List<Home> HOMES = List.of(
            new Home(CoppercaOrbitEvents.COPPERCA_TAG, CoppercaTempleRestore.COPPER_TEMPLE, "Copper Temple"),
            new Home(PupilBoss.TAG, PupilArena.TOWER, "Snow Tower"),
            new Home(IllagossaBoss.TAG, IllagossaBoss.SHIP, "Illager Airship"),
            new Home(IllusionerBoss.TAG, IllusionerBoss.SPIRE, "Ice Spire"));
    private static final List<String> STANDALONE = List.of(LancasterBoss.TAG, NetherCageBosses.PORKY_TAG, NetherCageBosses.PIGGY_TAG,
            NetherCageBosses.PIGSPEARE_TAG, NetherCageBosses.PIGTICUS_TAG);

    // Throws (the command fails with this message) outside a cleared home structure; else rebuilds it / marks the boss standalone.
    public static void prepare(ServerWorld world, Entity entity) throws CommandSyntaxException {
        if (STANDALONE.stream().anyMatch(entity.getCommandTags()::contains)) {
            entity.addCommandTag(SUMMONED_TAG);
        }
        for (Home home : HOMES) {
            if (!entity.getCommandTags().contains(home.tag())) {
                continue;
            }
            StructureStart start = world.getStructureAccessor().getStructureContaining(entity.getBlockPos(), entry -> entry.matchesKey(home.structure()));
            BlockBox box = start.hasChildren() ? BlockBox.encompass(start.getChildren().stream().map(StructurePiece::getBoundingBox).toList()).orElse(null) : null;
            if (box == null || !world.getEntitiesByClass(LivingEntity.class, Box.from(box), living -> living.isAlive() && livesIn(living)).isEmpty()) {
                throw new SimpleCommandExceptionType(Text.literal("This boss can only be summoned inside a cleared " + home.name())).create();
            }
            StructureRebuild.rebuild(world, start);
            Vec3d spot = spot(world, start, home.tag()); // its fight is built round where it stands first (the Pupil's ring, the spire's arena, ...)
            if (spot != null) {
                entity.refreshPositionAndAngles(spot.x, spot.y, spot.z, entity.getYaw(), entity.getPitch());
            }
        }
        CoppercaTemple.setUp(world, entity); // out in his gear, once the checks above passed
    }

    // Where its structure placed it: the template entity with its tag, turned with its piece (as StructureTemplate places entities).
    @Nullable
    private static Vec3d spot(ServerWorld world, StructureStart start, String tag) {
        StructureTemplateManager templates = world.getServer().getStructureTemplateManager();
        for (StructurePiece piece : start.getChildren()) {
            if (piece instanceof PoolStructurePiece pool && pool.getPoolElement() instanceof SinglePoolElement element) {
                StructureTemplate template = ((SinglePoolElementAccessor) element).structuresexpanded$getLocation().map(templates::getTemplateOrBlank, found -> found);
                for (StructureTemplate.StructureEntityInfo info : ((StructureTemplateAccessor) template).structuresexpanded$getEntities()) {
                    if (info.nbt.getListOrEmpty("Tags").stream().anyMatch(tagged -> tagged instanceof NbtString string && string.value().equals(tag))) {
                        return StructureTemplate.transformAround(info.pos, BlockMirror.NONE, pool.getRotation(), BlockPos.ORIGIN).add(Vec3d.of(pool.getPos()));
                    }
                }
            }
        }
        return null;
    }

    public static boolean standalone(Entity entity) {
        return entity.getCommandTags().contains(SUMMONED_TAG);
    }

    // A boss of a home structure (each home has one boss).
    private static boolean livesIn(LivingEntity living) {
        return HOMES.stream().anyMatch(home -> living.getCommandTags().contains(home.tag()));
    }
}
