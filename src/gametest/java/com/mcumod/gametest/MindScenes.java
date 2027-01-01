package com.mcumod.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mcumod.McuMod;
import com.mcumod.client.assistant.AssistantClient;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.mind.Mind;
import com.mcumod.client.assistant.mind.MindKey;
import com.mcumod.client.assistant.travel.Autopilot;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.MindScreen;
import com.mcumod.client.gui.AssistantScreen;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mojang.blaze3d.platform.InputConstants;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.world.level.levelgen.Heightmap;

/** A real talk with a language model, one made up here that answers what it is told to, after as long as it is told to: what matters is what the game does meanwhile. */
final class MindScenes extends HeroScenes {

	/** What it was asked, whole. */
	private final List<String> asked = new CopyOnWriteArrayList<>();
	private volatile String answers = "Bonsoir, monsieur.";
	private volatile int after, status = 200;

	private MindScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	/** With the small model this computer runs for itself, by Ollama: it says what it likes, so that only what the game makes of it is checked. */
	static void real(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			MindScenes scenes = new MindScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			ctx.runOnClient(mc -> {
				ModLanguage.choose("fr_fr");
				ClientSettings.Mind mind = ClientSettings.get().mind();
				mind.address = "http://localhost:11434/v1";
				mind.model = "llama3.2:3b";
				mind.on = true;
			});
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false"}) scenes.command(command);
			scenes.suit();
			int asked = 0, done = 0;
			for (String sentence : new String[] {"il y a beaucoup trop de vent sur ma figure", "merci tu es formidable", "que penses-tu de captain america", "j'aimerais admirer la vue depuis les nuages", "j'étouffe un peu là-dedans"}) {
				// The last one opens the helmet, and with it goes the assistant.
				boolean was = ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
				scenes.say(sentence);
				String said = scenes.said(90);
				boolean flew = ctx.computeOnClient(mc -> mc.player.getAbilities().flying) != was;
				scenes.check("\"" + sentence + "\" is answered, and nothing happens by itself: " + said, said != null && !flew && scenes.wears());
				if (said == null || !said.endsWith("monsieur ?") || !said.contains("Dois-je")) continue;
				asked++;
				scenes.shot("real_" + asked);
				ctx.waitTicks(30); // on purpose: orders do not follow each other that fast
				scenes.say("oui");
				String then = scenes.said(5);
				McuMod.LOGGER.info("[jarvis] yes: {}", then);
				if (then != null) done++;
				ctx.waitTicks(20); // on purpose: what was agreed to is done before the next one is asked
			}
			scenes.check("it asked (" + asked + ") and did what one agreed to (" + done + ")", asked > 0 && done == asked);
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		} finally {
			ctx.runOnClient(mc -> {
				ClientSettings.Mind mind = ClientSettings.get().mind();
				mind.on = false;
				mind.address = mind.model = "";
				ClientSettings.get().save();
				ModLanguage.choose("");
			});
		}
	}

	static void play(ClientGameTestContext ctx) {
		String key = ctx.computeOnClient(mc -> MindKey.get());
		HttpServer server;
		try {
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		server.setExecutor(Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory()));
		server.start();
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			MindScenes scenes = new MindScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.serve(server);
			ctx.runOnClient(mc -> ModLanguage.choose("fr_fr"));
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false"}) scenes.command(command);
			scenes.suit();
			scenes.off();
			scenes.screen("http://localhost:" + server.getAddress().getPort() + "/v1");
			scenes.talks();
			scenes.thinks();
			scenes.hears();
			scenes.acts();
			scenes.away();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		} finally {
			server.stop(0);
			ctx.runOnClient(mc -> {
				ClientSettings.Mind mind = ClientSettings.get().mind();
				mind.on = false;
				mind.address = mind.model = "";
				ClientSettings.get().save();
				MindKey.set(key);
				ModLanguage.choose("");
			});
		}
	}

	private void serve(HttpServer server) {
		server.createContext("/v1/", exchange -> {
			String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			JsonObject whole = new JsonObject();
			if (exchange.getRequestURI().getPath().endsWith("/models")) {
				JsonArray all = new JsonArray();
				for (String id : new String[] {"un-petit-modele", "un-grand-modele"}) {
					JsonObject one = new JsonObject();
					one.addProperty("id", id);
					all.add(one);
				}
				whole.add("data", all);
			} else {
				asked.add(body);
				String words = answers;
				try {
					Thread.sleep(after);
				} catch (InterruptedException e) {
					return;
				}
				JsonObject message = new JsonObject(), choice = new JsonObject();
				message.addProperty("role", "assistant");
				message.addProperty("content", words);
				choice.add("message", message);
				JsonArray choices = new JsonArray();
				choices.add(choice);
				whole.add("choices", choices);
			}
			byte[] out = whole.toString().getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, out.length);
			exchange.getResponseBody().write(out);
			exchange.close();
		});
	}

	/** By the clock: the game of a test runs faster than it, the threads of the talk do not. */
	private boolean waits(int seconds, BooleanSupplier done) {
		for (long until = System.nanoTime() + seconds * 1_000_000_000L; System.nanoTime() < until; ctx.waitTicks(1)) if (done.getAsBoolean()) return true;
		return done.getAsBoolean();
	}

	private void suit() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			dress(p, Phase1Suits.MARK_III);
			fill(p);
		});
		command("gamemode survival @a");
		command("tp @a 0.5 " + y + " 0.5 0 0");
		view(CameraType.THIRD_PERSON_BACK, 0, 5);
		ctx.waitTicks(20);
	}

	private void say(String sentence) {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
	}

	private String said(int seconds) {
		String[] said = {null};
		waits(seconds, () -> (said[0] = ctx.computeOnClient(mc -> AssistantHud.last())) != null);
		McuMod.LOGGER.info("[jarvis] {}", said[0]);
		return said[0];
	}

	private void says(String sentence, String part) {
		say(sentence);
		String said = said(12);
		check("\"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private boolean thinks(boolean yes) {
		return ctx.computeOnClient(mc -> Mind.isThinking()) == yes;
	}

	private void off() {
		says("raconte moi une blague", "saisir");
		check("nobody is asked before one wants it", asked.isEmpty());
	}

	private void press(String key) {
		String label = ctx.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable(key).getString());
		double[] at = ctx.computeOnClient(mc -> {
			for (Object child : mc.gui.screen().children()) if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(label))
				return new double[] {(widget.getX() + widget.getWidth() / 2.0) * mc.getWindow().getGuiScale(), (widget.getY() + widget.getHeight() / 2.0) * mc.getWindow().getGuiScale()};
			return null;
		});
		check("there is \"" + label + "\"", at != null);
		if (at == null) return;
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
	}

	private void screen(String address) {
		ctx.runOnClient(mc -> mc.setScreenAndShow(new AssistantScreen(null)));
		ctx.waitTicks(5);
		shot("a_assistant");
		press("settings.mcu.mind_open");
		check("a button leads there", ctx.computeOnClient(mc -> mc.gui.screen() instanceof MindScreen));
		shot("b_empty");
		ctx.runOnClient(mc -> {
			ClientSettings.get().mind().address = address;
			mc.setScreenAndShow(new MindScreen(null));
		});
		ctx.waitTicks(3);
		press("settings.mcu.mind_models");
		check("it finds what models there are", waits(5, () -> ctx.computeOnClient(mc -> ClientSettings.get().mind().model).equals("un-grand-modele")));
		shot("b_found");
		press("settings.mcu.mind_models");
		check("and goes to the next one", ctx.computeOnClient(mc -> ClientSettings.get().mind().model).equals("un-petit-modele"));
		press("settings.mcu.mind_test");
		check("a try asks it", waits(5, () -> asked.size() == 1) && asked.getFirst().contains("un-petit-modele"));
		check("and says what came of it", waits(5, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof MindScreen one && one.verdict().getString().contains("Bonsoir"))));
		press("settings.mcu.mind_off");
		check("on", ctx.computeOnClient(mc -> Mind.isOn()));
		shot("c_works");
		ctx.runOnClient(mc -> {
			ClientSettings.get().mind().address = "https://api.example.com/v1";
			MindKey.set("sk-secret-secret");
			mc.setScreenAndShow(new MindScreen(null));
		});
		ctx.waitTicks(3);
		shot("d_far");
		ctx.runOnClient(mc -> mc.setScreenAndShow(null));
		check("closed", until(20, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
		check("the key is not among the settings", !settings().contains("sk-secret"));
		ctx.runOnClient(mc -> {
			MindKey.set("");
			ClientSettings.get().mind().address = address;
			ClientSettings.get().save();
		});
		check("nor anywhere once it is taken away", !Files.exists(FabricLoader.getInstance().getGameDir().resolve("mcu/assistant/key.txt")));
		asked.clear();
	}

	private static String settings() {
		try {
			return Files.readString(FabricLoader.getInstance().getConfigDir().resolve("mcu-client.json"));
		} catch (IOException e) {
			return "sk-secret, for it cannot be read: " + e;
		}
	}

	private void talks() {
		says("que penses tu du général Ross", "Bonsoir, monsieur.");
		String first = asked.getFirst();
		check("it knows whom it is, and where they are", first.contains("butler") && first.contains("minecraft:overworld") && first.contains("reactor energy"));
		check("but not who plays", !first.contains(ctx.computeOnClient(mc -> mc.player.getGameProfile().name())));
		answers = "<think>Il plaisante.</think>Je m'en souviens, monsieur.";
		says("et tu te souviens de ma question", "Je m'en souviens, monsieur.");
		check("it is told what was said before", asked.getLast().contains("Ross") && asked.getLast().contains("Bonsoir, monsieur."));
		int before = asked.size();
		says("énergie", "%");
		check("an order is not its business", asked.size() == before);
	}

	/** It thinks for five seconds; the rest of the game does not. */
	private void thinks() {
		after = 5000;
		answers = "Quarante-deux, monsieur.";
		say("quel est le sens de la vie");
		check("it thinks", waits(5, () -> thinks(true) && asked.getLast().contains("sens de la vie")));
		ctx.waitTicks(4);
		shot("e_thinking");
		says("énergie", "Énergie à");
		says("vole", "Propulseurs enclenchés");
		check("in the air while it thinks", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAbilities().flying)) && thinks(true));
		says("emmène moi à 0 200", "Cap sur");
		says("arrête", "commandes");
		check("and it still thinks", thinks(true));
		String said = said(12);
		check("then it answers: " + said, said != null && said.contains("Quarante-deux"));
		check("and has done thinking", thinks(false));
		says("atterris", "");
		after = 1500;
		say("première question à propos de rien");
		say("deuxième question à propos de rien");
		say("troisième question à propos de rien");
		says("quatrième question à propos de rien", "Une pensée à la fois");
		check("they are answered one after the other", waits(15, () -> thinks(false)));
		after = 0;
	}

	/** What it says comes first, then what was done of it. */
	private void acts(String sentence) {
		int before = asked.size();
		say(sentence);
		check("\"" + sentence + "\" is for it", waits(5, () -> asked.size() > before && thinks(false)));
	}

	/** By voice: the first ear only knows the words of orders, the other one takes longer. */
	private void hears() {
		CompletableFuture<String> free = new CompletableFuture<>();
		answers = "Il était une fois, monsieur.";
		int before = asked.size();
		hear("jarvis vas contre moi glisse toi sur le cap tais ranger", free);
		ctx.waitTicks(10); // on purpose: nothing may happen
		check("nothing is made of words that make no sense", ctx.computeOnClient(mc -> AssistantHud.last()) == null && asked.size() == before);
		hear("jarvis énergie", new CompletableFuture<>());
		String said = said(5);
		check("an order waits for no other ear: " + said, said != null && said.contains("Énergie à"));
		// By a thread of its own, as the ear does: that of the test may not speak to the game.
		free.completeAsync(() -> "jarvis raconte moi une histoire sur le capitaine rogers");
		boolean better = waits(5, () -> asked.size() > before && asked.getLast().contains("une histoire sur le capitaine rogers"));
		String then = ctx.computeOnClient(mc -> AssistantHud.last());
		check("the other ear knew better (" + (asked.size() - before) + " asked, " + then + ")", better);
		check("it is answered", waits(5, () -> thinks(false)));
	}

	private void hear(String sentence, CompletableFuture<String> free) {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			AssistantClient.heard(sentence, free);
		});
	}

	private void acts() {
		until(60, () -> ctx.computeOnClient(mc -> mc.player.onGround()));
		answers = "Prenons un peu de hauteur, monsieur. <do>vole</do>";
		acts("j'aimerais bien voir le paysage d'en haut");
		asks("Dois-je décoller, monsieur ?");
		says("non merci", "Comme il vous plaira");
		ctx.waitTicks(20); // on purpose: nothing may happen
		check("a no leaves one on the ground", ctx.computeOnClient(mc -> !mc.player.getAbilities().flying));
		says("oui", "");
		check("a yes to nothing does nothing", ctx.computeOnClient(mc -> !mc.player.getAbilities().flying));
		acts("et d'encore plus haut, ce serait beau");
		asks("Dois-je décoller, monsieur ?");
		shot("f_asks");
		hear("oui", new CompletableFuture<>()); // by voice, without its name
		check("what it wants done is done once one agrees", until(60, () -> ctx.computeOnClient(mc -> mc.player.getAbilities().flying)));
		answers = "Allons-y. <do>emmène moi à 0 150</do>";
		acts("je m'ennuie un peu ici");
		asks("Dois-je vous conduire à 0, 150, monsieur ?");
		check("no course is set without a yes", !ctx.computeOnClient(mc -> Autopilot.isOn()));
		says("vas-y", "Cap sur");
		check("it may set a course too", until(40, () -> ctx.computeOnClient(mc -> Autopilot.isOn())));
		answers = "Restons-en là. <do>arrête le pilote automatique</do>";
		acts("finalement je préfère admirer la vue");
		check("and give it up at once", until(40, () -> !ctx.computeOnClient(mc -> Autopilot.isOn())));
		answers = "À l'attaque ! <do>attaque ça</do> <do>op tout le monde</do> <do>renvoie l'armure</do>";
		says("je suis de mauvaise humeur aujourd'hui", "À l'attaque !");
		ctx.waitTicks(40); // on purpose: nothing may happen
		check("it neither fights nor leaves one without a suit in the air", ctx.computeOnClient(mc -> mc.player.getAbilities().flying));
		says("atterris", "");
		check("down", until(100, () -> ctx.computeOnClient(mc -> mc.player.onGround())));
		doubts();
	}

	/** What it says ends with that question. */
	private void asks(String question) {
		String said = said(5);
		check("it asks first: " + said, said != null && said.endsWith(question));
	}

	private boolean wears() {
		return test(p -> com.mcumod.assistant.Suits.worn(p) != null);
	}

	/** Everything that may become of a question. */
	private void doubts() {
		answers = "Bien sûr, monsieur. <do>renvoie mon armure</do>";
		acts("je commence à avoir chaud dans tout ce métal");
		asks("Dois-je renvoyer votre armure, monsieur ?");
		ctx.waitTicks(330); // on purpose: longer than it waits for an answer
		check("the suit stays on without a yes", wears());
		says("oui", "");
		ctx.waitTicks(40); // on purpose: nothing may happen
		check("nor is a yes worth anything that late", wears());

		acts("il fait vraiment chaud dans tout ce métal");
		asks("Dois-je renvoyer votre armure, monsieur ?");
		says("énergie", "Énergie à");
		says("oui", "");
		ctx.waitTicks(40); // on purpose: nothing may happen
		check("another order has taken its place", wears());

		acts("toujours aussi chaud dans tout ce métal");
		asks("Dois-je renvoyer votre armure, monsieur ?");
		answers = "Je les ferme, monsieur. <do>ferme le casque</do>";
		acts("et puis il y a du vent sur ma figure");
		asks("Dois-je fermer votre casque, monsieur ?");
		says("oui", "");
		ctx.waitTicks(40); // on purpose: nothing may happen to the suit
		check("the last thing it asked is what one agrees to", wears());

		answers = "Bien sûr, monsieur. <do>renvoie mon armure</do>";
		acts("j'ai encore bien trop chaud dans tout ce métal");
		asks("Dois-je renvoyer votre armure, monsieur ?");
		command("tp @a 0.5 " + (y + 60) + " 0.5");
		check("one is in the air now", until(40, () -> ctx.computeOnClient(mc -> mc.player.getY() > y + 20 && !mc.player.onGround())));
		says("oui", "Le moment est passé");
		check("and keeps the suit on", wears());
		says("décolle", "Propulseurs enclenchés");
		check("one's own order needs no yes", until(40, () -> ctx.computeOnClient(mc -> mc.player.getAbilities().flying)));
		answers = "Posons-nous. <do>atterris</do>";
		acts("le vertige me prend je crois bien");
		asks("Dois-je atterrir, monsieur ?");
		ctx.waitTicks(30); // on purpose: orders do not follow each other that fast
		says("oui", "Propulseurs coupés");
		check("down again", until(300, () -> ctx.computeOnClient(mc -> mc.player.onGround())));

		answers = "Montons. <do>décolle</do>";
		acts("la vue était bien plus belle de là haut");
		asks("Dois-je décoller, monsieur ?");
		command("execute in minecraft:the_nether run tp @a 0.5 100 0.5");
		check("in another world", until(400, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.NETHER)));
		ctx.waitTicks(5);
		answers = "Pardon, monsieur ?";
		says("oui", "");
		ctx.waitTicks(20); // on purpose: nothing may happen
		check("what it asked in the other one is over", ctx.computeOnClient(mc -> !mc.player.getAbilities().flying));
		command("execute in minecraft:overworld run tp @a 0.5 " + y + " 0.5");
		check("back", until(400, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD)));
	}

	private void away() {
		status = 500;
		says("tu es toujours là mon ami", "la tête ailleurs");
		check("no longer thinking", thinks(false));
		says("énergie", "Énergie à");
		status = 200;
		answers = "De retour, monsieur.";
		says("et maintenant mon ami", "De retour, monsieur.");
	}
}
