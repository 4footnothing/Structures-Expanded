package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

// Client -> server: "I clicked this orb" (checked against what the player sees; the server re-checks the distance).
public record CoppercaOrbHitPayload(int entityId) implements CustomPayload {

    public static final CustomPayload.Id<CoppercaOrbHitPayload> ID = new CustomPayload.Id<>(Identifier.of("structuresexpanded", "copperca_orb_hit"));

    public static final PacketCodec<RegistryByteBuf, CoppercaOrbHitPayload> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, CoppercaOrbHitPayload::entityId, CoppercaOrbHitPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
