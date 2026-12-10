package fourfootnothing.structuresexpanded.boss.illusioner;

import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaMusicPayload;
import net.minecraft.entity.mob.IllusionerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.Box;

// Tears (the music disc) plays inside an ice spire whose Illusioner is dead, like the Copper Temple's music once Copperca is (CoppercaMusic).
// A living one counts anywhere over its arena (it fights out past the spire's walls), and its fight music always wins.
public final class IllusionerTears {

    private IllusionerTears() {
    }

    public static int musicFor(ServerPlayerEntity player) {
        BlockBox spire = BossArenas.structureBox(player.getWorld(), player.getBlockPos(), IllusionerBoss.SPIRE);
        if (spire == null || !spire.contains(player.getBlockPos())) {
            return CoppercaMusicPayload.OFF;
        }
        if (IllusionerBoss.musicFor(player) != CoppercaMusicPayload.NONE) {
            return CoppercaMusicPayload.OFF;
        }
        Box arena = Box.from(spire).expand(IllusionerBoss.RADIUS + 4, 0, IllusionerBoss.RADIUS + 4);
        boolean alive = !player.getWorld().getEntitiesByClass(IllusionerEntity.class, arena, IllusionerBoss::isIllusioner).isEmpty();
        return alive ? CoppercaMusicPayload.OFF : CoppercaMusicPayload.ON;
    }
}
