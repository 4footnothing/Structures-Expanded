package fourfootnothing.structuresexpanded.client;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.ParticleBatch;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.random.Random;

// Boss fight particles (ParticleBatch) spawned as vanilla's ParticleS2CPacket handler would: count 0 = one particle moving along spread * speed,
// else count particles at gaussian spread with gaussian speeds; vanilla's Particles setting applies as usual (addParticleClient).
// Video Settings > Boss Fight Particles (100% by default) keeps only that share of them, for slower PCs; kept in ClientConfig.
public final class BossParticles {

    private static final String KEY = "bossParticles";
    private static final Random RANDOM = Random.create();
    public static final SimpleOption<Integer> OPTION = new SimpleOption<>("options.structuresexpanded.boss_particles",
            SimpleOption.constantTooltip(Text.translatable("options.structuresexpanded.boss_particles.tooltip")),
            (text, value) -> GameOptions.getGenericValueText(text, Text.literal(value * 25 + "%")),
            new SimpleOption.ValidatingIntSliderCallbacks(1, 4, false), ClientConfig.read(KEY, 4, 1, 4), value -> ClientConfig.write(KEY, value));
    private static boolean warned;

    private BossParticles() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ParticleBatch.ID, (payload, context) -> context.client().execute(() -> {
            if (context.client().world != null) {
                spawn(context.client().world, payload);
            }
        }));
    }

    private static void spawn(ClientWorld world, ParticleBatch batch) {
        double share = OPTION.getValue() / 4.0;
        for (ParticleBatch.Group group : batch.groups()) {
            float[] e = group.entries();
            for (int i = 0; i < e.length; i += ParticleBatch.STRIDE) {
                double x = group.x() + e[i], y = group.y() + e[i + 1], z = group.z() + e[i + 2];
                float spreadX = e[i + 3], spreadY = e[i + 4], spreadZ = e[i + 5], speed = e[i + 6];
                int count = (int) e[i + 7];
                int shown = share >= 1 ? count : thin(Math.max(1, count), share);
                if (count == 0 && shown > 0) {
                    add(world, group, x, y, z, speed * spreadX, speed * spreadY, speed * spreadZ);
                }
                for (int n = 0; count > 0 && n < shown; n++) {
                    double ox = RANDOM.nextGaussian() * spreadX, oy = RANDOM.nextGaussian() * spreadY, oz = RANDOM.nextGaussian() * spreadZ;
                    add(world, group, x + ox, y + oy, z + oz, RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed);
                }
            }
        }
    }

    // share of count, the fraction rounded up or down at random (so single particles thin out evenly)
    private static int thin(int count, double share) {
        double wanted = count * share;
        int shown = (int) wanted;
        return RANDOM.nextDouble() < wanted - shown ? shown + 1 : shown;
    }

    private static void add(ClientWorld world, ParticleBatch.Group group, double x, double y, double z, double vx, double vy, double vz) {
        try {
            world.addParticleClient(group.effect(), group.force(), false, x, y, z, vx, vy, vz);
        } catch (Throwable e) {
            if (!warned) {
                warned = true;
                Structuresexpanded.LOGGER.warn("Could not spawn particle effect {}", group.effect(), e);
            }
        }
    }
}
