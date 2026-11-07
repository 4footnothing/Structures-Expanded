package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

// Shooting Alexnoseder never works: a totem of undying pops up between him and the projectile and it bounces off
// (deflection in EntityMixin). One totem per boss, moved to each new hit. Players wearing Deflection get the same totem.
public class AlexnosederTotemShield {

    public static final String TAG = "alexnoseder_totem_shield";
    private static final float SIZE = 0.9F;
    private static final int LIFE = 14;   // ticks the totem stays up after the last block
    private static final int SHRINK = 4;
    private static final double GAP = 0.45; // in front of his hitbox

    private static final class Shield {
        final ServerWorld world;
        final UUID display;
        int age;

        Shield(ServerWorld world, UUID display) {
            this.world = world;
            this.display = display;
        }
    }

    private static final Map<UUID, Shield> SHIELDS = new HashMap<>();

    public static void clear() {
        SHIELDS.clear(); // displays are swept as orphans
    }

    public static void block(ServerWorld world, Entity alex, ProjectileEntity projectile) {
        block(world, alex, projectile.getPos(), projectile.getVelocity());
    }

    // Also for things that aren't projectile entities (the Illusioner's icicles): where it met them and how it was moving.
    public static void block(ServerWorld world, Entity alex, Vec3d at, Vec3d velocity) {
        Vec3d centre = alex.getBoundingBox().getCenter();
        Vec3d towards = at.subtract(centre).multiply(1, 0, 1);
        if (towards.lengthSquared() < 1.0E-4) {
            towards = velocity.multiply(-1, 0, -1);
        }
        towards = towards.lengthSquared() < 1.0E-4 ? new Vec3d(0, 0, 1) : towards.normalize();
        double y = MathHelper.clamp(at.y, alex.getY() + 0.4, alex.getBoundingBox().maxY - 0.3);
        Vec3d pos = new Vec3d(centre.x, y, centre.z).add(towards.multiply(alex.getWidth() / 2 + GAP));

        Shield shield = SHIELDS.get(alex.getUuid());
        if (shield == null || shield.world != world || world.getEntity(shield.display) == null) {
            shield = new Shield(world, CoppercaDisplays.summonItem(world, pos, new ItemStack(Items.TOTEM_OF_UNDYING), TAG, scale(0.1F), 1));
            SHIELDS.put(alex.getUuid(), shield);
            if (alex instanceof PlayerEntity && world.getEntity(shield.display) instanceof DisplayEntity display) {
                display.setCustomName(Text.literal(alex.getUuidAsString())); // (hidden name) lets the wearer's client skip it in first person
            }
        } else {
            CoppercaDisplays.move(world, shield.display, pos);
        }
        shield.age = 0;
        if (world.getEntity(shield.display) instanceof DisplayEntity display) {
            display.setYaw((float) (MathHelper.atan2(-towards.x, towards.z) * MathHelper.DEGREES_PER_RADIAN)); // faces the shooter
        }
        CoppercaDisplays.animate(world, shield.display, scale(SIZE), 3); // pops up
        CoppercaDisplays.particle(world, ParticleTypes.TOTEM_OF_UNDYING, pos.x, pos.y, pos.z, 14, 0.15, 0.25, 0.15, 0.25);
        CoppercaDisplays.playSound(world, pos, "minecraft:item.shield.block", 1.0F, 1.2F);
        CoppercaDisplays.playSound(world, pos, "minecraft:block.amethyst_block.chime", 1.0F, 1.6F);
    }

    // Every tick: shrink and remove totems that haven't blocked anything for a while.
    public static void tick(ServerWorld world) {
        Iterator<Shield> it = SHIELDS.values().iterator();
        while (it.hasNext()) {
            Shield shield = it.next();
            if (shield.world != world) {
                continue;
            }
            shield.age++;
            if (shield.age == LIFE - SHRINK) {
                CoppercaDisplays.animate(world, shield.display, scale(0.05F), SHRINK);
            } else if (shield.age >= LIFE) {
                CoppercaDisplays.discard(world, shield.display);
                it.remove();
            }
        }
    }

    private static AffineTransformation scale(float size) {
        return CoppercaDisplays.transform(new float[] {size, size, size}, new float[] {0, 0, 0}, 0);
    }
}
