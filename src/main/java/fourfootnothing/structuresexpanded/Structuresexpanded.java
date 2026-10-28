package fourfootnothing.structuresexpanded;

import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.command.HelpCommand;
import fourfootnothing.structuresexpanded.effect.BadDealer;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import fourfootnothing.structuresexpanded.effect.Frozen;
import fourfootnothing.structuresexpanded.effect.HeatedUp;
import fourfootnothing.structuresexpanded.effect.Negotiator;
import fourfootnothing.structuresexpanded.effect.TempleDegradation;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.event.ArrowTrailEvents;
import fourfootnothing.structuresexpanded.event.BossKillCredit;
import fourfootnothing.structuresexpanded.event.BossMobs;
import fourfootnothing.structuresexpanded.event.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.event.DegradationArrows;
import fourfootnothing.structuresexpanded.event.IllagerCampBosses;
import fourfootnothing.structuresexpanded.event.RevengeRaids;
import fourfootnothing.structuresexpanded.event.ScoutParties;
import fourfootnothing.structuresexpanded.event.StructureBosses;
import fourfootnothing.structuresexpanded.item.BookOfIllagers;
import fourfootnothing.structuresexpanded.item.MusicDiscs;
import fourfootnothing.structuresexpanded.locator.LocatorBooks;
import fourfootnothing.structuresexpanded.map.StructureMap;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import fourfootnothing.structuresexpanded.structure.ModStructureTypes;
import fourfootnothing.structuresexpanded.world.LushCaveTops;
import fourfootnothing.structuresexpanded.world.ModFeatures;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Structuresexpanded implements ModInitializer {
	public static final String MOD_ID = "structuresexpanded";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModStructureTypes.register();
		ArrowTrailEvents.register();
		LocatorBooks.register();
		CoppercaOrbitEvents.register();
		BossMobs.register();
		ModBlocks.register();
		ModFeatures.register();
		LevelFiveBooks.register();
		Fertiliser.register();
		Fireball.register();
		StructureBosses.register();
		BossKillCredit.register();
		ProgressAdvancements.register();
		IllagerCampBosses.register();
		StructureSettings.register();
		ModEffects.register();
		ModPotions.register();
		TempleDegradation.register();
		Frozen.register();
		HeatedUp.register();
		Negotiator.register();
		BadDealer.register();
		DegradationArrows.register();
		StructureMap.register();
		LushCaveTops.register();
		ScoutParties.register();
		RevengeRaids.register();
		BookOfIllagers.register();
		MusicDiscs.register();
		HelpCommand.register();
	}

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}
}
