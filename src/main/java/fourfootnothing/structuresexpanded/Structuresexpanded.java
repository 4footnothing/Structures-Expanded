package fourfootnothing.structuresexpanded;

import fourfootnothing.structuresexpanded.item.FreezingArrow;
import fourfootnothing.structuresexpanded.item.IceoliteUpgrade;
import fourfootnothing.structuresexpanded.advancement.ProgressAdvancements;
import fourfootnothing.structuresexpanded.advancement.VariantAdvancements;
import fourfootnothing.structuresexpanded.block.FloraBoneMeal;
import fourfootnothing.structuresexpanded.block.ModBlocks;
import fourfootnothing.structuresexpanded.boss.BossKillCredit;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import fourfootnothing.structuresexpanded.boss.copperca.ArrowTrailEvents;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaOrbitEvents;
import fourfootnothing.structuresexpanded.boss.copperca.DegradationArrows;
import fourfootnothing.structuresexpanded.boss.illagercamp.CampCleared;
import fourfootnothing.structuresexpanded.boss.illagercamp.IllagerCampBosses;
import fourfootnothing.structuresexpanded.command.BossPhaseCommand;
import fourfootnothing.structuresexpanded.command.DebugCommand;
import fourfootnothing.structuresexpanded.command.HelpCommand;
import fourfootnothing.structuresexpanded.effect.BadDealer;
import fourfootnothing.structuresexpanded.effect.Frozen;
import fourfootnothing.structuresexpanded.effect.HeatedUp;
import fourfootnothing.structuresexpanded.effect.ModEffects;
import fourfootnothing.structuresexpanded.effect.Negotiator;
import fourfootnothing.structuresexpanded.effect.TempleDegradation;
import fourfootnothing.structuresexpanded.enchant.Fertiliser;
import fourfootnothing.structuresexpanded.enchant.Fireball;
import fourfootnothing.structuresexpanded.enchant.NoGravity;
import fourfootnothing.structuresexpanded.enchant.Takeoff;
import fourfootnothing.structuresexpanded.item.SnowPiercer;
import fourfootnothing.structuresexpanded.enchant.QuickChargeBooks;
import fourfootnothing.structuresexpanded.enchant.ShieldEnchants;
import fourfootnothing.structuresexpanded.enchant.Support;
import fourfootnothing.structuresexpanded.enchant.Hasty;
import fourfootnothing.structuresexpanded.enchant.StripMiner;
import fourfootnothing.structuresexpanded.underground.MinerZombies;
import fourfootnothing.structuresexpanded.underground.TntMiners;
import fourfootnothing.structuresexpanded.underground.MiningMobs;
import fourfootnothing.structuresexpanded.effect.GoldenTouch;
import fourfootnothing.structuresexpanded.enchant.LevelFiveBooks;
import fourfootnothing.structuresexpanded.enchant.LoggerEnchant;
import fourfootnothing.structuresexpanded.enchant.Replant;
import fourfootnothing.structuresexpanded.item.BookOfIllagers;
import fourfootnothing.structuresexpanded.item.BoostedCarrot;
import fourfootnothing.structuresexpanded.item.StructuresBook;
import fourfootnothing.structuresexpanded.item.UtilityBook;
import fourfootnothing.structuresexpanded.item.EndermanPearl;
import fourfootnothing.structuresexpanded.item.Insomniac;
import fourfootnothing.structuresexpanded.item.MusicDiscs;
import fourfootnothing.structuresexpanded.locator.LocatorBooks;
import fourfootnothing.structuresexpanded.map.StructureMap;
import fourfootnothing.structuresexpanded.naturesfollowers.NaturesFollowers;
import fourfootnothing.structuresexpanded.potion.ModPotions;
import fourfootnothing.structuresexpanded.scout.RevengeRaids;
import fourfootnothing.structuresexpanded.scout.ScoutParties;
import fourfootnothing.structuresexpanded.settings.StructureSettings;
import fourfootnothing.structuresexpanded.structure.ModStructureTypes;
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
		ModBlocks.register();
		FreezingArrow.register();
		IceoliteUpgrade.register(); // before StructureBossDrops loads (its loot names the upgrade)
		FloraBoneMeal.register();
		ModFeatures.register();
		LevelFiveBooks.register();
		Fertiliser.register();
		Replant.register();
		NaturesFollowers.register();
		Fireball.register();
		NoGravity.register();
		Takeoff.register();
		SnowPiercer.register();
		QuickChargeBooks.register();
		ShieldEnchants.register();
		Support.register();
		LoggerEnchant.register();
		Hasty.register();
		StripMiner.register();
		MinerZombies.register();
		TntMiners.register();
		MiningMobs.register();
		GoldenTouch.register();
		StructureBosses.register();
		BossKillCredit.register();
		ProgressAdvancements.register();
		VariantAdvancements.register();
		IllagerCampBosses.register();
		CampCleared.register();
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
		ScoutParties.register();
		RevengeRaids.register();
		BookOfIllagers.register();
		UtilityBook.register();
		StructuresBook.register();
		BoostedCarrot.register();
		EndermanPearl.register();
		Insomniac.register();
		MusicDiscs.register();
		HelpCommand.register();
		BossPhaseCommand.register();
		DebugCommand.register();
	}

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}
}
