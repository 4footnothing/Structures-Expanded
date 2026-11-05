package fourfootnothing.structuresexpanded.underground;

import fourfootnothing.structuresexpanded.mixin.entity.TntEntityAccessor;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// The TNT miner zombie (TntMiners): flint and steel (right hand), TNT (left hand) and a TNT block on its back. Throws primed TNT at its
// target from 5 blocks or closer; lit from behind (TntMiners), the back TNT goes off after FUSE ticks and kills it.
public class TntMinerZombieEntity extends ZombieEntity {

    private static final TrackedData<Boolean> LIT = DataTracker.registerData(TntMinerZombieEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final double RANGE = 5.0;
    private static final DustParticleEffect TRAIL = new DustParticleEffect(0xFF0000, 0.5F); // redstone dust, half size
    private static final int COOLDOWN = 80, THROWN_FUSE = 40, FLIGHT = 12, FUSE = 30;
    static final float POWER = 2.0F; // half a TNT's 4
    private int cooldown = 20;
    private int fuse = -1;
    @Nullable
    private LivingEntity igniter;

    public TntMinerZombieEntity(EntityType<? extends ZombieEntity> type, World world) {
        super(type, world);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(LIT, false);
    }

    @Override
    public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, @Nullable EntityData data) {
        EntityData result = super.initialize(world, difficulty, reason, new ZombieData(false, false)); // never a baby or a jockey
        equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.FLINT_AND_STEEL));
        equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TNT));
        setEquipmentDropChance(EquipmentSlot.MAINHAND, 0.0F);
        setEquipmentDropChance(EquipmentSlot.OFFHAND, 0.0F);
        setCanPickUpLoot(false);
        return result;
    }

    @Override
    protected boolean canConvertInWater() {
        return false;
    }

    public boolean isLit() {
        return dataTracker.get(LIT);
    }

    void ignite(@Nullable LivingEntity by) {
        if (!isLit()) {
            dataTracker.set(LIT, true);
            igniter = by;
            fuse = FUSE;
            addCommandTag(TntMiners.LIT_TAG); // Payback
            getWorld().playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.HOSTILE, 1.0F, 1.0F);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient && age % 3 == 0 && isOnGround() && (getX() - lastX) * (getX() - lastX) + (getZ() - lastZ) * (getZ() - lastZ) > 1.0E-4) {
            getWorld().addParticleClient(TRAIL, getX() + (random.nextDouble() - 0.5) * 0.4, getY() + 0.05, getZ() + (random.nextDouble() - 0.5) * 0.4, 0.0, 0.0, 0.0); // walking trail
        }
        if (fuse >= 0 && isAlive() && getWorld() instanceof ServerWorld world && --fuse < 0) {
            TntMiners.blowUp(world, this, igniter);
        }
    }

    @Override
    protected void mobTick(ServerWorld world) {
        super.mobTick(world);
        LivingEntity target = getTarget();
        if (cooldown > 0) {
            cooldown--;
        } else if (target != null && target.isAlive() && squaredDistanceTo(target) <= RANGE * RANGE && canSee(target)) {
            throwTnt(world, target);
            cooldown = COOLDOWN;
        }
    }

    // Primed TNT lobbed to land at the target in about FLIGHT ticks (TNT falls 0.04 a tick, loses 2% speed a tick).
    private void throwTnt(ServerWorld world, LivingEntity target) {
        TntEntity tnt = new TntEntity(world, getX(), getEyeY() - 0.3, getZ(), this);
        Vec3d to = target.getPos().subtract(tnt.getPos());
        tnt.setVelocity(to.x / FLIGHT * 1.1, to.y / FLIGHT + 0.02 * FLIGHT, to.z / FLIGHT * 1.1);
        tnt.setFuse(THROWN_FUSE);
        ((TntEntityAccessor) tnt).structuresexpanded$setExplosionPower(POWER);
        world.spawnEntity(tnt);
        swingHand(Hand.OFF_HAND);
        world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.HOSTILE, 1.0F, 1.2F);
    }
}
