package com.mcumod.client.gui;

import com.mcumod.client.gui.ContractSums.Choice;
import com.mcumod.client.gui.ContractSums.Kind;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.core.alert.Alert;
import com.mcumod.phases.contract.Contract;
import com.mcumod.phases.contract.ContractPayload;
import com.mcumod.phases.contract.ContractRules;
import com.mcumod.phases.contract.ContractView;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.side.Allegiance;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The contracts, in the journal: on the left the one somebody asks one to, the one under way and those of today, on the right the one that is
 * picked. It shows {@link Contracts#view} and sends what is pressed: the server decides.
 */
public final class ContractsPage {

	private static final int SHIELD = 0xFF000000 | Alert.NEWS, HYDRA = 0xFFC2413A, HOSTILE = 0xFF000000 | Alert.HOSTILE, PRIORITY = 0xFFE07A48;
	/** From the top of the sheet: whose side one is on takes a line of its own. */
	private static final int BODY = 34, BUTTON = JournalScreen.HEIGHT - 26;
	/** In ticks: to press a second time, for the server to answer, and how long its refusal is shown. */
	private static final int SURE = 60, ANSWERS = 20, SAID = 80;

	private final JournalScreen screen;
	private final List<Row> rows = new ArrayList<>();
	private final List<Sheet.Press> buttons = new ArrayList<>();
	private ContractView view = ContractView.NONE;
	private List<Choice> choices = List.of();
	private Choice chosen;
	private int sure, waiting, saying;
	private boolean released, mayRefuse;
	private Component said;

	ContractsPage(JournalScreen screen) {
		this.screen = screen;
	}

	// ------------------------------------------------------------------------------------------------ colours and words

	private static Component text(String key, Object... with) {
		return Component.translatable("screen.mcu.contracts." + key, with);
	}

	private static int accent(Side side) {
		return switch (side) {
			case SHIELD -> SHIELD;
			case HYDRA -> HYDRA;
			case FREE -> Sheet.SOFT;
		};
	}

	/** Of the side a contract is for. */
	public static int accent(LocalPlayer player, String contract) {
		Contract one = Contracts.get(player.registryAccess(), contract);
		return accent(one == null ? Side.FREE : one.side());
	}

	/** The same, but for a rival: they are there for their own side. */
	public static int accent(LocalPlayer player, String contract, boolean rival) {
		return rival ? accent(Sides.side(player)) : accent(player, contract);
	}

	/** Of the side of the player. */
	int accent() {
		return accent(Sides.side(Minecraft.getInstance().player));
	}

	private static int rankColour(int rank) {
		return rank == 0 ? Sheet.INK : rank == 1 ? JournalScreen.NOW : PRIORITY;
	}

	private static Contract contract(String id) {
		RegistryAccess registries = Minecraft.getInstance().player.registryAccess();
		return Contracts.get(registries, id);
	}

	/** Whether the one that is shown is to be stopped, not fulfilled. */
	private boolean isRival(Choice one) {
		return switch (one.kind()) {
			case OFFER -> false;
			case CURRENT -> view.current().filter(ContractView.Current::rival).isPresent();
			case INVITATION -> view.invitation().filter(ContractView.Invitation::rival).isPresent();
		};
	}

	private static int rank(String id) {
		Contract one = contract(id);
		return one == null ? 0 : one.rank();
	}

	private static Component title(String id) {
		return Component.translatable(Contract.key(id));
	}

	private static long now() {
		return Minecraft.getInstance().player.level().getGameTime();
	}

	/** The others who are on it: "Alex, Sam and Jo". */
	private static Component names(List<String> names) {
		Component last = Component.literal(names.getLast());
		return names.size() == 1 ? last : text("and", String.join(", ", names.subList(0, names.size() - 1)), last);
	}

	// ------------------------------------------------------------------------------------------------ what there is

	ContractView view() {
		return view;
	}

	boolean exists() {
		return !choices.isEmpty() || view.renewed() > 0; // all of today's may be taken
	}

	/** @return whether there are other rows than before */
	boolean read(LocalPlayer player) {
		ContractView told = Contracts.view(player);
		if (!told.equals(view)) waiting = 0;
		view = told;
		List<Choice> before = choices;
		choices = ContractSums.choices(view);
		Choice had = chosen;
		chosen = ContractSums.chosen(choices, chosen);
		if (chosen == null || !chosen.isSame(had)) sure = 0;
		return !choices.equals(before);
	}

	/** @return whether the widgets are out of date */
	boolean tick(LocalPlayer player) {
		if (sure > 0) sure--;
		if (waiting > 0) waiting--;
		if (saying > 0) saying--;
		return read(player);
	}

	/** The server says no to what was just pressed. */
	void hear(Component answer) {
		if (waiting == 0 || !mayRefuse || !(answer.getContents() instanceof TranslatableContents what)) return;
		if (!what.getKey().startsWith("message.mcu.contract.") && !what.getKey().startsWith("message.mcu.side.")) return;
		said = answer;
		saying = SAID;
		waiting = 0;
	}

	private void send(ContractPayload.Choice choice) {
		saying = 0;
		waiting = ANSWERS;
		mayRefuse = choice == ContractPayload.Choice.ACCEPT || choice == ContractPayload.Choice.JOIN;
		ClientPlayNetworking.send(new ContractPayload(choice, chosen.contract()));
	}

	private void abandon() {
		if (sure > 0 && released) {
			sure = 0;
			send(ContractPayload.Choice.ABANDON);
		} else if (sure == 0) {
			sure = SURE;
			released = false;
		}
	}

	/** A key that is held presses again and again: that is no second time. */
	void release() {
		released = true;
	}

	// ------------------------------------------------------------------------------------------------ its widgets

	private int left() {
		return screen.left();
	}

	private int body() {
		return screen.top() + BODY;
	}

	private int pane() {
		return left() + JournalScreen.LIST + 10;
	}

	void init() {
		rows.clear();
		buttons.clear();
		int line = 0;
		Kind group = null;
		for (Choice one : choices) {
			if (one.kind() != group) line++; // its heading
			group = one.kind();
			rows.add(screen.take(new Row(one, body() + line++ * JournalScreen.ROW)));
		}
		if (chosen == null) return;
		int x = pane(), y = screen.top() + BUTTON, wide = JournalScreen.WIDTH - JournalScreen.LIST - 32, half = (wide - 6) / 2;
		switch (chosen.kind()) {
			case OFFER -> press(x, y, wide, "accept", () -> send(ContractPayload.Choice.ACCEPT));
			case CURRENT -> press(x, y, wide, "abandon", this::abandon);
			case INVITATION -> {
				press(x, y, half, isRival(chosen) ? "stop" : "join", () -> send(ContractPayload.Choice.JOIN));
				press(x + wide - half, y, half, "decline", () -> send(ContractPayload.Choice.DECLINE));
			}
		}
		update();
	}

	private void press(int x, int y, int w, String name, Runnable what) {
		buttons.add(screen.take(new Sheet.Press(x, y, w, 16, text(name), 0, b -> what.run())));
	}

	/** The first button is what one is there for, in the colour of the side it is for. */
	private void update() {
		if (buttons.isEmpty() || chosen == null) return;
		Sheet.Press first = buttons.getFirst();
		boolean may = waiting == 0 && chosen.open() && (chosen.kind() != Kind.OFFER || view.current().isEmpty());
		for (Sheet.Press one : buttons) {
			one.active = may;
			one.ink = may ? Sheet.INK : Sheet.SOFT;
		}
		if (chosen.kind() == Kind.CURRENT) {
			first.setMessage(text(sure > 0 ? "abandon.sure" : "abandon"));
			if (sure > 0) first.ink = HOSTILE;
		} else first.color = may ? accent(Minecraft.getInstance().player, chosen.contract(), isRival(chosen)) : 0;
	}

	/** The one that is picked. */
	Row row() {
		return rows.stream().filter(row -> row.choice.isSame(chosen)).findFirst().orElse(null);
	}

	/** Whether that one, of before, is that one now. A button is another as soon as something else is picked. */
	static boolean isSame(GuiEventListener before, GuiEventListener now) {
		return before instanceof Row row && now instanceof Row other && row.choice.isSame(other.choice);
	}

	boolean isBeside(GuiEventListener one) {
		return buttons.size() > 1 && one instanceof Sheet.Press press && buttons.contains(press);
	}

	private void choose(Choice one) {
		if (one.isSame(chosen)) return;
		chosen = one;
		sure = 0;
		saying = 0;
		screen.again();
	}

	// ------------------------------------------------------------------------------------------------ how it looks

	void draw(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		update();
		side(g, Sides.of(player));
		int edge = left() + JournalScreen.LIST + 3;
		g.fill(edge, body() - 2, edge + 1, screen.top() + JournalScreen.HEIGHT - 14, Sheet.EDGE);
		headings(g);
		if (chosen != null) contract(g, player, mouseX, mouseY);
	}

	private void side(GuiGraphicsExtractor g, Allegiance who) {
		Font font = screen.getFont();
		int x = left() + 10, y = screen.top() + 21, colour = accent(who.side());
		MutableComponent name = text("side." + who.side().id()).copy().withColor(colour);
		if (who.side() == Side.FREE) {
			g.text(font, name, x, y, colour, false);
			return;
		}
		Component line = text("trust", name, who.trust());
		g.text(font, line, x, y, Sheet.SOFT, false);
		int bar = x + font.width(line) + 8, wide = 60;
		g.fill(bar, y + 3, bar + wide, y + 5, Sheet.FAINT);
		g.fill(bar, y + 3, bar + Math.round(wide * ContractSums.progress(who.trust())), y + 5, colour);
	}

	private void headings(GuiGraphicsExtractor g) {
		Font font = screen.getFont();
		int x = left() + 8, wide = JournalScreen.LIST - 12, line = 0;
		Kind group = null;
		for (Choice one : choices) {
			if (one.kind() != group) heading(g, one.kind(), line++);
			group = one.kind();
			line++;
		}
		if (view.offers().isEmpty()) heading(g, Kind.OFFER, line++);
		int minutes = ContractSums.minutes(view.renewed(), now());
		Component more = view.offers().isEmpty() ? text("nothing") : minutes > 0 ? text("renewed", minutes) : text("renewed.soon");
		Sheet.paragraph(g, font, more, x, body() + line * JournalScreen.ROW + 5, wide, 30, Sheet.SOFT);
	}

	private void heading(GuiGraphicsExtractor g, Kind kind, int line) {
		Font font = screen.getFont();
		g.text(font, Sheet.fit(font, text(kind.name().toLowerCase(java.util.Locale.ROOT)), JournalScreen.LIST - 12), left() + 8, body() + line * JournalScreen.ROW + 5, Sheet.SOFT, false);
	}

	private void contract(GuiGraphicsExtractor g, LocalPlayer player, int mouseX, int mouseY) {
		Font font = screen.getFont();
		int x = pane(), wide = JournalScreen.WIDTH - JournalScreen.LIST - 20, y = body();
		Contract contract = contract(chosen.contract());
		int rank = rank(chosen.contract());
		boolean rival = isRival(chosen);
		Sheet.title(g, font, title(chosen.contract()), x, y, wide - 12, rankColour(rank));
		y += 21;
		if (contract != null) {
			Component giver = rival ? text("against." + contract.side().id()) : Component.translatableWithFallback("screen.mcu.contracts.giver." + contract.giver(), contract.giver());
			g.text(font, Sheet.fit(font, text("rank_giver", text("rank." + rank), giver), wide), x, y, Sheet.SOFT, false);
		}
		y += 13;
		g.enableScissor(x, y, x + wide, y + 42); // a data pack may write whatever it likes
		y += Math.min(40, Sheet.paragraph(g, font, Component.translatable(rival && contract != null ? Contract.rivalKey(contract) : Contract.key(chosen.contract()) + ".brief"), x, y, wide, 40, Sheet.INK)) + 6;
		g.disableScissor();
		switch (chosen.kind()) {
			case OFFER -> {
				if (contract != null) pay(g, contract, x, wide, mouseX, mouseY);
				if (!chosen.open()) note(g, text("trust_needed", ContractRules.trust(rank)), Sheet.SOFT);
				else if (view.current().isPresent()) note(g, text("one_at_a_time"), Sheet.SOFT);
				else if (contract != null && Sides.side(player) == Side.FREE && contract.side() == Side.SHIELD) note(g, text("joins"), SHIELD);
				else note(g, null, 0);
			}
			case CURRENT -> {
				if (view.current().isPresent()) current(g, player, view.current().get(), x, y, wide);
			}
			case INVITATION -> {
				if (view.invitation().isEmpty()) return;
				ContractView.Invitation one = view.invitation().get();
				y += Sheet.paragraph(g, font, text(one.rival() ? "asks.rival" : "asks", one.from()), x, y, wide, 20, Sheet.WHITE) + 3;
				g.text(font, text("left.seconds", ContractSums.seconds(one.until(), now())), x, y, Sheet.SOFT, false);
				note(g, one.joins() ? text("joins") : null, SHIELD);
			}
		}
	}

	private void pay(GuiGraphicsExtractor g, Contract contract, int x, int wide, int mouseX, int mouseY) {
		int y = screen.top() + BUTTON - 42;
		if (contract.experience() > 0) g.text(screen.getFont(), text("experience", contract.experience()), x, y + 4, Sheet.INK, false);
		screen.rewards(g, contract.rewards(), false, x + wide, y, mouseX, mouseY);
	}

	private void current(GuiGraphicsExtractor g, LocalPlayer player, ContractView.Current one, int x, int y, int wide) {
		Font font = screen.getFont();
		y += Sheet.paragraph(g, font, StoryHud.task(one), x, y, wide, 20, Sheet.WHITE) + 3;
		String me = player.getGameProfile().name();
		List<String> others = one.members().stream().filter(name -> !name.equals(me)).toList();
		if (!others.isEmpty()) {
			g.text(font, Sheet.fit(font, text("with", names(others)), wide), x, y, Sheet.INK, false);
			y += 12;
		}
		int minutes = ContractSums.minutes(one.until(), now());
		g.text(font, minutes > 0 ? text("left", minutes) : text("left.soon"), x, y, Sheet.SOFT, false);
		StoryHud.way(g, font, player, StoryHud.place(one), StoryHud.distance(player, StoryHud.place(one)), x, screen.top() + JournalScreen.HEIGHT - 48);
	}

	/** Just above the buttons: why not, or what else it means. What the server has just refused goes first. */
	private void note(GuiGraphicsExtractor g, Component why, int colour) {
		if (saying > 0) {
			why = said;
			colour = Sheet.REFUSED;
		}
		if (why == null) return;
		Font font = screen.getFont();
		int wide = JournalScreen.WIDTH - JournalScreen.LIST - 20;
		int high = Math.min(20, Sheet.height(font, why, wide, false));
		Sheet.paragraph(g, font, why, pane(), screen.top() + BUTTON - 2 - high, wide, high, colour);
	}

	/** One of them, in the list. */
	private final class Row extends Button {

		private final Choice choice;

		private Row(Choice choice, int y) {
			super(left() + 6, y, JournalScreen.LIST - 6, JournalScreen.ROW - 1, title(choice.contract()), b -> choose(choice), name -> {
				MutableComponent all = text(choice.kind().name().toLowerCase(java.util.Locale.ROOT)).copy().append(", ").append(name.get());
				all.append(", ").append(text("rank." + rank(choice.contract())));
				return choice.open() ? all : all.append(", ").append(text("trust_needed", ContractRules.trust(rank(choice.contract()))));
			});
			this.choice = choice;
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			Font font = screen.getFont();
			boolean picked = choice.isSame(chosen);
			if (picked || isHoveredOrFocused()) g.fill(getX(), getY(), getRight(), getBottom(), Sheet.HOVER);
			if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) g.outline(getX(), getY(), getWidth(), getHeight(), Sheet.EDGE);
			g.fill(getX(), getY(), getX() + (picked ? 3 : 2), getBottom(), rankColour(rank(choice.contract())));
			int room = getWidth() - 7 - (choice.open() ? 4 : 14);
			g.text(font, Sheet.fit(font, getMessage(), room), getX() + 7, getY() + 4, !choice.open() ? Sheet.SOFT : picked ? Sheet.WHITE : Sheet.INK, false);
			if (!choice.open()) Sheet.padlock(g, getRight() - 10, getY() + 4, Sheet.SOFT, picked || isHoveredOrFocused() ? Sheet.HOVER : 0xFF000000 | Sheet.PAPER);
		}
	}
}
