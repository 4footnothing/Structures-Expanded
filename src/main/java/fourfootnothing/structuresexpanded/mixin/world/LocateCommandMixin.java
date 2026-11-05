package fourfootnothing.structuresexpanded.mixin.world;

import fourfootnothing.structuresexpanded.world.LushCaveTops;
import net.minecraft.command.argument.RegistryEntryPredicateArgumentType;
import net.minecraft.server.command.LocateCommand;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocateCommand.class)
public class LocateCommandMixin {

    // Vanilla works the distance out in ints: past about 46,000 blocks the square overflows and /locate says 0 blocks away.
    @Inject(method = "getDistance", at = @At("HEAD"), cancellable = true)
    private static void structuresexpanded$farDistance(int x1, int y1, int x2, int y2, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue((float) Math.hypot((double) x2 - x1, (double) y2 - y1));
    }

    // structuresexpanded:lush_tops never generates: its own search instead of vanilla's biome scan.
    @Inject(method = "executeLocateBiome", at = @At("HEAD"), cancellable = true)
    private static void structuresexpanded$lushTops(ServerCommandSource source, RegistryEntryPredicateArgumentType.EntryPredicate<Biome> predicate,
                                                    CallbackInfoReturnable<Integer> cir) {
        if (predicate.getEntry().left().filter(entry -> entry.matchesKey(LushCaveTops.BIOME)).isPresent()) {
            cir.setReturnValue(LushCaveTops.locate(source));
        }
    }
}
