package fourfootnothing.structuresexpanded.boss.illusioner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.boss.SavedList;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// A player's projectile coming at the Illusioner (or one of its phase 5 copies) is caught: an ice cube grows round it, slams it
// into the arena floor and shatters there. Arrows and tridents that could be picked up drop out of the ice. Saved with the world (a catch
// read back drops its item at once).
final class IllusionerWard {

    private static final double REACH = 4.5;
    private static final int GROW = 4, DROP = 4; // ticks
    private static final float SIZE = 1.1F;
    private static final BlockState ICE = Blocks.ICE.getDefaultState();
    private static final BlockStateParticleEffect BITS = new BlockStateParticleEffect(ParticleTypes.BLOCK, ICE);

    private static final class Catch {
        static final Codec<Catch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.INT_STREAM_CODEC.fieldOf("owner").forGetter(c -> c.owner),
                Vec3d.CODEC.fieldOf("floor").forGetter(c -> c.floor),
                ItemStack.OPTIONAL_CODEC.fieldOf("item").forGetter(c -> c.item)
        ).apply(instance, (owner, floor, item) -> new Catch(owner, null, floor, item)));

        final UUID owner;
        final UUID cube; // null: read from a save
        final Vec3d floor;
        final ItemStack item; // what was caught, if it can be picked up
        int age;

        Catch(UUID owner, UUID cube, Vec3d floor, ItemStack item) {
            this.owner = owner;
            this.cube = cube;
            this.floor = floor;
            this.item = item;
        }
    }

    private static final SavedList<Catch> CATCHES = new SavedList<>("illusioner_catches", Catch.CODEC);

    static void register() { // loads the saved list's type at startup
    }

    // Every tick of a fight: projectiles near it or its copies.
    static void guard(ServerWorld world, IllusionerBoss.Fight fight, MobEntity boss) {
        List<Entity> guarded = new ArrayList<>(List.of(boss));
        if (fight.arms != null) {
            guarded.addAll(IllusionerClones.copies(world, fight.arms.clones));
        }
        for (Entity entity : guarded) {
            for (ProjectileEntity projectile : world.getEntitiesByClass(ProjectileEntity.class, entity.getBoundingBox().expand(REACH),
                    projectile -> projectile.isAlive() && projectile.getOwner() instanceof PlayerEntity)) {
                catchIt(world, fight, projectile);
            }
        }
    }

    private static void catchIt(ServerWorld world, IllusionerBoss.Fight fight, ProjectileEntity projectile) {
        Vec3d at = projectile.getPos();
        ItemStack item = projectile instanceof PersistentProjectileEntity persistent && persistent.pickupType == PersistentProjectileEntity.PickupPermission.ALLOWED
                ? persistent.getItemStack() : ItemStack.EMPTY;
        projectile.discard();
        UUID cube = CoppercaDisplays.summonBlock(world, at, ICE, IllusionerBoss.FX_TAG, transform(0.1F), 1);
        CoppercaDisplays.animate(world, cube, transform(SIZE), GROW);
        CATCHES.of(world).add(new Catch(fight.id, cube, fight.arena.surface(at.x, at.z), item));
        CoppercaDisplays.playSound(world, at, "minecraft:block.glass.place", 1.5F, 0.6F);
        CoppercaDisplays.particle(world, ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.05);
    }

    static void tick(ServerWorld world) {
        CATCHES.of(world).removeIf(c -> {
            int age = c.cube == null ? GROW + DROP : ++c.age; // read from a save: it shatters now
            if (age == GROW) { // slammed down
                if (world.getEntity(c.cube) instanceof net.minecraft.entity.decoration.DisplayEntity display) {
                    display.setTeleportDuration(DROP);
                }
                CoppercaDisplays.move(world, c.cube, c.floor.add(0, SIZE / 2, 0));
            }
            if (age >= GROW + DROP) {
                CoppercaDisplays.discard(world, c.cube);
                if (!c.item.isEmpty()) {
                    world.spawnEntity(new ItemEntity(world, c.floor.x, c.floor.y + 0.3, c.floor.z, c.item));
                }
                CoppercaDisplays.particle(world, BITS, c.floor.x, c.floor.y + 0.4, c.floor.z, 30, 0.4, 0.3, 0.4, 0.2);
                CoppercaDisplays.playSound(world, c.floor, "minecraft:block.glass.break", 1.5F, 0.8F);
                CoppercaDisplays.playSound(world, c.floor, "minecraft:item.mace.smash_ground", 1F, 1.2F);
                return true;
            }
            return false;
        });
    }

    private static net.minecraft.util.math.AffineTransformation transform(float size) {
        return CoppercaDisplays.transform(new float[] {size, size, size}, new float[] {-size / 2, -size / 2, -size / 2}, 0);
    }

    static void clear(ServerWorld world, UUID owner) {
        CATCHES.of(world).removeIf(c -> {
            if (c.owner.equals(owner)) {
                CoppercaDisplays.discard(world, c.cube);
                if (!c.item.isEmpty()) {
                    world.spawnEntity(new ItemEntity(world, c.floor.x, c.floor.y + 0.3, c.floor.z, c.item));
                }
                return true;
            }
            return false;
        });
    }
}
