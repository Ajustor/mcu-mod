package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.assistant.OrderPayload;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.assistant.voice.ListeningModel;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.AssistantScreen;
import com.mcumod.client.gui.GearScreen;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase3.space.Oxygen;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** The assistants, by the typed command alone: no microphone and no sound in the tests. */
final class JarvisScenes extends HeroScenes {

	JarvisScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void run() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		command("tp @a 60.5 " + (int) Math.round(playerY()) + " -1.5 180 5");
		ctx.runOnClient(mc -> {
			ClientSettings.get().assistant = Assistant.JARVIS;
			ClientSettings.get().listening = false;
			ModLanguage.choose("en_us");
		});
		if ("fetch".equals(Played.part())) {
			download();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		check("the microphone is off unless asked for", !new ClientSettings().listening);
		away();
		questions();
		helmet();
		flight();
		suits();
		another();
		remote();
		alarms();
		glasses();
		settings();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** Types it, and returns what was answered; null for nothing. */
	private String ask(String sentence, int wait) {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand(sentence.isEmpty() ? "jarvis" : "jarvis " + sentence);
		});
		ctx.waitTicks(wait);
		String said = ctx.computeOnClient(mc -> AssistantHud.last());
		if (said == null && ctx.computeOnClient(mc -> com.mcumod.core.assist.Assistants.available(mc.player))) { // late, or never?
			long since = System.nanoTime(), server = sp.getServer().computeOnServer(net.minecraft.server.MinecraftServer::getTickCount);
			int late = 0;
			while (said == null && late < 100) {
				ctx.waitTicks(1);
				late++;
				said = ctx.computeOnClient(mc -> AssistantHud.last());
			}
			McuMod.LOGGER.info("[check] note: \"{}\" answered {} tick(s) late, {} ms, {} server tick(s): {}", sentence, late, (System.nanoTime() - since) / 1_000_000,
					sp.getServer().computeOnServer(net.minecraft.server.MinecraftServer::getTickCount) - server, said);
		}
		McuMod.LOGGER.info("[jarvis] \"{}\" -> {}", sentence, said);
		return said;
	}

	private void expect(String sentence, String part) {
		expect(sentence, part, 8);
	}

	private void expect(String sentence, String part, int wait) {
		String said = ask(sentence, wait);
		check("\"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private void suitUp(SuitDefinition suit) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.setAttached(McuAttachments.HELMET_OPEN, false);
			if (suit != null) dress(p, suit);
			fill(p);
		});
		ctx.waitTicks(30);
	}

	private void look(CameraType camera, float pitch) {
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(camera);
			mc.player.setYRot(180);
			mc.player.setXRot(pitch);
		});
		ctx.waitTicks(3);
	}

	private boolean wears(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn) || worn.suit() != suit) return false;
			return true;
		});
	}

	private void away() {
		suitUp(null);
		check("nobody to talk to without a suit", ask("Jarvis, status", 8) == null);
		// A game that would send it all the same.
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new OrderPayload("status", "")));
		ctx.waitTicks(8);
		check("nor for a game that insists", ctx.computeOnClient(mc -> AssistantHud.last()) == null);
	}

	private void questions() {
		suitUp(Phase1Suits.MARK_III);
		expect("", "Yes, sir?");
		expect("Jarvis, status report", "Energy at 100%, sir. The armour holds at 100%. As for yourself, 100%.");
		ctx.waitTicks(4);
		shot("jarvis_status");
		expect("how much power", "Energy at");
		expect("armor status", "The armour holds at");
		expect("how much oxygen", "No bottle connected");
		expect("where am i", "We are at 60,");
		// A few at a time, others the next time: where that list is at depends on whoever asked before in the same game.
		boolean told = false;
		for (int i = 0; i < 12 && !told; i++) told = String.valueOf(ask("what can you do", 8)).contains("send my suit away");
		check("little by little it tells all that it can do", told);
		expect("sing me a song", "escapes me");
		golem(60.5, -8.5);
		ctx.waitTicks(10);
		expect("scan the target", "Iron Golem, sir. Health 100 out of 100");
		shot("jarvis_target");
		clearTargets();
		command("summon minecraft:zombie 60.5 " + y + " -8.5 {NoAI:1b,PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		ctx.waitTicks(10);
		expect("scan the target", "It does not seem well disposed.");
		command("kill @e[type=minecraft:zombie]");
		ctx.waitTicks(25);
		look(CameraType.FIRST_PERSON, 80);
		expect("what is this", "metres.");
		look(CameraType.FIRST_PERSON, -60);
		expect("what is this", "thin air");
		look(CameraType.FIRST_PERSON, 5);
	}

	private void helmet() {
		look(CameraType.THIRD_PERSON_FRONT, 5);
		expect("close the helmet", "already");
		expect("open the helmet", "fresh air", 20);
		check("the helmet is open", test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)));
		check("and nobody hears any more", ask("close the helmet", 8) == null);
		server(p -> p.setAttached(McuAttachments.HELMET_OPEN, false));
		ctx.waitTicks(20);
	}

	private void flight() {
		expect("land", "already");
		expect("take off", "Thrusters engaged");
		ctx.waitTicks(20);
		check("in the air", test(p -> p.getAbilities().flying));
		expect("take off", "already");
		expect("land", "Thrusters off");
		check("no longer flying", test(p -> !p.getAbilities().flying));
		ctx.waitTicks(60);
		suitUp(Phase2Suits.MARK_42);
		drain(); // it says so by itself, once
		drain();
		expect("send my suit away", "cannot spare the energy", 4);
		check("still worn", wears(Phase2Suits.MARK_42));
	}

	private void glassesOn() {
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		ctx.waitTicks(10);
	}

	private void suits() {
		suitUp(null);
		glassesOn();
		check("glasses are enough", ctx.computeOnClient(mc -> Assistants.available(mc.player)));
		expect("call the mark seven", "Mark VII does not answer");
		expect("call the mark three", "needs the suit-up platform");
		expect("call my suit", "Your suit does not answer");
		expect("call the mark ninety", "does not exist");
		server(p -> {
			p.getInventory().setItem(5, loadedCase());
			fill(p);
		});
		ctx.waitTicks(20);
		expect("call the mark five", "Mark V is on its way", 70);
		check("the Mark V came out of its case", wears(Phase1Suits.MARK_V));
		shot("jarvis_mark5");
		refill();
		expect("call the mark five", "already");
		expect("send my suit away", "Mark V will see itself out", 70);
		check("and went back in", !wears(Phase1Suits.MARK_V));
		refill();
		expect("send my suit away", "already");

		suitUp(null);
		glassesOn();
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.getInventory().add(new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, piece)));
		});
		ctx.waitTicks(10);
		expect("call the mark 42", "Mark 42 is on its way", 100);
		check("the Mark 42 flew over", wears(Phase2Suits.MARK_42));
	}

	/** Never one over another, but for the Hulkbuster: the key takes the first one off. */
	private void another() {
		suitUp(Phase2Suits.MARK_43);
		server(p -> p.getInventory().setItem(5, loadedCase()));
		ctx.waitTicks(20);
		expect("call the mark five", "leave Mark 43 first", 30);
		check("still the 43, the case still full", wears(Phase2Suits.MARK_43) && test(p -> SuitCarrierItem.isLoaded(p.getInventory().getItem(5))));

		command("fill 58 " + y + " -5 62 " + (y + 4) + " -5 minecraft:stone");
		golem(60.5, -8.5);
		ctx.waitTicks(10);
		expect("scan the target", "Stone");
		command("fill 58 " + y + " -5 62 " + (y + 4) + " -5 minecraft:air");
		clearTargets();
	}

	private static ItemStack loadedCase() {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_V, piece)));
		ItemStack suitcase = new ItemStack(Phase2Items.MARK_5_CASE);
		suitcase.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
		return suitcase;
	}

	private void remote() {
		if (!wears(Phase2Suits.MARK_42)) {
			suitUp(Phase2Suits.MARK_42);
			glassesOn();
		}
		ctx.waitTicks(60);
		refill();
		expect("remote control", "yours from afar", 30);
		check("standing by itself", test(p -> p.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false)));
		shot("jarvis_remote");
		ctx.waitTicks(80);
		refill();
		expect("attack", "seeing to it", 30);
		refill();
		expect("call the mark 42", "Mark 42 is on its way", 120);
		check("back on its wearer", wears(Phase2Suits.MARK_42));
		ctx.waitTicks(60);
		refill();
		expect("send my suit away", "will see itself out", 80);
		check("taken off", !wears(Phase2Suits.MARK_42));
	}

	private void alarms() {
		suitUp(Phase1Suits.MARK_III);
		ctx.runOnClient(mc -> AssistantHud.last());
		server(p -> p.getItemBySlot(EquipmentSlot.CHEST).setDamageValue(p.getItemBySlot(EquipmentSlot.CHEST).getMaxDamage() * 95 / 100));
		ctx.waitTicks(25);
		String said = ctx.computeOnClient(mc -> AssistantHud.last());
		check("a piece about to break: " + said, said != null && said.contains("chestplate"));
		shot("jarvis_alarm");
		ctx.waitTicks(40);
		check("said once", ctx.computeOnClient(mc -> AssistantHud.last()) == null);
		drain();
		said = ctx.computeOnClient(mc -> AssistantHud.last());
		check("low energy: " + said, said != null && said.contains("Power is down"));
		drain();
		check("said once too", ctx.computeOnClient(mc -> AssistantHud.last()) == null);
		refill();
		ctx.waitTicks(25);
		drain();
		check("and again after it got better", ctx.computeOnClient(mc -> AssistantHud.last()) != null);
		refill();
		air();
	}

	private String warned(int wait) {
		ctx.runOnClient(mc -> AssistantHud.last());
		ctx.waitTicks(wait);
		return ctx.computeOnClient(mc -> AssistantHud.last());
	}

	/** Head under water, then in space on a bottle nearly empty. */
	private void air() {
		int x = 60, z = -2, head = (int) Math.round(playerY()) + 1;
		suitUp(Phase1Suits.MARK_III);
		String block = " " + x + " " + (head - 1) + " " + z + " " + x + " " + (head + 1) + " " + z + " ";
		// What came before has thrown one about: in the water, and not beside it.
		command("tp @a " + (x + 0.5) + " " + (head - 1) + " " + (z + 0.5) + " 180 5");
		command("fill" + block + "minecraft:water");
		boolean under = false;
		for (int i = 0; i < 40 && !under; i++) {
			ctx.waitTicks(1);
			under = test(ServerPlayer::isUnderWater) && ctx.computeOnClient(mc -> mc.player.isUnderWater());
		}
		check("the head under water", under);
		ctx.runOnClient(mc -> AssistantHud.last());
		server(p -> p.setAirSupply(60));
		String said = null;
		for (int i = 0; i < 40 && said == null; i++) {
			ctx.waitTicks(1);
			said = ctx.computeOnClient(mc -> AssistantHud.last());
		}
		check("short of air under water: " + said, said != null && said.contains("of oxygen"));
		command("fill" + block + "minecraft:air");
		ctx.waitTicks(120);

		command("execute in mcu:space run tp @a 0.5 200 0.5");
		ctx.waitTicks(60);
		suitUp(Phase1Suits.MARK_III);
		server(p -> {
			ItemStack mask = new ItemStack(Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.SPACE_MASK, SuitPiece.HELMET));
			mask.set(Oxygen.TANKS, List.of(Oxygen.FULL));
			Gear.set(p, GearSlot.FACE, mask);
			p.setAirSupply(p.getMaxAirSupply());
		});
		ctx.waitTicks(30);
		String full = warned(30);
		check("nothing to say with a full one: " + full, full == null);
		server(p -> {
			ItemStack mask = new ItemStack(Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.SPACE_MASK, SuitPiece.HELMET));
			mask.set(Oxygen.TANKS, List.of(Oxygen.FULL / 10));
			Gear.set(p, GearSlot.FACE, mask);
		});
		said = warned(30);
		check("a bottle nearly empty in space: " + said, said != null && said.matches(".*(9|10)% of oxygen.*"));
		String asked = ask("how much oxygen", 8);
		check("and asked: " + asked, asked != null && asked.contains("Oxygen at"));
		shot("jarvis_space");
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " -1.5 180 5");
		ctx.waitTicks(60);
	}

	private void drain() {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(com.mcumod.core.abilities.ResourceType.ARC_ENERGY, 5)));
		ctx.waitTicks(15);
	}

	private void glasses() {
		suitUp(Phase1Suits.MARK_III);
		for (Assistant who : Assistant.values()) {
			ctx.runOnClient(mc -> ClientSettings.get().assistant = who);
			ask("status report", 8);
			shot("jarvis_as_" + who.id());
		}
		ctx.runOnClient(mc -> {
			ClientSettings.get().assistant = Assistant.JARVIS;
			ModLanguage.choose("fr_fr");
		});
		ctx.waitTicks(10);
		expect("Jarvis, état de l'armure", "L'armure tient à 100 %.");
		expect("où suis-je", "Nous sommes en 60");
		expect("appelle la Mark sept", "Mark VII ne répond pas");
		shot("jarvis_french");
		check("the game keeps its own language", ctx.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get("gui.done")).equals("Done"));
	}

	/** MCU_PART=fetch, alone: the one thing that goes through the network, not at every run. */
	private void download() {
		ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
		ctx.runOnClient(mc -> mc.setScreenAndShow(new AssistantScreen(null)));
		ctx.waitTicks(3);
		shot("jarvis_download_1");
		check("nothing there yet, nor asked for", ListeningModel.FRENCH.installed() == null && ListeningModel.FRENCH.progress() == ListeningModel.IDLE);
		press(8);
		boolean seen = false;
		for (int i = 0; i < 600 && ListeningModel.FRENCH.installed() == null && !ListeningModel.FRENCH.failed(); i++) {
			ctx.waitTicks(4);
			if (!seen && ListeningModel.FRENCH.progress() > 0.1f) {
				shot("jarvis_download_2");
				seen = true;
			}
		}
		ctx.waitTicks(20);
		check("downloaded, checked and unpacked: " + ListeningModel.FRENCH.installed(), ListeningModel.FRENCH.installed() != null && ListeningModel.FRENCH.progress() == ListeningModel.IDLE);
		check("and it can be read", library(ListeningModel.FRENCH.installed()));
		shot("jarvis_download_3");
		ctx.runOnClient(mc -> ClientSettings.get().listening = false);
	}

	/** By name: these scenes are not built against it. */
	private static boolean library(Path model) {
		try {
			((AutoCloseable) Class.forName("org.vosk.Model").getConstructor(String.class).newInstance(model.toString())).close();
			return true;
		} catch (Exception | LinkageError e) {
			McuMod.LOGGER.error("Vosk", e);
			return false;
		}
	}

	private void press(int index) {
		ctx.runOnClient(mc -> {
			AbstractWidget button = (AbstractWidget) mc.gui.screen().children().get(index);
			button.onClick(new net.minecraft.client.input.MouseButtonEvent(button.getX() + 2, button.getY() + 2, new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
		});
		ctx.waitTicks(3);
	}

	private void settings() {
		String kept = System.getenv("MCU_VOICE_MODELS"), models = kept == null || kept.isEmpty() ? null : kept;
		ctx.runOnClient(mc -> mc.setScreenAndShow(new AssistantScreen(null)));
		ctx.waitTicks(5);
		if (models == null) shot("jarvis_settings_fr");
		if (models != null) {
			ctx.runOnClient(mc -> ListeningModel.folder = Path.of(models));
			check("the library starts, and reads its model", library(ListeningModel.FRENCH.installed()));
			ctx.waitTicks(3);
			shot("jarvis_settings_fr");
			ctx.runOnClient(mc -> ClientSettings.get().own().name = "Zorblax");
			ctx.runOnClient(mc -> mc.setScreenAndShow(new AssistantScreen(null)));
			press(3);
			shot("jarvis_settings_name");
			press(4);
			check("listened for as something close: " + ClientSettings.get().own().heardAs, !ClientSettings.get().own().heardAs.isEmpty());
			shot("jarvis_settings_heard_as");
			ctx.runOnClient(mc -> {
				ClientSettings.get().own().name = "";
				ClientSettings.get().own().heardAs = "";
			});
			ctx.runOnClient(mc -> ClientSettings.get().listening = true);
			ctx.waitTicks(20);
			check("no microphone in the tests", !Listener.open());
			ctx.runOnClient(mc -> ClientSettings.get().listening = false);
		}
		ctx.runOnClient(mc -> ModLanguage.choose("en_us"));
		ctx.runOnClient(mc -> mc.setScreenAndShow(new AssistantScreen(null)));
		ctx.waitTicks(5);
		shot("jarvis_settings_en");
		ctx.runOnClient(mc -> mc.setScreenAndShow(null));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> GearScreen.open());
		ctx.waitTicks(10);
		shot("jarvis_gear_button");
		ctx.runOnClient(mc -> mc.setScreenAndShow(null));
		ctx.runOnClient(mc -> ModLanguage.choose(""));
	}
}
