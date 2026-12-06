package fourfootnothing.structuresexpanded.boss;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaTempleRestore;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilArena;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.Box;
import net.minecraft.world.gen.structure.Structure;

import java.util.List;

// Bosses whose fight is built around their structure can only be summoned (/summon: mixin/world/SummonCommandMixin; /structuresexpanded summon boss:
// command/ModSummonCommand) inside that structure once it's cleared (none of its bosses alive). Golem, The Withered, the Mother Spider, the Slime King
// and Lancaster can go anywhere (off his ship Lancaster finds no containers, so he just trades and fights).
public class BossSummons {

    private record Home(String tag, RegistryKey<Structure> structure, String name) {
    }

    private static final List<Home> HOMES = List.of(
            new Home(CoppercaOrbitEvents.COPPERCA_TAG, CoppercaTempleRestore.COPPER_TEMPLE, "Copper Temple"),
            new Home(NetherCageBosses.PORKY_TAG, NetherCageBosses.CAGE, "Nether Cage"),
            new Home(NetherCageBosses.PIGGY_TAG, NetherCageBosses.CAGE, "Nether Cage"),
            new Home(NetherCageBosses.PIGSPEARE_TAG, NetherCageBosses.CAGE, "Nether Cage"),
            new Home(NetherCageBosses.PIGTICUS_TAG, NetherCageBosses.CAGE, "Nether Cage"),
            new Home(PupilBoss.TAG, PupilArena.TOWER, "Snow Tower"),
            new Home(IllagossaBoss.TAG, IllagossaBoss.SHIP, "Illager Airship"),
            new Home(IllagerCampBosses.ALEXNOSEDER_TAG, IllagerCampBosses.CAMP, "Illager Camp"),
            new Home(IllagerCampBosses.RAVERPHALAS_TAG, IllagerCampBosses.CAMP, "Illager Camp"),
            new Home(IllusionerBoss.TAG, IllusionerBoss.SPIRE, "Ice Spire"));

    // Called by /summon before the entity is added: throws (the command fails with this message) outside a cleared home structure.
    public static void check(ServerWorld world, Entity entity) throws CommandSyntaxException {
        for (Home home : HOMES) {
            if (!entity.getCommandTags().contains(home.tag())) {
                continue;
            }
            BlockBox box = BossArenas.structureBox(world, entity.getBlockPos(), home.structure());
            if (box == null || !world.getEntitiesByClass(LivingEntity.class, Box.from(box), living -> living.isAlive() && livesIn(living, home)).isEmpty()) {
                throw new SimpleCommandExceptionType(Text.literal("This boss can only be summoned inside a cleared " + home.name())).create();
            }
        }
    }

    // A boss of the same structure.
    private static boolean livesIn(LivingEntity living, Home home) {
        for (Home other : HOMES) {
            if (other.structure() == home.structure() && living.getCommandTags().contains(other.tag())) {
                return true;
            }
        }
        return false;
    }
}
