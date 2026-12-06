package fourfootnothing.structuresexpanded.boss.withered;

import com.mojang.serialization.Codec;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WitherSkeletonEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureKeys;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Players kill 50 wither skeletons inside one nether fortress (counted per fortress, saved with the world) and The Withered rises there,
// once per fortress: the fog goes black (Darkness) for everyone near, a black and grey spiral turns, and he's built inside it piece by piece.
public class WitheredSummoning {

    private static final int KILLS = 50, SPAWNED = -1;
    private static final int APPEAR = 40, PIECE_GAP = 10, DONE = APPEAR + PIECE_GAP * (WitheredBoss.SLOTS.length + 1);
    private static final int DARKNESS_TICKS = 160;
    private static final double DARKNESS_RANGE = 40;
    private static final Text NAME = Text.literal("The Withered").formatted(Formatting.DARK_GRAY);

    // Fortress start chunk (ChunkPos.toLong as text) -> kills so far, or SPAWNED.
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

    private static final PersistentStateType<Kills> TYPE = new PersistentStateType<>("structuresexpanded_withered", Kills::new, Kills.CODEC,
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private static final class Entrance {
        final ServerWorld world;
        final Vec3d pos;
        final UUID killer;
        @Nullable MobEntity boss;
        int age;

        Entrance(ServerWorld world, Vec3d pos, UUID killer) {
            this.world = world;
            this.pos = pos;
            this.killer = killer;
        }
    }

    private static final List<Entrance> ENTRANCES = new ArrayList<>();

    static void clear() {
        for (Entrance entrance : ENTRANCES) {
            if (entrance.boss == null) { // stopped before he appeared: spawn him now (WitheredBoss finishes his gear on load), the fortress is already used up
                spawn(entrance.world, entrance.pos, null);
            }
        }
        ENTRANCES.clear();
    }

    static boolean isBuilding(MobEntity boss) {
        for (Entrance entrance : ENTRANCES) {
            if (entrance.boss == boss) {
                return true;
            }
        }
        return false;
    }

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof WitherSkeletonEntity skeleton && source.getAttacker() instanceof ServerPlayerEntity player && entity.getWorld() instanceof ServerWorld world
                    && !entity.getCommandTags().contains(WitheredBoss.TAG) && !entity.getCommandTags().contains(WitheredBoss.MINION_TAG)
                    && !entity.getCommandTags().contains(WitheredBoss.GUARD_TAG)) {
                killed(world, skeleton, player);
            }
        });
    }

    private static void killed(ServerWorld world, WitherSkeletonEntity skeleton, ServerPlayerEntity player) {
        Structure fortress = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(StructureKeys.FORTRESS);
        StructureStart start = fortress == null ? StructureStart.DEFAULT : world.getStructureAccessor().getStructureAt(skeleton.getBlockPos(), fortress);
        if (!start.hasChildren()) {
            return;
        }
        Kills kills = world.getPersistentStateManager().getOrCreate(TYPE);
        String key = Long.toString(start.getPos().toLong());
        int count = kills.counts.getOrDefault(key, 0);
        if (count == SPAWNED) {
            return;
        }
        count = count + 1 >= KILLS ? SPAWNED : count + 1;
        kills.counts.put(key, count);
        kills.markDirty();
        if (count == SPAWNED) {
            Vec3d spot = spotNear(world, skeleton.getPos(), 0, 2);
            if (spot == null) {
                spot = spotNear(world, player.getPos(), 2, 5);
            }
            begin(world, spot == null ? player.getPos() : spot, player);
        }
    }

    private static void begin(ServerWorld world, Vec3d pos, ServerPlayerEntity killer) {
        ENTRANCES.add(new Entrance(world, pos, killer.getUuid()));
        for (ServerPlayerEntity player : world.getPlayers(player -> player.squaredDistanceTo(pos) <= DARKNESS_RANGE * DARKNESS_RANGE)) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, DARKNESS_TICKS, 0, false, false));
        }
        CoppercaDisplays.playSound(world, pos, "entity.wither.spawn", 1.5F, 0.6F);
    }

    static void tickWorld(ServerWorld world) {
        ENTRANCES.removeIf(entrance -> entrance.world == world && tick(entrance));
    }

    // True when he's done (or gone).
    private static boolean tick(Entrance entrance) {
        ServerWorld world = entrance.world;
        WitheredSpiral.draw(world, entrance.pos, entrance.age, 1.6, 3.2);
        int age = entrance.age++;
        if (age == APPEAR) {
            entrance.boss = spawn(world, entrance.pos, world.getPlayerByUuid(entrance.killer));
            CoppercaDisplays.playSound(world, entrance.pos, "entity.skeleton.ambient", 2F, 0.5F);
            return entrance.boss == null;
        }
        MobEntity boss = entrance.boss;
        if (age < APPEAR) {
            return false;
        }
        if (boss == null || boss.isRemoved()) {
            return true;
        }
        int piece = (age - APPEAR) / PIECE_GAP - 1;
        if ((age - APPEAR) % PIECE_GAP == 0 && piece < WitheredBoss.SLOTS.length) {
            WitheredBoss.gear(boss, piece); // boots, leggings, chestplate, helmet, sword
            CoppercaDisplays.playSound(world, entrance.pos, "item.armor.equip_netherite", 1.5F, 0.8F);
            WitheredSpiral.burst(world, entrance.pos);
        }
        if (age < DONE) {
            return false;
        }
        WitheredBoss.finish(boss);
        if (world.getPlayerByUuid(entrance.killer) instanceof ServerPlayerEntity killer && CoppercaDisplays.isFighter(killer)) {
            boss.setTarget(killer);
        }
        CoppercaDisplays.playSound(world, entrance.pos, "entity.wither_skeleton.ambient", 2F, 0.5F);
        return true;
    }

    // /structuresexpanded summon boss withered: standing there ready to fight, no rising.
    public static void summon(ServerWorld world, Vec3d pos, @Nullable PlayerEntity facing) {
        MobEntity boss = spawn(world, pos, facing);
        if (boss != null) {
            boss.setAiDisabled(false);
            boss.setInvulnerable(false);
        }
    }

    @Nullable
    private static MobEntity spawn(ServerWorld world, Vec3d pos, @Nullable PlayerEntity facing) {
        WitherSkeletonEntity boss = EntityType.WITHER_SKELETON.create(world, SpawnReason.EVENT);
        if (boss == null) {
            return null;
        }
        float yaw = facing == null ? 0 : (float) Math.toDegrees(Math.atan2(facing.getZ() - pos.z, facing.getX() - pos.x)) - 90;
        boss.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0);
        boss.setHeadYaw(yaw);
        boss.initialize(world, world.getLocalDifficulty(BlockPos.ofFloored(pos)), SpawnReason.EVENT, null);
        for (EquipmentSlot slot : WitheredBoss.SLOTS) {
            boss.equipStack(slot, ItemStack.EMPTY); // a bare skeleton first (no stone sword or Halloween pumpkin)
        }
        boss.setCustomName(NAME);
        boss.setCustomNameVisible(true);
        boss.addCommandTag(WitheredBoss.TAG); // StructureBosses sets his 200 HP when he loads
        boss.setAiDisabled(true);
        boss.setInvulnerable(true);
        boss.setPersistent();
        world.spawnEntity(boss);
        return boss;
    }

    // Somewhere a wither skeleton fits standing (solid floor, no fluid), min-max blocks from 'around', or null.
    @Nullable
    static Vec3d spotNear(ServerWorld world, Vec3d around, double min, double max) {
        for (int i = 0; i < 16; i++) {
            double angle = world.getRandom().nextDouble() * Math.PI * 2, distance = min + world.getRandom().nextDouble() * (max - min);
            BlockPos column = BlockPos.ofFloored(around.x + Math.cos(angle) * distance, around.y, around.z + Math.sin(angle) * distance);
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos feet = column.up(dy);
                Vec3d pos = Vec3d.ofBottomCenter(feet);
                Box body = EntityType.WITHER_SKELETON.getDimensions().getBoxAt(pos);
                if (world.getBlockState(feet.down()).isSolidBlock(world, feet.down()) && world.isSpaceEmpty(body) && !world.containsFluid(body)) {
                    return pos;
                }
            }
        }
        return null;
    }
}
