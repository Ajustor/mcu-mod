package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.assistant.Someone;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.AssistantClient;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.client.assistant.PlayerNames;
import com.mcumod.client.assistant.PlayerNames.Online;
import com.mcumod.client.assistant.voice.NameCheck.State;
import com.mcumod.client.assistant.voice.NameCheck.Verdict;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.config.Nicknames;
import com.mcumod.client.gui.AssistantScreen;
import com.mcumod.client.gui.jarvis.PlayerNamesScreen;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Other players named to the assistant, on a computer where nobody else plays: who is there is made up, and so is what the microphone makes of a sentence.
 * The server does not find them, and says so by their real name: that is what it was sent.
 */
final class PlayerNamesScenes extends HeroScenes {

	private static final String NOBODY = "Je ne sais pas de qui il s'agit";

	private final BlockPos station;
	/** Who plays. */
	private volatile List<Online> there = List.of();

	private PlayerNamesScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		station = new BlockPos(66, y, -2);
	}

	static void play(ClientGameTestContext ctx) {
		Supplier<List<Online>> others = PlayerNames.others;
		Function<Someone, Verdict> ears = PlayerNamesScreen.judge;
		int usual = ctx.computeOnClient(mc -> mc.options.guiScale().get());
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			PlayerNamesScenes scenes = new PlayerNamesScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			for (String command : new String[] {"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamemode creative @a"}) scenes.command(command);
			scenes.build();
			scenes.named();
			scenes.lost();
			scenes.which();
			scenes.orders();
			scenes.nicknames();
			scenes.looked();
			scenes.screens();
			scenes.changes();
			scenes.sizes();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		} finally {
			ctx.runOnClient(mc -> {
				PlayerNames.others = others;
				PlayerNamesScreen.judge = ears;
				for (Nicknames.Nicknamed one : ClientSettings.get().nicknames().all()) ClientSettings.get().nicknames().put(one.id(), one.name(), "", 0);
				ClientSettings.get().save();
				ModLanguage.choose("");
				mc.options.guiScale().set(usual);
				mc.resizeGui();
			});
			ctx.getInput().resizeWindow(854, 480);
		}
	}

	/** No dictionary here: what it would say of a few names. */
	private static Verdict judge(Someone who) {
		String called = String.join(" ", who.spoken(true, word -> false));
		if (called.contains("wolff")) return new Verdict(State.UNHEARD, List.of("wolff"), called.replace("wolff", "wolf"));
		for (String word : called.split(" ")) if (word.matches("xx|rg|zglub|qwrt|jrgensen|mxyzptlk")) return new Verdict(State.UNHEARD, List.of(word), null);
		return new Verdict(State.HEARD, List.of(), null);
	}

	// ------------------------------------------------------------------------------------------------ who is there

	private static UUID id(String name) {
		return new UUID(11, name.hashCode());
	}

	private static List<Online> players(String... names) {
		List<Online> all = new ArrayList<>();
		for (String name : names) all.add(new Online(id(name), name));
		return all;
	}

	private static List<Online> thirty() {
		return players("Dark_Wolf", "NightOwl", "Tony42", "Philippe", "Filip", "xX_z0rg_Xx", "Alex", "Steve", "Mxyzptlk", "WWWWWWWWWWWWWWWW", "Jrgensen_", "Bruce", "Natasha", "Clint", "Wanda", "Pietro", "Peter_Parker", "MilesMorales",
				"Gwen", "Carol_Danvers", "Scott", "Hope", "Rocket", "Groot", "Nebula", "Gamora", "Mantis", "Drax", "Okoye", "Shuri");
	}

	// ------------------------------------------------------------------------------------------------ tools: what is said

	private void silent() {
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
		});
	}

	/** As the microphone writes it. */
	private String hear(String sentence) {
		silent();
		ctx.runOnClient(mc -> AssistantClient.heard(sentence));
		return answer(sentence);
	}

	private String type(String sentence) {
		silent();
		ctx.runOnClient(mc -> mc.player.connection.sendCommand("jarvis " + sentence));
		return answer(sentence);
	}

	private String answer(String sentence) {
		String[] said = {null};
		until(300, () -> (said[0] = ctx.computeOnClient(mc -> AssistantHud.last())) != null);
		McuMod.LOGGER.info("[jarvis] \"{}\" -> {}", sentence, said[0]);
		return said[0];
	}

	private void heard(String sentence, String part) {
		String said = hear(sentence);
		check("heard \"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private void typed(String sentence, String part) {
		String said = type(sentence);
		check("typed \"" + sentence + "\": " + said, said != null && said.contains(part));
	}

	private int parked() {
		return sp.getServer().computeOnServer(s -> s.overworld().getBlockEntity(station) instanceof SuitStationBlockEntity one ? one.suit() == null ? 0 : 1 : -1);
	}

	/** Whatever was asked before is over once this is answered: they arrive in the same order. */
	private void nothingLeft(String what) {
		heard("jarvis statut", "%");
		check(what + ", the suit is still in its station", parked() == 1);
	}

	// ------------------------------------------------------------------------------------------------ what is said

	private void build() {
		command("fill 52 " + (y - 1) + " -14 76 " + (y - 1) + " 12 minecraft:smooth_stone");
		check("the land is there", until(600, () -> sp.getServer().computeOnServer(s -> s.overworld().isLoaded(station) && s.overworld().isLoaded(station.west(14)))));
		server(p -> {
			p.connection.teleport(60.5, y, 2.5, 180, 5);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET)));
			var state = StarkBlocks.STATION.defaultBlockState().setValue(SuitStationBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(station, state);
			state.getBlock().setPlacedBy(p.level(), station, state, p, ItemStack.EMPTY);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(p.level(), Phase2Suits.MARK_43, piece, StarkPower.SUIT_CAPACITY));
			((SuitStationBlockEntity) p.level().getBlockEntity(station)).accept(p.getUUID(), pieces);
		});
		check("a suit is ready to go", until(60, () -> parked() == 1));
		check("glasses to talk through", until(60, () -> ctx.computeOnClient(mc -> Assistants.shows(mc.player))));
		check("alone, there is nobody to name", ctx.computeOnClient(mc -> PlayerNames.spoken().isEmpty()));
		ctx.runOnClient(mc -> {
			PlayerNames.others = () -> there;
			PlayerNamesScreen.judge = PlayerNamesScenes::judge;
			ClientSettings.get().assistant = Assistant.JARVIS;
			ModLanguage.choose("fr_fr");
		});
		there = players("Dark_Wolf", "NightOwl", "Tony42", "Philippe", "Filip", "Casque", "xX_z0rg_Xx");
	}

	private void named() {
		heard("jarvis protège dark wolf", "Dark_Wolf reste introuvable");
		heard("jarvis protège night owl", "NightOwl reste introuvable");
		heard("jarvis attaque tony quarante deux", "Tony42 reste introuvable");
		heard("jarvis envoie la mark quarante trois attaquer tony quarante deux", "Tony42 reste introuvable");
		heard("jarvis mets dark wolf dans la mark quarante trois", "Dark_Wolf reste introuvable");
		typed("protège Dark_Wolf", "Dark_Wolf reste introuvable");
		typed("attaque Tony42", "Tony42 reste introuvable");
		typed("protège bob", "bob reste introuvable");
		heard("jarvis", "Oui, monsieur ?");
		heard("protège night owl", "NightOwl reste introuvable"); // called by its name just before
	}

	/** Somebody was named and nobody can tell who: a golem that is looked at has nothing to do with it. */
	private void lost() {
		target(-5.5);
		check("a golem is looked at", until(60, () -> ctx.computeOnClient(mc -> com.mcumod.core.assist.Scan.of(mc.player) instanceof com.mcumod.core.assist.Scan scan && scan.seen() instanceof net.minecraft.world.entity.animal.golem.IronGolem)));
		for (String sentence : new String[] {"jarvis protège [unk]", "jarvis attaque [unk]", "jarvis protège le [unk]", "jarvis mets [unk] dans la mark quarante trois", "jarvis envoie la mark quarante trois attaquer [unk] [unk]"}) heard(sentence, NOBODY);
		nothingLeft("nobody was named");
	}

	private void which() {
		heard("jarvis attaque filip", "De qui parlez-vous, monsieur : Filip, Philippe ?");
		shot("names_which");
		nothingLeft("while it asks");
		heard("jarvis filip", "Je crains de ne pas saisir");
		heard("jarvis attaque philippe", "Philippe, Filip ?");
		heard("le deuxième", "Filip reste introuvable");
		heard("jarvis mets filip dans la mark quarante trois", "Filip, Philippe ?");
		heard("philippe", "Philippe reste introuvable");
		heard("jarvis protège filip", "Filip reste introuvable"); // no harm in that: the closest one
		there = players("Dark_Wolf", "DarkWolf_");
		heard("jarvis protège dark wolf", "De qui parlez-vous");
		typed("DarkWolf_", "DarkWolf_ reste introuvable");
		typed("attaque Dark_Wolf", "Dark_Wolf reste introuvable"); // letter for letter, there is no doubt
		there = players("Dark_Wolf", "NightOwl", "Casque", "xX_z0rg_Xx");
	}

	/** Names that are words of an order as well. */
	private void orders() {
		String said = hear("jarvis ouvre le casque");
		check("a helmet is still a helmet: " + said, said != null && !said.contains("Casque reste") && !said.contains(NOBODY));
		heard("jarvis protège casque", "Casque reste introuvable");
	}

	private void nicknames() {
		heard("jarvis protège gérard", NOBODY);
		ctx.runOnClient(mc -> ClientSettings.get().nicknames().put(id("xX_z0rg_Xx"), "xX_z0rg_Xx", "Gérard", PlayerNames.today()));
		heard("jarvis protège gérard", "xX_z0rg_Xx reste introuvable");
		typed("protège Gérard", "xX_z0rg_Xx reste introuvable");
		typed("protège xX_z0rg_Xx", "xX_z0rg_Xx reste introuvable");
		nothingLeft("they were not found");
		ctx.runOnClient(mc -> ClientSettings.get().nicknames().put(id("xX_z0rg_Xx"), "xX_z0rg_Xx", "", 0));
	}

	/** So that all that was not done above could have been. */
	private void looked() {
		String said = hear("jarvis protège le");
		check("whoever is looked at is still protected: " + said, said != null && !said.contains(NOBODY));
		check("and the suit goes", until(200, () -> parked() == 0));
		clearTargets();
	}

	// ------------------------------------------------------------------------------------------------ tools: the screens

	private void size(int width, int height, int scale) {
		ctx.getInput().resizeWindow(width, height);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		check(width + " x " + height + " at " + scale, until(40, () -> ctx.computeOnClient(mc -> mc.getWindow().getGuiScale() == scale)));
	}

	private String words(String key, Object... with) {
		return ctx.computeOnClient(mc -> Component.translatable(key, with).getString());
	}

	private <T> T widget(String text, Function<AbstractWidget, T> what) {
		return ctx.computeOnClient(mc -> {
			if (mc.gui.screen() == null) return null;
			for (var child : mc.gui.screen().children()) if (child instanceof AbstractWidget one && one.visible && one.getMessage().getString().equals(text)) return what.apply(one);
			return null;
		});
	}

	private boolean isThere(String text) {
		return widget(text, one -> true) != null;
	}

	private List<Integer> places() {
		return ctx.computeOnClient(mc -> mc.gui.screen() == null ? List.of() : mc.gui.screen().children().stream().map(child -> child instanceof AbstractWidget one ? one.getY() : 0).toList());
	}

	/** Lists slide. */
	private void still() {
		for (List<Integer> before = null, now = places(); !now.equals(before); now = places()) {
			before = now;
			ctx.waitTicks(1);
		}
	}

	/** Down or up the list, with the wheel. */
	private void reveal(String text) {
		if (!isList()) return;
		for (int i = 0; i < 40; i++) {
			still();
			Integer at = widget(text, AbstractWidget::getY);
			int top = ctx.computeOnClient(mc -> Math.max(2, (mc.gui.screen().height - 232) / 2)) + 42;
			if (at == null || at >= top && at <= top + 160) return;
			int down = at < top ? 1 : -1;
			ctx.runOnClient(mc -> mc.gui.screen().mouseScrolled(100, 100, 0, down));
		}
	}

	private void press(String text) {
		until(20, () -> isThere(text));
		reveal(text);
		still();
		double[] spot = widget(text, one -> new double[] {one.getX() + one.getWidth() / 2.0, one.getY() + one.getHeight() / 2.0});
		if (spot == null) {
			check("there is \"" + text + "\"", false);
			return;
		}
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(spot[0] * scale, spot[1] * scale);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
	}

	private String field() {
		return words("screen.mcu.player_names_nickname");
	}

	private String written() {
		return widget(field(), one -> one instanceof EditBox box ? box.getValue() : null);
	}

	/** Instead of what is in the one that is open. */
	private void write(String text) {
		press(field());
		ctx.runOnClient(mc -> {
			if (mc.gui.screen().getFocused() instanceof EditBox box) box.setValue("");
		});
		ctx.getInput().typeChars(text);
		check("\"" + text + "\" is written", until(20, () -> text.equals(written())));
	}

	private String nickname(String name) {
		return ctx.computeOnClient(mc -> ClientSettings.get().nicknames().of(id(name)));
	}

	private void is(String name, String nickname) {
		check(name + " is called \"" + nickname + "\"", until(20, () -> nickname.equals(nickname(name))));
	}

	private boolean isList() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof PlayerNamesScreen);
	}

	private boolean isSettings() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof AssistantScreen);
	}

	private void picture(String name) {
		ctx.getInput().setCursorPos(1, 1);
		still();
		shot(name);
	}

	/** Neither of them says more than its key can show. */
	private void keysFit(String code) {
		for (String key : new String[] {"listening_on", "listening_off", "listening_failed", "listening_impossible", "players"}) fits(code, words("settings.mcu." + key), key.equals("players") ? 62 : 128);
		fits(code, words("settings.mcu.listening_get", 41), 128);
		fits(code, words("settings.mcu.listening_getting", 100), 128);
	}

	private void fits(String code, String text, int key) {
		int wide = ctx.computeOnClient(mc -> mc.font.width(text));
		check(code + ": \"" + text + "\", " + wide + " of " + (key - 6), wide <= key - 6);
	}

	// ------------------------------------------------------------------------------------------------ the screens

	private void open(String code) {
		ctx.runOnClient(mc -> ModLanguage.choose(code));
		ctx.setScreen(() -> new AssistantScreen(null));
		check("the settings", until(20, this::isSettings));
	}

	private void screens() {
		size(640, 480, 2);
		there = thirty();
		ctx.runOnClient(mc -> {
			Nicknames all = ClientSettings.get().nicknames();
			all.put(id("Hank"), "Hank_Pym", "Le docteur", PlayerNames.today());
			all.put(id("Kamala"), "Kamala", "Miss", PlayerNames.today());
			all.put(id("Steve"), "Steve", "Capitaine", PlayerNames.today());
		});
		for (String code : new String[] {"fr_fr", "en_us"}) {
			String end = "_" + code.substring(0, 2);
			open(code);
			keysFit(code);
			picture("names_settings" + end);
			press(words("settings.mcu.players"));
			check("the list opens", until(20, this::isList));
			check("all of them are in it", isThere("Alex") && isThere("WWWWWWWWWWWWWWWW") && isThere("xX_z0rg_Xx") && isThere("Kamala") && isThere("Hank_Pym"));
			picture("names_list" + end);
			press("Dark_Wolf");
			check("a click opens the row", until(20, () -> isThere(field())));
			picture("names_open" + end);
			write("Wolff");
			check("something close is offered", until(20, () -> isThere("wolf?") || isThere("wolf ?")));
			picture("names_offered" + end);
			write("Zglub");
			picture("names_unheard" + end);
			write("steve");
			picture("names_taken" + end);
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			ctx.waitTicks(2);
			is("Dark_Wolf", "");
			write("Le grand méchant loup");
			picture("names_heard" + end);
			press("Dark_Wolf");
			check("a second click closes it", until(20, () -> !isThere(field())));
			is("Dark_Wolf", "Le grand méchant loup");
			ctx.runOnClient(mc -> mc.gui.screen().mouseScrolled(100, 100, 0, -100));
			picture("names_away" + end);
			press("Kamala");
			picture("names_away_open" + end);
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			check("escape goes back to the settings", until(20, this::isSettings));
			ctx.runOnClient(mc -> ClientSettings.get().nicknames().put(id("Dark_Wolf"), "Dark_Wolf", "", 0));
		}
	}

	private void changes() {
		open("fr_fr");
		press(words("settings.mcu.players"));
		press("xX_z0rg_Xx");
		write("Gérard");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		is("xX_z0rg_Xx", "Gérard");
		check("it is in the file", file().contains("\"Gérard\"") && file().contains("xX_z0rg_Xx"));

		write("Le zor");
		press("WWWWWWWWWWWWWWWW");
		is("xX_z0rg_Xx", "Le zor"); // another one opens: what was written stays
		check("one at a time", "".equals(written()));
		write("Le zor");
		press("WWWWWWWWWWWWWWWW");
		is("WWWWWWWWWWWWWWWW", "");
		press("Tony42");
		write("wolff");
		String offered = words("screen.mcu.jarvis_instead", "wolf");
		press(offered);
		check("what is offered is taken", until(20, () -> "wolf".equals(written())));

		// Somebody comes in meanwhile, somebody else leaves.
		List<Online> more = new ArrayList<>(thirty());
		more.removeIf(one -> one.name().equals("Alex"));
		more.addAll(players("Aaron"));
		there = List.copyOf(more);
		check("the list follows", until(60, () -> isThere("Aaron") && !isThere("Alex")));
		check("without losing what is written", "wolf".equals(written()));
		there = List.copyOf(more.stream().filter(one -> !one.name().equals("Tony42")).toList());
		ctx.waitTicks(12); // on purpose: longer than it takes to look again
		check("even if it is about whoever leaves", "wolf".equals(written()));
		press(words("screen.mcu.player_names_clear"));
		check("it is cleared", until(20, () -> "".equals(written())));
		is("Tony42", "");
		check("there is nothing more to clear", !isThere(words("screen.mcu.player_names_clear")));
		press("Tony42");
		check("they are gone from the list", until(20, () -> !isThere("Tony42")));

		press("xX_z0rg_Xx");
		write("Zorro");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		check("back to the settings", until(20, this::isSettings));
		is("xX_z0rg_Xx", "Zorro");
		check("saved on the way out", file().contains("\"Zorro\""));
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		check("and out", until(20, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
	}

	private String file() {
		try {
			return Files.readString(FabricLoader.getInstance().getConfigDir().resolve("mcu-client.json"));
		} catch (IOException e) {
			return e.toString();
		}
	}

	private void sizes() {
		for (int[] size : new int[][] {{854, 480, 2}, {1920, 1080, 3}, {1920, 1080, 4}}) {
			size(size[0], size[1], size[2]);
			open("fr_fr");
			press(words("settings.mcu.players"));
			press("xX_z0rg_Xx");
			picture("names_" + size[0] + "x" + size[2]);
		}
		size(640, 480, 2);
		there = List.of();
		for (String code : new String[] {"fr_fr", "en_us"}) {
			open(code);
			press(words("settings.mcu.players"));
			check("alone", until(20, this::isList));
			picture("names_alone_" + code.substring(0, 2));
		}
		// Without a model, as it is on this computer.
		ctx.runOnClient(mc -> PlayerNamesScreen.judge = com.mcumod.client.assistant.voice.NameCheck::of);
		there = thirty();
		open("fr_fr");
		press(words("settings.mcu.players"));
		press("Alex");
		write("Lucie");
		picture("names_no_model");
		ctx.setScreen(() -> null);
	}
}
