package fourfootnothing.structuresexpanded.boss.withered;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Black and grey spirals: the Withered's entrance, his return after a vanish, and (phase 3) traps that open near his target for 5s.
// Stepping in one holds a player in place for 5s (no walking or jumping; transient modifiers, so nothing sticks after a restart).
// Open traps are kept in his saved fight (WitheredBoss.Fight); a held player is let go when they leave the game.
class WitheredSpiral {

    static final DustParticleEffect BLACK = CoppercaDisplays.dust(0x101010, 1.4F), GREY = CoppercaDisplays.dust(0x7A7A7A, 1.1F);
    private static final int TRAPS = 2, TRAP_TICKS = 100, HOLD_TICKS = 100, POINTS = 16;
    private static final double TRAP_RADIUS = 1.1;
    private static final Identifier HOLD_ID = Structuresexpanded.id("withered_trap");
    private static final List<RegistryEntry<EntityAttribute>> HELD_ATTRIBUTES = List.of(EntityAttributes.MOVEMENT_SPEED, EntityAttributes.JUMP_STRENGTH);

    static final class Trap {
        static final Codec<Trap> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("centre").forGetter(trap -> trap.centre),
                Codec.INT.fieldOf("age").forGetter(trap -> trap.age)
        ).apply(instance, (centre, age) -> {
            Trap trap = new Trap(centre);
            trap.age = age;
            return trap;
        }));

        final Vec3d centre;
        int age;

        Trap(Vec3d centre) {
            this.centre = centre;
        }
    }

    private static final Map<UUID, Integer> HELD = new HashMap<>(); // player -> ticks left

    static void clear() {
        HELD.clear();
    }

    // One frame: a black and a grey arm winding up 'height' blocks and narrowing, turning with age.
    static void draw(ServerWorld world, Vec3d centre, int age, double radius, double height) {
        if (age % 2 != 0) {
            return;
        }
        for (int arm = 0; arm < 2; arm++) {
            for (int i = 0; i < POINTS; i++) {
                double t = i / (double) POINTS, angle = age * 0.3 + arm * Math.PI + t * 4 * Math.PI, r = radius * (1 - 0.6 * t);
                CoppercaDisplays.particle(world, arm == 0 ? BLACK : GREY, centre.x + Math.cos(angle) * r, centre.y + t * height, centre.z + Math.sin(angle) * r);
            }
        }
        CoppercaDisplays.particle(world, ParticleTypes.SMOKE, centre.x, centre.y + 0.1, centre.z, 2, radius * 0.4, 0.05, radius * 0.4, 0.01);
    }

    // A puff of black smoke (vanishing, a skeleton summoned).
    static void burst(ServerWorld world, Vec3d pos) {
        CoppercaDisplays.particle(world, ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.2, pos.z, 40, 0.4, 0.8, 0.4, 0.03);
        CoppercaDisplays.particle(world, BLACK, pos.x, pos.y + 1.2, pos.z, 40, 0.5, 0.9, 0.5, 0);
    }

    static void openTraps(ServerWorld world, ServerPlayerEntity target, WitheredBoss.Fight fight) {
        for (int i = 0; i < TRAPS; i++) {
            Vec3d spot = WitheredSummoning.spotNear(world, target.getPos(), 2, 5);
            if (spot != null) {
                fight.traps.add(new Trap(spot));
                CoppercaDisplays.playSound(world, spot, "block.sculk_shrieker.shriek", 0.6F, 0.5F);
            }
        }
    }

    // His open traps, with his fight (they wait while it is paused).
    static void tickTraps(ServerWorld world, WitheredBoss.Fight fight) {
        fight.traps.removeIf(trap -> {
            draw(world, trap.centre, trap.age, TRAP_RADIUS, 1.2);
            for (ServerPlayerEntity player : world.getPlayers(player -> CoppercaDisplays.isFighter(player) && !HELD.containsKey(player.getUuid())
                    && player.getPos().subtract(trap.centre).horizontalLength() <= TRAP_RADIUS && Math.abs(player.getY() - trap.centre.y) < 1.5)) {
                hold(player, true);
                HELD.put(player.getUuid(), HOLD_TICKS);
                CoppercaDisplays.playSound(world, player.getPos(), "entity.wither_skeleton.hurt", 1F, 0.5F);
            }
            return ++trap.age >= TRAP_TICKS;
        });
    }

    static void tickWorld(ServerWorld world) {
        HELD.entrySet().removeIf(entry -> {
            ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(entry.getKey());
            if (player == null) {
                return true;
            }
            if (player.getWorld() != world) {
                return false;
            }
            draw(world, player.getPos(), entry.getValue(), 0.8, 2.2);
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() > 0 && player.isAlive()) {
                return false;
            }
            hold(player, false);
            return true;
        });
    }

    private static void hold(ServerPlayerEntity player, boolean held) {
        for (RegistryEntry<EntityAttribute> attribute : HELD_ATTRIBUTES) {
            EntityAttributeInstance instance = player.getAttributeInstance(attribute);
            if (instance != null) {
                instance.removeModifier(HOLD_ID);
                if (held) {
                    instance.addTemporaryModifier(new EntityAttributeModifier(HOLD_ID, -1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
        }
    }
}
