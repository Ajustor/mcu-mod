package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Dev-only showcase: builds scenes in a flat world and takes screenshots of what v1.0 renders.
 * Run with {@code ./gradlew runClientGameTest}; screenshots land in the run dir's {@code screenshots/}.
 */
public class McuShowcaseClientGameTest implements FabricClientGameTest {

	/** Always the same land, unless another is asked for: a scene that depends on where the villages are would pass one day in two. */
	static String seed(String asked) {
		return asked == null || asked.isEmpty() ? "story" : asked;
	}

	@Override
	public void runTest(ClientGameTestContext game) {
		ClientGameTestContext ctx = Heard.by(game);
		SteadyServer.register();
		Rough.server();
		if (Rough.ON) ctx.runOnClient(mc -> {
			ClientTickEvents.START_CLIENT_TICK.register(mine -> Rough.gameLate(mine.level != null));
			ClientTickEvents.END_CLIENT_TICK.register(mine -> Rough.gameGoesOn());
		});
		ctx.runOnClient(mc -> Keys.find());
		if (System.getenv("MCU_DUO_ADDRESS") != null) {
			Rough.begin("duo:" + System.getenv("MCU_DUO_STORY"));
			new DuoScenes(ctx, "tony".equals(System.getenv("MCU_DUO_ROLE"))).run();
			return;
		}
		Played.all(ctx, () -> play(ctx));
	}

	private void play(ClientGameTestContext ctx) {
		if ("start".equals(Played.scene())) {
			StartScenes.play(ctx);
			return;
		}
		// MCU_PART=<seed> plays a world again.
		// Wrecks apart: the ruins leave hundreds of region files to write, and on a hard disk each new place waits for them.
		boolean wrecks = "wrecks".equals(Played.scene());
		if (wrecks || "ruins".equals(Played.scene())) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(seed(Played.part()))).create()) {
				if (wrecks) ShipScenes.found(ctx, sp);
				else HeroScenes.ruins(sp);
			}
			return;
		}
		if ("voyage".equals(Played.scene())) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(seed(Played.part()))).create()) {
				new ShipScenes(ctx, sp, 150).space();
			}
			return;
		}
		if ("story".equals(Played.scene())) {
			HydraFights.story(ctx);
			return;
		}
		if ("invasion".equals(Played.scene())) {
			InvasionScenes.play(ctx);
			return;
		}
		if ("suitup".equals(Played.scene())) {
			SuitUpScenes.play(ctx);
			return;
		}
		if ("carriers".equals(Played.scene()) && java.util.Set.of("case", "save").contains(Played.part(""))) {
			CaseScenes.play(ctx);
			return;
		}
		if ("mark7".equals(Played.scene())) {
			Mark7Scenes.play(ctx);
			return;
		}
		if ("podstation".equals(Played.scene())) {
			PodStationScenes.play(ctx);
			return;
		}
		if ("station".equals(Played.scene())) {
			StationScenes.play(ctx);
			return;
		}
		if ("autonomous".equals(Played.scene())) {
			AutonomousScenes.play(ctx);
			return;
		}
		if ("suitreactor".equals(Played.scene())) {
			ReactorSuitScenes.play(ctx);
			return;
		}
		if ("guard".equals(Played.scene())) {
			GuardScenes.play(ctx);
			return;
		}
		if ("wakanda".equals(Played.scene())) {
			WakandaScenes.play(ctx);
			return;
		}
		if ("basedome".equals(Played.scene())) {
			DomeScenes.play(ctx);
			return;
		}
		if ("circuits".equals(Played.scene())) {
			CircuitScenes.play(ctx);
			return;
		}
		if ("repair".equals(Played.scene())) {
			RepairScenes.play(ctx);
			return;
		}
		if ("jarvisbase".equals(Played.scene())) {
			JarvisBaseScenes.play(ctx);
			return;
		}
		if ("basevoice".equals(Played.scene())) {
			BaseVoiceScenes.play(ctx);
			return;
		}
		if ("storage".equals(Played.scene())) {
			StorageScenes.play(ctx, Played.part("orders"));
			return;
		}
		if ("serverscreen".equals(Played.scene())) {
			ServerScreenScenes.play(ctx);
			return;
		}
		if ("autopilot".equals(Played.scene())) {
			AutopilotScenes.play(ctx);
			return;
		}
		if ("mind".equals(Played.scene())) {
			if ("real".equals(Played.part())) MindScenes.real(ctx);
			else MindScenes.play(ctx);
			return;
		}
		if ("playernames".equals(Played.scene())) {
			PlayerNamesScenes.play(ctx);
			return;
		}
		if ("basecreate".equals(Played.scene())) { // along with Create, and without it
			BaseCreateScenes.play(ctx);
			return;
		}
		if ("hawkeye".equals(Played.scene())) {
			HawkeyeScenes.play(ctx, Played.part("powers"));
			return;
		}
		if ("falcon".equals(Played.scene())) {
			FalconScenes.play(ctx, Played.part("flight"));
			return;
		}
		if ("octopus".equals(Played.scene())) {
			OctopusScenes.play(ctx);
			return;
		}
		if ("platform".equals(Played.scene())) {
			PlatformScenes.play(ctx);
			return;
		}
		if ("ring".equals(Played.scene())) {
			RingScenes.play(ctx);
			return;
		}
		if ("line".equals(Played.scene())) {
			LineScenes.play(ctx);
			return;
		}
		if ("controls".equals(Played.scene())) {
			ControlScenes.play(ctx);
			return;
		}
		if ("rebound".equals(Played.scene())) {
			ReboundScenes.play(ctx);
			return;
		}
		if ("nanites".equals(Played.scene())) {
			NaniteScenes.play(ctx);
			return;
		}
		if ("oldworld".equals(Played.scene())) {
			OldWorldScenes.play(ctx);
			return;
		}
		if ("farer".equals(Played.scene())) {
			FarerScenes.play(ctx);
			return;
		}
		if ("suitwheel".equals(Played.scene())) {
			WheelScenes.play(ctx);
			return;
		}
		if ("flightboost".equals(Played.scene())) {
			FlightBoostScenes.play(ctx);
			return;
		}
		if ("fastmoves".equals(Played.scene())) {
			FastMovesScenes.play(ctx);
			return;
		}
		if ("leaving".equals(Played.scene())) {
			LeavingScenes.play(ctx);
			return;
		}
		if ("firstperson".equals(Played.scene())) {
			FirstPersonScenes.play(ctx);
			return;
		}
		if ("hammerspin".equals(Played.scene())) {
			HammerSpinScenes.play(ctx);
			return;
		}
		if ("thorflight".equals(Played.scene())) {
			ThorFlightScenes.play(ctx);
			return;
		}
		if ("unique".equals(Played.scene())) {
			UniqueStoneScenes.play(ctx);
			return;
		}
		if ("dormammu".equals(Played.scene())) {
			DormammuFights.play(ctx);
			return;
		}
		if ("ultron".equals(Played.scene())) {
			UltronFights.play(ctx);
			return;
		}
		if ("hela".equals(Played.scene())) {
			HelaFights.play(ctx);
			return;
		}
		if ("korath".equals(Played.scene())) {
			KorathScenes.play(ctx);
			return;
		}
		if ("outriders".equals(Played.scene())) {
			OutriderScenes.play(ctx);
			return;
		}
		if ("thanos".equals(Played.scene())) {
			ThanosScenes.play(ctx);
			return;
		}
		if ("malekith".equals(Played.scene())) {
			MalekithScenes.play(ctx);
			return;
		}
		if ("skills".equals(Played.scene()) && "keys".equals(Played.part(""))) {
			KeysScenes.play(ctx);
			return;
		}
		if ("renounce".equals(Played.scene())) {
			RenounceScenes.play(ctx);
			return;
		}
		if ("mark85".equals(Played.scene())) {
			Mark85Scenes.play(ctx);
			return;
		}
		if ("mirror".equals(Played.scene())) {
			MirrorScenes.play(ctx);
			return;
		}
		if ("symbiote".equals(Played.scene())) {
			switch (Played.part("")) {
				case "powers" -> SymbiotePowerScenes.play(ctx);
				case "look" -> SymbioteLookScenes.play(ctx);
				default -> SymbioteScenes.play(ctx);
			}
			return;
		}
		if ("multiverse".equals(Played.scene())) {
			MultiverseScenes.play(ctx);
			return;
		}
		if ("cosmic".equals(Played.scene())) {
			CosmicScenes.play(ctx);
			return;
		}
		if ("chaos".equals(Played.scene())) {
			ChaosScenes.play(ctx);
			return;
		}
		if ("loki".equals(Played.scene())) {
			LokiFights.loki(ctx);
			return;
		}
		if ("soldier".equals(Played.scene())) {
			SkullPathScenes.play(ctx);
			return;
		}
		if ("rival".equals(Played.scene())) {
			NemesisScenes.play(ctx);
			return;
		}
		if ("winter".equals(Played.scene())) {
			WinterScenes.play(ctx);
			return;
		}
		if ("rogers".equals(Played.scene())) {
			RogersScenes.play(ctx);
			return;
		}
		if ("hydra".equals(Played.scene())) {
			HydraFights.hydra(ctx);
			return;
		}
		if ("combos".equals(Played.scene())) {
			ComboScenes.play(ctx);
			return;
		}
		if ("sides".equals(Played.scene())) {
			SideScenes.play(ctx);
			return;
		}
		if ("contracts".equals(Played.scene())) {
			ContractScenes.play(ctx);
			return;
		}
		if ("journal".equals(Played.scene())) {
			JournalScenes.play(ctx);
			return;
		}
		if ("worldgen".equals(Played.scene())) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(seed(null))).create()) {
				HeroScenes.worldgen(ctx, sp);
			}
			return;
		}
		if ("firstplaces".equals(Played.scene())) {
			FirstPlacesScenes.play(ctx);
			return;
		}
		if ("hydrabase".equals(Played.scene())) {
			HydraBaseScenes.play(ctx);
			return;
		}
		if ("rocks".equals(Played.scene())) {
			RockScenes.play(ctx);
			return;
		}
		if ("landscapes".equals(Played.scene())) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(seed(null))).create()) {
				new LandscapeScenes(ctx, sp).play();
			}
			return;
		}
		if ("creativetabs".equals(Played.scene())) { // also with Create
			CreativeTabScenes.play(ctx);
			return;
		}
		if ("gear".equals(Played.scene())) {
			GearScenes.run(ctx);
			return;
		}
		if ("hammer".equals(Played.scene())) {
			HeroScenes.hammerCalls(ctx);
			return;
		}
		if ("asgard".equals(Played.scene())) {
			int ground;
			int failures;
			net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
			try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
				sp.getConnection().waitForChunksRender();
				ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
				AsgardScenes scenes = new AsgardScenes(ctx, sp, ground);
				scenes.asgard();
				failures = scenes.failures;
				save = sp.getWorldSave();
			}
			if ("views".equals(Played.part())) return;
			try (TestSingleplayerContext sp = save.open()) {
				AsgardScenes scenes = new AsgardScenes(ctx, sp, ground);
				scenes.failures = failures;
				scenes.asgardReopened();
			}
			return;
		}
		if ("branches".equals(Played.scene()) && "iron_left".equals(Played.part())) {
			BranchScenes.left(ctx);
			return;
		}
		if ("branches".equals(Played.scene()) && Played.part("").contains("legion")) {
			LegionScenes.play(ctx, Played.part());
			return;
		}
		if ("mystic".equals(Played.scene())) {
			int ground;
			int failures;
			net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
			try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
				sp.getConnection().waitForChunksRender();
				ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
				sp.getServer().runCommand("time set noon");
				sp.getServer().runCommand("weather clear");
				Phase2Scenes scenes = new Phase2Scenes(ctx, sp, ground);
				scenes.mystic();
				failures = scenes.failures;
				save = sp.getWorldSave();
			}
			try (TestSingleplayerContext sp = save.open()) {
				Phase2Scenes scenes = new Phase2Scenes(ctx, sp, ground);
				scenes.failures = failures;
				scenes.afterReopening();
			}
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s ->
					s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			sp.getServer().runCommand("time set noon");
			sp.getServer().runCommand("weather clear");

			// MCU_SHOWCASE=shield plays only that scene: quick loop while working on one model.
			if ("shield".equals(Played.scene())) {
				shield(ctx, sp, ground);
				return;
			}

			if ("heroes".equals(Played.scene())) {
				new HeroScenes(ctx, sp, ground).run();
				return;
			}

			if ("sounds".equals(Played.scene())) {
				new SoundScenes(ctx, sp, ground).play();
				return;
			}
			if ("guns".equals(Played.scene())) {
				new GunScenes(ctx, sp, ground).play();
				return;
			}
			if ("portraits".equals(Played.scene())) {
				new PortraitScenes(ctx, sp, ground).play();
				return;
			}
			if ("skills".equals(Played.scene())) {
				if ("map".equals(Played.part())) new SkillMapScenes(ctx, sp, ground).play();
				else new HeroScenes(ctx, sp, ground).skillScreen();
				return;
			}
			if ("branches".equals(Played.scene())) {
				if (!new LastBranchScenes(ctx, sp, ground).plays(Played.part(""))) new BranchScenes(ctx, sp, ground).play();
				return;
			}
			if ("assign".equals(Played.scene())) {
				new HeroScenes(ctx, sp, ground).assign();
				return;
			}
			if ("spells".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).spells();
				return;
			}
			if ("distant".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).distantView();
				return;
			}
			if ("nether".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).netherView();
				return;
			}
			if ("crowd".equals(Played.scene())) {
				new PortalCrowdScenes(ctx, sp, ground).play();
				return;
			}
			if ("places".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).places();
				return;
			}
			if ("flat".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).flatPortals();
				return;
			}
			if ("portal".equals(Played.scene())) {
				Phase2Scenes portal = new Phase2Scenes(ctx, sp, ground);
				switch (Played.part("")) {
					case "strangers" -> portal.strangers();
					case "meadow" -> portal.meadow();
					default -> portal.liveView();
				}
				return;
			}
			if ("spider".equals(Played.scene())) {
				switch (Played.part("")) {
					case "gadgets" -> new NewSuitScenes(ctx, sp, ground).gadgets();
					case "iron" -> new NewSuitScenes(ctx, sp, ground).iron();
					default -> new Phase3Scenes(ctx, sp, ground).spider();
				}
				return;
			}			if ("ant".equals(Played.scene())) {
				if ("wasp".equals(Played.part())) new NewSuitScenes(ctx, sp, ground).wasp();
				else new Phase3Scenes(ctx, sp, ground).ant();
				return;
			}			if ("villagers".equals(Played.scene())) {
				new Phase3Scenes(ctx, sp, ground).villagers();
				return;
			}
			if ("warmachine".equals(Played.scene())) {
				new NewSuitScenes(ctx, sp, ground).warMachine();
				return;
			}
			if ("mark45".equals(Played.scene())) {
				new NewSuitScenes(ctx, sp, ground).mark45();
				return;
			}
			if (java.util.Set.of("walkin", "marks").contains(String.valueOf(Played.scene()))) {
				new WalkInScenes(ctx, sp, ground).run("marks".equals(Played.scene()));
				return;
			}
			if ("jarvis".equals(Played.scene())) {
				new JarvisScenes(ctx, sp, ground).run();
				return;
			}
			if ("voices".equals(Played.scene())) { // also with Simple Voice Chat
				new VoiceScenes(ctx, sp, ground).play();
				return;
			}
			if ("nano".equals(Played.scene())) {
				new NanoScenes(ctx, sp, ground).run();
				return;
			}
			if ("stones".equals(Played.scene())) {
				new StoneScenes(ctx, sp, ground).stones();
				return;
			}
			if ("reactors".equals(Played.scene())) {
				new ReactorScenes(ctx, sp, ground).play();
				return;
			}
			if ("motor".equals(Played.scene())) { // only along with Create
				new MotorScenes(ctx, sp, ground).play();
				return;
			}
			if ("energy".equals(Played.scene())) {
				new EnergyScenes(ctx, sp, ground).play();
				return;
			}
			if ("machines".equals(Played.scene())) {
				new MachineScenes(ctx, sp, ground).play();
				return;
			}
			if ("accelerator".equals(Played.scene())) {
				new AcceleratorScenes(ctx, sp, ground).play();
				return;
			}
			if ("ship".equals(Played.scene())) {
				new ShipScenes(ctx, sp, ground).play();
				return;
			}
			if ("planets".equals(Played.scene())) {
				new ShipScenes(ctx, sp, ground).planets();
				return;
			}
			if ("titan".equals(Played.scene())) {
				new ShipScenes(ctx, sp, ground).titan();
				return;
			}
			if ("morag".equals(Played.scene())) {
				new MoragScenes(ctx, sp, ground).play();
				return;
			}
			if ("vacuum".equals(Played.scene())) {
				new ShipScenes(ctx, sp, ground).vacuum();
				return;
			}
			if ("space".equals(Played.scene())) {
				new ShipScenes(ctx, sp, ground).space();
				return;
			}
			if ("vormir".equals(Played.scene())) {
				new VormirScenes(ctx, sp, ground).play();
				return;
			}
			if ("svartalf".equals(Played.scene())) {
				new SvartalfScenes(ctx, sp, ground).play();
				return;
			}
			if ("gauntlet".equals(Played.scene())) {
				new GauntletScenes(ctx, sp, ground).play();
				return;
			}
			if ("helmet".equals(Played.scene())) {
				new HelmetScenes(ctx, sp, ground).play();
				return;
			}
			if ("astral".equals(Played.scene())) {
				new AstralScenes(ctx, sp, ground).play();
				return;
			}
			if ("synth".equals(Played.scene())) {
				new SynthScenes(ctx, sp, ground).play();
				return;
			}
			if ("conflicts".equals(Played.scene())) {
				new ConflictScenes(ctx, sp).play();
				return;
			}
			if ("crew".equals(Played.scene())) {
				new CrewScenes(ctx, sp, ground).play();
				return;
			}
			if ("knowhere".equals(Played.scene())) {
				new KnowhereScenes(ctx, sp, ground).play();
				return;
			}
			if ("nidavellir".equals(Played.scene())) {
				new AsgardScenes(ctx, sp, ground).nidavellir();
				return;
			}
			if ("bifrost".equals(Played.scene())) {
				new AsgardScenes(ctx, sp, ground).bifrost();
				return;
			}
			if ("storm".equals(Played.scene())) {
				new AsgardScenes(ctx, sp, ground).stormbreaker();
				return;
			}
			if ("pack".equals(Played.scene())) {
				new Phase3Scenes(ctx, sp, ground).pack();
				return;
			}
			if ("ravine".equals(Played.scene())) {
				new Phase3Scenes(ctx, sp, ground).ravine();
				return;
			}			if ("ant".equals(Played.scene())) {
				new Phase3Scenes(ctx, sp, ground).ant();
				return;
			}
			if ("panther".equals(Played.scene())) {
				new Phase3Scenes(ctx, sp, ground).panther();
				return;
			}
			if ("gear2".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).gear();
				return;
			}
			if ("parts".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).parts();
				return;
			}
			if ("lineup".equals(Played.scene())) {
				suitsLineup(ctx, sp, ground);
				suitTurnaround(ctx, sp, ground, Phase1Suits.MARK_I);
				return;
			}

			if ("legion".equals(Played.scene())) {
				for (SuitDefinition suit : java.util.List.of(Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X)) {
					suitTurnaround(ctx, sp, ground, suit);
				}
				return;
			}

			if ("arsenal".equals(Played.scene())) {
				new ArsenalScenes(ctx, sp, ground).play();
				return;
			}

			if ("hulkbuster".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).hulkbuster();
				return;
			}

			if ("stations".equals(Played.scene())) {
				new Phase2Scenes(ctx, sp, ground).stations();
				return;
			}

			if ("carriers".equals(Played.scene())) {
				for (SuitDefinition suit : java.util.List.of(Phase1Suits.MARK_IV, Phase1Suits.MARK_V, Phase1Suits.MARK_VI, Phase1Suits.MARK_VII)) {
					suitTurnaround(ctx, sp, ground, suit);
				}
				new Phase2Scenes(ctx, sp, ground).carriers();
				return;
			}
			if ("mark3".equals(Played.scene())) {
				suitTurnaround(ctx, sp, ground, Phase1Suits.MARK_III);
				return;
			}

			suitsLineup(ctx, sp, ground);
			suitTurnaround(ctx, sp, ground, Phase1Suits.MARK_III);
			reactorCloseUp(ctx, sp, ground);
			hudAndRepulsor(ctx, sp, ground);
			flight(ctx, sp, ground);
			shield(ctx, sp, ground);
			inventory(ctx, sp);
		}
	}

	// ------------------------------------------------------------------ 1. the four Phase 1 suits

	private void suitsLineup(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		SuitDefinition[] suits = {Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III};
		sp.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();
			for (int i = 0; i < suits.length; i++) {
				Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
				m.setPos(-2.25 + i * 1.5, y, -3.5);
				m.setYRot(0f);
				m.setYHeadRot(0f);
				m.setYBodyRot(0f);
				for (SuitPiece piece : SuitPiece.values()) {
					var item = Phase1Items.SUITS.get(suits[i].id()).get(piece);
					if (item != null) m.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(item));
				}
				// Mannequins are Avatars: same renderer + layer as players → shows what OTHER players see.
				m.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
				level.addFreshEntity(m);
			}
		});
		sp.getServer().runCommand("tp @a 0.5 " + y + " 1.5 180 12");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		settle(ctx, sp);
		shot(ctx, "01_suits_lineup_prototype_mk1_mk2_mk3");

		sp.getServer().runCommand("time set midnight");
		settle(ctx, sp);
		shot(ctx, "01b_suits_lineup_night_emissive");
		sp.getServer().runCommand("time set noon");
		sp.getServer().runCommand("kill @e[type=minecraft:mannequin]");
	}

	// ------------------------------------------------------------------ 2. arc reactor on the player

	/** One suit seen from every side, close up and in high resolution, by day, by night, then worn in motion. */
	private void suitTurnaround(ClientGameTestContext ctx, TestSingleplayerContext sp, int y, SuitDefinition suit) {
		sp.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();
			float[] yaws = {0f, 40f, 90f, 180f};
			for (int i = 0; i < yaws.length; i++) {
				Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
				m.setPos(80.5 - 2.4 + i * 1.2, y, -2.4);
				m.setYRot(yaws[i]);
				m.setYHeadRot(yaws[i]);
				m.setYBodyRot(yaws[i]);
				for (SuitPiece piece : SuitPiece.values()) {
					m.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
				}
				m.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
				level.addFreshEntity(m);
			}
			var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
			stand.setPos(80.5 + 2.4, y, -2.4);
			for (SuitPiece piece : SuitPiece.values()) {
				stand.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
			}
			level.addFreshEntity(stand);
			wearSuit(server.getPlayerList().getPlayers().getFirst(), suit);
		});
		ctx.getInput().resizeWindow(1600, 900);
		sp.getServer().runCommand("tp @a 80.5 " + y + " 0.5 180 14");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		settle(ctx, sp);
		bigShot(ctx, "08a_" + suit.id() + "_turnaround");
		sp.getServer().runCommand("time set midnight");
		settle(ctx, sp);
		bigShot(ctx, "08b_" + suit.id() + "_night");
		sp.getServer().runCommand("time set noon");
		sp.getServer().runOnServer(server -> {   // no death particles, unlike /kill
			server.overworld().getEntities(EntityTypes.MANNEQUIN, e -> true).forEach(e -> e.discard());
			server.overworld().getEntities(EntityTypes.ARMOR_STAND, e -> true).forEach(e -> e.discard());
		});

		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		settle(ctx, sp);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.waitTicks(12);
		bigShot(ctx, "08c_" + suit.id() + "_walking");
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(10);
		bigShot(ctx, "08d_" + suit.id() + "_sneaking");
		ctx.getInput().releaseKey(o -> o.keyShift);
		ctx.getInput().resizeWindow(854, 480);
		ctx.waitTicks(5);
	}

	private static void bigShot(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(name);
	}

	private void reactorCloseUp(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		sp.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
			clearArmor(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
		});
		sp.getServer().runCommand("tp @a 0.5 " + y + " 0.5 180 0");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		settle(ctx, sp);
		shot(ctx, "02_arc_reactor_bare_chest");

		sp.getServer().runCommand("time set midnight");
		settle(ctx, sp);
		shot(ctx, "02b_arc_reactor_bare_chest_night");

		sp.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
			p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0).seal(SuitPiece.CHEST.ordinal()));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.CHEST)));
		});
		settle(ctx, sp);
		shot(ctx, "02c_arc_reactor_over_mark3_chestplate_night");
		sp.getServer().runCommand("time set noon");
	}

	// ------------------------------------------------------------------ 3. HUD + repulsor

	private void hudAndRepulsor(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		sp.getServer().runOnServer(server -> wearSuit(server.getPlayerList().getPlayers().getFirst(), Phase1Suits.MARK_III));
		sp.getServer().runCommand("tp @a 0.5 " + y + " 0.5 180 -5");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		settle(ctx, sp);
		for (int i = 0; i < 5; i++) {
			ctx.getInput().pressKey(Keys.PRIMARY);
			ctx.waitTicks(13);
		}
		ctx.getInput().pressKey(Keys.PRIMARY);
		ctx.waitTicks(2);
		shot(ctx, "03_repulsor_shot_and_hud_first_person");

		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.getInput().pressKey(Keys.PRIMARY);
		ctx.waitTicks(2);
		shot(ctx, "03b_repulsor_shot_third_person");
	}

	// ------------------------------------------------------------------ 5. suit flight (double jump, creative-style)

	private void flight(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		sp.getServer().runCommand("gamemode survival @a");
		sp.getServer().runOnServer(server -> wearSuit(server.getPlayerList().getPlayers().getFirst(), Phase1Suits.MARK_III));
		sp.getServer().runCommand("tp @a 40.5 " + y + " 0.5 180 10");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		settle(ctx, sp);
		ctx.waitTicks(Phase1SuitRulesPeriod());
		boolean mayfly = ctx.computeOnClient(mc -> mc.player.getAbilities().mayfly);
		doubleTapJump(ctx);
		ctx.getInput().holdKey(o -> o.keyJump);
		ctx.waitTicks(20);
		ctx.getInput().releaseKey(o -> o.keyJump);
		ctx.waitTicks(5);
		boolean flying = ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
		double height = ctx.computeOnClient(mc -> mc.player.getY()) - y;
		McuMod.LOGGER.info("[showcase] flight: mayfly={} flying={} height={}", mayfly, flying, height);
		shot(ctx, "06a_flight_hovering_third_person");
		ctx.waitTicks(60);
		shot(ctx, "06b_flight_hud_energy_draining");
		doubleTapJump(ctx);
		ctx.waitTicks(60);
		McuMod.LOGGER.info("[showcase] flight after double jump again: flying={} onGround={}",
				ctx.computeOnClient(mc -> mc.player.getAbilities().flying), ctx.computeOnClient(mc -> mc.player.onGround()));
	}

	/** Each tap must span a client tick, or LocalPlayer never sees the jump key down (pressKey is instantaneous). */
	private static void doubleTapJump(ClientGameTestContext ctx) {
		for (int i = 0; i < 2; i++) {
			ctx.getInput().holdKey(o -> o.keyJump);
			ctx.waitTicks(1);
			ctx.getInput().releaseKey(o -> o.keyJump);
			ctx.waitTicks(1);
		}
	}

	/**
	 * Right-click hold. Vanilla ignores mouse buttons while the window is inactive (and the test window is kept in
	 * the background on purpose), so the key mapping is driven directly.
	 */
	private static void holdUse(ClientGameTestContext ctx, boolean down) {
		ctx.runOnClient(mc -> {
			var key = mc.options.keyUse.getDefaultKey();
			net.minecraft.client.KeyMapping.set(key, down);
			if (down) net.minecraft.client.KeyMapping.click(key);
		});
	}

	private static void perspective(ClientGameTestContext ctx, CameraType type) {
		ctx.runOnClient(mc -> mc.options.setCameraType(type));
		ctx.waitTicks(3);
	}

	private static float golemHealth(net.minecraft.server.MinecraftServer server) {
		return server.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).stream()
				.findFirst().map(net.minecraft.world.entity.LivingEntity::getHealth).orElse(-1f);
	}

	private static int Phase1SuitRulesPeriod() {
		return com.mcumod.phases.phase1.Phase1SuitRules.PERIOD * 2;
	}

	// ------------------------------------------------------------------ 6. vibranium shield: guard + throw

	private void shield(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		sp.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
			clearArmor(p);
			p.getInventory().clearContent();
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
		});
		sp.getServer().runCommand("tp @a 60.5 " + y + " 0.5 180 0");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		settle(ctx, sp);
		ctx.waitTicks(40);   // let the item name fade out
		shot(ctx, "07_shield_held_front");
		perspective(ctx, CameraType.THIRD_PERSON_BACK);
		shot(ctx, "07_shield_held_back");
		perspective(ctx, CameraType.FIRST_PERSON);
		shot(ctx, "07_shield_held_first_person");
		holdUse(ctx, true);
		ctx.waitTicks(12);
		shot(ctx, "07a_shield_guard_first_person");
		perspective(ctx, CameraType.THIRD_PERSON_FRONT);
		McuMod.LOGGER.info("[showcase] guard: blocking={}", (Object) ctx.computeOnClient(mc -> mc.player.isBlocking()));
		shot(ctx, "07a_shield_guard_and_stamina");
		holdUse(ctx, false);
		ctx.waitTicks(25);

		// Thrown slightly upward and to the side of the camera so the shield is not hidden behind the player's head.
		sp.getServer().runCommand("summon minecraft:iron_golem 63.5 " + y + " -7.5 {NoAI:1b}");
		sp.getServer().runCommand("tp @a 60.5 " + y + " 0.5 200.6 -4");   // aimed at the golem
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		settle(ctx, sp);
		float golemHp = sp.getServer().computeOnServer(server -> golemHealth(server));
		// Sneak + left click.
		ctx.getInput().holdShift();
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(2);
		ctx.getInput().holdKey(o -> o.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(o -> o.keyAttack);
		ctx.getInput().releaseKey(o -> o.keyShift);
		ctx.getInput().releaseShift();
		// Turn away from the throw axis, otherwise the shield stays hidden behind the player's head.
		ctx.runOnClient(mc -> mc.player.setYRot(150f));
		ctx.waitTicks(2);
		shot(ctx, "07b_shield_throw_outbound");
		ctx.waitTicks(4);
		shot(ctx, "07c_shield_throw_hit_and_return");
		ctx.waitTicks(30);
		McuMod.LOGGER.info("[showcase] throw: golem health {} -> {}", golemHp, sp.getServer().computeOnServer(server -> golemHealth(server)));
		McuMod.LOGGER.info("[showcase] throw: shield back in hand={}",
				(Object) ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.VIBRANIUM_SHIELD)));
		shot(ctx, "07d_shield_caught");
		sp.getServer().runCommand("kill @e[type=minecraft:iron_golem]");
	}

	// ------------------------------------------------------------------ 7. inventory screen

	private void inventory(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
			p.getInventory().clearContent();
			p.getInventory().add(new ItemStack(Phase1Items.ARC_REACTOR));
			p.getInventory().add(new ItemStack(com.mcumod.phases.stark.StarkBlocks.PLATFORM));
			p.getInventory().add(new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
			for (var item : Phase1Items.allSuitPieces()) p.getInventory().add(new ItemStack(item));
			wearSuit(p, Phase1Suits.MARK_III);
		});
		sp.getServer().runCommand("gamemode survival @a");
		settle(ctx, sp);
		ctx.setScreen(() -> new InventoryScreen(ctx.computeOnClient(mc -> mc.player)));
		ctx.waitTicks(5);
		shot(ctx, "05_inventory_items_and_player_preview");
		ctx.setScreen(() -> null);
	}

	// ------------------------------------------------------------------ helpers

	/** Equips a whole suit as the suit-up platform would: slots sealed first, otherwise the STATION_ONLY rule ejects it. */
	private static void wearSuit(ServerPlayer p, SuitDefinition suit) {
		p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
		p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
		for (SuitPiece piece : SuitPiece.values()) {
			var item = Phase1Items.SUITS.get(suit.id()).get(piece);
			p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), item == null ? ItemStack.EMPTY : new ItemStack(item));
		}
	}

	private static void clearArmor(ServerPlayer p) {
		p.setAttached(McuAttachments.SUIT_LOCK, SuitLock.NONE);
		for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
	}

	private static void settle(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(10);
	}

	private static void shot(ClientGameTestContext ctx, String name) {
		Path path = ctx.takeScreenshot(name);
		McuMod.LOGGER.info("[showcase] screenshot {}", path.toAbsolutePath());
	}
}
