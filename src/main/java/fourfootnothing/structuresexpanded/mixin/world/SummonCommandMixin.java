package fourfootnothing.structuresexpanded.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fourfootnothing.structuresexpanded.boss.BossSummons;
import net.minecraft.entity.Entity;
import net.minecraft.server.command.SummonCommand;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SummonCommand.class)
public abstract class SummonCommandMixin {

    // Structure-bound bosses only come out inside their own cleared structure (BossSummons).
    @WrapOperation(method = "summon", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;spawnNewEntityAndPassengers(Lnet/minecraft/entity/Entity;)Z"))
    private static boolean structuresexpanded$structureBosses(ServerWorld world, Entity entity, Operation<Boolean> original) throws CommandSyntaxException {
        BossSummons.prepare(world, entity);
        return original.call(world, entity);
    }
}
