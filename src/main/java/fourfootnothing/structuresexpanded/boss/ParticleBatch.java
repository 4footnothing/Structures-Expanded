package fourfootnothing.structuresexpanded.boss;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

// A tick of boss fight particles for one player in one payload (CoppercaDisplays.flush): grouped by effect, each particle a few floats off its
// group's anchor instead of a whole ParticleS2CPacket (about a quarter of the bytes). The client spawns them as vanilla's packet handler would
// (client/BossParticles). Entry layout in a group's floats: dx, dy, dz (from the anchor), spread x, y, z, speed, count.
public record ParticleBatch(List<Group> groups) implements CustomPayload {

    public static final int STRIDE = 8;
    public static final CustomPayload.Id<ParticleBatch> ID = new CustomPayload.Id<>(Identifier.of("structuresexpanded", "particles"));
    public static final PacketCodec<RegistryByteBuf, ParticleBatch> CODEC = CustomPayload.codecOf(ParticleBatch::write, ParticleBatch::read);
    private static final int SPREAD = 1, SPEED = 2, COUNT = 4; // entry flags: which optional fields follow (spread 0, speed 0 and count 1 are left out)

    public record Group(ParticleEffect effect, boolean force, double x, double y, double z, float[] entries) {
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    private void write(RegistryByteBuf buf) {
        buf.writeVarInt(groups.size());
        for (Group group : groups) {
            ParticleTypes.PACKET_CODEC.encode(buf, group.effect());
            buf.writeBoolean(group.force());
            buf.writeDouble(group.x());
            buf.writeDouble(group.y());
            buf.writeDouble(group.z());
            float[] e = group.entries();
            buf.writeVarInt(e.length / STRIDE);
            for (int i = 0; i < e.length; i += STRIDE) {
                boolean spread = e[i + 3] != 0 || e[i + 4] != 0 || e[i + 5] != 0;
                buf.writeByte((spread ? SPREAD : 0) | (e[i + 6] != 0 ? SPEED : 0) | (e[i + 7] != 1 ? COUNT : 0));
                buf.writeFloat(e[i]);
                buf.writeFloat(e[i + 1]);
                buf.writeFloat(e[i + 2]);
                if (spread) {
                    buf.writeFloat(e[i + 3]);
                    buf.writeFloat(e[i + 4]);
                    buf.writeFloat(e[i + 5]);
                }
                if (e[i + 6] != 0) {
                    buf.writeFloat(e[i + 6]);
                }
                if (e[i + 7] != 1) {
                    buf.writeVarInt((int) e[i + 7]);
                }
            }
        }
    }

    private static ParticleBatch read(RegistryByteBuf buf) {
        int size = buf.readVarInt();
        List<Group> groups = new ArrayList<>(Math.min(size, 1024));
        for (int g = 0; g < size; g++) {
            ParticleEffect effect = ParticleTypes.PACKET_CODEC.decode(buf);
            boolean force = buf.readBoolean();
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
            int count = buf.readVarInt();
            float[] e = new float[Math.multiplyExact(count, STRIDE)];
            for (int i = 0; i < e.length; i += STRIDE) {
                int flags = buf.readByte();
                e[i] = buf.readFloat();
                e[i + 1] = buf.readFloat();
                e[i + 2] = buf.readFloat();
                if ((flags & SPREAD) != 0) {
                    e[i + 3] = buf.readFloat();
                    e[i + 4] = buf.readFloat();
                    e[i + 5] = buf.readFloat();
                }
                e[i + 6] = (flags & SPEED) != 0 ? buf.readFloat() : 0;
                e[i + 7] = (flags & COUNT) != 0 ? buf.readVarInt() : 1;
            }
            groups.add(new Group(effect, force, x, y, z, e));
        }
        return new ParticleBatch(groups);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
