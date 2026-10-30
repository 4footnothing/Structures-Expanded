package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

// Server -> client: shake this player's screen for a while (client/render/CameraShake). strength = degrees.
public record CoppercaShakePayload(int ticks, float strength) implements CustomPayload {

    public static final CustomPayload.Id<CoppercaShakePayload> ID = new CustomPayload.Id<>(Identifier.of("structuresexpanded", "copperca_shake"));

    public static final PacketCodec<RegistryByteBuf, CoppercaShakePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, CoppercaShakePayload::ticks,
            PacketCodecs.FLOAT, CoppercaShakePayload::strength,
            CoppercaShakePayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
