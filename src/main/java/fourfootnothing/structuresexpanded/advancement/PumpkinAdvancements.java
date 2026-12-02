package fourfootnothing.structuresexpanded.advancement;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;

import java.time.LocalDate;
import java.time.Month;

// Halloween Prep (pumpkins carved with shears, PumpkinBlockMixin) and Halloween! (a carved pumpkin placed on 31 October, the day vanilla
// puts pumpkins on mobs' heads; BlockItemMixin).
public final class PumpkinAdvancements {

    private PumpkinAdvancements() {
    }

    public static void carved(ServerPlayerEntity player) {
        player.increaseStat(ProgressAdvancements.PUMPKINS_CARVED, 1);
    }

    public static void placed(ServerPlayerEntity player, Block block) {
        LocalDate today = LocalDate.now();
        if (block == Blocks.CARVED_PUMPKIN && today.getMonth() == Month.OCTOBER && today.getDayOfMonth() == 31) {
            ProgressAdvancements.grant(player, "collection/halloween", "placed");
        }
    }
}
