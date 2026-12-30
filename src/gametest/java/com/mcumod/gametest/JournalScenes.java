package com.mcumod.gametest;

import com.mcumod.client.gui.JournalScreen;
import com.mcumod.core.assist.Assistants;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.phases.contract.Contract;
import com.mcumod.phases.contract.ContractView;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.QuietPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The contracts in the journal and in its reminder: what the player sees and presses. How a contract goes is in {@link ContractScenes}. */
final class JournalScenes extends HydraFights {

	private static final String SCOUTS = "mcu:shield_scouts", ARMORER = "mcu:shield_armorer";
	private static final int FAR = 1000;

	private JournalScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, JournalScenes::new, JournalScenes::contracts, null);
	}

	private void contracts() {
		command("effect give @a minecraft:resistance infinite 4 true");
		put(FAR + 0.5, y, 0.5);
		check("the screen is as narrow as it gets", ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth()) == 427);
		unknown();
		offers();
		underWay();
		givenUp();
		invited();
		french();
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void i(String command) {
		command("execute as @a[name=!" + Doll.NAME + ",limit=1] at @s run mcu " + command);
		ctx.waitTicks(2);
	}

	private void doll(String command) {
		command("execute as " + Doll.NAME + " at @s run mcu " + command);
		ctx.waitTicks(2);
	}

	private boolean until(BooleanSupplier what) {
		for (int i = 0; i < 200; i++) {
			if (what.getAsBoolean()) return true;
			ctx.waitTick();
		}
		return what.getAsBoolean();
	}

	private ContractView view() {
		return ctx.computeOnClient(mc -> Contracts.view(mc.player));
	}

	private boolean sees(Predicate<ContractView> what) {
		return until(() -> what.test(view()));
	}

	private boolean soon(Predicate<ServerPlayer> what) {
		return until(() -> test(what));
	}

	private String words(String key, Object... with) {
		return ctx.computeOnClient(mc -> Component.translatable(key, with).getString());
	}

	private String ours(String name, Object... with) {
		return words("screen.mcu.contracts." + name, with);
	}

	/** The first of the open offers that is a fight in the wild, or null. */
	private String toFight() {
		return view().offers().stream().filter(com.mcumod.phases.contract.ContractView.Offer::open).map(com.mcumod.phases.contract.ContractView.Offer::contract).filter(id -> test(p -> {
			var contract = Contracts.get(p.registryAccess(), id);
			return contract.kind() == com.mcumod.phases.contract.Contract.Kind.TARGET && contract.where().equals(com.mcumod.phases.contract.Contract.WILD);
		})).findFirst().orElse(null);
	}

	private String title(String contract) {
		return words(Contract.key(contract));
	}

	/** The middle of what bears that name, in pixels: null when there is no such thing. */
	private double[] place(String name) {
		return ctx.computeOnClient(mc -> mc.gui.screen() == null ? null : mc.gui.screen().children().stream().filter(one -> one instanceof AbstractWidget w && w.getMessage().getString().equals(name))
				.map(one -> (AbstractWidget) one).map(w -> new double[]{(w.getX() + w.getWidth() / 2.0) * mc.getWindow().getGuiScale(), (w.getY() + w.getHeight() / 2.0) * mc.getWindow().getGuiScale()}).findFirst().orElse(null));
	}

	private boolean isThere(String name) {
		return place(name) != null;
	}

	private boolean isActive(String name) {
		return ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().children().stream().anyMatch(one -> one instanceof AbstractWidget w && w.getMessage().getString().equals(name) && w.isActive()));
	}

	private void press(String name) {
		double[] at = place(name);
		if (at == null) {
			check("there is \"" + name + "\" to press", false);
			return;
		}
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(1); // the left one
		ctx.waitTicks(4);
	}

	private void aside() {
		ctx.getInput().setCursorPos(2, 2);
		ctx.waitTicks(2);
	}

	private void open() {
		aside();
		tap(Keys.JOURNAL, 6);
		check("the journal is open", journalOpen());
	}

	private void close() {
		tap(Keys.JOURNAL, 4);
		check("and closed", !journalOpen());
	}

	/** What was just announced is over the sheet, or in front of what is shown: for the pictures only. */
	private void hush() {
		ctx.waitTicks(130);
	}

	private void picture(String name) {
		aside();
		shot(name);
	}

	/** Nothing to press sticks out of the sheet, nor lies over something else. */
	private void neat(String when) {
		check("all in its place, " + when, ctx.computeOnClient(mc -> {
			int left = (mc.gui.screen().width - 330) / 2, top = Math.max(2, (mc.gui.screen().height - 214) / 2);
			List<AbstractWidget> all = mc.gui.screen().children().stream().map(one -> (AbstractWidget) one).toList();
			for (AbstractWidget one : all) {
				if (one.getX() < left || one.getRight() > left + 330 || one.getY() < top || one.getBottom() > top + 214) return false;
				for (AbstractWidget other : all) if (one != other && one.getRectangle().overlaps(other.getRectangle())) return false;
			}
			return true;
		}));
	}

	private String focused() {
		return ctx.computeOnClient(mc -> mc.gui.screen() != null && mc.gui.screen().getFocused() instanceof AbstractWidget w ? w.getMessage().getString() : "nothing");
	}

	private String reminder() {
		return ctx.computeOnClient(mc -> {
			StoryHud.Note note = StoryHud.note(mc.player);
			return note == null ? "nothing" : note.text().getString() + " | " + note.under().getString();
		});
	}

	private boolean isOn(String contract) {
		return sees(v -> v.current().filter(one -> one.contract().equals(contract)).isPresent());
	}

	private void stop() {
		i("contract stop");
		sees(v -> v.current().isEmpty());
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
		ctx.waitTicks(5);
	}

	// ------------------------------------------------------------------------------------------------ in English

	private void unknown() {
		open();
		check("no tab before anybody gives work", !isThere(ours("contracts")) && !isThere(ours("missions")) && isThere(words("screen.mcu.journal_quiet")));
		tap(InputConstants.KEY_RIGHT, 2);
		check("nor by the keyboard", isThere(words("screen.mcu.journal_quiet")));
		picture("n01_nobody_met");
		close();
	}

	private void offers() {
		command("summon mcu:nick_fury " + (FAR + 0.5) + " " + y + " -1.5");
		ctx.waitTicks(3);
		face(new Vec3(FAR + 0.5, y + 1.5, -1.5));
		use();
		check("Fury gives work", sees(v -> v.offers().size() == 3));
		List<ContractView.Offer> offers = view().offers();
		hush();
		String simple = title(offers.get(0).contract()), hard = title(offers.get(1).contract());
		open();
		check("it opens on the missions", isThere(words("screen.mcu.journal_quiet")) && isThere(ours("contracts")));
		neat("on the missions");
		picture("n02_missions_with_tabs");
		tap(InputConstants.KEY_RIGHT, 2);
		check("to the contracts with an arrow", isThere(ours("accept")) && isThere(simple) && isThere(hard));
		check("one starts from the first that is open (" + focused() + ")", focused().equals(simple) && isActive(ours("accept")));
		neat("on the offers");
		picture("n03_offers");
		press(hard);
		check("one that is locked cannot be taken", isThere(ours("accept")) && !isActive(ours("accept")));
		picture("n04_locked");
		press(ours("missions"));
		check("back to the missions by a click", isThere(words("screen.mcu.journal_quiet")) && !isThere(ours("accept")));
		press(ours("contracts"));
		check("and to the contracts", isThere(ours("accept")));

		// What the server refuses is said where it can be read.
		command("difficulty peaceful");
		press(simple);
		press(ours("accept"));
		picture("n05_refused");
		check("refused, and may be asked again", until(() -> isActive(ours("accept"))) && test(p -> Contracts.of(p) == null));
		command("difficulty normal");
		i("side shield");
		i("side trust 4");
		check("trusted enough for a second one", sees(v -> v.offers().size() == 3 && v.offers().get(1).open() && !v.offers().get(2).open()));
		ctx.waitTicks(3);
		picture("n06_trusted");
		i("side free");
		check("not any more", sees(v -> !v.offers().get(1).open()));
		press(simple);
		press(ours("accept"));
		check("taken by a click", isOn(offers.getFirst().contract()) && test(p -> Sides.side(p) == Side.SHIELD));
	}

	// ------------------------------------------------------------------------------------------------ one of them under way

	private void underWay() {
		ctx.waitTicks(4);
		String mine = title(view().current().orElseThrow().contract()), other = title(view().offers().getFirst().contract());
		check("the page shows it at once", isThere(ours("abandon")) && !isThere(ours("accept")) && isThere(mine));
		neat("on the one under way");
		picture("n07_under_way");
		press(other);
		check("no other meanwhile", isThere(ours("accept")) && !isActive(ours("accept")));
		picture("n08_one_at_a_time");
		close();

		hush();
		check("the reminder speaks of it (" + reminder() + ")", reminder().startsWith("Go to the place marked | "));
		picture("n09_reminder");
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new QuietPayload(true)));
		check("the missions are hidden", soon(p -> p.getAttachedOrElse(McuAttachments.STORY, com.mcumod.phases.story.StoryProgress.NEW).quiet()));
		ctx.waitTicks(3); // on purpose: the time it would take to be hidden
		check("the contract is not", reminder().startsWith("Go to the place marked"));

		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
			dress(p, Phase1Suits.MARK_III);
			fill(p);
			net.minecraft.core.BlockPos at = Contracts.of(p).place();
			p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-(at.getX() - p.getX()), at.getZ() - p.getZ())) + 15, 0);
		});
		check("a helmet is worn", until(() -> ctx.computeOnClient(mc -> Assistants.helmetClosed(mc.player))));
		hush();
		check("and shows the way there", ctx.computeOnClient(mc -> StoryHud.place(mc.player) != null));
		picture("n10_helmet");
		server(this::reset);
		ctx.waitTicks(10);
	}

	private void givenUp() {
		open();
		check("it opens on the contract", isThere(ours("abandon")));
		press(ours("abandon"));
		check("asked once more", isThere(ours("abandon.sure")) && !view().current().isEmpty());
		picture("n11_really");
		ctx.waitTicks(70); // on purpose: the time it waits for a second click
		check("which goes back by itself", isThere(ours("abandon")) && test(p -> Contracts.of(p) != null));
		press(ours("abandon"));
		press(ours("abandon.sure"));
		check("given up in two clicks", sees(v -> v.current().isEmpty()) && test(p -> Contracts.of(p) == null));
		ctx.waitTicks(4);
		check("what is left is shown", until(() -> isThere(ours("accept")) && !isThere(ours("abandon"))));
		picture("n12_after");
		close();
		check("no contract, no mission: nothing to say (" + reminder() + ")", reminder().equals("nothing"));
		ctx.runOnClient(mc -> ClientPlayNetworking.send(new QuietPayload(false)));

		// Started and ended from elsewhere, with the journal open.
		open();
		i("side shield");
		i("contract start " + SCOUTS + " 220");
		check("one appears", isOn(SCOUTS));
		press(ours("contracts"));
		press(title(SCOUTS));
		check("and is shown", isThere(ours("abandon")));
		stop();
		ctx.waitTicks(3);
		check("then goes, and its button too", until(() -> !isThere(ours("abandon")) && isThere(ours("accept"))));
		close();
	}

	// ------------------------------------------------------------------------------------------------ asked along

	private void ask(String contract) {
		doll("contract stop");
		doll("contract start " + contract + " 220");
		check("asked along", sees(v -> v.invitation().isPresent()));
		ctx.waitTicks(4);
	}

	private void invited() {
		sp.getServer().runOnServer(Doll::join);
		command("effect give @a minecraft:resistance infinite 4 true");
		command("tp " + Doll.NAME + " " + (FAR + 4.5) + " " + y + " 3.5");
		doll("side shield");
		i("side free");
		face(new Vec3(FAR + 4.5, y + 1, 3.5));
		hush();

		open();
		press(ours("missions"));
		ask(SCOUTS);
		check("the page stays", isThere(words("screen.mcu.journal_quiet")));
		neat("with an invitation");
		picture("n13_dot");
		close();
		check("the reminder says who (" + reminder() + ")", reminder().startsWith(Doll.NAME + " offers you a contract | Journal [Y] · "));
		picture("n14_reminder_asked");
		open();
		check("it opens on the invitation", isThere(ours("join")) && isThere(ours("decline")));
		neat("on the invitation");
		picture("n15_invitation");
		press(ours("decline"));
		check("no, thank you", sees(v -> v.invitation().isEmpty()) && test(p -> Contracts.of(p) == null && Sides.side(p) == Side.FREE));
		ctx.waitTicks(3);
		check("its buttons are gone", until(() -> !isThere(ours("join")) && !isThere(ours("decline"))));
		close();

		// By the keyboard alone.
		ask(ARMORER);
		open();
		tap(InputConstants.KEY_TAB, 2);
		check("the keyboard starts from its row (" + focused() + ")", focused().equals(title(ARMORER)));
		for (int k = 0; k < 8 && !focused().equals(ours("join")); k++) tap(InputConstants.KEY_TAB, 2);
		check("Tab goes to the button (" + focused() + ")", focused().equals(ours("join")));
		tap(InputConstants.KEY_RIGHT, 2);
		check("the arrow to the one beside (" + focused() + ")", focused().equals(ours("decline")));
		tap(InputConstants.KEY_LEFT, 2);
		tap(InputConstants.KEY_RETURN, 4);
		check("together, by Enter", isOn(ARMORER) && view().current().orElseThrow().members().size() == 2 && test(p -> Sides.side(p) == Side.SHIELD));
		ctx.waitTicks(3);
		picture("n16_together");
		close();
		stop();
	}

	// ------------------------------------------------------------------------------------------------ in French, where words are longer

	private void french() {
		language("fr_fr");
		ctx.getInput().resizeWindow(1708, 960);
		ctx.waitTicks(5);
		check("as narrow, twice as sharp", until(() -> ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledWidth()) == 427));
		i("side free");
		sp.getServer().runOnServer(s -> ((net.minecraft.world.level.storage.ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + 24000));
		check("three others the next day", sees(v -> v.offers().size() == 3 && v.offers().getFirst().open() && !v.offers().getLast().open()));
		hush();
		open();
		tap(InputConstants.KEY_RIGHT, 2);
		neat("in French");
		picture("f01_offers");
		press(title(view().offers().getLast().contract()));
		picture("f02_locked");
		close();
		doll("side shield");
		ask(SCOUTS);
		picture("f03_reminder_asked");
		open();
		neat("on the invitation, in French");
		picture("f04_invitation");
		press(ours("join"));
		check("together", isOn(SCOUTS));
		ctx.waitTicks(3);
		picture("f05_together");
		press(ours("abandon"));
		picture("f06_really");
		close();
		hush();
		picture("f07_reminder");
		stop();
		i("side hydra");
		server(p -> Contracts.met(p, "zemo"));
		i("side trust 5");
		check("HYDRA gives work too", sees(v -> v.offers().size() == 3 && v.offers().get(1).open()));
		// What is offered is drawn: until there is somebody to fight, in the wild. There is no outpost in this world.
		for (int day = 0; day < 30 && toFight() == null; day++) {
			sp.getServer().runOnServer(s -> ((net.minecraft.world.level.storage.ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + 24000));
			ctx.waitTicks(25);
		}
		String fight = toFight();
		check("somebody to fight, one day (" + fight + ")", fight != null);
		open();
		tap(InputConstants.KEY_RIGHT, 2);
		press(title(fight));
		picture("f08_hydra");
		press(ours("accept"));
		check("one of its contracts", sees(v -> v.current().isPresent()));
		ctx.waitTicks(3);
		picture("f09_hydra_under_way");
		press(title(view().offers().stream().filter(one -> one.open() && !one.contract().equals(fight)).findFirst().orElseThrow().contract()));
		check("no other meanwhile, though it is open", isThere(ours("accept")) && !isActive(ours("accept")));
		picture("f10_one_at_a_time");
		close();
		hush();
		picture("f11_hydra_reminder");

		// Once there, how many are down is counted.
		command("gamemode creative @a");
		server(p -> {
			net.minecraft.core.BlockPos at = Contracts.of(p).place();
			p.connection.teleport(at.getX() + 14.5, y, at.getZ() + 0.5, 90, 0);
		});
		check("there", sees(v -> v.current().filter(one -> one.there() && one.total() > 0).isPresent()));
		check("counted (" + reminder() + ")", reminder().startsWith("Neutralisez-les : 0/"));
		open();
		picture("f12_counted");
		close();
		stop();
	}
}
