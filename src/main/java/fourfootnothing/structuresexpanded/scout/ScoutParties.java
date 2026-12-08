package fourfootnothing.structuresexpanded.scout;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import fourfootnothing.structuresexpanded.naturesfollowers.FollowerSect;
import fourfootnothing.structuresexpanded.naturesfollowers.NaturesFollowers;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.IllagerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PatrolEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.block.Blocks;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

// Scout parties: roaming illager patrols in the wild, spawned like vanilla patrols (32-48 blocks from a player, on the
// surface, out of villages and light) and walking together behind their leader with vanilla's patrol AI.
// Alexnoseder's (red/black; plains, dark forest): skull-banner pillager leader on a ravager (3x HP, 1.5x damage),
// 2 striped-banner pillagers (2x HP, 1.5x damage), 6 pillagers, 2 vindicators.
// Illusioner's (snowy biomes): banner pillager on a ravager (4x HP, 1.5x damage), a banner evoker (ScoutEvoker), 4 pillagers,
// and the leader, a vindicator with 4 leashed wolves that turn on any player who hits him.
// A party (members, wolves, strays) never targets or hurts itself (MobEntityMixin.setTarget + ALLOW_DAMAGE here). The two kinds are rivals:
// an idle member goes after the nearest member of the other kind within RIVAL_RANGE (rivals(); vanilla counts all illagers as one team).
// Advancements (granted here, criteria "impossible"): scout/scout_party for coming across one, and one per type for wiping
// a whole party out (wolves and strays don't count); faction/factions + the faction's own (The Reds / Blues / Greens) for coming
// across any faction member (24 blocks, every SEEN_INTERVAL, overworld).
// Killing Alexnoseder's leader gives Alexnoseder's Revenge, killing the Illusioner's evoker gives Illusioner's Revenge (RevengeRaids).
// The spawning helpers here (illager, leashWolves, spot, surface) are shared with the revenge raids.
// Testing: /structuresexpanded summon scout <alexnoseder|illusioner> (command/ModSummonCommand) spawns one 8 blocks in front of you, any biome.
public class ScoutParties {

    public static final String TAG = "scout_party";
    public static final String ALEXNOSEDER_TAG = "scout_alexnoseder";
    public static final String ILLUSIONER_TAG = "scout_illusioner";
    private static final String GROUP_PREFIX = "scout_group_"; // + a random id shared by one party (wolves and strays included)
    private static final String ARROW_PREFIX = "scout_arrows_"; // + its arrows' damage (vanilla 2)
    private static final String HANDLER_TAG = "scout_handler";  // the vindicator holding the wolves
    private static final String WOLF_TAG = "scout_wolf";
    private static final String ALEXNOSEDER_REVENGE_TAG = "revenge_alexnoseder", ILLUSIONER_REVENGE_TAG = "revenge_illusioner"; // killing it curses you
    private static final int REVENGE_TICKS = 120000; // 100 minutes, like Bad Omen

    private static final int SPAWN_INTERVAL = 2400;   // a spawn check every 2 minutes
    private static final float SPAWN_CHANCE = 0.2F;   // per player per check
    private static final int MIN_DISTANCE = 32, MAX_DISTANCE = 48;
    private static final int SPREAD = 4;              // members around the spawn spot
    private static final double OTHER_PARTY_RANGE = 128;
    private static final int SEEN_INTERVAL = 40;
    private static final double RIVAL_RANGE = 24;
    private static final double SEEN_RANGE = 24;
    private static final double GROUP_RANGE = 160;    // a party's other members are looked for this far
    private static final double CREDIT_RANGE = 64;    // players this close to the last kill get the advancement
    private static final double WOLF_RANGE = 24;
    private static final double ARROW_DAMAGE = 2.0;   // vanilla arrows start at 2
    private static final int WOLVES = 4;

    private static final List<RegistryKey<Biome>> ALEXNOSEDER_BIOMES = List.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.DARK_FOREST);

    public static final String STRIPED_BANNER = """
            {"id":"minecraft:red_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:small_stripes","color":"black"}]}}""";
    public static final String SKULL_BANNER = """
            {"id":"minecraft:red_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:skull","color":"black"}]}}""";
    public static final String ILLUSIONER_BANNER = """
            {"id":"minecraft:black_banner","components":{"minecraft:banner_patterns":[{"pattern":"minecraft:border","color":"gray"},\
            {"pattern":"minecraft:flower","color":"gray"},{"pattern":"minecraft:rhombus","color":"blue"},{"pattern":"minecraft:circle","color":"white"},\
            {"pattern":"minecraft:flower","color":"black"},{"pattern":"minecraft:border","color":"gray"},{"pattern":"minecraft:border","color":"blue"}]}}""";

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ScoutParties::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !sameParty(entity, source.getAttacker())); // no friendly fire
        ScoutEvoker.register();
        ServerLivingEntityEvents.AFTER_DEATH.register(ScoutParties::onDeath);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity.getCommandTags().contains(HANDLER_TAG) && source.getAttacker() instanceof ServerPlayerEntity player) {
                setWolvesOn(entity, player); // a player hit the handler
            } else if (entity instanceof ServerPlayerEntity player && source.getAttacker() != null && source.getAttacker().getCommandTags().contains(HANDLER_TAG)) {
                setWolvesOn(source.getAttacker(), player); // the handler hit a player
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof PersistentProjectileEntity arrow && arrow.getOwner() != null) {
                arrow.getOwner().getCommandTags().stream().filter(tag -> tag.startsWith(ARROW_PREFIX)).findFirst()
                        .ifPresent(tag -> arrow.setDamage(Double.parseDouble(tag.substring(ARROW_PREFIX.length())))); // crossbows ignore the attack damage attribute
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity.getCommandTags().contains(HANDLER_TAG) && entity.getRemovalReason() == Entity.RemovalReason.DISCARDED) {
                wolves(entity).forEach(Entity::discard); // he despawned: don't leave his wolves behind
            }
        });
    }

    private static void tick(MinecraftServer server) {
        ServerWorld world = server.getOverworld();
        int ticks = server.getTicks();
        if (ticks % SEEN_INTERVAL == 0) {
            for (ServerPlayerEntity player : world.getPlayers(player -> !player.isSpectator())) {
                rivals(world, player);
                for (MobEntity mob : world.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(SEEN_RANGE), mob -> mob.isAlive() && (isMember(mob) || faction(mob) != null))) {
                    if (isMember(mob)) {
                        grant(player, "scout/scout_party", "seen");
                    }
                    String faction = faction(mob);
                    if (faction != null) {
                        grant(player, "faction/factions", "seen");
                        grant(player, faction, "seen"); // The Blues / The Reds / The Greens
                        FollowerSect sect = FollowerSect.of(mob);
                        if (sect != null) {
                            grant(player, sect.advancement(), "seen");
                        }
                    }
                }
            }
        }
        if (ticks % SPAWN_INTERVAL != 0 || world.getDifficulty() == Difficulty.PEACEFUL || !world.getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING)) {
            return;
        }
        List<ServerPlayerEntity> players = new ArrayList<>(world.getPlayers(player -> !player.isSpectator()));
        Collections.shuffle(players);
        for (ServerPlayerEntity player : players) {
            if (world.getRandom().nextFloat() < SPAWN_CHANCE && trySpawn(world, player)) {
                return; // one party per check
            }
        }
    }

    private static boolean trySpawn(ServerWorld world, ServerPlayerEntity player) {
        Random random = world.getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        int distance = MIN_DISTANCE + random.nextInt(MAX_DISTANCE - MIN_DISTANCE + 1);
        BlockPos centre = surface(world, player.getBlockX() + (int) (Math.cos(angle) * distance), player.getBlockZ() + (int) (Math.sin(angle) * distance));
        if (centre == null || world.isNearOccupiedPointOfInterest(centre, 2) || inOurStructure(world, centre)
                || !world.getEntitiesByClass(MobEntity.class, new Box(centre).expand(OTHER_PARTY_RANGE), ScoutParties::isMember).isEmpty()) {
            return false;
        }
        RegistryEntry<Biome> biome = world.getBiome(centre);
        String group = newGroup(world);
        if (ALEXNOSEDER_BIOMES.stream().anyMatch(biome::matchesKey)) {
            spawnAlexnoseder(world, centre, group);
        } else if (biome.isIn(ConventionalBiomeTags.IS_SNOWY)) {
            spawnIllusioner(world, centre, group);
        } else {
            return false;
        }
        Structuresexpanded.LOGGER.debug("Scout party {} at {}", group, centre);
        return true;
    }

    // Never on (or in) one of our structures or a boss arena (a party once landed on The Illusioner's ice circle).
    private static boolean inOurStructure(ServerWorld world, BlockPos pos) {
        return BossArenas.isProtected(world, pos) || world.getStructureAccessor().getStructureContaining(pos,
                entry -> entry.getKey().map(key -> key.getValue().getNamespace().equals(Structuresexpanded.MOD_ID)).orElse(false)).hasChildren();
    }

    public static int spawnCommand(ServerCommandSource source, boolean alexnoseder) {
        ServerWorld world = source.getWorld();
        Vec3d ahead = source.getPosition().add(Vec3d.fromPolar(0, source.getRotation().y).multiply(8)); // 8 blocks the way you face
        BlockPos centre = surface(world, (int) Math.floor(ahead.x), (int) Math.floor(ahead.z));
        if (centre == null) {
            centre = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, BlockPos.ofFloored(ahead)); // in water or light: spawn anyway
        }
        String group = newGroup(world);
        if (alexnoseder) {
            spawnAlexnoseder(world, centre, group);
        } else {
            spawnIllusioner(world, centre, group);
        }
        BlockPos at = centre;
        source.sendFeedback(() -> Text.literal("Spawned " + (alexnoseder ? "Alexnoseder's" : "the Illusioner's") + " scout party at " + at.toShortString()), true);
        return 1;
    }

    private static void spawnAlexnoseder(ServerWorld world, BlockPos centre, String group) {
        PatrolEntity ravager = member(world, EntityType.RAVAGER, centre, group, ALEXNOSEDER_TAG, 1, null);
        PatrolEntity leader = member(world, EntityType.PILLAGER, centre, group, ALEXNOSEDER_TAG, 3, SKULL_BANNER); // only pillagers ride ravagers
        if (leader != null) {
            lead(leader);
            leader.addCommandTag(ALEXNOSEDER_REVENGE_TAG);
            if (ravager != null) {
                leader.startRiding(ravager, true);
            }
        }
        for (int i = 0; i < 2; i++) {
            member(world, EntityType.PILLAGER, spot(world, centre), group, ALEXNOSEDER_TAG, 2, STRIPED_BANNER);
        }
        for (int i = 0; i < 6; i++) {
            member(world, EntityType.PILLAGER, spot(world, centre), group, ALEXNOSEDER_TAG, 1, null);
        }
        for (int i = 0; i < 2; i++) {
            member(world, EntityType.VINDICATOR, spot(world, centre), group, ALEXNOSEDER_TAG, 1, null);
        }
    }

    private static void spawnIllusioner(ServerWorld world, BlockPos centre, String group) {
        PatrolEntity handler = member(world, EntityType.VINDICATOR, centre, group, ILLUSIONER_TAG, 1, null);
        if (handler != null) {
            lead(handler);
            leashWolves(world, handler, group);
        }
        PatrolEntity ravager = member(world, EntityType.RAVAGER, spot(world, centre), group, ILLUSIONER_TAG, 1, null);
        PatrolEntity captain = member(world, EntityType.PILLAGER, ravager != null ? ravager.getBlockPos() : centre, group, ILLUSIONER_TAG, 4, ILLUSIONER_BANNER);
        if (ravager != null && captain != null) {
            captain.startRiding(ravager, true);
        }
        PatrolEntity evoker = member(world, EntityType.EVOKER, spot(world, centre), group, ILLUSIONER_TAG, 1, ILLUSIONER_BANNER);
        if (evoker != null) {
            evoker.addCommandTag(ScoutEvoker.TAG);
            evoker.addCommandTag(ILLUSIONER_REVENGE_TAG);
        }
        for (int i = 0; i < 4; i++) {
            member(world, EntityType.PILLAGER, spot(world, centre), group, ILLUSIONER_TAG, 1, null);
        }
    }

    // One party member (strength > 1 = that much HP and 1.5x damage).
    @Nullable
    private static PatrolEntity member(ServerWorld world, EntityType<? extends PatrolEntity> type, BlockPos pos, String group, String kind,
                                       double strength, @Nullable String banner) {
        return illager(world, type, pos, strength, strength > 1 ? 1.5 : 1, banner, TAG, kind, group);
    }

    // An illager-side mob spawned the vanilla patrol way (weapons, patrolling) with these tags, HP x health, damage x damage
    // (melee through the attribute, arrows through ARROW_PREFIX) and a banner on its head.
    @Nullable
    static PatrolEntity illager(ServerWorld world, EntityType<? extends PatrolEntity> type, BlockPos pos, double health, double damage,
                                @Nullable String banner, String... tags) {
        PatrolEntity mob = type.create(world, m -> {}, pos, SpawnReason.PATROL, true, false);
        if (mob == null) {
            return null;
        }
        for (String tag : tags) {
            mob.addCommandTag(tag);
        }
        EntityAttributeInstance maxHealth = mob.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (health != 1 && maxHealth != null) {
            maxHealth.setBaseValue(maxHealth.getBaseValue() * health);
            mob.setHealth(mob.getMaxHealth());
        }
        if (damage != 1) {
            EntityAttributeInstance attack = mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
            if (attack != null) {
                attack.setBaseValue(attack.getBaseValue() * damage);
            }
            mob.addCommandTag(ARROW_PREFIX + ARROW_DAMAGE * damage);
        }
        if (banner != null) {
            mob.equipStack(EquipmentSlot.HEAD, ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), JsonParser.parseString(banner)).getOrThrow());
        }
        world.spawnEntity(mob);
        return mob;
    }

    // Makes this vindicator a wolf handler: 4 wolves of his group on leads, set on whoever hits him.
    static void leashWolves(ServerWorld world, PatrolEntity handler, String group) {
        handler.addCommandTag(HANDLER_TAG);
        for (int i = 0; i < WOLVES; i++) {
            WolfEntity wolf = EntityType.WOLF.create(world, w -> {}, spot(world, handler.getBlockPos()), SpawnReason.EVENT, true, false);
            if (wolf != null) {
                wolf.addCommandTag(WOLF_TAG);
                wolf.addCommandTag(group);
                world.spawnEntity(wolf);
                wolf.attachLeash(handler, true);
            }
        }
    }

    public static String newGroup(ServerWorld world) {
        return GROUP_PREFIX + Integer.toHexString(world.getRandom().nextInt());
    }

    private static void lead(PatrolEntity leader) {
        leader.setPatrolLeader(true);
        leader.setRandomPatrolTarget();
    }

    // Open ground near the spawn spot (or the spot itself).
    static BlockPos spot(ServerWorld world, BlockPos centre) {
        Random random = world.getRandom();
        BlockPos pos = surface(world, centre.getX() + random.nextInt(SPREAD * 2 + 1) - SPREAD, centre.getZ() + random.nextInt(SPREAD * 2 + 1) - SPREAD);
        return pos != null && !inOurStructure(world, pos) ? pos : centre; // the party's middle was checked, its members' spots are too
    }

    // Surface spot in a loaded chunk: open sky, dry, not lit up (vanilla patrol rules), not on powder snow (they'd sink in).
    @Nullable
    static BlockPos surface(ServerWorld world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        if (!world.getFluidState(top).isEmpty() || !world.getFluidState(top.down()).isEmpty()
                || !world.isSkyVisible(top) || world.getLightLevel(LightType.BLOCK, top) > 8
                || world.getBlockState(top).isOf(Blocks.POWDER_SNOW) || world.getBlockState(top.down()).isOf(Blocks.POWDER_SNOW)) {
            return null;
        }
        return top;
    }

    private static void onDeath(LivingEntity entity, DamageSource source) {
        if (!entity.getCommandTags().contains(TAG) || !(entity.getWorld() instanceof ServerWorld world)) {
            return;
        }
        if (source.getAttacker() instanceof ServerPlayerEntity killer) {
            RegistryEntry<StatusEffect> revenge = entity.getCommandTags().contains(ALEXNOSEDER_REVENGE_TAG) ? ModEffects.ALEXNOSEDERS_REVENGE
                    : entity.getCommandTags().contains(ILLUSIONER_REVENGE_TAG) ? ModEffects.ILLUSIONERS_REVENGE : null;
            if (revenge != null) {
                killer.addStatusEffect(new StatusEffectInstance(revenge, REVENGE_TICKS, 0, false, false, true)); // icon only, like Bad Omen
            }
        }
        String group = group(entity);
        if (group == null || !world.getEntitiesByClass(MobEntity.class, entity.getBoundingBox().expand(GROUP_RANGE),
                mob -> mob != entity && isMember(mob) && mob.getCommandTags().contains(group)).isEmpty()) {
            return; // others of the party are still alive
        }
        String advancement = entity.getCommandTags().contains(ALEXNOSEDER_TAG) ? "scout/slowing_alexnoseders_conquest" : "scout/eyes_of_the_illusioner";
        for (ServerPlayerEntity player : world.getPlayers(player -> player.squaredDistanceTo(entity) <= CREDIT_RANGE * CREDIT_RANGE)) {
            grant(player, advancement, "defeated");
        }
        if (source.getAttacker() instanceof ServerPlayerEntity killer) {
            grant(killer, advancement, "defeated");
        }
    }

    // Members near this player with nobody to fight go after the nearest member of the other kind of party (the Illusioner's wolves too).
    private static void rivals(ServerWorld world, ServerPlayerEntity player) {
        List<MobEntity> near = world.getEntitiesByClass(MobEntity.class, player.getBoundingBox().expand(SEEN_RANGE + RIVAL_RANGE),
                mob -> isMember(mob) || mob.isAlive() && mob.getCommandTags().contains(WOLF_TAG));
        for (MobEntity mob : near) {
            Set<String> tags = mob.getCommandTags();
            String rival = tags.contains(ALEXNOSEDER_TAG) ? ILLUSIONER_TAG : tags.contains(ILLUSIONER_TAG) || tags.contains(WOLF_TAG) ? ALEXNOSEDER_TAG : null;
            if (rival == null || mob.getTarget() != null && mob.getTarget().isAlive()) {
                continue;
            }
            near.stream().filter(other -> other.getCommandTags().contains(rival) && other.squaredDistanceTo(mob) <= RIVAL_RANGE * RIVAL_RANGE)
                    .min(Comparator.comparingDouble(mob::squaredDistanceTo)).ifPresent(target -> {
                        if (mob instanceof WolfEntity wolf) { // a wolf only bites what it is angry at
                            wolf.setAngryAt(target.getUuid());
                            wolf.chooseRandomAngerTime();
                        }
                        mob.setTarget(target);
                    });
        }
    }

    // Both belong to the same scout party (members, their wolves and the evoker's strays).
    public static boolean sameParty(Entity entity, @Nullable Entity other) {
        String group = other == null || other == entity ? null : group(entity);
        return group != null && other.getCommandTags().contains(group);
    }

    // The faction advancement of an illager of the Illusioner's cult (blue: its scout party, its revenge raid, the Pupil),
    // Alexnoseder's army (red: his scout party, his revenge raid, Alexnoseder himself) or a Nature's Follower (green); null for anyone else.
    @Nullable
    private static String faction(MobEntity mob) {
        if (NaturesFollowers.isFollower(mob)) {
            return "faction/the_greens";
        }
        if (!(mob instanceof IllagerEntity)) {
            return null;
        }
        Set<String> tags = mob.getCommandTags();
        if (tags.contains(ILLUSIONER_TAG) || tags.contains(RevengeRaids.ILLUSIONER_FACTION) || tags.contains(PupilBoss.TAG)) {
            return "scout/the_blues";
        }
        if (tags.contains(ALEXNOSEDER_TAG) || tags.contains(RevengeRaids.ALEXNOSEDER_FACTION) || tags.contains(IllagerCampBosses.ALEXNOSEDER_TAG)) {
            return "scout/the_reds";
        }
        return null;
    }

    private static boolean isMember(MobEntity mob) {
        return mob.isAlive() && mob.getCommandTags().contains(TAG);
    }

    @Nullable
    static String group(Entity entity) {
        return entity.getCommandTags().stream().filter(tag -> tag.startsWith(GROUP_PREFIX)).findFirst().orElse(null);
    }

    private static void setWolvesOn(Entity handler, ServerPlayerEntity player) {
        if (!player.isAlive()) {
            return;
        }
        for (WolfEntity wolf : wolves(handler)) {
            wolf.setAngryAt(player.getUuid());
            wolf.chooseRandomAngerTime();
            wolf.setTarget(player);
        }
    }

    private static List<WolfEntity> wolves(Entity handler) {
        String group = group(handler);
        return group == null ? List.of() : handler.getWorld().getEntitiesByClass(WolfEntity.class, handler.getBoundingBox().expand(WOLF_RANGE),
                wolf -> wolf.getCommandTags().contains(WOLF_TAG) && wolf.getCommandTags().contains(group));
    }

    public static void grant(ServerPlayerEntity player, String path, String criterion) {
        AdvancementEntry advancement = player.getWorld().getServer().getAdvancementLoader().get(Structuresexpanded.id(path));
        if (advancement != null) {
            player.getAdvancementTracker().grantCriterion(advancement, criterion);
        }
    }
}
