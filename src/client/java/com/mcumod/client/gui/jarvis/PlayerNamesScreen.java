package com.mcumod.client.gui.jarvis;

import com.mcumod.assistant.Someone;
import com.mcumod.client.assistant.PlayerNames;
import com.mcumod.client.assistant.PlayerNames.Online;
import com.mcumod.client.assistant.voice.NameCheck;
import com.mcumod.client.assistant.voice.NameCheck.State;
import com.mcumod.client.assistant.voice.NameCheck.Verdict;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.config.Nicknames;
import com.mcumod.client.gui.Sheet;
import com.mcumod.client.gui.jarvis.NameRows.Row;
import com.mcumod.client.render.DisguisedFaces;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

/** Whether the assistant can hear the name of each player, and what to call those whose name nobody can say. Kept on this computer. */
public final class PlayerNamesScreen extends Screen {

	/** What tells whether a player can be named: replaced where there are no ears. */
	public static Function<Someone, Verdict> judge = NameCheck::of;

	/** As the settings it is opened from. */
	private static final int WIDTH = 304, HEIGHT = 232;
	private static final int LIST = 42, ROW = JarvisPage.WIDTH - 6, FACE = 16, IN = 24, UNDER = ROW - IN - 4, ALONE = 16;
	/** Ticks between two looks at who is there, and at what may be known by now of their names. */
	private static final int AGAIN = 10;

	private final Screen parent;
	private final ClientSettings settings = ClientSettings.get();
	private final Pane pane = new Pane();
	private final Map<UUID, Key> lines = new HashMap<>();
	private final Map<Someone, Verdict> verdicts = new HashMap<>();
	private List<Online> here = List.of();
	private List<Row> rows = List.of();
	private int age;

	/** The one that is open, null for none; what is under it is only made once it is. */
	private Online open;
	private NameField field;
	private Key clear;

	public PlayerNamesScreen(Screen parent) {
		super(Component.translatable("screen.mcu.player_names"));
		this.parent = parent;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	// ------------------------------------------------------------------------------------------------ who is there

	@Override
	protected void init() {
		here = PlayerNames.others.get();
		arrange();
	}

	/** At another size, everything is where it was: nothing is made again. */
	@Override
	protected void repositionElements() {
		arrange();
	}

	private void lay() {
		int alone = here.isEmpty() ? ALONE : 0;
		rows = NameRows.lay(here, settings.nicknames().all(), open, alone);
		pane.content(NameRows.height(rows, alone));
	}

	/** Puts on the screen what there is now. Whatever is still there keeps the keyboard. */
	private void arrange() {
		clearWidgets();
		pane.place(left() + 8, top() + LIST, JarvisPage.WIDTH, HEIGHT - LIST - 10);
		lay();
		for (Row row : rows) {
			Key line = lines.computeIfAbsent(row.id(), id -> new Key(ROW, NameRows.ROW, Component.empty(), () -> press(id)).in(pane).look((g, key, lit) -> {
			}));
			line.setMessage(Component.literal(row.name()));
			addWidget(line);
			if (!row.isOpen()) continue;
			addWidget(field.field);
			addWidget(clear);
			addWidget(field.instead);
		}
		place();
		if (getFocused() != null && !children().contains(getFocused())) setFocused(null);
	}

	/** Where the list has slid to. */
	private void place() {
		for (Row row : rows) {
			int at = pane.screen(row.y());
			lines.get(row.id()).place(pane.x(), at);
			if (!row.isOpen()) continue;
			field.place(pane.x() + IN, at + NameRows.ROW + 1);
			clear.place(pane.x() + IN + UNDER - clear.getWidth(), at + NameRows.ROW + 1);
		}
	}

	private void press(UUID id) {
		Row before = NameRows.at(rows, id);
		if (before == null) return;
		boolean closes = open != null && open.id().equals(id);
		fold();
		if (!closes) unfold(new Online(id, before.name()));
		lay();
		// Somebody away who has no nickname any more is only there while they are open.
		Row after = NameRows.at(rows, id);
		if (after != null) {
			pane.follow(after.y() - before.y());
			pane.reveal(after.y(), after.height());
		}
		arrange();
	}

	private void unfold(Online one) {
		open = one;
		Component text = Component.translatable("screen.mcu.player_names_clear");
		clear = new Key(font.width(text) + 12, Field.TALL, text, this::clear).in(pane);
		field = new NameField(pane, UNDER, clear.getWidth() + 4, ClientSettings.MAX_NAME, Component.translatable("screen.mcu.player_names_nickname"),
				name -> judge.apply(new Someone(one.name(), name)), this::keep);
		field.refused = this::refused;
		field.text(nickname(one.id()));
		field.tick();
		clear.visible = !field.text().isEmpty();
	}

	private void fold() {
		if (open != null) keep();
		open = null;
		field = null;
		clear = null;
	}

	// ------------------------------------------------------------------------------------------------ what they are called

	private String nickname(UUID id) {
		return settings.nicknames().of(id);
	}

	/** What is wrong with that nickname, null for nothing. */
	private Component refused(String nickname) {
		String other = PlayerNames.meant(nickname, open.id(), ModLanguage.french(), here, settings.nicknames());
		return other == null ? null : Component.translatable("screen.mcu.player_names_used", nickname, other);
	}

	/** Takes what was written, unless it already means somebody else. */
	private void keep() {
		String typed = Nicknames.clean(field.text());
		if (typed.equals(nickname(open.id())) || !typed.isEmpty() && refused(typed) != null) return;
		settings.nicknames().put(open.id(), open.name(), typed, PlayerNames.today());
		settings.save();
	}

	private void clear() {
		field.text("");
		keep();
		setFocused(field.field);
	}

	/** Of the one that is open, what is being written counts already. */
	private Verdict verdict(Row row) {
		String nickname = nickname(row.id());
		if (row.isOpen()) {
			String typed = Nicknames.clean(field.text());
			if (typed.isEmpty() || refused(typed) == null) nickname = typed;
		}
		return verdicts.computeIfAbsent(new Someone(row.name(), nickname), judge);
	}

	@Override
	public void tick() {
		if (field != null) {
			field.tick();
			clear.visible = !field.text().isEmpty();
		}
		if (++age % AGAIN != 0) return;
		verdicts.values().removeIf(one -> one.state() == State.READING || one.state() == State.NO_MODEL);
		List<Online> now = PlayerNames.others.get();
		if (now.equals(here)) return;
		here = now;
		Row before = open == null ? null : NameRows.at(rows, open.id());
		lay();
		if (before != null) pane.follow(NameRows.at(rows, open.id()).y() - before.y());
		arrange();
	}

	@Override
	public void removed() {
		if (open != null) keep();
	}

	@Override
	public void onClose() {
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ mouse and keyboard

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		pane.by(-dy * 30);
		return true;
	}

	@Override
	protected void changeFocus(ComponentPath path) {
		super.changeFocus(path);
		for (Row row : rows) if (lines.get(row.id()) == getFocused() || row.isOpen() && (getFocused() == field.field || getFocused() == clear || getFocused() == field.instead)) pane.reveal(row.y(), row.height());
	}

	// ------------------------------------------------------------------------------------------------ what is seen

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		Sheet.title(g, font, title, left() + 10, top() + 7, WIDTH - 40, settings.assistant.color);
		Sheet.paragraph(g, font, Component.translatable("screen.mcu.player_names_say", settings.name()), left() + 10, top() + 28, WIDTH - 20, 10, Sheet.SOFT);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		JarvisPage.open(g, pane);
		place();
		if (here.isEmpty()) g.text(font, Component.translatable("screen.mcu.player_names_alone"), pane.x() + 4, pane.screen(4), Sheet.SOFT, false);
		for (Row row : rows) if (row.y() < pane.at() + pane.height() && row.y() + row.height() > pane.at()) row(g, row, mouseX, mouseY, delta);
		JarvisPage.close(g, pane);
	}

	private void row(GuiGraphicsExtractor g, Row row, int mouseX, int mouseY, float delta) {
		Key line = lines.get(row.id());
		int x = pane.x(), at = pane.screen(row.y());
		line.extractRenderState(g, mouseX, mouseY, delta);
		if (row.isOpen()) g.fill(x, at, x + ROW, at + row.height() - 1, Sheet.WELL);
		if (line.isLit()) g.fill(x, at, x + ROW, at + NameRows.ROW - 1, Sheet.HOVER);
		g.fill(x, at + row.height() - 1, x + ROW, at + row.height(), Sheet.FAINT);
		face(g, row, x + 3, at + 1);

		Component state = state(row);
		int right = x + ROW - 4 - font.width(state), room = right - x - IN - 8;
		String shown = DeviceRows.cut(row.name(), room, font::width);
		g.text(font, shown, x + IN, at + 6, row.here() ? Sheet.WHITE : Sheet.SOFT, false);
		g.text(font, state, right, at + 6, color(row), false);
		if (!shown.equals(row.name()) && line.isHovered()) g.setComponentTooltipForNextFrame(font, List.of(line.getMessage()), mouseX, mouseY);

		if (!row.isOpen()) return;
		field.draw(g, settings.name(), mouseX, mouseY, delta);
		clear.extractRenderState(g, mouseX, mouseY, delta);
	}

	/** As the player list draws it. Somebody who seems to be away may be there in disguise: their face would be the one they took. */
	private void face(GuiGraphicsExtractor g, Row row, int x, int y) {
		PlayerInfo info = !row.here() || minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(row.id());
		PlayerSkin skin = row.here() ? DisguisedFaces.borrowed(row.id()) : null;
		if (skin == null) skin = info == null ? DefaultPlayerSkin.get(row.id()) : info.getSkin();
		PlayerFaceExtractor.extractRenderState(g, skin.body().texturePath(), x, y, FACE, info == null || info.showHat(), false, row.here() ? 0xFFFFFFFF : 0xFF606060);
	}

	/** Nothing where nobody can tell yet, or without ears. */
	private Component state(Row row) {
		if (!row.here()) return Component.translatable("screen.mcu.player_names_away");
		return switch (verdict(row).state()) {
			case HEARD -> Component.translatable("screen.mcu.player_names_known");
			case UNHEARD, TAKEN -> Component.translatable("screen.mcu.player_names_unknown");
			case NO_MODEL, READING -> Component.empty();
		};
	}

	private int color(Row row) {
		return !row.here() ? Sheet.SOFT : verdict(row).state() == State.HEARD ? JarvisPage.GREEN : JarvisServerScreen.AMBER;
	}
}
