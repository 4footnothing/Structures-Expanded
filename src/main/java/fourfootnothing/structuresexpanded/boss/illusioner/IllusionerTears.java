package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import net.minecraft.entity.mob.IllusionerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.Box;

// Tears (the music disc) plays inside an ice spire whose Illusioner is dead, like the Copper Temple's music once Copperca is (CoppercaMusic).
public final class IllusionerTears {

    private IllusionerTears() {
    }

    public static int musicFor(ServerPlayerEntity player) {
        BlockBox spire = BossArenas.structureBox(player.getWorld(), player.getBlockPos(), IllusionerBoss.SPIRE);
        if (spire == null || !spire.contains(player.getBlockPos())) {
            return CoppercaMusicPayload.OFF;
        }
        boolean alive = !player.getWorld().getEntitiesByClass(IllusionerEntity.class, Box.from(spire), IllusionerBoss::isIllusioner).isEmpty();
        return alive ? CoppercaMusicPayload.OFF : CoppercaMusicPayload.ON;
    }
}
