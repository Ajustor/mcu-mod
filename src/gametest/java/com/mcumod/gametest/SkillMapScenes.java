package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillMap;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** The map of the skill screen: the trees as they are, then a larger one with a skill that has to be learnt in a book. */
class SkillMapScenes extends HeroScenes {

	private static final String BOOK = "test_book";

	SkillMapScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		links();
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("iron_man").with("mystic").with("ant_man"));
			int xp = HeroProgress.xpForLevel(7);
			p.setAttached(McuAttachments.HERO_PROGRESS, new HeroProgress(Map.of("iron_man", xp, "mystic", xp, "ant_man", xp),
					Map.of("eldritch_whip", 1, "inner_focus", 2, "sling_mark", 1, "mirror_dimension", 1, "repulsor_power", 2, "suit_cooling", 1, "giant", 1, "ant_swarm", 1),
					List.of()));
		});
		language("fr_fr");
		for (String path : List.of("mystic", "iron_man", "ant_man")) {
			small();
			open(path);
			shot("60_" + path + "_small");
			ctx.getInput().resizeWindow(1920, 1080);
			ctx.waitTicks(4);
			shot("60_" + path + "_window");
			scale(3);
			shot("60_" + path + "_large");
			ctx.setScreen(() -> null);
			scale(0);
		}
		words();
		shipped();
		larger();
		ctx.setScreen(() -> null);
		scale(0);
		ctx.getInput().resizeWindow(854, 480);
		language("en_us");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** In every tree of the mod, at both widths. */
	private void links() {
		List<String> wrong = new ArrayList<>();
		for (HeroPath path : HeroPath.all()) wrong.addAll(crossed(path.id(), HeroProgress.NEW.tree(path.id())));
		wrong.addAll(crossed("red_skull", HeroProgress.NEW.inject(Serum.FLAWED).tree(Serum.PATH)));
		check("no link goes through another skill " + wrong, wrong.isEmpty());
	}

	static List<String> crossed(String name, List<SkillNode> nodes) {
		List<String> wrong = new ArrayList<>();
		for (int step : new int[]{33, 42}) {
			SkillMap map = new SkillMap(nodes, step, 200, 135);
			for (SkillNode node : nodes) for (String parent : node.requires()) {
				for (SkillNode other : nodes) {
					if (other != node && !other.id().equals(parent) && map.crosses(map.link(SkillTree.get(parent), node), other)) wrong.add(parent + ">" + node.id());
				}
			}
			if (nodes.stream().map(n -> n.column() + "/" + n.row()).distinct().count() != nodes.size()) wrong.add(name + ": two in a place");
		}
		return wrong;
	}

	/** What takes the most room, in French, in the smallest window. */
	private void words() {
		small();
		open("mystic");
		hover(s -> s.centre("eldritch_mastery"));
		shot("61_words_locked");
		click(s -> s.centre("spell_weaving"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("61_words_learn");
		hover(s -> s.centre("sling_portal"));
		shot("61_words_longest");
		hover(s -> s.centre("portal_coordinates"));
		shot("61_words_long");
		open("ant_man");
		click(s -> s.centre("giant_endurance"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("61_words_ant");
		open("mystic");
		click(s -> s.centre("eldritch_bolt"), InputConstants.MOUSE_BUTTON_LEFT);
	}

	/** The mystic tree is higher than the smallest frame, and wider since the skills of the book. */
	private void shipped() {
		small();
		open("mystic");
		SkillNode bolt = SkillTree.get("eldritch_bolt"), astral = SkillTree.get("astral_form");
		check("opens on the start of the tree", sees(bolt) && on(s -> s.view().slidesX()) && on(s -> s.view().slidesY()));
		int before = y(bolt);
		drag(at(bolt), new int[]{at(bolt)[0], at(bolt)[1] - 60}, InputConstants.MOUSE_BUTTON_LEFT);
		check("dragging a skill does not move the map", y(bolt) == before);
		check("and picks it up", put(ActionSlot.SLOT_5, "eldritch_bolt"));
		int[] ground = gap();
		drag(ground, new int[]{ground[0], ground[1] - 25}, InputConstants.MOUSE_BUTTON_LEFT);
		check("dragging the background moves it (" + (y(bolt) - before) + ")", y(bolt) == before - 25);
		drag(ground, new int[]{ground[0], ground[1] + 25}, InputConstants.MOUSE_BUTTON_MIDDLE);
		check("with the wheel pressed too", y(bolt) == before);
		pointAt(ground);
		ctx.getInput().scroll(-1);
		ctx.waitTicks(2);
		soon(20, () -> y(bolt) < before);
		check("the wheel goes down (" + (y(bolt) - before) + ")", y(bolt) < before);
		ctx.getInput().scroll(-20);
		ctx.waitTicks(2);
		check("no further than the last skill", soon(20, () -> sees(astral)));
		shot("61_mystic_small_bottom");

		// What is out of the frame is not there, though it would be under the title.
		int[] hidden = at(bolt);
		check("the first skill is out of the frame", !on(s -> s.view().shows(bolt)));
		pointAt(hidden);
		tap(Keys.SLOT_5, 4);
		check("a hidden skill cannot be put on a key", !on(ActionSlot.SLOT_5, "eldritch_bolt"));

		// Held while the map moves; a mere click lets go.
		click(s -> s.centre("sling_portal"), InputConstants.MOUSE_BUTTON_LEFT);
		drag(ground, new int[]{ground[0], ground[1] + 30}, InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre(ActionSlot.SLOT_5), InputConstants.MOUSE_BUTTON_LEFT);
		check("what is held stays held while the map moves", until(20, () -> on(ActionSlot.SLOT_5, "sling_portal")));
		click(s -> s.centre(ActionSlot.SLOT_5), InputConstants.MOUSE_BUTTON_RIGHT);
		click(s -> s.centre("sling_portal"), InputConstants.MOUSE_BUTTON_LEFT);
		pointAt(gap());
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		click(s -> s.centre(ActionSlot.SLOT_5), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4); // on purpose: nothing must happen
		check("a click on the background lets go", !on(ActionSlot.SLOT_5, "sling_portal"));

		// The place is kept, and the last skill looked at is there when it opens.
		click(s -> s.centre("astral_form"), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		int left = y(astral);
		open("mystic");
		check("opens where it was left", y(astral) == left && sees(astral));
		pointAt(ground);
		ctx.getInput().scroll(20);
		ctx.waitTicks(2);
		check("up again", soon(20, () -> sees(bolt) && !sees(astral)));
		shot("61_called_out_of_view");
		open("mystic");
		check("opens on the last skill looked at", sees(astral));
	}

	/** Skills of the tests only: above, behind, far away, and one of a book. */
	private void larger() {
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> {
			SkillTree.register(SkillNode.passive("test_above", "mystic", 0, -1, 1, 3, Passive.SPECIAL, 1f, "eldritch_bolt"));
			SkillTree.register(SkillNode.ability(AbilityId.mcu("test_back"), "mystic", -2, 1, 1, 1, "mandala_shield"));
			SkillTree.register(SkillNode.ability(AbilityId.mcu("test_far"), "mystic", 6, 0, 1, 1, "eldritch_whip"));
			SkillTree.register(SkillNode.ability(AbilityId.mcu("test_page"), "mystic", 4, 2, 0, 10, "astral_form").taught(BOOK));
		});
		List<SkillNode> all = SkillTree.ofPath("mystic");
		check("each skill has a place of its own", all.stream().map(n -> n.column() + "/" + n.row()).distinct().count() == all.size());
		SkillNode far = SkillTree.get("test_far"), page = SkillTree.get("test_page"), back = SkillTree.get("test_back");
		ctx.getInput().resizeWindow(1920, 1080);
		scale(3);
		open("mystic");
		click(s -> s.centre("eldritch_bolt"), InputConstants.MOUSE_BUTTON_LEFT);
		pointAt(gap());
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		scroll(1, true);
		check("a tree wider than its frame slides sideways", on(s -> s.view().slidesX()));
		scroll(20, true);
		shot("62_wide_left_edge");
		check("the first skill of the left is at the edge", sees(back) && !on(s -> s.view().shows(far)));
		check("a mark on the edge leads to the one that can be learnt", on(s -> s.view().arrows(List.of(far)).size() == 1));
		int[] mark = ctx.computeOnClient(mc -> {
			SkillScreen s = (SkillScreen) mc.gui.screen();
			SkillMap.Arrow arrow = s.view().arrows(List.of(far)).getFirst();
			return new int[]{s.corner()[0] + arrow.x() + arrow.width() / 2, s.corner()[1] + arrow.y() + arrow.height() / 2};
		});
		pointAt(mark);
		shot("62_mark_pointed_at");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		check("a click on it goes there", soon(20, () -> sees(far)));
		shot("62_wide_right_edge");
		int[] ground = gap();
		drag(ground, new int[]{ground[0] + 100, ground[1]}, InputConstants.MOUSE_BUTTON_LEFT);
		shot("62_wide_middle");
		// Cut by the right edge, then by the upper one.
		click(s -> s.centre("test_far"), InputConstants.MOUSE_BUTTON_LEFT);
		slide(ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).view().width) - 14 - x(far), 0);
		shot("62_cut_right");
		small();
		click(s -> s.centre("eldritch_whip"), InputConstants.MOUSE_BUTTON_LEFT);
		slide(0, -10 - y(SkillTree.get("eldritch_whip")));
		shot("62_cut_above");
		ctx.getInput().resizeWindow(1920, 1080);
		scale(3);

		pointAt(gap());
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); // lets go of the whip

		// The page: locked, then known but too early, then had.
		pointAt(page);
		check("locked for both sides", !test(p -> HeroPowers.knows(p, BOOK)) && rankHere("test_page") == 0);
		shot("63_padlock_large");
		click(s -> s.centre("test_page"), InputConstants.MOUSE_BUTTON_LEFT);
		small();
		shot("63_padlock_small");
		check("another size of the window keeps the skill in view", sees(page));
		check("taught once", sp.getServer().computeOnServer(s -> HeroPowers.teach(s.getPlayerList().getPlayers().getFirst(), BOOK)
				&& !HeroPowers.teach(s.getPlayerList().getPlayers().getFirst(), BOOK)));
		ctx.waitTicks(4);
		check("its owner knows it", soon(40, () -> ctx.computeOnClient(mc -> HeroPowers.knows(mc.player, BOOK)) && rankHere("test_page") == 0));
		shot("63_known_too_early");
		server(p -> HeroPowers.addXp(p, "mystic", HeroProgress.xpForLevel(10) - HeroProgress.xpForLevel(7)));
		ctx.waitTicks(4);
		check("it comes at its level, for both sides", soon(40, () -> rankHere("test_page") == 1 && test(p -> HeroPowers.rank(p, "test_page") == 1)
				&& test(p -> new PlayerCaster(p).isUnlocked(AbilityId.mcu("test_page"))) && ctx.computeOnClient(mc -> new PlayerCaster(mc.player).isUnlocked(AbilityId.mcu("test_page")))));
		check("it can be put on a key", put(ActionSlot.SLOT_5, "test_page"));
		shot("63_known");
		int points = points();
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("mystic")));
		check("a reset gives the points back, not the page", points() == 10 && points < 10 && test(p -> HeroPowers.rank(p, "test_page") == 1) && on(ActionSlot.SLOT_5, "test_page"));
		ctx.setScreen(() -> null);
		command("kill @a");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(20);
		ctx.setScreen(() -> null);
		check("kept through death", test(p -> HeroPowers.knows(p, BOOK)) && rankHere("test_page") == 1);
	}

	// ---------------------------------------------------------------------------------------------- helpers

	private boolean put(ActionSlot slot, String ability) {
		click(s -> s.centre(slot), InputConstants.MOUSE_BUTTON_RIGHT);
		click(s -> s.centre(ability), InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre(slot), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		boolean there = on(slot, ability);
		if (!ability.equals("test_page")) {
			click(s -> s.centre(slot), InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(3);
		}
		return there;
	}

	private int points() {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()).points("mystic"));
	}

	private int rankHere(String skill) {
		return ctx.computeOnClient(mc -> HeroPowers.rank(mc.player, skill));
	}

	private boolean on(java.util.function.Predicate<SkillScreen> check) {
		return ctx.computeOnClient(mc -> check.test((SkillScreen) mc.gui.screen()));
	}

	private boolean sees(SkillNode node) {
		return on(s -> s.view().contains(s.view().x(node), s.view().y(node)) && s.view().contains(s.view().x(node) + SkillMap.NODE - 1, s.view().y(node) + SkillMap.NODE - 1));
	}

	/** By so much, the hand on the background. */
	private void slide(int dx, int dy) {
		int[] from = gap();
		drag(from, new int[]{from[0] + dx, from[1] + dy}, InputConstants.MOUSE_BUTTON_LEFT);
	}

	private int x(SkillNode node) {
		return ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).view().x(node));
	}

	private int y(SkillNode node) {
		return ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).view().y(node));
	}

	/** Middle of a skill, on the screen or beyond, without moving the map. */
	private int[] at(SkillNode node) {
		return ctx.computeOnClient(mc -> {
			SkillScreen s = (SkillScreen) mc.gui.screen();
			return new int[]{s.corner()[0] + s.view().x(node) + SkillMap.NODE / 2, s.corner()[1] + s.view().y(node) + SkillMap.NODE / 2};
		});
	}

	/** A place of the map without a skill, not far from its middle. */
	private int[] gap() {
		return ctx.computeOnClient(mc -> {
			SkillScreen s = (SkillScreen) mc.gui.screen();
			SkillMap map = s.view();
			for (int far = 0; far < map.height / 2 - 20; far++) if (map.at(map.width / 2.0, map.height / 2.0 + far) == null && map.at(map.width / 2.0, map.height / 2.0 + far + 1) == null) {
				return new int[]{s.corner()[0] + map.width / 2, s.corner()[1] + map.height / 2 + far};
			}
			return new int[]{s.corner()[0] + 3, s.corner()[1] + 3};
		});
	}

	private void pointAt(SkillNode node) {
		hover(s -> s.centre(node.id()));
	}

	private void pointAt(int[] at) {
		hover((Function<SkillScreen, int[]>) s -> at);
	}

	private void drag(int[] from, int[] to, int button) {
		pointAt(from);
		ctx.getInput().holdMouse(button);
		ctx.waitTicks(1);
		pointAt(new int[]{(from[0] + to[0]) / 2, (from[1] + to[1]) / 2});
		pointAt(to);
		ctx.getInput().releaseMouse(button);
		ctx.waitTicks(3);
	}

	private void scroll(int up, boolean sideways) {
		pointAt(gap());
		if (sideways) ctx.getInput().holdShift();
		ctx.waitTicks(1);
		ctx.getInput().scroll(up);
		ctx.waitTicks(1);
		if (sideways) ctx.getInput().releaseShift();
		ctx.waitTicks(2);
	}

	private void open(String path) {
		ctx.setScreen(() -> {
			SkillScreen screen = new SkillScreen();
			screen.select(path);
			return screen;
		});
		ctx.waitTicks(4);
	}

	/** The smallest the game goes: 320 by 240. */
	private void small() {
		scale(0);
		ctx.getInput().resizeWindow(640, 480);
		ctx.waitTicks(4);
	}

	private void scale(int scale) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		ctx.waitTicks(4);
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}
}
