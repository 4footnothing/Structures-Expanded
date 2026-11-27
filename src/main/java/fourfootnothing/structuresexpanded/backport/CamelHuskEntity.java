package fourfootnothing.structuresexpanded.backport;

import net.minecraft.block.BlockState;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.CamelEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

// Vanilla 1.21.11's camel husk: a camel that despawns (until a player interacts with it), eats rabbit feet (heals, no love), never breeds,
// isn't leashable or panicking while a mob rides it (FleeTaskMixin), follows rabbit feet (TemptationsSensorMixin) and has its own
// sounds (dash / sit / stand: CamelEntityMixin).
public class CamelHuskEntity extends CamelEntity {

    public CamelHuskEntity(EntityType<? extends CamelEntity> type, World world) {
        super(type, world);
    }

    public boolean isMobControlled() {
        return getFirstPassenger() instanceof MobEntity;
    }

    // The camel's own sound, or the husk's for it (CamelEntityMixin).
    public static SoundEvent sound(CamelEntity camel, SoundEvent sound) {
        if (!(camel instanceof CamelHuskEntity)) {
            return sound;
        }
        return sound == SoundEvents.ENTITY_CAMEL_DASH ? BackportSounds.CAMEL_HUSK_DASH : sound == SoundEvents.ENTITY_CAMEL_DASH_READY ? BackportSounds.CAMEL_HUSK_DASH_READY
                : sound == SoundEvents.ENTITY_CAMEL_SIT ? BackportSounds.CAMEL_HUSK_SIT : sound == SoundEvents.ENTITY_CAMEL_STAND ? BackportSounds.CAMEL_HUSK_STAND : sound;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return true;
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        setPersistent();
        return super.interactMob(player, hand);
    }

    @Override
    public boolean canBeLeashed() {
        return !isMobControlled();
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack.isIn(Backports.CAMEL_HUSK_FOOD);
    }

    @Override
    public boolean canEat() {
        return false; // never falls in love
    }

    @Override
    public boolean canBreedWith(AnimalEntity other) {
        return false;
    }

    @Override
    public @Nullable CamelEntity createChild(ServerWorld world, PassiveEntity entity) {
        return null;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return BackportSounds.CAMEL_HUSK_AMBIENT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return BackportSounds.CAMEL_HUSK_DEATH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return BackportSounds.CAMEL_HUSK_HURT;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(state.isIn(BlockTags.CAMEL_SAND_STEP_SOUND_BLOCKS) ? BackportSounds.CAMEL_HUSK_STEP_SAND : BackportSounds.CAMEL_HUSK_STEP, 0.4F, 1.0F);
    }

    @Override
    protected SoundEvent getEatSound() {
        return BackportSounds.CAMEL_HUSK_EAT;
    }

    @Override
    protected RegistryEntry<SoundEvent> getEquipSound(EquipmentSlot slot, ItemStack stack, EquippableComponent equippable) {
        return slot == EquipmentSlot.SADDLE ? BackportSounds.CAMEL_HUSK_SADDLE : super.getEquipSound(slot, stack, equippable);
    }
}
