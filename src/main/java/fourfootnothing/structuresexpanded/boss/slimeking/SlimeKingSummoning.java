package fourfootnothing.structuresexpanded.boss.slimeking;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

// Players kill 50 slimes in one swamp (SwampRegions: the whole swamp biome, counted per swamp and saved with the world) and the Slime King's
// Guard drops out of the sky there with the Slime King on top, once per swamp: a shadow of slime gathers over the last kill, then it falls
// and its landing slams the ground.
public class SlimeKingSummoning {

    static final int KILLS = 50;
    private static final int SPAWNED = -1, DROP_HEIGHT = 24, WARNING_TICKS = 40;
    private static final Text NAME = Text.literal("Slime King").formatted(Formatting.GREEN, Formatting.BOLD);
    private static final ItemStackParticleEffect GOO = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.SLIME_BALL));

    // Swamp name (SwampRegions, as text) -> slimes killed so far, or SPAWNED.
    private static final class Kills extends PersistentState {
        static final Codec<Kills> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(Kills::new, kills -> kills.counts);
        final Map<String, Integer> counts;

        Kills() {
            this(Map.of());
        }

        Kills(Map<String, Integer> counts) {
            this.counts = new HashMap<>(counts);
        }
    }

    private static final PersistentStateType<Kills> TYPE = new PersistentStateType<>("structuresexpanded_slime_king", Kills::new, Kills.CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    // A king about to fall: where he lands, who called him, ticks of warning left.
    private record Arrival(ServerWorld world, BlockPos ground, UUID killer, int[] left) {
    }

    private static final List<Arrival> ARRIVALS = new ArrayList<>();

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof SlimeEntity slime && slime.getType() == EntityType.SLIME && source.getAttacker() instanceof ServerPlayerEntity player
                    && slime.getWorld() instanceof ServerWorld world && !SlimeKingBoss.isHisSlime(slime)) {
                killed(world, slime, player);
            }
        });
    }

    static void clear() {
        for (Arrival arrival : ARRIVALS) {
            spawn(arrival); // stopped during the warning: he lands now, the swamp is already used up
        }
        ARRIVALS.clear();
        SwampRegions.clear();
    }

    private static void killed(ServerWorld world, SlimeEntity slime, ServerPlayerEntity player) {
        if (!SwampRegions.isSwamp(world.getBiome(slime.getBlockPos()))) {
            return;
        }
        OptionalLong swamp = SwampRegions.of(world, slime.getBlockPos());
        if (swamp.isEmpty()) {
            return;
        }
        Kills kills = world.getPersistentStateManager().getOrCreate(TYPE);
        String key = Long.toString(swamp.getAsLong());
        int count = kills.counts.getOrDefault(key, 0);
        if (count == SPAWNED) {
            return;
        }
        count = count + 1 >= KILLS ? SPAWNED : count + 1;
        kills.counts.put(key, count);
        kills.markDirty();
        if (count == SPAWNED) {
            BlockPos ground = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, slime.getBlockPos());
            ARRIVALS.add(new Arrival(world, ground, player.getUuid(), new int[] {WARNING_TICKS}));
            CoppercaDisplays.playSound(world, ground.toCenterPos(), "entity.slime.squish", 3F, 0.3F);
        }
    }

    static void tickWorld(ServerWorld world) {
        ARRIVALS.removeIf(arrival -> {
            if (arrival.world() != world) {
                return false;
            }
            BlockPos ground = arrival.ground();
            CoppercaDisplays.particle(world, GOO, ground.getX() + 0.5, ground.getY() + DROP_HEIGHT, ground.getZ() + 0.5, 12, 1.5, 0.5, 1.5, 0.02);
            CoppercaDisplays.particle(world, ParticleTypes.ITEM_SLIME, ground.getX() + 0.5, ground.getY() + 0.2, ground.getZ() + 0.5, 6, 2, 0, 2, 0);
            if (--arrival.left()[0] > 0) {
                return false;
            }
            spawn(arrival);
            return true;
        });
    }

    // The guard appears high over the spot with the king on it and falls (its landing slams, SlimeKingBoss), going for whoever called them.
    private static void spawn(Arrival arrival) {
        ServerWorld world = arrival.world();
        SlimeEntity guard = slime(world, SlimeKingBoss.GUARD_TAG, 4); // no name: its bar reads "Slime King" (SlimeKingBoss.barName)
        if (guard == null) {
            return;
        }
        BlockPos ground = arrival.ground();
        guard.refreshPositionAndAngles(ground.getX() + 0.5, ground.getY() + DROP_HEIGHT, ground.getZ() + 0.5, world.getRandom().nextFloat() * 360, 0);
        if (world.getPlayerByUuid(arrival.killer()) instanceof ServerPlayerEntity killer && CoppercaDisplays.isFighter(killer)) {
            guard.setTarget(killer);
        }
        world.spawnEntity(guard);
        crown(guard, world);
        CoppercaDisplays.playSound(world, guard.getPos(), "entity.slime.jump", 3F, 0.3F);
    }

    // /structuresexpanded summon boss slime_king: the guard with the king on it, right there.
    public static void summon(ServerWorld world, Vec3d pos) {
        SlimeEntity guard = slime(world, SlimeKingBoss.GUARD_TAG, 4);
        if (guard != null) {
            guard.refreshPositionAndAngles(pos.x, pos.y, pos.z, world.getRandom().nextFloat() * 360, 0);
            world.spawnEntity(guard);
            crown(guard, world);
        }
    }

    // The true Slime King climbs onto his guard: a loose one close by, else a new one.
    static void crown(SlimeEntity guard, ServerWorld world) {
        SlimeEntity king = world.getEntitiesByClass(SlimeEntity.class, guard.getBoundingBox().expand(8), slime -> SlimeKingBoss.isKing(slime) && !slime.hasVehicle())
                .stream().findFirst().orElse(null);
        if (king == null && (king = slime(world, SlimeKingBoss.TAG, 1)) != null) {
            king.refreshPositionAndAngles(guard.getX(), guard.getY() + guard.getHeight(), guard.getZ(), guard.getYaw(), 0);
            king.setCustomName(NAME);
            king.setCustomNameVisible(true);
            world.spawnEntity(king);
        }
        if (king != null) {
            king.startRiding(guard, true);
        }
    }

    // A boss slime of this size at full health (tag before setSize: its own base stats, SlimeEntityMixin; StructureBosses adds the rest when it loads).
    private static SlimeEntity slime(ServerWorld world, String tag, int size) {
        SlimeEntity slime = EntityType.SLIME.create(world, SpawnReason.EVENT);
        if (slime != null) {
            slime.addCommandTag(tag);
            slime.setSize(size, false);
            slime.setHealth(slime.getMaxHealth());
            slime.setPersistent();
        }
        return slime;
    }
}
