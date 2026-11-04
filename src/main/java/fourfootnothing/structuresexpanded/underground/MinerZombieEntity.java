package fourfootnothing.structuresexpanded.underground;

import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// The miner zombie (MinerZombies): a zombie that's always an adult, gets its pickaxe and torch on spawn and doesn't turn into a drowned.
public class MinerZombieEntity extends ZombieEntity {

    public MinerZombieEntity(EntityType<? extends ZombieEntity> type, World world) {
        super(type, world);
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, @Nullable EntityData data) {
        EntityData result = super.initialize(world, difficulty, reason, new ZombieData(false, false)); // never a baby or a jockey
        MinerZombies.equip(this);
        return result;
    }

    @Override
    protected boolean canConvertInWater() {
        return false;
    }
}
