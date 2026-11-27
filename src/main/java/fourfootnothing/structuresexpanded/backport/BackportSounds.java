package fourfootnothing.structuresexpanded.backport;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

// The parched's and camel husk's sound events (vanilla 1.21.11 ids; assets/minecraft/sounds.json + sounds/mob/{parched,camel_husk}).
public final class BackportSounds {

    public static final SoundEvent PARCHED_AMBIENT = of("entity.parched.ambient"), PARCHED_HURT = of("entity.parched.hurt"),
            PARCHED_DEATH = of("entity.parched.death"), PARCHED_STEP = of("entity.parched.step");
    public static final SoundEvent CAMEL_HUSK_AMBIENT = of("entity.camel_husk.ambient"), CAMEL_HUSK_DASH = of("entity.camel_husk.dash"),
            CAMEL_HUSK_DASH_READY = of("entity.camel_husk.dash_ready"), CAMEL_HUSK_DEATH = of("entity.camel_husk.death"),
            CAMEL_HUSK_EAT = of("entity.camel_husk.eat"), CAMEL_HUSK_HURT = of("entity.camel_husk.hurt"), CAMEL_HUSK_SIT = of("entity.camel_husk.sit"),
            CAMEL_HUSK_STAND = of("entity.camel_husk.stand"), CAMEL_HUSK_STEP = of("entity.camel_husk.step"), CAMEL_HUSK_STEP_SAND = of("entity.camel_husk.step_sand");
    public static final RegistryEntry<SoundEvent> CAMEL_HUSK_SADDLE = Registry.registerReference(Registries.SOUND_EVENT,
            Identifier.ofVanilla("entity.camel_husk.saddle"), SoundEvent.of(Identifier.ofVanilla("entity.camel_husk.saddle")));
    public static final SoundEvent PARROT_IMITATE_PARCHED = of("entity.parrot.imitate.parched"), PARROT_IMITATE_CAMEL_HUSK = of("entity.parrot.imitate.camel_husk");

    private BackportSounds() {
    }

    private static SoundEvent of(String name) {
        Identifier id = Identifier.ofVanilla(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    static void register() {
        // the fields register on class load
    }
}
