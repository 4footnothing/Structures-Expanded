package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

// Server -> client: which music this player should hear. Copperca boss + temple: OFF (fade out), SILENT (play at 0) or ON.
// structure: a structure boss tune (StructureBossTunes), NONE to fade out. pig: Pigstep for the nether cage fight, tears: Tears in a cleared ice spire (OFF / SILENT / ON).
public record CoppercaMusicPayload(int boss, int temple, int structure, int pig, int tears) implements CustomPayload {

    public static final int OFF = 0;
    public static final int SILENT = 1;
    public static final int ON = 2;

    public static final int NONE = 0, CAMP_1 = 1, CAMP_2 = 2, CAMP_3 = 3, CAMP_VICTORY = 4, GOLEM_1 = 5, GOLEM_2 = 6, GOLEM_VICTORY = 7,
            PUPIL_1 = 8, PUPIL_2 = 9, PUPIL_3 = 10, ILLAGOSSA_1 = 11, ILLAGOSSA_2 = 12, ILLAGOSSA_3 = 13, ILLAGOSSA_4 = 14,
            ILLUSIONER_1 = 15, ILLUSIONER_2 = 16, ILLUSIONER_3 = 17, ILLUSIONER_4 = 18, ILLUSIONER_5 = 19; // ILLUSIONER_1 + phase - 1; past ILLUSIONER_5 (the last track): + the hands broken in phase 5

    public static final CustomPayload.Id<CoppercaMusicPayload> ID = new CustomPayload.Id<>(Identifier.of("structuresexpanded", "copperca_music"));

    public static final PacketCodec<RegistryByteBuf, CoppercaMusicPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, CoppercaMusicPayload::boss,
            PacketCodecs.VAR_INT, CoppercaMusicPayload::temple,
            PacketCodecs.VAR_INT, CoppercaMusicPayload::structure,
            PacketCodecs.VAR_INT, CoppercaMusicPayload::pig,
            PacketCodecs.VAR_INT, CoppercaMusicPayload::tears,
            CoppercaMusicPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
