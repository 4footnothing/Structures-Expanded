package fourfootnothing.structuresexpanded.effect;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import fourfootnothing.structuresexpanded.boss.illusioner.IllusionerBoss;
import fourfootnothing.structuresexpanded.boss.pupil.PupilBoss;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LightBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

// Heated Up (potion: Fire Resistance + magma cream 0:15, + blaze powder 0:45, + blaze rod 2:00): can't be frozen (Freeze is refused
// and removed, LivingEntityMixin; powder snow never freezes them, canFreeze), snow under and around the feet melts, a torch-bright
// light follows them (an invisible light block at head height, or the nearest free spot round it when the head is in a slab, chain,
// trapdoor...; waterlogged under water) and a little flame burns on top of their head.
// Gliding with elytra, both wing tips leave a fire trail and they get The Phoenix.
public class HeatedUp {

    private static final int LIGHT_LEVEL = 14; // a torch
    private static final BlockState LIGHT = Blocks.LIGHT.getDefaultState().with(LightBlock.LEVEL_15, LIGHT_LEVEL);
    private static final int FLAME_INTERVAL = 4;
    private static final double WING_TIP = 0.75, BEHIND = 0.4; // trail start from the body, sideways and back

    private record Light(ServerWorld world, BlockPos pos) {
    }

    private static final Map<UUID, Light> LIGHTS = new HashMap<>(); // player -> the light block placed for them

    public static boolean isHeatedUp(Entity entity) {
        return entity instanceof LivingEntity living && living.hasStatusEffect(ModEffects.HEATED_UP);
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(HeatedUp::tick);
        CoppercaDisplays.registerTag("heated_footprint"); // burnt footprints (removed Nov 7) still in a world: swept
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> removeLight(handler.getPlayer().getUuid()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LIGHTS.keySet().stream().toList().forEach(HeatedUp::removeLight));
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!player.isAlive() || player.isSpectator() || !player.hasStatusEffect(ModEffects.HEATED_UP)) {
                removeLight(player.getUuid());
                continue;
            }
            ServerWorld world = player.getWorld();
            if (player.hasStatusEffect(ModEffects.FREEZE)) {
                player.removeStatusEffect(ModEffects.FREEZE); // drunk while frozen: thaws at once (Frozen lets go of them)
            }
            melt(world, player);
            moveLight(world, player);
            if (player.isGliding()) {
                fireTrail(world, player);
                ProgressAdvancements.grant(player, "potion/the_phoenix", "flew");
            } else if (server.getTicks() % FLAME_INTERVAL == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SMALL_FLAME, player.getX(), player.getY() + player.getHeight() + 0.15, player.getZ(), 1, 0.04, 0.02, 0.04, 0.005);
            }
        }
        Iterator<Map.Entry<UUID, Light>> it = LIGHTS.entrySet().iterator();
        while (it.hasNext()) { // players that left without a disconnect event (shouldn't happen) leave no light behind
            Map.Entry<UUID, Light> entry = it.next();
            if (server.getPlayerManager().getPlayer(entry.getKey()) == null) {
                clear(entry.getValue());
                it.remove();
            }
        }
    }

    // Flames (with a few lava sparks and soul flames) left in the air behind each wing tip, so a glide draws two burning lines.
    private static void fireTrail(ServerWorld world, ServerPlayerEntity player) {
        Vec3d back = player.getRotationVector().multiply(-BEHIND);
        Vec3d side = player.getRotationVector().crossProduct(new Vec3d(0, 1, 0)).normalize().multiply(WING_TIP);
        Vec3d middle = player.getPos().add(0, player.getHeight() / 2, 0).add(back);
        for (Vec3d tip : new Vec3d[]{middle.add(side), middle.subtract(side)}) {
            CoppercaDisplays.particle(world, ParticleTypes.FLAME, tip.x, tip.y, tip.z, 2, 0.05, 0.05, 0.05, 0.002);
            if (world.getRandom().nextInt(3) == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.SOUL_FIRE_FLAME, tip.x, tip.y, tip.z, 1, 0.08, 0.08, 0.08, 0.002);
            }
            if (world.getRandom().nextInt(8) == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.LAVA, tip.x, tip.y, tip.z, 1, 0.05, 0.05, 0.05, 0);
            }
        }
    }

    // Snow layers at the feet and snow (blocks or layers) right under them melt away.
    private static void melt(ServerWorld world, ServerPlayerEntity player) {
        for (BlockPos pos : new BlockPos[]{player.getBlockPos(), player.getSteppingPos()}) {
            BlockState state = world.getBlockState(pos);
            if ((state.isOf(Blocks.SNOW) || state.isOf(Blocks.SNOW_BLOCK)) && world.canEntityModifyAt(player, pos) && !PupilBoss.guards(world, pos) && !IllusionerBoss.guards(world, pos) && !IllusionerBoss.inSpire(world, pos)) {
                world.setBlockState(pos, Blocks.AIR.getDefaultState());
                CoppercaDisplays.particle(world, ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.01);
                CoppercaDisplays.playSound(world, player.getPos(), "minecraft:block.fire.extinguish", 0.4F, 1.6F);
            }
        }
    }

    // shortcut: a crash leaves the light block behind; a true dynamic light would need client lighting changes.
    // The head's block first; in a non-full block (slab, chain, trapdoor...) the nearest free one round it. Kept while it's still the best.
    private static void moveLight(ServerWorld world, ServerPlayerEntity player) {
        BlockPos eye = BlockPos.ofFloored(player.getEyePos());
        Light current = LIGHTS.get(player.getUuid());
        for (BlockPos pos : new BlockPos[] {eye, eye.up(), player.getBlockPos(), eye.down(), eye.north(), eye.south(), eye.east(), eye.west()}) {
            if (current != null && current.world() == world && current.pos().equals(pos) && world.getBlockState(pos).isOf(Blocks.LIGHT)) {
                return; // still there (a block placed into it replaces it: look again)
            }
            BlockState light = lightFor(world.getBlockState(pos));
            if (light != null) {
                removeLight(player.getUuid());
                world.setBlockState(pos, light, Block.NOTIFY_LISTENERS);
                LIGHTS.put(player.getUuid(), new Light(world, pos));
                return;
            }
        }
        removeLight(player.getUuid());
    }

    // The light block that can go here: in air, or waterlogged in still water (it's put back to water after); null anywhere else.
    private static BlockState lightFor(BlockState state) {
        if (state.isAir()) {
            return LIGHT;
        }
        return state.isOf(Blocks.WATER) && state.getFluidState().isStill() ? LIGHT.with(LightBlock.WATERLOGGED, true) : null;
    }

    private static void removeLight(UUID player) {
        Light light = LIGHTS.remove(player);
        if (light != null) {
            clear(light);
        }
    }

    private static void clear(Light light) {
        BlockState state = light.world().getBlockState(light.pos());
        if (state.isOf(Blocks.LIGHT)) {
            light.world().setBlockState(light.pos(), state.get(LightBlock.WATERLOGGED) ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
    }
}
