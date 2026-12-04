package fourfootnothing.structuresexpanded.boss.illagercamp;

import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossArenas;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.illagossa.IllagossaCrew;
import fourfootnothing.structuresexpanded.scout.RevengeRaids;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Set;

// Own The Blade, Own The Army: Alexnoseder's army (his camps' illagers, his scout parties and revenge raids, the illager airship's crew) won't
// go after a player carrying The Blade of Alexnoseder (MobEntityMixin), unless that player hit it, or one of them stands in a camp or airship
// whose boss still lives. Bosses, the Illusioner's side and vanilla illagers attack as usual.
public final class AlexnosederBlade {

    public static final String ARMY_TAG = "alexnoseder_army"; // a camp's illagers (StructureEntityFixes)
    private static final List<String> ARMY = List.of(ARMY_TAG, ScoutParties.ALEXNOSEDER_TAG, RevengeRaids.ALEXNOSEDER_FACTION, IllagossaCrew.CREW_TAG);
    private static final Identifier BLADE = Structuresexpanded.id("alexnoseder_sword"); // its item model (StructureBossDrops)

    private AlexnosederBlade() {
    }

    public static boolean spares(MobEntity mob, LivingEntity target) {
        if (!(target instanceof PlayerEntity player) || mob.getWorld().isClient() || mob.getAttacker() == player) {
            return false;
        }
        Set<String> tags = mob.getCommandTags();
        return ARMY.stream().anyMatch(tags::contains) && !StructureBosses.isAnyBoss(mob)
                && !BossArenas.isProtected(mob.getWorld(), mob.getBlockPos()) && !BossArenas.isProtected(mob.getWorld(), player.getBlockPos())
                && player.getInventory().contains(stack -> BLADE.equals(stack.get(DataComponentTypes.ITEM_MODEL)));
    }
}
