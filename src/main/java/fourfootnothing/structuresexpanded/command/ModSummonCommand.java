package fourfootnothing.structuresexpanded.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.backport.Backports;
import fourfootnothing.structuresexpanded.boss.BossSummons;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.golem.GolemBoss;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaBoss;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.lancaster.LancasterBoss;
import fourfootnothing.structuresexpanded.boss.motherspider.MotherSpiderBoss;
import fourfootnothing.structuresexpanded.boss.nethercage.NetherCageBosses;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.boss.slimeking.SlimeKingSummoning;
import fourfootnothing.structuresexpanded.boss.withered.WitheredSummoning;
import fourfootnothing.structuresexpanded.mixin.world.StructureTemplateAccessor;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtString;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

// /structuresexpanded summon <scout | boss | mob> <name> (ops), at the command's spot:
// scout: a scout party (ScoutParties, 8 blocks ahead). boss: the entity its structure's template places (name, gear, tags), The Withered and the Slime King
// from their own code; the structure-bound ones only inside their own cleared structure, which is rebuilt (BossSummons). mob: the mod's other mobs (our entity types, the
// backports, Nature's Followers).
public final class ModSummonCommand {

    private interface Spawner {
        void spawn(ServerCommandSource source) throws CommandSyntaxException;
    }

    private record Named(String name, Spawner spawner) {
    }

    private static final SimpleCommandExceptionType FAILED = new SimpleCommandExceptionType(Text.literal("That mob couldn't be summoned"));

    private static final List<Named> BOSSES = List.of(
            template("copperca", "copper_temple/copper_temple_bottom", CoppercaOrbitEvents.COPPERCA_TAG),
            template("golem", "outpost/villager_compound", GolemBoss.TAG),
            template("alexnoseder", "outpost/illager_camp", IllagerCampBosses.ALEXNOSEDER_TAG),
            template("raverphalas", "outpost/illager_camp", IllagerCampBosses.RAVERPHALAS_TAG),
            template("alexnoseder_and_raverphalas", "outpost/illager_camp", IllagerCampBosses.ALEXNOSEDER_TAG, IllagerCampBosses.RAVERPHALAS_TAG), // he climbs on (mountRider)
            template("porky", "outpost/nether_cage", NetherCageBosses.PORKY_TAG),
            template("piggy", "outpost/nether_cage", NetherCageBosses.PIGGY_TAG),
            template("pigspeare", "outpost/nether_cage", NetherCageBosses.PIGSPEARE_TAG),
            template("pigticus", "outpost/nether_cage", NetherCageBosses.PIGTICUS_TAG),
            template("pupil", "tower/snow_tower_bottom", PupilBoss.TAG),
            template("lancaster", "trading_airship/trading_airship_back", LancasterBoss.TAG),
            template("illagossa", "illager_airship/illager_airship_back", IllagossaBoss.TAG),
            template("illusioner", "ice_spire/ice_spire", IllusionerBoss.TAG),
            template("mother_spider", "outpost/spider_tunnels", MotherSpiderBoss.TAG),
            new Named("withered", source -> WitheredSummoning.summon(source.getWorld(), source.getPosition(), source.getPlayer())),
            new Named("slime_king", source -> SlimeKingSummoning.summon(source.getWorld(), source.getPosition())));

    // Followers: the tag gets them their gear when they load (NaturesFollowers); no initialize, so no random zombie gear or babies.
    private static final List<Named> FOLLOWERS = List.of(
            mob("glow_berry_follower", "{id:\"minecraft:zombie\",Tags:[\"natures_followers_glow-berry\"],DeathLootTable:\"structuresexpanded:entities/natures_followers_glow_berry\"}", false),
            mob("apple_follower", "{id:\"minecraft:zombie\",Tags:[\"natures_followers_apple\"],DeathLootTable:\"structuresexpanded:entities/natures_followers_apple\"}", false));

    private ModSummonCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal(Structuresexpanded.MOD_ID)
                        .then(CommandManager.literal("summon").requires(source -> source.hasPermissionLevel(2))
                                .then(CommandManager.literal("scout")
                                        .then(CommandManager.literal("alexnoseder").executes(context -> ScoutParties.spawnCommand(context.getSource(), true)))
                                        .then(CommandManager.literal("illusioner").executes(context -> ScoutParties.spawnCommand(context.getSource(), false))))
                                .then(literals("boss", BOSSES))
                                .then(literals("mob", mobs())))));
    }

    private static LiteralArgumentBuilder<ServerCommandSource> literals(String name, List<Named> entries) {
        LiteralArgumentBuilder<ServerCommandSource> command = CommandManager.literal(name);
        for (Named entry : entries) {
            command.then(CommandManager.literal(entry.name()).executes(context -> {
                entry.spawner().spawn(context.getSource());
                context.getSource().sendFeedback(() -> Text.literal("Summoned " + entry.name()), true);
                return 1;
            }));
        }
        return command;
    }

    // Our own mob types (spawn eggs' worth: not displays or projectiles), the backports, then the followers.
    private static List<Named> mobs() {
        Stream<EntityType<?>> ours = Registries.ENTITY_TYPE.stream()
                .filter(type -> EntityType.getId(type).getNamespace().equals(Structuresexpanded.MOD_ID) && type.getSpawnGroup() != SpawnGroup.MISC);
        return Stream.concat(Stream.concat(ours, Stream.of(Backports.PARCHED, Backports.CAMEL_HUSK))
                        .map(type -> mob(EntityType.getId(type).getPath(), "{id:\"" + EntityType.getId(type) + "\"}", true)), FOLLOWERS.stream())
                .toList();
    }

    // initialize: as a fresh spawn (our mobs pick their gear there).
    private static Named mob(String name, String snbt, boolean initialize) {
        return new Named(name, source -> {
            ServerWorld world = source.getWorld();
            Entity entity = load(world, StringNbtReader.readCompound(snbt), source);
            if (initialize && entity instanceof MobEntity mob) {
                mob.initialize(world, world.getLocalDifficulty(entity.getBlockPos()), SpawnReason.COMMAND, null);
            }
            world.spawnNewEntityAndPassengers(entity);
        });
    }

    // Each tagged entity from the template; all are checked before any spawns, so a pair isn't refused by its own first half.
    private static Named template(String name, String template, String... tags) {
        return new Named(name, source -> {
            ServerWorld world = source.getWorld();
            List<Entity> entities = new ArrayList<>();
            for (String tag : tags) {
                Entity entity = load(world, templateEntity(world, template, tag), source);
                BossSummons.prepare(world, entity);
                entities.add(entity);
            }
            entities.forEach(world::spawnNewEntityAndPassengers);
        });
    }

    private static NbtCompound templateEntity(ServerWorld world, String template, String tag) throws CommandSyntaxException {
        NbtCompound nbt = world.getServer().getStructureTemplateManager().getTemplate(Structuresexpanded.id(template))
                .flatMap(found -> ((StructureTemplateAccessor) found).structuresexpanded$getEntities().stream()
                        .filter(info -> info.nbt.getListOrEmpty("Tags").stream().anyMatch(element -> element instanceof NbtString string && string.value().equals(tag)))
                        .findFirst())
                .map(info -> info.nbt.copy()).orElseThrow(FAILED::create);
        nbt.remove("UUID"); // a new one each time
        return nbt;
    }

    private static Entity load(ServerWorld world, NbtCompound nbt, ServerCommandSource source) throws CommandSyntaxException {
        Vec3d pos = source.getPosition();
        Entity entity = EntityType.loadEntityWithPassengers(nbt, world, SpawnReason.COMMAND, loaded -> {
            loaded.refreshPositionAndAngles(pos.x, pos.y, pos.z, source.getRotation().y + 180, 0); // facing whoever summoned it
            return loaded;
        });
        if (entity == null) {
            throw FAILED.create();
        }
        return entity;
    }
}
